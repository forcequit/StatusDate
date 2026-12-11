package com.statusdate.app

import org.junit.Assert.assertEquals
import org.junit.Test

class WindFormatterTest {

    @Test
    fun beaufortBoundaryValues() {
        assertEquals(0, WindFormatter.beaufortForce(0f))
        assertEquals(0, WindFormatter.beaufortForce(0.9f))
        assertEquals(1, WindFormatter.beaufortForce(1f))
        assertEquals(1, WindFormatter.beaufortForce(5.9f))
        assertEquals(2, WindFormatter.beaufortForce(6f))
        assertEquals(2, WindFormatter.beaufortForce(11.9f))
        assertEquals(3, WindFormatter.beaufortForce(12f))
        assertEquals(3, WindFormatter.beaufortForce(19.9f))
        assertEquals(4, WindFormatter.beaufortForce(20f))
        assertEquals(4, WindFormatter.beaufortForce(28.9f))
        assertEquals(5, WindFormatter.beaufortForce(29f))
        assertEquals(5, WindFormatter.beaufortForce(38.9f))
        assertEquals(6, WindFormatter.beaufortForce(39f))
        assertEquals(6, WindFormatter.beaufortForce(49.9f))
        assertEquals(7, WindFormatter.beaufortForce(50f))
        assertEquals(7, WindFormatter.beaufortForce(61.9f))
        assertEquals(8, WindFormatter.beaufortForce(62f))
        assertEquals(8, WindFormatter.beaufortForce(74.9f))
        assertEquals(9, WindFormatter.beaufortForce(75f))
        assertEquals(9, WindFormatter.beaufortForce(88.9f))
        assertEquals(10, WindFormatter.beaufortForce(89f))
        assertEquals(10, WindFormatter.beaufortForce(102.9f))
        assertEquals(11, WindFormatter.beaufortForce(103f))
        assertEquals(11, WindFormatter.beaufortForce(117.9f))
        assertEquals(12, WindFormatter.beaufortForce(118f))
        assertEquals(12, WindFormatter.beaufortForce(200f))
    }

    @Test
    fun beaufortNegativeTreatedAsCalm() {
        assertEquals(0, WindFormatter.beaufortForce(-3f))
    }

    @Test
    fun compassEightPointSectors() {
        assertEquals("N", WindFormatter.compass8(0f))
        assertEquals("N", WindFormatter.compass8(22.4f))
        assertEquals("NE", WindFormatter.compass8(22.5f))
        assertEquals("NE", WindFormatter.compass8(45f))
        assertEquals("E", WindFormatter.compass8(90f))
        assertEquals("SE", WindFormatter.compass8(135f))
        assertEquals("S", WindFormatter.compass8(180f))
        assertEquals("SW", WindFormatter.compass8(225f))
        assertEquals("W", WindFormatter.compass8(270f))
        assertEquals("NW", WindFormatter.compass8(315f))
        assertEquals("N", WindFormatter.compass8(337.5f))
        assertEquals("N", WindFormatter.compass8(359f))
        assertEquals("N", WindFormatter.compass8(360f))
    }

    @Test
    fun compassWrapsNegativeAndOver360() {
        assertEquals("N", WindFormatter.compass8(-10f))
        assertEquals("E", WindFormatter.compass8(450f))
    }

    @Test
    fun formatExamples() {
        assertEquals("F7 W", WindFormatter.format(55f, 270f))
        assertEquals("F3 SW", WindFormatter.format(15f, 225f))
        assertEquals("F0 N", WindFormatter.format(0.5f, 0f))
    }
}
