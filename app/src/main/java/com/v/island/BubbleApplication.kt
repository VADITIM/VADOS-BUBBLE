package com.v.island

import android.app.Application

class BubbleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsBackup.attach(this, isStarting = true)
    }
}
