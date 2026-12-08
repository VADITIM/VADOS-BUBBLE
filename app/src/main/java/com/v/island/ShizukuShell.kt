package com.v.island

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import rikka.shizuku.Shizuku


object ShizukuShell {

    private const val PERMISSION_REQUEST = 4711

    private var service: IShellService? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = IShellService.Stub.asInterface(binder)
            runCatching { service?.hideCallChip() }
            val waiting = ArrayList(waiters)
            waiters.clear()
            waiting.forEach { Thread(it).start() }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    private val waiters = mutableListOf<() -> Unit>()

    fun onReady(work: () -> Unit) {
        if (service != null) Thread(work).start() else waiters.add(work)
    }


    val isReady: Boolean get() = service != null

    fun isRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean = runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun requestPermission() = runCatching { Shizuku.requestPermission(PERMISSION_REQUEST) }

    private var isWatching = false

    fun watch(context: Context) {
        val appContext = context.applicationContext
        WirelessAdb.attach(appContext)
        if (isWatching) return
        isWatching = true
        Shizuku.addBinderReceivedListenerSticky { bind(appContext) }
        // Any USB mode change passes sys.usb.config through `none`, where Samsung's init.qcom.usb.rc runs `stop adbd` — and Shizuku, started from adbd, goes with it; it is started again over our own wireless debugging pairing.
        Shizuku.addBinderDeadListener {
            service = null
            WirelessAdb.revive()
        }
        if (!isRunning()) WirelessAdb.revive()
    }

    fun bind(context: Context) {
        if (service != null || !isRunning() || !hasPermission()) return
        val arguments = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShellService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shell")
            // Shizuku keeps a running user service of the same version alive across a reinstall, and a stale one has no setHotspot to answer — so the version moves whenever the service changes, not only when IShellService gains a method.
            .version(13)
        runCatching { Shizuku.bindUserService(arguments, connection) }
    }

    
    fun run(command: String): String? =
        service?.let { runCatching { it.execute(command) }.getOrNull() }


    fun setHotspot(isOn: Boolean): String =
        service?.let { runCatching { it.setHotspot(isOn) }.getOrElse { error -> "shell service: $error" } }
            ?: "Shizuku is not connected"

    fun listenToVoice(isOn: Boolean) {
        service?.let { runCatching { it.listenToVoice(isOn) } }
    }

    fun voiceLevel(): Float = service?.let { runCatching { it.voiceLevel() }.getOrDefault(0f) } ?: 0f

    fun setBrightness(brightness: Float, isFinal: Boolean): Boolean =
        service?.let { runCatching { it.setBrightness(brightness, isFinal) }.getOrDefault(false) } ?: false
}
