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

@Stable
class LockSwipe {
    var lift by mutableFloatStateOf(0f)
        private set
    var bounce by mutableFloatStateOf(0f)
        private set
    var isArmed by mutableStateOf(false)
        private set
    private var job: Job? = null
    private var bounceJob: Job? = null

    val progress: Float get() = (lift / (THRESHOLD * FOLLOW)).coerceIn(0f, 1f)

    val scale: Float get() = 1f - progress * SHRINK + bounce * BOUNCE_SCALE

    val fade: Float get() = 1f - progress * FADE

    fun rise(share: Float): Float = lift * share + bounce * BOUNCE_RISE

    fun follow(rise: Float) {
        job?.cancel()
        val travel = rise.coerceAtLeast(0f)
        lift = if (travel <= THRESHOLD) travel * FOLLOW else THRESHOLD * FOLLOW + (travel - THRESHOLD) * PAST_FOLLOW
        val armed = travel >= THRESHOLD
        if (armed == isArmed) return
        isArmed = armed
        if (armed) {
            Haptics.play(Haptic.Snap)
            kick()
        } else Haptics.play(Haptic.Release)
    }

    fun release() {
        val from = lift
        if (isArmed && Island.isCovered) {
            job = Island.scope.launch { animate(from, from + COMMIT_PUSH, animationSpec = tween(COMMIT_MILLISECONDS, easing = Curves.leave)) { value, _ -> lift = value } }
            Island.actions.unlock()
            return
        }
        job = Island.scope.launch { animate(from, 0f, animationSpec = spring(BACK_DAMPING, BACK_STIFFNESS)) { value, _ -> lift = value } }
    }

    fun reset() {
        job?.cancel()
        bounceJob?.cancel()
        lift = 0f
        bounce = 0f
        isArmed = false
    }

    private fun kick() {
        bounceJob?.cancel()
        bounceJob = Island.scope.launch { animate(0f, 0f, KICK, spring(KICK_DAMPING, KICK_STIFFNESS)) { value, _ -> bounce = value } }
    }

    companion object {
        const val THRESHOLD = 100f
        const val FOLLOW = 0.55f
        const val PAST_FOLLOW = 0.12f
        const val SHRINK = 0.06f
        const val FADE = 0.45f
        const val BOUNCE_RISE = 8f
        const val BOUNCE_SCALE = 0.035f
        const val KICK = 18f
        const val KICK_DAMPING = 0.3f
        const val KICK_STIFFNESS = 380f
        const val BACK_DAMPING = 0.72f
        const val BACK_STIFFNESS = 420f
        const val COMMIT_PUSH = 40f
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
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        val rise = (down.position.y - change.position.y) / density
        val across = abs(change.position.x - down.position.x) / density
        if (!isClaimed) {
            if (!change.pressed) break
            if (rise > LockSwipe.SLOP && rise > across) isClaimed = true
            else if (across > LockSwipe.SLOP || -rise > LockSwipe.SLOP) break
            else continue
        }
        change.consume()
        if (!change.pressed) {
            Island.lockSwipe.release()
            break
        }
        Island.lockSwipe.follow(rise - LockSwipe.SLOP)
    }
}
