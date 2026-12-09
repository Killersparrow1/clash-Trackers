package com.killersparrow1.clashtrackers.online

import android.content.Context

/**
 * The user's own Clash of Clans API key. It lives only in this app's private storage, is excluded from backups and
 * device transfers (see the backup rules), and is sent only to the proxy in [CocApi.BASE_URL]. Nothing is bundled.
 */
object OnlineKeyStore {
    private const val PREFS = "online_key"

    private fun p(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun key(c: Context): String? = p(c).getString("key", null)?.takeIf { it.isNotBlank() }
    fun hasKey(c: Context) = key(c) != null
    fun save(c: Context, key: String) { p(c).edit().putString("key", key.trim()).apply() }
    /** The clan of the village last tested, so the raid weekend can be asked for. Not secret, but lives with the key. */
    fun clanTag(c: Context): String? = p(c).getString("clan", null)
    fun setClanTag(c: Context, tag: String?) { p(c).edit().putString("clan", tag).apply() }
    /** The user's switch for the online features. Off means no call is ever made, even with a key saved. */
    fun enabled(c: Context): Boolean = hasKey(c) && p(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, on: Boolean) { p(c).edit().putBoolean("enabled", on).apply() }

    /** The "attacks left" war reminder; on by default. */
    fun warReminder(c: Context): Boolean = p(c).getBoolean("war_reminder", true)
    fun setWarReminder(c: Context, on: Boolean) { p(c).edit().putBoolean("war_reminder", on).apply() }

    /** The clan used for the war: the one on the player's profile, learned from the game servers. */
    fun warClan(c: Context): String? = clanTag(c)

    /** The player's role in the clan, learned from the profile, so Leader mode can switch itself on for leaders. */
    fun role(c: Context): String? = p(c).getString("role", null)
    fun setRole(c: Context, role: String?) { p(c).edit().putString("role", role).apply() }
    /** The user's own choice for Leader mode, or null while they have not touched it (then leaders get it on). */
    fun leaderOverride(c: Context): Boolean? = if (p(c).contains("leader_mode")) p(c).getBoolean("leader_mode", false) else null
    fun setLeaderOverride(c: Context, on: Boolean) { p(c).edit().putBoolean("leader_mode", on).apply() }
    fun leaderMode(c: Context): Boolean = enabled(c) && (leaderOverride(c) ?: (role(c) == "leader" || role(c) == "coLeader"))

    /** The Timers-tab "connect" banner was closed. */
    fun bannerDismissed(c: Context): Boolean = p(c).getBoolean("banner_dismissed", false)
    fun dismissBanner(c: Context) { p(c).edit().putBoolean("banner_dismissed", true).apply() }

    fun remove(c: Context) { val d = bannerDismissed(c); val lo = leaderOverride(c); p(c).edit().clear().putBoolean("banner_dismissed", d).apply(); if (lo != null) setLeaderOverride(c, lo) }
}
