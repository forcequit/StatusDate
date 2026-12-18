package com.statusdate.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Tracks the SSID of the currently connected Wi-Fi network and notifies [onChanged]
 * (always on the main thread) whenever it changes, including connect, switch and disconnect.
 *
 * Android hides the SSID (returns "<unknown ssid>") unless the app holds
 * ACCESS_FINE_LOCATION — plus ACCESS_BACKGROUND_LOCATION when it reads it from the
 * background, which an AccessibilityService overlay does — and Location is switched on.
 * In every "can't read it" case [ssid] is null so the bar simply omits the name.
 */
class WifiSsidMonitor(
    context: Context,
    private val onChanged: () -> Unit
) {
    private val appContext = context.applicationContext
    private val connectivity =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var ssid: String? = null
        private set

    private var registered = false

    /** Latest capabilities per Wi-Fi network (API 31+ carries WifiInfo when the flag is set). */
    private val wifiNetworks = LinkedHashMap<Network, NetworkCapabilities>()

    private val callback: ConnectivityManager.NetworkCallback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    wifiNetworks[network] = caps
                    recompute()
                }

                override fun onLost(network: Network) {
                    wifiNetworks.remove(network)
                    recompute()
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    wifiNetworks[network] = caps
                    recompute()
                }

                override fun onLost(network: Network) {
                    wifiNetworks.remove(network)
                    recompute()
                }
            }
        }

    fun start() {
        if (registered) return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        try {
            connectivity.registerNetworkCallback(request, callback)
            registered = true
        } catch (_: Exception) {
            registered = false
        }
        recompute()
    }

    fun stop() {
        if (!registered) return
        try {
            connectivity.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
        registered = false
        wifiNetworks.clear()
    }

    /** Re-reads the SSID now (e.g. on screen on, or after a permission change). */
    fun refresh() {
        recompute()
    }

    private fun recompute() {
        val next = readSsid()
        if (next != ssid) {
            ssid = next
            mainHandler.post { onChanged() }
        }
    }

    private fun readSsid(): String? {
        if (!isWifiConnected()) return null
        var raw: String? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            for (caps in wifiNetworks.values) {
                val info = caps.transportInfo as? WifiInfo ?: continue
                val candidate = cleanSsid(safeSsid(info))
                if (candidate != null) {
                    raw = candidate
                    break
                }
            }
        }
        if (raw == null) {
            raw = legacySsid()
        }
        return cleanSsid(raw)
    }

    private fun isWifiConnected(): Boolean {
        if (wifiNetworks.values.any { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }) return true
        return try {
            connectivity.allNetworks.any { n ->
                connectivity.getNetworkCapabilities(n)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun safeSsid(info: WifiInfo): String? = try {
        info.ssid
    } catch (_: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    private fun legacySsid(): String? = try {
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wifi?.connectionInfo?.ssid
    } catch (_: Exception) {
        null
    }

    companion object {
        const val MAX_DISPLAY_CHARS = 16

        /** Strips the surrounding quotes Android adds and maps hidden/blank SSIDs to null. */
        fun cleanSsid(raw: String?): String? {
            if (raw == null) return null
            var s = raw.trim()
            if (s.length >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
                s = s.substring(1, s.length - 1).trim()
            }
            if (s.isEmpty()) return null
            if (s.equals(WifiManager.UNKNOWN_SSID, ignoreCase = true)) return null
            if (s.equals("<unknown ssid>", ignoreCase = true)) return null
            if (s.equals("unknown ssid", ignoreCase = true)) return null
            if (s.equals("null", ignoreCase = true)) return null
            if (s == "0x") return null
            return s
        }

        /** Shortens very long SSIDs with an ellipsis; the TextView also ellipsizes if space runs out. */
        fun forDisplay(ssid: String?, maxChars: Int = MAX_DISPLAY_CHARS): String? {
            val s = ssid ?: return null
            if (s.length <= maxChars) return s
            return s.take(maxChars - 1).trimEnd() + "…"
        }

        fun hasFineLocation(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        fun hasBackgroundLocation(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

        fun isLocationEnabled(context: Context): Boolean {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return true
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm.isLocationEnabled
            } else {
                @Suppress("DEPRECATION")
                (lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
            }
        }

        /** One-shot read for the Settings preview (the Settings screen is in the foreground). */
        fun currentSsid(context: Context): String? {
            return try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val onWifi = cm.allNetworks.any { n ->
                    cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                }
                if (!onWifi) return null
                val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                cleanSsid(wifi?.connectionInfo?.ssid)
            } catch (_: Exception) {
                null
            }
        }
    }
}
