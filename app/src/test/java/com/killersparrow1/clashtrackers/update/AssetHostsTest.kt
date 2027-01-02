package com.killersparrow1.clashtrackers.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetHostsTest {
    @Test
    fun hyphenFolderAlsoTriedWithUnderscores() {
        val url = "https://assets.clashk.ing/buildings/seasonal-defense/mini-minion_hive/level_1.webp"
        assertEquals(
            listOf(
                AssetHosts.MIRROR + "buildings/seasonal-defense/mini-minion_hive/level_1.webp",
                AssetHosts.MIRROR + "buildings/seasonal-defense/mini_minion_hive/level_1.webp",
                url,
            ),
            AssetHosts.candidates(url),
        )
    }

    @Test
    fun folderWithoutHyphenHasNoExtraCandidate() {
        val url = "https://assets.clashk.ing/buildings/seasonal-defense/rocket_artillery/level_1.webp"
        assertEquals(2, AssetHosts.candidates(url).size)
        assertNull(AssetHosts.underscoreFolder(url))
    }
}
