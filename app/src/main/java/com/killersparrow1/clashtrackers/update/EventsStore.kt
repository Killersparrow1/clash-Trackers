package com.killersparrow1.clashtrackers.update

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.killersparrow1.clashtrackers.core.EventsConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The downloaded event schedule. It refreshes quietly in the background every time the app opens (switchable in
 * Clash > Events) and on demand; the last good copy is kept, so it also works offline.
 */
object EventsStore {
    /** Our asset repository first (edit the file there, no pull request), then the copy in the app repository. */
    private val URLS = listOf(
        AssetHosts.MIRROR + "events.json",
        "https://raw.githubusercontent.com/Killersparrow1/clash-Trackers/main/data/events.json",
    )
    private const val PREFS = "events_remote"
    private const val MIN_GAP_MS = 60_000L // not again within a minute (screen rotation, quick re-opens)
    private const val MAX_BYTES = 256 * 1024

    var config by mutableStateOf(EventsConfig.EMPTY)
        private set

    /** When the schedule was last downloaded successfully (epoch millis), 0 if never. */
    var updatedAt by mutableStateOf(0L)
        private set

    private var loaded = false

    private fun file(c: Context) = File(c.applicationContext.filesDir, "events_remote.json")
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The schedule always refreshes when the app opens; there is no switch for it any more. */
    fun auto(@Suppress("UNUSED_PARAMETER") c: Context) = true

    /** Reads the saved copy once. */
    fun load(c: Context) {
        if (loaded) return
        loaded = true
        runCatching { file(c).takeIf { it.exists() }?.readText() }.getOrNull()
            ?.let { EventsConfig.parse(it) }?.let { config = it }
        updatedAt = prefs(c).getLong("updated", 0L)
    }

    /** Downloads the schedule now. Throws [IOException] when it cannot be reached or is not a usable events file. */
    suspend fun refresh(c: Context) {
        var failure: IOException? = null
        var text: String? = null
        var parsed: EventsConfig? = null
        for (url in URLS) {
            try {
                val t = download(url)
                val p = EventsConfig.parse(t) ?: throw IOException("The event list is not valid")
                text = t; parsed = p
                break
            } catch (e: IOException) {
                failure = e
            }
        }
        if (text == null || parsed == null) throw failure ?: IOException("The event list could not be loaded")
        file(c).writeText(text)
        val now = System.currentTimeMillis()
        prefs(c).edit().putLong("updated", now).putLong("checked", now).apply()
        config = parsed
        updatedAt = now
    }

    private suspend fun download(url: String): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "ClashTrackers-events")
            if (conn.responseCode != 200) throw IOException("The event list answered ${conn.responseCode}")
            if (conn.contentLengthLong > MAX_BYTES) throw IOException("The event list is too large")
            conn.inputStream.use { it.readBytes() }.also { if (it.size > MAX_BYTES) throw IOException("The event list is too large") }
                .toString(Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }

    /** Called each time the app opens: refreshes when switched on, unless it just did. Failures are silent. */
    suspend fun refreshIfDue(c: Context) {
        load(c)
        if (!auto(c)) return
        val now = System.currentTimeMillis()
        val last = prefs(c).getLong("checked", 0L)
        if (now - last in 0 until MIN_GAP_MS) return
        prefs(c).edit().putLong("checked", now).apply()
        runCatching { refresh(c) }
    }
}
