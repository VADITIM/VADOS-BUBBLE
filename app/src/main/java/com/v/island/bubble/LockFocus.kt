package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
        Island.actions.closeSensor(!isRevoking)
        val from = progress
        job?.cancel()
        job = Island.scope.launch {
            animate(from, if (isRevoking) 0f else 1f, animationSpec = spring(FOCUS_DAMPING, FOCUS_STIFFNESS)) { value, _ -> progress = value }
            if (target == null) cardId = null
        }
    }

    fun forget(groups: List<NoticeGroup>) {
        val id = target?.id ?: return
        if (groups.none { it.id == id }) toggle(target!!)
    }

    /* The open waits for the keyguard to go, so the cover's exit plays out from where the focus left it and is only reset with the next screen-off. */
    fun onUnlocked() {
        val key = target?.head?.key ?: return
        target = null
        Island.actions.openNotification(key)
    }

    fun clear() {
        job?.cancel()
        target = null
        cardId = null
        progress = 0f
        Island.actions.closeSensor(false)
    }

    fun unlock() {
        Haptics.play(Haptic.Snap)
        Island.actions.swipeUnlock()
    }

    fun cardTop(): Float = Island.appearance.grab + Island.appearance.compactHeight + CARD_GAP

    /* Mirrors LockCover's sensor hole: 30.87 mm up from the bottom edge, centred, at 416 ppi. */
    fun sensorCentre(): Float = Island.screenHeight - SENSOR_FROM_BOTTOM_MM * PIXELS_PER_MM / Island.density

    companion object {
        const val FOCUS_DAMPING = 0.82f
        const val FOCUS_STIFFNESS = 240f
        const val CARD_GAP = 12f
        const val SENSOR_FROM_BOTTOM_MM = 30.87f
        const val PIXELS_PER_MM = 416f / 25.4f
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
    var icon by remember { mutableStateOf(target?.head?.let { it.appIcon ?: it.icon }) }
    if (target != null) icon = target.head.let { it.appIcon ?: it.icon }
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
    val centreY = focus.sensorCentre()
    fun pill(): Rect {
        val grow = shown.value.coerceAtLeast(0f)
        val wide = PILL_HEIGHT + (PILL_WIDTH - PILL_HEIGHT) * grow
        val tall = PILL_HEIGHT * minOf(1f, grow * 2f)
        return Rect(centreX - wide / 2f, centreY - tall / 2f, centreX + wide / 2f, centreY + tall / 2f)
    }
    Blob(Island.liquid) {
        val rect = pill()
        val density = Island.density
        BlobShape(Rect(rect.left * density, rect.top * density, rect.right * density, rect.bottom * density), rect.height / 2f * density, Palette.border, Island.lockSwipe.fade)
    }
    Box(
        Modifier
            .offset { IntOffset(((centreX - PILL_WIDTH / 2f) * Island.density).roundToInt(), ((centreY - PILL_HEIGHT / 2f) * Island.density).roundToInt()) }
            .size(PILL_WIDTH.dp, PILL_HEIGHT.dp)
            .lockLifted(1f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val ring = scope.launch { hold.animateTo(1f, tween(HOLD_MILLIS.toInt(), easing = androidx.compose.animation.core.LinearEasing)) }
                    val lifted = withTimeoutOrNull(HOLD_MILLIS) {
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
            .graphicsLayer { alpha = ((shown.value - CONTENT_FROM) / (1f - CONTENT_FROM)).coerceIn(0f, 1f) },
    ) {
        icon?.let {
            Image(it, null, Modifier.align(Alignment.CenterStart).padding(start = ICON_INSET.dp).size(ICON_SIZE.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        }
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

private const val PILL_WIDTH = 232f
/* Mirrors LockCover.SENSOR_SIDE_MM: the pill stands a little taller than the sensor's 15 mm square, so the finger lands inside it either way. */
private const val PILL_HEIGHT = 96f
private const val PILL_DELAY = 180L
private const val PILL_DAMPING = 0.55f
private const val PILL_STIFFNESS = 260f
private const val PILL_LEAVE = 200
private const val CONTENT_FROM = 0.45f
private const val PULSE_AFTER = 420L
private const val PULSE_MILLIS = 1100
private const val PULSE_REST = 700L
private const val PULSE_REACH = 10f
private const val PULSE_ALPHA = 0.5f
private const val RING_RADIUS = 34f
private const val RING_STROKE = 2.5f
private const val RING_ALPHA = 0.25f
private const val HOLD_MILLIS = 200L
private const val HOLD_RETURN = 180
private const val ICON_INSET = 18f
private const val ICON_SIZE = 36f
