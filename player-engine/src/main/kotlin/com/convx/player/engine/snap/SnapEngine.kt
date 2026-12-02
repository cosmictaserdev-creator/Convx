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

enum class Adjustment { Moved, Shrunk, Turned }

sealed interface SnapResult {
    data class Fit(val rect: CellRect, val adjustments: Set<Adjustment>) : SnapResult

    data object NoFit : SnapResult
}

data class SnapRequest(
    val rules: PlacementRules,
    val desired: CellRect,
    val others: List<CellRect>,
    val grid: GridSpec,
    val blocked: List<CellRect> = emptyList(),
)

class SnapEngine(
    private val maxNudge: Int = 1,
    private val maxShrink: Int = 1,
) {
    fun snapMove(request: SnapRequest): SnapResult = snapMove(request, preserveSize = false)

    fun snapTranslation(request: SnapRequest): SnapResult = snapMove(request, preserveSize = true)

    private fun snapMove(request: SnapRequest, preserveSize: Boolean): SnapResult {
        val occupancy = occupancyOf(request)
        val wanted = if (preserveSize) request.desired else normalize(request.rules, request.desired)
        val sizes = if (preserveSize) listOf(SizeCandidate(wanted, 0, false)) else sizeCandidates(request.rules, wanted)
        var best: Candidate? = null
        for (size in sizes) {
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

    /** Resize along the original aspect ratio, keeping the anchored corner and axis. */
    fun snapProportionalResize(request: SnapRequest, original: CellRect): SnapResult {
        val occupancy = occupancyOf(request)
        val wanted = request.desired
        val closest = (1..request.grid.columns).asSequence().mapNotNull { cols ->
            val scaledRows = cols * original.rows
            if (scaledRows % original.cols != 0) return@mapNotNull null
            wanted.resize(cols, scaledRows / original.cols)
        }.filter { fits(request, occupancy, it) }.minByOrNull {
            val dx = wanted.cols - it.cols
            val dy = wanted.rows - it.rows
            dx * dx + dy * dy
        } ?: return SnapResult.NoFit
        return SnapResult.Fit(closest, if (closest == wanted) emptySet() else setOf(Adjustment.Shrunk))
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
