package com.v.island.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.v.island.vas.Curves
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val DOTS = 420
private const val TURN_SECONDS = 12f
private const val TILT = 0.38f
private const val PROTRUDE = 0.26f
private const val BODY = 1.16f
private const val THINK_RAMP = 700
private const val ENTER_MILLISECONDS = 560
const val ORB_LEAVE_MILLISECONDS = 1100
private const val DOT_STIFFNESS = 260f
private const val DOT_DAMPING = 0.6f
private const val CHAT_REPEL = 900f
private const val CHAT_BOUNCE = 0.5f
private const val DOT_STEP = 1f / 120f
private const val SPIKE_REACH = 0.32f
private const val SPIKE_SPEED = 2.6f
private const val SPIKE_SHARPNESS = 12
private const val SPIKE_SHARE = 0.3f
private const val BREATH_SPEED = 2.4f
private const val BREATH_DEPTH = 0.035f
private const val ENTER_SPREAD = 1.4f
private const val LEAVE_SWELL = 0.22f
private const val LEAVE_SPREAD = 1.2f
private const val LEAVE_TURN = 0.35f
private const val BACK = 1.70158f
private const val RING_DOTS = 56
private const val RING_REACH = 1.24f
private const val RING_TILT = 0.55f
private const val RING_TURN_SECONDS = 6f
private const val RING_PERIOD = 0.9f
private const val RING_STEP = 2f
private const val RING_MOVE_SHARE = 0.55f
private const val RING_JAM = 0.35f
private val DOT = 1.7.dp
private val CHAT_REPEL_RANGE = 4.dp

enum class OrbState(val label: String) {
    Off(""),
    Starting("Starting"),
    Thinking("Thinking"),
    Checking("Checking"),
}

private class Point(val x: Float, val y: Float, val z: Float, val seed: Float)

private fun fibonacciSphere(): List<Point> {
    val golden = PI.toFloat() * (3f - sqrt(5f))
    return List(DOTS) { index ->
        val y = 1f - 2f * (index + 0.5f) / DOTS
        val ring = sqrt(1f - y * y)
        val angle = golden * index
        Point(cos(angle) * ring, y, sin(angle) * ring, (index * 0.618f) % 1f)
    }
}

/* How far a dot stands out while thinking: slow travelling swells over the surface, sharpened so they rise as separate bubbles rather than a wave. */
private fun bubble(point: Point, seconds: Float): Float {
    val swell = sin(point.x * 3.1f + seconds * 3.2f + point.seed * 2f) * sin(point.y * 2.7f - seconds * 2.4f) +
        0.6f * sin(point.z * 3.7f + seconds * 3.9f) + 0.35f * sin(seconds * 5.2f + point.seed * 6.28f)
    return ((swell + 0.3f) / 1.9f).coerceIn(0f, 1f).pow(3)
}

/* Every dot spiked once per cycle, which read as too many at once; each cycle now draws a fresh third of the dots, switching while a dot is flat so none pops. */
private fun spike(point: Point, seconds: Float): Float {
    val phase = seconds * SPIKE_SPEED + point.seed * 37f
    val cycle = floor(phase / (2f * PI.toFloat()))
    val draw = sin(cycle * 12.9898f + point.seed * 78.233f) * 43758.547f
    if (draw - floor(draw) >= SPIKE_SHARE) return 0f
    return sin(phase).coerceAtLeast(0f).pow(SPIKE_SHARPNESS)
}

private fun ringTravel(seconds: Float, index: Int): Float {
    val jam = RING_JAM * RING_PERIOD * (1f + sin(4f * PI.toFloat() * index / RING_DOTS)) / 2f
    val periods = (seconds - jam) / RING_PERIOD
    val move = ((periods - floor(periods)) / RING_MOVE_SHARE).coerceIn(0f, 1f)
    return RING_STEP * (floor(periods) + move * move * (3f - 2f * move))
}

private fun DrawScope.drawRing(accent: Color, centre: Offset, radius: Float, seconds: Float, share: Float, isFront: Boolean) {
    if (share <= 0f) return
    val precession = seconds / RING_TURN_SECONDS * 2f * PI.toFloat()
    val precessionCos = cos(precession)
    val precessionSin = sin(precession)
    val tiltCos = cos(TILT)
    val tiltSin = sin(TILT)
    val reach = radius * RING_REACH
    val dot = DOT.toPx()
    for (index in 0 until RING_DOTS) {
        val angle = 2f * PI.toFloat() * (index + ringTravel(seconds, index)) / RING_DOTS
        val bandY = -sin(angle) * sin(RING_TILT)
        val bandZ = sin(angle) * cos(RING_TILT)
        val x = cos(angle) * precessionCos + bandZ * precessionSin
        val z = -cos(angle) * precessionSin + bandZ * precessionCos
        val y = bandY * tiltCos - z * tiltSin
        val depth = bandY * tiltSin + z * tiltCos
        if ((depth >= 0f) != isFront) continue
        val near = (depth + 1f) / 2f
        val color = accent.copy(alpha = ((0.15f + 0.85f * near.pow(1.6f)) * accent.alpha * share).coerceIn(0f, 1f))
        drawCircle(color, dot * (0.6f + 0.6f * near) * share, Offset(centre.x + x * reach, centre.y + y * reach))
    }
}

private fun popOf(share: Float): Float {
    val past = share - 1f
    return 1f + (BACK + 1f) * past * past * past + BACK * past * past
}

/* The orb grew in and out as one surface; it fades in with its dots popping from the middle outwards, and each dot leaves by swelling outwards before it falls in on the centre, the outermost first. */
private fun leaveReach(share: Float): Float = if (share < LEAVE_TURN) {
    val out = share / LEAVE_TURN
    1f + LEAVE_SWELL * (1f - (1f - out) * (1f - out))
} else {
    val fall = (share - LEAVE_TURN) / (1f - LEAVE_TURN)
    (1f + LEAVE_SWELL) * (1f - fall * fall)
}

@Composable
fun Orb(accent: Color, orbState: OrbState, isShown: Boolean, presence: () -> Float, chatTop: () -> Float, modifier: Modifier) {
    val enter = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    /* Reopening the chat while the orb was leaving snapped it back to an empty sphere and grew it in again; a half-left orb now plays its leave backwards from where it stands, and only one that had fully gone enters afresh. */
    LaunchedEffect(isShown) {
        if (isShown) {
            if (leave.value >= 1f || enter.value <= 0f) {
                leave.snapTo(0f)
                enter.snapTo(0f)
            }
            launch { leave.animateTo(0f, tween((ORB_LEAVE_MILLISECONDS * leave.value).toInt(), easing = LinearEasing)) }
            enter.animateTo(1f, tween((ENTER_MILLISECONDS * (1f - enter.value)).toInt(), easing = LinearEasing))
        } else {
            leave.animateTo(1f, tween((ORB_LEAVE_MILLISECONDS * (1f - leave.value)).toInt(), easing = LinearEasing))
        }
    }
    val points = remember { fibonacciSphere() }
    val start = remember { System.currentTimeMillis() }
    val now by produceState(0L) {
        while (true) value = withFrameMillis { System.currentTimeMillis() - start }
    }
    val thinking by animateFloatAsState(if (orbState == OrbState.Thinking) 1f else 0f, tween(THINK_RAMP, easing = Curves.split), label = "orbThinking")
    val starting by animateFloatAsState(if (orbState == OrbState.Starting) 1f else 0f, tween(THINK_RAMP, easing = Curves.split), label = "orbStarting")
    val checking by animateFloatAsState(if (orbState == OrbState.Checking) 1f else 0f, tween(THINK_RAMP, easing = Curves.split), label = "orbChecking")
    val moving by animateFloatAsState(if (orbState == OrbState.Off) 0f else 1f, tween(THINK_RAMP, easing = Curves.split), label = "orbMoving")
    val turnClock = remember { floatArrayOf(0f, 0f) }
    val boxTop = remember { floatArrayOf(Float.NaN) }
    val dotTop = remember { FloatArray(DOTS) { Float.NaN } }
    val dotSpeed = remember { FloatArray(DOTS) }
    val dotDrop = remember { FloatArray(DOTS) }
    val lastTarget = remember { floatArrayOf(Float.NaN) }
    Canvas(modifier.onGloballyPositioned { boxTop[0] = it.positionInRoot().y }) {
        val seconds = now / 1000f
        val radius = size.minDimension / 2f / BODY * 0.92f
        /* Its leave ran on a clock of its own, so a close that finished first took the orb away mid-leave and the next open started it from nothing; it leaves at least as far as the close has pulled, and so follows the pull both ways. */
        val leaving = maxOf(leave.value, 1f - presence())
        val shown = enter.value.coerceIn(0f, 1f) * (1f - leaving)
        if (shown <= 0f) return@Canvas
        val elapsed = (seconds - turnClock[0]).coerceIn(0f, 0.1f)
        turnClock[1] += elapsed
        turnClock[0] = seconds
        val target = boxTop[0].takeIf { !it.isNaN() } ?: 0f
        val targetSpeed = if (lastTarget[0].isNaN() || elapsed <= 0f) 0f else (target - lastTarget[0]) / elapsed
        lastTarget[0] = target
        val floor = chatTop() - size.height / 2f - DOT.toPx()
        val repelRange = CHAT_REPEL_RANGE.toPx()
        var left = elapsed
        while (left > 0f) {
            val step = minOf(left, DOT_STEP)
            left -= step
            points.forEachIndexed { index, point ->
                if (dotTop[index].isNaN() || enter.value <= 0f) {
                    dotTop[index] = target
                    dotSpeed[index] = 0f
                    return@forEachIndexed
                }
                /* Stiffnesses 0.55–1.45× apart let the quick dots overshoot while the slow ones still trailed, so at the start and end of a move the sphere ran two ways at once; the spread is narrowed and the spring damped harder. */
                val stiffness = DOT_STIFFNESS * (0.8f + 0.4f * point.seed)
                val room = floor - dotDrop[index] - (dotTop[index] - target)
                val repel = if (room < repelRange) CHAT_REPEL * (repelRange - room) else 0f
                dotSpeed[index] += (stiffness * (target - dotTop[index]) - 2f * DOT_DAMPING * sqrt(stiffness) * dotSpeed[index] - repel) * step
                dotTop[index] += dotSpeed[index] * step
                val lowest = target + floor - dotDrop[index]
                if (dotTop[index] > lowest) {
                    dotTop[index] = lowest
                    val towards = dotSpeed[index] - targetSpeed
                    if (towards > 0f) dotSpeed[index] = targetSpeed - CHAT_BOUNCE * towards
                }
            }
        }
        val breath = 1f + BREATH_DEPTH * moving * sin(seconds * BREATH_SPEED)
        val centre = Offset(size.width / 2f, size.height / 2f)
        val turn = turnClock[1] / TURN_SECONDS * 2f * PI.toFloat()
        val turnCos = cos(turn)
        val turnSin = sin(turn)
        val tiltCos = cos(TILT)
        val tiltSin = sin(TILT)
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = (0.16f + 0.1f * thinking) * shown), Color.Transparent), centre, radius * 1.35f), radius * 1.35f, centre)
        val dot = DOT.toPx()
        drawRing(accent, centre, radius, seconds, checking * shown, isFront = false)
        for (pass in 0..1) {
            points.forEachIndexed { index, point ->
                val lag = (dotTop[index] - target).takeIf { !it.isNaN() } ?: 0f
                val x = point.x * turnCos + point.z * turnSin
                val z = -point.x * turnSin + point.z * turnCos
                val y = point.y * tiltCos - z * tiltSin
                val depth = point.y * tiltSin + z * tiltCos
                if ((depth >= 0f) != (pass == 1)) return@forEachIndexed
                val middle = sqrt(x * x + y * y).coerceIn(0f, 1f)
                val own = (enter.value * (1f + ENTER_SPREAD) - middle * ENTER_SPREAD).coerceIn(0f, 1f)
                if (own <= 0f) return@forEachIndexed
                val pop = popOf(own)
                val gone = (leaving * (1f + LEAVE_SPREAD) - (1f - middle) * LEAVE_SPREAD).coerceIn(0f, 1f)
                val near = (depth + 1f) / 2f
                val rise = thinking * bubble(point, seconds)
                val extruded = starting * spike(point, seconds)
                val surface = radius * (1f + PROTRUDE * rise) * breath * leaveReach(gone)
                val reach = surface * (1f + SPIKE_REACH * extruded)
                dotDrop[index] = y * surface
                val color = accent.copy(alpha = ((0.12f + 0.88f * near.pow(1.6f)) * accent.alpha * own.coerceIn(0f, 1f) * (1f - gone)).coerceIn(0f, 1f))
                val tip = Offset(centre.x + x * reach, centre.y + lag + y * reach)
                if (extruded > 0.02f) drawLine(color, Offset(centre.x + x * surface, centre.y + lag + y * surface), tip, dot * (0.5f + 0.5f * near) * extruded, StrokeCap.Round)
                drawCircle(color, dot * (0.5f + 0.5f * near) * (1f + 0.9f * rise) * pop.coerceAtLeast(0f), tip)
            }
        }
        drawRing(accent, centre, radius, seconds, checking * shown, isFront = true)
    }
}
