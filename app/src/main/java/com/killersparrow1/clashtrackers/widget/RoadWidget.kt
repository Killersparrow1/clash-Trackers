@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.killersparrow1.clashtrackers.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.AppSettings
import com.killersparrow1.clashtrackers.core.Countdown
import com.killersparrow1.clashtrackers.core.RoadToMax
import com.killersparrow1.clashtrackers.core.RoadToMaxCalc
import com.killersparrow1.clashtrackers.data.MaxDataStore
import com.killersparrow1.clashtrackers.data.StateRepository
import com.killersparrow1.clashtrackers.locale.LanguageManager
import com.killersparrow1.clashtrackers.ui.compact
import com.killersparrow1.clashtrackers.ui.theme.ClashTimerTheme
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The "Road to max" widget: builder, lab and pet time (and, when wide enough, Gold / Elixir / Dark Elixir) still needed
 * to max the current Town Hall. It follows the app's selected account and the widget theme. The numbers only change
 * when an export is synced, so [WidgetUpdater.updateAll] re-renders it and nothing ticks.
 */
class RoadWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)

    // Placed, resized or asked to update by the system: always redraw.
    private fun refresh(context: Context) {
        val pending = goAsync()
        scope.launch {
            try {
                RoadWidgetUpdater.updateAll(context, force = true)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

/** Which village a Road to max widget shows: the Home Village (default) or the Builder Base. */
object RoadWidgetVillage {
    private fun prefs(c: Context) = c.getSharedPreferences("road_widget", Context.MODE_PRIVATE)
    fun builderBase(c: Context, id: Int): Boolean = prefs(c).getBoolean("bb_$id", false)
    fun setBuilderBase(c: Context, id: Int, bb: Boolean) { prefs(c).edit().putBoolean("bb_$id", bb).apply() }
}

object RoadWidgetUpdater {
    /** Width (dp) from which the resource column is added. */
    private const val WIDE_DP = 200
    private val lastDrawn = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, RoadWidgetReceiver::class.java))

    /** Re-renders every placed Road to max widget; returns how many there are. */
    suspend fun updateAll(context: Context, force: Boolean = false): Int {
        val app = context.applicationContext
        val ids = ids(app)
        if (ids.isEmpty()) return 0
        val repo = StateRepository(app)
        val manager = AppWidgetManager.getInstance(app)
        val accounts = repo.accounts.first()
        val fallback = repo.selectedAccountTag.first() ?: accounts.firstOrNull()?.tag
        val data = MaxDataStore.get(app)
        val renderer = WidgetRenderer(app)
        for (id in ids) {
            val tag = WidgetStack.tagFor(app, id, repo.getWidgetAccount(id) ?: fallback, accounts)
            val name = accounts.firstOrNull { it.tag == tag }?.displayName
            val export = tag?.let { repo.getAccountState(it).export }
            val builders = if (tag == null) 1 else
                AppSettings(totalBuildersOverride = repo.getAccountSettings(tag).totalBuildersOverride).totalBuilders(export)
            // A widget set to the Builder Base falls back to the Home Village while the account has no Builder Hall.
            val bb = RoadWidgetVillage.builderBase(app, id) && export != null && com.killersparrow1.clashtrackers.core.Bedtime.builderHall(export) != null
            val road = export?.let { RoadToMaxCalc.compute(data, it, bb) }
            val theme = repo.getWidgetTheme(id)
            val minimal = repo.getWidgetStyle(id) == StateRepository.WIDGET_STYLE_MINIMAL
            val widthDp = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            // The countdown alarms call this often; only send the widget when something it shows has changed.
            val signature = java.util.Objects.hash(road, theme, minimal, widthDp >= WIDE_DP, tag, name, builders, bb, java.util.Locale.getDefault(), WidgetGlass.stamp(app, id, theme))
            if (!force && lastDrawn[id] == signature) continue
            runCatching { manager.updateAppWidget(id, if (minimal) renderMinimal(app, id, road, widthDp >= WIDE_DP, name, builders, bb) else render(app, renderer, id, road, theme, widthDp >= WIDE_DP, name, builders, bb)) }
                .onSuccess { lastDrawn[id] = signature }
        }
        return ids.size
    }

    private fun render(context: Context, renderer: WidgetRenderer, appWidgetId: Int, road: RoadToMax?, theme: String, wide: Boolean, name: String?, builders: Int, bb: Boolean): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val t = renderer.palette(theme)
        val icons = WidgetIcons.get(context)
        val density = context.resources.displayMetrics.density
        val iconPx = (26 * density).toInt() * 2
        val rv = RemoteViews(context.packageName, WidgetFonts.layout(R.layout.widget_road))
        WidgetGlass.panel(context, rv, appWidgetId, t.panel)
        rv.setTextColor(R.id.who, t.text)
        rv.setTextColor(R.id.empty, t.text)
        WidgetStack.bindHeader(context, rv, appWidgetId)

        if (road == null) {
            val emptyTitle = listOfNotNull(name, ctx.getString(R.string.road_widget_title)).joinToString(" · ")
            rv.setTextViewText(R.id.who, emptyTitle)
            WidgetTextImage.apply(context, rv, R.id.who, R.id.who_img, listOf(WidgetTextImage.Part(emptyTitle, 14f, t.text)), maxWidthDp = 280f)
            rv.setViewVisibility(R.id.body, View.GONE)
            rv.setViewVisibility(R.id.empty, View.VISIBLE)
            rv.setTextViewText(R.id.empty, ctx.getString(R.string.road_widget_empty))
            rv.setOnClickPendingIntent(R.id.panel, syncIntent(context))
            return rv
        }
        rv.setViewVisibility(R.id.empty, View.GONE)
        rv.setViewVisibility(R.id.body, View.VISIBLE)
        val title = listOfNotNull(name, ctx.getString(if (bb) R.string.road_title_bb else R.string.road_title, road.townHall)).joinToString(" · ")
        rv.setTextViewText(R.id.who, title)
        WidgetTextImage.apply(
            context, rv, R.id.who, R.id.who_img,
            listOf(WidgetTextImage.Part(title, 14f, t.text)),
            // Stacked: a fixed 200 dp wide picture with the dots at its right edge, so they do not move with the title.
            maxWidthDp = if (WidgetStack.dotsText(context, appWidgetId) != null) 200f else 280f,
            endParts = WidgetStack.dotsParts(context, appWidgetId, t.text, t.sub, 14f),
        )
        rv.setOnClickPendingIntent(R.id.panel, openAppIntent(context))

        fun row(label: String, value: String, building: Int?, drawable: Int?): RemoteViews {
            val r = RemoteViews(context.packageName, WidgetFonts.layout(R.layout.widget_road_row))
            r.setInt(R.id.row, "setBackgroundResource", t.rowSlot)
            r.setTextViewText(R.id.label, label)
            r.setTextColor(R.id.label, t.sub)
            r.setTextViewText(R.id.value, value)
            r.setTextColor(R.id.value, t.text)
            WidgetTextImage.apply(context, r, R.id.label, R.id.label_img, listOf(WidgetTextImage.Part(label, 10f, t.sub)), maxWidthDp = 110f, shadow = false)
            WidgetTextImage.apply(context, r, R.id.value, R.id.value_img, listOf(WidgetTextImage.Part(value, 15f, t.text)), maxWidthDp = 110f, shadow = false)
            val bmp = building?.let { icons.bitmapForLevel(it, null, iconPx) }
            when {
                bmp != null -> r.setImageViewBitmap(R.id.icon, bmp)
                drawable != null -> r.setImageViewResource(R.id.icon, drawable)
                else -> r.setViewVisibility(R.id.icon, View.GONE)
            }
            return r
        }

        val day = ctx.getString(R.string.time_day_short)
        val all = road.builderWork + road.lab + road.pets
        rv.removeAllViews(R.id.col_time)
        if (bb) {
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_widget_builders), duration(road.builderSeconds(2), day), 1000034, null))
            rv.addView(R.id.col_time, row(ctx.getString(R.string.stat_star_lab), duration(road.lab.seconds, day), 1000046, null))
        } else {
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_widget_builders), duration(road.builderSeconds(builders), day), 1000015, null))
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_lab), duration(road.lab.seconds, day), 1000007, null))
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_pets), duration(road.pets.seconds, day), 1000068, null))
        }

        rv.removeAllViews(R.id.col_res)
        if (wide) {
            rv.setViewVisibility(R.id.col_res, View.VISIBLE)
            if (bb) {
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_builder_gold), compact(all.gold), null, R.drawable.bb_gold))
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_builder_elixir), compact(all.elixir), null, R.drawable.bb_elixir))
            } else {
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_gold), compact(all.gold), null, R.drawable.road_gold))
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_elixir), compact(all.elixir), null, R.drawable.road_elixir))
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_dark_elixir), compact(all.darkElixir), null, R.drawable.road_dark_elixir))
            }
        } else {
            rv.setViewVisibility(R.id.col_res, View.GONE)
        }
        return rv
    }

    private const val RED = 0xFFD71921.toInt()
    private const val GREY = 0xFF8A8A8A.toInt()

    /** Minimal style: black card, Doto text drawn as pictures (launchers ignore layout fonts), no icons. */
    private fun renderMinimal(context: Context, appWidgetId: Int, road: RoadToMax?, wide: Boolean, name: String?, builders: Int, bb: Boolean): RemoteViews {
        val ctx = LanguageManager.wrap(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_road_minimal)
        val title = if (road == null) listOfNotNull(name, ctx.getString(R.string.road_widget_title)).joinToString(" · ")
        else listOfNotNull(name, ctx.getString(if (bb) R.string.road_title_bb else R.string.road_title, road.townHall)).joinToString(" · ")
        rv.setTextViewText(R.id.who, title)
        WidgetStack.bindHeader(context, rv, appWidgetId)
        WidgetTextImage.applyDoto(context, rv, R.id.who, R.id.who_img, title, 12f, GREY, if (WidgetStack.dotsText(context, appWidgetId) != null) 200f else 280f, endText = WidgetStack.dotsText(context, appWidgetId))
        if (road == null) {
            rv.setViewVisibility(R.id.body, View.GONE)
            rv.setViewVisibility(R.id.empty, View.VISIBLE)
            rv.setTextViewText(R.id.empty, ctx.getString(R.string.road_widget_empty))
            rv.setOnClickPendingIntent(R.id.panel, syncIntent(context))
            return rv
        }
        rv.setViewVisibility(R.id.empty, View.GONE)
        rv.setViewVisibility(R.id.body, View.VISIBLE)
        rv.setOnClickPendingIntent(R.id.panel, openAppIntent(context))

        fun row(label: String, value: String, accent: Boolean): RemoteViews {
            val r = RemoteViews(context.packageName, R.layout.widget_road_row_minimal)
            r.setTextViewText(R.id.label, label)
            r.setTextViewText(R.id.value, value)
            WidgetTextImage.applyDoto(context, r, R.id.label, R.id.label_img, label, 10f, GREY, 120f)
            WidgetTextImage.applyDoto(context, r, R.id.value, R.id.value_img, value, 18f, if (accent) RED else 0xFFFFFFFF.toInt(), 120f)
            return r
        }

        val day = ctx.getString(R.string.time_day_short)
        val all = road.builderWork + road.lab + road.pets
        rv.removeAllViews(R.id.col_time)
        if (bb) {
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_widget_builders), duration(road.builderSeconds(2), day), true))
            rv.addView(R.id.col_time, row(ctx.getString(R.string.stat_star_lab), duration(road.lab.seconds, day), false))
        } else {
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_widget_builders), duration(road.builderSeconds(builders), day), true))
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_lab), duration(road.lab.seconds, day), false))
            rv.addView(R.id.col_time, row(ctx.getString(R.string.road_pets), duration(road.pets.seconds, day), false))
        }
        rv.removeAllViews(R.id.col_res)
        if (wide) {
            rv.setViewVisibility(R.id.col_res, View.VISIBLE)
            if (bb) {
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_builder_gold), compact(all.gold), false))
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_builder_elixir), compact(all.elixir), false))
            } else {
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_gold), compact(all.gold), false))
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_elixir), compact(all.elixir), false))
                rv.addView(R.id.col_res, row(ctx.getString(R.string.resource_dark_elixir), compact(all.darkElixir), false))
            }
        } else {
            rv.setViewVisibility(R.id.col_res, View.GONE)
        }
        return rv
    }

    private fun duration(seconds: Long, dayUnit: String): String {
        val days = seconds / 86_400
        return if (days >= 1) String.format(Locale.US, "%,d %s", days, dayUnit) else Countdown.text(seconds, dayUnit)
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, com.killersparrow1.clashtrackers.MainActivity::class.java)
        return PendingIntent.getActivity(context, 10, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Starts the invisible Sync screen, which reads the copied village data without opening the app. */
    private fun syncIntent(context: Context): PendingIntent {
        val intent = Intent(context, com.killersparrow1.clashtrackers.sync.SyncActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(com.killersparrow1.clashtrackers.sync.SyncActivity.EXTRA_WIDGET_TAP, true)
        return PendingIntent.getActivity(context, 11, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

/** Setup screen for the Road to max widget: the account (when there are several) and the theme. */
open class RoadWidgetConfigActivity : ComponentActivity() {
    protected open val titleRes: Int = R.string.road_widget_name
    /** Offers Standard / Minimal (used by Next up). */
    protected open val chooseStyle: Boolean = true
    /** Offers which kinds of job to follow (used by Next up). */
    protected open val chooseSources: Boolean = false
    protected open fun loadSources(id: Int): Set<String> = emptySet()
    protected open fun saveSources(id: Int, sources: Set<String>) {}
    /** Replaces the single-account choice with a list where accounts are ticked and put in order (used by the Next up stack). */
    protected open val chooseStackAccounts: Boolean = false
    protected open fun loadStackAccounts(id: Int): List<String> = emptyList()
    protected open fun saveStackAccounts(id: Int, tags: List<String>) {}
    protected open fun loadStackSources(id: Int, tag: String): Set<String> = emptySet()
    protected open fun saveStackSources(id: Int, tag: String, sources: Set<String>) {}
    /** Offers the choice of how the stack switches account (the Next up stack). */
    protected open val chooseStackNav: Boolean = false
    protected open fun loadStackNav(id: Int): String = "arrows"
    protected open fun saveStackNav(id: Int, nav: String) {}
    /** Offers "All accounts" above the account list (used by Next up). */
    protected open val chooseAll: Boolean = false
    /** Offers the "Stack accounts" switch (tap the name to show the next account); used by Road to max. */
    protected open val chooseStack: Boolean = false
    protected open fun loadAll(id: Int): Boolean = false
    protected open fun saveAll(id: Int, all: Boolean) {}
    /** Offers Home Village / Builder Base (used by Road to max). */
    protected open val chooseVillage: Boolean = false
    protected open fun loadVillage(id: Int): Boolean = false
    protected open fun saveVillage(id: Int, builderBase: Boolean) {}
    protected open suspend fun redraw(context: Context) { RoadWidgetUpdater.updateAll(context, force = true) }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.killersparrow1.clashtrackers.ui.theme.AppLookStore.wrap(LanguageManager.wrap(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_CANCELED)
        val scope = CoroutineScope(Dispatchers.Main)
        setContent {
            ClashTimerTheme {
                Surface(Modifier.fillMaxSize()) {
                    val themes = listOf(
                        "material_you" to stringResource(R.string.widget_theme_material_you),
                        "clash" to stringResource(R.string.widget_theme_clash),
                        "dark" to stringResource(R.string.widget_theme_dark),
                        "black" to stringResource(R.string.widget_theme_black),
                        "light" to stringResource(R.string.widget_theme_light),
                        "frost" to stringResource(R.string.widget_theme_frost),
                        "liquid" to stringResource(R.string.widget_theme_liquid),
                    ) + (if (WinterVillageGate.active(this@RoadWidgetConfigActivity))
                        listOf(WinterVillageGate.themeId(this@RoadWidgetConfigActivity) to stringResource(R.string.widget_theme_winter))
                    else emptyList())
                    val repo = remember { StateRepository(this@RoadWidgetConfigActivity) }
                    val accounts by repo.accounts.collectAsState(initial = emptyList())
                    var theme by rememberSaveable { mutableStateOf<String?>(null) }
                    var tag by rememberSaveable { mutableStateOf<String?>(null) }
                    var minimal by rememberSaveable { mutableStateOf(false) }
                    var sources by rememberSaveable { mutableStateOf(emptyList<String>()) }
                    var all by rememberSaveable { mutableStateOf(false) }
                    var stackSwitch by rememberSaveable { mutableStateOf(WidgetStack.enabled(this@RoadWidgetConfigActivity, appWidgetId)) }
                    var builderBase by rememberSaveable { mutableStateOf(false) }
                    // The stack's accounts in the order they are shown, and which of them are in it.
                    var stackOrder by rememberSaveable { mutableStateOf(emptyList<String>()) }
                    var stackOn by rememberSaveable { mutableStateOf(emptyList<String>()) }
                    // What each stack account follows, as "tag|key" entries.
                    var stackSrc by rememberSaveable { mutableStateOf(emptyList<String>()) }
                    var editFollow by rememberSaveable { mutableStateOf<String?>(null) }
                    var stackNav by rememberSaveable { mutableStateOf("arrows") }
                    // Levels of the chosen account, so the two village buttons can show its Town Hall and Builder Hall.
                    var thLevel by remember { mutableStateOf(16) }
                    var bhLevel by remember { mutableStateOf(9) }
                    androidx.compose.runtime.LaunchedEffect(tag) {
                        val export = tag?.let { repo.getAccountState(it).export }
                        export?.townHallLevel?.let { thLevel = it }
                        export?.let { com.killersparrow1.clashtrackers.core.Bedtime.builderHall(it) }?.let { bhLevel = it }
                    }
                    androidx.compose.runtime.LaunchedEffect(appWidgetId) {
                        if (chooseVillage) builderBase = loadVillage(appWidgetId)
                        theme = repo.getWidgetTheme(appWidgetId)
                        minimal = repo.getWidgetStyle(appWidgetId) == StateRepository.WIDGET_STYLE_MINIMAL
                        if (chooseSources) sources = loadSources(appWidgetId).toList()
                        if (chooseAll) all = loadAll(appWidgetId)
                        if (chooseStackNav) stackNav = loadStackNav(appWidgetId)
                        if (chooseStackAccounts) {
                            val saved = loadStackAccounts(appWidgetId)
                            val every = repo.accounts.first().map { it.tag }
                            val kept = saved.filter { it in every }
                            stackOn = kept.ifEmpty { every }
                            stackOrder = kept + every.filter { it !in kept }
                            stackSrc = every.flatMap { t -> loadStackSources(appWidgetId, t).map { "$t|$it" } }
                        }
                        tag = repo.getWidgetAccount(appWidgetId) ?: repo.selectedAccountTag.first()
                    }
                    var stackDefaulted by rememberSaveable { mutableStateOf(false) }
                    androidx.compose.runtime.LaunchedEffect(accounts) {
                        // A new widget starts with stacking on when there is more than one account.
                        if (chooseStack && !stackDefaulted && accounts.size > 1) {
                            stackDefaulted = true
                            if (!WidgetStack.hasChoice(this@RoadWidgetConfigActivity, appWidgetId)) stackSwitch = true
                        }
                        if (chooseStackAccounts && accounts.isNotEmpty()) {
                            val every = accounts.map { it.tag }
                            stackOrder = stackOrder.filter { it in every } + every.filter { it !in stackOrder }
                            stackOn = stackOn.filter { it in every }
                        }
                        if (tag == null || accounts.none { it.tag == tag }) tag = accounts.firstOrNull()?.tag
                    }
                    editFollow?.let { t ->
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { editFollow = null },
                            title = { Text(accounts.firstOrNull { it.tag == t }?.displayName ?: t) },
                            text = {
                                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "builders" to R.string.next_src_builders, "lab" to R.string.next_src_lab,
                                        "pets" to R.string.next_src_pets, "bb" to R.string.next_src_bb,
                                    ).forEach { (key, label) ->
                                        val entry = "$t|$key"
                                        FilterChip(
                                            selected = entry in stackSrc,
                                            onClick = { stackSrc = if (entry in stackSrc) stackSrc - entry else stackSrc + entry },
                                            label = { Text(stringResource(label)) },
                                        )
                                    }
                                }
                            },
                            confirmButton = { androidx.compose.material3.TextButton(onClick = { editFollow = null }) { Text(stringResource(R.string.action_close)) } },
                        )
                    }
                    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(stringResource(titleRes), style = MaterialTheme.typography.titleLarge)
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (chooseStackAccounts && accounts.isNotEmpty()) {
                                Text(stringResource(R.string.stack_accounts_title), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.stack_accounts_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                stackOrder.forEachIndexed { index, t ->
                                    val acct = accounts.firstOrNull { it.tag == t } ?: return@forEachIndexed
                                    val on = t in stackOn
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f).clickable { stackOn = if (on) stackOn - t else stackOn + t }) {
                                                Text(acct.displayName, style = MaterialTheme.typography.titleMedium)
                                                Text(acct.tag, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            androidx.compose.material3.Checkbox(checked = on, onCheckedChange = { stackOn = if (on) stackOn - t else stackOn + t })
                                            androidx.compose.material3.TextButton(
                                                enabled = index > 0,
                                                onClick = { stackOrder = stackOrder.toMutableList().also { java.util.Collections.swap(it, index, index - 1) } },
                                            ) { Text(stringResource(R.string.stack_up)) }
                                            androidx.compose.material3.TextButton(
                                                enabled = index < stackOrder.lastIndex,
                                                onClick = { stackOrder = stackOrder.toMutableList().also { java.util.Collections.swap(it, index, index + 1) } },
                                            ) { Text(stringResource(R.string.stack_down)) }
                                        }
                                        // What this account follows: a short summary, tapping it opens the choice for this account only.
                                        val labels = mapOf(
                                            "builders" to stringResource(R.string.next_src_builders), "lab" to stringResource(R.string.next_src_lab),
                                            "pets" to stringResource(R.string.next_src_pets), "bb" to stringResource(R.string.next_src_bb),
                                        )
                                        val chosenKeys = labels.keys.filter { "$t|$it" in stackSrc }
                                        androidx.compose.material3.FilledTonalButton(
                                            onClick = { editFollow = t },
                                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
                                        ) {
                                            Text(
                                                stringResource(
                                                    R.string.stack_follows,
                                                    if (chosenKeys.isEmpty() || chosenKeys.size == labels.size) stringResource(R.string.stack_follows_all)
                                                    else chosenKeys.joinToString(", ") { labels.getValue(it) },
                                                ),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            } else if (accounts.isNotEmpty()) {
                                Text(stringResource(R.string.widget_choose_account), style = MaterialTheme.typography.titleMedium)
                                if (chooseAll && accounts.size > 1) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth().clickable { all = true },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (all) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        ),
                                    ) {
                                        Column(Modifier.padding(16.dp)) {
                                            Text(stringResource(R.string.next_widget_all_accounts), style = MaterialTheme.typography.titleMedium)
                                            Text(stringResource(R.string.next_widget_all_accounts_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                accounts.forEach { acct ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth().clickable { tag = acct.tag; all = false },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (acct.tag == tag && !all) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        ),
                                    ) {
                                        Column(Modifier.padding(16.dp)) {
                                            Text(acct.displayName, style = MaterialTheme.typography.titleMedium)
                                            Text(acct.tag, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            if (chooseStack && accounts.size > 1) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(R.string.widget_stack), style = MaterialTheme.typography.titleMedium)
                                        Text(stringResource(R.string.widget_stack_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    androidx.compose.material3.Switch(checked = stackSwitch, onCheckedChange = { stackSwitch = it })
                                }
                            }
                            if (chooseStackNav) {
                                Text(stringResource(R.string.stack_nav_title), style = MaterialTheme.typography.titleMedium)
                                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "arrows" to R.string.stack_nav_arrows, "card" to R.string.stack_nav_card,
                                    ).forEach { (key, label) ->
                                        FilterChip(selected = stackNav == key, onClick = { stackNav = key }, label = { Text(stringResource(label)) })
                                    }
                                }
                                Text(stringResource(R.string.stack_nav_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (chooseVillage) {
                                Text(stringResource(R.string.road_widget_village), style = MaterialTheme.typography.titleMedium)
                                val icons = WidgetIcons.get(this@RoadWidgetConfigActivity)
                                val px = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.roundToPx() }
                                val thPic = remember(thLevel) { icons.townHall(thLevel, px)?.asImageBitmap() }
                                val bhPic = remember(bhLevel, MaxDataStore.version) { icons.bitmapForLevel(1000034, bhLevel, px)?.asImageBitmap() }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !builderBase, onClick = { builderBase = false },
                                        label = { Text(stringResource(R.string.road_home_village)) },
                                        leadingIcon = if (thPic != null) { { androidx.compose.foundation.Image(thPic, contentDescription = null, modifier = Modifier.size(24.dp)) } } else null,
                                    )
                                    FilterChip(
                                        selected = builderBase, onClick = { builderBase = true },
                                        label = { Text(stringResource(R.string.filter_bb)) },
                                        leadingIcon = if (bhPic != null) { { androidx.compose.foundation.Image(bhPic, contentDescription = null, modifier = Modifier.size(24.dp)) } } else null,
                                    )
                                }
                            }
                            if (chooseSources && !chooseStackAccounts) {
                                Text(stringResource(R.string.next_widget_follow), style = MaterialTheme.typography.titleMedium)
                                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "builders" to R.string.next_src_builders, "lab" to R.string.next_src_lab,
                                        "pets" to R.string.next_src_pets, "bb" to R.string.next_src_bb,
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = key in sources,
                                            onClick = { sources = if (key in sources) sources - key else sources + key },
                                            label = { Text(stringResource(label)) },
                                        )
                                    }
                                }
                            }
                            if (chooseStyle) {
                                Text(stringResource(R.string.widget_style), style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = !minimal, onClick = { minimal = false }, label = { Text(stringResource(R.string.widget_style_list)) })
                                    FilterChip(selected = minimal, onClick = { minimal = true }, label = { Text(stringResource(R.string.widget_style_minimal)) })
                                }
                            }
                            // The Minimal look has no panel or colours of its own to change, so the themes only show for the other looks.
                            if (!(chooseStyle && minimal)) {
                                Text(stringResource(R.string.widget_theme), style = MaterialTheme.typography.titleMedium)
                                themes.forEach { (key, label) ->
                                    FilterChip(selected = theme == key, onClick = { theme = key }, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
                                }
                                GlassSetup(appWidgetId, theme)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Button(onClick = { finish() }) { Text(stringResource(R.string.action_cancel)) }
                            Button(onClick = {
                                scope.launch {
                                    if (chooseStackNav) saveStackNav(appWidgetId, stackNav)
                                    if (chooseStackAccounts) {
                                        // Ticked accounts in the chosen order; none ticked means all of them.
                                        val chosen = stackOrder.filter { it in stackOn }.ifEmpty { stackOrder }
                                        saveStackAccounts(appWidgetId, chosen)
                                        chosen.firstOrNull()?.let { tag = it }
                                    }
                                    tag?.let { repo.setWidgetAccount(appWidgetId, it) }
                                    val picked = theme ?: "material_you"
                                    if (com.killersparrow1.clashtrackers.core.WinterVillage.isWinter(picked)) {
                                        WinterVillageGate.rememberPrevious(this@RoadWidgetConfigActivity, appWidgetId, repo.getWidgetTheme(appWidgetId))
                                    }
                                    repo.setWidgetTheme(appWidgetId, picked)
                                    if (chooseVillage) saveVillage(appWidgetId, builderBase)
                                    if (chooseSources && !chooseStackAccounts) saveSources(appWidgetId, sources.toSet())
                                    if (chooseStackAccounts) stackOrder.forEach { t ->
                                        saveStackSources(appWidgetId, t, stackSrc.filter { it.startsWith("$t|") }.map { it.substringAfter('|') }.toSet())
                                    }
                                    if (chooseAll) saveAll(appWidgetId, all && accounts.size > 1)
                                    if (chooseStack) WidgetStack.setEnabled(this@RoadWidgetConfigActivity, appWidgetId, stackSwitch && accounts.size > 1)
                                    if (chooseStyle) repo.setWidgetStyle(
                                        appWidgetId,
                                        if (minimal) StateRepository.WIDGET_STYLE_MINIMAL else StateRepository.WIDGET_STYLE_LIST,
                                    )
                                    redraw(this@RoadWidgetConfigActivity)
                                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                                    finish()
                                }
                            }) { Text(stringResource(R.string.action_save)) }
                        }
                    }
                }
            }
        }
    }
}

/** The Road to max widget's own setup screen: the shared one plus the Home Village / Builder Base choice. */
class RoadWidgetSetupActivity : RoadWidgetConfigActivity() {
    override val chooseVillage = true
    override val chooseStack = true
    override fun loadVillage(id: Int) = RoadWidgetVillage.builderBase(this, id)
    override fun saveVillage(id: Int, builderBase: Boolean) = RoadWidgetVillage.setBuilderBase(this, id, builderBase)
}
