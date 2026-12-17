package com.killersparrow1.clashtrackers.sync

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.widget.WinterVillageGate
import java.time.LocalDate

/**
 * Which launcher icon the app shows. "Default" (themed) lets the phone's themed-icons setting tint it; "Colour"
 * never does; every PNG in app/icons adds one more (see generateAltIcons in app/build.gradle.kts). Each choice is a
 * launcher entry in the manifest and exactly one is enabled. Android may close the app or briefly show two entries
 * on some launchers when this changes.
 */
object AppIcon {
    private const val PKG = "com.killersparrow1.clashtrackers"
    private const val THEMED = "$PKG.IconThemed"
    private const val COLOUR = "$PKG.IconColour"
    /** The Winter icon (app/icons/Winter.png): only offered while the winter window is open (WinterVillageGate), and chosen on its own then. */
    private const val WINTER = "$PKG.IconAltWinter"

    class Choice(val component: String, val label: String, @DrawableRes val icon: Int)

    /** What the Settings card shows: Default, then the extra icons from app/icons in file-name order. */
    fun choices(context: Context): List<Choice> {
        val inSeason = WinterVillageGate.active(context)
        return all(context).filter { it.component != COLOUR && (inSeason || it.component != WINTER) }
    }

    /** Every launcher entry. Colour is the same picture as Default (only the themed-icons tint differs), so the card leaves it out. */
    private fun all(context: Context): List<Choice> {
        val r = context.resources
        val list = mutableListOf(
            Choice(THEMED, r.getString(R.string.icon_default), R.mipmap.ic_launcher),
            Choice(COLOUR, r.getString(R.string.icon_colour), R.mipmap.ic_launcher_colour),
        )
        val keys = r.getStringArray(R.array.alt_icon_keys)
        val labels = r.getStringArray(R.array.alt_icon_labels)
        val icons = r.obtainTypedArray(R.array.alt_icon_res)
        try {
            for (i in keys.indices) list += Choice("$PKG.${keys[i]}", labels[i], icons.getResourceId(i, 0))
        } finally {
            icons.recycle()
        }
        return list
    }

    private fun enabled(context: Context, component: String): Boolean =
        when (context.packageManager.getComponentEnabledSetting(ComponentName(context, component))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> component == THEMED // the manifest default: only the themed entry starts enabled
        }

    /** The component of the icon in use (the default one if none is clearly on). */
    private fun active(context: Context): String =
        all(context).firstOrNull { enabled(context, it.component) }?.component ?: THEMED

    /** The icon to highlight in the card: Colour counts as Default, as it looks the same. */
    fun current(context: Context): String = active(context).let { if (it == COLOUR) THEMED else it }

    fun select(context: Context, component: String) {
        val pm = context.packageManager
        // Enable the new entry first so the app never has no launcher icon.
        pm.setComponentEnabledSetting(ComponentName(context, component), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        all(context).filter { it.component != component }.forEach {
            pm.setComponentEnabledSetting(ComponentName(context, it.component), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }

    /** True unless an icon other than the themed one is on (Developer options switch). */
    fun themed(context: Context): Boolean = active(context) == THEMED

    fun setThemed(context: Context, themed: Boolean) = select(context, if (themed) THEMED else COLOUR)

    /**
     * Run when the app opens. When the winter window opens, the Winter icon becomes the icon once a year, but only if the
     * Default one is in use (a picked icon stays). When the window is over, the Winter icon goes back to Default.
     */
    fun syncSeason(context: Context) {
        if (all(context).none { it.component == WINTER }) return // no Winter.png in this build
        val prefs = context.applicationContext.getSharedPreferences("winter_village", Context.MODE_PRIVATE)
        val key = "icon_${LocalDate.now().year}"
        val now = active(context)
        if (WinterVillageGate.active(context)) {
            if (!prefs.getBoolean(key, false) && (now == THEMED || now == COLOUR)) select(context, WINTER)
            prefs.edit().putBoolean(key, true).apply()
        } else if (now == WINTER) {
            select(context, THEMED)
        }
    }
}
