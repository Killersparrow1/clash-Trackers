package com.killersparrow1.clashtrackers.update

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * A small remote switchboard: `data/remote_config.json` on the main branch, downloaded when the app opens and kept
 * on disk, so it also works offline. Keys: christmas_widget_enabled, christmas_widget_theme_id,
 * festival_wishes_enabled, festival_catalog_version, festival_catalog_json (a JSON object, or a string holding one).
 * Every key is optional; a missing or broken file changes nothing.
 */
class RemoteConfig(private val values: JsonObject) {
    val christmasWidgetEnabled: Boolean? get() = (values["christmas_widget_enabled"] as? JsonPrimitive)?.booleanOrNull
    val christmasWidgetThemeId: String? get() = (values["christmas_widget_theme_id"] as? JsonPrimitive)?.contentOrNull
    val festivalWishesEnabled: Boolean get() = (values["festival_wishes_enabled"] as? JsonPrimitive)?.booleanOrNull ?: true
    val festivalCatalogVersion: Long get() = (values["festival_catalog_version"] as? JsonPrimitive)?.longOrNull ?: 0L

    /** The override catalog as JSON text, or null. */
    val festivalCatalogJson: String? get() = when (val v = values["festival_catalog_json"]) {
        null -> null
        is JsonPrimitive -> v.contentOrNull
        else -> v.toString()
    }

    companion object {
        val EMPTY = RemoteConfig(JsonObject(emptyMap()))
        private const val URL_TEXT = "https://raw.githubusercontent.com/Killersparrow1/clash-Trackers/main/data/remote_config.json"
        private const val MAX_BYTES = 512 * 1024
        private const val MIN_GAP_MS = 60_000L

        @Volatile private var cached: RemoteConfig? = null
        @Volatile private var lastTry = 0L

        fun parse(text: String): RemoteConfig? =
            runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()?.let { RemoteConfig(it) }

        private fun file(c: Context) = File(c.applicationContext.filesDir, "remote_config.json")

        /** The saved copy (read once), or [EMPTY]. */
        fun get(c: Context): RemoteConfig = cached ?: synchronized(this) {
            cached ?: (runCatching { file(c).takeIf { it.exists() }?.readText() }.getOrNull()?.let { parse(it) } ?: EMPTY)
                .also { cached = it }
        }

        /** Downloads the file; returns true when the content changed. Throws [IOException] when it cannot be reached or read. */
        suspend fun refresh(c: Context): Boolean {
            val now = System.currentTimeMillis()
            if (now - lastTry < MIN_GAP_MS) return false
            lastTry = now
            val text = withContext(Dispatchers.IO) {
                val conn = URL(URL_TEXT).openConnection() as HttpURLConnection
                try {
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 15_000
                    conn.setRequestProperty("User-Agent", "ClashTrackers-config")
                    if (conn.responseCode != 200) throw IOException("The remote config answered ${conn.responseCode}")
                    if (conn.contentLengthLong > MAX_BYTES) throw IOException("The remote config is too large")
                    conn.inputStream.use { it.readBytes() }.also { if (it.size > MAX_BYTES) throw IOException("The remote config is too large") }
                        .toString(Charsets.UTF_8)
                } finally {
                    conn.disconnect()
                }
            }
            val parsed = parse(text) ?: throw IOException("The remote config is not a JSON object")
            val changed = text != runCatching { file(c).takeIf { it.exists() }?.readText() }.getOrNull()
            withContext(Dispatchers.IO) { file(c).writeText(text) }
            cached = parsed
            return changed
        }
    }
}
