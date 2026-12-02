package com.v.island.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.v.island.bubble.Island
import com.v.island.bubble.Media
import com.v.island.bubble.type
import com.v.island.vas.Faces
import com.v.island.vas.Haptic
import com.v.island.vas.Palette
import com.v.island.vas.SquircleShape
import com.v.island.vas.pressable
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

val DOCK_HEIGHT = 84.dp
private val EXPANDED_ROOM = 150.dp
private val PILL_HEIGHT = 48.dp
private val PILL_WIDTH = 188.dp
private val CORNER = 76.dp
private val NOW_PULL = 22.dp
private const val NOW_SHRINK = 0.16f
private const val SLING_BACK = 1.70158f

@Composable
fun NowDock(state: HomeState, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val media = Island.media.takeIf { it != Media.NONE }
    val isExpanded = state.isNowExpanded
    val room by animateDpAsState(if (isExpanded) EXPANDED_ROOM else 0.dp, spring(HomeState.DAMPING, HomeState.STIFFNESS), label = "nowRoom")
    val expanded by animateFloatAsState(if (isExpanded) 1f else 0f, spring(HomeState.DAMPING, HomeState.STIFFNESS), label = "nowExpanded")
    val restCentre = remember { floatArrayOf(0f) }

    Box(
        modifier
            .padding(horizontal = 14.dp)
            .padding(top = 8.dp, bottom = 12.dp)
            .fillMaxWidth()
            .height(DOCK_HEIGHT + room)
            .graphicsLayer {
                val squash = state.nowSquash.value
                translationY = -squash * NOW_PULL.toPx()
                scaleX = 1f - NOW_SHRINK * squash
                scaleY = 1f - NOW_SHRINK * squash
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (1f - state.search.value * 1.6f).coerceIn(0f, 1f) }
                .glass(SquircleShape(30.dp), Palette.panel.copy(alpha = 0.5f))
                .onGloballyPositioned { state.dockBounds = it.boundsInRoot() },
        )
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                isExpanded,
                enter = fadeIn(tween(220, 80)) + expandVertically(spring(HomeState.DAMPING, HomeState.STIFFNESS)),
                exit = fadeOut(tween(120)) + shrinkVertically(spring(HomeState.DAMPING, HomeState.STIFFNESS)),
            ) { ExpandedNow(media) }
            Row(Modifier.fillMaxWidth().height(DOCK_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
                CornerSlot(state, 0) { max(expanded, max(state.drawer.value, state.search.value)) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    NowPill(
                        media,
                        Modifier
                            .onGloballyPositioned { if (state.search.value == 0f) restCentre[0] = it.boundsInRoot().center.y }
                            .graphicsLayer {
                                val pull = state.search.value.coerceIn(0f, 1f)
                                if (pull == 0f) return@graphicsLayer
                                if (Island.isMediaOnMain) {
                                    val sling = pull * pull * ((SLING_BACK + 1f) * pull - SLING_BACK)
                                    translationY = -sling * (restCentre[0] - 20.dp.toPx())
                                    scaleX = 1f - 0.6f * pull
                                    scaleY = 1f - 0.6f * pull
                                    alpha = (1f - (pull - 0.75f) * 4f).coerceIn(0f, 1f)
                                } else {
                                    val eased = pull * pull * (3f - 2f * pull)
                                    translationY = -eased * (restCentre[0] - view.height / 2f)
                                    alpha = 1f - pull
                                }
                            },
                    ) { state.isNowExpanded = !state.isNowExpanded }
                }
                CornerSlot(state, 1) { max(expanded, max(state.drawer.value, state.search.value)) }
            }
        }
    }
}

@Composable
private fun CornerSlot(state: HomeState, column: Int, gone: () -> Float) {
    BoxWithConstraints(
        Modifier
            .width(CORNER)
            .height(DOCK_HEIGHT)
            .graphicsLayer {
                val share = (gone() * 1.5f - column * 0.15f).coerceIn(0f, 1f)
                scaleX = 1f - share
                scaleY = 1f - share
                alpha = 1f - share
            },
    ) {
        val drag = state.drag
        val target = drag?.let { state.target(it) }?.takeIf { it.isDock && it.column == column }
        if (target != null) {
            Box(Modifier.fillMaxSize().padding(10.dp).border(1.dp, Color.White.copy(alpha = 0.35f), SquircleShape(18.dp)))
        }
        state.tiles.firstOrNull { it.cell.isDock && it.cell.column == column }?.let { tile ->
            key(tile.id) {
                (tile as? AppTile)?.let { state.catalog.find(it.key) }?.let { app ->
                    AppIcon(state, app, Payload.Placed(tile), Modifier.fillMaxSize(), hasLabel = false)
                }
            }
        }
    }
}

@Composable
private fun NowPill(media: Media?, modifier: Modifier, onTap: () -> Unit) {
    Row(
        modifier
            .width(PILL_WIDTH)
            .height(PILL_HEIGHT)
            .clip(CircleShape)
            .background(Palette.panelSolid)
            .border(1.dp, Palette.borderStrong, CircleShape)
            .pressable(pressedScale = 0.95f, haptic = Haptic.Expand, onClick = onTap)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (media == null) {
            val now by clockText()
            BasicText(now.first, Modifier.padding(start = 9.dp), style = type(0.95f, Palette.textBright, Faces.mono))
            IconLabel(now.second, Modifier.weight(1f).padding(start = 10.dp, end = 6.dp), type(0.66f, Palette.textMuted, Faces.mono), isCentred = false)
        } else {
            Art(media, 30.dp)
            IconLabel(media.title, Modifier.weight(1f).padding(start = 10.dp, end = 6.dp), type(0.72f, Palette.textBright, Faces.mono), isCentred = false)
            TransportButton(if (media.isPlaying) Transport.Pause else Transport.Play, 30.dp) {
                control(if (media.isPlaying) "pause" else "play")
            }
        }
    }
}

@Composable
private fun ExpandedNow(media: Media?) {
    Row(
        Modifier.fillMaxWidth().height(EXPANDED_ROOM).padding(start = 22.dp, end = 22.dp, top = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (media == null) {
            val now by clockText()
            Column {
                BasicText(now.first, style = type(2.4f, Palette.textBright, Faces.turnaround, lineHeight = 1.1f))
                BasicText(now.second, style = type(0.72f, Palette.textMuted, Faces.mono))
                BasicText("Nothing playing", Modifier.padding(top = 8.dp), style = type(0.66f, Palette.textFaint, Faces.mono))
            }
            return@Row
        }
        Art(media, 96.dp, SquircleShape(22.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            IconLabel(media.title, Modifier.fillMaxWidth(), type(0.95f, Palette.textBright, Faces.mono), isCentred = false)
            IconLabel(media.artist, Modifier.fillMaxWidth().padding(top = 2.dp), type(0.7f, Palette.textMuted, Faces.mono), isCentred = false)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                TransportButton(Transport.Previous, 36.dp) { control("previous") }
                TransportButton(if (media.isPlaying) Transport.Pause else Transport.Play, 44.dp) { control(if (media.isPlaying) "pause" else "play") }
                TransportButton(Transport.Next, 36.dp) { control("next") }
            }
        }
    }
}

@Composable
private fun Art(media: Media, size: Dp, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    val art = media.art
    if (art != null) {
        Image(art, null, Modifier.size(size).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).clip(shape).background(Palette.raised))
    }
}

private enum class Transport { Play, Pause, Next, Previous }

@Composable
private fun TransportButton(kind: Transport, size: Dp, onTap: () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).pressable(pressedScale = 0.88f, haptic = Haptic.Toggle, onClick = onTap), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * 0.38f)) {
            val ink = Palette.textBright
            val width = this.size.width
            val height = this.size.height
            when (kind) {
                Transport.Play -> drawPath(Path().apply { moveTo(width * 0.15f, 0f); lineTo(width, height / 2f); lineTo(width * 0.15f, height); close() }, ink)
                Transport.Pause -> {
                    drawRect(ink, Offset(width * 0.1f, 0f), androidx.compose.ui.geometry.Size(width * 0.28f, height))
                    drawRect(ink, Offset(width * 0.62f, 0f), androidx.compose.ui.geometry.Size(width * 0.28f, height))
                }
                Transport.Next, Transport.Previous -> {
                    val isNext = kind == Transport.Next
                    fun x(share: Float) = if (isNext) width * share else width * (1f - share)
                    drawPath(Path().apply { moveTo(x(0f), 0f); lineTo(x(0.78f), height / 2f); lineTo(x(0f), height); close() }, ink)
                    drawRect(ink, Offset(if (isNext) width * 0.8f else 0f, 0f), androidx.compose.ui.geometry.Size(width * 0.2f, height))
                }
            }
        }
    }
}

@Composable
private fun clockText() = produceState(clockNow()) {
    while (true) {
        delay(1_000L * (60 - (System.currentTimeMillis() / 1000L % 60)))
        value = clockNow()
    }
}

private fun clockNow(): Pair<String, String> {
    val date = Date()
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date) to SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(date)
}

/* The bubble's service may not be running, and then there is no host to pass a media command to; the button does nothing rather than crash the launcher. */
private fun control(action: String) {
    runCatching { Island.actions.mediaControl(action) }
}
