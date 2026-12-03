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
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import kotlin.math.PI
import kotlin.math.cos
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
const val ORB_LEAVE_MILLISECONDS = 460
private const val SPIKE_REACH = 0.32f
private const val SPIKE_SPEED = 2.6f
private const val SPIKE_SHARPNESS = 12
private const val BREATH_SPEED = 2.4f
private const val BREATH_DEPTH = 0.035f
private const val ENTER_SPREAD = 1.4f
private const val LEAVE_SWELL = 0.22f
private const val LEAVE_TURN = 0.35f
private const val BACK = 1.70158f
private val DOT = 1.7.dp

enum class OrbState(val label: String) {
    Off(""),
    Starting("Starting"),
    Thinking("Thinking"),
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

private fun spike(point: Point, seconds: Float): Float = sin(seconds * SPIKE_SPEED + point.seed * 37f).coerceAtLeast(0f).pow(SPIKE_SHARPNESS)

private fun popOf(share: Float): Float {
    val past = share - 1f
    return 1f + (BACK + 1f) * past * past * past + BACK * past * past
}

/* The orb grew in and out as one surface; it fades in with its dots popping from the middle outwards, and leaves by swelling outwards before it falls in on its centre. */
private fun leaveReach(share: Float): Float = if (share < LEAVE_TURN) {
    val out = share / LEAVE_TURN
    1f + LEAVE_SWELL * (1f - (1f - out) * (1f - out))
} else {
    val fall = (share - LEAVE_TURN) / (1f - LEAVE_TURN)
    (1f + LEAVE_SWELL) * (1f - fall * fall)
}

@Composable
fun Orb(accent: Color, orbState: OrbState, isShown: Boolean, modifier: Modifier) {
    val enter = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    LaunchedEffect(isShown) {
        if (isShown) {
            leave.snapTo(0f)
            enter.snapTo(0f)
            enter.animateTo(1f, tween(ENTER_MILLISECONDS, easing = LinearEasing))
        } else {
            leave.animateTo(1f, tween(ORB_LEAVE_MILLISECONDS, easing = LinearEasing))
        }
    }
    val points = remember { fibonacciSphere() }
    val start = remember { System.currentTimeMillis() }
    val now by produceState(0L) {
        while (true) value = withFrameMillis { System.currentTimeMillis() - start }
    }
    val thinking by animateFloatAsState(if (orbState == OrbState.Thinking) 1f else 0f, tween(THINK_RAMP, easing = Curves.split), label = "orbThinking")
    val starting by animateFloatAsState(if (orbState == OrbState.Starting) 1f else 0f, tween(THINK_RAMP, easing = Curves.split), label = "orbStarting")
    val moving by animateFloatAsState(if (orbState == OrbState.Off) 0f else 1f, tween(THINK_RAMP, easing = Curves.split), label = "orbMoving")
    val turnClock = remember { floatArrayOf(0f, 0f) }
    Canvas(modifier) {
        val seconds = now / 1000f
        val radius = size.minDimension / 2f / BODY * 0.92f
        val shown = enter.value.coerceIn(0f, 1f) * (1f - leave.value)
        if (shown <= 0f) return@Canvas
        turnClock[1] += (seconds - turnClock[0]).coerceIn(0f, 0.1f) * moving
        turnClock[0] = seconds
        val reachShare = leaveReach(leave.value) * (1f + BREATH_DEPTH * moving * sin(seconds * BREATH_SPEED))
        val centre = Offset(size.width / 2f, size.height / 2f)
        val turn = turnClock[1] / TURN_SECONDS * 2f * PI.toFloat()
        val turnCos = cos(turn)
        val turnSin = sin(turn)
        val tiltCos = cos(TILT)
        val tiltSin = sin(TILT)
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = (0.16f + 0.1f * thinking) * shown), Color.Transparent), centre, radius * 1.35f), radius * 1.35f, centre)
        val dot = DOT.toPx()
        for (pass in 0..1) {
            points.forEach { point ->
                val x = point.x * turnCos + point.z * turnSin
                val z = -point.x * turnSin + point.z * turnCos
                val y = point.y * tiltCos - z * tiltSin
                val depth = point.y * tiltSin + z * tiltCos
                if ((depth >= 0f) != (pass == 1)) return@forEach
                val middle = sqrt(x * x + y * y).coerceIn(0f, 1f)
                val own = (enter.value * (1f + ENTER_SPREAD) - middle * ENTER_SPREAD).coerceIn(0f, 1f)
                if (own <= 0f) return@forEach
                val pop = popOf(own)
                val near = (depth + 1f) / 2f
                val rise = thinking * bubble(point, seconds)
                val extruded = starting * spike(point, seconds)
                val surface = radius * (1f + PROTRUDE * rise) * reachShare
                val reach = surface * (1f + SPIKE_REACH * extruded)
                val color = accent.copy(alpha = ((0.12f + 0.88f * near.pow(1.6f)) * accent.alpha * own.coerceIn(0f, 1f) * (1f - leave.value)).coerceIn(0f, 1f))
                val tip = Offset(centre.x + x * reach, centre.y + y * reach)
                if (extruded > 0.02f) drawLine(color, Offset(centre.x + x * surface, centre.y + y * surface), tip, dot * (0.5f + 0.5f * near) * extruded, StrokeCap.Round)
                drawCircle(color, dot * (0.5f + 0.5f * near) * (1f + 0.9f * rise) * pop.coerceAtLeast(0f), tip)
            }
        }
    }
}
