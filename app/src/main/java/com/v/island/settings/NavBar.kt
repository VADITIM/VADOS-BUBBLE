package com.v.island.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt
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
fun SectionBar(options: List<Screen>, active: Screen, onSelect: (Screen) -> Unit, accentOf: (Screen) -> Color, modifier: Modifier = Modifier) {
    var inkActive by remember { mutableStateOf(active) }
    LaunchedEffect(active) {
        delay(Tempo.SECTION_LEAVE_MS.toLong())
        inkActive = active
    }
    NavBar(options, active, onSelect, modifier) { screen ->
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
        // The start page is reached from the top, not from this bar, so while it shows nothing here is marked.
        if (active !in options) {
            slidTo[0] = null
            left.snapTo(Float.NaN)
            right.snapTo(Float.NaN)
            return@LaunchedEffect
        }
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

// The screen's groups as a second glass bar above the sections, its wash riding the pager's own position so a tap and a swipe move it alike; the row scrolls to keep the shown group in view.
@Composable
fun GroupBar(labels: List<String>, pager: PagerState, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val spans = remember(labels) { arrayOfNulls<Pair<Float, Float>>(labels.size) }
    var placedCount by remember(labels) { mutableIntStateOf(0) }
    val nearest by remember { derivedStateOf { (pager.currentPage + pager.currentPageOffsetFraction).roundToInt().coerceIn(0, labels.lastIndex) } }
    var barWidth by remember { mutableIntStateOf(0) }
    LaunchedEffect(nearest, placedCount, barWidth) {
        val (start, end) = spans.getOrNull(nearest) ?: return@LaunchedEffect
        scroll.animateScrollTo(((start + end) / 2f - barWidth / 2f).roundToInt().coerceAtLeast(0), tween(Tempo.NAV_SLIDE_MS, easing = Tempo.powerTwoOut))
    }
    val wash = Ink.pressedWash
    Box(modifier.glass(Shapes.capsule).onSizeChanged { barWidth = it.width }) {
        Row(
            Modifier
                .fadingSides(scroll)
                .horizontalScroll(scroll)
                .padding(5.dp)
                .drawBehind {
                    if (placedCount < labels.size) return@drawBehind
                    val position = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, labels.lastIndex.toFloat())
                    val from = position.toInt()
                    val to = (from + 1).coerceAtMost(labels.lastIndex)
                    val share = position - from
                    val (fromLeft, fromRight) = spans[from]!!
                    val (toLeft, toRight) = spans[to]!!
                    val left = fromLeft + (toLeft - fromLeft) * share
                    val right = fromRight + (toRight - fromRight) * share
                    drawRoundRect(wash, Offset(left, 0f), Size(right - left, size.height), CornerRadius(size.height / 2f))
                },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            labels.forEachIndexed { index, label ->
                val ink by animateColorAsState(if (index == nearest) accent else Ink.textMuted, tween(Tempo.PRESS_MS), label = "group-ink")
                Box(
                    Modifier
                        .onPlaced { placed ->
                            if (spans[index] == null) placedCount++
                            spans[index] = placed.positionInParent().x.let { it to it + placed.size.width }
                        }
                        .pressable(onClick = { scope.launch { pager.animateScrollToPage(index, animationSpec = tween(Tempo.STATE_MS * 2, easing = Tempo.powerThreeInOut)) } })
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) { BasicText(label.uppercase(), style = Type.label.copy(color = ink), maxLines = 1) }
            }
        }
    }
}

// What scrolls past the bar's rounded ends fades there instead of being cut by them, and only on the side that has more.
private fun Modifier.fadingSides(scroll: ScrollState): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val edge = (GROUP_FADE_WIDTH.toPx() / size.width).coerceAtMost(0.5f)
    val start = if (scroll.value > 0) Color.Transparent else Color.Black
    val end = if (scroll.value < scroll.maxValue) Color.Transparent else Color.Black
    drawRect(Brush.horizontalGradient(0f to start, edge to Color.Black, 1f - edge to Color.Black, 1f to end), blendMode = BlendMode.DstIn)
}

private val GROUP_FADE_WIDTH = 28.dp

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
    const val LAUNCHER = "M4 11l8-7 8 7M6 9.5V19a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1V9.5M10 20v-5h4v5"
    const val MOTION = "M4 19C11 19 10 5 20 5"
    const val DEBUG = "M12 7a4 4 0 0 1 4 4v4a4 4 0 0 1-8 0v-4a4 4 0 0 1 4-4zM12 11v8M4 13h4M16 13h4M5 8l3 2M19 8l-3 2M5 19l3-2M19 19l-3-2M10 5L9 3M14 5l1-2"
    const val PLUS = "M12 5v14M5 12h14"
    const val MINUS = "M5 12h14"
    const val ARROW_DOWN = "M6 9l6 6 6-6"
    const val RESET = "M4 12a8 8 0 1 0 2.4-5.7M4 4v4h4"
    const val HEIGHT = "M12 4v16M8 8l4-4 4 4M8 16l4 4 4-4"
    const val WIDTH = "M4 12h16M8 8l-4 4 4 4M16 8l4 4-4 4"
    const val POSITION = "M12 3v4M12 17v4M3 12h4M17 12h4M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6"
    const val SIZE = "M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"
    const val BLUR = "M12 3c3 4 6 7 6 11a6 6 0 0 1-12 0c0-4 3-7 6-11z"
    const val OPACITY = "M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0-16zM12 4v16M12 8h5M12 12h7M12 16h5"
    const val BRIGHTNESS = "M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6l1.4 1.4M17 17l1.4 1.4M5.6 18.4l1.4-1.4M17 7l1.4-1.4"
    const val STRENGTH = "M9 5h6v14h-6zM5 9v6M19 9v6"
    const val TIME = "M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0-16zM12 8v4l3 2"
    const val SHIFT = "M12 4l7 8h-4v7h-6v-7h-4z"
    const val BACKSPACE = "M9 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1h-10l-5-6zM12 10l4 4M16 10l-4 4"
    const val SPACE = "M4 10v5h16v-5"
    const val SYMBOLS = "M10 4l-2 16M16 4l-2 16M5 9h15M4 15h15"
    const val ENTER = "M19 5v6a3 3 0 0 1-3 3h-11M9 10l-4 4 4 4"
    const val USB = "M12 3v14M12 17a2 2 0 1 1 0 4a2 2 0 1 1 0-4M12 13l-4-2v-3M12 10l4-2v-2M10 5l2-2 2 2"
    const val HOTSPOT = "M12 11a1 1 0 1 1 0 2a1 1 0 1 1 0-2M8.5 8.5a5 5 0 0 0 0 7M15.5 8.5a5 5 0 0 1 0 7M5.6 5.6a9 9 0 0 0 0 12.8M18.4 5.6a9 9 0 0 1 0 12.8"
    const val BLUETOOTH = "M7 7l10 10-5 4V3l5 4L7 17"
    const val FOCUS = "M20 14a8 8 0 1 1-10-10a6 6 0 0 0 10 10z"
    const val WIFI = "M4 9.5a11 11 0 0 1 16 0M7.5 13a6 6 0 0 1 9 0M12 17h.01"
    const val ETHERNET = "M5 6h14v9h-4v3h-6v-3h-4zM9 10v2M12 10v2M15 10v2"
    const val MOBILE = "M5 16h2v3h-2zM10 12h2v7h-2zM15 7h2v12h-2z"
    const val BATTERY = "M4 8h14v8h-14zM20 11v2M7 11v2"
}
