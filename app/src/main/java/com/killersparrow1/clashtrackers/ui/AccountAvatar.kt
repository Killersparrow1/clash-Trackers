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

    fun bitmap(c: Context, name: String, px: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.assets.open("$DIR/$name").use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= px && bounds.outHeight / (sample * 2) >= px) sample *= 2
        c.assets.open("$DIR/$name").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }.getOrNull()
}
