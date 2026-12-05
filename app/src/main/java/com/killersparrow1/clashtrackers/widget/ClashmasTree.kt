package com.killersparrow1.clashtrackers.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The yearly Clashmas Tree obstacle from ClashKing's assets, for the Winter Village widget. Years 2012-2025 are built
 * into the app (assets/clashmas/<year>.webp). For the current year the newest tree up to that year is used, so 2026
 * shows the 2025 tree until a 2026 picture exists; the app then tries to download it once (and again after a few
 * hours if it is not there yet), keeps it in its own storage and redraws the widgets. Nothing is hard-coded to a year.
 */
object ClashmasTree {
    private const val HOST = "https://assets.clashk.ing/obstacles/home-village/"
    private const val MAX_BYTES = 100_000
    private const val RETRY_AFTER_MS = 6 * 3_600_000L

    /** The year to show: the newest of [available] that is not after [year]; null when there is none. */
    fun pickYear(available: Collection<Int>, year: Int): Int? = available.filter { it <= year }.maxOrNull()

    private fun yearOf(name: String): Int? = Regex("^(\\d{4})\\.webp$").matchEntire(name)?.groupValues?.get(1)?.toIntOrNull()

    private fun bundled(c: Context): Set<Int> =
        (runCatching { c.assets.list("clashmas") }.getOrNull() ?: emptyArray()).mapNotNull { yearOf(it) }.toSet()

    private fun cacheDir(c: Context) = File(c.filesDir, "clashmas")

    private fun cached(c: Context): Set<Int> = (cacheDir(c).list() ?: emptyArray()).mapNotNull { yearOf(it) }.toSet()

    /** The tree for the current year, scaled to [heightPx]; null when no picture can be read. */
    fun bitmap(c: Context, heightPx: Int, year: Int = LocalDate.now().year): Bitmap? = runCatching {
        val fromCache = cached(c)
        val y = pickYear(bundled(c) + fromCache, year) ?: return null
        val src = if (y in fromCache) BitmapFactory.decodeFile(File(cacheDir(c), "$y.webp").path)
        else c.assets.open("clashmas/$y.webp").use { BitmapFactory.decodeStream(it) }
        if (src == null || src.height <= 0) return null
        val w = (src.width * heightPx.toFloat() / src.height).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(src, w, heightPx, true)
    }.getOrNull()

    private val tried = ConcurrentHashMap<Int, Long>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Fetches this year's tree when neither the app nor the cache has it. Quiet on any failure. */
    fun ensureCurrent(c: Context, year: Int = LocalDate.now().year) {
        val app = c.applicationContext
        if (year in bundled(app) || year in cached(app)) return
        val now = System.currentTimeMillis()
        val last = tried[year]
        if (last != null && now - last < RETRY_AFTER_MS) return
        tried[year] = now
        scope.launch {
            val bytes = runCatching { download("$HOST${year}_clashmas_tree.webp") }.getOrNull() ?: return@launch
            if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) == null) return@launch
            val dir = cacheDir(app).also { it.mkdirs() }
            val tmp = File(dir, "$year.tmp")
            tmp.writeBytes(bytes)
            if (tmp.renameTo(File(dir, "$year.webp"))) runCatching { WidgetUpdater.updateAll(app, "clashmas") }
        }
    }

    private fun download(url: String): ByteArray? {
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            if (conn.responseCode != 200 || conn.contentLengthLong > MAX_BYTES) null
            else conn.inputStream.use { it.readBytes() }.takeIf { it.size <= MAX_BYTES }
        } finally {
            conn.disconnect()
        }
    }
}
