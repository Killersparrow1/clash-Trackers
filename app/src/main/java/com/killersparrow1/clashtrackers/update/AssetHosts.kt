package com.killersparrow1.clashtrackers.update

import java.net.URL

/**
 * ClashKing announced it will shut most of its services down in January 2027, so every picture and the game data also have
 * a copy of the asset files in our own GitHub repository, Clash-Trackers_assets ([MIRROR]). A picture is asked from our repository first (it also holds
 * pictures we added ourselves) and from [CLASHKING] when it does not have it.
 */
internal object AssetHosts {
    const val CLASHKING = "https://assets.clashk.ing/"
    const val MIRROR = "https://raw.githubusercontent.com/Killersparrow1/Clash-Trackers_assets/main/assets/"
    private const val MIRROR_HOST = "raw.githubusercontent.com"
    private const val MIRROR_PATH = "/Killersparrow1/Clash-Trackers_assets/"

    /** The address of the same file in our repository, or null when [url] is not a ClashKing asset address. */
    fun mirrorOf(url: String): String? = if (url.startsWith(CLASHKING)) MIRROR + url.removePrefix(CLASHKING) else null

    /** Our repository first (files we added ourselves live only there, and it still answers after ClashKing is gone), then the original address. */
    fun candidates(url: String): List<String> {
        val mirror = mirrorOf(url)
        return listOfNotNull(mirror, mirror?.let(::underscoreFolder), url)
    }

    /**
     * A crafted defense's picture folder in our repository uses underscores ("mini_minion_hive") while the name in the game
     * data keeps its hyphen ("mini-minion_hive"). Null when the address has no such folder or nothing to change.
     */
    internal fun underscoreFolder(url: String): String? {
        val marker = "/seasonal-defense/"
        val i = url.indexOf(marker)
        if (i < 0) return null
        val start = i + marker.length
        val end = url.indexOf('/', start).takeIf { it > 0 } ?: return null
        val fixed = url.substring(0, start) + url.substring(start, end).replace('-', '_') + url.substring(end)
        return fixed.takeIf { it != url }
    }

    /** True for our repository's files only, not for other repositories on the same host. */
    fun isMirror(u: URL): Boolean = u.host == MIRROR_HOST && u.path.startsWith(MIRROR_PATH)
}
