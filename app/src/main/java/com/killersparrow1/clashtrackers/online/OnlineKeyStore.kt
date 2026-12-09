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

    /** The Timers-tab "connect" banner was closed. */
    fun bannerDismissed(c: Context): Boolean = p(c).getBoolean("banner_dismissed", false)
    fun dismissBanner(c: Context) { p(c).edit().putBoolean("banner_dismissed", true).apply() }

    fun remove(c: Context) { val d = bannerDismissed(c); p(c).edit().clear().putBoolean("banner_dismissed", d).apply() }
}
