package com.v.island.bubble

import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.mutableStateOf
import com.v.island.vas.Haptics
import com.v.island.vas.Haptic
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import com.v.island.vas.Durations
import com.v.island.vas.Palette
import com.v.island.vas.pressable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
private fun FloatingBubble(
    region: Region,
    target: Frame,
    border: Color,
    scale: Float,
    drag: () -> Offset,
    onDown: (Float, Float) -> Unit,
    onMove: (Float, Float) -> Unit,
    onUp: (Boolean) -> Unit,
    isBare: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val isEaten = Island.isMainOpen
    val width = animateFloatAsState(target.width, tween(Durations.GROW, easing = Curves.bubble), label = "width")
    val height = animateFloatAsState(target.height, tween(Durations.GROW, easing = Curves.bubble), label = "height")
    val left = animateFloatAsState(target.shift, tween(Durations.GROW, easing = Curves.split), label = "left")
    val top = animateFloatAsState(target.top, tween(Durations.GROW, easing = Curves.bubble), label = "top")
    val radius = animateFloatAsState(target.radius, tween(Durations.GROW, easing = FastOutSlowInEasing), label = "radius")
    val grown = animateFloatAsState(scale, tween(320, easing = Curves.split), label = "scale")

    if (!isBare) Blob(Island.liquid) {
        val density = Island.density
        val offset = drag()
        val wide = width.value * grown.value
        val tall = height.value * grown.value
        val x = left.value + (width.value - wide) / 2f + offset.x
        val y = top.value + (height.value - tall) / 2f + offset.y
        BlobShape(Rect(x * density, y * density, (x + wide) * density, (y + tall) * density), radius.value * grown.value * density, border)
    }

    val padLeft = target.shift - GRACE
    val padWidth = target.width + GRACE * 2f
    val padHeight = target.top + target.height + GRAB
    SideEffect { if (isEaten) Island.regions.remove(region) else Island.regions[region] = Rect(padLeft, 0f, padLeft + padWidth, padHeight) }

    Box(
        Modifier
            .offset { IntOffset((padLeft * Island.density).roundToInt(), 0) }
            .size(if (isEaten) 0.dp else padWidth.dp, if (isEaten) 0.dp else padHeight.dp)
            .pointerInput(region) { followTouch(padLeft, onDown, onMove, onUp) },
    ) {
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .layout { measurable, _ ->
                    val density = Island.density
                    val placeable = measurable.measure(
                        Constraints.fixed((width.value * density).roundToInt().coerceAtLeast(1), (height.value * density).roundToInt().coerceAtLeast(1)),
                    )
                    layout(placeable.width, placeable.height) {
                        placeable.place(((left.value - padLeft) * density).roundToInt(), (top.value * density).roundToInt())
                    }
                }
                .graphicsLayer {
                    val offset = drag()
                    scaleX = grown.value
                    scaleY = grown.value
                    transformOrigin = TransformOrigin.Center
                    translationX = offset.x * Island.density
                    translationY = offset.y * Island.density
                    clip = true
                    shape = RoundedCornerShape(radius.value.dp)
                },
            content = content,
        )
    }
}

private suspend fun PointerInputScope.followTouch(
    padLeft: Float,
    onDown: (Float, Float) -> Unit,
    onMove: (Float, Float) -> Unit,
    onUp: (Boolean) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val density = Island.density
    onDown(down.position.x / density + padLeft, down.position.y / density)
    var travel = 0f
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        travel = maxOf(travel, hypot(change.position.x - down.position.x, change.position.y - down.position.y) / density)
        if (!change.pressed) {
            onUp(!change.isConsumed && travel < TAP_SLOP && !Island.wasCancelled)
            break
        }
        onMove(change.position.x / density + padLeft, change.position.y / density)
    }
}

private const val GRACE = 10f
private const val TAP_SLOP = 12f
private const val BLUETOOTH_BATTERY_ROOM = 0.75f
private const val GENERATION_GAP = 3f
// Mirrors MOBILE_BARS in Glyphs.kt: the bars stand from 4 to 20 of the glyph's 24.
private const val GENERATION_INK = 16f / 24f

@Composable
fun ClockView(clock: ClockBubble) {
    val appearance = Island.appearance
    val target = clock.target()
    FloatingBubble(
        Region.Clock, target, Palette.border,
        if (clock.isPressing) 1.03f else 1f, { clock.drag },
        clock::onDown, clock::onMove, clock::onUp,
        isBare = isBarePill() && !clock.isNowStanding,
    ) {
        AnimatedContent(
            targetState = if (clock.isCornered) 0 else if (clock.isOpen) 2 else if (clock.isNowStanding) 1 else 0,
            transitionSpec = { (fadeIn(tween(200, 120)) + scaleIn(tween(Durations.POP_IN, 120, Curves.enter), 0.6f)).togetherWith(fadeOut(tween(160)) + scaleOut(tween(160), 0.6f)) using SizeTransform(clip = false) { _, _ -> snap() } },
            contentAlignment = Alignment.Center,
            label = "clock",
            modifier = Modifier.fillMaxSize(),
        ) { face ->
            when (face) {
                2 -> NowPanel(clock, appearance)
                1 -> NowClosed(clock, appearance)
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ClockFace(clock, appearance)
                }
            }
        }
    }
}

/* The time and the corner were two faces cross-faded by AnimatedContent, so opening the Dashboard rebuilt the whole reading; the hours and minutes are the same at both sizes, and only the seconds change form and the date arrives, as handOverClock in js/clock.js did. */
@Composable
private fun ClockFace(clock: ClockBubble, appearance: Appearance) {
    val ink = Color.White
    val clockScale = appearance.clockScale * bareGrow()
    val isCornered = clock.isCornered
    val now = rememberNow(1000)
    val calendar = java.util.Calendar.getInstance().apply { timeInMillis = now }
    fun pad(value: Int) = value.toString().padStart(2, '0')
    val seconds = pad(calendar.get(java.util.Calendar.SECOND))
    val time = "${calendar.get(java.util.Calendar.HOUR_OF_DAY)}:${pad(calendar.get(java.util.Calendar.MINUTE))}"
    /* The bubble slid under the player and shrank to nothing, so the Clock vanished while the player was open; it stays where it is and only its characters turn out, one by one, and back in when the player closes. */
    val isAway = Island.isMainOpen
    val corner = animateFloatAsState(if (isCornered) 1f else 0f, tween(Durations.GROW, easing = Curves.split), label = "clockCorner")
    val grow = 1f + (CORNER_GROW - 1f) * corner.value
    var secondsForm by remember { mutableStateOf(isCornered) }
    val secondsPop = remember { Animatable(1f) }
    LaunchedEffect(isCornered) {
        if (secondsForm == isCornered) return@LaunchedEffect
        secondsPop.animateTo(0f, tween(SECONDS_POP_OUT, easing = Curves.leave))
        secondsForm = isCornered
        secondsPop.animateTo(1f, tween(Durations.POP_IN, easing = Curves.enter))
    }
    val timeStyle = type(0.68f, ink, appearance.clockFont, clockScale, weight = FontWeight.Medium, lineHeight = 1.2f)
    val digit = type(SECONDS_SIZE, ink, appearance.clockFont, clockScale, weight = FontWeight.Medium, lineHeight = SECONDS_LINE)
    val dateStyle = type(0.62f * CORNER_GROW, ink, appearance.clockFont, clockScale, lineHeight = 1.2f)
    val date = dateText(appearance.dateFormat, calendar)
    val isDate = clock.isShowingDate
    var wasDate by remember { mutableStateOf(isDate) }
    val isScrambled = isDate || wasDate
    SideEffect { wasDate = isDate }
    val lead = if (isDate) date else time
    val secondsShown = animateFloatAsState(if (isDate) 0f else 1f, if (isDate) snap() else tween(Durations.POP_IN, TIME_TYPING.toInt(), Curves.enter), label = "secondsShown")
    val measurer = rememberTextMeasurer()
    fun wide(text: String, style: androidx.compose.ui.text.TextStyle) = measurer.measure(text, style).size.width / Island.density
    val timeWide = wide(lead, timeStyle)
    val smallWide = SECONDS_GAP + maxOf(wide(seconds.substring(0, 1), digit), wide(seconds.substring(1, 2), digit))
    val bigWide = wide(":$seconds", timeStyle)
    val dateTall = measurer.measure(date, dateStyle).size.height / Island.density + DATE_TOP
    // Both widths were read off the laid-out content, which only switched form partway through the grow, so the pill retargeted mid-flight and jumped; they are measured up front from the text alone.
    SideEffect {
        clock.timeWidth = timeWide + (if (isDate) 0f else smallWide) + 22.4f
        clock.cornerWidth = maxOf(Dashboard.CORNER_WIDE_FLOOR, maxOf(timeWide + bigWide, minOf(DATE_WIDE, wide(date, dateStyle))) + CORNER_PADDING * 2f)
    }
    // The time sat in a column that only made room for the seconds and date once they arrived, so it jumped sideways on the swap and stayed low enough to cut the date; it is placed for the corner's final seconds and date from the start of the grow.
    Layout(
        {
            /* The corner line height was read off the grow over CORNER_GROW - 1, which is 0/0 once the corner stopped growing the clock, and the NaN crashed every frame; it follows its own 0 to 1 progress. */
            val leadStyle = type(0.68f * grow, ink, appearance.clockFont, clockScale, weight = FontWeight.Medium, lineHeight = 1.5f - 0.3f * corner.value)
            /* The lock screen's date was a face of its own that handed over to this one once the time was typed, so the clock was drawn a second time with its seconds; the date is typed over into the time here. */
            ScrambleText(lead, leadStyle, 0, isAway = isAway, isScrambledOnChange = isScrambled)
            Box(
                Modifier.graphicsLayer {
                    val pop = secondsPop.value * secondsShown.value
                    alpha = pop.coerceIn(0f, 1f)
                    scaleX = SECONDS_POP_FLOOR + (1f - SECONDS_POP_FLOOR) * pop
                    scaleY = scaleX
                    rotationZ = (1f - pop) * SECONDS_TURN
                },
            ) {
                if (secondsForm) {
                    PopText(":$seconds", type(0.68f * CORNER_GROW, ink, appearance.clockFont, clockScale, weight = FontWeight.Medium, lineHeight = 1.2f), 0)
                } else {
                    Column(Modifier.offset(x = SECONDS_GAP.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicText(seconds.substring(0, 1), Modifier.popAway(isAway, time.length).typedOnWake(time.length), style = digit)
                        BasicText(
                            seconds.substring(1, 2),
                            Modifier.layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val pull = SECONDS_PULL.dp.roundToPx()
                                layout(placeable.width, placeable.height - pull) { placeable.place(0, -pull) }
                            }.popAway(isAway, time.length + 1).typedOnWake(time.length + 1),
                            style = digit,
                        )
                    }
                }
            }
            // A hidden AnimatedVisibility lays out no child at all, so the layout found two children instead of three and crashed; the date stands in a Box that is always there.
            Box {
                AnimatedVisibility(isCornered && secondsForm, enter = EnterTransition.None, exit = fadeOut(tween(DATE_FADE))) {
                    Box(Modifier.padding(top = DATE_TOP.dp).widthIn(max = DATE_WIDE.dp).clipToBounds().graphicsLayer { alpha = 0.75f }) {
                        PopText(date, dateStyle, 0, Modifier.wrapContentWidth(Alignment.Start, unbounded = true))
                    }
                }
            }
        },
        Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val loose = Constraints()
        val timePlaced = measurables[0].measure(loose)
        val secondsPlaced = measurables[1].measure(loose)
        val datePlaced = measurables[2].measure(loose)
        val progress = corner.value
        val wideNow = timePlaced.width + (smallWide * secondsShown.value + (bigWide - smallWide) * progress) * density
        val tallNow = timePlaced.height + dateTall * progress * density
        layout(constraints.maxWidth, constraints.maxHeight) {
            val left = ((constraints.maxWidth - wideNow) / 2f).roundToInt()
            val top = ((constraints.maxHeight - tallNow) / 2f).roundToInt()
            timePlaced.place(left, top)
            secondsPlaced.place(left + timePlaced.width, top + (timePlaced.height - secondsPlaced.height) / 2)
            datePlaced.place((constraints.maxWidth - datePlaced.width) / 2, top + timePlaced.height)
        }
    }
}

const val TIME_TYPING = 520L


/* Mirrors the seconds' popOut and popIn in the retired js/clock.js; the turn is the small rotation the pop arrives with. */
private const val SECONDS_POP_OUT = 160
private const val SECONDS_POP_FLOOR = 0.6f
private const val SECONDS_TURN = -14f
private const val DATE_FADE = 140
private const val DATE_WIDE = 70f
private const val DATE_TOP = 2.4f
/* The stacked seconds were small with a loose gap between the digits; they are larger and set tighter, the stack standing as tall as it did. */
private const val SECONDS_SIZE = 0.42f
private const val SECONDS_LINE = 0.54f
/* The stacked seconds stood at 60% of their ink, so they read as a separate dimmer label; they take the same ink as the hours and minutes. */
private const val SECONDS_GAP = 2f
/* Shrinking the digits' line height did not close the step between them, since each one still stood as tall as its glyph; the lower digit is drawn up into the upper one's box. */
private const val SECONDS_PULL = 3f

/* Mirrors --corner-grow-scale and the corner's 0.7rem side padding in the retired pill.css. */
private const val CORNER_GROW = 1.0f
private const val MARK_SIZE = 0.7f
private const val CORNER_PADDING = 9f

@Composable
private fun NowClosed(clock: ClockBubble, appearance: Appearance) {
    val recording = Island.recording
    val now = rememberNow(1000)
    val glyph = appearance.sideHeight - 10f
    Row(
        Modifier.fillMaxSize().padding(horizontal = ((appearance.sideHeight - glyph) / 2f - 1f).dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(glyph.dp)) {
            drawCircle(Color.White.copy(alpha = if (recording?.isPaused == true) 0.55f else 1f), size.minDimension * 7f / 24f)
        }
        BasicText(clockReading(now - (recording?.since ?: now)), style = type(0.62f, Palette.textBright, appearance.clockFont, appearance.clockScale))
    }
}

@Composable
private fun NowPanel(clock: ClockBubble, appearance: Appearance) {
    Column(
        Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RevealLabel(
            "RECORDING",
            type(0.63f, Palette.textLabel, appearance.clockFont, spacing = 0.19f),
            appearance.accent,
            modifier = Modifier.align(Alignment.Start),
        )
        val now = rememberNow(1000)
        BasicText(clockReading(now - (Island.recording?.since ?: now)), style = type(1.6f, Palette.textBright, appearance.clockFont, spacing = 0.08f))
        PillButton("Stop", true, Palette.danger, appearance) { clock.stopRecording() }
    }
}

@Composable
fun StatusView(status: StatusBubble) {
    val appearance = Island.appearance
    val isCornered = Island.dashboard.isOpen
    FloatingBubble(
        Region.Status, status.target(), Palette.border,
        if (status.isPressing) 1.03f else 1f, { status.drag },
        status::onDown, status::onMove, status::onUp,
        isBare = isBarePill(),
    ) {
        // The readings cross-faded into the actions as one face; they turn out one by one, as they did under the bar Alert, and the settings and power glyphs pop in over them.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Row(
                Modifier.wrapContentWidth(unbounded = true).onSizeChanged { if (!isCornered) status.contentWidth = it.width / Island.density },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val slots = status.slots()
                slots.forEachIndexed { index, slot ->
                    key(slot.name) {
                        /* Bluetooth and the battery sat as tight against their neighbours as the other marks and read as crowded; each keeps a little more room. */
                        val gap = when {
                            index == 0 -> 0f
                            slot is StatusSlot.Battery -> 4f + BLUETOOTH_BATTERY_ROOM
                            slot.name == "generation" -> GENERATION_GAP
                            slots[index - 1].icon == StatusIcon.Bluetooth -> 1f + BLUETOOTH_BATTERY_ROOM
                            else -> 1f
                        }
                        Box(Modifier.padding(start = gap.dp).poppedOnWake(index)) {
                            StatusSlotView(slot, appearance, Island.isMainOpen || isCornered, index * 2)
                        }
                    }
                }
            }
            if (isCornered) StatusActions(Island.dashboard)
        }
    }
}

@Composable
private fun StatusSlotView(slot: StatusSlot, appearance: Appearance, isAway: Boolean, order: Int) {
    if (slot.name == "generation" && slot is StatusSlot.Reading) {
        GenerationReading(slot.text, (appearance.sideHeight - 13f) * bareGrow() * appearance.iconScale(slot.icon), appearance.statusFont, Modifier.popAway(isAway, order))
        return
    }
    if (slot is StatusSlot.Reading) {
        // The reading was inked white regardless of the bar, so it vanished over a light page while the bodies were off.
        AwayText(slot.text, type(0.56f, Palette.textBright, appearance.statusFont, appearance.statusScale * appearance.iconScale(slot.icon) * bareGrow(), weight = FontWeight.Bold), isAway, order)
        return
    }
    Box(Modifier.popAway(isAway, order)) { StatusSlotContent(slot, appearance) }
}

@Composable
private fun StatusSlotContent(slot: StatusSlot, appearance: Appearance) {
    // Every status mark was drawn in pure white, which glared beside the off-white text everywhere else; they take the same soft ink.
    val ink = Palette.textBright
    val iconScale = appearance.iconScale(slot.icon)
    val glyph = (appearance.sideHeight - 13f) * bareGrow() * iconScale
    val modGlyph = (appearance.sideHeight - 8f) * bareGrow() * iconScale
    when (slot) {
        is StatusSlot.Mark -> SweptGlyph(slot.glyph, slot.tint, Modifier.size(glyph.dp), slot.ghost, slot.isDownward)
        is StatusSlot.Reading -> BasicText(slot.text, style = type(0.56f, ink, appearance.statusFont, appearance.statusScale * iconScale * bareGrow(), weight = FontWeight.Bold))
        is StatusSlot.Paired -> Box(Modifier.size(glyph.dp)) {
            val colour = StatusBubble.levelColour(slot.charge)
            val share by animateFloatAsState(slot.charge.coerceIn(0, 100) / 100f, tween(500), label = "pairedCharge")
            GlyphIcon(Glyphs.bluetooth, ink, Modifier.size(glyph.dp))
            Canvas(Modifier.matchParentSize()) {
                val width = PAIRED_BAR_WIDTH.dp.toPx()
                val tall = size.height * PAIRED_BAR_HEIGHT
                val left = size.width * PAIRED_GLYPH_MARGIN - PAIRED_BAR_SPACE.dp.toPx() - width
                val top = (size.height - tall) / 2f
                val gap = PAIRED_BAR_GAP.dp.toPx()
                val room = tall - gap
                val full = room * share
                val corner = CornerRadius(width / 2f)
                if (room - full > 0.5f) drawRoundRect(Palette.textBright.copy(alpha = PAIRED_EMPTY_ALPHA), Offset(left, top), Size(width, room - full), corner)
                if (full > 0.5f) drawRoundRect(colour, Offset(left, top + tall - full), Size(width, full), corner)
            }
        }
        is StatusSlot.Battery -> {
            val charge = when (slot.announcing) {
                BatteryEvent.Plugged -> slot.charge.copy(isPlugged = true)
                BatteryEvent.Low, BatteryEvent.Critical -> slot.charge.copy(isPlugged = false)
                null -> slot.charge
            }
            val colour = when {
                appearance.isBatteryWhite -> Palette.textBright
                slot.announcing != null -> StatusBubble.ANNOUNCE_COLOURS.getValue(slot.announcing)
                else -> StatusBubble.chargeColour(charge)
            }
            MiniBattery(charge, if (isBarePill()) modGlyph * BARE_BATTERY else modGlyph, colour, appearance.isBatteryPercentShown, appearance.batteryPercentFont, Island.isPowerSaving)
        }
    }
}

/* The network's G was set as text, whose line box sat it shorter than the bars at both ends; its ink is sized to the bars' own 16 of 24 and centred on them, and its figure rolls up on a step up and down on a step down, as the clock's figures roll. */
@Composable
private fun GenerationReading(text: String, glyph: Float, font: FontFamily, modifier: Modifier) {
    val typeface by androidx.compose.ui.platform.LocalFontFamilyResolver.current.let { remember(it, font) { it.resolve(font, FontWeight.Bold) } }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val paint = remember(typeface, glyph, density, text) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface as? android.graphics.Typeface
            textSize = 100f
            val bounds = android.graphics.Rect()
            getTextBounds(text, 0, text.length, bounds)
            textSize = 100f * glyph * density * GENERATION_INK / bounds.height().coerceAtLeast(1)
        }
    }
    val middle = remember(paint) { android.graphics.Rect().also { paint.getTextBounds(text, 0, text.length, it) }.let { (it.top + it.bottom) / 2f } }
    val figure = text.takeWhile { it.isDigit() }
    val rest = text.drop(figure.length)
    var shown by remember { mutableStateOf(figure) }
    var leaving by remember { mutableStateOf<String?>(null) }
    var direction by remember { mutableStateOf(1f) }
    val roll = remember { Animatable(1f) }
    LaunchedEffect(figure) {
        if (figure == shown) return@LaunchedEffect
        direction = if ((figure.toIntOrNull() ?: 0) >= (shown.toIntOrNull() ?: 0)) 1f else -1f
        leaving = shown
        shown = figure
        roll.snapTo(0f)
        roll.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = TICK_DAMPING, stiffness = TICK_STIFFNESS))
        leaving = null
    }
    val ink = Palette.textBright
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (shown.isNotEmpty() || leaving != null) {
            Box(contentAlignment = Alignment.Center) {
                leaving?.let { InkText(it, paint, middle, ink, glyph, Modifier.tick { -roll.value * direction }) }
                InkText(shown, paint, middle, ink, glyph, Modifier.tick { (1f - roll.value) * direction })
            }
        }
        InkText(rest, paint, middle, ink, glyph, Modifier)
    }
}

@Composable
private fun InkText(text: String, paint: android.graphics.Paint, middle: Float, ink: Color, glyph: Float, modifier: Modifier) {
    if (text.isEmpty()) return
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    Canvas(modifier.size((paint.measureText(text) / density).dp, glyph.dp)) {
        paint.color = android.graphics.Color.argb(ink.alpha, ink.red, ink.green, ink.blue)
        drawContext.canvas.nativeCanvas.drawText(text, 0f, size.height / 2f - middle, paint)
    }
}

@Composable
private fun MiniBattery(charge: Charge, modGlyph: Float, target: Color, isPercentShown: Boolean, font: FontFamily, isSaving: Boolean) {
    val colour by androidx.compose.animation.animateColorAsState(target, tween(300), label = "batteryColour")
    val fill = animateFloatAsState(charge.percent / 100f, tween(500), label = "charge")
    val bolt = animateFloatAsState(if (!isPercentShown && charge.isPlugged) 1f else 0f, BOLT_POP, label = "bolt")
    /* Power saving showed nothing on the battery; a yellow leaf stands on it, cut out like the warning marks, which it replaces. */
    val leaf = animateFloatAsState(if (!isPercentShown && !charge.isPlugged && isSaving) 1f else 0f, BOLT_POP, label = "leaf")
    val warning = animateFloatAsState(if (!isPercentShown && !charge.isPlugged && !isSaving && charge.percent <= LOW_MARK) 1f else 0f, BOLT_POP, label = "warning")
    val critical = animateFloatAsState(if (!isPercentShown && !charge.isPlugged && !isSaving && charge.percent <= CRITICAL_MARK) 1f else 0f, BOLT_POP, label = "critical")
    val percent = animateFloatAsState(if (isPercentShown) 1f else 0f, BOLT_POP, label = "percent")
    val percentInk by androidx.compose.animation.animateColorAsState(
        when {
            charge.percent <= CRITICAL_MARK -> PERCENT_CRITICAL
            charge.percent <= LOW_MARK -> PERCENT_LOW
            else -> Palette.textBright
        },
        tween(300), label = "percentInk",
    )
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.size((modGlyph * 1.25f).dp, (modGlyph * 0.92f).dp).graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val outline = 1.5.dp.toPx() - 1f
        val tall = size.height * 0.66f
        val capWide = 1.75.dp.toPx()
        val bodyWide = size.width - capWide - 1.dp.toPx()
        val top = (size.height - tall) / 2f
        val corner = tall * 0.32f
        drawRoundRect(Palette.textBright.copy(alpha = 0.16f), Offset(0f, top), Size(bodyWide, tall), CornerRadius(corner))
        drawRoundRect(Palette.textBright, Offset(outline / 2f, top + outline / 2f), Size(bodyWide - outline, tall - outline), CornerRadius(corner - outline / 2f), style = Stroke(outline))
        drawRoundRect(Palette.textBright, Offset(size.width - capWide, size.height / 2f - tall * 0.2f), Size(capWide, tall * 0.4f), CornerRadius(capWide / 2f))
        val inset = outline + 1.25.dp.toPx()
        val well = bodyWide - inset * 2f
        val filled = (well * fill.value).coerceIn(well * 0.08f, well)
        drawRoundRect(
            Color.Black.copy(alpha = BATTERY_EMPTY_ALPHA),
            Offset(inset, top + inset),
            Size(well, tall - inset * 2f),
            CornerRadius((corner - inset).coerceAtLeast(1.dp.toPx())),
        )
        drawRoundRect(
            colour,
            Offset(inset, top + inset),
            Size(filled, tall - inset * 2f),
            CornerRadius((corner - inset).coerceAtLeast(1.dp.toPx())),
        )
        val markGap = tall * 0.42f
        val marks = listOf(bodyWide / 2f - markGap / 2f * critical.value to warning.value, bodyWide / 2f + markGap / 2f * critical.value to critical.value)
        marks.forEach { (centre, pop) ->
            if (pop <= 0.01f) return@forEach
            val stem = tall * 0.2f
            scale(pop * MARK_SIZE, Offset(centre, size.height / 2f)) {
                val bar = Path().apply {
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(centre - stem / 2f, size.height * 0.06f, centre + stem / 2f, size.height * 0.64f, CornerRadius(stem / 2f)))
                    addOval(Rect(Offset(centre, size.height * 0.85f), stem * 0.62f))
                }
                drawPath(bar, Color.Black, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round), blendMode = BlendMode.Clear)
                drawPath(bar, Palette.textBright)
            }
        }
        if (leaf.value > 0.01f) {
            val side = tall * LEAF_SIZE
            val layer = Glyphs.leaf.layers.first()
            scale(leaf.value, Offset(bodyWide / 2f, size.height / 2f)) {
                translate(bodyWide / 2f - side / 2f, size.height / 2f - side / 2f) {
                    scale(side / Glyphs.leaf.width, Offset.Zero) {
                        drawPath(layer.path, Color.Black, style = Stroke(layer.strokeWidth + 3f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
                        drawPath(layer.path, SAVER_YELLOW, style = Stroke(layer.strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
        /* The figures were inked in the level's colour over a fill of the same family with a cut-out stroke round them, so they read as a smudge on the bar; they are cut out of the fill where it reaches and inked where it does not, centred on the body. */
        if (percent.value > 0.01f) {
            val fontPixels = tall * PERCENT_HEIGHT
            val layout = measurer.measure(charge.percent.toString(), TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = fontPixels.toSp()))
            val fit = minOf(1f, well * PERCENT_FIT / layout.size.width)
            val centre = Offset(inset + well / 2f, top + tall / 2f)
            val topLeft = Offset(centre.x - layout.size.width / 2f, centre.y + fontPixels * DIGIT_HEIGHT / 2f - layout.firstBaseline)
            val edge = inset + filled
            clipRect(right = edge) { scale(percent.value * fit, centre) { drawText(layout, Color.Black, topLeft, drawStyle = Fill, blendMode = BlendMode.Clear) } }
            clipRect(left = edge) { scale(percent.value * fit, centre) { drawText(layout, if (isSaving) SAVER_YELLOW else percentInk, topLeft, drawStyle = Fill, blendMode = BlendMode.SrcOver) } }
        }
        if (bolt.value <= 0.01f) return@Canvas
        val boltWide = tall * 0.78f
        val left = bodyWide / 2f - boltWide / 2f
        val path = Path().apply {
            moveTo(left + boltWide * 0.70f, 0f)
            lineTo(left + boltWide * 0.04f, size.height * 0.58f)
            lineTo(left + boltWide * 0.46f, size.height * 0.56f)
            lineTo(left + boltWide * 0.30f, size.height)
            lineTo(left + boltWide * 0.96f, size.height * 0.42f)
            lineTo(left + boltWide * 0.54f, size.height * 0.44f)
            close()
        }
        scale(bolt.value, Offset(bodyWide / 2f, size.height / 2f)) {
            drawPath(path, Color.Black, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round, cap = androidx.compose.ui.graphics.StrokeCap.Round), blendMode = BlendMode.Clear)
            drawRoundedFill(path, StatusBubble.CHARGING_COLOUR, 1.dp.toPx())
        }
    }
}

private fun isBarePill() = !Island.appearance.hasSidePills

private fun bareGrow() = if (isBarePill()) Island.appearance.bareScale else 1f

private const val BARE_BATTERY = 1.2f

private const val LOW_MARK = 20

private const val CRITICAL_MARK = 10

private const val PERCENT_HEIGHT = 0.9f

private const val PERCENT_FIT = 0.86f

private const val LEAF_SIZE = 0.95f

private val SAVER_YELLOW = Color(0xFFFFD60A)

private const val DIGIT_HEIGHT = 0.72f

private val PERCENT_LOW = Color(0xFFFF9100)

private val PERCENT_CRITICAL = Color(0xFFFF3B30)

val BOLT_POP = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.45f, stiffness = 420f)

@Composable
fun SatellitesView(bubble: MainBubble) {
    val appearance = Island.appearance
    val placements = bubble.satellites()
    val centre = Island.screenWidth / 2f
    SideEffect {
        bubble.satelliteSpots.clear()
        placements.forEach { bubble.satelliteSpots[it.mod] = it.x }
    }
    placements.forEach { placement ->
        key(placement.mod) {
            val follow = if (bubble.isDragging) androidx.compose.animation.core.snap<Float>() else tween(380, easing = Curves.split)
            val x = animateFloatAsState(placement.x, follow, label = "satellite")
            val width = animateFloatAsState(placement.width, follow, label = "satelliteWidth")
            val isPlaced = remember(placement.mod) { bubble.takePlacedSatellite(placement.mod) }
            val born = remember(placement.mod) { androidx.compose.animation.core.Animatable(if (isPlaced) 1f else 0f) }
            val pop = remember(placement.mod) { androidx.compose.animation.core.Animatable(if (isPlaced) MainBubble.SATELLITE_POP_FROM else 1f) }
            androidx.compose.runtime.LaunchedEffect(placement.mod) { born.animateTo(1f, tween(380, easing = Curves.split)) }
            androidx.compose.runtime.LaunchedEffect(placement.mod) { pop.animateTo(1f, BOLT_POP) }

            val height = appearance.compactHeight * MainBubble.SATELLITE_SHARE
            val lift = appearance.grab + (appearance.compactHeight - height) / 2f
            Blob(Island.liquid) {
                val density = Island.density
                val at = placement.birth + (x.value - placement.birth) * born.value
                val wide = width.value * pop.value
                val tall = height * pop.value
                val left = centre + at - wide / 2f
                val top = lift + (height - tall) / 2f
                BlobShape(
                    Rect(left * density, top * density, (left + wide) * density, (top + tall) * density),
                    tall / 2f * density,
                    Color.Transparent,
                    placement.opacity,
                )
            }
            Box(
                Modifier
                    .offset { IntOffset(((centre + placement.birth + (x.value - placement.birth) * born.value - width.value / 2f) * Island.density).roundToInt(), (lift * Island.density).roundToInt()) }
                    .layout { measurable, _ ->
                        val placeable = measurable.measure(Constraints.fixed((width.value * Island.density).roundToInt().coerceAtLeast(1), (height * Island.density).roundToInt()))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .graphicsLayer {
                        alpha = placement.opacity * born.value
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                    .clip(CircleShape),
            ) {
                SatelliteFace(placement.mod, appearance, height)
            }
        }
    }
    bubble.dots().forEach { (mod, x) ->
        key("dot", mod) {
            val at = animateFloatAsState(x, tween(380, easing = Curves.split), label = "dot")
            Box(
                Modifier
                    .offset { IntOffset(((centre + at.value - MainBubble.DOT_SIZE / 2f) * Island.density).roundToInt(), ((appearance.grab + appearance.compactHeight / 2f - MainBubble.DOT_SIZE / 2f) * Island.density).roundToInt()) }
                    .size(MainBubble.DOT_SIZE.dp)
                    .background(bubble.accentOf(mod), CircleShape),
            )
        }
    }
}

/* The clear button hung under the menu and the system notices sat in glass at the foot, so both moved with every refit and stood apart from the entry cards; the button stands in the bottom right corner and the notices are cards like the entries. */
@Composable
fun ClearButton(bubble: MainBubble) {
    val isShown = bubble.size == com.v.island.bubble.Size.Notifications && bubble.groups.isNotEmpty() && !Island.isCovered && bubble.isClearShown()
    val top = bubble.clearTop()
    val left = Island.screenWidth / 2f + MainBubble.GROWN_WIDTH / 2f - MainBubble.CLEAR_SIZE - CORNER_INSET
    val grown = animateFloatAsState(if (isShown) 1f else 0f, if (isShown) spring(dampingRatio = CLEAR_DAMPING, stiffness = CLEAR_STIFFNESS) else tween(180, easing = Curves.leave), label = "clearGrow")
    /* The stage is rebuilt at rest on every screen off, and a button that came back already faded returned before this ran, so the clear and system windows stayed touchable at the screen's foot with nothing drawn there. */
    SideEffect {
        if (isShown) Island.regions[Region.Clear] = Rect(left, top, left + MainBubble.CLEAR_SIZE, top + MainBubble.CLEAR_SIZE)
        else Island.regions.remove(Region.Clear)
    }
    val isCountShown = isShown && bubble.isCountShown()
    val counted = animateFloatAsState(if (isCountShown) 1f else 0f, if (isCountShown) spring(dampingRatio = CLEAR_DAMPING, stiffness = CLEAR_STIFFNESS) else tween(180, easing = Curves.leave), label = "countGrow")
    if (grown.value <= 0.01f && !isShown) return
    val countLeft = left + (MainBubble.CLEAR_SIZE - MainBubble.COUNT_SIZE) / 2f
    val countTop = top - MainBubble.COUNT_GAP - MainBubble.COUNT_SIZE
    Box(
        Modifier
            .offset { IntOffset((countLeft * Island.density).roundToInt(), (countTop * Island.density).roundToInt()) }
            .size(MainBubble.COUNT_SIZE.dp)
            .graphicsLayer {
                val shown = grown.value * counted.value
                scaleX = shown
                scaleY = shown
                alpha = shown.coerceIn(0f, 1f)
            }
            .background(Island.appearance.pillFill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val total = bubble.groups.sumOf { it.entries.size }
        if (total > 0) BasicText(total.toString(), style = type(0.62f, Palette.textBright, Island.appearance.headingFont, Island.appearance.headingScale))
    }
    Box(
        Modifier
            .offset { IntOffset((left * Island.density).roundToInt(), (top * Island.density).roundToInt()) }
            .size(MainBubble.CLEAR_SIZE.dp)
            .graphicsLayer {
                scaleX = grown.value
                scaleY = grown.value
                alpha = grown.value.coerceIn(0f, 1f)
            }
            .then(if (isShown) Modifier.pressableClear(bubble) else Modifier)
            .background(Island.appearance.pillFill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(TRASH, Palette.danger, Modifier.size(20.dp))
    }
}

private const val SYSTEM_CLEAR_GAP = 8f

@Composable
fun SystemPill(bubble: MainBubble) {
    val isShown = bubble.size == com.v.island.bubble.Size.Notifications && bubble.systemNotices.isNotEmpty()
    val height = bubble.systemHeight()
    val restTop = bubble.systemTop()
    val left = Island.screenWidth / 2f - MainBubble.GROWN_WIDTH / 2f
    val content = animateFloatAsState(if (isShown) 1f else 0f, if (isShown) tween(240, 60, Curves.split) else tween(160, easing = Curves.leave), label = "systemContent")
    val notices = bubble.systemNotices
    SideEffect {
        if (isShown) Island.regions[Region.System] = Rect(left, restTop, left + MainBubble.GROWN_WIDTH, restTop + height)
        else Island.regions.remove(Region.System)
    }
    if (content.value <= 0.01f && !isShown) return
    /* The icon row filled the width from its left end, so a few icons hung off-centre under the Now pill; the row is as wide as its icons and stands in the middle until it has to scroll. */
    Box(
        Modifier
            .offset { IntOffset((left * Island.density).roundToInt(), (bubble.systemTop() * Island.density).roundToInt()) }
            .size(MainBubble.GROWN_WIDTH.dp, height.dp)
            .padding(horizontal = (MainBubble.CLEAR_SIZE + CORNER_INSET + SYSTEM_CLEAR_GAP).dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(MainBubble.SYSTEM_ICONS.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SYSTEM_ICON_GAP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            notices.forEach { entry ->
                key(entry.key) { SystemIcon(bubble, entry, isShown, entry.key == Island.now.notice?.key) }
            }
        }
    }
}

/* Each system notice took a full-width row with its title, so three of them filled the foot of the menu; each is a small round icon, and a tap opens its notice under the row and a second tap closes it. */
@Composable
private fun SystemIcon(bubble: MainBubble, entry: Notice, isShown: Boolean, isOpened: Boolean) {
    val tint = systemTint(entry)
    val rise = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val ring = animateFloatAsState(if (isOpened) 1f else 0f, tween(200, easing = Curves.split), label = "systemRing")
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        val bounds = bubble.systemBounds[entry.key]
        if (bounds != null) kotlinx.coroutines.delay(entryDelay(bubble, bounds.center.y))
        rise.animateTo(1f, riseSpring())
    }
    LaunchedEffect(isShown) { if (!isShown) leave.animateTo(1f, tween(SYSTEM_LEAVE, easing = Curves.leave)) }
    androidx.compose.runtime.DisposableEffect(entry.key) {
        onDispose {
            bubble.systemBounds.remove(entry.key)
            Island.glass.remove(entry.key)
        }
    }
    SideEffect {
        Island.glass[entry.key] = glass@{
            if (!isShown) return@glass emptyList()
            val card = bubble.systemBounds[entry.key] ?: return@glass emptyList()
            val density = Island.density
            listOf(BlobShape(Rect(card.left * density, card.top * density, card.right * density, card.bottom * density), card.height / 2f * density, Color.Transparent, rise.value.coerceIn(0f, 1f) * (1f - leave.value)))
        }
    }
    Box(
        Modifier
            .size(SYSTEM_BUTTON.dp)
            .onGloballyPositioned { at ->
                val bounds = at.boundsInRoot()
                bubble.systemBounds[entry.key] = Rect(bounds.left / Island.density, bounds.top / Island.density, bounds.right / Island.density, bounds.bottom / Island.density)
                Island.onBlobsDrawn()
            }
            .graphicsLayer {
                val entering = 1f - rise.value
                translationY = entering * LOCK_RISE * density
                scaleX = (1f - entering * LOCK_POP_SCALE) * (1f - SYSTEM_LEAVE_SHRINK * leave.value)
                scaleY = scaleX
                alpha = rise.value.coerceIn(0f, 1f) * (1f - leave.value)
            }
            .then(if (isShown) Modifier.pressable(pressedScale = 0.92f, haptic = null) {
                Haptics.play(Haptic.Tap)
                Island.now.showNotice(if (Island.now.notice?.key == entry.key) null else entry)
            } else Modifier)
            .clip(CircleShape)
            .background(Island.appearance.pillFill)
            .border(1.dp, lerp(Palette.textBright.copy(alpha = SYSTEM_EDGE), tint, ring.value), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(SYSTEM_ICON.dp).clip(CircleShape).background(tint.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            val badge = entry.icon ?: entry.appIcon
            if (badge != null) androidx.compose.foundation.Image(badge, null, Modifier.size(16.dp).clipToBounds(), contentScale = androidx.compose.ui.layout.ContentScale.Fit, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint))
        }
    }
}

/* A tapped system notice opened a row of its own under the icons; the Now pill widens and wears it, and a tap on the pill opens it. */
@Composable
fun NoticeFace(entry: Notice) {
    val tint = systemTint(entry)
    Row(
        Modifier.fillMaxSize().padding(start = (NowBubble.NOTICE_ICON_CENTRE - SYSTEM_ICON / 2f).dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(SYSTEM_ICON.dp).clip(CircleShape).background(tint.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            val badge = entry.icon ?: entry.appIcon
            if (badge != null) androidx.compose.foundation.Image(badge, null, Modifier.size(16.dp).clipToBounds(), contentScale = androidx.compose.ui.layout.ContentScale.Fit, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint))
        }
        Column(Modifier.weight(1f)) {
            FadingLine(entry.title.ifEmpty { entry.appName }, type(0.82f, Palette.textBright, androidx.compose.ui.text.font.FontFamily.SansSerif, Island.appearance.headingScale), reach = 18.dp)
            if (entry.text.isNotEmpty()) FadingLine(entry.text, type(0.7f, Palette.textMuted, androidx.compose.ui.text.font.FontFamily.SansSerif, Island.appearance.headingScale), reach = 18.dp)
        }
        val timer = entry.timer
        val age = agoText(entry.postedAt)
        if (timer != null) BasicText(remainingText(Island.timer?.takeIf { it.key == timer.key } ?: timer, rememberNow(1000)), style = type(0.72f, Palette.textBright, Island.appearance.headingFont, Island.appearance.headingScale))
        else if (age.isNotEmpty()) BasicText(age, style = type(0.68f, Palette.textMuted, Island.appearance.headingFont, Island.appearance.headingScale))
    }
}

private const val SYSTEM_BUTTON = 38f
private const val SYSTEM_ICON_GAP = 8f
private const val CORNER_INSET = 12f
private const val CLEAR_DAMPING = 0.55f
private const val CLEAR_STIFFNESS = 420f
/* The system notices faded up in place as one block while the cards above dropped out of Main, and each carried a second line nobody read; each notice rises in with the cards, its title blurs in over it, it leaves and flies home like a card, and it shows its title alone. */
private const val SYSTEM_ICON_INSET = 6f
private const val SYSTEM_ICON = 28f
private const val SYSTEM_EDGE = 0.07f
private const val SYSTEM_LEAVE = 110
private const val SYSTEM_LEAVE_SHRINK = 0.08f
private const val SYSTEM_OUTER = 17f

private fun systemTint(entry: Notice): Color {
    val words = "${entry.packageName} ${entry.title} ${entry.text}".lowercase()
    return SYSTEM_TINTS.firstOrNull { (pattern, _) -> pattern.containsMatchIn(words) }?.second ?: SYSTEM_TINT_PLAIN
}

private val SYSTEM_TINTS = listOf(
    Regex("warn|fehler|error|sicherheit|security|überhitz|overheat") to Color(0xFFFF3B30),
    Regex("lädt|laden|charg|akku|battery|batterie") to Color(0xFF5BFD5B),
    Regex("usb|mtp|datei.?übertrag|file transfer") to Color(0xFF3A8CFF),
    Regex("download|herunterl|upload|hochlad") to Color(0xFFF09B3A),
    Regex("screenshot|bildschirmfoto|aufnahme|record") to Color(0xFFB28CFF),
    Regex("update|aktualisier") to Color(0xFF4FC3F7),
    Regex("wlan|wi-fi|wifi|bluetooth|hotspot|netzwerk|network|vpn") to Color(0xFF40C4FF),
    Regex("alarm|wecker|timer|stoppuhr|stopwatch") to Color(0xFFFFB300),
)
private val SYSTEM_TINT_PLAIN = Color(0xFFB8B8C4)

/* A tap beside the open menu went through to the app underneath and closed the menu as well, and a tap beside the open player reached nothing at all and left it open; while either is open the rest of the screen answers only by closing it. */
@Composable
fun PanelShield(bubble: MainBubble) {
    val isShown = bubble.size == com.v.island.bubble.Size.Notifications || bubble.size == com.v.island.bubble.Size.Player
    SideEffect {
        if (isShown && !Island.isCovered) Island.regions[Region.Shield] = Rect(0f, 0f, Island.screenWidth, Island.screenHeight)
        else Island.regions.remove(Region.Shield)
    }
    if (!isShown) return
    Box(
        Modifier.fillMaxSize().pointerInput(bubble) {
            awaitEachGesture {
                val probe = awaitFirstDown(requireUnconsumed = false)
                android.util.Log.d("IslandBubble", "probe shield x=${probe.position.x / Island.density} y=${probe.position.y / Island.density}")
                probe.consume()
                /* The shield closed the open panel only once the finger lifted, so a tap outside felt late; it closes on the touch and swallows the rest of the gesture. */
                bubble.onOutsideTap()
                while (true) {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                    if (event.changes.none { it.pressed }) break
                }
            }
        },
    )
}

private fun Modifier.pressableClear(bubble: MainBubble) = pressable(pressedScale = 1.03f, haptic = null) { bubble.clearAll() }


val TRASH = Glyph(0f, 0f, 24f, 24f, listOf(GlyphLayer("M4 7h16M9 7V4.5h6V7M6.5 7l1 13h9l1-13M10 11v5.5M14 11v5.5", LayerKind.Stroke, 1.6f)))

private const val PAIRED_BAR_WIDTH = 1.8f
private const val PAIRED_BAR_HEIGHT = 0.9f
private const val PAIRED_BAR_GAP = 1.5f
private const val PAIRED_BAR_SPACE = 1f
/* The bar stood beside the glyph's box and pushed the rune right of where a bare Bluetooth mark stands; it is drawn inside the empty quarter the rune leaves on its left. */
private const val PAIRED_GLYPH_MARGIN = 0.25f
private const val PAIRED_EMPTY_ALPHA = 0.28f
/* The empty share of the battery was a faint white that read as charge left on a light wallpaper; it is a dark well. */
private const val BATTERY_EMPTY_ALPHA = 0.55f
