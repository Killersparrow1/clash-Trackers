package com.killersparrow1.clashtrackers.widget

import android.content.Context
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.RemoteViews
import com.killersparrow1.clashtrackers.R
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
    fun forget(c: Context, id: Int) { prefs(c).edit().remove("on_$id").remove("pos_$id").remove("slot_$id").remove("n_$id").apply() }

    /** A stacked widget: tapping the account name in the header ([R.id.who], [R.id.who_img]) shows the next account. */
    fun bindHeader(c: Context, rv: RemoteViews, id: Int) {
        if (id == 0 || !enabled(c, id)) return
        val intent = Intent(c, ClashWidgetReceiver::class.java)
            .setAction(ClashWidgetReceiver.ACTION_STACK)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        val pi = PendingIntent.getBroadcast(c, 100000 + id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        rv.setOnClickPendingIntent(R.id.who, pi)
        rv.setOnClickPendingIntent(R.id.who_img, pi)
    }

    /** The account a stacked widget shows now: [baseTag] moved on by the number of taps, wrapping round. */
    fun tagFor(c: Context, id: Int, baseTag: String?, accounts: List<AccountMeta>): String? {
        if (!enabled(c, id) || accounts.size < 2) return baseTag
        val start = accounts.indexOfFirst { it.tag == baseTag }.coerceAtLeast(0)
        val n = accounts.size
        val slot = (((start + offset(c, id)) % n) + n) % n
        prefs(c).edit().putInt("slot_$id", slot).putInt("n_$id", n).apply()
        return accounts[slot].tag
    }

    /** Page dots for the header of a stacked widget, such as `●○○` (the account shown is filled); null when it is not stacked. */
    fun dots(c: Context, id: Int): String? {
        if (id == 0 || !enabled(c, id)) return null
        val p = prefs(c)
        val n = p.getInt("n_$id", 0)
        val slot = p.getInt("slot_$id", 0)
        if (n < 2) return null
        if (n > 6) return "${slot + 1}/$n"
        return buildString { for (i in 0 until n) append(if (i == slot) '●' else '○') }
    }
}
