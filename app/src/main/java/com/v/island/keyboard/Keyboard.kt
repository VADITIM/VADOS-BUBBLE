package com.v.island.keyboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.BiasAlignment
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import kotlinx.coroutines.Job
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val CORNER = 24
const val KEY_HEIGHT = 46
const val KEY_GAP = 6
const val PANEL_PADDING = 8
const val REPEAT_DELAY = 400L
const val REPEAT_INTERVAL = 50L
const val SWIPE_THRESHOLD = 22
const val PULL_DROP = 10
const val ALTERNATE_SCALE = 0.5f
const val TWO_FINGER_TRAVEL = 40
const val TWO_FINGER_ARM = 16

private val panelTint = Color(0x8C121212)
private val panelBorder = Color(0x26FFFFFF)
private val keyFill = Color(0x17FFFFFF)
private val keyFillQuiet = Color(0x0AFFFFFF)
private val keyFillPressed = Color(0x40FFFFFF)

class KeyboardState {
    var layer by mutableStateOf(Layer.Letters)
    var shift by mutableStateOf(ShiftState.Off)
    var isClipboardOpen by mutableStateOf(false)
    var suggestions by mutableStateOf(emptyList<String>())
    var isTwoFingers = false
    var feel = KeyFeel.Tick
    var feelStrength = 0.7f

    fun playFeel() {
        feel.effect(feelStrength)?.let(Haptics::play)
    }
}

@Composable
fun Keyboard(state: KeyboardState, onKey: (Key) -> Unit, onPaste: (Clip) -> Unit, onTwoFingerSwipe: (isDown: Boolean) -> Unit, onSuggestion: (String) -> Unit) {
    val shape = RoundedCornerShape(CORNER.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(panelTint)
            .border(1.dp, panelBorder, shape)
            .pointerInput(Unit) {
                val threshold = TWO_FINGER_TRAVEL.dp.toPx()
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val arm = TWO_FINGER_ARM.dp.toPx()
                    val origins = HashMap<PointerId, Float>()
                    var isDone = false
                    // Two fingers landing at once also happens in fast typing, so the gesture claimed both keys and their presses were lost; it now engages only once both fingers travel the same way past TWO_FINGER_ARM.
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        pressed.forEach { origins.getOrPut(it.id) { it.position.y } }
                        if (pressed.size >= 2) {
                            val travels = pressed.map { it.position.y - origins.getValue(it.id) }
                            val isTogether = travels.all { it >= arm } || travels.all { it <= -arm }
                            if (!state.isTwoFingers && isTogether) state.isTwoFingers = true
                            if (state.isTwoFingers) {
                                val travel = travels.average().toFloat()
                                if (!isDone && abs(travel) >= threshold) {
                                    isDone = true
                                    Haptics.play(Haptic.Snap)
                                    onTwoFingerSwipe(travel > 0)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    state.isTwoFingers = false
                }
            }
            .padding(PANEL_PADDING.dp),
        verticalArrangement = Arrangement.spacedBy(KEY_GAP.dp),
    ) {
        Toolbar(state, onSuggestion)
        val rows = layouts.getValue(state.layer)
        if (state.isClipboardOpen) {
            ClipboardPanel(state, rows.size * KEY_HEIGHT + (rows.size - 1) * KEY_GAP, onPaste)
            return@Column
        }
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(KEY_HEIGHT.dp), horizontalArrangement = Arrangement.spacedBy(KEY_GAP.dp)) {
                row.forEach { key ->
                    if (key is Key.Gap) Spacer(Modifier.weight(key.weight))
                    else KeyCap(key, state, onKey, Modifier.weight(key.weight))
                }
            }
        }
    }
}

@Composable
private fun KeyCap(key: Key, state: KeyboardState, onKey: (Key) -> Unit, modifier: Modifier) {
    var isPressed by remember { mutableStateOf(false) }
    var pull by remember { mutableFloatStateOf(0f) }
    val press by animateFloatAsState(if (isPressed) 1f else 0f, tween(if (isPressed) 30 else 160), label = "press")
    val scope = rememberCoroutineScope()
    val send = rememberUpdatedState(onKey)
    val isQuiet = key !is Key.Character && key != Key.Space
    val rest = if (isQuiet) keyFillQuiet else keyFill
    val alternate = (key as? Key.Character)?.alternate
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(lerp(rest, keyFillPressed, press))
            .pointerInput(key) {
                val threshold = SWIPE_THRESHOLD.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    state.playFeel()
                    var repeat: Job? = null
                    if (key == Key.Backspace) {
                        send.value(key)
                        repeat = scope.launch {
                            delay(REPEAT_DELAY)
                            while (true) {
                                send.value(key)
                                delay(REPEAT_INTERVAL)
                            }
                        }
                    }
                    var isArmed = false
                    var isLifted = false
                    var isCancelled = state.isTwoFingers
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (state.isTwoFingers && !isCancelled) {
                            isCancelled = true
                            repeat?.cancel()
                            isArmed = false
                            pull = 0f
                        }
                        if (!change.pressed) {
                            isLifted = true
                            break
                        }
                        if (alternate == null || isCancelled) continue
                        pull = ((change.position.y - down.position.y) / threshold).coerceIn(0f, 1f)
                        if ((pull >= 1f) != isArmed) {
                            isArmed = pull >= 1f
                            if (state.feel != KeyFeel.Off) Haptics.play(Haptic.Toggle)
                        }
                    }
                    isPressed = false
                    repeat?.cancel()
                    if (isLifted && !isCancelled && key != Key.Backspace) send.value(if (isArmed && alternate != null) Key.Character(alternate) else key)
                    if (pull > 0f) scope.launch { animate(pull, 0f, animationSpec = tween(160)) { value, _ -> pull = value } }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val isShifted = state.shift != ShiftState.Off
        when (key) {
            is Key.Character -> {
                BasicText(
                    cased(key.text, isShifted),
                    Modifier.graphicsLayer {
                        alpha = 1f - pull
                        translationY = pull * PULL_DROP.dp.toPx()
                    },
                    style = TextStyle(color = Palette.textBright, fontSize = 22.sp),
                )
                if (alternate != null) BasicText(
                    cased(alternate, isShifted),
                    Modifier
                        .align(BiasAlignment(1f - pull, -1f + pull))
                        .padding(horizontal = (5f * (1f - pull)).dp, vertical = (3f * (1f - pull)).dp)
                        .graphicsLayer {
                            val scale = ALTERNATE_SCALE + (1f - ALTERNATE_SCALE) * pull
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(1f - pull * 0.5f, pull * 0.5f)
                        },
                    style = TextStyle(color = lerp(Palette.textMuted, Palette.textBright, pull), fontSize = 22.sp),
                )
            }
            is Key.Switch -> BasicText(key.label, style = TextStyle(color = Palette.textBody, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            Key.Shift -> ShiftMark(state.shift)
            Key.Backspace -> BackspaceMark()
            Key.Enter -> EnterMark()
            Key.Space, is Key.Gap -> Unit
        }
    }
}

private fun lerp(from: Color, to: Color, fraction: Float) = Color(
    red = from.red + (to.red - from.red) * fraction,
    green = from.green + (to.green - from.green) * fraction,
    blue = from.blue + (to.blue - from.blue) * fraction,
    alpha = from.alpha + (to.alpha - from.alpha) * fraction,
)

@Composable
private fun ShiftMark(shift: ShiftState) {
    Canvas(Modifier.size(20.dp)) {
        val width = size.width
        val height = size.height
        val arrow = Path().apply {
            moveTo(width * 0.5f, height * 0.1f)
            lineTo(width * 0.92f, height * 0.52f)
            lineTo(width * 0.68f, height * 0.52f)
            lineTo(width * 0.68f, height * 0.78f)
            lineTo(width * 0.32f, height * 0.78f)
            lineTo(width * 0.32f, height * 0.52f)
            lineTo(width * 0.08f, height * 0.52f)
            close()
        }
        val ink = Palette.textBright
        if (shift == ShiftState.Off) drawPath(arrow, ink, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
        else drawPath(arrow, ink, style = Fill)
        if (shift == ShiftState.Locked) drawLine(ink, Offset(width * 0.3f, height * 0.95f), Offset(width * 0.7f, height * 0.95f), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun BackspaceMark() {
    Canvas(Modifier.size(22.dp)) {
        val width = size.width
        val height = size.height
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val body = Path().apply {
            moveTo(width * 0.34f, height * 0.22f)
            lineTo(width * 0.94f, height * 0.22f)
            lineTo(width * 0.94f, height * 0.78f)
            lineTo(width * 0.34f, height * 0.78f)
            lineTo(width * 0.06f, height * 0.5f)
            close()
        }
        drawPath(body, Palette.textBright, style = stroke)
        drawLine(Palette.textBright, Offset(width * 0.52f, height * 0.38f), Offset(width * 0.76f, height * 0.62f), stroke.width, StrokeCap.Round)
        drawLine(Palette.textBright, Offset(width * 0.76f, height * 0.38f), Offset(width * 0.52f, height * 0.62f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun EnterMark() {
    Canvas(Modifier.size(22.dp)) {
        val width = size.width
        val height = size.height
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(width * 0.86f, height * 0.2f)
            lineTo(width * 0.86f, height * 0.62f)
            lineTo(width * 0.14f, height * 0.62f)
            moveTo(width * 0.34f, height * 0.42f)
            lineTo(width * 0.14f, height * 0.62f)
            lineTo(width * 0.34f, height * 0.82f)
        }
        drawPath(path, Palette.textBright, style = stroke)
    }
}
