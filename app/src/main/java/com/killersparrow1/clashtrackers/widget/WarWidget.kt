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
import kotlinx.coroutines.launch

/**
 * The clan war widget: both clans' stars, the time left and when the war ends, your own attacks, how many attacks
 * each clan has used, and (in a tall widget) who still has attacks left. It draws from what the online refresh last
 * saved; the refresh button asks the game servers again.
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
                try {
                    val app = context.applicationContext
                    OnlineData.load(app)
                    if (OnlineKeyStore.enabled(app)) runCatching { OnlineData.refreshWar(app) }
                    WarWidgetUpdater.updateAll(app)
                } finally { pending.finish() }
            }
        } else {
            super.onReceive(context, intent)
        }
    }

    private companion object { val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

object WarWidgetUpdater {
    const val ACTION_REFRESH = "com.killersparrow1.clashtrackers.WAR_WIDGET_REFRESH"

    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, WarWidgetReceiver::class.java))

    /** How much fits: 0 = score and time only, 1 = plus your attacks and the clans' progress, 2 = plus who is left to attack. */
    internal fun level(heightDp: Int): Int = when {
        heightDp <= 0 -> 1
        heightDp < 120 -> 0
        heightDp < 210 -> 1
        else -> 2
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
                val lvl = level(options.getInt(OPTION_APPWIDGET_MAX_HEIGHT, 0))
                val maxW = (options.getInt(OPTION_APPWIDGET_MIN_WIDTH, 250) - 24).coerceAtLeast(80).toFloat()
                val rv = if (minimal) renderMinimal(app, war, info, savedAt, lvl, maxW)
                else render(app, renderer, model, war, info, badgeOurs, badgeTheirs, savedAt, lvl, maxW)
                manager.updateAppWidget(id, rv)
            }
        }
        return ids.size
    }

    private fun stateTitle(ctx: Context, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse): String {
        val state = ctx.getString(when (war.state) { "preparation" -> R.string.war_preparation; "inWar" -> R.string.war_battle; else -> R.string.war_ended })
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

    private fun updatedText(ctx: Context, savedAt: Long): String =
        if (savedAt <= 0L) "" else ctx.getString(R.string.war_widget_updated, DateFormat.getTimeFormat(ctx).format(Date(savedAt)))

    private fun setText(ctx: Context, rv: RemoteViews, id: Int, imgId: Int, value: String, size: Float, color: Int, maxW: Float, minimal: Boolean) {
        if (value.isEmpty()) {
            rv.setViewVisibility(id, View.GONE); rv.setViewVisibility(imgId, View.GONE)
            return
        }
        val v = if (minimal) value.uppercase() else value
        rv.setViewVisibility(id, View.VISIBLE)
        rv.setTextViewText(id, v)
        rv.setTextColor(id, color)
        if (minimal) WidgetTextImage.applyDoto(ctx, rv, id, imgId, v, size, color, maxW)
        else WidgetTextImage.apply(ctx, rv, id, imgId, listOf(WidgetTextImage.Part(v, size, color)), maxW)
    }

    private fun refreshIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 14, Intent(context, WarWidgetReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Shows the groups that fit the widget's height. */
    private fun setLevel(rv: RemoteViews, lvl: Int, hasMine: Boolean, hasAttacks: Boolean, hasUnused: Boolean) {
        fun vis(on: Boolean) = if (on) View.VISIBLE else View.GONE
        rv.setViewVisibility(R.id.group_detail, vis(lvl >= 1))
        rv.setViewVisibility(R.id.group_mine, vis(lvl >= 1 && hasMine))
        rv.setViewVisibility(R.id.group_att, vis(lvl >= 1 && hasAttacks))
        rv.setViewVisibility(R.id.group_unused, vis(lvl >= 2 && hasUnused))
        rv.setViewVisibility(R.id.foot, vis(lvl >= 2))
        rv.setViewVisibility(R.id.foot_img, vis(lvl >= 2))
    }

    private fun setBars(
        rv: RemoteViews, info: WarWidgetInfo, ours: Int, theirs: Int, track: Int, starTrack: Int,
    ) {
        rv.setImageViewBitmap(R.id.star_bar, WarWidgetBars.bar(info.starShare, ours, starTrack))
        rv.setImageViewBitmap(R.id.att_ours_bar, WarWidgetBars.bar(if (info.ourTotal > 0) info.ourUsed.toFloat() / info.ourTotal else 0f, ours, track))
        rv.setImageViewBitmap(R.id.att_theirs_bar, WarWidgetBars.bar(if (info.theirTotal > 0) info.theirUsed.toFloat() / info.theirTotal else 0f, theirs, track))
    }

    private fun render(
        context: Context,
        renderer: WidgetRenderer,
        model: com.killersparrow1.clashtrackers.core.WidgetModel,
        war: com.killersparrow1.clashtrackers.online.CurrentWarResponse?,
        info: WarWidgetInfo?,
        badgeOurs: android.graphics.Bitmap?,
        badgeTheirs: android.graphics.Bitmap?,
        savedAt: Long,
        lvl: Int,
        maxW: Float,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(model.widgetTheme)
        val rv = RemoteViews(context.packageName, R.layout.widget_war)
        rv.setInt(R.id.panel, "setBackgroundResource", t.panel)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.setOnClickPendingIntent(R.id.refresh, refreshIntent(context))
        rv.setInt(R.id.refresh, "setColorFilter", t.sub)
        rv.setTextColor(R.id.chrono, t.sub)
        fun text(id: Int, imgId: Int, value: String, sp: Float, color: Int, w: Float = maxW) = setText(ctx, rv, id, imgId, value, sp, color, w, false)
        if (war == null || info == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            rv.setViewVisibility(R.id.badge_ours, View.GONE); rv.setViewVisibility(R.id.badge_theirs, View.GONE)
            setLevel(rv, 0, false, false, false)
            text(R.id.title, R.id.title_img, ctx.getString(R.string.war_widget_name), 13f, t.text)
            text(R.id.score, R.id.score_img, ctx.getString(if (OnlineKeyStore.enabled(context)) R.string.war_widget_none else R.string.war_widget_off), 14f, t.text)
            text(R.id.sub, R.id.sub_img, "", 11f, t.sub)
            text(R.id.end, R.id.end_img, "", 11f, t.sub)
            text(R.id.foot, R.id.foot_img, "", 10f, t.sub)
            return rv
        }
        val ours = war.clan; val theirs = war.opponent
        text(R.id.title, R.id.title_img, stateTitle(ctx, war), 13f, t.text, maxW - 56f)
        text(R.id.score, R.id.score_img, "${ours?.stars ?: 0} - ${theirs?.stars ?: 0}", 24f, t.text, maxW - 80f)
        text(R.id.sub, R.id.sub_img, "${ours?.name ?: ""} vs ${theirs?.name ?: ""}", 11f, t.sub)
        for ((viewId, bmp) in listOf(R.id.badge_ours to badgeOurs, R.id.badge_theirs to badgeTheirs)) {
            if (bmp != null) { rv.setImageViewBitmap(viewId, bmp); rv.setViewVisibility(viewId, View.VISIBLE) } else rv.setViewVisibility(viewId, View.GONE)
        }
        setCountdown(rv, war)
        text(R.id.end, R.id.end_img, endText(ctx, war), 11f, t.sub, 150f)

        val battle = war.state == "inWar"
        val hasMine = info.hasMe
        val hasAttacks = war.state != "preparation"
        val hasUnused = battle && info.unused.isNotEmpty()
        setLevel(rv, lvl, hasMine, hasAttacks, hasUnused)
        val faint = (t.sub and 0x00FFFFFF) or 0x55000000
        setBars(rv, info, t.gold, t.sub, faint, faint)
        if (hasMine) {
            val showLeft = if (battle) info.myLeft else 0
            for ((i, id) in listOf(R.id.sword_1, R.id.sword_2).withIndex()) {
                rv.setViewVisibility(id, if (i < info.myAllowed) View.VISIBLE else View.GONE)
                rv.setInt(id, "setImageAlpha", if (i < showLeft) 255 else 70)
            }
            text(R.id.mine, R.id.mine_img, mineText(ctx, war, info), 12f, if (battle && info.myLeft > 0) t.gold else t.text, maxW - 60f)
        }
        text(R.id.att_ours, R.id.att_ours_img, ctx.getString(R.string.war_widget_us) + " ${info.ourUsed}/${info.ourTotal}", 11f, t.sub, 60f)
        text(R.id.att_theirs, R.id.att_theirs_img, ctx.getString(R.string.war_widget_them) + " ${info.theirUsed}/${info.theirTotal}", 11f, t.sub, 60f)
        text(R.id.unused, R.id.unused_img, if (hasUnused) ctx.getString(R.string.war_widget_to_attack, WarWidgetLogic.unusedLine(info.unused)) else "", 11f, t.sub)
        text(R.id.foot, R.id.foot_img, if (lvl >= 2) updatedText(ctx, savedAt) else "", 10f, t.sub)
        return rv
    }

    /** Minimal style: black, white and red dot-matrix type, no pictures (it ignores the colour theme). */
    private fun renderMinimal(
        context: Context,
        war: com.killersparrow1.clashtrackers.online.CurrentWarResponse?,
        info: WarWidgetInfo?,
        savedAt: Long,
        lvl: Int,
        maxW: Float,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_war_minimal)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.setOnClickPendingIntent(R.id.refresh, refreshIntent(context))
        val white = 0xFFFFFFFF.toInt(); val grey = 0xFF8A8A8A.toInt(); val red = 0xFFD71921.toInt(); val dim = 0xFF3A3A3A.toInt()
        rv.setInt(R.id.refresh, "setColorFilter", grey)
        fun text(id: Int, imgId: Int, value: String, sp: Float, color: Int, w: Float = maxW) = setText(ctx, rv, id, imgId, value, sp, color, w, true)
        if (war == null || info == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            setLevel(rv, 0, false, false, false)
            text(R.id.title, R.id.title_img, ctx.getString(R.string.war_widget_name), 12f, grey)
            text(R.id.score, R.id.score_img, ctx.getString(if (OnlineKeyStore.enabled(context)) R.string.war_widget_none else R.string.war_widget_off), 14f, white)
            text(R.id.sub, R.id.sub_img, "", 11f, grey)
            text(R.id.end, R.id.end_img, "", 11f, grey)
            text(R.id.foot, R.id.foot_img, "", 10f, grey)
            return rv
        }
        text(R.id.title, R.id.title_img, stateTitle(ctx, war), 12f, grey, maxW - 40f)
        text(R.id.score, R.id.score_img, "${war.clan?.stars ?: 0} - ${war.opponent?.stars ?: 0}", 30f, white)
        text(R.id.sub, R.id.sub_img, "${war.clan?.name ?: ""} vs ${war.opponent?.name ?: ""}", 11f, grey)
        setCountdown(rv, war)
        text(R.id.end, R.id.end_img, endText(ctx, war), 11f, grey, 150f)

        val battle = war.state == "inWar"
        val hasMine = info.hasMe
        val hasAttacks = war.state != "preparation"
        val hasUnused = battle && info.unused.isNotEmpty()
        setLevel(rv, lvl, hasMine, hasAttacks, hasUnused)
        setBars(rv, info, white, grey, dim, dim)
        if (hasMine) text(R.id.mine, R.id.mine_img, mineText(ctx, war, info), 12f, if (battle && info.myLeft > 0) red else white)
        text(R.id.att_ours, R.id.att_ours_img, ctx.getString(R.string.war_widget_us) + " ${info.ourUsed}/${info.ourTotal}", 11f, grey, 60f)
        text(R.id.att_theirs, R.id.att_theirs_img, ctx.getString(R.string.war_widget_them) + " ${info.theirUsed}/${info.theirTotal}", 11f, grey, 60f)
        text(R.id.unused, R.id.unused_img, if (hasUnused) ctx.getString(R.string.war_widget_to_attack, WarWidgetLogic.unusedLine(info.unused)) else "", 11f, grey)
        text(R.id.foot, R.id.foot_img, if (lvl >= 2) updatedText(ctx, savedAt) else "", 10f, grey)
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
