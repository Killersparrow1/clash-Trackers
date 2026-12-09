package com.killersparrow1.clashtrackers.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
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

/** The clan war widget: both clans' stars and the time left, from what the online refresh last saved. */
class WarWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try { WarWidgetUpdater.updateAll(context) } finally { pending.finish() }
        }
    }

    private companion object { val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

object WarWidgetUpdater {
    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, WarWidgetReceiver::class.java))

    suspend fun updateAll(context: Context): Int {
        val app = context.applicationContext
        val ids = ids(app)
        if (ids.isEmpty()) return 0
        OnlineData.load(app)
        val manager = AppWidgetManager.getInstance(app)
        val renderer = WidgetRenderer(app)
        val war = OnlineData.war?.takeIf { OnlineKeyStore.enabled(app) && it.state != "notInWar" }
        // The clans' badges come from the game servers and are saved on the phone after the first time.
        val badgeOurs = war?.clan?.badgeUrls?.let { com.killersparrow1.clashtrackers.ui.RemoteImage.load(app, it.small ?: it.medium) }
        val badgeTheirs = war?.opponent?.badgeUrls?.let { com.killersparrow1.clashtrackers.ui.RemoteImage.load(app, it.small ?: it.medium) }
        val repo = com.killersparrow1.clashtrackers.data.StateRepository(app)
        for (id in ids) {
            runCatching {
                val model = WidgetUpdater.modelFor(app, id).first
                val minimal = repo.getWidgetStyle(id) == com.killersparrow1.clashtrackers.data.StateRepository.WIDGET_STYLE_MINIMAL
                manager.updateAppWidget(
                    id,
                    if (minimal) renderMinimal(app, war) else render(app, renderer, model, war, badgeOurs, badgeTheirs),
                )
            }
        }
        return ids.size
    }

    private fun stateTitle(ctx: Context, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse): String {
        val state = ctx.getString(when (war.state) { "preparation" -> R.string.war_preparation; "inWar" -> R.string.war_battle; else -> R.string.war_ended })
        return if (war.cwl) ctx.getString(R.string.war_cwl_prefix) + " · " + state else state
    }

    private fun setCountdown(rv: RemoteViews, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse) {
        val until = when (war.state) { "preparation" -> CocApi.parseTime(war.startTime); "inWar" -> CocApi.parseTime(war.endTime); else -> null }
        val leftMs = until?.let { it * 1000 - System.currentTimeMillis() }
        if (leftMs != null && leftMs > 0) {
            rv.setViewVisibility(R.id.chrono, View.VISIBLE)
            rv.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + leftMs, null, true)
            rv.setChronometerCountDown(R.id.chrono, true)
        } else {
            rv.setViewVisibility(R.id.chrono, View.GONE)
        }
    }

    private fun render(
        context: Context,
        renderer: WidgetRenderer,
        model: com.killersparrow1.clashtrackers.core.WidgetModel,
        war: com.killersparrow1.clashtrackers.online.CurrentWarResponse?,
        badgeOurs: android.graphics.Bitmap?,
        badgeTheirs: android.graphics.Bitmap?,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(model.widgetTheme)
        val rv = RemoteViews(context.packageName, R.layout.widget_war)
        rv.setInt(R.id.panel, "setBackgroundResource", t.panel)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.setTextColor(R.id.title, t.text); rv.setTextColor(R.id.score, t.text); rv.setTextColor(R.id.chrono, t.sub); rv.setTextColor(R.id.sub, t.sub)
        fun text(textId: Int, imgId: Int, value: String, sp: Float, color: Int) {
            rv.setTextViewText(textId, value)
            WidgetTextImage.apply(context, rv, textId, imgId, listOf(WidgetTextImage.Part(value, sp, color)), maxWidthDp = 200f)
        }
        if (war == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            rv.setViewVisibility(R.id.badge_ours, View.GONE); rv.setViewVisibility(R.id.badge_theirs, View.GONE)
            text(R.id.title, R.id.title_img, ctx.getString(R.string.war_widget_name), 13f, t.text)
            text(R.id.score, R.id.score_img, ctx.getString(if (OnlineKeyStore.enabled(context)) R.string.war_widget_none else R.string.war_widget_off), 14f, t.text)
            rv.setTextViewText(R.id.sub, ""); rv.setViewVisibility(R.id.sub_img, View.GONE)
            return rv
        }
        val ours = war.clan; val theirs = war.opponent
        text(R.id.title, R.id.title_img, stateTitle(ctx, war), 13f, t.text)
        text(R.id.score, R.id.score_img, "${ours?.stars ?: 0} - ${theirs?.stars ?: 0}", 24f, t.text)
        text(R.id.sub, R.id.sub_img, "${ours?.name ?: ""} vs ${theirs?.name ?: ""}", 11f, t.sub)
        for ((viewId, bmp) in listOf(R.id.badge_ours to badgeOurs, R.id.badge_theirs to badgeTheirs)) {
            if (bmp != null) { rv.setImageViewBitmap(viewId, bmp); rv.setViewVisibility(viewId, View.VISIBLE) } else rv.setViewVisibility(viewId, View.GONE)
        }
        setCountdown(rv, war)
        return rv
    }

    /** Minimal style: black, white and red dot-matrix type, no pictures (it ignores the colour theme). */
    private fun renderMinimal(context: Context, war: com.killersparrow1.clashtrackers.online.CurrentWarResponse?): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_war_minimal)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        val white = 0xFFFFFFFF.toInt(); val grey = 0xFF8A8A8A.toInt()
        fun text(textId: Int, imgId: Int, value: String, sp: Float, color: Int) {
            val v = value.uppercase()
            rv.setTextViewText(textId, v)
            WidgetTextImage.applyDoto(ctx, rv, textId, imgId, v, sp, color, 220f)
        }
        if (war == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            text(R.id.title, R.id.title_img, ctx.getString(R.string.war_widget_name), 12f, grey)
            text(R.id.score, R.id.score_img, ctx.getString(if (OnlineKeyStore.enabled(context)) R.string.war_widget_none else R.string.war_widget_off), 14f, white)
            rv.setTextViewText(R.id.sub, ""); rv.setViewVisibility(R.id.sub_img, View.GONE)
            return rv
        }
        text(R.id.title, R.id.title_img, stateTitle(ctx, war), 12f, grey)
        text(R.id.score, R.id.score_img, "${war.clan?.stars ?: 0} - ${war.opponent?.stars ?: 0}", 30f, white)
        text(R.id.sub, R.id.sub_img, "${war.clan?.name ?: ""} vs ${war.opponent?.name ?: ""}", 11f, grey)
        setCountdown(rv, war)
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
