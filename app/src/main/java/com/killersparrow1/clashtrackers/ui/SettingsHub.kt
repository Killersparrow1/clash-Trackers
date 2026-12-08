package com.killersparrow1.clashtrackers.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.AppSettings
import com.killersparrow1.clashtrackers.core.VillageExport
import com.killersparrow1.clashtrackers.core.WidgetModel
import com.killersparrow1.clashtrackers.core.AppState
import com.killersparrow1.clashtrackers.core.SyncLog
import kotlinx.coroutines.launch

/** One page of the Settings tab: 0 Settings, 1 Personalization, 2 Support. */
@Composable
internal fun SettingsPage(
    page: Int,
    settings: AppSettings,
    export: VillageExport?,
    now: Long,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    selectedTag: String?,
    state: AppState,
    model: WidgetModel,
    log: SyncLog,
    timesCount: Int,
) {
    when (page) {
                0 -> SettingsMainPage(settings, export, now, onSettingsChange, selectedTag)
                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = listPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) { item { PersonalizationSection(settings, onSettingsChange) } }
                else -> SupportScreen(state, model, log, timesCount, now)
    }
}

/** Settings > Settings. Pull down to check everything that comes from online (game data, season and wish files, the official profile). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SettingsMainPage(
    settings: AppSettings,
    export: VillageExport?,
    now: Long,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    selectedTag: String?,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var refreshing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            scope.launch {
                runCatching { GameDataCheck.run(context) }
                runCatching { com.killersparrow1.clashtrackers.update.SeasonConfigUpdater.refreshIfDue(context) }
                runCatching { com.killersparrow1.clashtrackers.update.FestivalCatalogUpdater.refresh(context) }
                val online = com.killersparrow1.clashtrackers.online.OnlineData
                if (online.on) {
                    selectedTag?.let { runCatching { online.refreshPlayer(context, it, force = true) } }
                    runCatching { online.refreshGoldPass(context, force = true) }
                    runCatching { online.refreshWar(context) }
                }
                refreshing = false
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = listPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { SettingsSection(settings, export, now, onSettingsChange, selectedTag) }
            item { GameDataCard() }
            item { OnlineCard(selectedTag) }
        }
    }
}
