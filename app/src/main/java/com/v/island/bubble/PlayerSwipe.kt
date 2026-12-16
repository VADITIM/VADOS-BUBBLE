package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import com.v.island.vas.Durations
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sign

enum class PlayerAxis { None, Across, Along }

class PlayerSwipe {
    val drag = Animatable(0f)
    val kick = Animatable(0f)
    val push = Animatable(0f)
    val arrow = Animatable(0f)
    var armedSide by mutableIntStateOf(0)
    var arrowSide by mutableIntStateOf(1)
    var heldArt by mutableStateOf<ImageBitmap?>(null)
    var isSkipping = false

    suspend fun carry(previous: ImageBitmap?) {
        heldArt = previous
        push.animateTo(PLAYER_THROW, tween(SKIP_OUT, easing = Curves.powerTwoIn))
        heldArt = null
        push.snapTo(-PLAYER_THROW)
        push.animateTo(0f, tween(Durations.MORPH, easing = Curves.grow))
    }

    fun artShift(): Float = drag.value + kick.value + push.value

    fun arrowShift(): Float = (1f - arrow.value) * -arrowSide * SKIP_ARROW_TRAVEL + push.value

    fun follow(scope: CoroutineScope, across: Float) {
        scope.launch { drag.snapTo(across * PLAYER_DRAG_FOLLOW) }
        val side = if (abs(across) > PLAYER_SWIPE) sign(across).toInt() else 0
        if (side == armedSide) return
        armedSide = side
        if (side == 0) {
            scope.launch { arrow.animateTo(0f, tween(160, easing = Curves.leave)) }
            return
        }
        arrowSide = side
        Haptics.play(Haptic.Release)
        scope.launch {
            kick.animateTo(side * SKIP_BOUNCE, tween(90, easing = Curves.powerTwoOut))
            kick.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 520f))
        }
        scope.launch { arrow.animateTo(1f, tween(Durations.CONTENT_DROP + 60, easing = Curves.grow)) }
    }

    val pulled = Animatable(0f)
    /* A pull that paused or played moved only the small mark, so the artwork under the finger stood still; it sinks with the pull and springs back up once the pull lands. */
    val sink = Animatable(0f)
    var isPullArmed by mutableStateOf(false)
    var isPausing by mutableStateOf(true)

    fun pull(scope: CoroutineScope, downward: Float, reach: Float = PLAYER_PULL) {
        if (pulled.value == 0f && !pulled.isRunning) isPausing = Island.media?.isPlaying == true
        scope.launch { pulled.snapTo((downward / reach).coerceIn(0f, 1f)) }
        val depth = downward.coerceAtLeast(0f)
        scope.launch { sink.snapTo(ART_SINK * depth / (depth + reach)) }
        val isArmed = downward > reach
        if (isArmed == isPullArmed) return
        isPullArmed = isArmed
        if (isArmed) Haptics.play(Haptic.Release)
    }

    fun landPull(scope: CoroutineScope) {
        isPullArmed = false
        scope.launch {
            pulled.animateTo(PULL_FLASH, tween(120, easing = Curves.powerTwoOut))
            pulled.animateTo(0f, tween(260, easing = Curves.leave))
        }
        scope.launch { sink.animateTo(0f, spring(dampingRatio = SINK_DAMPING, stiffness = SINK_STIFFNESS)) }
    }

    fun dropPull(scope: CoroutineScope) {
        isPullArmed = false
        scope.launch { pulled.animateTo(0f, tween(160, easing = Curves.leave)) }
        scope.launch { sink.animateTo(0f, tween(160, easing = Curves.leave)) }
    }

    /* A touch taken away mid-drag (the window lost it, another handler consumed it) left the artwork, the arrow and the mark wherever the finger last was; it is put back without firing anything. */
    fun cancel(scope: CoroutineScope) {
        armedSide = 0
        release(scope)
        dropPull(scope)
    }

    fun release(scope: CoroutineScope) {
        val side = armedSide
        armedSide = 0
        if (side == 0) {
            scope.launch { drag.animateTo(0f, tween(210, easing = Curves.grow)) }
            scope.launch { arrow.animateTo(0f, tween(160, easing = Curves.leave)) }
            return
        }
        val title = Island.media?.title
        Haptics.play(Haptic.Tap)
        /* A swipe right skipped forward, against the way a track list scrolls; right is the previous song and left the next. */
        Island.actions.mediaControl(if (side > 0) "previous" else "next")
        isSkipping = true
        scope.launch {
            push.animateTo(side * PLAYER_THROW, tween(SKIP_OUT, easing = Curves.powerTwoIn))
            withTimeoutOrNull(SKIP_WAIT) { snapshotFlow { Island.media?.title }.first { it != title } }
            drag.snapTo(0f)
            arrow.snapTo(0f)
            push.snapTo(-PLAYER_THROW * side)
            push.animateTo(0f, tween(Durations.MORPH, easing = Curves.grow))
            isSkipping = false
        }
    }
}

@Composable
fun PlayerSwipe.FollowTrack(media: Media, isCarrying: Boolean) {
    val shownTitle = remember { arrayOf(media.title) }
    val shownArt = remember { arrayOf(media.art) }
    LaunchedEffect(media.title) {
        if (media.title == shownTitle[0]) return@LaunchedEffect
        shownTitle[0] = media.title
        if (!isSkipping && isCarrying) carry(shownArt[0])
    }
    SideEffect { if (heldArt == null && media.title == shownTitle[0]) shownArt[0] = media.art }
}

/* A pull down paused or played with nothing on the artwork to say it would; the mark it will set slides down with the finger, settles when armed and flashes on release. */
@Composable
fun PlayPauseMark(skip: PlayerSwipe, modifier: Modifier) {
    val isPausing = skip.isPausing
    Canvas(
        modifier.size(PULL_MARK_SIZE.dp).graphicsLayer {
            val shown = skip.pulled.value
            alpha = shown.coerceIn(0f, 1f)
            scaleX = 0.6f + 0.4f * shown
            scaleY = scaleX
            translationY = (shown.coerceAtMost(1f) - 1f) * PULL_MARK_TRAVEL * density
        },
    ) {
        drawCircle(Color.Black.copy(alpha = 0.45f))
        drawPlayPause(isPausing)
    }
}

fun DrawScope.drawPlayPause(isPausing: Boolean) {
    val unit = size.minDimension
    if (isPausing) {
        val bar = Size(unit * 0.12f, unit * 0.4f)
        val top = (unit - bar.height) / 2f
        val corner = CornerRadius(bar.width / 2f)
        drawRoundRect(Color.White, Offset(unit * 0.34f, top), bar, corner)
        drawRoundRect(Color.White, Offset(unit * 0.54f, top), bar, corner)
    } else {
        val path = Path().apply {
            moveTo(unit * 0.38f, unit * 0.3f)
            lineTo(unit * 0.72f, unit * 0.5f)
            lineTo(unit * 0.38f, unit * 0.7f)
            close()
        }
        drawRoundedFill(path, Color.White, unit * 0.06f)
    }
}

@Composable
fun SkipArrow(skip: PlayerSwipe, modifier: Modifier) {
    val side = skip.arrowSide
    Canvas(
        modifier.padding(horizontal = SKIP_ARROW_INSET.dp).size(SKIP_ARROW_SIZE.dp).graphicsLayer {
            translationX = skip.arrowShift() * density
            alpha = skip.arrow.value.coerceIn(0f, 1f)
        },
    ) {
        /* The arrow pointed the way the finger went, which read as "next" on a swipe that now goes to the previous song; it points back toward the song it skips to. */
        drawSkipArrow(-side)
    }
}

fun DrawScope.drawSkipArrow(side: Int) {
    val width = 2.4.dp.toPx()
    val middle = size.height / 2f
    val tip = if (side > 0) size.width * 0.85f else size.width * 0.15f
    val tail = if (side > 0) size.width * 0.15f else size.width * 0.85f
    val head = size.width * 0.3f * side
    drawLine(Color.White, Offset(tail, middle), Offset(tip, middle), width, StrokeCap.Round)
    drawLine(Color.White, Offset(tip - head, middle - size.height * 0.3f), Offset(tip, middle), width, StrokeCap.Round)
    drawLine(Color.White, Offset(tip - head, middle + size.height * 0.3f), Offset(tip, middle), width, StrokeCap.Round)
}

const val PLAYER_HOLD_OFF = 17f
const val PLAYER_PULL = 48f
private const val PLAYER_SWIPE = 74f
private const val PLAYER_DRAG_FOLLOW = 1f
private const val PLAYER_THROW = 340f
private const val SKIP_BOUNCE = 14f
private const val SKIP_ARROW_TRAVEL = 48f
private const val SKIP_ARROW_INSET = 22f
private const val SKIP_ARROW_SIZE = 26f
private const val SKIP_OUT = 200
private const val SKIP_WAIT = 900L
private const val PULL_FLASH = 1.3f
private const val ART_SINK = 20f
private const val SINK_DAMPING = 0.4f
private const val SINK_STIFFNESS = 420f
private const val PULL_MARK_SIZE = 52f
private const val PULL_MARK_TRAVEL = 24f
