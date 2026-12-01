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
import androidx.compose.ui.draw.blur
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

fun lockLineBottom(): Float? = if (lockClock.isEmpty) null else lockClock.bottom - lockDigits.height

fun lockClockDrawn(): androidx.compose.ui.geometry.Rect {
    val clock = lockClock
    if (clock.isEmpty) return clock
    val swipe = Island.lockSwipe
    if (Island.appearance.isClockToPill) {
        val flight = clockFlight(0f)
        val left = clock.left + flight.x
        val top = clock.bottom - lockDigits.height + flight.y
        return androidx.compose.ui.geometry.Rect(left, top, left + lockDigits.width * flight.scale, top + lockDigits.height * flight.scale)
    }
    val top = clock.top - swipe.faceRise(CLOCK_LIFT)
    val scale = 1f - swipe.faceDrive * CLOCK_SHRINK + swipe.bounce * LockSwipe.BOUNCE_SCALE
    val close = (swipe.faceDrive + swipe.bounce * ROW_BOUNCE) * ROW_CLOSE
    val digitsTop = top + clock.height - lockDigits.height
    return androidx.compose.ui.geometry.Rect(clock.left, top, maxOf(clock.right - lockDigits.width * (1f - scale), clock.left), digitsTop + (lockDigits.height - close) * scale)
}

private class ClockFlight(val x: Float, val y: Float, val scale: Float)

private fun clockFlight(popped: Float): ClockFlight {
    val swipe = Island.lockSwipe
    val reach = (swipe.travel / LockSwipe.THRESHOLD).coerceIn(0f, 1f)
    val move = Sling.smoothly((reach / FLIGHT_ARRIVE).coerceIn(0f, 1f))
    val shrink = Sling.smoothly(((reach - FLIGHT_SHRINK_FROM) / (FLIGHT_ARRIVE - FLIGHT_SHRINK_FROM)).coerceIn(0f, 1f))
    val digits = lockDigits
    if (digits.height <= 0f) return ClockFlight(0f, 0f, 1f)
    val pill = Island.clock.target()
    val fitted = pill.height * FLIGHT_FILL / digits.height
    val scale = (1f + (fitted - 1f) * shrink) * (1f - popped * POP_SHRINK)
    val restLeft = lockClock.left
    val restTop = lockClock.bottom - digits.height
    val targetLeft = pill.shift + pill.width / 2f - digits.width * scale / 2f
    val targetTop = pill.top + pill.height / 2f - digits.height * scale / 2f
    return ClockFlight((targetLeft - restLeft) * move, (targetTop - restTop) * move, scale)
}

private fun androidx.compose.ui.graphics.GraphicsLayerScope.clockFlown(popped: Float) {
    val flight = clockFlight(popped)
    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
    translationX = flight.x * density
    translationY = (flight.y + Island.lockSwipe.faceRise(CLOCK_LIFT)) * density
    scaleX = flight.scale
    scaleY = flight.scale
    alpha = 1f - popped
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
        Island.lockSwipe.reset()
        if (Island.dashboard.weather == null) Island.actions.requestWeather()
        launch { clock.animateTo(1f, tween(CLOCK_SPAN.toInt(), easing = LinearEasing)) }
        delay(LINE_DELAY)
        line.animateTo(1f, tween(LINE_SPAN.toInt(), easing = LinearEasing))
    }

    LaunchedEffect(isShown, Island.unread) {
        if (!isShown || Island.unread <= 0) return@LaunchedEffect
        delay(MENU_DELAY)
        repeat(MENU_ATTEMPTS) {
            if (bubble.size == Size.Notifications) {
                hasMenu = true
                return@LaunchedEffect
            }
            if (bubble.size.isClosed && bubble.mode != Mode.Alert) bubble.openNotifications(isAtThumb = true)
            delay(MENU_RETRY)
        }
    }

    val nowTop = Island.now.lockTop()
    LaunchedEffect(nowTop, lockClock) { if (Island.isCovered && bubble.size == Size.Notifications) bubble.fitNotifications() }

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
    val focus = Island.lockFocus.progress.coerceIn(0f, 1f)
    val now = rememberNow(1000)
    val appearance = Island.appearance
    val weather = Island.dashboard.weather
    val swipe = Island.lockSwipe
    val backdrop = characterBackdrop()
    val style = type(LINE_SIZE, Palette.textBright, Faces.mono, lineHeight = 1f).copy(shadow = backdrop)
    val time = { line.value }
    val gone = { maxOf(swipe.gone, leaving.value) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val fadeFrom = remember(context) {
        val resource = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        (if (resource > 0) context.resources.getDimensionPixelSize(resource) / Island.density else 0f) + Island.screenHeight * LEAVE_FADE_SHARE
    }
    if (weather != null) Row(
        Modifier.fillMaxWidth()
            .offset(y = (appearance.grab + appearance.compactHeight + LINE_GAP).dp)
            .rise(1f - focus)
            .graphicsLayer { translationY = -swipe.faceRise(WEATHER_LIFT) * density },
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(
            when (weather.sky) {
                "clear" -> Glyphs.weatherClear
                "rain" -> Glyphs.weatherRain
                else -> Glyphs.weatherCloud
            },
            Palette.textBright,
            Modifier.leaveUp(fadeFrom) { leaveWave(gone(), 0) }.size(15.dp).graphicsLayer { waveIn(lineWave(time(), 0)) },
        )
        WaveText(if (weather.condition.isEmpty()) "${weather.celsius.roundToInt()}°" else "${weather.celsius.roundToInt()}° ${weather.condition}", style, 1, time, gone, fadeFrom)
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
    val isClockToPill = appearance.isClockToPill
    val popped = androidx.compose.animation.core.animateFloatAsState(if (isClockToPill && swipe.isArmed) 1f else 0f, tween(POP_MILLISECONDS, easing = Curves.leave), label = "clockPop")
    Column(
        /* The date stood on a line of its own under the weather; it shares the weather's line and the clock moves up with it. */
        Modifier.offset(x = CLOCK_LEFT.dp, y = (appearance.grab + appearance.compactHeight + LINE_GAP).dp)
            .onGloballyPositioned { at ->
                val bounds = at.boundsInRoot()
                lockClock = androidx.compose.ui.geometry.Rect(bounds.left / Island.density, bounds.top / Island.density, bounds.right / Island.density, bounds.bottom / Island.density)
            }
            .rise(1f - focus)
            .graphicsLayer { translationY = -swipe.faceRise(CLOCK_LIFT) * density },
    ) {
        WaveText(date, style, 0, time, gone, fadeFrom, Modifier.padding(start = DATE_INSET.dp, bottom = DATE_GAP.dp))
        Row(Modifier.onSizeChanged { lockDigits = androidx.compose.ui.geometry.Size(it.width / Island.density, it.height / Island.density) }.graphicsLayer { if (isClockToPill) clockFlown(popped.value) else clockPulled() }, verticalAlignment = Alignment.CenterVertically) {
            val clockTime = { clock.value }
            Column {
                DigitRow(hours, timeStyle, timeCell, 0, clockTime, gone, fadeFrom, Modifier.graphicsLayer { rowPulled(0, ROW_CLOSE) })
                DigitRow(minutes, timeStyle, timeCell, 2, clockTime, gone, fadeFrom, Modifier.graphicsLayer { rowPulled(1, ROW_CLOSE) })
            }
            Column(Modifier.padding(start = SECONDS_GAP.dp)) {
                DigitRow(seconds.substring(0, 1), digitStyle, digitCell, 4, clockTime, gone, fadeFrom, Modifier.graphicsLayer { rowPulled(0, -SECONDS_OPEN) })
                DigitRow(seconds.substring(1, 2), digitStyle, digitCell, 5, clockTime, gone, fadeFrom, Modifier.graphicsLayer { rowPulled(1, -SECONDS_OPEN) })
            }
        }
    }
}

/* The clock lifted and dimmed as one block under the unlock pull; it shrinks toward its corner, its rows close up on the ones above them until the snap, and past the snap its figures roll out from the seconds to the hours instead of fading. */
private fun androidx.compose.ui.graphics.GraphicsLayerScope.clockPulled() {
    val swipe = Island.lockSwipe
    val scale = 1f - swipe.faceDrive * CLOCK_SHRINK + swipe.bounce * LockSwipe.BOUNCE_SCALE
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
private fun DigitRow(text: String, style: TextStyle, cell: Int, first: Int, time: () -> Float, gone: () -> Float, fadeFrom: Float, modifier: Modifier) {
    Row(modifier) {
        /* The figures left from the seconds to the hours; they leave from the hours to the seconds. */
        text.forEachIndexed { index, character -> key(index) { Digit(character, style, cell, (LAST_DIGIT - first - index) * CARRY_STAGGER, fadeFrom, { clockLeave(gone(), first + index) }) { clockWave(time(), first + index) } } }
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
private fun WaveText(text: String, style: TextStyle, first: Int, time: () -> Float, gone: () -> Float, fadeFrom: Float, modifier: Modifier = Modifier) {
    Row(modifier) {
        text.forEachIndexed { index, character ->
            BasicText(character.toString(), Modifier.leaveUp(fadeFrom) { leaveWave(gone(), index) }.graphicsLayer { waveIn(lineWave(time(), first + index)) }, style = style)
        }
    }
}

@Composable
private fun Digit(character: Char, style: TextStyle, cell: Int, carry: Long, fadeFrom: Float, leave: () -> Float, enter: () -> Float) {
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
    Box(Modifier.leaveUp(fadeFrom, leave).width(width).tick { 1f - enter() }, contentAlignment = Alignment.Center) {
        leaving?.let { BasicText(it.toString(), Modifier.tick { -roll.value }, style = style) }
        BasicText(shown.toString(), Modifier.tick { 1f - roll.value }, style = style)
    }
}

/* The figures slid a short way and cross-faded flat, so a tick read as a flicker; each rolls a full figure's height through a blur, the old one leaving upward as the new one settles in from below. */
private fun Modifier.tick(away: () -> Float): Modifier = graphicsLayer {
    val distance = away()
    val off = kotlin.math.abs(distance).coerceAtMost(1f)
    translationY = distance * size.height * TICK_TRAVEL
    alpha = 1f - off
    scaleY = 1f - off * TICK_SQUASH
    val radius = off * TICK_BLUR * density
    renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
}

/* The characters were sliced off at their own tops and read as cut rather than leaving; each rises to the very top of the screen and fades out from fadeFrom, so it is gone before the edge. */
private fun Modifier.leaveUp(fadeFrom: Float, leave: () -> Float): Modifier = composed {
    val rest = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    this
        .onGloballyPositioned { if (leave() <= 0f) rest.floatValue = it.positionInRoot().y / Island.density }
        .graphicsLayer {
            val left = leave()
            if (left <= 0f) return@graphicsLayer
            val top = rest.floatValue
            val travel = top + size.height / density
            translationY = -left * travel * density
            alpha = ((top - left * travel) / minOf(fadeFrom, top).coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
}

private fun Modifier.rise(shown: Float): Modifier = this
    /* The blur's default edge clipped the clock, date and weather to their own boxes, so figures rolling or lifting out under the unlock pull were cut off; the edge is unbounded. */
    .blur((RISE_BLUR * (1f - shown)).coerceAtLeast(0f).dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
    .graphicsLayer {
        alpha = shown.coerceIn(0f, 1f)
        translationY = RISE * (1f - shown) * density
    }

private const val CLOCK_LEFT = 24f
private const val FLIGHT_ARRIVE = 0.8f
private const val FLIGHT_SHRINK_FROM = 0.2f
private const val FLIGHT_FILL = 0.8f
private const val POP_SHRINK = 0.6f
private const val POP_MILLISECONDS = 140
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
private const val LEAVE_CHAR_MILLIS = 1500L
private const val LEAVE_FADE_SHARE = 0.02f
fun characterBackdrop() = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = BACKDROP_ALPHA), androidx.compose.ui.geometry.Offset.Zero, BACKDROP_BLUR * Island.density)

private const val BACKDROP_ALPHA = 0.35f
private const val BACKDROP_BLUR = 6f
private const val LEAVE_SPAN = 16 * LEAVE_STAGGER + LEAVE_CHAR_MILLIS
private const val CLOCK_LEAVE_STAGGER = 50L
private const val SECONDS_GAP = 10f
private const val LAST_DIGIT = 5
private const val CARRY_STAGGER = 50L
private const val TICK_DAMPING = 0.78f
private const val TICK_STIFFNESS = 260f
private const val TICK_TRAVEL = 0.7f
private const val TICK_SQUASH = 0.2f
private const val TICK_BLUR = 6f
private const val LINE_GAP = 8f
private const val LINE_SIZE = 0.85f
private const val RISE = 14f
private const val RISE_BLUR = 12f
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
/* Opening is refused while the last close is still flying home, so a wake straight after a screen-off asks again until it is let through. */
private const val MENU_RETRY = 200L
private const val MENU_ATTEMPTS = 10
/* The elements leave from where the unlock swipe lifted them, so the lift stands until they are gone and is cleared before the menu can be opened again off the bar. */
private const val LIFT_HELD = 600L
private const val CLOCK_LIFT = 0.6f
private const val WEATHER_LIFT = 0.15f
