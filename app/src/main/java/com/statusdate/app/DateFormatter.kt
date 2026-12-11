package com.statusdate.app

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object DateFormatter {

    fun formatDate(pattern: String, date: Date = Date(), locale: Locale = Locale.getDefault()): String {
        val safePattern = pattern.ifBlank { "EEE d MMM" }
        return try {
            SimpleDateFormat(safePattern, locale).format(date)
        } catch (_: IllegalArgumentException) {
            SimpleDateFormat("EEE d MMM", locale).format(date)
        }
    }

    fun formatTime(date: Date = Date(), use24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        val pattern = if (use24Hour) "HH:mm" else "h:mm"
        return SimpleDateFormat(pattern, locale).format(date)
    }

    fun formatTemperature(tempC: Float, useFahrenheit: Boolean): String {
        val value = if (useFahrenheit) celsiusToFahrenheit(tempC) else tempC
        return "${value.roundToInt()}°"
    }

    fun formatBattery(percent: Int, charging: Boolean): String {
        val pct = percent.coerceIn(0, 100)
        return if (charging) "⚡$pct%" else "$pct%"
    }

    fun celsiusToFahrenheit(celsius: Float): Float = celsius * 9f / 5f + 32f

    /** Left of the centre cutout: time + date, e.g. `09:06  Fri 11 Dec`. */
    fun formatLeft(
        showTime: Boolean,
        showDate: Boolean,
        use24Hour: Boolean,
        datePattern: String,
        date: Date = Date(),
        locale: Locale = Locale.getDefault()
    ): String {
        val parts = mutableListOf<String>()
        if (showTime) parts += formatTime(date, use24Hour, locale)
        if (showDate) parts += formatDate(datePattern, date, locale)
        return parts.joinToString("  ")
    }

    /** Right of the centre cutout: temp + wind + battery, e.g. `9°  F7 W  84%`. */
    fun formatRight(
        showTemperature: Boolean,
        cachedTempC: Float?,
        useFahrenheit: Boolean,
        showWind: Boolean,
        cachedWindSpeedKmh: Float?,
        cachedWindDirectionDeg: Float?,
        showBattery: Boolean,
        batteryPercent: Int?,
        batteryCharging: Boolean
    ): String {
        val parts = mutableListOf<String>()
        if (showTemperature && cachedTempC != null) {
            parts += formatTemperature(cachedTempC, useFahrenheit)
        }
        if (showWind && cachedWindSpeedKmh != null && cachedWindDirectionDeg != null) {
            parts += WindFormatter.format(cachedWindSpeedKmh, cachedWindDirectionDeg)
        }
        if (showBattery && batteryPercent != null) {
            parts += formatBattery(batteryPercent, batteryCharging)
        }
        return parts.joinToString("  ")
    }

    /** Combined preview string for Settings. */
    fun formatPreview(
        showTime: Boolean,
        showDate: Boolean,
        use24Hour: Boolean,
        datePattern: String,
        showTemperature: Boolean,
        cachedTempC: Float?,
        useFahrenheit: Boolean,
        showWind: Boolean,
        cachedWindSpeedKmh: Float?,
        cachedWindDirectionDeg: Float?,
        showBattery: Boolean,
        batteryPercent: Int?,
        batteryCharging: Boolean,
        date: Date = Date(),
        locale: Locale = Locale.getDefault()
    ): String {
        val left = formatLeft(showTime, showDate, use24Hour, datePattern, date, locale)
        val right = formatRight(
            showTemperature, cachedTempC, useFahrenheit,
            showWind, cachedWindSpeedKmh, cachedWindDirectionDeg,
            showBattery, batteryPercent, batteryCharging
        )
        return when {
            left.isEmpty() -> right
            right.isEmpty() -> left
            else -> "$left   |   $right"
        }
    }

    /** Milliseconds until the next local midnight, used for lightweight scheduling. */
    fun millisUntilNextMidnight(now: Calendar = Calendar.getInstance()): Long {
        val next = now.clone() as Calendar
        next.add(Calendar.DAY_OF_YEAR, 1)
        next.set(Calendar.HOUR_OF_DAY, 0)
        next.set(Calendar.MINUTE, 0)
        next.set(Calendar.SECOND, 5)
        next.set(Calendar.MILLISECOND, 0)
        return (next.timeInMillis - now.timeInMillis).coerceAtLeast(1000L)
    }
}
