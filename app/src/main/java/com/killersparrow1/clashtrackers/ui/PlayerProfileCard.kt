@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.killersparrow1.clashtrackers.ui

import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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

private var lastForcedTag: String? = null

/** The profile for the selected village while the online features are on, refreshed when needed; null otherwise. */
@Composable
internal fun rememberOnlineProfile(selectedTag: String?): com.killersparrow1.clashtrackers.online.PlayerResponse? {
    val context = LocalContext.current
    LaunchedEffect(selectedTag, OnlineData.on) {
        OnlineData.load(context)
        // The saved copy of this account shows at once; the fresh answer replaces it when it arrives.
        if (OnlineData.on && selectedTag != null) OnlineData.useCached(context, selectedTag)
        // Switching to another account fetches its profile fresh, but only once you stay on it: tapping through accounts
        // quickly cancels this wait for each one passed over, so nothing is fetched for them. Cards asking together share one fetch.
        if (selectedTag != null && lastForcedTag != selectedTag) kotlinx.coroutines.delay(10_000)
        val switched = selectedTag != null && lastForcedTag != selectedTag
        if (switched) lastForcedTag = selectedTag
        if (OnlineData.on && selectedTag != null) OnlineData.refreshPlayer(context, selectedTag, force = switched)
    }
    val p = OnlineData.player ?: return null
    if (!OnlineData.on || selectedTag == null || OnlineData.playerTag != selectedTag) return null
    return p
}

/** "Golem League 21 · Clan name", for under the Town Hall line of the village card. */
@Composable
internal fun profileLine(p: com.killersparrow1.clashtrackers.online.PlayerResponse): String? =
    listOfNotNull(
        p.leagueTier?.name?.takeIf { it.isNotBlank() },
        p.clan?.name?.takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifBlank { null }

/** League badge and name, then the clan's badge and name: "[badge] Golem League 21 · [flag] Clan". */
@Composable
internal fun ProfileLine(p: com.killersparrow1.clashtrackers.online.PlayerResponse) {
    val clanBadge = rememberRemoteImage(p.clan?.badgeUrls?.small, p.clan?.badgeUrls?.medium, p.clan?.badgeUrls?.large)
    val league = p.leagueTier?.name?.takeIf { it.isNotBlank() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LeagueBadge(p, 24.dp)
        Text(league ?: stringResource(R.string.profile_no_league), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (p.clan != null) {
            Text("·", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            clanBadge?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
            Text(p.clan.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        } else {
            Text("·", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.profile_no_clan), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The league picture from the game servers' own art, or nothing while it loads or is not available. */
@Composable
internal fun LeagueBadge(p: com.killersparrow1.clashtrackers.online.PlayerResponse, size: androidx.compose.ui.unit.Dp) {
    // ClashKing's league art is tried first (named like "golem_league_21"), then the picture the game servers point to.
    val ck = p.leagueTier?.name?.takeIf { it.isNotBlank() }?.lowercase()?.replace(Regex("[^a-z0-9]+"), "_")?.trim('_')
        ?.let { "https://assets.clashk.ing/leagues/league-tier/$it.png" }
    val league = rememberRemoteImage(ck, p.leagueTier?.iconUrls?.large, p.leagueTier?.iconUrls?.small)
    league?.let { Image(it, contentDescription = null, modifier = Modifier.size(size)) }
}

/** The figures as icon tiles; a figure that is zero or missing is left out. Also the "old data" line when the servers could not be reached. */
@Composable
internal fun ProfileTiles(p: com.killersparrow1.clashtrackers.online.PlayerResponse, roadToMax: String? = null) {
    val nf = NumberFormat.getIntegerInstance()
    // As in the game: the current ranked league with its medal first.
    val leagueName = p.leagueTier?.name?.takeIf { it.isNotBlank() }
    val ck = leagueName?.lowercase()?.replace(Regex("[^a-z0-9]+"), "_")?.trim('_')?.let { "https://assets.clashk.ing/leagues/league-tier/$it.png" }
    val medal = rememberRemoteImage(ck, p.leagueTier?.iconUrls?.large, p.leagueTier?.iconUrls?.small)
    val tiles = buildList {
        // The Home Village no longer plays for trophies (the game shows the ranked league instead), so no trophy tiles here.
        if (p.warStars > 0) add(Triple(R.drawable.game_war_star, R.string.profile_war_stars, nf.format(p.warStars)))
        if (p.donations > 0) add(Triple(R.drawable.game_donated, R.string.profile_donated, nf.format(p.donations)))
        if (p.donationsReceived > 0) add(Triple(R.drawable.game_received, R.string.profile_received, nf.format(p.donationsReceived)))
        if (p.expLevel > 0) add(Triple(R.drawable.game_xp, R.string.profile_xp_level, p.expLevel.toString()))
        roadToMax?.let { add(Triple(R.drawable.road_builders, R.string.profile_road_to_max, it)) }
    }
    if (tiles.isNotEmpty() || leagueName != null) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
        ) {
            leagueName?.let { PictureTile(medal, null, stringResource(R.string.profile_league), it, Modifier.weight(1f)) }
            tiles.forEach { (icon, label, value) -> Tile(icon, stringResource(label), value, Modifier.weight(1f)) }
        }
    }
    if (OnlineData.offline) {
        Text(stringResource(R.string.online_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** Builder Base figures as icon tiles (trophies, best, versus wins); nothing is shown while the profile is off or a figure is zero. */
@Composable
internal fun BuilderProfileTiles(p: com.killersparrow1.clashtrackers.online.PlayerResponse, roadToMax: String? = null, roadPicture: androidx.compose.ui.graphics.ImageBitmap? = null) {
    val nf = NumberFormat.getIntegerInstance()
    // As in the game: the league medal, then the trophies and the all-time best with the Builder Base hammer.
    val leagueName = p.builderBaseLeague?.name?.takeIf { it.isNotBlank() }
    val medal = rememberRemoteImage(builderLeagueUrl(leagueName))
    val tiles = buildList {
        if (p.builderBaseTrophies > 0) add(Triple(R.drawable.game_builder_trophy, R.string.profile_trophies, nf.format(p.builderBaseTrophies)))
        if (p.bestBuilderBaseTrophies > 0) add(Triple(R.drawable.game_trophy_best, R.string.profile_best, nf.format(p.bestBuilderBaseTrophies)))
        if (p.versusBattleWins > 0) add(Triple(R.drawable.game_sword, R.string.profile_versus_wins, nf.format(p.versusBattleWins)))
    }
    val machine = p.heroes.firstOrNull { it.name == "Battle Machine" && it.level > 0 }
    val copter = p.heroes.firstOrNull { it.name == "Battle Copter" && it.level > 0 }
    val machineIcon = rememberRemoteImage("https://assets.clashk.ing/heroes/battle_machine/icon.webp")
    val copterIcon = rememberRemoteImage("https://assets.clashk.ing/heroes/battle_copter/icon.webp")
    if (tiles.isNotEmpty() || leagueName != null) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
        ) {
            leagueName?.let { PictureTile(medal, null, stringResource(R.string.profile_league), it, Modifier.weight(1f)) }
            tiles.forEach { (icon, label, value) -> Tile(icon, stringResource(label), value, Modifier.weight(1f)) }
            machine?.let { PictureTile(machineIcon, R.drawable.game_builder_base, stringResource(R.string.profile_battle_machine), "${it.level} / ${it.maxLevel}", Modifier.weight(1f)) }
            copter?.let { PictureTile(copterIcon, R.drawable.game_builder_base, stringResource(R.string.profile_battle_copter), "${it.level} / ${it.maxLevel}", Modifier.weight(1f)) }
            roadToMax?.let { PictureTile(roadPicture, R.drawable.game_builder_base, stringResource(R.string.profile_road_to_max), it, Modifier.weight(1f)) }
        }
    }
    if (OnlineData.offline) {
        Text(stringResource(R.string.online_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** The profile on its own, for a village that has no timers yet (otherwise it lives inside the village card). */
@Composable
internal fun PlayerProfileCard(selectedTag: String?) {
    val p = rememberOnlineProfile(selectedTag) ?: return
    SectionCard(stringResource(R.string.profile_title)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LeagueBadge(p, 64.dp)
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    listOfNotNull(
                        stringResource(R.string.profile_th, p.townHallLevel).takeIf { p.townHallLevel > 0 },
                        profileLine(p) ?: stringResource(R.string.profile_no_league),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (p.clan == null) {
                    Text(stringResource(R.string.profile_no_clan), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        ProfileTiles(p)
    }
}

/** A tile whose icon is a picture loaded from the web; [fallback] (a drawable) stands in until it arrives or if it is missing. */
@Composable
internal fun PictureTile(picture: androidx.compose.ui.graphics.ImageBitmap?, fallback: Int?, label: String, value: String, modifier: Modifier) {
    GlassCard(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (picture != null) Image(picture, contentDescription = null, modifier = Modifier.size(20.dp))
                else if (fallback != null) Image(painterResource(fallback), contentDescription = null, modifier = Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}

@Composable
internal fun Tile(icon: Int, label: String, value: String, modifier: Modifier) {
    GlassCard(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}
