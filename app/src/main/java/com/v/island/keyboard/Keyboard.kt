package com.v.island.keyboard

import android.os.VibrationEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.foundation.shape.CircleShape
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v.island.Preferences
import com.v.island.vas.Curves
import com.v.island.vas.Durations
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

const val CORNER = 24
const val KEY_GAP = 6
const val PANEL_PADDING = 8
const val CLIPBOARD_REACH = 1.5f
const val CLIPBOARD_REACH_MOST = 2.5f
private const val CLIPBOARD_LEAVE = 1.25f
private const val HANDLE_WIDTH = 36
private const val HANDLE_HEIGHT = 4
const val REPEAT_DELAY = 400L
const val REPEAT_INTERVAL = 50L
const val WORD_REPEAT_INTERVAL = 180L
const val SWIPE_THRESHOLD = 22
const val PULL_DROP = 10
// Mirrors KeyPreviewField in settings/Sections.kt, drawn there at twice this size: the key's corner, the 22sp characters, ALTERNATE_SCALE, OUTLINE_WIDTH, pressTint, panelTint and the second character's 5 and 3 dp inset.
const val KEY_CORNER = 10
const val ALTERNATE_SCALE = 0.5f
const val OUTLINE_WIDTH = 1.5f
const val FUNCTION_SHARE = 0.45f
const val TWO_FINGER_TRAVEL = 40
const val TWO_FINGER_ARM = 16
// Mirrors DRAG_RADIUS in MainBubble.kt, so the keyboard gives under two fingers as far as the bubbles give under one.
const val TWO_FINGER_GIVE = 40
const val OVERLAY_SHADE = 0.6f
const val OVERLAY_TRAVEL = 36
const val OVERLAY_ICON = 44
const val OVERLAY_HOLD = 260L
const val OVERLAY_FADE = 220
const val CURSOR_ARM = 14
const val CURSOR_STEP = 10
const val CURSOR_LINE = 28
const val CLOSE_DISTANCE = 72
const val KEY_GROW = 14
const val KEY_ANCHOR = 0.6f
const val WORD_CLICK = 0.35f

private val wordClick = KeyFeel.SoftTick.effect(WORD_CLICK)!!
const val KEY_REACH = 24
const val POPUP_RISE = 48
const val POPUP_WIDEN = 6

private val panelTint = Color(0xFF121212)
private val panelBorder = Color(0x26FFFFFF)
private val pressTint = Color(0x29FFFFFF)
private val popupBase = Color(0xFF1E1E1E)

interface KeyboardActions {
    fun onKey(key: Key)
    fun onLetterTap(tap: Tap)
    fun onDeleteWord()
    fun onMoveCursor(steps: Int, isSelecting: Boolean, isStart: Boolean): Boolean
    fun onMoveLine(lines: Int, isSelecting: Boolean)
    fun onPaste(clip: Clip)
    fun onTwoFingerSwipe(isDown: Boolean)
    fun onSuggestion(word: String)
    fun onForget(word: String)
    fun onPanelShift(pixels: Float)
    fun onPanelTop(pixels: Int)
    fun onClose()
}

class KeyPress {
    var isPressed by mutableStateOf(false)
    var pull by mutableFloatStateOf(0f)
}

class KeyboardState {
    var layer by mutableStateOf(Layer.Letters)
    var hasTypedSymbol by mutableStateOf(false)
    var shift by mutableStateOf(ShiftState.Off)
    var isShiftHeld by mutableStateOf(false)
    var isShiftByHand = false
    var isShiftUsed = false
    var isClipboardOpen by mutableStateOf(false)
    var clipboardReach by mutableFloatStateOf(CLIPBOARD_REACH)
    var isPullingClipboard by mutableStateOf(false)
    var pullFrom by mutableFloatStateOf(CLIPBOARD_REACH)
    var restTall = 0f
    var panelTop = 0
    /* The keyboard's inset followed every frame of the clipboard's growth and of a handle drag, so the app underneath was resized on each one and the growth stuttered; the inset only moves to where the panel settles. */
    val insetReach: Float get() = when {
        !isClipboardOpen -> 1f
        isPullingClipboard -> pullFrom
        else -> clipboardReach
    }
    var suggestions by mutableStateOf(emptyList<String>())
    var keptWord by mutableStateOf<String?>(null)
    var forgetting by mutableStateOf<String?>(null)
    var nextLetters: Map<Char, Float> = emptyMap()
    var isTwoFingers = false
    var twoFingerPull by mutableFloatStateOf(0f)
    var isTwoFingerDone by mutableStateOf(false)
    var isClosing = false
    var panelShift = 0f
    var panelHome: Job? = null
    var feels: List<VibrationEffect?> = emptyList()
    var look by mutableStateOf(KeyLook { Preferences.defaults.getValue(it) })
    var alternates by mutableStateOf(emptyMap<String, String>())
    var symbolPages by mutableStateOf(symbolPagesOf(Preferences.KEYBOARD_SYMBOL_PAGES_DEFAULT))
    val rows: List<List<Key>> get() = when (layer) {
        Layer.Letters -> layouts.getValue(Layer.Letters)
        Layer.Symbols -> symbolPages[if (hasTypedSymbol) 2 else 0]
        Layer.MoreSymbols -> symbolPages[1]
    }
    private val presses = HashMap<Key, KeyPress>()
    private val vibrations = Executors.newSingleThreadExecutor { Thread(it, "keyboard-vibration") }

    val isShifted get() = shift != ShiftState.Off || isShiftHeld
    val isShiftModifier get() = isShiftHeld || (shift == ShiftState.Once && isShiftByHand)

    fun pressOf(key: Key) = presses.getOrPut(key) { KeyPress() }

    fun alternateOf(key: Key.Character): String? = when {
        layer != Layer.Letters -> key.alternate
        key.text in alternates -> alternates.getValue(key.text).ifEmpty { null }
        else -> key.alternate
    }

    // A vibration is a blocking call into the system, so it delayed the frame of every press; it is now made from its own thread.
    fun playFeel(feelFor: FeelFor) {
        val effect = feels.getOrNull(feelFor.ordinal) ?: return
        vibrations.execute { Haptics.play(effect) }
    }

    fun playWordClick() {
        if (feels.getOrNull(FeelFor.Space.ordinal) == null) return
        vibrations.execute { Haptics.play(wordClick) }
    }
}

class KeyLook(read: (String) -> Int) {
    val keyHeight = read(Preferences.KEYBOARD_KEY_HEIGHT)
    val characterX = read(Preferences.KEYBOARD_CHARACTER_X).toFloat()
    val characterY = read(Preferences.KEYBOARD_CHARACTER_Y).toFloat()
    val alternateX = read(Preferences.KEYBOARD_ALTERNATE_X).toFloat()
    val alternateY = read(Preferences.KEYBOARD_ALTERNATE_Y).toFloat()
    val keyFill = colorOf(read(Preferences.KEYBOARD_KEY_COLOR), read(Preferences.KEYBOARD_KEY_ALPHA))
    val functionFill = keyFill.copy(alpha = keyFill.alpha * FUNCTION_SHARE)
    val pressedFill = pressTint.compositeOver(keyFill)
    val character = colorOf(read(Preferences.KEYBOARD_CHARACTER_COLOR), 100)
    val alternate = colorOf(read(Preferences.KEYBOARD_ALTERNATE_COLOR), 100)
    val function = colorOf(read(Preferences.KEYBOARD_FUNCTION_COLOR), 100)
    val clipboard = colorOf(read(Preferences.KEYBOARD_CLIPBOARD_COLOR), 100)
    val suggestion = colorOf(read(Preferences.KEYBOARD_SUGGESTION_COLOR), 100)
    val outline = colorOf(read(Preferences.KEYBOARD_OUTLINE_COLOR), read(Preferences.KEYBOARD_OUTLINE_ALPHA))
    val panelFill = panelTint.copy(alpha = (100 - read(Preferences.KEYBOARD_TRANSPARENCY)) / 100f)
    private val shiftWeight = read(Preferences.KEYBOARD_SHIFT_WIDTH) / 10f
    private val backspaceWeight = read(Preferences.KEYBOARD_BACKSPACE_WIDTH) / 10f
    private val spaceWeight = read(Preferences.KEYBOARD_SPACE_WIDTH) / 10f
    private val switchWeight = read(Preferences.KEYBOARD_SWITCH_WIDTH) / 10f
    private val enterWeight = read(Preferences.KEYBOARD_ENTER_WIDTH) / 10f

    fun weightOf(key: Key) = when (key) {
        Key.Shift -> shiftWeight
        Key.Backspace -> backspaceWeight
        Key.Space -> spaceWeight
        Key.Enter -> enterWeight
        is Key.Switch -> switchWeight
        else -> key.weight
    }
}

private fun colorOf(rgb: Int, alphaPercent: Int) = Color(rgb or 0xFF000000.toInt()).copy(alpha = alphaPercent / 100f)

@Composable
fun Keyboard(state: KeyboardState, actions: KeyboardActions) {
    val shape = RoundedCornerShape(CORNER.dp)
    val scope = rememberCoroutineScope()
    val rows = state.rows
    val keyHeight = state.look.keyHeight
    val keysTall = rows.size * keyHeight + (rows.size - 1) * KEY_GAP
    val restTall = PANEL_PADDING * 2 + TOOLBAR_HEIGHT + KEY_GAP + keysTall
    state.restTall = restTall.toFloat()
    val reach by animateFloatAsState(
        if (state.isClipboardOpen) state.clipboardReach else 1f,
        if (state.isPullingClipboard) snap() else spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "clipboardReach",
    )
    val handle by animateFloatAsState(if (state.isClipboardOpen) 1f else 0f, tween(220), label = "clipboardHandle")
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(state.insetReach) { view.requestLayout() }
    /* The panel's own height was the keyboard window's, so every frame of the clipboard's growth and of a handle drag laid the whole window out again; the window stands at the tallest reach while the clipboard is open and the panel grows inside it, its blur's top moved to match. */
    val stageTall = if (state.isClipboardOpen || reach > 1f) restTall * CLIPBOARD_REACH_MOST else restTall.toFloat()
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val panelTop = ((stageTall - restTall * reach) * density).roundToInt()
    androidx.compose.runtime.SideEffect {
        state.panelTop = panelTop
        actions.onPanelTop(panelTop)
    }
    Box(Modifier.fillMaxWidth().height(stageTall.dp), contentAlignment = Alignment.BottomCenter) {
    Box(
        Modifier
            .fillMaxWidth()
            .height((restTall * reach).dp)
            .clip(shape)
            .background(state.look.panelFill)
            .border(1.dp, panelBorder, shape)
            .pointerInput(Unit) { detectTwoFingerPull(state, actions, scope) }
            .pointerInput(Unit) { detectClosePull(state, actions, scope) }
            .pointerInput(Unit) { detectKeyTouches(state, actions, scope) },
    ) {
        Column(Modifier.fillMaxWidth().padding(PANEL_PADDING.dp), verticalArrangement = Arrangement.spacedBy(KEY_GAP.dp)) {
            Toolbar(state, actions::onSuggestion, actions::onForget)
            if (state.isClipboardOpen) ClipboardPanel(state, (keysTall + restTall * (reach - 1f)).roundToInt(), actions::onPaste)
            else rows.forEach { row ->
                Row(Modifier.fillMaxWidth().height(keyHeight.dp), horizontalArrangement = Arrangement.spacedBy(KEY_GAP.dp)) {
                    row.forEach { key ->
                        if (key is Key.Gap) Spacer(Modifier.weight(key.weight))
                        else KeyCap(key, state, Modifier.weight(state.look.weightOf(key)))
                    }
                }
            }
        }
        if (!state.isClipboardOpen) KeyPopups(state)
        if (handle > 0f) Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp)
                .graphicsLayer {
                    alpha = handle
                    scaleX = 0.4f + 0.6f * handle
                }
                .size(HANDLE_WIDTH.dp, HANDLE_HEIGHT.dp)
                .clip(CircleShape)
                .background(Palette.textMuted),
        )
        TwoFingerOverlay(state)
    }
    }
}

@Composable
private fun BoxScope.KeyPopups(state: KeyboardState) {
    BoxWithConstraints(Modifier.matchParentSize()) {
        val rows = state.rows
        val keyHeight = state.look.keyHeight.toFloat()
        val width = maxWidth.value - PANEL_PADDING * 2
        rows.forEachIndexed { rowIndex, row ->
            val top = PANEL_PADDING + TOOLBAR_HEIGHT + KEY_GAP + rowIndex * (keyHeight + KEY_GAP)
            val unit = (width - KEY_GAP * (row.size - 1)) / row.sumOf { state.look.weightOf(it).toDouble() }.toFloat()
            var left = PANEL_PADDING.toFloat()
            row.forEach { key ->
                val keyWidth = state.look.weightOf(key) * unit
                if (key is Key.Character) KeyPopup(key, state, left, top, keyWidth, maxWidth.value)
                left += keyWidth + KEY_GAP
            }
        }
    }
}

@Composable
private fun KeyPopup(key: Key.Character, state: KeyboardState, keyLeft: Float, keyTop: Float, keyWidth: Float, panelWidth: Float) {
    val keyPress = state.pressOf(key)
    val isPressed = keyPress.isPressed
    val shown by animateFloatAsState(if (isPressed) 1f else 0f, tween(if (isPressed) 40 else 120), label = "popup")
    if (shown == 0f) return
    val look = state.look
    val popupWidth = keyWidth + POPUP_WIDEN * 2
    val left = (keyLeft - POPUP_WIDEN).coerceIn(0f, panelWidth - popupWidth)
    val top = (keyTop - POPUP_RISE).coerceAtLeast(0f)
    val shape = RoundedCornerShape(KEY_CORNER.dp)
    val alternate = state.alternateOf(key)
    val text = if (keyPress.pull >= 1f && alternate != null) alternate else key.text
    Box(
        Modifier
            .offset(left.dp, top.dp)
            .size(popupWidth.dp, (keyTop + look.keyHeight - top).dp)
            .graphicsLayer {
                alpha = shown
                val scale = 0.9f + 0.1f * shown
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .clip(shape)
            .background(look.pressedFill.compositeOver(popupBase))
            .border(OUTLINE_WIDTH.dp, look.outline, shape),
        contentAlignment = BiasAlignment(0f, -0.45f),
    ) {
        BasicText(cased(text, state.isShifted), style = TextStyle(color = look.character, fontSize = 32.sp))
    }
}

@Composable
private fun KeyCap(key: Key, state: KeyboardState, modifier: Modifier) {
    val look = state.look
    val keyPress = state.pressOf(key)
    val isPressed = keyPress.isPressed
    val press by animateFloatAsState(if (isPressed) 1f else 0f, tween(if (isPressed) 30 else 160), label = "press")
    val pull by animateFloatAsState(keyPress.pull, if (isPressed) snap() else tween(160), label = "pull")
    val shape = RoundedCornerShape(KEY_CORNER.dp)
    val rest = if (key is Key.Character || key == Key.Space) look.keyFill else look.functionFill
    Box(
        modifier
            .fillMaxHeight()
            .clip(shape)
            .background(lerp(rest, look.pressedFill, press))
            .border(OUTLINE_WIDTH.dp, look.outline.copy(alpha = look.outline.alpha * press), shape),
        contentAlignment = Alignment.Center,
    ) {
        val isShifted = state.isShifted
        when (key) {
            is Key.Character -> {
                BasicText(
                    cased(key.text, isShifted),
                    Modifier.graphicsLayer {
                        alpha = 1f - pull
                        translationX = look.characterX.dp.toPx()
                        translationY = (look.characterY + pull * PULL_DROP).dp.toPx()
                    },
                    style = TextStyle(color = look.character, fontSize = 22.sp),
                )
                val alternate = state.alternateOf(key)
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
                            translationX = (look.alternateX + (look.characterX - look.alternateX) * pull).dp.toPx()
                            translationY = (look.alternateY + (look.characterY - look.alternateY) * pull).dp.toPx()
                        },
                    style = TextStyle(color = lerp(look.alternate, look.character, pull), fontSize = 22.sp),
                )
            }
            is Key.Switch -> BasicText(key.label, style = TextStyle(color = look.function, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            Key.Shift -> ShiftMark(state.shift, state.isShiftHeld, look.function)
            Key.Backspace -> BackspaceMark(look.function)
            Key.Enter -> EnterMark(look.function)
            Key.Space, is Key.Gap -> Unit
        }
    }
}

@Composable
private fun BoxScope.TwoFingerOverlay(state: KeyboardState) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(state.isTwoFingerDone) {
        if (!state.isTwoFingerDone) return@LaunchedEffect
        pop.animateTo(1f, tween(90))
        pop.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
    }
    val pull = state.twoFingerPull
    if (pull == 0f) return
    val reach = abs(pull)
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = OVERLAY_SHADE * reach)), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .size(OVERLAY_ICON.dp)
                .graphicsLayer {
                    alpha = reach
                    // The icon travelled OVERLAY_TRAVEL the pull's way and stayed there, so a finished pull left it that far off the keyboard's centre; it now starts that far behind and arrives at the centre.
                    translationY = (pull - sign(pull)) * OVERLAY_TRAVEL.dp.toPx()
                    val scale = 0.75f + 0.25f * reach + 0.18f * pop.value
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            if (pull > 0f) drawCopyMark() else drawPasteMark()
        }
    }
}

private fun shiftPanel(state: KeyboardState, actions: KeyboardActions, pixels: Float) {
    state.panelShift = pixels
    actions.onPanelShift(pixels)
}

private suspend fun PointerInputScope.detectTwoFingerPull(state: KeyboardState, actions: KeyboardActions, scope: CoroutineScope) {
    val threshold = TWO_FINGER_TRAVEL.dp.toPx()
    val arm = TWO_FINGER_ARM.dp.toPx()
    val give = TWO_FINGER_GIVE.dp.toPx()
    var settle: Job? = null
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val origins = HashMap<PointerId, Float>()
        var isDone = false
        // Two fingers landing at once also happens in fast typing, so the gesture claimed both keys and their presses were lost; it now engages only once both fingers travel the same way past TWO_FINGER_ARM.
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            // The keyboard moves under the fingers, so positions read in its own coordinates fell behind by however far it had already moved; travel is measured with that shift added back.
            pressed.forEach { origins.getOrPut(it.id) { it.position.y + state.panelShift } }
            if (pressed.size >= 2 && !state.isClosing) {
                val travels = pressed.map { it.position.y + state.panelShift - origins.getValue(it.id) }
                val isTogether = travels.all { it >= arm } || travels.all { it <= -arm }
                if (!state.isTwoFingers && isTogether) {
                    state.isTwoFingers = true
                    settle?.cancel()
                    state.panelHome?.cancel()
                    state.isTwoFingerDone = false
                }
                if (state.isTwoFingers) {
                    val travel = travels.average().toFloat()
                    state.twoFingerPull = (travel / threshold).coerceIn(-1f, 1f)
                    val past = (abs(travel) - arm).coerceAtLeast(0f)
                    shiftPanel(state, actions, sign(travel) * give * past / (past + give))
                    if (!isDone && abs(travel) >= threshold) {
                        isDone = true
                        state.isTwoFingerDone = true
                        state.playFeel(FeelFor.TwoFingers)
                        actions.onTwoFingerSwipe(travel > 0)
                    }
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
        if (state.isTwoFingers) state.panelHome = scope.launch {
            animate(state.panelShift, 0f, animationSpec = tween(Durations.HOME, easing = Curves.bubble)) { value, _ -> shiftPanel(state, actions, value) }
        }
        if (state.isTwoFingers) settle = scope.launch {
            if (isDone) delay(OVERLAY_HOLD)
            animate(state.twoFingerPull, 0f, animationSpec = tween(OVERLAY_FADE)) { value, _ -> state.twoFingerPull = value }
            state.isTwoFingerDone = false
        }
        state.isTwoFingers = false
    }
}

private suspend fun PointerInputScope.detectClosePull(state: KeyboardState, actions: KeyboardActions, scope: CoroutineScope) {
    val distance = CLOSE_DISTANCE.dp.toPx()
    val edge = (PANEL_PADDING + TOOLBAR_HEIGHT).dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.position.y > edge) return@awaitEachGesture
        /* A pull down on the open clipboard that missed the handle's narrow zone was the close pull and put the keyboard away, though it was meant to make the clipboard smaller; while the clipboard is open the whole top band is its handle. */
        if (state.isClipboardOpen) return@awaitEachGesture pullClipboard(state, down)
        // The pull moves the keyboard under the finger, so a travel read in its own coordinates lost whatever it had already moved and the keyboard trailed the finger by half; the shift is added back.
        val origin = down.position.y + state.panelShift
        var pull = 0f
        var isArmed = false
        var isLifted = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                isLifted = true
                break
            }
            if (state.isTwoFingers || event.changes.count { it.pressed } > 1) break
            val travel = change.position.y + state.panelShift - origin
            if (!state.isClosing) {
                if (travel < viewConfiguration.touchSlop || abs(change.position.x - down.position.x) > travel) continue
                state.isClosing = true
                state.panelHome?.cancel()
            }
            pull = travel.coerceAtLeast(0f)
            shiftPanel(state, actions, pull)
            if ((pull >= distance) != isArmed) {
                isArmed = pull >= distance
                state.playFeel(FeelFor.Swipe)
            }
            event.changes.forEach { it.consume() }
        }
        if (!state.isClosing) return@awaitEachGesture
        state.isClosing = false
        if (isLifted && isArmed) actions.onClose()
        else state.panelHome = scope.launch {
            animate(pull, 0f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)) { value, _ -> shiftPanel(state, actions, value) }
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.pullClipboard(state: KeyboardState, down: androidx.compose.ui.input.pointer.PointerInputChange) {
    val from = state.clipboardReach
    val tall = state.restTall.dp.toPx()
    val startHeight = size.height
    state.pullFrom = from
    state.isPullingClipboard = true
    var wasLeaving = false
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            /* The finger was read against the panel's own top, which rises as the panel grows, so each frame's growth read as more pull and the height jumped up and down under a still finger; the growth since the press is taken back out. */
            val moved = change.position.y - down.position.y - (size.height - startHeight)
            state.clipboardReach = (from - moved / tall).coerceIn(1f, CLIPBOARD_REACH_MOST)
            val isLeaving = state.clipboardReach < CLIPBOARD_LEAVE
            if (isLeaving != wasLeaving) {
                wasLeaving = isLeaving
                state.playFeel(FeelFor.Swipe)
            }
            event.changes.forEach { it.consume() }
        }
    } finally {
        state.isPullingClipboard = false
        if (state.clipboardReach < CLIPBOARD_LEAVE) state.isClipboardOpen = false
        else state.clipboardReach = state.clipboardReach.coerceAtLeast(CLIPBOARD_REACH)
    }
}

private suspend fun PointerInputScope.detectKeyTouches(state: KeyboardState, actions: KeyboardActions, scope: CoroutineScope) {
    val touches = KeyTouches(state, actions, scope, this)
    awaitEachGesture {
        try {
            do {
                val event = awaitPointerEvent()
                touches.handle(event, size)
            } while (event.changes.any { it.pressed })
        } finally {
            touches.cancelAll()
        }
    }
}

private class Touch(val key: Key, val origin: Offset) {
    var pull = 0f
    var isArmed = false
    var isShiftedByHold = false
    var isCursor = false
    var hasSlid = false
    var isSelecting = false
    var cursorFrom = 0f
    var lineFrom = 0f
    var repeat: Job? = null
    var tap: Tap? = null
}

private class KeyTouches(private val state: KeyboardState, private val actions: KeyboardActions, private val scope: CoroutineScope, density: Density) {
    private val touches = HashMap<PointerId, Touch>()
    private val pixelsPerDp = density.density
    private val swipe = SWIPE_THRESHOLD * pixelsPerDp
    private val cursorArm = CURSOR_ARM * pixelsPerDp
    private val cursorStep = CURSOR_STEP * pixelsPerDp
    private val cursorLine = CURSOR_LINE * pixelsPerDp
    private val padding = PANEL_PADDING * pixelsPerDp
    private val gap = KEY_GAP * pixelsPerDp
    private val keysTop = (PANEL_PADDING + TOOLBAR_HEIGHT + KEY_GAP) * pixelsPerDp
    private val grow = KEY_GROW * pixelsPerDp
    private val reach = KEY_REACH * pixelsPerDp

    fun handle(event: PointerEvent, size: IntSize) {
        if (state.isTwoFingers || state.isClosing) {
            cancelAll()
            return
        }
        event.changes.forEach { change ->
            val touch = touches[change.id]
            when {
                touch == null -> if (change.changedToDownIgnoreConsumed()) begin(change.id, change.position, size)
                !change.pressed -> end(change.id, touch)
                else -> move(touch, change.position)
            }
        }
    }

    // Every key was released while the touches were still listed, so release() saw each key as still held and a cancelled gesture left keys pressed and their pop-ups showing; the list is now emptied first.
    fun cancelAll() {
        val cancelled = touches.values.toList()
        touches.clear()
        cancelled.forEach {
            it.repeat?.cancel()
            release(it.key)
        }
        state.isShiftHeld = false
    }

    private fun begin(id: PointerId, position: Offset, size: IntSize) {
        if (state.isClipboardOpen) return
        val key = keyAt(position, size) ?: return
        val touch = Touch(key, position)
        if (key is Key.Character) touch.tap = tapOf(key, position, size)
        touches[id] = touch
        state.pressOf(key).isPressed = true
        state.playFeel(key.feelFor)
        if (key == Key.Shift) {
            state.isShiftHeld = true
            state.isShiftUsed = false
            return
        }
        if (state.isShiftHeld) {
            state.isShiftUsed = true
            touch.isShiftedByHold = true
        }
        if (key == Key.Backspace) startDeleting(touch)
    }

    private fun move(touch: Touch, position: Offset) {
        val key = touch.key
        if (key == Key.Space) {
            moveCursor(touch, position)
            return
        }
        if (key !is Key.Character || state.alternateOf(key) == null) return
        val pull = ((position.y - touch.origin.y) / swipe).coerceIn(0f, 1f)
        if (pull == touch.pull) return
        touch.pull = pull
        state.pressOf(key).pull = pull
        if ((pull >= 1f) != touch.isArmed) {
            touch.isArmed = pull >= 1f
            state.playFeel(FeelFor.Swipe)
        }
    }

    private fun moveCursor(touch: Touch, position: Offset) {
        val travel = position.x - touch.origin.x
        if (!touch.isCursor) {
            if (abs(travel) < cursorArm && abs(position.y - touch.origin.y) < cursorArm) return
            touch.isCursor = true
            touch.isSelecting = state.shift == ShiftState.Once && state.isShiftByHand
            touch.cursorFrom = touch.origin.x + sign(travel) * (cursorArm - cursorStep)
            touch.lineFrom = touch.origin.y
        }
        val lines = ((position.y - touch.lineFrom) / cursorLine).toInt()
        if (lines != 0) {
            touch.lineFrom += lines * cursorLine
            if (state.isShiftHeld) state.isShiftUsed = true
            touch.hasSlid = false
            actions.onMoveLine(lines, touch.isSelecting || state.isShiftHeld)
            state.playWordClick()
        }
        val steps = ((position.x - touch.cursorFrom) / cursorStep).toInt()
        if (steps == 0) return
        touch.cursorFrom += steps * cursorStep
        if (state.isShiftHeld) state.isShiftUsed = true
        val isStart = !touch.hasSlid
        touch.hasSlid = true
        if (actions.onMoveCursor(steps, touch.isSelecting || state.isShiftHeld, isStart)) state.playWordClick()
    }

    private fun end(id: PointerId, touch: Touch) {
        touches.remove(id)
        touch.repeat?.cancel()
        val key = touch.key
        release(key)
        when {
            key == Key.Shift -> {
                state.isShiftHeld = touches.values.any { it.key == Key.Shift }
                if (!state.isShiftUsed) actions.onKey(key)
            }
            key == Key.Space -> if (!touch.isCursor) actions.onKey(key)
            key is Key.Character -> {
                if (touch.isArmed) state.playFeel(FeelFor.Swipe)
                val text = if (touch.isArmed) state.alternateOf(key) ?: key.text else key.text
                if (!touch.isArmed) touch.tap?.let(actions::onLetterTap)
                actions.onKey(Key.Character(if (touch.isShiftedByHold) cased(text, true) else text))
            }
            key != Key.Backspace -> actions.onKey(key)
        }
    }

    private fun release(key: Key) {
        if (touches.values.any { it.key == key }) return
        val keyPress = state.pressOf(key)
        keyPress.isPressed = false
        keyPress.pull = 0f
    }

    private fun startDeleting(touch: Touch) {
        val isWords = state.isShiftModifier
        val delete = { if (isWords) actions.onDeleteWord() else actions.onKey(Key.Backspace) }
        delete()
        touch.repeat = scope.launch {
            delay(REPEAT_DELAY)
            while (true) {
                delete()
                state.playFeel(FeelFor.FunctionKeys)
                delay(if (isWords) WORD_REPEAT_INTERVAL else REPEAT_INTERVAL)
            }
        }
    }

    private fun keyAt(position: Offset, size: IntSize): Key? {
        if (position.y < keysTop - gap) return null
        val rows = state.rows
        val keyHeight = state.look.keyHeight * pixelsPerDp
        val width = size.width - padding * 2
        val letters = if (state.layer == Layer.Letters) state.nextLetters else emptyMap()
        var inside: Key? = null
        var isAnchored = false
        forEachBox(rows, width, keyHeight) { key, left, top, right, bottom ->
            if (position.x !in left..right || position.y !in top..bottom) return@forEachBox
            inside = key
            isAnchored = abs(position.x - (left + right) / 2) <= (right - left) * KEY_ANCHOR / 2 && abs(position.y - (top + bottom) / 2) <= (bottom - top) * KEY_ANCHOR / 2
        }
        val touched = inside
        if (touched != null && (touched !is Key.Character || isAnchored)) return touched
        var best: Key? = null
        var bestScore = reach
        forEachBox(rows, width, keyHeight) { key, left, top, right, bottom ->
            if (touched != null && key !is Key.Character) return@forEachBox
            val distance = hypot(maxOf(left - position.x, 0f, position.x - right), maxOf(top - position.y, 0f, position.y - bottom))
            val boost = if (key is Key.Character) (letters[key.text.first()] ?: 0f) * grow else 0f
            if (distance - boost < bestScore) {
                bestScore = distance - boost
                best = key
            }
        }
        return best
    }

    private fun tapOf(key: Key.Character, position: Offset, size: IntSize): Tap? {
        val letter = key.text.singleOrNull()?.takeIf { it.isLetter() } ?: return null
        val keyHeight = state.look.keyHeight * pixelsPerDp
        var tap: Tap? = null
        forEachBox(state.rows, size.width - padding * 2, keyHeight) { box, left, top, right, bottom ->
            if (box !== key) return@forEachBox
            val across = right - left + gap
            val down = keyHeight + gap
            tap = Tap(letter, (position.x - (left + right) / 2) / across, (position.y - (top + bottom) / 2) / down, down / across)
        }
        return tap
    }

    private inline fun forEachBox(rows: List<List<Key>>, width: Float, keyHeight: Float, visit: (key: Key, left: Float, top: Float, right: Float, bottom: Float) -> Unit) {
        rows.forEachIndexed { rowIndex, row ->
            val top = keysTop + rowIndex * (keyHeight + gap)
            val unit = (width - gap * (row.size - 1)) / row.sumOf { state.look.weightOf(it).toDouble() }.toFloat()
            var left = padding
            row.forEach { key ->
                val keyWidth = state.look.weightOf(key) * unit
                if (key !is Key.Gap) visit(key, left, top, left + keyWidth, top + keyHeight)
                left += keyWidth + gap
            }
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
private fun ShiftMark(shift: ShiftState, isHeld: Boolean, ink: Color) {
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
        if (shift == ShiftState.Off && !isHeld) drawPath(arrow, ink, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
        else drawPath(arrow, ink, style = Fill)
        if (shift == ShiftState.Locked) drawLine(ink, Offset(width * 0.3f, height * 0.95f), Offset(width * 0.7f, height * 0.95f), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun BackspaceMark(ink: Color) {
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
        drawPath(body, ink, style = stroke)
        drawLine(ink, Offset(width * 0.52f, height * 0.38f), Offset(width * 0.76f, height * 0.62f), stroke.width, StrokeCap.Round)
        drawLine(ink, Offset(width * 0.76f, height * 0.38f), Offset(width * 0.52f, height * 0.62f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun EnterMark(ink: Color) {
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
        drawPath(path, ink, style = stroke)
    }
}

private fun DrawScope.drawCopyMark() {
    val width = size.width
    val height = size.height
    val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawRoundRect(Palette.textBright, Offset(width * 0.36f, height * 0.12f), Size(width * 0.48f, height * 0.58f), CornerRadius(5.dp.toPx()), style = stroke)
    val back = Path().apply {
        moveTo(width * 0.36f, height * 0.3f)
        lineTo(width * 0.16f, height * 0.3f)
        lineTo(width * 0.16f, height * 0.88f)
        lineTo(width * 0.64f, height * 0.88f)
        lineTo(width * 0.64f, height * 0.7f)
    }
    drawPath(back, Palette.textBright, style = stroke)
}

private fun DrawScope.drawPasteMark() {
    val width = size.width
    val height = size.height
    val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawRoundRect(Palette.textBright, Offset(width * 0.2f, height * 0.16f), Size(width * 0.6f, height * 0.76f), CornerRadius(5.dp.toPx()), style = stroke)
    drawRoundRect(Palette.textBright, Offset(width * 0.37f, height * 0.06f), Size(width * 0.26f, height * 0.17f), CornerRadius(3.dp.toPx()))
    val arrow = Path().apply {
        moveTo(width * 0.5f, height * 0.36f)
        lineTo(width * 0.5f, height * 0.74f)
        moveTo(width * 0.36f, height * 0.6f)
        lineTo(width * 0.5f, height * 0.74f)
        lineTo(width * 0.64f, height * 0.6f)
    }
    drawPath(arrow, Palette.textBright, style = stroke)
}
