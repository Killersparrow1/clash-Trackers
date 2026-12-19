package com.killersparrow1.clashtrackers.core

import com.killersparrow1.clashtrackers.online.CurrentWarResponse
import com.killersparrow1.clashtrackers.online.WarAttack
import com.killersparrow1.clashtrackers.online.WarClan
import com.killersparrow1.clashtrackers.online.WarMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarWidgetModelTest {
    private fun war(state: String = "inWar") = CurrentWarResponse(
        state = state, teamSize = 3, attacksPerMember = 2,
        clan = WarClan(
            name = "Us", stars = 6, attacks = 4,
            members = listOf(
                WarMember("#PPP", "Amal", 1, listOf(WarAttack(3, 100.0), WarAttack(2, 80.0))),
                WarMember("#YYY", "Ben", 2, listOf(WarAttack(1, 40.0))),
                WarMember("#LLL", "Cara", 3, null),
            ),
        ),
        opponent = WarClan(name = "Them", stars = 3, attacks = 2),
    )

    @Test fun myAttacksAndBest() {
        val i = WarWidgetLogic.build(war(), "#yyy")
        assertTrue(i.hasMe)
        assertEquals(1, i.myUsed); assertEquals(1, i.myLeft); assertEquals(1, i.myBestStars); assertEquals(40, i.myBestPercent)
        val a = WarWidgetLogic.build(war(), "#PPP")
        assertEquals(0, a.myLeft); assertEquals(3, a.myBestStars); assertEquals(100, a.myBestPercent)
    }

    @Test fun clanTotalsAndShare() {
        val i = WarWidgetLogic.build(war(), null)
        assertFalse(i.hasMe)
        assertEquals(4, i.ourUsed); assertEquals(6, i.ourTotal); assertEquals(2, i.theirUsed)
        assertEquals(6f / 9f, i.starShare, 0.001f)
        assertEquals(0.5f, WarWidgetLogic.build(CurrentWarResponse(state = "inWar", teamSize = 1), null).starShare, 0f)
    }

    @Test fun unusedNamesOnlyDuringBattle() {
        assertEquals(listOf("Ben", "Cara"), WarWidgetLogic.build(war(), null).unused)
        assertTrue(WarWidgetLogic.build(war("preparation"), null).unused.isEmpty())
        assertTrue(WarWidgetLogic.build(war("warEnded"), null).unused.isEmpty())
    }

    @Test fun leagueRoundHasOneAttack() {
        val i = WarWidgetLogic.build(war().copy(attacksPerMember = 0, cwl = true), "#LLL")
        assertEquals(1, i.myAllowed); assertEquals(1, i.myLeft)
    }

    @Test fun unusedLine() {
        assertEquals("", WarWidgetLogic.unusedLine(emptyList()))
        assertEquals("A, B", WarWidgetLogic.unusedLine(listOf("A", "B")))
        assertEquals("A, B, C +2", WarWidgetLogic.unusedLine(listOf("A", "B", "C", "D", "E")))
    }

    @Test fun historyIsNewestFirstWithDefenderNames() {
        val w = war().copy(
            clan = war().clan!!.copy(
                members = listOf(
                    WarMember("#PPP", "Amal", 1, listOf(WarAttack(3, 100.0, "#PPP", "#QQQ", 2))),
                    WarMember("#YYY", "Ben", 2, listOf(WarAttack(1, 40.0, "#YYY", "#RRR", 4))),
                ),
            ),
            opponent = WarClan(
                name = "Them", stars = 3, attacks = 1,
                members = listOf(
                    WarMember("#QQQ", "Quin", 1, listOf(WarAttack(2, 70.0, "#QQQ", "#PPP", 3))),
                    WarMember("#RRR", "Rex", 2, null),
                ),
            ),
        )
        val h = WarWidgetLogic.build(w, null).history
        assertEquals(listOf(4, 3, 2), h.map { it.order })
        assertEquals("Ben", h[0].attacker); assertEquals("Rex", h[0].defender); assertTrue(h[0].ours)
        assertEquals("Quin", h[1].attacker); assertEquals("Amal", h[1].defender); assertFalse(h[1].ours)
    }

    @Test fun myAttacksAreInOrderWithTheirOwnNumbers() {
        val w = war().copy(
            clan = war().clan!!.copy(
                members = listOf(
                    WarMember("#PPP", "Amal", 1, listOf(WarAttack(2, 80.0, "#PPP", "#QQQ", 5), WarAttack(3, 100.0, "#PPP", "#RRR", 2))),
                ),
            ),
            opponent = WarClan(
                name = "Them", stars = 0, attacks = 0,
                members = listOf(WarMember("#QQQ", "Quin", 1, null), WarMember("#RRR", "Rex", 2, null)),
            ),
        )
        val i = WarWidgetLogic.build(w, "#PPP")
        assertEquals("Amal", i.myName)
        assertEquals(listOf(2, 5), i.myAttacks.map { it.order })
        assertEquals(listOf(3, 2), i.myAttacks.map { it.stars })
        assertEquals(listOf("Rex", "Quin"), i.myAttacks.map { it.defender })
        assertTrue(WarWidgetLogic.build(w, null).myAttacks.isEmpty())
        assertTrue(i.others.none { it.attackerTag == "#PPP" })
        assertEquals(2, WarWidgetLogic.build(w, null).others.size)
    }
}
