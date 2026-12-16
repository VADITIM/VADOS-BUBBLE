package com.v.island.bubble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Color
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
import com.v.island.vas.pressable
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
        delay((DIVIDER_OPEN * DIVIDER_NAME_AT).toLong())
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
            bubble.openedSystem = null
            bubble.systemDetail = 0f
            bubble.nowEase = null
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
    val isCovered = Island.bubble.isLockList
    /* isDropping is only set by an effect a frame after the menu opens, so on the cover that first frame eased the top over GROW from wherever the menu last stood, and the cards came in from the top or from a different height each wake; the opening frame snaps. */
    var wasOpen by remember { mutableStateOf(false) }
    val isOpening = isOpen && !wasOpen
    if (isOpen != wasOpen) wasOpen = isOpen
    val top = animateFloatAsState(
        frame.top,
        when {
            isOpening -> androidx.compose.animation.core.snap()
            /* The top eased after a card's growing actions on its own curve, so the card lagged its own glass and its corners bent mid-way; while a card opens or closes the top moves with the row. */
            isCovered && (bubble.isCoverHeld || Island.lockMenu > 0f) -> androidx.compose.animation.core.snap()
            isCovered && !isDropping -> tween(NowBubble.GROW, easing = Curves.grow)
            else -> androidx.compose.animation.core.snap()
        },
        label = "menuTop",
    )
    val nowTop = bubble.nowTop()
    val lastNowTop = remember { floatArrayOf(nowTop) }
    LaunchedEffect(nowTop) {
        val from = lastNowTop[0]
        lastNowTop[0] = nowTop
        if (!isOpen || from == nowTop || from == Float.MAX_VALUE || nowTop == Float.MAX_VALUE) {
            bubble.nowEase = null
            if (isOpen) bubble.fitNotifications()
            return@LaunchedEffect
        }
        androidx.compose.animation.core.animate(bubble.nowEase ?: from, nowTop, animationSpec = tween(NowBubble.GROW, easing = Curves.bubble)) { value, _ ->
            bubble.nowEase = value
            bubble.fitNotifications()
        }
        bubble.nowEase = null
        bubble.fitNotifications()
    }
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

private fun pulledOutline(rest: Rect, pill: Frame, share: Float, stretch: Float, x: Float, y: Float): Rect {
    val stretched = stretch * LockSwipe.CARD_STRETCH
    val wide = (rest.width + (pill.width - rest.width) * Curves.powerTwoOut.transform(share)) * (1f - stretched / 2f)
    val tall = (rest.height + (pill.height - rest.height) * Curves.powerTwoIn.transform(share)) * (1f + stretched)
    return Rect(x - wide / 2f, y - tall / 2f, x + wide / 2f, y + tall / 2f)
}

@Composable
private fun HomingPill(bubble: MainBubble, card: Rect, index: Int, isLast: Boolean) {
    val travel = remember { Animatable(0f) }
    val isSystem = remember { bubble.systemBounds.values.any { it == card } }
    /* A swiped-away Alert drifted home on the same slow, held flight as a timed-out one, so the swipe's throw died under the finger; it shoots on at once, faster, and sinks deeper into Main, which takes the hit with a quick dip. */
    val isFlung = remember { bubble.isHomingFlung }
    val isPulled = remember { bubble.isHomingPulled }
    val pulled = remember { bubble.homingPulls.getOrNull(index) }
    LaunchedEffect(Unit) {
        /* The released unlock pull handed its cards to a staggered flight that set off from rest on its own clock, so the throw stopped and a second animation began; a pulled card flies on as the same spring with the speed the pull left it. */
        if (isPulled) {
            val pill = bubble.target()
            val distance = (card.center.y - pill.top - pill.height / 2f).coerceAtLeast(1f)
            val stiffness = LockSwipe.CARD_STIFFNESS / (1f + distance / LockSwipe.CARD_LAG_REACH)
            val speed = maxOf(pulled?.speed ?: 0f, Island.lockSwipe.flick) / distance
            launch { travel.animateTo(1f, androidx.compose.animation.core.spring(LockSwipe.CARD_DAMPING, stiffness), initialVelocity = speed) }
            androidx.compose.runtime.snapshotFlow { travel.value }.first { it >= 1f }
            if (isLast) {
                bubble.land()
                bubble.homing = emptyList()
            }
            return@LaunchedEffect
        }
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
        val density = Island.density
        /* The release flew the card home on straight lines from its pulled size, while the pull had kept its height until late, so the card squashed flat the moment the finger lifted; it keeps the pull's own outline, running its share on to Main and stretching by its live speed. */
        if (pulled != null) {
            val homeY = pill.top + pill.height / 2f
            val stretch = (travel.velocity * (card.center.y - homeY) / LockSwipe.CARD_STRETCH_SPEED).coerceIn(-1f, 1f)
            val shape = pulledOutline(pulled.rest, pill, pulled.share + (1f - pulled.share) * progress, stretch, card.center.x + (Island.screenWidth / 2f + pill.shift - card.center.x) * progress, card.center.y + (homeY - card.center.y) * progress)
            return@Blob BlobShape(Rect(shape.left * density, shape.top * density, shape.right * density, shape.bottom * density), minOf(shape.height / 2f, 22f) * density, bubble.border())
        }
        /* A system notice narrowed across the whole flight, so it stayed wide most of the way home; it snaps narrow first and travels as a small pill. */
        val narrow = Curves.powerTwoOut.transform(if (isSystem) (progress / SYSTEM_NARROW_SHARE).coerceAtMost(1f) else progress)
        val rise = if (isPulled) progress else (if (isFlung) Curves.powerTwoOut else Curves.sweep).transform(progress)
        val squash = if (isPulled) progress else (if (isFlung) Curves.powerTwoOut else Curves.powerTwoIn).transform(progress)
        val sink = if (isFlung) FLUNG_SINK else 1f
        val wide = card.width + (pill.width * sink - card.width) * narrow
        val tall = card.height + (pill.height * sink - card.height) * squash
        val x = card.center.x + (Island.screenWidth / 2f + pill.shift - card.center.x) * rise
        val y = card.center.y + (pill.top + pill.height * (if (isFlung) FLUNG_DEPTH else 0.5f) - card.center.y) * rise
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
        /* The list's position was kept in a plain array, so when the menu settled after the wake its fade mask was never redrawn and stayed where the list had stood, fading the top and bottom cards until the next wake; it is state, so the mask follows the list. */
        var origin by remember { mutableStateOf(Offset.Zero) }
        Column(Modifier.fillMaxWidth().weight(1f).layout { measurable, constraints ->
            val menu = bubble.menuFrame()
            val above = ((menu.top + MainBubble.MENU_LIST_TOP).coerceAtLeast(0f) * density).roundToInt()
            val below = ((bubble.listBottom() - menu.top - menu.height + listFoot()).coerceAtLeast(0f) * density).roundToInt()
            val side = (Island.screenWidth * density).roundToInt()
            bubble.listOverflow = above + below
            val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + above + below, maxHeight = constraints.maxHeight + above + below, minWidth = constraints.minWidth + side * 2, maxWidth = constraints.maxWidth + side * 2))
            layout(placeable.width - side * 2, placeable.height - above - below) { placeable.place(-side, -above) }
        }.graphicsLayer {
            if (!bubble.isLockList) compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
        }.drawWithContent {
            drawContent()
            if (bubble.isLockList) return@drawWithContent
            val fade = LIST_FOOT * density
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height), Offset(0f, size.height - fade), androidx.compose.ui.geometry.Size(size.width, fade), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
        }.onGloballyPositioned { at ->
            val position = at.positionInRoot()
            origin = Offset(position.x / Island.density, position.y / Island.density)
        }.pointerInput(bubble) {
            /* The list's overflow past the menu's box stood over the shield but answered nothing, so a tap or a drag in the frost above the system notices was swallowed; a touch there is the menu's own, scrolling it or closing it on a tap off the cards. */
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (Island.lockFocus.isFocused) return@awaitEachGesture
                val density = Island.density
                val menu = bubble.menuFrame()
                val x = down.position.x / density + origin.x
                val y = down.position.y / density + origin.y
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
                    if (!change.isConsumed) bubble.onMove(change.position.x / density + origin.x, change.position.y / density + origin.y)
                }
            }
        }.verticalScroll(bubble.notificationsScroll, enabled = false).layout { measurable, constraints ->
            val menu = bubble.menuFrame()
            val above = ((menu.top + MainBubble.MENU_LIST_TOP).coerceAtLeast(0f) * density).roundToInt()
            val below = ((bubble.listBottom() - menu.top - menu.height + listFoot()).coerceAtLeast(0f) * density).roundToInt()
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
                    if (depth == 0 && cluster.size > 1) key("divider-$app") { ClusterDivider(bubble, group.head, app in bubble.unfoldedApps) }
                    key(group.id) { NotificationRow(bubble, group, index == shown.lastIndex, depth, isClusterEnd, cluster, hidden, appearance) }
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
private fun NotificationRow(bubble: MainBubble, group: NoticeGroup, isLast: Boolean, depth: Int, isClusterEnd: Boolean, cluster: List<String>, hidden: Int, appearance: Appearance) {
    val entry = group.head
    val isClusterStart = depth == 0
    /* Unfolding a folded card mounted its hidden rows as if the menu had just opened, so they dropped out of the punch hole although they were stacked behind the tapped card; they slide down out from under it with their text already written. */
    val isUnfolding = remember { pulledCluster == entry.owner && depth > 0 }
    val isArriving = remember { bubble.arrival == group.id }
    val isShotIn = remember { Island.bubble.isLockList && bubble.shot == group.id }
    // The pull was a 0–1 share of a fixed 150dp, staggered per row, so the rows lagged the finger and the settle jumped the rest; each hidden row opens by the finger's distance against the real heights of the rows above it.
    fun unfolded(): Float {
        if (depth == 0 || pulledCluster != entry.owner) return 1f
        val own = unfoldedHeights[group.id] ?: return 0f
        val above = cluster.subList(1, depth.coerceAtMost(cluster.size)).sumOf { (unfoldedHeights[it] ?: 0f).toDouble() }.toFloat()
        return ((clusterReach - above) / own).coerceIn(0f, 1f)
    }
    val currentHidden by androidx.compose.runtime.rememberUpdatedState(hidden)
    val currentCluster by androidx.compose.runtime.rememberUpdatedState(cluster)
    var isContentIn by remember { mutableStateOf(isUnfolding || isArriving || isShotIn) }
    var hasEntered by remember { mutableStateOf(false) }
    val slide = remember { Animatable(if (isArriving && !Island.bubble.isLockList) -1f else 0f) }
    val rise = remember { Animatable(if (isUnfolding || isShotIn || (isArriving && !Island.bubble.isLockList)) 1f else 0f) }
    val shotFlight = remember { Animatable(1f) }
    val shotPop = remember { Animatable(0f) }
    val shotContent = remember { Animatable(if (isShotIn) 0f else 1f) }
    /* A second notification from the app whose card was newest on the lock screen rose in as a card of its own and pushed the first up; a pill shoots out of the Now pill into that card, and its content changes on a pop where it stands. */
    LaunchedEffect(bubble.shotRound) {
        if (bubble.shot != group.id) return@LaunchedEffect
        bubble.shot = null
        shotContent.snapTo(0f)
        shotFlight.snapTo(0f)
        shotFlight.animateTo(1f, tween(SHOT_FLIGHT, easing = Curves.open))
        launch { shotContent.animateTo(1f, tween(SHOT_CONTENT_IN, easing = Curves.powerTwoOut)) }
        shotPop.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = SHOT_POP_DAMPING, stiffness = SHOT_POP_STIFFNESS), initialVelocity = SHOT_POP_KICK)
    }
    if (shotFlight.value < 1f) Blob(Island.liquid) {
        val card = bubble.rowBounds[group.id] ?: return@Blob null
        val from = Island.now.rest()
        val travel = shotFlight.value
        val x = from.center.x + (card.center.x - from.center.x) * travel
        val y = from.top + (card.bottom - SHOT_HEIGHT / 2f - from.top) * travel
        val density = Island.density
        BlobShape(
            Rect((x - SHOT_WIDTH / 2f) * density, (y - SHOT_HEIGHT / 2f) * density, (x + SHOT_WIDTH / 2f) * density, (y + SHOT_HEIGHT / 2f) * density),
            SHOT_HEIGHT / 2f * density,
            bubble.border(),
            1f - ((travel - SHOT_FADE_FROM) / (1f - SHOT_FADE_FROM)).coerceIn(0f, 1f),
        )
    }
    /* A notice arriving while the menu was open dropped out of Main as if the menu had just opened; it slides in from the left edge and snaps into its place. */
    LaunchedEffect(bubble.arrivalRound) {
        if (bubble.arrival != group.id) return@LaunchedEffect
        bubble.arrival = null
        /* On the cover an arrival slid in from the side wherever its app's cards stood, so it read as inserted into the list; it rises in at the bottom over the Now pill as the wake's cards do and pushes the rest up. */
        if (Island.bubble.isLockList) {
            slide.snapTo(0f)
            rise.snapTo(0f)
            rise.animateTo(1f, riseSpring())
            return@LaunchedEffect
        }
        slide.snapTo(-1f)
        slide.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = ARRIVE_DAMPING, stiffness = ARRIVE_STIFFNESS))
    }
    val drag = remember { Animatable(0f) }
    val trash = remember { Animatable(0f) }
    val collapse = remember { Animatable(0f) }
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
        androidx.compose.runtime.snapshotFlow { rise.value }.first { it >= CONTENT_IN_AT }
        delay(DROP_REVEAL.toLong())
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
    /* The card's height followed animateContentSize, which only eased while a flag stood and snapped once the cap came back, so a card closed in one jump; the cut share eases both ways and the card's height is laid out from it. */
    val whole by animateFloatAsState(if (isExpanded) 1f else 0f, tween(ROW_RESIZE, easing = SMOOTH), label = "whole")
    val yielded by animateFloatAsState(if (Island.bubble.isLockList && bubble.expandedGroup != null && !isExpanded) 1f else 0f, tween(ROW_RESIZE, easing = SMOOTH), label = "yielded")
    val ownExtra = (if (hidden > 0) minOf(hidden, STACK_LAYERS) * STACK_PEEK else 0f) + if (isClusterStart && cluster.size > 1 && entry.owner in bubble.unfoldedApps) DIVIDER_HEIGHT else 0f
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (isUnfolding || isArriving || isShotIn) {
            reveal.snapTo(1f)
            iconPop.snapTo(1f)
            hasEntered = true
            return@LaunchedEffect
        }
        fun bringContentIn() {
            isContentIn = true
            launch { reveal.animateTo(1f, tween(DROP_REVEAL, easing = Curves.powerTwoOut)) }
            launch { delay(ICON_POP_AFTER); iconPop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = ICON_POP_DAMPING, stiffness = ICON_POP_STIFFNESS)) }
        }
        androidx.compose.runtime.withFrameNanos { }
        val bounds = bubble.rowBounds[group.id]
        /* The menu's cards shot out of Main as liquid pills while the lock screen's rose in, two entries for one list; both rise in from below, and cards out of view are simply there. */
        /* The menu's cards rose from the top down while the lock screen's rose from the bottom up, so the two entries still read apart; both rise from the bottom up on one clock. */
        val isShown = bounds != null && if (Island.bubble.isLockList) bandShare(bounds.top, bounds.bottom) >= BAND_SHOWN else bounds.bottom > bubble.listCeiling() && bounds.top < bubble.listBottom()
        if (bounds == null || !isShown) {
            rise.snapTo(1f)
            reveal.snapTo(1f)
            iconPop.snapTo(1f)
            isContentIn = true
            hasEntered = true
            return@LaunchedEffect
        }
        delay(entryDelay(bubble, bounds.center.y))
        launch { rise.animateTo(1f, riseSpring()) }
        androidx.compose.runtime.snapshotFlow { rise.value }.first { it >= CONTENT_IN_AT }
        bringContentIn()
        androidx.compose.runtime.snapshotFlow { rise.value }.first { it >= 1f }
        hasEntered = true
    }
    val isRevealed by remember { androidx.compose.runtime.derivedStateOf { reveal.value >= 1f } }
    val isOut by remember { androidx.compose.runtime.derivedStateOf { unfolded() >= 1f } }
    val isBacked = isOut && bubble.size == Size.Notifications
    val card = remember { arrayOfNulls<Rect>(1) }
    val endBounce = remember { Animatable(0f) }
    /* A throw or a pull let go at either end stopped the list as one block; each card bounces on, one after the other from the end that was hit. */
    LaunchedEffect(bubble.endBounceRound) {
        val order = bubble.endBounceOrder[group.id] ?: return@LaunchedEffect
        delay(order * END_BOUNCE_STAGGER)
        endBounce.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = END_BOUNCE_DAMPING, stiffness = END_BOUNCE_STIFFNESS), initialVelocity = bubble.endBounceSpeed)
    }
    var headerShift by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var baseTop by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var baseLeft by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var cardHeight by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var isCut by remember { mutableStateOf(false) }
    var firstLineEnd by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    /* The cover faded the cards by a gradient over the list, so a card mostly in view still stood half-faded at the clock or the sensor and the cards behind it showed as ghosts; a card at least BAND_SHOWN in the clear band stands whole, and one less is not drawn. */
    /* A pull past the top end rubber-banded the cards down past the sensor, so the lowest one dropped under BAND_SHOWN and slid out though nothing had come in; the band is read off where a card stands without the rubber-band. */
    val isInBand by remember { androidx.compose.runtime.derivedStateOf { !Island.bubble.isLockList || (baseTop - bubble.notificationsOverscroll / Island.density).let { top -> bandShare(top, top + cardHeight) } >= BAND_SHOWN } }
    /* On a wake every card counted as outside the band until it had been laid out, so the whole list slid in from the sides; until a card has entered its band only snaps. */
    val band = bandShown(isInBand, !hasEntered, !isMenuOpen)
    /* A card hidden past the band still counted as a card for the unlock swipe and still took taps, so a swipe up from an empty-looking spot did nothing; a hidden card is out of both. */
    /* The unlock took the list off the cover, which counted every card as back in the band before the cards homed, so the ones slid off the side flew into Main with the rest; a card keeps its place outside the band until the list opens again off the cover. */
    SideEffect {
        if (Island.bubble.isLockList) { if (isInBand) bubble.hiddenRows.remove(group.id) else bubble.hiddenRows.add(group.id) }
        else if (isMenuOpen) bubble.hiddenRows.remove(group.id)
    }
    androidx.compose.runtime.DisposableEffect(group.id) { onDispose { bubble.hiddenRows.remove(group.id) } }
    /* A card held up for the fingerprint stands under the clock, and the others step back out of its way. */
    fun focused(fade: Float): Float {
        val focus = Island.lockFocus
        val progress = focus.progress.coerceIn(0f, 1f)
        /* A card stepping back kept its blur pane until the focus spring had fully settled, so its blur stood on after the card had faded; the pane is gone by OTHERS_GLASS_GONE of the focus. */
        return if (focus.cardId == group.id) fade + (1f - fade) * progress else fade * (1f - progress / OTHERS_GLASS_GONE).coerceIn(0f, 1f)
    }
    val pull = remember { CardPull() }
    val homesOnPull = remember { IntArray(1) }
    fun swapped(): Float {
        if (pull.share <= 0f) {
            homesOnPull[0] = 0
            return 0f
        }
        if (homesOnPull[0] == 0) homesOnPull[0] = if (Island.bubble.isLockList && group.id in bubble.homingRows(true)) 1 else 2
        return if (homesOnPull[0] == 1) (pull.share / LockSwipe.CARD_SWAP).coerceIn(0f, 1f) else 0f
    }
    fun pulledShape(rest: Rect): Rect {
        val pill = bubble.target()
        return pulledOutline(rest, pill, pull.share, pull.stretch, rest.center.x + (Island.screenWidth / 2f + pill.shift - rest.center.x) * pull.share, rest.center.y - pull.rise)
    }
    Blob(Island.liquid) {
        val rest = bubble.rowRests[group.id]
        if (rest == null || swapped() <= 0f || bubble.size != Size.Notifications) {
            bubble.pulledShapes.remove(group.id)
            bubble.pulledCards.remove(group.id)
            return@Blob null
        }
        val shape = pulledShape(rest)
        bubble.pulledShapes[group.id] = shape
        bubble.pulledCards[group.id] = PulledCard(rest, pull.share, pull.velocity)
        val density = Island.density
        /* The liquid grew in from a sliver as its opacity rose while the card faded over it, so the pull read as a second pill born inside the card; the liquid stands whole in the card's outline from the first pulled frame and the card hands it its body. */
        BlobShape(Rect(shape.left * density, shape.top * density, shape.right * density, shape.bottom * density), minOf(shape.height / 2f, 22f) * density, bubble.border())
    }
    /* The cards sat on a fixed black at a fixed alpha with nothing blurred behind them, unlike every other pill; they take the settings' fill and lend their box to a blur pane like the liquid does. */
    val isGlassed = bubble.size == Size.Notifications
    SideEffect {
        Island.glass[group.id] = glass@{
            /* Every pane re-blurred the screen behind it each frame its card moved under the unlock pull, which made the pull lag; the cards drop their blur while pulled. */
            if (!isGlassed || pull.rise > 0f) return@glass emptyList()
            val density = Island.density
            val out = unfolded()
            val corner = ROW_CORNER.value * density * steppedBack(group.id)
            // A row being pulled in or out dropped its card's blur and fill for the whole pull, so a cluster pulled shut went transparent on the first frame; the blur follows the growing slice the row draws instead.
            if (out < 1f) {
                val box = bubble.rowBounds[group.id] ?: return@glass emptyList()
                val inset = (1f - out) * minOf(depth, STACK_LAYERS) * STACK_INSET
                val slice = Rect((box.left + inset) * density, box.top * density, (box.right - inset) * density, box.bottom * density)
                if (slice.height <= 0f || slice.width <= 0f) return@glass emptyList()
                return@glass glassPieces(bubble, slice, group.id, band, corner, rise.value.coerceIn(0f, 1f) * wakeShown(group) * (1f - leave.value) * (STACK_SHARE + (1f - STACK_SHARE) * out) * (1f - swapped()), ::focused)
            }
            val bounds = card[0] ?: return@glass emptyList()
            glassPieces(bubble, bounds, group.id, band, corner, rise.value.coerceIn(0f, 1f) * wakeShown(group) * (1f - leave.value) * (1f - collapse.value) * (1f - swapped()), ::focused)
        }
    }
    androidx.compose.runtime.DisposableEffect(group.id) {
        onDispose {
            Island.glass.remove(group.id)
        }
    }
    val snap = remember { Animatable(0f) }
    fun offset() = if (isDragging) held + snap.value * trashSide else drag.value
    LaunchedEffect(Unit) { pull.follow({ baseTop + cardHeight / 2f - Island.appearance.grab - Island.appearance.compactHeight / 2f }, { isInBand }) }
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
                /* Cards leaving or entering the band faded where they stood; they slide out past the screen's side and back in, out to the left over the clock and to the right at the sensor, as a list running on past its window would. */
                /* The pull's shrink was drawn around cards already slid off past the screen's side, so it drew them back in over the clock and the sensor; the slide out of the band is laid on after the shrink. */
                val bandSlide = bandSide(baseTop + cardHeight / 2f) * (1f - band) * Island.screenWidth * density
                translationX += if (Island.lockFocus.cardId == group.id) bandSlide * (1f - Island.lockFocus.progress.coerceIn(0f, 1f)) else bandSlide
            }
            .graphicsLayer {
                val focus = Island.lockFocus
                val entering = 1f - rise.value
                /* The cards only slid up a short way as they faded in, so the lock screen's entry read flat; they rise from further down and pop in on a slight overshoot. */
                translationY = (entering * LOCK_RISE + endBounce.value) * density
                scaleX = (1f - entering * LOCK_POP_SCALE) * (1f + shotPop.value)
                scaleY = scaleX
                alpha = rise.value.coerceIn(0f, 1f)
                if (Island.wakeDim > 0f && group.entries.none { it.key == Island.wakeNotice }) alpha *= 1f - Island.wakeDim * Island.WAKE_DIM_ALPHA
                if (focus.cardId == group.id) {
                    translationY += (lockFocusTop() - baseTop) * focus.progress * density
                } else {
                    /* The cards stepping back for a held one only faded and shrank where they stood; they sink toward the bottom as they fade. */
                    translationY += FOCUS_SINK * focus.progress * density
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
                val stack = if (hidden > 0) minOf(hidden, STACK_LAYERS) * STACK_PEEK else 0f
                bubble.rowBounds[group.id] = Rect(bounds.left / Island.density, bounds.top / Island.density, bounds.right / Island.density, bounds.bottom / Island.density - stack)
                if (pull.rise == 0f) bubble.rowRests[group.id] = bubble.rowBounds.getValue(group.id)
            }
            /* An unfolding group's cards slid down out from under its first card, so the group opened as one sliding block; each card fades in from above as its room opens, top to bottom under the group's divider. */
            .graphicsLayer {
                val out = if (depth > 0) unfolded() else 1f
                alpha = (1f - collapse.value) * out
                translationX = slide.value * size.width
                translationY = -(1f - out) * UNFOLD_FALL * density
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
        Column {
        androidx.compose.ui.layout.Layout(
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                translationX = offset() * density
                alpha = shotContent.value
            }
            .clip(RoundedCornerShape(ROW_CORNER))
            .drawWithContent {
                val outline = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, androidx.compose.ui.geometry.CornerRadius(minOf(ROW_CORNER.toPx(), size.height / 2f)))) }
                if (isBacked && swapped() <= 0f) drawPath(outline, if (isPressing) cardFill().copy(alpha = minOf(1f, cardFill().alpha + ROW_PRESS_DARKEN)) else cardFill())
                /* The cards' text stood through the whole unlock pull, so they reached Main as full cards rather than as the pills merging into it; past the snap the content fades and the silhouettes carry on. */
                val content = Island.lockSwipe.fade
                val canvas = drawContext.canvas
                if (content < 1f) canvas.saveLayer(Rect(0f, 0f, size.width, size.height), androidx.compose.ui.graphics.Paint().apply { alpha = content })
                drawContent()
                if (content < 1f) canvas.restore()
                if (isBacked) drawPath(outline, Palette.textBright.copy(alpha = ROW_EDGE), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
            .onGloballyPositioned { at ->
                card[0] = at.boundsInRoot()
                Island.onBlobsDrawn()
            }
            .pointerInput(group.id) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (Island.lockFocus.isFocused || !isInBand) return@awaitEachGesture
                    val holdAt = down.uptimeMillis + Durations.HOLD
                    val startX = down.position.x / density
                    val startY = down.position.y / density
                    val isOnArrow = startX > size.width / density - ARROW_HIT
                    /* A pull down on a card's edges opened it even in a list long enough to scroll, so a drag meant to scroll opened cards; a card is pulled open only while the list has nothing to scroll, and on the lock screen a pull opens the menu instead. */
                    val canPull = bubble.notificationsScroll.maxValue <= 0 && (!Island.bubble.isLockList || Island.isLockMenuOpen)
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
                            bubble.openGroup(group)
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
                            /* An opened card closed on an upward pull only while the list had nothing to scroll, so on the lock screen or in a long list it could not be pulled shut; an upward pull on an opened card always closes it. */
                            gesture = when {
                                abs(across) > SWIPE_SLOP && abs(across) > abs(vertical) -> RowGesture.Across
                                isOpen && vertical < -SWIPE_SLOP -> RowGesture.Actions
                                canPull && vertical < -SWIPE_SLOP && isUnfoldedHead -> RowGesture.Pull
                                canPull && vertical > SWIPE_SLOP && isFoldedHead -> RowGesture.Pull
                                canPull && !isOpen && vertical > SWIPE_SLOP -> RowGesture.Actions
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
                                if (isOnArrow) bubble.toggleGroup(group) else if (isFoldedHead) unfoldCluster(bubble, entry.owner, clusterIds) else bubble.openGroup(group)
                            }
                            break
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = ROW_PADDING.dp)
            .graphicsLayer {
                /* A fingerprint unlock played the menu's leave on the lock cards, so their text shrank and rose inside the cards while the swipe only faded it; on the lock screen the text only fades. */
                val leaving = if (bubble.isLockList) 0f else leave.value
                val hazy = maxOf(1f - reveal.value, leaving)
                alpha = reveal.value * (1f - leave.value) * ((unfolded() - UNFOLD_TEXT_FROM) / (1f - UNFOLD_TEXT_FROM)).coerceIn(0f, 1f)
                scaleX = 1f - ROW_LEAVE_SHRINK * leaving
                scaleY = scaleX
                translationY = -ROW_LEAVE_RISE * leaving * density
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
        val lift = if (Island.bubble.isLockList && Island.lockFocus.isFocused && Island.lockFocus.cardId == group.id) 1f else 0f
        /* The app's name jumped to its focused size in one frame; being one line it follows the focus spring without the lag the wrapped text had. */
        val nameLift by animateFloatAsState(lift, androidx.compose.animation.core.spring(LockFocus.FOCUS_DAMPING, LockFocus.FOCUS_STIFFNESS), label = "nameLift")
        val age = agoText(group.entries.maxOf { it.postedAt })
        val ageStyle = type(0.68f, Palette.textMuted, appearance.headingFont, appearance.headingScale)
            // The name shared the header with a count chip and a +N chip, so a long app name was cut wherever the chips began; the name holds 90% fading over its last 5% and the age stands right-aligned in the last 10%.
            if (isClusterStart) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val reach = maxWidth * NAME_FADE_SHARE
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(NAME_SHARE)) {
                        RevealLabel(
                            entry.appName.ifEmpty { entry.app }.uppercase(),
                            type(0.68f + (FOCUS_NAME_SIZE - 0.68f) * nameLift, entry.accent, appearance.headingFont, appearance.headingScale, spacing = 0.14f, weight = FontWeight.Bold),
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
        /* A capped card faded out at its own bottom edge, so an opened card held short on the lock screen cut its action buttons off with the text; only the text is cut and faded, and the buttons stand whole below it. */
        Column(
            Modifier
                .graphicsLayer {
                    clip = true
                    compositingStrategy = if (isCut) androidx.compose.ui.graphics.CompositingStrategy.Offscreen else androidx.compose.ui.graphics.CompositingStrategy.Auto
                }
                .drawWithContent {
                    drawContent()
                    if (!isCut) return@drawWithContent
                    /* A wrapped body cut short faded over its last CUT_FADE, which on a short card was its first line, while a one-line body was never cut and stood whole; the fade only starts below the body's first line. */
                    val fade = CUT_FADE.dp.toPx().coerceAtMost(size.height - firstLineEnd)
                    if (fade <= 0f) return@drawWithContent
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height), Offset(0f, size.height - fade), androidx.compose.ui.geometry.Size(size.width, fade), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                }
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                    layout(placeable.width, minOf(placeable.height, constraints.maxHeight)) { placeable.place(0, 0) }
                },
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry.title.isNotEmpty()) {
                    val interval = if (isUnfolding) 0f else typeInterval(entry.title.length) * MENU_TYPE_SHARE
                    TypedText(entry.title, type(0.95f + (FOCUS_TITLE_SIZE - 0.95f) * lift, Palette.textBright, FontFamily.SansSerif, appearance.headingScale, lineHeight = 1.3f), 0, Modifier.weight(1f), interval = interval, isHeld = !isContentIn)
                } else Spacer(Modifier.weight(1f))
                if (!isClusterStart && age.isNotEmpty()) BasicText(age, Modifier.padding(top = 2.dp), style = ageStyle)
            }
            /* The entries ran newest first but each one's messages oldest first, so a conversation's card, cut to its first lines, showed the oldest message; every line runs newest first. */
            val lines = group.entries.flatMap { one ->
                if (one.messages.isNotEmpty()) one.messages.map { it.text }.asReversed() else listOf(one.text.ifEmpty { if (entry.title.isEmpty()) one.title else "" })
            }.filter { it.isNotEmpty() }.distinct()
            if (lines.isEmpty()) firstLineEnd = 0f
            if (lines.isNotEmpty()) {
                val interval = if (isUnfolding) 0f else typeInterval(lines.sumOf { it.length }) * MENU_TYPE_SHARE
                var typedBefore = 0
                val bodyStyle = type(0.86f + (FOCUS_BODY_SIZE - 0.86f) * lift, Palette.textBody, FontFamily.SansSerif, appearance.contentScale, lineHeight = 1.45f)
                val lineHeight = with(androidx.compose.ui.platform.LocalDensity.current) { bodyStyle.lineHeight.toPx() }
                Column(Modifier.padding(top = (4f + FOCUS_TITLE_GAP * lift).dp).onPlaced { firstLineEnd = it.positionInParent().y + lineHeight }, verticalArrangement = Arrangement.spacedBy(3.2.dp)) {
                    lines.forEach { line ->
                        TypedText(
                            line,
                            bodyStyle,
                            (typedBefore * interval).toInt(),
                            interval = interval,
                            isHeld = !isContentIn,
                        )
                        typedBefore += line.length
                    }
                }
            }
        }
        Box {
            androidx.compose.animation.AnimatedVisibility(
                isExpanded,
                enter = androidx.compose.animation.expandVertically(tween(ROW_RESIZE, easing = SMOOTH), expandFrom = Alignment.Top),
                exit = androidx.compose.animation.shrinkVertically(tween(ROW_RESIZE, easing = SMOOTH), shrinkTowards = Alignment.Top) + androidx.compose.animation.fadeOut(tween(ACTION_LEAVE)),
            ) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val link = group.entries.firstNotNullOfOrNull { it.link }
                val chips = group.head.actions.mapIndexed { index, action -> Triple(action.title, index == 0) { bubble.groupAction(group, action) } } +
                    listOfNotNull(link?.let { target ->
                        Triple("Open link", false) {
                            Haptics.play(Haptic.Tap)
                            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(target)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            bubble.toClosed()
                        }
                    }) +
                    Triple("Dismiss", false) {
                        Haptics.play(Haptic.Dismiss)
                        bubble.dismissGroup(group)
                    }
                FlowRow(Modifier.fillMaxWidth().padding(top = ACTION_TOP.dp), horizontalArrangement = Arrangement.spacedBy(ACTION_GAP.dp), verticalArrangement = Arrangement.spacedBy(ACTION_GAP.dp), maxItemsInEachRow = ACTION_ROW) {
                    chips.forEachIndexed { index, (title, isLead, onClick) ->
                        ActionChip(title, isLead, entry.accent, index, Modifier.weight(1f), onClick)
                    }
                }
            }
        }
        val turn by animateFloatAsState(if (isExpanded) 1f else 0f, tween(ROW_RESIZE, easing = SMOOTH), label = "arrowTurn")
        GlyphIcon(
            Glyphs.arrowDown,
            Palette.textMuted,
            Modifier.graphicsLayer {
                rotationZ = 180f * turn
                alpha = 1f - if (Island.lockFocus.cardId == group.id) Island.lockFocus.progress.coerceIn(0f, 1f) else 0f
            },
        )
        },
    ) { measurables, constraints ->
        /* A focused card kept the small icon beside its text; the icon grows, the app's name centres on it and the title and body move down to start under it. */
        val held = if (Island.bubble.isLockList && Island.lockFocus.cardId == group.id) Island.lockFocus.progress.coerceIn(0f, 1f) else 0f
        val width = constraints.maxWidth
        val iconSide = ((ICON_SIZE + (FOCUS_ICON_SIZE - ICON_SIZE) * held) * density).roundToInt()
        val beside = iconSide + ICON_GAP.dp.roundToPx()
        val arrowSide = ARROW_SIZE.dp.roundToPx()
        val strip = arrowSide + ARROW_GAP.dp.roundToPx()
        val icon = measurables.first().measure(androidx.compose.ui.unit.Constraints.fixed(iconSide, iconSide))
        val header = if (isClusterStart) measurables[1].measure(androidx.compose.ui.unit.Constraints.fixedWidth((width - beside - strip).coerceAtLeast(0))) else null
        val bodyX = (beside * (1f - held)).roundToInt()
        val bodyWidth = (width - bodyX - strip).coerceAtLeast(0)
        val bodyMeasurable = measurables[measurables.size - 3]
        val bodyFull = bodyMeasurable.maxIntrinsicHeight(bodyWidth)
        val actions = measurables[measurables.size - 2].measure(androidx.compose.ui.unit.Constraints.fixedWidth(bodyWidth))
        val arrow = measurables.last().measure(androidx.compose.ui.unit.Constraints.fixed(arrowSide, arrowSide))
        val headerHeight = header?.height ?: 0
        val headerY = ((iconSide - headerHeight) / 2f * held).roundToInt()
        /* The age rode down with the name as it centred on the grown icon, so it left the card's top right corner; it is held back up by as much. */
        headerShift = headerY.toFloat()
        val restBodyY = if (header != null) headerHeight + HEADER_GAP.dp.roundToPx() else 0
        val bodyY = (restBodyY + (iconSide + FOCUS_BODY_GAP.dp.roundToPx() - restBodyY) * held).roundToInt()
        val full = (bodyY + bodyFull + actions.height).toFloat()
        /* A long card on the lock screen took the room of two or three and left only one in view; resting cards are held to a third of the clear band so at least three stand, a long body fading out where it is cut, and a held or opened card stands whole. */
        /* In the menu a long card took the screen whole and nothing said there was more to it; a closed card is held to MENU_CAP there too and opens whole by its arrow or a pull. */
        val isWhole = held > 0f || Island.lockFocus.cardId == group.id
        val menuCap = MENU_CAP * density
        var restCap = menuCap
        /* The lock cap left room for three cards but not for a folded card's stacked edges or an opened card, so a stack or an opened card pushed the third out of view; each card gives up its own edges and divider, and while one is open the others shrink to a line. An opened card was then held to what was left and cut its text before its actions; it stands whole and the list centres it. */
        if (Island.bubble.isLockList) {
            val band = MainBubble.LOCK_FLOOR - MainBubble.LOCK_GAP - lockClockTop()
            val iconHeight = iconSide / density
            val ownRoom = ROW_PADDING * 2f + CLUSTER_GAP + ownExtra
            val slot = maxOf(iconHeight, (band + CLUSTER_GAP) / LOCK_MIN_SHOWN - ownRoom)
            val lockRest = (slot + (iconHeight - slot) * yielded) * density
            /* Opening the lock menu grew every card to the menu's cap and moved the whole list; the cards keep their lock size and place, and only the ones beyond the band slide in. */
            restCap = lockRest
        }
        val capped = minOf(full, restCap)
        val shown = if (isWhole) full else capped + (full - capped) * whole
        val bodyShown = (shown - bodyY - actions.height).roundToInt().coerceAtLeast(minOf(firstLineEnd.roundToInt(), bodyFull)).coerceIn(0, bodyFull)
        val body = bodyMeasurable.measure(androidx.compose.ui.unit.Constraints(bodyWidth, bodyWidth, 0, bodyShown))
        isCut = body.height < bodyFull
        val height = minOf(maxOf(iconSide, headerY + headerHeight, bodyY + body.height + actions.height), constraints.maxHeight)
        layout(width, height) {
            icon.place(0, 0)
            header?.place(beside, headerY)
            body.place(bodyX, bodyY)
            actions.place(bodyX, bodyY + body.height)
            arrow.place(width - arrowSide, (height - arrowSide) / 2)
        }
    }
        /* The folded cards' bars hung a seam below their card, so the first bar floated apart from it; they hang straight off the card's foot. */
        if (hidden > 0) Column(Modifier.zIndex(-1f).fillMaxWidth().graphicsLayer { translationX = offset() * density }) {
            for (layer in 1..minOf(hidden, STACK_LAYERS)) Box(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        val out = stackOut[layer - 1].value
                        alpha = out.coerceIn(0f, 1f)
                        translationY = -(1f - out) * layer * STACK_PEEK * density
                    }
                    .padding(horizontal = (STACK_INSET * layer).dp)
                    .height(STACK_PEEK.dp)
                    .clip(RoundedCornerShape(bottomStart = STACK_PEEK.dp, bottomEnd = STACK_PEEK.dp))
                    .background(if (isOut) cardFill().copy(alpha = cardFill().alpha * STACK_SHARE) else Color.Transparent),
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
const val CONTENT_IN_AT = 0.8f
private const val CONTENT_BLUR = 10f

/* The rows waited for the menu's glass to grow before arriving; the menu has no glass of its own now, so they arrive at once. */
private const val ROW_ENTER_DELAY = 60
private const val ROW_STAGGER = 40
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
private const val ICON_SIZE = 40f
private const val FOCUS_ICON_SIZE = 42f
private const val FOCUS_BODY_GAP = 8f
private const val FOCUS_NAME_SIZE = 0.98f
private const val FOCUS_TITLE_SIZE = 0.92f
private const val FOCUS_BODY_SIZE = 0.84f
private const val FOCUS_TITLE_GAP = 4f
private const val FOCUS_SINK = 120f
private const val SHOT_FLIGHT = 340
private const val SHOT_WIDTH = 44f
private const val SHOT_HEIGHT = 18f
private const val SHOT_FADE_FROM = 0.7f
private const val SHOT_CONTENT_IN = 200
private const val SHOT_POP_DAMPING = 0.4f
private const val SHOT_POP_STIFFNESS = 420f
private const val SHOT_POP_KICK = 1.6f
private const val OTHERS_GLASS_GONE = 0.6f
private const val ACTIONS_PULL = 26f
private const val LOCK_STAGGER_SPAN = 90f
const val LOCK_RISE = 44f
const val LOCK_POP_SCALE = 0.08f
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
private const val MENU_DROP = 420
private const val HOMING_STAGGER = 20L
private const val HOMING_MILLISECONDS = 280
private const val HOMING_HOLD = 0.1f
private const val FLUNG_MILLISECONDS = 190
private const val FLUNG_SINK = 0.6f
private const val FLUNG_DEPTH = 0.3f
private const val SYSTEM_NARROW_SHARE = 0.3f
private const val STACK_INSET = 16f
private const val STACK_PEEK = 6f
/* A folded card showed one peeking edge however many it hid, and its rows unfolded as one squashed strip with flattened corners; it shows an edge per hidden card up to three, each unfolding row grows out of its own edge with its corners sized to its height, and the rows under it are pushed down. */
private const val STACK_LAYERS = 2
/* The menu's cards were sliced at the list's ends, under the bar at the top and over the system notices at the foot; they run on up behind the bar and fade out over the foot. */
private const val LIST_FOOT = 36f
private const val STACK_SHARE = 0.68f
private const val ROW_PRESS_DARKEN = 0.12f
private const val ROW_EDGE = 0.07f
private const val END_BOUNCE_DAMPING = 0.42f
private const val END_BOUNCE_STIFFNESS = 260f
private const val END_BOUNCE_STAGGER = 25L

private const val LOCK_EDGE_FADE = 48f
private const val LOCK_EDGE_GAP = 6f
private const val LOCK_TOP_LEAD = 28f
private const val BAND_SHOWN = 0.6f
private const val LOCK_MIN_SHOWN = 3
private const val DIVIDER_HEIGHT = 30f
private const val DIVIDER_OPEN = 260
private const val DIVIDER_NAME_AT = 0.45f
private const val UNFOLD_FALL = 14f
private const val CUT_FADE = 22f
private const val MENU_CAP = 124f
private const val ARROW_SIZE = 18f
private const val ARROW_GAP = 6f
private const val ARROW_HIT = 48f
private const val BAND_SLIDE = 320
private const val ACTION_TOP = 12f
private const val ACTION_GAP = 6f
private const val ACTION_ROW = 3
private const val ACTION_HEIGHT = 34f
private const val ACTION_FILL = 0.1f
private const val ACTION_LEAD_FILL = 0.2f
private const val ACTION_DELAY = 70L
private const val ACTION_STAGGER = 45L
private const val ACTION_RISE = 10f
private const val ACTION_POP_SCALE = 0.1f
private const val ACTION_DAMPING = 0.62f
private const val ACTION_STIFFNESS = 380f
private const val ACTION_LEAVE = 120

/* The lock cover's cards wore a white frost of their own and read as a different kind of pill; they take the fill every other pill takes. */
private fun cardFill(): Color = Island.appearance.pillFill

/* The list and its blur panes ended where the bottom fade did, so a card whose middle had not yet faded was sliced across its lower half; on the cover they reach a whole card's height past the fade. */
/* The lock menu's cards were cut where the list ended a fifth of the screen under the sensor; with the menu open they run on to the screen's foot. */
private fun listFoot(): Float = if (Island.bubble.isLockList) (MainBubble.LOCK_FLOOR - Island.bubble.clearTop()).coerceAtLeast(0f) + Island.screenHeight * (ROW_CEILING_SHARE + Island.lockMenu) else LIST_FOOT

/* The cards wrapped around the clock and ran on up behind the date, and down to just above the Now pill; they stand between the clock and the fingerprint sensor. */
private fun lockClockTop(): Float {
    val clock = lockClockDrawn()
    return if (clock.isEmpty) LOCK_EDGE_GAP + LOCK_EDGE_FADE else clock.bottom + LOCK_TOP_LEAD
}

/* The lock menu raised the list's top to the bar as it opened, which moved every card standing in view; the top stays under the clock and the cards beyond it slide in over it. */
fun lockClearTop(): Float = lockClockTop()

/* Through the fades a card's pane was cut into strips whose blur radius followed the fade, but a radius is not an opacity, so a card faded to nothing still stood as a frosted ghost; on the cover a pane is the whole card while it stands in the band and nothing once it has gone. */
private fun glassPieces(bubble: MainBubble, rect: Rect, id: String, band: Float, corner: Float, opacity: Float, shown: (Float) -> Float): List<BlobShape> {
    val isHeld = Island.lockFocus.cardId == id && Island.lockFocus.progress > 0f
    if (Island.bubble.isLockList && !isHeld) return if (band <= 0f) emptyList() else listOf(BlobShape(rect, minOf(corner, rect.height / 2f), Color.Transparent, opacity * shown(1f)))
    val clipped = clipGlass(bubble, rect, id) ?: return emptyList()
    val density = Island.density
    return listOf(BlobShape(clipped, minOf(corner, clipped.height / 2f), Color.Transparent, opacity * shown(glassShown(clipped.height / density))))
}

@Composable
private fun bandShown(isInBand: Boolean, isEntering: Boolean, isLeaving: Boolean): Float {
    val band = remember { Animatable(if (isInBand) 1f else 0f) }
    LaunchedEffect(isInBand, isEntering) {
        /* The unlock took the list off the cover, which counts every card as in the band, so the cards slid off the side came back in over the clock as the rest flew home; a closing list keeps its cards where they are. */
        if (isLeaving) return@LaunchedEffect
        val target = if (isInBand) 1f else 0f
        if (isEntering) band.snapTo(target) else band.animateTo(target, tween(BAND_SLIDE, easing = SMOOTH))
    }
    return band.value
}

private fun bandSide(centre: Float): Float = if (centre < (lockBandTop() + lockBandBottom()) / 2f) -1f else 1f

private fun bandShare(top: Float, bottom: Float): Float {
    val height = bottom - top
    if (height <= 0f) return 0f
    return ((minOf(bottom, lockBandBottom()) - maxOf(top, lockBandTop())) / height).coerceIn(0f, 1f)
}

/* The lock menu hid every card less than BAND_SHOWN between the grab and the sensor, so a card scrolled toward an edge faded out; with the menu open the band reaches past both screen edges and the cards slide out of the screen whole. */
fun lockBandTop(): Float = lockClockTop() - Island.lockMenu * Island.screenHeight

fun lockBandBottom(): Float = MainBubble.LOCK_FLOOR + Island.lockMenu * Island.screenHeight

/* The menu's cards and its system notices entered on clocks of their own; every one of them waits by its distance from the list's foot and rises on one spring. */
/* The wait was counted from the list's fixed foot, so one or two cards at the top waited as long as a full menu's top card; it is counted from the lowest card actually standing in the list. */
fun entryDelay(bubble: MainBubble, centre: Float): Long {
    val floor = if (Island.bubble.isLockList) MainBubble.LOCK_FLOOR else bubble.menuFoot()
    val foot = (bubble.rowBounds.values + bubble.systemBounds.values).map { it.center.y }.filter { it <= floor }.maxOrNull() ?: floor
    return ROW_ENTER_DELAY + ((foot - centre).coerceAtLeast(0f) / LOCK_STAGGER_SPAN * ROW_STAGGER).toLong()
}

fun riseSpring() = androidx.compose.animation.core.spring<Float>(dampingRatio = LOCK_POP_DAMPING, stiffness = LOCK_POP_STIFFNESS)

private fun clipGlass(bubble: MainBubble, rect: Rect, id: String): Rect? {
    val density = Island.density
    val isHeld = Island.lockFocus.cardId == id && Island.lockFocus.progress > 0f
    val ceiling = if (Island.bubble.isLockList && !isHeld) lockClearTop() else 0f
    val floor = if (Island.bubble.isLockList && !isHeld) MainBubble.LOCK_FLOOR else bubble.listBottom() + if (Island.bubble.isLockList) listFoot() else 0f
    val clipped = Rect(rect.left, maxOf(rect.top, ceiling * density), rect.right, minOf(rect.bottom, floor * density))
    return if (clipped.height <= 0f || clipped.width <= 0f) null else clipped
}

/* A card stepping back for a held one only faded, and its blur pane kept the card's full box until the fade was nearly done; it shrinks as it leaves, and its pane, read off its drawn box, shrinks with it. */
private fun steppedBack(id: String): Float {
    val focus = Island.lockFocus
    return if (focus.cardId == null || focus.cardId == id) 1f else 1f - LockFocus.FOCUS_SHRINK * focus.progress.coerceIn(0f, 1f)
}

private fun glassShown(height: Float): Float = if (Island.bubble.isLockList) (height / (ROW_CORNER.value * 2f)).coerceIn(0f, 1f) else 1f

private const val CLUSTER_SEAM = 2.4f

/* Cards of one app squared their touching corners to 7 and rounded them back as the cluster folded and unfolded, which flickered mid-motion; every card keeps the one radius. */
private val ROW_CORNER = 22.dp

private const val ICON_GAP = 13.6f
private const val HEADER_GAP = 3.2f

/* The dimmed cards of a wake kept their blur panes whole while the cards faded, so the screen behind them read as a white frost instead of the dark tint; a dimmed card's pane fades with it. */
private fun wakeShown(group: NoticeGroup): Float = if (Island.wakeDim > 0f && group.entries.none { it.key == Island.wakeNotice }) 1f - Island.wakeDim else 1f

/* The actions were outlined capitals in a loose row, unlike the cards they open from; they are filled capsules sharing the row, and each rises in after the one before it as the card opens. */
@Composable
private fun ActionChip(title: String, isLead: Boolean, accent: Color, index: Int, modifier: Modifier, onClick: () -> Unit) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(ACTION_DELAY + index * ACTION_STAGGER)
        enter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = ACTION_DAMPING, stiffness = ACTION_STIFFNESS))
    }
    Box(
        modifier
            .graphicsLayer {
                val entering = 1f - enter.value
                alpha = enter.value.coerceIn(0f, 1f)
                translationY = entering * ACTION_RISE * density
                scaleX = 1f - entering * ACTION_POP_SCALE
                scaleY = scaleX
            }
            .height(ACTION_HEIGHT.dp)
            .pressable(pressedScale = 0.96f, haptic = null, onClick = onClick)
            .clip(CircleShape)
            .background(if (isLead) accent.copy(alpha = ACTION_LEAD_FILL) else Palette.textBright.copy(alpha = ACTION_FILL))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        FadingLine(title, type(0.78f, if (isLead) accent else Palette.textBright, FontFamily.SansSerif, Island.appearance.contentScale, weight = FontWeight.Medium), reach = 14.dp)
    }
}

/* Opening a group only slid its cards out from under the first, with nothing to say what had opened; a divider named for the group splits the list first, its line drawing out from the middle, and the group's cards come in under it. */
@Composable
private fun ClusterDivider(bubble: MainBubble, head: Notice, isOpen: Boolean) {
    val open = remember { Animatable(if (isOpen) 1f else 0f) }
    LaunchedEffect(isOpen) { open.animateTo(if (isOpen) 1f else 0f, tween(DIVIDER_OPEN, easing = SMOOTH)) }
    val leave by animateFloatAsState(if (bubble.size == Size.Notifications) 0f else 1f, tween(ROW_LEAVE, easing = Curves.leave), label = "dividerLeave")
    var top by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val isInBand by remember { androidx.compose.runtime.derivedStateOf { !Island.bubble.isLockList || bandShare(top, top + DIVIDER_HEIGHT) >= BAND_SHOWN } }
    var hasSettled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        hasSettled = true
    }
    val band = bandShown(isInBand, !hasSettled, bubble.size != Size.Notifications)
    if (open.value <= 0f) return
    val appearance = Island.appearance
    val line = Palette.textBright.copy(alpha = DIVIDER_LINE)
    val name = ((open.value - DIVIDER_NAME_AT) / (1f - DIVIDER_NAME_AT)).coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxWidth()
            .height((DIVIDER_HEIGHT * open.value).dp)
            .onGloballyPositioned { top = it.positionInRoot().y / Island.density }
            .graphicsLayer {
                clip = true
                translationX = bandSide(top + DIVIDER_HEIGHT / 2f) * (1f - band) * Island.screenWidth * density
                alpha = (1f - leave) * Island.lockSwipe.fade * (1f - Island.wakeDim * Island.WAKE_DIM_ALPHA) * (1f - Island.lockFocus.progress.coerceIn(0f, 1f))
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = DIVIDER_INSET.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).height(1.dp)
                    .graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
                        scaleX = open.value
                    }
                    .background(line),
            )
            BasicText(
                head.appName.ifEmpty { head.app }.uppercase(),
                Modifier.padding(horizontal = DIVIDER_NAME_GAP.dp).graphicsLayer {
                    alpha = name
                    translationY = (1f - name) * DIVIDER_NAME_RISE * density
                },
                style = type(0.62f, head.accent, appearance.headingFont, appearance.headingScale, spacing = 0.16f, weight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
            )
            Box(
                Modifier.weight(1f).height(1.dp)
                    .graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        scaleX = open.value
                    }
                    .background(line),
            )
        }
    }
}

private const val DIVIDER_LINE = 0.18f
private const val DIVIDER_INSET = 14f
private const val DIVIDER_NAME_GAP = 10f
private const val DIVIDER_NAME_RISE = 6f
