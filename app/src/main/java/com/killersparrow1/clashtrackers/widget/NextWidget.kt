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
import kotlin.math.roundToInt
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
/** The "Next up stack": one card per account, each showing that account's next job. Drawn by [NextWidgetUpdater]. */
class NextStackReceiver : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STEP) {
            // The previous / next button: move this widget to another account and redraw only it.
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
            NextStackPosition.step(context, id, intent.getIntExtra(EXTRA_DELTA, 1))
            val pending = goAsync()
            scope.launch { try { NextWidgetUpdater.updateStack(context, id) } finally { pending.finish() } }
            return
        }
        super.onReceive(context, intent)
    }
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

    companion object {
        const val ACTION_STEP = "com.killersparrow1.clashtrackers.NEXT_STACK_STEP"
        const val EXTRA_DELTA = "delta"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

/** Which account card each Next up stack shows. */
object NextStackPosition {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("next_widget", Context.MODE_PRIVATE)
    fun get(c: Context, id: Int): Int = prefs(c).getInt("stack_pos_$id", 0)
    fun set(c: Context, id: Int, pos: Int) { prefs(c).edit().putInt("stack_pos_$id", pos).apply() }
    fun step(c: Context, id: Int, delta: Int) = set(c, id, get(c, id) + delta)

    /** How the person switches account: arrows at the sides, or a tap on the card (next). */
    const val NAV_ARROWS = "arrows"
    const val NAV_CARD = "card"
    fun nav(c: Context, id: Int): String = when (val v = prefs(c).getString("stack_nav_$id", NAV_ARROWS)) {
        "sides" -> NAV_CARD // an earlier option that did the same as tapping the card
        NAV_CARD -> NAV_CARD
        else -> NAV_ARROWS
    }
    fun setNav(c: Context, id: Int, nav: String) { prefs(c).edit().putString("stack_nav_$id", nav).apply() }
}

object NextWidgetSources {
    val KEYS = listOf("builders", "lab", "pets", "bb")
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("next_widget", Context.MODE_PRIVATE)
    fun get(c: Context, id: Int): Set<String> =
        prefs(c).getStringSet("sources_$id", null)?.filter { it in KEYS }?.toSet()?.takeIf { it.isNotEmpty() } ?: KEYS.toSet()
    /** What one account of a Next up stack follows (falls back to everything). */
    fun getFor(c: Context, id: Int, tag: String): Set<String> =
        prefs(c).getStringSet("sources_${id}_$tag", null)?.filter { it in KEYS }?.toSet()?.takeIf { it.isNotEmpty() } ?: KEYS.toSet()
    fun setFor(c: Context, id: Int, tag: String, sources: Set<String>) {
        prefs(c).edit().putStringSet("sources_${id}_$tag", sources.filter { it in KEYS }.toSet()).apply()
    }
    fun set(c: Context, id: Int, sources: Set<String>) {
        prefs(c).edit().putStringSet("sources_$id", sources.filter { it in KEYS }.toSet()).apply()
    }
    /** The accounts a Next up stack shows, in order (empty = every account). */
    fun getStackAccounts(c: Context, id: Int): List<String> =
        prefs(c).getString("stack_accounts_$id", null)?.split(',')?.filter { it.isNotBlank() }.orEmpty()
    fun setStackAccounts(c: Context, id: Int, tags: List<String>) { prefs(c).edit().putString("stack_accounts_$id", tags.joinToString(",")).apply() }
    /** Follow every registered account instead of one. */
    fun getAll(c: Context, id: Int): Boolean = prefs(c).getBoolean("all_$id", false)
    fun setAll(c: Context, id: Int, all: Boolean) { prefs(c).edit().putBoolean("all_$id", all).apply() }
}

object NextWidgetUpdater {
    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NextWidgetReceiver::class.java))

    fun stackIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NextStackReceiver::class.java))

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

    /**
     * When the short countdown text ("1d 3h") of a Next up widget next changes, or null: with Live seconds countdown off the
     * widgets are redrawn then (the ticking clock needs no redraw). Read after [updateAll].
     */
    @Volatile var pendingEdge: Long? = null
        private set

    private fun noteEdge(row: WidgetRow?, live: Boolean) {
        if (live || row?.finishAt == null) return
        val nowMs = System.currentTimeMillis()
        val edge = com.killersparrow1.clashtrackers.core.WidgetSchedule.staticTextEdge(row.finishAt!!, nowMs / 1000)?.times(1000) ?: return
        pendingEdge = pendingEdge?.let { minOf(it, edge) } ?: edge
    }

    /**
     * The time left: with Live seconds countdown on, a ticking clock in the device font; off, the short text ("1d 3h") drawn
     * in the font chosen in Settings (so it looks right on every launcher). [dot] uses the dot-matrix font of the Minimal style.
     */
    private fun countdown(
        context: Context, r: RemoteViews, row: WidgetRow, segment: com.killersparrow1.clashtrackers.core.Countdown.Segment, live: Boolean,
        sizeDp: Float, color: Int, maxWidthDp: Float, dot: Boolean = false,
    ) {
        if (live) {
            r.setViewVisibility(R.id.text, View.GONE)
            r.setViewVisibility(R.id.text_img, View.GONE)
            r.setViewVisibility(R.id.chrono, View.VISIBLE)
            r.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + segment.chronometerMs, segment.format, true)
            r.setChronometerCountDown(R.id.chrono, true)
            return
        }
        r.setViewVisibility(R.id.chrono, View.GONE)
        r.setViewVisibility(R.id.text, View.VISIBLE)
        val text = if (dot) row.staticStatus.uppercase() else row.staticStatus
        r.setTextViewText(R.id.text, text)
        r.setTextColor(R.id.text, color)
        if (dot) WidgetTextImage.applyDoto(context, r, R.id.text, R.id.text_img, text, sizeDp, color, maxWidthDp)
        else WidgetTextImage.apply(context, r, R.id.text, R.id.text_img, listOf(WidgetTextImage.Part(text, sizeDp, color)), maxWidthDp = maxWidthDp)
    }

    /** Redraws every placed Next up widget; returns how many there are. */
    suspend fun updateAll(context: Context): Int {
        val app = context.applicationContext
        val ids = ids(app)
        val stackIds = stackIds(app)
        pendingEdge = null
        if (ids.isEmpty() && stackIds.isEmpty()) return 0
        val manager = AppWidgetManager.getInstance(app)
        val renderer = WidgetRenderer(app)
        for (id in stackIds) {
            runCatching {
                updateStack(app, id, renderer)
            }
        }
        for (id in ids) {
            runCatching {
                val multi = multiRows(app, id, renderer)
                if (multi != null) {
                    manager.updateAppWidget(id, multiShell(app, id, multi))
                    if (android.os.Build.VERSION.SDK_INT < 36) manager.notifyAppWidgetViewDataChanged(id, R.id.list)
                } else {
                    val sources = NextWidgetSources.get(app, id)
                    val repo = com.killersparrow1.clashtrackers.data.StateRepository(app)
                    val minimal = repo.getWidgetStyle(id) == com.killersparrow1.clashtrackers.data.StateRepository.WIDGET_STYLE_MINIMAL
                    val (model, live) = WidgetUpdater.modelFor(app, id)
                    val row = nextRow(model, sources)
                    noteEdge(row, live)
                    manager.updateAppWidget(id, if (minimal) renderMinimal(app, model, row, live) else render(app, renderer, id, model, row, live))
                }
            }
        }
        return ids.size + stackIds.size
    }

    /** Draws one Next up stack: the card of the account it is on, the dots and the previous / next buttons. */
    suspend fun updateStack(context: Context, id: Int, renderer: WidgetRenderer = WidgetRenderer(context.applicationContext)) {
        val app = context.applicationContext
        val multi = multiRows(app, id, renderer, stack = true) ?: return
        val n = multi.rows.size
        val pos = ((NextStackPosition.get(app, id) % n) + n) % n
        if (pos != NextStackPosition.get(app, id)) NextStackPosition.set(app, id, pos)
        val layout = if (multi.minimal) R.layout.widget_next_stack_minimal else R.layout.widget_next_stack
        val rv = RemoteViews(app.packageName, layout)
        val pal = renderer.palette(multi.theme)
        if (!multi.minimal) WidgetGlass.panel(app, rv, id, pal.panel)
        val on = if (multi.minimal) 0xFFD71921.toInt() else pal.text
        val off = (if (multi.minimal) 0xFF8A8A8A.toInt() else pal.text) and 0x00FFFFFF or (0x55 shl 24)
        val nav = NextStackPosition.nav(app, id).takeIf { n > 1 } ?: NextStackPosition.NAV_ARROWS
        val arrows = nav == NextStackPosition.NAV_ARROWS
        val arrowColor = if (multi.minimal) 0xFF8A8A8A.toInt() else pal.text
        rv.setTextColor(R.id.prev, arrowColor)
        rv.setTextColor(R.id.next, arrowColor)
        rv.removeAllViews(R.id.card_host)
        // Only the card (arrows mode) or the dots (tap modes) open the app, so a tap beside an arrow does not open it by accident.
        if (arrows) multi.rows[pos].setOnClickPendingIntent(R.id.row, openApp(app))
        rv.addView(R.id.card_host, multi.rows[pos])
        rv.removeAllViews(R.id.dots)
        val heightDp = AppWidgetManager.getInstance(app).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        rv.setViewVisibility(R.id.dots_row, if (heightDp == 0 || heightDp >= STACK_DOTS_MIN_DP) View.VISIBLE else View.GONE)
        if (n <= STACK_MAX_DOTS) {
            // A dot per account, up to a handful; more accounts show a counter instead so the row never gets crowded.
            rv.setViewVisibility(R.id.count, View.GONE)
            for (i in 0 until n) {
                val dot = RemoteViews(app.packageName, R.layout.widget_stack_dot)
                dot.setInt(R.id.dot, "setColorFilter", if (i == pos) on else off)
                rv.addView(R.id.dots, dot)
            }
        } else {
            rv.setViewVisibility(R.id.count, View.VISIBLE)
            rv.setTextViewText(R.id.count, "${pos + 1} / $n")
            rv.setTextColor(R.id.count, if (multi.minimal) 0xFF8A8A8A.toInt() else pal.text)
        }
        rv.setViewVisibility(R.id.prev, if (arrows && n > 1) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.next, if (arrows && n > 1) View.VISIBLE else View.GONE)
        rv.setOnClickPendingIntent(R.id.prev, stepIntent(app, id, -1))
        rv.setOnClickPendingIntent(R.id.next, stepIntent(app, id, 1))
        rv.setViewVisibility(R.id.zones, if (arrows) View.GONE else View.VISIBLE)
        // Tap the card: the next account.
        rv.setOnClickPendingIntent(R.id.zone_next, stepIntent(app, id, 1))
        rv.setOnClickPendingIntent(R.id.dots_row, openApp(app))
        AppWidgetManager.getInstance(app).updateAppWidget(id, rv)
    }

    private fun stepIntent(context: Context, id: Int, delta: Int): PendingIntent {
        val intent = Intent(context, NextStackReceiver::class.java).setAction(NextStackReceiver.ACTION_STEP)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(NextStackReceiver.EXTRA_DELTA, delta)
        return PendingIntent.getBroadcast(context, id * 2 + (if (delta < 0) 0 else 1) + 4000, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun render(context: Context, renderer: WidgetRenderer, appWidgetId: Int, model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?, live: Boolean = true): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(model.widgetTheme)
        val rv = RemoteViews(context.packageName, R.layout.widget_next)
        WidgetGlass.panel(context, rv, appWidgetId, t.panel)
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
        val title = row.label
        rv.setTextViewText(R.id.title, title)
        WidgetTextImage.apply(context, rv, R.id.title, R.id.title_img, listOf(WidgetTextImage.Part(title, 13f, t.text)), maxWidthDp = 220f)
        countdown(context, rv, row, segment, live, 22f, t.text, 220f)
        val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withZone(ZoneId.systemDefault())
            .withLocale(ctx.resources.configuration.locales[0])
        val ends = ctx.getString(R.string.next_widget_ends, fmt.format(Instant.ofEpochSecond(row.finishAt!!)))
        rv.setTextViewText(R.id.at, ends)
        WidgetTextImage.apply(context, rv, R.id.at, R.id.at_img, listOf(WidgetTextImage.Part(ends, 11f, t.sub)), maxWidthDp = 220f, shadow = false)
        return rv
    }

    /** Minimal style: the same information in black, white and red dot-matrix type (it ignores the colour theme). */
    private fun renderMinimal(context: Context, model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?, live: Boolean = true): RemoteViews {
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
        val label = row.label.uppercase()
        rv.setTextViewText(R.id.title, label)
        WidgetTextImage.applyDoto(ctx, rv, R.id.title, R.id.title_img, label, 12f, grey, 220f)
        countdown(context, rv, row, segment, live, 26f, white, 220f, dot = true)
        val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withZone(ZoneId.systemDefault())
            .withLocale(ctx.resources.configuration.locales[0])
        val ends = ctx.getString(R.string.next_widget_ends, fmt.format(Instant.ofEpochSecond(row.finishAt!!))).uppercase()
        rv.setTextViewText(R.id.at, ends)
        WidgetTextImage.applyDoto(ctx, rv, R.id.at, R.id.at_img, ends, 11f, red, 220f)
        return rv
    }

    /** The rows of a Multi widget, or null when the widget follows a single account (or only one account exists). */
    internal class Multi(val theme: String, val minimal: Boolean, val rows: List<RemoteViews>, val rowDp: Float = MULTI_ROW_DP)

    internal suspend fun multiRows(app: Context, id: Int, renderer: WidgetRenderer = WidgetRenderer(app), stack: Boolean = false): Multi? {
        if (!stack && !NextWidgetSources.getAll(app, id)) return null
        val repo = com.killersparrow1.clashtrackers.data.StateRepository(app)
        var accounts = repo.accounts.first()
        if (stack) {
            // Only the accounts chosen for this stack, in the chosen order.
            val chosen = NextWidgetSources.getStackAccounts(app, id)
            if (chosen.isNotEmpty()) accounts = chosen.mapNotNull { t -> accounts.firstOrNull { it.tag == t } }.ifEmpty { accounts }
        }
        if (accounts.size < (if (stack) 1 else 2)) return null
        val minimal = repo.getWidgetStyle(id) == com.killersparrow1.clashtrackers.data.StateRepository.WIDGET_STYLE_MINIMAL
        var live = true
        val entries = accounts.map { acct ->
            val (m, lv) = WidgetUpdater.modelFor(app, id, acct.tag)
            live = lv
            // A stack follows different things per account; a list widget follows the same for all.
            val row = nextRow(m, if (stack) NextWidgetSources.getFor(app, id, acct.tag) else NextWidgetSources.get(app, id))
            noteEdge(row, lv)
            Triple(acct.displayName, m, row)
        }
        // Rows share the widget's height when they fit; otherwise they keep a readable height and the list scrolls.
        val heightDp = AppWidgetManager.getInstance(app).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        // In a stack each card is one account and fills the widget; in a list the rows share the height.
        // The stack's card fills the widget minus its padding and the row of dots.
        val rowDp = if (stack) (if (heightDp > 0) (heightDp - 12f - (if (heightDp >= STACK_DOTS_MIN_DP) 9f else 0f)).coerceIn(STACK_CARD_MIN_DP, STACK_CARD_MAX_DP) else 56f)
        else if (heightDp > 0) ((heightDp - (if (minimal) 28f else 20f)) / entries.size).coerceIn(MULTI_ROW_DP, MULTI_ROW_MAX_DP) else MULTI_ROW_DP
        // From about four cells wide each row also shows when the job ends, as the single Next up widget does.
        val widthDp = AppWidgetManager.getInstance(app).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val showEnds = !stack && widthDp >= ENDS_MIN_WIDTH_DP
        val rows = entries.map { (name, m, row) ->
            if (minimal) multiRowMinimal(app, name, m, row, rowDp, stack, live) else multiRow(app, renderer.palette(m.widgetTheme), name, m, row, rowDp, stack, showEnds, live)
        }
        return Multi(entries.first().second.widgetTheme, minimal, rows, rowDp)
    }

    private const val MULTI_ROW_MIN_DP = 54f
    /** A Multi row shows its end time from this widget width (a 4 cell wide widget is about 290 dp or more). */
    private const val ENDS_MIN_WIDTH_DP = 290f
    /** A Multi row is as tall as a List row of the Upgrade timers widget: 30 dp and the 3 dp gap under it. The list scrolls when more accounts than fit. */
    private const val MULTI_ROW_DP = 33f
    /** Rows grow to use the space the widget was given (so no gap is left under them), but no taller than this. */
    private const val MULTI_ROW_MAX_DP = 48f
    private const val STACK_CARD_MAX_DP = 200f
    private const val STACK_CARD_MIN_DP = 40f
    /** More accounts than this show "3 / 6" under the card instead of a dot each. */
    private const val STACK_MAX_DOTS = 5
    /** From this widget height the dots get their own row; a one-row widget keeps just the card and the arrows. */
    private const val STACK_DOTS_MIN_DP = 100f

    /** The frame of a Multi widget: the panel and a scrolling list that holds one row per account. */
    private fun multiShell(context: Context, id: Int, multi: Multi): RemoteViews {
        val layout = when {
            multi.minimal -> R.layout.widget_next_multi_minimal
            else -> R.layout.widget_next_multi
        }
        val rv = RemoteViews(context.packageName, layout)
        if (!multi.minimal) WidgetGlass.panel(context, rv, id, WidgetRenderer(context).palette(multi.theme).panel, wrapsContent = true)
        rv.setPendingIntentTemplate(R.id.list, openApp(context))
        rv.setOnClickPendingIntent(R.id.panel, openApp(context))
        // The panel hugs its rows instead of filling the widget (no empty gap under them); with more rows than fit, the list
        // takes the widget's height and scrolls.
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val maxH = AppWidgetManager.getInstance(context).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val padding = if (multi.minimal) 28f else 20f
            val content = multi.rows.size * multi.rowDp
            val listDp = if (maxH > 0) minOf(content, (maxH - padding).coerceAtLeast(MULTI_ROW_DP)) else content
            rv.setViewLayoutHeight(R.id.list, listDp, android.util.TypedValue.COMPLEX_UNIT_DIP)
        }
        if (android.os.Build.VERSION.SDK_INT >= 36) {
            val items = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(2).setHasStableIds(false)
            multi.rows.forEachIndexed { i, r -> items.addItem(i.toLong(), r) }
            rv.setRemoteAdapter(R.id.list, items.build())
        } else {
            val adapter = Intent(context, NextListService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            adapter.data = android.net.Uri.parse(adapter.toUri(Intent.URI_INTENT_SCHEME))
            rv.setRemoteAdapter(R.id.list, adapter)
        }
        return rv
    }

    private fun endsText(ctx: Context, finishAt: Long, upper: Boolean = false): String {
        val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withZone(ZoneId.systemDefault())
            .withLocale(ctx.resources.configuration.locales[0])
        return ctx.getString(R.string.next_widget_ends, fmt.format(Instant.ofEpochSecond(finishAt))).let { if (upper) it.uppercase() else it }
    }

    private fun sizeRow(r: RemoteViews, rowDp: Float, card: Boolean = false) {
        if (android.os.Build.VERSION.SDK_INT >= 31) r.setViewLayoutHeight(R.id.row, rowDp, android.util.TypedValue.COMPLEX_UNIT_DIP)
        if (!card) r.setOnClickFillInIntent(R.id.row, Intent())
    }

    /** One account's row: its name and next job, the countdown, and when it ends (pushed to the right edge). */
    private fun multiRow(
        context: Context, t: WidgetRenderer.Palette, name: String,
        model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?, rowDp: Float, card: Boolean = false,
        showEnds: Boolean = false, live: Boolean = true,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        // A stack card is a tall two-line card (icon, name and job, countdown, end time); a list row is one 30 dp line.
        val r = RemoteViews(context.packageName, if (card) R.layout.widget_next_stack_card else R.layout.widget_next_multi_row)
        sizeRow(r, rowDp, card)
        r.setInt(R.id.slot, "setBackgroundResource", t.rowSlot)
        // Only the bar that belongs to the widget theme is shown (same as the List rows).
        intArrayOf(R.id.row_fill, R.id.row_fill_clash, R.id.row_fill_dark, R.id.row_fill_light, R.id.row_fill_xmas, R.id.row_fill_glass_dark, R.id.row_fill_glass_light)
            .forEach { r.setViewVisibility(it, if (it == t.fillId) View.VISIBLE else View.GONE) }
        r.setTextColor(R.id.title, t.text)
        r.setTextColor(R.id.chrono, t.text)
        r.setTextColor(R.id.text, t.text)
        if (card || showEnds) r.setTextColor(R.id.at, t.sub)
        val nowMs = System.currentTimeMillis()
        val density = context.resources.displayMetrics.density
        val segment = row?.finishAt?.let { com.killersparrow1.clashtrackers.core.Countdown.segment(it, nowMs, model.text.day) }
        if (row == null || segment == null) {
            r.setViewVisibility(R.id.chrono, View.GONE)
            r.setViewVisibility(R.id.text, View.VISIBLE)
            r.setViewVisibility(R.id.icon, View.INVISIBLE)
            r.setProgressBar(t.fillId, 1000, 0, false)
            val empty = ctx.getString(R.string.next_widget_empty)
            r.setTextViewText(R.id.text, empty)
            WidgetTextImage.apply(context, r, R.id.text, R.id.text_img, listOf(WidgetTextImage.Part(empty, if (card) 16f else 12f, t.text)), maxWidthDp = if (card) 200f else 120f)
            r.setTextViewText(R.id.title, name)
            WidgetTextImage.apply(context, r, R.id.title, R.id.title_img, listOf(WidgetTextImage.Part(name, 12f, t.text)), maxWidthDp = if (card) 200f else 150f)
            if (card) { r.setTextViewText(R.id.at, ""); r.setViewVisibility(R.id.at_img, View.GONE) }
        } else {
            val icon = row.iconIds.firstNotNullOfOrNull { WidgetIcons.get(context).bitmapForLevel(it, row.iconLevel, ((if (card) 32 else 22) * density).toInt() * 2) }
            if (icon != null) { r.setViewVisibility(R.id.icon, View.VISIBLE); r.setImageViewBitmap(R.id.icon, icon) } else r.setViewVisibility(R.id.icon, View.INVISIBLE)
            r.setProgressBar(t.fillId, 1000, (row.progress * 1000).roundToInt(), false)
            val title = "$name - ${row.label}"
            r.setTextViewText(R.id.title, title)
            WidgetTextImage.apply(context, r, R.id.title, R.id.title_img, listOf(WidgetTextImage.Part(title, 12f, t.text)), maxWidthDp = if (card) 220f else 150f)
            countdown(context, r, row, segment, live, if (card) 18f else 13f, t.text, if (card) 120f else 90f)
            if (card || showEnds) {
                val ends = endsText(ctx, row.finishAt!!)
                r.setTextViewText(R.id.at, ends)
                WidgetTextImage.apply(context, r, R.id.at, R.id.at_img, listOf(WidgetTextImage.Part(ends, 10f, t.sub)), maxWidthDp = 120f, shadow = false)
            }
        }
        return r
    }

    private fun multiRowMinimal(
        context: Context, name: String,
        model: com.killersparrow1.clashtrackers.core.WidgetModel, row: WidgetRow?, rowDp: Float, card: Boolean = false, live: Boolean = true,
    ): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val r = RemoteViews(context.packageName, if (card) R.layout.widget_next_stack_card_minimal else R.layout.widget_next_multi_row_minimal)
        sizeRow(r, rowDp, card)
        val grey = 0xFF8A8A8A.toInt(); val red = 0xFFD71921.toInt()
        val segment = row?.finishAt?.let { com.killersparrow1.clashtrackers.core.Countdown.segment(it, System.currentTimeMillis(), model.text.day) }
        if (row == null || segment == null) {
            r.setViewVisibility(R.id.chrono, View.GONE)
            r.setViewVisibility(R.id.text, View.VISIBLE)
            val empty = ctx.getString(R.string.next_widget_empty).uppercase()
            r.setTextViewText(R.id.text, empty)
            WidgetTextImage.applyDoto(ctx, r, R.id.text, R.id.text_img, empty, if (card) 14f else 12f, red, if (card) 200f else 120f)
            val who = name.uppercase()
            r.setTextViewText(R.id.title, who)
            WidgetTextImage.applyDoto(ctx, r, R.id.title, R.id.title_img, who, 11f, grey, if (card) 200f else 150f)
            if (card) { r.setTextViewText(R.id.at, ""); r.setViewVisibility(R.id.at_img, View.GONE) }
        } else {
            val title = "$name - ${row.label}".uppercase()
            r.setTextViewText(R.id.title, title)
            WidgetTextImage.applyDoto(ctx, r, R.id.title, R.id.title_img, title, 11f, grey, if (card) 220f else 150f)
            countdown(context, r, row, segment, live, if (card) 20f else 14f, 0xFFFFFFFF.toInt(), if (card) 120f else 90f, dot = true)
            if (card) {
                val ends = endsText(ctx, row.finishAt!!, upper = true)
                r.setTextViewText(R.id.at, ends)
                WidgetTextImage.applyDoto(ctx, r, R.id.at, R.id.at_img, ends, 10f, red, 120f)
            }
        }
        return r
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

/** Feeds the scrolling list of a Multi Next up widget on Android versions that cannot send the rows with the widget. */
class NextListService : android.widget.RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))

    private class Factory(private val context: Context, private val id: Int) : RemoteViewsFactory {
        private var rows: List<RemoteViews> = emptyList()
        override fun onCreate() {}
        override fun onDataSetChanged() {
            rows = runCatching { kotlinx.coroutines.runBlocking { NextWidgetUpdater.multiRows(context, id)?.rows } }.getOrNull().orEmpty()
        }
        override fun onDestroy() { rows = emptyList() }
        override fun getCount() = rows.size
        override fun getViewAt(position: Int): RemoteViews = rows[position]
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 2
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
    }
}


/** Setup screen for the Next up stack: account looks and the jobs to count; every account gets a card. */
class NextStackConfigActivity : RoadWidgetConfigActivity() {
    override val titleRes: Int = R.string.next_stack_widget_name
    override val chooseStackAccounts = true
    override fun loadStackSources(id: Int, tag: String) = NextWidgetSources.getFor(this, id, tag)
    override fun saveStackSources(id: Int, tag: String, sources: Set<String>) = NextWidgetSources.setFor(this, id, tag, sources)
    override val chooseStackNav = true
    override fun loadStackNav(id: Int) = NextStackPosition.nav(this, id)
    override fun saveStackNav(id: Int, nav: String) = NextStackPosition.setNav(this, id, nav)
    override fun loadStackAccounts(id: Int) = NextWidgetSources.getStackAccounts(this, id)
    override fun saveStackAccounts(id: Int, tags: List<String>) = NextWidgetSources.setStackAccounts(this, id, tags)
    override val chooseStyle = true
    override val chooseSources = true
    override suspend fun redraw(context: Context) { NextWidgetUpdater.updateAll(context) }
    override fun loadSources(id: Int) = NextWidgetSources.get(this, id)
    override fun saveSources(id: Int, sources: Set<String>) = NextWidgetSources.set(this, id, sources)
}
