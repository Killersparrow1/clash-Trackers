package com.killersparrow1.clashtrackers.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuggestUpgradesTest {
    @Test fun slotsFollowTheGroup() {
        assertEquals(0, slotOf('b'))
        assertEquals(0, slotOf('h'))
        assertEquals(1, slotOf('l'))
        assertEquals(1, slotOf('x'))
        assertEquals(1, slotOf('m'))
        assertEquals(2, slotOf('p'))
        assertNull(slotOf('w'))
        assertNull(slotOf('e'))
    }
}
