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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.Achievement
import com.killersparrow1.clashtrackers.online.OnlineData
import java.util.Locale

/** Plan > Stats: the home village's achievements from the official game servers, with progress to the next star. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun StatsPage(selectedTag: String?) {
    val context = LocalContext.current
    LaunchedEffect(selectedTag) {
        OnlineData.load(context)
        selectedTag?.let { runCatching { OnlineData.refreshPlayer(context, it, force = OnlineData.player?.achievements.isNullOrEmpty()) } }
    }
    val player = OnlineData.player?.takeIf { OnlineData.on }
    var village by rememberSaveable { mutableStateOf("home") }
    val every = player?.achievements.orEmpty().filter { it.name.isNotBlank() }
    val all = every.filter { it.village == village }
    // Not finished first, the closest to the next star at the top; finished ones after them.
    val list = all.sortedWith(compareBy<Achievement> { it.completed }.thenByDescending { it.progress })
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollBlur(rememberScrollBlur(listState)),
        contentPadding = listPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "villages") {
            val villages = listOf("home" to R.string.stats_village_home, "builderBase" to R.string.stats_village_builder, "clanCapital" to R.string.stats_village_capital)
            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                villages.forEachIndexed { i, (id, label) ->
                    SegmentedButton(
                        selected = village == id,
                        onClick = { village = id },
                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, villages.size),
                    ) { Text(stringResource(label), maxLines = 1) }
                }
            }
        }
        if (list.isEmpty()) {
            item(key = "empty") {
                Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@LazyColumn
        }
        item(key = "summary") {
            Text(
                stringResource(R.string.stats_summary, all.count { it.completed }, all.size, all.sumOf { it.stars }),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(list.size, key = { "${list[it].village}:${list[it].name}:$it" }) { AchievementRow(list[it]) }
    }
}

/** Laid out like the in-game list: three stars on the left, the name and what it asks for, then the progress line and a check. */
@Composable
private fun AchievementRow(a: Achievement) {
    Card(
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
                            androidx.compose.ui.res.painterResource(if (i <= a.stars) R.drawable.game_war_star else R.drawable.game_no_star),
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
                    if (a.completed) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.game_check), contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            if (!a.completed) LinearProgressIndicator(progress = { a.progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}
