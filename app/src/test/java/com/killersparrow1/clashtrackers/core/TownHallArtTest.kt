package com.killersparrow1.clashtrackers.core

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** A new Town Hall level in the game data must come with its picture, or the app silently shows the previous level's. */
class TownHallArtTest {
    private fun assets(path: String) = File("src/main/assets/$path")

    @Test fun everyTownHallLevelInTheGameDataHasItsOwnPicture() {
        val data = MaxData.fromJson(assets("max_data.json").readText())
        val missing = (1..data.maxTownHall).filter { !assets("townhall/th_$it.webp").exists() }
        assertTrue("No Town Hall picture (townhall/th_<level>.webp) for levels $missing", missing.isEmpty())
    }
}
