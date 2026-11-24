/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.snap

import com.convx.player.engine.grid.Axis
import com.convx.player.engine.grid.CellRect

data class PlacementRules(
    val length: IntRange,
    val thickness: IntRange,
    val axes: Set<Axis> = setOf(Axis.Horizontal),
    val square: Boolean = false,
    val region: CellRect? = null,
) {
    init {
        require(!length.isEmpty() && length.first >= 1) { "length must allow at least one cell" }
        require(square || (!thickness.isEmpty() && thickness.first >= 1)) { "thickness must allow at least one cell" }
        require(axes.isNotEmpty()) { "an element needs at least one axis" }
    }

    fun accepts(rect: CellRect): Boolean {
        if (square) return rect.cols == rect.rows && rect.cols in length
        val axis = rect.axis
        if (axis !in axes && !(rect.cols == rect.rows && axes.isNotEmpty())) return false
        val along = if (axis == Axis.Vertical) rect.rows else rect.cols
        val across = if (axis == Axis.Vertical) rect.cols else rect.rows
        return along in length && across in thickness
    }

    fun allowsRegion(rect: CellRect): Boolean {
        val area = region ?: return true
        return rect.col >= area.col && rect.row >= area.row && rect.right <= area.right && rect.bottom <= area.bottom
    }
}
