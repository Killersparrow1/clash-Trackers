package com.killersparrow1.clashtrackers.core.festival

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarRulesTest {
    private val rules = CalendarRules { y -> IcuLunar.newYear(y) }
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun easterMatchesKnownDates() {
        val known = mapOf(2025 to "2025-04-20", 2026 to "2026-04-05", 2027 to "2027-03-28", 2028 to "2028-04-16", 2029 to "2029-04-01", 2030 to "2030-04-21", 2038 to "2038-04-25")
        for ((y, s) in known) assertEquals("$y", d(s), CalendarRules.easter(y))
    }

    @Test fun eidMatchesTheUmmAlQuraCalendar() {
        assertEquals(listOf(d("2025-03-30")), CalendarRules.hijri(2025, 10, 1))
        assertEquals(listOf(d("2026-03-20")), CalendarRules.hijri(2026, 10, 1))
        assertEquals(listOf(d("2027-03-09")), CalendarRules.hijri(2027, 10, 1))
        assertEquals(listOf(d("2025-06-06")), CalendarRules.hijri(2025, 12, 10))
        assertEquals(listOf(d("2026-05-27")), CalendarRules.hijri(2026, 12, 10))
        assertEquals(listOf(d("2027-05-16")), CalendarRules.hijri(2027, 12, 10))
        // An Islamic date can happen twice in one Gregorian year (2033).
        assertEquals(2, CalendarRules.hijri(2033, 10, 1).size)
    }

    @Test fun lunarNewYearMatchesKnownDates() {
        val known = mapOf(2025 to "2025-01-29", 2026 to "2026-02-17", 2027 to "2027-02-06", 2028 to "2028-01-26", 2029 to "2029-02-13",
            2030 to "2030-02-03", 2031 to "2031-01-23", 2032 to "2032-02-11", 2033 to "2033-01-31", 2034 to "2034-02-19", 2035 to "2035-02-08")
        for ((y, s) in known) assertEquals("$y", d(s), rules.datesIn("lunar_new_year", y, 0, 0).single())
    }

    @Test fun diwaliMatchesPublishedDates() {
        val known = mapOf(2025 to "2025-10-20", 2026 to "2026-11-08", 2027 to "2027-10-29", 2028 to "2028-10-17", 2029 to "2029-11-05",
            2030 to "2030-10-26", 2031 to "2031-11-14", 2032 to "2032-11-02", 2033 to "2033-10-22", 2034 to "2034-11-10", 2035 to "2035-10-30")
        for ((y, s) in known) assertEquals("$y", d(s), MoonCalendar.diwali(y))
    }

    @Test fun holiMatchesPublishedDatesWithinOneDay() {
        // 2026 is the known odd one (the full moon ends just before sunset; the published date is a day later).
        val known = mapOf(2027 to "2027-03-22", 2028 to "2028-03-11", 2029 to "2029-03-01", 2030 to "2030-03-20", 2031 to "2031-03-09",
            2032 to "2032-03-27", 2033 to "2033-03-16", 2034 to "2034-03-05", 2035 to "2035-03-24")
        for ((y, s) in known) assertEquals("$y", d(s), MoonCalendar.holi(y))
        assertEquals(d("2026-03-03"), MoonCalendar.holi(2026))
    }

    @Test fun moonDatesStayInTheirSeasonForManyYears() {
        for (y in 2026..2100) {
            val di = MoonCalendar.diwali(y)!!
            val ho = MoonCalendar.holi(y)!!
            assertTrue("diwali $y $di", di.isAfter(LocalDate.of(y, 10, 12)) && di.isBefore(LocalDate.of(y, 11, 18)))
            assertTrue("holi $y $ho", ho.isAfter(LocalDate.of(y, 2, 20)) && ho.isBefore(LocalDate.of(y, 3, 30)))
        }
    }

    @Test fun unknownRuleGivesNothing() {
        assertTrue(rules.datesIn("nope", 2026, 0, 0).isEmpty())
    }
}
