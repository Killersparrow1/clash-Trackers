package com.killersparrow1.clashtrackers.online

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CocModelsTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test fun playerReadsWithExtraAndMissingFields() {
        val p = json.decodeFromString<PlayerResponse>(
            """{"tag":"#2PP0","name":"Chief","townHallLevel":16,"trophies":5200,"warStars":900,"donations":10,"extra":{"a":1},"leagueTier":{"id":1,"name":"Legend League"}}""",
        )
        assertEquals(16, p.townHallLevel)
        assertEquals(5200, p.trophies)
        assertEquals(0, p.donationsReceived)
        assertEquals("Legend League", p.leagueTier?.name)
        assertNull(p.clan)
    }

    @Test fun warReads() {
        val w = json.decodeFromString<CurrentWarResponse>(
            """{"state":"inWar","teamSize":15,"attacksPerMember":2,"endTime":"20261209T080000.000Z","clan":{"name":"A","stars":10,"destructionPercentage":55.5},"opponent":{"name":"B","stars":8}}""",
        )
        assertEquals("inWar", w.state)
        assertEquals(10, w.clan?.stars)
        assertEquals(8, w.opponent?.stars)
    }

    @Test fun notInWarIsTheDefault() = assertEquals("notInWar", json.decodeFromString<CurrentWarResponse>("{}").state)

    @Test fun goldPassReads() {
        assertEquals("20261201T080000.000Z", json.decodeFromString<GoldPassResponse>("""{"startTime":"20261101T080000.000Z","endTime":"20261201T080000.000Z"}""").endTime)
    }
}
