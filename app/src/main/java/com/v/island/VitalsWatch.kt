package com.v.island

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import org.json.JSONObject
import kotlin.math.abs

object VitalsWatch {

    private const val RUNNING_APPS = "ps -A -o USER=,NAME="

    fun read(context: Context): JSONObject {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val millivolts = battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val microamps = context.getSystemService(BatteryManager::class.java)?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val apps = ShizukuShell.run(RUNNING_APPS)?.lines()?.count { it.startsWith("u0_a") && ':' !in it } ?: -1
        return JSONObject()
            .put("alarm", context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime ?: -1L)
            .put("boot", System.currentTimeMillis() - SystemClock.elapsedRealtime())
            .put("apps", apps)
            .put("celsius", (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE) / 10.0)
            .put("watts", abs(microamps) * millivolts / 1e9)
    }
}
