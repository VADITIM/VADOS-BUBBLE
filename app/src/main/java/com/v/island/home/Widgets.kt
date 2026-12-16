package com.v.island.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class WidgetChoice(val provider: AppWidgetProviderInfo, val label: String, val appLabel: String, val preview: ImageBitmap?)

class SpanLimits(val minWidth: Int, val minHeight: Int, val maxWidth: Int, val maxHeight: Int, val isHorizontal: Boolean, val isVertical: Boolean)

/* The system padded every widget by its default margins, so the provider's own square card stood inside the rounded clip and kept its sharp corners; the padding is dropped and the view and its background are clipped to the corner themselves. */
class RoundedWidgetView(context: Context) : AppWidgetHostView(context) {
    private val corner = WIDGET_CORNER * context.resources.displayMetrics.density
    private val rounded = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, corner)
    }

    init {
        outlineProvider = rounded
        clipToOutline = true
    }

    override fun setPadding(left: Int, top: Int, right: Int, bottom: Int) = super.setPadding(0, 0, 0, 0)

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        findViewById<View>(android.R.id.background)?.takeIf { it !== this && it.outlineProvider !== rounded }?.let {
            it.outlineProvider = rounded
            it.clipToOutline = true
        }
    }
}

class HomeWidgets(private val context: Context) {
    val host = object : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView = RoundedWidgetView(context)
    }
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    private val views = HashMap<Int, AppWidgetHostView>()

    /* A widget whose provider was not ready yet (after a reboot, during an app update) got a blank stand-in that never turned back into the widget; the host view is made with no info and the host fills it in once the provider is back. */
    fun view(widgetId: Int): AppWidgetHostView {
        val view = views.getOrPut(widgetId) { host.createView(context, widgetId, manager.getAppWidgetInfo(widgetId)) }
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    fun info(widgetId: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(widgetId)

    fun resize(widgetId: Int, widthDp: Float, heightDp: Float) {
        views[widgetId]?.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
    }

    fun rebind(provider: android.content.ComponentName): Int? {
        val widgetId = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(widgetId, provider)) return widgetId
        host.deleteAppWidgetId(widgetId)
        return null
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

    fun limits(widgetId: Int, cell: Size, grid: GridSize): SpanLimits {
        val info = info(widgetId) ?: return SpanLimits(1, 1, grid.columns, grid.rows, isHorizontal = true, isVertical = true)
        val minWidth = ceil((info.minResizeWidth.takeIf { it > 0 } ?: info.minWidth) / cell.width).toInt().coerceIn(1, grid.columns)
        val minHeight = ceil((info.minResizeHeight.takeIf { it > 0 } ?: info.minHeight) / cell.height).toInt().coerceIn(1, grid.rows)
        val maxWidth = info.maxResizeWidth.takeIf { it > 0 }?.let { max(minWidth, floor(it / cell.width).toInt()) } ?: grid.columns
        val maxHeight = info.maxResizeHeight.takeIf { it > 0 }?.let { max(minHeight, floor(it / cell.height).toInt()) } ?: grid.rows
        return SpanLimits(
            minWidth, minHeight, min(maxWidth, grid.columns), min(maxHeight, grid.rows),
            isHorizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
            isVertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
        )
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

const val WIDGET_CORNER = 22f
