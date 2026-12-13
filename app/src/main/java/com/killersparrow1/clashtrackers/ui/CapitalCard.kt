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
    val hall = clan?.clanCapital?.capitalHallLevel?.takeIf { it > 0 }
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = modifier.fillMaxWidth(),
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
                        clan?.capitalLeague?.name?.takeIf { it.isNotBlank() }?.let {
                            Text("·", style = MaterialTheme.typography.bodyMedium, color = grey)
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = grey, maxLines = 1)
                        }
                    }
                }
                Image(
                    androidx.compose.ui.res.painterResource(R.drawable.game_capital_trophy), contentDescription = null,
                    modifier = Modifier.size(64.dp),
                )
            }
            val contributed = capitalContribution(p)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (contributed > 0) Tile(R.drawable.game_capital_gold, stringResource(R.string.capital_contribution), nf.format(contributed), Modifier.weight(1f))
                hall?.let { Tile(R.drawable.game_clan_castle, stringResource(R.string.capital_hall_tile), it.toString(), Modifier.weight(1f)) }
            }
        }
    }
}
