package com.v.island.home

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface Payload {
    data class Placed(val tile: Tile) : Payload
    data class Fresh(val app: App) : Payload
}

class Drag(val payload: Payload, val icon: ImageBitmap?, val size: Size, val grab: Offset, pointer: Offset) {
    var pointer by mutableStateOf(pointer)
    var travelled = 0f
    val width get() = (payload as? Payload.Placed)?.tile?.cell?.width ?: 1
    val height get() = (payload as? Payload.Placed)?.tile?.cell?.height ?: 1
    val isFromDrawer get() = payload is Payload.Fresh
}

class Menu(val app: App?, val tile: Tile?, val anchor: Rect)

class HomeState(private val context: Context, val catalog: AppCatalog, val widgets: HomeWidgets, private val scope: CoroutineScope) {
    var tiles by mutableStateOf(HomeStore.read(context) ?: emptyList())
        private set
    private val isSeeded = HomeStore.read(context) != null

    val drawer = Animatable(0f)
    val search = Animatable(0f)
    lateinit var pager: PagerState

    var drag by mutableStateOf<Drag?>(null)
        private set
    var menu by mutableStateOf<Menu?>(null)
    var isEditing by mutableStateOf(false)
    var isPickingWidget by mutableStateOf(false)

    var gridBounds = Rect.Zero
    var dockBounds = Rect.Zero
    var removeBounds = Rect.Zero

    var onAddWidget: (AppWidgetProviderInfo) -> Unit = {}

    val pageCount get() = tiles.lastPage() + 1 + if (drag != null) 1 else 0
    val cellSize get() = Size(gridBounds.width / COLUMNS, gridBounds.height / ROWS)

    fun onCatalogLoaded() {
        if (!isSeeded && tiles.isEmpty()) {
            commit(catalog.defaultDock().mapIndexed { index, app -> AppTile(newId() + index, Cell(DOCK, index, 0), app.key) })
        } else {
            commit(tiles.filter { it !is AppTile || catalog.find(it.key) != null })
        }
    }

    fun lift(payload: Payload, icon: ImageBitmap?, size: Size, grab: Offset, pointer: Offset) {
        Haptics.play(Haptic.Expand)
        menu = null
        drag = Drag(payload, icon, size, grab, pointer)
        if (payload is Payload.Fresh) scope.launch { drawer.animateTo(0f, spring(DAMPING, STIFFNESS)) }
    }

    fun move(delta: Offset) {
        val current = drag ?: return
        current.pointer += delta
        current.travelled += delta.getDistance()
    }

    fun target(current: Drag): Cell? {
        val pointer = current.pointer
        if (dockBounds.contains(pointer) && current.width == 1 && current.height == 1) {
            val column = ((pointer.x - dockBounds.left) / (dockBounds.width / DOCK_SLOTS)).toInt().coerceIn(0, DOCK_SLOTS - 1)
            return Cell(DOCK, column, 0)
        }
        if (gridBounds.isEmpty || pointer.y < gridBounds.top - cellSize.height / 2 || pointer.y > gridBounds.bottom) return null
        val topLeft = pointer - current.grab
        val column = ((topLeft.x - gridBounds.left) / cellSize.width).roundToInt().coerceIn(0, COLUMNS - current.width)
        val row = ((topLeft.y - gridBounds.top) / cellSize.height).roundToInt().coerceIn(0, ROWS - current.height)
        return Cell(pager.currentPage, column, row, current.width, current.height)
    }

    fun isOverRemove(current: Drag) = current.payload is Payload.Placed && removeBounds.contains(current.pointer)

    fun drop() {
        val current = drag ?: return
        drag = null
        val payload = current.payload
        if (payload is Payload.Placed && current.travelled < MENU_TRAVEL) {
            val app = (payload.tile as? AppTile)?.let { catalog.find(it.key) }
            menu = Menu(app, payload.tile, Rect(current.pointer - current.grab, current.size))
            return
        }
        if (payload is Payload.Fresh && current.travelled < MENU_TRAVEL) {
            menu = Menu(payload.app, null, Rect(current.pointer - current.grab, current.size))
            return
        }
        if (isOverRemove(current)) {
            remove((payload as Payload.Placed).tile)
            return
        }
        val target = target(current)
        when (payload) {
            is Payload.Placed -> place(payload.tile, target)
            is Payload.Fresh -> {
                val tile = AppTile(newId(), Cell(0, 0, 0), payload.app.key)
                val cell = target?.let { tiles.isFreeOrNearest(it, null) }
                    ?: tiles.firstFree(pager.currentPage, 1, 1)
                    ?: (0..tiles.lastPage()).firstNotNullOfOrNull { tiles.firstFree(it, 1, 1) }
                    ?: Cell(tiles.lastPage() + 1, 0, 0)
                commit(tiles + tile.at(cell))
            }
        }
        Haptics.play(Haptic.Release)
    }

    private fun place(tile: Tile, target: Cell?) {
        if (target == null || target == tile.cell) return commit(tiles)
        val occupant = tiles.singleOrNull { it.id != tile.id && it.cell.overlaps(target) }
        val isSwap = occupant != null && occupant.cell.width == 1 && occupant.cell.height == 1 &&
            tile.cell.width == 1 && tile.cell.height == 1 && tiles.none { it.id != tile.id && it.id != occupant.id && it.cell.overlaps(target) }
        val moved = if (isSwap) {
            tiles.map {
                when (it.id) {
                    tile.id -> it.at(target)
                    occupant!!.id -> it.at(tile.cell)
                    else -> it
                }
            }
        } else {
            val cell = tiles.isFreeOrNearest(target, tile.id) ?: return commit(tiles)
            tiles.map { if (it.id == tile.id) it.at(cell) else it }
        }
        commit(moved)
    }

    private fun List<Tile>.isFreeOrNearest(target: Cell, except: Long?) = if (isFree(target, except)) target else nearestFree(target, except)

    fun addToHome(app: App) {
        val cell = tiles.firstFree(pager.currentPage, 1, 1)
            ?: (0..tiles.lastPage()).firstNotNullOfOrNull { tiles.firstFree(it, 1, 1) }
            ?: Cell(tiles.lastPage() + 1, 0, 0)
        commit(tiles + AppTile(newId(), cell, app.key))
        Haptics.play(Haptic.Release)
    }

    fun remove(tile: Tile) {
        if (tile is WidgetTile) widgets.delete(tile.widgetId)
        commit(tiles.filter { it.id != tile.id })
        Haptics.play(Haptic.Dismiss)
    }

    fun placeWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        val size = cellSize
        val (width, height) = widgets.span(provider, size.width, size.height)
        val page = pager.currentPage
        val cell = tiles.firstFree(page, width, height)
            ?: (0..tiles.lastPage()).firstNotNullOfOrNull { tiles.firstFree(it, width, height) }
            ?: Cell(tiles.lastPage() + 1, 0, 0, width, height)
        commit(tiles + WidgetTile(newId(), cell, widgetId))
        scope.launch { pager.animateScrollToPage(cell.page) }
    }

    fun cancelDrag() {
        drag = null
        commit(tiles)
    }

    fun snap(animatable: Animatable<Float, AnimationVector1D>, value: Float) {
        scope.launch { animatable.snapTo(value) }
    }

    fun settle(animatable: Animatable<Float, AnimationVector1D>, velocity: Float) {
        val isOpen = if (abs(velocity) > FLING) velocity > 0 else animatable.value > OPEN_SHARE
        scope.launch { animatable.animateTo(if (isOpen) 1f else 0f, spring(DAMPING, STIFFNESS), velocity.coerceIn(-MAXIMUM_VELOCITY, MAXIMUM_VELOCITY)) }
    }

    fun close() {
        menu = null
        isEditing = false
        isPickingWidget = false
        scope.launch { drawer.animateTo(0f, spring(DAMPING, STIFFNESS)) }
        scope.launch { search.animateTo(0f, spring(DAMPING, STIFFNESS)) }
    }

    fun rest() {
        menu = null
        isEditing = false
        isPickingWidget = false
        scope.launch { search.snapTo(0f) }
    }

    fun goHome(isAnimated: Boolean) {
        if (!isAnimated) {
            rest()
            scope.launch { drawer.snapTo(0f) }
            return
        }
        if (isAtRest) scope.launch { pager.animateScrollToPage(0) } else close()
    }

    val isAtRest get() = drawer.value == 0f && search.value == 0f && menu == null && !isEditing && !isPickingWidget

    private fun commit(next: List<Tile>) {
        tiles = next.withoutEmptyPages()
        HomeStore.write(context, tiles)
    }

    private fun newId() = System.nanoTime()

    companion object {
        const val DAMPING = 0.78f
        const val STIFFNESS = 420f
        const val FLING = 2.4f
        const val OPEN_SHARE = 0.35f
        const val MAXIMUM_VELOCITY = 12f
        const val MENU_TRAVEL = 36f
    }
}
