package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.CocApi
import com.killersparrow1.clashtrackers.online.ClanMember
import com.killersparrow1.clashtrackers.online.OnlineData
import com.killersparrow1.clashtrackers.online.WarLogEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private enum class ManageView { ROSTER, WAR_LOG, CAPITAL }

/** Every way the roster can be ordered with what the game servers give for a member. */
private enum class RosterSort(val label: Int, val defaultDescending: Boolean) {
    RANK(R.string.sort_rank, false),
    TROPHIES(R.string.sort_trophies, true),
    DONATED(R.string.sort_donated, true),
    RECEIVED(R.string.sort_received, true),
    BALANCE(R.string.sort_balance, true),
    RATIO(R.string.sort_ratio, true),
    ROLE(R.string.sort_role, false),
    TOWN_HALL(R.string.sort_town_hall, true),
    LEVEL(R.string.sort_level, true),
    BUILDER(R.string.sort_builder, true),
    MOVEMENT(R.string.sort_movement, true),
    NAME(R.string.sort_name, false),
}

private fun roleOrder(role: String) = when (role) { "leader" -> 0; "coLeader" -> 1; "admin" -> 2; else -> 3 }

/** Donated divided by received; a member who received nothing sorts by what they gave. */
private fun donationRatio(m: ClanMember): Double = if (m.donationsReceived > 0) m.donations.toDouble() / m.donationsReceived else m.donations.toDouble()

private fun sortRoster(list: List<ClanMember>, sort: RosterSort, descending: Boolean): List<ClanMember> {
    val key: (ClanMember) -> Comparable<*> = when (sort) {
        RosterSort.RANK -> { m -> m.clanRank.takeIf { it > 0 } ?: Int.MAX_VALUE }
        RosterSort.TROPHIES -> { m -> m.trophies }
        RosterSort.DONATED -> { m -> m.donations }
        RosterSort.RECEIVED -> { m -> m.donationsReceived }
        RosterSort.BALANCE -> { m -> m.donations - m.donationsReceived }
        RosterSort.RATIO -> { m -> donationRatio(m) }
        RosterSort.ROLE -> { m -> roleOrder(m.role) }
        RosterSort.TOWN_HALL -> { m -> m.townHallLevel }
        RosterSort.LEVEL -> { m -> m.expLevel }
        RosterSort.BUILDER -> { m -> m.builderBaseTrophies }
        // Places gained since the last update: previous rank minus rank now (only for members who had a rank).
        RosterSort.MOVEMENT -> { m -> if (m.previousClanRank > 0 && m.clanRank > 0) m.previousClanRank - m.clanRank else Int.MIN_VALUE }
        RosterSort.NAME -> { m -> m.name.lowercase() }
    }
    @Suppress("UNCHECKED_CAST")
    val cmp = compareBy<ClanMember> { key(it) as Comparable<Any> }
    // Ties keep the in-game order.
    val base = (if (descending) cmp.reversed() else cmp).thenBy { it.clanRank.takeIf { r -> r > 0 } ?: Int.MAX_VALUE }
    return list.sortedWith(base)
}

/** Leader mode pages on the Clash tab: the clan's roster, its war log and its Capital raid weekend. */
@Composable
internal fun RosterPage(now: Long) = ManagePage(ManageView.ROSTER, now)

@Composable
internal fun WarLogPage(now: Long) = ManagePage(ManageView.WAR_LOG, now)

@Composable
internal fun CapitalPage(now: Long) = ManagePage(ManageView.CAPITAL, now)

@Composable
private fun ManagePage(view: ManageView, now: Long) {
    val context = LocalContext.current
    // Fetched when the page is first opened (and again only when the saved copy is older than its limit).
    LaunchedEffect(Unit) {
        OnlineData.load(context)
        runCatching { OnlineData.refreshClan(context) }
    }
    val online = OnlineData
    val clan = online.clan?.takeIf { online.on }
    var sort by rememberSaveable { mutableStateOf(RosterSort.RANK) }
    var descending by rememberSaveable { mutableStateOf(RosterSort.RANK.defaultDescending) }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollBlur(rememberScrollBlur(listState)),
        contentPadding = listPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (clan == null) {
            item(key = "error") { ManageError() }
            return@LazyColumn
        }
        item(key = "header") { ManageHeader(clan.name, clan.clanLevel, clan.members, clan.badgeUrls?.small ?: clan.badgeUrls?.medium) }
        when (view) {
            ManageView.ROSTER -> {
                val members = sortRoster(clan.memberList, sort, descending)
                item(key = "sort") { SortBar(sort, descending, { sort = it; descending = it.defaultDescending }, { descending = !descending }) }
                if (members.isEmpty()) item(key = "empty") { Note(stringResource(R.string.manage_error_text)) }
                else {
                    item(key = "totals") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Stat(members.sumOf { it.donations }, stringResource(R.string.manage_total_donated), R.drawable.game_donated)
                            Stat(members.sumOf { it.donationsReceived }, stringResource(R.string.manage_total_received), R.drawable.game_received)
                        }
                    }
                    val average = members.sumOf { it.donations }.toDouble() / members.size
                    items(members, key = { it.tag }) { MemberRow(it, average, sort) }
                }
            }
            ManageView.WAR_LOG -> {
                val log = online.warLog
                when {
                    online.warLogPrivate -> item(key = "private") { Note(stringResource(R.string.clan_log_private)) }
                    log.isEmpty() -> item(key = "empty") { Note(stringResource(R.string.manage_log_empty)) }
                    else -> {
                        item(key = "summary") { WarSummary(log) }
                        items(log.size, key = { "log$it" }) { LogEntryRow(log[it]) }
                    }
                }
            }
            ManageView.CAPITAL -> {
                val raid = online.raid
                if (raid == null) item(key = "empty") { Note(stringResource(R.string.manage_no_raid)) }
                else {
                    item(key = "raid") { RaidCard(raid, now) }
                    val members = raid.members.sortedByDescending { it.capitalResourcesLooted }
                    if (members.isNotEmpty()) {
                        item(key = "participation_title") { SectionTitle(R.drawable.game_raid_attack, stringResource(R.string.manage_participation)) }
                        items(members.size, key = { "pm$it" }) { i ->
                            val m = members[i]
                            val limit = m.attackLimit + m.bonusAttackLimit
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(m.name, Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                                Text("${m.attacks}/$limit", style = MaterialTheme.typography.bodyMedium,
                                    color = if (limit > 0 && m.attacks == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(String.format(Locale.US, "%,d", m.capitalResourcesLooted), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (raid.attackLog.isNotEmpty()) {
                        item(key = "enemy_title") { SectionTitle(R.drawable.game_capital_gold, stringResource(R.string.manage_enemy_capitals)) }
                        items(raid.attackLog.size, key = { "al$it" }) { i ->
                            val a = raid.attackLog[i]
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(a.defender?.name ?: stringResource(R.string.clan_unknown_opponent), Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.manage_districts_destroyed, a.districtsDestroyed, a.districtCount), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageError() {
    GlassCard(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.manage_error_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(stringResource(R.string.manage_error_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
}

@Composable
private fun ManageHeader(name: String, level: Int, members: Int, badgeUrl: String?) {
    val badge = rememberRemoteImage(badgeUrl)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (badge != null) Image(badge, contentDescription = null, modifier = Modifier.size(44.dp))
        else Image(painterResource(R.drawable.game_clan_castle), contentDescription = null, modifier = Modifier.size(44.dp))
        Column {
            Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Text(stringResource(R.string.clan_level_members, level, members), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Stat(value: Int, label: String, icon: Int? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon != null) Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
        Text(String.format(Locale.US, "%,d", value), style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun leagueIconUrl(name: String?): String? =
    name?.takeIf { it.isNotBlank() }?.lowercase()?.replace(Regex("[^a-z0-9]+"), "_")?.trim('_')?.let { "https://assets.clashk.ing/leagues/league-tier/$it.png" }

@Composable
private fun MemberRow(m: ClanMember, averageDonations: Double, sort: RosterSort) {
    val icon = rememberRemoteImage(leagueIconUrl(m.leagueTier?.name), m.leagueTier?.iconUrls?.small)
    val role = when (m.role) {
        "leader" -> R.string.manage_role_leader
        "coLeader" -> R.string.manage_role_coleader
        "admin" -> R.string.manage_role_elder
        else -> R.string.manage_role_member
    }
    // Green for members who give at least the clan's average, red for those who gave nothing.
    val donationColor = when {
        m.donations == 0 -> MaterialTheme.colorScheme.error
        m.donations >= averageDonations -> Color(0xFF2E9E4F)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    GlassCard(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(36.dp))
            else Image(painterResource(R.drawable.game_trophy), contentDescription = null, modifier = Modifier.size(36.dp))
            Column(Modifier.weight(1f)) {
                Text(m.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    listOfNotNull(stringResource(role), m.townHallLevel.takeIf { it > 0 && sort != RosterSort.TOWN_HALL }?.let { stringResource(R.string.sort_th_short, it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val (value, caption) = sortValue(m, sort)
            val donationSort = sort == RosterSort.DONATED || sort == RosterSort.RECEIVED || sort == RosterSort.BALANCE || sort == RosterSort.RATIO
            Column(horizontalAlignment = Alignment.End) {
                Text(value, style = MaterialTheme.typography.titleSmall, color = if (donationSort) donationColor else MaterialTheme.colorScheme.onSurface)
                caption?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun WarSummary(log: List<WarLogEntry>) {
    val decided = log.filter { it.result == "win" || it.result == "lose" || it.result == "tie" }
    val wins = decided.count { it.result == "win" }
    val rate = if (decided.isEmpty()) 0 else wins * 100 / decided.size
    GlassCard(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat(wins, stringResource(R.string.clan_wins), R.drawable.game_war_star)
            Stat(decided.count { it.result == "lose" }, stringResource(R.string.clan_losses), R.drawable.game_broken_sword)
            Stat(decided.count { it.result == "tie" }, stringResource(R.string.clan_ties), R.drawable.game_sword)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.game_trophy_best), contentDescription = null, modifier = Modifier.size(20.dp))
                Text("$rate%", style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.manage_win_rate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LogEntryRow(e: WarLogEntry) {
    val result = when (e.result) { "win" -> R.string.clan_result_win; "lose" -> R.string.clan_result_loss; "tie" -> R.string.clan_result_tie; else -> R.string.clan_result_cwl }
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val date = CocApi.parseTime(e.endTime)?.let { format.format(Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault())) }
    GlassCard(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
                painterResource(when (e.result) { "win" -> R.drawable.game_war_star; "lose" -> R.drawable.game_broken_sword; "tie" -> R.drawable.game_sword; else -> R.drawable.game_cwl_medal }),
                contentDescription = null, modifier = Modifier.size(24.dp),
            )
            Text(
                stringResource(result), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(0.2f),
                color = when (e.result) { "win" -> Color(0xFF2E9E4F); "lose" -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurface },
            )
            Column(Modifier.weight(0.8f)) {
                Text(e.opponent?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.clan_unknown_opponent), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                Text(
                    stringResource(
                        R.string.manage_war_row, e.clan?.stars ?: 0, e.opponent?.stars ?: 0,
                        String.format(Locale.US, "%.1f", e.clan?.destructionPercentage ?: 0.0), e.teamSize,
                    ) + (date?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}


/** The value the roster is ordered by (what the right side of a row shows) with a short caption under it. */
@Composable
private fun sortValue(m: ClanMember, sort: RosterSort): Pair<String, String?> {
    fun n(v: Int) = String.format(Locale.US, "%,d", v)
    return when (sort) {
        RosterSort.RANK -> (if (m.clanRank > 0) "#${m.clanRank}" else "-") to stringResource(R.string.sort_trophies_caption, n(m.trophies))
        RosterSort.TROPHIES, RosterSort.ROLE, RosterSort.NAME -> n(m.trophies) to null
        RosterSort.DONATED -> n(m.donations) to stringResource(R.string.sort_donated)
        RosterSort.RECEIVED -> n(m.donationsReceived) to stringResource(R.string.sort_received)
        RosterSort.BALANCE -> String.format(Locale.US, "%+d", m.donations - m.donationsReceived) to stringResource(R.string.manage_donated_received, n(m.donations), n(m.donationsReceived))
        RosterSort.RATIO -> String.format(Locale.US, "%.2f", donationRatio(m)) to stringResource(R.string.manage_donated_received, n(m.donations), n(m.donationsReceived))
        RosterSort.TOWN_HALL -> (if (m.townHallLevel > 0) stringResource(R.string.sort_th_short, m.townHallLevel) else "-") to null
        RosterSort.LEVEL -> m.expLevel.toString() to stringResource(R.string.sort_level)
        RosterSort.BUILDER -> n(m.builderBaseTrophies) to stringResource(R.string.sort_builder)
        RosterSort.MOVEMENT ->
            (if (m.previousClanRank > 0 && m.clanRank > 0) String.format(Locale.US, "%+d", m.previousClanRank - m.clanRank) else "-") to
                (if (m.clanRank > 0) "#${m.clanRank}" else null)
    }
}

/** One drop-down for the sort field and one button that flips the direction. */
@Composable
private fun SortBar(sort: RosterSort, descending: Boolean, onPick: (RosterSort) -> Unit, onFlip: () -> Unit) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
            androidx.compose.material3.OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.sort_by, stringResource(sort.label)), maxLines = 1, modifier = Modifier.weight(1f))
                Text("\u25BE")
            }
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                RosterSort.entries.forEach { option ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(stringResource(option.label), color = if (option == sort) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                        onClick = { open = false; if (option != sort) onPick(option) },
                    )
                }
            }
        }
        androidx.compose.material3.FilledTonalButton(onClick = onFlip, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (descending) R.string.sort_high_short else R.string.sort_low_short))
        }
    }
}


@Composable
private fun SectionTitle(icon: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.titleSmall)
    }
}
