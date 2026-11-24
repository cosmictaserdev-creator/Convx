/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.grid

import kotlinx.serialization.Serializable

enum class Orientation { Portrait, Landscape }

/** Which way an element runs: a seek bar or a button group laid along the width, or stood upright. */
enum class Axis { Horizontal, Vertical }

/**
 * The cells the player's safe area is divided into. A cell is roughly one touch target on a phone,
 * so a 1×1 element is always big enough to tap.
 */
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

/** A rectangle of whole cells: [col], [row] is its top-left cell; [right] and [bottom] are exclusive. */
@Serializable
data class CellRect(val col: Int, val row: Int, val cols: Int, val rows: Int) {
    init {
        require(cols > 0 && rows > 0) { "A cell rect covers at least one cell" }
    }

    val right: Int get() = col + cols
    val bottom: Int get() = row + rows
    val area: Int get() = cols * rows

    /** The direction it runs, read from its shape; a square counts as horizontal. */
    val axis: Axis get() = if (rows > cols) Axis.Vertical else Axis.Horizontal

    fun intersects(other: CellRect): Boolean =
        col < other.right && other.col < right && row < other.bottom && other.row < bottom

    fun moveTo(col: Int, row: Int): CellRect = copy(col = col, row = row)

    fun resize(cols: Int, rows: Int): CellRect = copy(cols = cols, rows = rows)
}
