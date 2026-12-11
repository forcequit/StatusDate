package com.statusdate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherRepositoryTest {

    @Test
    fun parsesCurrentTemperature() {
        val json = """
            {
              "latitude": 52.132,
              "longitude": -10.365,
              "current": {
                "time": "2025-12-11T12:00",
                "interval": 900,
                "temperature_2m": 9.3,
                "wind_speed_10m": 55.2,
                "wind_direction_10m": 270
              }
            }
        """.trimIndent()

        val temp = WeatherRepository.parseTemperatureC(json)
        assertEquals(9.3f, temp, 0.001f)
    }

    @Test
    fun parsesCurrentWeatherIncludingWind() {
        val json = """
            {
              "current": {
                "temperature_2m": 9.3,
                "wind_speed_10m": 55.2,
                "wind_direction_10m": 268.5
              }
            }
        """.trimIndent()

        val parsed = WeatherRepository.parseCurrentWeather(json)
        assertEquals(9.3f, parsed.temperatureC, 0.001f)
        assertEquals(55.2f, parsed.windSpeedKmh, 0.001f)
        assertEquals(268.5f, parsed.windDirectionDeg, 0.001f)
        assertEquals("F7 W", WindFormatter.format(parsed.windSpeedKmh, parsed.windDirectionDeg))
    }

    @Test
    fun parsesNegativeTemperatureAndCalmWind() {
        val json = """
            {
              "current": {
                "temperature_2m": -2.5,
                "wind_speed_10m": 0.4,
                "wind_direction_10m": 10
              }
            }
        """.trimIndent()
        val parsed = WeatherRepository.parseCurrentWeather(json)
        assertEquals(-2.5f, parsed.temperatureC, 0.001f)
        assertEquals(0.4f, parsed.windSpeedKmh, 0.001f)
        assertEquals("F0 N", WindFormatter.format(parsed.windSpeedKmh, parsed.windDirectionDeg))
    }

    @Test
    fun parsesGeoResults() {
        val json = """
            {
              "results": [
                {
                  "id": 1,
                  "name": "Ventry",
                  "latitude": 52.1364,
                  "longitude": -10.3664,
                  "country": "Ireland",
                  "admin1": "County Kerry"
                },
                {
                  "id": 2,
                  "name": "Dingle",
                  "latitude": 52.1408,
                  "longitude": -10.2689,
                  "country": "Ireland",
                  "admin1": "County Kerry"
                }
              ]
            }
        """.trimIndent()

        val results = WeatherRepository.parseGeoResults(json)
        assertEquals(2, results.size)
        assertEquals("Ventry", results[0].name)
        assertEquals(52.1364, results[0].latitude, 0.0001)
        assertEquals(-10.3664, results[0].longitude, 0.0001)
        assertEquals("Ventry, County Kerry, Ireland", results[0].displayLabel())
        assertEquals("Dingle", results[1].name)
    }

    @Test
    fun emptyGeoResultsWhenMissing() {
        val results = WeatherRepository.parseGeoResults("""{"generationtime_ms":0.1}""")
        assertTrue(results.isEmpty())
    }
}
