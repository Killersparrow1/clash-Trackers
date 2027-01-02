package com.killersparrow1.clashtrackers.online

import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString

/** The network side of the optional online features. Each call sends the user's key and the tag asked for, nothing else. */
object CocClient {
    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        data class Failed(val error: CocApi.Error?, val message: String) : Result<Nothing>
    }

    private const val MAX_BYTES = 1_500_000
    private const val MAX_ATTEMPTS = 3

    suspend fun player(c: Context, tag: String): Result<CocApi.PlayerProfile> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(tag) ?: return Result.Failed(null, "That does not look like a player tag")
        return when (val r = get(key, "/players/${CocApi.pathTag(clean)}")) {
            is Result.Failed -> r
            is Result.Ok -> CocApi.parsePlayer(r.value)?.let { Result.Ok(it) } ?: Result.Failed(null, "The answer was not a player")
        }
    }

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true }

    private inline fun <reified T> decode(text: String): T? = runCatching { json.decodeFromString<T>(text) }.getOrNull()

    suspend fun playerFull(c: Context, tag: String): Result<PlayerResponse> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(tag) ?: return Result.Failed(null, "That does not look like a player tag")
        return when (val r = get(key, "/players/${CocApi.pathTag(clean)}")) {
            is Result.Failed -> r
            is Result.Ok -> decode<PlayerResponse>(r.value)?.takeIf { it.tag.isNotEmpty() }?.let { Result.Ok(it) }
                ?: Result.Failed(null, "The answer was not a player")
        }
    }

    /** The player's recent battles, newest first. */
    suspend fun battleLog(c: Context, tag: String): Result<List<BattleLogEntry>> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(tag) ?: return Result.Failed(null, "That does not look like a player tag")
        return when (val r = get(key, "/players/${CocApi.pathTag(clean)}/battlelog")) {
            is Result.Failed -> r
            is Result.Ok -> decode<BattleLogResponse>(r.value)?.let { Result.Ok(it.items) }
                ?: decode<List<BattleLogEntry>>(r.value)?.let { Result.Ok(it) }
                ?: Result.Failed(null, "The answer was not a battle log")
        }
    }

    suspend fun clan(c: Context, clanTag: String): Result<ClanResponse> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(clanTag) ?: return Result.Failed(null, "That does not look like a clan tag")
        return when (val r = get(key, "/clans/${CocApi.pathTag(clean)}")) {
            is Result.Failed -> r
            is Result.Ok -> decode<ClanResponse>(r.value)?.takeIf { it.tag.isNotEmpty() }?.let { Result.Ok(it) } ?: Result.Failed(null, "The answer was not a clan")
        }
    }

    /** The last few finished wars. A private war log answers with [CocApi.Error.PrivateLog]. */
    suspend fun warLog(c: Context, clanTag: String, limit: Int = 6): Result<WarLogResponse> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(clanTag) ?: return Result.Failed(null, "That does not look like a clan tag")
        return when (val r = get(key, "/clans/${CocApi.pathTag(clean)}/warlog?limit=${limit.coerceIn(1, 50)}")) {
            is Result.Failed -> r
            is Result.Ok -> decode<WarLogResponse>(r.value)?.let { Result.Ok(it) } ?: Result.Failed(null, "The answer was not a war log")
        }
    }

    /** The latest raid weekend (running or finished), or Ok(null) when the clan has none. */
    suspend fun raid(c: Context, clanTag: String): Result<RaidSeason?> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(clanTag) ?: return Result.Failed(null, "That does not look like a clan tag")
        return when (val r = get(key, "/clans/${CocApi.pathTag(clean)}/capitalraidseasons?limit=1")) {
            is Result.Failed -> r
            is Result.Ok -> decode<RaidSeasonsResponse>(r.value)?.let { Result.Ok(it.items.firstOrNull()) } ?: Result.Failed(null, "The answer was not a raid season")
        }
    }

    suspend fun currentWar(c: Context, clanTag: String): Result<CurrentWarResponse> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(clanTag) ?: return Result.Failed(null, "That does not look like a clan tag")
        return when (val r = get(key, "/clans/${CocApi.pathTag(clean)}/currentwar")) {
            is Result.Failed -> r
            is Result.Ok -> decode<CurrentWarResponse>(r.value)?.let { Result.Ok(it) } ?: Result.Failed(null, "The answer was not a war")
        }
    }

    /**
     * The clan's Clan War League war that matters now, or Ok(null) when the clan is not in a league. Looks at the last two
     * rounds (one is fought while the next is prepared), so up to eight small calls.
     */
    suspend fun cwlWar(c: Context, clanTag: String): Result<CurrentWarResponse?> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(clanTag) ?: return Result.Failed(null, "That does not look like a clan tag")
        val group = when (val r = get(key, "/clans/${CocApi.pathTag(clean)}/currentwar/leaguegroup")) {
            is Result.Failed -> return if (r.error == CocApi.Error.NotFound) Result.Ok(null) else r
            is Result.Ok -> decode<LeagueGroupResponse>(r.value) ?: return Result.Ok(null)
        }
        val wars = CocApi.cwlWarTags(group).mapNotNull { tag ->
            (get(key, "/clanwarleagues/wars/${CocApi.pathTag(tag)}") as? Result.Ok)?.let { decode<CurrentWarResponse>(it.value) }
        }
        return Result.Ok(CocApi.pickCwlWar(wars, clean)?.copy(cwl = true))
    }

    suspend fun goldPass(c: Context): Result<GoldPassResponse> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        return when (val r = get(key, "/goldpass/seasons/current")) {
            is Result.Failed -> r
            is Result.Ok -> decode<GoldPassResponse>(r.value)?.let { Result.Ok(it) } ?: Result.Failed(null, "The answer was not a season")
        }
    }

    /** When the current season ends, from the game servers. */
    suspend fun seasonEnd(c: Context): Long? {
        val key = OnlineKeyStore.key(c) ?: return null
        return (get(key, "/goldpass/seasons/current") as? Result.Ok)?.let { CocApi.parseSeasonEnd(it.value) }
    }

    /** Start of the clan's current or coming raid weekend, or null. */
    suspend fun raidStart(c: Context, clanTag: String, now: Long): Long? {
        val key = OnlineKeyStore.key(c) ?: return null
        val tag = CocApi.normaliseTag(clanTag) ?: return null
        return (get(key, "/clans/${CocApi.pathTag(tag)}/capitalraidseasons?limit=2") as? Result.Ok)
            ?.let { CocApi.parseRaidStart(it.value, now) }
    }

    /** One GET with up to three tries for busy answers (waiting 1, 2, then 4 seconds, or the server's Retry-After). */
    private suspend fun get(key: String, path: String): Result<String> = withContext(Dispatchers.IO) {
        var last: Result.Failed = Result.Failed(null, "No answer")
        for (attempt in 1..MAX_ATTEMPTS) {
            val conn = URL(CocApi.BASE_URL + path).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 10_000
                conn.readTimeout = 20_000
                conn.setRequestProperty("Authorization", "Bearer $key")
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("User-Agent", "ClashTrackers")
                val code = conn.responseCode
                if (code == 200) {
                    if (conn.contentLengthLong > MAX_BYTES) return@withContext Result.Failed(null, "The answer was too large")
                    val body = conn.inputStream.use { it.readBytes() }
                    if (body.size > MAX_BYTES) return@withContext Result.Failed(null, "The answer was too large")
                    return@withContext Result.Ok(body.toString(Charsets.UTF_8))
                }
                val errBody = runCatching { conn.errorStream?.use { it.readBytes().take(2000).toByteArray().toString(Charsets.UTF_8) } }.getOrNull()
                val err = CocApi.classify(code, errBody)
                last = Result.Failed(err, "HTTP $code")
                if (!CocApi.retryable(code) || attempt == MAX_ATTEMPTS) return@withContext last
                val wait = conn.getHeaderField("Retry-After")?.toLongOrNull()?.coerceIn(1, 10) ?: CocApi.backoffSec(attempt)
                delay(wait * 1000)
            } catch (e: IOException) {
                last = Result.Failed(null, e.message ?: "Network error")
                if (attempt == MAX_ATTEMPTS) return@withContext last
                delay(CocApi.backoffSec(attempt) * 1000)
            } finally {
                conn.disconnect()
            }
        }
        last
    }
}
