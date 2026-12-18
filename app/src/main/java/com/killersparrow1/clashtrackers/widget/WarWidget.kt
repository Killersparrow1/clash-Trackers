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
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
import android.widget.RemoteViews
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
 * The clan war widget: both clans' stars, the time left and when the war ends, your own attacks, the latest attacks
 * of the war, who still has attacks left and how many attacks each clan has used. It draws from what the online
 * refresh last saved; the Sync pill asks the game servers again (war, your profile and the clan).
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

/** How much of the widget fits at a given height. */
internal data class WarLayout(val detail: Boolean, val attackBars: Boolean, val historyRows: Int, val unused: Boolean, val footer: Boolean)

private class HistRow(val row: Int, val icon: Int, val text: Int, val textImg: Int, val s1: Int, val s2: Int, val s3: Int, val pct: Int, val pctImg: Int)

object WarWidgetUpdater {
    const val ACTION_REFRESH = "com.killersparrow1.clashtrackers.WAR_WIDGET_REFRESH"

    @Volatile private var syncing = false
    @Volatile private var lastFailed = false

    private val HIST = listOf(
        HistRow(R.id.h1_row, R.id.h1_icon, R.id.h1_text, R.id.h1_text_img, R.id.h1_s1, R.id.h1_s2, R.id.h1_s3, R.id.h1_pct, R.id.h1_pct_img),
        HistRow(R.id.h2_row, R.id.h2_icon, R.id.h2_text, R.id.h2_text_img, R.id.h2_s1, R.id.h2_s2, R.id.h2_s3, R.id.h2_pct, R.id.h2_pct_img),
        HistRow(R.id.h3_row, R.id.h3_icon, R.id.h3_text, R.id.h3_text_img, R.id.h3_s1, R.id.h3_s2, R.id.h3_s3, R.id.h3_pct, R.id.h3_pct_img),
        HistRow(R.id.h4_row, R.id.h4_icon, R.id.h4_text, R.id.h4_text_img, R.id.h4_s1, R.id.h4_s2, R.id.h4_s3, R.id.h4_pct, R.id.h4_pct_img),
        HistRow(R.id.h5_row, R.id.h5_icon, R.id.h5_text, R.id.h5_text_img, R.id.h5_s1, R.id.h5_s2, R.id.h5_s3, R.id.h5_pct, R.id.h5_pct_img),
        HistRow(R.id.h6_row, R.id.h6_icon, R.id.h6_text, R.id.h6_text_img, R.id.h6_s1, R.id.h6_s2, R.id.h6_s3, R.id.h6_pct, R.id.h6_pct_img),
    )

    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, WarWidgetReceiver::class.java))

    /** What fits in [heightDp]: a short widget shows the score and time, taller ones add more, up to six attacks. */
    internal fun layoutFor(heightDp: Int): WarLayout {
        val h = if (heightDp <= 0) 260 else heightDp
        return WarLayout(
            detail = h >= 130,
            attackBars = h >= 205,
            historyRows = if (h < 205) 0 else ((h - 205) / 26).coerceIn(0, 6),
            unused = h >= 240,
            footer = h >= 205,
        )
    }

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
        OnlineData.load(app)
        val manager = AppWidgetManager.getInstance(app)
        val renderer = WidgetRenderer(app)
        val war = OnlineData.war?.takeIf { OnlineKeyStore.enabled(app) && it.state != "notInWar" }
        val info = war?.let { WarWidgetLogic.build(it, OnlineData.playerTag) }
        // The clans' badges come from the game servers and are saved on the phone after the first time.
        val badgeOurs = war?.clan?.badgeUrls?.let { com.killersparrow1.clashtrackers.ui.RemoteImage.load(app, it.small ?: it.medium) }
        val badgeTheirs = war?.opponent?.badgeUrls?.let { com.killersparrow1.clashtrackers.ui.RemoteImage.load(app, it.small ?: it.medium) }
        val savedAt = OnlineData.warSavedAt(app)
        val repo = com.killersparrow1.clashtrackers.data.StateRepository(app)
        for (id in ids) {
            runCatching {
                val model = WidgetUpdater.modelFor(app, id).first
                val minimal = repo.getWidgetStyle(id) == com.killersparrow1.clashtrackers.data.StateRepository.WIDGET_STYLE_MINIMAL
                val options = manager.getAppWidgetOptions(id)
                val layout = layoutFor(options.getInt(OPTION_APPWIDGET_MAX_HEIGHT, 0))
                val maxW = (options.getInt(OPTION_APPWIDGET_MIN_WIDTH, 250) - 24).coerceAtLeast(80).toFloat()
                val rv = if (minimal) renderMinimal(app, war, info, savedAt, layout, maxW)
                else render(app, renderer, model, war, info, badgeOurs, badgeTheirs, savedAt, layout, maxW)
                manager.updateAppWidget(id, rv)
            }
        }
        return ids.size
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

    private fun mineText(ctx: Context, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse, info: WarWidgetInfo): String = when {
        war.state == "preparation" -> ctx.getString(R.string.war_widget_mine_soon)
        info.myLeft > 0 && war.state == "inWar" -> ctx.getString(R.string.war_widget_mine_left, info.myLeft, info.myAllowed)
        else -> ctx.getString(R.string.war_widget_mine_done, info.myBestStars, info.myBestPercent)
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

    /** Shows the groups that fit the widget's height. */
    private fun setLevel(rv: RemoteViews, l: WarLayout, hasMine: Boolean, hasHistory: Boolean, hasUnused: Boolean, hasAttacks: Boolean) {
        fun vis(on: Boolean) = if (on) View.VISIBLE else View.GONE
        rv.setViewVisibility(R.id.group_detail, vis(l.detail))
        rv.setViewVisibility(R.id.group_mine, vis(l.detail && hasMine))
        rv.setViewVisibility(R.id.group_hist, vis(l.historyRows > 0 && hasHistory))
        rv.setViewVisibility(R.id.group_unused, vis(l.unused && hasUnused))
        rv.setViewVisibility(R.id.group_att, vis(l.attackBars && hasAttacks))
        rv.setViewVisibility(R.id.foot, vis(l.footer))
        rv.setViewVisibility(R.id.foot_img, vis(l.footer))
    }

    private fun setBars(rv: RemoteViews, info: WarWidgetInfo, ours: Int, theirs: Int, track: Int) {
        rv.setImageViewBitmap(R.id.star_bar, WarWidgetBars.bar(info.starShare, ours, track))
        rv.setImageViewBitmap(R.id.att_ours_bar, WarWidgetBars.bar(if (info.ourTotal > 0) info.ourUsed.toFloat() / info.ourTotal else 0f, ours, track))
        rv.setImageViewBitmap(R.id.att_theirs_bar, WarWidgetBars.bar(if (info.theirTotal > 0) info.theirUsed.toFloat() / info.theirTotal else 0f, theirs, track))
    }

    private fun syncLabel(ctx: Context) = ctx.getString(if (syncing) R.string.war_widget_syncing else R.string.widget_sync)

    private fun historyName(line: com.killersparrow1.clashtrackers.core.WarAttackLine, ctx: Context) =
        if (line.defender.isBlank()) line.attacker else line.attacker + " " + ctx.getString(R.string.war_vs) + " " + line.defender

    private fun render(
        context: Context,
        renderer: WidgetRenderer,
        model: com.killersparrow1.clashtrackers.core.WidgetModel,
        war: com.killersparrow1.clashtrackers.online.CurrentWarResponse?,
        info: WarWidgetInfo?,
        badgeOurs: android.graphics.Bitmap?,
        badgeTheirs: android.graphics.Bitmap?,
        savedAt: Long,
        layout: WarLayout,
        maxW: Float,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(model.widgetTheme)
        val rv = RemoteViews(context.packageName, R.layout.widget_war)
        rv.setInt(R.id.panel, "setBackgroundResource", t.panel)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.setInt(R.id.sync_button, "setBackgroundResource", t.syncButton)
        rv.setOnClickPendingIntent(R.id.sync_button, syncIntent(context))
        rv.setTextViewText(R.id.lbl_sync, syncLabel(ctx))
        rv.setTextColor(R.id.lbl_sync, t.syncText)
        rv.setTextColor(R.id.chrono, t.sub)
        fun text(id: Int, imgId: Int, value: String, sp: Float, color: Int, w: Float = maxW, sys: Boolean = false) = setText(ctx, rv, id, imgId, value, sp, color, w, false, sys)
        if (war == null || info == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            rv.setViewVisibility(R.id.badge_ours, View.GONE); rv.setViewVisibility(R.id.badge_theirs, View.GONE)
            setLevel(rv, layout, false, false, false, false)
            text(R.id.title, R.id.title_img, ctx.getString(R.string.war_widget_name), 16f, t.text, maxW - 90f)
            text(R.id.state, R.id.state_img, "", 10f, t.sub)
            text(R.id.score, R.id.score_img, ctx.getString(if (OnlineKeyStore.enabled(context)) R.string.war_widget_none else R.string.war_widget_off), 14f, t.text)
            text(R.id.sub, R.id.sub_img, "", 11f, t.sub)
            text(R.id.end, R.id.end_img, "", 11f, t.sub)
            text(R.id.foot, R.id.foot_img, "", 10f, t.sub)
            return rv
        }
        val ours = war.clan; val theirs = war.opponent
        text(R.id.title, R.id.title_img, ours?.name ?: ctx.getString(R.string.war_widget_name), 16f, t.text, maxW - 170f)
        text(R.id.state, R.id.state_img, stateTag(ctx, war).uppercase(), 10f, t.sub, 110f)
        text(R.id.score, R.id.score_img, "${ours?.stars ?: 0} - ${theirs?.stars ?: 0}", 24f, t.text, maxW - 80f)
        text(R.id.sub, R.id.sub_img, "${ours?.name ?: ""} vs ${theirs?.name ?: ""}", 11f, t.sub)
        for ((viewId, bmp) in listOf(R.id.badge_ours to badgeOurs, R.id.badge_theirs to badgeTheirs)) {
            if (bmp != null) { rv.setImageViewBitmap(viewId, bmp); rv.setViewVisibility(viewId, View.VISIBLE) } else rv.setViewVisibility(viewId, View.GONE)
        }
        setCountdown(rv, war)
        text(R.id.end, R.id.end_img, endText(ctx, war), 11f, t.sub, 150f, sys = true)

        val battle = war.state == "inWar"
        val hasMine = info.hasMe
        val hasAttacks = war.state != "preparation"
        val hasHistory = info.history.isNotEmpty()
        val hasUnused = battle && info.unused.isNotEmpty()
        setLevel(rv, layout, hasMine, hasHistory, hasUnused, hasAttacks)
        val faint = (t.sub and 0x00FFFFFF) or 0x55000000
        setBars(rv, info, t.gold, t.sub, faint)
        if (hasMine) {
            val showLeft = if (battle) info.myLeft else 0
            for ((i, id) in listOf(R.id.sword_1, R.id.sword_2).withIndex()) {
                rv.setViewVisibility(id, if (i < info.myAllowed) View.VISIBLE else View.GONE)
                rv.setInt(id, "setImageAlpha", if (i < showLeft) 255 else 70)
            }
            text(R.id.mine, R.id.mine_img, mineText(ctx, war, info), 12f, if (battle && info.myLeft > 0) t.gold else t.text, maxW - 60f, sys = true)
        }
        text(R.id.hist_title, R.id.hist_title_img, ctx.getString(R.string.war_widget_attacks).uppercase(), 10f, t.sub, sys = true)
        for ((i, h) in HIST.withIndex()) {
            val line = info.history.getOrNull(i)
            if (line == null || i >= layout.historyRows) { rv.setViewVisibility(h.row, View.GONE); continue }
            rv.setViewVisibility(h.row, View.VISIBLE)
            rv.setInt(h.row, "setBackgroundResource", t.rowSlot)
            // A sword in full colour is our attack; a dimmed one is an attack on us.
            rv.setInt(h.icon, "setImageAlpha", if (line.ours) 255 else 90)
            text(h.text, h.textImg, historyName(line, ctx), 11f, if (line.ours) t.text else t.sub, maxW - 120f)
            for ((n, sid) in listOf(h.s1, h.s2, h.s3).withIndex()) {
                rv.setImageViewResource(sid, if (n < line.stars) R.drawable.game_war_star else R.drawable.game_no_star)
            }
            text(h.pct, h.pctImg, "${line.percent}%", 11f, if (line.percent >= 100) t.gold else t.text, 38f, sys = true)
        }
        text(R.id.att_ours, R.id.att_ours_img, ctx.getString(R.string.war_widget_us) + " ${info.ourUsed}/${info.ourTotal}", 10f, t.sub, 86f, sys = true)
        text(R.id.att_theirs, R.id.att_theirs_img, ctx.getString(R.string.war_widget_them) + " ${info.theirUsed}/${info.theirTotal}", 10f, t.sub, 86f, sys = true)
        text(R.id.unused, R.id.unused_img, if (hasUnused) ctx.getString(R.string.war_widget_to_attack, WarWidgetLogic.unusedLine(info.unused)) else "", 11f, t.sub, sys = true)
        text(R.id.foot, R.id.foot_img, if (layout.footer) footText(ctx, savedAt) else "", 10f, t.sub, sys = true)
        return rv
    }

    /** Minimal style: black, white and red dot-matrix type, no pictures (it ignores the colour theme). */
    private fun renderMinimal(
        context: Context,
        war: com.killersparrow1.clashtrackers.online.CurrentWarResponse?,
        info: WarWidgetInfo?,
        savedAt: Long,
        layout: WarLayout,
        maxW: Float,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_war_minimal)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.setOnClickPendingIntent(R.id.sync_button, syncIntent(context))
        rv.setTextViewText(R.id.lbl_sync, syncLabel(ctx).uppercase())
        val white = 0xFFFFFFFF.toInt(); val grey = 0xFF8A8A8A.toInt(); val red = 0xFFD71921.toInt(); val dim = 0xFF3A3A3A.toInt()
        fun text(id: Int, imgId: Int, value: String, sp: Float, color: Int, w: Float = maxW) = setText(ctx, rv, id, imgId, value, sp, color, w, true)
        if (war == null || info == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            setLevel(rv, layout, false, false, false, false)
            text(R.id.title, R.id.title_img, ctx.getString(R.string.war_widget_name), 14f, white, maxW - 90f)
            text(R.id.state, R.id.state_img, "", 10f, grey)
            text(R.id.score, R.id.score_img, ctx.getString(if (OnlineKeyStore.enabled(context)) R.string.war_widget_none else R.string.war_widget_off), 14f, white)
            text(R.id.sub, R.id.sub_img, "", 11f, grey)
            text(R.id.end, R.id.end_img, "", 11f, grey)
            text(R.id.foot, R.id.foot_img, "", 10f, grey)
            return rv
        }
        text(R.id.title, R.id.title_img, war.clan?.name ?: ctx.getString(R.string.war_widget_name), 14f, white, maxW - 170f)
        text(R.id.state, R.id.state_img, stateTag(ctx, war), 10f, grey, 110f)
        text(R.id.score, R.id.score_img, "${war.clan?.stars ?: 0} - ${war.opponent?.stars ?: 0}", 30f, white)
        text(R.id.sub, R.id.sub_img, "${war.clan?.name ?: ""} vs ${war.opponent?.name ?: ""}", 11f, grey)
        setCountdown(rv, war)
        text(R.id.end, R.id.end_img, endText(ctx, war), 11f, grey, 150f)

        val battle = war.state == "inWar"
        val hasAttacks = war.state != "preparation"
        val hasHistory = info.history.isNotEmpty()
        val hasUnused = battle && info.unused.isNotEmpty()
        setLevel(rv, layout, info.hasMe, hasHistory, hasUnused, hasAttacks)
        setBars(rv, info, white, grey, dim)
        if (info.hasMe) text(R.id.mine, R.id.mine_img, mineText(ctx, war, info), 12f, if (battle && info.myLeft > 0) red else white)
        text(R.id.hist_title, R.id.hist_title_img, ctx.getString(R.string.war_widget_attacks), 10f, grey)
        for ((i, h) in HIST.withIndex()) {
            val line = info.history.getOrNull(i)
            if (line == null || i >= layout.historyRows) { rv.setViewVisibility(h.row, View.GONE); continue }
            rv.setViewVisibility(h.row, View.VISIBLE)
            text(h.text, h.textImg, historyName(line, ctx), 11f, if (line.ours) white else grey, maxW - 90f)
            text(h.pct, h.pctImg, "${line.stars}* ${line.percent}%", 11f, if (line.percent >= 100) red else grey, 70f)
        }
        text(R.id.att_ours, R.id.att_ours_img, ctx.getString(R.string.war_widget_us) + " ${info.ourUsed}/${info.ourTotal}", 10f, grey, 86f)
        text(R.id.att_theirs, R.id.att_theirs_img, ctx.getString(R.string.war_widget_them) + " ${info.theirUsed}/${info.theirTotal}", 10f, grey, 86f)
        text(R.id.unused, R.id.unused_img, if (hasUnused) ctx.getString(R.string.war_widget_to_attack, WarWidgetLogic.unusedLine(info.unused)) else "", 11f, grey)
        text(R.id.foot, R.id.foot_img, if (layout.footer) footText(ctx, savedAt) else "", 10f, grey)
        return rv
    }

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
