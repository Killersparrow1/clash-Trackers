package com.killersparrow1.clashtrackers.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.text.format.DateFormat
import java.util.Date
import com.killersparrow1.clashtrackers.core.WarWidgetInfo
import com.killersparrow1.clashtrackers.core.WarWidgetLogic
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import android.graphics.Bitmap
import com.killersparrow1.clashtrackers.core.WarAttackLine
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.locale.LanguageManager
import com.killersparrow1.clashtrackers.online.CocApi
import com.killersparrow1.clashtrackers.online.OnlineData
import com.killersparrow1.clashtrackers.online.OnlineKeyStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The clan war widget: a fixed header (clan, war state, the account being shown, Sync) and footer around a list that
 * scrolls: score, time left, the clans' attack progress, each of the player's own attacks, the other attacks of the
 * war and who still has attacks left. It draws from what the online refresh last saved; Sync asks the game servers
 * again (war, your profile and the clan).
 */
class WarWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try { WarWidgetUpdater.updateAll(context) } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        val pending = goAsync()
        scope.launch {
            try { WarWidgetUpdater.updateAll(context) } finally { pending.finish() }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WarWidgetUpdater.ACTION_REFRESH) {
            val pending = goAsync()
            scope.launch {
                try { WarWidgetUpdater.sync(context.applicationContext) } finally { pending.finish() }
            }
        } else {
            super.onReceive(context, intent)
        }
    }

    private companion object { val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

/** Feeds the scrolling list on Android versions that cannot send the rows with the widget. */
class WarListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))

    private class Factory(private val context: Context, private val id: Int) : RemoteViewsFactory {
        private var rows: List<RemoteViews> = emptyList()
        override fun onCreate() {}
        override fun onDataSetChanged() {
            rows = runCatching { kotlinx.coroutines.runBlocking { WarWidgetUpdater.rows(context, id) } }.getOrNull().orEmpty()
        }
        override fun onDestroy() { rows = emptyList() }
        override fun getCount() = rows.size
        override fun getViewAt(position: Int): RemoteViews = rows[position]
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 14 // 7 row layouts x 2 styles
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
    }
}

object WarWidgetUpdater {
    const val ACTION_REFRESH = "com.killersparrow1.clashtrackers.WAR_WIDGET_REFRESH"

    @Volatile private var syncing = false
    @Volatile private var lastFailed = false

    /** Colours of one style: the themed widget takes them from its theme, Minimal is black, white and red. */
    private class Colors(val text: Int, val sub: Int, val accent: Int, val track: Int, val tile: Int?)

    private class Snap(
        val war: com.killersparrow1.clashtrackers.online.CurrentWarResponse?,
        val info: WarWidgetInfo?,
        val minimal: Boolean,
        val palette: WidgetRenderer.Palette,
        val colors: Colors,
        val savedAt: Long,
        val user: String,
        val badgeOurs: Bitmap?,
        val badgeTheirs: Bitmap?,
        val enabled: Boolean,
        val maxW: Float,
    )

    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, WarWidgetReceiver::class.java))

    /** The Sync pill: shows "Syncing...", fetches the war, your profile and the clan from the game servers, and redraws. */
    suspend fun sync(app: Context) {
        OnlineData.load(app)
        if (!OnlineKeyStore.enabled(app)) { updateAll(app); return }
        syncing = true
        updateAll(app)
        try {
            val tag = com.killersparrow1.clashtrackers.data.StateRepository(app).selectedAccountTag.first()
            val failures = listOfNotNull(
                tag?.let { runCatching { OnlineData.refreshPlayer(app, it, force = true) }.getOrNull() },
                runCatching { OnlineData.refreshWar(app) }.getOrNull(),
                runCatching { OnlineData.refreshClan(app, force = true) }.getOrNull(),
            )
            lastFailed = failures.isNotEmpty()
        } finally {
            syncing = false
            updateAll(app)
        }
    }

    suspend fun updateAll(context: Context): Int {
        val app = context.applicationContext
        val ids = ids(app)
        if (ids.isEmpty()) return 0
        val manager = AppWidgetManager.getInstance(app)
        for (id in ids) {
            runCatching {
                val snap = snapshot(app, id) ?: return@runCatching
                val embedded = if (android.os.Build.VERSION.SDK_INT >= 36) buildRows(app, snap) else null
                manager.updateAppWidget(id, shell(app, id, snap, embedded))
                if (embedded == null) manager.notifyAppWidgetViewDataChanged(id, R.id.list)
            }
        }
        return ids.size
    }

    /** The scrolling rows of widget [id], for [WarListService]. */
    suspend fun rows(context: Context, id: Int): List<RemoteViews> {
        val app = context.applicationContext
        return snapshot(app, id)?.let { buildRows(app, it) }.orEmpty()
    }

    private suspend fun snapshot(app: Context, id: Int): Snap? {
        OnlineData.load(app)
        val manager = AppWidgetManager.getInstance(app)
        val war = OnlineData.war?.takeIf { OnlineKeyStore.enabled(app) && it.state != "notInWar" }
        val info = war?.let { WarWidgetLogic.build(it, OnlineData.playerTag) }
        val model = WidgetUpdater.modelFor(app, id).first
        val repo = com.killersparrow1.clashtrackers.data.StateRepository(app)
        val minimal = repo.getWidgetStyle(id) == com.killersparrow1.clashtrackers.data.StateRepository.WIDGET_STYLE_MINIMAL
        val palette = WidgetRenderer(app).palette(model.widgetTheme)
        val colors = if (minimal) Colors(0xFFFFFFFF.toInt(), 0xFF8A8A8A.toInt(), 0xFFD71921.toInt(), 0xFF3A3A3A.toInt(), null)
        else Colors(palette.text, palette.sub, palette.gold, (palette.sub and 0x00FFFFFF) or 0x55000000, palette.rowSlot)
        val width = manager.getAppWidgetOptions(id).getInt(OPTION_APPWIDGET_MIN_WIDTH, 250)
        // The account whose war this is: the name in the war roster, or else the selected player's name.
        val user = info?.myName?.takeIf { it.isNotBlank() } ?: OnlineData.player?.name?.takeIf { it.isNotBlank() } ?: model.playerName
        return Snap(
            war, info, minimal, palette, colors, OnlineData.warSavedAt(app), user,
            // The clans' badges come from the game servers and are saved on the phone after the first time.
            war?.clan?.badgeUrls?.let { com.killersparrow1.clashtrackers.ui.RemoteImage.load(app, it.small ?: it.medium) },
            war?.opponent?.badgeUrls?.let { com.killersparrow1.clashtrackers.ui.RemoteImage.load(app, it.small ?: it.medium) },
            OnlineKeyStore.enabled(app), (width - 24).coerceAtLeast(80).toFloat(),
        )
    }

    private fun stateTag(ctx: Context, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse): String {
        val state = ctx.getString(when (war.state) { "preparation" -> R.string.war_preparation; "inWar" -> R.string.war_battle; else -> R.string.war_ended })
            .substringAfter(": ")
        return if (war.cwl) ctx.getString(R.string.war_cwl_prefix) + " · " + state else state
    }

    private fun untilMs(war: com.killersparrow1.clashtrackers.online.CurrentWarResponse): Long? =
        when (war.state) { "preparation" -> CocApi.parseTime(war.startTime); "inWar" -> CocApi.parseTime(war.endTime); else -> null }?.let { it * 1000 }

    private fun setCountdown(rv: RemoteViews, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse) {
        val leftMs = untilMs(war)?.let { it - System.currentTimeMillis() }
        if (leftMs != null && leftMs > 0) {
            rv.setViewVisibility(R.id.chrono, View.VISIBLE)
            rv.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + leftMs, null, true)
            rv.setChronometerCountDown(R.id.chrono, true)
        } else {
            rv.setViewVisibility(R.id.chrono, View.GONE)
        }
    }

    /** "Ends 6:30 PM", "Battle day starts 6:30 PM" or "War over", in the phone's own time format. */
    private fun endText(ctx: Context, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse): String {
        val ms = untilMs(war) ?: return ctx.getString(R.string.war_widget_over)
        if (ms <= System.currentTimeMillis()) return ctx.getString(R.string.war_widget_over)
        val time = DateFormat.getTimeFormat(ctx).format(Date(ms))
        return ctx.getString(if (war.state == "preparation") R.string.war_widget_starts else R.string.war_widget_ends, time)
    }

    private fun footText(ctx: Context, savedAt: Long): String = when {
        lastFailed -> ctx.getString(R.string.war_widget_sync_failed)
        savedAt <= 0L -> ""
        else -> ctx.getString(R.string.war_widget_updated, DateFormat.getTimeFormat(ctx).format(Date(savedAt)))
    }

    /** [system]: plain text in the phone's own font, like the labels of the main widget (the rest is drawn in the chosen font). */
    private fun setText(ctx: Context, rv: RemoteViews, id: Int, imgId: Int, value: String, size: Float, color: Int, maxW: Float, minimal: Boolean, system: Boolean = false) {
        if (value.isEmpty()) {
            rv.setViewVisibility(id, View.GONE); rv.setViewVisibility(imgId, View.GONE)
            return
        }
        val v = if (minimal) value.uppercase() else value
        rv.setViewVisibility(id, View.VISIBLE)
        rv.setTextViewText(id, v)
        rv.setTextColor(id, color)
        if (system) { rv.setViewVisibility(imgId, View.GONE); return }
        if (minimal) WidgetTextImage.applyDoto(ctx, rv, id, imgId, v, size, color, maxW)
        else WidgetTextImage.apply(ctx, rv, id, imgId, listOf(WidgetTextImage.Part(v, size, color)), maxW)
    }

    private fun syncIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 14, Intent(context, WarWidgetReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun syncLabel(ctx: Context) = ctx.getString(if (syncing) R.string.war_widget_syncing else R.string.widget_sync)

    /** The fixed frame: header with the account and Sync, the scrolling list, and the footer. */
    private fun shell(context: Context, id: Int, s: Snap, rows: List<RemoteViews>?): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val c = s.colors
        val m = s.minimal
        val rv = RemoteViews(context.packageName, if (m) R.layout.widget_war_minimal else R.layout.widget_war)
        if (!m) {
            WidgetGlass.panel(context, rv, id, s.palette.panel)
            rv.setInt(R.id.sync_button, "setBackgroundResource", s.palette.syncButton)
            rv.setTextColor(R.id.lbl_sync, s.palette.syncText)
        }
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.setOnClickPendingIntent(R.id.sync_button, syncIntent(context))
        rv.setTextViewText(R.id.lbl_sync, syncLabel(ctx).let { if (m) it.uppercase() else it })
        // The themed Sync label is drawn in the font chosen in the app (the Minimal look keeps its own dot font).
        if (!m) WidgetTextImage.apply(ctx, rv, R.id.lbl_sync, R.id.lbl_sync_img, listOf(WidgetTextImage.Part(syncLabel(ctx), 13f, s.palette.syncText)), 90f)
        val war = s.war
        setText(ctx, rv, R.id.title, R.id.title_img, war?.clan?.name ?: ctx.getString(R.string.war_widget_name), 15f, c.text, s.maxW - 150f, m)
        setText(ctx, rv, R.id.state, R.id.state_img, war?.let { stateTag(ctx, it) }.orEmpty().let { if (m) it else it.uppercase() }, 10f, c.sub, 100f, m)
        setText(ctx, rv, R.id.user, R.id.user_img, if (s.user.isBlank()) "" else ctx.getString(R.string.war_widget_account, s.user), 11f, c.sub, s.maxW - 100f, m)
        setText(ctx, rv, R.id.foot, R.id.foot_img, footText(ctx, s.savedAt), 11f, c.sub, s.maxW, m)
        rv.setPendingIntentTemplate(R.id.list, openApp(context))
        if (rows != null) {
            val items = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(14).setHasStableIds(false)
            rows.forEachIndexed { i, r -> items.addItem(i.toLong(), r) }
            rv.setRemoteAdapter(R.id.list, items.build())
        } else {
            val adapter = Intent(context, WarListService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            adapter.data = android.net.Uri.parse(adapter.toUri(Intent.URI_INTENT_SCHEME))
            rv.setRemoteAdapter(R.id.list, adapter)
        }
        return rv
    }

    /** Everything that scrolls, one view per row. */
    private fun buildRows(context: Context, s: Snap): List<RemoteViews> {
        val ctx = LanguageManager.wrap(context)
        val m = s.minimal
        val c = s.colors
        val out = ArrayList<RemoteViews>()
        fun row(themed: Int, minimal: Int) = RemoteViews(context.packageName, if (m) minimal else themed)
            .also { it.setOnClickFillInIntent(R.id.item, Intent()) }
        fun text(rv: RemoteViews, id: Int, value: String, sp: Float, color: Int, w: Float = s.maxW, sys: Boolean = false) =
            setText(ctx, rv, id, imgOf(id), value, sp, color, w, m, sys)
        fun tile(rv: RemoteViews, id: Int) { c.tile?.let { rv.setInt(id, "setBackgroundResource", it) } }
        fun label(value: String) {
            val rv = row(R.layout.widget_war_i_label, R.layout.widget_war_m_label)
            text(rv, R.id.lbl, if (m) value else value.uppercase(), 11f, c.sub)
            out += rv
        }

        val war = s.war; val info = s.info
        if (war == null || info == null) {
            val rv = row(R.layout.widget_war_i_text, R.layout.widget_war_m_text)
            rv.setTextViewText(R.id.t, ctx.getString(if (s.enabled) R.string.war_widget_none else R.string.war_widget_off).let { if (m) it.uppercase() else it })
            rv.setTextColor(R.id.t, c.text)
            out += rv
            return out
        }
        val ours = war.clan; val theirs = war.opponent
        val battle = war.state == "inWar"

        // Score, with the star between the two totals in the themed styles.
        row(R.layout.widget_war_i_score, R.layout.widget_war_m_score).also { rv ->
            if (m) text(rv, R.id.score, "${ours?.stars ?: 0} - ${theirs?.stars ?: 0}", 24f, c.text)
            else {
                text(rv, R.id.score_a, "${ours?.stars ?: 0}", 20f, c.text, s.maxW / 3)
                text(rv, R.id.score_b, "${theirs?.stars ?: 0}", 20f, c.text, s.maxW / 3)
                for ((viewId, bmp) in listOf(R.id.badge_ours to s.badgeOurs, R.id.badge_theirs to s.badgeTheirs)) {
                    if (bmp != null) { rv.setImageViewBitmap(viewId, bmp); rv.setViewVisibility(viewId, View.VISIBLE) } else rv.setViewVisibility(viewId, View.GONE)
                }
            }
            text(rv, R.id.sub, "${ours?.name ?: ""} vs ${theirs?.name ?: ""}", 10f, c.sub)
            rv.setImageViewBitmap(R.id.star_bar, WarWidgetBars.bar(info.starShare, if (m) c.text else c.accent, c.track))
            out += rv
        }
        // Time left and when it ends.
        row(R.layout.widget_war_i_time, R.layout.widget_war_m_time).also { rv ->
            setCountdown(rv, war)
            if (!m) rv.setTextColor(R.id.chrono, c.sub)
            text(rv, R.id.end, endText(ctx, war), 11f, c.sub, 170f)
            out += rv
        }
        // Clan Attacks and Clan Defense side by side.
        if (war.state != "preparation") row(R.layout.widget_war_i_clan, R.layout.widget_war_m_clan).also { rv ->
            tile(rv, R.id.att_tile); tile(rv, R.id.def_tile)
            text(rv, R.id.att_label, ctx.getString(R.string.war_widget_clan_attacks), 10f, c.sub, 80f)
            text(rv, R.id.def_label, ctx.getString(R.string.war_widget_clan_defense), 10f, c.sub, 80f)
            text(rv, R.id.att_value, "${info.ourUsed}/${info.ourTotal}", 13f, c.text, 60f)
            text(rv, R.id.def_value, "${info.theirUsed}/${info.theirTotal}", 13f, c.text, 60f)
            rv.setImageViewBitmap(R.id.att_bar, WarWidgetBars.bar(if (info.ourTotal > 0) info.ourUsed.toFloat() / info.ourTotal else 0f, if (m) c.text else c.accent, c.track))
            rv.setImageViewBitmap(R.id.def_bar, WarWidgetBars.bar(if (info.theirTotal > 0) info.theirUsed.toFloat() / info.theirTotal else 0f, c.sub, c.track))
            if (!m) {
                rv.setImageViewResource(R.id.att_icon, R.drawable.game_sword); rv.setViewVisibility(R.id.att_icon, View.VISIBLE)
                rv.setImageViewResource(R.id.def_icon, R.drawable.game_shield); rv.setViewVisibility(R.id.def_icon, View.VISIBLE)
            }
            out += rv
        }
        // The player's own attacks in one row, one tile each, in the order they were made.
        if (info.hasMe) row(R.layout.widget_war_i_attack, R.layout.widget_war_m_attack).also { rv ->
            val left = if (battle) info.myLeft else 0
            val title = when {
                left == 1 -> ctx.getString(R.string.war_widget_left_one)
                left > 1 -> ctx.getString(R.string.war_widget_left_many, left)
                else -> ""
            }
            text(rv, R.id.a_title, ctx.getString(R.string.war_widget_your_attacks), 11f, c.sub, 120f)
            text(rv, R.id.a_left, title, 11f, c.accent, 120f)
            val tiles = listOf(
                listOf(R.id.a1_tile, R.id.a1_label, R.id.a1_vals, R.id.a1_stars, R.id.a1_pct, R.id.a1_none, R.id.a1_icon),
                listOf(R.id.a2_tile, R.id.a2_label, R.id.a2_vals, R.id.a2_stars, R.id.a2_pct, R.id.a2_none, R.id.a2_icon),
            )
            for ((i, ids) in tiles.withIndex()) {
                val tileId = ids[0]; val labelId = ids[1]; val valsId = ids[2]; val starsId = ids[3]; val pctId = ids[4]; val noneId = ids[5]; val iconId = ids[6]
                if (i >= info.myAllowed) {
                    rv.setViewVisibility(tileId, View.GONE)
                    if (i == 1) rv.setViewVisibility(R.id.a_gap, View.GONE)
                    continue
                }
                tile(rv, tileId)
                val line = info.myAttacks.getOrNull(i)
                val target = line?.defender.orEmpty()
                // "Attack 1 vs Name": who the attack was on.
                text(rv, labelId, ctx.getString(R.string.war_widget_attack_n, i + 1) + (if (target.isBlank()) "" else " " + ctx.getString(R.string.war_vs) + " " + target), 10f, c.sub, 118f)
                if (line != null) {
                    rv.setViewVisibility(noneId, View.GONE); rv.setViewVisibility(imgOf(noneId), View.GONE)
                    rv.setViewVisibility(valsId, View.VISIBLE)
                    text(rv, starsId, if (m) "${line.stars}*" else "${line.stars}", 14f, c.text, 30f)
                    text(rv, pctId, "${line.percent}%", 14f, if (line.percent >= 100) c.accent else c.text, 50f)
                    if (!m) rv.setImageViewResource(iconId, if (line.stars > 0) R.drawable.game_war_star else R.drawable.game_no_star)
                } else {
                    rv.setViewVisibility(valsId, View.GONE)
                    text(rv, noneId, ctx.getString(if (war.state == "preparation") R.string.war_widget_not_open else R.string.war_widget_not_used), 11f, c.sub, 110f)
                }
            }
            out += rv
        }
        // The rest of the war's attacks, newest first.
        val log = if (info.hasMe) info.others else info.history
        if (log.isNotEmpty()) {
            label(ctx.getString(if (info.hasMe) R.string.war_widget_others else R.string.war_widget_attacks))
            for (line in log) row(R.layout.widget_war_i_log, R.layout.widget_war_m_log).also { rv ->
                val name = if (line.defender.isBlank()) line.attacker else line.attacker + " " + ctx.getString(R.string.war_vs) + " " + line.defender
                text(rv, R.id.l_text, name, 10f, if (line.ours) c.text else c.sub, s.maxW - 90f)
                if (m) text(rv, R.id.l_pct, "${line.stars}* ${line.percent}%", 11f, if (line.percent >= 100) c.accent else c.sub, 70f)
                else {
                    tile(rv, R.id.l_row)
                    // A sword is our attack; a shield is an attack on us.
                    rv.setImageViewResource(R.id.l_icon, if (line.ours) R.drawable.game_sword else R.drawable.game_shield)
                    for ((n, sid) in listOf(R.id.l_s1, R.id.l_s2, R.id.l_s3).withIndex()) {
                        rv.setImageViewResource(sid, if (n < line.stars) R.drawable.game_war_star else R.drawable.game_no_star)
                    }
                    text(rv, R.id.l_pct, "${line.percent}%", 11f, if (line.percent >= 100) c.accent else c.text, 34f)
                }
                out += rv
            }
        }
        // Clan mates with attacks left: the full list, since the widget scrolls.
        if (battle && info.unused.isNotEmpty()) {
            label(ctx.getString(R.string.war_widget_still_to_attack))
            val rv = row(R.layout.widget_war_i_text, R.layout.widget_war_m_text)
            val names = info.unused.joinToString(", ")
            rv.setTextViewText(R.id.t, if (m) names.uppercase() else names)
            rv.setTextColor(R.id.t, c.sub)
            out += rv
        }
        return out
    }

    /** The id of the picture that goes with a text view: every text in the war layouts has its own `<name>_img`. */
    private fun imgOf(id: Int): Int = imgIds[id] ?: id

    private val imgIds: Map<Int, Int> = mapOf(
        R.id.score to R.id.score_img, R.id.score_a to R.id.score_a_img, R.id.score_b to R.id.score_b_img, R.id.sub to R.id.sub_img,
        R.id.end to R.id.end_img, R.id.att_label to R.id.att_label_img, R.id.def_label to R.id.def_label_img,
        R.id.att_value to R.id.att_value_img, R.id.def_value to R.id.def_value_img, R.id.a_title to R.id.a_title_img, R.id.a_left to R.id.a_left_img,
        R.id.a1_label to R.id.a1_label_img, R.id.a1_stars to R.id.a1_stars_img, R.id.a1_pct to R.id.a1_pct_img, R.id.a1_none to R.id.a1_none_img,
        R.id.a2_label to R.id.a2_label_img, R.id.a2_stars to R.id.a2_stars_img, R.id.a2_pct to R.id.a2_pct_img, R.id.a2_none to R.id.a2_none_img,
        R.id.lbl to R.id.lbl_img,
        R.id.l_text to R.id.l_text_img, R.id.l_pct to R.id.l_pct_img,
    )

    private fun openApp(context: Context): PendingIntent {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, com.killersparrow1.clashtrackers.MainActivity::class.java)
        return PendingIntent.getActivity(context, 13, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class WarWidgetConfigActivity : RoadWidgetConfigActivity() {
    override val titleRes: Int = R.string.war_widget_name
    override val chooseStyle = true
    override suspend fun redraw(context: Context) { WarWidgetUpdater.updateAll(context) }
}
