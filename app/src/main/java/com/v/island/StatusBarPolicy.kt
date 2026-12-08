package com.v.island

import android.content.ContentResolver
import android.provider.Settings




















object StatusBarPolicy {

    const val HIDDEN = "hidden"
    const val SHOWING = "showing"
    const val UNAVAILABLE = "unavailable"

    private const val SETTING = "policy_control"

    
    private const val IMMERSIVE = "immersive.status=*"

    fun read(): String {
        val value = ShizukuShell.run("settings get global $SETTING")?.trim() ?: return UNAVAILABLE
        return if (value.contains("immersive.status") || value.contains("immersive.full")) HIDDEN
        else SHOWING
    }

    fun set(isHidden: Boolean) {
        
        
        ShizukuShell.run("settings put global $SETTING ${if (isHidden) IMMERSIVE else "null*"}")
    }

    fun hideSamsungChips(resolver: ContentResolver) {
        Settings.Secure.putInt(resolver, "quickstar_indicator_hide_ongoing_chip", 1)
        val hidden = Settings.Secure.getString(resolver, "icon_blacklist").orEmpty().split(",").filter { it.isNotBlank() }
        val missing = listOf("zen", "dnd").filter { it !in hidden }
        if (missing.isNotEmpty()) Settings.Secure.putString(resolver, "icon_blacklist", (hidden + missing).joinToString(","))
    }
}
