package com.statusdate.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat

object LocationHelper {

    fun hasCoarsePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Best-effort last known coarse location via LocationManager (no Play Services).
     * Returns null when permission is missing or no provider has a fix yet.
     */
    fun lastKnownLocation(context: Context): Location? {
        if (!hasCoarsePermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            if (!manager.isProviderEnabled(provider) && provider != LocationManager.PASSIVE_PROVIDER) {
                continue
            }
            val location = try {
                manager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } ?: continue
            if (best == null || location.time > best.time) {
                best = location
            }
        }
        return best
    }

    fun resolveCoordinates(context: Context, prefs: Prefs): Pair<Double, Double> {
        if (prefs.locationMode == Prefs.LocationMode.DEVICE) {
            val location = lastKnownLocation(context)
            if (location != null) {
                return location.latitude to location.longitude
            }
        }
        return prefs.latitude to prefs.longitude
    }
}
