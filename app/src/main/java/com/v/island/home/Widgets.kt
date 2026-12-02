package com.v.island.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

class WidgetChoice(val provider: AppWidgetProviderInfo, val label: String, val appLabel: String, val preview: ImageBitmap?)

class HomeWidgets(private val context: Context) {
    val host = AppWidgetHost(context, HOST_ID)
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    private val views = HashMap<Int, AppWidgetHostView>()

    fun view(widgetId: Int): AppWidgetHostView? {
        val info = manager.getAppWidgetInfo(widgetId) ?: return null
        val view = views.getOrPut(widgetId) { host.createView(context, widgetId, info) }
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    fun resize(widgetId: Int, widthDp: Float, heightDp: Float) {
        views[widgetId]?.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
    }

    fun delete(widgetId: Int) {
        views.remove(widgetId)
        host.deleteAppWidgetId(widgetId)
    }

    fun span(provider: AppWidgetProviderInfo, cellWidth: Float, cellHeight: Float, grid: GridSize): Pair<Int, Int> {
        val width = provider.targetCellWidth.takeIf { it > 0 } ?: ceil(provider.minWidth / cellWidth).toInt()
        val height = provider.targetCellHeight.takeIf { it > 0 } ?: ceil(provider.minHeight / cellHeight).toInt()
        return width.coerceIn(1, grid.columns) to height.coerceIn(1, grid.rows)
    }

    fun choices(): List<WidgetChoice> = manager.installedProviders.map { provider ->
        val appLabel = runCatching {
            context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(provider.provider.packageName, 0)).toString()
        }.getOrDefault(provider.provider.packageName)
        val drawable = runCatching { provider.loadPreviewImage(context, 0) ?: provider.loadIcon(context, 0) }.getOrNull()
        val preview = drawable?.let {
            val scale = min(1f, PREVIEW_PIXELS / maxOf(it.intrinsicWidth, it.intrinsicHeight, 1).toFloat())
            val width = (it.intrinsicWidth * scale).roundToInt().coerceAtLeast(1)
            val height = (it.intrinsicHeight * scale).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            it.setBounds(0, 0, width, height)
            it.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }
        WidgetChoice(provider, provider.loadLabel(context.packageManager), appLabel, preview)
    }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))

    private companion object {
        const val HOST_ID = 0x56AD
        const val PREVIEW_PIXELS = 420f
    }
}
