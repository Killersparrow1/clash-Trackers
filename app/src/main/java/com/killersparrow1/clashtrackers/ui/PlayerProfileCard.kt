@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.OnlineData
import java.text.NumberFormat

/**
 * Timers: the village's profile from the official game servers. League and clan badges come from the servers' own art,
 * and a figure that is zero or missing is left out instead of shown as 0.
 */
@Composable
internal fun PlayerProfileCard(selectedTag: String?) {
    val context = LocalContext.current
    LaunchedEffect(selectedTag, OnlineData.on) {
        OnlineData.load(context)
        if (OnlineData.on && selectedTag != null) OnlineData.refreshPlayer(context, selectedTag)
    }
    val p = OnlineData.player ?: return
    if (!OnlineData.on || selectedTag == null || OnlineData.playerTag != selectedTag) return
    val nf = NumberFormat.getIntegerInstance()
    val league = rememberRemoteImage(p.leagueTier?.iconUrls?.large ?: p.leagueTier?.iconUrls?.small)
    val badge = rememberRemoteImage(p.clan?.badgeUrls?.small ?: p.clan?.badgeUrls?.medium)
    SectionCard(stringResource(R.string.profile_title)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            league?.let { Image(it, contentDescription = null, modifier = Modifier.size(64.dp)) }
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    listOfNotNull(
                        stringResource(R.string.profile_th, p.townHallLevel).takeIf { p.townHallLevel > 0 },
                        p.leagueTier?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.profile_no_league),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                p.clan?.let {
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        badge?.let { b -> Image(b, contentDescription = null, modifier = Modifier.size(20.dp)) }
                        Text(it.name, style = MaterialTheme.typography.labelLarge)
                    }
                } ?: Text(
                    stringResource(R.string.profile_no_clan),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val tiles = buildList {
            if (p.trophies > 0) add(Triple(R.drawable.ic_stat_trophy, R.string.profile_trophies, nf.format(p.trophies)))
            if (p.bestTrophies > 0) add(Triple(R.drawable.ic_stat_trophy, R.string.profile_best, nf.format(p.bestTrophies)))
            if (p.warStars > 0) add(Triple(R.drawable.ic_stat_star, R.string.profile_war_stars, nf.format(p.warStars)))
            if (p.donations > 0) add(Triple(R.drawable.ic_stat_give, R.string.profile_donated, nf.format(p.donations)))
            if (p.donationsReceived > 0) add(Triple(R.drawable.ic_stat_get, R.string.profile_received, nf.format(p.donationsReceived)))
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
        ) {
            tiles.forEach { (icon, label, value) -> Tile(icon, stringResource(label), value, Modifier.weight(1f)) }
        }
        if (OnlineData.offline) {
            Text(stringResource(R.string.online_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Tile(icon: Int, label: String, value: String, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}
