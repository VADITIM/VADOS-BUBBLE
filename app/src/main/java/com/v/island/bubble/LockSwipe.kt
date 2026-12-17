package com.v.island.bubble

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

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
    var flick = 0f
        private set
    private var job: Job? = null
    private var bounceJob: Job? = null
    var creep by mutableFloatStateOf(0f)
        private set
    private var creepJob: Job? = null
    private var isHumming = false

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

    /* How much of its way to Main a card is drawn by the pull: it keeps growing with every dp the finger travels but never arrives while held, so the card is never pinned at a set size. */
    val reach: Float get() = CARD_REACH * (1f - exp(-travel.coerceAtLeast(0f) / CARD_REACH_SPAN))

    private val lift: Float get() {
        val reach = travel.coerceAtLeast(0f)
        return if (reach <= THRESHOLD) reach * FOLLOW else THRESHOLD * FOLLOW + (reach - THRESHOLD) * PAST_FOLLOW
    }

    val scale: Float get() = 1f - drive * SHRINK + bounce * BOUNCE_SCALE

    /* Every card read the pull's travel in its draw, so all of them repainted their text on every frame of the pull though their fade only moves past the snap; they are told only when the fade itself changes. */
    val fade: Float by derivedStateOf { 1f - beyond }

    fun rise(share: Float): Float = lift * share + bounce * BOUNCE_RISE

    val nowDraw: Offset get() {
        if (isNowTaken) return Offset.Zero
        val pull = if (travel <= THRESHOLD) travel * DRAW_SHARE else THRESHOLD * DRAW_SHARE + (travel - THRESHOLD) * DRAW_PAST
        return Offset(across * ACROSS_SHARE * tension * (travel / THRESHOLD).coerceIn(-1f, 1f), pull * tension - bounce * BOUNCE_RISE)
    }

    /* The pill stood whole and full width while it was drawn back, so the shot began from a pill rather than a drop; its readings go and it folds toward its glyph with the pull. */
    val nowFace: Float by derivedStateOf { if (isNowTaken) takenFace else 1f - Sling.smoothly((travel / (THRESHOLD * FACE_SPAN)).coerceIn(0f, 1f)) }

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
        if (travel > 0f && !isHumming) {
            isHumming = true
            Haptics.startHum(Island.scope) { if (isArmed || travel <= 0f) 0f else HUM_FLOOR + (HUM_PEAK - HUM_FLOOR) * progress }
        }
        val armed = travel >= THRESHOLD
        if (armed == isArmed) return
        isArmed = armed
        if (armed) {
            Haptics.play(Haptic.Snap)
            kick()
        } else Haptics.play(Haptic.Release)
    }

    fun release(velocity: Offset?) {
        stopHum()
        val from = travel
        chaseGone()
        /* The released pull played a fixed 420ms leave whatever the finger had done, so a flick and a slow lift ended alike and the cards set off on a clock of their own; the pull carries on as a spring at the finger's own speed, and the cards take that speed with them. */
        flick = if (isArmed) (-(velocity?.y ?: 0f) * 1000f).coerceIn(0f, FLICK_CAP) else 0f
        if (isArmed && Island.isCovered) {
            thrown = velocity
            isLeaving = true
            job = Island.scope.launch { animate(from, maxOf(from, LEAVE_FROM + LEAVE_REACH), flick, spring(COMMIT_DAMPING, COMMIT_STIFFNESS)) { value, _ -> travel = value } }
            Island.actions.unlock()
            return
        }
        isArmed = false
        heldMilliseconds = 0L
        tension = 1f
        job = Island.scope.launch { animate(from, 0f, animationSpec = spring(BACK_DAMPING, BACK_STIFFNESS)) { value, _ -> travel = value } }
    }

    /* The Now pill flew home from its rest after the unlock, so the pull that drew it back read as unrelated to the shot; the flight takes over the drawn-back pill and the throw the finger let go with. */
    /* A hold on the sensor stood the lock screen still until it unlocked at once; the wallpaper creeps up while it is held and the unlock's slide-out carries on from there. */
    fun creepUp() {
        isHumming = true
        Haptics.startHum(Island.scope) { HUM_FLOOR + (HUM_PEAK - HUM_FLOOR) * creep / HOLD_CREEP }
        creepJob?.cancel()
        creepJob = Island.scope.launch { animate(creep, HOLD_CREEP, animationSpec = tween(LockFocus.HOLD_MILLIS.toInt(), easing = Curves.enter)) { value, _ -> creep = value } }
    }

    fun dropCreep() {
        stopHum()
        creepJob?.cancel()
        creepJob = Island.scope.launch { animate(creep, 0f, animationSpec = spring(BACK_DAMPING, BACK_STIFFNESS)) { value, _ -> creep = value } }
    }

    fun heldThrough() {
        stopHum()
        Haptics.play(Haptic.Thud)
    }

    private fun stopHum() {
        if (!isHumming) return
        isHumming = false
        Haptics.stopHum()
    }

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
        stopHum()
        job?.cancel()
        bounceJob?.cancel()
        goneJob?.cancel()
        creepJob?.cancel()
        creep = 0f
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
        const val COMMIT_DAMPING = 1f
        const val COMMIT_STIFFNESS = 160f
        const val FLICK_CAP = 2400f
        const val FACE_SPAN = 0.6f
        const val NOW_FOLD = 0.85f
        const val HOLD_EASE_AFTER = 600
        const val TENSION_MILLISECONDS = 400
        const val TENSION_HELD = 0.55f
        const val CARD_REACH = 0.85f
        const val CARD_REACH_SPAN = 180f
        const val CARD_STIFFNESS = 680f
        const val CARD_DAMPING = 0.8f
        const val CARD_LAG_REACH = 480f
        const val CARD_FLOOR = 0.2f
        const val CARD_STRETCH = 0.1f
        const val CARD_STRETCH_SPEED = 1600f
        const val CARD_LONGEST_STEP = 0.032f
        const val CARD_RESTING = 0.3f
        const val CARD_SWAP = 0.12f
        const val SLOP = 14f
        const val HOLD_CREEP = 22f
        const val HUM_FLOOR = 0.08f
        const val HUM_PEAK = 0.4f
    }
}

/* The cards rose and shrank as one box by a fixed share of the pull, so a held pull left them big and far from Main until the release played a canned leave; each card is a spring chasing the point the pull draws it to, lagging by its distance from Main, and shrinks by how close it has really come. */
@Stable
class CardPull {
    var rise by mutableFloatStateOf(0f)
        private set
    var stretch by mutableFloatStateOf(0f)
        private set
    var velocity = 0f
        private set
    private var distance = 0f

    val share: Float get() = if (distance > 0f) (rise / distance).coerceIn(0f, 1f) else 0f

    val scale: Float get() = 1f - (1f - LockSwipe.CARD_FLOOR) * share

    suspend fun follow(restDistance: () -> Float, isPulled: () -> Boolean) {
        val swipe = Island.lockSwipe
        var last = withFrameNanos { it }
        while (true) {
            /* Every card ran its spring through the whole pull, the ones slid out of the band too, so a long list spent each frame on cards nobody could see; a card out of the band rests. */
            if ((swipe.travel <= 0f || !isPulled()) && (!Island.isCovered || abs(rise) < LockSwipe.CARD_RESTING && abs(velocity) < LockSwipe.CARD_RESTING)) {
                rise = 0f
                velocity = 0f
                stretch = 0f
                snapshotFlow { swipe.travel > 0f && isPulled() }.first { it }
                last = withFrameNanos { it }
            }
            val now = withFrameNanos { it }
            val step = ((now - last) / 1_000_000_000f).coerceAtMost(LockSwipe.CARD_LONGEST_STEP)
            last = now
            if (rise == 0f) distance = restDistance().coerceAtLeast(0f)
            val target = if (isPulled()) distance * swipe.reach + swipe.bounce * LockSwipe.BOUNCE_RISE else 0f
            val stiffness = LockSwipe.CARD_STIFFNESS / (1f + distance / LockSwipe.CARD_LAG_REACH)
            velocity += (stiffness * (target - rise) - 2f * LockSwipe.CARD_DAMPING * sqrt(stiffness) * velocity) * step
            rise += velocity * step
            stretch = (velocity / LockSwipe.CARD_STRETCH_SPEED).coerceIn(-1f, 1f)
        }
    }
}

fun androidx.compose.ui.graphics.GraphicsLayerScope.cardPulled(pull: CardPull) {
    val stretched = pull.stretch * LockSwipe.CARD_STRETCH
    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
    translationY = -pull.rise * density
    scaleX = pull.scale * (1f - stretched / 2f)
    scaleY = pull.scale * (1f + stretched)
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
    if (Island.bubble.rowBounds.any { (id, bounds) -> id !in Island.bubble.hiddenRows && bounds.contains(start) } || lockPillBounds.values.any { it.contains(start) }) return@awaitEachGesture
    var isClaimed = false
    if (holdUntil != null) Island.lockSwipe.creepUp()
    /* A swipe up over the open lock menu unlocked at once, so the menu could not be left for the lock screen; the first LOCK_MENU_CLOSE of it shuts the menu and only the rest pulls the unlock. */
    val menuHeld =if (Island.isLockMenuOpen) MainBubble.LOCK_MENU_CLOSE else 0f
    val trail = ArrayList<Triple<Float, Float, Long>>()
    while (true) {
        val event = if (holdUntil != null && !isClaimed) {
            withTimeoutOrNull((holdUntil - android.os.SystemClock.uptimeMillis()).coerceAtLeast(0L)) { awaitPointerEvent(PointerEventPass.Initial) }
                ?: run {
                    Island.lockSwipe.heldThrough()
                    Island.lockFocus.unlock()
                    return@awaitEachGesture
                }
        } else awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        if (holdUntil != null && !isClaimed && (!change.pressed || abs(change.position.x - down.position.x) / density > LockSwipe.SLOP || abs(change.position.y - down.position.y) / density > LockSwipe.SLOP)) Island.lockSwipe.dropCreep()
        val rise = (down.position.y - change.position.y) / density
        val sideways = (change.position.x - down.position.x) / density
        if (!isClaimed) {
            if (!change.pressed) {
                Island.openLockMenu(false)
                break
            }
            if (rise > LockSwipe.SLOP && rise > abs(sideways)) isClaimed = true
            else if (abs(sideways) > LockSwipe.SLOP || -rise > LockSwipe.SLOP) break
            else continue
        }
        change.consume()
        trail.add(Triple(change.position.x / density, change.position.y / density, change.uptimeMillis))
        if (menuHeld > 0f && Island.isLockMenuOpen && rise - LockSwipe.SLOP >= menuHeld) {
            Haptics.play(Haptic.Release)
            Island.openLockMenu(false)
            trail.clear()
        }
        if (Island.isLockMenuOpen) {
            if (!change.pressed) break
            continue
        }
        if (!change.pressed) {
            Island.lockSwipe.release(Sling.throwOf(trail))
            break
        }
        Island.lockSwipe.follow(rise - LockSwipe.SLOP - menuHeld, sideways)
    }
}
