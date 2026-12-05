package com.killersparrow1.clashtrackers.core.festival

import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Reads the real assets/festivals.json that ships in the app. */
class BundledCatalogTest {
    private fun load(): FestivalCatalog {
        val f = listOf("src/main/assets/festivals.json", "app/src/main/assets/festivals.json").map(::File).first { it.exists() }
        return assertNotNull(FestivalCatalogParser.parse(f.readText()), "festivals.json must parse")
    }

    private val approvedRagebait = setOf("halloween", "free_loot_day", "wall_upgrade_day", "builder_potion_day", "clan_games", "raid_weekend", "archer_queen_day", "april_fools")

    @Test fun twentySixFestivalsWithPersonalization() {
        val c = load()
        assertEquals(26, c.festivals.size)
        for (f in c.festivals) {
            val p = assertNotNull(f.personalization, f.id)
            assertTrue(p.rules.isNotEmpty(), f.id)
            assertTrue(f.bodyTemplates.isNotEmpty(), f.id)
        }
    }

    @Test fun everyRuleHasTheSixEverydayStylesAndRagebaitOnlyOnTheApprovedEight() {
        for (f in load().festivals) for (r in f.personalization!!.rules) {
            for (s in WishStyle.EVERYDAY) assertTrue(s in r.messages, "${f.id}/${r.id} lacks ${s.key}")
            if (WishStyle.RAGEBAIT in r.messages) assertTrue(f.id in approvedRagebait, "${f.id} must not have ragebait")
        }
    }

    @Test fun styleTextsDifferWithinARule() {
        for (f in load().festivals) for (r in f.personalization!!.rules) {
            val texts = WishStyle.entries.mapNotNull { r.messages[it] }
            assertEquals(texts.size, texts.toSet().size, "${f.id}/${r.id} repeats a text across styles")
        }
    }

    @Test fun everyFestivalHasADateInTheNextTwoYears() {
        val from = LocalDate.of(2026, 12, 5)
        for (f in load().festivals) {
            val d = FestivalExpander.dates(f, from, from.plusYears(2), CalendarRules)
            assertTrue(d.isNotEmpty(), "${f.id} never happens")
        }
    }
}
