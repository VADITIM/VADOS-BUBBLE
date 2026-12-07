package com.v.island.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.v.island.Ease
import com.v.island.EaseKnob
import com.v.island.Knob
import com.v.island.Preview
import com.v.island.Tuning
import com.v.island.TuningSection
import com.v.island.bubble.Sling
import com.v.island.bubble.type
import com.v.island.vas.Faces
import com.v.island.vas.Haptic
import com.v.island.vas.Palette
import com.v.island.vas.SquircleShape
import com.v.island.vas.pressable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun TuningPage(state: HomeState) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, spring(HomeState.DAMPING, HomeState.STIFFNESS)) }
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = entrance.value.coerceIn(0f, 1f)
                translationY = (1f - entrance.value) * 60.dp.toPx()
            }
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding(),
    ) {
        Row(Modifier.padding(start = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                "‹",
                Modifier.clip(SquircleShape(18.dp)).pressable(pressedScale = 0.85f) { state.isTuning = false }.padding(horizontal = 14.dp, vertical = 4.dp),
                style = type(1.6f, Palette.textBright, Faces.mono),
            )
            BasicText("Animation tuning", style = type(1.15f, Palette.textBright, Faces.mono))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 10.dp, end = 10.dp, bottom = 40.dp),
        ) {
            Tuning.sections.forEach { SectionCard(it) }
            Box(Modifier.fillMaxWidth().padding(top = 22.dp), contentAlignment = Alignment.Center) {
                BasicText(
                    "Reset",
                    Modifier
                        .clip(SquircleShape(20.dp))
                        .background(Palette.raised)
                        .pressable(pressedScale = 0.92f, haptic = Haptic.Toggle) { Tuning.reset() }
                        .padding(horizontal = 22.dp, vertical = 11.dp),
                    style = type(0.8f, Palette.textBright, Faces.mono),
                )
            }
        }
    }
}

@Composable
private fun SectionCard(section: TuningSection) {
    BasicText(section.title, Modifier.padding(start = 12.dp, top = 20.dp, bottom = 8.dp), style = type(0.68f, Palette.textMuted, Faces.mono))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(26.dp))
            .background(Palette.raised)
            .padding(14.dp),
    ) {
        PreviewCard(section)
        section.knobs.forEach { KnobRow(it) }
        section.eases.forEach { EaseRow(it) }
    }
}

@Composable
private fun KnobRow(knob: Knob) {
    Column(Modifier.padding(top = 16.dp)) {
        BasicText(knob.label, style = type(0.95f, Palette.textBright, Faces.mono))
        BasicText(knob.note, Modifier.padding(top = 2.dp), style = type(0.62f, Palette.textMuted, Faces.mono))
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(knob.text(), Modifier.width(58.dp), style = type(0.8f, Palette.textBright, Faces.mono))
            Track(knob, Modifier.weight(1f).height(32.dp))
        }
    }
}

@Composable
private fun Track(knob: Knob, modifier: Modifier) {
    Canvas(
        modifier.pointerInput(knob) {
            fun setAt(x: Float) {
                knob.value = knob.snap(knob.low + (x / size.width) * (knob.high - knob.low))
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                    change.consume()
                    setAt(change.position.x)
                } ?: return@awaitEachGesture
                horizontalDrag(start.id) {
                    it.consume()
                    setAt(it.position.x)
                }
                Tuning.save(knob)
            }
        },
    ) {
        val share = ((knob.value - knob.low) / (knob.high - knob.low)).coerceIn(0f, 1f)
        val rest = ((knob.default - knob.low) / (knob.high - knob.low)).coerceIn(0f, 1f)
        val line = 6.dp.toPx()
        val middle = size.height / 2f
        val knobRadius = 10.dp.toPx()
        val x = knobRadius + (size.width - knobRadius * 2f) * share
        drawRoundRect(TRACK_REST, Offset(0f, middle - line / 2f), Size(size.width, line), CornerRadius(line / 2f))
        drawRoundRect(TRACK_FILL, Offset(0f, middle - line / 2f), Size(x, line), CornerRadius(line / 2f))
        drawCircle(Palette.textFaint, 2.dp.toPx(), Offset(knobRadius + (size.width - knobRadius * 2f) * rest, middle + 12.dp.toPx()))
        drawCircle(Palette.panelSolid, knobRadius, Offset(x, middle))
        drawCircle(TRACK_FILL, knobRadius - 1.5.dp.toPx(), Offset(x, middle), style = Stroke(3.dp.toPx()))
    }
}

@Composable
private fun EaseRow(knob: EaseKnob) {
    Column(Modifier.padding(top = 16.dp)) {
        BasicText(knob.label, style = type(0.95f, Palette.textBright, Faces.mono))
        BasicText(knob.note, Modifier.padding(top = 2.dp), style = type(0.62f, Palette.textMuted, Faces.mono))
        Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Ease.entries.forEach { ease ->
                val isChosen = ease.ordinal == knob.index
                BasicText(
                    ease.label,
                    Modifier
                        .clip(SquircleShape(16.dp))
                        .background(if (isChosen) Palette.textBright else Palette.sunken)
                        .pressable(pressedScale = 0.92f, haptic = Haptic.Toggle) { Tuning.choose(knob, ease) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    style = type(0.75f, if (isChosen) Palette.panelSolid else Palette.textBright, Faces.mono),
                )
            }
        }
    }
}

private class Demo {
    val travel = mutableFloatStateOf(0f)
    val shape = mutableFloatStateOf(0f)
    val scale = mutableFloatStateOf(1f)
    val shown = mutableFloatStateOf(1f)
    val lag = mutableFloatStateOf(0f)
    val x = mutableFloatStateOf(0f)
    val y = mutableFloatStateOf(0f)
    val laggingX = mutableFloatStateOf(0f)
    val laggingY = mutableFloatStateOf(0f)
}

@Composable
private fun PreviewCard(section: TuningSection) {
    val demo = remember { Demo() }
    val keys = section.knobs.map { it.value } + section.eases.map { it.index.toFloat() } + listOf(Tuning.homeDamping.value, Tuning.homeStiffness.value)
    LaunchedEffect(keys) {
        while (true) play(section.preview, demo)
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(SquircleShape(22.dp))
            .background(Palette.sunkenDeep)
            .border(1.dp, Palette.borderControl, SquircleShape(22.dp)),
    ) {
        val cell = 24.dp.toPx()
        var line = cell
        while (line < size.width) {
            drawLine(GRID, Offset(line, 0f), Offset(line, size.height), 1f)
            line += cell
        }
        line = cell
        while (line < size.height) {
            drawLine(GRID, Offset(0f, line), Offset(size.width, line), 1f)
            line += cell
        }
        when (section.preview) {
            Preview.Arrive, Preview.Leave -> drawFlight(section.preview, demo)
            Preview.Grow, Preview.Retract -> drawMorph(demo)
            Preview.Spring -> {
                val ball = 22.dp.toPx()
                val reach = Offset(size.width - ball * 2f, size.height - ball * 2f)
                drawCircle(LAG, ball * 0.6f, Offset(ball + reach.x * demo.laggingX.floatValue, ball + reach.y * demo.laggingY.floatValue))
                drawCircle(FLIGHT, ball, Offset(ball + reach.x * demo.x.floatValue, ball + reach.y * demo.y.floatValue))
            }
            Preview.Recede -> drawRecede(demo)
        }
    }
}

private fun DrawScope.mainBox() = Rect(Offset(size.width * 0.35f, 14.dp.toPx()), Size(size.width * 0.3f, 22.dp.toPx()))

private fun DrawScope.restBox() = Rect(Offset(size.width * 0.14f, size.height - 66.dp.toPx()), Size(size.width * 0.72f, 50.dp.toPx()))

private fun curve(start: Offset, control: Offset, end: Offset, travel: Float): Offset {
    val rest = 1f - travel
    return start * (rest * rest) + control * (2f * rest * travel) + end * (travel * travel)
}

private fun DrawScope.drawPill(centre: Offset, width: Float, height: Float, color: Color, alpha: Float = 1f) {
    drawRoundRect(color, Offset(centre.x - width / 2f, centre.y - height / 2f), Size(width, height), CornerRadius(height / 2f), alpha = alpha.coerceIn(0f, 1f))
}

private fun DrawScope.drawFlight(preview: Preview, demo: Demo) {
    val main = mainBox()
    val rest = restBox()
    val bump = 1f + 0.12f * demo.lag.floatValue
    drawPill(main.center, main.width * bump, main.height * bump, Palette.borderControl)
    drawRoundRect(Palette.borderStrong, rest.topLeft, rest.size, CornerRadius(rest.height / 2f), style = Stroke(1.dp.toPx()))
    val ball = 22.dp.toPx()
    val offset = rest.center - main.center
    val across = Offset(-offset.y, offset.x)
    val travel = demo.travel.floatValue
    val centre = if (preview == Preview.Arrive) {
        curve(main.center, main.center + offset * 0.5f + across * 0.2f, rest.center, travel)
    } else {
        val away = Offset(0f, Tuning.windBack.value.dp.toPx() * demo.scale.floatValue)
        val start = rest.center + away
        curve(start, start + (main.center - start) * 0.5f + across * Tuning.leaveBend.value, main.center, travel)
    }
    val unroll = demo.shape.floatValue
    val swell = if (preview == Preview.Arrive) demo.scale.floatValue else 1f - 0.1f * demo.scale.floatValue
    val shrink = if (preview == Preview.Leave) 1f - (1f - main.height / ball) * travel else 1f
    drawPill(centre, (ball + (rest.width - ball) * unroll) * swell * shrink, (ball + (rest.height - ball) * unroll) * swell * shrink, FLIGHT, demo.shown.floatValue)
}

private fun DrawScope.drawMorph(demo: Demo) {
    val rest = restBox()
    val screen = Rect(Offset(8.dp.toPx(), 8.dp.toPx()), Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx()))
    val share = demo.travel.floatValue
    val box = Rect(
        rest.left + (screen.left - rest.left) * share,
        rest.top + (screen.top - rest.top) * share,
        rest.right + (screen.right - rest.right) * share,
        rest.bottom + (screen.bottom - rest.bottom) * share,
    )
    val corner = rest.height / 2f + (18.dp.toPx() - rest.height / 2f) * share
    drawRoundRect(APP, box.topLeft, box.size, CornerRadius(corner), alpha = demo.lag.floatValue.coerceIn(0f, 1f))
    drawRoundRect(FLIGHT, box.topLeft, box.size, CornerRadius(corner), alpha = demo.shown.floatValue.coerceIn(0f, 1f))
}

private fun DrawScope.drawRecede(demo: Demo) {
    val phone = Rect(Offset(size.width * 0.32f, 12.dp.toPx()), Size(size.width * 0.36f, size.height - 24.dp.toPx()))
    val recede = demo.travel.floatValue
    val zoom = 1f + 0.12f * Tuning.wallpaperZoom.value * recede
    val wallpaper = Rect(phone.center - Offset(phone.width / 2f * zoom, phone.height / 2f * zoom), Size(phone.width * zoom, phone.height * zoom))
    drawRoundRect(WALLPAPER, wallpaper.topLeft, wallpaper.size, CornerRadius(16.dp.toPx()), alpha = 0.35f)
    drawRoundRect(Palette.borderControl, phone.topLeft, phone.size, CornerRadius(16.dp.toPx()), style = Stroke(1.5.dp.toPx()))
    val scale = 1f - Tuning.recedeShrink.value * recede
    val icon = phone.width / 6f
    val gap = (phone.width - icon * 4f) / 5f
    for (row in 0 until 5) for (column in 0 until 4) {
        val centre = Offset(phone.left + gap + icon / 2f + column * (icon + gap), phone.top + 36.dp.toPx() + row * (icon + gap * 2f))
        val placed = phone.center + (centre - phone.center) * scale
        val side = icon * scale
        drawRoundRect(ICONS[(row * 4 + column) % ICONS.size], placed - Offset(side / 2f, side / 2f), Size(side, side), CornerRadius(side * 0.3f))
    }
}

private suspend fun tweenTo(state: MutableFloatState, from: Float, to: Float, milliseconds: Int, easing: androidx.compose.animation.core.Easing = LinearEasing) {
    animate(from, to, animationSpec = tween(milliseconds.coerceAtLeast(1), easing = easing)) { value, _ -> state.floatValue = value }
}

private suspend fun play(preview: Preview, demo: Demo) = coroutineScope {
    when (preview) {
        Preview.Arrive -> {
            demo.travel.floatValue = 0f
            demo.shape.floatValue = 0f
            demo.scale.floatValue = 1f
            demo.shown.floatValue = 1f
            delay(500)
            var hasLanded = false
            val landing = {
                hasLanded = true
                launch {
                    animate(0f, 1f, animationSpec = tween(280)) { value, _ -> demo.scale.floatValue = 1f + (Tuning.arriveSwell.value - 1f) * sin(PI.toFloat() * value) * (1f - value) }
                }
                launch {
                    delay(60)
                    animate(0f, 1f, animationSpec = spring(0.62f, 380f)) { value, _ -> demo.shape.floatValue = value }
                }
            }
            animate(0f, 1f, Tuning.arriveLaunch.value, spring(Tuning.arriveDamping.value, Tuning.arriveStiffness.value)) { value, _ ->
                demo.travel.floatValue = value
                if (!hasLanded && value >= 1f) landing()
            }
            if (!hasLanded) landing()
            delay(1200)
        }
        Preview.Leave -> {
            demo.travel.floatValue = 0f
            demo.shape.floatValue = 1f
            demo.scale.floatValue = 0f
            demo.shown.floatValue = 1f
            demo.lag.floatValue = 0f
            delay(600)
            launch { tweenTo(demo.shape, 1f, 0f, 300, Sling.SHOT_EASE) }
            tweenTo(demo.scale, 0f, 1f, Tuning.windUp.whole, Sling.DRAW_EASE)
            tweenTo(demo.travel, 0f, 1f, Tuning.pull.whole, Tuning.pullEase.easing)
            demo.shown.floatValue = 0f
            tweenTo(demo.lag, 1f, 0f, 260)
            delay(700)
        }
        Preview.Grow -> {
            demo.travel.floatValue = 0f
            demo.shown.floatValue = 1f
            demo.lag.floatValue = 0f
            delay(700)
            animate(0f, 1f, animationSpec = tween(Tuning.appGrow.whole, easing = Tuning.appEase.easing)) { value, _ ->
                demo.travel.floatValue = value
                demo.lag.floatValue = value
                demo.shown.floatValue = (1f - value / Tuning.appFade.value).coerceIn(0f, 1f)
            }
            delay(900)
            tweenTo(demo.lag, 1f, 0f, 200)
            demo.travel.floatValue = 0f
            tweenTo(demo.shown, 0f, 1f, 200)
        }
        Preview.Retract -> {
            demo.travel.floatValue = 1f
            demo.shown.floatValue = 0f
            demo.lag.floatValue = 1f
            delay(800)
            launch { tweenTo(demo.shown, 0f, 1f, Tuning.retractFade.whole) }
            launch { tweenTo(demo.lag, 1f, 0f, Tuning.retractFade.whole) }
            tweenTo(demo.travel, 1f, 0f, Tuning.retract.whole, Tuning.retractEase.easing)
            delay(900)
            tweenTo(demo.shown, 1f, 0f, 200)
        }
        Preview.Spring -> {
            val corners = listOf(0f to 0f, 1f to 1f, 1f to 0f, 0f to 1f)
            corners.forEach { (x, y) ->
                launch { animate(demo.x.floatValue, x, animationSpec = spring(Tuning.homeDamping.value, Tuning.homeStiffness.value)) { value, _ -> demo.x.floatValue = value } }
                launch { animate(demo.y.floatValue, y, animationSpec = spring(Tuning.homeDamping.value, Tuning.homeStiffness.value)) { value, _ -> demo.y.floatValue = value } }
                launch { animate(demo.laggingX.floatValue, x, animationSpec = spring(Tuning.homeLandDamping.value, Tuning.homeStiffness.value)) { value, _ -> demo.laggingX.floatValue = value } }
                launch { animate(demo.laggingY.floatValue, y, animationSpec = spring(Tuning.homeLandDamping.value, Tuning.homeStiffness.value)) { value, _ -> demo.laggingY.floatValue = value } }
                delay(1100)
            }
        }
        Preview.Recede -> {
            demo.travel.floatValue = 0f
            delay(700)
            tweenTo(demo.travel, 0f, 1f, Tuning.recedeDuration.whole, Tuning.recedeEase.easing)
            delay(700)
            animate(1f, 0f, animationSpec = spring(Tuning.homeDamping.value, Tuning.homeStiffness.value)) { value, _ -> demo.travel.floatValue = value }
        }
    }
}

private val GRID = Color(0x1AFFFFFF)
private val TRACK_FILL = Color(0xFF3A7BFF)
private val TRACK_REST = Color(0xFFFFAFC0)
private val FLIGHT = Color(0xFFFF4A12)
private val LAG = Color(0x803A7BFF)
private val APP = Color(0xFF8ACEF7)
private val WALLPAPER = Color(0xFFFF6A2A)
private val ICONS = listOf(Color(0xFF111111), Color(0xFF4A4A4A), Color(0xFFF0F0F0), Color(0xFFFFE2C4), Color(0xFFF06BB0), Color(0xFFE8506A), Color(0xFFF08A70), Color(0xFFF5D88A), Color(0xFF5FC48A), Color(0xFF22A89A), Color(0xFF3CC8C0), Color(0xFF9AA8F8))
