package com.killersparrow1.clashtrackers.update

import android.content.Context
import com.killersparrow1.clashtrackers.data.MaxDataStore
import com.killersparrow1.clashtrackers.widget.WidgetIcons
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Pictures from ClashKing's asset site (assets.clashk.ing). The game data says where each item's picture is; the app
 * downloads them into its own storage and uses them ahead of the icons built into the app (those stay as the
 * placeholder until a picture has arrived). Everything is fetched the first time, then refreshed about once a week.
 */
object RemoteIcons {
    private const val HOST = "https://assets.clashk.ing/"
    private const val MAX_BYTES = 600_000
    private const val RETRY_AFTER_MS = 6 * 3_600_000L
    private const val REFRESH_AFTER_MS = 7 * 24 * 3_600_000L
    private const val PREFS = "remote_icons"

    private val LEVEL_FILE = Regex("^(\\d+)_(\\d+)\\.webp$")
    private val LEVEL_PATH = Regex("^((?:buildings|traps)/.+/)level_\\d+\\.webp$")

    private fun fullRefreshDue(prefs: android.content.SharedPreferences, now: Long) =
        now - prefs.getLong("last_full", 0L) !in 0 until REFRESH_AFTER_MS

    /** The path of [level] of a building or trap, from the path of its newest picture; null for anything else. */
    internal fun levelPath(path: String, level: Int): String? =
        LEVEL_PATH.matchEntire(path)?.let { "${it.groupValues[1]}level_$level.webp" }

    /**
     * Crafted defenses newer than the picture list: their art comes from the clash-of-clans-data package
     * (`.../defenses/<slug>/normal/level-<n>.png`), only until the asset site has them. Found by the name the game data gives
     * the id, or by [FALLBACK_BY_ID] for the ones known before the game data was updated.
     */
    private const val FALLBACK_HOST = "https://cdn.jsdelivr.net/npm/clash-of-clans-data/images/clan-capital/defenses/"
    private val FALLBACK_SLUGS = setOf("rocket-artillery", "mini-minion-hive", "goblin-thrower")
    private val FALLBACK_BY_ID = mapOf(103000014 to "rocket-artillery", 103000015 to "mini-minion-hive", 103000016 to "goblin-thrower")
    private const val FALLBACK_TRIES = 6

    internal fun fallbackSlug(id: Int): String? =
        FALLBACK_BY_ID[id] ?: com.killersparrow1.clashtrackers.core.NameMap.extra[id]
            ?.lowercase()?.replace(Regex("[^a-z0-9]+"), "-")?.trim('-')?.takeIf { it in FALLBACK_SLUGS }

    private fun fetchFallback(app: Context, id: Int, slug: String, level: Int) {
        val dir = File(app.filesDir, "remote_icons").also { it.mkdirs() }
        // The asked level, else the next lower one that exists; the nearest lower file is what gets drawn.
        for (l in level downTo maxOf(1, level - FALLBACK_TRIES + 1)) {
            if (File(dir, "${id}_$l.png").exists() || File(dir, "${id}_$l.webp").exists()) break
            // A picture put into our fork (assets/buildings/seasonal-defense/<name>/level_<n>.webp) wins over the package's.
            val forkFile = File(dir, "${id}_$l.webp")
            val forkBytes = listOf(slug.replace('-', '_'), slug).distinct().firstNotNullOfOrNull { folder ->
                runCatching { download("${AssetHosts.MIRROR}buildings/seasonal-defense/$folder/level_$l.webp") }.getOrNull()
            }
            if (forkBytes != null) {
                val tmp = File(dir, "${id}_$l.tmp")
                tmp.writeBytes(forkBytes)
                if (tmp.renameTo(forkFile)) break
            }
            val bytes = runCatching { download("$FALLBACK_HOST$slug/normal/level-$l.png", png = true) }.getOrNull() ?: continue
            val tmp = File(dir, "${id}_$l.tmp")
            tmp.writeBytes(bytes)
            if (tmp.renameTo(File(dir, "${id}_$l.png"))) break
        }
    }

    private val tried = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private val levelGate = Semaphore(4)
    @Volatile private var redrawJob: kotlinx.coroutines.Job? = null

    /**
     * Fetches the picture of [level] of building/trap [id] in the background, once (again after six hours if it
     * did not come). Widgets and screens draw what they have meanwhile and are redrawn when it arrives.
     */
    fun ensureLevel(context: Context, id: Int, level: Int) {
        if (level < 1) return
        val key = "${id}_$level"
        val now = System.currentTimeMillis()
        val last = tried[key]
        if (last != null && now - last < RETRY_AFTER_MS) return
        tried[key] = now
        val app = context.applicationContext
        scope.launch {
            val known = paths(app)[id.toString()]
            var saved = false
            if (known != null) {
                val path = levelPath(known, level)
                if (path != null && safePath(path)) {
                    val bytes = levelGate.withPermit { runCatching { downloadWithMirror(url(path)) }.getOrNull() }
                    if (bytes != null) {
                        val dir = File(app.filesDir, "remote_icons").also { it.mkdirs() }
                        val tmp = File(dir, "$key.tmp")
                        tmp.writeBytes(bytes)
                        saved = tmp.renameTo(File(dir, "$key.webp"))
                    }
                }
            }
            if (!saved) {
                val slug = fallbackSlug(id) ?: return@launch
                levelGate.withPermit { fetchFallback(app, id, slug, level) }
            }
            // Several arrive together: redraw once, shortly after the last one.
            redrawJob?.cancel()
            redrawJob = scope.launch {
                kotlinx.coroutines.delay(1_500)
                WidgetIcons.get(app).refreshRemote()
                MaxDataStore.touch()
                runCatching { com.killersparrow1.clashtrackers.widget.WidgetUpdater.updateAll(app, "icons") }
            }
        }
    }

    /** Downloads missing icons, and every icon again once a week. Returns how many were saved. Quiet on failure. */
    suspend fun sync(context: Context): Int = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val dir = File(app.filesDir, "remote_icons").also { it.mkdirs() }
        val now = System.currentTimeMillis()
        // Pictures whose path holds an apostrophe were refused before; try them again right away once, not after the wait.
        if (prefs.getInt("apostrophe_retry", 0) < 1) prefs.edit().remove("last_try").putInt("apostrophe_retry", 1).apply()
        val known = paths(app)
        val all = known.entries.toList()
        // Pictures of single levels fetched earlier (`<id>_<level>`) are refreshed with the rest.
        val levelled = if (!fullRefreshDue(prefs, now)) emptyList() else (dir.list() ?: emptyArray()).mapNotNull { file ->
            val m = LEVEL_FILE.matchEntire(file) ?: return@mapNotNull null
            val path = known[m.groupValues[1]]?.let { levelPath(it, m.groupValues[2].toInt()) } ?: return@mapNotNull null
            java.util.AbstractMap.SimpleEntry("${m.groupValues[1]}_${m.groupValues[2]}", path)
        }
        val refreshAll = fullRefreshDue(prefs, now)
        val todo = (all + levelled).filter { (name, _) -> refreshAll || !File(dir, "$name.webp").exists() }
        if (todo.isEmpty()) return@withContext 0
        if (!refreshAll && now - prefs.getLong("last_try", 0L) < RETRY_AFTER_MS) return@withContext 0
        prefs.edit().putLong("last_try", now).apply()

        val gate = Semaphore(4)
        val saved = coroutineScope {
            todo.map { (name, path) ->
                async {
                    gate.withPermit {
                        if (!safePath(path)) return@withPermit false
                        val bytes = runCatching { downloadWithMirror(url(path)) }.getOrNull() ?: return@withPermit false
                        val tmp = File(dir, "$name.tmp")
                        tmp.writeBytes(bytes)
                        tmp.renameTo(File(dir, "$name.webp"))
                    }
                }
            }.awaitAll().count { it }
        }
        // A full refresh only counts as done when (nearly) everything came through.
        if (refreshAll && saved >= todo.size * 0.9) prefs.edit().putLong("last_full", now).apply()
        if (saved > 0) {
            WidgetIcons.get(app).refreshRemote()
            MaxDataStore.touch()
            // Widgets drew the old pictures; draw them again.
            runCatching { com.killersparrow1.clashtrackers.widget.WidgetUpdater.updateAll(app, "icons") }
        }
        saved
    }

    /**
     * Icon name (a game data id such as `1000008`, or widget artwork such as `builder_potion`) -> path on the asset site.
     * The list built into the app (`assets/icon_paths.json`), plus the paths the game data names for newer items.
     */
    @Volatile private var pathsCache: Pair<Int, Map<String, String>>? = null

    internal fun paths(context: Context): Map<String, String> {
        val version = MaxDataStore.version
        pathsCache?.takeIf { it.first == version }?.let { return it.second }
        return buildPaths(context).also { pathsCache = version to it }
    }

    private fun buildPaths(context: Context): Map<String, String> {
        val out = linkedMapOf<String, String>()
        runCatching {
            context.assets.open("icon_paths.json").bufferedReader().use { text ->
                kotlinx.serialization.json.Json.parseToJsonElement(text.readText()).jsonObject["paths"]!!.jsonObject
                    .forEach { (k, v) -> out[k] = v.jsonPrimitive.content }
            }
        }
        MaxDataStore.get(context).items.forEach { (id, item) -> item.icon?.let { out[id.toString()] = it } }
        return out
    }

    /**
     * Only plain relative paths made of letters, digits and `_ - . /` are allowed, plus the apostrophe some item names carry
     * (`otto's_outpost`, `builder's_hut`); [url] sends it encoded.
     */
    internal fun safePath(path: String): Boolean =
        path.isNotEmpty() && path.length < 200 && !path.contains("..") && !path.startsWith("/") &&
            path.all { it.isLetterOrDigit() || it in "_-./'" } && path.endsWith(".webp")

    /** The address of [path] on the asset site, each part encoded (an apostrophe becomes %27). */
    internal fun url(path: String): String =
        HOST + path.split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    /** The asset site's file, or the same file from our fork when the site does not answer. */
    private fun downloadWithMirror(url: String): ByteArray? =
        AssetHosts.candidates(url).firstNotNullOfOrNull { runCatching { download(it) }.getOrNull() }

    private fun download(url: String, png: Boolean = false): ByteArray? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.instanceFollowRedirects = false  // the jsdelivr links used for the fallback answer directly
        try {
            if (conn.responseCode != 200) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            // WebP files start with "RIFF....WEBP".
            val ok = bytes.size in 12..MAX_BYTES && if (png) {
                bytes[0] == 0x89.toByte() && String(bytes, 1, 3, Charsets.US_ASCII) == "PNG"
            } else {
                String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
            }
            return bytes.takeIf { ok }
        } finally {
            conn.disconnect()
        }
    }
}
