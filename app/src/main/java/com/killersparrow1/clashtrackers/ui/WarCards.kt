package com.killersparrow1.clashtrackers.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.Bedtime
import com.killersparrow1.clashtrackers.core.WarAttackLine
import com.killersparrow1.clashtrackers.core.WarWidgetLogic
import com.killersparrow1.clashtrackers.online.CocApi
import com.killersparrow1.clashtrackers.online.CurrentWarResponse
import com.killersparrow1.clashtrackers.online.GoldPassResponse
import com.killersparrow1.clashtrackers.online.WarClan
import java.util.Locale

/** True when the war answer is one worth showing (preparation or battle day, or just ended). */
internal fun CurrentWarResponse.isLive() = state == "preparation" || state == "inWar" || state == "warEnded"

/** Clash > Events: the clan's current war from the official game servers. */
@Composable
internal fun WarCard(war: CurrentWarResponse, now: Long) {
    val start = CocApi.parseTime(war.startTime)
    val end = CocApi.parseTime(war.endTime)
    val title = when (war.state) {
        "preparation" -> R.string.war_preparation
        "inWar" -> R.string.war_battle
        else -> R.string.war_ended
    }
    val until = when (war.state) { "preparation" -> start; "inWar" -> end; else -> null }
    // Tap to open every attack and defence of this war (nothing has happened yet during preparation).
    val canOpen = war.state != "preparation"
    var open by rememberSaveable { mutableStateOf(false) }
    GlassCard(
        Modifier.fillMaxWidth().wiggleOnTap().then(if (canOpen) Modifier.clickable { open = !open } else Modifier),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(R.drawable.game_clan_war), contentDescription = null, modifier = Modifier.size(36.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    if (war.teamSize > 0) {
                        Text(
                            (if (war.cwl) stringResource(R.string.war_cwl_prefix) + " · " else "") + stringResource(R.string.war_size, war.teamSize, war.teamSize),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (until != null) {
                    Text(
                        stringResource(if (war.state == "preparation") R.string.war_starts_in else R.string.war_ends_in, Bedtime.durationLabel((until - now).coerceAtLeast(0))),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (canOpen) Text(if (open) "▴" else "▾", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Side(war.clan, Modifier.weight(1f))
                Text(stringResource(R.string.war_vs), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Side(war.opponent, Modifier.weight(1f))
            }
            AnimatedVisibility(open && canOpen) { WarDetails(war) }
        }
    }
}

/** Every attack of the war: ours (attack) and the ones made against us (defence), newest first. */
@Composable
private fun WarDetails(war: CurrentWarResponse) {
    val lines = remember(war) { WarWidgetLogic.build(war, null).history }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        AttackSection(R.drawable.game_sword, R.string.war_details_ours, lines.filter { it.ours })
        HorizontalDivider()
        AttackSection(R.drawable.game_shield, R.string.war_details_theirs, lines.filterNot { it.ours })
    }
}

@Composable
private fun AttackSection(icon: Int, title: Int, lines: List<WarAttackLine>) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text("${lines.size}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (lines.isEmpty()) {
        Text(stringResource(R.string.war_details_none), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    lines.forEach { a ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.war_details_line, a.attacker, a.defender.ifBlank { "?" }),
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Image(painterResource(R.drawable.game_war_star), contentDescription = null, modifier = Modifier.size(16.dp))
            Text("${a.stars}", style = MaterialTheme.typography.bodyMedium)
            Text("${a.percent}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun Side(c: WarClan?, modifier: Modifier) {
    val badge = rememberRemoteImage(c?.badgeUrls?.small ?: c?.badgeUrls?.medium)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        badge?.let { Image(it, contentDescription = null, modifier = Modifier.size(40.dp)) }
        Text(c?.name ?: "", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Image(painterResource(R.drawable.game_war_star), contentDescription = null, modifier = Modifier.size(22.dp))
            Text("${c?.stars ?: 0}", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            String.format(Locale.US, "%.1f%%", c?.destructionPercentage ?: 0.0),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Shown instead of the war when the player is not in a clan. */
@Composable
internal fun JoinClanCard() {
    GlassCard(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.game_clan_war), contentDescription = null, modifier = Modifier.size(36.dp))
            Text(stringResource(R.string.war_join_clan), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * The season (Gold Pass) countdown. The exact times come from the game servers when they are on; without them the
 * season end that ClashKing gave is used, and with neither nothing is shown.
 */
@Composable
internal fun GoldPassCard(official: GoldPassResponse?, fallbackEnd: Long?, now: Long) {
    val start = CocApi.parseTime(official?.startTime)
    val end = CocApi.parseTime(official?.endTime) ?: fallbackEnd ?: return
    if (end <= now) return
    GlassCard(
        Modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(R.drawable.game_gold_pass), contentDescription = null, modifier = Modifier.size(44.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.gold_pass_season_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (official?.endTime != null) R.string.gold_pass_exact else R.string.gold_pass_estimated),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(stringResource(R.string.clash_ev_ends_in, Bedtime.durationLabel(end - now)), style = MaterialTheme.typography.headlineSmall)
            if (start != null && end > start) {
                LinearProgressIndicator(progress = { ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}


/** The player's own part in the war: attacks used, stars and best destruction, with a warning while attacks are left. */
@Composable
internal fun WarPerformanceCard(war: CurrentWarResponse, playerTag: String?) {
    val me = CocApi.normaliseTag(playerTag ?: "") ?: return
    val member = war.clan?.members?.firstOrNull { CocApi.normaliseTag(it.tag) == me } ?: return
    if (war.state == "preparation") return
    val allowed = war.attacksPerMember.takeIf { it > 0 } ?: if (war.cwl) 1 else 2
    val attacks = member.attacks.orEmpty()
    val left = (allowed - attacks.size).coerceAtLeast(0)
    GlassCard(
        Modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(
            containerColor = if (left > 0 && war.state == "inWar") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(painterResource(R.drawable.game_sword), contentDescription = null, modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.war_you_title), style = MaterialTheme.typography.titleMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                PerfStat("${attacks.size}/$allowed", stringResource(R.string.war_you_attacks))
                PerfStat("${attacks.sumOf { it.stars }}", stringResource(R.string.war_you_stars))
                PerfStat(
                    if (attacks.isEmpty()) "-" else String.format(Locale.US, "%.0f%%", attacks.maxOf { it.destructionPercentage }),
                    stringResource(R.string.war_you_best),
                )
            }
            if (left > 0 && war.state == "inWar") {
                Text(
                    pluralStringResource(R.plurals.war_you_left, left, left),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun PerfStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
