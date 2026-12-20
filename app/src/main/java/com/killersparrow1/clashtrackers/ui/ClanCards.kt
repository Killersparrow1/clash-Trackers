package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.Bedtime
import com.killersparrow1.clashtrackers.online.CocApi
import com.killersparrow1.clashtrackers.online.ClanResponse
import com.killersparrow1.clashtrackers.online.RaidSeason
import com.killersparrow1.clashtrackers.online.WarLogEntry
import java.util.Locale

/** Clash > Events: the clan's page (name, level, war record) with its last wars underneath. */
@Composable
internal fun ClanCard(clan: ClanResponse, log: List<WarLogEntry>, logPrivate: Boolean) {
    val badge = rememberRemoteImage(clan.badgeUrls?.small ?: clan.badgeUrls?.medium)
    GlassCard(
        Modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (badge != null) Image(badge, contentDescription = null, modifier = Modifier.size(48.dp))
                else Image(painterResource(R.drawable.game_clan_castle), contentDescription = null, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(clan.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        stringResource(R.string.clan_level_members, clan.clanLevel, clan.members),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    clan.warLeague?.name?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (clan.isWarLogPublic || clan.warWins + clan.warLosses + clan.warTies > 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat(clan.warWins, stringResource(R.string.clan_wins), R.drawable.game_war_star)
                    Stat(clan.warLosses, stringResource(R.string.clan_losses), R.drawable.game_broken_sword)
                    Stat(clan.warTies, stringResource(R.string.clan_ties), R.drawable.game_sword)
                    Stat(clan.warWinStreak, stringResource(R.string.clan_streak), R.drawable.game_streak, iconSize = 26.dp)
                }
            }
            if (logPrivate) {
                Text(stringResource(R.string.clan_log_private), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (log.isNotEmpty()) {
                HorizontalDivider()
                Text(stringResource(R.string.clan_recent_wars), style = MaterialTheme.typography.titleSmall)
                log.take(5).forEach { LogRow(it) }
            }
        }
    }
}

@Composable
private fun Stat(value: Int, label: String, icon: Int? = null, iconSize: androidx.compose.ui.unit.Dp = 20.dp) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Every icon sits in the same 26 dp slot so the figures line up, whatever the size of the picture.
        if (icon != null) androidx.compose.foundation.layout.Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(iconSize))
        }
        Text("$value", style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LogRow(e: WarLogEntry) {
    val result = when (e.result) { "win" -> R.string.clan_result_win; "lose" -> R.string.clan_result_loss; "tie" -> R.string.clan_result_tie; else -> R.string.clan_result_cwl }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(result), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(0.22f),
            color = if (e.result == "win") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        Text(e.opponent?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.clan_unknown_opponent), style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(0.5f))
        Image(painterResource(R.drawable.game_war_star), contentDescription = null, modifier = Modifier.size(16.dp))
        Text("${e.clan?.stars ?: 0} - ${e.opponent?.stars ?: 0}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.28f))
    }
}

/** Clash > Events: the latest Capital raid weekend (loot, raids, attacks used, top looters). */
@Composable
internal fun RaidCard(raid: RaidSeason, now: Long) {
    val start = CocApi.parseTime(raid.startTime)
    val end = CocApi.parseTime(raid.endTime)
    val ongoing = raid.state == "ongoing" && end != null && end > now
    val used = raid.members.sumOf { it.attacks }
    val limit = raid.members.sumOf { it.attackLimit + it.bonusAttackLimit }
    GlassCard(
        Modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(R.drawable.game_raid_medal), contentDescription = null, modifier = Modifier.size(36.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.raid_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (ongoing) R.string.raid_ongoing else R.string.raid_finished),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (ongoing && end != null) {
                    Text(stringResource(R.string.war_ends_in, Bedtime.durationLabel((end - now).coerceAtLeast(0))), style = MaterialTheme.typography.labelLarge)
                }
            }
            if (ongoing && start != null && end != null && end > start) {
                LinearProgressIndicator(progress = { ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(raid.capitalTotalLoot, stringResource(R.string.raid_loot), R.drawable.game_capital_gold)
                Stat(raid.raidsCompleted, stringResource(R.string.raid_raids), R.drawable.game_raid_attack)
                Stat(raid.enemyDistrictsDestroyed, stringResource(R.string.raid_districts), R.drawable.game_capital_trophy)
            }
            if (limit > 0) {
                Text(stringResource(R.string.raid_attacks_used, used, limit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val top = raid.members.sortedByDescending { it.capitalResourcesLooted }.take(3).filter { it.capitalResourcesLooted > 0 }
            if (top.isNotEmpty()) {
                HorizontalDivider()
                top.forEach { m ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(m.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(String.format(Locale.US, "%,d", m.capitalResourcesLooted), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
