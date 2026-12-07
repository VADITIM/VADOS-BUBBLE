package com.v.island.vas

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

class SquircleShape(private val radius: Dp = 12.dp, private val bottomEnd: Dp = radius, private val bottomStart: Dp = radius) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        fun reachOf(corner: Dp) = min(with(density) { corner.toPx() } * SPREAD, min(size.width, size.height) / 2f)
        val top = reachOf(radius)
        val end = reachOf(bottomEnd)
        val start = reachOf(bottomStart)
        val path = Path()
        val corners = listOf(
            Corner(size.width - top, top, 0.0, top),
            Corner(size.width - end, size.height - end, 90.0, end),
            Corner(start, size.height - start, 180.0, start),
            Corner(top, top, 270.0, top),
        )
        var isFirst = true
        for (corner in corners) {
            for (step in 0..STEPS) {
                val angle = Math.toRadians(corner.start - 90.0 + 90.0 * step / STEPS)
                val cosine = cos(angle)
                val sine = sin(angle)
                val x = corner.centreX + corner.reach * sign(cosine) * abs(cosine).pow(2.0 / EXPONENT)
                val y = corner.centreY + corner.reach * sign(sine) * abs(sine).pow(2.0 / EXPONENT)
                if (isFirst) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
                isFirst = false
            }
        }
        path.close()
        return Outline.Generic(path)
    }

    private companion object {
        const val EXPONENT = 5.0
        const val STEPS = 12
        const val SPREAD = 1.8f
    }
}

private class Corner(val centreX: Float, val centreY: Float, val start: Double, val reach: Float)
