package com.killersparrow1.clashtrackers.core.festival

import com.ibm.icu.util.ChineseCalendar
import com.ibm.icu.util.TimeZone
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The same ICU rule the app uses on the phone (android.icu), through ICU4J so it runs in unit tests. */
object IcuLunar {
    fun newYear(year: Int): LocalDate? {
        val cal = ChineseCalendar(TimeZone.getTimeZone("Asia/Shanghai"))
        cal.clear()
        cal.set(ChineseCalendar.EXTENDED_YEAR, year + 2637)
        cal.set(ChineseCalendar.MONTH, 0)
        cal.set(ChineseCalendar.IS_LEAP_MONTH, 0)
        cal.set(ChineseCalendar.DAY_OF_MONTH, 1)
        return Instant.ofEpochMilli(cal.timeInMillis).atZone(ZoneId.of("Asia/Shanghai")).toLocalDate()
    }
}
