package com.killersparrow1.clashtrackers.core

import java.time.ZoneId

/** One upgrade to offer in a "free" alert. */
data class UpgradeSuggestion(val id: Int, val level: Int, val seconds: Long, val finishAt: Long, val overnight: Boolean)

/**
 * Picks an upgrade for a slot that has just become free. Close to bedtime the pick is the
 * shortest upgrade that runs through the night and ends after waking; earlier in the day it is the longest upgrade that still
 * ends before bedtime, so the slot is not left idle. If nothing fits before bedtime it falls back to the overnight pick.
 * Resources are not checked and potions, helpers and the Gold Pass are not counted, so it is an estimate.
 */
object UpgradeSuggester {
    /** Within this long of bedtime the overnight pick is used. */
    const val NEAR_BEDTIME_SEC = 3 * 3600L

    fun slotFor(category: JobCategory): PlanSlot? = when (category) {
        JobCategory.BUILDER -> PlanSlot.BUILDER
        JobCategory.LAB -> PlanSlot.LAB
        JobCategory.PET -> PlanSlot.PET
        JobCategory.BB_BUILDER -> PlanSlot.BB_BUILDER
        JobCategory.STAR_LAB -> PlanSlot.STAR_LAB
        else -> null
    }

    fun suggest(
        data: MaxData, export: VillageExport, slot: PlanSlot, now: Long, window: SleepWindow, zone: ZoneId,
    ): UpgradeSuggestion? {
        fun overnight(): UpgradeSuggestion? = Bedtime.plan(data, export, slot, now, window, zone, limit = Int.MAX_VALUE)
            ?.items?.minByOrNull { it.seconds }
            ?.let { UpgradeSuggestion(it.id, it.level, it.seconds, it.finishAt, true) }
        val untilSleep = window.nextSleepStart(now, zone) - now
        val awake = !window.asleep(now, zone)
        if (window.startMin == window.endMin || (awake && untilSleep <= NEAR_BEDTIME_SEC)) return overnight()
        val day = Bedtime.plan(data, export, slot, now, window, zone, limit = Int.MAX_VALUE, daytime = true)
            ?.items?.maxByOrNull { it.seconds }
        return day?.let { UpgradeSuggestion(it.id, it.level, it.seconds, it.finishAt, false) } ?: overnight()
    }
}
