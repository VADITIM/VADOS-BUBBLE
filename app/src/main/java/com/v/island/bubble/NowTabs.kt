package com.v.island.bubble

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.v.island.vas.Faces
import com.v.island.vas.Palette
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

enum class NowTab { Media, Alarm, Uptime, Moon }

@Composable
fun TabNow(now: NowBubble, tab: NowTab, isExpanded: Boolean) {
    val clock = rememberNow(60_000L)
    val reading = readingOf(tab, Island.dashboard.vitals, clock)
    if (!isExpanded) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            key(tab, now.tabGeneration) {
                Box(Modifier.size(18.dp).popIn(TAB_ICON_DELAY), contentAlignment = Alignment.Center) { TabIcon(tab, clock, 17f) }
            }
            Row(
                Modifier.weight(1f).risen { now.metaShown * Island.lockSwipe.nowFace },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (now.areLabelsShown) key(tab, now.tabGeneration, now.labelsGeneration) {
                    ScrambleText(reading.headline, type(0.74f, Palette.textBright, Faces.mono), TAB_TEXT_DELAY)
                    Box(Modifier.weight(1f)) { ScrambleText(reading.detail, type(0.66f, Palette.textMuted, Faces.mono), TAB_TEXT_DELAY + TAB_DETAIL_LAG, alignment = Alignment.End) }
                }
            }
        }
        return
    }
    val headlineStyle = type(0.88f, Palette.textBright, Faces.mono)
    val captionStyle = type(0.66f, colourOf(tab), Faces.mono, spacing = 0.08f)
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 13.6.dp, top = 13.6.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            key(tab, now.tabGeneration) {
                Box(
                    Modifier.size(44.dp).popIn(TAB_ICON_DELAY).clip(RoundedCornerShape(8.dp)).background(Palette.sunken),
                    contentAlignment = Alignment.Center,
                ) { TabIcon(tab, clock, 24f) }
            }
            Column(Modifier.weight(1f).risen { now.metaShown * Island.lockSwipe.nowFace }) {
                if (now.areLabelsShown) key(tab, now.tabGeneration, now.labelsGeneration) {
                    ScrambleText(reading.headline, headlineStyle, TAB_TEXT_DELAY, Modifier.fillMaxWidth())
                    ScrambleText(reading.caption, captionStyle, TAB_TEXT_DELAY + TAB_DETAIL_LAG, Modifier.fillMaxWidth().padding(top = 3.2.dp))
                } else {
                    BasicText(" ", style = headlineStyle)
                    BasicText(" ", Modifier.padding(top = 3.2.dp), style = captionStyle)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth().padding(start = 17.6.dp, end = 17.6.dp, bottom = 18.dp).risen { now.timelineShown * Island.lockSwipe.nowFace },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            reading.facts.forEachIndexed { index, (label, value) ->
                Column(Modifier.weight(1f)) {
                    BasicText(label.uppercase(), style = type(0.5f, Palette.textMuted, Faces.mono, spacing = 0.08f), maxLines = 1, softWrap = false)
                    if (now.areLabelsShown) key(tab, now.tabGeneration, now.labelsGeneration) {
                        ScrambleText(value, type(0.7f, Palette.textBright, Faces.mono), TAB_TEXT_DELAY + TAB_DETAIL_LAG * (index + 2), Modifier.fillMaxWidth().padding(top = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: NowTab, clock: Long, side: Float) {
    when (tab) {
        NowTab.Alarm -> GlyphIcon(Glyphs.alarm, ALARM_COLOUR, Modifier.size(side.dp))
        NowTab.Uptime -> GlyphIcon(Glyphs.uptime, UPTIME_COLOUR, Modifier.size((side - 1f).dp))
        NowTab.Moon -> MoonDisc(moonPhase(clock), Modifier.size((side - 1f).dp))
        NowTab.Media -> Unit
    }
}

private fun Modifier.risen(shown: () -> Float): Modifier = graphicsLayer {
    val share = shown()
    alpha = share.coerceIn(0f, 1f)
    translationY = (1f - share) * NowBubble.LEAVE_DROP * density
}

private fun colourOf(tab: NowTab): Color = when (tab) {
    NowTab.Alarm -> ALARM_COLOUR
    NowTab.Uptime -> UPTIME_COLOUR
    else -> MOON_COLOUR
}

private class TabReading(val headline: String, val detail: String, val caption: String, val facts: List<Pair<String, String>>)

private fun dayOf(milliseconds: Long, pattern: String): String = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(milliseconds))

private fun readingOf(tab: NowTab, vitals: Vitals?, clock: Long): TabReading = when (tab) {
    NowTab.Alarm -> {
        val alarm = vitals?.alarmMilliseconds?.takeIf { it > clock } ?: -1L
        if (alarm < 0) TabReading("--:--", "No alarm", "NO ALARM SET", listOf("Rings in" to "--", "Day" to "--", "Date" to "--"))
        else TabReading(
            SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(alarm)),
            "in ${spanOf(alarm - clock)} · ${dayOf(alarm, "EEE")}",
            "NEXT ALARM",
            listOf("Rings in" to spanOf(alarm - clock), "Day" to dayOf(alarm, "EEEE"), "Date" to dayOf(alarm, "d MMM")),
        )
    }
    NowTab.Uptime -> {
        if (vitals == null) TabReading("--", "", "UPTIME", listOf("Apps" to "--", "Awake" to "--", "Asleep" to "--"))
        else {
            val elapsed = SystemClock.elapsedRealtime()
            val awake = SystemClock.uptimeMillis()
            val apps = if (vitals.runningApps < 0) "--" else vitals.runningApps.toString()
            TabReading(
                "Up ${spanOf(clock - vitals.bootMilliseconds)}",
                if (vitals.runningApps < 0) "" else "$apps apps",
                "SINCE " + dayOf(vitals.bootMilliseconds, "EEE HH:mm").uppercase(),
                listOf("Apps" to apps, "Awake" to "${(awake * 100.0 / elapsed).roundToInt()}%", "Asleep" to spanOf(elapsed - awake)),
            )
        }
    }
    NowTab.Moon -> {
        val phase = moonPhase(clock)
        val lit = ((1.0 - cos(2.0 * Math.PI * phase)) / 2.0 * 100.0).roundToInt()
        val dayMilliseconds = 86_400_000.0
        val toFull = (((0.5f - phase) + 1f) % 1f) * SYNODIC_DAYS * dayMilliseconds
        val toNew = ((1f - phase) % 1f) * SYNODIC_DAYS * dayMilliseconds
        TabReading(
            MOON_NAMES.first { phase < it.first }.second,
            "$lit%",
            "$lit% LIT",
            listOf(
                "Age" to String.format(Locale.ROOT, "%.1f d", phase * SYNODIC_DAYS),
                "Full" to dayOf(clock + toFull.toLong(), "EEE d MMM"),
                "New" to dayOf(clock + toNew.toLong(), "EEE d MMM"),
            ),
        )
    }
    NowTab.Media -> TabReading("", "", "", emptyList())
}

@Composable
fun TabDots(now: NowBubble, modifier: Modifier) {
    val tabs = now.tabs
    Row(modifier.graphicsLayer { alpha = (now.metaShown * Island.lockSwipe.nowFace).coerceIn(0f, 1f) }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        tabs.forEach { each ->
            Box(Modifier.size(3.dp).graphicsLayer { alpha = if (each == now.shownTab) 0.9f else 0.25f }.background(Color.White, CircleShape))
        }
    }
}

@Composable
private fun MoonDisc(phase: Float, modifier: Modifier) {
    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val centre = Offset(size.width / 2f, size.height / 2f)
        drawCircle(MOON_COLOUR.copy(alpha = 0.16f), radius, centre)
        val terminator = cos(2.0 * Math.PI * phase).toFloat()
        val isWaxing = phase < 0.5f
        val lit = Path().apply {
            arcTo(Rect(centre, radius), -90f, if (isWaxing) 180f else -180f, true)
            arcTo(Rect(centre.x - radius * abs(terminator), centre.y - radius, centre.x + radius * abs(terminator), centre.y + radius), 90f, if (isWaxing == terminator > 0f) -180f else 180f, false)
            close()
        }
        drawPath(lit, MOON_COLOUR)
    }
}

private fun moonPhase(milliseconds: Long): Float =
    ((((milliseconds - NEW_MOON_MILLISECONDS) / 86_400_000.0) % SYNODIC_DAYS + SYNODIC_DAYS) % SYNODIC_DAYS / SYNODIC_DAYS).toFloat()

private fun spanOf(milliseconds: Long): String {
    val minutes = (milliseconds / 60_000L).coerceAtLeast(0L)
    val days = minutes / 1440
    val hours = minutes / 60 % 24
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes % 60}m"
        else -> "${minutes % 60}m"
    }
}

private val ALARM_COLOUR = Color(0xFFFFB300)
private val UPTIME_COLOUR = Color(0xFF5BC8FD)
private val MOON_COLOUR = Color(0xFFEDE6D6)
private const val TAB_ICON_DELAY = 120
private const val TAB_TEXT_DELAY = 90
private const val TAB_DETAIL_LAG = 80
private const val NEW_MOON_MILLISECONDS = 947_182_440_000L
private const val SYNODIC_DAYS = 29.530588853
private val MOON_NAMES = listOf(
    0.0339f to "New moon", 0.216f to "Waxing crescent", 0.284f to "First quarter", 0.466f to "Waxing gibbous",
    0.534f to "Full moon", 0.716f to "Waning gibbous", 0.784f to "Last quarter", 0.966f to "Waning crescent", 1.01f to "New moon",
)

@Composable
fun RemoveNow(now: NowBubble) {
    val over by androidx.compose.animation.core.animateFloatAsState(if (now.isOverRemove) 1f else 0f, androidx.compose.animation.core.tween(160), label = "removeOver")
    val colour = androidx.compose.ui.graphics.lerp(Palette.danger, Palette.dangerHard, over)
    Row(
        Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1f + REMOVE_SWELL * over
            scaleY = 1f + REMOVE_SWELL * over
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Canvas(Modifier.size(12.dp)) {
            val stroke = 1.8.dp.toPx()
            drawLine(colour, Offset.Zero, Offset(size.width, size.height), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(colour, Offset(size.width, 0f), Offset(0f, size.height), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
        }
        BasicText("Remove", style = type(0.8f, colour, Faces.mono))
    }
}

private const val REMOVE_SWELL = 0.08f
