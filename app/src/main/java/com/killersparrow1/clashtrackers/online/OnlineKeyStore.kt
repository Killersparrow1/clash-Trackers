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
    fun remove(c: Context) { p(c).edit().clear().apply() }
}
