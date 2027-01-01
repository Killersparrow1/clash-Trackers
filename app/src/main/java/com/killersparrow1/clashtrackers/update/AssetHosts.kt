package com.killersparrow1.clashtrackers.update

import java.net.URL

/**
 * ClashKing announced it will shut most of its services down in January 2027, so every picture and the game data also have
 * a copy of the asset files in our own GitHub fork ([MIRROR]). A picture is asked from [CLASHKING] first and from the
 * copy when that does not answer.
 */
internal object AssetHosts {
    const val CLASHKING = "https://assets.clashk.ing/"
    const val MIRROR = "https://raw.githubusercontent.com/Killersparrow1/ClashKingAssets/main/assets/"
    private const val MIRROR_HOST = "raw.githubusercontent.com"
    private const val MIRROR_PATH = "/Killersparrow1/ClashKingAssets/"

    /** The address of the same file in the fork, or null when [url] is not a ClashKing asset address. */
    fun mirrorOf(url: String): String? = if (url.startsWith(CLASHKING)) MIRROR + url.removePrefix(CLASHKING) else null

    /** [url] itself, then its copy in the fork. */
    fun candidates(url: String): List<String> = listOfNotNull(url, mirrorOf(url))

    /** True for the fork's files only, not for other repositories on the same host. */
    fun isMirror(u: URL): Boolean = u.host == MIRROR_HOST && u.path.startsWith(MIRROR_PATH)
}
