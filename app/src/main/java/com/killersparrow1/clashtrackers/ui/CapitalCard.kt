package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.killersparrow1.clashtrackers.core.Bedtime
import com.killersparrow1.clashtrackers.online.CocApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.OnlineData
import com.killersparrow1.clashtrackers.online.PlayerResponse
import java.text.NumberFormat

/** The Clan Capital figure of a player: the field the servers send, or the "Most Valuable Clanmate" achievement as a fallback. */
internal fun capitalContribution(p: PlayerResponse): Int =
    p.clanCapitalContributions.takeIf { it > 0 }
        ?: p.achievements.firstOrNull { it.village == "clanCapital" && it.name.equals("Most Valuable Clanmate", ignoreCase = true) }?.value
        ?: 0

/** ClashKing names the files leagues/capital-leagues/<name>.png, the game's roman numerals written as digits ("bronze_league_3", "legend_league"). */
internal fun capitalLeagueUrl(name: String?): String? {
    val parts = name?.trim()?.lowercase()?.split(Regex("\\s+"))?.takeIf { it.isNotEmpty() && it[0].isNotBlank() } ?: return null
    val roman = mapOf("i" to "1", "ii" to "2", "iii" to "3")
    val tier = roman[parts.last()]
    val slug = (if (tier != null) parts.dropLast(1) + tier else parts).joinToString("_").replace(Regex("[^a-z0-9]+"), "_").trim('_')
    return "https://assets.clashk.ing/leagues/capital-leagues/$slug.png"
}

/**
 * The third card of the first-card pager, like the game's Clan Capital tab: the clan, its Capital league, the Capital Hall level and
 * what the player has given to the Capital. It needs Online data and a clan; without them the pager has no such page.
 */
@Composable
internal fun CapitalCard(p: PlayerResponse, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val nf = NumberFormat.getIntegerInstance()
    LaunchedEffect(p.clan?.tag) { runCatching { OnlineData.refreshClan(context) } }
    val clan = OnlineData.clan?.takeIf { it.tag.equals(p.clan?.tag, ignoreCase = true) }
    val clanBadge = rememberRemoteImage(p.clan?.badgeUrls?.small, p.clan?.badgeUrls?.medium, p.clan?.badgeUrls?.large)
    val leagueName = clan?.capitalLeague?.name?.takeIf { it.isNotBlank() }
    val leagueBadge = rememberRemoteImage(capitalLeagueUrl(leagueName))
    val hall = clan?.clanCapital?.capitalHallLevel?.takeIf { it > 0 }
    // The Capital Hall picture of this level (ClashKing: capital-base/capital-hall-pics/Building_CC_Capital_Hall_level_<n>.png).
    val hallPicture = rememberRemoteImage(hall?.let { "https://assets.clashk.ing/capital-base/capital-hall-pics/Building_CC_Capital_Hall_level_$it.png" })
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    GlassCard(
        modifier = modifier.fillMaxWidth().wiggleOnTap(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.name, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        listOfNotNull(stringResource(R.string.capital_title), hall?.let { stringResource(R.string.capital_hall, it) }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, color = grey,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        clanBadge?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
                        Text(p.clan?.name.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = grey, maxLines = 1)
                        leagueName?.let {
                            Text("·", style = MaterialTheme.typography.bodyMedium, color = grey)
                            leagueBadge?.let { b -> Image(b, contentDescription = null, modifier = Modifier.size(24.dp)) }
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = grey, maxLines = 1)
                        }
                    }
                }
                // The Capital Hall picture, like the Town Hall and Builder Hall pictures on the other cards; until it loads (or if it is
                // missing) the league badge or the Capital trophy stands in.
                if (hallPicture != null) Image(hallPicture, contentDescription = null, modifier = Modifier.iconTile(96.dp))
                else if (leagueBadge != null) Image(leagueBadge, contentDescription = null, modifier = Modifier.size(72.dp))
                else Image(androidx.compose.ui.res.painterResource(R.drawable.game_capital_trophy), contentDescription = null, modifier = Modifier.size(64.dp))
            }
            // The raid weekend (the same data as the Clash tab's raid card): where it stands, then your share and the clan's.
            val raid = OnlineData.raid
            val now = remember { System.currentTimeMillis() / 1000 } // the game times are epoch seconds
            val end = raid?.let { CocApi.parseTime(it.endTime) }
            val ongoing = raid != null && raid.state == "ongoing" && end != null && end > now
            if (raid != null) {
                Text(
                    if (ongoing && end != null) stringResource(R.string.raid_ongoing) + " · " + stringResource(R.string.war_ends_in, Bedtime.durationLabel((end - now).coerceAtLeast(0)))
                    else stringResource(R.string.raid_finished),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            val contributed = capitalContribution(p)
            val looted = p.achievements.firstOrNull { it.village == "clanCapital" && it.name.equals("Aggressive Capitalism", ignoreCase = true) }?.value ?: 0
            val clanHouse = rememberRemoteImage("https://assets.clashk.ing/capital-base/clan-houses/Building_CC_Clan_House.png")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (contributed > 0) PictureTile(clanHouse, R.drawable.game_capital_gold, stringResource(R.string.capital_contribution), nf.format(contributed), Modifier.weight(1f))
                if (looted > 0) Tile(R.drawable.game_capital_gold, stringResource(R.string.capital_looted_total), nf.format(looted), Modifier.weight(1f))
            }
            val mine = raid?.members?.firstOrNull { it.name == p.name }
            if (mine != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile(R.drawable.game_raid_attack, stringResource(R.string.capital_your_attacks), "${mine.attacks} / ${mine.attackLimit + mine.bonusAttackLimit}", Modifier.weight(1f))
                    Tile(R.drawable.game_capital_gold, stringResource(R.string.capital_your_loot), nf.format(mine.capitalResourcesLooted), Modifier.weight(1f))
                }
            }
            // The clan's Capital: its points and built districts, and when the next raid weekend opens.
            val points = clan?.clanCapitalPoints ?: 0
            val districts = clan?.clanCapital?.districts?.size ?: 0
            val nextRaid = if (ongoing) null else nextRaidWeekendStart(now)
            if (points > 0 || districts > 0 || nextRaid != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (points > 0) Tile(R.drawable.game_capital_trophy, stringResource(R.string.capital_points), nf.format(points), Modifier.weight(1f))
                    if (districts > 0) PictureTile(hallPicture, R.drawable.game_capital_trophy, stringResource(R.string.capital_districts_built), districts.toString(), Modifier.weight(1f))
                    nextRaid?.let { Tile(R.drawable.game_raid_attack, stringResource(R.string.capital_next_raid), Bedtime.durationLabel((it - now).coerceAtLeast(0)), Modifier.weight(1f)) }
                }
            }
            if (raid != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile(R.drawable.game_capital_gold, stringResource(R.string.capital_clan_loot), nf.format(raid.capitalTotalLoot), Modifier.weight(1f))
                    Tile(R.drawable.game_raid_attack, stringResource(R.string.raid_raids), nf.format(raid.raidsCompleted), Modifier.weight(1f))
                    Tile(R.drawable.game_capital_trophy, stringResource(R.string.raid_districts), nf.format(raid.enemyDistrictsDestroyed), Modifier.weight(1f))
                }
            }
        }
    }
}

/** Raid weekends open on Friday 07:00 UTC; the next start as epoch seconds (now is epoch seconds too). */
internal fun nextRaidWeekendStart(now: Long): Long {
    val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = now * 1000 }
    c.set(java.util.Calendar.HOUR_OF_DAY, 7); c.set(java.util.Calendar.MINUTE, 0); c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0)
    val daysAhead = (java.util.Calendar.FRIDAY - c.get(java.util.Calendar.DAY_OF_WEEK) + 7) % 7
    c.add(java.util.Calendar.DAY_OF_MONTH, daysAhead)
    if (c.timeInMillis <= now * 1000) c.add(java.util.Calendar.DAY_OF_MONTH, 7)
    return c.timeInMillis / 1000
}
