package com.v.island

import android.util.Log
import rikka.shizuku.SystemServiceHelper
import java.io.BufferedReader






class ShellService() : IShellService.Stub() {

    private var hostContext: android.content.Context? = null

    constructor(context: android.content.Context) : this() {
        hostContext = context
    }

    @Volatile private var voice = 0f
    @Volatile private var isListening = false
    private var listener: Thread? = null

    /* An app's own AudioRecord is handed silence while a call holds the microphone; shell holds CAPTURE_AUDIO_OUTPUT, which is what lets a capture run beside the call's, so the call bubble's voice level is read here. */
    @Synchronized
    override fun listenToVoice(isOn: Boolean) {
        isListening = isOn
        if (!isOn || listener?.isAlive == true) return
        listener = Thread(::captureVoice, "voice").also { it.start() }
    }

    override fun voiceLevel(): Float = voice

    private fun captureVoice() {
        for (source in intArrayOf(2, 3, 4, 7, 6, 9, 5, 1, 10)) {
            val probe = runCatching {
                android.media.AudioRecord.Builder().setContext(shellContext()).setAudioSource(source)
                    .setAudioFormat(android.media.AudioFormat.Builder().setSampleRate(VOICE_RATE).setChannelMask(android.media.AudioFormat.CHANNEL_IN_MONO).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(VOICE_WINDOW * 8).build()
            }.onFailure { Log.i(TAG, "voiceprobe source=$source fails ${it.reason()}") }.getOrNull() ?: continue
            val buffer = ShortArray(VOICE_WINDOW)
            var loudest = -120.0
            runCatching {
                probe.startRecording()
                repeat(60) {
                    val read = probe.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (index in 0 until read) sum += buffer[index].toDouble() * buffer[index]
                        loudest = maxOf(loudest, 10.0 * kotlin.math.log10(sum / read / (32768.0 * 32768.0) + 1e-12))
                    }
                }
                probe.stop()
            }.onFailure { Log.i(TAG, "voiceprobe source=$source read fails ${it.reason()}") }
            probe.release()
            Log.i(TAG, "voiceprobe source=$source loudest=$loudest")
        }
        val record = runCatching {
            android.media.AudioRecord.Builder()
                .setContext(shellContext())
                .setAudioSource(android.media.MediaRecorder.AudioSource.VOICE_UPLINK)
                .setAudioFormat(
                    android.media.AudioFormat.Builder()
                        .setSampleRate(VOICE_RATE)
                        .setChannelMask(android.media.AudioFormat.CHANNEL_IN_MONO)
                        .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(VOICE_WINDOW * 8)
                .build()
        }.getOrElse {
            Log.w(TAG, "voice capture: ${it.reason()}")
            return
        }
        val samples = ShortArray(VOICE_WINDOW)
        var lastLog = 0L
        Log.i(TAG, "voiceprobe start state=${record.state}")
        try {
            record.startRecording()
            while (isListening) {
                val read = record.read(samples, 0, samples.size)
                if (read <= 0) break
                var sum = 0.0
                for (index in 0 until read) sum += samples[index].toDouble() * samples[index]
                val decibels = 10.0 * kotlin.math.log10(sum / read / (32768.0 * 32768.0) + 1e-12)
                if (System.nanoTime() / 500_000_000L != lastLog) { lastLog = System.nanoTime() / 500_000_000L; Log.i(TAG, "voiceprobe read=$read db=$decibels") }
                voice = ((decibels - VOICE_FLOOR) / (VOICE_CEILING - VOICE_FLOOR)).toFloat().coerceIn(0f, 1f)
            }
        } catch (error: Throwable) {
            Log.w(TAG, "voice capture: ${error.reason()}")
        } finally {
            voice = 0f
            runCatching { record.stop() }
            record.release()
        }
    }

    private fun shellContext(): android.content.Context {
        val base = hostContext ?: Class.forName("android.app.ActivityThread").let { thread ->
            val current = thread.getMethod("currentActivityThread").invoke(null) ?: thread.getMethod("systemMain").invoke(null)
            thread.getMethod("getSystemContext").invoke(current) as android.content.Context
        }
        return object : android.content.ContextWrapper(base) {
            override fun getPackageName() = SHELL_PACKAGE
            override fun getOpPackageName() = SHELL_PACKAGE
            override fun getAttributionSource(): android.content.AttributionSource =
                android.content.AttributionSource.Builder(android.os.Process.myUid()).setPackageName(SHELL_PACKAGE).build()
        }
    }

    override fun execute(command: String): String {
        val process = ProcessBuilder("sh", "-c", command)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use(BufferedReader::readText)
        process.waitFor()
        return output
    }

    // One UI's own ISemWifiManager call keeps the Wi-Fi station up, but it answered shell with a refusal nobody could see, so the button did nothing; the AOSP tethering service, which shell holds TETHER_PRIVILEGED for, is the fallback, and whatever both refused is handed back for the Debug screen.
    override fun setHotspot(isOn: Boolean): String {
        val refusals = mutableListOf<String>()
        if (setSemHotspot(isOn, refusals)) return ""
        if (setTethering(isOn, refusals)) return ""
        refusals.forEach { Log.w(TAG, it) }
        return refusals.joinToString("\n")
    }

    private fun setSemHotspot(isOn: Boolean, refusals: MutableList<String>): Boolean {
        val candidates = runCatching {
            semWifiManager.javaClass.methods.filter { it.name == "setWifiApEnabled" }
        }.getOrElse {
            refusals += "sem_wifi: ${it.reason()}"
            return false
        }
        if (candidates.isEmpty()) refusals += "sem_wifi has no setWifiApEnabled"
        for (method in candidates) {
            val arguments = method.parameterTypes.map<Class<*>, Any?> { type ->
                when (type) {
                    Boolean::class.javaPrimitiveType -> isOn
                    String::class.java -> SHELL_PACKAGE
                    else -> null
                }
            }
            val signature = method.parameterTypes.joinToString { it.simpleName }
            val answer = runCatching { method.invoke(semWifiManager, *arguments.toTypedArray()) }
            if (answer.isFailure) {
                refusals += "sem setWifiApEnabled($signature): ${answer.exceptionOrNull()!!.reason()}"
                continue
            }
            if (answer.getOrNull() == false) {
                refusals += "sem setWifiApEnabled($signature) answered false"
                continue
            }
            if (reachesApState(isOn)) return true
            refusals += "sem setWifiApEnabled($signature) returned but the hotspot never moved"
        }
        return false
    }

    private fun setTethering(isOn: Boolean, refusals: MutableList<String>): Boolean {
        val answer = java.util.concurrent.LinkedBlockingQueue<Int>()
        val listener = object : android.os.Binder() {
            override fun onTransact(code: Int, data: android.os.Parcel, reply: android.os.Parcel?, flags: Int): Boolean {
                if (code != android.os.IBinder.FIRST_CALL_TRANSACTION) return super.onTransact(code, data, reply, flags)
                data.enforceInterface(RESULT_LISTENER)
                answer.offer(data.readInt())
                return true
            }
        }
        val result = runCatching {
            val connector = Class.forName("android.net.ITetheringConnector\$Stub")
                .getMethod("asInterface", android.os.IBinder::class.java)
                .invoke(null, SystemServiceHelper.getSystemService(TETHERING_SERVICE))!!
            val proxy = Class.forName("$RESULT_LISTENER\$Stub")
                .getMethod("asInterface", android.os.IBinder::class.java)
                .invoke(null, listener)
            val name = if (isOn) "startTethering" else "stopTethering"
            val methods = connector.javaClass.methods.filter { it.name == name }
                .sortedBy { method -> method.parameterTypes.count { it.name.contains("TetheringRequest") } }
            var code: Int? = null
            for (method in methods) {
                var strings = 0
                val arguments = method.parameterTypes.map { type ->
                    when {
                        type == Int::class.javaPrimitiveType -> TETHERING_WIFI
                        type == Boolean::class.javaPrimitiveType -> false
                        type == String::class.java -> if (strings++ == 0) SHELL_PACKAGE else null
                        type.name.endsWith("IIntResultListener") -> proxy
                        type.name.contains("TetheringRequest") -> tetheringRequest(type)
                        else -> null
                    }
                }
                val signature = method.parameterTypes.joinToString { it.simpleName }
                val call = runCatching { method.invoke(connector, *arguments.toTypedArray()) }
                if (call.isFailure) {
                    refusals += "$name($signature): ${call.exceptionOrNull()!!.reason()}"
                    continue
                }
                code = answer.poll(TETHERING_WAIT_SECONDS, java.util.concurrent.TimeUnit.SECONDS)
                if (code == 0) break
                refusals += "$name($signature) answered " + (code ?: "nothing")
            }
            code
        }
        val code = result.getOrElse {
            refusals += "tethering: ${it.reason()}"
            return false
        }
        return code == 0
    }

    // One UI 9 answers shell's setWifiApEnabled with a plain return and leaves the hotspot where it was, and a void return was read as success, so the tethering fallback that does work was never reached; the AP state is what says whether it moved.
    private fun reachesApState(isOn: Boolean): Boolean {
        val wanted = if (isOn) setOf(WIFI_AP_ENABLING, WIFI_AP_ENABLED) else setOf(WIFI_AP_DISABLING, WIFI_AP_DISABLED)
        val deadline = System.currentTimeMillis() + AP_STATE_WAIT_MILLISECONDS
        while (System.currentTimeMillis() < deadline) {
            val state = runCatching { wifiManager.javaClass.getMethod("getWifiApEnabledState").invoke(wifiManager) as Int }
                .getOrElse { return true }
            if (state in wanted) return true
            Thread.sleep(AP_STATE_POLL_MILLISECONDS)
        }
        return false
    }

    private val wifiManager: Any by lazy {
        Class.forName("android.net.wifi.IWifiManager\$Stub")
            .getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, SystemServiceHelper.getSystemService(WIFI_SERVICE))
    }

    // Android 16 takes the TetheringRequest itself where older releases took its parcel, so the parameter's own type says which one is wanted.
    private fun tetheringRequest(type: Class<*>): Any {
        val request = Class.forName("android.net.TetheringManager\$TetheringRequest\$Builder")
            .getConstructor(Int::class.javaPrimitiveType)
            .newInstance(TETHERING_WIFI)
            .let { it.javaClass.getMethod("build").invoke(it)!! }
        if (type.isInstance(request)) return request
        return request.javaClass.getMethod("getParcel").invoke(request)!!
    }

    private fun Throwable.reason(): String {
        val cause = (this as? java.lang.reflect.InvocationTargetException)?.targetException ?: this
        return cause.javaClass.simpleName + (cause.message?.let { ": $it" } ?: "")
    }

    private val semWifiManager: Any by lazy {
        Class.forName("com.samsung.android.wifi.ISemWifiManager\$Stub")
            .getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, SystemServiceHelper.getSystemService(SEM_WIFI_SERVICE))
    }

    /* A brightness written to settings is not applied, it is glided to: One UI ramps the panel towards it at `rampSpeed` 0.7 of the range a second, so a drag across the bar trailed the finger by a second however fast the writes landed. A temporary brightness is what SystemUI's own slider sends while it is being dragged, and the display applies it with no ramp; the final one is written once on the lift, which is what persists it and clears the temporary. Both need CONTROL_DISPLAY_BRIGHTNESS, which shell holds and this app cannot. */
    override fun setBrightness(brightness: Float, isFinal: Boolean): Boolean = runCatching {
        val method = if (isFinal) persistBrightness else temporaryBrightness
        method.invoke(displayManager, DEFAULT_DISPLAY, brightness)
        true
    }.getOrDefault(false)

    // Looked up once: the drag calls this at the display's rate, and a class lookup and two method lookups per frame is reflection standing between the finger and the panel.
    private val displayManager: Any by lazy {
        Class.forName("android.hardware.display.IDisplayManager\$Stub")
            .getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, SystemServiceHelper.getSystemService(DISPLAY_SERVICE))
    }
    private val temporaryBrightness by lazy { brightnessMethod("setTemporaryBrightness") }
    private val persistBrightness by lazy { brightnessMethod("setBrightness") }

    private fun brightnessMethod(name: String) = displayManager.javaClass
        .getMethod(name, Int::class.javaPrimitiveType, Float::class.javaPrimitiveType)

    /* Samsung's call chip beside the clock has no setting and shows for any ongoing call notification; the status bar's own ongoing-call disable flag hides it, which needs STATUS_BAR, and holds for as long as this process keeps the token alive. */
    private val callChipToken = android.os.Binder()

    override fun hideCallChip() {
        val statusBar = Class.forName("com.android.internal.statusbar.IStatusBarService\$Stub")
            .getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, SystemServiceHelper.getSystemService(STATUS_BAR_SERVICE))!!
        statusBar.javaClass.getMethod("disable", Int::class.javaPrimitiveType, android.os.IBinder::class.java, String::class.java)
            .invoke(statusBar, DISABLE_ONGOING_CALL_CHIP, callChipToken, SHELL_PACKAGE)
    }

    private companion object {
        const val STATUS_BAR_SERVICE = "statusbar"
        const val DISABLE_ONGOING_CALL_CHIP = 0x04000000
        const val DISPLAY_SERVICE = "display"
        const val DEFAULT_DISPLAY = 0
        const val SEM_WIFI_SERVICE = "sem_wifi"
        const val SHELL_PACKAGE = "com.android.shell"
        const val TETHERING_SERVICE = "tethering"
        const val TETHERING_WIFI = 0
        const val TETHERING_WAIT_SECONDS = 5L
        const val WIFI_SERVICE = "wifi"
        const val WIFI_AP_DISABLING = 10
        const val WIFI_AP_DISABLED = 11
        const val WIFI_AP_ENABLING = 12
        const val WIFI_AP_ENABLED = 13
        const val AP_STATE_WAIT_MILLISECONDS = 2500L
        const val AP_STATE_POLL_MILLISECONDS = 100L
        const val RESULT_LISTENER = "android.net.IIntResultListener"
        const val TAG = "IslandBubble"
        const val VOICE_RATE = 16000
        const val VOICE_WINDOW = 512
        const val VOICE_FLOOR = -52.0
        const val VOICE_CEILING = -14.0
    }
}
