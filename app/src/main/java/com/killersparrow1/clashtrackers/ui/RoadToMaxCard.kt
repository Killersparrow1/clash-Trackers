@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.killersparrow1.clashtrackers.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.killersparrow1.clashtrackers.core.RoadItem
import com.killersparrow1.clashtrackers.core.RoadToMax
import androidx.compose.foundation.Image
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.Countdown
import com.killersparrow1.clashtrackers.core.MaxData
import com.killersparrow1.clashtrackers.core.RoadToMaxCalc
import com.killersparrow1.clashtrackers.core.RoadTotals
import com.killersparrow1.clashtrackers.core.VillageExport
import com.killersparrow1.clashtrackers.data.MaxDataStore
import com.killersparrow1.clashtrackers.widget.WidgetIcons
import java.util.Locale

/**
 * "Road to max": time and resources still needed to max out the current Town Hall, from the village export and the
 * bundled game data, as a summary, the time and resources left, and one card per group (buildings, walls, heroes,
 * laboratory, pets) with how much of it is done. Estimates: base times and costs, no potions, helpers, events or
 * Gold Pass.
 */
@Composable
internal fun RoadToMaxCard(export: VillageExport?, builders: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val data = remember(MaxDataStore.version) { MaxDataStore.get(context) }
    // The calculation walks every item of the game data, so it runs off the main thread instead of stalling a swipe to this page.
    // A village with a Builder Hall can switch between its two villages; the Builder Base is measured against the Builder Hall.
    val hasBb = remember(export) { export?.let { com.killersparrow1.clashtrackers.core.Bedtime.builderHall(it) } != null }
    val bb = RoadVillage.builderBase && hasBb
    val ownTownHall = export?.townHallLevel
    val target = if (bb || ownTownHall == null) null else RoadVillage.targetTownHall(context).takeIf { it > ownTownHall }
    val roadState by produceState<RoadToMax?>(null, export, data, bb, target) {
        value = export?.let { e -> withContext(Dispatchers.Default) { RoadToMaxCalc.compute(data, e, bb, target) } }
    }
    val road = roadState ?: return
    val dayUnit = stringResource(R.string.time_day_short)
    // The Builder Base always has two builders.
    val n = if (bb) 2 else builders.coerceAtLeast(1)
    val timed = road.builderWork + road.lab + road.pets
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    val selected = selectedId?.let { id -> road.items.firstOrNull { it.id == id } }

    // Only one group is open at a time: opening one closes the other.
    val openGroup = rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.runtime.CompositionLocalProvider(LocalRoadOpenGroup provides openGroup, LocalRoadBb provides bb) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CollapsibleCard(
            if (bb) stringResource(R.string.road_title_bb, road.townHall) else stringResource(R.string.road_title, road.townHall),
            "road_summary", alwaysOpen = true,
        ) {
            ProgressLine(road.overallDone, large = true)
        }

        if (!bb && ownTownHall != null) TargetTownHallRow(ownTownHall, data.maxTownHall)

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.road_search_hint)) },
            trailingIcon = { if (query.isNotEmpty()) Text("✕", modifier = Modifier.clickable { query = "" }.padding(12.dp)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = MaterialTheme.shapes.extraLarge,
        )
        val q = query.trim()
        if (q.isNotEmpty()) {
            val found = road.items.filter { it.name?.contains(q, ignoreCase = true) == true }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (found.isEmpty()) stringResource(R.string.road_search_none) else stringResource(R.string.road_search_results, found.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (found.isNotEmpty()) ItemGrid(found, onItem = { selectedId = it.id })
                }
            }
        }

        CollapsibleCard(stringResource(R.string.road_time_left), "road_time_left", alwaysOpen = true) {
            RoadRow(
                label = stringResource(R.string.road_builders_x, n),
                value = formatDuration(road.builderSeconds(n), dayUnit),
                detail = if (n > 1 && road.builderWork.seconds > 0)
                    stringResource(R.string.road_builders_work, n, formatDuration(road.builderWork.seconds, dayUnit))
                else null,
                buildingId = if (bb) 1000034 else 1000015,
            )
            if (bb) {
                if (road.lab.seconds > 0) RoadRow(stringResource(R.string.stat_star_lab), formatDuration(road.lab.seconds, dayUnit), buildingId = 1000046)
            } else {
                RoadRow(stringResource(R.string.road_lab), formatDuration(road.lab.seconds, dayUnit), buildingId = 1000007)
                RoadRow(stringResource(R.string.road_pets), formatDuration(road.pets.seconds, dayUnit), buildingId = 1000068)
            }
        }

        CollapsibleCard(stringResource(R.string.road_resources_left), "road_resources_left", alwaysOpen = true) {
            if (bb) {
                // The Builder Base has its own Gold and Elixir, with their own pictures.
                RoadRow(stringResource(R.string.resource_builder_gold), compact(timed.gold), iconRes = R.drawable.bb_gold)
                RoadRow(stringResource(R.string.resource_builder_elixir), compact(timed.elixir), iconRes = R.drawable.bb_elixir)
            } else {
                RoadRow(stringResource(R.string.resource_gold), compact(timed.gold), iconRes = R.drawable.road_gold)
                RoadRow(stringResource(R.string.resource_elixir), compact(timed.elixir), iconRes = R.drawable.road_elixir)
            }
            if (!bb) RoadRow(stringResource(R.string.resource_dark_elixir), compact(timed.darkElixir), iconRes = R.drawable.road_dark_elixir)
            if (road.walls.goldOrElixir > 0) {
                RoadRow(stringResource(R.string.road_gold_or_elixir), compact(road.walls.goldOrElixir), iconRes = R.drawable.road_gold)
            }
        }

        fun items(group: Char) = road.items.filter { it.group == group }
        CategoryCard(
            title = stringResource(R.string.road_buildings), buildingId = if (bb) 1000034 else 1000015,
            done = road.work.buildings.done,
            seconds = road.buildings.seconds / n, remaining = road.buildings, dayUnit = dayUnit, items = items('b'), onItem = { selectedId = it.id },
        )
        CategoryCard(
            title = stringResource(R.string.road_defences), buildingId = if (bb) 1000044 else 1000008,
            done = road.work.defences.done,
            seconds = road.defences.seconds / n, remaining = road.defences, dayUnit = dayUnit, items = items('d'), onItem = { selectedId = it.id },
        )
        if (!bb && road.items.any { it.group == 'c' }) CategoryCard(
            title = stringResource(R.string.road_crafted), buildingId = 1000097,
            done = road.work.crafted.done,
            seconds = maxOf(road.crafted.seconds / n, road.longestCraftedSeconds), remaining = road.crafted, dayUnit = dayUnit, items = items('c'), onItem = { selectedId = it.id },
        )
        if (road.items.any { it.group == 't' }) CategoryCard(
            title = stringResource(R.string.road_traps), buildingId = if (bb) 12000013 else 12000002,
            done = road.work.traps.done,
            seconds = road.traps.seconds / n, remaining = road.traps, dayUnit = dayUnit, items = items('t'), onItem = { selectedId = it.id },
        )
        // Walls come in several levels at once: one tile per level you have, so each type shows with its own count.
        // The Builder Base has its own walls (the data has them once it has been refreshed from ClashKing).
        if (!bb || road.items.any { it.group == 'w' }) CategoryCard(
            title = stringResource(R.string.road_walls), buildingId = if (bb) 1000033 else 1000010,
            done = road.work.walls.done,
            seconds = null, remaining = road.walls, dayUnit = dayUnit,
            items = items('w').flatMap { w ->
                w.levels.groupingBy { it }.eachCount().toSortedMap(reverseOrder())
                    .map { (level, copies) -> RoadItem(w.id, 'w', List(copies) { level }, w.maxLevel, w.name) }
            },
            onItem = { selectedId = it.id },
        )
        CategoryCard(
            title = stringResource(R.string.road_heroes), buildingId = 1000071,
            done = road.work.heroes.done,
            seconds = road.heroSeconds(n), remaining = road.heroes, dayUnit = dayUnit, items = items('h'), onItem = { selectedId = it.id },
        )
        CategoryCard(
            title = stringResource(R.string.road_troops), buildingId = if (bb) 1000046 else 1000007,
            done = road.work.troops.done,
            seconds = road.troops.seconds, remaining = road.troops, dayUnit = dayUnit, items = items('l'), onItem = { selectedId = it.id },
        )
        if (!bb) CategoryCard(
            title = stringResource(R.string.road_spells), buildingId = 1000020,
            done = road.work.spells.done,
            seconds = road.spells.seconds, remaining = road.spells, dayUnit = dayUnit, items = items('x'), onItem = { selectedId = it.id },
        )
        if (!bb) CategoryCard(
            title = stringResource(R.string.road_siege), buildingId = 1000059,
            done = road.work.siege.done,
            seconds = road.siege.seconds, remaining = road.siege, dayUnit = dayUnit, items = items('m'), onItem = { selectedId = it.id },
        )
        if (!bb) CategoryCard(
            title = stringResource(R.string.road_equipment), buildingId = 1000070,
            done = road.work.equipment.done,
            seconds = null, remaining = road.equipment, dayUnit = dayUnit, items = items('e'), onItem = { selectedId = it.id },
        )
        if (!bb) CategoryCard(
            title = stringResource(R.string.road_pets), buildingId = 1000068,
            done = road.work.pets.done,
            seconds = road.pets.seconds, remaining = road.pets, dayUnit = dayUnit, items = items('p'), onItem = { selectedId = it.id },
        )

        if (selected != null) ItemSheet(selected, data, road.townHall, dayUnit, bb) { selectedId = null }

        Text(
            stringResource(R.string.road_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    }
}

/** True while the Builder Base view is shown, so costs use the Builder Base gold and elixir pictures. */
private val LocalRoadBb = androidx.compose.runtime.compositionLocalOf { false }

private val LocalRoadOpenGroup = androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.MutableState<String?>?> { null }

/** One group of upgrades: picture, name, share done, a bar, the time left (or "No timer") and the cost left. */
@Composable
private fun CategoryCard(
    title: String,
    buildingId: Int,
    done: Double?,
    /** Null for upgrades that take no time (walls). */
    seconds: Long?,
    remaining: RoadTotals,
    dayUnit: String,
    /** Every item of the group; tapping the card opens them as a grid of pictures with their levels. */
    items: List<RoadItem> = emptyList(),
    onItem: (RoadItem) -> Unit = {},
) {
    val group = LocalRoadOpenGroup.current
    var ownOpen by rememberSaveable(title) { mutableStateOf(false) }
    val open = if (group != null) group.value == title else ownOpen
    val toggle: () -> Unit = {
        if (group != null) {
            group.value = if (open) null else title
        } else {
            ownOpen = !open
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier.fillMaxWidth().then(if (items.isNotEmpty()) Modifier.clickable { toggle() } else Modifier).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BuildingImage(buildingId, 40.dp)
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f))
                Text(percentText(done), style = MaterialTheme.typography.titleMedium)
                if (items.isNotEmpty()) Text(if (open) "▴" else "▾", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ProgressLine(done, large = false, showPercent = false)
            if (items.isNotEmpty()) {
                val left = items.sumOf { it.levelsLeft }
                Text(
                    stringResource(R.string.road_levels_left, left),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.road_time), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
                Text(
                    if (seconds != null && remaining.seconds > 0) formatDuration(seconds, dayUnit) else stringResource(R.string.road_no_timer),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.road_cost_label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val bbView = LocalRoadBb.current
                    CostChip(if (bbView) R.drawable.bb_gold else R.drawable.road_gold, remaining.gold)
                    CostChip(if (bbView) R.drawable.bb_elixir else R.drawable.road_elixir, remaining.elixir)
                    CostChip(R.drawable.road_dark_elixir, remaining.darkElixir)
                    if (remaining.goldOrElixir > 0) {
                        // Walls: Gold or Elixir, shown as the two drops together.
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Image(painterResource(R.drawable.road_gold), contentDescription = null, modifier = Modifier.size(20.dp))
                            Image(painterResource(R.drawable.road_elixir), contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(compact(remaining.goldOrElixir), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    if (remaining.shinyOre + remaining.glowyOre + remaining.starryOre > 0) {
                        // Hero equipment is paid in ore, which has no picture here.
                        Text(oreText(remaining), style = MaterialTheme.typography.titleSmall)
                    } else if (remaining.gold + remaining.elixir + remaining.darkElixir + remaining.goldOrElixir == 0L) {
                        Text("—", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            AnimatedVisibility(open && items.isNotEmpty()) { ItemGrid(items, onItem) }
        }
    }
}

/** The group's items as pictures: the level you have (the lowest copy), "×N" when there are several copies. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemGrid(items: List<RoadItem>, onItem: (RoadItem) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sorted = remember(items) { items.sortedWith(compareByDescending<RoadItem> { it.levelsLeft }.thenBy { it.id }.thenByDescending { it.lowest }) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    // As many tiles per row as fit at least 58 dp wide, then widened a little so the row has no leftover gap.
    val gap = 8.dp
    val columns = ((maxWidth + gap) / (58.dp + gap)).toInt().coerceAtLeast(1)
    val tile = (maxWidth - gap * (columns - 1)) / columns
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (item in sorted) {
            val picture = remember(item.id, item.lowest, tile, MaxDataStore.version) {
                WidgetIcons.get(context).bitmapForLevel(item.id, item.lowest.coerceAtLeast(1), with(density) { tile.roundToPx() })?.asImageBitmap()
            }
            // Not unlocked yet (no copy at level 1 or more): shown in black and white.
            val locked = item.levels.all { it == 0 }
            val edge = if (item.maxed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(
                Modifier.size(tile).border(1.5.dp, edge, RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp)).clickable { onItem(item) },
            ) {
                if (picture != null) Image(
                    picture, contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                    alpha = if (locked) 0.7f else 1f,
                    colorFilter = if (locked) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                )
                // Crafted Defense modules share their defense's picture, so the module's initials tell them apart.
                if (item.group == 'c') item.name?.let { n ->
                    Text(
                        n.split(' ', '-').mapNotNull { it.firstOrNull() }.take(3).joinToString(""),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 2.dp),
                    )
                }
                if (item.count > 1) Text(
                    "×${item.count}", style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp),
                )
                if (item.maxed) MaxedLevelBadge(
                    item.lowest.toString(),
                    Modifier.align(Alignment.BottomStart).padding(3.dp),
                ) else Text(
                    item.lowest.toString(), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.BottomStart).padding(3.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
    }
}

/** A maxed level: the flaming gold frame picture with the level in white, outlined, in the middle of its body. */
@Composable
private fun MaxedLevelBadge(text: String, modifier: Modifier = Modifier, width: androidx.compose.ui.unit.Dp = 21.dp, height: androidx.compose.ui.unit.Dp = 29.dp, small: Boolean = false) {
    Box(modifier.size(width = width, height = height)) {
        Image(
            painterResource(R.drawable.road_maxed_badge), contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
        )
        Text(
            text,
            style = (if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
                color = androidx.compose.ui.graphics.Color.White,
                shadow = androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color(0xFF3A1A00), androidx.compose.ui.geometry.Offset(0f, 0f), 5f),
            ),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (small) 1.dp else 3.dp),
        )
    }
}

/** Icon and amount, shown only when there is something to pay. */
@Composable
private fun CostChip(@DrawableRes icon: Int, amount: Long) {
    if (amount <= 0) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
        Text(compact(amount), style = MaterialTheme.typography.titleSmall)
    }
}

/** A bar with the percentage next to it; nothing to do means a full bar. */
@Composable
private fun ProgressLine(done: Double?, large: Boolean, showPercent: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // The same wavy bar the Timers cards use.
        LinearWavyProgressIndicator(progress = { (done ?: 1.0).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.weight(1f))
        if (showPercent) {
            Text(
                percentText(done),
                style = if (large) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** Whole percent, rounded down so 99.6% never reads as finished. */
private fun percentText(done: Double?): String = "${((done ?: 1.0) * 100).toInt().coerceIn(0, 100)}%"

/** A building's picture from the bundled or downloaded icons; nothing when there is none. */
@Composable
private fun BuildingImage(buildingId: Int?, size: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val bitmap = remember(buildingId) {
        buildingId?.let { WidgetIcons.get(context).bitmapForLevel(it, null, with(density) { size.roundToPx() })?.asImageBitmap() }
    }
    if (bitmap != null) Image(bitmap, contentDescription = null, modifier = Modifier.iconTile(size)) else Spacer(Modifier.size(size))
}

/** One line of the card: a small picture (a building from the bundled icons, or a resource drawable), label and value. */
@Composable
private fun RoadRow(
    label: String,
    value: String,
    detail: String? = null,
    buildingId: Int? = null,
    @DrawableRes iconRes: Int? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val building = remember(buildingId) {
        buildingId?.let { WidgetIcons.get(context).bitmapForLevel(it, null, with(density) { 32.dp.roundToPx() })?.asImageBitmap() }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            building != null -> Image(building, contentDescription = null, modifier = Modifier.iconTile(32.dp))
            iconRes != null -> Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(32.dp).padding(2.dp))
            else -> Spacer(Modifier.size(32.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

/** "1,706 d" for a day or more, otherwise the usual clock text. */
private fun formatDuration(seconds: Long, dayUnit: String): String {
    val days = seconds / 86_400
    return if (days >= 1) String.format(Locale.US, "%,d %s", days, dayUnit) else Countdown.text(seconds, dayUnit)
}

/** 2,924,000,000 -> "2.92B", 47,000,000 -> "47.0M", 12,500 -> "12.5K". */
internal fun compact(n: Long): String = when {
    n >= 1_000_000_000 -> String.format(Locale.US, "%.2fB", n / 1e9)
    n >= 1_000_000 -> String.format(Locale.US, "%.1fM", n / 1e6)
    n >= 1_000 -> String.format(Locale.US, "%.1fK", n / 1e3)
    else -> n.toString()
}


/** Up to this many copies are drawn as small pictures (one per level) in the item sheet; more (walls, troops) stay a text line. */
private const val MAX_COPY_TILES = 12

/** What is left for one item: its picture, the level you have, the copies and the time and cost still to pay. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ItemSheet(item: RoadItem, data: MaxData, townHall: Int, dayUnit: String, builderBase: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // Builder Base costs are stored as resource 4 (gold) and 5 (elixir); shown here as gold and elixir.
    val steps = data.items[item.id]?.steps.orEmpty().map { if (builderBase) it.copy(resource = it.resource - 4) else it }
    val left = remember(item, data) {
        var t = RoadTotals()
        for (level in item.levels) for (i in level.coerceAtLeast(if (item.group == 'l' || item.group == 'x' || item.group == 'm' || item.group == 'e') 1 else 0) until item.maxLevel) {
            steps.getOrNull(i)?.let { t = t.add(it) }
        }
        t
    }
    val picture = remember(item.id, MaxDataStore.version) {
        WidgetIcons.get(context).bitmapForLevel(item.id, item.lowest.coerceAtLeast(1), with(density) { 72.dp.roundToPx() })?.asImageBitmap()
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (picture != null) Image(picture, contentDescription = null, modifier = Modifier.size(72.dp)) else Spacer(Modifier.size(72.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name ?: "#${item.id}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (builderBase) {
                            if (item.maxed) stringResource(R.string.road_item_maxed_bb, item.maxLevel, townHall)
                            else stringResource(R.string.road_item_level_bb, item.lowest, item.maxLevel, townHall)
                        } else if (item.maxed) stringResource(R.string.road_item_maxed, item.maxLevel, townHall)
                        else stringResource(R.string.road_item_level, item.lowest, item.maxLevel, townHall),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.count in 2..MAX_COPY_TILES) {
                // One small picture per level the copies are at (with ×N when several are), best first.
                Text(stringResource(R.string.road_item_copies, "").trim(), style = MaterialTheme.typography.bodyMedium)
                val tile = 46.dp
                val tilePx = with(density) { tile.roundToPx() }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((level, copies) in item.levels.groupingBy { it }.eachCount().toSortedMap(reverseOrder())) {
                        val copyPicture = remember(item.id, level, tilePx, MaxDataStore.version) {
                            WidgetIcons.get(context).bitmapForLevel(item.id, level.coerceAtLeast(1), tilePx)?.asImageBitmap()
                        }
                        val copyMaxed = level >= item.maxLevel
                        val copyLocked = level == 0
                        Box(
                            Modifier.size(tile)
                                .border(1.5.dp, if (copyMaxed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(10.dp)),
                        ) {
                            if (copyPicture != null) Image(
                                copyPicture, contentDescription = null,
                                modifier = Modifier.fillMaxSize().padding(3.dp),
                                alpha = if (copyLocked) 0.7f else 1f,
                                colorFilter = if (copyLocked) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                            )
                            if (copies > 1) Text(
                                "×$copies", style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 1.dp),
                            )
                            if (copyMaxed) MaxedLevelBadge(level.toString(), Modifier.align(Alignment.BottomStart).padding(2.dp), 15.dp, 21.dp, true)
                            else Text(
                                level.toString(), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.align(Alignment.BottomStart).padding(2.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            } else if (item.count > 1) {
                // Too many copies for pictures (walls, troops...): "Level 14 ×263", how many copies are at each level.
                Text(
                    stringResource(R.string.road_item_copies, item.levels.groupingBy { it }.eachCount().toSortedMap(reverseOrder())
                        .entries.joinToString(", ") { "${it.key} ×${it.value}" }),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (item.maxed) Text(
                stringResource(R.string.road_item_congrats),
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
            ) else Text(stringResource(R.string.road_levels_left, item.levelsLeft), style = MaterialTheme.typography.bodyMedium)
            if (left.seconds > 0) Text(stringResource(R.string.road_item_time, formatDuration(left.seconds, dayUnit)), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CostChip(if (builderBase) R.drawable.bb_gold else R.drawable.road_gold, left.gold)
                CostChip(if (builderBase) R.drawable.bb_elixir else R.drawable.road_elixir, left.elixir)
                CostChip(R.drawable.road_dark_elixir, left.darkElixir)
                if (left.goldOrElixir > 0) Text(compact(left.goldOrElixir), style = MaterialTheme.typography.titleSmall)
                if (left.shinyOre + left.glowyOre + left.starryOre > 0) Text(oreText(left), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** "Shiny 1.3M  Glowy 93.1K  Starry 8.3K": hero equipment is paid in ore, which has no picture here. */
@Composable
private fun oreText(t: RoadTotals): String {
    val shiny = stringResource(R.string.ore_shiny)
    val glowy = stringResource(R.string.ore_glowy)
    val starry = stringResource(R.string.ore_starry)
    return listOf(shiny to t.shinyOre, glowy to t.glowyOre, starry to t.starryOre)
        .filter { it.second > 0 }.joinToString("  ") { "${it.first} ${compact(it.second)}" }
}

/** Which village Road to max shows; set by the switch in the app header and read by the page. */
object RoadVillage {
    var builderBase by androidx.compose.runtime.mutableStateOf(false)

    private var target by androidx.compose.runtime.mutableIntStateOf(-1) // -1: not read from the phone yet

    /** The Town Hall the Road to max is measured against, 0 for the village's own; kept on the phone. */
    fun targetTownHall(c: android.content.Context): Int {
        val now = target
        if (now >= 0) return now
        return c.applicationContext.getSharedPreferences("road_prefs", android.content.Context.MODE_PRIVATE).getInt("target_th", 0)
    }

    fun setTargetTownHall(c: android.content.Context, value: Int) {
        target = value
        c.applicationContext.getSharedPreferences("road_prefs", android.content.Context.MODE_PRIVATE).edit().putInt("target_th", value).apply()
    }
}

/** A row of chips to measure the road against a later Town Hall: the village's own (now) up to the highest one in the game data. */
@Composable
private fun TargetTownHallRow(own: Int, max: Int) {
    val context = LocalContext.current
    val saved = RoadVillage.targetTownHall(context)
    val chosen = if (saved > own) saved.coerceAtMost(max) else own
    val levels = (own..max.coerceAtLeast(own)).toList()
    if (levels.size < 2) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.road_target_label), style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(levels.size) { i ->
                val level = levels[i]
                androidx.compose.material3.FilterChip(
                    selected = level == chosen,
                    onClick = { RoadVillage.setTargetTownHall(context, if (level == own) 0 else level) },
                    label = { Text(if (level == own) stringResource(R.string.road_target_now, level) else level.toString()) },
                )
            }
        }
    }
}

/**
 * The Home Village / Builder Base switch for the header of the Road to max tab: a Material 3 segmented toggle whose two
 * segments are the Town Hall and the Builder Hall pictures at the account's levels. Tap a segment, or swipe sideways on the
 * switch (left for the Builder Base, right for the Home Village). Nothing is drawn unless there is [visible] reason and the
 * account has a Builder Hall.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun RoadVillageSwitch(export: VillageExport?, visible: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val townHall = export?.townHallLevel
    val builderHall = remember(export) { export?.let { com.killersparrow1.clashtrackers.core.Bedtime.builderHall(it) } }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible && builderHall != null,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.9f),
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.9f),
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val px = with(density) { 24.dp.roundToPx() }
        val icons = remember { com.killersparrow1.clashtrackers.widget.WidgetIcons.get(context) }
        val homePicture = remember(townHall) { icons.townHall(townHall, px)?.asImageBitmap() }
        val builderPicture = remember(builderHall, MaxDataStore.version) { icons.bitmapForLevel(1000034, builderHall, px)?.asImageBitmap() }
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        fun choose(bb: Boolean) {
            if (RoadVillage.builderBase == bb) return
            RoadVillage.builderBase = bb
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
        }
        var dragged by remember { mutableFloatStateOf(0f) }
        val stepPx = with(density) { 20.dp.toPx() }
        androidx.compose.material3.SingleChoiceSegmentedButtonRow(
            Modifier.width(128.dp).pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { dragged = 0f },
                    onDragCancel = { dragged = 0f },
                ) { change, amount ->
                    change.consume()
                    dragged += amount
                    if (kotlin.math.abs(dragged) >= stepPx) {
                        choose(dragged < 0)
                        dragged = 0f
                    }
                }
            },
        ) {
            listOf(false to homePicture, true to builderPicture).forEachIndexed { index, (bb, picture) ->
                SegmentedButton(
                    selected = RoadVillage.builderBase == bb,
                    onClick = { choose(bb) },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                    icon = {},
                    label = {
                        if (picture != null) Image(picture, contentDescription = null, modifier = Modifier.size(24.dp))
                    },
                    modifier = Modifier.weight(1f).semantics {
                        contentDescription = context.getString(if (bb) R.string.filter_bb else R.string.road_home_village)
                    },
                )
            }
        }
    }
}
