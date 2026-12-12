package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Image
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
    selectedTag: String?, builderHall: Int?, onPage: (Boolean) -> Unit,
) {
    val online = rememberOnlineProfile(selectedTag)
    val hasBb = builderHall != null || model.bbRows.isNotEmpty() || model.starLabRow != null || (online?.builderHallLevel ?: 0) > 0
    if (!hasBb) {
        VillageOverviewCard(model, last, busy, onSync, onPickTheme, selectedTag)
        return
    }
    val state = rememberPagerState { 2 }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(state) {
        var first = true
        snapshotFlow { state.settledPage }.collect { page ->
            if (first) first = false else {
                // A light tick when a card snaps into place.
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
                onPage(page == 1)
            }
        }
    }
    val density = LocalDensity.current
    var homeHeight by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(state = state, pageSpacing = 12.dp, verticalAlignment = Alignment.Top) { page ->
            Box(
                Modifier.graphicsLayer {
                    // The page leaving shrinks and fades while the next one grows in.
                    val away = ((state.currentPage - page) + state.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    val scale = 1f - 0.08f * away
                    scaleX = scale; scaleY = scale
                    alpha = 1f - 0.5f * away
                },
            ) {
                if (page == 0) {
                    Box(Modifier.onSizeChanged { homeHeight = it.height }) {
                        VillageOverviewCard(model, last, busy, onSync, onPickTheme, selectedTag)
                    }
                } else {
                    BuilderBaseCard(
                        model, builderHall ?: online?.builderHallLevel?.takeIf { it > 0 }, last, busy, onSync, selectedTag,
                        Modifier.heightIn(min = with(density) { homeHeight.toDp() }),
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(2) { i ->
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
    selectedTag: String?, modifier: Modifier = Modifier,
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
    val builderTotal = maxOf(2, model.bbRows.size)
    val builderBusy = model.bbRows.count { it.kind == RowKind.RUNNING }
    val builderNext = if (builderBusy < builderTotal) stringResource(R.string.stat_free_now)
    else model.bbRows.filter { it.kind == RowKind.RUNNING }.minOfOrNull { it.remaining }?.let { Countdown.text(it, dayUnit) } ?: "—"
    val starLab = model.starLabRow?.takeIf { it.kind == RowKind.RUNNING }
    val starLabText = starLab?.let { Countdown.text(it.remaining, dayUnit) } ?: stringResource(R.string.stat_free_now)

    Card(
        modifier = modifier.fillMaxWidth(),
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
                    online?.let { p ->
                        Text(
                            listOfNotNull(
                                p.builderBaseLeague?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.profile_no_league),
                                p.clan?.name?.takeIf { it.isNotBlank() },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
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
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(stringResource(R.string.stat_builders), "$builderBusy / $builderTotal", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatTile(stringResource(R.string.stat_next_free), builderNext, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                StatTile(stringResource(R.string.stat_star_lab), starLabText, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
            online?.let { BuilderProfileTiles(it) }
            if (failed || !autoSync || last != null) SyncFooter(last, busy, onSync)
        }
    }
}

@Composable
private fun Spacer12() = androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
