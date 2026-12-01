package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.v.island.vas.Curves
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/* The stage is rebuilt while it is hidden, so a wake entrance has to wait for it to show, and a stage shown for a dark arrival is not a wake. */
@Composable
private fun rememberWakeStep(step: suspend () -> Unit): Boolean {
    val isWaking = remember { Island.isWaking }
    LaunchedEffect(Island.isStageHidden) {
        if (!isWaking || Island.isStageHidden) return@LaunchedEffect
        step()
    }
    return isWaking
}

@Composable
fun Modifier.typedOnWake(order: Int): Modifier {
    var isTyped by remember { mutableStateOf(!Island.isWaking) }
    rememberWakeStep {
        if (Island.isWaking) delay(WAKE_TYPE_START + order * WAKE_TYPE_CHARACTER)
        isTyped = true
    }
    return graphicsLayer { alpha = if (isTyped) 1f else 0f }
}

@Composable
fun Modifier.poppedOnWake(order: Int): Modifier {
    val pop = remember { Animatable(if (Island.isWaking) 0f else 1f) }
    val turn = remember { (WAKE_TURN_FLOOR + (WAKE_TURN_CEILING - WAKE_TURN_FLOOR) * Random.nextFloat()) * if (Random.nextBoolean()) 1f else -1f }
    rememberWakeStep {
        if (!Island.isWaking) return@rememberWakeStep pop.snapTo(1f)
        delay(WAKE_POP_START + order * WAKE_POP_STAGGER)
        pop.animateTo(1f, spring(WAKE_POP_DAMPING, WAKE_POP_STIFFNESS))
    }
    return graphicsLayer {
        val value = pop.value
        scaleX = value.coerceAtLeast(0f)
        scaleY = value.coerceAtLeast(0f)
        alpha = value.coerceIn(0f, 1f)
        rotationZ = (1f - value) * turn
    }
}

suspend fun unrollIn(pop: (Float) -> Unit, widen: (Float) -> Unit, face: (Float) -> Unit) = coroutineScope {
    animate(0f, 1f, animationSpec = tween(UNROLL_POP, easing = Curves.enter)) { value, _ -> pop(value) }
    var hasFace = false
    animate(0f, 1f, animationSpec = tween(UNROLL_WIDEN, easing = Curves.grow)) { value, _ ->
        widen(value)
        if (!hasFace && value >= UNROLL_FACE_AT) {
            hasFace = true
            launch { animate(0f, 1f, animationSpec = spring(UNROLL_FACE_DAMPING, UNROLL_FACE_STIFFNESS)) { shown, _ -> face(shown) } }
        }
    }
    if (!hasFace) face(1f)
}

const val UNROLL_POP = 300
const val UNROLL_WIDEN = 380
const val UNROLL_FACE_AT = 0.8f
const val UNROLL_FACE_DAMPING = 0.45f
const val UNROLL_FACE_STIFFNESS = 520f
const val WAKE_SPAN = 1600L
private const val WAKE_TYPE_START = 120L
private const val WAKE_TYPE_CHARACTER = 55L
private const val WAKE_POP_START = 140L
private const val WAKE_POP_STAGGER = 60L
private const val WAKE_POP_DAMPING = 0.5f
private const val WAKE_POP_STIFFNESS = 420f
private const val WAKE_TURN_FLOOR = 25f
private const val WAKE_TURN_CEILING = 80f
