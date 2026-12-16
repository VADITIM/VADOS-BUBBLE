package com.v.island

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import org.json.JSONObject













object SystemToggles {

    



    private const val QUICK_SHARE_VISIBILITY = "mcf_quick_share_visibility"

    private const val NETWORK_TYPES_READ = "cmd phone get-allowed-network-types-for-users"
    private const val NETWORK_TYPES_WRITE = "cmd phone set-allowed-network-types-for-users"

    // Mirrors TelephonyManager's NETWORK_TYPE_ numbers: each name `cmd phone` prints stands for the bit 1 shl (number - 1).
    private val NETWORK_TYPE_NUMBERS = mapOf(
        "GPRS" to 1, "EDGE" to 2, "UMTS" to 3, "CDMA" to 4, "EVDO_0" to 5, "EVDO_A" to 6, "1xRTT" to 7, "HSDPA" to 8, "HSUPA" to 9, "HSPA" to 10,
        "IDEN" to 11, "EVDO_B" to 12, "LTE" to 13, "EHRPD" to 14, "HSPA+" to 15, "GSM" to 16, "TD_SCDMA" to 17, "IWLAN" to 18, "LTE_CA" to 19, "NR" to 20,
    )
    private val NETWORK_GENERATIONS = mapOf(
        "5g" to setOf("NR"),
        "3g" to setOf("UMTS", "HSDPA", "HSUPA", "HSPA", "HSPA+", "TD_SCDMA", "EVDO_0", "EVDO_A", "EVDO_B", "EHRPD"),
        "2g" to setOf("GSM", "GPRS", "EDGE", "CDMA", "1xRTT"),
    )

    private fun networkTypesOf(line: String): Set<String> = line.split('|').map(String::trim).filter(String::isNotEmpty).toSet()

    private fun bitsOf(names: Set<String>): Long = names.fold(0L) { bits, name -> NETWORK_TYPE_NUMBERS[name]?.let { bits or (1L shl (it - 1)) } ?: bits }

    private fun setGeneration(name: String, isOn: Boolean): Boolean {
        val allowed = networkTypesOf(ShizukuShell.run(NETWORK_TYPES_READ)?.trim() ?: return false)
        val generation = bitsOf(NETWORK_GENERATIONS.getValue(name))
        val current = bitsOf(allowed)
        val next = if (isOn) current or generation else current and generation.inv()
        if (next == 0L) return false
        return ShizukuShell.run("$NETWORK_TYPES_WRITE ${next.toString(2)}") != null
    }

    private const val READ_ALL =
        "settings get global wifi_on;" +
            "settings get global bluetooth_on;" +
            "svc usb getFunctions;" +
            "settings get global zen_mode;" +
            "settings get secure reduce_bright_colors_activated;" +
            "settings get system accelerometer_rotation;" +
            "settings get global low_power;" +
            "settings get global mobile_data;" +
            "settings get system screen_brightness;" +
            "settings get global airplane_mode_on;" +
            
            
            "settings get secure location_mode;" +
            
            
            "settings get system blue_light_filter;" +
            "settings get global $QUICK_SHARE_VISIBILITY;" +
            "settings get secure ui_night_mode;" +
            "settings get system aod_mode;" +
            "cmd netpolicy get restrict-background;" +
            "$NETWORK_TYPES_READ"

    





    private val brightnessMax: Int by lazy {
        val resources = android.content.res.Resources.getSystem()
        val id = resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        if (id == 0) 0 else runCatching { resources.getInteger(id) }.getOrDefault(0)
    }

    /* The bar read and wrote the media stream's 15 public steps, and One UI's own slider moves on the 150 fine steps under them, so one step of the bar was ten of the phone's; both sides now use the fine scale, which only Samsung's AudioManager reaches. */
    private val getFineVolume by lazy { AudioManager::class.java.getMethod("semGetFineVolume", Int::class.javaPrimitiveType) }
    private val setFineVolume by lazy {
        AudioManager::class.java.getMethod("semSetFineVolume", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
    }

    private fun fineVolumeTop(audio: AudioManager) = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * FINE_STEPS_PER_STEP

    private fun readVolume(answer: JSONObject) {
        val audio = host?.getSystemService(AudioManager::class.java) ?: return
        runCatching {
            val top = fineVolumeTop(audio)
            if (top > 0) answer.put("volume", (getFineVolume.invoke(audio, AudioManager.STREAM_MUSIC) as Int) * 100f / top)
        }
    }

    /* The call bar is read before the shell is, and outside its early return: a phone with Shizuku asleep still knows it is in a call, and the one control the call is about must not be the one that goes missing. */
    private fun readCall(answer: JSONObject) {
        val audio = host?.getSystemService(AudioManager::class.java) ?: return
        val isConnected = audio.mode == AudioManager.MODE_IN_CALL ||
            audio.mode == AudioManager.MODE_IN_COMMUNICATION
        answer.put("call", isConnected)
        if (!isConnected) return
        callVolumeTop = audio.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
        if (callVolumeTop <= 0) return
        answer.put(
            "callVolume",
            audio.getStreamVolume(AudioManager.STREAM_VOICE_CALL) * 100 / callVolumeTop
        )
    }

    fun read(): JSONObject {
        val answer = JSONObject()
        readCall(answer)
        readVolume(answer)
        host?.let { answer.put("nfc", android.nfc.NfcAdapter.getDefaultAdapter(it)?.isEnabled == true) }
        host?.getSystemService(AudioManager::class.java)?.let { answer.put("sound", it.ringerMode == AudioManager.RINGER_MODE_NORMAL) }
        
        
        val lines = ShizukuShell.run(READ_ALL)?.lines() ?: return answer
        fun line(index: Int) = lines.getOrNull(index)?.trim().orEmpty()
        answer.put("wifi", line(0) == "1")
        answer.put("bluetooth", line(1) == "1")
        answer.put("usb", line(2).contains("mtp"))
        
        
        answer.put("modus", line(3).toIntOrNull()?.let { it != 0 } ?: false)
        answer.put("dim", line(4) == "1")
        answer.put("rotate", line(5) == "1")
        answer.put("saver", line(6) == "1")
        answer.put("mobile", line(7) == "1")
        answer.put("mic", MicrophoneAccess.read() == MicrophoneAccess.ALLOWED)
        answer.put("plane", line(9) == "1")
        
        
        answer.put("gps", line(10).toIntOrNull()?.let { it != 0 } ?: false)
        
        
        
        
        
        
        val brightness = line(8).toIntOrNull() ?: -1
        if (brightness >= 0 && brightnessMax > 0) {
            answer.put("brightness", brightness * 100 / brightnessMax)
        }
        answer.put("augenkomfort", line(11) == "1")
        answer.put("quickshare", line(12).toIntOrNull()?.let { it != 0 } ?: false)
        answer.put("dnd", line(3).toIntOrNull()?.let { it != 0 } ?: false)
        answer.put("dark", line(13) == "2")
        answer.put("aod", line(14) == "1")
        answer.put("datasaver", line(15).endsWith("enabled") && !line(15).endsWith("disabled"))
        val allowed = networkTypesOf(line(16))
        if (allowed.isNotEmpty()) NETWORK_GENERATIONS.forEach { (generation, types) -> answer.put(generation, types.any { it in allowed }) }
        
        
        
        return answer
    }

    






    fun setLevel(name: String, percent: Float, isFinal: Boolean): Boolean {
        val share = percent.coerceIn(0f, 100f)
        // A level used to be written with `settings put` and `cmd media_session`, and each of those forks a shell and then a whole app_process to run one Java command — a fifth of a second per frame, which is why a drag arrived as a series of late jumps however tightly the calls were queued. Both are one in-process call away, so the shell is now only the fallback for a phone that has not handed over WRITE_SETTINGS.
        val context = host ?: return false
        return when (name) {
            "brightness" -> {
                if (brightnessMax <= 0) return false
                val level = (share * brightnessMax / 100f).toInt().coerceAtLeast(1)
                if (isFinal) isTemporaryBrightnessLive = false
                // The mode is read once per drag rather than per frame: once the first temporary frame has landed the drag can only have flipped it to manual, never back.
                if (!isFinal && (isTemporaryBrightnessLive || isManualBrightness(context)) &&
                    ShizukuShell.setBrightness(share / 100f, false)
                ) {
                    isTemporaryBrightnessLive = true
                    return true
                }
                if (!Settings.System.canWrite(context)) {
                    ShizukuShell.run(
                        "settings put system screen_brightness_mode 0;" +
                            "settings put system screen_brightness $level"
                    ) != null
                } else runCatching {
                    if (Settings.System.getInt(
                            context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0
                        ) != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    ) {
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        )
                    }
                    Settings.System.putInt(
                        context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, level
                    )
                }.isSuccess
            }
            // Mirrors the `callVolume` level in pill.html and status.js. OneUI gives the side buttons to the call stream for as long as a call stands and leaves the quick-settings bar on media, so this is the one the panel cannot otherwise reach.
            "callVolume" -> runCatching {
                val audio = context.getSystemService(AudioManager::class.java)
                callVolumeTop = audio.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
                val top = callVolumeTop.takeIf { it > 0 } ?: return false
                audio.setStreamVolume(AudioManager.STREAM_VOICE_CALL, (share * top / 100f).toInt(), 0)
            }.isSuccess
            "volume" -> runCatching {
                val audio = context.getSystemService(AudioManager::class.java)
                val top = fineVolumeTop(audio).takeIf { it > 0 } ?: return false
                setFineVolume.invoke(audio, AudioManager.STREAM_MUSIC, fineVolumeIndex(share, top), 0)
            }.isSuccess
            else -> false
        }
    }

    private var host: Context? = null

    var hotspotRefusal = ""
        private set

    private var isTemporaryBrightnessLive = false

    // A temporary brightness is ignored under auto brightness, so the first frame of a drag still goes through settings and flips the mode, and the frames after it are temporary.
    private fun isManualBrightness(context: Context) = Settings.System.getInt(
        context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0
    ) == Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL

    // WRITE_SETTINGS is an app op rather than a permission a grant dialog can hand over, so Shizuku sets it once instead of sending the user to the Settings app for it — and it has to wait for the shell to actually connect, which is a callback and not the return of bind().
    fun attach(context: Context) {
        host = context.applicationContext
        ShizukuShell.onReady {
            val app = host ?: return@onReady
            if (Settings.System.canWrite(app)) return@onReady
            ShizukuShell.run("appops set ${app.packageName} WRITE_SETTINGS allow")
        }
    }

    /* The share was floored onto the stream's steps, and the knee gives the bottom of the bar such small shares that the lowest tenth of a visible fill already landed on step 0 and muted; any fill now rounds up to at least the quietest step. */
    private fun fineVolumeIndex(share: Float, top: Int) = kotlin.math.ceil(share * top / 100f).toInt()

    /* dumpsys audio lists the media stream as 15 steps over 150 fine ones on every output of this phone. */
    private const val FINE_STEPS_PER_STEP = 10

    private var callVolumeTop = 0

    // One UI's motion smoothness: 0 is Standard, which holds the panel at 60Hz.
    private const val REFRESH_MODE = "refresh_rate_mode"
    private const val REFRESH_STANDARD = 0

    // Extra dim waited on a forked shell, and behind whatever read was already on the toggle queue, which is most of a second before the screen changed; the app holds WRITE_SECURE_SETTINGS, so it is one binder call written straight from the tap.
    fun setDirect(name: String, isOn: Boolean): Boolean {
        val context = host ?: return false
        val resolver = context.contentResolver
        val one = if (isOn) 1 else 0
        return runCatching {
            when (name) {
                "dim" -> Settings.Secure.putInt(resolver, "reduce_bright_colors_activated", one)
                "sound" -> {
                    context.getSystemService(AudioManager::class.java).ringerMode = if (isOn) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_VIBRATE
                    true
                }
                "saver" -> {
                    holdRefreshRate(context, isOn)
                    Settings.Global.putInt(resolver, "low_power", one)
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun holdRefreshRate(context: Context, isSaving: Boolean) {
        val resolver = context.contentResolver
        val preferences = Preferences.of(context)
        if (isSaving) {
            val mode = Settings.Secure.getInt(resolver, REFRESH_MODE, REFRESH_STANDARD)
            if (mode == REFRESH_STANDARD) return
            preferences.edit().putInt(Preferences.REFRESH_BEFORE_SAVER, mode).apply()
            Settings.Secure.putInt(resolver, REFRESH_MODE, REFRESH_STANDARD)
            return
        }
        if (!preferences.contains(Preferences.REFRESH_BEFORE_SAVER)) return
        Settings.Secure.putInt(resolver, REFRESH_MODE, preferences.getInt(Preferences.REFRESH_BEFORE_SAVER, REFRESH_STANDARD))
        preferences.edit().remove(Preferences.REFRESH_BEFORE_SAVER).apply()
    }

    private fun quickShareVisibility(isOn: Boolean): Int {
        val preferences = host?.let(Preferences::of) ?: return if (isOn) 1 else 0
        if (isOn) return preferences.getInt(Preferences.QUICK_SHARE_BEFORE_OFF, 1)
        val current = ShizukuShell.run("settings get global $QUICK_SHARE_VISIBILITY")?.trim()?.toIntOrNull() ?: 0
        if (current != 0) preferences.edit().putInt(Preferences.QUICK_SHARE_BEFORE_OFF, current).apply()
        return 0
    }

    fun set(name: String, isOn: Boolean): Boolean {
        val one = if (isOn) "1" else "0"
        val command = when (name) {
            "wifi" -> "svc wifi " + if (isOn) "enable" else "disable"
            "bluetooth" -> "svc bluetooth " + if (isOn) "enable" else "disable"
            
            "usb" -> {
                val usb = "svc usb setFunctions " + if (isOn) "mtp" else ""
                return (ShizukuShell.run(usb) ?: WirelessAdb.run(usb)) != null
            }
            "mobile" -> "svc data " + if (isOn) "enable" else "disable"
            "5g", "3g", "2g" -> return setGeneration(name, isOn)
            // `set_dnd on` is total silence on the manual rule, which neither ends a Samsung mode that is running nor brings back the one last used — both of those belong to the Routines app and its permissions are signature-only. Its Modes tile does exactly that on a tap: stops the running mode, or restarts the most recent one.
            "modus" -> "cmd statusbar click-tile " +
                "com.samsung.android.app.routines/com.samsung.android.app.routines.LifestyleModeTile"
            "dim" -> "settings put secure reduce_bright_colors_activated $one"
            "rotate" -> "settings put system accelerometer_rotation $one"
            "saver" -> "settings put global low_power $one"
            "augenkomfort" -> "settings put system blue_light_filter $one"
            
            
            
            
            
            "plane" -> "cmd connectivity airplane-mode " + if (isOn) "enable" else "disable"
            "gps" -> "cmd location set-location-enabled " + if (isOn) "true" else "false"
            
            
            
            
            "hotspot" -> {
                hotspotRefusal = ShizukuShell.setHotspot(isOn)
                return hotspotRefusal.isEmpty()
            }
            
            
            // The recorder tile was addressed as smartcapture.screenrecorder.ScreenRecorderTileService, a class this build does not have, and `cmd statusbar click-tile` answers an unknown component with silence and a zero exit — so the button did nothing while reporting success. The component One UI 8 registers is the one `settings get secure sysui_qs_tiles` lists.
            "recording" -> "cmd statusbar click-tile " +
                "com.samsung.android.app.smartcapture/" +
                "com.samsung.android.app.screenrecorder.view.RecordScreenTile"
            "mic" -> return MicrophoneAccess.set(isOn)
            "nfc" -> "svc nfc " + if (isOn) "enable" else "disable"
            "quickshare" -> "settings put global $QUICK_SHARE_VISIBILITY " + quickShareVisibility(isOn)
            "dnd" -> "cmd notification set_dnd " + if (isOn) "on" else "off"
            "dark" -> "cmd uimode night " + if (isOn) "yes" else "no"
            "aod" -> "settings put system aod_mode $one"
            "datasaver" -> "cmd netpolicy set restrict-background " + if (isOn) "true" else "false"
            else -> return false
        }
        return ShizukuShell.run(command) != null
    }
}
