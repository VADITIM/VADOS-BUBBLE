package com.v.island.home

import com.v.island.bubble.Island
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class App(val label: String, val component: ComponentName, val user: UserHandle, serial: Long, val icon: ImageBitmap) {
    val key = "${component.flattenToString()}|$serial"
    val packageName: String get() = component.packageName
    val isFake: Boolean get() = packageName == FAKE_PACKAGE
}

private const val FAKE_PACKAGE = "com.v.island.fake"

class AppCatalog(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val usage = context.getSharedPreferences(USAGE_STORE, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var index: Map<String, App> = emptyMap()
    private var installed by mutableStateOf<List<App>>(emptyList())
    private val fakes: List<App> by lazy { fakeApps() }
    private val fakeIndex: Map<String, App> by lazy { fakes.associateBy { it.key } }

    /* Recording the launcher showed every installed app and the real home; debug mode swaps in made-up apps with their own home, so nothing real is on screen. */
    var isFake by mutableStateOf(false)

    val apps: List<App> get() = if (isFake) fakes else installed
    private var hasLoaded by mutableStateOf(false)
    val isLoaded: Boolean get() = isFake || hasLoaded

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
    }

    fun start() {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        reload()
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
        scope.cancel()
    }

    fun reload() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { load() }
            index = loaded.associateBy { it.key }
            installed = loaded
            hasLoaded = true
        }
    }

    fun find(key: String): App? = if (isFake) fakeIndex[key] else index[key]

    private fun load(): List<App> = launcherApps.profiles.flatMap { user ->
        val serial = userManager.getSerialNumberForUser(user)
        launcherApps.getActivityList(null, user).map { info ->
            App(info.label.toString(), info.componentName, user, serial, bitmapOf(info.getBadgedIcon(0)))
        }
    }.sortedBy { it.label.lowercase() }

    fun launch(app: App, source: View, bounds: Rect) {
        if (app.isFake) return
        usage.edit().putInt(app.key, usage.getInt(app.key, 0) + 1).apply()
        val width = bounds.width().coerceAtLeast(1)
        val height = (width * BURST_ASPECT).toInt()
        val top = (bounds.centerY() - height / 2).coerceIn(0, (source.height - height).coerceAtLeast(0))
        val options = ActivityOptions.makeClipRevealAnimation(source, bounds.left, top, width, height).toBundle()
        Island.now.leaveHome()
        runCatching { launcherApps.startMainActivity(app.component, app.user, bounds, options) }
    }

    fun showDetails(app: App) {
        if (app.isFake) return
        runCatching { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    fun uninstall(app: App) {
        if (app.isFake) return
        runCatching { context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun suggested(count: Int): List<App> = apps.sortedByDescending { usage.getInt(it.key, 0) }.take(count)

    fun matching(query: String): List<App> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return apps.mapNotNull { app ->
            val label = app.label.lowercase()
            val rank = when {
                label.startsWith(needle) -> 0
                label.split(' ', '-', '.').any { it.startsWith(needle) } -> 1
                needle in label -> 2
                isSubsequence(needle, label) -> 3
                else -> return@mapNotNull null
            }
            rank to app
        }.sortedWith(compareBy({ it.first }, { -usage.getInt(it.second.key, 0) })).map { it.second }
    }

    fun byLabel(label: String): App? = matching(label).firstOrNull()

    fun defaultDock(): List<App> {
        if (isFake) return fakes.take(FAKE_DOCK)
        val mySerial = userManager.getSerialNumberForUser(Process.myUserHandle())
        return listOf(
            Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        ).mapNotNull { intent ->
            val packageName = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            apps.firstOrNull { it.packageName == packageName && it.key.endsWith("|$mySerial") }
        }.distinctBy { it.key }
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var position = 0
        for (character in haystack) if (position < needle.length && character == needle[position]) position++
        return position == needle.length
    }

    companion object {
        const val USAGE_STORE = "home_usage"
        const val ICON_PIXELS = 168
        const val FAKE_DOCK = 4
        const val FAKE_HUE_STEP = 47f
        val FAKE_NAMES = listOf(
            "Atlas", "Beacon", "Canvas", "Drift", "Echo", "Fable", "Glide", "Harbor", "Iris", "Juno", "Kite", "Lumen",
            "Meadow", "Nova", "Orbit", "Pebble", "Quill", "Ripple", "Summit", "Tide", "Umbra", "Vista", "Willow", "Zephyr",
            "Amber", "Bloom", "Cinder", "Dune", "Ember", "Flint", "Grove", "Haze", "Ivy", "Jade", "Koi", "Lark",
        )

        fun fakeIcon(name: String, order: Int): ImageBitmap {
            val bitmap = Bitmap.createBitmap(ICON_PIXELS, ICON_PIXELS, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.HSVToColor(floatArrayOf(order * FAKE_HUE_STEP % 360f, 0.55f, 0.82f))
            }
            val side = ICON_PIXELS.toFloat()
            canvas.drawRoundRect(0f, 0f, side, side, side * 0.3f, side * 0.3f, fill)
            val letter = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = side * 0.46f
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            canvas.drawText(name.take(1), side / 2f, side / 2f - (letter.descent() + letter.ascent()) / 2f, letter)
            return bitmap.asImageBitmap()
        }
    }

    private fun fakeApps(): List<App> {
        val user = Process.myUserHandle()
        return FAKE_NAMES.mapIndexed { order, name ->
            App(name, ComponentName(FAKE_PACKAGE, "$FAKE_PACKAGE.$order"), user, 0L, fakeIcon(name, order))
        }.sortedBy { it.label.lowercase() }
    }

    private fun bitmapOf(drawable: Drawable): ImageBitmap {
        val bitmap = Bitmap.createBitmap(ICON_PIXELS, ICON_PIXELS, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, ICON_PIXELS, ICON_PIXELS)
        drawable.draw(Canvas(bitmap))
        return bitmap.asImageBitmap()
    }
}

private const val BURST_ASPECT = 16f / 9f
