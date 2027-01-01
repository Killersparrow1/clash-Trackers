package com.killersparrow1.clashtrackers.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pictures the official game servers point to (league and clan badges), saved on the phone so they load once. */
internal object RemoteImage {
    private const val MAX_BYTES = 300_000
    private val HOSTS = setOf("api-assets.clashofclans.com", "assets.clashk.ing")

    private fun file(c: Context, url: String) = File(File(c.applicationContext.cacheDir, "online_img").apply { mkdirs() }, "${url.hashCode().toUInt()}.png")

    suspend fun load(c: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        val f = file(c, url)
        return withContext(Dispatchers.IO) {
            runCatching { if (f.exists()) BitmapFactory.decodeFile(f.path) else null }.getOrNull()
                ?: com.killersparrow1.clashtrackers.update.AssetHosts.candidates(url).firstNotNullOfOrNull { candidate ->
                    runCatching {
                        val u = URL(candidate)
                        if (u.protocol != "https" || (u.host !in HOSTS && !com.killersparrow1.clashtrackers.update.AssetHosts.isMirror(u))) return@runCatching null
                        val conn = u.openConnection() as HttpURLConnection
                        try {
                            conn.connectTimeout = 10_000; conn.readTimeout = 15_000
                            if (conn.responseCode != 200 || conn.contentLengthLong > MAX_BYTES) return@runCatching null
                            val bytes = conn.inputStream.use { it.readBytes() }
                            if (bytes.size > MAX_BYTES) return@runCatching null
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                            f.writeBytes(bytes)
                            bmp
                        } finally { conn.disconnect() }
                    }.getOrNull()
                }
        }
    }
}

/** Decoded pictures kept in memory, so a card that scrolls back into view shows them in its first frame instead of decoding again. */
private val memoryImages = android.util.LruCache<String, ImageBitmap>(64)

/** The first of [urls] that loads, so a ClashKing picture can be tried before the game servers' own. */
@Composable
internal fun rememberRemoteImage(vararg urls: String?): ImageBitmap? {
    val context = LocalContext.current
    val key = urls.toList()
    val image by produceState<ImageBitmap?>(key.firstNotNullOfOrNull { u -> u?.let { memoryImages.get(it) } }, key) {
        for (u in key) {
            if (u == null) continue
            memoryImages.get(u)?.let { value = it; return@produceState }
            val bmp = RemoteImage.load(context, u)
            if (bmp != null) { val img = bmp.asImageBitmap(); memoryImages.put(u, img); value = img; break }
        }
    }
    return image
}
