/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.snap

import com.convx.player.engine.grid.Axis
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.GridSpec
import com.convx.player.engine.grid.OccupancyGrid
import kotlin.math.abs
import kotlin.math.max

/** What the engine changed to make a drop fit, so the editor can say so before the finger lifts. */
enum class Adjustment { Moved, Shrunk, Turned }

sealed interface SnapResult {
    /** The element lands at [rect]; [adjustments] is empty when it landed exactly where it was dropped. */
    data class Fit(val rect: CellRect, val adjustments: Set<Adjustment>) : SnapResult

    /** Nothing close enough fits: the element springs back to where it came from. */
    data object NoFit : SnapResult
}

/**
 * @param desired where the finger would put the element, already in cells.
 * @param others every other element's cells in this orientation.
 * @param blocked cells nothing may cover, such as system gesture edges for an element that drags.
 */
data class SnapRequest(
    val rules: PlacementRules,
    val desired: CellRect,
    val others: List<CellRect>,
    val grid: GridSpec,
    val blocked: List<CellRect> = emptyList(),
)

/**
 * Finds where a dragged or resized element may land. A drop only succeeds in space that fits; when
 * a small change makes it fit, the engine makes that change itself: a nudge of at most
 * [maxNudge] cells, a shrink of at most [maxShrink] cells per side (never below the element's
 * minimum), or turning it to the other axis when the target space is too thin for its current one.
 * Among the candidates that fit, the one that changes the drop least wins.
 */
class SnapEngine(
    private val maxNudge: Int = 1,
    private val maxShrink: Int = 1,
) {
    fun snapMove(request: SnapRequest): SnapResult {
        val occupancy = occupancyOf(request)
        val wanted = normalize(request.rules, request.desired)
        var best: Candidate? = null
        for (size in sizeCandidates(request.rules, wanted)) {
            for (dy in -maxNudge..maxNudge) {
                for (dx in -maxNudge..maxNudge) {
                    val origin = if (size.turned) centredOn(wanted, size.rect) else wanted
                    val rect = size.rect.moveTo(origin.col + dx, origin.row + dy)
                    if (!fits(request, occupancy, rect)) continue
                    val candidate = Candidate(rect, size.shrunk, size.turned, max(abs(dx), abs(dy)))
                    if (best == null || candidate.cost < best.cost) best = candidate
                }
            }
        }
        return best?.toResult(wanted) ?: SnapResult.NoFit
    }

    /**
     * A resize keeps the top-left cell where it is. If the requested size is blocked, it shrinks
     * toward that corner to the largest size that fits instead of refusing outright.
     */
    fun snapResize(request: SnapRequest): SnapResult {
        val occupancy = occupancyOf(request)
        val wanted = normalize(request.rules, request.desired)
        if (fits(request, occupancy, wanted)) {
            return SnapResult.Fit(wanted, emptySet())
        }
        val fallback = (wanted.cols downTo 1).flatMap { cols -> (wanted.rows downTo 1).map { rows -> wanted.resize(cols, rows) } }
            .filter { request.rules.accepts(it) && fits(request, occupancy, it) }
            .maxByOrNull { it.area }
        return fallback?.let { SnapResult.Fit(it, setOf(Adjustment.Shrunk)) } ?: SnapResult.NoFit
    }

    /** A turned element pivots around the drop's centre, which is where the finger is. */
    private fun centredOn(wanted: CellRect, turned: CellRect): CellRect =
        turned.moveTo(wanted.col + (wanted.cols - turned.cols) / 2, wanted.row + (wanted.rows - turned.rows) / 2)

    private fun occupancyOf(request: SnapRequest): OccupancyGrid =
        OccupancyGrid.of(request.grid, request.others + request.blocked)

    private fun fits(request: SnapRequest, occupancy: OccupancyGrid, rect: CellRect): Boolean =
        request.rules.accepts(rect) && request.rules.allowsRegion(rect) && occupancy.isFree(rect)

    /** Clamps a size coming from a drag handle into what the element allows. Not counted as an adjustment. */
    private fun normalize(rules: PlacementRules, rect: CellRect): CellRect {
        if (rules.square) {
            val side = max(rect.cols, rect.rows).coerceIn(rules.length)
            return rect.resize(side, side)
        }
        val axis = if (rect.axis in rules.axes) rect.axis else rules.axes.first()
        val along = maxOf(rect.cols, rect.rows).coerceIn(rules.length)
        val across = minOf(rect.cols, rect.rows).coerceIn(rules.thickness)
        return if (axis == Axis.Vertical) rect.resize(across, along) else rect.resize(along, across)
    }

    private data class SizeCandidate(val rect: CellRect, val shrunk: Int, val turned: Boolean)

    /** The wanted size, then up to [maxShrink] cells smaller per side, then the same turned to the other axis. */
    private fun sizeCandidates(rules: PlacementRules, wanted: CellRect): List<SizeCandidate> {
        val straight = shrinks(rules, wanted).map { (rect, shrunk) -> SizeCandidate(rect, shrunk, turned = false) }
        if (rules.square || rules.axes.size < 2 || wanted.cols == wanted.rows) return straight
        val turned = wanted.resize(wanted.rows, wanted.cols)
        return straight + shrinks(rules, turned).map { (rect, shrunk) -> SizeCandidate(rect, shrunk, turned = true) }
    }

    private fun shrinks(rules: PlacementRules, base: CellRect): List<Pair<CellRect, Int>> {
        val out = ArrayList<Pair<CellRect, Int>>()
        for (dc in 0..maxShrink) {
            for (dr in 0..maxShrink) {
                if (rules.square && dc != dr) continue
                val cols = base.cols - dc
                val rows = base.rows - dr
                if (cols < 1 || rows < 1) continue
                val rect = base.resize(cols, rows)
                if (rules.accepts(rect)) out += rect to (dc + dr)
            }
        }
        return out
    }

    private class Candidate(val rect: CellRect, val shrunk: Int, val turned: Boolean, val nudge: Int) {
        // A nudge is the least surprising change, a shrink costs more, turning the element most.
        val cost: Int = nudge * NUDGE_COST + shrunk * SHRINK_COST + (if (turned) TURN_COST else 0)

        fun toResult(wanted: CellRect): SnapResult.Fit {
            val adjustments = buildSet {
                if (rect.col != wanted.col || rect.row != wanted.row) add(Adjustment.Moved)
                if (shrunk > 0) add(Adjustment.Shrunk)
                if (turned) add(Adjustment.Turned)
            }
            return SnapResult.Fit(rect, adjustments)
        }
    }

    private companion object {
        const val NUDGE_COST = 1
        const val SHRINK_COST = 2
        const val TURN_COST = 3
    }
}
