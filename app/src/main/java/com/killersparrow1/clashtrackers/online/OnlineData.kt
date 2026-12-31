package com.killersparrow1.clashtrackers.online

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * What the game servers last said, kept apart from the village export so it can never overwrite timers or costs. The
 * screens read the saved copy; when a call fails they keep it and show that the data is old.
 */
object OnlineData {
    private const val PREFS = "online_cache"
    private val json = Json { ignoreUnknownKeys = true }

    var player by mutableStateOf<PlayerResponse?>(null)
        private set
    var war by mutableStateOf<CurrentWarResponse?>(null)
        private set
    /** The player's recent battles (newest first) for the trophies widget; empty when the servers had none or the call failed. */
    var battleLog by mutableStateOf<List<BattleLogEntry>>(emptyList())
        private set
    var goldPass by mutableStateOf<GoldPassResponse?>(null)
        private set
    var clan by mutableStateOf<ClanResponse?>(null)
        private set
    var warLog by mutableStateOf<List<WarLogEntry>>(emptyList())
        private set
    /** True when the clan keeps its war log private, so the list cannot be shown. */
    var warLogPrivate by mutableStateOf(false)
        private set
    var raid by mutableStateOf<RaidSeason?>(null)
        private set
    /** True when the last attempt failed, so what is shown is from the saved copy. */
    var offline by mutableStateOf(false)
        private set
    /** The player the saved profile belongs to, so another village never shows this one. */
    var playerTag by mutableStateOf<String?>(null)
        private set

    /** Start and end of the current Gold Pass season (epoch seconds) from the last answer, or null when not known. */
    val seasonStart: Long? get() = if (on) CocApi.parseTime(goldPass?.startTime) else null
    val seasonEnd: Long? get() = if (on) CocApi.parseTime(goldPass?.endTime) else null

    /** Leader mode: the clan tools on the Clash tab. On for leaders and co-leaders until the user switches it off. */
    var leaderMode by mutableStateOf(false)
        private set

    /** Re-reads Leader mode after the switch, the key or the player's role changed. */
    fun syncLeader(c: Context) { leaderMode = OnlineKeyStore.leaderMode(c) }

    /** Whether the online features are on (a key is saved and the switch is on); screens read this to show or hide themselves. */
    var on by mutableStateOf(false)
        private set

    /** Re-reads the switch after the key or the toggle changed, and starts or stops the background refresh. */
    fun syncEnabled(c: Context) {
        on = OnlineKeyStore.enabled(c)
        leaderMode = OnlineKeyStore.leaderMode(c)
        if (!on) { player = null; war = null; offline = false }
        else { loaded = false; load(c) }
        OnlineSyncWorker.apply(c)
    }

    private var loaded = false
    private fun p(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        on = OnlineKeyStore.enabled(c)
        leaderMode = OnlineKeyStore.leaderMode(c)
        val sp = p(c)
        playerTag = sp.getString("player_tag", null)
        player = sp.getString("player", null)?.let { runCatching { json.decodeFromString<PlayerResponse>(it) }.getOrNull() }
        battleLog = sp.getString("battle_log", null)?.let { runCatching { json.decodeFromString<List<BattleLogEntry>>(it) }.getOrNull() } ?: emptyList()
        war = sp.getString("war", null)?.let { runCatching { json.decodeFromString<CurrentWarResponse>(it) }.getOrNull() }
        clan = sp.getString("clan", null)?.let { runCatching { json.decodeFromString<ClanResponse>(it) }.getOrNull() }
        warLog = sp.getString("war_log", null)?.let { runCatching { json.decodeFromString<List<WarLogEntry>>(it) }.getOrNull() } ?: emptyList()
        warLogPrivate = sp.getBoolean("war_log_private", false)
        raid = sp.getString("raid", null)?.let { runCatching { json.decodeFromString<RaidSeason>(it) }.getOrNull() }
        goldPass = sp.getString("gold_pass", null)?.let { runCatching { json.decodeFromString<GoldPassResponse>(it) }.getOrNull() }
    }

    /** Forgets everything saved (the key was removed or the features were switched off). */
    fun clear(c: Context) {
        p(c).edit().clear().apply()
        player = null; war = null; goldPass = null; offline = false; playerTag = null; battleLog = emptyList()
        clan = null; warLog = emptyList(); warLogPrivate = false; raid = null
    }

    private fun key(tag: String?) = CocApi.normaliseTag(tag ?: "")

    /**
     * Shows the saved copy of [tag]'s profile (and its clan, raid and war log) at once, so switching accounts never
     * blanks the cards while the fresh answer is on its way. Returns whether a saved copy was found.
     */
    fun useCached(c: Context, tag: String): Boolean {
        load(c)
        if (playerTag == tag && player != null) return true
        val sp = p(c)
        val saved = sp.getString("player_" + key(tag), null)
            ?.let { runCatching { json.decodeFromString<PlayerResponse>(it) }.getOrNull() } ?: return false
        player = saved; playerTag = tag
        val ct = saved.clan?.tag?.let { key(it) }
        if (ct == null) { clan = null; warLog = emptyList(); raid = null; return true }
        if (clan?.tag != ct) {
            clan = sp.getString("clan_$ct", null)?.let { runCatching { json.decodeFromString<ClanResponse>(it) }.getOrNull() }
            warLog = sp.getString("war_log_$ct", null)?.let { runCatching { json.decodeFromString<List<WarLogEntry>>(it) }.getOrNull() } ?: emptyList()
            raid = sp.getString("raid_$ct", null)?.let { runCatching { json.decodeFromString<RaidSeason>(it) }.getOrNull() }
        }
        return true
    }

    private fun stale(c: Context, key: String, hours: Long, minutes: Long = 0) =
        System.currentTimeMillis() - p(c).getLong(key, 0L) >= (hours * 60L + minutes) * 60_000L - 60_000L

    /** The profile for [tag], from the servers when [force] or older than 12 hours. Returns the failure, or null on success. */
    suspend fun refreshPlayer(c: Context, tag: String, force: Boolean = false): CocClient.Result.Failed? {
        load(c)
        if (!OnlineKeyStore.enabled(c)) return null
        if (!force && playerTag == tag && !stale(c, "player_at_" + key(tag), 12)) return null
        return when (val r = CocClient.playerFull(c, tag)) {
            is CocClient.Result.Ok -> {
                player = r.value; playerTag = tag; offline = false
                OnlineKeyStore.setClanTag(c, r.value.clan?.tag)
                OnlineKeyStore.setRole(c, r.value.role.takeIf { r.value.clan != null })
                leaderMode = OnlineKeyStore.leaderMode(c)
                if (r.value.clan == null) { clan = null; warLog = emptyList(); raid = null }
                p(c).edit().putString("player", json.encodeToString(r.value)).putString("player_tag", tag)
                    .putLong("player_at", System.currentTimeMillis())
                    .putString("player_" + key(tag), json.encodeToString(r.value))
                    .putLong("player_at_" + key(tag), System.currentTimeMillis()).apply()
                null
            }
            is CocClient.Result.Failed -> { offline = true; r }
        }
    }

    /** The battle log for [tag], asked for again after 10 minutes. A failure keeps the saved copy and is not shown as offline. */
    suspend fun refreshBattleLog(c: Context, tag: String, force: Boolean = false) {
        load(c)
        if (!OnlineKeyStore.enabled(c)) return
        val k = "battle_log_at_" + key(tag)
        if (!force && p(c).getString("battle_log_tag", null) == key(tag) && !stale(c, k, 0, 10)) return
        val r = CocClient.battleLog(c, tag) as? CocClient.Result.Ok ?: return
        battleLog = r.value
        p(c).edit().putString("battle_log", json.encodeToString(r.value)).putString("battle_log_tag", key(tag))
            .putLong(k, System.currentTimeMillis()).apply()
    }

    suspend fun refreshGoldPass(c: Context, force: Boolean = false): CocClient.Result.Failed? {
        load(c)
        if (!OnlineKeyStore.enabled(c)) return null
        if (!force && goldPass != null && !stale(c, "gold_at", 12)) return null
        return when (val r = CocClient.goldPass(c)) {
            is CocClient.Result.Ok -> {
                goldPass = r.value; offline = false
                p(c).edit().putString("gold_pass", json.encodeToString(r.value)).putLong("gold_at", System.currentTimeMillis()).apply()
                null
            }
            is CocClient.Result.Failed -> { offline = true; r }
        }
    }

    /**
     * The clan page (with its member list), the war log and the latest raid weekend. The clan and the raid are asked for
     * again after 30 minutes (the raid after a day when no raid weekend is running), the war log after 6 hours, and it
     * is longer (up to 50 wars) while Leader mode is on.
     */
    suspend fun refreshClan(c: Context, force: Boolean = false): CocClient.Result.Failed? {
        load(c)
        if (!OnlineKeyStore.enabled(c)) return null
        val tag = OnlineKeyStore.warClan(c) ?: return null
        val ck = key(tag)
        val sameClan = clan?.tag == ck
        val wantLog = if (leaderMode) 50 else 6
        val logTooShort = leaderMode && warLog.size < 50 && !warLogPrivate && p(c).getInt("war_log_limit", 0) < 50
        val clanDue = force || !sameClan || stale(c, "clan_at_$ck", 0, 30)
        val raidDue = force || !sameClan || stale(c, "raid_at_$ck", if (raid?.state == "ongoing") 0 else 24, if (raid?.state == "ongoing") 30 else 0)
        val logDue = force || !sameClan || logTooShort || stale(c, "war_log_at_$ck", 6, 0)
        if (!clanDue && !raidDue && !logDue) return null
        val edit = p(c).edit()
        var failure: CocClient.Result.Failed? = null
        if (clanDue) when (val r = CocClient.clan(c, tag)) {
            is CocClient.Result.Ok -> { clan = r.value; edit.putString("clan", json.encodeToString(r.value)).putLong("clan_at", System.currentTimeMillis())
                edit.putString("clan_$ck", json.encodeToString(r.value)).putLong("clan_at_$ck", System.currentTimeMillis()) }
            is CocClient.Result.Failed -> failure = r
        }
        if (logDue) when (val r = CocClient.warLog(c, tag, wantLog)) {
            is CocClient.Result.Ok -> {
                warLog = r.value.items; warLogPrivate = false
                edit.putString("war_log", json.encodeToString(r.value.items)).putBoolean("war_log_private", false)
                    .putInt("war_log_limit", wantLog).putLong("war_log_at", System.currentTimeMillis())
                    .putString("war_log_$ck", json.encodeToString(r.value.items)).putLong("war_log_at_$ck", System.currentTimeMillis())
            }
            is CocClient.Result.Failed -> if (r.error == CocApi.Error.PrivateLog) {
                warLog = emptyList(); warLogPrivate = true
                edit.putBoolean("war_log_private", true).remove("war_log").putLong("war_log_at", System.currentTimeMillis())
                    .remove("war_log_$ck").putLong("war_log_at_$ck", System.currentTimeMillis())
            } else if (failure == null) failure = r
        }
        if (raidDue) when (val r = CocClient.raid(c, tag)) {
            is CocClient.Result.Ok -> {
                raid = r.value
                if (r.value != null) edit.putString("raid", json.encodeToString(r.value)).putString("raid_$ck", json.encodeToString(r.value))
                else edit.remove("raid").remove("raid_$ck")
                edit.putLong("raid_at", System.currentTimeMillis()).putLong("raid_at_$ck", System.currentTimeMillis())
            }
            is CocClient.Result.Failed -> if (failure == null) failure = r
        }
        edit.apply()
        offline = failure != null && clan == null
        return failure
    }

    /** The clan's war: the normal war if one is on, otherwise the Clan War League round, otherwise whatever the servers last said. */
    /** When the saved war was last fetched (milliseconds), or 0. */
    fun warSavedAt(c: Context): Long = p(c).getLong("war_at", 0L)

    suspend fun refreshWar(c: Context): CocClient.Result.Failed? {
        load(c)
        if (!OnlineKeyStore.enabled(c)) return null
        val clan = OnlineKeyStore.warClan(c) ?: return null
        fun live(w: CurrentWarResponse) = w.state == "preparation" || w.state == "inWar"
        val regular = CocClient.currentWar(c, clan)
        val regularWar = (regular as? CocClient.Result.Ok)?.value
        var chosen: CurrentWarResponse? = regularWar?.takeIf { live(it) }
        var failure: CocClient.Result.Failed? = regular as? CocClient.Result.Failed
        if (chosen == null) {
            when (val cwl = CocClient.cwlWar(c, clan)) {
                is CocClient.Result.Ok -> { chosen = cwl.value; if (cwl.value != null) failure = null }
                is CocClient.Result.Failed -> if (failure == null) failure = cwl
            }
        }
        val result = chosen ?: regularWar
        if (result == null && failure != null) { offline = true; return failure }
        war = result; offline = false
        p(c).edit().putString("war", json.encodeToString(result)).putLong("war_at", System.currentTimeMillis()).apply()
        return null
    }
}

/** Background refresh while the online features are on: the war every 15 minutes, the profile and season every 12 hours. */
class OnlineSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        if (!OnlineKeyStore.enabled(c)) return Result.success()
        val tag = com.killersparrow1.clashtrackers.data.StateRepository(c).selectedAccountTag.first()
        val failures = listOfNotNull(
            tag?.let { OnlineData.refreshPlayer(c, it) },
            tag?.let { runCatching { OnlineData.refreshBattleLog(c, it) }; null },
            OnlineData.refreshGoldPass(c),
            OnlineData.refreshWar(c),
            OnlineData.refreshClan(c),
        )
        runCatching { com.killersparrow1.clashtrackers.widget.WarWidgetUpdater.updateAll(c) }
        runCatching { com.killersparrow1.clashtrackers.widget.RankedWidgetUpdater.updateAll(c) }
        runCatching { WarReminder.check(c) }
        // A busy or down server is tried again later with growing waits; a wrong key or a missing clan is not retried.
        val retry = failures.any { it.error == CocApi.Error.Busy || it.error == CocApi.Error.Maintenance }
        return if (retry) Result.retry() else Result.success()
    }

    companion object {
        private const val NAME = "online_sync"

        /** Schedules the worker when the features are on and cancels it when they are off. */
        fun apply(c: Context) {
            val wm = WorkManager.getInstance(c.applicationContext)
            if (!OnlineKeyStore.enabled(c)) { wm.cancelUniqueWork(NAME); return }
            val req = PeriodicWorkRequestBuilder<OnlineSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
