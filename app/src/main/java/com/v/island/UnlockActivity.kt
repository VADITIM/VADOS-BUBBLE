package com.v.island

import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle

/* An accessibility service cannot dismiss the keyguard; an activity shown over it can ask to, which unlocks a trusted keyguard at once and brings up Samsung's own PIN or pattern over a secure one. */
class UnlockActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = finish()
            override fun onDismissCancelled() = finish()
            override fun onDismissError() = finish()
        })
    }
}
