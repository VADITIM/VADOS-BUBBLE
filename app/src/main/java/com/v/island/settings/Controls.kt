package com.v.island.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

val CARD_INSET = 16.dp
val ROW_PADDING = 13.dp
private val VALUE_WIDEST = 150.dp

// Mirrors SettingsCard in VADOS-GALLERY's SettingsSheet.kt.
@Composable
fun SettingsCard(label: String?, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .entrance()
            .fillMaxWidth()
            .clip(Shapes.field)
            .background(Ink.card)
            .border(1.dp, Ink.border, Shapes.field)
            .padding(bottom = 4.dp),
    ) {
        if (label != null) Row(Modifier.fillMaxWidth().padding(start = CARD_INSET, end = CARD_INSET, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            FadingText(label, Type.cardHeader.copy(color = LocalAccent.current), Modifier.weight(1f))
            trailing?.invoke()
        }
        content()
    }
}

@Composable
fun SettingName(text: String, modifier: Modifier = Modifier) = FadingText(text, Type.cardTitle, modifier)

@Composable
fun SettingValue(text: String) = BasicText(text, style = Type.value.copy(color = Ink.textBright), maxLines = 1)

// Mirrors SettingsToggle in VADOS-GALLERY's SettingsSheet.kt.
@Composable
fun SettingsToggle(label: String, isOn: Boolean, onChange: (Boolean) -> Unit) {
    val accent = LocalAccent.current
    val travel by animateFloatAsState(if (isOn) 1f else 0f, tween(Tempo.STATE_MS, easing = Tempo.backOut), label = "toggle-travel")
    val track by animateColorAsState(if (isOn) accent else Ink.raised, tween(Tempo.STATE_MS), label = "toggle-track")
    val edge by animateColorAsState(if (isOn) accent else Ink.borderControl, tween(Tempo.STATE_MS), label = "toggle-edge")
    val knob by animateColorAsState(if (isOn) Ink.onAccent else Ink.textMuted, tween(Tempo.STATE_MS), label = "toggle-knob")
    Row(
        Modifier.fillMaxWidth().pressable(pressedScale = 0.98f) { onChange(!isOn) }.padding(horizontal = CARD_INSET, vertical = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingName(label, Modifier.weight(1f).padding(end = 12.dp))
        Box(Modifier.size(width = 50.dp, height = 30.dp).clip(Shapes.capsule).background(track).border(1.dp, edge, Shapes.capsule), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.offset(x = 4.dp + (50.dp - 22.dp - 8.dp) * travel).size(22.dp).clip(Shapes.capsule).background(knob))
        }
    }
}

// Mirrors SettingsButton in VADOS-GALLERY's SettingsSheet.kt.
@Composable
fun SettingsButton(text: String, modifier: Modifier = Modifier, ink: Color = Ink.textBright, onClick: () -> Unit) {
    Box(
        modifier
            .pressable(pressedScale = 0.96f, onClick = onClick)
            .height(46.dp)
            .clip(Shapes.capsule)
            .background(Ink.raised)
            .border(1.dp, Ink.borderControl, Shapes.capsule)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(text.uppercase(), style = Type.navigation.copy(color = ink), maxLines = 1) }
}

@Composable
fun ConfirmButton(text: String, modifier: Modifier = Modifier, ink: Color = Ink.textBright, onConfirm: () -> Unit) {
    val confirm = rememberConfirm()
    SettingsButton(if (confirm.isArmed) "Confirm ${text.lowercase()}" else text, modifier.confirmArea(confirm), ink = if (confirm.isArmed) Ink.danger else ink) { confirm.press(onConfirm) }
}

// A row whose answer is a pill: the access it names and whether it is held; tapping it asks for it.
@Composable
fun StatusRow(label: String, word: String, isGood: Boolean, onClick: (() -> Unit)?) {
    val ink by animateColorAsState(if (isGood) Ink.granted else Ink.danger, tween(Tempo.STATE_MS), label = "status-ink")
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressable(pressedScale = 0.98f, onClick = onClick) else Modifier).padding(horizontal = CARD_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingName(label, Modifier.weight(1f).padding(end = 12.dp))
        Box(Modifier.clip(Shapes.capsule).background(ink.copy(alpha = 0.14f)).border(1.dp, ink.copy(alpha = 0.5f), Shapes.capsule).padding(horizontal = 12.dp, vertical = 6.dp)) {
            BasicText(word.uppercase(), style = Type.navigation.copy(color = ink, fontSize = Type.microLabel.fontSize))
        }
    }
}

// Mirrors Segments in VADOS-GALLERY's core/ui/components/Segments.kt.
@Composable
fun Segments(options: List<String>, chosen: Int, onChoose: (Int) -> Unit) {
    val count = options.size
    val accent = LocalAccent.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentChosen by rememberUpdatedState(chosen)
    val currentOnChoose by rememberUpdatedState(onChoose)
    val position = remember { Animatable(chosen.toFloat()) }
    var isHeld by remember { mutableStateOf(false) }
    LaunchedEffect(chosen) { if (!isHeld) position.animateTo(chosen.toFloat(), tween(Tempo.STATE_MS, easing = Tempo.backOut)) }
    val nearest = position.value.roundToInt().coerceIn(0, count - 1)
    Box(
        Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(Shapes.capsule)
            .background(Ink.raised)
            .border(1.dp, Ink.borderStrong, Shapes.capsule)
            .pointerInput(count) {
                val inset = 3.dp.toPx()
                val stopWidth = (size.width - inset * 2f) / count
                fun stopAt(x: Float) = ((x - inset) / stopWidth - 0.5f).coerceIn(0f, (count - 1).toFloat())
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isHeld = true
                    var lastStop = position.value.roundToInt()
                    scope.launch { position.animateTo(stopAt(down.position.x), tween(Tempo.PRESS_MS, easing = Tempo.powerTwoOut)) }
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull() ?: break
                        if (change.position != change.previousPosition) scope.launch { position.snapTo(stopAt(change.position.x)) }
                        val stop = stopAt(change.position.x).roundToInt()
                        if (stop != lastStop) {
                            Feel.tick(context)
                            lastStop = stop
                        }
                        change.consume()
                    } while (event.changes.any { it.pressed })
                    val picked = lastStop
                    scope.launch {
                        position.animateTo(picked.toFloat(), tween(Tempo.STATE_MS, easing = Tempo.backOut))
                        isHeld = false
                    }
                    if (picked != currentChosen) currentOnChoose(picked)
                }
            }
            .drawBehind {
                val inset = 3.dp.toPx()
                val width = (size.width - inset * 2f) / count
                drawRoundRect(accent, Offset(inset + width * position.value, inset), Size(width, size.height - inset * 2f), CornerRadius((size.height - inset * 2f) / 2f))
            }
            .padding(horizontal = 3.dp),
    ) {
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { index, option ->
                val ink by animateColorAsState(if (index == nearest) Ink.onAccent else Ink.textMuted, tween(Tempo.PRESS_MS), label = "segment-ink")
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { BasicText(option.uppercase(), style = Type.navigation.copy(color = ink), maxLines = 1) }
            }
        }
    }
}

// More answers than a row of segments can hold: chips in one scrolling line, the chosen one filled in the accent.
@Composable
fun ChipStrip(labels: List<String>, chosen: Int, styleOf: (Int) -> TextStyle = { Type.value }, onTap: (Int) -> Unit) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = CARD_INSET), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { index, label ->
            val isChosen = index == chosen
            val fill by animateColorAsState(if (isChosen) accent else Ink.raised, tween(Tempo.STATE_MS), label = "chip-fill")
            Box(
                Modifier.pressable { onTap(index) }.clip(Shapes.capsule).background(fill).border(1.dp, if (isChosen) accent else Ink.borderStrong, Shapes.capsule).padding(horizontal = 14.dp, vertical = 9.dp),
            ) { BasicText(label, style = styleOf(index).copy(color = if (isChosen) Ink.onAccent else Ink.textBody), maxLines = 1) }
        }
    }
}

// The unscoped AnimatedVisibility defaults to expandIn from the bottom end, which grew an opened body diagonally out of its top-left corner; it unrolls down from its own top instead.
val OPEN_DOWN = fadeIn() + expandVertically(expandFrom = Alignment.Top)
val CLOSE_UP = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)

// A head that opens a body under it, one open per card at a time: the font, vibration and key rows.
@Composable
fun ExpandRow(label: String, value: String, isOpen: Boolean, onToggle: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, onClick = onToggle).padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalAlignment = Alignment.CenterVertically) {
            /* The value was weighted against the name, so it took half the row, cut the name and stood short of the edge; the name takes what the value leaves and the value sits at the far right. */
            SettingName(label, Modifier.weight(1f).padding(end = 12.dp))
            FadingText(value, Type.value.copy(color = if (isOpen) LocalAccent.current else Ink.textMuted), Modifier.widthIn(max = VALUE_WIDEST))
            ExpandArrow(isOpen)
        }
        androidx.compose.animation.AnimatedVisibility(isOpen, enter = OPEN_DOWN, exit = CLOSE_UP) {
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { body() }
        }
    }
}

@Composable
fun ExpandArrow(isOpen: Boolean) {
    val turn by animateFloatAsState(if (isOpen) 180f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 380f), label = "expand-arrow")
    val ink by animateColorAsState(if (isOpen) LocalAccent.current else Ink.textMuted, tween(Tempo.STATE_MS), label = "expand-arrow-ink")
    Box(Modifier.padding(start = 10.dp).graphicsLayer { rotationZ = turn }) { StrokeGlyph(Glyphs.ARROW_DOWN, ink, 18.dp) }
}

// A number a setting holds, as the property editor shows and moves it.
class Property(
    val name: String,
    val value: Int,
    val default: Int,
    val min: Int,
    val max: Int,
    val step: Int = 1,
    val scale: Int = 1,
    val unit: String = "",
    val onChange: (Int) -> Unit,
    val onSettle: () -> Unit = {},
) {
    fun format(of: Int = value): String = if (scale > 1) "%.${scale.toString().length - 1}f".format(of / scale.toFloat()) else of.toString()
    fun snap(to: Int): Int = (min + ((to - min).toFloat() / step).roundToInt() * step).coerceIn(min, max)
    val detent: Float get() = if ((max - min) / step <= DETENTS) step.toFloat() else (max - min) / DETENT_SPLIT
}

private const val DETENTS = 30
private const val DETENT_SPLIT = 20f
private const val STEP_REPEAT_DELAY = 380L
private const val STEP_REPEAT_FIRST = 110L
private const val STEP_REPEAT_FASTEST = 40L

// The slider stands under the card's name and drives whichever box is picked, the boxes holding each property's name and value, and at the bottom left the reset with the picked one's name. Given a stage, a vertical bar stands beside it at its height instead and the boxes go under both.
@Composable
fun PropertyEditor(properties: List<Property>, stage: (@Composable (Modifier) -> Unit)? = null, preview: (@Composable () -> Unit)? = null, under: @Composable ColumnScope.() -> Unit = {}) {
    if (properties.isEmpty()) return
    var selected by remember { mutableIntStateOf(0) }
    val picked = properties[selected.coerceIn(properties.indices)]
    val grid = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            properties.forEachIndexed { index, property ->
                PropertyRow(property, isSelected = index == selected) { selected = index }
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 10.dp)) {
        if (stage != null) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                PropertyBar(picked, Modifier.width(52.dp).fillMaxHeight())
                Spacer(Modifier.width(12.dp))
                stage(Modifier.weight(1f))
            }
            grid(Modifier.fillMaxWidth().padding(top = 14.dp))
        } else {
            PropertySlider(picked, Modifier.fillMaxWidth())
            if (preview != null) Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) { preview() }
            grid(Modifier.fillMaxWidth().padding(top = 12.dp))
        }
        under()
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            val confirm = rememberConfirm()
            val isAtDefault = picked.value == picked.default
            val resetInk by animateColorAsState(if (confirm.isArmed) Ink.danger else if (isAtDefault) Ink.textFaint else LocalAccent.current, tween(Tempo.STATE_MS), label = "reset-ink")
            Row(
                Modifier
                    .confirmArea(confirm)
                    .pressable {
                        confirm.press {
                            picked.onChange(picked.default)
                            picked.onSettle()
                        }
                    }
                    .clip(Shapes.capsule)
                    .background(Ink.raised)
                    .border(1.dp, if (isAtDefault && !confirm.isArmed) Ink.borderStrong else resetInk, Shapes.capsule)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StrokeGlyph(Glyphs.RESET, resetInk, 16.dp)
                BasicText(if (confirm.isArmed) "CONFIRM" else "RESET", style = Type.label.copy(color = resetInk))
            }
            Box(Modifier.weight(1f).padding(start = 12.dp)) { LabelReveal(picked.name.uppercase(), Type.label.copy(color = Ink.textBright)) }
        }
    }
}

@Composable
private fun PropertyRow(property: Property, isSelected: Boolean, onSelect: () -> Unit) {
    val accent = LocalAccent.current
    val edge by animateColorAsState(if (isSelected) accent else Ink.borderStrong, tween(Tempo.STATE_MS), label = "row-edge")
    val fill by animateColorAsState(if (isSelected) accent.copy(alpha = 0.12f) else Ink.raised, tween(Tempo.STATE_MS), label = "row-fill")
    val ink = if (isSelected) accent else Ink.textMuted
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.98f, onClick = onSelect)
            .clip(Shapes.box)
            .background(fill)
            .border(if (isSelected) 1.5.dp else 1.dp, edge, Shapes.box)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StrokeGlyph(glyphOf(property.name, property.unit), ink, 18.dp)
        FadingText(property.name, Type.value.copy(color = if (isSelected) Ink.textBright else Ink.textBody), Modifier.weight(1f).padding(horizontal = 10.dp))
        BasicText(property.format(), style = Type.value.copy(color = if (isSelected) accent else Ink.textBright), maxLines = 1)
        if (property.unit.isNotEmpty()) BasicText(property.unit, style = Type.value.copy(fontSize = Type.microLabel.fontSize, color = Ink.textFaint), modifier = Modifier.padding(start = 3.dp), maxLines = 1)
    }
}

// Rows of bare numbers could only be told apart by reading each name; every row leads with a glyph read off its name, or its unit when the name says nothing.
private fun glyphOf(name: String, unit: String): String {
    val lower = name.lowercase()
    return when {
        "shift" in lower -> Glyphs.SHIFT
        "backspace" in lower -> Glyphs.BACKSPACE
        "space" in lower -> Glyphs.SPACE
        "symbol" in lower -> Glyphs.SYMBOLS
        "enter" in lower -> Glyphs.ENTER
        lower == "usb" -> Glyphs.USB
        lower == "hotspot" -> Glyphs.HOTSPOT
        lower == "bluetooth" -> Glyphs.BLUETOOTH
        "focus" in lower -> Glyphs.FOCUS
        lower == "wifi" -> Glyphs.WIFI
        lower == "ethernet" -> Glyphs.ETHERNET
        "mobile" in lower || "network" in lower || "connectivity" in lower -> Glyphs.MOBILE
        lower == "battery" -> Glyphs.BATTERY
        "blur" in lower -> Glyphs.BLUR
        "alpha" in lower || "opacity" in lower || "transparen" in lower -> Glyphs.OPACITY
        "bright" in lower -> Glyphs.BRIGHTNESS
        "strength" in lower -> Glyphs.STRENGTH
        "position" in lower || "offset" in lower -> Glyphs.POSITION
        "height" in lower -> Glyphs.HEIGHT
        "width" in lower -> Glyphs.WIDTH
        "size" in lower || "scale" in lower -> Glyphs.SIZE
        unit == "s" || unit == "ms" || "delay" in lower || "duration" in lower || "stands" in lower -> Glyphs.TIME
        unit == "dp" || unit == "px" -> Glyphs.WIDTH
        else -> Glyphs.GENERAL
    }
}

private fun feelStep(context: android.content.Context, property: Property, before: Int, after: Int) {
    if (before == after) return
    if (after == property.default || after == property.min || after == property.max) Feel.click(context)
    else if (((before - property.min) / property.detent).toInt() != ((after - property.min) / property.detent).toInt()) Feel.tick(context)
}

private fun step(context: android.content.Context, property: Property, direction: Int) {
    val next = property.snap(property.value + property.step * direction)
    feelStep(context, property, property.value, next)
    property.onChange(next)
}

// The track the finger holds grows to this many times its resting thickness, so what is being dragged reads at a glance.
private const val HELD_GROWTH = 2.5f
private val TRACK = 8.dp
private val THUMB = 22.dp
private val THUMB_HELD = 30.dp
private val SLIDER_ROOM = 44.dp

// The value moves by how far the finger travels from where it went down, so a touch alone changes nothing; ticks at each detent and a firmer one at the default and the ends.
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.dragValue(context: android.content.Context, current: () -> Property, travel: () -> Float, along: (Offset) -> Float, onHeld: (Boolean) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val from = current().value
        onHeld(true)
        Feel.click(context)
        do {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            val property = current()
            val moved = (along(change.position) - along(down.position)) / travel() * (property.max - property.min)
            val next = property.snap((from + moved).roundToInt())
            if (next != property.value) {
                feelStep(context, property, property.value, next)
                property.onChange(next)
            }
            change.consume()
        } while (event.changes.any { it.pressed })
        onHeld(false)
        Feel.tick(context)
        current().onSettle()
    }
}

@Composable
private fun PropertySlider(property: Property, modifier: Modifier) {
    val accent = LocalAccent.current
    val context = LocalContext.current
    val current by rememberUpdatedState(property)
    var isHeld by remember { mutableStateOf(false) }
    val share = if (property.max == property.min) 0f else (property.value - property.min).toFloat() / (property.max - property.min)
    val shown by animateFloatAsState(share, if (isHeld) tween(0) else tween(Tempo.STATE_MS, easing = Tempo.backOut), label = "slider-share")
    val track by animateDpAsState(if (isHeld) TRACK * HELD_GROWTH else TRACK, tween(Tempo.STATE_MS, easing = Tempo.backOut), label = "slider-track")
    val thumb by animateDpAsState(if (isHeld) THUMB_HELD else THUMB, tween(Tempo.STATE_MS, easing = Tempo.backOut), label = "slider-thumb")
    Row(modifier.height(SLIDER_ROOM), verticalAlignment = Alignment.CenterVertically) {
        StepButton(Glyphs.MINUS, isEnabled = property.value > property.min, onStep = { step(context, current, -1) }, onSettle = { current.onSettle() })
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 6.dp)
                .pointerInput(Unit) { dragValue(context, { current }, { size.width - thumb.toPx() }, { it.x }) { isHeld = it } }
                .drawBehind {
                    val thickness = track.toPx()
                    val radius = thumb.toPx() / 2f
                    val top = (size.height - thickness) / 2f
                    val centre = radius + (size.width - radius * 2f) * shown.coerceIn(0f, 1f)
                    drawRoundRect(Ink.borderStrong, Offset(0f, top), Size(size.width, thickness), CornerRadius(thickness / 2f))
                    drawRoundRect(accent, Offset(0f, top), Size(centre, thickness), CornerRadius(thickness / 2f))
                    val property = current
                    if (property.max > property.min) {
                        val defaultAt = radius + (size.width - radius * 2f) * (property.default - property.min).toFloat() / (property.max - property.min)
                        drawLine(Ink.textMuted, Offset(defaultAt, top - 6.dp.toPx()), Offset(defaultAt, top - 2.dp.toPx()), 2.dp.toPx())
                    }
                    drawCircle(accent, radius, Offset(centre, size.height / 2f))
                    drawCircle(Ink.raised, radius - 3.dp.toPx(), Offset(centre, size.height / 2f))
                },
        )
        StepButton(Glyphs.PLUS, isEnabled = property.value < property.max, onStep = { step(context, current, 1) }, onSettle = { current.onSettle() })
    }
}

@Composable
private fun PropertyBar(property: Property, modifier: Modifier) {
    val accent = LocalAccent.current
    val context = LocalContext.current
    val current by rememberUpdatedState(property)
    var isHeld by remember { mutableStateOf(false) }
    val share = if (property.max == property.min) 0f else (property.value - property.min).toFloat() / (property.max - property.min)
    val shown by animateFloatAsState(share, if (isHeld) tween(0) else tween(Tempo.STATE_MS, easing = Tempo.backOut), label = "bar-share")
    val track by animateDpAsState(if (isHeld) TRACK * HELD_GROWTH else TRACK, tween(Tempo.STATE_MS, easing = Tempo.backOut), label = "bar-track")
    val thumb by animateDpAsState(if (isHeld) THUMB_HELD else THUMB, tween(Tempo.STATE_MS, easing = Tempo.backOut), label = "bar-thumb")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        StepButton(Glyphs.PLUS, isEnabled = property.value < property.max, onStep = { step(context, current, 1) }, onSettle = { current.onSettle() })
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .pointerInput(Unit) { dragValue(context, { current }, { size.height - thumb.toPx() }, { -it.y }) { isHeld = it } }
                .drawBehind {
                    val width = track.toPx()
                    val radius = thumb.toPx() / 2f
                    val left = (size.width - width) / 2f
                    val centre = size.height - radius - (size.height - radius * 2f) * shown.coerceIn(0f, 1f)
                    drawRoundRect(Ink.borderStrong, Offset(left, 0f), Size(width, size.height), CornerRadius(width / 2f))
                    drawRoundRect(accent, Offset(left, centre), Size(width, size.height - centre), CornerRadius(width / 2f))
                    val property = current
                    if (property.max > property.min) {
                        val defaultShare = (property.default - property.min).toFloat() / (property.max - property.min)
                        val defaultAt = size.height - radius - (size.height - radius * 2f) * defaultShare
                        drawLine(Ink.textMuted, Offset(left - 6.dp.toPx(), defaultAt), Offset(left - 2.dp.toPx(), defaultAt), 2.dp.toPx())
                    }
                    drawCircle(accent, radius, Offset(size.width / 2f, centre))
                    drawCircle(Ink.raised, radius - 3.dp.toPx(), Offset(size.width / 2f, centre))
                },
        )
        StepButton(Glyphs.MINUS, isEnabled = property.value > property.min, onStep = { step(context, current, -1) }, onSettle = { current.onSettle() })
    }
}

// Held, it repeats, quicker the longer it is held, as the arc dial's steppers did.
@Composable
private fun StepButton(glyph: String, isEnabled: Boolean, onStep: () -> Unit, onSettle: () -> Unit) {
    val context = LocalContext.current
    val step by rememberUpdatedState(onStep)
    val settle by rememberUpdatedState(onSettle)
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val ink by animateColorAsState(if (isEnabled) Ink.textBright else Ink.textFaint, tween(Tempo.STATE_MS), label = "step-ink")
    Box(
        Modifier
            .size(40.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    scope.launch { scale.animateTo(0.8f, tween(Tempo.PRESS_MS, easing = Tempo.powerTwoOut)) }
                    Feel.tick(context)
                    step()
                    val repeater = scope.launch {
                        delay(STEP_REPEAT_DELAY)
                        var wait = STEP_REPEAT_FIRST
                        while (true) {
                            step()
                            delay(wait)
                            wait = maxOf(STEP_REPEAT_FASTEST, (wait * 0.85f).toLong())
                        }
                    }
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    repeater.cancel()
                    scope.launch { scale.animateTo(1f, tween(Tempo.RELEASE_MS, easing = Tempo.backOut)) }
                    settle()
                }
            }
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        contentAlignment = Alignment.Center,
    ) { StrokeGlyph(glyph, ink, 20.dp) }
}

// A choice among many as one capsule showing the chosen answer, each answer drawn as it will look; a tap opens the list under it and a pick or a touch elsewhere closes it.
@Composable
fun Dropdown(current: String, options: List<String>, chosen: Int, modifier: Modifier = Modifier, styleOf: (Int) -> TextStyle = { Type.value }, leading: (@Composable (Int, Color) -> Unit)? = null, onChoose: (Int) -> Unit) {
    val accent = LocalAccent.current
    var isOpen by remember { mutableStateOf(false) }
    var headSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val turn by animateFloatAsState(if (isOpen) 180f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 380f), label = "dropdown-arrow")
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(modifier) {
        Row(
            Modifier
                .onSizeChanged { headSize = it }
                .pressable { isOpen = !isOpen }
                .clip(Shapes.capsule)
                .background(Ink.raised)
                .border(1.dp, if (isOpen) accent else Ink.borderStrong, Shapes.capsule)
                .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) Box(Modifier.padding(end = 8.dp)) { leading(chosen, Ink.textBright) }
            FadingText(current, styleOf(chosen).copy(color = Ink.textBright), Modifier.widthIn(max = DROPDOWN_HEAD_WIDEST))
            Box(Modifier.padding(start = 6.dp).graphicsLayer { rotationZ = turn }) { StrokeGlyph(Glyphs.ARROW_DOWN, if (isOpen) accent else Ink.textMuted, 16.dp) }
        }
        if (isOpen) {
            androidx.compose.ui.window.Popup(
                alignment = Alignment.TopEnd,
                offset = androidx.compose.ui.unit.IntOffset(0, headSize.height + with(density) { 6.dp.roundToPx() }),
                onDismissRequest = { isOpen = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = true),
            ) {
                val appear = remember { Animatable(0f) }
                LaunchedEffect(Unit) { appear.animateTo(1f, tween(Tempo.STATE_MS, easing = Tempo.backOut)) }
                val list = androidx.compose.foundation.lazy.rememberLazyListState((chosen - 2).coerceAtLeast(0))
                androidx.compose.foundation.lazy.LazyColumn(
                    Modifier
                        .graphicsLayer {
                            alpha = appear.value.coerceIn(0f, 1f)
                            scaleY = 0.9f + 0.1f * appear.value
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                        }
                        .widthIn(min = with(density) { headSize.width.toDp() }, max = DROPDOWN_WIDEST)
                        .heightIn(max = DROPDOWN_TALLEST)
                        .clip(Shapes.box)
                        .background(Ink.raised)
                        .border(1.dp, Ink.borderStrong, Shapes.box)
                        .padding(6.dp),
                    state = list,
                ) {
                    items(options.size) { index ->
                        val isChosen = index == chosen
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressable(pressedScale = 0.98f) {
                                    isOpen = false
                                    if (index != chosen) onChoose(index)
                                }
                                .clip(Shapes.box)
                                .background(if (isChosen) accent.copy(alpha = 0.16f) else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (leading != null) Box(Modifier.padding(end = 10.dp)) { leading(index, if (isChosen) accent else Ink.textBody) }
                            BasicText(options[index], style = styleOf(index).copy(color = if (isChosen) accent else Ink.textBody), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

private val DROPDOWN_HEAD_WIDEST = 170.dp
private val DROPDOWN_WIDEST = 300.dp
private val DROPDOWN_TALLEST = 380.dp

// Mirrors ColorWheel in VADOS-GALLERY's core/ui/components/ColorWheel.kt, with the brightness the panel's wheel had: hue round it, saturation out from the centre, at the given value.
@Composable
fun ColorWheel(hue: Float, saturation: Float, value: Float, onPick: (Float, Float) -> Unit, diameter: Dp = 208.dp) {
    val currentOnPick by rememberUpdatedState(onPick)
    Box(
        Modifier
            .size(diameter)
            .pointerInput(Unit) {
                val radius = min(size.width, size.height) / 2f
                val centre = Offset(size.width / 2f, size.height / 2f)
                fun pick(at: Offset) {
                    val dx = at.x - centre.x
                    val dy = at.y - centre.y
                    currentOnPick((Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 360f) % 360f, (hypot(dx, dy) / radius).coerceIn(0f, 1f))
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pick(down.position)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.filter { it.pressed }.forEach {
                            pick(it.position)
                            it.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .drawBehind {
                val radius = size.minDimension / 2f
                val centre = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Brush.sweepGradient(List(13) { Color.hsv(it * 30f % 360f, 1f, value) }, centre), radius, centre)
                val grey = Color.hsv(0f, 0f, value)
                drawCircle(Brush.radialGradient(listOf(grey, grey.copy(alpha = 0f)), centre, radius), radius, centre)
                val angle = Math.toRadians(hue.toDouble())
                val at = Offset(centre.x + cos(angle).toFloat() * saturation * radius, centre.y + sin(angle).toFloat() * saturation * radius)
                drawCircle(Color.hsv(hue, saturation, value), 11.dp.toPx(), at)
                drawCircle(Color.White, 11.dp.toPx(), at, style = Stroke(3.dp.toPx()))
            },
    )
}

fun hsvOf(rgb: Int): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(rgb or 0xFF000000.toInt(), it) }
fun rgbOf(hsv: FloatArray): Int = Color.hsv(hsv[0], hsv[1], hsv[2]).toArgb() and 0xFFFFFF
fun hexOf(rgb: Int): String = "#%06X".format(rgb and 0xFFFFFF)
