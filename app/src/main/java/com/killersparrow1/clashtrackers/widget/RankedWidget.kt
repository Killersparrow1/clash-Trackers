package com.killersparrow1.clashtrackers.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.data.StateRepository
import com.killersparrow1.clashtrackers.locale.LanguageManager
import com.killersparrow1.clashtrackers.online.OnlineData
import com.killersparrow1.clashtrackers.online.OnlineKeyStore
import com.killersparrow1.clashtrackers.ui.RemoteImage
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The trophies widget: league badge, trophies, best trophies and war stars, from what the online refresh last saved. */
class RankedWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try { RankedWidgetUpdater.updateAll(context) } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    private companion object { val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

object RankedWidgetUpdater {
    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, RankedWidgetReceiver::class.java))

    suspend fun updateAll(context: Context): Int {
        val app = context.applicationContext
        val ids = ids(app)
        if (ids.isEmpty()) return 0
        OnlineData.load(app)
        val manager = AppWidgetManager.getInstance(app)
        val renderer = WidgetRenderer(app)
        val repo = StateRepository(app)
        val player = OnlineData.player?.takeIf { OnlineKeyStore.enabled(app) }
        val leagueName = player?.leagueTier?.name?.takeIf { it.isNotBlank() }
        val ck = leagueName?.lowercase()?.replace(Regex("[^a-z0-9]+"), "_")?.trim('_')?.let { "https://assets.clashk.ing/leagues/league-tier/$it.png" }
        val badge = RemoteImage.load(app, ck) ?: RemoteImage.load(app, player?.leagueTier?.iconUrls?.large ?: player?.leagueTier?.iconUrls?.small)
        val density = app.resources.displayMetrics.density
        val th = player?.townHallLevel?.takeIf { it > 0 }?.let { WidgetIcons.get(app).townHall(it, (44 * density).toInt() * 2) }
        for (id in ids) {
            runCatching {
                val model = WidgetUpdater.modelFor(app, id).first
                val minimal = repo.getWidgetStyle(id) == StateRepository.WIDGET_STYLE_MINIMAL
                // The text beside the badge and the Town Hall picture may use all the width that is left, so a long league name is not cut.
                val widthDp = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                val textDp = (widthDp - 24f - (if (minimal) 0f else 66f) - 52f).coerceAtLeast(100f)
                manager.updateAppWidget(id, if (minimal) renderMinimal(app, id, player, leagueName, th, textDp) else render(app, renderer, id, model.widgetTheme, player, leagueName, badge, th, textDp))
                manager.notifyAppWidgetViewDataChanged(id, R.id.log)
            }
        }
        return ids.size
    }

    private fun lines(ctx: Context, player: com.killersparrow1.clashtrackers.online.PlayerResponse?, leagueName: String?): Triple<String, String, String> {
        if (player == null) return Triple(ctx.getString(R.string.ranked_widget_name), ctx.getString(R.string.ranked_widget_off), "")
        // The Home Village is played in ranked leagues now, not for trophies: the league is the headline.
        val sub = ctx.getString(R.string.ranked_widget_sub_league, String.format(Locale.US, "%,d", player.warStars), String.format(Locale.US, "%,d", player.donations))
        return Triple(ctx.getString(R.string.ranked_widget_title), leagueName ?: ctx.getString(R.string.profile_no_league), sub)
    }

    private fun render(
        context: Context, renderer: WidgetRenderer, appWidgetId: Int, theme: String,
        player: com.killersparrow1.clashtrackers.online.PlayerResponse?, leagueName: String?, badge: android.graphics.Bitmap?, th: android.graphics.Bitmap?, textDp: Float,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(theme)
        val rv = RemoteViews(context.packageName, R.layout.widget_ranked)
        WidgetGlass.panel(context, rv, appWidgetId, t.panel)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        val (title, score, sub) = lines(ctx, player, leagueName)
        fun text(textId: Int, imgId: Int, value: String, sp: Float, color: Int) {
            rv.setTextViewText(textId, value)
            WidgetTextImage.apply(context, rv, textId, imgId, listOf(WidgetTextImage.Part(value, sp, color)), maxWidthDp = textDp)
        }
        text(R.id.title, R.id.title_img, title, 12f, t.sub)
        text(R.id.score, R.id.score_img, score, 26f, t.text)
        text(R.id.sub, R.id.sub_img, sub, 11f, t.sub)
        if (badge != null) { rv.setImageViewBitmap(R.id.badge, badge); rv.setViewVisibility(R.id.badge, View.VISIBLE) } else rv.setViewVisibility(R.id.badge, View.GONE)
        showTownHall(rv, th)
        battleLog(context, ctx, rv, appWidgetId, false, t.sub, 12f, textDp)
        return rv
    }

    /** The counts, the stars-lost line and the scrolling list of battles under the header. */
    private fun battleLog(context: Context, ctx: Context, rv: RemoteViews, appWidgetId: Int, minimal: Boolean, color: Int, sp: Float, textDp: Float) {
        val lineDp = textDp + (if (minimal) 0f else 66f) + 52f
        val log = OnlineData.battleLog
        val sum = RankedLogService.summary(log)
        fun line(textId: Int, imgId: Int, value: String) {
            val v = if (minimal) value.uppercase() else value
            rv.setTextViewText(textId, v)
            if (minimal) WidgetTextImage.applyDoto(ctx, rv, textId, imgId, v, sp - 1f, color, lineDp)
            else WidgetTextImage.apply(context, rv, textId, imgId, listOf(WidgetTextImage.Part(v, sp, color)), maxWidthDp = lineDp)
        }
        if (log.isEmpty()) {
            line(R.id.counts, R.id.counts_img, "")
            line(R.id.lost, R.id.lost_img, "")
            rv.setViewVisibility(R.id.log, View.GONE)
            rv.setViewVisibility(R.id.log_empty, View.VISIBLE)
            rv.setTextViewText(R.id.log_empty, ctx.getString(R.string.ranked_log_empty).let { if (minimal) it.uppercase() else it })
            return
        }
        line(R.id.counts, R.id.counts_img, ctx.getString(R.string.ranked_log_counts, sum.attacks, sum.defenses))
        line(R.id.lost, R.id.lost_img, ctx.getString(R.string.ranked_log_lost, sum.lost1, sum.lost2, sum.lost3))
        rv.setViewVisibility(R.id.log_empty, View.GONE)
        rv.setViewVisibility(R.id.log, View.VISIBLE)
        val intent = Intent(context, RankedLogService::class.java)
            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .putExtra(RankedLogService.EXTRA_MINIMAL, minimal)
            .putExtra(RankedLogService.EXTRA_COLOR, color)
        intent.data = android.net.Uri.parse(intent.toUri(Intent.URI_INTENT_SCHEME))
        rv.setRemoteAdapter(R.id.log, intent)
    }

    /** Minimal style: black, white and red dot-matrix type, no pictures. */
    private fun renderMinimal(context: Context, appWidgetId: Int, player: com.killersparrow1.clashtrackers.online.PlayerResponse?, leagueName: String?, th: android.graphics.Bitmap?, textDp: Float): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_ranked_minimal)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        val (title, score, sub) = lines(ctx, player, leagueName)
        fun text(textId: Int, imgId: Int, value: String, sp: Float, color: Int) {
            val v = value.uppercase()
            rv.setTextViewText(textId, v)
            WidgetTextImage.applyDoto(ctx, rv, textId, imgId, v, sp, color, textDp)
        }
        text(R.id.title, R.id.title_img, title, 12f, 0xFF8A8A8A.toInt())
        text(R.id.score, R.id.score_img, score, 34f, 0xFFFFFFFF.toInt())
        text(R.id.sub, R.id.sub_img, sub, 11f, 0xFFD71921.toInt())
        showTownHall(rv, th)
        battleLog(context, ctx, rv, appWidgetId, true, 0xFF8A8A8A.toInt(), 12f, textDp)
        return rv
    }

    private fun showTownHall(rv: RemoteViews, th: android.graphics.Bitmap?) {
        if (th != null) { rv.setImageViewBitmap(R.id.th, th); rv.setViewVisibility(R.id.th, View.VISIBLE) } else rv.setViewVisibility(R.id.th, View.GONE)
    }

    private fun openApp(context: Context): PendingIntent {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, com.killersparrow1.clashtrackers.MainActivity::class.java)
        return PendingIntent.getActivity(context, 14, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class RankedWidgetConfigActivity : RoadWidgetConfigActivity() {
    override val titleRes: Int = R.string.ranked_widget_name
    override val chooseStyle = true
    override suspend fun redraw(context: Context) { RankedWidgetUpdater.updateAll(context) }
}
