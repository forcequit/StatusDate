package com.statusdate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WifiSsidMonitorTest {

    @Test
    fun stripsSurroundingQuotes() {
        assertEquals("MyWifi", WifiSsidMonitor.cleanSsid("\"MyWifi\""))
        assertEquals("MyWifi", WifiSsidMonitor.cleanSsid("MyWifi"))
    }

    @Test
    fun hiddenOrEmptyBecomesNull() {
        assertNull(WifiSsidMonitor.cleanSsid(null))
        assertNull(WifiSsidMonitor.cleanSsid("<unknown ssid>"))
        assertNull(WifiSsidMonitor.cleanSsid("\"<unknown ssid>\""))
        assertNull(WifiSsidMonitor.cleanSsid(""))
        assertNull(WifiSsidMonitor.cleanSsid("   "))
        assertNull(WifiSsidMonitor.cleanSsid("0x"))
    }

    @Test
    fun keepsInnerQuotesAndSpaces() {
        assertEquals("Chris \"Home\" 5G", WifiSsidMonitor.cleanSsid("\"Chris \"Home\" 5G\""))
    }

    @Test
    fun longSsidsAreShortened() {
        assertEquals("Short", WifiSsidMonitor.forDisplay("Short"))
        assertEquals("ExactlySixteenCh", WifiSsidMonitor.forDisplay("ExactlySixteenCh"))
        assertEquals("VeryLongNetwork…", WifiSsidMonitor.forDisplay("VeryLongNetworkNameHere"))
        assertNull(WifiSsidMonitor.forDisplay(null))
    }
}
