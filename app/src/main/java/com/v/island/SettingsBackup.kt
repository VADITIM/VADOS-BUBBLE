package com.v.island

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import com.v.island.home.HomeStore
import com.v.island.keyboard.Prediction
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

object SettingsBackup {
    private val STORES = listOf("island", "tuning", HomeStore.STORE)
    private const val MARK_STORE = "backup"
    private const val IS_CHECKED = "isChecked"
    private const val SETTINGS_FILE = "settings.json"
    private const val WRITE_DELAY = 1500L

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
    private var learnedWatch: FileObserver? = null
    private lateinit var context: Context

    fun attach(applicationContext: Context) {
        context = applicationContext
        if (!Environment.isExternalStorageManager()) return
        val mark = context.getSharedPreferences(MARK_STORE, Context.MODE_PRIVATE)
        if (!mark.getBoolean(IS_CHECKED, false)) {
            restore()
            mark.edit().putBoolean(IS_CHECKED, true).commit()
        }
        STORES.forEach { name -> stores += context.getSharedPreferences(name, Context.MODE_PRIVATE).apply { registerOnSharedPreferenceChangeListener(onChange) } }
        learnedWatch = object : FileObserver(context.filesDir, CLOSE_WRITE or DELETE or MOVED_TO) {
            override fun onEvent(event: Int, path: String?) {
                if (path == Prediction.LEARNED_FILE) handler.post { schedule() }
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
        thread(name = "settings-backup") {
            folder.mkdirs()
            replace(File(folder, SETTINGS_FILE), settings.toString())
            val learnedCopy = File(folder, Prediction.LEARNED_FILE)
            if (learned.exists()) replace(learnedCopy, learned.readText()) else learnedCopy.delete()
        }
    }

    private fun replace(file: File, text: String) {
        val written = File(file.parentFile, file.name + ".writing")
        written.writeText(text)
        written.renameTo(file)
    }

    private fun restore() {
        val settings = runCatching { JSONObject(File(folder, SETTINGS_FILE).readText()) }.getOrNull() ?: return seedFirstSettings()
        STORES.forEach { name ->
            val values = settings.optJSONObject(name) ?: return@forEach
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            values.keys().forEach { key -> decode(editor, key, values.getJSONObject(key)) }
            editor.commit()
        }
        val learnedCopy = File(folder, Prediction.LEARNED_FILE)
        if (learnedCopy.exists()) learnedCopy.copyTo(File(context.filesDir, Prediction.LEARNED_FILE), overwrite = true)
    }

    // Every CI release was signed with a new key, so each update needed an uninstall that wiped the settings before any backup existed; the settings set until 0.26 are carried in once here.
    private fun seedFirstSettings() {
        val island = Preferences.of(context)
        val editor = island.edit()
        FIRST_SETTINGS.forEach { (key, value) -> if (!island.contains(key)) editor.putInt(key, value) }
        if (!island.contains(Preferences.KEYBOARD_SHORTCUTS)) editor.putString(Preferences.KEYBOARD_SHORTCUTS, JSONObject(FIRST_SHORTCUTS as Map<*, *>).toString())
        editor.commit()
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
