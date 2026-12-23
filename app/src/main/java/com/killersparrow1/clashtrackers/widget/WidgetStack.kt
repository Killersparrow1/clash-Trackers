package com.killersparrow1.clashtrackers.widget

import android.content.Context
import com.killersparrow1.clashtrackers.core.AccountMeta

/**
 * "Stack accounts" for the main widget: one account at a time, a tap on the name in the header shows the next one.
 * The account chosen in the setup screen is where the stack starts; every registered account is in the stack.
 */
object WidgetStack {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("widget_stack", Context.MODE_PRIVATE)

    fun enabled(c: Context, id: Int): Boolean = prefs(c).getBoolean("on_$id", false)
    fun setEnabled(c: Context, id: Int, on: Boolean) {
        prefs(c).edit().putBoolean("on_$id", on).apply()
    }
    private fun offset(c: Context, id: Int): Int = prefs(c).getInt("pos_$id", 0)
    fun step(c: Context, id: Int) { prefs(c).edit().putInt("pos_$id", offset(c, id) + 1).apply() }
    fun forget(c: Context, id: Int) { prefs(c).edit().remove("on_$id").remove("pos_$id").apply() }

    /** The account a stacked widget shows now: [baseTag] moved on by the number of taps, wrapping round. */
    fun tagFor(c: Context, id: Int, baseTag: String?, accounts: List<AccountMeta>): String? {
        if (!enabled(c, id) || accounts.size < 2) return baseTag
        val start = accounts.indexOfFirst { it.tag == baseTag }.coerceAtLeast(0)
        val n = accounts.size
        return accounts[(((start + offset(c, id)) % n) + n) % n].tag
    }
}
