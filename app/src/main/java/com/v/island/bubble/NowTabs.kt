package com.v.island.bubble

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.v.island.vas.Faces
import com.v.island.vas.Palette
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

enum class NowTab { Media, Alarm, Uptime, Moon }

@Composable
fun TabNow(now: NowBubble, tab: NowTab) {
    val vitals = Island.dashboard.vitals
    val clock = rememberNow(60_000L)
    val bright = type(0.74f, Palette.textBright, Faces.mono)
    val muted = type(0.66f, Palette.textMuted, Faces.mono)
    Row(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        key(tab, now.tabGeneration) {
            Box(Modifier.size(18.dp).popIn(TAB_ICON_DELAY), contentAlignment = Alignment.Center) {
                when (tab) {
                    NowTab.Alarm -> GlyphIcon(Glyphs.alarm, ALARM_COLOUR, Modifier.size(17.dp))
                    NowTab.Uptime -> GlyphIcon(Glyphs.uptime, UPTIME_COLOUR, Modifier.size(16.dp))
                    NowTab.Moon -> MoonDisc(moonPhase(clock), Modifier.size(16.dp))
                    NowTab.Media -> Unit
                }
            }
        }
        Row(
            Modifier.weight(1f).graphicsLayer {
                val share = now.metaShown
                alpha = share.coerceIn(0f, 1f)
                translationY = (1f - share) * NowBubble.LEAVE_DROP * density
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (now.areLabelsShown) key(tab, now.tabGeneration, now.labelsGeneration) {
                val (headline, detail) = when (tab) {
                    NowTab.Alarm -> {
                        val alarm = vitals?.alarmMilliseconds?.takeIf { it > clock } ?: -1L
                        if (alarm < 0) "--:--" to "No alarm"
                        else java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(java.util.Date(alarm)) to
                            "in ${spanOf(alarm - clock)} · " + java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(java.util.Date(alarm))
                    }
                    NowTab.Uptime -> (if (vitals == null) "—" else "Up ${spanOf(clock - vitals.bootMilliseconds)}") to
                        (if (vitals == null || vitals.runningApps < 0) "" else "${vitals.runningApps} apps")
                    NowTab.Moon -> {
                        val phase = moonPhase(clock)
                        MOON_NAMES.first { phase < it.first }.second to "${((1.0 - cos(2.0 * Math.PI * phase)) / 2.0 * 100.0).roundToInt()}%"
                    }
                    NowTab.Media -> "" to ""
                }
                ScrambleText(headline, bright, TAB_TEXT_DELAY)
                Box(Modifier.weight(1f)) { ScrambleText(detail, muted, TAB_TEXT_DELAY + TAB_DETAIL_LAG, alignment = Alignment.End) }
            }
        }
    }
}

@Composable
fun TabDots(now: NowBubble, modifier: Modifier) {
    val tabs = now.tabs
    Row(modifier.graphicsLayer { alpha = now.metaShown.coerceIn(0f, 1f) }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
