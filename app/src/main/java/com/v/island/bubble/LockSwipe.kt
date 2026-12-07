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

class NowWound(val draw: Offset, val scale: Float, val fold: Float, val face: Float, val thrown: Offset?)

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
    private var takenFace by mutableFloatStateOf(1f)
    private var tension by mutableFloatStateOf(1f)
    private var heldMilliseconds = 0L
    private var lastMoveAt = 0L
    private var thrown: Offset? = null
    private var job: Job? = null
    private var bounceJob: Job? = null

    val progress: Float get() = (travel / THRESHOLD).coerceIn(0f, 1f)

    val beyond: Float get() = ((travel - THRESHOLD) / PAST_SPAN).coerceIn(0f, 1f)

    /* A strong pull or its commit carried the clock, date and weather off in a blink; their leave follows the pull from the snap over LEAVE_REACH but never runs out faster than LEAVE_FASTEST. */
    var gone by mutableFloatStateOf(0f)
        private set
    private var goneJob: Job? = null
    private var isLeaving = false

    private fun chaseGone() {
        if (goneJob?.isActive == true) return
        goneJob = Island.scope.launch {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                val step = (now - last) / 1_000_000f / if (isLeaving) LEAVE_RELEASED else LEAVE_FASTEST
                last = now
                /* A pull past the snap drove the leave at full strength, so the first hour shot off the moment the finger moved on; the held pull moves it at PULL_EFFECT and the release finishes it at the leave's own pace. */
                val target = if (isLeaving) 1f else ((travel - LEAVE_FROM) / LEAVE_REACH).coerceIn(0f, 1f) * PULL_EFFECT
                gone = if (target > gone) minOf(target, gone + step) else maxOf(target, gone - step * LEAVE_RETURN)
                if (gone == target && travel <= 0f) break
            }
        }
    }

    /* The clock, date and weather finished their lift and shrink at the threshold and stood still through the gap before their leave, so the pull read as cut short; their effect runs over the whole reach to the leave. */
    val faceDrive: Float get() = (travel / FACE_REACH).coerceIn(0f, 1f) + gone * PAST_DRIVE

    /* The clock, date and weather slowed to PAST_FOLLOW past FACE_REACH, so they stopped a set distance up while the finger went on; they follow the whole pull. */
    fun faceRise(share: Float): Float = travel.coerceAtLeast(0f) * FOLLOW * share + bounce * BOUNCE_RISE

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
        return Offset(across * ACROSS_SHARE * tension * (travel / THRESHOLD).coerceIn(-1f, 1f), pull * tension - bounce * BOUNCE_RISE)
    }

    /* The pill stood whole and full width while it was drawn back, so the shot began from a pill rather than a drop; its readings go and it folds toward its glyph with the pull. */
    val nowFace: Float get() = if (isNowTaken) takenFace else 1f - Sling.smoothly((travel / (THRESHOLD * FACE_SPAN)).coerceIn(0f, 1f))

    val nowFold: Float get() = if (isNowTaken) 0f else Sling.smoothly(progress) * NOW_FOLD

    val nowScale: Float get() = if (isNowTaken) 1f else 1f - (1f - Sling.DRAW_SQUEEZE) * (travel / THRESHOLD).coerceIn(-1f, 1f) + bounce * BOUNCE_SCALE

    fun follow(rise: Float, sideways: Float) {
        job?.cancel()
        val now = android.os.SystemClock.uptimeMillis()
        if (travel > 0f && rise.coerceAtLeast(0f) != travel) heldMilliseconds += (now - lastMoveAt).coerceAtMost(MOVE_GAP_COUNTED)
        lastMoveAt = now
        travel = rise.coerceAtLeast(0f)
        across = sideways
        chaseGone()
        /* The pull relaxed on a timer, so a finger held still let the drawn-back pill creep up; it relaxes only over the time the finger is moving. */
        tension = 1f - (1f - TENSION_HELD) * Curves.grow.transform(((heldMilliseconds - HOLD_EASE_AFTER) / TENSION_MILLISECONDS.toFloat()).coerceIn(0f, 1f))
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
        chaseGone()
        if (isArmed && Island.isCovered) {
            thrown = velocity
            isLeaving = true
            job = Island.scope.launch { animate(from, maxOf(from, LEAVE_FROM + LEAVE_REACH), animationSpec = tween(COMMIT_MILLISECONDS, easing = Curves.leave)) { value, _ -> travel = value } }
            Island.actions.unlock()
            return
        }
        isArmed = false
        heldMilliseconds = 0L
        tension = 1f
        job = Island.scope.launch { animate(from, 0f, animationSpec = spring(BACK_DAMPING, BACK_STIFFNESS)) { value, _ -> travel = value } }
    }

    /* The Now pill flew home from its rest after the unlock, so the pull that drew it back read as unrelated to the shot; the flight takes over the drawn-back pill and the throw the finger let go with. */
    fun takeNow(): NowWound? {
        if (!isArmed || isNowTaken) return null
        val wound = NowWound(nowDraw, nowScale, nowFold, nowFace, thrown)
        takenFace = nowFace
        isNowTaken = true
        return wound
    }

    fun showTakenFace(share: Float) {
        takenFace = share
    }

    fun reset() {
        job?.cancel()
        bounceJob?.cancel()
        goneJob?.cancel()
        gone = 0f
        isLeaving = false
        travel = 0f
        across = 0f
        bounce = 0f
        isArmed = false
        isNowTaken = false
        takenFace = 1f
        heldMilliseconds = 0L
        tension = 1f
        thrown = null
    }

    private fun kick() {
        bounceJob?.cancel()
        bounceJob = Island.scope.launch { animate(0f, 0f, KICK, spring(KICK_DAMPING, KICK_STIFFNESS)) { value, _ -> bounce = value } }
    }

    companion object {
        const val THRESHOLD = 130f
        const val FACE_REACH = 190f
        const val LEAVE_FROM = THRESHOLD
        const val LEAVE_REACH = 200f
        const val LEAVE_FASTEST = 900f
        const val PULL_EFFECT = 0.1f
        const val LEAVE_RELEASED = 420f
        const val LEAVE_RETURN = 4f
        const val FOLLOW = 0.55f
        const val PAST_FOLLOW = 0.12f
        const val MOVE_GAP_COUNTED = 50L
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
        const val COMMIT_MILLISECONDS = 420
        const val FACE_SPAN = 0.6f
        const val NOW_FOLD = 0.85f
        const val HOLD_EASE_AFTER = 600
        const val TENSION_MILLISECONDS = 400
        const val TENSION_HELD = 0.55f
        const val CARDS_LIFT = 1.4f
        const val CARDS_SHRINK = 0.2f
        const val SLOP = 14f
    }
}

/* The cards dimmed away under the pull, so nothing was left to merge into Main on the unlock; they rise and shrink toward Main with the pull and never fade. */
fun Modifier.lockCardsPulled(): Modifier = graphicsLayer {
    val swipe = Island.lockSwipe
    val scale = 1f - swipe.drive * LockSwipe.CARDS_SHRINK + swipe.bounce * LockSwipe.BOUNCE_SCALE
    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
    translationY = -swipe.rise(LockSwipe.CARDS_LIFT) * density
    scaleX = scale
    scaleY = scale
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
    if (Island.lockFocus.isFocused) {
        if (Island.lockFocus.isOnPill(start)) return@awaitEachGesture
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed || (change.position.y - down.position.y) / density > LockSwipe.SLOP) {
                Island.lockFocus.release()
                break
            }
        }
        return@awaitEachGesture
    }
    val holdUntil = if (!Island.lockFocus.isFocused && Island.lockFocus.isOnSensor(start)) down.uptimeMillis + LockFocus.HOLD_MILLIS else null
    /* An upward swipe on a card at the end of the list unlocked the phone, though a swipe on a notification is meant for the notification; a swipe that starts on a card never unlocks. */
    if (Island.bubble.rowBounds.values.any { it.contains(start) }) return@awaitEachGesture
    var isClaimed = false
    val trail = ArrayList<Triple<Float, Float, Long>>()
    while (true) {
        val event = if (holdUntil != null && !isClaimed) {
            withTimeoutOrNull((holdUntil - android.os.SystemClock.uptimeMillis()).coerceAtLeast(0L)) { awaitPointerEvent(PointerEventPass.Initial) }
                ?: run {
                    Island.lockFocus.unlock()
                    return@awaitEachGesture
                }
        } else awaitPointerEvent(PointerEventPass.Initial)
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
