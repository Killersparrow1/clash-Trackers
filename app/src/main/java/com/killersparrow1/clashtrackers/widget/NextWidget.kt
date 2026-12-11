package com.killersparrow1.clashtrackers.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.RowKind
import com.killersparrow1.clashtrackers.core.WidgetRow
import com.killersparrow1.clashtrackers.locale.LanguageManager
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The "Next up" widget: only the job that finishes first for its account, with a countdown that ticks by itself and the
 * clock time it ends. When a job finishes, the finishing alarm runs [WidgetUpdater.updateAll], which redraws it with the
 * next one.
 */
class NextWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)

    private fun refresh(context: Context) {
        val pending = goAsync()
        scope.launch {
            try {
                NextWidgetUpdater.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

/** What a Next up widget may show: builders, Laboratory, Pet House, Builder Base. All are on by default; none selected means all. */
object NextWidgetSources {
    val KEYS = listOf("builders", "lab", "pets", "bb")
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("next_widget", Context.MODE_PRIVATE)
    fun get(c: Context, id: Int): Set<String> =
        prefs(c).getStringSet("sources_$id", null)?.filter { it in KEYS }?.toSet()?.takeIf { it.isNotEmpty() } ?: KEYS.toSet()
    fun set(c: Context, id: Int, sources: Set<String>) {
        prefs(c).edit().putStringSet("sources_$id", sources.filter { it in KEYS }.toSet()).apply()
    }
    /** Follow every registered account instead of one. */
    fun getAll(c: Context, id: Int): Boolean = prefs(c).getBoolean("all_$id", false)
    fun setAll(c: Context, id: Int, all: Boolean) { prefs(c).edit().putBoolean("all_$id", all).apply() }
}

object NextWidgetUpdater {
    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NextWidgetReceiver::class.java))

    /** The running job that ends first, or null when none is running. */
    internal fun nextRow(model: com.killersparrow1.clashtrackers.core.WidgetModel, sources: Set<String> = NextWidgetSources.KEYS.toSet()): WidgetRow? =
        buildList {
            if ("builders" in sources) addAll(model.builderRows)
            if ("lab" in sources) { add(model.labRow); addAll(model.extraLabRows) }
            if ("pets" in sources) add(model.petRow)
            if ("bb" in sources) { addAll(model.bbRows); model.starLabRow?.let { add(it) } }
        }
            .filter { it.kind == RowKind.RUNNING && it.finishAt != null }
            .minByOrNull { it.finishAt!! }

    /** Redraws every placed Next up widget; returns how many there are. */
    suspend fun updateAll(context: Context): Int {
        val app = context.applicationContext
        val ids = ids(app)
        if (ids.isEmpty()) return 0
        val manager = AppWidgetManager.getInstance(app)
        val renderer = WidgetRenderer(app)
        for (id in ids) {
            runCatching {
                val sources = NextWidgetSources.get(app, id)
                var model = WidgetUpdater.modelFor(app, id).first
                var row = nextRow(model, sources)
                var who: String? = null
                if (NextWidgetSources.getAll(app, id)) {
                    // The job that ends first across every account; the title says whose it is.
                    val accounts = com.killersparrow1.clashtrackers.data.StateRepository(app).accounts.first()
                    var best: Triple<com.killersparrow1.clashtrackers.core.WidgetModel, WidgetRow, String>? = null
                    for (acct in accounts) {
                        val m = WidgetUpdater.modelFor(app, id, acct.tag).first
                        val r = nextRow(m, sources) ?: continue
                        if (best == null || r.finishAt!! < best.second.finishAt!!) best = Triple(m, r, acct.displayName)
                    }
                    if (best != null) { model = best.first; row = best.second; who = best.third }
                    else who = app.getString(R.string.next_widget_all_accounts)
                }
                val minimal = com.killersparrow1.clashtrackers.data.StateRepository(app).getWidgetStyle(id) ==
                    com.killersparrow1.clashtrackers.data.StateRepository.WIDGET_STYLE_MINIMAL
                manager.updateAppWidget(id, if (minimal) renderMinimal(app, model, row, who) else render(app, renderer, model, row, who))
            }
        }
        return ids.size
    }

    private fun render(context: Context, renderer: WidgetRenderer, model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?, who: String? = null): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(model.widgetTheme)
        val rv = RemoteViews(context.packageName, R.layout.widget_next)
        rv.setInt(R.id.panel, "setBackgroundResource", t.panel)
        rv.setTextColor(R.id.title, t.text)
        rv.setTextColor(R.id.chrono, t.text)
        rv.setTextColor(R.id.text, t.text)
        rv.setTextColor(R.id.at, t.sub)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))

        val nowMs = System.currentTimeMillis()
        val segment = row?.finishAt?.let { com.killersparrow1.clashtrackers.core.Countdown.segment(it, nowMs, model.text.day) }
        if (row == null || segment == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            rv.setViewVisibility(R.id.text, View.VISIBLE)
            val empty = ctx.getString(R.string.next_widget_empty)
            rv.setTextViewText(R.id.text, empty)
            WidgetTextImage.apply(context, rv, R.id.text, R.id.text_img, listOf(WidgetTextImage.Part(empty, 22f, t.text)), maxWidthDp = 220f)
            val name = who ?: model.playerName
            rv.setTextViewText(R.id.title, name)
            WidgetTextImage.apply(context, rv, R.id.title, R.id.title_img, listOf(WidgetTextImage.Part(name, 13f, t.text)), maxWidthDp = 220f)
            rv.setTextViewText(R.id.at, "")
            rv.setViewVisibility(R.id.at_img, View.GONE)
            rv.setViewVisibility(R.id.icon, View.GONE)
            return rv
        }
        val density = context.resources.displayMetrics.density
        val icon = row.iconIds.firstNotNullOfOrNull { WidgetIcons.get(context).bitmapForLevel(it, row.iconLevel, (40 * density).toInt() * 2) }
        if (icon != null) {
            rv.setViewVisibility(R.id.icon, View.VISIBLE)
            rv.setImageViewBitmap(R.id.icon, icon)
        } else {
            rv.setViewVisibility(R.id.icon, View.GONE)
        }
        rv.setViewVisibility(R.id.text, View.GONE)
        rv.setViewVisibility(R.id.text_img, View.GONE)
        rv.setViewVisibility(R.id.chrono, View.VISIBLE)
        val title = if (who != null) "$who - ${row.label}" else row.label
        rv.setTextViewText(R.id.title, title)
        WidgetTextImage.apply(context, rv, R.id.title, R.id.title_img, listOf(WidgetTextImage.Part(title, 13f, t.text)), maxWidthDp = 220f)
        rv.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + segment.chronometerMs, segment.format, true)
        rv.setChronometerCountDown(R.id.chrono, true)
        val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withZone(ZoneId.systemDefault())
            .withLocale(ctx.resources.configuration.locales[0])
        val ends = ctx.getString(R.string.next_widget_ends, fmt.format(Instant.ofEpochSecond(row.finishAt!!)))
        rv.setTextViewText(R.id.at, ends)
        WidgetTextImage.apply(context, rv, R.id.at, R.id.at_img, listOf(WidgetTextImage.Part(ends, 11f, t.sub)), maxWidthDp = 220f, shadow = false)
        return rv
    }

    /** Minimal style: the same information in black, white and red dot-matrix type (it ignores the colour theme). */
    private fun renderMinimal(context: Context, model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?, who: String? = null): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_next_minimal)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        val white = 0xFFFFFFFF.toInt(); val grey = 0xFF8A8A8A.toInt(); val red = 0xFFD71921.toInt()
        val nowMs = System.currentTimeMillis()
        val segment = row?.finishAt?.let { com.killersparrow1.clashtrackers.core.Countdown.segment(it, nowMs, model.text.day) }
        if (row == null || segment == null) {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            rv.setViewVisibility(R.id.text, View.VISIBLE)
            val empty = ctx.getString(R.string.next_widget_empty).uppercase()
            rv.setTextViewText(R.id.text, empty)
            WidgetTextImage.applyDoto(ctx, rv, R.id.text, R.id.text_img, empty, 18f, red, 220f)
            val name = (who ?: model.playerName).uppercase()
            rv.setTextViewText(R.id.title, name)
            WidgetTextImage.applyDoto(ctx, rv, R.id.title, R.id.title_img, name, 12f, grey, 220f)
            rv.setTextViewText(R.id.at, "")
            rv.setViewVisibility(R.id.at_img, View.GONE)
            return rv
        }
        rv.setViewVisibility(R.id.text, View.GONE)
        rv.setViewVisibility(R.id.text_img, View.GONE)
        rv.setViewVisibility(R.id.chrono, View.VISIBLE)
        val label = (if (who != null) "$who - ${row.label}" else row.label).uppercase()
        rv.setTextViewText(R.id.title, label)
        WidgetTextImage.applyDoto(ctx, rv, R.id.title, R.id.title_img, label, 12f, grey, 220f)
        rv.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + segment.chronometerMs, segment.format, true)
        rv.setChronometerCountDown(R.id.chrono, true)
        val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withZone(ZoneId.systemDefault())
            .withLocale(ctx.resources.configuration.locales[0])
        val ends = ctx.getString(R.string.next_widget_ends, fmt.format(Instant.ofEpochSecond(row.finishAt!!))).uppercase()
        rv.setTextViewText(R.id.at, ends)
        WidgetTextImage.applyDoto(ctx, rv, R.id.at, R.id.at_img, ends, 11f, red, 220f)
        return rv
    }

    private fun openApp(context: Context): PendingIntent {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, com.killersparrow1.clashtrackers.MainActivity::class.java)
        return PendingIntent.getActivity(context, 12, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

/** Setup screen for Next up: the same account and theme choices as Road to max. */
class NextWidgetConfigActivity : RoadWidgetConfigActivity() {
    override val titleRes: Int = R.string.next_widget_name
    override val chooseStyle = true
    override val chooseSources = true
    override suspend fun redraw(context: Context) { NextWidgetUpdater.updateAll(context) }
    override fun loadSources(id: Int) = NextWidgetSources.get(this, id)
    override fun saveSources(id: Int, sources: Set<String>) = NextWidgetSources.set(this, id, sources)
    override val chooseAll = true
    override fun loadAll(id: Int) = NextWidgetSources.getAll(this, id)
    override fun saveAll(id: Int, all: Boolean) = NextWidgetSources.setAll(this, id, all)
}
