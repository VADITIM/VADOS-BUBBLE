package com.v.island.home

import android.content.Intent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.viewinterop.AndroidView
import com.v.island.bubble.Island
import com.v.island.bubble.fadeEnd
import com.v.island.Tuning
import com.v.island.bubble.type
import com.v.island.vas.Curves
import com.v.island.vas.Durations
import com.v.island.vas.Faces
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import com.v.island.vas.SquircleShape
import com.v.island.vas.pressable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.roundToInt

private val ICON = 56.dp
private val GRID_SIDE = 10.dp
private val BAR_ROOM = 28.dp
private val WIDGET_INSET = 6.dp
private val EDGE = 28.dp
private val RECEDE_SHRINK get() = Tuning.recedeShrink.value
/* Mirrors the blur the drawer and search drew when HomeActivity owned it. */
private const val DRAWER_BLUR = 9f
private const val EDGE_DWELL = 520L
private const val DRAWER_TRAVEL = 0.42f
private val SEARCH_TRAVEL = 260.dp
private val DRAWER_RISE = 136.dp
private const val SCRIM = 0.42f
private const val SEARCH_SCRIM = 0.78f
private const val LIFTED = 1.08f
private const val RETRACT_WIDTH = 0.14f
private const val RETRACT_HEIGHT = 0.06f
private const val POP_SPREAD = 0.5f
private const val POP_SWELL = 0.12f
private val TILE_RISE = 56.dp
private const val SWEEP_SPREAD = 0.4f
private const val SWEEP_LENGTH = 0.2f
private const val LEAVE_SHRINK = 0.25f
private const val ARRIVE_DELAY = 0.2f
private const val ARRIVE_SHRINK = 0.15f
private val ARRIVE_RISE = 40.dp
private const val GATHER = 0.22f
private const val GATHER_REACH = 0.75f
private const val DIP_SHARE = 0.3f
private const val DIP_LEAST = 6f
private const val DIP_MOST = 18f
private const val GATHER_SHRINK = 0.3f
private const val GATHER_FADE = 0.3f
private const val LEAN_LEAST = 4f
private const val LEAN_MOST = 10f
private const val SPIN_LEAST = 30f
private const val SPIN_MOST = 80f
private val RING_GAP = 3.dp
private const val RING_START = -90f
private const val RING_ARC = 320f
private const val RING_FADE = 40f
private val FOLDER_CELL = 92.dp
private val DOTS_HEIGHT = 18.dp
private const val DOT_STAGGER = 45L
private const val MORE_FROM = ARRIVE_DELAY + SWEEP_SPREAD + SWEEP_LENGTH
private const val MARK_ALPHA = 0.22f
private const val LANDING_LIFT = 0.5f
private const val MARK_DELAY = 380L
private const val MARK_HOLD = 1400L
private const val WIGGLE_ANGLE = 9f
private const val WIGGLE_SWINGS = 3

fun Modifier.glass(shape: Shape, fill: Color = Palette.panel): Modifier = clip(shape).background(fill).border(1.dp, Palette.border, shape)

@Composable
fun HomeScreen(state: HomeState, assistant: Assistant, onBlur: (Float) -> Unit, onZoom: (Float) -> Unit) {
    val pager = rememberPagerState { state.pageCount }
    remember(pager) { state.pager = pager }

    LaunchedEffect(state.catalog.isLoaded, state.catalog.apps) {
        if (state.catalog.isLoaded) state.onCatalogLoaded()
    }
    LaunchedEffect(Unit) {
        snapshotFlow { max(state.drawer.value, state.search.value).coerceIn(0f, 1f) * DRAWER_BLUR }.collect { onBlur(it) }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { max(max(state.search.value, state.recede.value).coerceIn(0f, 1f) * Tuning.wallpaperZoom.value, state.entryZoom) }.collect { onZoom(it) }
    }
    val ime = WindowInsets.ime
    val bars = WindowInsets.navigationBars
    val density = LocalDensity.current
    DisposableEffect(state) {
        Island.now.home = state
        state.keyboardInset = { ime.getBottom(density) / density.density }
        state.barInset = { bars.getBottom(density) / density.density }
        onDispose { if (Island.now.home === state) Island.now.home = null }
    }
    LaunchedEffect(state) {
        snapshotFlow { ime.getBottom(density) / density.density }.collectLatest { height ->
            if (height <= 0f) return@collectLatest
            delay(HomeState.KEYBOARD_SETTLE)
            state.settleKeyboard(height)
        }
    }
    BackHandler(enabled = !state.isAtRest) { state.close() }
    EdgePaging(state, pager)

    val isDrawerShown by remember { derivedStateOf { state.drawer.value > 0f || state.drag?.isFromDrawer == true } }
    val drawerGrid = state.settings.drawer
    val drawerPages = remember(state.catalog.apps, drawerGrid) { state.catalog.apps.chunked(drawerGrid.cells).ifEmpty { listOf(emptyList()) } }
    val drawerPager = rememberPagerState { drawerPages.size }
    LaunchedEffect(isDrawerShown) {
        if (!isDrawerShown) state.markedKey = null
    }
    val mark = remember { Mark() }
    /* The found app's highlight stayed until the drawer shut; it fades in once the drawer has arrived, the app wiggles, and both are gone after MARK_HOLD. */
    LaunchedEffect(state.markedKey) {
        mark.glow.snapTo(0f)
        mark.wiggle.snapTo(0f)
        val index = state.catalog.apps.indexOfFirst { it.key == state.markedKey }
        if (index < 0) return@LaunchedEffect
        drawerPager.scrollToPage(index / drawerGrid.cells)
        delay(MARK_DELAY)
        launch { mark.glow.animateTo(1f, tween(Durations.CONTENT_DROP)) }
        repeat(WIGGLE_SWINGS) {
            mark.wiggle.animateTo(1f, tween(70))
            mark.wiggle.animateTo(-1f, tween(140))
        }
        mark.wiggle.animateTo(0f, tween(70))
        delay(MARK_HOLD)
        mark.glow.animateTo(0f, tween(Durations.CONTENT_DROP))
        state.markedKey = null
    }
    val isSearchShown by remember { derivedStateOf { state.search.value > 0f } }
    val shownFolder = state.openFolder ?: (state.drag?.payload as? Payload.Foldered)?.let { held -> state.tiles.firstOrNull { it.id == held.folderId } as? FolderTile }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { pullGestures(state) },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = max(SCRIM * state.drawer.value, SEARCH_SCRIM * state.search.value).coerceIn(0f, 1f) }
                .background(Color.Black),
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = (1f - RECEDE_SHRINK * state.recede.value) * state.unlockScale
                    scaleY = scaleX
                    alpha = state.unlockAlpha
                },
        ) { HomeLayer(state, pager) }
        if (isDrawerShown) DrawerLayer(state, drawerPages, drawerPager, mark)
        PageDots(state, pager, drawerPager, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = DOCK_HEIGHT + 20.dp))
        NowDock(state, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        if (isSearchShown || state.drag?.payload is Payload.Found) SearchPanel(state, assistant)
        shownFolder?.let { FolderView(state, it) }
        RemoveZone(state)
        EditBar(state)
        state.menu?.let { TileMenuView(state, it) }
        if (state.isShowingSettings) SettingsSheet(state)
        if (state.isPickingWidget) WidgetPicker(state)
        DragLayer(state)
    }
}

private class Mark {
    val glow = Animatable(0f)
    val wiggle = Animatable(0f)
}

private class Pull(val target: Animatable<Float, AnimationVector1D>, val start: Float, val goal: Float, val sign: Float, val travel: Float) {
    var isCommitted = false
}

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.pullGestures(state: HomeState) {
    val tracker = VelocityTracker()
    var pull: Pull? = null
    var start = Offset.Zero
    fun searchTravel() = max(SEARCH_TRAVEL.toPx(), (Island.now.rest().top - state.field.top) * density)
    fun openSearch(): Pull {
        state.aimField()
        return Pull(state.search, state.search.value, 1f, 1f, searchTravel())
    }
    fun startPull(amount: Float): Pull? = when {
        state.search.value > 0.5f -> when {
            amount < 0f -> Pull(state.search, state.search.value, 0f, 1f, searchTravel())
            state.pillBounds.contains(start) -> Pull(state.search, state.search.value, 0f, -1f, searchTravel())
            else -> null
        }
        state.drawer.value > 0.5f -> if (amount < 0f) {
            state.drawerSide = -1f
            Pull(state.drawer, state.drawer.value, 0f, 1f, size.height * DRAWER_TRAVEL)
        } else openSearch()
        amount < 0f -> {
            state.drawerSide = 1f
            Pull(state.drawer, state.drawer.value, 1f, -1f, size.height * DRAWER_TRAVEL)
        }
        else -> openSearch()
    }
    detectVerticalDragGestures(
        onDragStart = { offset ->
            start = offset
            tracker.resetTracking()
            pull = null
            state.menu = null
        },
        onVerticalDrag = { change, amount ->
            tracker.addPosition(change.uptimeMillis, change.position)
            if (state.drag != null || state.isPickingWidget || state.isShowingSettings || state.openFolderId != null) return@detectVerticalDragGestures
            val current = pull ?: startPull(amount)?.also {
                pull = it
                state.isEditing = false
                state.isPulling = true
                state.pullCount++
                Island.now.closeHome()
                Island.now.interruptArrival()
            } ?: return@detectVerticalDragGestures
            change.consume()
            if (current.isCommitted) return@detectVerticalDragGestures
            val next = (current.target.value + current.sign * amount / current.travel).coerceIn(0f, 1f)
            val reach = abs(next - current.start) / HomeState.OPEN_SHARE
            if (reach >= 1f) {
                current.isCommitted = true
                state.commit(current.target, current.goal > 0.5f)
            } else {
                state.follow(current.target, next)
            }
        },
        /* A pull begun while search or the drawer still sprang shut was let go back to the value it started at, mid-spring, so search could rest at a sliver above 0 and the Now pill, untouchable until search is shut, ignored taps until a full open and close; a let-go pull returns to the rest it left. */
        onDragEnd = {
            val current = pull ?: return@detectVerticalDragGestures
            if (current.isCommitted) return@detectVerticalDragGestures
            val velocity = current.sign * tracker.calculateVelocity().y / current.travel
            if ((current.goal - current.start) * velocity > HomeState.FLING) state.commit(current.target, current.goal > 0.5f, velocity)
            else state.release(current.target, 1f - current.goal)
        },
        onDragCancel = {
            pull?.takeIf { !it.isCommitted }?.let { state.release(it.target, 1f - it.goal) }
        },
    )
}

@Composable
private fun EdgePaging(state: HomeState, pager: PagerState) {
    val density = LocalDensity.current
    val view = LocalView.current
    val drag = state.drag
    LaunchedEffect(drag) {
        drag ?: return@LaunchedEffect
        val edge = with(density) { EDGE.toPx() }
        var dwelt = 0L
        while (state.drag === drag) {
            delay(80)
            val x = drag.pointer.x
            val direction = when {
                state.drawer.value > 0.1f -> 0
                x < edge -> -1
                x > view.width - edge -> 1
                else -> 0
            }
            dwelt = if (direction == 0) 0 else dwelt + 80
            if (dwelt >= EDGE_DWELL) {
                dwelt = 0
                val page = pager.currentPage + direction
                if (page in 0 until state.pageCount) {
                    Haptics.play(Haptic.Release)
                    pager.animateScrollToPage(page)
                }
            }
        }
    }
}

private fun popShare(progress: Float, order: Int, count: Int): Float {
    val start = if (count > 1) POP_SPREAD * order / (count - 1) else 0f
    return ((progress - start) / (1f - POP_SPREAD)).coerceIn(0f, 1f)
}

private class Turn(val lean: Float, val spin: Float, val dip: Float) {
    companion object {
        fun random(): Turn {
            val side = if (kotlin.random.Random.nextBoolean()) -1f else 1f
            return Turn(
                side * (LEAN_LEAST + kotlin.random.Random.nextFloat() * (LEAN_MOST - LEAN_LEAST)),
                side * (SPIN_LEAST + kotlin.random.Random.nextFloat() * (SPIN_MOST - SPIN_LEAST)),
                DIP_LEAST + kotlin.random.Random.nextFloat() * (DIP_MOST - DIP_LEAST),
            )
        }
    }
}

/* Pulling down, an element is drawn part of the way to the page's centre, shrinking, fading and leaning its own way; from the threshold it swells and spins out of sight the same way. The pull moved every element in one rigid motion; each first dips by its own depth, then travels GATHER_REACH of its way before the threshold and the rest with the pop. */
private fun GraphicsLayerScope.gather(towardCentre: Offset, rise: Float, pop: Float, turn: Turn) {
    val dipping = (rise / DIP_SHARE).coerceIn(0f, 1f)
    val travel = ((rise - DIP_SHARE) / (1f - DIP_SHARE)).coerceIn(0f, 1f)
    val way = GATHER_REACH * travel + (1f - GATHER_REACH) * pop
    translationX = towardCentre.x * GATHER * way
    translationY = towardCentre.y * GATHER * way + turn.dip.dp.toPx() * dipping * (1f - travel)
    val scale = (1f - GATHER_SHRINK * rise) * ((1f - pop) + POP_SWELL * 2f * sin(PI.toFloat() * pop))
    scaleX = scale
    scaleY = scale
    rotationZ = turn.lean * rise + turn.spin * pop
    alpha = (1f - GATHER_FADE * rise) * (1f - pop)
}

/* Swiping between home and the drawer popped the leaving icons out one by one; the leaving side rises, shrinks and fades in a quick sweep while the arriving side rises in the same way. The sweep ran by column only; it runs row by row from the bottom, right to left within a row, `lag` being a tile's place in that order. */
private fun sweep(progress: Float, lag: Float, delay: Float): Float =
    ((progress - delay - lag * SWEEP_SPREAD) / SWEEP_LENGTH).coerceIn(0f, 1f)

private fun sweepLag(row: Int, column: Int, rows: Int, columns: Int): Float {
    val cells = rows * columns - 1
    return if (cells < 1) 0f else ((rows - 1 - row) * columns + (columns - 1 - column)).coerceIn(0, cells).toFloat() / cells
}

/* Home's icons rose less than the drawer's, which also rode its container's lift; every icon carries the whole rise itself, so both sides travel the same way and the drawer's own top bar stays still. */
private fun GraphicsLayerScope.leave(progress: Float, lag: Float) {
    translationY = -progress * (DRAWER_RISE + TILE_RISE).toPx()
    scaleX = 1f - LEAVE_SHRINK * progress
    scaleY = 1f - LEAVE_SHRINK * progress
    alpha = 1f - sweep(progress, lag, 0f)
}

/* Home's icons came back flat from the drawer because the overshoot was clipped before it reached them, then bounced too far once it did; progress past 1 lifts them by a LANDING_LIFT share of the rise. */
private fun GraphicsLayerScope.arrive(progress: Float, lag: Float) {
    val shown = sweep(progress, lag, ARRIVE_DELAY)
    val travel = (1f - progress).coerceAtLeast(0f) - (progress - 1f).coerceAtLeast(0f) * LANDING_LIFT
    translationY = travel * DRAWER_RISE.toPx() + (1f - shown) * ARRIVE_RISE.toPx()
    scaleX = 1f - ARRIVE_SHRINK * (1f - shown)
    scaleY = 1f - ARRIVE_SHRINK * (1f - shown)
    alpha = shown
}

private fun Modifier.retracting(progress: () -> Float): Modifier = graphicsLayer {
    val share = progress()
    scaleX = 1f - RETRACT_WIDTH * share
    scaleY = 1f - RETRACT_HEIGHT * share
}

/* A pager clips its pages to its own height, so icons flying in and out between home and the drawer, and rising and swelling into the grid on an unlock, were cut at the grid's top and bottom; while either moves, the pager grows past its bounds and pads its pages back into place, and gives the room back at rest so it does not take the header's or the dock's touches. */
@Composable
private fun rememberSwipeOverflow(state: HomeState): Dp {
    val isMoving by remember { derivedStateOf { state.drawer.value != 0f && state.drawer.value != 1f || state.search.value != 0f || state.isEntering } }
    return if (isMoving) SWIPE_OVERFLOW else 0.dp
}

private fun Modifier.overflowing(overflow: Dp) = layout { measurable, constraints ->
    val extra = overflow.roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + 2 * extra, maxHeight = constraints.maxHeight + 2 * extra))
    layout(placeable.width, placeable.height - 2 * extra) { placeable.place(0, -extra) }
}

private val SWIPE_OVERFLOW = 240.dp

@Composable
private fun HomeLayer(state: HomeState, pager: PagerState) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(BAR_ROOM))
        val density = LocalDensity.current
        val overflow = rememberSwipeOverflow(state)
        HorizontalPager(
            state = pager,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned {
                    val bounds = it.boundsInRoot()
                    val side = with(density) { GRID_SIDE.toPx() }
                    state.gridBounds = Rect(bounds.left + side, bounds.top, bounds.right - side, bounds.bottom)
                }
                .retracting { max(state.drawer.value, state.search.value).coerceIn(0f, 1f) }
                .overflowing(overflow),
            beyondViewportPageCount = 8,
        ) { page -> Box(Modifier.padding(vertical = overflow)) { HomePage(state, page) } }
        Spacer(Modifier.height(DOTS_HEIGHT + DOCK_HEIGHT + 20.dp))
    }
}

@Composable
private fun HomePage(state: HomeState, page: Int) {
    val grid = state.grid
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(horizontal = GRID_SIDE)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        state.menu = null
                        state.isEditing = false
                        Island.now.closeHome()
                    },
                    onLongPress = {
                        Haptics.play(Haptic.Expand)
                        state.isEditing = true
                    },
                )
            },
    ) {
        val cellWidth = maxWidth / grid.columns
        val cellHeight = maxHeight / grid.rows
        val drag = state.drag
        val folder = drag?.let { state.folderTarget(it) }?.takeIf { it.cell.page == page }
        val target = drag?.takeIf { folder == null }?.let { current -> state.target(current)?.takeIf { it.page == page && !state.isOverRemove(current) } }
        if (target != null) {
            Box(
                Modifier
                    .offset(cellWidth * target.column, cellHeight * target.row)
                    .size(cellWidth * target.width, cellHeight * target.height)
                    .padding(WIDGET_INSET)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), SquircleShape(22.dp)),
            )
        }
        if (folder != null) {
            Box(
                Modifier
                    .offset(cellWidth * folder.cell.column, cellHeight * folder.cell.row)
                    .size(cellWidth, cellHeight),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.padding(bottom = 18.dp).size(ICON + 16.dp).clip(SquircleShape(24.dp)).background(Color.White.copy(alpha = 0.18f)))
            }
        }
        val pageTiles = state.tiles.filter { it.cell.page == page }.sortedWith(compareBy({ it.cell.row }, { it.cell.column }))
        val pageWidth = constraints.maxWidth.toFloat()
        val pageHeight = constraints.maxHeight.toFloat()
        pageTiles.forEachIndexed { order, tile ->
            key(tile.id) {
                val turn = remember(state.pullCount) { Turn.random() }
                val x by animateDpAsState(cellWidth * tile.cell.column, spring(HomeState.DAMPING, HomeState.STIFFNESS), label = "tileX")
                val y by animateDpAsState(cellHeight * tile.cell.row, spring(HomeState.DAMPING, HomeState.STIFFNESS), label = "tileY")
                val placement = Modifier
                    .offset(x, y)
                    .size(cellWidth * tile.cell.width, cellHeight * tile.cell.height)
                    .graphicsLayer {
                        val isDown = state.search.value > max(state.drawer.value, 0f)
                        val progress = max(state.drawer.value, state.search.value).coerceIn(0f, 1f)
                        val centreX = (cellWidth * (tile.cell.column + tile.cell.width / 2f)).toPx()
                        val lag = sweepLag(tile.cell.row + tile.cell.height - 1, tile.cell.column + tile.cell.width - 1, grid.rows, grid.columns)
                        if (isDown) {
                            val rise = (progress / HomeState.OPEN_SHARE).coerceIn(0f, 1f)
                            val pop = popShare(((progress - HomeState.OPEN_SHARE) / (1f - HomeState.OPEN_SHARE)).coerceIn(0f, 1f), order, pageTiles.size)
                            val centreY = (cellHeight * (tile.cell.row + tile.cell.height / 2f)).toPx()
                            gather(Offset(pageWidth / 2f - centreX, pageHeight / 2f - centreY), rise, pop, turn)
                        } else if (state.drawerSide > 0f) {
                            leave(progress, lag)
                        } else {
                            arrive(1f - state.drawer.value, lag)
                        }
                        if (state.isEntering) {
                            val centreY = (cellHeight * (tile.cell.row + tile.cell.height / 2f)).toPx()
                            val settle = state.unlockIcon(hypot(centreX - pageWidth / 2f, centreY - pageHeight / 2f) / hypot(pageWidth / 2f, pageHeight / 2f))
                            translationY += (1f - settle) * state.iconRise.dp.toPx()
                            scaleX *= state.iconScale + (1f - state.iconScale) * settle
                            scaleY *= state.iconScale + (1f - state.iconScale) * settle
                        }
                    }
                when (tile) {
                    is AppTile -> state.catalog.find(tile.key)?.let { AppIcon(state, it, Payload.Placed(tile), placement, hasLabel = true) }
                    is WidgetTile -> WidgetView(state, tile, placement)
                    is FolderTile -> FolderIcon(state, tile, placement)
                }
            }
        }
    }
}

private fun PagerState.position(): Float = currentPage + currentPageOffsetFraction

/* Home and the drawer each drew a row of dots of their own, crossfading as the drawer opened; one row stands for both, and on switching sides the lit dot stays where it is while the other side's dots pop in and out around it. */
@Composable
private fun PageDots(state: HomeState, home: PagerState, drawer: PagerState, modifier: Modifier) {
    val isDrawerSide by remember { derivedStateOf { state.drawer.value > 0.5f } }
    val pager = if (isDrawerSide) drawer else home
    PageDots(isDrawerSide, pager.pageCount, pager.currentPage, { pager.position() }, modifier.graphicsLayer { alpha = 1f - state.search.value.coerceIn(0f, 1f) })
}

/* Dots were added and taken away by animating their width, which squished them; each dot keys on its place relative to the page that was lit when the row last changed side, and scale-pops in or out from the lit dot outward, each DOT_STAGGER after its neighbour. */
@Composable
private fun PageDots(side: Boolean, pageCount: Int, page: Int, position: () -> Float, modifier: Modifier = Modifier) {
    val count = if (pageCount < 2) 0 else pageCount
    val anchor = remember { intArrayOf(page) }
    val shownSide = remember { booleanArrayOf(side) }
    val lastPage = remember { intArrayOf(page) }
    val currentPage by rememberUpdatedState(page)
    val dots = remember { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>().apply { for (offset in -page until count - page) put(offset, Animatable(1f)) } }
    SideEffect { if (side == shownSide[0]) lastPage[0] = page }
    LaunchedEffect(side, count) {
        if (side != shownSide[0]) {
            val shift = anchor[0] - lastPage[0]
            val moved = dots.mapKeys { it.key + shift }
            dots.clear()
            dots.putAll(moved)
            shownSide[0] = side
            anchor[0] = currentPage
            lastPage[0] = currentPage
        }
        val lit = currentPage - anchor[0]
        val wanted = -anchor[0] until count - anchor[0]
        wanted.forEach { if (it !in dots) dots[it] = Animatable(0f) }
        val arriving = wanted.filter { dots.getValue(it).targetValue < 1f || dots.getValue(it).value < 1f }
        val leaving = dots.keys.filter { it !in wanted }
        val nearest = arriving.minOfOrNull { abs(it - lit) } ?: 0
        val farthest = leaving.maxOfOrNull { abs(it - lit) } ?: 0
        arriving.forEach { offset ->
            launch {
                delay(DOT_STAGGER * (abs(offset - lit) - nearest))
                dots[offset]?.animateTo(1f, spring(HomeState.LAND_DAMPING, HomeState.STIFFNESS))
            }
        }
        leaving.forEach { offset ->
            launch {
                delay(DOT_STAGGER * (farthest - abs(offset - lit)))
                dots[offset]?.animateTo(0f, spring(HomeState.DAMPING, HomeState.STIFFNESS))
                dots.remove(offset)
            }
        }
    }
    Row(modifier.fillMaxWidth().height(DOTS_HEIGHT), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        dots.keys.sorted().forEach { offset ->
            val dot = dots[offset] ?: return@forEach
            key(offset) {
                // The presence spring dips below 0 as a dot leaves, and a negative width crashed the launcher on closing the drawer, so the share is held to 0..1.
                val presence = dot.value.coerceIn(0f, 1f)
                val nearness = (1f - abs(position() - (offset + anchor[0]))).coerceIn(0f, 1f)
                val width = 5.dp + 11.dp * nearness
                Box(Modifier.width((width + 6.dp) * presence).height(5.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .requiredWidth(width)
                            .height(5.dp)
                            .graphicsLayer {
                                scaleX = dot.value.coerceAtLeast(0f)
                                scaleY = dot.value.coerceAtLeast(0f)
                                alpha = presence
                            }
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.35f + 0.55f * nearness)),
                    )
                }
            }
        }
    }
}

@Composable
fun AppIcon(state: HomeState, app: App, payload: Payload, modifier: Modifier, hasLabel: Boolean, onLaunched: () -> Unit = {}) {
    val view = LocalView.current
    val bounds = remember { arrayOf(Rect.Zero) }
    val isLifted = state.drag?.payload == payload
    Column(
        modifier
            .graphicsLayer { alpha = if (isLifted) 0f else 1f }
            .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
            .liftable(
                key = payload,
                onLift = { local -> state.lift(payload, app.icon, bounds[0].size, local, bounds[0].topLeft + local) },
                onMove = state::move,
                onDrop = state::drop,
            )
            .pressable {
                launch(state, app, view, bounds[0])
                onLaunched()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(app.icon, app.label, Modifier.size(ICON))
            if (hasLabel) RingLabel(app.label)
        }
    }
}

/* The name stood under the icon in the mono face and was cut at the cell's edge; it runs round the icon clockwise from nine o'clock in the system face, as the Dashboard's connection names circle their buttons, and fades out past its arc. */
@Composable
private fun RingLabel(text: String) {
    val measurer = rememberTextMeasurer()
    val style = labelStyle()
    val glyphs = remember(text, style) { text.map { measurer.measure(it.toString(), style) } }
    val tall = glyphs.maxOfOrNull { it.size.height } ?: 0
    Canvas(Modifier.size(ICON + RING_GAP * 2 + with(LocalDensity.current) { tall.toDp() } * 2)) {
        val radius = ICON.toPx() / 2f + RING_GAP.toPx() + tall / 2f
        val centre = Offset(size.width / 2f, size.height / 2f)
        var turn = RING_START
        glyphs.forEach { glyph ->
            val sweep = glyph.size.width / radius * 180f / PI.toFloat()
            val travelled = turn + sweep / 2f - RING_START
            val shown = ((RING_ARC - travelled) / RING_FADE).coerceIn(0f, 1f)
            if (shown > 0f) {
                rotate(turn + sweep / 2f, centre) {
                    translate(centre.x - glyph.size.width / 2f, centre.y - radius - glyph.size.height / 2f) {
                        drawText(glyph, alpha = shown)
                    }
                }
            }
            turn += sweep
        }
    }
}

private fun launch(state: HomeState, app: App, view: View, bounds: Rect) {
    val icon = Rect(bounds.center, 0f).inflate(bounds.minDimension / 2f)
    state.catalog.launch(app, view, android.graphics.Rect(icon.left.roundToInt(), icon.top.roundToInt(), icon.right.roundToInt(), icon.bottom.roundToInt()))
}

@Composable
fun IconLabel(text: String, modifier: Modifier = Modifier, style: TextStyle = labelStyle(), isCentred: Boolean = true) {
    var isOverflowing by remember(text) { mutableStateOf(false) }
    BasicText(
        text,
        if (isOverflowing) modifier.fadeEnd(14.dp) else modifier,
        style = style.copy(textAlign = if (isOverflowing || !isCentred) TextAlign.Start else TextAlign.Center),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { if (it.didOverflowWidth) isOverflowing = true },
    )
}

@Composable
fun labelStyle(color: Color = Palette.textBright, size: Float = 0.66f): TextStyle =
    type(size, color, Faces.mono, lineHeight = 1.2f).copy(fontFamily = FontFamily.Default, shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 6f))

@Composable
private fun WidgetView(state: HomeState, tile: WidgetTile, modifier: Modifier) {
    val bounds = remember { arrayOf(Rect.Zero) }
    val density = LocalDensity.current
    val payload = Payload.Placed(tile)
    val isLifted = state.drag?.payload == payload
    Box(
        modifier
            .padding(WIDGET_INSET)
            .graphicsLayer { alpha = if (isLifted) 0.3f else 1f }
            .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
            .onSizeChanged { size ->
                with(density) { state.widgets.resize(tile.widgetId, size.width.toDp().value, size.height.toDp().value) }
            }
            .liftable(
                key = payload,
                onLift = { local -> state.lift(payload, null, bounds[0].size, local, bounds[0].topLeft + local) },
                onMove = state::move,
                onDrop = state::drop,
            ),
    ) {
        AndroidView(
            factory = { context -> state.widgets.view(tile.widgetId) ?: View(context) },
            modifier = Modifier.fillMaxSize().clip(SquircleShape(22.dp)),
        )
    }
}

@Composable
private fun DrawerLayer(state: HomeState, pages: List<List<App>>, pager: PagerState, mark: Mark) {
    val grid = state.settings.drawer
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (state.drawer.value * 3f).coerceIn(0f, 1f)
            }
            .pointerInput(Unit) { detectTapGestures { state.menu = null } }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val isMoreShown by remember { derivedStateOf { state.drawer.value >= MORE_FROM } }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(BAR_ROOM + 20.dp).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Bottom) {
                MoreGlyph(isMoreShown, Modifier.size(40.dp).graphicsLayer { alpha = 1f - state.search.value.coerceIn(0f, 1f) }.clip(CircleShape).pressable(pressedScale = 0.85f) { state.isShowingSettings = true })
            }
            val overflow = rememberSwipeOverflow(state)
            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .overflowing(overflow)
                    .graphicsLayer {
                        val missing = 1f - state.drawer.value.coerceIn(0f, 1f)
                        scaleX = 1f - RETRACT_WIDTH * missing
                        scaleY = 1f - RETRACT_HEIGHT * missing
                    },
            ) { page ->
                BoxWithConstraints(Modifier.fillMaxSize().padding(vertical = overflow).padding(horizontal = GRID_SIDE)) {
                    val cellWidth = maxWidth / grid.columns
                    val cellHeight = maxHeight / grid.rows
                    val count = pages[page].size
                    val pageWidth = constraints.maxWidth.toFloat()
                    val pageHeight = constraints.maxHeight.toFloat()
                    pages[page].forEachIndexed { index, app ->
                        key(app.key) {
                            val turn = remember(state.pullCount) { Turn.random() }
                            Box(
                                Modifier
                                    .offset(cellWidth * (index % grid.columns), cellHeight * (index / grid.columns))
                                    .size(cellWidth, cellHeight)
                                    .graphicsLayer {
                                        val down = state.search.value.coerceIn(0f, 1f)
                                        val centreX = (cellWidth * (index % grid.columns + 0.5f)).toPx()
                                        if (down > 0f) {
                                            val rise = (down / HomeState.OPEN_SHARE).coerceIn(0f, 1f)
                                            val pop = popShare(((down - HomeState.OPEN_SHARE) / (1f - HomeState.OPEN_SHARE)).coerceIn(0f, 1f), index, count)
                                            val centreY = (cellHeight * (index / grid.columns + 0.5f)).toPx()
                                            gather(Offset(pageWidth / 2f - centreX, pageHeight / 2f - centreY), rise, pop, turn)
                                        } else {
                                            val lag = sweepLag(index / grid.columns, index % grid.columns, grid.rows, grid.columns)
                                            val drawer = state.drawer.value
                                            if (state.drawerSide > 0f) arrive(drawer, lag) else leave(1f - drawer.coerceIn(0f, 1f), lag)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val isMarked = app.key == state.markedKey
                                if (isMarked) Box(Modifier.size(ICON + 12.dp).graphicsLayer { alpha = mark.glow.value }.clip(SquircleShape(24.dp)).background(Color.White.copy(alpha = MARK_ALPHA)))
                                AppIcon(state, app, Payload.Fresh(app), if (isMarked) Modifier.fillMaxSize().graphicsLayer { rotationZ = mark.wiggle.value * WIGGLE_ANGLE } else Modifier.fillMaxSize(), hasLabel = true)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(DOTS_HEIGHT + DOCK_HEIGHT + 20.dp))
        }
    }
}

/* The three dots faded with the drawer as one; once the apps have arrived they pop in one by one from the top, and leave bottom first before the apps go. */
@Composable
private fun MoreGlyph(isShown: Boolean, modifier: Modifier) {
    val dots = remember { List(3) { Animatable(0f) } }
    LaunchedEffect(isShown) {
        dots.forEachIndexed { index, dot ->
            launch {
                delay(DOT_STAGGER * if (isShown) index else dots.size - 1 - index)
                dot.animateTo(if (isShown) 1f else 0f, spring(HomeState.LAND_DAMPING, HomeState.STIFFNESS))
            }
        }
    }
    Canvas(modifier) {
        val radius = 1.8.dp.toPx()
        val gap = 6.dp.toPx()
        dots.forEachIndexed { index, dot ->
            val share = dot.value
            if (share > 0f) drawCircle(Palette.textBright, radius * share, Offset(size.width / 2f, size.height / 2f + (index - 1) * gap))
        }
    }
}

@Composable
fun SearchGlyph(color: Color, modifier: Modifier = Modifier.size(18.dp)) {
    Canvas(modifier) {
        val stroke = 1.6.dp.toPx()
        val radius = size.minDimension * 0.34f
        val centre = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color, radius, centre, style = Stroke(stroke))
        val start = centre + Offset(radius * 0.72f, radius * 0.72f)
        drawLine(color, start, Offset(size.width * 0.92f, size.height * 0.92f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun FolderIcon(state: HomeState, tile: FolderTile, modifier: Modifier) {
    val bounds = remember { arrayOf(Rect.Zero) }
    val payload = Payload.Placed(tile)
    val isLifted = state.drag?.payload == payload
    val apps = tile.keys.mapNotNull { state.catalog.find(it) }
    Column(
        modifier
            .graphicsLayer { alpha = if (isLifted) 0f else 1f }
            .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
            .liftable(
                key = payload,
                onLift = { local -> state.lift(payload, apps.firstOrNull()?.icon, bounds[0].size, local, bounds[0].topLeft + local) },
                onMove = state::move,
                onDrop = state::drop,
            )
            .pressable(haptic = Haptic.Expand) { state.openFolderId = tile.id },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(ICON).glass(SquircleShape(18.dp), Palette.panel.copy(alpha = 0.6f)).padding(7.dp)) {
            apps.take(4).forEachIndexed { index, app ->
                Image(
                    app.icon,
                    null,
                    Modifier
                        .size((ICON - 14.dp) / 2)
                        .offset((ICON - 14.dp) / 2 * (index % 2), (ICON - 14.dp) / 2 * (index / 2))
                        .padding(2.dp),
                )
            }
        }
        IconLabel(tile.name, Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp))
    }
}

@Composable
private fun FolderView(state: HomeState, folder: FolderTile) {
    val grid = state.settings.folder
    val apps = folder.keys.mapNotNull { state.catalog.find(it) }
    val pages = remember(apps, grid) { apps.chunked(grid.cells).ifEmpty { listOf(emptyList()) } }
    val pager = rememberPagerState { pages.size }
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(Durations.GROW, easing = Curves.enter)) }
    val isHidden = state.drag != null
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (isHidden) 0f else entrance.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = 0.45f))
            .pointerInput(Unit) {
                detectTapGestures {
                    state.renameFolder(folder.id, name.trim().ifEmpty { HomeState.FOLDER_NAME })
                    state.openFolderId = null
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(FOLDER_CELL * grid.columns + 28.dp)
                .graphicsLayer {
                    val scale = 0.85f + 0.15f * entrance.value
                    scaleX = scale
                    scaleY = scale
                }
                .glass(SquircleShape(32.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = type(1f, Palette.textBright, Faces.mono).copy(textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Palette.textBright),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { state.renameFolder(folder.id, name.trim().ifEmpty { HomeState.FOLDER_NAME }) }),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
            )
            HorizontalPager(state = pager, modifier = Modifier.width(FOLDER_CELL * grid.columns).height(FOLDER_CELL * grid.rows)) { page ->
                Box(Modifier.fillMaxSize()) {
                    pages[page].forEachIndexed { index, app ->
                        key(app.key) {
                            AppIcon(
                                state,
                                app,
                                Payload.Foldered(folder.id, app),
                                Modifier
                                    .offset(FOLDER_CELL * (index % grid.columns), FOLDER_CELL * (index / grid.columns))
                                    .size(FOLDER_CELL),
                                hasLabel = true,
                            ) { state.openFolderId = null }
                        }
                    }
                }
            }
            if (pages.size > 1) PageDots(false, pages.size, pager.currentPage, { pager.position() })
        }
    }
}

@Composable
private fun SettingsSheet(state: HomeState) {
    val context = LocalContext.current
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, spring(HomeState.DAMPING, HomeState.STIFFNESS)) }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = entrance.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = 0.4f))
            .pointerInput(Unit) { detectTapGestures { state.isShowingSettings = false } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(10.dp)
                .navigationBarsPadding()
                .graphicsLayer { translationY = (1f - entrance.value) * 80.dp.toPx() }
                .glass(SquircleShape(30.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(vertical = 18.dp),
        ) {
            BasicText("Launcher", Modifier.padding(start = 22.dp, bottom = 10.dp), style = type(1f, Palette.textBright, Faces.mono))
            GridChoice("Home grid", GridSize.PAGES, state.settings.home, state::setHomeGrid)
            GridChoice("App drawer", GridSize.PAGES, state.settings.drawer, state.settings::chooseDrawer)
            GridChoice("Folders", GridSize.FOLDERS, state.settings.folder, state.settings::chooseFolder)
            Row(Modifier.padding(start = 18.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EditPill("Widgets") {
                    state.isShowingSettings = false
                    state.isPickingWidget = true
                }
                EditPill("Wallpaper") {
                    state.isShowingSettings = false
                    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }
                }
            }
        }
    }
}

@Composable
private fun GridChoice(label: String, choices: List<GridSize>, chosen: GridSize, onChoose: (GridSize) -> Unit) {
    BasicText(label, Modifier.padding(start = 22.dp, top = 12.dp, bottom = 8.dp), style = type(0.62f, Palette.textMuted, Faces.mono))
    Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { size ->
            val isChosen = size == chosen
            BasicText(
                size.label,
                Modifier
                    .clip(SquircleShape(16.dp))
                    .background(if (isChosen) Palette.textBright else Palette.sunken)
                    .pressable(pressedScale = 0.92f, haptic = Haptic.Toggle) { onChoose(size) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                style = type(0.75f, if (isChosen) Palette.panelSolid else Palette.textBright, Faces.mono),
            )
        }
    }
}

@Composable
private fun RemoveZone(state: HomeState) {
    val drag = state.drag
    val isShown = drag?.payload is Payload.Placed
    val isOver = drag?.let { state.isOverRemove(it) } == true
    LaunchedEffect(isShown) { Island.now.showRemove(isShown) }
    LaunchedEffect(isOver) {
        if (isOver) Haptics.play(Haptic.Toggle)
        Island.now.isOverRemove = isOver
    }
    DisposableEffect(Unit) { onDispose { Island.now.showRemove(false) } }
}

@Composable
private fun EditBar(state: HomeState) {
    val context = LocalContext.current
    AnimatedVisibility(
        state.isEditing && state.drag == null,
        Modifier.fillMaxSize(),
        enter = fadeIn(tween(Durations.CONTENT_DROP)) + scaleIn(tween(Durations.GROW, easing = Curves.enter), initialScale = 0.9f),
        exit = fadeOut(tween(Durations.POP_OUT)) + scaleOut(tween(Durations.POP_OUT), targetScale = 0.9f),
    ) {
        Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = DOCK_HEIGHT + 44.dp), contentAlignment = Alignment.BottomCenter) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EditPill("Widgets") {
                    state.isEditing = false
                    state.isPickingWidget = true
                }
                EditPill("Wallpaper") {
                    state.isEditing = false
                    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }
                }
                EditPill("Launcher") {
                    state.isEditing = false
                    state.isShowingSettings = true
                }
            }
        }
    }
}

@Composable
private fun EditPill(label: String, onClick: () -> Unit) {
    BasicText(
        label,
        Modifier
            .glass(SquircleShape(20.dp))
            .pressable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        style = type(0.8f, Palette.textBright, Faces.mono),
    )
}

@Composable
private fun TileMenuView(state: HomeState, menu: Menu) {
    val view = LocalView.current
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val options = buildList<Pair<String, () -> Unit>> {
        val app = menu.app
        val tile = menu.tile
        if (app != null && menu.isFromSearch) {
            add("Delete" to { state.catalog.uninstall(app) })
            add("Find" to { state.find(app) })
        } else if (app != null) {
            add("App info" to { state.catalog.showDetails(app) })
            val folderId = menu.folderId
            if (folderId != null) add("Take out of folder" to { state.removeFromFolder(folderId, app) })
            else if (tile == null) add("Add to home" to { state.addToHome(app) })
            add("Uninstall" to { state.catalog.uninstall(app) })
        }
        if (tile != null) add((when (tile) { is WidgetTile -> "Remove widget"; is FolderTile -> "Remove folder"; else -> "Remove from home" }) to { state.remove(tile) })
    }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { state.menu = null } }) {
        val margin = with(density) { 12.dp.toPx() }
        val x = (menu.anchor.center.x - size.width / 2f).coerceIn(margin, view.width - size.width - margin)
        val above = menu.anchor.top - size.height - margin
        val y = if (above > margin * 6) above else menu.anchor.bottom + margin
        Column(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .onSizeChanged { size = it }
                .graphicsLayer { alpha = if (size == IntSize.Zero) 0f else 1f }
                .glass(SquircleShape(22.dp))
                .padding(vertical = 6.dp),
        ) {
            options.forEach { (label, action) ->
                BasicText(
                    label,
                    Modifier
                        .pressable {
                            state.menu = null
                            action()
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    style = type(0.8f, Palette.textBright, Faces.mono),
                )
            }
        }
    }
}

@Composable
private fun WidgetPicker(state: HomeState) {
    val choices by produceState<List<WidgetChoice>?>(null) {
        value = withContext(kotlinx.coroutines.Dispatchers.IO) { state.widgets.choices() }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .pointerInput(Unit) { detectTapGestures { state.isPickingWidget = false } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(10.dp)
                .navigationBarsPadding()
                .glass(SquircleShape(30.dp))
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            BasicText("Widgets", Modifier.padding(start = 22.dp, top = 20.dp, bottom = 8.dp), style = type(1f, Palette.textBright, Faces.mono))
            val list = choices
            if (list == null) {
                BasicText("Reading widgets…", Modifier.padding(22.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
            } else {
                LazyColumn(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    items(list, key = { it.provider.provider.flattenToString() + it.provider.profile.hashCode() }) { choice ->
                        val (width, height) = state.widgets.span(choice.provider, state.cellSize.width, state.cellSize.height, state.grid)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressable(pressedScale = 0.97f) {
                                    state.isPickingWidget = false
                                    state.onAddWidget(choice.provider)
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(96.dp, 72.dp).clip(SquircleShape(14.dp)).background(Palette.sunken), contentAlignment = Alignment.Center) {
                                choice.preview?.let { Image(it, null, Modifier.padding(6.dp)) }
                            }
                            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                                IconLabel(choice.label, Modifier.fillMaxWidth(), type(0.8f, Palette.textBright, Faces.mono), isCentred = false)
                                BasicText("${choice.appLabel} · $width×$height", style = type(0.66f, Palette.textMuted, Faces.mono))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DragLayer(state: HomeState) {
    val drag = state.drag ?: return
    val density = LocalDensity.current
    Box(
        Modifier
            .offset { (drag.pointer - drag.grab).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
            .size(with(density) { drag.size.width.toDp() }, with(density) { drag.size.height.toDp() })
            .graphicsLayer {
                scaleX = LIFTED
                scaleY = LIFTED
            },
        contentAlignment = Alignment.Center,
    ) {
        val icon = drag.icon
        if (icon != null) {
            Image(icon, null, Modifier.size(ICON))
        } else {
            Box(Modifier.fillMaxSize().glass(SquircleShape(22.dp), Palette.panel.copy(alpha = 0.7f)))
        }
    }
}
