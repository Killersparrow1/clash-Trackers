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
                manager.updateAppWidget(id, if (minimal) renderMinimal(app, player, leagueName, th) else render(app, renderer, id, model.widgetTheme, player, leagueName, badge, th))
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
        player: com.killersparrow1.clashtrackers.online.PlayerResponse?, leagueName: String?, badge: android.graphics.Bitmap?, th: android.graphics.Bitmap?,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(theme)
        val rv = RemoteViews(context.packageName, R.layout.widget_ranked)
        WidgetGlass.panel(context, rv, appWidgetId, t.panel)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        val (title, score, sub) = lines(ctx, player, leagueName)
        fun text(textId: Int, imgId: Int, value: String, sp: Float, color: Int) {
            rv.setTextViewText(textId, value)
            WidgetTextImage.apply(context, rv, textId, imgId, listOf(WidgetTextImage.Part(value, sp, color)), maxWidthDp = 180f)
        }
        text(R.id.title, R.id.title_img, title, 12f, t.sub)
        text(R.id.score, R.id.score_img, score, 26f, t.text)
        text(R.id.sub, R.id.sub_img, sub, 11f, t.sub)
        if (badge != null) { rv.setImageViewBitmap(R.id.badge, badge); rv.setViewVisibility(R.id.badge, View.VISIBLE) } else rv.setViewVisibility(R.id.badge, View.GONE)
        showTownHall(rv, th)
        return rv
    }

    /** Minimal style: black, white and red dot-matrix type, no pictures. */
    private fun renderMinimal(context: Context, player: com.killersparrow1.clashtrackers.online.PlayerResponse?, leagueName: String?, th: android.graphics.Bitmap?): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_ranked_minimal)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        val (title, score, sub) = lines(ctx, player, leagueName)
        fun text(textId: Int, imgId: Int, value: String, sp: Float, color: Int) {
            val v = value.uppercase()
            rv.setTextViewText(textId, v)
            WidgetTextImage.applyDoto(ctx, rv, textId, imgId, v, sp, color, 220f)
        }
        text(R.id.title, R.id.title_img, title, 12f, 0xFF8A8A8A.toInt())
        text(R.id.score, R.id.score_img, score, 34f, 0xFFFFFFFF.toInt())
        text(R.id.sub, R.id.sub_img, sub, 11f, 0xFFD71921.toInt())
        showTownHall(rv, th)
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
