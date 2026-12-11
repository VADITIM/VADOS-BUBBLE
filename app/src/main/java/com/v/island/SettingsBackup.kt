package com.v.island

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import com.v.island.home.HomeState
import com.v.island.home.HomeStore
import com.v.island.keyboard.Prediction
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

object SettingsBackup {
    /* Only the settings, tuning and home layout were kept, so a reinstall still lost the keyboard's room, the launcher's usage order, the last song and the clipboard; every store the app writes is kept. */
    private val STORES = listOf("island", "tuning", HomeStore.STORE, HomeState.KEYBOARD_STORE, "home_usage", "lastSong", "clipboard")
    private const val MARK_STORE = "backup"
    private const val IS_CHECKED = "isChecked"
    private const val IS_SEEDED = "isSeeded"
    private const val SETTINGS_FILE = "settings.json"
    private const val CLIPS = "clips"
    private const val WRITE_DELAY = 1500L
    private const val SAVED_STORES = "stores"
    private const val SAVED_LEARNED = "learned"
    private const val SAVED_CLIPS = "clips"

    private val FIRST_SETTINGS = mapOf(
        Preferences.WAKE_TO_LOCK to 1,
        Preferences.KEYBOARD_AUTO_CAPITALISE to 0,
        Preferences.KEYBOARD_VIBRATION to 2,
        Preferences.KEYBOARD_VIBRATION_SPACE to 10,
        Preferences.KEYBOARD_VIBRATION_SPACE_STRENGTH to 12,
        Preferences.KEYBOARD_VIBRATION_FUNCTION to 6,
        Preferences.KEYBOARD_VIBRATION_SWIPE to 9,
        Preferences.KEYBOARD_VIBRATION_SWIPE_STRENGTH to 25,
        Preferences.KEYBOARD_VIBRATION_TWO_FINGERS to 7,
        Preferences.KEYBOARD_KEY_HEIGHT to 38,
        Preferences.KEYBOARD_SHIFT_WIDTH to 13,
        Preferences.KEYBOARD_BACKSPACE_WIDTH to 15,
        Preferences.KEYBOARD_SPACE_WIDTH to 54,
        Preferences.KEYBOARD_SWITCH_WIDTH to 13,
        Preferences.KEYBOARD_TRANSPARENCY to 20,
    )
    private val FIRST_SHORTCUTS = mapOf("wis" to "wishing the best", "inr" to "in reverse", "ine" to "in reverse")

    private val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Dynamic Bubble")
    private val handler = Handler(Looper.getMainLooper())
    private val stores = mutableListOf<SharedPreferences>()
    private val onChange = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> schedule() }
    private val writeLater = Runnable { write() }
    private var filesWatch: FileObserver? = null
    private var isWatching = false
    private lateinit var context: Context

    /* The backup was only looked at once, from the app's start, so an install whose all-files access was granted after it started never restored or seeded anything until a reboot; it is looked at again from every screen and service that starts, and a restore that lands in a running app restarts it so nothing keeps the old values. */
    fun attach(applicationContext: Context, isStarting: Boolean = false) {
        context = applicationContext
        val mark = context.getSharedPreferences(MARK_STORE, Context.MODE_PRIVATE)
        if (!Environment.isExternalStorageManager()) {
            seedFirstSettings(mark)
            return
        }
        if (isWatching) return
        if (!mark.getBoolean(IS_CHECKED, false)) {
            /* A backup that could not be read was taken for no backup, marked as looked at and then written over with the fresh install's defaults, so a reinstall lost it for good; an unreadable backup is left alone and looked at again on the next start. */
            val isRestored = restore() ?: return
            mark.edit().putBoolean(IS_CHECKED, true).putBoolean(IS_SEEDED, mark.getBoolean(IS_SEEDED, false) || isRestored).commit()
            if (isRestored && !isStarting) {
                android.os.Process.killProcess(android.os.Process.myPid())
                return
            }
        }
        seedFirstSettings(mark)
        isWatching = true
        STORES.forEach { name -> stores += context.getSharedPreferences(name, Context.MODE_PRIVATE).apply { registerOnSharedPreferenceChangeListener(onChange) } }
        val clips = File(context.filesDir, CLIPS).apply { mkdirs() }
        filesWatch = object : FileObserver(listOf(context.filesDir, clips), CLOSE_WRITE or DELETE or MOVED_TO) {
            override fun onEvent(event: Int, path: String?) {
                if (path != null && !path.endsWith(".writing")) handler.post { schedule() }
            }
        }.apply { startWatching() }
        schedule()
    }

    private fun schedule() {
        handler.removeCallbacks(writeLater)
        handler.postDelayed(writeLater, WRITE_DELAY)
    }

    private fun write() {
        val settings = JSONObject()
        STORES.forEach { name -> settings.put(name, encode(context.getSharedPreferences(name, Context.MODE_PRIVATE).all)) }
        val learned = File(context.filesDir, Prediction.LEARNED_FILE)
        val clips = File(context.filesDir, CLIPS)
        thread(name = "settings-backup") {
            /* A write that failed threw on its own thread and took the whole app down, and nothing said why the backup stayed empty; a failure is logged and the app keeps running. */
            runCatching {
                folder.mkdirs()
                replace(File(folder, SETTINGS_FILE), settings.toString())
                val learnedCopy = File(folder, Prediction.LEARNED_FILE)
                if (learned.exists()) replace(learnedCopy, learned.readText()) else learnedCopy.delete()
                mirror(clips, File(folder, CLIPS))
            }.onFailure { android.util.Log.e("IslandBubble", "backup: write failed in $folder", it) }
        }
    }

    private fun mirror(from: File, to: File) {
        to.mkdirs()
        val names = from.list().orEmpty().toSet()
        to.listFiles().orEmpty().filter { it.name !in names }.forEach { it.delete() }
        from.listFiles().orEmpty().filter { it.isFile }.forEach { file ->
            val copy = File(to, file.name)
            if (!copy.exists() || copy.length() != file.length()) runCatching { file.copyTo(copy, overwrite = true) }
        }
    }

    private fun replace(file: File, text: String) {
        val written = File(file.parentFile, file.name + ".writing")
        written.writeText(text)
        /* A rename onto a file the uninstalled build had made can be refused, which left the old backup standing and every later change unsaved; a refused rename deletes the old file and tries again. */
        if (written.renameTo(file)) return
        file.delete()
        check(written.renameTo(file)) { "rename refused onto $file" }
    }

    private fun restore(): Boolean? {
        val file = File(folder, SETTINGS_FILE)
        if (!file.exists() && folder.list().isNullOrEmpty()) {
            android.util.Log.i("IslandBubble", "backup: nothing to restore in $folder")
            return false
        }
        val settings = runCatching { JSONObject(file.readText()) }.onFailure { android.util.Log.e("IslandBubble", "backup: unreadable $file", it) }.getOrNull() ?: return null
        applyStores(settings)
        val learnedCopy = File(folder, Prediction.LEARNED_FILE)
        if (learnedCopy.exists()) learnedCopy.copyTo(File(context.filesDir, Prediction.LEARNED_FILE), overwrite = true)
        val clipsCopy = File(folder, CLIPS)
        if (clipsCopy.isDirectory) mirror(clipsCopy, File(context.filesDir, CLIPS))
        android.util.Log.i("IslandBubble", "backup: restored ${settings.length()} stores from $file")
        return true
    }

    private fun applyStores(settings: JSONObject) {
        STORES.forEach { name ->
            val values = settings.optJSONObject(name) ?: return@forEach
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            values.keys().forEach { key -> decode(editor, key, values.getJSONObject(key)) }
            editor.commit()
        }
    }

    /* The backup in Documents needs all-files access and is restored only by itself, so there was no way to save the settings on demand or carry them in from a file; a saved file holds every store, the learned words and the clipboard's images, and opening it replaces them all and restarts the app. */
    fun exportTo(applicationContext: Context, target: android.net.Uri) {
        context = applicationContext
        val clips = JSONObject()
        File(context.filesDir, CLIPS).listFiles().orEmpty().filter { it.isFile }.forEach { clips.put(it.name, android.util.Base64.encodeToString(it.readBytes(), android.util.Base64.NO_WRAP)) }
        val learned = File(context.filesDir, Prediction.LEARNED_FILE)
        val saved = JSONObject()
            .put(SAVED_STORES, JSONObject().apply { STORES.forEach { name -> put(name, encode(context.getSharedPreferences(name, Context.MODE_PRIVATE).all)) } })
            .put(SAVED_CLIPS, clips)
        if (learned.exists()) saved.put(SAVED_LEARNED, learned.readText())
        context.contentResolver.openOutputStream(target, "wt")!!.use { it.write(saved.toString().toByteArray()) }
        android.util.Log.i("IslandBubble", "backup: saved to $target")
    }

    fun importFrom(applicationContext: Context, source: android.net.Uri) {
        context = applicationContext
        val saved = JSONObject(context.contentResolver.openInputStream(source)!!.use { it.readBytes().decodeToString() })
        applyStores(saved.getJSONObject(SAVED_STORES))
        saved.optString(SAVED_LEARNED).takeIf { it.isNotEmpty() }?.let { File(context.filesDir, Prediction.LEARNED_FILE).writeText(it) }
        val clips = File(context.filesDir, CLIPS).apply { mkdirs() }
        saved.optJSONObject(SAVED_CLIPS)?.let { images ->
            clips.listFiles().orEmpty().forEach { it.delete() }
            images.keys().forEach { name -> File(clips, name).writeBytes(android.util.Base64.decode(images.getString(name), android.util.Base64.NO_WRAP)) }
        }
        context.getSharedPreferences(MARK_STORE, Context.MODE_PRIVATE).edit().putBoolean(IS_CHECKED, true).putBoolean(IS_SEEDED, true).commit()
        android.util.Log.i("IslandBubble", "backup: imported from $source")
    }

    /* The settings set until 0.26 were only carried in when all-files access was already granted at the app's first start and only into keys never stored, so on a fresh install they were never applied; they are applied once on any first start, over anything still at its default. */
    private fun seedFirstSettings(mark: SharedPreferences) {
        if (mark.getBoolean(IS_SEEDED, false)) return
        val island = Preferences.of(context)
        val editor = island.edit()
        FIRST_SETTINGS.forEach { (key, value) -> if (Preferences.get(island, key) == Preferences.defaults[key]) editor.putInt(key, value) }
        val shortcuts = Preferences.keyboardShortcuts(island)
        editor.putString(Preferences.KEYBOARD_SHORTCUTS, JSONObject((FIRST_SHORTCUTS + shortcuts) as Map<*, *>).toString())
        editor.commit()
        mark.edit().putBoolean(IS_SEEDED, true).commit()
    }

    private fun encode(values: Map<String, *>) = JSONObject().apply {
        values.forEach { (key, value) ->
            val entry = when (value) {
                is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                is Int -> JSONObject().put("type", "int").put("value", value)
                is Long -> JSONObject().put("type", "long").put("value", value)
                is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
                is String -> JSONObject().put("type", "string").put("value", value)
                is Set<*> -> JSONObject().put("type", "set").put("value", JSONArray(value.toList()))
                else -> null
            }
            if (entry != null) put(key, entry)
        }
    }

    private fun decode(editor: SharedPreferences.Editor, key: String, entry: JSONObject) {
        when (entry.optString("type")) {
            "boolean" -> editor.putBoolean(key, entry.getBoolean("value"))
            "int" -> editor.putInt(key, entry.getInt("value"))
            "long" -> editor.putLong(key, entry.getLong("value"))
            "float" -> editor.putFloat(key, entry.getDouble("value").toFloat())
            "string" -> editor.putString(key, entry.getString("value"))
            "set" -> entry.getJSONArray("value").let { array -> editor.putStringSet(key, (0 until array.length()).map { array.getString(it) }.toSet()) }
        }
    }
}
