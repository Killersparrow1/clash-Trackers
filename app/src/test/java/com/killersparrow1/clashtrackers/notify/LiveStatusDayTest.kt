package com.killersparrow1.clashtrackers.notify

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveStatusDayTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun ms(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 11, d, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun laterTodayIsToday() = assertEquals(0, LiveStatus.daysAhead(ms(20, 17, 36), ms(20, 23, 50), zone))

    @Test fun nextCalendarDayIsTomorrowEvenUnderTwentyFourHours() =
        assertEquals(1, LiveStatus.daysAhead(ms(20, 17, 36), ms(21, 6, 0), zone))

    @Test fun twentyFiveHoursAheadIsTomorrow() = assertEquals(1, LiveStatus.daysAhead(ms(20, 17, 36), ms(21, 18, 47), zone))

    @Test fun twoDaysAhead() = assertEquals(2, LiveStatus.daysAhead(ms(20, 17, 36), ms(22, 9, 0), zone))

    @Test fun pastNeverBelowZero() = assertEquals(0, LiveStatus.daysAhead(ms(20, 17, 36), ms(19, 9, 0), zone))
}
