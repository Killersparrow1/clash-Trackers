package com.killersparrow1.clashtrackers.core

import com.killersparrow1.clashtrackers.core.festival.MoonCalendar
import java.time.LocalDate

/** Small header decorations, each with its own date window (device-local). Earlier entries win when windows overlap. */
enum class Decor { DIYA, LANTERN, PARTY_HAT, WITCH_HAT;

    val label: String get() = when (this) {
        DIYA -> "Lamp"
        LANTERN -> "Lantern"
        PARTY_HAT -> "Party cap"
        WITCH_HAT -> "Autumn hat"
    }
}

object SeasonDecor {
    /** The decoration for [date], or null. Moon-calendar windows are worked out on the phone for any year. */
    fun forDate(date: LocalDate): Decor? = when {
        near(MoonCalendar.diwali(date.year), date, before = 1, after = 2) -> Decor.DIYA
        near(MoonCalendar.lunarNewYear(date.year), date, before = 1, after = 4) -> Decor.LANTERN
        (date.monthValue == 12 && date.dayOfMonth == 31) || (date.monthValue == 1 && date.dayOfMonth <= 2) -> Decor.PARTY_HAT
        HalloweenSeason.inWindow(date.atStartOfDay()) -> Decor.WITCH_HAT
        else -> null
    }

    private fun near(day: LocalDate?, date: LocalDate, before: Long, after: Long): Boolean =
        day != null && !date.isBefore(day.minusDays(before)) && !date.isAfter(day.plusDays(after))
}
