package com.statusdate.app

import android.content.Context
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object WeatherUpdater {

    private val executor = Executors.newSingleThreadExecutor()
    private val inFlight = AtomicBoolean(false)

    fun refreshIfStale(context: Context, force: Boolean = false) {
        val prefs = Prefs(context)
        if (!prefs.showTemperature && !prefs.showWind) return
        val age = System.currentTimeMillis() - prefs.lastTempFetchMs
        val haveCache = prefs.cachedTempC != null &&
            (!prefs.showWind || (prefs.cachedWindSpeedKmh != null && prefs.cachedWindDirectionDeg != null))
        if (!force && haveCache && age < Prefs.TEMP_REFRESH_MS) {
            return
        }
        refreshNow(context)
    }

    fun refreshNow(context: Context, onDone: ((Boolean) -> Unit)? = null) {
        if (!inFlight.compareAndSet(false, true)) {
            onDone?.invoke(false)
            return
        }
        val appContext = context.applicationContext
        executor.execute {
            var ok = false
            try {
                val prefs = Prefs(appContext)
                val (lat, lon) = LocationHelper.resolveCoordinates(appContext, prefs)
                val snapshot = WeatherRepository.fetchCurrentWeather(lat, lon)
                prefs.cachedTempC = snapshot.temperatureC
                prefs.cachedWindSpeedKmh = snapshot.windSpeedKmh
                prefs.cachedWindDirectionDeg = snapshot.windDirectionDeg
                prefs.lastTempFetchMs = snapshot.fetchedAtMs
                ok = true
                StatusDateAccessibilityService.instance?.refreshOverlay(forceWeather = false)
            } catch (_: Exception) {
                // Keep cached values; never clear on failure so the overlay never flickers blank.
            } finally {
                inFlight.set(false)
                onDone?.invoke(ok)
            }
        }
    }
}
