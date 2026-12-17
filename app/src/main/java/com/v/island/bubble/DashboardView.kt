package com.v.island.bubble

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.v.island.vas.Curves
import com.v.island.vas.Durations
import com.v.island.vas.Faces
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.LocalAccent
import com.v.island.vas.Palette
import com.v.island.vas.SquircleShape
import com.v.island.vas.pressable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import androidx.compose.animation.core.spring
import kotlin.math.exp
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.flow.first
import kotlin.math.sqrt
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

private class PanelGeometry(screenWidth: Float, val screenHeight: Float, nowTall: Float) {
    val left = Dashboard.MARGIN
    val top = Dashboard.CORNER_INSET + Dashboard.CORNER_TALL + Dashboard.QUICK_CLEARANCE
    val width = screenWidth - Dashboard.MARGIN * 2f
    val height = screenHeight - top - Dashboard.MARGIN
    /* Landscape laid the portrait column across a screen 278 tall, so the sections overran each other and the foot; the stats stand top-left, the toggles run along the foot and the system section is the right-hand end, where the thumb holding the phone is. */
    val isWide = screenWidth > screenHeight
    val gridSpread = if (isWide) WIDE_GRID_SPREAD else KNOB_GAP
    val gridWide = GRID_COLUMN * 2f + gridSpread
    val systemWide = if (isWide) gridWide * WIDE_GRID_SCALE + WIDE_GRID_SHIFT + LEVELS_WIDE + LEVELS_INSET else width
    val systemLeft = if (isWide) width - systemWide else 0f
    val wideDivider = systemLeft - WIDE_DIVIDER_ROOM - 1f
    val knobWide = if (isWide) wideDivider - WIDE_DIVIDER_ROOM else width + Dashboard.MARGIN * 2f
    val statsWide = if (isWide) WIDE_STATS else width
    val systemFit = if (isWide) min(1f, height / LEVELS_TALL) else 1f
    val statsTall = if (isWide) height - Dashboard.KNOB_SIZE - Dashboard.GAP else height * STATS_SHARE
    val band = height * TOGGLE_SHARE
    val lift = max(0f, (band - Dashboard.KNOB_SIZE) / 2f)
    val firstDivider = statsTall + Dashboard.GAP + DIVIDER_SHIFT
    val systemTop = firstDivider + 1f + DIVIDER_ROOM + Dashboard.GAP
    val raise = SYSTEM_RAISE + screenHeight * SYSTEM_RAISE_SHARE
    val knobTop = if (isWide) height - Dashboard.KNOB_SIZE - WIDE_KNOB_LIFT else height - lift * KNOB_LIFT_SHARE - Dashboard.KNOB_SIZE
    /* Mirrors html.lock-live in pill.css: with the Now bubble standing over the toggles the lower divider sits a gap above it, so the room over the bubble and under it are one measurement. */
    val secondDivider = if (nowTall > 0f) min(height - band - Dashboard.GAP - DIVIDER_SHIFT, knobTop - NowBubble.PANEL_GAP * 2f - min(nowTall, NowBubble.COMPACT_HEIGHT)) - 1f
    else height - band - Dashboard.GAP - DIVIDER_SHIFT - 1f
    val systemBottom = secondDivider - DIVIDER_ROOM - Dashboard.GAP
    val systemTall = systemBottom - systemTop
    val gridTop = if (isWide) (height - GRID_TALL) / 2f else systemTop + (systemTall - GRID_TALL) / 2f - raise
    val gridRow = (GRID_TALL - Dashboard.GAP * 2f) / 3f
    val vitalsCentre = STATS_DROP + WEATHER_TALL + Dashboard.GAP + VITALS_TALL / 2f
    val transferCentre = STATS_DROP + WEATHER_TALL + Dashboard.GAP * 2f + VITALS_TALL + TRANSFER_TALL / 2f
    val levelsCentre = if (isWide) height / 2f else systemTop + systemTall / 2f - raise
    /* The small pill stood centred in the room over the toggles and the open one sank onto them, so it opened downwards past home's pill, which grows only upwards; both stand on the toggles, the Dashboard drops by the small one's difference to home, and the toggles rise with it. */
    val nowRest = knobTop - NowBubble.PANEL_GAP
}

private enum class PopKind { Plain, Turning, Knob, Level, Top }

private class PopRoll {
    val strength = 0.6f + Random.nextFloat() * 0.4f
    val throwEase: Easing = CubicBezierEasing(0.3f, 1.1f + Random.nextFloat() * 0.35f, 0.6f, 1f)
    val throwMilliseconds = (Dashboard.POP * (0.8f + Random.nextFloat() * 0.2f)).roundToInt()
    val jitter = Random.nextInt(Dashboard.JITTER + 1)
}

/* The finger's pull, as each section follows it: those nearer the side the finger leads from follow tighter, the rest trail. */
@Composable
private fun rememberStretch(dashboard: Dashboard, centre: Float, panelTall: Float): androidx.compose.runtime.FloatState {
    val stretch = remember { mutableFloatStateOf(0f) }
    val place = rememberUpdatedState(centre / panelTall.coerceAtLeast(1f))
    /* Every move of the finger restarted each section's spring, and a spring restarted every frame never leaves its first frame, so the sections stood still until the finger let go; one spring per section chases the drag frame by frame instead. */
    LaunchedEffect(dashboard) {
        fun leadOf(drag: Float) = if (drag >= 0f) 1f - place.value.coerceIn(0f, 1f) else place.value.coerceIn(0f, 1f)
        fun goalOf(drag: Float): Float {
            val reach = if (drag > 0f) Dashboard.STRETCH_DOWN * (1f - exp(-drag / Dashboard.STRETCH_DOWN)) else drag
            return reach * (STRETCH_TRAIL + (1f - STRETCH_TRAIL) * leadOf(drag))
        }
        var velocity = 0f
        while (true) {
            snapshotFlow { goalOf(dashboard.stretch) }.first { it != stretch.floatValue }
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val step = ((now - last) / 1_000_000_000f).coerceAtMost(STRETCH_STEP_LIMIT)
                last = now
                val drag = dashboard.stretch
                val goal = goalOf(drag)
                val stiffness = STRETCH_SOFT + (STRETCH_STIFF - STRETCH_SOFT) * leadOf(drag)
                val shown = stretch.floatValue
                velocity += (stiffness * (goal - shown) - 2f * STRETCH_DAMPING * sqrt(stiffness) * velocity) * step
                stretch.floatValue = shown + velocity * step
                if (abs(goal - stretch.floatValue) < STRETCH_REST && abs(velocity) < STRETCH_REST) {
                    stretch.floatValue = goal
                    velocity = 0f
                    break
                }
            }
        }
    }
    return stretch
}

private fun outOf(shown: Float) = (-shown / STRETCH_OUT).coerceIn(0f, 1f)

@Composable
private fun Modifier.pop(dashboard: Dashboard, centre: Float, panelTall: Float, kind: PopKind): Modifier {
    val generation = dashboard.generation
    val reach = (panelTall / 2f).coerceAtLeast(1f)
    val fromCentre = ((centre - panelTall / 2f) / reach).coerceIn(-1f, 1f)
    val rank = ((1f - abs(fromCentre)) * Dashboard.RANK_STEPS).roundToInt()
    val side = if (fromCentre < 0f) -1f else 1f
    val roll = remember(generation) { PopRoll() }
    val isBornSettled = remember { dashboard.isOpen && !dashboard.areReadingsHeld }
    val bornGeneration = remember { generation }
    val pull = (fromCentre * Dashboard.PULL + side * Dashboard.PULL_FLOOR) * if (kind == PopKind.Knob) roll.strength else 1f
    val progress = remember { Animatable(if (isBornSettled) 1f else 0f) }
    val stretch = rememberStretch(dashboard, centre, panelTall)
    var isLeaving by remember { mutableStateOf(false) }
    val shownTurn = remember { floatArrayOf(0f, 0f) }
    LaunchedEffect(generation) {
        if (isBornSettled && generation == bornGeneration) return@LaunchedEffect
        if (dashboard.isOpen) {
            shownTurn[1] = if (progress.value > 0.001f) shownTurn[0] + 360f else 0f
            isLeaving = false
            progress.snapTo(0f)
            val jitter = if (kind == PopKind.Turning) roll.jitter else 0
            delay((rank * Dashboard.STAGGER + jitter).toLong())
            if (kind == PopKind.Top) {
                progress.animateTo(1f, tween(TOP_FADE, easing = Curves.enter))
                return@LaunchedEffect
            }
            progress.animateTo(1f, if (kind == PopKind.Knob) tween(roll.throwMilliseconds, easing = roll.throwEase) else tween(Dashboard.POP, easing = Curves.sling))
        } else {
            /* Pushing the Dashboard up shrank and faded every section on a formula of its own, and the leave that followed started again from full size; the push plays the leave itself, which carries on from where the finger let go. */
            progress.snapTo(progress.value * (1f - outOf(stretch.floatValue)))
            shownTurn[1] = shownTurn[0] - (1f - progress.value) * 180f
            isLeaving = true
            if (kind == PopKind.Top) {
                progress.animateTo(0f, tween(TOP_LEAVE, easing = Curves.leave))
                return@LaunchedEffect
            }
            delay(((Dashboard.RANK_STEPS - rank) * Dashboard.DROP_STAGGER).toLong())
            progress.animateTo(0f, tween(Dashboard.COLLAPSE, easing = Curves.leave))
        }
    }
    val solo = remember { Animatable(1f) }
    val soloRank = remember(dashboard.soloGeneration) { Random.nextInt(Dashboard.SOLO_RANKS + 1) }
    LaunchedEffect(dashboard.isSoloOut) {
        if (kind == PopKind.Level) return@LaunchedEffect
        if (dashboard.isSoloOut) {
            delay(soloRank * SOLO_SHRINK_STEP)
            solo.animateTo(0f, tween(SOLO_SHRINK, easing = Curves.leave))
        } else if (solo.value < 1f) {
            delay(soloRank * SOLO_SWELL_STEP)
            solo.animateTo(1f, tween(SOLO_SWELL, easing = Curves.sling))
        }
    }
    val turnsIn = kind == PopKind.Turning || kind == PopKind.Knob
    return graphicsLayer {
        /* The connection buttons slid down inside their own clipped window when the Dashboard was pulled down and faded out at its foot; the window is pulled down instead. */
        if (kind != PopKind.Turning) translationY = stretch.floatValue.coerceAtLeast(0f) * density
    }.graphicsLayer {
        val out = if (isLeaving) 0f else outOf(stretch.floatValue)
        val isGoing = isLeaving || out > 0f
        val value = progress.value * (1f - out)
        val soloValue = solo.value
        val rest = 1f - value
        // The battery and stats were thrown in from past the screen top with an overshoot, so they flew over the clock and each other; they slide in from past the screen top without overshoot, already near full size.
        if (kind == PopKind.Top && !isGoing) {
            alpha = (value * TOP_FADE_SHARE).coerceIn(0f, 1f) * soloValue
            translationY += -(centre + TOP_DROP) * rest * density
            scaleX = (TOP_SCALE + (1f - TOP_SCALE) * value) * soloValue
            scaleY = scaleX
            return@graphicsLayer
        }
        if (kind == PopKind.Top) {
            alpha = (value * TOP_FADE_SHARE).coerceIn(0f, 1f)
            translationY += -(centre + TOP_DROP) * rest * density
            scaleX = TOP_SCALE + (1f - TOP_SCALE) * value
            scaleY = scaleX
            return@graphicsLayer
        }
        val scale = value * soloValue
        scaleX = scale
        scaleY = scale
        if (isGoing) {
            alpha = value.coerceIn(0f, 1f) * soloValue
            // Leaving switched the spin to a new formula from zero, so a half-entered or overshot control snapped back to its original rotation; the turn it had is carried into the exit.
            rotationZ = if (turnsIn) rest * 180f + (if (isLeaving) shownTurn[1] else 0f) else 0f
            shownTurn[0] = rotationZ
            translationY += if (kind == PopKind.Turning) 0f else rest * pull * 0.6f * density
        } else {
            alpha = soloValue
            rotationZ = if (turnsIn) rest * -360f + shownTurn[1] * rest else 0f
            shownTurn[0] = rotationZ
            translationY += if (kind == PopKind.Turning) 0f else rest * (if (kind == PopKind.Level) -pull else pull) * density
        }
    }
}

@Composable
private fun Modifier.control(
    dashboard: Dashboard,
    id: String,
    pressedScale: Float,
    isEnabled: Boolean = true,
    onHold: (() -> Unit)? = null,
    onTap: () -> Unit,
): Modifier {
    var isPressing by remember { mutableStateOf(false) }
    val scale = animateFloatAsState(if (isPressing) pressedScale else 1f, tween(200, easing = Curves.split), label = "press")
    val tap = rememberUpdatedState(onTap)
    val hold = rememberUpdatedState(onHold)
    val enabled = rememberUpdatedState(isEnabled)
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(id) {
        dashboard.controls[id] = DashboardControl(
            bounds = {
                val coordinates = placed[0]
                if (coordinates == null || !coordinates.isAttached) Rect.Zero
                else coordinates.boundsInRoot().let { Rect(it.left / Island.density, it.top / Island.density, it.right / Island.density, it.bottom / Island.density) }
            },
            onTap = { if (enabled.value) tap.value() },
        )
        onDispose { dashboard.controls.remove(id) }
    }
    return this
        .onGloballyPositioned { placed[0] = it }
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .pointerInput(id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                dashboard.isControlTouch = true
                isPressing = true
                var isHeld = false
                val holdJob = hold.value?.let { action ->
                    Island.scope.launch {
                        delay(Durations.HOLD.toLong())
                        isHeld = true
                        isPressing = false
                        action()
                    }
                }
                var travel = 0f
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    travel = max(travel, (change.position - down.position).getDistance() / density)
                    if (travel > Dashboard.KNOB_DRAG_SLOP) {
                        holdJob?.cancel()
                        isPressing = false
                    }
                    if (!change.pressed) {
                        holdJob?.cancel()
                        if (!isHeld && travel < Dashboard.TAP_SLOP && !Island.wasCancelled && dashboard.isOpen && enabled.value) tap.value()
                        break
                    }
                }
                holdJob?.cancel()
                isPressing = false
            }
        }
}

private suspend fun PointerInputScope.ground(dashboard: Dashboard) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    // A swipe of the toggle or connection row stayed marked until that row was touched again, so every pull that started anywhere else was refused; each touch starts unmarked.
    dashboard.isKnobSwiped = false
    dashboard.isConnectionSwiped = false
    val isFromControl = dashboard.isControlTouch
    val isFromLevel = dashboard.isLevelTouch || dashboard.isConnectionTouch
    var isStretching = false
    var travel = 0f
    val trail = ArrayList<Triple<Float, Float, Long>>()
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        val across = (change.position.x - down.position.x) / density
        val drop = (change.position.y - down.position.y) / density
        trail.add(Triple(change.position.x / density, change.position.y / density, change.uptimeMillis))
        travel = max(travel, hypot(across, drop))
        if (!change.pressed) {
            if (!isFromControl && !isStretching && travel < Dashboard.TAP_SLOP && !Island.wasCancelled && dashboard.isOpen) {
                dashboard.tapGround(Offset(change.position.x / density, change.position.y / density))
            }
            if (isStretching) {
                val thrown = Sling.throwOf(trail)
                if ((thrown?.y ?: 0f) < -Dashboard.PUSH_THROW) dashboard.close(thrown)
                else dashboard.stretchTo(0f)
            }
            break
        }
        if (!isStretching && !isFromLevel && !dashboard.isKnobSwiped && !dashboard.isConnectionSwiped && travel > Dashboard.KNOB_DRAG_SLOP && abs(drop) > abs(across)) isStretching = true
        if (isStretching) dashboard.stretchTo(drop)
        /* A push up only left once the finger let go, so the Dashboard hung on the finger; a short push past the threshold plays the whole leave by itself. */
        if (isStretching && drop < -Dashboard.PUSH_COMMIT) {
            dashboard.close(Sling.throwOf(trail))
            break
        }
    }
    if (isStretching && dashboard.isOpen && dashboard.stretch != 0f) dashboard.stretchTo(0f)
    dashboard.isControlTouch = false
    dashboard.isLevelTouch = false
    dashboard.isConnectionTouch = false
}

/* Mirrors FOCUS_RAMP in js/liquid.js. */
private const val FOCUS_RAMP = 240

@Composable
fun DashboardScrim(dashboard: Dashboard) {
    val isShown = dashboard.isOpen && !dashboard.isSoloOut
    val opacity = animateFloatAsState(
        if (isShown) 1f else 0f,
        when {
            isShown -> tween(15)
            dashboard.isSoloOut -> tween(Dashboard.SOLO_FROST, easing = Curves.leave)
            else -> tween(84)
        },
        label = "scrim",
    )
    val frost = animateFloatAsState(
        if (isShown) 1f else 0f,
        tween(if (isShown) 62 else if (dashboard.isSoloOut) Dashboard.SOLO_FROST else 270, easing = Curves.sweep),
        label = "frost",
    )
    /* Mirrors focusFrost in js/liquid.js: a focused Alert and the open Notifications menu frost the screen through the Dashboard's own pane. */
    val bubble = Island.bubble
    val isFocused = bubble.size == Size.AlertCentre || bubble.size == Size.Notifications && !Island.isCovered
    val focus = animateFloatAsState(if (isFocused) 1f else 0f, tween(FOCUS_RAMP, easing = FastOutSlowInEasing), label = "focus")
    /* The Dashboard darkened the screen behind it and the Notifications menu left it bright; the open menu darkens it the same way. */
    val isMenuOpen = bubble.size == Size.Notifications && !Island.isCovered
    val menuDim = animateFloatAsState(if (isMenuOpen) 1f else 0f, tween(FOCUS_RAMP, easing = FastOutSlowInEasing), label = "menuDim")
    Canvas(Modifier.fillMaxSize()) {
        val stepped = (maxOf(frost.value, focus.value) * FROST_STEPS).roundToInt() / FROST_STEPS.toFloat()
        if (stepped != Island.frost) {
            Island.frost = stepped
            Island.onBlobsDrawn()
        }
        val dim = maxOf(opacity.value, menuDim.value)
        if (dim > 0f) drawRect(SCRIM.copy(alpha = SCRIM.alpha * dim))
    }
}

@Composable
fun DashboardPanel(dashboard: Dashboard) {
    val isOpen = dashboard.isOpen
    val screenWidth = Island.screenWidth
    val screenHeight = Island.screenHeight
    SideEffect {
        if (isOpen) Island.regions[Region.Dashboard] = Rect(0f, 0f, screenWidth, screenHeight)
        else Island.regions.remove(Region.Dashboard)
    }
    val now = Island.now
    val nowTallTarget = if (now.isInPanel) now.restHeight else 0f
    val nowTall = animateFloatAsState(nowTallTarget, tween(NowBubble.GROW, easing = Curves.bubble), label = "nowTall")
    val geometry = PanelGeometry(screenWidth, screenHeight, nowTall.value)
    /* The Now rest was read off the geometry mid-animation, so every frame of the panel making room retargeted the pill's own tween and it crawled downwards while the Dashboard recomposed under it; the rest is the settled layout's. */
    val nowRest = remember(screenWidth, screenHeight, nowTallTarget) { PanelGeometry(screenWidth, screenHeight, nowTallTarget).nowRest }
    val compactRest = remember(screenWidth, screenHeight) { PanelGeometry(screenWidth, screenHeight, NowBubble.COMPACT_HEIGHT).let { it.top + it.nowRest } }
    val openRest = remember(screenWidth, screenHeight) { PanelGeometry(screenWidth, screenHeight, NowBubble.HEIGHT).let { it.top + it.nowRest } }
    SideEffect {
        dashboard.nowBottom = geometry.top + nowRest
        dashboard.compactNowBottom = compactRest
        dashboard.openNowBottom = openRest
    }
    var hasOpened by remember { mutableStateOf(false) }
    if (isOpen) hasOpened = true
    // Every open built the whole panel from nothing on the main thread, so the first frames of the open ran 30 to 90 ms; it now stays composed and hidden after the first open.
    if (!hasOpened) return
    val isHidden = !isOpen && !dashboard.isLeaving
    val appearance = Island.appearance
    val paired = Island.connectivity?.paired
    val pairedCount = paired?.names?.size ?: 0
    LaunchedEffect(pairedCount, isOpen) {
        if (pairedCount < 2 || !isOpen) {
            dashboard.pairedTurn = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(Dashboard.PAIRED_SWAP)
            dashboard.pairedTurn += 1
        }
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (isHidden) 0f else 1f }.then(if (isOpen) Modifier.pointerInput(dashboard) { ground(dashboard) } else Modifier)) {
        Box(
            Modifier
                .offset { IntOffset((geometry.left * Island.density).roundToInt(), ((geometry.top + Island.now.panelDrop) * Island.density).roundToInt()) }
                .size(geometry.width.dp, geometry.height.dp),
        ) {
            StatsSection(dashboard, geometry, appearance)
            if (geometry.isWide) WideDivider(dashboard, geometry, appearance)
            else Divider(dashboard, geometry.firstDivider, geometry.width, appearance)
            SystemSection(dashboard, geometry, appearance)
            if (!geometry.isWide) Divider(dashboard, geometry.secondDivider, geometry.width, appearance)
            KnobRow(dashboard, geometry, appearance)
        }
    }
}

@Composable
private fun appearing(dashboard: Dashboard, delayMilliseconds: Int, isSoloSensitive: Boolean = true): Float {
    val isShown = dashboard.isOpen && !(isSoloSensitive && dashboard.isSoloOut)
    return animateFloatAsState(
        if (isShown) 1f else 0f,
        when {
            isShown -> tween(1, delayMilliseconds)
            dashboard.isSoloOut -> tween(110, easing = Curves.leave)
            else -> tween(200)
        },
        label = "appear",
    ).value
}

@Composable
private fun Divider(dashboard: Dashboard, top: Float, panelWide: Float, appearance: Appearance) {
    if (!appearance.hasDividers) return
    val shown = appearing(dashboard, 180)
    val wide = panelWide * DIVIDER_SHARE
    Box(
        Modifier
            .offset { IntOffset((((panelWide - wide) / 2f) * Island.density).roundToInt(), (top * Island.density).roundToInt()) }
            .size(wide.dp, 1.dp)
            .graphicsLayer { alpha = shown * 0.5f }
            .background(Brush.horizontalGradient(listOf(Color.Transparent, Palette.textMuted, Color.Transparent)), RoundedCornerShape(1.dp)),
    )
}

@Composable
private fun WideDivider(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance) {
    if (!appearance.hasDividers) return
    val shown = appearing(dashboard, 180)
    val tall = geometry.height * WIDE_DIVIDER_SHARE
    Box(
        Modifier
            .offset { IntOffset((geometry.wideDivider * Island.density).roundToInt(), (((geometry.height - tall) / 2f) * Island.density).roundToInt()) }
            .size(1.dp, tall.dp)
            .graphicsLayer { alpha = shown * 0.5f }
            .background(Brush.verticalGradient(listOf(Color.Transparent, Palette.textMuted, Color.Transparent)), RoundedCornerShape(1.dp)),
    )
}

private fun Modifier.resized(growth: Offset, isEndAnchored: Boolean): Modifier = layout { measurable, constraints ->
    val wide = (constraints.maxWidth + growth.x * density).roundToInt().coerceAtLeast(0)
    val tall = (constraints.maxHeight + growth.y * density).roundToInt().coerceAtLeast(0)
    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(wide, tall))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(if (isEndAnchored) constraints.maxWidth - wide else 0, 0) }
}

private fun Modifier.below(gap: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
    layout(placeable.width, 0) { placeable.place(0, gap.dp.roundToPx()) }
}

private fun Modifier.above(gap: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
    layout(placeable.width, 0) { placeable.place(0, -placeable.height - gap.dp.roundToPx()) }
}

private fun Modifier.shifted(group: DashboardGroup): Modifier = offset {
    val shift = Island.appearance.shift(group)
    val lift = if (group == DashboardGroup.Weather) Island.now.panelDrop else 0f
    IntOffset((shift.x * Island.density).roundToInt(), ((shift.y - lift) * Island.density).roundToInt())
}.recorded(group)

private fun Modifier.recorded(group: DashboardGroup): Modifier = onGloballyPositioned { coordinates ->
    val bounds = coordinates.boundsInRoot()
    val density = Island.density
    Island.dashboard.groupBounds[group] = Rect(bounds.left / density, bounds.top / density, bounds.right / density, bounds.bottom / density)
}

@Composable
private fun QuickBubble(modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = SquircleShape(24.dp), content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .clip(shape)
            .background(Island.appearance.pillFill)
            .border(1.dp, Palette.border, shape),
        content = content,
    )
}

@Composable
private fun StatsSection(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance) {
    LaunchedEffect(dashboard.isOpen) {
        while (dashboard.isOpen) {
            delay(VITALS_REFRESH)
            Island.actions.requestVitals()
        }
    }
    Column(
        Modifier
            .size(geometry.statsWide.dp, geometry.statsTall.dp)
            .padding(top = (if (geometry.isWide) 0f else STATS_DROP).dp, start = STATS_INSET.dp, end = STATS_INSET.dp),
        verticalArrangement = Arrangement.spacedBy(Dashboard.GAP.dp),
    ) {
        Row(Modifier.fillMaxWidth().height((if (geometry.isWide) WIDE_BATTERY_TALL else VITALS_TALL).dp), horizontalArrangement = Arrangement.spacedBy(Dashboard.GAP.dp)) {
            if (geometry.isWide) BatteryBubble(dashboard, geometry, appearance, Modifier.weight(1f).fillMaxHeight().shifted(DashboardGroup.Battery).resized(appearance.batteryGrowth, isEndAnchored = true))
            else {
                Spacer(Modifier.weight(1f))
                BatteryBubble(dashboard, geometry, appearance, Modifier.width(SIDE_WIDE.dp).fillMaxHeight().shifted(DashboardGroup.Battery).resized(appearance.batteryGrowth, isEndAnchored = true))
            }
        }
        WeatherLine(dashboard, appearance)
        if (!geometry.isWide) TransferRow(dashboard, geometry, appearance, Modifier.fillMaxWidth())
    }
    if (geometry.isWide) {
        TransferRow(
            dashboard, geometry, appearance,
            Modifier.offset { IntOffset(((geometry.statsWide + Dashboard.GAP) * Island.density).roundToInt(), 0) }.width(WIDE_TRANSFER.dp),
        )
    }
}

@Composable
private fun TransferRow(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance, modifier: Modifier) {
    Row(modifier.shifted(DashboardGroup.Data).height(TRANSFER_TALL.dp), horizontalArrangement = Arrangement.spacedBy(Dashboard.GAP.dp)) {
        Spacer(Modifier.weight(1f))
        if (Island.connectivity?.isUsb == true) UsbBubble(dashboard, geometry, appearance, Modifier.width(SIDE_WIDE.dp).fillMaxHeight())
    }
}

/* The glyph beside a held reading stood there alone before the sweep showed the reading it belongs to; the two keep their room unseen and are swept in as one. */
@Composable
private fun HeldReveal(dashboard: Dashboard, key: String, bar: Color, modifier: Modifier, delayMilliseconds: Int = 0, line: @Composable () -> Unit) {
    if (dashboard.isWeatherHeld) Box(modifier.graphicsLayer { alpha = 0f }) { line() }
    else Reveal(key, bar, delayMilliseconds, modifier = modifier) { line() }
}

@Composable
private fun WeatherLine(dashboard: Dashboard, appearance: Appearance) {
    val shown = appearing(dashboard, 40)
    val weather = dashboard.weather
    val accent = LocalAccent.current
    Box(
        Modifier.fillMaxWidth().height(WEATHER_TALL.dp).shifted(DashboardGroup.Weather).graphicsLayer { alpha = shown; translationY = -WEATHER_RAISE * density },
        contentAlignment = Alignment.TopCenter,
    ) {
        val style = type(0.66f, Color.White, Faces.mono, appearance.statsScale, lineHeight = 1f)
        val degrees = weather?.degrees(appearance.isFahrenheit) ?: if (appearance.isFahrenheit) "--°F" else "--°C"
        val condition = weather?.condition.orEmpty()
        /* The three rows swept in under one bar as a single block; each row has its own bar, a little after the one above it. */
        Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(WEATHER_ROW_GAP.dp)) {
            HeldReveal(dashboard, degrees, accent, Modifier) { BasicText(degrees, style = style, maxLines = 1, softWrap = false) }
            if (weather != null) HeldReveal(dashboard, condition, accent, Modifier, WEATHER_ROW_STAGGER) { WeatherRow(skyGlyph(weather.sky), condition, style, Color.White, Modifier.size(WEATHER_GLYPH.dp)) }
            if (weather != null && weather.windText.isNotEmpty()) HeldReveal(dashboard, weather.windText, accent, Modifier, WEATHER_ROW_STAGGER * 2) { WeatherRow(weather.windGlyph, weather.windText, style, Color.White, Modifier.size(WEATHER_GLYPH.dp)) }
        }
    }
}

fun skyGlyph(sky: String): Glyph = when (sky) {
    "clear" -> Glyphs.weatherClear
    "rain" -> Glyphs.weatherRain
    else -> Glyphs.weatherCloud
}

@Composable
private fun WeatherRow(glyph: Glyph, text: String, style: TextStyle, ink: Color, glyphModifier: Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WEATHER_ROW_SPACE.dp)) {
        GlyphIcon(glyph, ink, glyphModifier)
        if (text.isNotEmpty()) BasicText(text, style = style, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BatteryBubble(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance, modifier: Modifier) {
    val charge = Island.charge
    val percent = charge?.percent ?: -1
    val isPlugged = charge?.isPlugged == true
    val colour = animateColorAsState(if (charge == null) Palette.textFaint else StatusBubble.chargeColour(charge), tween(500), label = "charge")
    val border = animateColorAsState(if (isPlugged) StatusBubble.CHARGING_COLOUR else StatusBubble.CHARGING_COLOUR.copy(alpha = 0f), tween(500), label = "border")
    val isSaving = dashboard.toggles.switches["saver"] == true
    val isLow = !isPlugged && percent in 0..BATTERY_CRITICAL
    val edge = animateColorAsState(
        when {
            isLow -> BATTERY_LOW_EDGE
            isSaving -> Palette.toggles.getValue("saver")
            else -> Color.White
        },
        tween(500),
        label = "edge",
    )
    val share = (percent.coerceAtLeast(0)) / 100f
    Box(modifier.pop(dashboard, geometry.vitalsCentre, geometry.height, PopKind.Top)) {
    ChargeCaption(dashboard, appearance, Modifier.align(Alignment.TopEnd).fillMaxWidth())
    BatteryCaption(dashboard, appearance, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
    Row(
        Modifier
            .fillMaxSize()
            .control(dashboard, "battery", 0.97f, onHold = { dashboard.openSettings("battery") }) { dashboard.openSettings("battery") },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).fillMaxHeight().graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(vertical = CELL_INSET.dp)
                    .drawWithContent {
                        val outline = BATTERY_OUTLINE.dp.toPx()
                        val well = CELL_SHAPE.createOutline(size, layoutDirection, this)
                        drawOutline(well, BATTERY_WELL)
                        val wide = batteryFillWide(size.width, share, this)
                        if (wide > 0f) {
                            val inset = batteryInset(this)
                            val fill = FILL_SHAPE.createOutline(androidx.compose.ui.geometry.Size(wide, size.height - inset * 2f), layoutDirection, this)
                            val bed = FILL_SHAPE.createOutline(androidx.compose.ui.geometry.Size(size.width - inset * 2f, size.height - inset * 2f), layoutDirection, this)
                            // A narrow fill took a squircle of its own width, so its corners were far tighter than the ring's and the gap between them swelled at the corners; it is cut to the cell's inner squircle, which runs parallel to the ring.
                            translate(inset, inset) { clipPath(androidx.compose.ui.graphics.Path().apply { addOutline(bed) }) { drawOutline(fill, colour.value) } }
                        }
                        drawContent()
                        // The ring was stroked along the cell's own outline, so half its width fell outside it and the corners thinned out; it is drawn inset by half its width on a squircle shrunk by the same amount.
                        val ring = RING_SHAPE.createOutline(androidx.compose.ui.geometry.Size(size.width - outline, size.height - outline), layoutDirection, this)
                        translate(outline / 2f, outline / 2f) { drawOutline(ring, border.value, style = Stroke(outline)) }
                    },
            ) {
                if (isPlugged && dashboard.isOpen) ChargeBubbles(share)
                BatteryInk(dashboard, appearance, share, inkOf(colour.value, INK_WELL_SATURATION, INK_WELL_VALUE), isOverFill = false)
                BatteryInk(dashboard, appearance, share, inkOf(colour.value, INK_FILL_SATURATION, INK_FILL_VALUE), isOverFill = true)
            }
        }
        Box(
            Modifier
                .padding(start = 3.dp)
                .width(5.dp)
                .fillMaxHeight(0.3f)
                .background(edge.value, RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp)),
        )
    }
    }
}

@Composable
private fun BatteryCaption(dashboard: Dashboard, appearance: Appearance, modifier: Modifier) {
    val vitals = dashboard.vitals
    ScrambleText(
        if (vitals == null) "--°C" else String.format(java.util.Locale.ROOT, "%.1f°C", vitals.celsius),
        type(0.6f, Palette.textBright, Faces.mono, appearance.statsScale, lineHeight = 1f),
        200,
        modifier.below(CAPTION_GAP),
        Alignment.End,
        isAway = !dashboard.isOpen,
        isScrambledOnChange = false,
    )
}

@Composable
private fun ChargeCaption(dashboard: Dashboard, appearance: Appearance, modifier: Modifier) {
    val charge = Island.charge
    if (charge?.isPlugged != true) return
    val vitals = dashboard.vitals
    val style = type(0.6f, Palette.textBright, Faces.mono, appearance.statsScale, lineHeight = 1f)
    Column(modifier.above(CAPTION_GAP), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(CAPTION_LINE_GAP.dp)) {
        if (charge.remainingMinutes >= 0) ScrambleText(remainingCharge(charge.remainingMinutes), style, 200, Modifier.fillMaxWidth(), Alignment.End, isAway = !dashboard.isOpen, isScrambledOnChange = false)
        ScrambleText(if (vitals == null) "-- W" else String.format(java.util.Locale.ROOT, "%.1f W", vitals.watts), style, 200, Modifier.fillMaxWidth(), Alignment.End, isAway = !dashboard.isOpen, isScrambledOnChange = false)
    }
}

private fun inkOf(colour: Color, saturation: Float, value: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(colour.toArgb(), hsv)
    hsv[1] = (hsv[1] * saturation).coerceIn(0f, 1f)
    hsv[2] = value
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun batteryInset(density: androidx.compose.ui.unit.Density) = with(density) { (BATTERY_OUTLINE + 3f).dp.toPx() }

private fun batteryFillWide(width: Float, share: Float, density: androidx.compose.ui.unit.Density) = max(0f, (width - batteryInset(density) * 2f) * share)

private val CELL_SHAPE = SquircleShape(30.dp)
private val MERGE_EASE = CubicBezierEasing(0.2f, 1f, 0.35f, 1f)
/* Mirrors #battery-fill in pill.css: the fill is a squircle like its cell, and a circular 17dp corner read rounder than the WebView's. */
private val FILL_SHAPE = SquircleShape(25.dp)
private val RING_SHAPE = SquircleShape(29.dp)
private const val BATTERY_OUTLINE = 2f
private const val CELL_INSET = 4f
private const val CAPTION_LINE_GAP = 3f
private const val CAPTION_GAP = 5f
private const val INK_WELL_SATURATION = 1.25f
private const val INK_WELL_VALUE = 0.9f
private const val INK_FILL_SATURATION = 1.4f
private const val INK_FILL_VALUE = 0.3f

@Composable
private fun BoxScope.ChargeBubbles(share: Float) {
    val transition = rememberInfiniteTransition(label = "bubbles")
    val time = transition.animateFloat(0f, CHARGE_LOOP, infiniteRepeatable(tween(CHARGE_LOOP.toInt(), easing = LinearEasing), RepeatMode.Restart), label = "time")
    Canvas(Modifier.matchParentSize()) {
        val inset = batteryInset(this)
        val wide = batteryFillWide(size.width, share, this)
        if (wide <= 0f) return@Canvas
        val tall = size.height - inset * 2f
        clipRect(inset, inset, inset + wide, inset + tall) {
            CHARGE_BUBBLES.forEach { bubble ->
                val seconds = time.value / 1000f - bubble.delay
                val at = (seconds % bubble.seconds + bubble.seconds) % bubble.seconds / bubble.seconds
                val rise = CHARGE_RISE.transform(at)
                val burst = ((at - CHARGE_BURST_AT) / (1f - CHARGE_BURST_AT)).coerceIn(0f, 1f)
                val opacity = min(at / 0.12f, 1f) * (1f - burst)
                val base = bubble.size.dp.toPx() / 2f
                val radius = base * (0.5f + 0.5f * rise) * (1f + 0.7f * burst)
                val sway = kotlin.math.sin((seconds / bubble.seconds * CHARGE_SWAYS + bubble.top * 7f) * 2f * PI.toFloat())
                val x = inset - base * 2f + (wide + base) * rise
                val y = inset + tall * bubble.top + sway * CHARGE_SWAY.dp.toPx() * (1f - rise * 0.5f)
                val centre = Offset(x, y)
                drawCircle(Color.White.copy(alpha = 0.16f * opacity), radius, centre)
                drawCircle(Color.White.copy(alpha = 0.6f * opacity), radius, centre, style = Stroke(1.2.dp.toPx() * (1f - burst * 0.6f)))
                drawCircle(Color.White.copy(alpha = 0.9f * opacity * (1f - burst)), radius * 0.26f, Offset(x - radius * 0.38f, y - radius * 0.38f))
            }
        }
    }
}

@Composable
private fun BoxScope.BatteryInk(dashboard: Dashboard, appearance: Appearance, share: Float, colour: Color, isOverFill: Boolean) {
    val charge = Island.charge
    val exact = dashboard.exactCharge.takeIf { it >= 0 } ?: charge?.exact ?: -1.0
    Box(
        Modifier.matchParentSize().drawWithContent {
            val edge = batteryInset(this) + batteryFillWide(size.width, share, this)
            if (isOverFill) clipRect(right = edge) { this@drawWithContent.drawContent() }
            else clipRect(left = edge) { this@drawWithContent.drawContent() }
        },
        contentAlignment = Alignment.Center,
    ) {
        if (charge == null || charge.percent < 0) {
            BasicText("--", Modifier.align(Alignment.Center), style = type(1.75f, colour, appearance.batteryFont, appearance.batteryScale, weight = FontWeight.SemiBold, lineHeight = 1f))
        } else {
            val reading = String.format(java.util.Locale.ROOT, "%.2f", exact)
            val whole = reading.substringBefore('.')
            val hundredths = reading.substringAfter('.')
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                BasicText(whole, style = type(1.75f, colour, appearance.batteryFont, appearance.batteryScale, weight = FontWeight.SemiBold, lineHeight = 1f))
                Column(Modifier.padding(start = 1.7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val side = type(0.875f, colour, appearance.batteryFont, appearance.batteryScale, weight = FontWeight.SemiBold, lineHeight = 1f)
                    BasicText("%", style = side)
                    BasicText(".$hundredths", style = side)
                }
            }
        }
    }
}

private fun remainingCharge(minutes: Int): String = when {
    minutes < 1 -> "<1m"
    minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
    else -> "${minutes}m"
}

@Composable
private fun UsbBubble(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance, modifier: Modifier) {
    val accent = Palette.toggles.getValue("usb")
    val isOn = dashboard.isOn("usb")
    val colour = animateColorAsState(if (isOn) accent else Palette.textMuted, tween(200), label = "usb")
    val shape = SquircleShape(24.dp)
    Row(
        modifier
            .pop(dashboard, geometry.transferCentre, geometry.height, PopKind.Plain)
            .control(dashboard, "usb", 0.96f, onHold = { dashboard.holdMode("usb") }) { dashboard.press("usb") }
            .clip(shape)
            .background(appearance.pillFill)
            .border(1.dp, if (isOn) lerp(Palette.border, accent, 0.5f) else Palette.border, shape)
            .padding(horizontal = 12.8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyphs.usb, colour.value, Modifier.size(18.dp))
        BasicText(
            if (isOn) "file transfer" else "charging only",
            style = type(0.66f, Palette.textBody, Faces.mono, appearance.statsScale, lineHeight = 1f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SystemSection(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance) {
    val lift = animateFloatAsState(
        if (dashboard.isSoloOut) geometry.screenHeight / 2f - geometry.top - geometry.levelsCentre else 0f,
        tween(Dashboard.SOLO_TRAVEL, easing = Curves.split),
        label = "soloLift",
    )
    Row(
        Modifier
            .offset { IntOffset((geometry.systemLeft * Island.density).roundToInt(), (geometry.gridTop * Island.density).roundToInt()) }
            .size(geometry.systemWide.dp, GRID_TALL.dp)
            .graphicsLayer {
                scaleX = geometry.systemFit
                scaleY = geometry.systemFit
            },
        horizontalArrangement = Arrangement.spacedBy(Dashboard.GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val gridScale = if (geometry.isWide) WIDE_GRID_SCALE else GRID_SCALE
        Column(
            (if (geometry.isWide) Modifier.shifted(DashboardGroup.Connections).padding(start = ((gridScale - 1f) * geometry.gridWide / 2f).dp, end = ((gridScale - 1f) * geometry.gridWide / 2f + WIDE_GRID_SHIFT - Dashboard.GAP).dp).width(geometry.gridWide.dp)
            else Modifier.weight(1f).shifted(DashboardGroup.Connections))
                .requiredHeight((GRID_TALL + GRID_RISE).dp)
                .graphicsLayer {
                    scaleX = gridScale
                    scaleY = gridScale
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Connections(dashboard, geometry, appearance)
        }
        Box(
            Modifier
                .shifted(DashboardGroup.Sliders)
                .padding(end = LEVELS_INSET.dp)
                .requiredSize(LEVELS_WIDE.dp, LEVELS_TALL.dp)
                .graphicsLayer { translationY = lift.value * density },
        ) {
            Levels(dashboard, geometry)
        }
    }
}

@Composable
private fun Connections(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance) {
    val names = appearance.connections
    if (names.isEmpty()) return
    val windowTall = GRID_TALL + GRID_RISE
    val pitch = geometry.gridRow + Dashboard.GAP
    val rowCount = (names.size + 1) / 2
    val isLooping = rowCount * pitch > windowTall
    val firstRow by remember(pitch) { derivedStateOf { floor(-dashboard.connectionShift / pitch).toInt() } }
    val rows = if (isLooping) firstRow..firstRow + (windowTall / pitch).toInt() + 1 else 0 until rowCount
    val restTop = if (isLooping) 0f else (windowTall - rowCount * pitch + Dashboard.GAP) / 2f
    val stretch = rememberStretch(dashboard, geometry.gridTop - GRID_RISE / 2f + windowTall / 2f, geometry.height)
    Box(
        Modifier
            .fillMaxWidth()
            .requiredHeight(windowTall.dp)
            .graphicsLayer { translationY = stretch.floatValue.coerceAtLeast(0f) * density }
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                val fade = (CONNECTION_FADE.dp.toPx() / size.height).coerceIn(0f, 0.5f)
                val room = CONNECTION_FADE.dp.toPx()
                clipRect(-room, 0f, size.width + room, size.height) {
                    this@drawWithContent.drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Transparent, fade to Color.Black, 1f - fade to Color.Black, 1f to Color.Transparent),
                        topLeft = Offset(-room, 0f),
                        size = androidx.compose.ui.geometry.Size(size.width + room * 2f, size.height),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                }
            }
            .then(if (isLooping) Modifier.pointerInput(dashboard, pitch) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dashboard.isConnectionTouch = true
                    dashboard.stopConnectionGlide()
                    dashboard.isConnectionSwiped = false
                    val from = down.position.y
                    var start = dashboard.connectionShift
                    var isSwiped = false
                    var lastY = from
                    var lastAt = down.uptimeMillis
                    var speed = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val y = change.position.y
                        if (!isSwiped) {
                            if (abs(y - from) / density < Dashboard.KNOB_DRAG_SLOP) continue
                            isSwiped = true
                            dashboard.isConnectionSwiped = true
                            start = dashboard.connectionShift - (y - from) / density
                        }
                        val span = change.uptimeMillis - lastAt
                        if (span > 0) speed = (y - lastY) / density / span
                        lastY = y
                        lastAt = change.uptimeMillis
                        change.consume()
                        dashboard.connectionShift = start + (y - from) / density
                    }
                    if (isSwiped) dashboard.glideConnections(speed)
                }
            } else Modifier),
    ) {
        for (row in rows) {
            key(row) {
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset {
                            val top = restTop + row * pitch + if (isLooping) dashboard.connectionShift else 0f
                            IntOffset(0, (top * density).roundToInt())
                        },
                    horizontalArrangement = Arrangement.spacedBy(geometry.gridSpread.dp),
                ) {
                    val centre = geometry.gridTop - GRID_RISE / 2f + restTop + (row - rows.first) * pitch + geometry.gridRow / 2f
                    for (column in 0 until 2) {
                        val index = row * 2 + column
                        if (!isLooping && index >= names.size) break
                        val name = names[Math.floorMod(index, names.size)]
                        key(column, name) { ModeButton(dashboard, name, "$row-$column", centre, geometry, appearance) }
                    }
                }
            }
        }
    }
}

private fun ringReading(dashboard: Dashboard, name: String): String {
    val attached = Island.connectivity
    val switches = dashboard.toggles.switches
    return when (name) {
        "bluetooth" -> {
            val paired = attached?.paired
            when {
                paired != null -> paired.names.takeIf { it.isNotEmpty() }?.let { it[dashboard.pairedTurn % it.size] } ?: "connected"
                switches["bluetooth"] == true -> WAITING.getValue("bluetooth")
                else -> ""
            }
        }
        "wifi" -> when {
            attached?.link == "wifi" && attached.ssid.isNotEmpty() -> attached.ssid
            switches["wifi"] == true -> WAITING.getValue("wifi")
            else -> ""
        }
        "mobile" -> if (switches["mobile"] != true) "" else attached?.generation?.takeIf { it.isNotEmpty() } ?: WAITING.getValue("mobile")
        "hotspot" -> when {
            attached?.isHotspot == true -> "hotspot"
            switches["hotspot"] == true -> WAITING.getValue("hotspot")
            else -> ""
        }
        "plane" -> if (switches["plane"] == true) "offline" else ""
        "gps" -> if (switches["gps"] == true) "GPS" else ""
        "nfc" -> if (switches["nfc"] == true) "NFC" else ""
        "usb" -> if (switches["usb"] == true) "file transfer" else ""
        "quickshare" -> if (switches["quickshare"] == true) "visible" else ""
        "sound" -> if (switches["sound"] == true) "sound" else if (switches.containsKey("sound")) "vibrate" else ""
        "dnd" -> if (switches["dnd"] == true) "do not disturb" else ""
        "rotate" -> if (switches["rotate"] == true) "auto rotate" else ""
        "saver" -> if (switches["saver"] == true) "power saving" else ""
        "dark" -> if (switches["dark"] == true) "dark" else ""
        "augenkomfort" -> if (switches["augenkomfort"] == true) "eye comfort" else ""
        "dim" -> if (switches["dim"] == true) "extra dim" else ""
        "datasaver" -> if (switches["datasaver"] == true) "saving data" else ""
        "aod" -> if (switches["aod"] == true) "always on" else ""
        "multicontrol" -> if (switches["multicontrol"] == true) "multi control" else ""
        else -> ""
    }
}

private fun modeGlyph(name: String, isOn: Boolean): Glyph = when {
    name == "wifi" && isOn -> Island.status.wifiGlyph(Island.connectivity)
    name == "mobile" && isOn -> Island.status.mobileGlyph(Island.connectivity)
    name == "sound" && !isOn -> Glyphs.vibrate
    else -> connectionGlyph(name)
}

private fun modeGhost(name: String, isOn: Boolean): Glyph? = when {
    name == "wifi" && isOn -> Island.status.wifiGhost(Island.connectivity)
    name == "mobile" && isOn && (Island.connectivity?.signal ?: -1) >= 0 -> Glyphs.mobile
    else -> null
}

/* Mirrors Dashboard.CONNECTIONS: the settings picker draws every connection with the glyph its button carries. */
fun connectionGlyph(name: String): Glyph = when (name) {
    "hotspot" -> Glyphs.hotspot
    "plane" -> Glyphs.plane
    "mobile" -> Glyphs.mobile
    "gps" -> Glyphs.gps
    "wifi" -> Glyphs.wifi
    "bluetooth" -> Glyphs.bluetooth
    "nfc" -> Glyphs.nfc
    "quickshare" -> Glyphs.quickShare
    "sound" -> Glyphs.sound
    "dnd" -> Glyphs.zen
    "rotate" -> Glyphs.rotate
    "saver" -> Glyphs.saver
    "dark" -> Glyphs.darkMode
    "augenkomfort" -> Glyphs.augenkomfort
    "dim" -> Glyphs.dim
    "datasaver" -> Glyphs.dataSaver
    "aod" -> Glyphs.alwaysOn
    "audiobroadcast" -> Glyphs.audioBroadcast
    "linkwindows" -> Glyphs.linkWindows
    "multicontrol" -> Glyphs.multiControl
    "musicshare" -> Glyphs.musicShare
    "nearby" -> Glyphs.nearbyDevices
    "dex" -> Glyphs.dex
    else -> Glyphs.usb
}

@Composable
private fun ModeButton(dashboard: Dashboard, name: String, slot: String, centre: Float, geometry: PanelGeometry, appearance: Appearance) {
    val accent = Palette.toggles.getValue(name)
    val isOn = dashboard.isOn(name)
    val isAvailable = dashboard.isAvailable(name)
    val reading = ringReading(dashboard, name)
    val isSearching = reading.isNotEmpty() && reading == WAITING[name]
    val colour = animateColorAsState(if (isOn) accent else Palette.textMuted, tween(200), label = "mode")
    val ringColour = animateColorAsState(if (isOn) appearance.accent else Palette.textFaint, tween(200), label = "ring")
    val turn = rememberTurn(dashboard, name, isOn)
    Box(
        Modifier
            .size(GRID_COLUMN.dp, ((GRID_TALL - Dashboard.GAP * 2f) / 3f).dp)
            .pop(dashboard, centre, geometry.height, PopKind.Turning)
            .graphicsLayer { alpha = if (isAvailable) 1f else 0.4f }
            .control(dashboard, "mode-$slot", 0.96f, isEnabled = isAvailable, onHold = { dashboard.holdMode(name) }) {
                if (dashboard.isConnectionSwiped) return@control
                dashboard.press(name)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(GRID_ICON.dp)
                .graphicsLayer {
                    rotationZ = turn.rotation
                    val grown = 0.55f + 0.45f * turn.growth
                    scaleX = grown
                    scaleY = grown
                }
                .background(appearance.pillFill, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SweptGlyph(
                modeGlyph(name, turn.shownOn),
                colour.value,
                Modifier.size((GRID_ICON * 0.62f).dp).graphicsLayer { scaleX = turn.iconScale; scaleY = turn.iconScale },
                ghost = modeGhost(name, turn.shownOn),
                isDownward = name == "mobile",
            )
        }
        Ring(
            if (isSearching) "" else reading,
            isSearching,
            ringColour.value,
            appearance,
            Modifier.requiredSize(RING_SIZE.dp).graphicsLayer {
                rotationZ = turn.rotation
                val grown = 0.55f + 0.45f * turn.growth
                scaleX = grown
                scaleY = grown
            },
        )
        val paired = Island.connectivity?.paired
        if (name == "bluetooth" && paired != null && paired.names.size == 1 && paired.charge >= 0) {
            val charge = paired.charge
            Canvas(Modifier.size((GRID_ICON - CHARGE_INSET * 2f * appearance.connectorsScale).dp).graphicsLayer {
                rotationZ = turn.rotation
                val grown = 0.55f + 0.45f * turn.growth
                scaleX = grown
                scaleY = grown
            }) {
                val width = 1.2.dp.toPx()
                val ring = androidx.compose.ui.geometry.Size(size.width - width, size.height - width)
                val corner = Offset(width / 2f, width / 2f)
                val colour = StatusBubble.levelColour(charge)
                drawArc(colour.copy(alpha = 0.22f), 0f, 360f, false, corner, ring, style = Stroke(width))
                drawArc(colour, -90f, 360f * charge.coerceIn(0, 100) / 100f, false, corner, ring, style = Stroke(width, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
    }
}

@Composable
fun ConnectorButton(glyph: Glyph, label: String, colour: Color, modifier: Modifier = Modifier) {
    val appearance = Island.appearance
    Box(modifier.size(RING_SIZE.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(GRID_ICON.dp).background(appearance.pillFill, CircleShape), contentAlignment = Alignment.Center) {
            GlyphIcon(glyph, colour, Modifier.size((GRID_ICON * 0.5f).dp))
        }
        Ring(label, false, colour, appearance, Modifier.requiredSize(RING_SIZE.dp), isAlwaysSpinning = true)
    }
}

private class Turn(val rotation: Float, val growth: Float, val shownOn: Boolean, val iconScale: Float)

@Composable
private fun rememberTurn(dashboard: Dashboard, name: String, isOn: Boolean): Turn {
    val count = dashboard.turns[name] ?: 0
    val rotation = remember { Animatable(0f) }
    val iconScale = remember { Animatable(1f) }
    var shownOn by remember { mutableStateOf(isOn) }
    val origin = remember { intArrayOf(count) }
    LaunchedEffect(count) {
        if (count == origin[0]) return@LaunchedEffect
        rotation.snapTo(0f)
        launch {
            delay(Dashboard.KNOB_TURN / 2L - ICON_DIP_OUT.toLong())
            iconScale.animateTo(ICON_DIP, tween(ICON_DIP_OUT, easing = Curves.leave))
            shownOn = dashboard.isOn(name)
            iconScale.animateTo(1f, tween(ICON_DIP_IN, easing = Curves.sling))
        }
        rotation.animateTo(360f, tween(Dashboard.KNOB_TURN, easing = Curves.enter))
        rotation.snapTo(0f)
    }
    LaunchedEffect(isOn) {
        if (!rotation.isRunning) shownOn = isOn
    }
    val isTurning = rotation.isRunning
    return Turn(rotation.value, if (isTurning) (rotation.value / 360f).coerceIn(0f, 1.2f) else 1f, shownOn, iconScale.value)
}

private const val ICON_DIP = 0.7f
private const val ICON_DIP_OUT = 70
private const val ICON_DIP_IN = 140

private class RingCharacter(val character: String, val turn: Float, val at: Int, val tilt: Float)

private fun ringLayout(reading: String): List<RingCharacter> {
    if (reading.isEmpty()) return emptyList()
    val characters = reading.map(Char::toString)
    val slots = (2f * PI.toFloat() * RING_RADIUS / RING_ADVANCE).roundToInt()
    val run = characters.size + RING_GAP
    val copies = max(1, floor(slots.toFloat() / run).toInt())
    val step = 360f / (copies * run)
    return (0 until copies).flatMap { copy ->
        characters.mapIndexed { index, character ->
            val tilt = (Random.nextFloat() * 0.6f + 0.4f) * RING_POP_TILT * if (Random.nextBoolean()) -1f else 1f
            RingCharacter(character, (copy * run + index) * step, Random.nextInt(RING_POP_SPREAD + 1), tilt)
        }
    }
}

@Composable
private fun Ring(reading: String, isSearching: Boolean, colour: Color, appearance: Appearance, modifier: Modifier, isAlwaysSpinning: Boolean = false) {
    val measurer = rememberTextMeasurer()
    var shown by remember { mutableStateOf(ringLayout(reading)) }
    var shownReading by remember { mutableStateOf(reading) }
    val arrive = remember { Animatable(1f) }
    val leave = remember { Animatable(0f) }
    LaunchedEffect(reading) {
        if (reading == shownReading) return@LaunchedEffect
        if (shown.isNotEmpty()) {
            leave.snapTo(0f)
            leave.animateTo(1f, tween(RING_OUT, easing = LinearEasing))
        }
        shownReading = reading
        shown = ringLayout(reading)
        leave.snapTo(0f)
        arrive.snapTo(0f)
        arrive.animateTo(1f, tween(RING_POP_SPREAD + RING_POP_IN, easing = LinearEasing))
    }
    // The panel stays composed while hidden, so an always-running spin drew 120 frames a second with the Dashboard closed.
    val isRunning = isAlwaysSpinning || Island.dashboard.isOpen || Island.dashboard.isLeaving
    val spin = if (isRunning) rememberInfiniteTransition(label = "ring").animateFloat(0f, 360f, infiniteRepeatable(tween(RING_SPIN, easing = LinearEasing)), label = "spin") else remember { mutableStateOf(0f) }
    val hop = if (isRunning) rememberInfiniteTransition(label = "hop").animateFloat(0f, DOT_HOP.toFloat(), infiniteRepeatable(tween(DOT_HOP, easing = LinearEasing)), label = "hop") else remember { mutableStateOf(0f) }
    val style = TextStyle(color = colour, fontFamily = Faces.mono, fontSize = (9f * appearance.connectorsScale).sp)
    Canvas(modifier) {
        val unit = size.minDimension / (RING_CENTER * 2f)
        val centre = Offset(size.width / 2f, size.height / 2f)
        if (isSearching) {
            for (index in 0 until RING_DOTS) {
                val phase = (((hop.value - index * DOT_DELAY) % DOT_HOP) + DOT_HOP) % DOT_HOP / DOT_HOP
                val (opacity, outward, grown) = dotHop(phase)
                if (opacity <= 0f) continue
                rotate(index * 360f / RING_DOTS, centre) {
                    drawCircle(colour.copy(alpha = colour.alpha * opacity), 1.6f * unit * grown, Offset(centre.x, centre.y - (RING_RADIUS + outward) * unit))
                }
            }
        }
        if (shown.isEmpty()) return@Canvas
        rotate(spin.value, centre) {
            shown.forEach { character ->
                val growth = if (leave.value > 0f) {
                    val local = ((leave.value * RING_OUT - character.at) / RING_POP_OUT).coerceIn(0f, 1f)
                    1f - Curves.grow.transform(local)
                } else {
                    val local = ((arrive.value * (RING_POP_SPREAD + RING_POP_IN) - character.at) / RING_POP_IN).coerceIn(0f, 1f)
                    Curves.split.transform(local)
                }
                if (growth <= 0f) return@forEach
                val layout = measurer.measure(character.character, style)
                rotate(character.turn, centre) {
                    translate(centre.x, centre.y - RING_RADIUS * unit) {
                        rotate(character.tilt * (1f - growth), Offset.Zero) {
                            scale(growth, Offset.Zero) {
                                drawText(layout, topLeft = Offset(-layout.size.width / 2f, -layout.size.height / 2f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun dotHop(phase: Float): Triple<Float, Float, Float> = when {
    phase < 0.0625f -> Triple(0.4f * phase / 0.0625f, 4f * phase / 0.125f, 1f + 0.45f * phase / 0.125f)
    phase < 0.125f -> Triple(0.4f + 0.6f * (phase - 0.0625f) / 0.0625f, 4f * phase / 0.125f, 1f + 0.45f * phase / 0.125f)
    phase < 0.1875f -> Triple(1f - 0.6f * (phase - 0.125f) / 0.0625f, 4f * (0.25f - phase) / 0.125f, 1f + 0.45f * (0.25f - phase) / 0.125f)
    phase < 0.25f -> Triple(0.4f - 0.4f * (phase - 0.1875f) / 0.0625f, 4f * (0.25f - phase) / 0.125f, 1f + 0.45f * (0.25f - phase) / 0.125f)
    else -> Triple(0f, 0f, 1f)
}

private class LevelFrame(val left: Float, val top: Float, val right: Float, val bottom: Float)

private fun levelFrame(name: String, isCall: Boolean, held: String?): LevelFrame {
    val half = LEVELS_WIDE / 2f + KNOB_GAP / 2f
    if (held != null) {
        val inset = LEVELS_WIDE * 0.1f
        return if (held == "brightness") LevelFrame(0f, 0f, inset, 0f) else LevelFrame(inset, 0f, 0f, 0f)
    }
    return when (name) {
        "brightness" -> LevelFrame(0f, 0f, half, 0f)
        "volume" -> LevelFrame(half, if (isCall) LEVELS_TALL / 2f + LEVEL_SPLIT / 2f else 0f, 0f, if (isCall) -CALL_GROW else 0f)
        else -> LevelFrame(half, if (isCall) -CALL_GROW else 0f, 0f, if (isCall) LEVELS_TALL / 2f + LEVEL_SPLIT / 2f else LEVELS_TALL - 2f)
    }
}

@Composable
private fun Levels(dashboard: Dashboard, geometry: PanelGeometry) {
    val isCall = dashboard.toggles.isCall || Island.appearance.isCallSliderShown
    val held = dashboard.soloLevel
    var isSettled by remember { mutableStateOf(true) }
    LaunchedEffect(held) {
        isSettled = false
        delay(Dashboard.SOLO_TRAVEL.toLong())
        isSettled = true
    }
    LEVELS.forEach { name ->
        val frame = levelFrame(name, isCall, held)
        // The far bar grew into the held one's box on the overshooting split curve, so it bounced past the box before it was cut; it arrives on the same curve without the overshoot.
        val spec = tween<Float>(Dashboard.SOLO_TRAVEL, easing = if (held != null && held != name) MERGE_EASE else Curves.split)
        val left = animateFloatAsState(frame.left, spec, label = "left")
        val top = animateFloatAsState(frame.top, spec, label = "top")
        val right = animateFloatAsState(frame.right, spec, label = "right")
        val bottom = animateFloatAsState(frame.bottom, spec, label = "bottom")
        val isHidden = (held != null && held != name && isSettled) ||
            (name == "callVolume" && !isCall && held != name && LEVELS_TALL - top.value - bottom.value <= 2.5f)
        /* Dropped from composition while hidden, the far bar came back with a fresh pop and grew in from a random scale instead of sliding out from behind the held one. */
        Level(dashboard, name, geometry, held == name, isHidden, { left.value }, { top.value }, { right.value }, { bottom.value })
    }
}

@Composable
private fun Level(
    dashboard: Dashboard,
    name: String,
    geometry: PanelGeometry,
    isHeld: Boolean,
    isHidden: Boolean,
    left: () -> Float,
    top: () -> Float,
    right: () -> Float,
    bottom: () -> Float,
) {
    val accent = LocalAccent.current
    val share = dashboard.levelShare(name)
    val isDragging = dashboard.draggedLevels.containsKey(name)
    var isHolding by remember { mutableStateOf(false) }
    val scale = animateFloatAsState(if (isDragging) 1.03f else 1f, tween(200, easing = Curves.split), label = "levelScale")
    val glyphScale = animateFloatAsState(if (isHolding || isHeld) LEVEL_GLYPH_HELD else 1f, tween(260, easing = Curves.split), label = "levelGlyphScale")
    val glyphModifier = Modifier.padding(top = 14.dp).size(LEVEL_GLYPH_SIZE.dp).graphicsLayer {
        scaleX = glyphScale.value
        scaleY = glyphScale.value
    }
    val ground = if (isHolding || isHeld) Color.Black else Island.appearance.pillFill
    Box(
        Modifier
            .layout { measurable, _ ->
                val density = Island.density
                val wide = ((LEVELS_WIDE - left() - right()) * density).roundToInt().coerceAtLeast(1)
                val tall = ((LEVELS_TALL - top() - bottom()) * density).roundToInt().coerceAtLeast(1)
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(wide, tall))
                layout(placeable.width, placeable.height) { placeable.place((left() * density).roundToInt(), (top() * density).roundToInt()) }
            }
            .zIndex(if (isHeld) 1f else 0f)
            .pop(dashboard, geometry.levelsCentre, geometry.height, PopKind.Level)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = if (isHidden) 0f else 1f
            }
            .pointerInput(name, isHidden) {
                if (isHidden) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dashboard.isControlTouch = true
                    dashboard.isLevelTouch = true
                    isHolding = true
                    // The held bar grows to the full column while dragged, so its local touch point slid with its moving top and the fill ran away from the finger; the touch is read against the column and the full height.
                    val tall = LEVELS_TALL * density
                    val from = down.position.y + top() * density
                    val start = dashboard.levelShare(name)
                    var sent = Dashboard.valueAt(name, start)
                    var isAtEnd = start <= 0f || start >= 100f
                    var isDraggingNow = false
                    val solo = Island.scope.launch {
                        delay(Dashboard.SOLO_HOLD)
                        dashboard.enterSolo(name)
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val travelled = from - (change.position.y + top() * density)
                        if (!isDraggingNow) {
                            if (abs(travelled) / density < LEVEL_SLOP) continue
                            isDraggingNow = true
                            solo.cancel()
                            dashboard.enterSolo(name)
                        }
                        change.consume()
                        val position = (start + travelled / (tall * LEVEL_REACH) * 100f).coerceIn(0f, 100f)
                        dashboard.dragLevel(name, position)
                        val isAtEndNow = position <= 0f || position >= 100f
                        if (isAtEndNow && !isAtEnd) Haptics.play(Haptic.Release)
                        isAtEnd = isAtEndNow
                        val value = Dashboard.valueAt(name, position)
                        if (abs(value - sent) < LEVEL_STEP && value != 0f && value != 100f) continue
                        sent = value
                        Island.actions.setLevel(name, value, false)
                    }
                    solo.cancel()
                    if (isDraggingNow) dashboard.settleLevel(name)
                    isHolding = false
                    dashboard.leaveSolo()
                }
            }
            .clip(RoundedCornerShape(999.dp))
            .background(ground)
            .border(2.dp, ground, RoundedCornerShape(999.dp)),
    ) {
        Box(Modifier.matchParentSize().drawWithContent {
            val fill = size.height * share / 100f
            drawRect(accent, topLeft = Offset(0f, size.height - fill), size = size.copy(height = fill))
        })
        LevelGlyph(name, share, if (share > 0f) Palette.textBright else Palette.textMuted, Modifier.align(Alignment.TopCenter).then(glyphModifier))
        Box(
            Modifier.matchParentSize().drawWithContent {
                val fill = size.height * share / 100f
                clipRect(top = size.height - fill) { this@drawWithContent.drawContent() }
            },
        ) {
            LevelGlyph(name, share, Color.Black, Modifier.align(Alignment.TopCenter).then(glyphModifier))
        }
    }
}

@Composable
private fun LevelGlyph(name: String, share: Float, color: Color, modifier: Modifier) {
    when (name) {
        "brightness" -> SunGlyph(share, color, modifier)
        "volume" -> SpeakerGlyph(share, color, modifier)
        else -> GlyphIcon(Glyphs.levelCallVolume, color, modifier)
    }
}

@Composable
private fun SunGlyph(share: Float, color: Color, modifier: Modifier) {
    val level = animateFloatAsState(share / 100f, tween(LEVEL_GLYPH_TRAVEL, easing = Curves.split), label = "sun").value
    Canvas(modifier) {
        val unit = size.width / 24f
        val centre = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color, 4f * unit, centre, style = Stroke(2f * unit))
        rotate(level * 180f, centre) {
            val inner = 6.8f * unit
            val outer = (8.6f + 2.6f * level) * unit
            val width = (1.4f + 1.4f * level) * unit
            for (ray in 0 until 8) {
                val angle = ray * PI.toFloat() / 4f
                val x = kotlin.math.cos(angle)
                val y = kotlin.math.sin(angle)
                drawLine(color, centre + Offset(x * inner, y * inner), centre + Offset(x * outer, y * outer), width, androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun SpeakerGlyph(share: Float, color: Color, modifier: Modifier) {
    val waves = when {
        share <= 0f -> 0
        share < 34f -> 1
        share < 67f -> 2
        else -> 3
    }
    val shown = List(3) { wave ->
        animateFloatAsState(if (wave < waves) 1f else 0f, tween(LEVEL_GLYPH_TRAVEL, delayMillis = if (wave < waves) wave * 40 else (2 - wave) * 40, easing = Curves.split), label = "wave$wave").value
    }
    val mute = animateFloatAsState(if (waves == 0) 1f else 0f, tween(LEVEL_GLYPH_TRAVEL, easing = Curves.split), label = "mute").value
    val body = remember { androidx.compose.ui.graphics.vector.PathParser().parsePathString("M9.2 6.2 5.5 9.1H3.8v5.8h1.7l3.7 2.9z").toPath() }
    Canvas(modifier) {
        val unit = size.width / 24f
        scale(unit, unit, Offset.Zero) {
            drawPath(body, color)
            drawPath(body, color, style = Stroke(1.6f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
        val centre = Offset(9f * unit, 12f * unit)
        shown.forEachIndexed { wave, amount ->
            if (amount <= 0f) return@forEachIndexed
            val radius = (3.6f + wave * 3.4f) * unit
            scale(amount, amount, centre + Offset(radius, 0f)) {
                drawArc(
                    color,
                    -42f, 84f, false,
                    topLeft = centre - Offset(radius, radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(2f * unit, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }
        if (mute > 0f) {
            val cross = Offset(17.6f * unit, 12f * unit)
            val reach = 3.4f * unit * mute
            val width = 2f * unit * mute
            drawLine(color, cross - Offset(reach, reach), cross + Offset(reach, reach), width, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, cross + Offset(reach, -reach), cross + Offset(-reach, reach), width, androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

@Composable
private fun KnobRow(dashboard: Dashboard, geometry: PanelGeometry, appearance: Appearance) {
    if (appearance.toggles.isEmpty()) return
    val windowWide = geometry.knobWide
    /* The toggles rose out of the way of an expanded Now pill, which now opens at the screen's foot and leaves them nothing to make room for; they hold one height, and a call's extra slider has its own. */
    val isCall = dashboard.toggles.isCall || Island.appearance.isCallSliderShown
    val state = if (Island.now.isOpenInPanel) DashboardGroup.TogglesOpen else DashboardGroup.Toggles
    val togglesX by animateFloatAsState(Island.appearance.shift(state).x, tween(NowBubble.GROW, easing = Curves.bubble), label = "togglesX")
    val togglesY = animateFloatAsState(
        when {
            !isCall -> Island.appearance.shift(state).y
            state == DashboardGroup.TogglesOpen -> Island.appearance.togglesCallOpenY
            else -> Island.appearance.togglesCallY
        },
        tween(NowBubble.GROW, easing = Curves.bubble),
        label = "togglesY",
    )
    Box(
        Modifier
            .offset { IntOffset((togglesX * Island.density).roundToInt(), ((geometry.knobTop + togglesY.value) * Island.density).roundToInt()) }
            .recorded(DashboardGroup.Toggles)
            .then(if (geometry.isWide) Modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {
                val room = WIDE_KNOB_ROOM.dp.toPx()
                val fade = (WIDE_KNOB_FADE.dp.toPx() / size.width).coerceIn(0f, 0.5f)
                clipRect(0f, -room, size.width, size.height + room) {
                    this@drawWithContent.drawContent()
                    drawRect(
                        Brush.horizontalGradient(0f to Color.Transparent, fade to Color.Black, 1f - fade to Color.Black, 1f to Color.Transparent),
                        topLeft = Offset(0f, -room),
                        size = androidx.compose.ui.geometry.Size(size.width, size.height + room * 2f),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                }
            } else Modifier)
            /* size() was held to the panel's width, so the window bled past the left margin only and left both margins as a gap on the right; requiredSize overhangs both sides equally. */
            .requiredSize(windowWide.dp, Dashboard.KNOB_SIZE.dp)
            .pointerInput(dashboard) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dashboard.stopKnobGlide()
                    dashboard.isKnobSwiped = false
                    val from = down.position.x
                    var start = dashboard.knobShift
                    var isSwiped = false
                    var lastX = from
                    var lastAt = down.uptimeMillis
                    var speed = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val x = change.position.x
                        if (!isSwiped) {
                            if (abs(x - from) / density < Dashboard.KNOB_DRAG_SLOP) continue
                            isSwiped = true
                            dashboard.isKnobSwiped = true
                            start = dashboard.knobShift - (x - from) / density
                        }
                        val span = change.uptimeMillis - lastAt
                        if (span > 0) speed = (x - lastX) / density / span
                        lastX = x
                        lastAt = change.uptimeMillis
                        change.consume()
                        dashboard.shiftKnobs(start + (x - from) / density)
                    }
                    if (isSwiped) dashboard.glideKnobs(speed)
                }
            },
    ) {
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = dashboard.knobShift * density },
            horizontalArrangement = Arrangement.spacedBy(Dashboard.KNOB_ROW_GAP.dp),
        ) {
            for (copy in 0 until Dashboard.KNOB_COPIES) {
                appearance.toggles.forEachIndexed { index, name ->
                    Knob(dashboard, name, copy * appearance.toggles.size + index, geometry, appearance)
                }
            }
        }
    }
}

@Composable
private fun Knob(dashboard: Dashboard, name: String, slot: Int, geometry: PanelGeometry, appearance: Appearance) {
    val accent = Palette.toggles[name] ?: LocalAccent.current
    val app = name.removePrefix(com.v.island.Preferences.APP_TOGGLE).takeIf { it != name }
    val isOpener = name == "comdirect" || app != null
    val isOn = !isOpener && dashboard.isOn(name)
    val isAvailable = dashboard.isAvailable(name)
    val turn = rememberTurn(dashboard, name, isOn)
    val colour = animateColorAsState(
        when {
            isOn -> accent
            name == "mic" -> MIC_OFF
            else -> Palette.textIcon
        },
        tween(200),
        label = "knob",
    )
    val ring = animateColorAsState(if (isOn) Color.White else Color.Transparent, tween(200), label = "knobRing")
    Box(
        Modifier
            .size(Dashboard.KNOB_SIZE.dp)
            .pop(dashboard, geometry.knobTop + Dashboard.KNOB_SIZE / 2f, geometry.height, PopKind.Knob)
            .graphicsLayer { alpha = if (isAvailable) 1f else 0.4f }
            .control(dashboard, "knob-$slot", 0.94f, isEnabled = isAvailable) {
                if (dashboard.isKnobSwiped) return@control
                if (isOpener) dashboard.openApp(app ?: Dashboard.COMDIRECT) else dashboard.press(name)
            }
            .clip(CircleShape)
            .background(appearance.pillFill)
            .border(1.dp, Palette.border, CircleShape)
            .drawWithContent {
                drawContent()
                val width = 2.dp.toPx()
                drawCircle(ring.value, size.minDimension / 2f - width / 2f, style = Stroke(width))
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(KNOB_ICON.dp).graphicsLayer { rotationZ = turn.rotation; scaleX = turn.iconScale; scaleY = turn.iconScale }) {
            if (app != null) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val icon = remember(app) { com.v.island.AppIcons.icon(context, app) }
                if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.fillMaxSize().clip(CircleShape))
            } else if (name == "recording") {
                GlyphIcon(RECORDING_RING, colour.value, Modifier.fillMaxSize())
                GlyphIcon(RECORDING_DOT, if (turn.shownOn) RECORD_RED else colour.value, Modifier.fillMaxSize())
            } else {
                GlyphIcon(knobGlyph(name, turn.shownOn), colour.value, Modifier.fillMaxSize())
            }
        }
    }
}

/* Mirrors Dashboard.KNOBS: the settings picker draws every toggle with the glyph its knob carries. */
fun knobGlyph(name: String, isOn: Boolean): Glyph = when (name) {
    "recording" -> Glyphs.recording
    "augenkomfort" -> Glyphs.augenkomfort
    "modus" -> Glyphs.modus
    "dim" -> Glyphs.dim
    "rotate" -> Glyphs.rotate
    "mic" -> if (isOn) Glyphs.mic else Glyphs.offMic
    "saver" -> Glyphs.saver
    "torch" -> if (isOn) Glyphs.torch else Glyphs.torchOff
    "dnd" -> Glyphs.zen
    "dark" -> Glyphs.darkMode
    "aod" -> Glyphs.alwaysOn
    "nfc" -> Glyphs.nfc
    "qr" -> Glyphs.qrCode
    "wificalling" -> Glyphs.wifiCalling
    "securewifi" -> Glyphs.secureWifi
    "calltext" -> Glyphs.callText
    "batteryprotection" -> Glyphs.batteryProtection
    "performance" -> Glyphs.performance
    "powershare" -> Glyphs.powerShare
    else -> Glyphs.comdirect
}

private val RECORDING_RING = Glyph(0f, 0f, 24f, 24f, listOf(Glyphs.recording.layers[0]))
private val RECORDING_DOT = Glyph(0f, 0f, 24f, 24f, listOf(Glyphs.recording.layers[1]))

@Composable
fun StatusActions(dashboard: Dashboard) {
    Row(
        Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(11.2.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(22.dp).popIn(STATUS_ACTION_DELAY).pressable(pressedScale = 0.9f, haptic = Haptic.Tap) {
                Island.actions.openControlPanel()
                dashboard.close()
            },
        ) { GlyphIcon(Glyphs.settings, Palette.textBright, Modifier.fillMaxSize()) }
        Box(
            Modifier.size(22.dp).popIn(STATUS_ACTION_DELAY + Durations.POP_IN_STAGGER).pressable(pressedScale = 0.9f, haptic = Haptic.Expand) {
                Island.actions.openPowerMenu()
                dashboard.close()
            },
        ) { GlyphIcon(Glyphs.power, POWER_RED, Modifier.fillMaxSize()) }
    }
}

/* Mirrors DATE_FORMATS in the retired js/clock.js and the Date format labels in settings/Fields.kt: the preference is an index into this list. */
private val WEEKDAYS = listOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa")
private val WEEKDAY_NAMES = listOf("Sonntag", "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag")
private val MONTHS = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez")
private val MONTH_NAMES = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")

fun dateText(format: Int, calendar: java.util.Calendar): String {
    fun pad(value: Int) = value.toString().padStart(2, '0')
    val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)
    val month = calendar.get(java.util.Calendar.MONTH)
    val year = calendar.get(java.util.Calendar.YEAR)
    val weekday = calendar.get(java.util.Calendar.DAY_OF_WEEK) - 1
    return when (format) {
        1 -> "$day.${month + 1}."
        2 -> "${pad(day)}.${pad(month + 1)}."
        3 -> "${pad(day)}.${pad(month + 1)}.${pad(year % 100)}"
        4 -> "${pad(day)}.${pad(month + 1)}.$year"
        5 -> "${pad(day)}/${pad(month + 1)}/${pad(year % 100)}"
        6 -> "${pad(day)}/${pad(month + 1)}/$year"
        7 -> "${pad(day)}-${pad(month + 1)}-${pad(year % 100)}"
        8 -> "${pad(day)}-${pad(month + 1)}-$year"
        9 -> "$day ${MONTHS[month]}"
        10 -> "$day ${MONTHS[month]} $year"
        11 -> "$day. ${MONTH_NAMES[month]} $year"
        12 -> "${WEEKDAYS[weekday]}, ${pad(day)}.${pad(month + 1)}.${pad(year % 100)}"
        13 -> "${WEEKDAYS[weekday]} $day ${MONTHS[month]}"
        14 -> "${WEEKDAY_NAMES[weekday]}, $day.${month + 1}."
        else -> "${WEEKDAYS[weekday]}, $day.${month + 1}."
    }
}

private class ChargeBubble(val top: Float, val size: Float, val delay: Float, val seconds: Float)

private val CHARGE_BUBBLES = listOf(
    ChargeBubble(0.22f, 6f, 0f, 2.2f),
    ChargeBubble(0.64f, 5f, 0.5f, 2.6f),
    ChargeBubble(0.40f, 9f, 0.9f, 2.0f),
    ChargeBubble(0.78f, 6f, 1.4f, 2.4f),
    ChargeBubble(0.30f, 5f, 1.8f, 2.8f),
    ChargeBubble(0.55f, 8f, 0.3f, 2.3f),
    ChargeBubble(0.15f, 4f, 1.1f, 2.5f),
    ChargeBubble(0.70f, 10f, 2.0f, 2.1f),
    ChargeBubble(0.48f, 4f, 1.6f, 1.8f),
    ChargeBubble(0.86f, 4f, 0.7f, 2.7f),
    ChargeBubble(0.34f, 3f, 2.3f, 1.9f),
)
private val CHARGE_RISE: Easing = CubicBezierEasing(0.45f, 0f, 0.7f, 1f)
private const val CHARGE_LOOP = 1_000_000f
private const val CHARGE_BURST_AT = 0.86f
private const val CHARGE_SWAYS = 2.5f
private const val CHARGE_SWAY = 2.5f

private val LEVELS = listOf("brightness", "volume", "callVolume")
private val WAITING = mapOf("bluetooth" to "nothing paired", "wifi" to "not connected", "hotspot" to "nobody joined", "mobile" to "standby")

private val SCRIM = Color(6, 6, 8).copy(alpha = 0.42f)
private val BATTERY_WELL = Color(10, 9, 13).copy(alpha = 0.85f)
private val BATTERY_LOW_EDGE = Color(0xFFFF3B30)
private const val VITALS_REFRESH = 3_000L
private const val STATUS_ACTION_DELAY = 120
private val MIC_OFF = Color(0xFFFF3B30)
private val RECORD_RED = Color(0xFFE5342B)
private val POWER_RED = Color(0xFFE5342B)

/* Mirrors BATTERY_CRITICAL in the retired js/status.js. */
private const val BATTERY_CRITICAL = 19
private const val FROST_STEPS = 12
private const val TOP_FADE = 300
private const val TOP_LEAVE = 240
private const val TOP_DROP = 160f
private const val TOP_SCALE = 0.7f
private const val TOP_FADE_SHARE = 3f
private const val SOLO_SHRINK = 130
private const val SOLO_SHRINK_STEP = 14L
private const val SOLO_SWELL = 300
private const val SOLO_SWELL_STEP = 16L
private const val STATS_SHARE = 0.27f
private const val TOGGLE_SHARE = 0.275f
/* A pull on the open Dashboard moved nothing until it closed it, so it read as a switch rather than a sheet in the hand; every section follows the drag on its own spring, the side the drag runs from leading and the far side trailing. */
private const val STRETCH_TRAIL = 0.55f
private const val STRETCH_DAMPING = 0.6f
private const val STRETCH_REST = 0.05f
private const val STRETCH_STEP_LIMIT = 1f / 30f
/* A push up moved the sections without taking them anywhere, and they only left once the finger let go; each fades and shrinks with its own share of the push, as the lock screen's cards do under the unlock. */
private const val STRETCH_OUT = 140f
private const val STRETCH_STIFF = 900f
private const val STRETCH_SOFT = 170f
private const val SYSTEM_RAISE = -8f
private const val SYSTEM_RAISE_SHARE = 0.05f
private const val STATS_DROP = 4f
private const val STATS_INSET = 10f
private const val WEATHER_TALL = 17.6f
private const val WEATHER_RAISE = 6f
private const val WEATHER_GLYPH = 15f
private const val WEATHER_ROW_GAP = 2f
private const val WEATHER_ROW_STAGGER = 70
private const val WEATHER_ROW_SPACE = 6f
private const val VITALS_TALL = 80f
private const val TRANSFER_TALL = 50f
private const val SIDE_WIDE = 150f
private const val GRID_TALL = 233f
private const val GRID_RISE = 64f
private const val LEVEL_GLYPH_TRAVEL = 320
private const val LEVEL_REACH = 0.65f
private const val LEVEL_GLYPH_SIZE = 30f
private const val LEVEL_GLYPH_HELD = 1.3f
private const val CONNECTION_FADE = 26f
private const val GRID_ICON = 60f
private const val GRID_COLUMN = 80f
private const val RING_SIZE = 78f
private const val CHARGE_INSET = 7f
private const val KNOB_GAP = 5f
private const val KNOB_ICON = 27f
private const val LEVELS_WIDE = 108f
private const val LEVELS_TALL = 285f
private const val LEVELS_INSET = 14f
private const val LEVEL_SPLIT = 10f
private const val CALL_GROW = (LEVELS_TALL - LEVEL_SPLIT) / 2f * 0.2f
private const val LEVEL_SLOP = 8f
/* A drag spoke in whole percent, and a whole percent is one and a half of the volume's 150 fine steps, so a step of the bar skipped steps of the sound; a quarter percent is finer than any level's own step. */
private const val LEVEL_STEP = 0.25f
private const val DIVIDER_ROOM = 34f
private const val DIVIDER_SHIFT = -18f
private const val DIVIDER_SHARE = 0.46f
private const val WIDE_STATS = 200f
private const val WIDE_BATTERY_TALL = 62f
private const val WIDE_TRANSFER = 190f
private const val WIDE_KNOB_LIFT = 40f
private const val WIDE_KNOB_FADE = 28f
private const val WIDE_GRID_SCALE = 1.15f
private const val WIDE_GRID_SPREAD = 18f
private const val WIDE_GRID_SHIFT = 70f
private const val GRID_SCALE = 1.1f
private const val KNOB_LIFT_SHARE = 0.55f
private const val WIDE_KNOB_ROOM = 28f
private const val WIDE_DIVIDER_ROOM = 10f
private const val WIDE_DIVIDER_SHARE = 0.46f
private const val RING_RADIUS = 30f
private const val RING_CENTER = 39f
private const val RING_ADVANCE = 5.6f
private const val RING_GAP = 3
private const val RING_DOTS = 20
private const val RING_POP_SPREAD = 220
private const val RING_POP_TILT = 18f
private const val RING_POP_IN = 460
private const val RING_POP_OUT = 150
private const val RING_OUT = RING_POP_SPREAD + RING_POP_OUT
private const val RING_SPIN = 16_000
private const val DOT_HOP = 3800
private const val DOT_DELAY = 190f
