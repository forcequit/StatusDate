package com.statusdate.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Lightweight bridge for system time/date events when the process is alive.
 * [ACTION_TIME_TICK], [ACTION_SCREEN_ON], and [ACTION_BATTERY_CHANGED] are
 * registered dynamically inside [StatusDateAccessibilityService].
 */
class DateChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                StatusDateAccessibilityService.instance?.refreshOverlay(forceWeather = false)
            }
        }
    }
}
