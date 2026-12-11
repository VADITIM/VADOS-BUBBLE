package com.v.island.bubble

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.v.island.vas.Durations
import com.v.island.vas.LocalAccent

@Composable
fun IslandStage() {
    val appearance = Island.appearance
    CompositionLocalProvider(LocalAccent provides appearance.accent) {
        val isLandscape = Island.isLandscape
        /* Animations caught by the screen going off froze in the dark and played out on the next wake, so the lock screen woke mid-close instead of entering fresh; the stage is rebuilt at rest each time it is hidden. */
        androidx.compose.runtime.key(Island.stageRound) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { followUnlock() }) {
            BarScrim()
            if (!isLandscape) PanelShield(Island.bubble)
            DashboardScrim(Island.dashboard)
            LiquidLayer(
                Island.liquid,
                fill = { Island.appearance.pillFill },
                melt = { Island.appearance.melt * Island.density },
                hairline = Island.density,
            )
            if (!isLandscape) SatellitesView(Island.bubble)
            DashboardPanel(Island.dashboard)
            /* The lock list reaches the whole screen and stood over the Now pill, so the pill took no taps on the lock screen; on the cover it stands over the list. */
            if (!isLandscape) Box(Modifier.fillMaxSize().zIndex(if (Island.isCovered) 1f else 0f).graphicsLayer { alpha = 1f - Island.wakeDim * Island.WAKE_DIM_ALPHA }) { NowView(Island.now) }
            ClockView(Island.clock)
            StatusView(Island.status)
            if (!isLandscape) {
                SystemPill(Island.bubble)
                ClearButton(Island.bubble)
                MainBubbleView(Island.bubble)
                /* The lock cards were drawn over the clock and wrapped around its figures; they fade out behind it. */
                LockFace()
                LockPills()
                WakeDim()
                NotificationsMenu(Island.bubble)
                UnlockPill()
                AlertCard(Island.bubble)
                NotificationsHoming(Island.bubble)
                TorchView(Island.bubble)
                TorchOffView(Island.bubble)
                DarkAlertView()
                AlertBand(Island.bubble)
            }
            if (Island.isCovered) CoverEscape()
        }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.CoverEscape() {
    Box(
        Modifier.align(androidx.compose.ui.Alignment.BottomStart)
            .size(ESCAPE_SIDE.dp)
            .pointerInput(Unit) { detectTapGestures { Island.onEscape() } },
    )
}

private const val ESCAPE_SIDE = 72f

/* A screen woken by a notification showed the new card as one among the rest; everything but the new card stands under a black veil until the first touch. */
@Composable
private fun WakeDim() {
    if (Island.wakeDim <= 0f || !Island.isCovered) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = Island.wakeDim }.background(Color.Black.copy(alpha = Island.WAKE_DIM_ALPHA)))
}

@Composable
private fun BarScrim() {
    val shown = animateFloatAsState(if (Island.appearance.hasSidePills) 0f else 1f, tween(Durations.GROW), label = "barScrim")
    if (shown.value <= 0f) return
    Box(
        Modifier.fillMaxWidth()
            .height(((maxOf(Island.appearance.grab + Island.appearance.compactHeight, Island.appearance.sideTop + Island.appearance.sideHeight) + BAR_SCRIM_FADE) * BAR_SCRIM_REACH).dp)
            .graphicsLayer { alpha = shown.value }
            .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = BAR_SCRIM_ALPHA), 0.55f to Color.Black.copy(alpha = BAR_SCRIM_ALPHA * 0.6f), 1f to Color.Transparent)),
    )
}

// A white scrim over a light page left white-on-white glyphs unreadable; the scrim is always black and dark enough to carry white ink.
private const val BAR_SCRIM_ALPHA = 0.6f
private const val BAR_SCRIM_FADE = 24f
// The scrim reached too far down the screen; it covers four fifths of the bar's height and fade.
private const val BAR_SCRIM_REACH = 0.8f
