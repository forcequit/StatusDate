package com.statusdate.app

/**
 * WMO Beaufort force and compact 8-point compass helpers.
 * Wind speed is always interpreted as km/h (Open-Meteo `wind_speed_unit=kmh`).
 */
object WindFormatter {

    private val COMPASS_8 = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    /**
     * WMO Beaufort thresholds for mean wind speed in km/h:
     * F0 &lt;1, F1 &lt;6, F2 &lt;12, F3 &lt;20, F4 &lt;29, F5 &lt;39, F6 &lt;50,
     * F7 &lt;62, F8 &lt;75, F9 &lt;89, F10 &lt;103, F11 &lt;118, F12 ≥118.
     */
    fun beaufortForce(speedKmh: Float): Int {
        val s = speedKmh.coerceAtLeast(0f)
        return when {
            s < 1f -> 0
            s < 6f -> 1
            s < 12f -> 2
            s < 20f -> 3
            s < 29f -> 4
            s < 39f -> 5
            s < 50f -> 6
            s < 62f -> 7
            s < 75f -> 8
            s < 89f -> 9
            s < 103f -> 10
            s < 118f -> 11
            else -> 12
        }
    }

    /**
     * 8-point compass from meteorological wind direction (degrees from which the wind blows).
     * 0° = N; wraps 337.5–360 and 0–22.5 to N.
     */
    fun compass8(directionDeg: Float): String {
        var deg = directionDeg % 360f
        if (deg < 0f) deg += 360f
        // Each sector is 45°; offset by 22.5° so boundaries sit mid-way between points.
        val index = ((deg + 22.5f) / 45f).toInt() % 8
        return COMPASS_8[index]
    }

    /** e.g. `F7 W`, `F3 SW`, `F0 N`. */
    fun format(speedKmh: Float, directionDeg: Float): String {
        return "F${beaufortForce(speedKmh)} ${compass8(directionDeg)}"
    }
}
