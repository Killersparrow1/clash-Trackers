package com.killersparrow1.clashtrackers.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClockStepsTest {
    @Test fun stepsFollowTheProgress() {
        assertEquals(1, ClockSteps.step(0f))
        assertEquals(1, ClockSteps.step(0.08f))
        assertEquals(2, ClockSteps.step(0.09f))
        assertEquals(7, ClockSteps.step(0.5f)) // exactly half way is the start of the seventh twelfth
        assertEquals(12, ClockSteps.step(0.95f))
        assertEquals(12, ClockSteps.step(1f))
        assertEquals(1, ClockSteps.step(-1f))
    }

    @Test fun namesHaveTwoDigits() {
        assertEquals("clock_step_01", ClockSteps.assetName(0f))
        assertEquals("clock_step_12", ClockSteps.assetName(0.99f))
    }

    @Test fun nextChange() {
        // Half way with 1000 s left: the whole upgrade is 2000 s, the next twelfth starts at 7/12, 166.7 s away (+1).
        assertEquals(168L, ClockSteps.secondsToNext(0.5f, 1000))
        assertNull(ClockSteps.secondsToNext(0.95f, 100)) // last twelfth: nothing changes before the finish
        assertNull(ClockSteps.secondsToNext(0.5f, 0))
        assertNull(ClockSteps.secondsToNext(1f, 10))
    }
}
