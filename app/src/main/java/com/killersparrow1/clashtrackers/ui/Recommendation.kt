package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.Bedtime
import com.killersparrow1.clashtrackers.core.MaxData
import com.killersparrow1.clashtrackers.core.RoadItem
import com.killersparrow1.clashtrackers.core.RoadToMax
import com.killersparrow1.clashtrackers.core.VillageExport
import com.killersparrow1.clashtrackers.data.Names

/** One suggestion: the item, the level its next upgrade reaches, and what that upgrade takes. */
internal data class Suggestion(val item: RoadItem, val nextLevel: Int, val seconds: Long, val cost: Long, val resource: Int, val chainSeconds: Long)

/** Which slot an item competes for: builders (buildings, defences, heroes, traps), the laboratory or the pet house. */
internal fun slotOf(group: Char): Int? = when (group) {
    'b', 'd', 'h', 't' -> 0
    'l', 'x', 'm' -> 1
    'p' -> 2
    else -> null
}

/**
 * For each slot, the item with the most upgrade time still to do that is not being upgraded now. Long chains decide how
 * soon the village can be maxed, so they are best started first. Pure: it only reads the road, the export and the game data.
 */
internal fun suggestUpgrades(road: RoadToMax, export: VillageExport?, data: MaxData): List<Suggestion?> {
    val busy = export?.upgradingLevels?.keys.orEmpty()
    val best = arrayOfNulls<Suggestion>(3)
    for (item in road.items) {
        val slot = slotOf(item.group) ?: continue
        if (item.maxed || item.id in busy) continue
        val steps = data.items[item.id]?.steps ?: continue
        // Heroes, troops, spells, siege machines and pets that are not owned yet are unlocked elsewhere, not upgraded.
        val level = item.lowest
        if (level == 0 && item.group in "hlxmp") continue
        if (level >= item.maxLevel || level >= steps.size) continue
        val chain = (level until item.maxLevel).sumOf { steps.getOrNull(it)?.seconds ?: 0L }
        val next = steps[level]
        if (chain <= 0L) continue
        if (best[slot] == null || chain > best[slot]!!.chainSeconds) {
            best[slot] = Suggestion(item, level + 1, next.seconds, next.cost, next.resource, chain)
        }
    }
    return best.toList()
}

@Composable
internal fun RecommendationCard(road: RoadToMax, export: VillageExport?, data: MaxData) {
    val context = LocalContext.current
    val picks = remember(road, export, data) { suggestUpgrades(road, export, data) }
    if (picks.all { it == null }) return
    val names = remember { Names.get(context) }
    val slotLabels = listOf(R.string.rec_builder, R.string.rec_lab, R.string.rec_pets)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.game_builder_potion), contentDescription = null, modifier = Modifier.size(28.dp))
                Text(stringResource(R.string.rec_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            picks.forEachIndexed { i, s ->
                if (s == null) return@forEachIndexed
                val resource = when (s.resource) {
                    0 -> stringResource(R.string.resource_gold)
                    1 -> stringResource(R.string.resource_elixir)
                    2 -> stringResource(R.string.resource_dark_elixir)
                    else -> null
                }
                Column {
                    Text(stringResource(slotLabels[i]), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(
                        stringResource(R.string.rec_line, s.item.name ?: names.name(s.item.id), s.nextLevel),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    val time = if (s.seconds > 0) Bedtime.durationLabel(s.seconds) else null
                    val cost = if (s.cost > 0 && resource != null) "${compact(s.cost)} $resource" else null
                    val detail = listOfNotNull(time, cost).joinToString(" · ")
                    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            Text(stringResource(R.string.rec_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
