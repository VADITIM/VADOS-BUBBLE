package com.v.island.home

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

const val COLUMNS = 4
const val ROWS = 6
const val DOCK = -1
const val DOCK_SLOTS = 4

data class Cell(val page: Int, val column: Int, val row: Int, val width: Int = 1, val height: Int = 1) {
    val isDock get() = page == DOCK

    fun overlaps(other: Cell) = page == other.page &&
        column < other.column + other.width && other.column < column + width &&
        row < other.row + other.height && other.row < row + height

    fun fits() = column >= 0 && row >= 0 && if (isDock) {
        row == 0 && height == 1 && column + width <= DOCK_SLOTS
    } else {
        page >= 0 && column + width <= COLUMNS && row + height <= ROWS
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

data class WidgetTile(override val id: Long, override val cell: Cell, val widgetId: Int) : Tile {
    override fun at(cell: Cell) = copy(cell = cell)
}

fun List<Tile>.isFree(cell: Cell, except: Long? = null) = cell.fits() && none { it.id != except && it.cell.overlaps(cell) }

fun List<Tile>.nearestFree(target: Cell, except: Long? = null): Cell? {
    val columns = if (target.isDock) DOCK_SLOTS else COLUMNS
    val rows = if (target.isDock) 1 else ROWS
    return (0..rows - target.height).flatMap { row -> (0..columns - target.width).map { column -> target.copy(column = column, row = row) } }
        .filter { isFree(it, except) }
        .minByOrNull { (it.column - target.column) * (it.column - target.column) + (it.row - target.row) * (it.row - target.row) }
}

fun List<Tile>.firstFree(page: Int, width: Int, height: Int): Cell? =
    (0..ROWS - height).flatMap { row -> (0..COLUMNS - width).map { column -> Cell(page, column, row, width, height) } }.firstOrNull { isFree(it) }

fun List<Tile>.lastPage() = filter { !it.cell.isDock }.maxOfOrNull { it.cell.page } ?: 0

fun List<Tile>.withoutEmptyPages(): List<Tile> {
    val used = filter { !it.cell.isDock }.map { it.cell.page }.distinct().sorted()
    return map { tile -> if (tile.cell.isDock) tile else tile.at(tile.cell.copy(page = used.indexOf(tile.cell.page))) }
}

object HomeStore {
    private const val STORE = "home"
    private const val TILES = "tiles"

    fun read(context: Context): List<Tile>? {
        val json = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString(TILES, null) ?: return null
        val array = JSONArray(json)
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val cell = Cell(item.getInt("page"), item.getInt("column"), item.getInt("row"), item.getInt("width"), item.getInt("height"))
            if (item.has("widget")) WidgetTile(item.getLong("id"), cell, item.getInt("widget"))
            else AppTile(item.getLong("id"), cell, item.getString("app"))
        }
    }

    fun write(context: Context, tiles: List<Tile>) {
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
                    is WidgetTile -> put("widget", tile.widgetId)
                }
            })
        }
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putString(TILES, array.toString()).apply()
    }
}
