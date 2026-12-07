package com.v.island.keyboard

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import com.v.island.Preferences

object KeyboardSwitch {
    private const val SAMSUNG = "com.samsung.android.honeyboard/.service.HoneyBoardService"

    fun set(context: Context, isOn: Boolean) {
        val resolver = context.contentResolver
        val component = ComponentName(context, KeyboardService::class.java)
        val own = component.flattenToShortString()
        val enabled = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_INPUT_METHODS).orEmpty()
            .split(':').filter { it.isNotEmpty() && it.substringBefore(';') != own }
        val current = Settings.Secure.getString(resolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val store = Preferences.of(context)
        if (isOn) {
            if (current != null && current != own) store.edit().putString(Preferences.KEYBOARD_BEFORE, current).apply()
            context.packageManager.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_INPUT_METHODS, (enabled + own).joinToString(":"))
            Settings.Secure.putString(resolver, Settings.Secure.DEFAULT_INPUT_METHOD, own)
        } else {
            val before = store.getString(Preferences.KEYBOARD_BEFORE, null) ?: SAMSUNG
            Settings.Secure.putString(resolver, Settings.Secure.DEFAULT_INPUT_METHOD, before)
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_INPUT_METHODS, enabled.joinToString(":"))
            context.packageManager.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
