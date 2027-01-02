package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.Bedtime
import com.killersparrow1.clashtrackers.core.GameEvent
import com.killersparrow1.clashtrackers.core.GameEvents
import com.killersparrow1.clashtrackers.data.MaxDataStore
import com.killersparrow1.clashtrackers.update.DataUpdater
import com.killersparrow1.clashtrackers.update.ClashKingDatesStore
import com.killersparrow1.clashtrackers.update.EventsStore
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

/** Clash > Events: countdowns to the game's regular events, computed from their usual schedule (no internet). */
@Composable
internal fun EventsPage(now: Long) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    EventsStore.load(context)
    ClashKingDatesStore.load(context)
    val config = EventsStore.config
    val dates = ClashKingDatesStore.dates
    val allEvents = remember(now / 30, config, dates) { GameEvents.upcoming(now, config, dates) }
    val onlineContext = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.killersparrow1.clashtrackers.online.OnlineData.load(onlineContext)
        if (com.killersparrow1.clashtrackers.online.OnlineData.on) {
            com.killersparrow1.clashtrackers.online.OnlineData.refreshWar(onlineContext)
            com.killersparrow1.clashtrackers.online.OnlineData.refreshGoldPass(onlineContext)
            com.killersparrow1.clashtrackers.online.OnlineData.refreshClan(onlineContext)
        }
    }
    val online = com.killersparrow1.clashtrackers.online.OnlineData
    val liveOnline = online.on
    val liveWar = online.war?.takeIf { online.on && it.isLive() }
    // While the servers report a real war, their numbers replace the generic "CWL war days" card.
    // The season card with exact times from the game servers replaces the estimated "season end" card (ClashKing's date
    // stays as the fallback whenever the servers have not answered).
    val officialPass = online.goldPass?.takeIf { online.on && it.endTime != null }
    val events = allEvents.filter { (liveWar == null || it.id != GameEvents.CWL_WARS) && (officialPass == null || it.id != GameEvents.SEASON_END) }
    // The latest successful sync of either source (the schedule file or ClashKing's dates).
    val syncedAt = maxOf(EventsStore.updatedAt, ClashKingDatesStore.updatedAt)
    var refreshing by remember { mutableStateOf(false) }
    var refreshError by remember { mutableStateOf<String?>(null) }
    val zone = remember { ZoneId.systemDefault() }
    val format = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT) }
    fun local(epoch: Long) = format.format(Instant.ofEpochSecond(epoch).atZone(zone))
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollBlur(rememberScrollBlur(listState)),
        contentPadding = listPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (online.on) {
            item(key = "online_war") {
                when {
                    liveWar != null -> WarCard(liveWar, now)
                    online.player != null && online.player?.clan == null -> JoinClanCard()
                    else -> Unit
                }
            }
        }
        if (online.on && liveWar != null) {
            item(key = "war_you") { WarPerformanceCard(liveWar, online.playerTag) }
        }
        if (online.on) {
            online.raid?.let { raid -> item(key = "raid") { RaidCard(raid, now) } }
            online.clan?.let { clan -> item(key = "clan") { ClanCard(clan, online.warLog, online.warLogPrivate) } }
        }
        if (officialPass != null) {
            item(key = "gold_pass") { GoldPassCard(officialPass, null, now) }
        }
        if (online.on && online.offline) {
            item(key = "online_offline") {
                Text(stringResource(R.string.online_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        items(events, key = { it.id }) { e ->
            val name = e.name ?: stringResource(eventName(e.id))
            val left = Bedtime.durationLabel((e.target - now).coerceAtLeast(0))
            Card(
                Modifier.fillMaxWidth().wiggleOnTap(),
                colors = CardDefaults.cardColors(
                    containerColor = if (e.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                val remote = rememberRemoteImage(e.icon?.let { com.killersparrow1.clashtrackers.update.RemoteIcons.url(it) })
                if (remote != null) {
                    androidx.compose.foundation.Image(remote, contentDescription = null, modifier = Modifier.size(56.dp))
                } else {
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(eventIcon(e.id)), contentDescription = null,
                        modifier = Modifier.size(56.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            e.point -> stringResource(R.string.clash_ev_in, left)
                            e.active -> stringResource(R.string.clash_ev_ends_in, left)
                            else -> stringResource(R.string.clash_ev_starts_in, left)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        if (e.point) local(e.endsAt) else stringResource(R.string.clash_ev_range, local(e.startsAt), local(e.endsAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.clash_ev_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (syncedAt > 0) stringResource(R.string.clash_ev_updated, local(syncedAt / 1000))
                    else stringResource(R.string.clash_ev_never),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                refreshError?.let { Text(stringResource(R.string.update_failed, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

/** Keeps the event schedule fresh: refreshes when the app opens (at most every 12 hours, if switched on in Clash > Events). */
@Composable
internal fun EventsAutoRefresh() {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        EventsStore.refreshIfDue(context)
        ClashKingDatesStore.refreshIfDue(context)
        com.killersparrow1.clashtrackers.notify.EventAlerts.schedule(context) // new dates can move an alert
    }
}

/** The picture for an event card. Events that came from the downloaded list (not one of ours) get the trophy medal. */
internal fun eventIcon(id: String): Int = when (id) {
    GameEvents.CLAN_GAMES -> R.drawable.ev_clan_games
    GameEvents.RAID_WEEKEND -> R.drawable.ev_raid
    GameEvents.CWL_SIGNUP -> R.drawable.ev_cwl_signup
    GameEvents.CWL_WARS -> R.drawable.ev_cwl_wars
    GameEvents.LEAGUE_RESET -> R.drawable.ev_league
    else -> R.drawable.ev_season
}

internal fun eventName(id: String): Int = when (id) {
    GameEvents.CLAN_GAMES -> R.string.clash_ev_clan_games
    GameEvents.RAID_WEEKEND -> R.string.clash_ev_raid
    GameEvents.CWL_SIGNUP -> R.string.clash_ev_cwl_signup
    GameEvents.CWL_WARS -> R.string.clash_ev_cwl_wars
    GameEvents.SEASON_END -> R.string.clash_ev_season_end
    else -> R.string.clash_ev_league_reset
}

/** Keeps the game data fresh: fetched quietly when the app opens (at most hourly, if switched on in Settings), then icons for any new items. */
@Composable
internal fun GameDataAutoRefresh() {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        DataUpdater.refreshIfDue(context)
        runCatching { com.killersparrow1.clashtrackers.online.OnlineData.syncEnabled(context) }
        runCatching { com.killersparrow1.clashtrackers.update.SeasonConfigUpdater.refreshIfDue(context) }
        runCatching { com.killersparrow1.clashtrackers.update.FestivalCatalogUpdater.refreshIfDue(context) }
        // Pictures come from assets.clashk.ing (missing ones now, all of them again about weekly).
        runCatching { com.killersparrow1.clashtrackers.update.RemoteIcons.sync(context) }
    }
}
