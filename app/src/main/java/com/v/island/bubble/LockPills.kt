package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import com.v.island.vas.Curves
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

val lockPillBounds = mutableStateMapOf<String, Rect>()

@Composable
fun LockPills() {
    val appearance = Island.appearance
    val isShown = appearance.isLockPills && Island.isCovered && !Island.isStageHidden
    var round by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var withActions by remember { mutableStateOf(false) }
    LaunchedEffect(isShown) {
        if (isShown) return@LaunchedEffect
        expanded = null
        withActions = false
        lockPillBounds.clear()
    }
    if (!isShown) return
    val groups = remember(Island.unread, round) {
        val byId = LinkedHashMap<String, MutableList<Notice>>()
        Island.actions.readNotifications().filterNot { it.isSystem }.sortedByDescending { it.postedAt }
            .forEach { entry -> byId.getOrPut(entry.owner + "  " + entry.title) { mutableListOf() }.add(entry) }
        byId.map { (id, list) -> NoticeGroup(id, list.first(), list) }.reversed()
    }
    LaunchedEffect(groups) {
        if (groups.none { it.id == expanded }) {
            expanded = null
            withActions = false
        }
        Island.lockFocus.forget(groups)
    }
    if (groups.isEmpty()) return
    val floor = MainBubble.LOCK_FLOOR - MainBubble.LOCK_GAP
    val fitting = ((floor - lockClearTop() + PILL_GAP) / (PILL_HEIGHT + PILL_GAP)).toInt().coerceAtLeast(1)
    val shown = groups.takeLast(fitting)
    Layout(
        {
            shown.forEachIndexed { index, group ->
                key(group.id) {
                    NotificationPill(
                        group,
                        order = shown.size - 1 - index,
                        isExpanded = expanded == group.id,
                        isOtherExpanded = expanded != null && expanded != group.id,
                        hasActions = withActions && expanded == group.id,
                        onTap = {
                            Haptics.play(if (expanded == group.id) Haptic.Release else Haptic.Expand)
                            expanded = if (expanded == group.id) null else group.id
                            withActions = false
                        },
                        onActions = { isOpening ->
                            if (withActions == isOpening) return@NotificationPill
                            Haptics.play(if (isOpening) Haptic.Expand else Haptic.Release)
                            withActions = isOpening
                        },
                        onDismissed = {
                            group.entries.forEach { Island.actions.dismissNotification(it.key) }
                            expanded = null
                            withActions = false
                            round++
                        },
                    )
                }
            }
        },
        Modifier.fillMaxSize().lockLifted(1f),
    ) { measurables, constraints ->
        val gap = (PILL_GAP * density).roundToInt()
        val placeables = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            var bottom = (floor * density).roundToInt()
            placeables.asReversed().forEach { placeable ->
                bottom -= placeable.height
                placeable.place((constraints.maxWidth - placeable.width) / 2, bottom)
                bottom -= gap
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationPill(
    group: NoticeGroup,
    order: Int,
    isExpanded: Boolean,
    isOtherExpanded: Boolean,
    hasActions: Boolean,
    onTap: () -> Unit,
    onActions: (Boolean) -> Unit,
    onDismissed: () -> Unit,
) {
    val appearance = Island.appearance
    val entry = group.head
    val density = Island.density
    val grow by animateFloatAsState(if (isExpanded) 1f else 0f, tween(NowBubble.GROW, easing = Curves.grow), label = "pillGrow")
    val aside by animateFloatAsState(if (isOtherExpanded) 1f else 0f, tween(NowBubble.GROW, easing = Curves.grow), label = "pillAside")
    var expandedHeight by remember { mutableStateOf(PILL_HEIGHT) }
    val tall by animateFloatAsState(expandedHeight, tween(NowBubble.GROW, easing = Curves.grow), label = "pillTall")
    val rise = remember { Animatable(if (Island.isWaking) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (rise.value >= 1f) return@LaunchedEffect
        delay(RISE_START + order * RISE_STAGGER)
        rise.animateTo(1f, spring(RISE_DAMPING, RISE_STIFFNESS))
    }
    var top by remember { mutableStateOf(0f) }
    val openWidth = Island.screenWidth - NowBubble.INSET * 2f
    val width = PILL_WIDTH + (openWidth - PILL_WIDTH) * grow
    val height = PILL_HEIGHT + (tall - PILL_HEIGHT) * grow
    val corner = minOf(height / 2f, PILL_HEIGHT / 2f + (NowBubble.RADIUS - PILL_HEIGHT / 2f) * grow)
    val focus = Island.lockFocus
    fun opacity(): Float {
        val fadeTop = lockClearTop() - TOP_FADE
        val edge = ((top - fadeTop) / TOP_FADE).coerceIn(0f, 1f)
        val held = if (focus.cardId == group.id) 1f else 1f - focus.progress.coerceIn(0f, 1f)
        return edge * held * rise.value.coerceIn(0f, 1f) * (1f - ASIDE_DIM * aside)
    }
    SideEffect {
        Island.glass[GLASS_PREFIX + group.id] = glass@{
            val swipe = Island.lockSwipe
            if (swipe.rise(1f) != 0f || swipe.fade < 1f) return@glass emptyList()
            val bounds = lockPillBounds[group.id] ?: return@glass emptyList()
            listOf(BlobShape(Rect(bounds.left * density, bounds.top * density, bounds.right * density, bounds.bottom * density), corner * density, Color.Transparent, opacity()))
        }
    }
    DisposableEffect(group.id) {
        onDispose {
            Island.glass.remove(GLASS_PREFIX + group.id)
            lockPillBounds.remove(group.id)
        }
    }
    Box(
        Modifier
            .size(width.dp, height.dp)
            .onGloballyPositioned { at ->
                val position = at.positionInRoot()
                top = position.y / density
                lockPillBounds[group.id] = Rect(position.x / density, top, position.x / density + at.size.width / density, top + at.size.height / density)
            }
            .graphicsLayer {
                alpha = opacity()
                translationY = (1f - rise.value) * RISE_TRAVEL * density
            }
            .drawWithContent {
                val radius = CornerRadius(corner * density)
                drawRoundRect(appearance.pillFill, cornerRadius = radius)
                drawContent()
                drawRoundRect(Palette.textBright.copy(alpha = EDGE_ALPHA), cornerRadius = radius, style = Stroke(1.dp.toPx()))
                val inset = corner * density
                val y = size.height - TIMELINE_LIFT * density
                drawLine(
                    Brush.horizontalGradient(
                        0f to Color.Transparent, 0.18f to entry.accent, 0.82f to entry.accent, 1f to Color.Transparent,
                        startX = inset, endX = size.width - inset,
                    ),
                    Offset(inset, y), Offset(size.width - inset, y),
                    strokeWidth = TIMELINE_WIDTH * density, cap = StrokeCap.Round,
                )
                Island.onBlobsDrawn()
            }
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(corner.dp))
            .pointerInput(group.id, isExpanded, hasActions) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (focus.isFocused) return@awaitEachGesture
                    down.consume()
                    var isDragged = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        val travel = (change.position - down.position) / density
                        if (!change.pressed) {
                            if (!isDragged) onTap()
                            break
                        }
                        if (isDragged || abs(travel.x) < TAP_SLOP && abs(travel.y) < TAP_SLOP) continue
                        isDragged = true
                        if (isExpanded && abs(travel.y) > abs(travel.x)) onActions(travel.y > 0f)
                    }
                }
            },
    ) {
        if (grow < 1f) Row(
            Modifier.size(PILL_WIDTH.dp, PILL_HEIGHT.dp).padding(start = 8.dp, end = 16.dp).graphicsLayer { alpha = (1f - grow * 2.5f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Badge(entry, ICON_SIDE)
            Column(Modifier.weight(1f)) {
                SingleLine(entry.title.ifEmpty { entry.appName }, type(0.82f, Palette.textBright, appearance.headingFont, appearance.headingScale, weight = FontWeight.SemiBold, lineHeight = 1.25f))
                SingleLine(previewOf(group), type(0.68f, Palette.textBody, appearance.contentFont, appearance.contentScale, lineHeight = 1.3f))
            }
        }
        if (isExpanded || grow > 0f) Column(
            Modifier
                .width(openWidth.dp)
                .onGloballyPositioned { expandedHeight = it.size.height / density }
                .padding(start = 12.dp, end = 18.dp, top = 12.dp, bottom = 20.dp)
                .graphicsLayer { alpha = ((grow - 0.35f) / 0.65f).coerceIn(0f, 1f) },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Badge(entry, OPEN_ICON_SIDE)
                Column(Modifier.weight(1f)) {
                    SingleLine(entry.appName.ifEmpty { entry.app }.uppercase(), type(0.6f, entry.accent, appearance.headingFont, appearance.headingScale, spacing = 0.14f, weight = FontWeight.Bold))
                    SingleLine(entry.title.ifEmpty { entry.appName }, type(0.95f, Palette.textBright, appearance.headingFont, appearance.headingScale, weight = FontWeight.SemiBold, lineHeight = 1.3f))
                }
                BasicText(agoText(group.entries.maxOf { it.postedAt }), style = type(0.62f, Palette.textMuted, appearance.headingFont, appearance.headingScale))
            }
            Column(Modifier.padding(start = 4.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                linesOf(group).forEach { line ->
                    BasicText(line, style = type(0.86f, Palette.textBody, appearance.contentFont, appearance.contentScale, lineHeight = 1.45f))
                }
            }
            if (hasActions) FlowRow(
                Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.4.dp),
                verticalArrangement = Arrangement.spacedBy(6.4.dp),
            ) {
                PillButton("Open", true, entry.accent, appearance) { focus.toggle(group) }
                group.head.actions.forEach { action ->
                    PillButton(action.title, false, entry.accent, appearance) {
                        Haptics.play(Haptic.Tap)
                        Island.actions.noticeAction(group.head.key, action.index)
                    }
                }
                PillButton("Dismiss", false, entry.accent, appearance) {
                    Haptics.play(Haptic.Dismiss)
                    onDismissed()
                }
            } else Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(HANDLE_WIDTH.dp, 3.dp).background(Palette.textMuted.copy(alpha = 0.5f), CircleShape))
            }
        }
    }
}

@Composable
private fun Badge(entry: Notice, side: Float) {
    val badge = entry.icon ?: entry.appIcon
    if (badge != null) Image(badge, null, Modifier.size(side.dp).clip(CircleShape), contentScale = ContentScale.Crop)
    else Box(Modifier.size(side.dp).clip(CircleShape).background(entry.accent), contentAlignment = Alignment.Center) {
        BasicText(entry.appName.ifEmpty { entry.app }.trim().take(1).uppercase(), style = type(0.8f, Palette.ground, Island.appearance.headingFont))
    }
}

@Composable
private fun SingleLine(text: String, style: androidx.compose.ui.text.TextStyle) {
    Box(Modifier.fillMaxWidth().fadeEnd(18.dp)) {
        BasicText(text, Modifier.wrapContentWidth(Alignment.Start, unbounded = true), style = style, maxLines = 1, softWrap = false)
    }
}

private fun linesOf(group: NoticeGroup): List<String> = group.entries.reversed().flatMap { one ->
    if (one.messages.isNotEmpty()) one.messages.map { it.text } else listOf(one.text)
}.filter { it.isNotBlank() }.distinct()

private fun previewOf(group: NoticeGroup): String = linesOf(group).lastOrNull()?.replace('\n', ' ') ?: group.head.appName

/* Mirrors NowBubble.COMPACT_WIDTH and COMPACT_HEIGHT: the notification pill is the small Now pill grown by a fifth. */
private const val PILL_WIDTH = NowBubble.COMPACT_WIDTH * 1.2f
private const val PILL_HEIGHT = NowBubble.COMPACT_HEIGHT * 1.2f
private const val PILL_GAP = 8f
private const val ICON_SIDE = 36f
private const val OPEN_ICON_SIDE = 44f
private const val TAP_SLOP = 6f
private const val TOP_FADE = 48f
private const val ASIDE_DIM = 0.45f
private const val EDGE_ALPHA = 0.07f
private const val TIMELINE_WIDTH = 2.5f
private const val TIMELINE_LIFT = 3f
private const val HANDLE_WIDTH = 28f
private const val RISE_TRAVEL = 24f
private const val RISE_START = 120L
private const val RISE_STAGGER = 45L
private const val RISE_DAMPING = 0.7f
private const val RISE_STIFFNESS = 320f
private const val GLASS_PREFIX = "lockPill:"
