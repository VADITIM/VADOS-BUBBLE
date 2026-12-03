package com.v.island.home

import com.v.island.R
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
}

class AppCatalog(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val usage = context.getSharedPreferences(USAGE_STORE, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var index: Map<String, App> = emptyMap()

    var apps by mutableStateOf<List<App>>(emptyList())
        private set
    var isLoaded by mutableStateOf(false)
        private set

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
            apps = loaded
            isLoaded = true
        }
    }

    fun find(key: String): App? = index[key]

    private fun load(): List<App> = launcherApps.profiles.flatMap { user ->
        val serial = userManager.getSerialNumberForUser(user)
        launcherApps.getActivityList(null, user).map { info ->
            App(info.label.toString(), info.componentName, user, serial, bitmapOf(info.getBadgedIcon(0)))
        }
    }.sortedBy { it.label.lowercase() }

    fun launch(app: App, source: View, bounds: Rect) {
        usage.edit().putInt(app.key, usage.getInt(app.key, 0) + 1).apply()
        val options = ActivityOptions.makeScaleUpAnimation(source, bounds.left, bounds.top, bounds.width(), bounds.height()).toBundle()
        Island.now.leaveHome()
        runCatching { launcherApps.startMainActivity(app.component, app.user, bounds, options) }
    }

    fun launchExpanded(app: App) {
        usage.edit().putInt(app.key, usage.getInt(app.key, 0) + 1).apply()
        val options = ActivityOptions.makeCustomAnimation(context, R.anim.expand_enter, R.anim.expand_hold).toBundle()
        Island.now.leaveHome()
        runCatching { launcherApps.startMainActivity(app.component, app.user, null, options) }
    }

    fun showDetails(app: App) {
        runCatching { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    fun uninstall(app: App) {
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

    private companion object {
        const val USAGE_STORE = "home_usage"
        const val ICON_PIXELS = 168
    }

    private fun bitmapOf(drawable: Drawable): ImageBitmap {
        val bitmap = Bitmap.createBitmap(ICON_PIXELS, ICON_PIXELS, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, ICON_PIXELS, ICON_PIXELS)
        drawable.draw(Canvas(bitmap))
        return bitmap.asImageBitmap()
    }
}
