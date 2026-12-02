package com.v.island.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val DOTS = 420
private const val TURN_SECONDS = 22f
private const val TILT = 0.38f
private const val PROTRUDE = 0.16f
private const val THINK_RAMP = 700
private const val APPEAR_SPREAD = 1.6f
private val DOT = 1.7.dp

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
    val swell = sin(point.x * 3.1f + seconds * 1.9f + point.seed * 2f) * sin(point.y * 2.7f - seconds * 1.4f) +
        0.6f * sin(point.z * 3.7f + seconds * 2.3f) + 0.35f * sin(seconds * 3.1f + point.seed * 6.28f)
    return ((swell + 0.3f) / 1.9f).coerceIn(0f, 1f).pow(3)
}

@Composable
fun Orb(accent: Color, isThinking: Boolean, shown: Float, modifier: Modifier) {
    val points = remember { fibonacciSphere() }
    val start = remember { System.currentTimeMillis() }
    val now by produceState(0L) {
        while (true) value = withFrameMillis { System.currentTimeMillis() - start }
    }
    val thinking by animateFloatAsState(if (isThinking) 1f else 0f, tween(THINK_RAMP, easing = Curves.split), label = "orbThinking")
    Canvas(modifier) {
        val seconds = now / 1000f
        val radius = size.minDimension / 2f / (1f + PROTRUDE) * 0.92f
        val centre = Offset(size.width / 2f, size.height / 2f)
        val turn = seconds / TURN_SECONDS * 2f * PI.toFloat()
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
                val own = (shown * (1f + APPEAR_SPREAD) - point.seed * APPEAR_SPREAD).coerceIn(0f, 1f)
                if (own <= 0f) return@forEach
                val grown = 1f - (1f - own) * (1f - own)
                val near = (depth + 1f) / 2f
                val rise = if (thinking > 0f) thinking * bubble(point, seconds) else 0f
                val reach = radius * (1f + PROTRUDE * rise) * (0.7f + 0.3f * grown)
                drawCircle(
                    accent.copy(alpha = (0.12f + 0.88f * near.pow(1.6f)) * accent.alpha * grown),
                    dot * (0.5f + 0.5f * near) * (1f + 0.9f * rise) * grown,
                    Offset(centre.x + x * reach, centre.y + y * reach),
                )
            }
        }
    }
}
