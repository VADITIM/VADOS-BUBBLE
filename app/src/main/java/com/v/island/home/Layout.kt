package com.v.island.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

const val DOCK = -1
const val DOCK_SLOTS = 2

data class GridSize(val columns: Int, val rows: Int) {
    val label get() = "$columns×$rows"
    val cells get() = columns * rows

    companion object {
        val PAGES = listOf(GridSize(4, 6), GridSize(5, 6), GridSize(4, 5))
        val FOLDERS = listOf(GridSize(4, 5), GridSize(4, 4), GridSize(3, 5), GridSize(3, 4), GridSize(4, 3))
        val PAGE_DEFAULT = GridSize(4, 5)
        val FOLDER_DEFAULT = GridSize(3, 5)

        fun parse(text: String?, fallback: GridSize): GridSize {
            val parts = text?.split('x')?.mapNotNull { it.toIntOrNull() } ?: return fallback
            return if (parts.size == 2) GridSize(parts[0], parts[1]) else fallback
        }
    }
}

class LauncherSettings(context: Context) {
    private val store = context.getSharedPreferences(HomeStore.STORE, Context.MODE_PRIVATE)

    var home by mutableStateOf(GridSize.parse(store.getString(HOME_GRID, null), GridSize.PAGE_DEFAULT))
        private set
    var drawer by mutableStateOf(GridSize.parse(store.getString(DRAWER_GRID, null), GridSize.PAGE_DEFAULT))
        private set
    var folder by mutableStateOf(GridSize.parse(store.getString(FOLDER_GRID, null), GridSize.FOLDER_DEFAULT))
        private set

    fun chooseHome(size: GridSize) {
        home = size
        save(HOME_GRID, size)
    }

    fun chooseDrawer(size: GridSize) {
        drawer = size
        save(DRAWER_GRID, size)
    }

    fun chooseFolder(size: GridSize) {
        folder = size
        save(FOLDER_GRID, size)
    }

    var isDebug by mutableStateOf(store.getBoolean(DEBUG_MODE, false))
        private set

    fun chooseDebug(isOn: Boolean) {
        isDebug = isOn
        store.edit().putBoolean(DEBUG_MODE, isOn).apply()
    }

    var isWallpaperLinked by mutableStateOf(store.getBoolean(WALLPAPER_LINKED, android.app.WallpaperManager.getInstance(context).getWallpaperId(android.app.WallpaperManager.FLAG_LOCK) < 0))
        private set

    fun linkWallpapers(isOn: Boolean) {
        isWallpaperLinked = isOn
        store.edit().putBoolean(WALLPAPER_LINKED, isOn).apply()
    }

    val chosenImageApp: String get() = chosenImageApp(store)

    var onChange: (String) -> Unit = {}

    // The settings app writes the same store from its own instance, so the home's grids and switches follow whatever instance wrote them.
    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            HOME_GRID -> home = GridSize.parse(store.getString(HOME_GRID, null), GridSize.PAGE_DEFAULT)
            DRAWER_GRID -> drawer = GridSize.parse(store.getString(DRAWER_GRID, null), GridSize.PAGE_DEFAULT)
            FOLDER_GRID -> folder = GridSize.parse(store.getString(FOLDER_GRID, null), GridSize.FOLDER_DEFAULT)
            DEBUG_MODE -> isDebug = store.getBoolean(DEBUG_MODE, false)
            WALLPAPER_LINKED -> isWallpaperLinked = store.getBoolean(WALLPAPER_LINKED, false)
            else -> return@OnSharedPreferenceChangeListener
        }
        onChange(key)
    }

    init {
        store.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun save(key: String, size: GridSize) = store.edit().putString(key, "${size.columns}x${size.rows}").apply()

    companion object {
        fun chosenImageApp(context: Context) = chosenImageApp(context.getSharedPreferences(HomeStore.STORE, Context.MODE_PRIVATE))

        fun chooseImageApp(context: Context, packageName: String) =
            context.getSharedPreferences(HomeStore.STORE, Context.MODE_PRIVATE).edit().putString(IMAGE_APP, packageName).apply()

        private fun chosenImageApp(store: android.content.SharedPreferences) = store.getString(IMAGE_APP, null) ?: DEFAULT_IMAGE_APP

        fun isDebugOn(context: Context) = context.getSharedPreferences(HomeStore.STORE, Context.MODE_PRIVATE).getBoolean(DEBUG_MODE, false)

        const val DEBUG_MODE = "debugMode"
        private const val IMAGE_APP = "imageApp"
        const val WALLPAPER_LINKED = "wallpaperLinked"
        private const val DEFAULT_IMAGE_APP = "com.vaditim.gallery"
        const val HOME_GRID = "homeGrid"
        private const val DRAWER_GRID = "drawerGrid"
        private const val FOLDER_GRID = "folderGrid"
    }
}

data class Cell(val page: Int, val column: Int, val row: Int, val width: Int = 1, val height: Int = 1) {
    val isDock get() = page == DOCK

    fun overlaps(other: Cell) = page == other.page &&
        column < other.column + other.width && other.column < column + width &&
        row < other.row + other.height && other.row < row + height

    fun fits(grid: GridSize) = column >= 0 && row >= 0 && if (isDock) {
        row == 0 && height == 1 && width == 1 && column < DOCK_SLOTS
    } else {
        page >= 0 && column + width <= grid.columns && row + height <= grid.rows
    }
}

sealed interface Tile {
    val id: Long
    val cell: Cell
    fun at(cell: Cell): Tile
}

data class AppTile(override val id: Long, override val cell: Cell, val key: String) : Tile {
    override fun at(cell: Cell) = copy(cell = cell)
}

data class WidgetTile(override val id: Long, override val cell: Cell, val widgetId: Int, val provider: String? = null) : Tile {
    override fun at(cell: Cell) = copy(cell = cell)
}

data class FolderTile(override val id: Long, override val cell: Cell, val name: String, val keys: List<String>) : Tile {
    override fun at(cell: Cell) = copy(cell = cell)
}

fun List<Tile>.isFree(cell: Cell, grid: GridSize, except: Long? = null) = cell.fits(grid) && none { it.id != except && it.cell.overlaps(cell) }

fun List<Tile>.nearestFree(target: Cell, grid: GridSize, except: Long? = null): Cell? {
    val columns = if (target.isDock) DOCK_SLOTS else grid.columns
    val rows = if (target.isDock) 1 else grid.rows
    return (0..rows - target.height).flatMap { row -> (0..columns - target.width).map { column -> target.copy(column = column, row = row) } }
        .filter { isFree(it, grid, except) }
        .minByOrNull { (it.column - target.column) * (it.column - target.column) + (it.row - target.row) * (it.row - target.row) }
}

fun List<Tile>.firstFree(page: Int, width: Int, height: Int, grid: GridSize): Cell? =
    (0..grid.rows - height).flatMap { row -> (0..grid.columns - width).map { column -> Cell(page, column, row, width, height) } }.firstOrNull { isFree(it, grid) }

fun List<Tile>.firstFreeAnywhere(width: Int, height: Int, grid: GridSize, from: Int = 0): Cell =
    (from..lastPage()).firstNotNullOfOrNull { firstFree(it, width, height, grid) }
        ?: (0 until from).firstNotNullOfOrNull { firstFree(it, width, height, grid) }
        ?: Cell(lastPage() + 1, 0, 0, width, height)

fun List<Tile>.lastPage() = filter { !it.cell.isDock }.maxOfOrNull { it.cell.page } ?: 0

fun List<Tile>.withoutEmptyPages(): List<Tile> {
    val used = filter { !it.cell.isDock }.map { it.cell.page }.distinct().sorted()
    return map { tile -> if (tile.cell.isDock) tile else tile.at(tile.cell.copy(page = used.indexOf(tile.cell.page))) }
}

/* A grid made smaller, or the dock cut from four slots to two corners, left tiles standing outside the grid or on top of each other; every tile that no longer fits is moved to the first free cell, shrunk to the grid if it is wider than it. */
fun List<Tile>.reflowed(grid: GridSize): List<Tile> {
    val placed = mutableListOf<Tile>()
    val homeless = mutableListOf<Tile>()
    sortedWith(compareBy({ !it.cell.isDock }, { it.cell.page }, { it.cell.row }, { it.cell.column })).forEach { tile ->
        if (placed.isFree(tile.cell, grid)) placed += tile else homeless += tile
    }
    homeless.forEach { tile ->
        val width = tile.cell.width.coerceAtMost(grid.columns)
        val height = tile.cell.height.coerceAtMost(grid.rows)
        placed += tile.at(placed.firstFreeAnywhere(width, height, grid, tile.cell.page.coerceAtLeast(0)))
    }
    return placed
}

object HomeStore {
    const val STORE = "home"
    private const val TILES = "tiles"
    private const val DEBUG_TILES = "debugTiles"

    fun read(context: Context, isDebug: Boolean): List<Tile>? {
        val json = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString(if (isDebug) DEBUG_TILES else TILES, null) ?: return null
        val array = JSONArray(json)
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val cell = Cell(item.getInt("page"), item.getInt("column"), item.getInt("row"), item.getInt("width"), item.getInt("height"))
            when {
                item.has("widget") -> WidgetTile(item.getLong("id"), cell, item.getInt("widget"), item.optString("provider").takeIf { it.isNotEmpty() })
                item.has("folder") -> {
                    val apps = item.getJSONArray("apps")
                    FolderTile(item.getLong("id"), cell, item.getString("folder"), (0 until apps.length()).map { apps.getString(it) })
                }
                else -> AppTile(item.getLong("id"), cell, item.getString("app"))
            }
        }
    }

    fun write(context: Context, tiles: List<Tile>, isDebug: Boolean) {
        val array = JSONArray()
        tiles.forEach { tile ->
            array.put(JSONObject().apply {
                put("id", tile.id)
                put("page", tile.cell.page)
                put("column", tile.cell.column)
                put("row", tile.cell.row)
                put("width", tile.cell.width)
                put("height", tile.cell.height)
                when (tile) {
                    is AppTile -> put("app", tile.key)
                    is WidgetTile -> {
                        put("widget", tile.widgetId)
                        tile.provider?.let { put("provider", it) }
                    }
                    is FolderTile -> {
                        put("folder", tile.name)
                        put("apps", JSONArray(tile.keys))
                    }
                }
            })
        }
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putString(if (isDebug) DEBUG_TILES else TILES, array.toString()).apply()
    }
}
