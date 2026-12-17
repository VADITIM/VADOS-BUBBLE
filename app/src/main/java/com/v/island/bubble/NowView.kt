package com.v.island.bubble

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import com.v.island.vas.Durations
import com.v.island.vas.Faces
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun NowView(now: NowBubble) {
    val isCovered = Island.isCovered
    val isWanted = now.isWanted
    /* A pill that landed in Main while it was still wanted (unlocking onto home, a quick return to home) stayed in Main, because nothing settled it again once it was idle. */
    LaunchedEffect(isWanted, now.phase == NowPhase.Idle) { now.settle() }
    val isMenuOpen = Island.bubble.size == com.v.island.bubble.Size.Notifications && !isCovered
    LaunchedEffect(isMenuOpen) { if (isMenuOpen) now.enterMenu() else now.leaveMenu() }

    var held by remember { mutableStateOf<Media?>(null) }
    Island.media?.let { held = it }
    val media = held
    val skip = remember { PlayerSwipe() }
    val scope = rememberCoroutineScope()

    /* A flight is aimed at the rest box it was launched against, so easing that box at the same time slid the drop off Main: only a bubble standing still grows. */
    val isStanding = now.phase == NowPhase.Rest
    val width = animateFloatAsState(now.restWidth, if (isStanding) tween(NowBubble.GROW, easing = Curves.split) else snap<Float>(), label = "nowWidth")
    val height = animateFloatAsState(now.restHeight, if (isStanding) tween(NowBubble.GROW, easing = Curves.bubble) else snap<Float>(), label = "nowHeight")
    val radius = animateFloatAsState(now.restRadius, if (isStanding) tween(NowBubble.GROW) else snap<Float>(), label = "nowRadius")
    val bottom = animateFloatAsState(now.restBottom, if (isStanding && !now.isSnappingBack) tween(NowBubble.GROW, easing = if (now.isInMenu) Curves.bubble else Curves.grow) else snap<Float>(), label = "nowBottom")
    val press = animateFloatAsState(if (now.isPressing) 1.03f else 1f, tween(320, easing = Curves.split), label = "nowPress")
    val pulled = animateFloatAsState(if (now.isInPanel) Island.dashboard.pulledDown else 0f, spring(dampingRatio = 0.8f, stiffness = 400f), label = "nowPulled")
    /* The unlock swipe lifted and faded the pill with the clock, so it read as leaving rather than as a sling being drawn; the pull draws it back and the flight home takes it over from there. */
    val swipe = Island.lockSwipe
    val veil = animateFloatAsState(if (now.isOnHome && now.home?.isVeiled == true) 0f else 1f, tween(VEIL_FADE, easing = Curves.split), label = "nowVeil")
    fun homeShown(): Float = (1f - (now.homeShare - HOME_BODY_FADE) / (1f - HOME_BODY_FADE)).coerceIn(0f, 1f) * veil.value
    fun faceShown(): Float = (1f - maxOf(now.homeShare, now.appShare) / HOME_FACE_GONE).coerceIn(0f, 1f)

    /* The proxy stood at the rest box for the whole flight out of Main while followNow ignored every touch until Rest, so a home pull begun there never reached the launcher. */
    val isTouchable = now.phase == NowPhase.Rest && (Island.media != null || now.hasTabs) && !(isCovered && Island.lockFocus.isFocused) &&
        now.homeShare == 0f && now.appShare == 0f && !(now.isOnHome && now.home?.isVeiled == true) && !now.isLentToSheet && now.sheetFace == 1f
    SideEffect {
        if (isTouchable) Island.regions[Region.Now] = now.rest() else Island.regions.remove(Region.Now)
    }
    if (!now.isShowing || media == null && !now.isTabFace && !now.isRemoveFace && !now.isNoticeFace) {
        SideEffect { now.frameRect = Rect.Zero }
        return
    }
    if (media != null) skip.FollowTrack(media, isCarrying = true)

    /* The pill folded into a ball around its own centre and flew from there, so the icon slid off the drop and the face never led the flight; the shape now folds into and moves with the face's leading glyph. */
    fun restingFrame(): NowFrame {
        val wide = width.value
        val tall = height.value
        val share = now.ballShare
        val scale = now.poseScale * press.value * swipe.nowScale
        val draw = swipe.nowDraw
        /* A swap's centred fold took the middle of the size the pill was heading to, so a notice closing mid-squeeze threw the narrowing pill sideways by half the width it was losing; it folds to the middle of the box it is drawn in. */
        val anchor = if (now.isFoldCentred) Offset(wide / 2f, tall / 2f) else now.anchor
        val half = NowBubble.BALL / 2f
        val anchorX = Island.screenWidth / 2f + now.restShift - wide / 2f + anchor.x + now.poseX + draw.x
        val anchorY = bottom.value + pulled.value - tall + anchor.y + now.poseY + draw.y
        val left = -anchor.x + (anchor.x - half) * share
        val top = -anchor.y + (anchor.y - half) * share
        val right = wide - anchor.x + (half - wide + anchor.x) * share
        val lower = tall - anchor.y + (half - tall + anchor.y) * share
        val corner = radius.value + (half - radius.value) * maxOf(share, swipe.nowFold)
        /* The pull folded the pill toward its leading glyph, so it slid left whichever way it was drawn; the share already held the pull's fold, so the centred fold never ran, and now only the flight's fold leads with the glyph. */
        val fold = swipe.nowFold
        if (fold > share) {
            val centreX = anchorX - anchor.x + wide / 2f
            val centreY = anchorY - anchor.y + tall / 2f
            val halfWide = (wide / 2f + (half - wide / 2f) * fold) * scale
            val halfTall = (tall / 2f + (half - tall / 2f) * fold) * scale
            return NowFrame(Rect(centreX - halfWide, centreY - halfTall, centreX + halfWide, centreY + halfTall), corner.coerceAtLeast(0f) * scale, Offset(anchorX, anchorY), scale, Offset(centreX, centreY))
        }
        return NowFrame(
            Rect(anchorX + left * scale, anchorY + top * scale, anchorX + right * scale, anchorY + lower * scale),
            corner.coerceAtLeast(0f) * scale, Offset(anchorX, anchorY), scale, Offset(anchorX, anchorY),
        )
    }

    fun frame(): NowFrame {
        val base = restingFrame()
        val app = now.appShare
        if (app != 0f) {
            val box = now.appMorph(app)
            val moved = box.topLeft - base.rect.topLeft
            return NowFrame(box, now.appMorphCorner(app), base.anchor + moved, base.scale, base.art + moved)
        }
        val share = now.homeShare
        if (share == 0f) return base
        val box = now.homeMorph(share)
        val moved = box.topLeft - base.rect.topLeft
        return NowFrame(box, now.homeMorphCorner(share), base.anchor + moved, base.scale, base.art + moved)
    }

    /* The liquid fades a blob by shrinking it from its outline, so the pill leaving search seemed to blur open from its centre; while it is the search field it draws a plain body that fades as a whole. */
    Blob(Island.liquid) {
        val frame = frame()
        val rect = frame.rect
        val density = Island.density
        BlobShape(Rect(rect.left * density, rect.top * density, rect.right * density, rect.bottom * density), frame.corner * density, Palette.border, if (now.homeShare > 0f || now.appShare != 0f || now.isLentToSheet) 0f else now.opacity * homeShown())
    }

    Box(
        Modifier
            .offset {
                val rect = frame().rect
                /* The lock cards cut their notch at the pill's resting box, so an expanding or lifted pill ran over them; they follow the box it is drawn in. */
                now.frameRect = rect
                now.standingTop = bottom.value - height.value
                IntOffset((rect.left * Island.density).roundToInt(), (rect.top * Island.density).roundToInt())
            }
            .layoutAt { frame().rect }
            .graphicsLayer {
                alpha = if (now.isLentToSheet) 0f else now.opacity * homeShown() * now.appShown
                clip = true
                shape = RoundedCornerShape(frame().corner.dp)
            }
            .drawBehind {
                val frame = frame()
                val shown = if (now.homeShare > 0f || now.appShare != 0f) 1f else now.bodyShown(frame.rect)
                if (shown <= 0f) return@drawBehind
                val fill = Island.appearance.pillFill
                drawRect(fill.copy(alpha = fill.alpha * shown))
                val hairline = Island.density
                drawRoundRect(
                    Palette.border.copy(alpha = Palette.border.alpha * shown),
                    Offset(hairline / 2f, hairline / 2f), Size(size.width - hairline, size.height - hairline),
                    CornerRadius(frame.corner * Island.density), style = Stroke(hairline),
                )
            }
            /* The pill stands over the cards on the cover and took every touch on its box even while it ignored them, so a card held over it for the fingerprint could not be tapped; it only takes touches while it answers them. */
            .then(if (isCovered && Island.lockFocus.isFocused) Modifier else Modifier.pointerInput(now, skip) { followNow(now, skip, scope) }),
    ) {
        /* Reading the growing size in composition recomposed the whole face every frame of an expand, which is what stuttered; the size is read at layout only. */
        Box(Modifier.layout { measurable, constraints ->
            val density = Island.density
            val placeable = measurable.measure(Constraints.fixed((width.value * density).roundToInt(), (height.value * density).roundToInt()))
            layout(constraints.maxWidth, constraints.maxHeight) {
                val frame = frame()
                /* The face folded about the middle of the size the pill was heading to while the body folded about the size it was drawn at, so a notice closing mid-squeeze jumped the face by half the size it lost; both fold about the drawn box. */
                val anchor = if (now.isFoldCentred) Offset(width.value / 2f, height.value / 2f) else now.anchor
                placeable.placeWithLayer(
                    ((frame.anchor.x - anchor.x) * density).roundToInt() - (frame.rect.left * density).roundToInt(),
                    ((frame.anchor.y - anchor.y) * density).roundToInt() - (frame.rect.top * density).roundToInt(),
                ) {
                    scaleX = frame.scale
                    scaleY = frame.scale
                    transformOrigin = TransformOrigin(anchor.x / width.value, anchor.y / height.value)
                }
            }
        }) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationX = now.tabShift * density
                alpha = now.tabShown.coerceIn(0f, 1f) * faceShown() * now.sheetFace
                val scale = TAB_FACE_SCALE + (1f - TAB_FACE_SCALE) * now.tabShown
                scaleX = scale
                scaleY = scale
                rotationY = now.tabShift * TAB_FACE_TURN
                cameraDistance = 12f * density
            }) {
                val notice = now.notice
                when {
                    notice != null && now.isNoticeFace -> NoticeFace(notice)
                    now.isRemoveFace -> RemoveNow(now)
                    now.isTabFace || media == null -> TabNow(now, now.shownTab, isExpanded = !now.isCompact)
                    now.isCompact -> CompactNow(now, media, skip)
                    else -> RestNow(now, media, skip)
                }
            }
        }
        SkipArrow(skip, Modifier.align(if (skip.arrowSide > 0) Alignment.CenterStart else Alignment.CenterEnd))
        val markRoom = (now.restHeight - MARK_MARGIN).dp
        PlayPauseMark(skip, Modifier.align(Alignment.Center).sizeIn(maxWidth = markRoom, maxHeight = markRoom))
        /* The face's art tile faded out while a second artwork faded in as the ball, so the pull, the pop-in and the snap-back crossfaded two icons; one artwork travels from the face's slot to the ball's centre and rounds into it, and the tile stands aside while it does. */
        val isTravelling by remember(now) { androidx.compose.runtime.derivedStateOf { artTravel(now) > 0f } }
        if (isTravelling && media?.art != null && !now.isTabFace) {
            Image(
                media.art, null,
                Modifier.layout { measurable, constraints ->
                    val density = Island.density
                    val side = (NowBubble.BALL * density).roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(side, side))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val frame = frame()
                        val travel = artTravel(now)
                        val slot = frame.anchor + (artSlot(now) - now.anchor) * frame.scale
                        val centre = slot + (frame.art - slot) * travel
                        placeable.placeWithLayer(
                            ((centre.x - NowBubble.BALL / 2f) * density).roundToInt() - (frame.rect.left * density).roundToInt(),
                            ((centre.y - NowBubble.BALL / 2f) * density).roundToInt() - (frame.rect.top * density).roundToInt(),
                        ) {
                            val tile = artTile(now)
                            val shown = tile + (NowBubble.BALL - tile) * travel
                            val corner = ART_CORNER + (shown / 2f - ART_CORNER) * travel
                            scaleX = frame.scale * shown / NowBubble.BALL
                            scaleY = scaleX
                            clip = true
                            shape = RoundedCornerShape((corner * NowBubble.BALL / shown).dp)
                        }
                    }
                },
                contentScale = ContentScale.Crop,
            )
        }
    }
    if (now.isCompact && !now.isTabFace && !now.isNoticeFace && media != null) EdgeWave(now, media, { if (now.isLentToSheet) 0f else now.opacity * faceShown() * homeShown() * now.sheetFace }) { frame().rect }
    if (now.isTabbed) TabDots(now, Modifier.graphicsLayer { alpha = faceShown() * homeShown() }.layout { measurable, constraints ->
        val placeable = measurable.measure(Constraints())
        layout(constraints.maxWidth, constraints.maxHeight) {
            val rect = frame().rect
            placeable.place((rect.center.x * Island.density).roundToInt() - placeable.width / 2, ((rect.bottom + TAB_DOTS_GAP) * Island.density).roundToInt())
        }
    })
}

private const val WAVE_TALL = 28f
private const val WAVE_SCRUB_TALL = 52f
private const val TAB_DOTS_GAP = 7f

private const val VEIL_FADE = 200

/* Mirrors the launcher's pull: the face is gone by HOME_FACE_GONE of it, and the body fades from HOME_BODY_FADE as the search field it has become takes over. */
private const val HOME_FACE_GONE = 0.4f

private const val HOME_BODY_FADE = 0.7f

private class NowFrame(val rect: Rect, val corner: Float, val anchor: Offset, val scale: Float, val art: Offset)

private fun pullArtShare(): Float = (Island.lockSwipe.nowFold / LockSwipe.NOW_FOLD).coerceIn(0f, 1f)

private const val ART_GONE = 0.6f

private fun artTravel(now: NowBubble): Float {
    val ball = ((now.ballShare - ART_GONE) / (1f - ART_GONE)).coerceIn(0f, 1f)
    return maxOf(ball, pullArtShare(), now.artTravel, if (now.isArtHeld) 1f else 0f)
}

/* Mirrors the Art tiles in CompactNow and RestNow: their side, their corner and their centre in the face. */
private const val COMPACT_ART_SIDE = 26f

private const val OPEN_ART_SIDE = 44f

private const val ART_CORNER = 8f

private fun artTile(now: NowBubble): Float = if (now.isCompact) COMPACT_ART_SIDE else OPEN_ART_SIDE

private fun artSlot(now: NowBubble): Offset =
    if (now.isCompact) Offset(NowBubble.COMPACT_ART_CENTRE, NowBubble.COMPACT_HEIGHT / 2f) else Offset(NowBubble.ART_CENTRE, NowBubble.ART_CENTRE)

private const val TAB_FACE_SCALE = 0.82f

private const val TAB_FACE_TURN = -0.35f

private const val MARK_MARGIN = 8f

private fun Modifier.layoutAt(rect: () -> Rect): Modifier = this.then(
    Modifier.layout { measurable, _ ->
        val box = rect()
        val density = Island.density
        val wide = (box.width * density).roundToInt().coerceAtLeast(1)
        val tall = (box.height * density).roundToInt().coerceAtLeast(1)
        val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(wide, tall))
        layout(wide, tall) { placeable.place(0, 0) }
    },
)

private fun Modifier.sprig(shown: () -> Float): Modifier = graphicsLayer {
    val share = shown()
    alpha = share.coerceIn(0f, 1f)
    translationY = (1f - share) * NowBubble.LEAVE_DROP * density
    val scale = 0.94f + 0.06f * share
    scaleX = scale
    scaleY = scale
}

/* The play-pause pull sank only the artwork while the title, artist and times stood still; they sink with it, and the wave and skip buttons stay. */
private fun Modifier.sunk(skip: PlayerSwipe): Modifier = graphicsLayer { translationY = skip.sink.value * density }

@Composable
private fun Art(now: NowBubble, media: Media, skip: PlayerSwipe, modifier: Modifier, corner: Float) {
    Box(
        modifier.graphicsLayer {
            translationX = skip.artShift() * density
            alpha = if (media.art != null && artTravel(now) > 0f) 0f else 1f - pullArtShare()
        }.clip(RoundedCornerShape(corner.dp)).background(Palette.sunken),
    ) {
        (skip.heldArt ?: media.art)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
private fun Labels(now: NowBubble, media: Media, titleSize: Float, artistSize: Float, artistGap: Float) {
    val titleStyle = type(titleSize, Palette.textBright, Faces.mono)
    val artistStyle = type(artistSize, media.accent, Faces.mono, spacing = 0.08f)
    Column(Modifier.fillMaxWidth()) {
        if (now.areLabelsShown) {
            /* Expanding the pill rebuilt the title and typed it in again although the small pill was already showing it; the title stands at once and only a new track types over it, while the artist still types in. */
            key(now.labelsGeneration) { ScrambleText(media.title, titleStyle, 0, Modifier.fillMaxWidth(), Alignment.Start, isSettledAtFirst = true) }
            key(now.labelsGeneration, media.title, media.artist) {
                ScrambleText(media.artist.uppercase(), artistStyle, 120, Modifier.fillMaxWidth().padding(top = artistGap.dp), Alignment.Start)
            }
        } else {
            BasicText(" ", style = titleStyle)
            BasicText(" ", Modifier.padding(top = artistGap.dp), style = artistStyle)
        }
    }
}

@Composable
private fun CompactNow(now: NowBubble, media: Media, skip: PlayerSwipe) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 14.4.dp).sunk(skip),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Art(now, media, skip, Modifier.size(COMPACT_ART_SIDE.dp), ART_CORNER)
        Box(Modifier.weight(1f).sprig { now.metaShown * Island.lockSwipe.nowFace }) {
            if (now.areLabelsShown) key(now.labelsGeneration, media.title) {
                ScrambleText(media.title, type(0.74f, Palette.textBright, Faces.mono), 0, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun EdgeWave(now: NowBubble, media: Media, fade: () -> Float, rect: () -> Rect) {
    rememberNow(500)
    val position = media.position + if (media.isPlaying) android.os.SystemClock.elapsedRealtime() - media.receivedAt else 0L
    val ratio = if (media.duration > 0) (position.toFloat() / media.duration).coerceIn(0f, 1f) else 0f
    Wave(
        media, WAVE_BARS, ratio = { ratio },
        modifier = Modifier
            .layout { measurable, constraints ->
                val box = rect()
                val density = Island.density
                val inset = NowBubble.COMPACT_RADIUS * box.height / NowBubble.COMPACT_HEIGHT
                val wide = ((box.width - inset * 2f) * density).roundToInt().coerceAtLeast(0)
                val tall = (EDGE_WAVE_HEIGHT * density).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(wide, tall))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(((box.left + inset) * density).roundToInt(), (box.bottom * density).roundToInt() - tall / 2)
                }
            }
            .graphicsLayer {
                alpha = (now.timelineShown * Island.lockSwipe.nowFace * now.tabShown * (1f - now.ballShare) * fade()).coerceIn(0f, 1f)
            },
    )
}

/* The small pill's wave stood inside it under the title; it rides the pill's bottom edge, its centre line on the edge, across the straight run between the two rounded ends. */
private const val EDGE_WAVE_HEIGHT = 10f

@Composable
private fun RestNow(now: NowBubble, media: Media, skip: PlayerSwipe) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 13.6.dp, top = 13.6.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Art(now, media, skip, Modifier.size(OPEN_ART_SIDE.dp).sunk(skip), ART_CORNER)
            Box(Modifier.weight(1f).sunk(skip).sprig { now.metaShown * Island.lockSwipe.nowFace }) { Labels(now, media, 0.88f, 0.66f, 3.2f) }
        }
        Spacer(Modifier.weight(1f))
        Timeline(now, media, skip)
    }
}

@Composable
private fun Timeline(now: NowBubble, media: Media, skip: PlayerSwipe) {
    rememberNow(500)
    val position = if (now.isScrubbing) now.scrubPosition
    else media.position + if (media.isPlaying) android.os.SystemClock.elapsedRealtime() - media.receivedAt else 0L
    val ratio = if (media.duration > 0) (position.toFloat() / media.duration).coerceIn(0f, 1f) else 0f
    val tall = animateFloatAsState(if (now.isScrubbing) WAVE_SCRUB_TALL else WAVE_TALL, tween(220, easing = Curves.grow), label = "waveTall")
    Column(
        Modifier.fillMaxWidth()
            .padding(start = 17.6.dp, end = 17.6.dp, bottom = 14.4.dp)
            .sprig { now.timelineShown * Island.lockSwipe.nowFace }
            .pointerInput(media.duration) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (media.duration <= 0) return@awaitEachGesture
                    down.consume()
                    now.isScrubbing = true
                    now.scrubPosition = seekAt(down.position.x, size.width, media.duration)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        now.scrubPosition = seekAt(change.position.x, size.width, media.duration)
                        if (!change.pressed) {
                            com.v.island.vas.Haptics.play(com.v.island.vas.Haptic.Tap)
                            Island.actions.mediaSeek(now.scrubPosition)
                            break
                        }
                    }
                    now.isScrubbing = false
                }
            },
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 5.6.dp).sunk(skip), horizontalArrangement = Arrangement.SpaceBetween) {
            val style = type(0.6f, Palette.textMuted, Faces.mono, spacing = 0.1f)
            BasicText(clockReading(position), style = style)
            BasicText(clockReading(media.duration), style = style)
        }
        /* The wave grew inside the timeline's column, so the times above it rose and the pill's clip ate the growth; the wave keeps its resting box and grows about its middle past it, as Main's scrub band does. */
        Wave(media, WAVE_BARS, ratio = { ratio }, modifier = Modifier.fillMaxWidth().height(WAVE_TALL.dp).layout { measurable, constraints ->
            val grown = (tall.value * density).roundToInt()
            val placeable = measurable.measure(constraints.copy(minHeight = grown, maxHeight = grown))
            val rest = (WAVE_TALL * density).roundToInt()
            layout(placeable.width, rest) { placeable.place(0, (rest - grown) / 2) }
        })
    }
}

/* The small pill is half as tall as the open one, so the open player's pull asked for a drag as long as the pill itself before it paused. */
private fun pullReach(now: NowBubble): Float = if (now.isCompact) COMPACT_PLAYER_PULL else PLAYER_PULL

private const val COMPACT_PLAYER_PULL = 22f

private fun seekAt(x: Float, width: Int, duration: Long): Long =
    ((x / width.coerceAtLeast(1)).coerceIn(0f, 1f) * duration).roundToInt().toLong()

/* The lock bubble read a swipe only once it had passed its threshold and answered with a flash, so nothing followed the finger the way the expanded player does; it drives the player's own swipe, the art following across, the mark and the sink following a pull down, and fires on release. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.followNow(now: NowBubble, skip: PlayerSwipe, scope: CoroutineScope) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = true)
    if (now.phase != NowPhase.Rest || Island.isCovered && Island.lockFocus.isFocused) return@awaitEachGesture
    now.isPressing = true
    var isHeld = false
    var isPlayPull = false
    var axis = PlayerAxis.None
    var travel = 0f
    val startedAt = down.uptimeMillis
    while (true) {
        val remaining = Durations.HOLD - (android.os.SystemClock.uptimeMillis() - startedAt)
        val event = if (!isHeld && axis == PlayerAxis.None && travel <= NowBubble.HOLD_BLOCK && remaining > 0) {
            withTimeoutOrNull(remaining) { awaitPointerEvent() }
        } else awaitPointerEvent()
        if (event == null) {
            isHeld = true
            now.isPressing = false
            now.hold()
            continue
        }
        val change = event.changes.firstOrNull { it.id == down.id }
        if (change == null || change.isConsumed) {
            skip.cancel(scope)
            break
        }
        val across = (change.position.x - down.position.x) / density
        val drop = (change.position.y - down.position.y) / density
        travel = maxOf(travel, hypot(across, drop))
        if (!change.pressed) {
            now.isPressing = false
            when {
                axis == PlayerAxis.Across && now.isTabbed -> now.releaseTab(across)
                axis == PlayerAxis.Across -> skip.release(scope)
                isPlayPull && drop > pullReach(now) -> {
                    Haptics.play(Haptic.Tap)
                    Island.actions.mediaControl(if (skip.isPausing) "pause" else "play")
                    skip.landPull(scope)
                }
                isPlayPull -> skip.dropPull(scope)
                axis == PlayerAxis.None && !isHeld && travel <= NowBubble.HOLD_BLOCK && !Island.wasCancelled -> {
                    if (Island.bubble.size != com.v.island.bubble.Size.Notifications) Haptics.play(Haptic.Tap)
                    now.toggle()
                }
            }
            break
        }
        if (isHeld) continue
        if (axis == PlayerAxis.None) {
            if (travel <= NowBubble.HOLD_BLOCK) continue
            now.isPressing = false
            axis = if (abs(across) > abs(drop)) PlayerAxis.Across else PlayerAxis.Along
            isPlayPull = axis == PlayerAxis.Along && drop > 0f && now.hasTabs && !now.isTabFace
        }
        when {
            axis == PlayerAxis.Across && now.isTabbed -> now.dragTab(across)
            axis == PlayerAxis.Across -> skip.follow(scope, across)
            isPlayPull -> skip.pull(scope, drop, pullReach(now))
        }
    }
    now.isPressing = false
}
