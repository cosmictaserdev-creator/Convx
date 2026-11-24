/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.grid

/**
 * Which cells are taken, as a bit set. Checking a candidate rect costs one bit test per cell it
 * covers, so the snap engine can try hundreds of candidates in a single drag frame.
 */
class OccupancyGrid(val spec: GridSpec) {
    private val bits = LongArray((spec.cellCount + Long.SIZE_BITS - 1) / Long.SIZE_BITS)

    fun occupy(rect: CellRect) = forEachCell(rect) { index -> bits[index / Long.SIZE_BITS] = bits[index / Long.SIZE_BITS] or (1L shl (index % Long.SIZE_BITS)) }

    fun isFree(rect: CellRect): Boolean {
        if (!spec.contains(rect)) return false
        for (r in rect.row until rect.bottom) {
            for (c in rect.col until rect.right) {
                val index = r * spec.columns + c
                if (bits[index / Long.SIZE_BITS] and (1L shl (index % Long.SIZE_BITS)) != 0L) return false
            }
        }
        return true
    }

    private inline fun forEachCell(rect: CellRect, action: (Int) -> Unit) {
        val rowEnd = minOf(rect.bottom, spec.rows)
        val colEnd = minOf(rect.right, spec.columns)
        for (r in maxOf(rect.row, 0) until rowEnd) {
            for (c in maxOf(rect.col, 0) until colEnd) action(r * spec.columns + c)
        }
    }

    companion object {
        fun of(spec: GridSpec, taken: Iterable<CellRect>): OccupancyGrid =
            OccupancyGrid(spec).apply { taken.forEach(::occupy) }
    }
}
