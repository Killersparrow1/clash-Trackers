package com.killersparrow1.clashtrackers.core.festival

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FestivalCatalogTest {
    private fun asset(): FestivalCatalog {
        val text = File("src/main/assets/festivals.json").readText()
        return FestivalCatalogParser.parse(text)!!
    }

    private fun entry(id: String, name: String = "N", extra: String = "") = """
        {"id":"$id","name":"$name","category":"fun","recurrence":{"type":"fixed","month":3,"day":4},
         "notifyLocalTime":"09:00","titleTemplate":"T {username}","bodyTemplate":"B","priority":5,"enabled":true$extra}"""

    @Test fun bundledCatalogParsesWithAllFourteenEntries() {
        val c = asset()
        assertEquals(14, c.festivals.size)
        assertEquals(
            setOf("new_year", "lunar_new_year", "valentines", "holi", "eid_al_fitr", "easter", "eid_al_adha", "app_anniversary",
                "builder_appreciation", "diwali", "halloween", "thanksgiving_us", "christmas", "new_years_eve"),
            c.festivals.map { it.id }.toSet(),
        )
    }

    @Test fun remoteWinsByIdAndAddsNewEntries() {
        val a = asset()
        val remote = FestivalCatalogParser.parse("""{"version":7,"festivals":[${entry("christmas", "Remote Xmas")},${entry("extra_day")}]}""")!!
        val m = FestivalCatalogParser.merge(a, remote)
        assertEquals("Remote Xmas", m.festivals.first { it.id == "christmas" }.name)
        assertEquals(15, m.festivals.size)
        assertEquals(7, m.version)
    }

    @Test fun invalidRemoteFallsBackToAsset() {
        val a = asset()
        for (bad in listOf(
            "not json",
            """{"festivals":[{"id":"x"}]}""",
            """{"festivals":[${entry("a")},${entry("a")}]}""", // duplicate id
            """{"festivals":[{"id":"x","name":"N","category":"religion","recurrence":{"type":"fixed","month":1,"day":1},"notifyLocalTime":"09:00","titleTemplate":"t","bodyTemplate":"b","priority":1,"enabled":true}]}""",
            """{"festivals":[{"id":"x","name":"N","category":"fun","recurrence":{"type":"fixed","month":13,"day":1},"notifyLocalTime":"09:00","titleTemplate":"t","bodyTemplate":"b","priority":1,"enabled":true}]}""",
            """{"festivals":[{"id":"x","name":"N","category":"fun","recurrence":{"type":"table","dates":["2026-02-30"]},"notifyLocalTime":"09:00","titleTemplate":"t","bodyTemplate":"b","priority":1,"enabled":true}]}""",
        )) {
            assertNull(bad, FestivalCatalogParser.parse(bad))
            assertEquals(a, FestivalCatalogParser.merge(a, FestivalCatalogParser.parse(bad)))
        }
    }

    @Test fun remoteCanDisableAnEntry() {
        val remote = FestivalCatalogParser.parse("""{"festivals":[${entry("christmas", extra = "").replace("\"enabled\":true", "\"enabled\":false")}]}""")!!
        val m = FestivalCatalogParser.merge(asset(), remote)
        assertTrue(!m.festivals.first { it.id == "christmas" }.enabled)
    }

    @Test fun weekdayAcceptsNamesAndNumbers() {
        val r = """{"festivals":[{"id":"w","name":"N","category":"fun","recurrence":{"type":"nth_weekday","month":11,"weekday":4,"nth":4},"notifyLocalTime":"09:00","titleTemplate":"t","bodyTemplate":"b","priority":1,"enabled":true}]}"""
        assertNotNull(FestivalCatalogParser.parse(r))
    }
}
