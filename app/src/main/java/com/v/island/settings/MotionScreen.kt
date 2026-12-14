package com.v.island.settings

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.v.island.Ease
import com.v.island.Knob
import com.v.island.R
import com.v.island.Tuning
import com.v.island.TuningSection
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun MotionScreen(model: SettingsModel) {
    val geometry = remember { Geometry(model.panel.readTuningGeometry()) }
    Tuning.sections.groupBy { it.group }.forEach { (group, sections) ->
        GroupTitle(group)
        sections.forEach { section -> MotionCard(section, Tuning.sections.indexOf(section), geometry) }
    }
}

@Composable
private fun MotionCard(section: TuningSection, sectionIndex: Int, geometry: Geometry) {
    val clock = remember { StageClock() }
    val replay = { clock.start = StageClock.REPLAY }
    SettingsCard(section.title) {
        Stage(section.preview, geometry, clock)
        PropertyEditor(section.knobs.map { knob -> propertyOf(knob, replay) })
        section.eases.forEach { ease ->
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                SettingName(ease.label, Modifier.padding(horizontal = CARD_INSET, vertical = 8.dp))
                EaseStrip(ease.index) {
                    Tuning.choose(ease.key, it)
                    replay()
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 8.dp), contentAlignment = Alignment.Center) {
            SettingsButton("Reset " + section.title) {
                Tuning.reset(sectionIndex)
                replay()
            }
        }
    }
}

private fun propertyOf(knob: Knob, onSettle: () -> Unit): Property {
    val scale = 10.0.pow(knob.decimals).toInt()
    return Property(
        name = knob.label,
        value = (knob.value * scale).roundToInt(),
        default = (knob.default * scale).roundToInt(),
        min = (knob.low * scale).roundToInt(),
        max = (knob.high * scale).roundToInt(),
        scale = scale,
        unit = UNITS.firstOrNull { knob.note.contains("in ${it})") || knob.note.contains("in $it.") || knob.note.contains("in $it;") }.orEmpty(),
        onChange = { Tuning.set(knob.key, it / scale.toFloat()) },
        onSettle = onSettle,
    )
}

private val UNITS = listOf("ms", "dp", "px")

@Composable
private fun EaseStrip(chosen: Int, onChoose: (Int) -> Unit) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = CARD_INSET), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Ease.entries.forEachIndexed { index, ease ->
            val isChosen = index == chosen
            val fill by animateColorAsState(if (isChosen) accent else Ink.raised, tween(Tempo.STATE_MS), label = "ease-fill")
            val ink = if (isChosen) Ink.onAccent else Ink.textBody
            Row(
                Modifier.pressable { onChoose(index) }.clip(Shapes.capsule).background(fill).border(1.dp, if (isChosen) accent else Ink.borderStrong, Shapes.capsule).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(Modifier.size(width = 24.dp, height = 16.dp)) {
                    val curve = Path().apply {
                        moveTo(0f, size.height)
                        cubicTo(ease.x1 * size.width, size.height - ease.y1 * size.height, ease.x2 * size.width, size.height - ease.y2 * size.height, size.width, 0f)
                    }
                    drawPath(curve, ink, style = Stroke(1.8.dp.toPx()))
                }
                BasicText(ease.label.uppercase(), style = Type.navigation.copy(color = ink), maxLines = 1)
            }
        }
    }
}

// Mirrors the 44vh stage the panel drew its previews on.
private const val STAGE_SHARE = 0.44f

@Composable
private fun Stage(preview: String, geometry: Geometry, clock: StageClock) {
    val context = LocalContext.current
    val height = LocalConfiguration.current.screenHeightDp.dp * STAGE_SHARE
    var isVisible by remember { mutableStateOf(false) }
    var moment by remember { mutableLongStateOf(0L) }
    val scene = remember(geometry) {
        Scene(geometry, context.resources.getFont(R.font.space_mono), context.resources.getFont(R.font.turnaround))
    }
    LaunchedEffect(isVisible) {
        while (isVisible) withFrameMillis { moment = it }
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp)
            .height(height)
            .onGloballyPositioned { isVisible = it.boundsInWindow().height > 0f }
            .pointerInput(Unit) {
                detectTapGestures {
                    clock.start = StageClock.REPLAY
                    Feel.click(context)
                }
            },
    ) {
        if (moment == 0L) return@Canvas
        val length = scene.length(preview)
        if (clock.start == StageClock.UNSET) clock.start = moment
        // Tapping waited out the opening still frame, so a replay read as late; a replay starts at the motion itself.
        if (clock.start == StageClock.REPLAY) clock.start = moment - PAUSE.toLong()
        var time = moment - clock.start
        if (time > length) {
            clock.start = moment
            time = 0L
        }
        val scale = (size.height - 2f) / geometry.height
        val left = (size.width - geometry.width * scale) / 2f
        withTransform({
            translate(left, 1f)
            scale(scale, scale, Offset.Zero)
        }) {
            val screen = Path().apply { addRoundRect(RoundRect(0f, 0f, geometry.width, geometry.height, CornerRadius(geometry.screenRadius))) }
            clipPath(screen) { scene.draw(this, preview, time.toFloat()) }
            drawPath(screen, Color(0xFF3A3A3A), style = Stroke(2f / scale))
        }
    }
}

private class StageClock {
    var start = UNSET

    companion object {
        const val UNSET = -1L
        const val REPLAY = Long.MIN_VALUE
    }
}

private const val PAUSE = 600f
private const val HOLD = 1000f

class Geometry(json: JSONObject) {
    val width = json.getDouble("width").toFloat()
    val height = json.getDouble("height").toFloat()
    val mainWidth = json.getDouble("mainWidth").toFloat()
    val mainHeight = json.getDouble("mainHeight").toFloat()
    val mainTop = json.getDouble("mainTop").toFloat()
    val nowWidth = json.getDouble("nowWidth").toFloat()
    val nowHeight = json.getDouble("nowHeight").toFloat()
    val nowOpenWidth = json.getDouble("nowOpenWidth").toFloat()
    val nowOpenHeight = json.getDouble("nowOpenHeight").toFloat()
    val nowOpenRadius = json.getDouble("nowOpenRadius").toFloat()
    val nowBottom = json.getDouble("nowBottom").toFloat()
    val ball = json.getDouble("ball").toFloat()
    val screenRadius = json.getDouble("screenRadius").toFloat()
    val fieldSide = json.getDouble("fieldSide").toFloat()
    val fieldHeight = json.getDouble("fieldHeight").toFloat()
    val fieldTop = json.getDouble("fieldTop").toFloat()
    val columns = json.getInt("columns")
    val rows = json.getInt("rows")
}

private data class Box2(val x: Float, val y: Float, val w: Float, val h: Float) {
    val centre get() = Offset(x + w / 2f, y + h / 2f)
}

private class Cell(val centre: Offset, val size: Float, val lag: Float, val colour: Color)

private class Place(val shift: Offset = Offset.Zero, val scale: Float = 1f, val alpha: Float = 1f)

private fun clamp(value: Float, low: Float = 0f, high: Float = 1f) = value.coerceIn(low, high)
private fun mix(from: Float, to: Float, share: Float) = from + (to - from) * share
private fun mixBox(from: Box2, to: Box2, share: Float) = Box2(mix(from.x, to.x, share), mix(from.y, to.y, share), mix(from.w, to.w, share), mix(from.h, to.h, share))
private fun quad(start: Offset, control: Offset, end: Offset, travel: Float): Offset {
    val rest = 1f - travel
    return Offset(start.x * rest * rest + control.x * 2f * rest * travel + end.x * travel * travel, start.y * rest * rest + control.y * 2f * rest * travel + end.y * travel * travel)
}

// Mirrors Compose's spring as the panel's previews computed it: a unit mass on `stiffness` with `damping` as the ratio, velocity in units per second, so the landing time can be searched for.
private fun springAt(from: Float, to: Float, velocity: Float, damping: Float, stiffness: Float, milliseconds: Float): Float {
    if (milliseconds <= 0f) return from
    val time = milliseconds / 1000f
    val natural = sqrt(stiffness)
    val start = from - to
    val offset = when {
        kotlin.math.abs(damping - 1f) < 1e-4f -> (start + (velocity + natural * start) * time) * exp(-natural * time)
        damping < 1f -> {
            val decay = damping * natural
            val swing = natural * sqrt(1f - damping * damping)
            exp(-decay * time) * (start * cos(swing * time) + (velocity + decay * start) / swing * sin(swing * time))
        }
        else -> {
            val spread = natural * sqrt(damping * damping - 1f)
            val fast = -damping * natural - spread
            val slow = -damping * natural + spread
            val second = (velocity - slow * start) / (fast - slow)
            (start - second) * exp(slow * time) + second * exp(fast * time)
        }
    }
    return to + offset
}

private val lengths = HashMap<Triple<Float, Float, Float>, Float>()

private fun springLength(damping: Float, stiffness: Float, velocity: Float = 0f): Float = lengths.getOrPut(Triple(damping, stiffness, velocity)) {
    var last = 0f
    var milliseconds = 0f
    while (milliseconds <= 6000f) {
        if (kotlin.math.abs(springAt(0f, 1f, velocity, damping, stiffness, milliseconds) - 1f) > 0.002f) last = milliseconds
        milliseconds += 8f
    }
    last + 8f
}

private fun springLanding(damping: Float, stiffness: Float, velocity: Float): Float {
    var milliseconds = 0f
    while (milliseconds <= 6000f) {
        if (springAt(0f, 1f, velocity, damping, stiffness, milliseconds) >= 1f) return milliseconds
        milliseconds += 4f
    }
    return springLength(damping, stiffness, velocity)
}

private fun easeOf(index: Int): (Float) -> Float = { Ease.entries[index].easing.transform(clamp(it)) }
private fun bezier(x1: Float, y1: Float, x2: Float, y2: Float): (Float) -> Float {
    val easing = androidx.compose.animation.core.CubicBezierEasing(x1, y1, x2, y2)
    return { easing.transform(clamp(it)) }
}

// Mirrors Sling.DRAW_EASE, Sling.SHOT_EASE, Curves.split, Curves.bubble and Curves.settle.
private val DRAW_EASE = bezier(0.5f, 0f, 0.75f, 0.2f)
private val SHOT_EASE = bezier(0.3f, 0f, 0.2f, 1f)
private val SPLIT_EASE = bezier(0.2f, 1.7f, 0.35f, 1f)
private val BUBBLE_EASE = bezier(0.2f, 1.7f, 0.35f, 1f)
private val SETTLE_EASE = bezier(0.2f, 1.18f, 0.35f, 1f)

// Mirrors MainBubble.BUMP_RISE, GROWN_WIDTH and the timer panel's height and radius in MainBubble.kt.
private val MERGE_RISE = bezier(0.2f, 0.8f, 0.3f, 1f)
private const val GROWN_WIDTH = 340f
private const val GROWN_HEIGHT = 132f
private const val GROWN_RADIUS = 26f
private const val SECOND_MOD = 44f
private const val FLIGHT = 260f

// Mirrors DOCK_HEIGHT and CORNER in home/NowDock.kt and the dots' room in home/HomeScreen.kt.
private const val DOCK_HEIGHT = 84f
private const val CORNER = 60f
// Mirrors LockCover.kt's CORNER_DP.
private const val COVER_CORNER = 28f
private val ICON_COLOURS = listOf(0xFFF0F0F0, 0xFF4A4A4A, 0xFFF06BB0, 0xFFE8506A, 0xFFF08A70, 0xFFF5D88A, 0xFF5FC48A, 0xFF22A89A, 0xFF3CC8C0, 0xFF9AA8F8, 0xFF7A5AF8, 0xFFFFE2C4).map { Color(it) }

// Mirrors LockFace.kt: CLOCK_LEFT, CLOCK_SIZE, CLOCK_LINE, SECONDS_SHARE, SECONDS_LINE, MINUTES_TUCK, SECONDS_GAP, DATE_INSET, DATE_GAP, LINE_GAP, LINE_SIZE, and its leave of LEAVE_FASTEST over LEAVE_SPAN with CLOCK_LEAVE_STAGGER, LEAVE_STAGGER, LEAVE_CHAR_MILLIS and LEAVE_ROOM_PAST on Curves.settle.
private object Lock {
    const val LEFT = 24f
    const val HOUR = 89.6f
    const val LINE = 0.8f
    const val SECONDS_SHARE = 0.4f
    const val SECONDS_LINE = 0.76f
    const val TUCK = 0.14f
    const val SECONDS_GAP = 10f
    const val DATE_INSET = 4f
    const val DATE_GAP = 2f
    const val LINE_GAP = 8f
    const val DATE = 13.6f
    const val FASTEST = 900f
    const val SPAN = 1788f
    const val FIGURE_STAGGER = 50f
    const val CHARACTER_STAGGER = 18f
    const val CHARACTER_MILLIS = 1500f
    const val PAST = 1.3f
}

private class Scene(private val geometry: Geometry, mono: Typeface, turnaround: Typeface) {
    private val width = geometry.width
    private val height = geometry.height
    private val screen = Box2(0f, 0f, width, height)
    private val main = Box2((width - geometry.mainWidth) / 2f, geometry.mainTop, geometry.mainWidth, geometry.mainHeight)
    private val rest = Box2((width - geometry.nowWidth) / 2f, geometry.nowBottom - geometry.nowHeight, geometry.nowWidth, geometry.nowHeight)
    private val open = Box2((width - geometry.nowOpenWidth) / 2f, geometry.nowBottom - geometry.nowOpenHeight, geometry.nowOpenWidth, geometry.nowOpenHeight)
    private val field = Box2(geometry.fieldSide, geometry.fieldTop, width - geometry.fieldSide * 2f, geometry.fieldHeight)
    private val ball = geometry.ball
    private val grown = Box2((width - GROWN_WIDTH) / 2f, geometry.mainTop, GROWN_WIDTH, GROWN_HEIGHT)
    private val drop = main.h * 0.75f / ball
    private val grid = Box2(16f, 64f, width - 32f, geometry.nowBottom - DOCK_HEIGHT - 48f - 64f)
    private val cells = buildList {
        val cellWidth = grid.w / geometry.columns
        val cellHeight = grid.h / geometry.rows
        for (row in 0 until geometry.rows) for (column in 0 until geometry.columns) {
            val centre = Offset(grid.x + cellWidth * (column + 0.5f), grid.y + cellHeight * (row + 0.42f))
            val lag = hypot(centre.x - (grid.x + grid.w / 2f), centre.y - (grid.y + grid.h / 2f)) / hypot(grid.w / 2f, grid.h / 2f)
            add(Cell(centre, min(cellWidth, cellHeight) * 0.62f, lag, ICON_COLOURS[(row * geometry.columns + column) % ICON_COLOURS.size]))
        }
    }
    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = mono; textSize = Lock.DATE; color = android.graphics.Color.WHITE; setShadowLayer(6f, 0f, 0f, 0x59000000) }
    private val figurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = turnaround; color = android.graphics.Color.WHITE; textAlign = Paint.Align.CENTER; setShadowLayer(6f, 0f, 0f, 0x59000000) }

    private val t = Tuning

    fun length(preview: String): Float = when (preview) {
        "arrive" -> PAUSE + springLanding(t.arriveDamping.value, t.arriveStiffness.value, t.arriveLaunch.value) + 900f + HOLD
        "leave" -> PAUSE + max(300f, t.windUp.value + t.pull.value) + 300f + HOLD
        "grow" -> PAUSE + t.appGrow.value + HOLD
        "retract" -> PAUSE + t.retract.value + HOLD
        "field" -> PAUSE + springLength(t.fieldOpenDamping.value, t.fieldStiffness.value) + HOLD + springLength(t.fieldCloseDamping.value, t.fieldStiffness.value) + 400f
        "resize" -> PAUSE + 2f * max(t.nowResize.value, springLength(t.nowCornerDamping.value, t.nowCornerStiffness.value)) + HOLD + 400f
        "merge" -> PAUSE + FLIGHT + t.mergeDuration.value + HOLD
        "modOpen" -> PAUSE + max(t.openDuration.value, t.openSwellDuration.value) + HOLD
        "modClose" -> PAUSE + t.closeDuration.value + HOLD
        "secondary" -> PAUSE + 2f * (t.secondaryDuration.value + HOLD)
        "launcher" -> PAUSE + 2f *(springLength(t.homeDamping.value, t.homeStiffness.value) + 500f) + 2f * (springLength(t.homeLandDamping.value, t.homeStiffness.value) + 700f) + 400f
        "recede" -> PAUSE + t.recedeDuration.value + HOLD + springLength(t.homeDamping.value, t.homeStiffness.value) + 400f
        "unlock" -> PAUSE + maxOf(t.lockExit.value, Lock.FASTEST, springLength(t.unlockDamping.value, t.unlockStiffness.value), springLength(t.iconDamping.value, t.iconStiffness.value) + t.iconStagger.value) + HOLD
        else -> PAUSE + max(springLength(t.exitDamping.value, t.exitStiffness.value), springLength(t.exitIconDamping.value, t.exitIconStiffness.value) + t.exitIconStagger.value) + HOLD
    }

    fun draw(scope: DrawScope, preview: String, time: Float) = with(scope) {
        when (preview) {
            "arrive" -> arrive(time)
            "leave" -> leave(time)
            "grow" -> grow(time)
            "retract" -> retract(time)
            "field" -> field(time)
            "resize" -> resize(time)
            "merge" -> merge(time)
            "modOpen" -> modOpen(time)
            "modClose" -> modClose(time)
            "secondary" -> secondary(time)
            "launcher" -> launcher(time)
            "recede" -> recede(time)
            "unlock" -> unlock(time)
            else -> exit(time)
        }
    }

    private fun DrawScope.fillRound(box: Box2, radius: Float, color: Color, alpha: Float = 1f) {
        if (box.w <= 0f || box.h <= 0f || alpha <= 0.001f) return
        val corner = min(radius, min(box.w, box.h) / 2f).coerceAtLeast(0f)
        drawRoundRect(color, Offset(box.x, box.y), Size(box.w, box.h), CornerRadius(corner), alpha = clamp(alpha))
    }

    private fun DrawScope.scaledAbout(scale: Float, block: DrawScope.() -> Unit) = withTransform({ scale(scale, scale, Offset(width / 2f, height / 2f)) }, block)

    // The wallpaper is a smooth gradient, so the blur the lock and unlock knobs set changes nothing a preview this small can show; it is left out.
    private fun DrawScope.wallpaper(zoom: Float = 1f) = scaledAbout(zoom) {
        drawRect(
            Brush.linearGradient(0f to Color(0xFF0D1B3E), 0.55f to Color(0xFF5A1F4F), 1f to Color(0xFFE0582A), start = Offset.Zero, end = Offset(width * 0.4f, height)),
            Offset(-width * 0.2f, -height * 0.2f),
            Size(width * 1.4f, height * 1.4f),
        )
    }

    private fun DrawScope.icon(cell: Cell, place: Place, fade: Float = 1f, colour: Color = cell.colour) {
        val size = cell.size * place.scale
        fillRound(Box2(cell.centre.x + place.shift.x - size / 2f, cell.centre.y + place.shift.y - size / 2f, size, size), size * 0.3f, colour, place.alpha * fade)
    }

    private fun DrawScope.icons(fade: Float = 1f, place: (Cell, Int) -> Place = { _, _ -> Place() }) = cells.forEachIndexed { index, cell -> icon(cell, place(cell, index), fade) }

    private fun DrawScope.corners(shown: Float = 1f, fade: Float = 1f) {
        for (side in 0..1) {
            val centre = Offset(if (side == 1) width - 14f - CORNER / 2f else 14f + CORNER / 2f, geometry.nowBottom - geometry.nowHeight / 2f)
            val size = 48f * clamp(shown, 0f, 1.2f)
            if (size < 0.5f) continue
            fillRound(Box2(centre.x - size / 2f, centre.y - size / 2f, size, size), size * 0.3f, Color.White.copy(alpha = 0.16f), fade)
        }
    }

    private fun DrawScope.main(bump: Float = 1f) {
        val w = main.w * bump
        val h = main.h * bump
        val box = Box2(width / 2f - w / 2f, main.y + main.h / 2f - h / 2f, w, h)
        fillRound(box, h / 2f, Color.Black)
        drawRoundRect(Color(0xFF2C2C2C), Offset(box.x, box.y), Size(box.w, box.h), CornerRadius(h / 2f), style = Stroke(1f))
    }

    // Mirrors the Now pill's compact face: the art folds into the leading circle as the pill rolls into a ball.
    private fun DrawScope.now(box: Box2, radius: Float = box.h / 2f, alpha: Float = 1f) {
        if (alpha <= 0.001f || box.w <= 0f || box.h <= 0f) return
        val shown = clamp(alpha)
        val corner = min(radius, min(box.h, box.w) / 2f)
        fillRound(box, corner, Color(0xEB121212), shown)
        drawRoundRect(Color(0xFF2C2C2C), Offset(box.x, box.y), Size(box.w, box.h), CornerRadius(corner), alpha = shown, style = Stroke(1f))
        val unroll = clamp((box.w - box.h) / (geometry.nowWidth - geometry.nowHeight))
        val art = min(box.h, 44f) - 10f * unroll
        val artX = box.x + (box.h - art) / 2f * unroll + (1f - unroll) * (box.w - art) / 2f
        val artY = box.y + (min(box.h, 44f) - art) / 2f + (if (box.h > 60f) 10f else 0f) * unroll
        if (art > 0f) drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFFFF4A12), Color(0xFFFF2D87)), Offset(artX, artY), Offset(artX + art, artY + art)),
            Offset(artX, artY), Size(art, art), CornerRadius(art / 2f * (1f - 0.5f * unroll)), alpha = shown,
        )
        if (unroll > 0.05f) {
            val room = box.w - (artX - box.x) - art - 22f
            val lines = shown * clamp(unroll * 1.4f - 0.4f)
            fillRound(Box2(artX + art + 10f, artY + art * 0.22f, room * 0.7f, art * 0.18f), art * 0.09f, Color(0xFFF0F0F0), lines)
            fillRound(Box2(artX + art + 10f, artY + art * 0.58f, room * 0.45f, art * 0.14f), art * 0.07f, Color(0xFF9A9A9A), lines)
        }
    }

    private fun DrawScope.app(box: Box2, radius: Float, alpha: Float = 1f) {
        if (alpha <= 0.001f || box.w <= 0f || box.h <= 0f) return
        val shown = clamp(alpha)
        clipPath(Path().apply { addRoundRect(RoundRect(box.x, box.y, box.x + box.w, box.y + box.h, CornerRadius(radius))) }) {
            withTransform({
                translate(box.x, box.y)
                scale(box.w / width, box.h / height, Offset.Zero)
            }) {
                drawRect(Color(0xFFE9EDF3), Offset.Zero, Size(width, height), alpha = shown)
                drawRect(Color(0xFFFF4A12), Offset.Zero, Size(width, 96f), alpha = shown)
                val line = Color(0xFFC9D0DA)
                for (row in 0 until 8) {
                    fillRound(Box2(20f, 124f + row * 74f, 52f, 52f), 14f, line, shown)
                    fillRound(Box2(88f, 134f + row * 74f, width * 0.5f, 12f), 6f, line, shown)
                    fillRound(Box2(88f, 156f + row * 74f, width * 0.32f, 10f), 5f, line, shown)
                }
            }
        }
    }

    private fun DrawScope.lockCover(leave: Float) {
        if (leave >= 1f) return
        val bottom = height - (height + COVER_CORNER) * leave
        val shape = Path().apply {
            addRoundRect(RoundRect(0f, -COVER_CORNER, width, bottom, CornerRadius.Zero, CornerRadius.Zero, CornerRadius(COVER_CORNER), CornerRadius(COVER_CORNER)))
        }
        clipPath(shape) {
            withTransform({ translate(0f, bottom - height) }) {
                wallpaper()
                drawRect(Color.Black.copy(alpha = 0.45f), Offset.Zero, Size(width, height))
            }
        }
    }

    private fun DrawScope.lockClock(gone: Float) {
        fun leave(order: Float) = SETTLE_EASE(clamp((gone / Lock.FASTEST * Lock.SPAN - order) / Lock.CHARACTER_MILLIS))
        val top = geometry.mainTop + geometry.mainHeight + Lock.LINE_GAP
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            var x = Lock.LEFT + Lock.DATE_INSET
            val baseline = -(datePaint.fontMetrics.ascent + datePaint.fontMetrics.descent) / 2f
            "Mon 7. Dec".forEachIndexed { index, character ->
                val lift = leave(index * Lock.CHARACTER_STAGGER) * (top + Lock.DATE) * Lock.PAST
                native.drawText(character.toString(), x, top + Lock.DATE / 2f - lift + baseline, datePaint)
                x += datePaint.measureText(character.toString())
            }
            val digitsTop = top + Lock.DATE + Lock.DATE_GAP
            fun figure(text: String, size: Float, line: Float, cellLeft: Float, rowTop: Float, order: Int): Float {
                figurePaint.textSize = size
                val cell = "0123456789".maxOf { figurePaint.measureText(it.toString()) }
                val middle = -(figurePaint.fontMetrics.ascent + figurePaint.fontMetrics.descent) / 2f
                text.forEachIndexed { index, character ->
                    val rowHeight = size * line
                    val lift = leave((order + index) * Lock.FIGURE_STAGGER) * (rowTop + rowHeight) * Lock.PAST
                    native.drawText(character.toString(), cellLeft + cell * (index + 0.5f), rowTop + rowHeight / 2f - lift + middle, figurePaint)
                }
                return cell
            }
            val rowHeight = Lock.HOUR * Lock.LINE
            val tuck = rowHeight * Lock.TUCK
            val cell = figure("12", Lock.HOUR, Lock.LINE, Lock.LEFT, digitsTop, 0)
            figure("45", Lock.HOUR, Lock.LINE, Lock.LEFT, digitsTop + rowHeight - tuck, 2)
            val seconds = Lock.HOUR * Lock.SECONDS_SHARE
            val secondsHeight = seconds * Lock.SECONDS_LINE
            val secondsTop = digitsTop + (rowHeight * 2f - tuck - secondsHeight * 2f) / 2f
            val secondsLeft = Lock.LEFT + cell * 2f + Lock.SECONDS_GAP
            figure("3", seconds, Lock.SECONDS_LINE, secondsLeft, secondsTop, 4)
            figure("0", seconds, Lock.SECONDS_LINE, secondsLeft, secondsTop + secondsHeight, 5)
        }
    }

    private fun DrawScope.home() {
        wallpaper()
        icons()
        corners()
    }

    private fun DrawScope.arrive(time: Float) {
        home()
        main()
        val elapsed = time - PAUSE
        if (elapsed < 0f) return
        val landing = springLanding(t.arriveDamping.value, t.arriveStiffness.value, t.arriveLaunch.value)
        val travel = springAt(0f, 1f, t.arriveLaunch.value, t.arriveDamping.value, t.arriveStiffness.value, elapsed)
        val since = elapsed - landing
        val offset = main.centre - rest.centre
        val control = Offset(rest.centre.x + offset.x * 0.5f - offset.y * 0.18f, rest.centre.y + offset.y * 0.5f + offset.x * 0.18f)
        val centre = quad(main.centre, control, rest.centre, travel)
        val swell = if (since > 0f && since < 280f) 1f + (t.arriveSwell.value - 1f) * sin(PI.toFloat() * since / 280f) * (1f - since / 280f) else 1f
        val unroll = if (since > 0f) springAt(0f, 1f, 0f, 0.62f, 380f, since - 60f) else 0f
        val scale = (if (since > 0f) 1f else drop + (1f - drop) * clamp(travel)) * swell
        val w = mix(ball, rest.w, unroll) * scale
        val h = mix(ball, rest.h, unroll) * scale
        now(Box2(centre.x - w / 2f, centre.y - h / 2f, w, h))
    }

    private fun DrawScope.leave(time: Float) {
        home()
        val elapsed = time - PAUSE
        val pullTime = elapsed - t.windUp.value
        val caught = pullTime - t.pull.value
        main(if (caught > 0f && caught < 260f) 1f + 0.14f * sin(PI.toFloat() * caught / 260f) else 1f)
        if (caught > 0f) return
        val fold = if (elapsed > 0f) SHOT_EASE(elapsed / 300f) else 0f
        val wind = if (elapsed > 0f) DRAW_EASE(elapsed / max(1f, t.windUp.value)) else 0f
        val offset = main.centre - rest.centre
        val reach = hypot(offset.x, offset.y)
        val away = Offset(-offset.x / reach * t.windBack.value, -offset.y / reach * t.windBack.value)
        val pull = if (pullTime > 0f) easeOf(t.pullEase.index)(pullTime / t.pull.value) else 0f
        val bend = Offset(-offset.y * t.leaveBend.value, offset.x * t.leaveBend.value)
        val point = if (pullTime > 0f) quad(away, Offset(away.x + (offset.x - away.x) * 0.5f + bend.x, away.y + (offset.y - away.y) * 0.5f + bend.y), offset, pull) else away * wind
        val squeeze = 1f - 0.1f * wind
        val scale = if (pullTime > 0f) squeeze + (drop - squeeze) * pull else squeeze
        val w = mix(rest.w, ball, fold) * scale
        val h = mix(rest.h, ball, fold) * scale
        now(Box2(rest.centre.x + point.x - w / 2f, rest.centre.y + point.y - h / 2f, w, h))
    }

    private fun DrawScope.grow(time: Float) {
        home()
        main()
        val share = if (time > PAUSE) easeOf(t.appEase.index)((time - PAUSE) / t.appGrow.value) else 0f
        val box = mixBox(rest, screen, share)
        val radius = mix(rest.h / 2f, geometry.screenRadius, share)
        app(box, radius, clamp(share * 3f))
        now(box, radius, 1f - share / t.appFade.value)
    }

    private fun DrawScope.retract(time: Float) {
        home()
        main()
        val elapsed = time - PAUSE
        val fade = if (elapsed > 0f) clamp(elapsed / max(1f, t.retractFade.value)) else 0f
        val share = if (elapsed > 0f) easeOf(t.retractEase.index)(elapsed / t.retract.value) else 0f
        app(screen, geometry.screenRadius, 1f - fade)
        now(mixBox(screen, rest, share), mix(geometry.screenRadius, rest.h / 2f, share), fade)
    }

    private fun DrawScope.field(time: Float) {
        val opening = springLength(t.fieldOpenDamping.value, t.fieldStiffness.value)
        val elapsed = time - PAUSE
        val share = if (elapsed < opening + HOLD) springAt(0f, 1f, 0f, t.fieldOpenDamping.value, t.fieldStiffness.value, elapsed)
        else springAt(1f, 0f, 0f, t.fieldCloseDamping.value, t.fieldStiffness.value, elapsed - opening - HOLD)
        wallpaper()
        icons(fade = 1f - 0.75f * clamp(share))
        corners(1f - clamp(share))
        drawRect(Color.Black.copy(alpha = 0.5f * clamp(share)), Offset.Zero, Size(width, height))
        main()
        val keyboardTop = mix(height, field.y + field.h + 16f, clamp(share))
        drawRect(Color(0xFF1C1C1C), Offset(0f, keyboardTop), Size(width, height - keyboardTop))
        now(mixBox(rest, field, share), mix(rest.h / 2f, 26f, clamp(share)))
    }

    private fun DrawScope.resize(time: Float) {
        val half = max(t.nowResize.value, springLength(t.nowCornerDamping.value, t.nowCornerStiffness.value)) + HOLD
        val elapsed = time - PAUSE
        val isClosing = elapsed > half
        val since = if (isClosing) elapsed - half else elapsed
        val tween = clamp(since / t.nowResize.value)
        val corner = springAt(if (isClosing) 0f else 1f, if (isClosing) 1f else 0f, 0f, t.nowCornerDamping.value, t.nowCornerStiffness.value, since)
        val widthShare = if (isClosing) 1f - SPLIT_EASE(tween) else if (elapsed > 0f) SPLIT_EASE(tween) else 0f
        val heightShare = if (isClosing) 1f - BUBBLE_EASE(tween) else if (elapsed > 0f) BUBBLE_EASE(tween) else 0f
        val radiusShare = if (isClosing) 1f - tween else if (elapsed > 0f) tween else 0f
        wallpaper()
        icons()
        corners(corner)
        main()
        val w = mix(rest.w, open.w, widthShare)
        val h = mix(rest.h, open.h, heightShare)
        now(Box2((width - w) / 2f, geometry.nowBottom - h, w, h), mix(rest.h / 2f, geometry.nowOpenRadius, radiusShare))
    }

    private fun DrawScope.pill(box: Box2, radius: Float = box.h / 2f) {
        fillRound(box, radius, Color.Black)
        drawRoundRect(Color(0xFF2C2C2C), Offset(box.x, box.y), Size(box.w, box.h), CornerRadius(min(radius, min(box.w, box.h) / 2f)), style = Stroke(1f))
    }

    private fun overshoot(knob: Knob) = bezier(0.2f, knob.value, 0.35f, 1f)

    private fun DrawScope.merge(time: Float) {
        home()
        val elapsed = time - PAUSE
        val since = elapsed - FLIGHT
        if (elapsed in 0f..FLIGHT) {
            val centre = rest.centre + (main.centre - rest.centre) * SHOT_EASE(elapsed / FLIGHT)
            now(Box2(centre.x - ball / 2f, centre.y - ball / 2f, ball, ball))
        }
        val step = if (since > 0f) clamp(since / t.mergeDuration.value) else 0f
        val hit = t.mergeHit.value
        val push = when {
            since <= 0f || step >= 1f -> 0f
            step < hit -> MERGE_RISE(step / hit)
            else -> 1f - overshoot(t.mergeRecoil)((step - hit) / (1f - hit))
        }
        val stretch = t.mergeStretch.value * push
        val w = main.w * (1f + stretch)
        val h = main.h * (1f - stretch * t.mergeSquash.value)
        pill(Box2(width / 2f - w / 2f, main.y - t.mergeLift.value * push, w, h))
    }

    private fun DrawScope.grownMain(share: Float, scale: Float = 1f) {
        val w = mix(main.w, grown.w, share) * scale
        val h = mix(main.h, grown.h, share) * scale
        pill(Box2(width / 2f - w / 2f, main.y, w, h), mix(main.h / 2f, GROWN_RADIUS, clamp(share)))
    }

    private fun DrawScope.modOpen(time: Float) {
        home()
        val elapsed = time - PAUSE
        val share = if (elapsed > 0f) overshoot(t.openOvershoot)(elapsed / t.openDuration.value) else 0f
        val step = if (elapsed > 0f) clamp(elapsed / t.openSwellDuration.value) else 1f
        val swell = if (step >= 1f) 0f else if (step < 0.25f) t.openSwell.value * MERGE_RISE(step / 0.25f) else t.openSwell.value * (1f - BUBBLE_EASE((step - 0.25f) / 0.75f))
        grownMain(share, 1f + swell)
    }

    private fun DrawScope.modClose(time: Float) {
        home()
        val elapsed = time - PAUSE
        grownMain(if (elapsed > 0f) 1f - overshoot(t.closeOvershoot)(elapsed / t.closeDuration.value) else 1f)
    }

    private fun DrawScope.secondary(time: Float) {
        home()
        val half = t.secondaryDuration.value + HOLD
        val elapsed = time - PAUSE
        val ease = overshoot(t.secondaryOvershoot)
        val share = when {
            elapsed <= 0f -> 0f
            elapsed < half -> ease(elapsed / t.secondaryDuration.value)
            else -> 1f - ease((elapsed - half) / t.secondaryDuration.value)
        }
        val w = mix(main.w, main.w + SECOND_MOD, share)
        pill(Box2(width / 2f - w / 2f, main.y, w, main.h))
    }

    private fun DrawScope.launcher(time: Float) {
        val settle = springLength(t.homeDamping.value, t.homeStiffness.value) + 500f
        val land = springLength(t.homeLandDamping.value, t.homeStiffness.value) + 700f
        val elapsed = time - PAUSE
        val removed = 1
        val slide = when {
            elapsed > 0f && elapsed < settle -> springAt(0f, 1f, 0f, t.homeDamping.value, t.homeStiffness.value, elapsed)
            elapsed >= settle && elapsed < settle * 2f -> springAt(1f, 0f, 0f, t.homeDamping.value, t.homeStiffness.value, elapsed - settle)
            else -> 0f
        }
        val drawerTime = elapsed - settle * 2f
        val drawer = when {
            drawerTime > 0f && drawerTime < land -> springAt(0f, 1f, 0f, t.homeLandDamping.value, t.homeStiffness.value, drawerTime)
            drawerTime >= land -> springAt(1f, 0f, 0f, t.homeLandDamping.value, t.homeStiffness.value, drawerTime - land)
            else -> 0f
        }
        wallpaper()
        icons { cell, index ->
            when {
                index == removed -> Place(scale = 1f - clamp(slide * 1.6f), alpha = (1f - clamp(slide * 1.6f)) * (1f - clamp(drawer)))
                index < removed -> Place(alpha = 1f - clamp(drawer))
                else -> Place(shift = (cells[index - 1].centre - cell.centre) * slide, alpha = 1f - clamp(drawer))
            }
        }
        corners()
        main()
        now(rest)
        if (drawer > 0.001f) {
            val top = mix(height, 48f, drawer)
            fillRound(Box2(0f, top, width, height), 28f, Color(0x99121212))
            withTransform({ translate(0f, top - 48f) }) {
                cells.forEachIndexed { index, cell -> icon(cell, Place(), colour = ICON_COLOURS[(index + 5) % ICON_COLOURS.size]) }
            }
            for (dot in 0 until 3) {
                val pop = springAt(0f, 1f, 0f, t.homeLandDamping.value, t.homeStiffness.value, drawerTime - dot * 45f)
                val radius = 3f * clamp(pop, 0f, 1.3f) * clamp(drawer * 4f)
                if (radius > 0f) drawCircle(if (dot == 0) Color(0xFFF0F0F0) else Color(0xFF6A6A6A), radius, Offset(width / 2f + (dot - 1) * 14f, geometry.nowBottom - DOCK_HEIGHT - 12f))
            }
        }
    }

    private fun DrawScope.recede(time: Float) {
        val elapsed = time - PAUSE
        val back = elapsed - t.recedeDuration.value - HOLD
        val share = if (back > 0f) springAt(1f, 0f, 0f, t.homeDamping.value, t.homeStiffness.value, back)
        else if (elapsed > 0f) easeOf(t.recedeEase.index)(elapsed / max(1f, t.recedeDuration.value)) else 0f
        wallpaper(1f + 0.1f * t.wallpaperZoom.value * clamp(share))
        scaledAbout(1f - t.recedeShrink.value * share) {
            icons()
            corners()
        }
        main()
        val opened = if (back > 0f) 1f - clamp(back / 160f) else clamp(elapsed / max(1f, t.recedeDuration.value))
        val grow = 0.6f + 0.4f * opened
        app(Box2(width * (1f - grow) / 2f, height * (1f - grow) / 2f, width * grow, height * grow), geometry.screenRadius, opened)
    }

    private fun DrawScope.settling(elapsed: Float, scale: Knob, damping: Knob, stiffness: Knob, fade: Knob, zoom: Knob, iconRise: Knob, iconScale: Knob, iconDamping: Knob, iconStiffness: Knob, iconStagger: Knob) {
        val settle = if (elapsed > 0f) springAt(0f, 1f, 0f, damping.value, stiffness.value, elapsed) else 0f
        wallpaper(1f + 0.1f * zoom.value * clamp(1f - settle))
        val shown = if (elapsed > 0f) clamp(elapsed / max(1f, fade.value)) else 0f
        scaledAbout(scale.value + (1f - scale.value) * settle) {
            icons(fade = shown) { cell, _ ->
                val landed = if (elapsed > 0f) springAt(0f, 1f, 0f, iconDamping.value, iconStiffness.value, elapsed - cell.lag * iconStagger.value) else 0f
                Place(shift = Offset(0f, (1f - landed) * iconRise.value), scale = iconScale.value + (1f - iconScale.value) * landed)
            }
            corners(fade = shown)
        }
        main()
    }

    private fun DrawScope.unlock(time: Float) {
        val elapsed = time - PAUSE
        settling(elapsed, t.unlockScale, t.unlockDamping, t.unlockStiffness, t.unlockFade, t.unlockZoom, t.iconRise, t.iconScale, t.iconDamping, t.iconStiffness, t.iconStagger)
        val exit = if (elapsed > 0f) easeOf(t.lockEase.index)(elapsed / t.lockExit.value) else 0f
        lockCover(exit)
        lockClock(max(0f, elapsed))
        now(rest)
    }

    private fun DrawScope.exit(time: Float) {
        settling(time - PAUSE, t.exitScale, t.exitDamping, t.exitStiffness, t.exitFade, t.exitZoom, t.exitIconRise, t.exitIconScale, t.exitIconDamping, t.exitIconStiffness, t.exitIconStagger)
        now(rest)
    }
}
