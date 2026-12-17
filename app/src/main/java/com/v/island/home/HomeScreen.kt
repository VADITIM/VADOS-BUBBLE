package com.v.island.home

import android.content.Intent
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import com.v.island.bubble.Glyph
import com.v.island.bubble.GlyphIcon
import com.v.island.bubble.Glyphs
import com.v.island.bubble.TRASH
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
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.composed
import androidx.compose.ui.viewinterop.AndroidView
import com.v.island.bubble.Island
import com.v.island.settings.Backdrop
import com.v.island.settings.backdropSource
import com.v.island.bubble.NowBubble
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.LayoutDirection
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
import kotlin.math.min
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
private val SHEET_BLUR = 24.dp
private const val SHEET_CONTENT_AT = 0.45f
private const val WALLPAPER_SHRINK = 4
private val WALLPAPER_GAP = 14.dp
private val WALLPAPER_FRAME_GAP = 16.dp
private val WALLPAPER_LINK = 36.dp
private val WALLPAPER_BRIDGE = 8.dp
private const val WALLPAPER_ASIDE = 0.45f
private const val WALLPAPER_ASIDE_SCALE = 0.9f
private const val WALLPAPER_FADE = 220
private const val WALLPAPER_ABOVE_PILL = 14f
private val SHEET_ACTION_HEIGHT = 54.dp
private const val EDIT_SCRIM = 0.4f
/* Mirrors the Dashboard's connection colours in vas/Palette.kt: hotspot, plane and wifi. */
private val EDIT_WIDGETS = Color(0xFF30D158)
private val EDIT_WALLPAPER = Color(0xFFFF9F0A)
private val EDIT_LAUNCHER = Color(0xFF0A84FF)
private val MENU_BLUR = 5.dp
private const val EDIT_ABOVE_PILL = 18f
private const val SHEET_SCRIM = 0.55f
private const val SHEET_SHADE = 0.7f
private const val SHEET_DAMPING = 0.62f
private const val SHEET_STIFFNESS = 420f
private const val SHEET_POP = 0.35f
private const val SHEET_LEAVE = 320
private const val SHEET_LEAVE_SHORTEST = 0.4f
private const val SHEET_FACE_OUT = 130
private const val SHEET_FACE_IN = 200
private const val SHEET_ENTRIES_AFTER = 120L
private const val SHEET_ENTRIES_SPAN = 900f
private const val SHEET_ENTRY_STAGGER = 55f
private const val SHEET_ENTRY_TIME = 320f
private const val SHEET_ENTRY_RISE = 14f
private const val SHEET_ENTRY_SCALE = 0.94f
private val SHEET_TITLE_GAP = 12.dp
private val SHEET_HANDLE_ROOM = 22.dp
private val SHEET_HANDLE_WIDTH = 38.dp
private val SHEET_HANDLE_HEIGHT = 4.dp
private const val SHEET_PULL_DISMISS = 90f
private const val SHEET_PULL_RESIST = 0.25f
private val PICKER_READING = 64.dp
/* Mirrors the picker row: a 72dp preview, 10dp padding above and below, and the 8dp gap between rows. */
private val PICKER_ROW = 100.dp
private const val PICKER_DAMPING = 0.72f
private const val PICKER_STIFFNESS = 380f
private const val PICKER_GROW = 260L
private const val PICKER_STAGGER = 45L
private const val PICKER_STAGGERED = 8
private val PICKER_HEIGHT = 520.dp
private val PICKER_SEARCH = 48.dp
private val PICKER_CLEARANCE = 300f
private val SEGMENT_HEIGHT = 44.dp
private val SEGMENT_INSET = 4.dp
private const val SEGMENT_DAMPING = 0.72f
private const val SEGMENT_STIFFNESS = 520f
private val PILL_HEIGHT = 46.dp
private val PILL_FILL = Palette.panelSolid.copy(alpha = 0.94f)
private val MENU_GAP = 8.dp
private val FINGER_CLEAR = 44.dp
private val SIDE_REACH = 28.dp
private val MENU_RISE = 16.dp
private const val MENU_SCRIM = 0.22f
private const val MENU_SHRINK = 0.6f
private const val MENU_PRESSED = 0.94f
private const val MENU_DAMPING = 0.6f
private const val MENU_STIFFNESS = 1100f
private const val MENU_STAGGER = 28L
private const val MENU_LEAVE = 130
private val EDIT_GAP = 6.dp
private val HANDLE_REACH = 40.dp
private val HANDLE_LONG = 26.dp
private val HANDLE_THIN = 6.dp
private const val FRAME_SHRINK = 0.94f
private const val FRAME_ALPHA = 0.9f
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

/* Home's grid started under the bar and ended above the open Now pill while the drawer's started under its menu button and ended lower, so the two sides' rows stood at different heights and the drawer's last row sat on the dots; both share one box, the dots stand just above the idle pill and the grid just above them. */
private val GRID_TOP = BAR_ROOM + 28.dp
private val DOTS_BOTTOM = NOW_TOP + 10.dp
private val GRID_BOTTOM = DOTS_BOTTOM + DOTS_HEIGHT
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
    val isVeiled = state.menu != null || (state.isEditing && state.drag == null) || state.isPickingWidget || state.isShowingSettings || state.isPickingWallpaper
    val veil = animateFloatAsState(if (isVeiled) 1f else 0f, tween(Durations.PRESS_DOWN), label = "menuBlur")
    val menuBlur = with(LocalDensity.current) { MENU_BLUR.toPx() }
    LaunchedEffect(Unit) {
        snapshotFlow { max(max(state.drawer.value, state.search.value).coerceIn(0f, 1f) * DRAWER_BLUR, veil.value * menuBlur) }.collect { onBlur(it) }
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
        val backdrop = remember { Backdrop() }
        Box(Modifier.fillMaxSize().backdropSource(backdrop)) {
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
                        val blur = veil.value * menuBlur
                        renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Clamp) else null
                        scaleX = (1f - RECEDE_SHRINK * state.recede.value) * state.unlockScale
                        scaleY = scaleX
                        alpha = state.unlockAlpha
                    },
            ) { HomeLayer(state, pager) }
            if (isDrawerShown) DrawerLayer(state, drawerPages, drawerPager, mark)
            PageDots(state, pager, drawerPager, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = DOTS_BOTTOM))
            NowDock(state, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
        if (isSearchShown || state.drag?.payload is Payload.Found) SearchPanel(state, assistant)
        shownFolder?.let { FolderView(state, it) }
        RemoveZone(state)
        EditBar(state)
        TileMenuHost(state)
        SettingsSheet(state, backdrop)
        WidgetPicker(state, backdrop)
        WallpaperSheet(state, backdrop)
        DragLayer(state)
        WallpaperPreview(state)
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
            if (state.menu != null && !state.menuBounds.contains(offset)) state.menu = null
            state.resizingId = null
        },
        onVerticalDrag = { change, amount ->
            tracker.addPosition(change.uptimeMillis, change.position)
            if (state.drag != null || state.menu != null || state.isPickingWidget || state.isShowingSettings || state.isPickingWallpaper || state.wallpaperPreview != null || state.openFolderId != null) return@detectVerticalDragGestures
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

internal fun popShare(progress: Float, order: Int, count: Int): Float {
    val start = if (count > 1) POP_SPREAD * order / (count - 1) else 0f
    return ((progress - start) / (1f - POP_SPREAD)).coerceIn(0f, 1f)
}

internal class Turn(val lean: Float, val spin: Float, val dip: Float) {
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
internal fun GraphicsLayerScope.gather(towardCentre: Offset, rise: Float, pop: Float, turn: Turn) {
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

internal fun sweepLag(row: Int, column: Int, rows: Int, columns: Int): Float {
    val cells = rows * columns - 1
    return if (cells < 1) 0f else ((rows - 1 - row) * columns + (columns - 1 - column)).coerceIn(0, cells).toFloat() / cells
}

/* Home's icons rose less than the drawer's, which also rode its container's lift; every icon carries the whole rise itself, so both sides travel the same way and the drawer's own top bar stays still. */
internal fun GraphicsLayerScope.leave(progress: Float, lag: Float) {
    translationY = -progress * (DRAWER_RISE + TILE_RISE).toPx()
    scaleX = 1f - LEAVE_SHRINK * progress
    scaleY = 1f - LEAVE_SHRINK * progress
    alpha = 1f - sweep(progress, lag, 0f)
}

/* Home's icons came back flat from the drawer because the overshoot was clipped before it reached them, then bounced too far once it did; progress past 1 lifts them by a LANDING_LIFT share of the rise. */
internal fun GraphicsLayerScope.arrive(progress: Float, lag: Float) {
    val shown = sweep(progress, lag, ARRIVE_DELAY)
    val travel = (1f - progress).coerceAtLeast(0f) - (progress - 1f).coerceAtLeast(0f) * LANDING_LIFT
    translationY = travel * DRAWER_RISE.toPx() + (1f - shown) * ARRIVE_RISE.toPx()
    scaleX = 1f - ARRIVE_SHRINK * (1f - shown)
    scaleY = 1f - ARRIVE_SHRINK * (1f - shown)
    alpha = shown
}

/* A sideways pull moved only the page, and at the first or last page nothing moved at all; the tiles nearest the finger are drawn after it on their own, and spring back past their place when it lets go. */
private fun Modifier.tugging(state: HomeState): Modifier = composed {
    val placed = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    onGloballyPositioned { placed[0] = it }.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            var isTugging = false
            while (true) {
                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val drag = change.position - down.position
                if (!isTugging && state.drag == null && abs(drag.x) > TUG_SLOP.toPx() && abs(drag.x) > abs(drag.y)) isTugging = true
                if (isTugging) {
                    val coordinates = placed[0] ?: continue
                    val most = TUG_MOST.toPx()
                    state.tugTo(coordinates.localToRoot(change.position), Offset(most * kotlin.math.tanh(drag.x * TUG_SHARE / most), most * kotlin.math.tanh(drag.y * TUG_SHARE / most)))
                }
            }
            if (isTugging) state.releaseTug()
        }
    }
}

internal fun GraphicsLayerScope.tugged(state: HomeState, centre: Offset) {
    val tug = state.tug
    if (tug == Offset.Zero) return
    val distance = (centre - state.tugAt).getDistance() / TUG_REACH.toPx()
    val weight = kotlin.math.exp(-distance * distance)
    translationX += tug.x * weight
    translationY += tug.y * weight
}

private val TUG_SLOP = 8.dp
private val TUG_MOST = 34.dp
private val TUG_REACH = 130.dp
private const val TUG_SHARE = 0.4f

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
        Spacer(Modifier.height(GRID_TOP))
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
                .tugging(state)
                .retracting { max(state.drawer.value, state.search.value).coerceIn(0f, 1f) }
                .overflowing(overflow),
            beyondViewportPageCount = 8,
        ) { page -> Box(Modifier.padding(vertical = overflow)) { HomePage(state, page) } }
        Spacer(Modifier.height(GRID_BOTTOM))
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
                        state.resizingId = null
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
                val centre = remember { arrayOf(Offset.Zero) }
                val placement = Modifier
                    .offset(x, y)
                    .size(cellWidth * tile.cell.width, cellHeight * tile.cell.height)
                    .onGloballyPositioned { centre[0] = it.boundsInRoot().center }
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
                        tugged(state, centre[0])
                    }
                when (tile) {
                    is AppTile -> state.catalog.find(tile.key)?.let { AppIcon(state, it, Payload.Placed(tile), placement, hasLabel = true) }
                    is WidgetTile -> WidgetView(state, tile, placement)
                    is FolderTile -> FolderIcon(state, tile, placement)
                }
            }
        }
        state.resizingId?.let { id -> (state.tiles.firstOrNull { it.id == id } as? WidgetTile)?.takeIf { it.cell.page == page } }
            ?.let { ResizeFrame(state, it, cellWidth, cellHeight) }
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
            factory = { state.widgets.view(tile.widgetId) },
            modifier = Modifier.fillMaxSize(),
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
            Row(Modifier.fillMaxWidth().height(GRID_TOP).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Bottom) {
                MoreGlyph(isMoreShown, Modifier.size(40.dp).graphicsLayer { alpha = 1f - state.search.value.coerceIn(0f, 1f) }.clip(CircleShape).pressable(pressedScale = 0.85f) { state.isShowingSettings = true })
            }
            val overflow = rememberSwipeOverflow(state)
            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .tugging(state)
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
                            val centre = remember { arrayOf(Offset.Zero) }
                            Box(
                                Modifier
                                    .offset(cellWidth * (index % grid.columns), cellHeight * (index / grid.columns))
                                    .size(cellWidth, cellHeight)
                                    .onGloballyPositioned { centre[0] = it.boundsInRoot().center }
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
                                        tugged(state, centre[0])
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
            Spacer(Modifier.height(GRID_BOTTOM))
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

/* The launcher settings and the widget picker slid up as sheets of their own over a home blurred from edge to edge; each grows out of the Now pill into an expanded pill standing on the pill's foot, and only what stands behind it is blurred. */
/* The sheet faded the Now pill out and grew from a pill of its own at the screen's foot, so on the way back it shrank to a second pill there while the real one faded in elsewhere and they read as several pills; the pill's face leaves first, its body becomes the sheet where it is drawn, and the sheet shrinks back into that same box before the face returns. */
@Composable
private fun HomeSheet(isShown: Boolean, backdrop: Backdrop, glyph: Glyph, title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val presence = remember { Animatable(0f) }
    val entries = remember { Animatable(0f) }
    val face = remember { Animatable(1f) }
    var isComposed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val now = Island.now
    /* A sheet was composed only while it was asked for, so closing it cut it from the screen in one frame; it is kept until its leave has played. */
    LaunchedEffect(isShown) {
        if (isShown) {
            isComposed = true
            entries.snapTo(0f)
            if (!now.isLentToSheet) {
                presence.snapTo(0f)
                face.snapTo(now.sheetFace)
                face.animateTo(0f, tween(SHEET_FACE_OUT, easing = Curves.leave)) { now.sheetFace = value }
                now.isLentToSheet = true
            }
            launch {
                delay(SHEET_ENTRIES_AFTER)
                entries.animateTo(SHEET_ENTRIES_SPAN, tween(SHEET_ENTRIES_SPAN.toInt(), easing = androidx.compose.animation.core.LinearEasing))
            }
            presence.animateTo(1f, spring(SHEET_DAMPING, SHEET_STIFFNESS))
        } else if (isComposed) {
            val left = presence.value.coerceIn(SHEET_LEAVE_SHORTEST, 1f)
            presence.animateTo(0f, tween((SHEET_LEAVE * left).toInt(), easing = Curves.sweep))
            now.isLentToSheet = false
            isComposed = false
            face.snapTo(now.sheetFace)
            face.animateTo(1f, tween(SHEET_FACE_IN, easing = Curves.powerTwoOut)) { now.sheetFace = value }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            now.isLentToSheet = false
            now.sheetFace = 1f
        }
    }
    if (!isComposed) return
    val wallpaper = rememberWallpaper()
    /* The sheet's box was kept in a plain array, so once the open had settled nothing redrew its outline, and a picker whose list grew afterwards kept its old height; it is read as state. */
    var placed by remember { mutableStateOf(Rect.Zero) }
    val stage = remember { arrayOf(Offset.Zero) }
    val blurred = androidx.compose.ui.graphics.rememberGraphicsLayer()
    fun share() = presence.value.coerceIn(0f, 1f)
    fun swell() = 1f + (presence.value - 1f).coerceAtLeast(0f) * SHEET_POP
    fun pill(): Rect = now.frameRect.takeIf { it != Rect.Zero } ?: now.rest()
    fun contentShown() = ((presence.value - SHEET_CONTENT_AT) / (1f - SHEET_CONTENT_AT)).coerceIn(0f, 1f)
    /* Dragging the handle carried the whole sheet down the screen; it plays the sheet back toward the Now pill under the finger instead, its top edge following the finger. */
    fun pullSpan() = ((pill().top * Island.density - placed.top) / Island.density).coerceAtLeast(SHEET_PULL_DISMISS * 2f)
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { stage[0] = it.boundsInRoot().topLeft }
            .then(if (isShown) Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } } else Modifier),
        contentAlignment = Alignment.BottomCenter,
    ) {
        /* The bounce carried the outline past the sheet's own bounds, where neither glass nor fill is drawn, so the sheet looked cut while it settled; the glass is drawn over the whole screen and clipped to the outline, wherever the outline stands. */
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val outline = sheetOutline(pill(), placed, share(), Island.density).swollen(swell(), placed)
                    shape = RoundRectShape(outline.translate(-stage[0]))
                    clip = true
                    alpha = if (now.isLentToSheet && placed != Rect.Zero) 1f else 0f
                }
                .drawBehind {
                    blurred.renderEffect = BlurEffect(SHEET_BLUR.toPx(), SHEET_BLUR.toPx(), TileMode.Clamp)
                    backdrop.frame
                    val screen = androidx.compose.ui.geometry.Size(Island.screenWidth * density, Island.screenHeight * density)
                    val origin = stage[0]
                    // Reading density inside record asked the recording scope, whose density is itself, so opening a sheet overflowed the stack; the screen is measured before recording.
                    blurred.record {
                        translate(-origin.x, -origin.y) {
                            wallpaper?.let { image -> drawWallpaper(image, screen) }
                            backdrop.layer?.let { source -> translate(backdrop.origin.x, backdrop.origin.y) { drawLayer(source) } }
                        }
                    }
                    drawLayer(blurred)
                    drawRect(Island.appearance.pillFill)
                    // The pill's own fill let the blurred icons glow through as coloured blots across a sheet this large; a sheet is shaded further so only a hint of what is behind shows.
                    drawRect(Palette.panelSolid.copy(alpha = SHEET_SHADE))
                },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = NowBubble.INSET.dp)
                // The sheet stood on the Now pill's resting foot, which is higher while the pill is small than while it is open, so the same sheet opened at two heights; it stands at the screen's foot as the open pill does.
                .padding(bottom = NowBubble.INSET.dp)
                .imePadding(),
        ) {
            Row(
                Modifier
                    .padding(start = 8.dp, bottom = SHEET_TITLE_GAP)
                    .graphicsLayer {
                        val shown = sheetEntry(entries.value, 0) * contentShown()
                        alpha = shown
                        translationY = (1f - shown) * SHEET_ENTRY_RISE * density
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlyphIcon(glyph, Palette.textBright, Modifier.size(22.dp))
                BasicText(title, Modifier.padding(start = 12.dp), style = type(1f, Palette.textBright, Faces.mono))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { placed = it.boundsInRoot() }
                    .graphicsLayer {
                        val sheet = placed
                        shape = RoundRectShape(sheetOutline(pill(), sheet, share(), Island.density).translate(-sheet.topLeft))
                        clip = true
                        val swell = swell()
                        scaleX = swell
                        scaleY = swell
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                StaggeredColumn(
                    { entries.value },
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = contentShown() }
                        .padding(top = SHEET_HANDLE_ROOM, bottom = 20.dp),
                    content,
                )
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(SHEET_HANDLE_ROOM)
                        .then(if (isShown) Modifier.pointerInput(Unit) {
                            var pull = 0f
                            detectVerticalDragGestures(
                                onDragStart = { pull = 0f },
                                onDragEnd = {
                                    if (pull > SHEET_PULL_DISMISS) onDismiss()
                                    else scope.launch { presence.animateTo(1f, spring(SHEET_DAMPING, SHEET_STIFFNESS)) }
                                },
                                onDragCancel = { scope.launch { presence.animateTo(1f, spring(SHEET_DAMPING, SHEET_STIFFNESS)) } },
                            ) { change, drag ->
                                change.consume()
                                pull += drag / density
                                val travel = if (pull < 0f) pull * SHEET_PULL_RESIST else pull
                                scope.launch { presence.snapTo((1f - travel / pullSpan()).coerceAtLeast(0f)) }
                            }
                        } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .graphicsLayer { alpha = contentShown() }
                            .size(SHEET_HANDLE_WIDTH, SHEET_HANDLE_HEIGHT)
                            .clip(CircleShape)
                            .background(Palette.textMuted),
                    )
                }
            }
        }
    }
}

private fun sheetEntry(milliseconds: Float, index: Int): Float =
    androidx.compose.animation.core.FastOutSlowInEasing.transform(((milliseconds - index * SHEET_ENTRY_STAGGER) / SHEET_ENTRY_TIME).coerceIn(0f, 1f))

/* Lays its children out as a column, each rising in after the one above it. */
@Composable
private fun StaggeredColumn(milliseconds: () -> Float, modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }
        val tall = placeables.sumOf { it.height }
        layout(constraints.maxWidth, tall.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var top = 0
            placeables.forEachIndexed { index, placeable ->
                placeable.placeWithLayer(0, top) {
                    val shown = sheetEntry(milliseconds(), index + 1)
                    alpha = shown
                    translationY = (1f - shown) * SHEET_ENTRY_RISE * density
                    val scale = SHEET_ENTRY_SCALE + (1f - SHEET_ENTRY_SCALE) * shown
                    scaleX = scale
                    scaleY = scale
                }
                top += placeable.height
            }
        }
    }
}

/* The sheet's outline in root pixels, from the Now pill's drawn box to the whole sheet. */
private fun sheetOutline(pill: Rect, sheet: Rect, share: Float, density: Float): RoundRect {
    fun mix(start: Float, end: Float) = start + (end - start) * share
    return RoundRect(
        mix(pill.left * density, sheet.left), mix(pill.top * density, sheet.top),
        mix(pill.right * density, sheet.right), mix(pill.bottom * density, sheet.bottom),
        CornerRadius(mix(pill.height * density / 2f, NowBubble.RADIUS * density)),
    )
}

private fun RoundRect.swollen(swell: Float, sheet: Rect): RoundRect {
    if (swell == 1f) return this
    val centre = sheet.center.x
    val foot = sheet.bottom
    return RoundRect(centre + (left - centre) * swell, foot + (top - foot) * swell, centre + (right - centre) * swell, foot + (bottom - foot) * swell, CornerRadius(topLeftCornerRadius.x * swell))
}

private fun RoundRect.translate(by: Offset) = RoundRect(left + by.x, top + by.y, right + by.x, bottom + by.y, topLeftCornerRadius)

private class RoundRectShape(val box: RoundRect) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: androidx.compose.ui.unit.Density) = androidx.compose.ui.graphics.Outline.Rounded(box)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWallpaper(image: ImageBitmap, screen: androidx.compose.ui.geometry.Size) {
    val scale = max(screen.width / image.width, screen.height / image.height)
    val width = image.width * scale
    val height = image.height * scale
    drawImage(
        image,
        dstOffset = androidx.compose.ui.unit.IntOffset(((screen.width - width) / 2f).roundToInt(), ((screen.height - height) / 2f).roundToInt()),
        dstSize = androidx.compose.ui.unit.IntSize(width.roundToInt(), height.roundToInt()),
    )
}

/* Mirrors the wallpaper the window shows behind home, which home never draws itself, so the sheet's glass can blur it too. */
@Composable
private fun rememberWallpaper(which: Int = android.app.WallpaperManager.FLAG_SYSTEM, generation: Int = 0): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, which, generation) {
        value = withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val manager = android.app.WallpaperManager.getInstance(context)
                val drawable = manager.getDrawable(which) ?: manager.drawable ?: return@runCatching null
                val width = (drawable.intrinsicWidth / WALLPAPER_SHRINK).coerceAtLeast(1)
                val height = (drawable.intrinsicHeight / WALLPAPER_SHRINK).coerceAtLeast(1)
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(android.graphics.Canvas(bitmap))
                bitmap.asImageBitmap()
            }.getOrNull()
        }
    }.value
}

@Composable
private fun SettingsSheet(state: HomeState, backdrop: Backdrop) {
    HomeSheet(state.isShowingSettings, backdrop, HomeGlyphs.tune, "Launcher", { state.isShowingSettings = false }) {
        GridChoice("Home grid", GridSize.PAGES, state.settings.home, state::setHomeGrid)
        GridChoice("App drawer", GridSize.PAGES, state.settings.drawer, state.settings::chooseDrawer)
        GridChoice("Folders", GridSize.FOLDERS, state.settings.folder, state.settings::chooseFolder)
        SegmentChoice("Debug mode, made-up apps", listOf("Off", "On"), if (state.settings.isDebug) 1 else 0) { state.setDebug(it == 1) }
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetAction(HomeGlyphs.widgets, "Widgets", Modifier.weight(1f)) {
                state.isShowingSettings = false
                state.isPickingWidget = true
            }
            SheetAction(HomeGlyphs.wallpaper, "Wallpaper", Modifier.weight(1f)) {
                state.isShowingSettings = false
                state.isPickingWallpaper = true
            }
        }
    }
}

@Composable
private fun WallpaperSheet(state: HomeState, backdrop: Backdrop) {
    val context = LocalContext.current
    HomeSheet(state.isPickingWallpaper, backdrop, HomeGlyphs.wallpaper, "Wallpaper", { state.isPickingWallpaper = false }) {
        WallpaperSides(state)
        WallpaperFrames(state)
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = WALLPAPER_GAP), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetAction(HomeGlyphs.wallpaper, "Choose", Modifier.weight(1f)) { state.chooseWallpaper() }
            SheetAction(HomeGlyphs.widgets, "Live", Modifier.weight(1f)) {
                state.isPickingWallpaper = false
                runCatching { context.startActivity(Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
            }
        }
    }
}

@Composable
private fun WallpaperSides(state: HomeState) {
    val isLinked = state.settings.isWallpaperLinked
    val bridge by animateColorAsState(if (isLinked) Palette.textBright else Palette.border, tween(Durations.CONTENT_DROP), label = "wallpaperBridge")
    Row(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(SEGMENT_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
        WallpaperSide("Home", !state.isLockWallpaperShown, Modifier.weight(1f)) { state.isLockWallpaperShown = false }
        Box(Modifier.size(WALLPAPER_BRIDGE, 2.dp).background(bridge))
        val fill by animateColorAsState(if (isLinked) Palette.textBright else Palette.sunkenDeep, tween(Durations.CONTENT_DROP), label = "wallpaperLink")
        val ink by animateColorAsState(if (isLinked) Palette.panelSolid else Palette.textMuted, tween(Durations.CONTENT_DROP), label = "wallpaperLinkInk")
        Box(
            Modifier
                .size(WALLPAPER_LINK)
                .pressable(pressedScale = 0.88f, haptic = Haptic.Toggle) { state.linkWallpapers(!isLinked) }
                .clip(CircleShape)
                .background(fill)
                .border(1.dp, Palette.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(HomeGlyphs.link, ink, Modifier.size(18.dp))
        }
        Box(Modifier.size(WALLPAPER_BRIDGE, 2.dp).background(bridge))
        WallpaperSide("Lock", state.isLockWallpaperShown, Modifier.weight(1f)) { state.isLockWallpaperShown = true }
    }
}

@Composable
private fun WallpaperSide(label: String, isChosen: Boolean, modifier: Modifier, onChoose: () -> Unit) {
    val fill by animateColorAsState(if (isChosen) Palette.textBright else Palette.sunkenDeep, tween(Durations.CONTENT_DROP), label = "wallpaperSide")
    val ink by animateColorAsState(if (isChosen) Palette.panelSolid else Palette.textBody, tween(Durations.CONTENT_DROP), label = "wallpaperSideInk")
    Box(
        modifier
            .fillMaxHeight()
            .pressable(pressedScale = 0.94f, haptic = Haptic.Toggle, onClick = onChoose)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, Palette.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = type(0.72f, ink, Faces.mono))
    }
}

@Composable
private fun WallpaperFrames(state: HomeState) {
    val home = rememberWallpaper(android.app.WallpaperManager.FLAG_SYSTEM, state.wallpaperGeneration)
    val lock = rememberWallpaper(android.app.WallpaperManager.FLAG_LOCK, state.wallpaperGeneration)
    val slide by animateFloatAsState(if (state.isLockWallpaperShown) 1f else 0f, spring(SEGMENT_DAMPING, SEGMENT_STIFFNESS), label = "wallpaperSlide")
    val clock = remember { java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) }
    BoxWithConstraints(
        Modifier
            .padding(top = WALLPAPER_GAP)
            .fillMaxWidth()
            .height(PICKER_HEIGHT - SEGMENT_HEIGHT - SHEET_ACTION_HEIGHT - WALLPAPER_GAP * 2)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val tall = maxHeight
        val wide = tall * (Island.screenWidth / Island.screenHeight)
        val step = wide + WALLPAPER_FRAME_GAP
        listOf(home, if (state.settings.isWallpaperLinked) home else lock).forEachIndexed { index, image ->
            Box(
                Modifier
                    .size(wide, tall)
                    .graphicsLayer {
                        val place = index - slide
                        val near = 1f - abs(place).coerceIn(0f, 1f)
                        translationX = place * step.toPx()
                        alpha = WALLPAPER_ASIDE + (1f - WALLPAPER_ASIDE) * near
                        val scale = WALLPAPER_ASIDE_SCALE + (1f - WALLPAPER_ASIDE_SCALE) * near
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(SquircleShape(22.dp))
                    .background(Palette.sunkenDeep)
                    .border(1.dp, Palette.border, SquircleShape(22.dp)),
                contentAlignment = Alignment.TopCenter,
            ) {
                image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                if (index == 1) BasicText(clock, Modifier.padding(top = 36.dp), style = type(1.6f, Color.White, Faces.mono))
            }
        }
    }
}

/* The system's crop screen showed the image shifted left behind a dark band of buttons, and the wallpaper moved once set; the image stands here exactly as it will be set, with its buttons as pills over it. */
@Composable
private fun WallpaperPreview(state: HomeState) {
    val image = state.wallpaperPreview
    var held by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var isSetting by remember { mutableStateOf(false) }
    LaunchedEffect(image) {
        if (image != null) {
            held = image
            isSetting = false
        }
    }
    val shown by animateFloatAsState(if (image != null) 1f else 0f, tween(WALLPAPER_FADE), label = "wallpaperPreview", finishedListener = { if (it == 0f) held = null })
    val picture = remember(held) { held?.asImageBitmap() } ?: return
    val pill = Island.now.frameRect.takeIf { it != Rect.Zero } ?: Island.now.rest()
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Image(picture, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (Island.screenHeight - pill.top + WALLPAPER_ABOVE_PILL).dp)
                .padding(horizontal = 24.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PreviewPill("Cancel", isBright = false, Modifier.weight(1f)) { state.wallpaperPreview = null }
            PreviewPill("Set", isBright = true, Modifier.weight(1f)) {
                val chosen = image ?: return@PreviewPill
                if (isSetting) return@PreviewPill
                isSetting = true
                state.onSetWallpaper(chosen, state.wallpaperTarget)
            }
        }
    }
}

@Composable
private fun PreviewPill(label: String, isBright: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .pressable(pressedScale = MENU_PRESSED, onClick = onClick)
            .height(PILL_HEIGHT)
            .clip(CircleShape)
            .background(if (isBright) Palette.textBright else PILL_FILL)
            .border(1.dp, Palette.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = type(0.8f, if (isBright) Palette.panelSolid else Palette.textBright, Faces.mono))
    }
}

@Composable
private fun GridChoice(label: String, choices: List<GridSize>, chosen: GridSize, onChoose: (GridSize) -> Unit) =
    SegmentChoice(label, choices.map { it.label }, choices.indexOf(chosen).coerceAtLeast(0)) { onChoose(choices[it]) }

@Composable
private fun SegmentChoice(label: String, choices: List<String>, index: Int, onChoose: (Int) -> Unit) {
    BasicText(label, Modifier.padding(start = 24.dp, top = 18.dp, bottom = 8.dp), style = type(0.62f, Palette.textMuted, Faces.mono))
    val slide by animateFloatAsState(index.toFloat(), spring(SEGMENT_DAMPING, SEGMENT_STIFFNESS), label = "segment")
    BoxWithConstraints(
        Modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
            .height(SEGMENT_HEIGHT)
            .clip(CircleShape)
            .background(Palette.sunkenDeep)
            .border(1.dp, Palette.border, CircleShape),
    ) {
        val segment = maxWidth / choices.size
        Box(
            Modifier
                .offset { IntOffset((segment * slide).roundToPx(), 0) }
                .width(segment)
                .fillMaxHeight()
                .padding(SEGMENT_INSET)
                .clip(CircleShape)
                .background(Palette.textBright),
        )
        Row(Modifier.fillMaxSize()) {
            choices.forEachIndexed { position, choice ->
                val ink by animateColorAsState(if (position == index) Palette.panelSolid else Palette.textBody, tween(Durations.CONTENT_DROP), label = "segmentInk")
                Box(Modifier.weight(1f).fillMaxHeight().pressable(pressedScale = 0.9f, haptic = Haptic.Toggle) { onChoose(position) }, contentAlignment = Alignment.Center) {
                    BasicText(choice, style = type(0.72f, ink, Faces.mono))
                }
            }
        }
    }
}

@Composable
private fun SheetAction(glyph: Glyph, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .pressable(pressedScale = 0.95f, onClick = onClick)
            .height(SHEET_ACTION_HEIGHT)
            .clip(SquircleShape(20.dp))
            .background(Palette.raised)
            .border(1.dp, Palette.borderStrong, SquircleShape(20.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(glyph, Palette.textBright, Modifier.size(20.dp))
        BasicText(label, Modifier.padding(start = 10.dp), style = type(0.78f, Palette.textBright, Faces.mono))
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
    /* Holding home started editing without dimming it, where holding an app darkens home under its menu; editing darkens home a little more than a menu does. */
    /* The edit dim faded out as a sheet opened from it while the sheet's own lighter dim faded in after the pill's face left, so home flashed brighter and looked redrawn, and over the sheet it was barely there; one dim stands behind editing and every sheet and only deepens from one to the other. */
    val isSheetShown = state.isPickingWidget || state.isShowingSettings || state.isPickingWallpaper
    val dim = animateFloatAsState(
        when {
            isSheetShown -> SHEET_SCRIM
            state.isEditing && state.drag == null -> EDIT_SCRIM
            else -> 0f
        },
        tween(Durations.PRESS_DOWN),
        label = "editDim",
    )
    /* The darkening drew the wallpaper and home again from the backdrop's lower-resolution copy with their colours deepened, so home looked re-rendered and softer behind the actions; it is one plain dark layer over home, under the actions. */
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Color.Black.copy(alpha = dim.value))
        },
    )
    AnimatedVisibility(
        state.isEditing && state.drag == null,
        Modifier.fillMaxSize(),
        enter = fadeIn(tween(Durations.PRESS_DOWN)),
        exit = fadeOut(tween(Durations.POP_OUT)) + scaleOut(tween(Durations.POP_OUT), targetScale = 0.9f),
    ) {
        /* The edit actions stood far above the Now pill, with the page between them; they stand just over it. */
        Box(Modifier.fillMaxSize().padding(bottom = (Island.screenHeight - Island.now.rest().top + EDIT_ABOVE_PILL).coerceAtLeast(0f).dp), contentAlignment = Alignment.BottomCenter) {
            Row(horizontalArrangement = Arrangement.spacedBy(EDIT_GAP)) {
                val actions = listOf(
                    MenuOption(HomeGlyphs.widgets, "Widgets", colour = EDIT_WIDGETS) {
                        state.isEditing = false
                        state.isPickingWidget = true
                    },
                    MenuOption(HomeGlyphs.wallpaper, "Wallpaper", colour = EDIT_WALLPAPER) {
                        state.isEditing = false
                        state.isPickingWallpaper = true
                    },
                    MenuOption(HomeGlyphs.tune, "Launcher", colour = EDIT_LAUNCHER) {
                        state.isEditing = false
                        state.isShowingSettings = true
                    },
                )
                /* The edit actions were glass pills rising in one after another; they are circles in the Now pill's fill with their name running round them as on the icons, and they spread out of the middle to either side. */
                actions.forEachIndexed { order, option ->
                    val appear = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { appear.animateTo(1f, spring(MENU_DAMPING, MENU_STIFFNESS)) }
                    val gap = EDIT_GAP
                    Box(
                        Modifier.graphicsLayer {
                            val shown = appear.value
                            alpha = shown.coerceIn(0f, 1f)
                            scaleX = MENU_SHRINK + (1f - MENU_SHRINK) * shown
                            scaleY = scaleX
                            translationX = -(order - (actions.size - 1) / 2f) * (size.width + gap.toPx()) * (1f - shown)
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        // The names ran round the buttons in home's icon lettering, all in one white; they are drawn as the Dashboard's connection buttons, each in its own colour.
                        com.v.island.bubble.ConnectorButton(option.glyph, option.label, option.colour, Modifier.pressable(pressedScale = 0.92f, onClick = option.action))
                    }
                }
            }
        }
    }
}

private class MenuOption(val glyph: Glyph, val label: String, val isDanger: Boolean = false, val colour: Color = Palette.textBright, val action: () -> Unit)

private fun menuOptions(state: HomeState, menu: Menu): List<MenuOption> = buildList {
    val app = menu.app
    val tile = menu.tile
    if (tile is WidgetTile) {
        val info = state.widgets.info(tile.widgetId)
        if (info != null && info.resizeMode != AppWidgetProviderInfo.RESIZE_NONE) add(MenuOption(HomeGlyphs.resize, "Resize") { state.resizingId = tile.id })
        if (info?.configure != null) add(MenuOption(Glyphs.settings, "Widget settings") { state.onConfigureWidget(tile.widgetId) })
    }
    if (app != null && menu.isFromSearch) {
        add(MenuOption(TRASH, "Delete", isDanger = true) { state.catalog.uninstall(app) })
        add(MenuOption(HomeGlyphs.find, "Find") { state.find(app) })
    } else if (app != null) {
        add(MenuOption(HomeGlyphs.info, "App info") { state.catalog.showDetails(app) })
        val folderId = menu.folderId
        if (folderId != null) add(MenuOption(HomeGlyphs.takeOut, "Take out of folder") { state.removeFromFolder(folderId, app) })
        else if (tile == null) add(MenuOption(HomeGlyphs.add, "Add to home") { state.addToHome(app) })
        add(MenuOption(TRASH, "Uninstall", isDanger = true) { state.catalog.uninstall(app) })
    }
    if (tile != null) {
        val label = when (tile) {
            is WidgetTile -> "Remove widget"
            is FolderTile -> "Remove folder"
            else -> "Remove from home"
        }
        add(MenuOption(HomeGlyphs.remove, label) { state.remove(tile) })
    }
}

@Composable
private fun TileMenuHost(state: HomeState) {
    var shown by remember { mutableStateOf<Menu?>(null) }
    val presence = remember { Animatable(0f) }
    val current = state.menu
    LaunchedEffect(current) {
        if (current != null) {
            presence.snapTo(1f)
            shown = current
        } else if (shown != null) {
            presence.animateTo(0f, tween(MENU_LEAVE, easing = Curves.powerTwoIn))
            shown = null
        }
    }
    shown?.let { menu -> key(menu) { TileMenuView(state, menu, presence, isLive = menu === current) } }
}

/* The menu stood wherever there was room around the tile, so near the bottom it dropped under the Now pill's touch window and taps there never reached it; it is kept above the dock and grows from the finger towards whichever side has the room. */
@Composable
private fun TileMenuView(state: HomeState, menu: Menu, presence: Animatable<Float, AnimationVector1D>, isLive: Boolean) {
    val density = LocalDensity.current
    val bars = WindowInsets.systemBars
    val options = remember(menu) { menuOptions(state, menu) }
    DisposableEffect(menu) { onDispose { state.menuBounds = Rect.Zero } }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = presence.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = MENU_SCRIM))
            .then(if (isLive) Modifier.pointerInput(Unit) { detectTapGestures { state.menu = null } } else Modifier),
    ) {
        val screenWidth = constraints.maxWidth.toFloat()
        val screenHeight = constraints.maxHeight.toFloat()
        val pill = with(density) { PILL_HEIGHT.toPx() }
        val gap = with(density) { MENU_GAP.toPx() }
        val clear = with(density) { FINGER_CLEAR.toPx() }
        val safeTop = bars.getTop(density) + with(density) { (BAR_ROOM + MENU_GAP).toPx() }
        val safeBottom = screenHeight - bars.getBottom(density) - with(density) { (DOCK_HEIGHT + DOCK_LIFT + MENU_GAP).toPx() }
        val stack = options.size * pill + (options.size - 1).coerceAtLeast(0) * gap
        val below = min(menu.anchor.bottom, menu.finger.y + clear) + gap
        val above = max(menu.anchor.top, menu.finger.y - clear) - gap
        val roomBelow = safeBottom - below
        val roomAbove = above - safeTop
        val isUpperHalf = menu.finger.y < screenHeight / 2f
        val isDownward = when {
            isUpperHalf && roomBelow >= stack -> true
            !isUpperHalf && roomAbove >= stack -> false
            else -> roomBelow >= roomAbove
        }
        val top = if (isDownward) below.coerceAtMost(safeBottom - stack) else (above - stack).coerceAtLeast(safeTop)
        val isLeft = menu.finger.x < screenWidth / 2f
        val ordered = if (isDownward) options else options.reversed()
        Column(
            Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val reach = SIDE_REACH.toPx()
                    val margin = MENU_GAP.toPx()
                    val left = if (isLeft) menu.finger.x - reach else menu.finger.x + reach - placeable.width
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(left.coerceIn(margin, (screenWidth - placeable.width - margin).coerceAtLeast(margin)).roundToInt(), top.roundToInt())
                    }
                }
                .onGloballyPositioned { state.menuBounds = it.boundsInRoot() },
            verticalArrangement = Arrangement.spacedBy(MENU_GAP),
            horizontalAlignment = if (isLeft) Alignment.Start else Alignment.End,
        ) {
            ordered.forEachIndexed { index, option ->
                val order = if (isDownward) index else ordered.size - 1 - index
                MenuPill(option, order, isDownward, isLeft, isLive) {
                    state.menu = null
                    option.action()
                }
            }
        }
    }
}

/* A press that drifted past the touch slop on a menu pill was taken by home's pull, which cancelled the tap and shut the menu without acting; a pill reads its own press to the release and acts if the finger is still on it. */
@Composable
private fun MenuPill(option: MenuOption, order: Int, isDownward: Boolean, isLeft: Boolean, isLive: Boolean, onChosen: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val chosen = rememberUpdatedState(onChosen)
    LaunchedEffect(Unit) {
        delay(order * MENU_STAGGER)
        appear.animateTo(1f, spring(MENU_DAMPING, MENU_STIFFNESS))
    }
    val ink = if (option.isDanger) Palette.danger else Palette.textBright
    Row(
        Modifier
            .graphicsLayer {
                val shown = appear.value
                alpha = shown.coerceIn(0f, 1f)
                scaleX = (MENU_SHRINK + (1f - MENU_SHRINK) * shown) * press.value
                scaleY = scaleX
                translationY = (1f - shown) * MENU_RISE.toPx() * if (isDownward) -1f else 1f
                transformOrigin = TransformOrigin(if (isLeft) 0f else 1f, if (isDownward) 0f else 1f)
            }
            .glass(CircleShape, PILL_FILL)
            .then(
                if (isLive) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            scope.launch { press.animateTo(MENU_PRESSED, tween(Durations.PRESS_DOWN, easing = Curves.powerTwoOut)) }
                            var isInside = true
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull() ?: break
                                isInside = change.position.x in 0f..size.width.toFloat() && change.position.y in 0f..size.height.toFloat()
                                if (!change.pressed) {
                                    if (isInside) change.consume()
                                    break
                                }
                            }
                            scope.launch { press.animateTo(1f, tween(Durations.PRESS_UP, easing = Curves.enter)) }
                            if (isInside) {
                                Haptics.play(Haptic.Tap)
                                chosen.value()
                            }
                        }
                    }
                } else Modifier,
            )
            .height(PILL_HEIGHT)
            .padding(start = 16.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(option.glyph, ink, Modifier.size(19.dp))
        BasicText(option.label, Modifier.padding(start = 12.dp), style = type(0.8f, ink, Faces.mono))
    }
}

private enum class Edge(val alignment: Alignment, val isHorizontal: Boolean) {
    Left(Alignment.CenterStart, true),
    Top(Alignment.TopCenter, false),
    Right(Alignment.CenterEnd, true),
    Bottom(Alignment.BottomCenter, false);

    fun resized(start: Cell, columns: Int, rows: Int, limits: SpanLimits): Cell {
        val least = min(limits.minWidth, start.width)
        val most = max(limits.maxWidth, start.width)
        val lowest = min(limits.minHeight, start.height)
        val highest = max(limits.maxHeight, start.height)
        return when (this) {
            Right -> start.copy(width = (start.width + columns).coerceIn(least, most))
            Left -> {
                val width = (start.width - columns).coerceIn(least, most)
                start.copy(column = start.column + start.width - width, width = width)
            }
            Bottom -> start.copy(height = (start.height + rows).coerceIn(lowest, highest))
            Top -> {
                val height = (start.height - rows).coerceIn(lowest, highest)
                start.copy(row = start.row + start.height - height, height = height)
            }
        }
    }
}

@Composable
private fun ResizeFrame(state: HomeState, tile: WidgetTile, cellWidth: Dp, cellHeight: Dp) {
    val limits = remember(tile.widgetId, state.grid) { state.widgets.limits(tile.widgetId, state.cellSize, state.grid) }
    val motion = spring<Dp>(HomeState.DAMPING, HomeState.STIFFNESS)
    val x by animateDpAsState(cellWidth * tile.cell.column, motion, label = "frameX")
    val y by animateDpAsState(cellHeight * tile.cell.row, motion, label = "frameY")
    val width by animateDpAsState(cellWidth * tile.cell.width, motion, label = "frameWidth")
    val height by animateDpAsState(cellHeight * tile.cell.height, motion, label = "frameHeight")
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(MENU_DAMPING, MENU_STIFFNESS)) }
    val reach = HANDLE_REACH / 2
    Box(
        Modifier
            .offset(x - reach, y - reach)
            .size(width + HANDLE_REACH, height + HANDLE_REACH)
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                scaleX = FRAME_SHRINK + (1f - FRAME_SHRINK) * appear.value
                scaleY = scaleX
            }
            .pointerInput(Unit) { detectTapGestures { state.resizingId = null } },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(reach + WIDGET_INSET / 2)
                .border(2.dp, Color.White.copy(alpha = FRAME_ALPHA), SquircleShape((WIDGET_CORNER + 3f).dp)),
        )
        Edge.entries.filter { if (it.isHorizontal) limits.isHorizontal else limits.isVertical }.forEach { edge ->
            ResizeHandle(state, tile.id, edge, limits, Modifier.align(edge.alignment))
        }
    }
}

@Composable
private fun ResizeHandle(state: HomeState, tileId: Long, edge: Edge, limits: SpanLimits, modifier: Modifier) {
    Box(
        modifier
            .size(HANDLE_REACH)
            .pointerInput(tileId, edge, limits) {
                var start: Cell? = null
                var travel = Offset.Zero
                detectDragGestures(
                    onDragStart = {
                        start = state.tiles.firstOrNull { it.id == tileId }?.cell
                        travel = Offset.Zero
                    },
                    onDragEnd = { Haptics.play(Haptic.Release) },
                ) { change, amount ->
                    change.consume()
                    travel += amount
                    val from = start ?: return@detectDragGestures
                    val cell = state.cellSize
                    state.resizeWidget(tileId, edge.resized(from, (travel.x / cell.width).roundToInt(), (travel.y / cell.height).roundToInt(), limits))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(if (edge.isHorizontal) HANDLE_THIN else HANDLE_LONG, if (edge.isHorizontal) HANDLE_LONG else HANDLE_THIN)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
private fun WidgetPicker(state: HomeState, backdrop: Backdrop) {
    HomeSheet(state.isPickingWidget, backdrop, HomeGlyphs.widgets, "Widgets", { state.isPickingWidget = false }) {
        WidgetChoices(state)
    }
}

@Composable
private fun WidgetChoices(state: HomeState) {
    val choices by produceState<List<WidgetChoice>?>(null) {
        value = withContext(kotlinx.coroutines.Dispatchers.IO) { state.widgets.choices() }
    }
    var query by remember { mutableStateOf("") }
    val words = query.trim()
    val list = choices?.filter { words.isEmpty() || it.label.contains(words, ignoreCase = true) || it.appLabel.contains(words, ignoreCase = true) }
    val keyboard = LocalDensity.current.let { WindowInsets.ime.getBottom(it) / it.density }
    val cap = minOf(PICKER_HEIGHT, (Island.screenHeight - keyboard - PICKER_CLEARANCE).dp).coerceAtLeast(PICKER_ROW)
    /* The picker jumped from its reading line to the whole list in one frame and every widget stood there at once; its height eases to the list's, and then the widgets come in one after another. */
    val wanted = if (list == null) PICKER_READING else minOf(cap, PICKER_ROW * list.size + 8.dp).coerceAtLeast(PICKER_READING)
    val tall by androidx.compose.animation.core.animateDpAsState(wanted, spring(PICKER_DAMPING, PICKER_STIFFNESS), label = "pickerTall")
    if (list == null) {
        Box(Modifier.fillMaxWidth().height(tall)) {
            BasicText("Reading widgets…", Modifier.padding(22.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
        }
        return
    }
    val readAt = remember { android.os.SystemClock.uptimeMillis() }
    Column(Modifier.fillMaxWidth()) {
    LazyColumn(Modifier.fillMaxWidth().height(tall).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(list, key = { _, choice -> choice.provider.provider.flattenToString() + choice.provider.profile.hashCode() }) { index, choice ->
            val (width, height) = state.widgets.span(choice.provider, state.cellSize.width, state.cellSize.height, state.grid)
            val shown = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                val wait = PICKER_GROW + index.coerceAtMost(PICKER_STAGGERED) * PICKER_STAGGER - (android.os.SystemClock.uptimeMillis() - readAt)
                if (wait > 0) delay(wait)
                shown.animateTo(1f, spring(PICKER_DAMPING, PICKER_STIFFNESS))
            }
            Row(
                Modifier
                    .graphicsLayer {
                        alpha = shown.value.coerceIn(0f, 1f)
                        translationY = (1f - shown.value) * SHEET_ENTRY_RISE * density
                        val scale = SHEET_ENTRY_SCALE + (1f - SHEET_ENTRY_SCALE) * shown.value
                        scaleX = scale
                        scaleY = scale
                    }
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .pressable(pressedScale = 0.97f) {
                        state.isPickingWidget = false
                        state.onAddWidget(choice.provider)
                    }
                    .clip(SquircleShape(22.dp))
                    .background(Palette.sunken)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(96.dp, 72.dp).clip(SquircleShape(16.dp)).background(Palette.sunkenDeep), contentAlignment = Alignment.Center) {
                    choice.preview?.let { Image(it, null, Modifier.padding(6.dp)) }
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    IconLabel(choice.label, Modifier.fillMaxWidth(), type(0.8f, Palette.textBright, Faces.mono), isCentred = false)
                    BasicText("${choice.appLabel} · $width×$height", Modifier.padding(top = 4.dp), style = type(0.66f, Palette.textMuted, Faces.mono))
                }
                Box(Modifier.size(34.dp).clip(CircleShape).background(Palette.raised), contentAlignment = Alignment.Center) {
                    GlyphIcon(HomeGlyphs.add, Palette.textBright, Modifier.size(18.dp))
                }
            }
        }
    }
    WidgetSearch(query) { query = it }
    }
}

@Composable
private fun WidgetSearch(query: String, onQuery: (String) -> Unit) {
    Row(
        Modifier
            .padding(start = 12.dp, end = 12.dp, top = 10.dp)
            .fillMaxWidth()
            .height(PICKER_SEARCH)
            .clip(CircleShape)
            .background(Palette.sunken)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(Palette.textMuted)
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            singleLine = true,
            textStyle = type(0.85f, Palette.textBright, Faces.mono),
            cursorBrush = SolidColor(Palette.textBright),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { field ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) BasicText("Search widgets", style = type(0.85f, Palette.textMuted, Faces.mono))
                    field()
                }
            },
        )
        if (query.isNotEmpty()) {
            BasicText("×", Modifier.pressable { onQuery("") }.padding(horizontal = 10.dp), style = type(1.2f, Palette.textMuted, Faces.mono))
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
