/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.grid

import kotlinx.serialization.Serializable

enum class Orientation { Portrait, Landscape }

enum class Axis { Horizontal, Vertical }

data class GridSpec(val columns: Int, val rows: Int) {
    init {
        require(columns > 0 && rows > 0) { "A grid needs at least one cell" }
    }

    val cellCount: Int get() = columns * rows

    fun contains(rect: CellRect): Boolean =
        rect.col >= 0 && rect.row >= 0 && rect.right <= columns && rect.bottom <= rows

    companion object {
        val Portrait = GridSpec(columns = 8, rows = 16)
        val Landscape = GridSpec(columns = 16, rows = 8)

        fun of(orientation: Orientation): GridSpec = when (orientation) {
            Orientation.Portrait -> Portrait
            Orientation.Landscape -> Landscape
        }
    }
}

@Serializable
data class CellRect(val col: Int, val row: Int, val cols: Int, val rows: Int) {
    init {
        require(cols > 0 && rows > 0) { "A cell rect covers at least one cell" }
    }

    val right: Int get() = col + cols
    val bottom: Int get() = row + rows
    val area: Int get() = cols * rows

    val axis: Axis get() = if (rows > cols) Axis.Vertical else Axis.Horizontal

    fun intersects(other: CellRect): Boolean =
        col < other.right && other.col < right && row < other.bottom && other.row < bottom

    fun moveTo(col: Int, row: Int): CellRect = copy(col = col, row = row)

    fun resize(cols: Int, rows: Int): CellRect = copy(cols = cols, rows = rows)
}
