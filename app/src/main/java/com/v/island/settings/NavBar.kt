package com.v.island.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Mirrors SectionBar and NavBar in VADOS-GALLERY's core/ui/components/SectionBar.kt (VAS components/19-pop-bar.md).
@Composable
fun SectionBar(active: Screen, onSelect: (Screen) -> Unit, accentOf: (Screen) -> Color, modifier: Modifier = Modifier) {
    var inkActive by remember { mutableStateOf(active) }
    LaunchedEffect(active) {
        delay(Tempo.SECTION_LEAVE_MS.toLong())
        inkActive = active
    }
    NavBar(Screen.entries, active, onSelect, modifier) { screen ->
        val ink by animateColorAsState(if (screen == inkActive) accentOf(screen) else Ink.textMuted, tween(Tempo.STATE_MS), label = "section-ink")
        StrokeGlyph(screen.glyph, ink, SECTION_ICON)
    }
}

@Composable
fun <T> NavBar(options: List<T>, active: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, label: @Composable (T) -> Unit) {
    val spans = remember { mutableStateMapOf<T, Pair<Float, Float>>() }
    val left = remember { Animatable(Float.NaN) }
    val right = remember { Animatable(Float.NaN) }
    val target = spans[active]
    val slidTo = remember { arrayOfNulls<Any>(1) }
    LaunchedEffect(active, target) {
        val (toLeft, toRight) = target ?: return@LaunchedEffect
        if (left.value.isNaN() || slidTo[0] == active) {
            slidTo[0] = active
            left.snapTo(toLeft)
            right.snapTo(toRight)
            return@LaunchedEffect
        }
        slidTo[0] = active
        val isMovingRight = toRight > right.value
        val lead = tween<Float>(Tempo.NAV_SLIDE_MS, easing = Tempo.powerTwoOut)
        val trail = tween<Float>(Tempo.NAV_SLIDE_MS, Tempo.NAV_TRAIL_MS, Tempo.powerTwoOut)
        coroutineScope {
            launch { left.animateTo(toLeft, if (isMovingRight) trail else lead) }
            launch { right.animateTo(toRight, if (isMovingRight) lead else trail) }
        }
    }
    val wash = Ink.pressedWash
    Row(
        modifier
            .glass(Shapes.capsule)
            .padding(5.dp)
            .drawBehind {
                if (left.value.isNaN()) return@drawBehind
                drawRoundRect(wash, Offset(left.value, 0f), Size(right.value - left.value, size.height), CornerRadius(size.height / 2f))
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val labelScale by animateFloatAsState(if (option == active) ACTIVE_LABEL_SCALE else 1f, tween(Tempo.NAV_SLIDE_MS, easing = Tempo.backOut), label = "section-scale")
            Box(
                Modifier
                    .onPlaced { placed -> spans[option] = placed.positionInParent().x.let { it to it + placed.size.width } }
                    .pressable(onClick = { onSelect(option) })
                    .padding(horizontal = 15.dp, vertical = 13.dp),
            ) {
                Box(Modifier.graphicsLayer { scaleX = labelScale; scaleY = labelScale }) { label(option) }
            }
        }
    }
}

private const val ACTIVE_LABEL_SCALE = 1.06f
private val SECTION_ICON = 22.dp

private val parsedGlyphs = HashMap<String, Path>()

// The six tab glyphs the WebView panel drew, as its own 24-unit SVG paths, stroked at the gallery's line weight.
@Composable
fun StrokeGlyph(path: String, color: Color, size: Dp) {
    val parsed = remember(path) { parsedGlyphs.getOrPut(path) { PathParser().parsePathString(path).toPath() } }
    Canvas(Modifier.size(size)) {
        val unit = this.size.minDimension / 24f
        scale(unit, pivot = Offset.Zero) {
            drawPath(parsed, color, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

object Glyphs {
    const val SYSTEM = "M12 3l7 3v5c0 4.5-3 8.2-7 10-4-1.8-7-5.5-7-10V6zM9 12l2 2 4-4"
    const val GENERAL = "M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M18 6a2 2 0 1 1-4 0a2 2 0 1 1 4 0M12 12a2 2 0 1 1-4 0a2 2 0 1 1 4 0M20 18a2 2 0 1 1-4 0a2 2 0 1 1 4 0"
    const val DASHBOARD = "M6 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2zM15 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2zM6 13h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2zM15 13h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2z"
    const val KEYBOARD = "M6 6h12a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3h-12a3 3 0 0 1-3-3v-6a3 3 0 0 1 3-3zM7 10h.01M11 10h.01M15 10h.01M8 14h8"
    const val MOTION = "M4 19C11 19 10 5 20 5"
    const val DEBUG = "M12 7a4 4 0 0 1 4 4v4a4 4 0 0 1-8 0v-4a4 4 0 0 1 4-4zM12 11v8M4 13h4M16 13h4M5 8l3 2M19 8l-3 2M5 19l3-2M19 19l-3-2M10 5L9 3M14 5l1-2"
    const val PLUS = "M12 5v14M5 12h14"
    const val MINUS = "M5 12h14"
    const val RESET = "M4 12a8 8 0 1 0 2.4-5.7M4 4v4h4"
}
