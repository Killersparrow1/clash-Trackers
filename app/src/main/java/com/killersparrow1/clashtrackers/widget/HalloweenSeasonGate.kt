package com.killersparrow1.clashtrackers.widget

import android.content.Context
import com.killersparrow1.clashtrackers.core.HalloweenSeason
import java.time.ZonedDateTime

/** Android side of [HalloweenSeason], with a developer override. */
object HalloweenSeasonGate {
    private const val PREFS = "season_decor"

    fun active(c: Context, now: ZonedDateTime = ZonedDateTime.now()): Boolean = forced(c) || HalloweenSeason.inWindow(now)

    fun forced(c: Context): Boolean = p(c).getBoolean("debug_force_a", false)
    fun setForced(c: Context, on: Boolean) { p(c).edit().putBoolean("debug_force_a", on).apply() }

    private fun p(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
