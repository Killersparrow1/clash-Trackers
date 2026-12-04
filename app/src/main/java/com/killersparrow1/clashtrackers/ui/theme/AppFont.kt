package com.killersparrow1.clashtrackers.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.font.FontFamily

/** The font of titles and headings, chosen in Settings > Personalization. */
enum class AppFont(val key: String) {
    /** Lilita One, the bundled Clash-style font (Open Font License). */
    CLASH("clash"),
    /** The phone's own font. */
    SYSTEM("system"),
    /** Supercell-Magic, used only when `assets/fonts/supercell_magic.ttf` is in the app (see [AppFontStore.supercellAvailable]). */
    SUPERCELL("supercell");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: CLASH
    }
}

object AppFontStore {
    private const val PREFS = "app_font"
    const val SUPERCELL_ASSET = "fonts/supercell_magic.ttf"
    private val state = mutableStateOf<AppFont?>(null)
    private var supercell: FontFamily? = null

    /** True when the Supercell-Magic file is bundled. It is not shipped by default; see CONTRIBUTING.md. */
    fun supercellAvailable(context: Context): Boolean = supercellFamily(context) != null

    private fun supercellFamily(context: Context): FontFamily? {
        supercell?.let { return it }
        val face = runCatching { Typeface.createFromAsset(context.applicationContext.assets, SUPERCELL_ASSET) }.getOrNull() ?: return null
        return FontFamily(face).also { supercell = it }
    }

    fun get(context: Context): AppFont {
        val current by state
        current?.let { return it }
        val loaded = AppFont.fromKey(context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("font", null))
        state.value = loaded
        return loaded
    }

    fun set(context: Context, font: AppFont) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("font", font.key).apply()
        state.value = font
    }

    /** The family to use now; a missing Supercell file falls back to the Clash font. */
    fun family(context: Context): FontFamily = family(context, get(context))

    fun family(context: Context, font: AppFont): FontFamily = when (font) {
        AppFont.CLASH -> LilitaOne
        AppFont.SYSTEM -> FontFamily.Default
        AppFont.SUPERCELL -> supercellFamily(context) ?: LilitaOne
    }
}
