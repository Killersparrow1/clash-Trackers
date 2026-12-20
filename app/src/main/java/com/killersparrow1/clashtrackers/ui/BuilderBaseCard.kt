package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.RowKind
import com.killersparrow1.clashtrackers.core.WidgetModel
import com.killersparrow1.clashtrackers.data.MaxDataStore
import com.killersparrow1.clashtrackers.widget.WidgetIcons
import com.killersparrow1.clashtrackers.core.Countdown
import com.killersparrow1.clashtrackers.core.SyncLogEntry
import kotlin.math.absoluteValue

/** Game data id of the Builder Hall; its picture per level comes from ClashKing's assets like every other building. */
private const val BUILDER_HALL_ID = 1000034

/**
 * The village card as a swipeable pair: Home Village, then Builder Base. A village without a Builder Hall shows the
 * home card alone. [onPage] reports the settled page (true = Builder Base) so the timer list below can follow it.
 */
@Composable
internal fun VillagePager(
    model: WidgetModel, last: SyncLogEntry?, busy: Boolean, onSync: () -> Unit, onPickTheme: (String) -> Unit,
    selectedTag: String?, builderHall: Int?, onPage: (Boolean) -> Unit, export: com.killersparrow1.clashtrackers.core.VillageExport? = null,
    onJump: (com.killersparrow1.clashtrackers.core.WidgetRow, Boolean) -> Unit = { _, _ -> },
) {
    val online = rememberOnlineProfile(selectedTag)
    val hasBb = builderHall != null || model.bbRows.isNotEmpty() || model.starLabRow != null || (online?.builderHallLevel ?: 0) > 0
    // The pages in order: Home Village, then the Builder Base and the Clan Capital where they exist (the Capital needs Online data and a clan).
    val hasCapital = online?.clan != null
    val pageKinds = buildList { add(0); if (hasBb) add(1); if (hasCapital) add(2) }
    if (pageKinds.size == 1) {
        VillageOverviewCard(model, last, busy, onSync, onPickTheme, selectedTag, export = export, onJump = { onJump(it, false) })
        return
    }
    val state = rememberPagerState { pageKinds.size }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = LocalContext.current
    LaunchedEffect(state) {
        var previous = state.settledPage
        snapshotFlow { state.settledPage }.collect { page ->
            if (page != previous) {
                // The card has locked in: a directional snap (tick/click order follows the swipe), or a plain tick where the phone lacks the primitives.
                if (!PagerHaptics.snap(context, forward = page > previous)) {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
                }
                previous = page
                onPage(pageKinds.getOrNull(page) == 1)
            }
        }
    }
    val density = LocalDensity.current
    // Every card is at least as tall as the tallest one, so the pager never changes height as you swipe. All pages are laid out
    // up front so the tallest is known at once.
    // Remembered outside the list item too: when the card scrolls back in it starts at the right height instead of measuring twice.
    val heightKey = "${selectedTag}|${pageKinds.joinToString(",")}"
    var tallest by remember(heightKey) { mutableIntStateOf(pagerHeights[heightKey] ?: 0) }
    val minHeight = with(density) { tallest.toDp() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(state = state, pageSpacing = 12.dp, verticalAlignment = Alignment.Top, beyondViewportPageCount = pageKinds.size) { page ->
            Box(
                Modifier
                    .onSizeChanged { if (it.height > tallest) { tallest = it.height; pagerHeights[heightKey] = it.height } }
                    .graphicsLayer {
                        // The page leaving shrinks and fades while the next one grows in.
                        val away = ((state.currentPage - page) + state.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                        val scale = 1f - 0.08f * away
                        scaleX = scale; scaleY = scale
                        alpha = 1f - 0.5f * away
                    },
            ) {
                val sized = Modifier.heightIn(min = minHeight)
                when (pageKinds.getOrNull(page)) {
                    0 -> VillageOverviewCard(model, last, busy, onSync, onPickTheme, selectedTag, sized, export, { onJump(it, false) })
                    1 -> BuilderBaseCard(model, builderHall ?: online?.builderHallLevel?.takeIf { it > 0 }, last, busy, onSync, selectedTag, sized, export) { onJump(it, true) }
                    else -> online?.let { CapitalCard(it, sized) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(pageKinds.size) { i ->
                val active = state.currentPage == i
                Box(
                    Modifier.size(if (active) 8.dp else 6.dp).clip(CircleShape)
                        .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
    }
}

/** The Builder Base twin of the village card: Builder Hall, next finish, builders, Star Laboratory, profile figures and sync. */
@Composable
internal fun BuilderBaseCard(
    model: WidgetModel, builderHall: Int?, last: SyncLogEntry?, busy: Boolean, onSync: () -> Unit,
    selectedTag: String?, modifier: Modifier = Modifier, export: com.killersparrow1.clashtrackers.core.VillageExport? = null,
    onJump: (com.killersparrow1.clashtrackers.core.WidgetRow) -> Unit = {},
) {
    val online = rememberOnlineProfile(selectedTag)
    val context = LocalContext.current
    val density = LocalDensity.current
    val autoSync = remember { com.killersparrow1.clashtrackers.sync.ClipboardAutoSync.enabled(context) }
    val failed = last?.ok == false
    // The Builder Hall picture of this level is fetched once from ClashKing's assets and kept; the card redraws when it arrives.
    val picture = remember(builderHall, MaxDataStore.version) {
        WidgetIcons.get(context).bitmapForLevel(BUILDER_HALL_ID, builderHall, with(density) { 96.dp.roundToPx() })?.asImageBitmap()
    }
    val dayUnit = stringResource(R.string.time_day_short)
    val rows = model.bbRows + listOfNotNull(model.starLabRow)
    val running = rows.filter { it.kind == RowKind.RUNNING && it.finishAt != null }
    val next = running.minByOrNull { it.remaining }
    // The export has no Builder Base builder count: a third builder is assumed from Builder Hall 10, and any extra running job raises it.
    val builderTotal = maxOf(if ((builderHall ?: 0) >= 10) 3 else 2, model.bbRows.size)
    val builderBusy = model.bbRows.count { it.kind == RowKind.RUNNING }
    val builderNext = if (builderBusy < builderTotal) stringResource(R.string.stat_free_now)
    else model.bbRows.filter { it.kind == RowKind.RUNNING }.minOfOrNull { it.remaining }?.let { Countdown.text(it, dayUnit) } ?: "—"
    val roadText = rememberRoadPercent(export, true)
    val starLab = model.starLabRow?.takeIf { it.kind == RowKind.RUNNING }
    val starLabText = starLab?.let { Countdown.text(it.remaining, dayUnit) } ?: stringResource(R.string.stat_free_now)

    GlassCard(
        modifier = modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(
            containerColor = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(model.playerName, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        listOfNotNull(
                            builderHall?.let { stringResource(R.string.bb_hall, it) },
                            stringResource(R.string.filter_bb),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    online?.let { BuilderProfileLine(it) }
                }
                if (picture != null) {
                    Spacer12()
                    Image(picture, contentDescription = null, modifier = Modifier.iconTile(96.dp))
                }
            }
            next?.let {
                Text(
                    stringResource(R.string.next_finish, it.name, Countdown.text(it.remaining, dayUnit)),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { onJump(it) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(stringResource(R.string.stat_builders), "$builderBusy / $builderTotal", MaterialTheme.colorScheme.primary, Modifier.weight(1f), compact = true)
                StatTile(stringResource(R.string.stat_next_free), builderNext, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f), compact = true)
                StatTile(stringResource(R.string.stat_star_lab_short), starLabText, MaterialTheme.colorScheme.secondary, Modifier.weight(1f), compact = true)
            }
            online?.let { BuilderProfileTiles(it, roadText, picture) }
            if (failed || !autoSync || last != null) SyncFooter(last, busy, onSync)
        }
    }
}

@Composable
private fun Spacer12() = androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))

/** Builder Base league badge and name, then the clan badge and name; the badge is simply left out if its picture is not available. */
@Composable
private fun BuilderProfileLine(p: com.killersparrow1.clashtrackers.online.PlayerResponse) {
    val league = p.builderBaseLeague?.name?.takeIf { it.isNotBlank() }
    val badge = rememberRemoteImage(builderLeagueUrl(league))
    val clanBadge = rememberRemoteImage(p.clan?.badgeUrls?.small, p.clan?.badgeUrls?.medium, p.clan?.badgeUrls?.large)
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        badge?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
        Text(league ?: stringResource(R.string.profile_no_league), style = MaterialTheme.typography.bodyMedium, color = grey)
        Text("·", style = MaterialTheme.typography.bodyMedium, color = grey)
        if (p.clan != null) {
            clanBadge?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
            Text(p.clan.name, style = MaterialTheme.typography.bodyMedium, color = grey, maxLines = 1)
        } else {
            Text(stringResource(R.string.profile_no_clan), style = MaterialTheme.typography.bodyMedium, color = grey)
        }
    }
}


/** ClashKing names the files leagues/builder-base/<name>_league[_<tier number>].png, the game's roman numerals written as digits. */
internal fun builderLeagueUrl(league: String?): String? {
    val parts = league?.trim()?.lowercase()?.split(Regex("\\s+"))?.takeIf { it.isNotEmpty() && it[0].isNotBlank() } ?: return null
    val roman = mapOf("i" to "1", "ii" to "2", "iii" to "3", "iv" to "4", "v" to "5")
    val tier = roman[parts.last()]
    val slug = (if (tier != null) parts.dropLast(1) + tier else parts).joinToString("_").replace(Regex("[^a-z0-9]+"), "_").trim('_')
    return "https://assets.clashk.ing/leagues/builder-base/$slug.png"
}


private val roadCache = HashMap<String, Double>()
private val pagerHeights = HashMap<String, Int>()

/** "62%": how far the village is on the Road to max (the Builder Base against its Builder Hall), worked out off the main thread; null until ready. */
@Composable
internal fun rememberRoadPercent(export: com.killersparrow1.clashtrackers.core.VillageExport?, builderBase: Boolean): String? {
    val context = LocalContext.current
    val maxData = remember(MaxDataStore.version) { MaxDataStore.get(context) }
    val cacheKey = export?.let { "${it.tag}|${it.timestamp}|$builderBase|${System.identityHashCode(maxData)}" }
    val done by androidx.compose.runtime.produceState<Double?>(cacheKey?.let { roadCache[it] }, cacheKey) {
        if (cacheKey == null || export == null) { value = null; return@produceState }
        roadCache[cacheKey]?.let { value = it; return@produceState }
        val d = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.killersparrow1.clashtrackers.core.RoadToMaxCalc.compute(maxData, export, builderBase)?.overallDone }
        if (d != null) roadCache[cacheKey] = d
        value = d
    }
    return done?.let { "${(it * 100).toInt().coerceIn(0, 100)}%" }
}
