package com.v.island

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.v.island.settings.SettingsApp
import com.v.island.settings.SettingsModel
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.v.island.bubble.Island
import com.v.island.bubble.NowBubble
import com.v.island.keyboard.Key
import com.v.island.keyboard.KeyFeel
import com.v.island.keyboard.Layer
import com.v.island.keyboard.Prediction
import com.v.island.keyboard.layouts
import com.v.island.keyboard.KeyboardSwitch
import com.v.island.home.Gemma
import com.v.island.home.HomeState
import com.v.island.home.LauncherSettings
import org.json.JSONArray
import org.json.JSONObject







class MainActivity : ComponentActivity() {

    private val preferences by lazy { Preferences.of(this) }
    private lateinit var webView: WebView
    private lateinit var settingsModel: SettingsModel
    private var insetTop = 0f
    private var insetBottom = 0f

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data?.takeIf { resultCode == RESULT_OK } ?: return
        when (requestCode) {
            SAVE_BACKUP -> {
                val isSaved = runCatching { SettingsBackup.exportTo(applicationContext, uri) }.onFailure { android.util.Log.e("IslandBubble", "backup: save failed", it) }.isSuccess
                android.widget.Toast.makeText(this, if (isSaved) "Settings saved" else "Saving failed", android.widget.Toast.LENGTH_SHORT).show()
            }
            IMPORT_BACKUP -> {
                val isImported = runCatching { SettingsBackup.importFrom(applicationContext, uri) }.onFailure { android.util.Log.e("IslandBubble", "backup: import failed", it) }.isSuccess
                if (!isImported) return android.widget.Toast.makeText(this, "Not a settings file", android.widget.Toast.LENGTH_SHORT).show()
                /* Every service and screen had already read the old values, so an import only showed after a restart; the app relaunches itself on the imported ones. */
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tuning.attach(this)

        settingsModel = SettingsModel(Panel()).also { it.load(state()) }
        setContent {
            SettingsApp(settingsModel, motionPage = ::motionPage, onInsets = { top, bottom ->
                insetTop = top
                insetBottom = bottom
            })
        }
    }

    // The Motion screen's previews are still drawn by panel.html, shown alone in its motion-only mode until they are ported (compose-rebuild.md item 7).
    private fun motionPage(): WebView {
        if (::webView.isInitialized) return webView
        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#181818"))
            settings.javaScriptEnabled = true
            overScrollMode = WebView.OVER_SCROLL_NEVER
            addJavascriptInterface(Panel(), "Panel")
            webChromeClient = object : android.webkit.WebChromeClient() {
                override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                    android.util.Log.i("IslandPanel", "${message.message()} @${message.lineNumber()}")
                    return true
                }
            }
            loadUrl("file:///android_asset/panel.html?only=motion")
        }
        return webView
    }

    // Samsung needs three manual steps without secure-settings access (enable in the list, confirm, pick as default); each tap does the next one that is still open.
    private fun guideKeyboardSetup() {
        if (ShizukuShell.isReady) ShizukuShell.run("pm grant $packageName ${Manifest.permission.WRITE_SECURE_SETTINGS}")
        if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED) {
            Preferences.set(preferences, Preferences.KEYBOARD_ENABLED, 1)
            KeyboardSwitch.set(this, true)
            repaint()
            return
        }
        val component = android.content.ComponentName(this, com.v.island.keyboard.KeyboardService::class.java)
        packageManager.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        val manager = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
        val isEnabled = manager.enabledInputMethodList.any { it.packageName == packageName }
        if (!isEnabled) startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) else manager.showInputMethodPicker()
    }

    override fun onResume() {
        super.onResume()
        SettingsBackup.attach(applicationContext)
        
        ShizukuShell.bind(this)
        
        
        if (ShizukuShell.isReady && HeadsUp.read() != HeadsUp.SUPPRESSED) HeadsUp.set(true)
        
        
        repaint()
    }

    private fun repaint() {
        if (::settingsModel.isInitialized) settingsModel.load(state())
        if (::webView.isInitialized) {
            webView.evaluateJavascript("window.onStateChanged(${state()})", null)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("test", false)) pushToIsland(testPayload())
    }

    private fun state(): JSONObject = JSONObject()
        .put("accessibility", hasAccessibilityAccess())
        .put(
            "postNotifications",
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED
        )
        .put("notificationAccess", hasNotificationAccess())
        .put("allFiles", Environment.isExternalStorageManager())
        .put("serviceRunning", BubbleService.isRunning)
        .put("shizuku", ShizukuShell.isRunning() && ShizukuShell.hasPermission())
        .put("wirelessAdb", WirelessAdb.isPaired(this))
        .put("statusBar", StatusBarPolicy.read())
        .put("launcher", getSystemService(android.app.role.RoleManager::class.java).isRoleHeld(android.app.role.RoleManager.ROLE_HOME))
        .put("keyboard", Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) == android.content.ComponentName(this, com.v.island.keyboard.KeyboardService::class.java).flattenToShortString())
        .put("preferences", Preferences.asJson(preferences))
        .put("defaults", JSONObject(Preferences.defaults as Map<*, *>))
        .put("connections", Preferences.connections(preferences))
        .put("keyboardKeys", JSONArray(layouts.getValue(Layer.Letters).map { row -> JSONArray(row.filterIsInstance<Key.Character>().map { JSONArray(listOf(it.text, it.alternate ?: "")) }) }))
        .put("keyboardAlternates", JSONObject(Preferences.keyboardAlternates(preferences) as Map<*, *>))
        .put("keyboardShortcuts", JSONObject(Preferences.keyboardShortcuts(preferences) as Map<*, *>))
        .put("keyboardSymbolPages", JSONArray(Preferences.keyboardSymbolPages(preferences).map { JSONArray(it) }))

    

    private fun hasAccessibilityAccess(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_accessibility_services")
        return enabled?.split(':')?.any { it.startsWith("$packageName/") } == true
    }

    private fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return enabled?.split(':')?.any { it.startsWith("$packageName/") } == true
    }

    





    private fun offerGemma() {
        val model = Gemma.model(this)
        android.app.AlertDialog.Builder(this)
            .setTitle("Download ${model.title}?")
            .setMessage("AI services run ${model.title} on the phone itself, only inside the home screen's search. The model is ${model.size} and downloads over Wi-Fi.")
            .setPositiveButton("Download") { _, _ -> Gemma.download(this) }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun openSettings(action: String, withPackageUri: Boolean) {
        val scoped = Intent(action).apply {
            if (withPackageUri) data = Uri.parse("package:$packageName")
        }
        try {
            startActivity(scoped)
        } catch (notFound: ActivityNotFoundException) {
            try {
                startActivity(Intent(action))
            } catch (stillNotFound: ActivityNotFoundException) {
                openApplicationDetails()
            }
        }
    }

    private fun openApplicationDetails() = startActivity(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
    )

    
    /* The previews drew their own idea of the pills, which never matched them; they draw this phone's real boxes in dp, scaled into the frame. */
    private fun geometry(): JSONObject {
        val width = Island.screenWidth
        val height = Island.screenHeight
        val keyboard = getSharedPreferences(HomeState.KEYBOARD_STORE, MODE_PRIVATE).getFloat(HomeState.KEYBOARD_ROOM, 0f).takeIf { it > 0f } ?: height * HomeState.KEYBOARD_GUESS
        val grid = LauncherSettings(this).home
        return JSONObject()
            .put("width", width)
            .put("height", height)
            .put("mainWidth", Preferences.get(preferences, Preferences.MAIN_WIDTH))
            .put("mainHeight", Preferences.get(preferences, Preferences.MAIN_HEIGHT))
            .put("mainTop", Preferences.get(preferences, Preferences.MAIN_VERTICAL_OFFSET))
            .put("nowWidth", NowBubble.COMPACT_WIDTH)
            .put("nowHeight", NowBubble.COMPACT_HEIGHT)
            .put("nowOpenWidth", width - NowBubble.INSET * 2f)
            .put("nowOpenHeight", NowBubble.HEIGHT)
            .put("nowOpenRadius", NowBubble.RADIUS)
            .put("nowBottom", Island.now.homeBottom.takeIf { it > 0f } ?: (height - NowBubble.BOTTOM))
            .put("ball", NowBubble.BALL)
            .put("screenRadius", NowBubble.SCREEN_RADIUS)
            .put("fieldSide", HomeState.FIELD_SIDE)
            .put("fieldHeight", HomeState.FIELD_HEIGHT)
            .put("fieldTop", height - keyboard - HomeState.FIELD_GAP - HomeState.FIELD_HEIGHT)
            .put("columns", grid.columns)
            .put("rows", grid.rows)
    }

    private fun testPayload() = JSONObject()
        .put("key", "test")
        .put("app", "generic")
        .put("appName", "Dynamic Bubble")
        .put("accent", AppStyles.of(packageName).accent)
        .put("title", "Test notification")
        .put(
            "text",
            "Pushed at ${android.text.format.DateFormat.format("HH:mm:ss", System.currentTimeMillis())}"
        )
        .put("iconBase64", JSONObject.NULL)
        .put("mediaState", JSONObject.NULL)

    inner class Panel {

        @JavascriptInterface
        fun readState(): String = state().toString()

        @JavascriptInterface
        fun readInsets(): String = "$insetTop,$insetBottom"

        





        @JavascriptInterface
        fun requestAccessibility() = runOnUiThread {
            if (ShizukuShell.isReady) {
                val component = "$packageName/$packageName.BubbleService"
                val enabled = ShizukuShell.run("settings get secure enabled_accessibility_services")
                    ?.trim()
                    ?.takeUnless { it == "null" || it.isEmpty() }
                val list = if (enabled == null) component else "$enabled:$component"
                ShizukuShell.run("settings put secure enabled_accessibility_services $list")
                ShizukuShell.run("settings put secure accessibility_enabled 1")
                repaint()
                return@runOnUiThread
            }
            openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS, withPackageUri = false)
        }

        @JavascriptInterface
        fun requestNotificationAccess() = runOnUiThread {
            if (ShizukuShell.isReady) {
                ShizukuShell.run(
                    "cmd notification allow_listener " +
                        "$packageName/$packageName.IslandNotificationListener"
                )
                repaint()
                return@runOnUiThread
            }
            openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, withPackageUri = false)
        }

        @JavascriptInterface
        fun requestPostNotifications() = runOnUiThread {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED
            ) return@runOnUiThread
            if (ShizukuShell.isReady) {
                ShizukuShell.run("pm grant $packageName ${Manifest.permission.POST_NOTIFICATIONS}")
                repaint()
                return@runOnUiThread
            }
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        
        @JavascriptInterface
        fun requestAllFiles() = runOnUiThread {
            if (Environment.isExternalStorageManager()) return@runOnUiThread
            if (ShizukuShell.isReady) {
                ShizukuShell.run("appops set $packageName MANAGE_EXTERNAL_STORAGE allow")
                SettingsBackup.attach(applicationContext)
                repaint()
                return@runOnUiThread
            }
            openSettings(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, withPackageUri = true)
        }

        @JavascriptInterface
        fun makeDefaultLauncher() = runOnUiThread {
            val roles = getSystemService(android.app.role.RoleManager::class.java)
            if (roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) return@runOnUiThread
            if (ShizukuShell.isReady) ShizukuShell.run("cmd role add-role-holder --user 0 ${android.app.role.RoleManager.ROLE_HOME} $packageName 0")
            if (!roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) startActivity(roles.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME))
            repaint()
        }

        @JavascriptInterface
        fun makeDefaultKeyboard() = runOnUiThread { guideKeyboardSetup() }

        @JavascriptInterface
        fun requestShizuku() = runOnUiThread {
            if (!ShizukuShell.isRunning()) {
                openApplicationDetails()
                return@runOnUiThread
            }
            ShizukuShell.requestPermission()
        }

        




        @JavascriptInterface
        fun pairWirelessAdb() = runOnUiThread { WirelessAdb.startPairing(this@MainActivity) }

        @JavascriptInterface
        fun toggleStatusBar() = runOnUiThread {
            StatusBarPolicy.set(StatusBarPolicy.read() != StatusBarPolicy.HIDDEN)
            repaint()
        }

        





        @JavascriptInterface
        fun toggleBubbles() = runOnUiThread {
            if (!BubbleService.isRunning) {
                requestAccessibility()
                window.decorView.postDelayed({ repaint() }, 400)
                return@runOnUiThread
            }
            BubbleService.stopBubbles()
            
            window.decorView.postDelayed({ repaint() }, 400)
        }

        
        @JavascriptInterface
        fun openApplicationInfo() = runOnUiThread { openApplicationDetails() }

        @JavascriptInterface
        fun saveBackup() = runOnUiThread {
            val stamp = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "dynamic-bubble-$stamp.json"), SAVE_BACKUP)
        }

        @JavascriptInterface
        fun importBackup() = runOnUiThread {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), IMPORT_BACKUP)
        }

        @JavascriptInterface
        fun testNotification() = runOnUiThread { pushToIsland(testPayload()) }

        @JavascriptInterface
        fun simulateDarkAlert() = runOnUiThread {
            BubbleService.deliverDark(
                testPayload()
                    .put("key", "test-dark")
                    .put("title", "Always-on alert")
                    .put("text", "This is how a message reads when it wakes a dark screen: the app name sweeps in, and the rest types out.")
            )
        }

        @JavascriptInterface
        fun sendDebugNotifications() = runOnUiThread { DebugNotifications.send(this@MainActivity, 5) }

        
        @JavascriptInterface
        fun readAppStyles(): String = JSONArray().apply {
            AppStyles.all().forEach {
                put(
                    JSONObject()
                        .put("key", it.key)
                        .put("label", it.label)
                        .put("accent", it.accent)
                )
            }
        }.toString()

        




        
        @JavascriptInterface
        fun stage(name: String) = runOnUiThread { DebugStage.run(name) }

        

        

        @JavascriptInterface
        fun setPreference(key: String, value: Int) {
            val isTurningAiOn = key == Preferences.AI_SERVICES && value == 1 && Preferences.get(preferences, key) == 0
            val isKeyboardSwitch = key == Preferences.KEYBOARD_ENABLED && Preferences.get(preferences, key) != value
            Preferences.set(preferences, key, value)
            if (isKeyboardSwitch && value == 1) runOnUiThread { guideKeyboardSetup() }
            if (isKeyboardSwitch && value == 0 && checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED) KeyboardSwitch.set(this@MainActivity, false)
            if (isTurningAiOn && !Gemma.isDownloaded(this@MainActivity) && !Gemma.isDownloading(this@MainActivity)) runOnUiThread { offerGemma() }
        }

        @JavascriptInterface
        fun previewKeyFeel(feel: Int, strength: Int) {
            val effect = KeyFeel.of(feel).effect(strength / 100f) ?: return
            getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(effect)
        }

        @JavascriptInterface
        fun readTuning(): String = Tuning.asJson(geometry()).toString()

        @JavascriptInterface
        fun setTuning(key: String, value: Double) = runOnUiThread { Tuning.set(key, value.toFloat()) }

        @JavascriptInterface
        fun chooseTuningEase(key: String, index: Int) = runOnUiThread { Tuning.choose(key, index) }

        @JavascriptInterface
        fun resetTuning(section: Int) = runOnUiThread { Tuning.reset(section) }

        @JavascriptInterface
        fun setConnections(order: String) = preferences.edit().putString(Preferences.CONNECTIONS, order).apply()

        @JavascriptInterface
        fun setKeyboardAlternates(json: String) = preferences.edit().putString(Preferences.KEYBOARD_ALTERNATES, json).apply()

        @JavascriptInterface
        fun setKeyboardShortcuts(json: String) = preferences.edit().putString(Preferences.KEYBOARD_SHORTCUTS, json).apply()

        @JavascriptInterface
        fun setKeyboardSymbolPages(json: String) = preferences.edit().putString(Preferences.KEYBOARD_SYMBOL_PAGES, json).apply()

        @JavascriptInterface
        fun clearLearnedWords() = Prediction.clear(java.io.File(filesDir, Prediction.LEARNED_FILE))

        
        @JavascriptInterface
        fun triggerHaptic() = getSystemService(VibratorManager::class.java).defaultVibrator
            .vibrate(VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE))

        @JavascriptInterface
        fun tickHaptic() = getSystemService(VibratorManager::class.java).defaultVibrator
            .vibrate(VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.5f).compose())
    }

    private companion object {
        const val SAVE_BACKUP = 41
        const val IMPORT_BACKUP = 42
    }
}
