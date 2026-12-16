package com.v.island

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

object AppIcons {
    private const val ICON_PIXELS = 144
    private val cache = HashMap<String, ImageBitmap?>()

    fun icon(context: Context, packageName: String): ImageBitmap? = cache.getOrPut(packageName) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = Bitmap.createBitmap(ICON_PIXELS, ICON_PIXELS, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, ICON_PIXELS, ICON_PIXELS)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    fun label(context: Context, packageName: String): String = runCatching {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    fun launchable(context: Context): List<Pair<String, String>> =
        context.getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle())
            .map { it.label.toString() to it.componentName.packageName }
            .distinctBy { it.second }
            .filter { it.second != context.packageName }
            .sortedBy { it.first.lowercase() }
}
