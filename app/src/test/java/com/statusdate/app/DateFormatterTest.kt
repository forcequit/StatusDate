package com.statusdate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class DateFormatterTest {

    private val fixedDate: Date = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.UK).apply {
        set(2025, Calendar.DECEMBER, 11, 15, 30, 0)
        set(Calendar.MILLISECOND, 0)
    }.time

    @Test
    fun formatsDayMonthPreset() {
        val result = DateFormatter.formatDate("d MMM", fixedDate, Locale.UK)
        assertEquals("11 Dec", result)
    }

    @Test
    fun formatsWeekdayDayPreset() {
        val result = DateFormatter.formatDate("EEE d", fixedDate, Locale.UK)
        assertEquals("Thu 11", result)
    }

    @Test
    fun formatsWeekdayDayMonthPreset() {
        val result = DateFormatter.formatDate("EEE d MMM", fixedDate, Locale.UK)
        assertEquals("Thu 11 Dec", result)
    }

    @Test
    fun formatsNumericPreset() {
        val result = DateFormatter.formatDate("d/M", fixedDate, Locale.UK)
        assertEquals("11/12", result)
    }

    @Test
    fun invalidPatternFallsBack() {
        val result = DateFormatter.formatDate("d MMM'", fixedDate, Locale.UK)
        assertEquals("Thu 11 Dec", result)
    }

    @Test
    fun formats24HourTime() {
        assertEquals("15:30", DateFormatter.formatTime(fixedDate, use24Hour = true, Locale.UK))
    }

    @Test
    fun formats12HourTime() {
        assertEquals("3:30", DateFormatter.formatTime(fixedDate, use24Hour = false, Locale.UK))
    }

    @Test
    fun celsiusToFahrenheit() {
        assertEquals(32f, DateFormatter.celsiusToFahrenheit(0f), 0.01f)
        assertEquals(50f, DateFormatter.celsiusToFahrenheit(10f), 0.01f)
        assertEquals(98.6f, DateFormatter.celsiusToFahrenheit(37f), 0.01f)
    }

    @Test
    fun formatTemperatureRounds() {
        assertEquals("9°", DateFormatter.formatTemperature(9.4f, useFahrenheit = false))
        assertEquals("49°", DateFormatter.formatTemperature(9.4f, useFahrenheit = true))
    }

    @Test
    fun formatBatteryChargingIndicator() {
        assertEquals("84%", DateFormatter.formatBattery(84, charging = false))
        assertEquals("⚡84%", DateFormatter.formatBattery(84, charging = true))
    }

    @Test
    fun formatLeftTimeAndDate() {
        val text = DateFormatter.formatLeft(
            showTime = true,
            showDate = true,
            use24Hour = true,
            datePattern = "EEE d MMM",
            date = fixedDate,
            locale = Locale.UK
        )
        assertEquals("15:30  Thu 11 Dec", text)
    }

    @Test
    fun formatLeftDateOnly() {
        val text = DateFormatter.formatLeft(
            showTime = false,
            showDate = true,
            use24Hour = true,
            datePattern = "d MMM",
            date = fixedDate,
            locale = Locale.UK
        )
        assertEquals("11 Dec", text)
    }

    @Test
    fun formatRightTempWindAndBattery() {
        val text = DateFormatter.formatRight(
            showTemperature = true,
            cachedTempC = 9.2f,
            useFahrenheit = false,
            showWind = true,
            cachedWindSpeedKmh = 55f,
            cachedWindDirectionDeg = 270f,
            showBattery = true,
            batteryPercent = 84,
            batteryCharging = false
        )
        assertEquals("9°  F7 W  84%", text)
    }

    @Test
    fun formatRightOmitsMissingTemp() {
        val text = DateFormatter.formatRight(
            showTemperature = true,
            cachedTempC = null,
            useFahrenheit = false,
            showWind = false,
            cachedWindSpeedKmh = null,
            cachedWindDirectionDeg = null,
            showBattery = true,
            batteryPercent = 50,
            batteryCharging = true
        )
        assertEquals("⚡50%", text)
        assertFalse(text.contains("°"))
    }

    @Test
    fun formatRightOmitsWindWhenIncomplete() {
        val text = DateFormatter.formatRight(
            showTemperature = true,
            cachedTempC = 9f,
            useFahrenheit = false,
            showWind = true,
            cachedWindSpeedKmh = 20f,
            cachedWindDirectionDeg = null,
            showBattery = false,
            batteryPercent = null,
            batteryCharging = false
        )
        assertEquals("9°", text)
    }

    @Test
    fun formatPreviewJoinsSides() {
        val text = DateFormatter.formatPreview(
            showTime = true,
            showDate = true,
            use24Hour = true,
            datePattern = "EEE d MMM",
            showTemperature = true,
            cachedTempC = 9f,
            useFahrenheit = false,
            showWind = true,
            cachedWindSpeedKmh = 55f,
            cachedWindDirectionDeg = 270f,
            showBattery = true,
            batteryPercent = 84,
            batteryCharging = false,
            date = fixedDate,
            locale = Locale.UK
        )
        assertEquals("15:30  Thu 11 Dec   |   9°  F7 W  84%", text)
    }

    @Test
    fun millisUntilNextMidnightIsPositiveAndUnderADay() {
        val ms = DateFormatter.millisUntilNextMidnight()
        assertTrue(ms in 1_000L..(24 * 60 * 60 * 1000L + 10_000L))
    }
}
