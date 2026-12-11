package com.statusdate.app

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class GeoResult(
    val name: String,
    val admin1: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double
) {
    fun displayLabel(): String {
        val parts = listOfNotNull(name, admin1, country).filter { it.isNotBlank() }
        return parts.joinToString(", ")
    }
}

data class WeatherSnapshot(
    val temperatureC: Float,
    val windSpeedKmh: Float,
    val windDirectionDeg: Float,
    val fetchedAtMs: Long
)

object WeatherRepository {

    private const val FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
    private const val GEOCODE_URL = "https://geocoding-api.open-meteo.com/v1/search"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 12_000

    fun fetchCurrentWeather(latitude: Double, longitude: Double): WeatherSnapshot {
        val url = "$FORECAST_URL?latitude=$latitude&longitude=$longitude" +
            "&current=temperature_2m,wind_speed_10m,wind_direction_10m" +
            "&wind_speed_unit=kmh&timezone=auto"
        val body = httpGet(url)
        val parsed = parseCurrentWeather(body)
        return WeatherSnapshot(
            temperatureC = parsed.temperatureC,
            windSpeedKmh = parsed.windSpeedKmh,
            windDirectionDeg = parsed.windDirectionDeg,
            fetchedAtMs = System.currentTimeMillis()
        )
    }

    /** @deprecated Prefer [fetchCurrentWeather]; kept name-compatible via alias for callers. */
    fun fetchCurrentTemperatureC(latitude: Double, longitude: Double): WeatherSnapshot =
        fetchCurrentWeather(latitude, longitude)

    fun searchCity(query: String, count: Int = 5): List<GeoResult> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(q, StandardCharsets.UTF_8.name())
        val url = "$GEOCODE_URL?name=$encoded&count=$count&language=en&format=json"
        val body = httpGet(url)
        return parseGeoResults(body)
    }

    data class ParsedCurrent(
        val temperatureC: Float,
        val windSpeedKmh: Float,
        val windDirectionDeg: Float
    )

    fun parseCurrentWeather(json: String): ParsedCurrent {
        val current = JSONObject(json).getJSONObject("current")
        return ParsedCurrent(
            temperatureC = current.getDouble("temperature_2m").toFloat(),
            windSpeedKmh = current.getDouble("wind_speed_10m").toFloat(),
            windDirectionDeg = current.getDouble("wind_direction_10m").toFloat()
        )
    }

    fun parseTemperatureC(json: String): Float = parseCurrentWeather(json).temperatureC

    fun parseGeoResults(json: String): List<GeoResult> {
        val root = JSONObject(json)
        if (!root.has("results")) return emptyList()
        val array = root.getJSONArray("results")
        val out = ArrayList<GeoResult>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            out.add(
                GeoResult(
                    name = item.optString("name"),
                    admin1 = item.optString("admin1").ifBlank { null },
                    country = item.optString("country").ifBlank { null },
                    latitude = item.getDouble("latitude"),
                    longitude = item.getDouble("longitude")
                )
            )
        }
        return out
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "StatusDate/1.2")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: $body")
            }
            return body
        } finally {
            connection.disconnect()
        }
    }
}
