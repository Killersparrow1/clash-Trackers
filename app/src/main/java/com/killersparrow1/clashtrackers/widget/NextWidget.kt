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
    /** Most accounts one Multi widget lists. */
    private const val MAX_MULTI = 4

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
                val repo = com.killersparrow1.clashtrackers.data.StateRepository(app)
                val minimal = repo.getWidgetStyle(id) == com.killersparrow1.clashtrackers.data.StateRepository.WIDGET_STYLE_MINIMAL
                val accounts = if (NextWidgetSources.getAll(app, id)) repo.accounts.first().take(MAX_MULTI) else emptyList()
                if (accounts.size > 1) {
                    // Multi: one row per account with that account's next job.
                    val entries = accounts.map { acct ->
                        val m = WidgetUpdater.modelFor(app, id, acct.tag).first
                        Triple(acct.displayName, m, nextRow(m, sources))
                    }
                    manager.updateAppWidget(id, if (minimal) renderMultiMinimal(app, entries) else renderMulti(app, renderer, entries))
                } else {
                    val model = WidgetUpdater.modelFor(app, id).first
                    val row = nextRow(model, sources)
                    manager.updateAppWidget(id, if (minimal) renderMinimal(app, model, row) else render(app, renderer, model, row))
                }
            }
        }
        return ids.size
    }

    private fun render(context: Context, renderer: WidgetRenderer, model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?): RemoteViews {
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
            val name = model.playerName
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
        val title = row.label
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
    private fun renderMinimal(context: Context, model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?): RemoteViews {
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
            val name = model.playerName.uppercase()
            rv.setTextViewText(R.id.title, name)
            WidgetTextImage.applyDoto(ctx, rv, R.id.title, R.id.title_img, name, 12f, grey, 220f)
            rv.setTextViewText(R.id.at, "")
            rv.setViewVisibility(R.id.at_img, View.GONE)
            return rv
        }
        rv.setViewVisibility(R.id.text, View.GONE)
        rv.setViewVisibility(R.id.text_img, View.GONE)
        rv.setViewVisibility(R.id.chrono, View.VISIBLE)
        val label = row.label.uppercase()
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

    private fun endsText(ctx: Context, finishAt: Long, upper: Boolean = false): String {
        val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withZone(ZoneId.systemDefault())
            .withLocale(ctx.resources.configuration.locales[0])
        return ctx.getString(R.string.next_widget_ends, fmt.format(Instant.ofEpochSecond(finishAt))).let { if (upper) it.uppercase() else it }
    }

    /** Multi: one row per account (its name, then its next job, the countdown and when it ends). */
    private fun renderMulti(
        context: Context, renderer: WidgetRenderer,
        entries: List<Triple<String, com.killersparrow1.clashtrackers.core.WidgetModel, WidgetRow?>>,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(entries.first().second.widgetTheme)
        val rv = RemoteViews(context.packageName, R.layout.widget_next_multi)
        rv.setInt(R.id.panel, "setBackgroundResource", t.panel)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.removeAllViews(R.id.rows)
        val nowMs = System.currentTimeMillis()
        val density = context.resources.displayMetrics.density
        for ((name, model, row) in entries) {
            val r = RemoteViews(context.packageName, R.layout.widget_next_multi_row)
            r.setTextColor(R.id.title, t.text)
            r.setTextColor(R.id.chrono, t.text)
            r.setTextColor(R.id.text, t.text)
            r.setTextColor(R.id.at, t.sub)
            val segment = row?.finishAt?.let { com.killersparrow1.clashtrackers.core.Countdown.segment(it, nowMs, model.text.day) }
            if (row == null || segment == null) {
                r.setViewVisibility(R.id.chrono, View.GONE)
                r.setViewVisibility(R.id.text, View.VISIBLE)
                r.setViewVisibility(R.id.icon, View.INVISIBLE)
                val empty = ctx.getString(R.string.next_widget_empty)
                r.setTextViewText(R.id.text, empty)
                WidgetTextImage.apply(context, r, R.id.text, R.id.text_img, listOf(WidgetTextImage.Part(empty, 16f, t.text)), maxWidthDp = 200f)
                r.setTextViewText(R.id.title, name)
                WidgetTextImage.apply(context, r, R.id.title, R.id.title_img, listOf(WidgetTextImage.Part(name, 12f, t.text)), maxWidthDp = 200f)
                r.setTextViewText(R.id.at, "")
                r.setViewVisibility(R.id.at_img, View.GONE)
            } else {
                val icon = row.iconIds.firstNotNullOfOrNull { WidgetIcons.get(context).bitmapForLevel(it, row.iconLevel, (32 * density).toInt() * 2) }
                if (icon != null) { r.setViewVisibility(R.id.icon, View.VISIBLE); r.setImageViewBitmap(R.id.icon, icon) } else r.setViewVisibility(R.id.icon, View.INVISIBLE)
                r.setViewVisibility(R.id.text, View.GONE)
                r.setViewVisibility(R.id.text_img, View.GONE)
                r.setViewVisibility(R.id.chrono, View.VISIBLE)
                val title = "$name - ${row.label}"
                r.setTextViewText(R.id.title, title)
                WidgetTextImage.apply(context, r, R.id.title, R.id.title_img, listOf(WidgetTextImage.Part(title, 12f, t.text)), maxWidthDp = 200f)
                r.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + segment.chronometerMs, segment.format, true)
                r.setChronometerCountDown(R.id.chrono, true)
                val ends = endsText(ctx, row.finishAt!!)
                r.setTextViewText(R.id.at, ends)
                WidgetTextImage.apply(context, r, R.id.at, R.id.at_img, listOf(WidgetTextImage.Part(ends, 10f, t.sub)), maxWidthDp = 120f, shadow = false)
            }
            rv.addView(R.id.rows, r)
        }
        return rv
    }

    /** Multi in the minimal style: black card, dot-matrix type, one row per account. */
    private fun renderMultiMinimal(
        context: Context,
        entries: List<Triple<String, com.killersparrow1.clashtrackers.core.WidgetModel, WidgetRow?>>,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_next_multi_minimal)
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        rv.removeAllViews(R.id.rows)
        val grey = 0xFF8A8A8A.toInt(); val red = 0xFFD71921.toInt()
        val nowMs = System.currentTimeMillis()
        for ((name, model, row) in entries) {
            val r = RemoteViews(context.packageName, R.layout.widget_next_multi_row_minimal)
            val segment = row?.finishAt?.let { com.killersparrow1.clashtrackers.core.Countdown.segment(it, nowMs, model.text.day) }
            if (row == null || segment == null) {
                r.setViewVisibility(R.id.chrono, View.GONE)
                r.setViewVisibility(R.id.text, View.VISIBLE)
                val empty = ctx.getString(R.string.next_widget_empty).uppercase()
                r.setTextViewText(R.id.text, empty)
                WidgetTextImage.applyDoto(ctx, r, R.id.text, R.id.text_img, empty, 14f, red, 200f)
                val who = name.uppercase()
                r.setTextViewText(R.id.title, who)
                WidgetTextImage.applyDoto(ctx, r, R.id.title, R.id.title_img, who, 11f, grey, 200f)
                r.setTextViewText(R.id.at, "")
                r.setViewVisibility(R.id.at_img, View.GONE)
            } else {
                r.setViewVisibility(R.id.text, View.GONE)
                r.setViewVisibility(R.id.text_img, View.GONE)
                r.setViewVisibility(R.id.chrono, View.VISIBLE)
                val title = "$name - ${row.label}".uppercase()
                r.setTextViewText(R.id.title, title)
                WidgetTextImage.applyDoto(ctx, r, R.id.title, R.id.title_img, title, 11f, grey, 200f)
                r.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + segment.chronometerMs, segment.format, true)
                r.setChronometerCountDown(R.id.chrono, true)
                val ends = endsText(ctx, row.finishAt!!, upper = true)
                r.setTextViewText(R.id.at, ends)
                WidgetTextImage.applyDoto(ctx, r, R.id.at, R.id.at_img, ends, 10f, red, 120f)
            }
            rv.addView(R.id.rows, r)
        }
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
