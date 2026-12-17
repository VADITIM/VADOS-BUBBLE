package com.v.island.home

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import com.v.island.bubble.HomeLink
import com.v.island.Tuning
import com.v.island.bubble.Island
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import com.v.island.Entry

sealed interface Payload {
    data class Placed(val tile: Tile) : Payload
    data class Fresh(val app: App) : Payload
    data class Foldered(val folderId: Long, val app: App) : Payload
    data class Found(val app: App) : Payload
}

class Drag(val payload: Payload, val icon: ImageBitmap?, val size: Size, val grab: Offset, pointer: Offset) {
    var pointer by mutableStateOf(pointer)
    var travelled = 0f
    val width get() = (payload as? Payload.Placed)?.tile?.cell?.width ?: 1
    val height get() = (payload as? Payload.Placed)?.tile?.cell?.height ?: 1
    val isFromDrawer get() = payload is Payload.Fresh
    val isSingleApp get() = payload !is Payload.Placed || payload.tile is AppTile
}

class Menu(val app: App?, val tile: Tile?, val anchor: Rect, val finger: Offset, val folderId: Long? = null, val isFromSearch: Boolean = false)

class HomeState(private val context: Context, val catalog: AppCatalog, val widgets: HomeWidgets, private val scope: CoroutineScope) : HomeLink {
    val settings = LauncherSettings(context)
    val grid get() = settings.home

    init {
        catalog.isFake = settings.isDebug
        settings.onChange = { key ->
            when (key) {
                LauncherSettings.HOME_GRID -> commit(tiles)
                LauncherSettings.DEBUG_MODE -> applyDebug()
                LauncherSettings.WALLPAPER_LINKED -> if (settings.isWallpaperLinked) copyWallpaperToLock()
            }
        }
    }

    var tiles by mutableStateOf(HomeStore.read(context, settings.isDebug) ?: emptyList())
        private set
    private var isSeeded = HomeStore.read(context, settings.isDebug) != null

    fun setDebug(isOn: Boolean) = settings.chooseDebug(isOn)

    private fun applyDebug() {
        val isOn = settings.isDebug
        val stored = HomeStore.read(context, isOn)
        isSeeded = stored != null
        tiles = stored ?: emptyList()
        catalog.isFake = isOn
        DebugNotices.restore()
    }

    /* The pulls stopped at the default visibility threshold, a hundredth of the travel, so the field's landing jumped its last few dp in one frame and read as a late bounce. */
    val drawer = Animatable(0f, visibilityThreshold = SETTLED)
    val search = Animatable(0f, visibilityThreshold = SETTLED)
    val recede = Animatable(0f, visibilityThreshold = SETTLED)

    private var isAway = false

    fun recede(isAway: Boolean) {
        if (isAway) this.isAway = true
        scope.launch { recede.animateTo(if (isAway) 1f else 0f, if (isAway) tween(Tuning.recedeDuration.whole, easing = Tuning.recedeEase.easing) else spring(DAMPING, STIFFNESS)) }
    }

    /* Home appeared after an unlock exactly as it was left; it zooms down into place and its icons settle into the grid from the middle out, off one clock so every icon rides the same spring a little later than the one inside it. */
    var isEntering by mutableStateOf(false)
        private set
    private var entry by mutableStateOf(Tuning.unlockEntry)
    override val isUnlocking get() = isEntering && entry === Tuning.unlockEntry
    private val unlockClock = Animatable(0f)
    private var unlockJob: Job? = null

    private var heldAt = 0L

    /* The user-present broadcast that started home's unlock often came after the cover had already let go of it, so the unlock played under the stand-in or snapped back after it; the cover's exit starts it held, it plays the frame the stand-in goes, and the late broadcast is ignored. */
    fun unlock() {
        if (unlockJob?.isActive == true && isUnlocking || android.os.SystemClock.uptimeMillis() - heldAt < HELD_UNLOCK_WINDOW) return
        playUnlock()
    }

    override fun holdUnlock() {
        heldAt = android.os.SystemClock.uptimeMillis()
        playUnlock()
    }

    private fun playUnlock() = play(Tuning.unlockEntry)

    /* Leaving an app only sprang home back from its recede, so the way home came back could not be shaped like the unlock; it plays the same entry off its own knobs. */
    fun returnFromApp() {
        /* Whether an app had been opened was read off the recede having moved, and an app left before home had drawn a frame of it (the Now pill still flying into Main) found it at 0 and came back with no exit; leaving is kept as its own flag. */
        val wasAway = isAway
        isAway = false
        if (!wasAway || unlockJob?.isActive == true) return recede(false)
        scope.launch { recede.snapTo(0f) }
        play(Tuning.exitEntry)
    }

    private fun play(chosen: Entry) {
        unlockJob?.cancel()
        entry = chosen
        isEntering = true
        /* A fixed 1.4 s clock cut slow springs off mid-settle once their stiffness could be set low; the clock stretches with the slower of the two springs. */
        val length = UNLOCK_LENGTH * sqrt(UNLOCK_REFERENCE_STIFFNESS / min(chosen.stiffness.value, chosen.iconStiffness.value)) + chosen.iconStagger.value
        unlockJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            unlockClock.snapTo(0f)
            snapshotFlow { Island.now.isUnlockHeld }.first { !it }
            unlockClock.animateTo(length, tween(length.toInt(), easing = LinearEasing))
            isEntering = false
        }
    }

    private val unlockSettle: Float get() = if (isEntering) Tuning.springAt(unlockClock.value, entry.damping.value, entry.stiffness.value) else 1f
    val unlockScale: Float get() = entry.scale.value + (1f - entry.scale.value) * unlockSettle
    val unlockAlpha: Float get() = if (isEntering) (unlockClock.value / entry.fade.value.coerceAtLeast(1f)).coerceIn(0f, 1f) else 1f
    override val unlockLeft: Float get() = (1f - unlockSettle).coerceIn(0f, 1f)
    val entryZoom: Float get() = entry.zoom.value * unlockLeft
    val iconRise: Float get() = entry.iconRise.value
    val iconScale: Float get() = entry.iconScale.value

    fun unlockIcon(lag: Float): Float =
        if (isEntering) Tuning.springAt(unlockClock.value - lag * entry.iconStagger.value, entry.iconDamping.value, entry.iconStiffness.value) else 1f

    lateinit var pager: PagerState

    var tug by mutableStateOf(Offset.Zero)
        private set
    var tugAt by mutableStateOf(Offset.Zero)
        private set
    private var tugJob: Job? = null

    fun tugTo(at: Offset, drag: Offset) {
        tugJob?.cancel()
        tugAt = at
        tug = drag
    }

    fun releaseTug() {
        tugJob?.cancel()
        tugJob = scope.launch {
            androidx.compose.animation.core.animate(Offset.VectorConverter, tug, Offset.Zero, animationSpec = spring(TUG_DAMPING, TUG_STIFFNESS)) { value, _ -> tug = value }
        }
    }

    var drag by mutableStateOf<Drag?>(null)
        private set
    var menu by mutableStateOf<Menu?>(null)
    var isEditing by mutableStateOf(false)
    var isPickingWidget by mutableStateOf(false)
    var isShowingSettings by mutableStateOf(false)
    var resizingId by mutableStateOf<Long?>(null)
    var isPickingWallpaper by mutableStateOf(false)
    var isLockWallpaperShown by mutableStateOf(false)
    var wallpaperPreview by mutableStateOf<android.graphics.Bitmap?>(null)
    var wallpaperTarget = android.app.WallpaperManager.FLAG_SYSTEM
    var wallpaperGeneration by mutableIntStateOf(0)
    var menuBounds = Rect.Zero
    var isPulling by mutableStateOf(false)
    var pullCount by mutableStateOf(0)
    var openFolderId by mutableStateOf<Long?>(null)
    val openFolder get() = openFolderId?.let { id -> tiles.firstOrNull { it.id == id } as? FolderTile }
    var markedKey by mutableStateOf<String?>(null)
    var pillBounds = Rect.Zero

    var gridBounds = Rect.Zero
    var dockBounds = Rect.Zero
    var drawerSide by mutableFloatStateOf(1f)

    override var nowBottom by mutableFloatStateOf(0f)
    override val searchShare get() = search.value
    /* A lift let go without moving opens the tile menu, and counting it veiled faded the Remove face out instead of letting it turn back into the Now pill. */
    /* The sheets veiled the Now pill, so it faded out on its own clock while the sheet grew from it and faded back in beside the shrinking sheet; a sheet hands the pill over itself. */
    override val isVeiled get() = openFolderId != null || drag != null && drag?.payload !is Payload.Placed
    var isChatOpen = false
    var keyboardInset: () -> Float = { 0f }
    var barInset: () -> Float = { 0f }
    private val keyboardStore = context.getSharedPreferences(KEYBOARD_STORE, Context.MODE_PRIVATE)
    /* The keyboard's height was only learnt the first time it showed in a process, so the first pull after a launch aimed the field at a 40% guess near the middle and the Now pill bounced there before the keyboard corrected it; the height is kept across launches. */
    private var keyboardRoom = keyboardStore.getFloat(KEYBOARD_ROOM, 0f)
    private var hasKeyboardArrived = false

    /* The pull aimed the field at a fixed height and the open docked it above the keyboard, so the pill shot up and came back down; it aims at where the keyboard will put it, remembered from the last time it showed, and follows the keyboard once it has. */
    override val field: Rect get() {
        val keyboard = keyboardInset()
        if (keyboard > keyboardRoom + 1f) {
            keyboardRoom = keyboard
            keyboardStore.edit().putFloat(KEYBOARD_ROOM, keyboard).apply()
        }
        val expected = if (keyboardRoom > 0f) keyboardRoom else Island.screenHeight * KEYBOARD_GUESS
        /* The keyboard handed back from the go-home catcher left home's insets at once, so the closing field dropped below where the keyboard had stood and jumped back; a closing field stays aimed at the keyboard's height. */
        if (keyboard >= expected - 1f && search.targetValue == 1f) hasKeyboardArrived = true
        val top = Island.screenHeight - max(barInset(), if (hasKeyboardArrived) keyboard else max(keyboard, expected)) - FIELD_GAP - FIELD_HEIGHT
        return Rect(FIELD_SIDE, top, Island.screenWidth - FIELD_SIDE, top + FIELD_HEIGHT)
    }

    /* The kept height only ever grew, so a keyboard that once reported the whole screen left the field aimed under the status bar for good; a keyboard that has stood still sets it, lower or higher. */
    fun settleKeyboard(height: Float) {
        if (abs(height - keyboardRoom) <= 1f) return
        keyboardRoom = height
        keyboardStore.edit().putFloat(KEYBOARD_ROOM, height).apply()
    }

    /* The field only forgot the keyboard when search read exactly 0, so a pull begun while the close still bounced aimed at the keyboard already gone, at the bottom, and the pill never rose; every pull towards search aims afresh. */
    fun aimField() {
        hasKeyboardArrived = false
    }

    var onAddWidget: (AppWidgetProviderInfo) -> Unit = {}
    var onConfigureWidget: (Int) -> Unit = {}
    var onChooseWallpaper: (String) -> Unit = {}
    var onSetWallpaper: (android.graphics.Bitmap, Int) -> Unit = { _, _ -> }

    fun linkWallpapers(isOn: Boolean) = settings.linkWallpapers(isOn)

    private fun copyWallpaperToLock() {
        scope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val manager = android.app.WallpaperManager.getInstance(context)
                    val home = manager.getDrawable(android.app.WallpaperManager.FLAG_SYSTEM) as? android.graphics.drawable.BitmapDrawable ?: return@runCatching
                    manager.setBitmap(home.bitmap, null, true, android.app.WallpaperManager.FLAG_LOCK)
                }.onFailure { android.util.Log.w("IslandBubble", "lock wallpaper refused: $it") }
            }
            wallpaperGeneration += 1
        }
    }

    fun chooseWallpaper() {
        wallpaperTarget = when {
            settings.isWallpaperLinked -> android.app.WallpaperManager.FLAG_SYSTEM or android.app.WallpaperManager.FLAG_LOCK
            isLockWallpaperShown -> android.app.WallpaperManager.FLAG_LOCK
            else -> android.app.WallpaperManager.FLAG_SYSTEM
        }
        isPickingWallpaper = false
        onChooseWallpaper(settings.chosenImageApp)
    }

    val pageCount get() = tiles.lastPage() + 1 + if (drag != null) 1 else 0
    val cellSize get() = Size(gridBounds.width / grid.columns, gridBounds.height / grid.rows)

    fun onCatalogLoaded() {
        if (!isSeeded && tiles.isEmpty()) {
            val seeds = catalog.defaultDock()
            val corners = listOfNotNull(seeds.firstOrNull(), seeds.drop(1).lastOrNull())
            val rest = seeds - corners.toSet()
            val page = if (catalog.isFake) (catalog.apps - seeds.toSet()).take(grid.columns * FAKE_ROWS) else emptyList()
            commit(
                corners.mapIndexed { index, app -> AppTile(newId() + index, Cell(DOCK, index, 0), app.key) } +
                    rest.mapIndexed { index, app -> AppTile(newId() + 10 + index, Cell(0, index, 0), app.key) } +
                    page.mapIndexed { index, app -> AppTile(newId() + 100 + index, Cell(0, index % grid.columns, 1 + index / grid.columns), app.key) },
            )
        } else {
            commit(tiles.mapNotNull(::withoutMissingApps))
        }
    }

    private fun withoutMissingApps(tile: Tile): Tile? = when (tile) {
        is AppTile -> tile.takeIf { catalog.find(it.key) != null }
        is WidgetTile -> tile
        is FolderTile -> {
            val keys = tile.keys.filter { catalog.find(it) != null }
            when (keys.size) {
                0 -> null
                1 -> AppTile(tile.id, tile.cell, keys.single())
                else -> tile.copy(keys = keys)
            }
        }
    }

    fun setHomeGrid(size: GridSize) = settings.chooseHome(size)

    fun lift(payload: Payload, icon: ImageBitmap?, size: Size, grab: Offset, pointer: Offset) {
        Haptics.play(Haptic.Expand)
        menu = null
        resizingId = null
        Island.now.closeHome()
        Island.now.interruptArrival()
        drag = Drag(payload, icon, size, grab, pointer)
        if (payload is Payload.Foldered) openFolderId = null
    }

    fun move(delta: Offset) {
        val current = drag ?: return
        current.pointer += delta
        current.travelled += delta.getDistance()
        if (current.payload is Payload.Found && current.travelled >= MENU_TRAVEL && search.targetValue != 0f) closeSearch()
        // Holding an app in the drawer threw home up at once, so a hold for the app's menu left the drawer; the drawer gives way only once the app is carried as far as a drag that leaves the menu behind.
        if (current.payload is Payload.Fresh && current.travelled >= MENU_TRAVEL && drawer.targetValue != 0f) scope.launch { drawer.animateTo(0f, spring(DAMPING, STIFFNESS)) }
    }

    fun target(current: Drag): Cell? {
        val pointer = current.pointer
        if (dockBounds.contains(pointer) && current.width == 1 && current.height == 1) {
            val column = if (pointer.x < dockBounds.center.x) 0 else DOCK_SLOTS - 1
            return Cell(DOCK, column, 0)
        }
        if (gridBounds.isEmpty || pointer.y < gridBounds.top - cellSize.height / 2 || pointer.y > gridBounds.bottom) return null
        val topLeft = pointer - current.grab
        val column = ((topLeft.x - gridBounds.left) / cellSize.width).roundToInt().coerceIn(0, grid.columns - current.width)
        val row = ((topLeft.y - gridBounds.top) / cellSize.height).roundToInt().coerceIn(0, grid.rows - current.height)
        return Cell(pager.currentPage, column, row, current.width, current.height)
    }

    fun folderTarget(current: Drag): Tile? {
        if (!current.isSingleApp || gridBounds.isEmpty || !gridBounds.contains(current.pointer)) return null
        val cell = cellSize
        val column = ((current.pointer.x - gridBounds.left) / cell.width).toInt()
        val row = ((current.pointer.y - gridBounds.top) / cell.height).toInt()
        val draggedId = (current.payload as? Payload.Placed)?.tile?.id
        val occupant = tiles.firstOrNull {
            it.id != draggedId && (it is AppTile || it is FolderTile) && it.cell.overlaps(Cell(pager.currentPage, column, row))
        } ?: return null
        val centre = Offset(gridBounds.left + (occupant.cell.column + 0.5f) * cell.width, gridBounds.top + (occupant.cell.row + 0.5f) * cell.height)
        return occupant.takeIf { (current.pointer - centre).getDistance() < FOLDER_REACH * min(cell.width, cell.height) }
    }

    fun isOverRemove(current: Drag): Boolean {
        if (current.payload !is Payload.Placed) return false
        val pill = Island.now.frameRect
        val reach = REMOVE_REACH
        return Rect((pill.left - reach) * Island.density, (pill.top - reach) * Island.density, (pill.right + reach) * Island.density, (pill.bottom + reach) * Island.density).contains(current.pointer)
    }

    fun drop() {
        val current = drag ?: return
        drag = null
        val payload = current.payload
        val anchor = Rect(current.pointer - current.grab, current.size)
        val finger = current.pointer
        if (current.travelled < MENU_TRAVEL) {
            menu = when (payload) {
                is Payload.Placed -> Menu((payload.tile as? AppTile)?.let { catalog.find(it.key) }, payload.tile, anchor, finger)
                is Payload.Fresh -> Menu(payload.app, null, anchor, finger)
                is Payload.Foldered -> Menu(payload.app, null, anchor, finger, payload.folderId)
                is Payload.Found -> Menu(payload.app, null, anchor, finger, isFromSearch = true)
            }
            return
        }
        if (isOverRemove(current)) {
            remove((payload as Payload.Placed).tile)
            return
        }
        val key = when (payload) {
            is Payload.Placed -> (payload.tile as? AppTile)?.key
            is Payload.Fresh -> payload.app.key
            is Payload.Foldered -> payload.app.key
            is Payload.Found -> payload.app.key
        }
        val folder = folderTarget(current)
        val base = if (payload is Payload.Foldered) takenOut(tiles, payload.folderId, payload.app.key) else tiles
        if (folder != null && key != null) {
            val landing = base.firstOrNull { it.id == folder.id }
            if (landing != null) {
                val without = if (payload is Payload.Placed) base.filter { it.id != payload.tile.id } else base
                commit(without.map { if (it.id == folder.id) merged(it, key) else it })
                Haptics.play(Haptic.Snap)
                return
            }
        }
        val target = target(current)
        when (payload) {
            is Payload.Placed -> place(payload.tile, target)
            is Payload.Fresh, is Payload.Foldered, is Payload.Found -> {
                val cell = target?.let { base.isFreeOrNearest(it, null) } ?: base.firstFreeAnywhere(1, 1, grid, pager.currentPage)
                commit(base + AppTile(newId(), cell, key!!))
            }
        }
        Haptics.play(Haptic.Release)
    }

    private fun merged(tile: Tile, key: String): Tile = when (tile) {
        is FolderTile -> if (key in tile.keys) tile else tile.copy(keys = tile.keys + key)
        is AppTile -> FolderTile(tile.id, tile.cell, FOLDER_NAME, listOf(tile.key, key))
        is WidgetTile -> tile
    }

    private fun takenOut(from: List<Tile>, folderId: Long, key: String): List<Tile> = from.mapNotNull { tile ->
        if (tile !is FolderTile || tile.id != folderId) return@mapNotNull tile
        val keys = tile.keys - key
        when (keys.size) {
            0 -> null
            1 -> AppTile(tile.id, tile.cell, keys.single())
            else -> tile.copy(keys = keys)
        }
    }

    fun removeFromFolder(folderId: Long, app: App) {
        val base = takenOut(tiles, folderId, app.key)
        commit(base + AppTile(newId(), base.firstFreeAnywhere(1, 1, grid, pager.currentPage), app.key))
        Haptics.play(Haptic.Release)
    }

    fun renameFolder(folderId: Long, name: String) {
        commit(tiles.map { if (it is FolderTile && it.id == folderId) it.copy(name = name) else it })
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

    private fun List<Tile>.isFreeOrNearest(target: Cell, except: Long?) = if (isFree(target, grid, except)) target else nearestFree(target, grid, except)

    fun addToHome(app: App) {
        commit(tiles + AppTile(newId(), tiles.firstFreeAnywhere(1, 1, grid, pager.currentPage), app.key))
        Haptics.play(Haptic.Release)
    }

    fun remove(tile: Tile) {
        if (tile is WidgetTile) widgets.delete(tile.widgetId)
        commit(tiles.filter { it.id != tile.id })
        Haptics.play(Haptic.Dismiss)
    }

    /* A widget whose configure result landed before home had been laid out divided by an empty cell and was spread over the whole grid; it waits for the grid. */
    fun placeWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        scope.launch {
            while (gridBounds.isEmpty) delay(FRAME)
            val size = cellSize
            val (width, height) = widgets.span(provider, size.width, size.height, grid)
            val cell = tiles.firstFreeAnywhere(width, height, grid, pager.currentPage)
            commit(tiles + WidgetTile(newId(), cell, widgetId, provider.provider.flattenToString()))
            pager.animateScrollToPage(cell.page)
        }
    }

    /* The system dropped this host's widget ids while home kept the tiles, and a tile knew only its id, so every widget came back as "Couldn't add widget" for good; a tile keeps its provider and a lost id is bound afresh to it, and a lost tile that never learnt its provider is let go. */
    fun healWidgets() {
        val bound = widgets.host.appWidgetIds.toSet()
        var isChanged = false
        val healed = tiles.mapNotNull { tile ->
            if (tile !is WidgetTile) return@mapNotNull tile
            if (tile.widgetId in bound) {
                val provider = widgets.info(tile.widgetId)?.provider?.flattenToString()
                if (tile.provider != null || provider == null) return@mapNotNull tile
                isChanged = true
                return@mapNotNull tile.copy(provider = provider)
            }
            isChanged = true
            val component = tile.provider?.let { android.content.ComponentName.unflattenFromString(it) } ?: return@mapNotNull null
            widgets.rebind(component)?.let { tile.copy(widgetId = it) }
        }
        if (isChanged) commit(healed)
    }

    fun resizeWidget(tileId: Long, cell: Cell) {
        val tile = tiles.firstOrNull { it.id == tileId } ?: return
        if (cell == tile.cell || !tiles.isFree(cell, grid, tileId)) return
        commit(tiles.map { if (it.id == tileId) it.at(cell) else it })
        Haptics.play(Haptic.Snap)
    }

    fun cancelDrag() {
        drag = null
        commit(tiles)
    }

    fun follow(animatable: Animatable<Float, AnimationVector1D>, value: Float) {
        scope.launch { animatable.snapTo(value) }
    }

    /* A pull had to be let go of before the view changed, so the threshold was only a line to release past; crossing it now changes the view at once and the rest of the drag is ignored. */
    fun commit(animatable: Animatable<Float, AnimationVector1D>, isOpening: Boolean, velocity: Float = 0f) {
        isPulling = false
        Haptics.play(Haptic.Snap)
        val goal = if (isOpening) 1f else 0f
        /* Closing the drawer landed on the flat spring, so home's icons came back without the bounce the drawer's own icons got on opening; both ways land on the bouncy spring. */
        val motion = when {
            animatable === drawer -> spring(LAND_DAMPING, STIFFNESS)
            isOpening -> spring(Tuning.fieldOpenDamping.value, Tuning.fieldStiffness.value)
            else -> closingSpring()
        }
        /* Search opened from the drawer shut the drawer alongside, so the drawer's icons slid down while they popped; the drawer shuts once search has landed. */
        scope.launch {
            animatable.animateTo(goal, motion, velocity.coerceIn(-MAXIMUM_VELOCITY, MAXIMUM_VELOCITY))
            if (animatable === search && isOpening) drawer.animateTo(0f, spring(DAMPING, STIFFNESS))
        }
    }

    fun release(animatable: Animatable<Float, AnimationVector1D>, rest: Float) {
        isPulling = false
        scope.launch { animatable.animateTo(rest, spring(DAMPING, STIFFNESS)) }
    }

    fun find(app: App) {
        menu = null
        markedKey = app.key
        drawerSide = 1f
        scope.launch {
            search.animateTo(0f, closingSpring())
            drawer.animateTo(1f, spring(LAND_DAMPING, STIFFNESS))
        }
    }

    fun close() {
        menu = null
        isEditing = false
        resizingId = null
        isPickingWidget = false
        isShowingSettings = false
        isPickingWallpaper = false
        Island.now.closeHome()
        openFolderId = null
        drawerSide = 1f
        scope.launch { drawer.animateTo(0f, spring(DAMPING, STIFFNESS)) }
        closeSearch()
    }

    /* The search panel closed itself on its own scope, which died when the spring dipped below 0 and unmounted the panel, leaving search stuck just under 0 and the Now pill untouchable; the close runs on home's scope. */
    fun closeSearch() {
        scope.launch { search.animateTo(0f, closingSpring()) }
    }

    /* Closing an open chat used the field's snappy close, which was over before the chat had folded away; the chat leaves on a slower, settled spring. */
    fun closingSpring() = if (isChatOpen) spring<Float>(DAMPING, CHAT_LEAVE_STIFFNESS) else spring(Tuning.fieldCloseDamping.value, Tuning.fieldStiffness.value)

    fun rest() {
        menu = null
        isEditing = false
        resizingId = null
        isPickingWidget = false
        isShowingSettings = false
        isPickingWallpaper = false
        Island.now.closeHome()
        openFolderId = null
        scope.launch { search.snapTo(0f) }
    }

    /* A drawer, search, folder or entry left open when the screen went off was still standing or mid-flight under the next wake and unlock, which then played over it; the screen going off puts home straight back at rest. */
    fun sleep() {
        rest()
        drawerSide = 1f
        unlockJob?.cancel()
        isEntering = false
        scope.launch {
            drawer.snapTo(0f)
            unlockClock.snapTo(0f)
        }
    }

    override var isInFront = false

    fun goHome(isAnimated: Boolean) {
        if (!isAnimated) {
            rest()
            scope.launch { drawer.snapTo(0f) }
            return
        }
        if (isAtRest) scope.launch { pager.animateScrollToPage(0) } else close()
    }

    val isAtRest get() = drawer.value == 0f && search.value == 0f && menu == null && resizingId == null && !isEditing && !isPickingWidget &&
        !isShowingSettings && !isPickingWallpaper && !Island.now.isHomeOpen && openFolderId == null

    private fun commit(next: List<Tile>) {
        tiles = next.reflowed(grid).withoutEmptyPages()
        HomeStore.write(context, tiles, settings.isDebug)
    }

    private fun newId() = System.nanoTime()

    companion object {
        const val TUG_DAMPING = 0.35f
        const val TUG_STIFFNESS = 520f
        val DAMPING get() = Tuning.homeDamping.value
        val LAND_DAMPING get() = Tuning.homeLandDamping.value
        val STIFFNESS get() = Tuning.homeStiffness.value
        const val CHAT_LEAVE_STIFFNESS = 160f
        const val UNLOCK_LENGTH = 1400f
        const val UNLOCK_REFERENCE_STIFFNESS = 240f
        const val HELD_UNLOCK_WINDOW = 2500L
        const val FLING = 2.4f
        const val OPEN_SHARE = 0.4375f
        const val MAXIMUM_VELOCITY = 12f
        const val MENU_TRAVEL = 36f
        const val FOLDER_REACH = 0.3f
        const val FOLDER_NAME = "Folder"
        const val KEYBOARD_GUESS = 0.4f
        const val KEYBOARD_STORE = "keyboard"
        const val KEYBOARD_ROOM = "keyboardRoom"
        const val KEYBOARD_SETTLE = 400L
        const val FIELD_GAP = 16f
        const val REMOVE_REACH = 24f
        const val SETTLED = 0.0005f
        const val FAKE_ROWS = 3
        const val FIELD_SIDE = 18f
        const val FIELD_HEIGHT = 54f
        const val FRAME = 16L
    }
}
