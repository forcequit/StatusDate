package com.statusdate.app

import android.content.Context
import android.content.SharedPreferences

class Prefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    enum class DatePreset(val label: String, val pattern: String) {
        WEEKDAY_DAY_MONTH("Fri 11 Dec", "EEE d MMM"),
        DAY_MONTH("11 Dec", "d MMM"),
        WEEKDAY_DAY("Fri 11", "EEE d"),
        NUMERIC("11/12", "d/M"),
        CUSTOM("Custom", "")
    }

    enum class LocationMode(val label: String) {
        DEVICE("Device location"),
        MANUAL("Manual city / coordinates")
    }

    enum class FontWeight(val label: String) {
        NORMAL("Normal"),
        MEDIUM("Medium"),
        BOLD("Bold")
    }

    enum class TextColorMode(val label: String) {
        WHITE("White"),
        BLACK("Black"),
        AUTO("Auto"),
        CUSTOM("Custom hex")
    }

    var showTime: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TIME, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_TIME, value).apply()

    var showDate: Boolean
        get() = prefs.getBoolean(KEY_SHOW_DATE, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_DATE, value).apply()

    var showTemperature: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TEMP, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_TEMP, value).apply()

    var showWind: Boolean
        get() = prefs.getBoolean(KEY_SHOW_WIND, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_WIND, value).apply()

    /** Show the connected Wi-Fi network name (SSID) after the date. Default ON. */
    var showWifi: Boolean
        get() = prefs.getBoolean(KEY_SHOW_WIFI, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_WIFI, value).apply()

    var showBattery: Boolean
        get() = prefs.getBoolean(KEY_SHOW_BATTERY, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_BATTERY, value).apply()

    /** null = follow system 24h setting */
    var use24Hour: Boolean?
        get() = if (prefs.contains(KEY_USE_24H)) prefs.getBoolean(KEY_USE_24H, true) else null
        set(value) {
            if (value == null) {
                prefs.edit().remove(KEY_USE_24H).apply()
            } else {
                prefs.edit().putBoolean(KEY_USE_24H, value).apply()
            }
        }

    var datePreset: DatePreset
        get() = DatePreset.entries.getOrElse(prefs.getInt(KEY_DATE_PRESET, 0)) { DatePreset.WEEKDAY_DAY_MONTH }
        set(value) = prefs.edit().putInt(KEY_DATE_PRESET, value.ordinal).apply()

    var customPattern: String
        get() = prefs.getString(KEY_CUSTOM_PATTERN, "EEE d MMM") ?: "EEE d MMM"
        set(value) = prefs.edit().putString(KEY_CUSTOM_PATTERN, value).apply()

    var useFahrenheit: Boolean
        get() = prefs.getBoolean(KEY_USE_FAHRENHEIT, false)
        set(value) = prefs.edit().putBoolean(KEY_USE_FAHRENHEIT, value).apply()

    var locationMode: LocationMode
        get() = LocationMode.entries.getOrElse(prefs.getInt(KEY_LOCATION_MODE, 1)) { LocationMode.MANUAL }
        set(value) = prefs.edit().putInt(KEY_LOCATION_MODE, value.ordinal).apply()

    var latitude: Double
        get() = java.lang.Double.longBitsToDouble(
            prefs.getLong(KEY_LAT, java.lang.Double.doubleToRawLongBits(DEFAULT_LAT))
        )
        set(value) = prefs.edit().putLong(KEY_LAT, java.lang.Double.doubleToRawLongBits(value)).apply()

    var longitude: Double
        get() = java.lang.Double.longBitsToDouble(
            prefs.getLong(KEY_LON, java.lang.Double.doubleToRawLongBits(DEFAULT_LON))
        )
        set(value) = prefs.edit().putLong(KEY_LON, java.lang.Double.doubleToRawLongBits(value)).apply()

    var locationLabel: String
        get() = prefs.getString(KEY_LOCATION_LABEL, DEFAULT_LOCATION_LABEL) ?: DEFAULT_LOCATION_LABEL
        set(value) = prefs.edit().putString(KEY_LOCATION_LABEL, value).apply()

    var cachedTempC: Float?
        get() = if (prefs.contains(KEY_CACHED_TEMP_C)) prefs.getFloat(KEY_CACHED_TEMP_C, 0f) else null
        set(value) {
            if (value == null) {
                prefs.edit().remove(KEY_CACHED_TEMP_C).apply()
            } else {
                prefs.edit().putFloat(KEY_CACHED_TEMP_C, value).apply()
            }
        }

    /** Cached 10 m wind speed in km/h from Open-Meteo. */
    var cachedWindSpeedKmh: Float?
        get() = if (prefs.contains(KEY_CACHED_WIND_SPEED)) prefs.getFloat(KEY_CACHED_WIND_SPEED, 0f) else null
        set(value) {
            if (value == null) {
                prefs.edit().remove(KEY_CACHED_WIND_SPEED).apply()
            } else {
                prefs.edit().putFloat(KEY_CACHED_WIND_SPEED, value).apply()
            }
        }

    /** Cached 10 m wind direction in degrees (meteorological "from"). */
    var cachedWindDirectionDeg: Float?
        get() = if (prefs.contains(KEY_CACHED_WIND_DIR)) prefs.getFloat(KEY_CACHED_WIND_DIR, 0f) else null
        set(value) {
            if (value == null) {
                prefs.edit().remove(KEY_CACHED_WIND_DIR).apply()
            } else {
                prefs.edit().putFloat(KEY_CACHED_WIND_DIR, value).apply()
            }
        }

    var lastTempFetchMs: Long
        get() = prefs.getLong(KEY_LAST_TEMP_FETCH, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_TEMP_FETCH, value).apply()

    /** Extra height in dp added to the system status-bar height (−8…+24). */
    var barHeightAdjustDp: Int
        get() = prefs.getInt(KEY_BAR_HEIGHT_ADJUST, 0)
        set(value) = prefs.edit().putInt(KEY_BAR_HEIGHT_ADJUST, value).apply()

    /** Horizontal padding inside the bar (dp). */
    var horizontalPaddingDp: Int
        get() = prefs.getInt(KEY_H_PADDING, 14)
        set(value) = prefs.edit().putInt(KEY_H_PADDING, value).apply()

    /** Font size in sp. Default 12sp. */
    var fontSizeSp: Float
        get() = prefs.getFloat(KEY_FONT_SIZE, 12f)
        set(value) = prefs.edit().putFloat(KEY_FONT_SIZE, value).apply()

    var fontWeight: FontWeight
        get() = FontWeight.entries.getOrElse(prefs.getInt(KEY_FONT_WEIGHT, 2)) { FontWeight.BOLD }
        set(value) = prefs.edit().putInt(KEY_FONT_WEIGHT, value.ordinal).apply()

    var textColorMode: TextColorMode
        get() = TextColorMode.entries.getOrElse(prefs.getInt(KEY_TEXT_COLOR_MODE, 0)) { TextColorMode.WHITE }
        set(value) = prefs.edit().putInt(KEY_TEXT_COLOR_MODE, value.ordinal).apply()

    var customColorHex: String
        get() = prefs.getString(KEY_CUSTOM_COLOR, "#FFFFFF") ?: "#FFFFFF"
        set(value) = prefs.edit().putString(KEY_CUSTOM_COLOR, value).apply()

    /** Background colour without alpha, e.g. #000000 */
    var backgroundColorHex: String
        get() = prefs.getString(KEY_BG_COLOR, "#000000") ?: "#000000"
        set(value) = prefs.edit().putString(KEY_BG_COLOR, value).apply()

    /** Background opacity 0–100. Default 100 (opaque). */
    var backgroundOpacity: Int
        get() = prefs.getInt(KEY_BG_OPACITY, 100).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(KEY_BG_OPACITY, value.coerceIn(0, 100)).apply()

    fun activeDatePattern(): String {
        return if (datePreset == DatePreset.CUSTOM) customPattern else datePreset.pattern
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "statusdate_prefs"
        const val DEFAULT_LAT = 52.132
        const val DEFAULT_LON = -10.365
        const val DEFAULT_LOCATION_LABEL = "Ventry, Co. Kerry"
        const val TEMP_REFRESH_MS = 30L * 60L * 1000L

        private const val KEY_SHOW_TIME = "show_time"
        private const val KEY_SHOW_DATE = "show_date"
        private const val KEY_SHOW_TEMP = "show_temp"
        private const val KEY_SHOW_WIND = "show_wind"
        private const val KEY_SHOW_BATTERY = "show_battery"
        private const val KEY_SHOW_WIFI = "show_wifi"
        private const val KEY_USE_24H = "use_24h"
        private const val KEY_DATE_PRESET = "date_preset"
        private const val KEY_CUSTOM_PATTERN = "custom_pattern"
        private const val KEY_USE_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_LOCATION_MODE = "location_mode"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val KEY_LOCATION_LABEL = "location_label"
        private const val KEY_CACHED_TEMP_C = "cached_temp_c"
        private const val KEY_CACHED_WIND_SPEED = "cached_wind_speed_kmh"
        private const val KEY_CACHED_WIND_DIR = "cached_wind_dir_deg"
        private const val KEY_LAST_TEMP_FETCH = "last_temp_fetch"
        private const val KEY_BAR_HEIGHT_ADJUST = "bar_height_adjust"
        private const val KEY_H_PADDING = "h_padding"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_FONT_WEIGHT = "font_weight"
        private const val KEY_TEXT_COLOR_MODE = "text_color_mode"
        private const val KEY_CUSTOM_COLOR = "custom_color"
        private const val KEY_BG_COLOR = "bg_color"
        private const val KEY_BG_OPACITY = "bg_opacity"
    }
}
