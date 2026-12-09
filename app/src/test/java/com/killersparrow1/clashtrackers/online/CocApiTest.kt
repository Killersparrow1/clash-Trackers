package com.killersparrow1.clashtrackers.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CocApiTest {
    @Test fun tagIsCleaned() {
        assertEquals("#2PP0", CocApi.normaliseTag(" 2pPo "))
        assertEquals("#2PP0", CocApi.normaliseTag("#2pp0"))
        assertNull(CocApi.normaliseTag("#HELLO!"))
        assertNull(CocApi.normaliseTag(""))
    }

    @Test fun hashIsEncodedForUrl() = assertEquals("%232PP0", CocApi.pathTag("#2PP0"))

    @Test fun keyShape() {
        assertTrue(CocApi.looksLikeKey("a".repeat(120)))
        assertFalse(CocApi.looksLikeKey("short"))
        assertFalse(CocApi.looksLikeKey("a".repeat(60) + " " + "b".repeat(60)))
    }

    @Test fun errors() {
        assertEquals(CocApi.Error.PrivateLog, CocApi.classify(403, "{\"reason\":\"privateWarLog\"}"))
        assertEquals(CocApi.Error.InvalidKey, CocApi.classify(403, "{\"reason\":\"accessDenied.invalidIp\"}"))
        assertEquals(CocApi.Error.NotFound, CocApi.classify(404, null))
        assertEquals(CocApi.Error.Maintenance, CocApi.classify(503, null))
        assertEquals(CocApi.Error.Busy, CocApi.classify(429, null))
        assertTrue(CocApi.retryable(502))
        assertFalse(CocApi.retryable(404))
    }

    @Test fun backoff() {
        assertEquals(listOf(1L, 2L, 4L), listOf(1, 2, 3).map { CocApi.backoffSec(it) })
    }

    @Test fun playerParses() {
        val p = CocApi.parsePlayer("""{"tag":"#2PP0","name":"Sparrow","townHallLevel":16,"clan":{"tag":"#C1","name":"Nest"},"leagueTier":{"name":"Gold League 2"}}""")!!
        assertEquals("Sparrow", p.name)
        assertEquals(16, p.townHall)
        assertEquals("Nest", p.clanName)
        assertEquals("Gold League 2", p.league)
        assertNull(CocApi.parsePlayer("not json"))
        assertNull(CocApi.parsePlayer("""{"name":"x"}"""))
    }

    @Test fun timesAndDates() {
        assertEquals(1796112000L, CocApi.parseTime("20261201T080000.000Z"))
        assertNull(CocApi.parseTime("nope"))
        assertEquals(1796112000L, CocApi.parseSeasonEnd("""{"startTime":"20261101T080000.000Z","endTime":"20261201T080000.000Z"}"""))
        val raids = """{"items":[{"startTime":"20261204T070000.000Z","endTime":"20261207T070000.000Z"},{"startTime":"20261127T070000.000Z","endTime":"20261130T070000.000Z"}]}"""
        assertEquals(CocApi.parseTime("20261204T070000.000Z"), CocApi.parseRaidStart(raids, CocApi.parseTime("20261205T000000.000Z")!!))
        assertNull(CocApi.parseRaidStart(raids, CocApi.parseTime("20261210T000000.000Z")!!))
    }
}
