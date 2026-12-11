package com.statusdate.app

import android.app.Application

class StatusDateApp : Application() {
    lateinit var prefs: Prefs
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(this)
    }

    companion object {
        @Volatile
        private var instance: StatusDateApp? = null

        fun get(): StatusDateApp = instance
            ?: throw IllegalStateException("StatusDateApp not initialized")
    }
}
