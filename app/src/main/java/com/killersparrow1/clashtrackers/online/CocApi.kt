package com.killersparrow1.clashtrackers.online

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** Pure helpers for the optional online features (no Android, so they can be tested). */
object CocApi {
    /** Requests go through RoyaleAPI's proxy, so the user's key must allow this address (see the setup card). */
    const val BASE_URL = "https://cocproxy.royaleapi.dev/v1"
    const val PROXY_IP = "45.79.218.79"
    const val DEVELOPER_SITE = "https://developer.clashofclans.com"

    private val TAG = Regex("^#[0289PYLQGRJCUV]{3,12}$")

    /** `#2pp` style input made safe: trimmed, upper case, letter O read as zero, with a leading #. Null when it cannot be a tag. */
    fun normaliseTag(input: String): String? {
        val t = input.trim().uppercase().replace('O', '0').let { if (it.startsWith("#")) it else "#$it" }
        return t.takeIf { TAG.matches(it) }
    }

    /** The tag as it goes into a URL path (the # must be %23). */
    fun pathTag(tag: String): String = tag.replace("#", "%23")

    /** A key is a long token without spaces; this only catches obvious paste mistakes, Supercell checks the rest. */
    fun looksLikeKey(input: String): Boolean {
        val k = input.trim()
        return k.length in 40..2048 && k.none { it.isWhitespace() }
    }

    sealed interface Error {
        data object InvalidKey : Error      // 403 accessDenied.invalidIp or invalid key
        data object PrivateLog : Error      // 403 privateWarLog
        data object NotFound : Error        // 404
        data object Busy : Error            // 429 and 5xx, after retries
        data object Maintenance : Error     // 503
        data class Other(val code: Int) : Error
    }

    /** What an error answer means. [body] is the response text, which names the reason for a 403. */
    fun classify(code: Int, body: String?): Error = when (code) {
        403 -> if (body?.contains("privateWarLog") == true) Error.PrivateLog else Error.InvalidKey
        404 -> Error.NotFound
        503 -> Error.Maintenance
        429, 500, 502, 504 -> Error.Busy
        else -> Error.Other(code)
    }

    fun retryable(code: Int) = code == 429 || code in 500..599

    /** Seconds to wait before attempt [n] (1-based) when the server gave no Retry-After: 1, 2, 4. */
    fun backoffSec(n: Int): Long = 1L shl (n - 1).coerceIn(0, 2)

    data class PlayerProfile(
        val tag: String,
        val name: String,
        val townHall: Int?,
        val clanName: String?,
        val clanTag: String?,
        val league: String?,
    )

    /** Reads `GET /players/{tag}`; null when the answer is not a player. */
    fun parsePlayer(text: String): PlayerProfile? {
        val o = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        fun str(o: JsonObject, k: String) = (o[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val tag = str(o, "tag") ?: return null
        val name = str(o, "name") ?: return null
        val clan = o["clan"] as? JsonObject
        val tier = o["leagueTier"] as? JsonObject
        return PlayerProfile(
            tag = tag,
            name = name,
            townHall = (o["townHallLevel"] as? JsonPrimitive)?.intOrNull,
            clanName = clan?.let { str(it, "name") },
            clanTag = clan?.let { str(it, "tag") },
            league = tier?.let { str(it, "name") },
        )
    }

    /** The game's time format, `20261201T080000.000Z`, as epoch seconds; null when it is not that. */
    fun parseTime(text: String?): Long? = text?.let {
        runCatching {
            java.time.LocalDateTime.parse(it.substringBefore('.').removeSuffix("Z"), java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                .toEpochSecond(java.time.ZoneOffset.UTC)
        }.getOrNull()
    }

    /** `GET /goldpass/seasons/current`: when the current season ends. */
    fun parseSeasonEnd(text: String): Long? {
        val o = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        return parseTime((o["endTime"] as? JsonPrimitive)?.takeIf { it.isString }?.content)
    }

    /** `GET /clans/{tag}/capitalraidseasons?limit=1`: the start of the raid weekend that has not ended at [now], or null. */
    fun parseRaidStart(text: String, now: Long): Long? {
        val items = runCatching { Json.parseToJsonElement(text).jsonObject["items"] as? kotlinx.serialization.json.JsonArray }.getOrNull() ?: return null
        for (e in items) {
            val o = e as? JsonObject ?: continue
            val start = parseTime((o["startTime"] as? JsonPrimitive)?.content) ?: continue
            val end = parseTime((o["endTime"] as? JsonPrimitive)?.content) ?: continue
            if (end > now) return start
        }
        return null
    }

    /** The war tags of the last two rounds that already have real tags (`#0` is a round not yet drawn), newest last. */
    fun cwlWarTags(group: LeagueGroupResponse): List<String> =
        group.rounds.filter { r -> r.warTags.any { it != "#0" } }.takeLast(2).flatMap { it.warTags }.filter { it != "#0" }

    /**
     * Our clan's war among the league's wars, shown from our side. Prefers the one being fought, then the one being
     * prepared, then the latest that ended.
     */
    fun pickCwlWar(wars: List<CurrentWarResponse>, clanTag: String): CurrentWarResponse? {
        val me = normaliseTag(clanTag) ?: return null
        val mine = wars.mapNotNull { w ->
            when {
                normaliseTag(w.clan?.tag ?: "") == me -> w
                normaliseTag(w.opponent?.tag ?: "") == me -> w.copy(clan = w.opponent, opponent = w.clan)
                else -> null
            }
        }
        return mine.lastOrNull { it.state == "inWar" } ?: mine.lastOrNull { it.state == "preparation" } ?: mine.lastOrNull()
    }
}
