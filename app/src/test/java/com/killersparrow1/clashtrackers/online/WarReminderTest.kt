package com.killersparrow1.clashtrackers.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WarReminderTest {
    private fun war(state: String, used: Int) = CurrentWarResponse(
        state = state, attacksPerMember = 2,
        clan = WarClan(members = listOf(WarMember(tag = "#2PP0", attacks = List(used) { WarAttack(3, 100.0) }.takeIf { used > 0 }), WarMember(tag = "#ABC"))),
    )

    @Test fun countsAttacksLeft() {
        assertEquals(2, WarReminder.attacksLeft(war("inWar", 0), "#2pp0"))
        assertEquals(1, WarReminder.attacksLeft(war("inWar", 1), "#2PP0"))
        assertEquals(0, WarReminder.attacksLeft(war("inWar", 2), "#2PP0"))
    }

    @Test fun onlyOnBattleDayAndForMembers() {
        assertNull(WarReminder.attacksLeft(war("preparation", 0), "#2PP0"))
        assertNull(WarReminder.attacksLeft(war("inWar", 0), "#NOTME"))
    }

    @Test fun reminderSchedule() {
        val h = 3_600L
        assertNull(WarReminder.due(10 * h, 2, emptySet()))
        assertEquals(4, WarReminder.due(3 * h, 2, emptySet()))
        assertNull(WarReminder.due(3 * h, 2, setOf(4)))
        assertEquals(1, WarReminder.due(h / 2, 2, setOf(4)))
        assertEquals(1, WarReminder.due(h / 2, 2, emptySet()))
        assertNull(WarReminder.due(h / 2, 2, setOf(1)))
        assertNull(WarReminder.due(h / 2, 0, emptySet()))
        assertNull(WarReminder.due(-5, 2, emptySet()))
    }
}
