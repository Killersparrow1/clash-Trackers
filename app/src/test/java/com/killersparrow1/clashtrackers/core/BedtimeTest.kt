package com.killersparrow1.clashtrackers.core

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BedtimeTest {
    private val utc = ZoneOffset.UTC
    private fun at(h: Int, m: Int = 0, day: Int = 14) = LocalDateTime.of(2026, 11, day, h, m).toEpochSecond(ZoneOffset.UTC)
    private val sleep = SleepWindow(23 * 60, 7 * 60)
    private val hour = 3600L

    // Item 1 (building): steps TO level 1..4 take 6 h, 12 h, 14 h, 100 h. Item 2 (hero): 12 h then 16 h. Item 3 (lab): level 2 takes 11.5 h.
    private val data = MaxData.fromJson(
        """{"maxTh":2,"items":{
          "1":{"k":"b","n":null,"l":[[21600,10,0,1],[43200,20,0,1],[50400,30,0,1],[360000,40,0,1]]},
          "2":{"k":"h","n":null,"l":[[43200,5,2,1],[57600,6,2,1]]},
          "3":{"k":"l","n":null,"l":[[0,0,1,1],[41400,7,1,1]]}
        }}""",
    )

    private fun export(owned: Map<Int, List<Int>>, jobs: List<Job> = emptyList()) = VillageExport(
        tag = "#T", timestamp = 0, townHallLevel = 1, builderHutCount = 5, helpers = emptyList(), jobs = jobs, ownedLevels = owned,
    )

    @Test fun sleepWindowKnowsWhenYouAreAsleep() {
        assertTrue(sleep.asleep(at(23, 30), utc))
        assertTrue(sleep.asleep(at(3), utc))
        assertFalse(sleep.asleep(at(7), utc))
        assertFalse(sleep.asleep(at(22, 59), utc))
        assertFalse(SleepWindow(600, 600).asleep(at(3), utc))
        assertEquals(at(7, 0, 15), sleep.nextAwake(at(23, 30), utc))
        assertEquals(at(19, 44), sleep.nextAwake(at(19, 44), utc))
    }

    @Test fun keepsOnlyUpgradesThatRunThroughTheNightAndEndAwake() {
        // Slot free 7:44 pm. Wake is 7:00 am next day (11 h 16 m later).
        val plan = Bedtime.plan(data, export(mapOf(1 to listOf(1), 2 to listOf(1))), PlanSlot.BUILDER, at(19, 44), sleep, utc)!!
        // Building 1 -> 2 takes 12 h (done 7:44 am) and hero 1 -> 2 takes 16 h (done 11:44 am): both in.
        val keys = plan.items.map { it.id to it.level }
        assertTrue((1 to 2) in keys)
        assertTrue((2 to 2) in keys)
        assertEquals(at(7, 44, 15), plan.items.first().finishAt)
        assertEquals(at(7, 0, 15), plan.wakeAt)
    }

    @Test fun dropsUpgradesThatWouldFinishWhileAsleep() {
        // Level 3 -> 4 takes 100 h from 7:44 pm: ends 11:44 pm four days on, asleep. Level 2 -> 3 (14 h) ends 9:44 am.
        val plan = Bedtime.plan(data, export(mapOf(1 to listOf(2))), PlanSlot.BUILDER, at(19, 44), sleep, utc)!!
        // (The hero and the lab item are not owned, so they show up as things to build or unlock: look at item 1 only.)
        assertEquals(listOf(3), plan.items.filter { it.id == 1 }.map { it.level })
        val long = Bedtime.plan(data, export(mapOf(1 to listOf(3))), PlanSlot.BUILDER, at(19, 44), sleep, utc)!!
        assertTrue(long.items.none { it.id == 1 })
    }

    @Test fun anUpgradeAlreadyRunningIsNotOffered() {
        // The export lists the building at level 2 because it is being upgraded to 2 (job target level 2).
        val job = Job(JobCategory.BUILDER, JobSource.BUILDING, 1, 1, 100, false)
        val plan = Bedtime.plan(data, export(mapOf(1 to listOf(2)), listOf(job)), PlanSlot.BUILDER, at(19, 44), sleep, utc)!!
        assertTrue(plan.items.none { it.id == 1 })
    }

    @Test fun slotsOnlyListTheirOwnKind() {
        val e = export(mapOf(1 to listOf(1), 3 to listOf(1)))
        assertTrue(Bedtime.plan(data, e, PlanSlot.LAB, at(19, 44), sleep, utc)!!.items.all { it.id == 3 })
        assertTrue(Bedtime.plan(data, e, PlanSlot.PET, at(19, 44), sleep, utc)!!.items.isEmpty())
    }

    @Test fun aSlotThatFreesWhileYouSleepStartsInTheMorning() {
        // Free at 2 am: starts 7 am, so 12 h is done 7 pm (awake) but the next sleep starts at 11 pm and the wake is next morning: not enough.
        val plan = Bedtime.plan(data, export(mapOf(1 to listOf(1))), PlanSlot.BUILDER, at(2, 0), sleep, utc)!!
        assertEquals(at(7, 0), plan.startAt)
        assertTrue(plan.items.isEmpty())
    }

    @Test fun durationLabelIsShort() {
        assertEquals("12h", Bedtime.durationLabel(12 * hour))
        assertEquals("14h 30m", Bedtime.durationLabel(14 * hour + 1800))
        assertEquals("2d 4h", Bedtime.durationLabel(52 * hour))
        assertEquals("2d", Bedtime.durationLabel(48 * hour))
    }

    // Two defenses (level 2 steps take 12 h) and an army building, paid in Gold, Elixir and Dark Elixir.
    private val mixed = MaxData.fromJson(
        """{"maxTh":2,"items":{
          "10":{"k":"b","c":"d","n":null,"l":[[43200,100,0,1],[43200,900,0,1]]},
          "11":{"k":"b","c":"a","n":null,"l":[[43200,500,1,1],[43200,300,1,1]]},
          "12":{"k":"b","c":"r","n":null,"l":[[43200,50,2,1],[43200,70,2,1]]},
          "13":{"k":"b","c":"p","n":null,"l":[[43200,40,3,1],[43200,60,3,1]]}
        }}""",
    )

    private fun ids(filter: PlanFilter) =
        Bedtime.plan(mixed, export(mapOf(10 to listOf(1), 11 to listOf(1), 12 to listOf(1))), PlanSlot.BUILDER, at(22), sleep, utc, filter = filter)!!.items.map { it.id }

    @Test fun filtersByGroupResourceAndNew() {
        assertEquals(setOf(10, 11, 12, 13), ids(PlanFilter()).toSet())
        assertEquals(listOf(10), ids(PlanFilter(categories = setOf('d'))))
        assertEquals(setOf(10, 13), ids(PlanFilter(categories = setOf('d', 'p'))).toSet())
        assertEquals(setOf(12), ids(PlanFilter(resources = setOf(2))).toSet())
        // Gold or Elixir (resource 3) matches both Gold and Elixir
        assertEquals(setOf(10, 13), ids(PlanFilter(resources = setOf(0))).toSet())
        assertEquals(listOf(13), ids(PlanFilter(onlyNew = true)))
    }

    @Test fun sortsByCost() {
        assertEquals(listOf(10, 11, 12, 13), ids(PlanFilter(sort = PlanSort.COST_HIGH)))
        assertEquals(listOf(13, 12, 11, 10), ids(PlanFilter(sort = PlanSort.COST_LOW)))
    }

    // Builder Base: kinds B (buildings), M (Battle Machine) and S (Star Lab troops); a step's "Town Hall" is the Builder Hall level.
    private val bbData = MaxData.fromJson(
        """{"maxTh":2,"items":{
          "1":{"k":"b","n":null,"l":[[21600,10,0,1]]},
          "20":{"k":"B","n":[0,1,1,1,1,1],"l":[[21600,1,4,1],[43200,1,4,2],[50400,1,4,3],[360000,1,4,5]]},
          "21":{"k":"S","n":null,"l":[[0,0,5,1],[41400,7,5,1]]},
          "22":{"k":"S","n":null,"l":[[0,0,5,1],[41400,7,5,1]]}
        }}""",
    )
    private val bbOwned = mapOf(1000034 to listOf(3), 20 to listOf(2), 21 to listOf(1))

    @Test fun builderBaseUsesTheBuilderHallLevelAndOnlyOwnedTroops() {
        val builders = Bedtime.plan(bbData, export(bbOwned), PlanSlot.BB_BUILDER, at(19, 44), sleep, utc)!!
        // Item 20 is at level 2; level 3 (14 h) is allowed at Builder Hall 3, level 4 is not.
        assertEquals(listOf(20 to 3), builders.items.map { it.id to it.level })
        assertEquals(4, builders.items.single().resource)
        // Troop 21 is owned (11.5 h, ends 7:14 am, awake); troop 22 is not owned, so it is not suggested.
        val lab = Bedtime.plan(bbData, export(bbOwned), PlanSlot.STAR_LAB, at(19, 44), sleep, utc)!!
        assertEquals(listOf(21 to 2), lab.items.map { it.id to it.level })
    }

    @Test fun homeSlotsIgnoreBuilderBaseItemsAndTheOtherWayAround() {
        val home = Bedtime.plan(bbData, export(bbOwned + (1 to listOf(0))), PlanSlot.BUILDER, at(19, 44), sleep, utc)!!
        assertTrue(home.items.none { it.id in setOf(20, 21, 22) })
        assertEquals(null, Bedtime.plan(bbData, export(mapOf(1 to listOf(0))), PlanSlot.BB_BUILDER, at(19, 44), sleep, utc))
    }

    @Test fun aBuilderHallBeingUpgradedCountsAtItsCurrentLevel() {
        val job = Job(category = JobCategory.BB_BUILDER, source = JobSource.BB_BUILDING, dataId = 1000034, currentLevel = 3, remainingAtT0 = 3600, helperLinked = false)
        // The export lists a Builder Hall that is being upgraded at its next level (4).
        assertEquals(3, Bedtime.builderHall(export(mapOf(1000034 to listOf(4)), listOf(job))))
        assertEquals(4, Bedtime.builderHall(export(mapOf(1000034 to listOf(4)))))
        assertEquals(null, Bedtime.builderHall(export(mapOf(1 to listOf(1)))))
    }

    @Test fun builderGoldAndElixirMatchTheGoldAndElixirFilters() {
        val gold = PlanCandidate(1, 2, 1, 100, 5, 4, 0)
        val elixir = PlanCandidate(2, 2, 1, 100, 5, 5, 0)
        assertTrue(PlanFilter(resources = setOf(0)).accepts(gold))
        assertFalse(PlanFilter(resources = setOf(0)).accepts(elixir))
        assertTrue(PlanFilter(resources = setOf(1)).accepts(elixir))
    }

    @Test fun suggestsTheLongestUpgradeThatEndsBeforeBedtimeDuringTheDay() {
        // 8 am: bedtime is 15 h away. Building 1 -> 2 (12 h) ends 8 pm; 2 -> 3 would be 14 h (ends 10 pm, also before 11 pm).
        val s = UpgradeSuggester.suggest(data, export(mapOf(1 to listOf(1))), PlanSlot.BUILDER, at(8), sleep, utc)!!
        assertEquals(1, s.id)
        assertEquals(2, s.level)
        assertFalse(s.overnight)
        assertEquals(at(20), s.finishAt)
    }

    @Test fun suggestsTheShortestOvernightUpgradeNearBedtime() {
        // 9 pm: two hours to bed, so pick something that runs through the night: 12 h building ends 9 am, 16 h hero ends 1 pm.
        val s = UpgradeSuggester.suggest(data, export(mapOf(1 to listOf(1), 2 to listOf(1))), PlanSlot.BUILDER, at(21), sleep, utc)!!
        assertTrue(s.overnight)
        assertEquals(12 * hour, s.seconds)
    }
}
