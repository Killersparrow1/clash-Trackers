package com.killersparrow1.clashtrackers.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarWidgetLevelTest {
    @Test fun heightDecidesHowMuchIsShown() {
        val short = WarWidgetUpdater.layoutFor(100)
        assertFalse(short.detail); assertEquals(0, short.historyRows); assertTrue(short.footer)
        val mid = WarWidgetUpdater.layoutFor(150)
        assertTrue(mid.detail); assertFalse(mid.attackBars); assertEquals(0, mid.historyRows)
        val tall = WarWidgetUpdater.layoutFor(300)
        assertTrue(tall.attackBars); assertTrue(tall.unused); assertEquals(3, tall.historyRows)
        val small = WarWidgetUpdater.layoutFor(200)
        assertTrue(small.attackBars); assertEquals(0, small.historyRows)
        assertEquals(6, WarWidgetUpdater.layoutFor(600).historyRows)
        assertEquals(2, WarWidgetUpdater.layoutFor(0).historyRows) // size unknown: assume a tall widget
    }
}
