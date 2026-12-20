package com.killersparrow1.clashtrackers.update

import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * "What's new" after an update: the text of the GitHub release (the release notes written by hand), shown once per
 * version. Release builds read the release of their own version (tag CT<version>), falling back to the latest release;
 * dev builds read the latest release. The popup is remembered by version code, so it appears once after each update
 * and never on a fresh install.
 */
object WhatsNew {
    private const val API = "https://api.github.com/repos/Killersparrow1/clash-Trackers/releases"
    private const val PREFS = "whats_new"
    private const val MAX_BYTES = 200_000

    /** [body] may be blank when a release has no notes. */
    data class Notes(val tag: String, val version: String, val date: String, val body: String)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun code(c: Context): Int = runCatching {
        @Suppress("DEPRECATION") c.packageManager.getPackageInfo(c.packageName, 0).versionCode
    }.getOrDefault(0)

    /** True once after an update (and after the update of an app that never showed this before); never on a fresh install. */
    fun due(c: Context): Boolean {
        val now = code(c)
        val seen = prefs(c).getInt("seen_code", -1)
        if (seen >= 0) return now > seen
        val info = runCatching { c.packageManager.getPackageInfo(c.packageName, 0) }.getOrNull() ?: return false
        if (info.lastUpdateTime - info.firstInstallTime < 5_000) { markSeen(c); return false }
        return true
    }

    fun markSeen(c: Context) { prefs(c).edit().putInt("seen_code", code(c)).apply() }

    /** The notes, or null when they could not be fetched (no network, GitHub busy): then it is tried again next time. */
    suspend fun fetch(c: Context): Notes? = withContext(Dispatchers.IO) {
        val installed = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull().orEmpty()
        val dev = c.packageName.endsWith(".dev")
        val paths = if (dev || installed.isBlank()) listOf("latest") else listOf("tags/CT$installed", "latest")
        for (path in paths) {
            val notes = runCatching { parse(get("$API/$path")) }.getOrNull()
            if (notes != null) return@withContext notes
        }
        null
    }

    internal fun parse(json: String): Notes? {
        val root = Json.parseToJsonElement(json).jsonObject
        if ((root["draft"] as? JsonPrimitive)?.contentOrNull == "true") return null
        val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull ?: return null
        return Notes(
            tag = tag,
            version = tag.removePrefix("CT").removePrefix("v"),
            date = root["published_at"]?.jsonPrimitive?.contentOrNull.orEmpty().take(10),
            body = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim(),
        )
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "ClashTrackers-whats-new")
            if (conn.responseCode != 200) throw IOException("GitHub answered ${conn.responseCode}")
            if (conn.contentLengthLong > MAX_BYTES) throw IOException("The release is too large")
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size > MAX_BYTES) throw IOException("The release is too large")
            return bytes.toString(Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }
}
