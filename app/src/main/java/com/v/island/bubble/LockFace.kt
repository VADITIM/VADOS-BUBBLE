package com.v.island.bubble

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import com.v.island.vas.Faces
import com.v.island.vas.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LockFace() {
    val bubble = Island.bubble
    val isCovered = Island.isCovered
    val isShown = isCovered && !Island.isStageHidden
    val clock = remember { Animatable(0f) }
    val line = remember { Animatable(0f) }
    var hasMenu by remember { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(isShown) {
        if (!isShown) {
            if (Island.isStageHidden) {
                clock.snapTo(0f)
                line.snapTo(0f)
            } else {
                launch { line.animateTo(0f, tween(LEAVE_MILLIS, easing = Curves.leave)) }
                clock.animateTo(0f, tween(LEAVE_MILLIS, easing = Curves.leave))
            }
            return@LaunchedEffect
        }
        Island.lockSwipe.reset()
        if (Island.dashboard.weather == null) Island.actions.requestWeather()
        launch { clock.animateTo(1f, tween(ENTER_MILLIS, easing = Curves.settle)) }
        delay(LINE_DELAY)
        line.animateTo(1f, tween(ENTER_MILLIS, easing = Curves.settle))
    }

    LaunchedEffect(isShown, Island.unread) {
        if (!isShown || Island.unread <= 0) return@LaunchedEffect
        delay(MENU_DELAY)
        repeat(MENU_ATTEMPTS) {
            if (bubble.size == Size.Notifications) {
                hasMenu = true
                return@LaunchedEffect
            }
            if (bubble.size.isClosed && bubble.mode != Mode.Alert) bubble.openNotifications(isAtThumb = true)
            delay(MENU_RETRY)
        }
    }

    val nowTop = Island.now.lockTop()
    LaunchedEffect(nowTop) { if (Island.isCovered && bubble.size == Size.Notifications) bubble.fitNotifications() }

    LaunchedEffect(isCovered) {
        if (isCovered) return@LaunchedEffect
        if (hasMenu) {
            hasMenu = false
            if (bubble.size == Size.Notifications) bubble.toClosed()
        }
        delay(LIFT_HELD)
        Island.lockSwipe.reset()
    }

    if (clock.value <= 0f && line.value <= 0f) return
    val now = rememberNow(1000)
    val appearance = Island.appearance
    val weather = Island.dashboard.weather
    Row(
        Modifier.fillMaxWidth()
            .offset(y = (appearance.grab + appearance.compactHeight + LINE_GAP).dp)
            .lockLifted(LINE_LIFT)
            .rise(line.value),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val date = SimpleDateFormat("EEE d. MMM", Locale.getDefault()).format(Date(now))
        val style = type(LINE_SIZE, Palette.textBright, Faces.mono, lineHeight = 1f)
        BasicText(date, style = style)
        if (weather != null) {
            BasicText("·", style = style)
            GlyphIcon(
                when (weather.sky) {
                    "clear" -> Glyphs.weatherClear
                    "rain" -> Glyphs.weatherRain
                    else -> Glyphs.weatherCloud
                },
                Palette.textBright,
                Modifier.size(15.dp),
            )
            BasicText(if (weather.condition.isEmpty()) "${weather.celsius.roundToInt()}°" else "${weather.celsius.roundToInt()}° ${weather.condition}", style = style)
        }
    }
    val moment = Date(now)
    val hours = SimpleDateFormat("HH", Locale.getDefault()).format(moment)
    val minutes = SimpleDateFormat("mm", Locale.getDefault()).format(moment)
    val seconds = SimpleDateFormat("ss", Locale.getDefault()).format(moment)
    val timeStyle = type(CLOCK_SIZE, Color.White, appearance.clockFont, weight = FontWeight.Medium, lineHeight = CLOCK_LINE)
    val digitStyle = type(CLOCK_SIZE * SECONDS_SHARE, Color.White, appearance.clockFont, weight = FontWeight.Medium, lineHeight = SECONDS_LINE)
    Row(
        Modifier.offset(x = CLOCK_LEFT.dp, y = CLOCK_TOP.dp).lockLifted(CLOCK_LIFT).rise(clock.value),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            TickText(hours, timeStyle)
            TickText(minutes, timeStyle)
        }
        Column(Modifier.padding(start = SECONDS_GAP.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TickText(seconds.substring(0, 1), digitStyle)
            TickText(seconds.substring(1, 2), digitStyle)
        }
    }
}

@Composable
private fun TickText(text: String, style: TextStyle) {
    Row {
        text.forEachIndexed { index, character ->
            key(index) {
                AnimatedContent(
                    character,
                    transitionSpec = {
                        (slideInVertically(tween(TICK_IN, easing = Curves.settle)) { (it * TICK_TRAVEL).roundToInt() } + fadeIn(tween(TICK_IN))) togetherWith
                            (slideOutVertically(tween(TICK_OUT, easing = Curves.leave)) { -(it * TICK_TRAVEL).roundToInt() } + fadeOut(tween(TICK_OUT))) using
                            SizeTransform(clip = false)
                    },
                    label = "lockTick",
                ) { shown -> BasicText(shown.toString(), style = style) }
            }
        }
    }
}

private fun Modifier.rise(shown: Float): Modifier = this
    .blur((RISE_BLUR * (1f - shown)).coerceAtLeast(0f).dp)
    .graphicsLayer {
        alpha = shown.coerceIn(0f, 1f)
        translationY = RISE * (1f - shown) * density
    }

private const val CLOCK_TOP = 112f
private const val CLOCK_LEFT = 24f
private const val CLOCK_SIZE = 4.6f
private const val CLOCK_LINE = 0.92f
private const val SECONDS_SHARE = 0.4f
private const val SECONDS_LINE = 0.9f
private const val SECONDS_GAP = 10f
private const val TICK_IN = 360
private const val TICK_OUT = 200
private const val TICK_TRAVEL = 0.45f
private const val LINE_GAP = 8f
private const val LINE_SIZE = 0.85f
private const val RISE = 14f
private const val RISE_BLUR = 12f
private const val ENTER_MILLIS = 620
private const val LEAVE_MILLIS = 240
private const val LINE_DELAY = 90L
/* The notifications drop out of Main once the clock has begun to rise, so the two read as one entry rather than one stamp. */
private const val MENU_DELAY = 140L
/* Opening is refused while the last close is still flying home, so a wake straight after a screen-off asks again until it is let through. */
private const val MENU_RETRY = 200L
private const val MENU_ATTEMPTS = 10
/* The elements leave from where the unlock swipe lifted them, so the lift stands until they are gone and is cleared before the menu can be opened again off the bar. */
private const val LIFT_HELD = 600L
private const val CLOCK_LIFT = 0.6f
private const val LINE_LIFT = 0.8f
