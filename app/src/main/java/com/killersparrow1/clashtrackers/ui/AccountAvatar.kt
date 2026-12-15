package com.killersparrow1.clashtrackers.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * The picture a person picked for an account (any image placed in `assets/avatars`). It only changes what the account
 * button and list show; with none chosen the account keeps its Town Hall picture.
 */
object AccountAvatar {
    private const val PREFS = "account_avatar"
    private const val DIR = "avatars"
    private val EXT = setOf("png", "webp", "jpg", "jpeg")

    /** File names of the pictures offered to choose from. */
    fun choices(c: Context): List<String> =
        runCatching { c.assets.list(DIR)?.filter { it.substringAfterLast('.', "").lowercase() in EXT }?.sorted() }.getOrNull().orEmpty()

    fun get(c: Context, tag: String): String? =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(tag, null)?.takeIf { it in choices(c) }

    fun set(c: Context, tag: String, name: String?) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply { if (name == null) remove(tag) else putString(tag, name) }.apply()
    }

    /** Backdrop colours offered next to the pictures; with none chosen the backdrop is tinted from the picture itself. */
    val SWATCHES: List<Int> = listOf(
        0xFFE57373.toInt(), 0xFFFFB74D.toInt(), 0xFFFFD54F.toInt(), 0xFF81C784.toInt(), 0xFF4DB6AC.toInt(),
        0xFF64B5F6.toInt(), 0xFF7986CB.toInt(), 0xFFBA68C8.toInt(), 0xFFF06292.toInt(), 0xFF90A4AE.toInt(),
    )

    fun color(c: Context, tag: String): Int? {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (p.contains("color_$tag")) p.getInt("color_$tag", 0) else null
    }

    fun setColor(c: Context, tag: String, color: Int?) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (color == null) remove("color_$tag") else putInt("color_$tag", color)
        }.apply()
    }

    /** The picture's main colour (average of its visible pixels), used as the default backdrop. */
    fun dominantColor(bitmap: Bitmap): Int {
        val small = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (y in 0 until 16) for (x in 0 until 16) {
            val px = small.getPixel(x, y)
            val a = px ushr 24
            if (a < 128) continue
            r += (px shr 16) and 0xFF; g += (px shr 8) and 0xFF; b += px and 0xFF; n++
        }
        if (n == 0L) return 0xFF90A4AE.toInt()
        return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }

    fun bitmap(c: Context, name: String, px: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.assets.open("$DIR/$name").use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= px && bounds.outHeight / (sample * 2) >= px) sample *= 2
        c.assets.open("$DIR/$name").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }.getOrNull()
}
