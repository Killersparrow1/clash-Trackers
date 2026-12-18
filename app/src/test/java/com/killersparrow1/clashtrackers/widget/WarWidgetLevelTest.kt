package com.killersparrow1.clashtrackers.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WarWidgetLevelTest {
    @Test fun heightDecidesHowMuchIsShown() {
        assertEquals(1, WarWidgetUpdater.level(0))
        assertEquals(0, WarWidgetUpdater.level(80))
        assertEquals(1, WarWidgetUpdater.level(150))
        assertEquals(2, WarWidgetUpdater.level(260))
    }
}
