package com.killersparrow1.clashtrackers.notify.festival

import android.icu.util.ChineseCalendar
import android.icu.util.TimeZone
import com.killersparrow1.clashtrackers.core.festival.CalendarRules
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The calendar rules with Lunar New Year taken from Android's built-in ICU Chinese calendar (any year, offline). */
object AndroidCalendarRules {
    private const val ZONE = "Asia/Shanghai"

    /** First day of the first lunar month of the Chinese year that starts in Gregorian [year]. */
    private fun lunarNewYear(year: Int): LocalDate? = runCatching {
        val cal = ChineseCalendar(TimeZone.getTimeZone(ZONE))
        cal.clear()
        cal.set(ChineseCalendar.EXTENDED_YEAR, year + 2637) // ICU counts Chinese years from 2637 BCE
        cal.set(ChineseCalendar.MONTH, 0)
        cal.set(ChineseCalendar.IS_LEAP_MONTH, 0)
        cal.set(ChineseCalendar.DAY_OF_MONTH, 1)
        Instant.ofEpochMilli(cal.timeInMillis).atZone(ZoneId.of(ZONE)).toLocalDate()
    }.getOrNull()

    val rules: CalendarRules = CalendarRules(::lunarNewYear)
}
