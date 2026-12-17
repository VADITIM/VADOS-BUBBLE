package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.composed
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import com.v.island.vas.Faces
import com.v.island.vas.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

var lockClock by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    private set
private var lockDigits by mutableStateOf(androidx.compose.ui.geometry.Size.Zero)
private var lockHourHeight by androidx.compose.runtime.mutableFloatStateOf(0f)
private var lockLineGrow by androidx.compose.runtime.mutableFloatStateOf(1f)

/* A focused card dropped to the bottom of the screen and pushed the Now pill out; it stands under the clock's focused line instead. */
fun lockFocusTop(): Float = (lockLineBottom() ?: 0f) + lockHourHeight * lockLineGrow + FOCUS_CARD_GAP

fun lockLineBottom(): Float? = if (lockClock.isEmpty) null else lockClock.bottom - lockDigits.height

fun lockClockDrawn(): androidx.compose.ui.geometry.Rect {
    val clock = lockClock
    if (clock.isEmpty) return clock
    val swipe = Island.lockSwipe
    val top = clock.top - swipe.faceRise(CLOCK_LIFT)
    val scale = 1f - swipe.faceDrive * CLOCK_SHRINK + swipe.bounce * LockSwipe.BOUNCE_SCALE
    val close = (swipe.faceDrive + swipe.bounce * ROW_BOUNCE) * ROW_CLOSE
    val digitsTop = top + clock.height - lockDigits.height
    return androidx.compose.ui.geometry.Rect(clock.left, top, maxOf(clock.right - lockDigits.width * (1f - scale), clock.left), digitsTop + (lockDigits.height - close) * scale)
}

@Composable
fun LockFace() {
    val bubble = Island.bubble
    val isCovered = Island.isCovered
    val isShown = isCovered && !Island.isStageHidden
    val clock = remember { Animatable(0f) }
    val line = remember { Animatable(0f) }
    val leaving = remember { Animatable(0f) }
    var hasMenu by remember { mutableStateOf(false) }

    LaunchedEffect(isShown) {
        if (!isShown) {
            if (Island.isStageHidden) {
                clock.snapTo(0f)
                line.snapTo(0f)
            } else if (Island.lockSwipe.isArmed) {
                /* The clock and line faded out as the keyguard went, which cut the pulled leave short; after a pull they stand until every character has rolled out. */
                androidx.compose.runtime.snapshotFlow { Island.lockSwipe.gone }.first { it >= 1f }
                clock.snapTo(0f)
                line.snapTo(0f)
            } else {
                /* Unlocking without the pull rolled the clock back down and waved the line out in place, another leave than the pull's; it plays the pull's own leave. */
                leaving.animateTo(1f, tween(LockSwipe.LEAVE_FASTEST.toInt(), easing = LinearEasing))
                clock.snapTo(0f)
                line.snapTo(0f)
            }
            leaving.snapTo(0f)
            return@LaunchedEffect
        }
        /* Quick taps on the sensor before a held unlock hid and showed the cover again mid-leave, which cancelled the leave before it reset, so the clock came back half gone with nothing left to animate it; a cover shown again starts its entrance from the beginning. */
        if (leaving.value > 0f || Island.lockSwipe.gone > 0f) {
            clock.snapTo(0f)
            line.snapTo(0f)
        }
        leaving.snapTo(0f)
        Island.lockSwipe.reset()
        if (Island.dashboard.weather == null) Island.actions.requestWeather()
        if (Island.media != null) delay(NOW_LEAD)
        launch { clock.animateTo(1f, tween(CLOCK_SPAN.toInt(), easing = LinearEasing)) }
        delay(LINE_DELAY)
        line.animateTo(1f, tween(LINE_SPAN.toInt(), easing = LinearEasing))
    }

    LaunchedEffect(isShown, Island.unread) {
        if (!isShown || Island.unread <= 0 || Island.appearance.isLockPills) return@LaunchedEffect
        delay(MENU_DELAY + if (Island.media != null) NOW_LEAD else 0L)
        repeat(MENU_ATTEMPTS) {
            if (bubble.size == Size.Notifications) {
                hasMenu = true
                return@LaunchedEffect
            }
            if (bubble.size.isClosed && bubble.mode != Mode.Alert) bubble.openNotifications(isAtThumb = true)
            delay(MENU_RETRY)
        }
    }

    LaunchedEffect(lockClock) { if (Island.isCovered && bubble.size == Size.Notifications) bubble.fitNotifications() }

    LaunchedEffect(isCovered) {
        if (isCovered) return@LaunchedEffect
        if (hasMenu) {
            hasMenu = false
            if (bubble.size == Size.Notifications) bubble.toClosed()
        }
        if (Island.lockSwipe.isArmed) androidx.compose.runtime.snapshotFlow { Island.lockSwipe.gone }.first { it >= 1f }
        delay(LIFT_HELD)
        Island.lockSwipe.reset()
    }

    LaunchedEffect(bubble.groups) { Island.lockFocus.forget(bubble.groups) }

    if (clock.value <= 0f && line.value <= 0f) return
    val now = rememberNow(1000)
    val appearance = Island.appearance
    val weather = Island.dashboard.weather
    val swipe = Island.lockSwipe
    val backdrop = characterBackdrop()
    val style = type(LINE_SIZE, Palette.textBright, Faces.mono, lineHeight = 1f).copy(shadow = backdrop)
    val time = { line.value }
    val gone = { maxOf(swipe.gone, leaving.value) }
    if (weather != null) Box(
        Modifier.fillMaxWidth()
            .offset(y = (appearance.grab + appearance.compactHeight + LINE_GAP - WEATHER_RAISE).dp)
            .graphicsLayer {
                translationY = -(swipe.faceRise(WEATHER_LIFT) + Island.lockMenu * MENU_CLOCK_RISE) * density
                alpha = 1f - Island.lockMenu
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        val glyphModifier = Modifier.leaveUp() { leaveWave(gone(), 0) }.size(15.dp).graphicsLayer { waveIn(lineWave(time(), 0)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(WEATHER_ROW_GAP.dp)) {
            WaveText(weather.degrees(appearance.isFahrenheit), style, 1, time, gone)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WEATHER_ROW_SPACE.dp)) {
                GlyphIcon(skyGlyph(weather.sky), Palette.textBright, glyphModifier)
                if (weather.condition.isNotEmpty()) WaveText(weather.condition, style, 1, time, gone)
            }
            if (weather.windText.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WEATHER_ROW_SPACE.dp)) {
                GlyphIcon(weather.windGlyph, Palette.textBright, glyphModifier)
                WaveText(weather.windText, style, 1, time, gone)
            }
        }
    }
    val moment = Date(now)
    val date = SimpleDateFormat("EEE d. MMM", Locale.getDefault()).format(moment)
    val hours = SimpleDateFormat("HH", Locale.getDefault()).format(moment)
    val minutes = SimpleDateFormat("mm", Locale.getDefault()).format(moment)
    val seconds = SimpleDateFormat("ss", Locale.getDefault()).format(moment)
    val timeStyle = type(CLOCK_SIZE, Color.White, Faces.turnaround, lineHeight = CLOCK_LINE).copy(shadow = backdrop)
    val digitStyle = type(CLOCK_SIZE * SECONDS_SHARE, Color.White, Faces.turnaround, lineHeight = SECONDS_LINE).copy(shadow = backdrop)
    val measurer = rememberTextMeasurer()
    val timeCell = remember(measurer) { digitCell(measurer, timeStyle) }
    val digitCell = remember(measurer) { digitCell(measurer, digitStyle) }
    Column(
        /* The date stood on a line of its own under the weather; it shares the weather's line and the clock moves up with it. */
        Modifier.offset(x = CLOCK_LEFT.dp, y = (appearance.grab + appearance.compactHeight + LINE_GAP).dp)
            .onGloballyPositioned { at ->
                val bounds = at.boundsInRoot()
                lockClock = androidx.compose.ui.geometry.Rect(bounds.left / Island.density, bounds.top / Island.density, bounds.right / Island.density, bounds.bottom / Island.density)
            }
            .graphicsLayer {
                translationY = -(swipe.faceRise(CLOCK_LIFT) + Island.lockMenu * MENU_CLOCK_RISE) * density
                alpha = 1f - Island.lockMenu
            },
    ) {
        WaveText(date, style, 0, time, gone, Modifier.padding(start = DATE_INSET.dp, bottom = DATE_GAP.dp).graphicsLayer { alpha = 0f })
        val clockTime = { clock.value }
        androidx.compose.ui.layout.Layout(
            content = {
                DigitRow(hours, timeStyle, timeCell, 0, clockTime, gone, Modifier.graphicsLayer { rowPulled(0, ROW_CLOSE) })
                DigitRow(minutes, timeStyle, timeCell, 2, clockTime, gone, Modifier.graphicsLayer { rowPulled(1, ROW_CLOSE) })
                DigitRow(seconds.substring(0, 1), digitStyle, digitCell, 4, clockTime, gone, Modifier.graphicsLayer { rowPulled(0, -SECONDS_OPEN) })
                DigitRow(seconds.substring(1, 2), digitStyle, digitCell, 5, clockTime, gone, Modifier.graphicsLayer { rowPulled(1, -SECONDS_OPEN) })
                BasicText(":", style = timeStyle, modifier = Modifier.graphicsLayer { alpha = Island.lockFocus.progress.coerceIn(0f, 1f) })
            },
            modifier = Modifier.onSizeChanged { lockDigits = androidx.compose.ui.geometry.Size(it.width / Island.density, it.height / Island.density) }.graphicsLayer { clockPulled() },
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val (hour, minute, tens, ones, colon) = measurables.map { it.measure(loose) }
            val tuck = (hour.height * MINUTES_TUCK).roundToInt()
            val secondsGap = SECONDS_GAP.dp.roundToPx()
            val lineGap = LINE_FORM_GAP.dp.roundToPx()
            val textWidth = maxOf(hour.width, minute.width)
            val height = hour.height + minute.height - tuck
            val secondsTop = (height - tens.height - ones.height) / 2
            val minuteX = hour.width + lineGap + colon.width + lineGap
            val lineSecondsX = minuteX + minute.width + secondsGap
            val lineSecondsTop = (hour.height - tens.height) / 2
            lockHourHeight = hour.height / density
            /* With the colon the line outgrew the screen and was never let below its own size, so it ran off the right edge; it shrinks to fit as well as grows. */
            lockLineGrow = ((Island.screenWidth - CLOCK_LEFT * 2f) * density / (lineSecondsX + tens.width + ones.width)).coerceAtMost(LINE_GROW_LIMIT)
            layout(textWidth + secondsGap + maxOf(tens.width, ones.width), height) {
                /* A focused card made the clock fade away; its figures spread out into one line along the hours instead. */
                val focus = Island.lockFocus.progress
                fun toward(rest: Int, formed: Int) = (rest + (formed - rest) * focus).roundToInt()
                hour.place(0, 0)
                minute.place(toward(0, minuteX), toward(hour.height - tuck, 0))
                colon.place(hour.width + lineGap, 0)
                tens.place(toward(textWidth + secondsGap, lineSecondsX), toward(secondsTop, lineSecondsTop))
                ones.place(toward(textWidth + secondsGap, lineSecondsX + tens.width), toward(secondsTop + tens.height, lineSecondsTop))
            }
        }
    }
}

/* The clock lifted and dimmed as one block under the unlock pull; it shrinks toward its corner, its rows close up on the ones above them until the snap, and past the snap its figures roll out from the seconds to the hours instead of fading. */
private fun androidx.compose.ui.graphics.GraphicsLayerScope.clockPulled() {
    val swipe = Island.lockSwipe
    val scale = (1f - swipe.faceDrive * CLOCK_SHRINK + swipe.bounce * LockSwipe.BOUNCE_SCALE) * (1f + (lockLineGrow - 1f) * Island.lockFocus.progress.coerceIn(0f, 1f))
    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
}

private fun androidx.compose.ui.graphics.GraphicsLayerScope.rowPulled(row: Int, close: Float) {
    val swipe = Island.lockSwipe
    translationY = -row * (swipe.faceDrive + swipe.bounce * ROW_BOUNCE) * close * density
}

/* Turnaround's figures are proportional, so an hour of ones stood half as wide as the minutes under it and the seconds sat off its edge; every figure takes the widest figure's cell. */
private fun digitCell(measurer: TextMeasurer, style: TextStyle): Int = ('0'..'9').maxOf { measurer.measure(it.toString(), style).size.width }

@Composable
private fun DigitRow(text: String, style: TextStyle, cell: Int, first: Int, time: () -> Float, gone: () -> Float, modifier: Modifier) {
    Row(modifier) {
        /* The figures left from the seconds to the hours; they leave from the hours to the seconds. */
        text.forEachIndexed { index, character -> key(index) { Digit(character, style, cell, (LAST_DIGIT - first - index) * CARRY_STAGGER, { clockLeave(gone(), first + index) }) { clockWave(time(), first + index) } } }
    }
}

/* The clock rose as one block out of a blur and read as pasted on; each figure rolls up into place the way a tick rolls it, one after another from the hours to the seconds. */
private fun clockWave(time: Float, index: Int): Float = Curves.settle.transform(((time * CLOCK_SPAN - index * DIGIT_STAGGER) / DIGIT_MILLIS).coerceIn(0f, 1f))

/* The date line rose as one block; it comes up character by character in a quick wave. */
private fun lineWave(time: Float, index: Int): Float = Curves.settle.transform(((time * LINE_SPAN - index * CHAR_STAGGER) / CHAR_MILLIS).coerceIn(0f, 1f))

private fun clockLeave(time: Float, order: Int): Float = Curves.settle.transform(((time * LEAVE_SPAN - order * CLOCK_LEAVE_STAGGER) / LEAVE_CHAR_MILLIS).coerceIn(0f, 1f))

private fun leaveWave(time: Float, index: Int): Float = Curves.settle.transform(((time * LEAVE_SPAN - index * LEAVE_STAGGER) / LEAVE_CHAR_MILLIS).coerceIn(0f, 1f))

private fun androidx.compose.ui.graphics.GraphicsLayerScope.waveIn(shown: Float) {
    alpha = shown
    translationY = CHAR_RISE * (1f - shown) * density
}

@Composable
private fun WaveText(text: String, style: TextStyle, first: Int, time: () -> Float, gone: () -> Float, modifier: Modifier = Modifier) {
    Row(modifier) {
        text.forEachIndexed { index, character ->
            BasicText(character.toString(), Modifier.leaveUp() { leaveWave(gone(), index) }.graphicsLayer { waveIn(lineWave(time(), first + index)) }, style = style)
        }
    }
}

@Composable
private fun Digit(character: Char, style: TextStyle, cell: Int, carry: Long, leave: () -> Float, enter: () -> Float) {
    var shown by remember { mutableStateOf(character) }
    var leaving by remember { mutableStateOf<Char?>(null) }
    val roll = remember { Animatable(1f) }
    LaunchedEffect(character) {
        if (character == shown) return@LaunchedEffect
        /* A carry rolled every changed figure on the same frame, so 08:59 to 09:00 flipped as one block; each figure waits on the one to its right. */
        delay(carry)
        leaving = shown
        shown = character
        roll.snapTo(0f)
        roll.animateTo(1f, spring(dampingRatio = TICK_DAMPING, stiffness = TICK_STIFFNESS))
        leaving = null
    }
    val width = with(LocalDensity.current) { cell.toDp() }
    Box(Modifier.leaveUp(leave).width(width).tick { 1f - enter() }, contentAlignment = Alignment.Center) {
        leaving?.let { BasicText(it.toString(), Modifier.tick { -roll.value }, style = style) }
        BasicText(shown.toString(), Modifier.tick { 1f - roll.value }, style = style)
    }
}

/* The figures slid a short way and cross-faded flat, so a tick read as a flicker; each rolls a full figure's height through a blur, the old one leaving upward as the new one settles in from below. */
internal fun Modifier.tick(away: () -> Float): Modifier = graphicsLayer {
    val distance = away()
    val off = kotlin.math.abs(distance).coerceAtMost(1f)
    translationY = distance * size.height * TICK_TRAVEL
    alpha = 1f - off
    scaleY = 1f - off * TICK_SQUASH
    val radius = off * TICK_BLUR * density
    renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
}

/* The characters were sliced off at their own tops and read as cut rather than leaving, then faded out under the status bar; each rises whole past the top edge of the screen. */
private fun Modifier.leaveUp(leave: () -> Float): Modifier = composed {
    val rest = remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val scale = remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    this
        .onGloballyPositioned {
            if (leave() > 0f || it.size.height <= 0) return@onGloballyPositioned
            val bounds = it.boundsInRoot()
            rest.value = bounds
            scale.floatValue = (bounds.height / it.size.height).coerceAtLeast(0.1f)
        }
        .graphicsLayer {
            val left = leave()
            if (left <= 0f) return@graphicsLayer
            /* The rise was measured unscaled under the clock's shrinking layer, so the figures stopped short of the edge and lingered there; it is the on-screen distance past the edge over the layer's scale, with room for the scale still falling and the curve's overshoot. */
            translationY = -left * rest.value.bottom / scale.floatValue * LEAVE_ROOM_PAST
        }
}

private const val MENU_CLOCK_RISE = 36f
private const val CLOCK_LEFT = 24f
private const val CLOCK_SIZE = 5.6f
private const val CLOCK_LINE = 0.8f
private const val SECONDS_SHARE = 0.4f
private const val SECONDS_LINE = 0.76f
private const val DATE_INSET = 4f
private const val DATE_GAP = 2f
private const val CLOCK_SHRINK = 0.3f
private const val ROW_CLOSE = 12f
private const val SECONDS_OPEN = 14f
private const val ROW_BOUNCE = 0.4f
private const val LEAVE_STAGGER = 18L
private const val LEAVE_ROOM_PAST = 1.3f
private const val LEAVE_CHAR_MILLIS = 1500L
fun characterBackdrop() = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = BACKDROP_ALPHA), androidx.compose.ui.geometry.Offset.Zero, BACKDROP_BLUR * Island.density)

private const val BACKDROP_ALPHA = 0.35f
private const val BACKDROP_BLUR = 6f
private const val LEAVE_SPAN = 16 * LEAVE_STAGGER + LEAVE_CHAR_MILLIS
private const val CLOCK_LEAVE_STAGGER = 50L
private const val SECONDS_GAP = 10f
/* The minutes stood a full line under the hours and the two read as apart; they tuck up under them. */
private const val MINUTES_TUCK = 0.14f
private const val LINE_FORM_GAP = 14f
private const val LINE_GROW_LIMIT = 1.3f
private const val FOCUS_CARD_GAP = 16f
private const val LAST_DIGIT = 5
private const val CARRY_STAGGER = 50L
internal const val TICK_DAMPING = 0.78f
internal const val TICK_STIFFNESS = 260f
private const val TICK_TRAVEL = 0.7f
private const val TICK_SQUASH = 0.2f
private const val TICK_BLUR = 6f
private const val LINE_GAP = 8f
private const val WEATHER_RAISE = 6f
private const val WEATHER_ROW_GAP = 2f
private const val WEATHER_ROW_SPACE = 6f
private const val LINE_SIZE = 0.85f
private const val DIGIT_STAGGER = 70L
private const val DIGIT_MILLIS = 560L
private const val CLOCK_SPAN = 5 * DIGIT_STAGGER + DIGIT_MILLIS
private const val CHAR_STAGGER = 16L
private const val CHAR_MILLIS = 380L
private const val LINE_CHARS = 40
private const val LINE_SPAN = LINE_CHARS * CHAR_STAGGER + CHAR_MILLIS
private const val CHAR_RISE = 10f
private const val LINE_DELAY = 90L
/* The notifications drop out of Main once the clock has begun to rise, so the two read as one entry rather than one stamp. */
private const val MENU_DELAY = 140L
/* The clock and the cards came in with the Now pill's pop, so the pill read as already there behind them; they wait for it to have popped half way (NowBubble.popIn over UNROLL_POP). */
private const val NOW_LEAD = 150L
/* Opening is refused while the last close is still flying home, so a wake straight after a screen-off asks again until it is let through. */
private const val MENU_RETRY = 200L
private const val MENU_ATTEMPTS = 10
/* The elements leave from where the unlock swipe lifted them, so the lift stands until they are gone and is cleared before the menu can be opened again off the bar. */
private const val LIFT_HELD = 600L
private const val CLOCK_LIFT = 0.6f
private const val WEATHER_LIFT = 0.15f
