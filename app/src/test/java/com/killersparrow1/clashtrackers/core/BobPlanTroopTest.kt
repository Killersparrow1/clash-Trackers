package com.killersparrow1.clashtrackers.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BobPlanTroopTest {
    private fun step(seconds: Long, hall: Long = 9) = listOf(seconds, seconds * 10, 5L, hall)

    @Test
    fun picksAHighTroopEvenWhenTheListedLevelsStopShort() {
        // Night Witch is listed to level 12 only, yet the player has it at 16: it still wins, priced like its last step.
        val json = """{"maxTh":19,"items":{
            "1000034":{"k":"B","c":"p","n":null,"l":[[0,0,4,1]]},
            "4000031":{"k":"S","c":"a","n":null,"l":[${(0 until 20).joinToString(",") { step(1_000_000).toString() }}]},
            "4000042":{"k":"S","c":"a","n":null,"l":[${(0 until 12).joinToString(",") { step(500_000).toString() }}]}
        }}"""
        val data = MaxData.fromJson(json)
        val export = VillageExport(
            tag = "#T", timestamp = 0, townHallLevel = 16, builderHutCount = 5, helpers = emptyList(), jobs = emptyList(),
            ownedLevels = mapOf(1000034 to listOf(9), 4000031 to listOf(13), 4000042 to listOf(16)),
        )
        val row = BobPlanner.compute(data, export)!!.rows.first { it.kind == BobKind.TROOP }
        assertEquals(4000042, row.itemId)
        assertEquals(16, row.have)
        assertEquals(1_000_000L, row.seconds) // two levels at the last known 500,000
    }
}
