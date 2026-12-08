package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.OnlineData
import java.text.NumberFormat

/** Timers: the village's profile from the official game servers (Town Hall, league, trophies, donations). Hidden while the online features are off. */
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
    SectionCard(stringResource(R.string.profile_title)) {
        Text(
            listOfNotNull(
                p.name,
                stringResource(R.string.profile_th, p.townHallLevel),
                p.leagueTier?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.profile_no_league),
            ).joinToString(" · "),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Stat(stringResource(R.string.profile_trophies), nf.format(p.trophies), Modifier.weight(1f))
            Stat(stringResource(R.string.profile_best), nf.format(p.bestTrophies), Modifier.weight(1f))
            Stat(stringResource(R.string.profile_war_stars), nf.format(p.warStars), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Stat(stringResource(R.string.profile_donated), nf.format(p.donations), Modifier.weight(1f))
            Stat(stringResource(R.string.profile_received), nf.format(p.donationsReceived), Modifier.weight(1f))
        }
        if (OnlineData.offline) {
            Text(stringResource(R.string.online_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    androidx.compose.foundation.layout.Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
