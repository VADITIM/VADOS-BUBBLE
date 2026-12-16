package com.v.island

object NavigationMode {

    const val GESTURES = 0
    const val BUTTONS = 1
    const val BUTTONS_HIDDEN = 2
    /* Mirrors Settings.Secure navigation_mode: 0 is three buttons, 1 two buttons, and 2 and up gestures (One UI writes 3 for its own). */
    const val SYSTEM_GESTURES = 2

    // Samsung's navigation_bar_gesture_while_hidden alone leaves navigation_mode untouched; the navbar overlay is what SystemUI follows, and it writes navigation_mode itself.
    private const val GESTURES_OVERLAY = "com.samsung.internal.systemui.navbar.gestural_no_hint"
    private const val BUTTONS_OVERLAY = "com.android.internal.systemui.navbar.threebutton"

    fun apply(mode: Int) {
        ShizukuShell.onReady {
            val overlay = if (mode == GESTURES) GESTURES_OVERLAY else BUTTONS_OVERLAY
            val hide = if (mode == BUTTONS_HIDDEN) "settings put global policy_control immersive.navigation=*" else "settings delete global policy_control"
            ShizukuShell.run("cmd overlay enable-exclusive --category $overlay; settings put global navigation_bar_gesture_while_hidden ${if (mode == GESTURES) 1 else 0}; $hide")
        }
    }

    fun hideBar() {
        ShizukuShell.onReady { ShizukuShell.run("settings put global policy_control immersive.navigation=*") }
    }

    fun showBar() {
        ShizukuShell.run("settings delete global policy_control")
    }
}
