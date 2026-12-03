package com.v.island.home

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.min
import kotlin.math.roundToInt

class Expansion(val app: App, val from: Rect) {
    val progress = Animatable(0f)
    val color = Color(Bitmap.createScaledBitmap(app.icon.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false), 1, 1, true).getPixel(0, 0)).copy(alpha = 1f)
}

@Composable
fun ExpansionLayer(expansion: Expansion) {
    Canvas(Modifier.fillMaxSize()) {
        val progress = expansion.progress.value
        val shaped = min(1f, progress / SHAPE_SHARE)
        val opened = ((progress - SHAPE_SHARE) / (1f - SHAPE_SHARE)).coerceIn(0f, 1f)
        val iconSide = expansion.from.width
        val portrait = lerp(lerp(iconSide, size.width * SHAPE_WIDTH, shaped), size.width, opened)
        val aspect = lerp(lerp(1f, SHAPE_ASPECT, shaped), size.height / size.width, opened)
        val width = portrait
        val height = width * aspect
        val centre = Offset(lerp(expansion.from.center.x, size.width / 2f, progress), lerp(expansion.from.center.y, size.height / 2f, progress))
        val corner = lerp(ICON_CORNER.toPx(), SCREEN_CORNER.toPx(), progress)
        drawRoundRect(expansion.color, Offset(centre.x - width / 2f, centre.y - height / 2f), Size(width, height), CornerRadius(corner))
        val side = lerp(iconSide, iconSide * ICON_GROWTH, progress)
        drawImage(
            expansion.app.icon,
            dstOffset = IntOffset((centre.x - side / 2f).roundToInt(), (centre.y - side / 2f).roundToInt()),
            dstSize = IntSize(side.roundToInt(), side.roundToInt()),
        )
    }
}

const val EXPAND_DAMPING = 0.9f
const val EXPAND_STIFFNESS = 320f
const val EXPAND_LAUNCH_AT = 0.85f
const val EXPAND_TIMEOUT = 1500L
private const val SHAPE_SHARE = 0.45f
private const val SHAPE_WIDTH = 0.62f
private const val SHAPE_ASPECT = 16f / 9f
private const val ICON_GROWTH = 1.6f
private val ICON_CORNER = 12.dp
private val SCREEN_CORNER = 44.dp
