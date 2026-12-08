package com.killersparrow1.clashtrackers.online

import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The network side of the optional online features. Each call sends the user's key and the tag asked for, nothing else. */
object CocClient {
    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        data class Failed(val error: CocApi.Error?, val message: String) : Result<Nothing>
    }

    private const val MAX_BYTES = 600_000
    private const val MAX_ATTEMPTS = 3

    suspend fun player(c: Context, tag: String): Result<CocApi.PlayerProfile> {
        val key = OnlineKeyStore.key(c) ?: return Result.Failed(null, "No key saved")
        val clean = CocApi.normaliseTag(tag) ?: return Result.Failed(null, "That does not look like a player tag")
        return when (val r = get(key, "/players/${CocApi.pathTag(clean)}")) {
            is Result.Failed -> r
            is Result.Ok -> CocApi.parsePlayer(r.value)?.let { Result.Ok(it) } ?: Result.Failed(null, "The answer was not a player")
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
