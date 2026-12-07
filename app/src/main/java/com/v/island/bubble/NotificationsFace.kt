package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.positionInParent
import com.v.island.vas.Durations
import kotlin.math.roundToInt
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.v.island.vas.Curves
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlin.math.abs

private enum class RowGesture { Undecided, Across, Actions, Pull, Scroll, Spent }

private var pulledCluster by mutableStateOf<String?>(null)
private var clusterReach by androidx.compose.runtime.mutableFloatStateOf(0f)
private var clusterJob: kotlinx.coroutines.Job? = null
private val unfoldedHeights = HashMap<String, Float>()

private fun clusterSpan(cluster: List<String>): Float = cluster.drop(1).sumOf { (unfoldedHeights[it] ?: 0f).toDouble() }.toFloat()

private fun beginPull(bubble: MainBubble, app: String, isOpening: Boolean, reach: Float) {
    clusterJob?.cancel()
    bubble.isAtEnd = false
    if (isOpening) bubble.unfoldedApps = bubble.unfoldedApps + app
    pulledCluster = app
    clusterReach = reach
}

private fun settlePull(bubble: MainBubble, app: String, cluster: List<String>, velocity: Float, wasOpen: Boolean) {
    val span = clusterSpan(cluster)
    val isOpen = clusterReach + velocity * PULL_PROJECTION > span / 2f
    /* A short pull on a folded card that settled back where it was still ticked; the tick is kept for a pull that changes the fold. */
    if (isOpen != wasOpen) Haptics.play(Haptic.Tap)
    clusterJob = Island.scope.launch {
        androidx.compose.animation.core.animate(clusterReach, if (isOpen) span else 0f, velocity, androidx.compose.animation.core.spring(dampingRatio = PULL_DAMPING, stiffness = PULL_STIFFNESS)) { value, _ -> clusterReach = value }
        if (!isOpen) bubble.unfoldedApps = bubble.unfoldedApps - app
        pulledCluster = null
    }
}

private fun unfoldCluster(bubble: MainBubble, app: String, cluster: List<String>) {
    Haptics.play(Haptic.Tap)
    beginPull(bubble, app, true, 0f)
    clusterJob = Island.scope.launch {
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.animation.core.animate(0f, 1f, animationSpec = tween(CLUSTER_UNFOLD, easing = SMOOTH)) { value, _ -> clusterReach = value * clusterSpan(cluster) }
        pulledCluster = null
    }
}

fun agoText(postedAt: Long): String {
    if (postedAt <= 0L) return ""
    val minutes = (System.currentTimeMillis() - postedAt) / 60_000
    if (minutes < 1) return "now"
    return "${minutes}m"
}

/* The menu grew out of Main's glass, so Main and the menu were one bound pill; the menu is its own layer of entry cards on the frost, and Main shrinks to the punch hole or stays as the live mod. */
@Composable
fun NotificationsMenu(bubble: MainBubble) {
    val isOpen = bubble.size == Size.Notifications
    val frame = bubble.menuFrame()
    val leaving = remember { Animatable(1f) }
    LaunchedEffect(isOpen) {
        if (isOpen) {
            clusterJob?.cancel()
            pulledCluster = null
            clusterReach = 0f
            unfoldedHeights.clear()
            leaving.snapTo(0f)
            return@LaunchedEffect
        }
        leaving.animateTo(1f, tween(MENU_FADE, easing = Curves.leave))
    }
    var isDropping by remember { mutableStateOf(false) }
    LaunchedEffect(isOpen) {
        if (!isOpen) return@LaunchedEffect
        isDropping = true
        delay(MENU_DROP.toLong())
        isDropping = false
    }
    // Every change in the list's height restarted the overshooting drop on the menu's top, so a swipe or an unfold bounced the whole view; only the open drops, and after it the top follows the rows, which animate themselves.
    /* On the lock screen the cards stand on the Now pill, so opening or closing it moved them in one jump; there they follow it on its own grow. */
    val isCovered = Island.isCovered
    val top = animateFloatAsState(
        frame.top,
        when {
            isDropping && !isCovered -> tween(MENU_DROP, easing = Curves.open)
            /* The top eased after a card's growing actions on its own curve, so the card lagged its own glass and its corners bent mid-way; while a card opens or closes the top moves with the row. */
            isCovered && bubble.isCoverHeld -> androidx.compose.animation.core.snap()
            isCovered && !isDropping -> tween(NowBubble.GROW, easing = Curves.grow)
            else -> androidx.compose.animation.core.snap()
        },
        label = "menuTop",
    )
    val left = Island.screenWidth / 2f - frame.width / 2f
    SideEffect {
        if (isOpen) Island.regions[Region.Menu] = Rect(left, frame.top, left + frame.width, frame.top + frame.height)
        else Island.regions.remove(Region.Menu)
    }
    if (!isOpen && leaving.value >= 1f) return
    Box(
        Modifier
            .offset { IntOffset((left * Island.density).roundToInt(), (top.value * Island.density).roundToInt()) }
            .size(frame.width.dp, frame.height.dp)
            .graphicsLayer { alpha = if (isOpen) 1f else 1f - leaving.value }
            .pointerInput(bubble) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (Island.lockFocus.isFocused) return@awaitEachGesture
                    val density = Island.density
                    val origin = Offset(left, top.value)
                    bubble.onDown(down.position.x / density + origin.x, down.position.y / density + origin.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!change.isConsumed) bubble.onUp() else bubble.onReleasedOnControl()
                            break
                        }
                        // A drag on a row was read by the row and by Main's scroll alike, each deciding on its own slop, so a pull or a swipe also scrolled the list; Main only hears the moves a row left alone.
                        if (!change.isConsumed) bubble.onMove(change.position.x / density + origin.x, change.position.y / density + origin.y)
                    }
                }
            },
    ) { NotificationsFace(bubble, Island.appearance) }
}

@Composable
fun NotificationsHoming(bubble: MainBubble) {
    val cards = bubble.homing
    cards.forEachIndexed { index, card ->
        key(bubble.homingRound, index) { HomingPill(bubble, card, index, index == cards.lastIndex) }
    }
}

@Composable
private fun HomingPill(bubble: MainBubble, card: Rect, index: Int, isLast: Boolean) {
    val travel = remember { Animatable(0f) }
    val isSystem = remember { bubble.systemBounds.values.any { it == card } }
    /* A swiped-away Alert drifted home on the same slow, held flight as a timed-out one, so the swipe's throw died under the finger; it shoots on at once, faster, and sinks deeper into Main, which takes the hit with a quick dip. */
    val isFlung = remember { bubble.isHomingFlung }
    val isPulled = remember { bubble.isHomingPulled }
    LaunchedEffect(Unit) {
        delay(index * HOMING_STAGGER)
        travel.animateTo(1f, tween(if (isFlung) FLUNG_MILLISECONDS else HOMING_MILLISECONDS, easing = androidx.compose.animation.core.LinearEasing))
        if (isLast) {
            if (isFlung) bubble.absorb() else bubble.land()
            bubble.homing = emptyList()
        }
    }
    if (travel.value >= 1f) return
    Blob(Island.liquid) {
        val hold = if (isFlung || isPulled) 0f else HOMING_HOLD
        val progress = ((travel.value - hold) / (1f - hold)).coerceIn(0f, 1f)
        val pill = bubble.target()
        /* A system notice narrowed across the whole flight, so it stayed wide most of the way home; it snaps narrow first and travels as a small pill. */
        val narrow = Curves.powerTwoOut.transform(if (isSystem) (progress / SYSTEM_NARROW_SHARE).coerceAtMost(1f) else progress)
        val rise = (if (isFlung) Curves.powerTwoOut else Curves.sweep).transform(progress)
        val squash = (if (isFlung) Curves.powerTwoOut else Curves.powerTwoIn).transform(progress)
        val sink = if (isFlung) FLUNG_SINK else 1f
        val wide = card.width + (pill.width * sink - card.width) * narrow
        val tall = card.height + (pill.height * sink - card.height) * squash
        val x = card.center.x + (Island.screenWidth / 2f + pill.shift - card.center.x) * rise
        val y = card.center.y + (pill.top + pill.height * (if (isFlung) FLUNG_DEPTH else 0.5f) - card.center.y) * rise
        val density = Island.density
        BlobShape(Rect((x - wide / 2f) * density, (y - tall / 2f) * density, (x + wide / 2f) * density, (y + tall / 2f) * density), minOf(tall / 2f, 22f) * density, bubble.border())
    }
}

@Composable
fun NotificationsFace(bubble: MainBubble, appearance: Appearance) {
    // The rows were laid out at the menu's live width, which overshoots past 340 while it grows, so their text re-wrapped and they changed height after landing; they are laid out at the settled width and the pill only clips them.
    Column(Modifier.fillMaxHeight().layout { measurable, constraints ->
        val settled = (MainBubble.GROWN_WIDTH * density).roundToInt()
        val placeable = measurable.measure(constraints.copy(minWidth = settled, maxWidth = settled))
        layout(constraints.maxWidth, placeable.height) { placeable.place((constraints.maxWidth - settled) / 2, 0) }
    }.padding(start = 6.4.dp, end = 6.4.dp, top = MainBubble.MENU_LIST_TOP.dp, bottom = 8.dp)) {
        if (bubble.groups.isEmpty()) {
            return@Column
        }
        /* The scroll viewport sliced the cards at the list's edges, and stretching it a screen past both covered Main, the bar and the clear button so they lost their taps; it reaches up to the bar and down to the system notices, the frost between being untouchable anyway. */
        LaunchedEffect(bubble.notificationsScroll.maxValue) { if (bubble.isAtEnd) bubble.notificationsScroll.scrollTo(bubble.notificationsScroll.maxValue) }
        val origin = remember { FloatArray(2) }
        Column(Modifier.fillMaxWidth().weight(1f).layout { measurable, constraints ->
            val menu = bubble.menuFrame()
            val above = ((menu.top + MainBubble.MENU_LIST_TOP - bubble.listCeiling()).coerceAtLeast(0f) * density).roundToInt()
            val below = ((bubble.clearTop() - bubble.systemOffset() - menu.top - menu.height + listFoot()).coerceAtLeast(0f) * density).roundToInt()
            val side = (Island.screenWidth * density).roundToInt()
            bubble.listOverflow = above + below
            val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + above + below, maxHeight = constraints.maxHeight + above + below, minWidth = constraints.minWidth + side * 2, maxWidth = constraints.maxWidth + side * 2))
            layout(placeable.width - side * 2, placeable.height - above - below) { placeable.place(-side, -above) }
        }.graphicsLayer { compositingStrategy = if (Island.isCovered) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
            /* Each card masked its own fade in an offscreen layer of its own size, so a card swiped sideways or pulled past its row was cut off at the row's box; the fade is masked once over the whole list. */
            .drawWithContent {
                drawContent()
                if (!Island.isCovered) return@drawWithContent
                val top = origin[1]
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = (lockFadeGone() - top) * density, endY = (lockClearTop() - top) * density),
                    blendMode = BlendMode.DstIn,
                )
                /* The cards faded out over a band above the Now pill, so the lowest card stood half faded at rest; they end at lockFoot with no fade. */
                val foot = (Island.bubble.lockFoot() - top) * density
                if (foot < size.height) drawRect(Color.Black.copy(alpha = Island.lockFocus.progress.coerceIn(0f, 1f)), androidx.compose.ui.geometry.Offset(0f, foot), androidx.compose.ui.geometry.Size(size.width, size.height - foot), blendMode = BlendMode.DstIn)
            }.onGloballyPositioned { at ->
            val position = at.positionInRoot()
            origin[0] = position.x / Island.density
            origin[1] = position.y / Island.density
        }.pointerInput(bubble) {
            /* The list's overflow past the menu's box stood over the shield but answered nothing, so a tap or a drag in the frost above the system notices was swallowed; a touch there is the menu's own, scrolling it or closing it on a tap off the cards. */
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (Island.lockFocus.isFocused) return@awaitEachGesture
                val density = Island.density
                val menu = bubble.menuFrame()
                val x = down.position.x / density + origin[0]
                val y = down.position.y / density + origin[1]
                val menuLeft = Island.screenWidth / 2f + menu.shift - menu.width / 2f
                if (y >= menu.top && y <= menu.top + menu.height && x >= menuLeft && x <= menuLeft + menu.width) return@awaitEachGesture
                bubble.onDown(x, y)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (!change.isConsumed) bubble.onUp() else bubble.onReleasedOnControl()
                        break
                    }
                    if (!change.isConsumed) bubble.onMove(change.position.x / density + origin[0], change.position.y / density + origin[1])
                }
            }
        }.verticalScroll(bubble.notificationsScroll, enabled = false).layout { measurable, constraints ->
            val menu = bubble.menuFrame()
            val above = ((menu.top + MainBubble.MENU_LIST_TOP - bubble.listCeiling()).coerceAtLeast(0f) * density).roundToInt()
            val below = ((bubble.clearTop() - bubble.systemOffset() - menu.top - menu.height + listFoot()).coerceAtLeast(0f) * density).roundToInt()
            val side = (Island.screenWidth * density).roundToInt()
            val placeable = measurable.measure(constraints.copy(minHeight = 0, minWidth = constraints.minWidth - side * 2, maxWidth = constraints.maxWidth - side * 2))
            layout(placeable.width + side * 2, placeable.height + above + below) { placeable.place(side, above) }
        }) {
            val clusters = bubble.groups.groupBy { it.head.owner }
            /* The newest card stood at the top under the bar while the thumb works at the bottom; the apps run oldest to newest so the newest sits last, each app's cards still led by its latest. */
            val shown = clusters.values.reversed().flatten().filter { group ->
                val cluster = clusters.getValue(group.head.owner)
                cluster.size == 1 || group.head.owner in bubble.unfoldedApps || cluster.first() === group
            }
            androidx.compose.ui.layout.Layout(
                {
                shown.forEachIndexed { index, group ->
                    val app = group.head.owner
                    val cluster = clusters.getValue(app).map { it.id }
                    val hidden = if (app in bubble.unfoldedApps) 0 else cluster.size - 1
                    val depth = shown.subList(0, index).takeLastWhile { it.head.owner == app }.size
                    val isClusterEnd = index == shown.lastIndex || shown[index + 1].head.owner != app
                    key(group.id) { NotificationRow(bubble, group, index - maxOf(0, shown.size - DROP_LIMIT), index == shown.lastIndex, depth, isClusterEnd, cluster, hidden, appearance) }
                }
                },
                Modifier.fillMaxWidth().graphicsLayer { translationY = bubble.notificationsOverscroll }.onSizeChanged { bubble.reportNotificationsList(it.height / Island.density) },
            ) { measurables, constraints ->
                var y = 0
                val placeables = measurables.map { measurable ->
                    val placeable = measurable.measure(constraints.copy(minHeight = 0))
                    y += placeable.height
                    placeable
                }
                layout(constraints.maxWidth, y) {
                    var top = 0
                    placeables.forEach { placeable ->
                        placeable.place(0, top)
                        top += placeable.height
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationRow(bubble: MainBubble, group: NoticeGroup, index: Int, isLast: Boolean, depth: Int, isClusterEnd: Boolean, cluster: List<String>, hidden: Int, appearance: Appearance) {
    val entry = group.head
    val isClusterStart = depth == 0
    /* Unfolding a folded card mounted its hidden rows as if the menu had just opened, so they dropped out of the punch hole although they were stacked behind the tapped card; they slide down out from under it with their text already written. */
    val isUnfolding = remember { pulledCluster == entry.owner && depth > 0 }
    val isArriving = remember { bubble.arrival == group.id }
    // The pull was a 0–1 share of a fixed 150dp, staggered per row, so the rows lagged the finger and the settle jumped the rest; each hidden row opens by the finger's distance against the real heights of the rows above it.
    fun unfolded(): Float {
        if (depth == 0 || pulledCluster != entry.owner) return 1f
        val own = unfoldedHeights[group.id] ?: return 0f
        val above = cluster.subList(1, depth.coerceAtMost(cluster.size)).sumOf { (unfoldedHeights[it] ?: 0f).toDouble() }.toFloat()
        return ((clusterReach - above) / own).coerceIn(0f, 1f)
    }
    val currentHidden by androidx.compose.runtime.rememberUpdatedState(hidden)
    val currentCluster by androidx.compose.runtime.rememberUpdatedState(cluster)
    val dropDelay = if (Island.isCovered) ROW_ENTER_DELAY else ROW_ENTER_DELAY + minOf(maxOf(index, 0), ROW_STAGGER_LIMIT) * ROW_STAGGER
    var isContentIn by remember { mutableStateOf(isUnfolding || isArriving) }
    /* On the lock screen the cards behind the fades dropped out of Main like the clear ones, popping into places nobody could see; there a card drops only if it stands in the clear band once laid out, the rest are simply there. */
    var isDropped by remember { mutableStateOf(!isUnfolding && !isArriving && (Island.isCovered || index in 0 until DROP_LIMIT)) }
    var isPlaced by remember { mutableStateOf(!Island.isCovered) }
    val slide = remember { Animatable(if (isArriving && !Island.isCovered) -1f else 0f) }
    val rise = remember { Animatable(if (Island.isCovered && !isUnfolding) 0f else 1f) }
    /* A notice arriving while the menu was open dropped out of Main as if the menu had just opened; it slides in from the left edge and snaps into its place. */
    LaunchedEffect(bubble.arrivalRound) {
        if (bubble.arrival != group.id) return@LaunchedEffect
        bubble.arrival = null
        /* On the cover an arrival slid in from the side wherever its app's cards stood, so it read as inserted into the list; it rises in at the bottom over the Now pill as the wake's cards do and pushes the rest up. */
        if (Island.isCovered) {
            slide.snapTo(0f)
            rise.snapTo(0f)
            rise.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = LOCK_POP_DAMPING, stiffness = LOCK_POP_STIFFNESS))
            return@LaunchedEffect
        }
        slide.snapTo(-1f)
        slide.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = ARRIVE_DAMPING, stiffness = ARRIVE_STIFFNESS))
    }
    val drag = remember { Animatable(0f) }
    val trash = remember { Animatable(0f) }
    val collapse = remember { Animatable(0f) }
    val drop = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val isMenuOpen = bubble.size == Size.Notifications
    LaunchedEffect(isMenuOpen) { if (!isMenuOpen) leave.animateTo(1f, tween(ROW_LEAVE, easing = Curves.leave)) }
    androidx.compose.runtime.DisposableEffect(group.id) {
        onDispose {
            bubble.rowBounds.remove(group.id)
            bubble.rowRests.remove(group.id)
            bubble.pulledShapes.remove(group.id)
            bubble.rowTops.remove(group.id)
            bubble.rowHeights.remove(group.id)
            unfoldedHeights.remove(group.id)
        }
    }
    val iconPop = remember { Animatable(0f) }
    val stackOut = remember { List(STACK_LAYERS) { Animatable(0f) } }
    var hasStacked by remember { mutableStateOf(isUnfolding || isArriving) }
    /* Closing the menu sent a folded card home as one pill the height of its stacked edges as well, and the edges stood in place on the glass; the edges slide out from under their card when it lands and tuck back up into it on close. */
    LaunchedEffect(hidden > 0, isMenuOpen) {
        if (hidden == 0) {
            stackOut.forEach { it.snapTo(0f) }
            return@LaunchedEffect
        }
        if (!isMenuOpen) {
            stackOut.forEach { launch { it.animateTo(0f, tween(STACK_TUCK, easing = Curves.powerTwoIn)) } }
            return@LaunchedEffect
        }
        // A cluster pulled shut unmounted its rows over edges that had been reset behind the card, so the rows vanished and the edges bounced out again; the shut rows end exactly on the edges, which stand out at once.
        if (hasStacked) {
            stackOut.forEach { it.snapTo(1f) }
            return@LaunchedEffect
        }
        delay((dropDelay + DROP_REVEAL_AT + DROP_REVEAL).toLong())
        hasStacked = true
        stackOut.forEachIndexed { layer, out ->
            launch {
                delay(layer * STACK_STAGGER)
                out.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = STACK_DAMPING, stiffness = STACK_STIFFNESS))
            }
        }
    }
    var isPressing by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var held by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var trashSide by remember { androidx.compose.runtime.mutableIntStateOf(1) }
    val isExpanded = bubble.expandedGroup == group.id
    var isResizing by remember { mutableStateOf(false) }
    var seenExpanded by remember { mutableStateOf(isExpanded) }
    if (seenExpanded != isExpanded) {
        seenExpanded = isExpanded
        isResizing = true
    }
    LaunchedEffect(seenExpanded, isResizing) {
        if (!isResizing) return@LaunchedEffect
        delay(ROW_RESIZE + 40L)
        isResizing = false
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (isUnfolding || isArriving) {
            reveal.snapTo(1f)
            iconPop.snapTo(1f)
            isPlaced = true
            return@LaunchedEffect
        }
        fun bringContentIn() {
            isContentIn = true
            launch { reveal.animateTo(1f, tween(DROP_REVEAL, easing = Curves.powerTwoOut)) }
            launch { delay(ICON_POP_AFTER); iconPop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = ICON_POP_DAMPING, stiffness = ICON_POP_STIFFNESS)) }
        }
        if (!isPlaced) {
            androidx.compose.runtime.withFrameNanos { }
            val centre = bubble.rowBounds[group.id]?.center?.y
            isPlaced = true
            /* Every card on the lock screen bounced out of Main as liquid, which read as the menu opening rather than as the screen waking; the clear ones rise in from below on a stagger and the ones behind the fades are simply there, and the unlock still homes them all into Main. */
            isDropped = false
            drop.snapTo(1f)
            if (centre == null || heightFade(bubble, centre) < DROP_SHOWN) {
                rise.snapTo(1f)
                reveal.snapTo(1f)
                iconPop.snapTo(1f)
                isContentIn = true
                return@LaunchedEffect
            }
            delay(ROW_ENTER_DELAY + ((centre - lockClearTop()).coerceAtLeast(0f) / LOCK_STAGGER_SPAN * ROW_STAGGER).toLong())
            launch { rise.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = LOCK_POP_DAMPING, stiffness = LOCK_POP_STIFFNESS)) }
            androidx.compose.runtime.snapshotFlow { rise.value }.first { it >= CONTENT_IN_AT }
            bringContentIn()
            return@LaunchedEffect
        }
        delay(dropDelay.toLong())
        launch { drop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = DROP_DAMPING, stiffness = DROP_STIFFNESS)) }
        androidx.compose.runtime.snapshotFlow { drop.value }.first { it >= CONTENT_IN_AT }
        bringContentIn()
    }
    val isRevealed by remember { androidx.compose.runtime.derivedStateOf { reveal.value >= 1f } }
    val isOut by remember { androidx.compose.runtime.derivedStateOf { unfolded() >= 1f } }
    val isBacked = (isRevealed || !isDropped) && isOut && bubble.size == Size.Notifications
    val card = remember { arrayOfNulls<Rect>(1) }
    fun cut() = cutOf(group.id, bubble.expandedGroup == group.id)
    val endBounce = remember { Animatable(0f) }
    /* A throw or a pull let go at either end stopped the list as one block; each card bounces on, one after the other from the end that was hit. */
    LaunchedEffect(bubble.endBounceRound) {
        val order = bubble.endBounceOrder[group.id] ?: return@LaunchedEffect
        delay(order * END_BOUNCE_STAGGER)
        endBounce.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = END_BOUNCE_DAMPING, stiffness = END_BOUNCE_STIFFNESS), initialVelocity = bubble.endBounceSpeed)
    }
    var headerShift by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var rowTop by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var baseTop by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var baseLeft by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    /* A card held up for the fingerprint stands under the clock, and the others step back out of its way. */
    fun focused(fade: Float): Float {
        val focus = Island.lockFocus
        val progress = focus.progress.coerceIn(0f, 1f)
        return if (focus.cardId == group.id) fade + (1f - fade) * progress else fade * (1f - progress)
    }
    val pull = remember { CardPull() }
    val homesOnPull = remember { IntArray(1) }
    fun swapped(): Float {
        if (pull.share <= 0f) {
            homesOnPull[0] = 0
            return 0f
        }
        if (homesOnPull[0] == 0) homesOnPull[0] = if (Island.isCovered && group.id in bubble.homingRows(true)) 1 else 2
        return if (homesOnPull[0] == 1) (pull.share / LockSwipe.CARD_SWAP).coerceIn(0f, 1f) else 0f
    }
    fun pulledShape(rest: Rect): Rect {
        val share = pull.share
        val pill = bubble.target()
        val stretched = pull.stretch * LockSwipe.CARD_STRETCH
        val wide = (rest.width + (pill.width - rest.width) * Curves.powerTwoOut.transform(share)) * (1f - stretched / 2f)
        val tall = (rest.height + (pill.height - rest.height) * Curves.powerTwoIn.transform(share)) * (1f + stretched)
        val x = rest.center.x + (Island.screenWidth / 2f + pill.shift - rest.center.x) * share
        val y = rest.center.y - pull.rise
        return Rect(x - wide / 2f, y - tall / 2f, x + wide / 2f, y + tall / 2f)
    }
    Blob(Island.liquid) {
        val rest = bubble.rowRests[group.id]
        if (rest == null || swapped() <= 0f || bubble.size != Size.Notifications) {
            bubble.pulledShapes.remove(group.id)
            return@Blob null
        }
        val shape = pulledShape(rest)
        bubble.pulledShapes[group.id] = shape
        val density = Island.density
        /* The liquid grew in from a sliver as its opacity rose while the card faded over it, so the pull read as a second pill born inside the card; the liquid stands whole in the card's outline from the first pulled frame and the card hands it its body. */
        BlobShape(Rect(shape.left * density, shape.top * density, shape.right * density, shape.bottom * density), minOf(shape.height / 2f, 22f) * density, bubble.border())
    }
    /* The cards sat on a fixed black at a fixed alpha with nothing blurred behind them, unlike every other pill; they take the settings' fill and lend their box to a blur pane like the liquid does. */
    val isGlassed = (isRevealed || !isDropped) && bubble.size == Size.Notifications
    SideEffect {
        Island.glass[group.id] = glass@{
            /* Every pane re-blurred the screen behind it each frame its card moved under the unlock pull, which made the pull lag; the cards drop their blur while pulled. */
            if (!isGlassed || pull.rise > 0f) return@glass null
            val density = Island.density
            val out = unfolded()
            // A row being pulled in or out dropped its card's blur and fill for the whole pull, so a cluster pulled shut went transparent on the first frame; the blur follows the growing slice the row draws instead.
            if (out < 1f) {
                val box = bubble.rowBounds[group.id] ?: return@glass null
                val inset = (1f - out) * minOf(depth, STACK_LAYERS) * STACK_INSET
                val slice = Rect((box.left + inset) * density, box.top * density, (box.right - inset) * density, box.bottom * density)
                if (slice.height <= 0f || slice.width <= 0f) return@glass null
                val clipped = clipGlass(bubble, slice, group.id) ?: return@glass null
                return@glass BlobShape(clipped, minOf(ROW_CORNER.value * density * steppedBack(group.id), clipped.height / 2f), Color.Transparent, rise.value.coerceIn(0f, 1f) * (1f - leave.value) * (STACK_SHARE + (1f - STACK_SHARE) * out) * (1f - swapped()) * focused(glassShown(clipped.height / density)))
            }
            val bounds = card[0] ?: return@glass null
            val cut = cut()
            val beside = if (cut.height > 0f) Rect(bounds.left + cut.width * density, bounds.top, bounds.right, minOf(bounds.bottom, bounds.top + (cut.height + ROW_CORNER.value) * density)) else bounds
            val clipped = clipGlass(bubble, beside, group.id) ?: return@glass null
            BlobShape(clipped, minOf(ROW_CORNER.value * density * steppedBack(group.id), clipped.height / 2f), Color.Transparent, rise.value.coerceIn(0f, 1f) * (1f - leave.value) * (1f - collapse.value) * (1f - swapped()) * focused(glassShown(clipped.height / density)))
        }
        /* A blur pane is a rounded rectangle, so a card cut around the clock lends its box to two: the part beside the clock and the full-width part under it. */
        Island.glass[group.id + CUT_PANE] = glass@{
            if (!isGlassed || unfolded() < 1f || pull.rise > 0f) return@glass null
            val density = Island.density
            val bounds = card[0] ?: return@glass null
            val cut = cut()
            if (cut.height <= 0f || bounds.top + cut.height * density >= bounds.bottom) return@glass null
            val clipped = clipGlass(bubble, Rect(bounds.left, bounds.top + cut.height * density, bounds.right, bounds.bottom), group.id) ?: return@glass null
            BlobShape(clipped, minOf(ROW_CORNER.value * density * steppedBack(group.id), clipped.height / 2f), Color.Transparent, rise.value.coerceIn(0f, 1f) * (1f - leave.value) * (1f - collapse.value) * (1f - swapped()) * focused(glassShown(clipped.height / density)))
        }
    }
    androidx.compose.runtime.DisposableEffect(group.id) {
        onDispose {
            Island.glass.remove(group.id)
            Island.glass.remove(group.id + CUT_PANE)
            cardTops.remove(group.id)
        }
    }
    if (isDropped && isPlaced && !isRevealed) Blob(Island.liquid) {
        val card = bubble.rowBounds[group.id] ?: return@Blob null
        val menu = bubble.menuFrame()
        if (card.top > menu.top + menu.height) return@Blob null
        val pill = bubble.target()
        val travel = drop.value
        val wide = DROP_WIDTH + (card.width - DROP_WIDTH) * travel
        val tall = DROP_HEIGHT + (card.height - DROP_HEIGHT) * travel
        val x = Island.screenWidth / 2f + pill.shift + (card.center.x - Island.screenWidth / 2f - pill.shift) * travel
        val y = pill.top + pill.height + (card.center.y - pill.top - pill.height) * travel
        val density = Island.density
        BlobShape(Rect((x - wide / 2f) * density, (y - tall / 2f) * density, (x + wide / 2f) * density, (y + tall / 2f) * density), minOf(tall / 2f, 22f) * density, bubble.border())
    }
    val snap = remember { Animatable(0f) }
    fun offset() = if (isDragging) held + snap.value * trashSide else drag.value
    var cardHeight by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { pull.follow { baseTop + cardHeight / 2f - Island.appearance.grab - Island.appearance.compactHeight / 2f } }
    Box(
        Modifier.fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                unfoldedHeights[group.id] = placeable.height / density
                val out = unfolded()
                val floor = if (depth in 1..STACK_LAYERS && out < 1f) (STACK_PEEK + CLUSTER_SEAM) * density else 0f
                layout(placeable.width, maxOf(placeable.height * (1f - collapse.value) * out, floor).roundToInt()) { placeable.place(0, 0) }
            }
            .onGloballyPositioned {
                baseTop = it.positionInRoot().y / Island.density
                baseLeft = it.positionInRoot().x / Island.density
                cardHeight = it.size.height / Island.density
            }
            .graphicsLayer {
                val swap = swapped()
                val rest = bubble.rowRests[group.id]
                /* The card shrank from its top edge while its liquid grew about its centre on another path, so the two parted as they crossed; the card is drawn along the liquid's own outline. */
                if (swap > 0f && rest != null && rest.width > 0f && rest.height > 0f) {
                    val shape = pulledShape(rest)
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    scaleX = shape.width / rest.width
                    scaleY = shape.height / rest.height
                    translationX = (shape.left - baseLeft - (rest.left - baseLeft) * scaleX) * density
                    translationY = (shape.top - baseTop - (rest.top - baseTop) * scaleY) * density
                } else cardPulled(pull)
                alpha = 1f - swap
            }
            .graphicsLayer {
                val focus = Island.lockFocus
                val entering = 1f - rise.value
                /* The cards only slid up a short way as they faded in, so the lock screen's entry read flat; they rise from further down and pop in on a slight overshoot. */
                translationY = (entering * LOCK_RISE + endBounce.value) * density
                scaleX = 1f - entering * LOCK_POP_SCALE
                scaleY = scaleX
                alpha = rise.value.coerceIn(0f, 1f)
                if (focus.cardId == group.id) translationY += (lockFocusTop() - baseTop) * focus.progress * density
                else {
                    alpha *= (1f - focus.progress).coerceIn(0f, 1f)
                    scaleX *= steppedBack(group.id)
                    scaleY = scaleX
                }
            }
            /* The row clipped on both axes to hide what a fold or a collapse had taken off its height, so a card swiped out was sliced at the list's side; it clips only top and bottom. */
            .graphicsLayer {
                clip = true
                shape = ROW_CLIP
            }
            .onPlaced { bubble.rowTops[group.id] = it.positionInParent().y }
            .onSizeChanged { bubble.rowHeights[group.id] = it.height.toFloat() }
            .padding(start = 5.6.dp, end = 5.6.dp, bottom = if (isLast) 0.dp else if (isClusterEnd) CLUSTER_GAP.dp else CLUSTER_SEAM.dp)
            .onGloballyPositioned { at ->
                val bounds = at.boundsInRoot()
                rowTop = bounds.top / Island.density
                val stack = if (hidden > 0) CLUSTER_SEAM + minOf(hidden, STACK_LAYERS) * STACK_PEEK else 0f
                bubble.rowBounds[group.id] = Rect(bounds.left / Island.density, bounds.top / Island.density, bounds.right / Island.density, bounds.bottom / Island.density - stack)
                if (pull.rise == 0f) bubble.rowRests[group.id] = bubble.rowBounds.getValue(group.id)
            }
            .graphicsLayer {
                alpha = 1f - collapse.value
                translationX = slide.value * size.width
            }
            .drawBehind {
                val out = unfolded()
                if (depth == 0 || out >= 1f) return@drawBehind
                val inset = (1f - out) * minOf(depth, STACK_LAYERS) * STACK_INSET * density
                val half = size.height / 2f
                val top = androidx.compose.ui.geometry.CornerRadius(minOf(ROW_CORNER.toPx() * out, half))
                val bottom = androidx.compose.ui.geometry.CornerRadius(minOf(ROW_CORNER.toPx(), half))
                val fill = cardFill()
                drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(inset, 0f, size.width - inset, size.height, top, top, bottom, bottom)) }, fill.copy(alpha = fill.alpha * (STACK_SHARE + (1f - STACK_SHARE) * out)))
            },
    ) {
        if (isDragging || drag.value != 0f || trash.value != 0f) Box(Modifier.matchParentSize().padding(horizontal = TRASH_INSET.dp), contentAlignment = if (trashSide > 0) Alignment.CenterStart else Alignment.CenterEnd) {
            GlyphIcon(
                TRASH,
                Palette.danger,
                Modifier.size(TRASH_SIZE.dp).graphicsLayer {
                    val peek = (abs(offset()) / SWIPE_DISMISS).coerceIn(0f, 1f) * TRASH_PEEK
                    val pop = trash.value
                    alpha = maxOf(peek, pop.coerceIn(0f, 1f))
                    scaleX = 0.5f + 0.2f * peek / TRASH_PEEK + 0.3f * pop
                    scaleY = scaleX
                    translationX = -trashSide * (1f - maxOf(peek / TRASH_PEEK, pop).coerceIn(0f, 1f)) * TRASH_TRAVEL * density
                },
            )
        }
        val measurer = androidx.compose.ui.text.rememberTextMeasurer(WRAP_TEXT_CACHE)
        val wrapped = WrapText(
            name = if (isClusterStart) entry.appName.ifEmpty { entry.app }.uppercase() else "",
            age = agoText(group.entries.maxOf { it.postedAt }),
            title = entry.title,
            lines = group.entries.flatMap { one -> if (one.messages.isNotEmpty()) one.messages.map { it.text } else listOf(one.text.ifEmpty { if (entry.title.isEmpty()) one.title else "" }) }.filter { it.isNotEmpty() },
            badge = if (isClusterStart) entry.appIcon ?: entry.icon else entry.icon ?: entry.appIcon,
            letter = entry.appName.ifEmpty { entry.app }.trim().take(1).uppercase(),
            accent = entry.accent,
            nameStyle = type(0.68f, entry.accent, appearance.headingFont, appearance.headingScale, spacing = 0.14f, weight = FontWeight.Bold),
            ageStyle = type(0.68f, Palette.textMuted, appearance.headingFont, appearance.headingScale),
            titleStyle = type(0.95f, Palette.textBright, FontFamily.SansSerif, appearance.headingScale, lineHeight = 1.3f),
            bodyStyle = type(0.86f, Palette.textBody, FontFamily.SansSerif, appearance.contentScale, lineHeight = 1.45f),
            letterStyle = type(0.9f, Palette.ground, appearance.headingFont),
        )
        Column {
        androidx.compose.ui.layout.Layout(
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                translationX = offset() * density
                /* On the lock cover the cards only faded toward the clock and the sensor, so the far ones read as flat ghosts; they also blur the further they are from the clear band. */
                /* The depth blur followed the focus too, so every card built a new blur effect each frame of the focus spring; the fading cards keep their resting blur and the held card none. */
                val isHeld = Island.lockFocus.cardId == group.id && Island.lockFocus.progress > 0f
                val radius = if (Island.isCovered && !isHeld && pull.rise == 0f) (1f - heightFade(bubble, rowTop + size.height / 2f / density)) * LOCK_DEPTH_BLUR * density else 0f
                renderEffect = if (radius > 0.5f) androidx.compose.ui.graphics.BlurEffect(radius, radius, androidx.compose.ui.graphics.TileMode.Decal) else null
            }
            /* A long card was capped at a fifth of the screen and faded at its foot, so a single notification read as cut off; every card stands at its whole height. */
            .animateContentSize(if (isResizing) tween(ROW_RESIZE, easing = SMOOTH) else androidx.compose.animation.core.snap())
            .clip(RoundedCornerShape(ROW_CORNER))
            .drawWithContent {
                val cut = cut()
                val outline = cutOutline(size, cut.width.dp.toPx(), cut.height.dp.toPx(), ROW_CORNER.toPx())
                if (isBacked && swapped() <= 0f) drawPath(outline, if (isPressing) cardFill().copy(alpha = minOf(1f, cardFill().alpha + ROW_PRESS_DARKEN)) else cardFill())
                /* The held card lifted from its fade to opaque evenly over its whole box; its fill floods out from the tap as a circle and stops at FOCUS_FILL. */
                val flood = if (isBacked && Island.isCovered && Island.lockFocus.cardId == group.id) Island.lockFocus.progress.coerceIn(0f, 1f) else 0f
                if (flood > 0f) {
                    val fill = cardFill()
                    val share = ((LockFocus.FOCUS_FILL - fill.alpha) / (1f - fill.alpha)).coerceIn(0f, 1f)
                    val centre = Island.lockFocus.origin * density
                    val reach = maxOf(
                        kotlin.math.hypot(centre.x, centre.y), kotlin.math.hypot(size.width - centre.x, centre.y),
                        kotlin.math.hypot(centre.x, size.height - centre.y), kotlin.math.hypot(size.width - centre.x, size.height - centre.y),
                    )
                    clipPath(outline) { drawCircle(fill.copy(alpha = share), reach * flood, centre) }
                }
                /* The cards' text stood through the whole unlock pull, so they reached Main as full cards rather than as the pills merging into it; past the snap the content fades and the silhouettes carry on. */
                val content = Island.lockSwipe.fade
                val canvas = drawContext.canvas
                if (content < 1f) canvas.saveLayer(Rect(0f, 0f, size.width, size.height), androidx.compose.ui.graphics.Paint().apply { alpha = content })
                drawContent()
                if (cut.blend > 0f) drawWrapped(measurer, wrapped, cut, reveal.value * (1f - leave.value) * cut.blend)
                if (content < 1f) canvas.restore()
                if (isBacked) drawPath(outline, Palette.textBright.copy(alpha = ROW_EDGE), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
            .onGloballyPositioned { at ->
                card[0] = at.boundsInRoot()
                /* A card's top was counted off the list's children by index, and a row lays out more than one child, so the cards further down took another card's top and never met the Now pill; each card reports where it really stands. */
                if (Island.isCovered) cardTops[group.id] = at.positionInRoot().y / Island.density
                Island.onBlobsDrawn()
            }
            .pointerInput(group.id) {
                // A downward swipe anywhere above the row's centre opened the actions, so scrolling the list from a card's upper half opened them by accident; only a pull that starts on the icon opens them, down to open and up to close.
                /* The icon alone was too small a target to pull from; the whole strip down the card's left edge where it stands, and the same strip on the right, open the actions. */
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (Island.lockFocus.isFocused) return@awaitEachGesture
                    val cut = cut()
                    if (down.position.x / density < cut.width && down.position.y / density < cut.height) return@awaitEachGesture
                    /* A card folded around the clock or the Now pill opened its actions or unfolded its app from a pull meant to scroll it past them; while it is folded a pull only scrolls. */
                    val isWrapped = cut.width > 0f
                    val holdAt = down.uptimeMillis + Durations.HOLD
                    val startX = down.position.x / density
                    val startY = down.position.y / density
                    val edge = ICON_LEFT + ICON_SIZE + ICON_GRAB
                    val isOnEdge = startX < edge || startX > size.width / density - edge
                    val isOpen = bubble.expandedGroup == group.id
                    val clusterIds = currentCluster
                    val isFoldedHead = depth == 0 && currentHidden > 0
                    val isUnfoldedHead = depth == 0 && clusterIds.size > 1 && currentHidden == 0
                    val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    isPressing = true
                    var gesture = RowGesture.Undecided
                    var isArmed = false
                    var across = 0f
                    var vertical = 0f
                    var pullFrom = 0f
                    while (true) {
                        val event = if (gesture != RowGesture.Undecided) awaitPointerEvent()
                        else withTimeoutOrNull(maxOf(1L, holdAt - android.os.SystemClock.uptimeMillis())) { awaitPointerEvent() }
                        if (event == null) {
                            isPressing = false
                            bubble.openGroup(group, Offset(startX, startY))
                            do {
                                val rest = awaitPointerEvent()
                                rest.changes.forEach { it.consume() }
                            } while (rest.changes.any { it.pressed })
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val isTaken = change.isConsumed
                        /* The swipe was read inside the row it slides, so every pixel the row moved took as much off the finger's local position and the row lagged and jumped; the finger's travel is summed from its moves, which are measured in the same frame on both ends. */
                        across += change.positionChange().x / density
                        vertical += change.positionChange().y / density
                        tracker.addPosition(change.uptimeMillis, Offset(0f, vertical * density))
                        if (gesture == RowGesture.Undecided) {
                            /* Waiting for a rested finger before the edge pull meant a plain pull on the edge only scrolled, so the actions could not be opened at all; the edge's pull opens them at once again, and only the folded head waits for a rest so a drag over it still scrolls. */
                            val isRested = change.uptimeMillis - down.uptimeMillis > PULL_REST
                            gesture = when {
                                abs(across) > SWIPE_SLOP && abs(across) > abs(vertical) -> RowGesture.Across
                                !isWrapped && isOnEdge && !isOpen && vertical > SWIPE_SLOP -> RowGesture.Actions
                                !isWrapped && isOnEdge && isOpen && vertical < -SWIPE_SLOP -> RowGesture.Actions
                                !isWrapped && isRested && vertical > SWIPE_SLOP && isFoldedHead -> RowGesture.Pull
                                !isWrapped && isRested && vertical < -SWIPE_SLOP && isUnfoldedHead -> RowGesture.Pull
                                abs(vertical) > SWIPE_SLOP -> RowGesture.Scroll
                                else -> RowGesture.Undecided
                            }
                            if (gesture == RowGesture.Across) {
                                isDragging = true
                                scope.launch { trash.stop(); drag.stop(); snap.snapTo(0f) }
                            }
                            if (gesture == RowGesture.Pull) {
                                pullFrom = if (isFoldedHead) 0f else clusterSpan(clusterIds)
                                beginPull(bubble, entry.owner, isFoldedHead, pullFrom)
                                pullFrom -= vertical
                            }
                            if (gesture != RowGesture.Undecided) isPressing = false
                        }
                        if (gesture == RowGesture.Actions && (if (isOpen) -vertical else vertical) > ACTIONS_PULL) {
                            gesture = RowGesture.Spent
                            bubble.toggleGroup(group)
                        }
                        if (gesture == RowGesture.Pull) clusterReach = (pullFrom + vertical).coerceAtLeast(0f)
                        if (gesture != RowGesture.Scroll) change.consume()
                        if (gesture == RowGesture.Across) {
                            held = across
                            if (across != 0f && !isArmed) trashSide = kotlin.math.sign(across).toInt()
                            val shouldArm = abs(across) > SWIPE_DISMISS
                            if (shouldArm != isArmed) {
                                isArmed = shouldArm
                                /* Crossing the line only lit the trash, so nothing in the hand said the card would go; the card snaps a step further out with a tick, and snaps back with another when pulled under it. */
                                if (shouldArm) {
                                    Haptics.play(Haptic.Release)
                                    scope.launch { trash.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = TRASH_DAMPING, stiffness = TRASH_STIFFNESS)) }
                                    scope.launch { snap.animateTo(SWIPE_SNAP, androidx.compose.animation.core.spring(dampingRatio = SNAP_DAMPING, stiffness = SNAP_STIFFNESS)) }
                                } else {
                                    Haptics.play(Haptic.Tap)
                                    scope.launch { trash.animateTo(0f, tween(160, easing = Curves.leave)) }
                                    scope.launch { snap.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = SNAP_DAMPING, stiffness = SNAP_STIFFNESS)) }
                                }
                            }
                        }
                        if (!change.pressed) {
                            isPressing = false
                            if (gesture == RowGesture.Pull) settlePull(bubble, entry.owner, clusterIds, tracker.calculateVelocity().y / density, wasOpen = !isFoldedHead)
                            if (gesture == RowGesture.Across) {
                                val from = held + snap.value * trashSide
                                val side = kotlin.math.sign(from)
                                val isThrown = isArmed
                                scope.launch {
                                    drag.snapTo(from)
                                    snap.snapTo(0f)
                                    isDragging = false
                                    if (isThrown) {
                                        Haptics.play(Haptic.Dismiss)
                                        launch {
                                            trash.animateTo(TRASH_FLASH, tween(120, easing = Curves.powerTwoOut))
                                            trash.animateTo(0f, tween(200, easing = Curves.leave))
                                        }
                                        drag.animateTo(side * SWIPE_AWAY, tween(SWIPE_OUT, easing = Curves.powerTwoIn))
                                        collapse.animateTo(1f, tween(ROW_COLLAPSE, easing = SMOOTH))
                                        bubble.dismissGroup(group)
                                    } else drag.animateTo(0f, tween(210, easing = Curves.grow))
                                }
                            /* A short swipe under the slop still counted as a tap, so it opened the card with a tick; a finger that moved past TAP_SLOP is not a tap. */
                            } else if (gesture == RowGesture.Undecided && !isTaken && kotlin.math.hypot(across, vertical) <= TAP_SLOP) {
                                // A tap expanded the row and only a hold opened it, and a tap on an open row shut it again; a tap opens a single row and unfolds a folded group, which a second tap never folds.
                                if (isFoldedHead) unfoldCluster(bubble, entry.owner, clusterIds) else bubble.openGroup(group, Offset(startX, startY))
                            }
                            break
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = ROW_PADDING.dp)
            .graphicsLayer {
                val hazy = maxOf(1f - reveal.value, leave.value)
                alpha = reveal.value * (1f - leave.value) * ((unfolded() - UNFOLD_TEXT_FROM) / (1f - UNFOLD_TEXT_FROM)).coerceIn(0f, 1f) * (1f - cut().blend)
                scaleX = 1f - ROW_LEAVE_SHRINK * leave.value
                scaleY = scaleX
                translationY = -ROW_LEAVE_RISE * leave.value * density
                renderEffect = if (hazy > 0.01f) androidx.compose.ui.graphics.BlurEffect(hazy * CONTENT_BLUR * density, hazy * CONTENT_BLUR * density, androidx.compose.ui.graphics.TileMode.Decal) else null
            },
        content = {
        /* Rows after the first in an app's card had no icon at all, so a card of several senders read as one blurred block; each shows its sender's picture and the first keeps the app's. */
        val badge = if (isClusterStart) entry.appIcon ?: entry.icon else entry.icon ?: entry.appIcon
        val popping = Modifier.graphicsLayer {
            scaleX = iconPop.value
            scaleY = iconPop.value
            rotationZ = (1f - iconPop.value) * ICON_POP_TILT
        }
        if (badge != null) {
            Image(badge, null, popping.fillMaxWidth().fillMaxHeight().clip(CircleShape), contentScale = ContentScale.Crop)
        } else {
            Box(popping.fillMaxWidth().fillMaxHeight().clip(CircleShape).background(entry.accent), contentAlignment = Alignment.Center) {
                BasicText(entry.appName.ifEmpty { entry.app }.trim().take(1).uppercase(), style = type(0.9f, Palette.ground, appearance.headingFont))
            }
        }
        /* The text sizes followed the focus spring, so the card re-laid its text out every frame of the rise and the tap lagged; they change once, with the focus. */
        val lift = if (Island.isCovered && Island.lockFocus.isFocused && Island.lockFocus.cardId == group.id) 1f else 0f
        val age = agoText(group.entries.maxOf { it.postedAt })
        val ageStyle = type(0.68f, Palette.textMuted, appearance.headingFont, appearance.headingScale)
            // The name shared the header with a count chip and a +N chip, so a long app name was cut wherever the chips began; the name holds 90% fading over its last 5% and the age stands right-aligned in the last 10%.
            if (isClusterStart) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val reach = maxWidth * NAME_FADE_SHARE
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(NAME_SHARE)) {
                        RevealLabel(
                            entry.appName.ifEmpty { entry.app }.uppercase(),
                            type(0.68f + (FOCUS_NAME_SIZE - 0.68f) * lift, entry.accent, appearance.headingFont, appearance.headingScale, spacing = 0.14f, weight = FontWeight.Bold),
                            entry.accent,
                            70,
                            reach = reach,
                            isHeld = !isContentIn,
                        )
                    }
                    Box(Modifier.weight(1f - NAME_SHARE), contentAlignment = Alignment.CenterEnd) {
                        if (age.isNotEmpty()) BasicText(age, Modifier.wrapContentWidth(Alignment.End, unbounded = true).graphicsLayer { translationY = -headerShift }, style = ageStyle, maxLines = 1, softWrap = false)
                    }
                }
            }
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry.title.isNotEmpty()) {
                    val interval = if (isUnfolding) 0f else typeInterval(entry.title.length) * MENU_TYPE_SHARE
                    TypedText(entry.title, type(0.95f + (FOCUS_TITLE_SIZE - 0.95f) * lift, Palette.textBright, FontFamily.SansSerif, appearance.headingScale, lineHeight = 1.3f), 0, Modifier.weight(1f), interval = interval, isHeld = !isContentIn)
                } else Spacer(Modifier.weight(1f))
                if (!isClusterStart && age.isNotEmpty()) BasicText(age, Modifier.padding(top = 2.dp), style = ageStyle)
            }
            val lines = group.entries.flatMap { one ->
                if (one.messages.isNotEmpty()) one.messages.map { it.text } else listOf(one.text.ifEmpty { if (entry.title.isEmpty()) one.title else "" })
            }.filter { it.isNotEmpty() }
            if (lines.isNotEmpty()) {
                val interval = if (isUnfolding) 0f else typeInterval(lines.sumOf { it.length }) * MENU_TYPE_SHARE
                var typedBefore = 0
                Column(Modifier.padding(top = (4f + FOCUS_TITLE_GAP * lift).dp), verticalArrangement = Arrangement.spacedBy(3.2.dp)) {
                    lines.forEach { line ->
                        TypedText(
                            line,
                            type(0.86f + (FOCUS_BODY_SIZE - 0.86f) * lift, Palette.textBody, FontFamily.SansSerif, appearance.contentScale, lineHeight = 1.45f),
                            (typedBefore * interval).toInt(),
                            interval = interval,
                            isHeld = !isContentIn,
                        )
                        typedBefore += line.length
                    }
                }
            }
            if (isExpanded) {
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.4.dp), verticalArrangement = Arrangement.spacedBy(6.4.dp)) {
                    group.head.actions.forEachIndexed { index, action ->
                        PillButton(action.title, index == 0, entry.accent, appearance) { bubble.groupAction(group, action) }
                    }
                    val link = group.entries.firstNotNullOfOrNull { it.link }
                    if (link != null) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        PillButton("Open link", false, entry.accent, appearance) {
                            Haptics.play(Haptic.Tap)
                            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            bubble.toClosed()
                        }
                    }
                    PillButton("Dismiss", group.head.actions.isEmpty(), entry.accent, appearance) {
                        Haptics.play(Haptic.Dismiss)
                        bubble.dismissGroup(group)
                    }
                }
            }
        }
        },
    ) { measurables, constraints ->
        /* A focused card kept the small icon beside its text; the icon grows, the app's name centres on it and the title and body move down to start under it. */
        val held = if (Island.isCovered && Island.lockFocus.cardId == group.id) Island.lockFocus.progress.coerceIn(0f, 1f) else 0f
        val width = constraints.maxWidth
        val iconSide = ((ICON_SIZE + (FOCUS_ICON_SIZE - ICON_SIZE) * held) * density).roundToInt()
        val beside = iconSide + ICON_GAP.dp.roundToPx()
        val icon = measurables.first().measure(androidx.compose.ui.unit.Constraints.fixed(iconSide, iconSide))
        val header = if (isClusterStart) measurables[1].measure(androidx.compose.ui.unit.Constraints.fixedWidth((width - beside).coerceAtLeast(0))) else null
        val bodyX = (beside * (1f - held)).roundToInt()
        val body = measurables.last().measure(androidx.compose.ui.unit.Constraints.fixedWidth((width - bodyX).coerceAtLeast(0)))
        val headerHeight = header?.height ?: 0
        val headerY = ((iconSide - headerHeight) / 2f * held).roundToInt()
        /* The age rode down with the name as it centred on the grown icon, so it left the card's top right corner; it is held back up by as much. */
        headerShift = headerY.toFloat()
        val restBodyY = if (header != null) headerHeight + HEADER_GAP.dp.roundToPx() else 0
        val bodyY = (restBodyY + (iconSide + FOCUS_BODY_GAP.dp.roundToPx() - restBodyY) * held).roundToInt()
        val total = maxOf(iconSide, headerY + headerHeight, bodyY + body.height)
        layout(width, minOf(total, constraints.maxHeight)) {
            icon.place(0, 0)
            header?.place(beside, headerY)
            body.place(bodyX, bodyY)
        }
    }
        if (hidden > 0) Column(Modifier.zIndex(-1f).fillMaxWidth().graphicsLayer { translationX = offset() * density }.padding(top = CLUSTER_SEAM.dp)) {
            for (layer in 1..minOf(hidden, STACK_LAYERS)) Box(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        val out = stackOut[layer - 1].value
                        alpha = out.coerceIn(0f, 1f)
                        translationY = -(1f - out) * (CLUSTER_SEAM + layer * STACK_PEEK) * density
                    }
                    .padding(horizontal = (STACK_INSET * layer).dp)
                    .height(STACK_PEEK.dp)
                    .clip(RoundedCornerShape(bottomStart = STACK_PEEK.dp, bottomEnd = STACK_PEEK.dp))
                    .background(if ((isRevealed || !isDropped) && isOut) cardFill().copy(alpha = cardFill().alpha * STACK_SHARE) else Color.Transparent),
            )
        }
        }
    }
}

/* Cards scaled out of Main with their text already drawn and flew home as separate small pills, so the menu never read as Main's own glass; each card's silhouette drops out of Main as liquid and grows into place before its content blurs in, and on close the content blurs out and the silhouettes narrow, rise and squash into Main as one merge. The first cut waited 40ms before dropping, stood the settled silhouettes blank for a quarter second, blurred the card's backing into a frosted halo while the backing and silhouette crossfaded, typed the body only after the title, and lifted Main off the top edge on arrival; the drop starts at once on a stiffer spring, only the content blurs in over the silhouette and the backing takes over in one frame, title and body type together in half the time, and Main only swells. */
const val DROP_DAMPING = 0.6f
const val DROP_STIFFNESS = 520f
const val DROP_WIDTH = 36f
const val DROP_HEIGHT = 18f
const val DROP_REVEAL_AT = 140
const val DROP_REVEAL = 140
private const val MENU_TYPE_SHARE = 0.75f
private const val CONTENT_IN_AT = 0.8f
private const val DROP_LIMIT = 6
private const val CONTENT_BLUR = 10f

/* The rows waited for the menu's glass to grow before arriving; the menu has no glass of its own now, so they arrive at once. */
private const val ROW_ENTER_DELAY = 60
private const val ROW_STAGGER = 40
private const val ROW_STAGGER_LIMIT = 10
private const val SWIPE_SLOP = 10f
private const val TAP_SLOP = 4f
private const val ICON_POP_AFTER = 110L
private const val ICON_POP_DAMPING = 0.48f
private const val ICON_POP_STIFFNESS = 340f
private const val ICON_POP_TILT = -75f
private const val SWIPE_DISMISS = 72f
private val ROW_CLIP = object : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        androidx.compose.ui.graphics.Outline.Rectangle(Rect(-size.width * 2f, 0f, size.width * 3f, size.height))
}
private const val SWIPE_SNAP = 26f
private const val SNAP_DAMPING = 0.55f
private const val SNAP_STIFFNESS = 700f
private const val ARRIVE_DAMPING = 0.68f
private const val ARRIVE_STIFFNESS = 420f
private const val SWIPE_AWAY = 400f
private const val SWIPE_OUT = 200
private const val ROW_COLLAPSE = 220
/* The whole menu only faded on close, so each card's text hung in place while its silhouette had already started home; each card's content leaves on its own, shrinking and rising toward Main as it blurs out, and the silhouettes travel home in 280ms instead of 400. */
private const val ROW_LEAVE = 110
private const val ROW_LEAVE_SHRINK = 0.08f
private const val ROW_LEAVE_RISE = 10f
private const val PULL_PROJECTION = 0.12f
private const val PULL_DAMPING = 0.85f
private const val PULL_STIFFNESS = 500f
private const val CLUSTER_UNFOLD = 300
private const val ICON_LEFT = 12f
private const val ICON_SIZE = 40f
private const val FOCUS_ICON_SIZE = 46f
private const val FOCUS_BODY_GAP = 10f
private const val FOCUS_NAME_SIZE = 1.15f
private const val FOCUS_TITLE_SIZE = 1.04f
private const val FOCUS_BODY_SIZE = 0.94f
private const val FOCUS_TITLE_GAP = 6f
private const val ICON_GRAB = 8f
private const val ACTIONS_PULL = 26f
private const val PULL_REST = 180L
private const val DROP_SHOWN = 0.5f
private const val LOCK_STAGGER_SPAN = 90f
private const val LOCK_RISE = 44f
private const val LOCK_POP_SCALE = 0.08f
private const val LOCK_POP_DAMPING = 0.62f
private const val LOCK_POP_STIFFNESS = 320f
private const val NAME_SHARE = 0.9f
private const val NAME_FADE_SHARE = 0.05f
private const val UNFOLD_TEXT_FROM = 0.5f
private val SMOOTH = CubicBezierEasing(0.2f, 1f, 0.35f, 1f)
private const val STACK_TUCK = 160
private const val STACK_STAGGER = 60L
private const val STACK_DAMPING = 0.45f
private const val STACK_STIFFNESS = 420f
private const val TRASH_SIZE = 22f
private const val TRASH_INSET = 22f
private const val TRASH_TRAVEL = 14f
private const val TRASH_PEEK = 0.4f
private const val TRASH_FLASH = 1.35f
private const val TRASH_DAMPING = 0.45f
private const val TRASH_STIFFNESS = 520f
private const val ROW_CEILING_SHARE = 0.2f
private const val ROW_PADDING = 12.8f
const val ROW_RESIZE = 300
private const val CLUSTER_GAP = 10f
private const val MENU_FADE = 110
private const val HOMING_STAGGER = 20L
private const val HOMING_MILLISECONDS = 280
private const val HOMING_HOLD = 0.1f
private const val FLUNG_MILLISECONDS = 190
private const val FLUNG_SINK = 0.6f
private const val FLUNG_DEPTH = 0.3f
private const val SYSTEM_NARROW_SHARE = 0.3f
private const val MENU_DROP = 420
private const val STACK_INSET = 16f
private const val STACK_PEEK = 6f
/* A folded card showed one peeking edge however many it hid, and its rows unfolded as one squashed strip with flattened corners; it shows an edge per hidden card up to three, each unfolding row grows out of its own edge with its corners sized to its height, and the rows under it are pushed down. */
private const val STACK_LAYERS = 2
private const val LIST_FOOT = 8f
private const val STACK_SHARE = 0.68f
private const val ROW_PRESS_DARKEN = 0.12f
private const val ROW_EDGE = 0.07f
/* At 1.2 the cards under the status bar read as smudged once they reached it; the blur is half that. */
private const val LOCK_DEPTH_BLUR = 0.6f
/* The cut opened at the clock's full width the moment a card touched it, so a card near the clock either wrapped or did not with nothing between; the cut's width grows with how deep the card has gone over CUT_RAMP, from nothing. */
private const val CUT_RAMP = 72f
private const val CUT_BLEND_IN = 6f
private const val WRAP_GAP = 14f
private const val WRAP_SINK = 28f
private const val WRAP_SOFT = 10f
private const val NAME_FADE = 16f
private const val END_BOUNCE_DAMPING = 0.42f
private const val END_BOUNCE_STIFFNESS = 260f
private const val END_BOUNCE_STAGGER = 25L
/* Mirrors the list's own paddings: the outer column's 6.4 and each row's 5.6. */
private const val LIST_INSET = 6.4f + 5.6f

/* The list stopped at the status bar and above the Now pill, so the cards could never use the screen and flow past the clock or the pill; it runs from the status bar down to the Now pill, fading at the top from the date and weather line's foot to LOCK_EDGE_GAP. */
private const val LOCK_EDGE_FADE = 48f
private const val LOCK_EDGE_GAP = 6f
private const val CUT_PANE = "#cut"

/* The lock cover's cards wore a white frost of their own and read as a different kind of pill; they take the fill every other pill takes. */
private fun cardFill(): Color = Island.appearance.pillFill

/* The list and its blur panes ended where the bottom fade did, so a card whose middle had not yet faded was sliced across its lower half; on the cover they reach a whole card's height past the fade. */
private fun listFoot(): Float = if (Island.isCovered) (Island.bubble.lockFoot() - Island.bubble.clearTop()).coerceAtLeast(0f) + Island.screenHeight * ROW_CEILING_SHARE else LIST_FOOT

/* The list's viewport reached the top of the screen behind the clock, so a list shorter than that had nothing to scroll and every drag rubber-banded back; on the cover it ends where the cards are whole again. */
/* The top fade began a fixed LOCK_EDGE_FADE under the edge, partway down the weather; it begins at the date and weather line's foot. */
fun lockClearTop() = lockLineBottom() ?: (lockFadeGone() + LOCK_EDGE_FADE)

private fun lockFadeGone(): Float = LOCK_EDGE_GAP

private fun heightFade(bubble: MainBubble, centre: Float): Float {
    if (!Island.isCovered) return 1f
    return ((centre - lockFadeGone()) / (lockClearTop() - lockFadeGone())).coerceIn(0f, 1f) * footFade(bubble, centre)
}

private fun footFade(bubble: MainBubble, centre: Float): Float {
    if (!Island.isCovered) return 1f
    return if (centre <= bubble.lockFoot()) 1f else 0f
}

/* A blur pane cannot fade, so one reaching into a fade band stood there sharp while the card over it faded and the card read as not fading at all; the pane ends where either fade begins and only thins out once less than its corners is left. */
private fun clipGlass(bubble: MainBubble, rect: Rect, id: String): Rect? {
    val density = Island.density
    val isHeld = Island.lockFocus.cardId == id && Island.lockFocus.progress > 0f
    val ceiling = if (Island.isCovered) lockClearTop() else bubble.listCeiling()
    val floor = if (Island.isCovered && !isHeld) bubble.lockFoot() else bubble.clearTop() - bubble.systemOffset() + listFoot()
    val clipped = Rect(rect.left, maxOf(rect.top, ceiling * density), rect.right, minOf(rect.bottom, floor * density))
    return if (clipped.height <= 0f || clipped.width <= 0f) null else clipped
}

/* A card stepping back for a held one only faded, and its blur pane kept the card's full box until the fade was nearly done; it shrinks as it leaves, and its pane, read off its drawn box, shrinks with it. */
private fun steppedBack(id: String): Float {
    val focus = Island.lockFocus
    return if (focus.cardId == null || focus.cardId == id) 1f else 1f - LockFocus.FOCUS_SHRINK * focus.progress.coerceIn(0f, 1f)
}

private fun glassShown(height: Float): Float = if (Island.isCovered) (height / (ROW_CORNER.value * 2f)).coerceIn(0f, 1f) else 1f

private class Cut(val width: Float, val height: Float, val blend: Float)

private val NO_CUT = Cut(0f, 0f, 0f)

private val cardTops = androidx.compose.runtime.mutableStateMapOf<String, Float>()

private fun smooth(value: Float): Float {
    val clamped = value.coerceIn(0f, 1f)
    return clamped * clamped * (3f - 2f * clamped)
}

/* A card reaching the clock only narrowed, so its text rewrapped taller and was cut off at its height cap; the card keeps its box and its height and the clock's corner is cut out of it. */
/* The cut stood around the clock's resting box, so under the unlock pull the cards wrapped a corner the clock had already left; it follows the clock as it is drawn. */
private fun cutOf(id: String, isExpanded: Boolean): Cut {
    if (!Island.isCovered || isExpanded) return NO_CUT
    val top = cardTops[id] ?: return NO_CUT
    val clock = lockClockDrawn()
    if (clock.isEmpty) return NO_CUT
    val release = 1f - Island.lockFocus.progress.coerceIn(0f, 1f)
    val cardLeft = Island.screenWidth / 2f - MainBubble.GROWN_WIDTH / 2f + LIST_INSET
    val depth = (clock.bottom + WRAP_GAP - top) * release
    if (depth <= 0f) return NO_CUT
    val width = (clock.right + WRAP_GAP - cardLeft).coerceAtLeast(0f) * smooth(depth / CUT_RAMP)
    if (width <= 0f) return NO_CUT
    return Cut(width, depth, smooth(minOf(depth, width) / CUT_BLEND_IN))
}
private const val CLUSTER_SEAM = 2.4f

/* Cards of one app squared their touching corners to 7 and rounded them back as the cluster folded and unfolded, which flickered mid-motion; every card keeps the one radius. */
private val ROW_CORNER = 22.dp

private class WrapText(
    val name: String,
    val age: String,
    val title: String,
    val lines: List<String>,
    val badge: androidx.compose.ui.graphics.ImageBitmap?,
    val letter: String,
    val accent: Color,
    val nameStyle: androidx.compose.ui.text.TextStyle,
    val ageStyle: androidx.compose.ui.text.TextStyle,
    val titleStyle: androidx.compose.ui.text.TextStyle,
    val bodyStyle: androidx.compose.ui.text.TextStyle,
    val letterStyle: androidx.compose.ui.text.TextStyle,
)

private fun cutOutline(size: androidx.compose.ui.geometry.Size, cutWidth: Float, cutHeight: Float, radius: Float): androidx.compose.ui.graphics.Path {
    val path = androidx.compose.ui.graphics.Path()
    val width = size.width
    val height = size.height
    if (cutHeight <= 0.5f || cutWidth <= 0.5f) {
        path.addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, width, height, androidx.compose.ui.geometry.CornerRadius(minOf(radius, height / 2f))))
        return path
    }
    val corners = if (cutHeight >= height - 0.5f) listOf(Offset(cutWidth, 0f), Offset(width, 0f), Offset(width, height), Offset(cutWidth, height))
    else listOf(Offset(cutWidth, 0f), Offset(width, 0f), Offset(width, height), Offset(0f, height), Offset(0f, cutHeight), Offset(cutWidth, cutHeight))
    corners.forEachIndexed { index, corner ->
        val before = corners[(index + corners.size - 1) % corners.size]
        val after = corners[(index + 1) % corners.size]
        val round = minOf(radius, (before - corner).getDistance() / 2f, (after - corner).getDistance() / 2f)
        val start = corner + (before - corner) / (before - corner).getDistance() * round
        val end = corner + (after - corner) / (after - corner).getDistance() * round
        if (index == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
        val pull = 0.5523f
        path.cubicTo(start.x + (corner.x - start.x) * pull, start.y + (corner.y - start.y) * pull, end.x + (corner.x - end.x) * pull, end.y + (corner.y - end.y) * pull, end.x, end.y)
    }
    path.close()
    return path
}

/* The card's content crossfaded between its own layout and a second one drawn around the cut, so nothing moved, it only faded; one layout is drawn that equals the card's own with no cut and follows the cut continuously, the icon sinking to the card's foot with the name beside it, or sliding out to the cut's right when there is no room under it. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWrapped(measurer: androidx.compose.ui.text.TextMeasurer, text: WrapText, cut: Cut, alpha: Float) {
    val sideX = WRAP_PAD.dp.toPx()
    val sideY = ROW_PADDING.dp.toPx()
    val icon = ICON_SIZE.dp.toPx()
    val iconGap = ICON_GAP.dp.toPx()
    val footGap = WRAP_FOOT_GAP.dp.toPx()
    val soft = WRAP_SOFT.dp.toPx()
    val cutWidth = cut.width.dp.toPx()
    val cutBottom = cut.height.dp.toPx()
    val right = size.width - sideX
    val footTop = (size.height - sideY - icon).coerceAtLeast(sideY)
    val fits = smooth((size.height - cutBottom - icon - sideY * 2f) / WRAP_FOOT_BLEND.dp.toPx())
    val sink = smooth(cutBottom / WRAP_SINK.dp.toPx()) * fits
    val iconLeft = sideX + cutWidth * (1f - fits)
    val iconTop = sideY + (footTop - sideY) * sink
    val columnLeft = iconLeft + icon + iconGap
    fun beside(top: Float, height: Float, from: Float, to: Float, edge: Float, base: Float): Float {
        val share = smooth((minOf(top + height, to) - maxOf(top, from)) / minOf(height, soft))
        return base + (maxOf(base, edge) - base) * share
    }
    drawBadge(measurer, text, Offset(iconLeft, iconTop), icon, alpha)
    val age = if (text.age.isEmpty()) null else measurer.measure(text.age, text.ageStyle, softWrap = false, maxLines = 1)
    val name = if (text.name.isEmpty()) null else measurer.measure(text.name, text.nameStyle, softWrap = false, maxLines = 1)
    val headerHeight = if (name != null) maxOf(name.size.height, age?.size?.height ?: 0).toFloat() else 0f
    val headerTop = sideY + (iconTop + icon / 2f - headerHeight / 2f - sideY) * sink
    var bandTop = headerTop
    var bandBottom = headerTop
    if (name != null) {
        val headerLeft = beside(headerTop, headerHeight, 0f, cutBottom, cutWidth + sideX, columnLeft)
        if (age != null) drawText(age, topLeft = Offset(right - age.size.width, headerTop + (headerHeight - age.size.height) / 2f), alpha = alpha)
        drawFaded(name, Offset(headerLeft, headerTop), (right - headerLeft - (age?.size?.width ?: 0) - footGap).coerceAtLeast(0f), alpha)
        bandTop = headerTop - (headerTop - (iconTop - footGap)) * sink
        bandBottom = headerTop + headerHeight + HEADER_GAP.dp.toPx()
    }
    val base = columnLeft + (sideX - columnLeft) * sink
    var isFirst = true
    val place: (Float, Float) -> FloatArray = { from, height ->
        val top = if (name != null && from + height > bandTop && from < bandBottom) bandBottom else from
        var left = beside(top, height, 0f, cutBottom, cutWidth + sideX, base)
        left = beside(top, height, iconTop - footGap * sink, iconTop + icon, columnLeft, left)
        var lineRight = right
        if (name == null && age != null && isFirst) {
            val nudge = 2.dp.toPx()
            drawText(age, topLeft = Offset(right - age.size.width, top + nudge + (iconTop + icon / 2f - age.size.height / 2f - top - nudge) * sink), alpha = alpha)
            lineRight = right - (age.size.width + footGap) * (1f - sink)
        }
        isFirst = false
        floatArrayOf(top, left, lineRight)
    }
    val bottom = size.height - sideY
    var top = sideY
    if (text.title.isNotEmpty()) top = flowParagraph(measurer, text.title, text.titleStyle, top, bottom, alpha, place) + BODY_GAP.dp.toPx()
    text.lines.forEach { line -> top = flowParagraph(measurer, line, text.bodyStyle, top, bottom, alpha, place) + LINE_GAP.dp.toPx() }
}

/* The name was cut off where the age began; text that runs out of room fades. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFaded(layout: androidx.compose.ui.text.TextLayoutResult, at: Offset, reach: Float, alpha: Float) {
    if (layout.size.width <= reach) {
        drawText(layout, topLeft = at, alpha = alpha)
        return
    }
    if (reach <= 0f) return
    val box = Rect(at.x, at.y, at.x + reach, at.y + layout.size.height)
    drawContext.canvas.saveLayer(box, androidx.compose.ui.graphics.Paint())
    clipRect(box.left, box.top, box.right, box.bottom) { drawText(layout, topLeft = at, alpha = alpha) }
    val fade = minOf(NAME_FADE.dp.toPx(), reach)
    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = box.right - fade, endX = box.right), Offset(box.right - fade, box.top), androidx.compose.ui.geometry.Size(fade, box.height), blendMode = BlendMode.DstIn)
    drawContext.canvas.restore()
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBadge(measurer: androidx.compose.ui.text.TextMeasurer, text: WrapText, at: Offset, side: Float, alpha: Float) {
    val circle = androidx.compose.ui.graphics.Path().apply { addOval(Rect(at, androidx.compose.ui.geometry.Size(side, side))) }
    clipPath(circle) {
        val badge = text.badge
        if (badge != null) {
            val square = minOf(badge.width, badge.height)
            drawImage(
                badge,
                srcOffset = androidx.compose.ui.unit.IntOffset((badge.width - square) / 2, (badge.height - square) / 2),
                srcSize = androidx.compose.ui.unit.IntSize(square, square),
                dstOffset = androidx.compose.ui.unit.IntOffset(at.x.roundToInt(), at.y.roundToInt()),
                dstSize = androidx.compose.ui.unit.IntSize(side.roundToInt(), side.roundToInt()),
                alpha = alpha,
            )
        } else {
            drawRect(text.accent, at, androidx.compose.ui.geometry.Size(side, side), alpha = alpha)
            val letter = measurer.measure(text.letter, text.letterStyle)
            drawText(letter, topLeft = Offset(at.x + (side - letter.size.width) / 2f, at.y + (side - letter.size.height) / 2f), alpha = alpha)
        }
    }
}

/* Each line is broken at the width free at its own height, so the lines beside the cut or the icon stop at them and the rest run the card's full width; a line that no longer fits fades by how much of it is left. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.flowParagraph(measurer: androidx.compose.ui.text.TextMeasurer, paragraph: String, style: androidx.compose.ui.text.TextStyle, from: Float, bottom: Float, alpha: Float, place: (Float, Float) -> FloatArray): Float {
    val lineHeight = measurer.measure("A", style).getLineBottom(0)
    var offset = 0
    var top = from
    while (offset < paragraph.length && top < bottom) {
        val (lineTop, left, right) = place(top, lineHeight)
        top = lineTop
        if (top >= bottom) break
        val width = (right - left).roundToInt().coerceAtLeast(1)
        val layout = measurer.measure(paragraph.substring(offset, minOf(paragraph.length, offset + WRAP_CHUNK)), style, constraints = androidx.compose.ui.unit.Constraints(maxWidth = width))
        val height = layout.getLineBottom(0)
        val fits = ((bottom - top) / height).coerceIn(0f, 1f)
        clipRect(0f, top, size.width, top + height) { drawText(layout, topLeft = Offset(left, top), alpha = alpha * (if (fits < 1f) fits * fits else 1f)) }
        offset += layout.getLineEnd(0).coerceAtLeast(1)
        top += height
    }
    return top
}

private const val WRAP_TEXT_CACHE = 48
private const val WRAP_CHUNK = 160
private const val WRAP_PAD = 12f
private const val ICON_GAP = 13.6f
private const val HEADER_GAP = 3.2f
private const val BODY_GAP = 4f
private const val LINE_GAP = 3.2f
private const val WRAP_FOOT_GAP = 8f
private const val WRAP_FOOT_BLEND = 24f
