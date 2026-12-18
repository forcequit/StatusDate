package com.statusdate.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.TypefaceCompat

/**
 * Full-width status-bar replacement overlay.
 *
 * Critical for Android 11+ (API 30): [WindowManager.LayoutParams.fitInsetsTypes] defaults to
 * status + navigation bars, which pushes the window *below* the status bar — so the overlay
 * only appears once the notification shade is pulled down. Setting [fitInsetsTypes] to 0 and
 * [layoutInDisplayCutoutMode] to ALWAYS keeps the bar drawn over the real status-bar region.
 */
class StatusDateAccessibilityService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private var overlayRoot: View? = null
    private var leftText: TextView? = null
    private var rightText: TextView? = null
    private var cutoutSpacer: View? = null
    private var wifiText: TextView? = null
    private var wifiMonitor: WifiSsidMonitor? = null
    private var windowManager: WindowManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var batteryPercent: Int? = null
    private var batteryCharging: Boolean = false

    private val midnightRunnable = object : Runnable {
        override fun run() {
            refreshOverlay(forceWeather = false)
            scheduleMidnightCheck()
        }
    }

    private val tempPollRunnable = object : Runnable {
        override fun run() {
            WeatherUpdater.refreshIfStale(this@StatusDateAccessibilityService)
            mainHandler.postDelayed(this, Prefs.TEMP_REFRESH_MS)
        }
    }

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            mainHandler.post { applyPrefsToOverlay() }
        }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_DATE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> refreshOverlay(forceWeather = false)
                Intent.ACTION_SCREEN_ON -> onScreenOn()
                Intent.ACTION_CONFIGURATION_CHANGED -> applyPrefsToOverlay()
                Intent.ACTION_BATTERY_CHANGED -> {
                    val info = intent.let { BatteryHelper.fromIntent(it) }
                    if (info != null) {
                        batteryPercent = info.percent
                        batteryCharging = info.charging
                        mainHandler.post { applyPrefsToOverlay() }
                    }
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        prefs = Prefs(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        BatteryHelper.read(this)?.let {
            batteryPercent = it.percent
            batteryCharging = it.charging
        }
        createOverlay()
        prefs.registerListener(preferenceListener)
        registerSystemReceiver()
        wifiMonitor = WifiSsidMonitor(this) { applyPrefsToOverlay() }.also { it.start() }
        refreshOverlay(forceWeather = true)
        scheduleMidnightCheck()
        mainHandler.post(tempPollRunnable)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Overlay only — no content inspection.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        mainHandler.removeCallbacks(midnightRunnable)
        mainHandler.removeCallbacks(tempPollRunnable)
        try {
            prefs.unregisterListener(preferenceListener)
        } catch (_: Exception) {
        }
        try {
            unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
        wifiMonitor?.stop()
        wifiMonitor = null
        removeOverlay()

        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun onScreenOn() {
        wifiMonitor?.refresh()
        refreshOverlay(forceWeather = false)
        WeatherUpdater.refreshIfStale(this)
        scheduleMidnightCheck()
    }

    fun refreshOverlay(forceWeather: Boolean) {
        mainHandler.post {
            // Pick up SSID changes that happened while permissions were being granted.
            wifiMonitor?.refresh()
            applyPrefsToOverlay()
            if (forceWeather) {
                WeatherUpdater.refreshIfStale(this, force = true)
            }
        }
    }

    private fun createOverlay() {
        if (overlayRoot != null) return
        val root = LayoutInflater.from(this).inflate(R.layout.overlay_status_bar, null)
        leftText = root.findViewById(R.id.leftText)
        rightText = root.findViewById(R.id.rightText)
        cutoutSpacer = root.findViewById(R.id.cutoutSpacer)
        wifiText = root.findViewById(R.id.wifiText)
        overlayRoot = root
        windowManager?.addView(root, buildLayoutParams())
        root.post { applyPrefsToOverlay() }
    }

    private fun removeOverlay() {
        val view = overlayRoot ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        overlayRoot = null
        leftText = null
        rightText = null
        cutoutSpacer = null
        wifiText = null
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val heightPx = resolveBarHeightPx()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 0
        params.y = 0

        // Draw into the cutout / status-bar region on Pixel centre punch-hole devices.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        // API 30+: default fitInsetsTypes includes status bars and would push this window
        // below the status bar (only visible under the notification shade).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.fitInsetsTypes = 0
        }

        return params
    }

    private fun applyPrefsToOverlay() {
        val root = overlayRoot ?: return
        val density = resources.displayMetrics.density
        val use24 = prefs.use24Hour ?: DateFormat.is24HourFormat(this)

        leftText?.text = DateFormatter.formatLeft(
            showTime = prefs.showTime,
            showDate = prefs.showDate,
            use24Hour = use24,
            datePattern = prefs.activeDatePattern()
        )
        rightText?.text = DateFormatter.formatRight(
            showTemperature = prefs.showTemperature,
            cachedTempC = prefs.cachedTempC,
            useFahrenheit = prefs.useFahrenheit,
            showWind = prefs.showWind,
            cachedWindSpeedKmh = prefs.cachedWindSpeedKmh,
            cachedWindDirectionDeg = prefs.cachedWindDirectionDeg,
            showBattery = prefs.showBattery,
            batteryPercent = batteryPercent,
            batteryCharging = batteryCharging
        )

        val wifiName = if (prefs.showWifi) {
            WifiSsidMonitor.forDisplay(wifiMonitor?.ssid)
        } else {
            null
        }
        wifiText?.let { tv ->
            if (wifiName.isNullOrEmpty()) {
                tv.text = ""
                tv.visibility = View.GONE
            } else {
                tv.text = wifiName
                tv.visibility = View.VISIBLE
            }
        }

        val textColor = resolveTextColor()
        val typeface = resolveTypeface(prefs.fontWeight)
        val fontSp = prefs.fontSizeSp
        listOf(leftText, rightText, wifiText).forEach { tv ->
            tv ?: return@forEach
            tv.setTextColor(textColor)
            tv.typeface = typeface
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp)
        }

        val padPx = (prefs.horizontalPaddingDp * density).toInt().coerceAtLeast(0)
        root.setPadding(padPx, 0, padPx, 0)
        root.setBackgroundColor(resolveBackgroundColor())

        updateCutoutSpacer()

        val params = root.layoutParams as? WindowManager.LayoutParams ?: return
        params.width = WindowManager.LayoutParams.MATCH_PARENT
        params.height = resolveBarHeightPx()
        params.x = 0
        params.y = 0
        params.gravity = Gravity.TOP or Gravity.START
        params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.fitInsetsTypes = 0
        }
        try {
            windowManager?.updateViewLayout(root, params)
        } catch (_: Exception) {
        }
    }

    private fun updateCutoutSpacer() {
        val spacer = cutoutSpacer ?: return
        val cutoutWidth = resolveCenterCutoutWidthPx()
        val lp = spacer.layoutParams as LinearLayout.LayoutParams
        // Keep a small safety margin around the punch-hole so text never clips into it.
        val density = resources.displayMetrics.density
        val margin = (8 * density).toInt()
        lp.width = (cutoutWidth + margin * 2).coerceAtLeast((40 * density).toInt())
        spacer.layoutParams = lp
    }

    private fun resolveCenterCutoutWidthPx(): Int {
        val wm = windowManager ?: return dp(48)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = wm.currentWindowMetrics.windowInsets.displayCutout
            val bounds = cutout?.boundingRects.orEmpty()
            if (bounds.isNotEmpty()) {
                val screenW = wm.currentWindowMetrics.bounds.width()
                val centerX = screenW / 2
                val nearest = bounds.minByOrNull { rect ->
                    kotlin.math.abs(rect.centerX() - centerX)
                }
                if (nearest != null) {
                    return nearest.width().coerceAtLeast(dp(24))
                }
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val display = wm.defaultDisplay
            @Suppress("DEPRECATION")
            val cutout = display?.cutout
            val bounds = cutout?.boundingRects.orEmpty()
            if (bounds.isNotEmpty()) {
                return bounds.maxOf { it.width() }.coerceAtLeast(dp(24))
            }
        }

        // Fallback from root insets once the view is attached.
        val root = overlayRoot
        if (root != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = root.rootWindowInsets
            val cutout = insets?.displayCutout
            val rects = cutout?.boundingRects.orEmpty()
            if (rects.isNotEmpty()) {
                return rects.maxOf { it.width() }.coerceAtLeast(dp(24))
            }
        }
        return dp(48)
    }

    private fun resolveBarHeightPx(): Int {
        val system = systemStatusBarHeightPx()
        val adjust = (prefs.barHeightAdjustDp * resources.displayMetrics.density).toInt()
        return (system + adjust).coerceAtLeast(dp(18))
    }

    private fun systemStatusBarHeightPx(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = windowManager
            if (wm != null) {
                val insets = wm.currentWindowMetrics.windowInsets
                val bars = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
                if (bars.top > 0) return bars.top
            }
        }
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        if (resId > 0) {
            return resources.getDimensionPixelSize(resId)
        }
        return dp(28)
    }

    private fun resolveTextColor(): Int {
        return when (prefs.textColorMode) {
            Prefs.TextColorMode.WHITE -> Color.WHITE
            Prefs.TextColorMode.BLACK -> Color.BLACK
            Prefs.TextColorMode.AUTO -> {
                val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (night == Configuration.UI_MODE_NIGHT_YES) Color.WHITE else Color.BLACK
            }
            Prefs.TextColorMode.CUSTOM -> {
                try {
                    Color.parseColor(normalizeHex(prefs.customColorHex))
                } catch (_: Exception) {
                    Color.WHITE
                }
            }
        }
    }

    private fun resolveBackgroundColor(): Int {
        val base = try {
            Color.parseColor(normalizeHex(prefs.backgroundColorHex))
        } catch (_: Exception) {
            Color.BLACK
        }
        val alpha = ((prefs.backgroundOpacity.coerceIn(0, 100) / 100f) * 255f).toInt()
        return ColorUtils.setAlphaComponent(base, alpha)
    }

    private fun resolveTypeface(weight: Prefs.FontWeight): Typeface {
        val base = Typeface.create("sans-serif", Typeface.NORMAL)
        val numeric = when (weight) {
            Prefs.FontWeight.NORMAL -> 400
            Prefs.FontWeight.MEDIUM -> 500
            Prefs.FontWeight.BOLD -> 700
        }
        return TypefaceCompat.create(this, base, numeric, false)
            ?: when (weight) {
                Prefs.FontWeight.NORMAL -> Typeface.create("sans-serif", Typeface.NORMAL)
                Prefs.FontWeight.MEDIUM -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                Prefs.FontWeight.BOLD -> Typeface.create("sans-serif", Typeface.BOLD)
            }
    }

    private fun scheduleMidnightCheck() {
        mainHandler.removeCallbacks(midnightRunnable)
        mainHandler.postDelayed(midnightRunnable, DateFormatter.millisUntilNextMidnight())
    }

    private fun registerSystemReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(systemReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(systemReceiver, filter)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        @Volatile
        var instance: StatusDateAccessibilityService? = null
            private set

        fun normalizeHex(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.startsWith("#")) trimmed else "#$trimmed"
        }

        fun isAccessibilityEnabled(context: Context): Boolean {
            val expected = "${context.packageName}/${StatusDateAccessibilityService::class.java.canonicalName}"
            val enabled = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
