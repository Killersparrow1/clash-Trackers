package com.killersparrow1.clashtrackers.widget

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClashmasTreePickTest {
    private val years = (2012..2025).toList()

    @Test fun sameDayGivesSameTree() {
        val d = LocalDate.of(2026, 12, 21)
        assertEquals(ClashmasTree.pickDaily(years, d), ClashmasTree.pickDaily(years, d))
    }

    @Test fun christmasDayShowsTheNewestTree() {
        assertEquals(2025, ClashmasTree.pickDaily(years, LocalDate.of(2026, 12, 25)))
        assertEquals(2026, ClashmasTree.pickDaily(years + 2026, LocalDate.of(2026, 12, 25)))
    }

    @Test fun otherDaysVaryAndStayInRange() {
        val picks = (20..26).map { ClashmasTree.pickDaily(years, LocalDate.of(2026, 12, it)) }
        assertTrue(picks.all { it in years })
        assertTrue(picks.toSet().size > 1)
    }

    @Test fun nothingAvailableGivesNull() {
        assertNull(ClashmasTree.pickDaily(emptyList(), LocalDate.of(2026, 12, 21)))
        assertNull(ClashmasTree.pickDaily(listOf(2030), LocalDate.of(2026, 12, 21)))
    }
}
