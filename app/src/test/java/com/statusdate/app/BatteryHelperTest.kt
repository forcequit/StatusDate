package com.statusdate.app

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryHelperTest {

    @Test
    fun percentMathFromLevelAndScale() {
        val level = 84
        val scale = 100
        val percent = ((level * 100f) / scale).toInt().coerceIn(0, 100)
        assertEquals(84, percent)
    }

    @Test
    fun formatMatchesFormatter() {
        assertEquals("84%", DateFormatter.formatBattery(84, false))
        assertEquals("⚡100%", DateFormatter.formatBattery(100, true))
        assertEquals("0%", DateFormatter.formatBattery(-5, false))
    }
}
