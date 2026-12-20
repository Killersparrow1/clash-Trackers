package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.Achievement
import com.killersparrow1.clashtrackers.online.OnlineData
import java.util.Locale

/** Plan > Stats: every achievement from the official game servers in one list (home village, builder base, clan capital), under the blue XP star. */
@Composable
internal fun StatsPage(selectedTag: String?) {
    val context = LocalContext.current
    LaunchedEffect(selectedTag) {
        OnlineData.load(context)
        if (OnlineData.on) selectedTag?.let { OnlineData.useCached(context, it) }
        selectedTag?.let { runCatching { OnlineData.refreshPlayer(context, it, force = OnlineData.player?.achievements.isNullOrEmpty() || OnlineData.player?.expLevel == 0) } }
    }
    val player = OnlineData.player?.takeIf { OnlineData.on }
    val every = player?.achievements.orEmpty().filter { it.name.isNotBlank() }
    // Not finished first, the closest to the next star at the top; finished ones after them.
    val order = compareBy<Achievement> { it.completed }.thenByDescending { it.progress }
    val sections = listOf(
        Triple("home", R.string.stats_village_home, R.drawable.game_sword),
        Triple("builderBase", R.string.stats_village_builder, R.drawable.game_builder_base),
        Triple("clanCapital", R.string.stats_village_capital, R.drawable.game_capital_trophy),
    ).map { (id, label, icon) -> Triple(label, icon, every.filter { it.village == id }.sortedWith(order)) }
        .filter { it.third.isNotEmpty() }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollBlur(rememberScrollBlur(listState)),
        contentPadding = listPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (sections.isEmpty()) {
            item(key = "empty") {
                Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@LazyColumn
        }
        item(key = "profile") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.foundation.layout.Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.game_xp), contentDescription = null, modifier = Modifier.fillMaxSize())
                    if ((player?.expLevel ?: 0) > 0) {
                        Text(
                            player!!.expLevel.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.geometry.Offset(1f, 1f), 3f),
                            ),
                            color = androidx.compose.ui.graphics.Color.White,
                            maxLines = 1,
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(player?.name.orEmpty(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        stringResource(R.string.stats_summary, every.count { it.completed }, every.size, every.sumOf { it.stars }),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        sections.forEach { (label, icon, rows) ->
            item(key = "head:$label") {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(icon), contentDescription = null, modifier = Modifier.size(26.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${rows.count { it.completed }}/${rows.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(rows.size, key = { "${rows[it].village}:${rows[it].name}:$it" }) { AchievementRow(rows[it]) }
        }
    }
}

/** Laid out like the in-game list: three stars on the left, the name and what it asks for, then the progress line and a check. */
@Composable
private fun AchievementRow(a: Achievement) {
    GlassCard(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // The stars earned are lit, the rest are empty.
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (i in 1..3) {
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(if (i <= a.shownStars) R.drawable.game_war_star else R.drawable.game_no_star),
                            contentDescription = null, modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    if (a.info.isNotBlank()) Text(a.info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 120.dp)) {
                    val line = a.completionInfo?.takeIf { it.isNotBlank() }
                        ?: if (a.completed) stringResource(R.string.stats_completed) else stringResource(R.string.stats_progress, String.format(Locale.US, "%,d", a.value), String.format(Locale.US, "%,d", a.target))
                    Text(line, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    if (a.completed) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.widget_tick), contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            if (!a.completed) LinearProgressIndicator(progress = { a.progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}
