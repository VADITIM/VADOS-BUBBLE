package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

@Stable
class LockFocus {
    var target by mutableStateOf<NoticeGroup?>(null)
        private set
    var cardId by mutableStateOf<String?>(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null

    val isFocused: Boolean get() = target != null

    fun isBlocking(id: String): Boolean = target != null && target?.id != id

    fun toggle(group: NoticeGroup) {
        if (isBlocking(group.id)) return
        val isRevoking = target != null
        target = if (isRevoking) null else group
        if (!isRevoking) cardId = group.id
        Haptics.play(if (isRevoking) Haptic.Release else Haptic.Expand)
        val from = progress
        job?.cancel()
        job = Island.scope.launch {
            /* The blur panes only resync when something draws, and the stepped-back cards stop drawing once faded, so their panes stood at a stale blur; every frame of the focus asks for a sync. */
            animate(from, if (isRevoking) 0f else 1f, animationSpec = spring(FOCUS_DAMPING, FOCUS_STIFFNESS)) { value, _ ->
                progress = value
                Island.onBlobsDrawn()
            }
            Island.onBlobsDrawn()
            if (target == null) cardId = null
        }
    }

    fun forget(groups: List<NoticeGroup>) {
        val id = target?.id ?: return
        if (groups.none { it.id == id }) toggle(target!!)
    }

    fun release() {
        target?.let { toggle(it) }
    }

    /* The open waits for the keyguard to go, so the cover's exit plays out from where the focus left it and is only reset with the next screen-off. */
    fun onUnlocked() {
        val key = target?.head?.key ?: return
        target = null
        Island.isLaunchPending = true
        Island.actions.openNotification(key)
    }

    fun clear() {
        job?.cancel()
        target = null
        cardId = null
        progress = 0f
    }

    /* The sensor hold swiped the keyguard up itself, so the keyguard ran its own exit and faded its lock wallpaper out after the cover had gone, where the pull's dismissal hides it at once behind UnlockActivity; the hold unlocks the way the pull does. */
    fun unlock() {
        Haptics.play(Haptic.Snap)
        Island.actions.unlock()
    }

    /* Mirrors LockCover's sensor hole: 30.87 mm up from the bottom edge, centred, at 416 ppi. */
    fun sensorCentre(): Float = Island.screenHeight - SENSOR_FROM_BOTTOM_MM * PIXELS_PER_MM / Island.density

    /* Mirrors LockCover's sensor hole: 15 mm square. */
    fun isOnSensor(point: androidx.compose.ui.geometry.Offset): Boolean {
        val half = SENSOR_SIDE_MM * PIXELS_PER_MM / Island.density / 2f
        return kotlin.math.abs(point.x - Island.screenWidth / 2f) <= half && kotlin.math.abs(point.y - sensorCentre()) <= half
    }

    fun isOnPill(point: androidx.compose.ui.geometry.Offset): Boolean =
        kotlin.math.abs(point.x - Island.screenWidth / 2f) <= PILL_SIDE / 2f && kotlin.math.abs(point.y - (sensorCentre() - PILL_RISE)) <= PILL_SIDE / 2f

    companion object {
        const val FOCUS_DAMPING = 0.82f
        const val FOCUS_STIFFNESS = 240f
        const val FOCUS_SHRINK = 0.15f
        const val SENSOR_FROM_BOTTOM_MM = 30.87f
        const val PIXELS_PER_MM = 416f / 25.4f
        const val SENSOR_SIDE_MM = 15f
        const val HOLD_MILLIS = 200L
    }
}

@Composable
fun UnlockPill() {
    val focus = Island.lockFocus
    val target = focus.target
    val shown = remember { Animatable(0f) }
    val hold = remember { Animatable(0f) }
    val pulse = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val isShown = target != null && Island.isCovered && !Island.isStageHidden
    LaunchedEffect(isShown) {
        if (!isShown) {
            hold.snapTo(0f)
            if (Island.isStageHidden) shown.snapTo(0f) else shown.animateTo(0f, tween(PILL_LEAVE, easing = Curves.leave))
            return@LaunchedEffect
        }
        delay(PILL_DELAY)
        launch { shown.animateTo(1f, spring(PILL_DAMPING, PILL_STIFFNESS)) }
        delay(PULSE_AFTER)
        while (true) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(PULSE_MILLIS, easing = Curves.leave))
            delay(PULSE_REST)
        }
    }
    if (shown.value <= 0.001f) return
    val centreX = Island.screenWidth / 2f
    val centreY = focus.sensorCentre() - PILL_RISE
    fun pill(): Rect {
        val half = PILL_SIDE * shown.value.coerceAtLeast(0f) / 2f
        return Rect(centreX - half, centreY - half, centreX + half, centreY + half)
    }
    Blob(Island.liquid) {
        val rect = pill()
        val density = Island.density
        BlobShape(Rect(rect.left * density, rect.top * density, rect.right * density, rect.bottom * density), rect.height / 2f * density, Palette.border, Island.lockSwipe.fade)
    }
    Box(
        Modifier
            .offset { IntOffset(((centreX - PILL_SIDE / 2f) * Island.density).roundToInt(), ((centreY - PILL_SIDE / 2f) * Island.density).roundToInt()) }
            .size(PILL_SIDE.dp)
            .lockLifted(1f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val ring = scope.launch { hold.animateTo(1f, tween(LockFocus.HOLD_MILLIS.toInt(), easing = androidx.compose.animation.core.LinearEasing)) }
                    val lifted = withTimeoutOrNull(LockFocus.HOLD_MILLIS) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            change.consume()
                        }
                    }
                    ring.cancel()
                    if (lifted == null) {
                        focus.unlock()
                        return@awaitEachGesture
                    }
                    scope.launch { hold.animateTo(0f, tween(HOLD_RETURN, easing = Curves.leave)) }
                }
            }
            .graphicsLayer {
                alpha = ((shown.value - CONTENT_FROM) / (1f - CONTENT_FROM)).coerceIn(0f, 1f)
                scaleX = shown.value.coerceAtLeast(0f)
                scaleY = scaleX
            },
    ) {
        Canvas(Modifier.align(Alignment.Center).size((RING_RADIUS * 2f + RING_STROKE * 2f + PULSE_REACH * 2f).dp)) {
            val radius = RING_RADIUS * density
            val stroke = RING_STROKE * density
            val reach = radius + PULSE_REACH * density * pulse.value
            drawCircle(Palette.textBright.copy(alpha = PULSE_ALPHA * (1f - pulse.value)), reach, style = Stroke(stroke))
            drawCircle(Palette.textBright.copy(alpha = RING_ALPHA), radius, style = Stroke(stroke))
            drawArc(Palette.textBright, -90f, 360f * hold.value, false, topLeft = androidx.compose.ui.geometry.Offset(center.x - radius, center.y - radius), size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f), style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/* The unlock target was a wide pill that stretched out of a dot; it is a circle that pops in from nothing on a bouncing spring. */
private const val PILL_SIDE = 60f
/* The pill stood centred on the sensor and covered Samsung's own fingerprint mark, and at 32 dp up it read as floating off it; it stands 24 dp up. */
private const val PILL_RISE = 24f
private const val PILL_DELAY = 180L
private const val PILL_DAMPING = 0.45f
private const val PILL_STIFFNESS = 260f
private const val PILL_LEAVE = 200
private const val CONTENT_FROM = 0.45f
private const val PULSE_AFTER = 420L
private const val PULSE_MILLIS = 1100
private const val PULSE_REST = 700L
private const val PULSE_REACH = 7f
private const val PULSE_ALPHA = 0.5f
private const val RING_RADIUS = 20f
private const val RING_STROKE = 2.5f
private const val RING_ALPHA = 0.25f
private const val HOLD_RETURN = 180
