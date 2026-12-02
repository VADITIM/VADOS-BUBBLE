package com.v.island.home

import android.content.Intent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.v.island.bubble.fadeEnd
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

private val ICON = 56.dp
private val GRID_SIDE = 10.dp
private val BAR_ROOM = 28.dp
private val DOCK_HEIGHT = 84.dp
private val WIDGET_INSET = 6.dp
private val EDGE = 28.dp
private const val EDGE_DWELL = 520L
private const val DRAWER_TRAVEL = 0.42f
private val SEARCH_TRAVEL = 220.dp
private val DRAWER_RISE = 120.dp
private val HOME_SINK = 56.dp
private const val HOME_SHRINK = 0.06f
private const val SCRIM = 0.42f
private const val LIFTED = 1.08f

fun Modifier.glass(shape: Shape, fill: Color = Palette.panel): Modifier = clip(shape).background(fill).border(1.dp, Palette.border, shape)

@Composable
fun HomeScreen(state: HomeState, assistant: Assistant, onBlur: (Float) -> Unit) {
    val pager = rememberPagerState { state.pageCount }
    remember(pager) { state.pager = pager }

    LaunchedEffect(state.catalog.isLoaded, state.catalog.apps) {
        if (state.catalog.isLoaded) state.onCatalogLoaded()
    }
    LaunchedEffect(Unit) {
        snapshotFlow { max(state.drawer.value, state.search.value).coerceIn(0f, 1f) }.collect { onBlur(it) }
    }
    BackHandler(enabled = !state.isAtRest) { state.close() }
    EdgePaging(state, pager)

    val isDrawerShown by remember { derivedStateOf { state.drawer.value > 0f || state.drag?.isFromDrawer == true } }
    val isSearchShown by remember { derivedStateOf { state.search.value > 0f } }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { pullGestures(state) },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = SCRIM * max(state.drawer.value, state.search.value).coerceIn(0f, 1f) }.background(Color.Black))
        HomeLayer(state, pager)
        if (isDrawerShown) DrawerLayer(state)
        if (isSearchShown) SearchPanel(state, assistant)
        RemoveZone(state)
        EditBar(state)
        state.menu?.let { TileMenuView(state, it) }
        if (state.isPickingWidget) WidgetPicker(state)
        DragLayer(state)
    }
}

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.pullGestures(state: HomeState) {
    val tracker = VelocityTracker()
    var target: Animatable<Float, AnimationVector1D>? = null
    var sign = 1f
    var travel = 1f
    detectVerticalDragGestures(
        onDragStart = {
            tracker.resetTracking()
            target = null
            state.menu = null
        },
        onVerticalDrag = { change, amount ->
            tracker.addPosition(change.uptimeMillis, change.position)
            if (state.drag != null || state.isPickingWidget) return@detectVerticalDragGestures
            if (target == null) {
                target = when {
                    state.search.value > 0.5f -> state.search.also { sign = 1f; travel = SEARCH_TRAVEL.toPx() }
                    state.drawer.value > 0.5f -> if (amount > 0f) state.drawer.also { sign = -1f; travel = size.height * DRAWER_TRAVEL } else null
                    amount < 0f -> state.drawer.also { sign = -1f; travel = size.height * DRAWER_TRAVEL }
                    else -> state.search.also { sign = 1f; travel = SEARCH_TRAVEL.toPx() }
                }
                if (target != null) state.isEditing = false
            }
            val current = target ?: return@detectVerticalDragGestures
            change.consume()
            val next = (current.value + sign * amount / travel).coerceIn(0f, 1f)
            state.snap(current, next)
        },
        onDragEnd = {
            val current = target ?: return@detectVerticalDragGestures
            state.settle(current, sign * tracker.calculateVelocity().y / travel)
        },
        onDragCancel = {
            target?.let { state.settle(it, 0f) }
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

@Composable
private fun HomeLayer(state: HomeState, pager: PagerState) {
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val drawer = state.drawer.value
                val search = state.search.value
                val away = max(drawer, search).coerceIn(0f, 1f)
                alpha = (1f - away * 1.3f).coerceIn(0f, 1f)
                translationY = -drawer * HOME_SINK.toPx() + search * HOME_SINK.toPx()
                scaleX = 1f - HOME_SHRINK * away
                scaleY = 1f - HOME_SHRINK * away
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(BAR_ROOM))
        val density = LocalDensity.current
        HorizontalPager(
            state = pager,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned {
                    val bounds = it.boundsInRoot()
                    val side = with(density) { GRID_SIDE.toPx() }
                    state.gridBounds = Rect(bounds.left + side, bounds.top, bounds.right - side, bounds.bottom)
                },
            beyondViewportPageCount = 8,
        ) { page -> HomePage(state, page) }
        PageDots(state.pageCount, pager.currentPage + pager.currentPageOffsetFraction)
        Dock(state)
    }
}

@Composable
private fun HomePage(state: HomeState, page: Int) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(horizontal = GRID_SIDE)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        state.menu = null
                        state.isEditing = false
                    },
                    onLongPress = {
                        Haptics.play(Haptic.Expand)
                        state.isEditing = true
                    },
                )
            },
    ) {
        val cellWidth = maxWidth / COLUMNS
        val cellHeight = maxHeight / ROWS
        val drag = state.drag
        val target = drag?.let { current -> state.target(current)?.takeIf { it.page == page && !state.isOverRemove(current) } }
        if (target != null) {
            Box(
                Modifier
                    .offset(cellWidth * target.column, cellHeight * target.row)
                    .size(cellWidth * target.width, cellHeight * target.height)
                    .padding(WIDGET_INSET)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), SquircleShape(22.dp)),
            )
        }
        state.tiles.filter { it.cell.page == page }.forEach { tile ->
            key(tile.id) {
                val x by animateDpAsState(cellWidth * tile.cell.column, spring(HomeState.DAMPING, HomeState.STIFFNESS), label = "tileX")
                val y by animateDpAsState(cellHeight * tile.cell.row, spring(HomeState.DAMPING, HomeState.STIFFNESS), label = "tileY")
                val placement = Modifier.offset(x, y).size(cellWidth * tile.cell.width, cellHeight * tile.cell.height)
                when (tile) {
                    is AppTile -> state.catalog.find(tile.key)?.let { AppIcon(state, it, Payload.Placed(tile), placement, hasLabel = true) }
                    is WidgetTile -> WidgetView(state, tile, placement)
                }
            }
        }
    }
}

@Composable
private fun Dock(state: HomeState) {
    BoxWithConstraints(
        Modifier
            .padding(horizontal = 14.dp)
            .padding(top = 8.dp, bottom = 12.dp)
            .fillMaxWidth()
            .height(DOCK_HEIGHT)
            .glass(SquircleShape(30.dp), Palette.panel.copy(alpha = 0.5f))
            .onGloballyPositioned { state.dockBounds = it.boundsInRoot() },
    ) {
        val slot = maxWidth / DOCK_SLOTS
        val drag = state.drag
        val target = drag?.let { state.target(it) }?.takeIf { it.isDock }
        if (target != null) {
            Box(Modifier.offset(slot * target.column).size(slot, maxHeight).padding(10.dp).border(1.dp, Color.White.copy(alpha = 0.35f), SquircleShape(18.dp)))
        }
        state.tiles.filter { it.cell.isDock }.forEach { tile ->
            key(tile.id) {
                val x by animateDpAsState(slot * tile.cell.column, spring(HomeState.DAMPING, HomeState.STIFFNESS), label = "dockX")
                (tile as? AppTile)?.let { state.catalog.find(it.key) }?.let { app ->
                    AppIcon(state, app, Payload.Placed(tile), Modifier.offset(x).size(slot, maxHeight), hasLabel = false)
                }
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, position: Float) {
    if (count < 2) {
        Spacer(Modifier.height(18.dp))
        return
    }
    Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            val nearness = (1f - kotlin.math.abs(position - index)).coerceIn(0f, 1f)
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .width(5.dp + 11.dp * nearness)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.35f + 0.55f * nearness)),
            )
        }
    }
}

@Composable
fun AppIcon(state: HomeState, app: App, payload: Payload, modifier: Modifier, hasLabel: Boolean, isLiftable: Boolean = true, onLaunched: () -> Unit = {}) {
    val view = LocalView.current
    val bounds = remember { arrayOf(Rect.Zero) }
    val isLifted = state.drag?.payload == payload
    Column(
        modifier
            .graphicsLayer { alpha = if (isLifted) 0f else 1f }
            .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
            .then(
                if (isLiftable) {
                    Modifier.liftable(
                        key = payload,
                        onLift = { local -> state.lift(payload, app.icon, bounds[0].size, local, bounds[0].topLeft + local) },
                        onMove = state::move,
                        onDrop = state::drop,
                    )
                } else {
                    Modifier
                },
            )
            .pressable {
                launch(state, app, view, bounds[0])
                onLaunched()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(app.icon, app.label, Modifier.size(ICON))
        if (hasLabel) IconLabel(app.label, Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp))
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
    type(size, color, Faces.mono, lineHeight = 1.2f).copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 6f))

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
private fun DrawerLayer(state: HomeState) {
    val scope = rememberCoroutineScope()
    val apps = state.catalog.apps
    val pages = remember(apps) { apps.chunked(COLUMNS * ROWS).ifEmpty { listOf(emptyList()) } }
    val pager = rememberPagerState { pages.size }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val drawer = state.drawer.value
                alpha = drawer.coerceIn(0f, 1f)
                translationY = (1f - drawer) * DRAWER_RISE.toPx()
            }
            .pointerInput(Unit) { detectTapGestures { state.menu = null } }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(BAR_ROOM))
            SearchPill(Modifier.padding(horizontal = 18.dp)) {
                scope.launch { state.search.animateTo(1f, spring(HomeState.DAMPING, HomeState.STIFFNESS)) }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) { page ->
                BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = GRID_SIDE)) {
                    val cellWidth = maxWidth / COLUMNS
                    val cellHeight = maxHeight / ROWS
                    pages[page].forEachIndexed { index, app ->
                        key(app.key) {
                            AppIcon(
                                state,
                                app,
                                Payload.Fresh(app),
                                Modifier.offset(cellWidth * (index % COLUMNS), cellHeight * (index / COLUMNS)).size(cellWidth, cellHeight),
                                hasLabel = true,
                            )
                        }
                    }
                }
            }
            PageDots(pages.size, pager.currentPage + pager.currentPageOffsetFraction)
            Spacer(Modifier.height(DOCK_HEIGHT + 20.dp))
        }
    }
}

@Composable
fun SearchPill(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .glass(SquircleShape(24.dp))
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(Palette.textMuted)
        BasicText("Search, ask, calculate", Modifier.padding(start = 12.dp), style = type(0.8f, Palette.textMuted, Faces.mono))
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
private fun RemoveZone(state: HomeState) {
    val drag = state.drag
    val isShown = drag?.payload is Payload.Placed
    val isOver = drag?.let { state.isOverRemove(it) } == true
    val tint by animateFloatAsState(if (isOver) 1f else 0f, tween(Durations.PRESS_UP), label = "removeTint")
    AnimatedVisibility(
        isShown,
        Modifier.fillMaxWidth(),
        enter = fadeIn(tween(Durations.CONTENT_DROP)) + slideInVertically(tween(Durations.GROW, easing = Curves.enter)) { -it },
        exit = fadeOut(tween(Durations.POP_OUT)) + slideOutVertically(tween(Durations.POP_OUT)) { -it },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(96.dp)
                .onGloballyPositioned { state.removeBounds = it.boundsInRoot().let { bounds -> Rect(bounds.left, 0f, bounds.right, bounds.bottom) } },
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                "Remove",
                Modifier
                    .graphicsLayer {
                        scaleX = 1f + 0.08f * tint
                        scaleY = 1f + 0.08f * tint
                    }
                    .glass(SquircleShape(20.dp), androidx.compose.ui.graphics.lerp(Palette.panel, Palette.dangerHard, tint))
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                style = type(0.8f, Palette.textBright, Faces.mono),
            )
        }
    }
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
        if (app != null) {
            add("App info" to { state.catalog.showDetails(app) })
            if (tile == null) add("Add to home" to { state.addToHome(app) })
            add("Uninstall" to { state.catalog.uninstall(app) })
        }
        if (tile != null) add((if (tile is WidgetTile) "Remove widget" else "Remove from home") to { state.remove(tile) })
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
                        val (width, height) = state.widgets.span(choice.provider, state.cellSize.width, state.cellSize.height)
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
