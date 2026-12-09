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
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.Achievement
import com.killersparrow1.clashtrackers.online.OnlineData
import java.util.Locale

/** Plan > Stats: the home village's achievements from the official game servers, with progress to the next star. */
@Composable
internal fun StatsPage(selectedTag: String?) {
    val context = LocalContext.current
    LaunchedEffect(selectedTag) {
        OnlineData.load(context)
        selectedTag?.let { runCatching { OnlineData.refreshPlayer(context, it, force = OnlineData.player?.achievements.isNullOrEmpty()) } }
    }
    val player = OnlineData.player?.takeIf { OnlineData.on }
    val all = player?.achievements.orEmpty().filter { it.village == "home" && it.name.isNotBlank() }
    // Not finished first, the closest to the next star at the top; finished ones after them.
    val list = all.sortedWith(compareBy<Achievement> { it.completed }.thenByDescending { it.progress })
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollBlur(rememberScrollBlur(listState)),
        contentPadding = listPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (list.isEmpty()) {
            item(key = "empty") {
                Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@LazyColumn
        }
        item(key = "summary") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.game_trophy_best), contentDescription = null, modifier = Modifier.size(32.dp))
                Text(
                    stringResource(R.string.stats_summary, all.count { it.completed }, all.size, all.sumOf { it.stars }),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        items(list.size, key = { "${list[it].village}:${list[it].name}:$it" }) { AchievementRow(list[it]) }
    }
}

@Composable
private fun AchievementRow(a: Achievement) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.game_trophy_best), contentDescription = null, modifier = Modifier.size(28.dp))
                Text(a.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                // Three stars: the ones earned are lit, the rest are empty.
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (i in 1..3) {
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(if (i <= a.stars) R.drawable.game_war_star else R.drawable.game_no_star),
                            contentDescription = null, modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (a.info.isNotBlank()) Text(a.info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            if (a.completed) {
                Text(stringResource(R.string.stats_completed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            } else {
                LinearProgressIndicator(progress = { a.progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.stats_progress, String.format(Locale.US, "%,d", a.value), String.format(Locale.US, "%,d", a.target)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
