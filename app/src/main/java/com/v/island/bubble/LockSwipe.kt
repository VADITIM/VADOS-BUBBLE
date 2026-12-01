package com.v.island.bubble

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import com.v.island.vas.Curves
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

class NowWound(val draw: Offset, val scale: Float, val thrown: Offset?)

@Stable
class LockSwipe {
    var travel by mutableFloatStateOf(0f)
        private set
    private var across by mutableFloatStateOf(0f)
    var bounce by mutableFloatStateOf(0f)
        private set
    var isArmed by mutableStateOf(false)
        private set
    private var isNowTaken by mutableStateOf(false)
    private var thrown: Offset? = null
    private var job: Job? = null
    private var bounceJob: Job? = null

    val progress: Float get() = (travel / THRESHOLD).coerceIn(0f, 1f)

    val beyond: Float get() = ((travel - THRESHOLD) / PAST_SPAN).coerceIn(0f, 1f)

    val drive: Float get() = progress + beyond * PAST_DRIVE

    private val lift: Float get() {
        val reach = travel.coerceAtLeast(0f)
        return if (reach <= THRESHOLD) reach * FOLLOW else THRESHOLD * FOLLOW + (reach - THRESHOLD) * PAST_FOLLOW
    }

    val scale: Float get() = 1f - drive * SHRINK + bounce * BOUNCE_SCALE

    val fade: Float get() = 1f - beyond

    fun rise(share: Float): Float = lift * share + bounce * BOUNCE_RISE

    val nowDraw: Offset get() {
        if (isNowTaken) return Offset.Zero
        val pull = if (travel <= THRESHOLD) travel * DRAW_SHARE else THRESHOLD * DRAW_SHARE + (travel - THRESHOLD) * DRAW_PAST
        return Offset(-across * ACROSS_SHARE * (travel / THRESHOLD).coerceIn(-1f, 1f), pull - bounce * BOUNCE_RISE)
    }

    val nowScale: Float get() = if (isNowTaken) 1f else 1f - (1f - Sling.DRAW_SQUEEZE) * (travel / THRESHOLD).coerceIn(-1f, 1f) + bounce * BOUNCE_SCALE

    fun follow(rise: Float, sideways: Float) {
        job?.cancel()
        travel = rise.coerceAtLeast(0f)
        across = sideways
        val armed = travel >= THRESHOLD
        if (armed == isArmed) return
        isArmed = armed
        if (armed) {
            Haptics.play(Haptic.Snap)
            kick()
        } else Haptics.play(Haptic.Release)
    }

    fun release(velocity: Offset?) {
        val from = travel
        if (isArmed && Island.isCovered) {
            thrown = velocity
            job = Island.scope.launch { animate(from, maxOf(from, THRESHOLD + PAST_SPAN), animationSpec = tween(COMMIT_MILLISECONDS, easing = Curves.leave)) { value, _ -> travel = value } }
            Island.actions.unlock()
            return
        }
        isArmed = false
        job = Island.scope.launch { animate(from, 0f, animationSpec = spring(BACK_DAMPING, BACK_STIFFNESS)) { value, _ -> travel = value } }
    }

    /* The Now pill flew home from its rest after the unlock, so the pull that drew it back read as unrelated to the shot; the flight takes over the drawn-back pill and the throw the finger let go with. */
    fun takeNow(): NowWound? {
        if (!isArmed || isNowTaken) return null
        val wound = NowWound(nowDraw, nowScale, thrown)
        isNowTaken = true
        return wound
    }

    fun reset() {
        job?.cancel()
        bounceJob?.cancel()
        travel = 0f
        across = 0f
        bounce = 0f
        isArmed = false
        isNowTaken = false
        thrown = null
    }

    private fun kick() {
        bounceJob?.cancel()
        bounceJob = Island.scope.launch { animate(0f, 0f, KICK, spring(KICK_DAMPING, KICK_STIFFNESS)) { value, _ -> bounce = value } }
    }

    companion object {
        const val THRESHOLD = 100f
        const val FOLLOW = 0.55f
        const val PAST_FOLLOW = 0.12f
        const val PAST_SPAN = 120f
        const val PAST_DRIVE = 0.6f
        const val SHRINK = 0.06f
        const val BOUNCE_RISE = 8f
        const val BOUNCE_SCALE = 0.035f
        const val KICK = 18f
        const val KICK_DAMPING = 0.3f
        const val KICK_STIFFNESS = 380f
        const val BACK_DAMPING = 0.38f
        const val BACK_STIFFNESS = 520f
        const val DRAW_SHARE = 0.4f
        const val DRAW_PAST = 0.06f
        const val ACROSS_SHARE = 0.3f
        const val COMMIT_MILLISECONDS = 260
        const val SLOP = 14f
    }
}

fun Modifier.lockLifted(share: Float): Modifier = graphicsLayer {
    val swipe = Island.lockSwipe
    translationY = -swipe.rise(share) * density
    scaleX = swipe.scale
    scaleY = swipe.scale
    alpha = swipe.fade
}

/* Every touch on the cover reaches the stage, and the cards, the Now pill and the menu each read their own; the unlock swipe is read ahead of all of them and taken only once it is clearly upward and did not start on a card, which scrolls the list instead. */
suspend fun PointerInputScope.followUnlock() = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!Island.isCovered || Island.isStageHidden) return@awaitEachGesture
    val start = Offset(down.position.x / density, down.position.y / density)
    if (Island.bubble.rowBounds.values.any { it.contains(start) }) return@awaitEachGesture
    var isClaimed = false
    val trail = ArrayList<Triple<Float, Float, Long>>()
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        val rise = (down.position.y - change.position.y) / density
        val sideways = (change.position.x - down.position.x) / density
        if (!isClaimed) {
            if (!change.pressed) break
            if (rise > LockSwipe.SLOP && rise > abs(sideways)) isClaimed = true
            else if (abs(sideways) > LockSwipe.SLOP || -rise > LockSwipe.SLOP) break
            else continue
        }
        change.consume()
        trail.add(Triple(change.position.x / density, change.position.y / density, change.uptimeMillis))
        if (!change.pressed) {
            Island.lockSwipe.release(Sling.throwOf(trail))
            break
        }
        Island.lockSwipe.follow(rise - LockSwipe.SLOP, sideways)
    }
}
