/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.layout

import com.convx.player.engine.element.Band
import com.convx.player.engine.element.ElementCatalog
import com.convx.player.engine.element.ElementSpec
import com.convx.player.engine.element.GestureClaim
import com.convx.player.engine.grid.Axis
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.GridSpec
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.look.Edge
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import com.convx.player.engine.snap.SnapEngine
import com.convx.player.engine.snap.SnapRequest
import com.convx.player.engine.snap.SnapResult
import kotlin.math.max
import kotlin.math.min

/** Distances from each side of the player, in dp. */
data class Insets(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f)

/**
 * The screen a look is laid out on, all in dp.
 *
 * @param safe system bars, cutout and rounded corners: nothing interactive goes there.
 * @param gestureEdges the width of the system back-gesture strips at each side.
 */
data class FrameSpec(
    val width: Float,
    val height: Float,
    val safe: Insets = Insets(),
    val gestureEdges: Insets = Insets(),
    val rtl: Boolean = false,
) {
    val orientation: Orientation get() = if (width > height) Orientation.Landscape else Orientation.Portrait
}

data class DpRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
    val centerX: Float get() = left + width / 2f
    val centerY: Float get() = top + height / 2f

    fun intersects(other: DpRect): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom
}

/** One element as it will be drawn: where, on which layer, and the area that takes its touches. */
data class ResolvedNode(
    val node: LookNode,
    val spec: ElementSpec,
    /** The layer it draws on; full-bleed artwork moves back to [Band.Stage], behind stickers. */
    val band: Band,
    val rect: DpRect,
    val hitRect: DpRect,
    val axis: Axis,
)

/** Why an element is missing from a scene, so the editor can explain it. */
data class DroppedNode(val nodeId: String, val reason: DropReason)

enum class DropReason { NoSpace, MissingHost, NotPlaced }

/**
 * A look laid out on one screen.
 *
 * @param nodes back to front, ready to draw in order.
 * @param readingOrder element ids in the order a screen reader should visit them.
 * @param gestureExclusions areas where the element's drag wins over the system back gesture.
 */
data class Scene(
    val orientation: Orientation,
    val cellWidth: Float,
    val cellHeight: Float,
    val nodes: List<ResolvedNode>,
    val readingOrder: List<String>,
    val gestureExclusions: List<DpRect>,
    val dropped: List<DroppedNode>,
)

/**
 * Lays a [PlayerLook] out on a real screen. The result never has two elements on the same cells:
 * an element whose saved place is invalid here (an imported look, a grid change) is moved to the
 * nearest place that fits, and an optional element with no room left is dropped, least important first.
 */
class LayoutSolver(private val snapEngine: SnapEngine = SnapEngine()) {

    fun solve(look: PlayerLook, frame: FrameSpec): Scene {
        val orientation = frame.orientation
        val grid = GridSpec.of(orientation)
        val area = safeArea(frame)
        val cellWidth = area.width / grid.columns
        val cellHeight = area.height / grid.rows
        val placements = look.placements(orientation)
        val dropped = ArrayList<DroppedNode>()
        val cells = LinkedHashMap<String, CellRect>()
        val resolved = LinkedHashMap<String, Pair<DpRect, Axis>>()

        fun cellToDp(rect: CellRect): DpRect {
            val x = if (frame.rtl) area.right - rect.right * cellWidth else area.left + rect.col * cellWidth
            return DpRect(x, area.top + rect.row * cellHeight, rect.cols * cellWidth, rect.rows * cellHeight)
        }

        // Most important first, so when space runs out the least important element gives way.
        val ordered = look.nodes.sortedWith(compareByDescending<LookNode> { ElementCatalog.spec(it.type).required }
            .thenByDescending { ElementCatalog.spec(it.type).priority })

        for (node in ordered) {
            val spec = ElementCatalog.spec(node.type)
            when (val placement = placements[node.id]) {
                null -> dropped += DroppedNode(node.id, DropReason.NotPlaced)
                is Placement.Cell -> {
                    val rect = fitCell(spec, placement.rect, cells.values.toList(), grid)
                    if (rect == null) {
                        dropped += DroppedNode(node.id, DropReason.NoSpace)
                    } else {
                        cells[node.id] = rect
                        resolved[node.id] = cellToDp(rect) to rect.axis
                    }
                }
                Placement.FullBleed -> resolved[node.id] = DpRect(0f, 0f, frame.width, frame.height) to Axis.Horizontal
                is Placement.EdgeDock -> resolved[node.id] = edgeDock(placement, area, frame.rtl) to Axis.Horizontal
                is Placement.Attached -> Unit
            }
        }
        // Attached elements follow their host, so they resolve once every host has a place.
        for (node in look.nodes) {
            val placement = placements[node.id] as? Placement.Attached ?: continue
            val host = resolved[placement.host]
            if (host == null) dropped += DroppedNode(node.id, DropReason.MissingHost)
            else resolved[node.id] = host
        }

        val drawn = look.nodes.mapNotNull { node ->
            val (rect, axis) = resolved[node.id] ?: return@mapNotNull null
            val spec = ElementCatalog.spec(node.type)
            val band = if (placements[node.id] == Placement.FullBleed && spec.band == Band.Passive) Band.Stage else spec.band
            ResolvedNode(node, spec, band, rect, rect, axis)
        }
        val withTouch = expandTouchAreas(drawn)
        return Scene(
            orientation = orientation,
            cellWidth = cellWidth,
            cellHeight = cellHeight,
            nodes = withTouch.sortedBy { it.band.ordinal },
            readingOrder = readingOrder(withTouch, frame.rtl),
            gestureExclusions = gestureExclusions(withTouch, frame),
            dropped = dropped,
        )
    }

    private fun safeArea(frame: FrameSpec) = DpRect(
        left = frame.safe.left,
        top = frame.safe.top,
        width = (frame.width - frame.safe.left - frame.safe.right).coerceAtLeast(1f),
        height = (frame.height - frame.safe.top - frame.safe.bottom).coerceAtLeast(1f),
    )

    /** The saved rect when it is still valid, else the nearest fit, else null. Required elements always get a place. */
    private fun fitCell(spec: ElementSpec, saved: CellRect, taken: List<CellRect>, grid: GridSpec): CellRect? {
        val valid = grid.contains(saved) && spec.rules.accepts(saved) && taken.none { it.intersects(saved) }
        if (valid) return saved
        val clamped = saved.moveTo(
            saved.col.coerceIn(0, max(0, grid.columns - saved.cols)),
            saved.row.coerceIn(0, max(0, grid.rows - saved.rows)),
        )
        val snapped = snapEngine.snapMove(SnapRequest(spec.rules, clamped, taken, grid))
        if (snapped is SnapResult.Fit) return snapped.rect
        if (!spec.required) return null
        return searchAnywhere(spec, clamped, taken, grid)
    }

    /** Last resort for a required element: the closest free spot anywhere on the grid, at any allowed size. */
    private fun searchAnywhere(spec: ElementSpec, near: CellRect, taken: List<CellRect>, grid: GridSpec): CellRect? {
        var best: CellRect? = null
        var bestDistance = Int.MAX_VALUE
        for (cols in 1..grid.columns) for (rows in 1..grid.rows) {
            val size = near.resize(cols, rows)
            if (!spec.rules.accepts(size)) continue
            for (row in 0..grid.rows - rows) for (col in 0..grid.columns - cols) {
                val candidate = size.moveTo(col, row)
                if (taken.any { it.intersects(candidate) }) continue
                val distance = kotlin.math.abs(col - near.col) + kotlin.math.abs(row - near.row)
                if (distance < bestDistance) {
                    best = candidate
                    bestDistance = distance
                }
            }
        }
        return best
    }

    private fun edgeDock(placement: Placement.EdgeDock, area: DpRect, rtl: Boolean): DpRect {
        val side = min(area.width, area.height) * placement.size.coerceIn(0.2f, 1.2f)
        val overhang = side * placement.overhang.coerceIn(0f, 0.6f)
        val along = placement.along.coerceIn(0f, 1f)
        val edge = when (placement.edge) {
            Edge.Start -> if (rtl) Edge.End else Edge.Start
            Edge.End -> if (rtl) Edge.Start else Edge.End
            else -> placement.edge
        }
        return when (edge) {
            Edge.Start -> DpRect(area.left - overhang, area.top + (area.height - side) * along, side, side)
            Edge.End -> DpRect(area.right - side + overhang, area.top + (area.height - side) * along, side, side)
            Edge.Top -> DpRect(area.left + (area.width - side) * along, area.top - overhang, side, side)
            Edge.Bottom -> DpRect(area.left + (area.width - side) * along, area.bottom - side + overhang, side, side)
        }
    }

    /**
     * Grows each interactive element's touch area to [MIN_TOUCH_DP], centred on it, but never into
     * another interactive element: two neighbours split the space between them at the midpoint.
     */
    private fun expandTouchAreas(nodes: List<ResolvedNode>): List<ResolvedNode> {
        val interactive = nodes.filter { it.spec.interactive }
        return nodes.map { node ->
            if (!node.spec.interactive) return@map node
            var left = node.rect.left - max(0f, (MIN_TOUCH_DP - node.rect.width) / 2f)
            var right = node.rect.right + max(0f, (MIN_TOUCH_DP - node.rect.width) / 2f)
            var top = node.rect.top - max(0f, (MIN_TOUCH_DP - node.rect.height) / 2f)
            var bottom = node.rect.bottom + max(0f, (MIN_TOUCH_DP - node.rect.height) / 2f)
            for (other in interactive) {
                if (other === node) continue
                val o = other.rect
                val overlapsVertically = top < o.bottom && o.top < bottom
                val overlapsHorizontally = left < o.right && o.left < right
                if (overlapsVertically && o.left >= node.rect.right && right > o.left) right = min(right, (node.rect.right + o.left) / 2f)
                if (overlapsVertically && o.right <= node.rect.left && left < o.right) left = max(left, (node.rect.left + o.right) / 2f)
                if (overlapsHorizontally && o.top >= node.rect.bottom && bottom > o.top) bottom = min(bottom, (node.rect.bottom + o.top) / 2f)
                if (overlapsHorizontally && o.bottom <= node.rect.top && top < o.bottom) top = max(top, (node.rect.top + o.bottom) / 2f)
            }
            node.copy(hitRect = DpRect(left, top, right - left, bottom - top))
        }
    }

    /** Top to bottom, then in reading direction; background and stage layers aren't read. */
    private fun readingOrder(nodes: List<ResolvedNode>, rtl: Boolean): List<String> =
        nodes.filter { it.band == Band.Passive || it.band == Band.Interactive }
            .sortedWith(compareBy<ResolvedNode> { (it.rect.top / READING_ROW_DP).toInt() }
                .thenBy { if (rtl) -it.rect.right else it.rect.left })
            .map { it.node.id }

    /**
     * Elements that drag (a vertical seek bar, the volume) and reach into a back-gesture strip keep
     * that part for themselves. Android honours at most [MAX_EXCLUSION_PER_EDGE_DP] of each side.
     */
    private fun gestureExclusions(nodes: List<ResolvedNode>, frame: FrameSpec): List<DpRect> {
        val out = ArrayList<DpRect>()
        var leftUsed = 0f
        var rightUsed = 0f
        val draggers = nodes.filter { GestureClaim.DragAlongAxis in it.spec.claims || GestureClaim.Rotate in it.spec.claims }
            .sortedByDescending { it.spec.priority }
        for (node in draggers) {
            val hit = node.hitRect
            if (frame.gestureEdges.left > 0f && hit.left < frame.gestureEdges.left) {
                val height = min(hit.height, MAX_EXCLUSION_PER_EDGE_DP - leftUsed)
                if (height > 0f) {
                    out += DpRect(0f, hit.top, frame.gestureEdges.left, height)
                    leftUsed += height
                }
            }
            val rightStrip = frame.width - frame.gestureEdges.right
            if (frame.gestureEdges.right > 0f && hit.right > rightStrip) {
                val height = min(hit.height, MAX_EXCLUSION_PER_EDGE_DP - rightUsed)
                if (height > 0f) {
                    out += DpRect(rightStrip, hit.top, frame.gestureEdges.right, height)
                    rightUsed += height
                }
            }
        }
        return out
    }

    companion object {
        const val MIN_TOUCH_DP = 48f
        const val MAX_EXCLUSION_PER_EDGE_DP = 200f
        private const val READING_ROW_DP = 24f
    }
}
