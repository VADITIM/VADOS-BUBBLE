package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import com.v.island.vas.Curves
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser

enum class LayerKind { Fill, FillEvenOdd, Stroke }

@Immutable
class GlyphLayer(pathData: String, val kind: LayerKind, val strokeWidth: Float) {
    /* Rounding every fill cut the stroke-outlines drawn as fills (wifi's arcs) into broken pieces at their short closing segments; only fills made of straight lines alone have sharp corners to round. */
    val isPolygon = pathData.none { it in "CcQqAaSsTt" }
    val path: Path = PathParser().parsePathString(pathData).toPath().apply {
        if (kind == LayerKind.FillEvenOdd) fillType = PathFillType.EvenOdd
    }
}

@Immutable
class Glyph(val left: Float, val top: Float, val width: Float, val height: Float, val layers: List<GlyphLayer>)

@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val scale = minOf(size.width / glyph.width, size.height / glyph.height)
        // A centred glyph landed between pixels, so its thin strokes were antialiased across two and read as blurred; its origin snaps to a whole pixel.
        val offsetX = kotlin.math.round((size.width - glyph.width * scale) / 2f)
        val offsetY = kotlin.math.round((size.height - glyph.height * scale) / 2f)
        translate(offsetX, offsetY) {
            withTransform({ scale(scale, scale, pivot = androidx.compose.ui.geometry.Offset.Zero); translate(-glyph.left, -glyph.top) }) {
                glyph.layers.forEach { layer ->
                    if (layer.kind == LayerKind.Stroke) {
                        drawPath(layer.path, color, style = Stroke(layer.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    } else {
                        if (layer.isPolygon) drawRoundedFill(layer.path, color, GLYPH_CORNER) else drawPath(layer.path, color)
                    }
                }
            }
        }
    }
}

/* A Wi-Fi bar gained or lost, in the Dashboard or the status pill, swapped the whole glyph in one frame; the new glyph sweeps over the old one from left to right. */
@Composable
fun SweptGlyph(glyph: Glyph, color: Color, modifier: Modifier, ghost: Glyph? = null, isDownward: Boolean = false) {
    var shown by remember { mutableStateOf(glyph) }
    var previous by remember { mutableStateOf<Glyph?>(null) }
    val sweep = remember { Animatable(1f) }
    LaunchedEffect(glyph) {
        if (glyph === shown) return@LaunchedEffect
        previous = shown
        shown = glyph
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(GLYPH_SWEEP, easing = Curves.sweep))
        previous = null
    }
    Box(modifier) {
        ghost?.let { GlyphIcon(it, color.copy(alpha = color.alpha * GHOST_ALPHA), Modifier.fillMaxSize()) }
        previous?.let { old ->
            GlyphIcon(old, color, Modifier.fillMaxSize().drawWithContent {
                if (isDownward) clipRect(top = size.height * sweep.value) { this@drawWithContent.drawContent() }
                else clipRect(left = size.width * sweep.value) { this@drawWithContent.drawContent() }
            })
        }
        GlyphIcon(shown, color, Modifier.fillMaxSize().drawWithContent {
            if (isDownward) clipRect(bottom = size.height * sweep.value) { this@drawWithContent.drawContent() }
            else clipRect(right = size.width * sweep.value) { this@drawWithContent.drawContent() }
        })
    }
}

const val GHOST_ALPHA = 0.3f

private const val GLYPH_SWEEP = 360

/* Filled glyphs kept every sharp vertex of their source paths while the stroked ones were round; every fill is drawn with its corners rounded. */
private val roundedPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundedFill(path: Path, color: Color, corner: Float) {
    roundedPaint.color = color.toArgb()
    roundedPaint.pathEffect = android.graphics.CornerPathEffect(corner)
    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawPath(path.asAndroidPath(), roundedPaint) }
}

private const val GLYPH_CORNER = 1.2f
