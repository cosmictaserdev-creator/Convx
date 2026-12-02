/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.convx.music.ui.player.look.BuiltInLooks
import com.convx.player.engine.element.ElementCatalog
import com.convx.player.engine.grid.Axis
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.GridSpec
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.LookProblem
import com.convx.player.engine.look.LookValidator
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import com.convx.player.engine.motion.ElementMotion
import com.convx.player.engine.snap.SnapEngine
import com.convx.player.engine.snap.SnapRequest
import com.convx.player.engine.snap.SnapResult
import com.convx.player.engine.layout.DpRect

/** The look being edited, the selected element, and undo / redo over whole looks. */
@Stable
class StudioEditState(initial: PlayerLook) {
    var look by mutableStateOf(initial)
        private set
    var selected by mutableStateOf<String?>(null)
    var editPlacement by mutableStateOf<Pair<String, DpRect>?>(null)
    private val undoStack = mutableStateListOf<PlayerLook>()
    private val redoStack = mutableStateListOf<PlayerLook>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val edited: Boolean get() = undoStack.isNotEmpty()

    fun place(nodeId: String, orientation: Orientation, rect: CellRect) {
        val placement = Placement.Cell(rect)
        val next = when (orientation) {
            Orientation.Portrait -> look.copy(portrait = look.portrait + (nodeId to placement))
            Orientation.Landscape -> look.copy(landscape = look.landscape + (nodeId to placement))
        }
        commit(next)
    }

    fun node(id: String): LookNode? = look.nodes.firstOrNull { it.id == id }

    fun cells(id: String, orientation: Orientation): CellRect? =
        (look.placements(orientation)[id] as? Placement.Cell)?.rect

    fun align(id: String, orientation: Orientation, alignment: StudioAlignment): Boolean {
        val rect = cells(id, orientation) ?: return false
        val grid = GridSpec.of(orientation)
        val endCol = grid.columns - rect.cols
        val endRow = grid.rows - rect.rows
        val next = when (alignment) {
            StudioAlignment.Start -> rect.moveTo(0, rect.row)
            StudioAlignment.Center -> rect.moveTo(endCol / 2, rect.row)
            StudioAlignment.End -> rect.moveTo(endCol, rect.row)
            StudioAlignment.Top -> rect.moveTo(rect.col, 0)
            StudioAlignment.Middle -> rect.moveTo(rect.col, endRow / 2)
            StudioAlignment.Bottom -> rect.moveTo(rect.col, endRow)
        }
        val node = node(id) ?: return false
        if (!grid.contains(next) || !ElementCatalog.specFor(node).rules.allowsRegion(next)) return false
        if (look.nodes.any { it.id != id && cells(it.id, orientation)?.intersects(next) == true }) return false
        place(id, orientation, next)
        return true
    }

    fun updateIcon(id: String, change: (LookNode) -> LookNode) {
        commit(look.copy(nodes = look.nodes.map { if (it.id == id) change(it) else it }))
    }

    /** Changes one node; a style that takes another shape gets its placements fitted to it. */
    fun updateNode(id: String, change: (LookNode) -> LookNode) {
        val changed = look.copy(nodes = look.nodes.map { if (it.id == id) change(it) else it })
        val node = changed.nodes.firstOrNull { it.id == id } ?: return
        commit(
            changed.copy(
                portrait = refit(changed, node, Orientation.Portrait),
                landscape = refit(changed, node, Orientation.Landscape),
            ),
        )
    }

    private fun refit(look: PlayerLook, node: LookNode, orientation: Orientation): Map<String, Placement> {
        val placements = look.placements(orientation)
        val rect = (placements[node.id] as? Placement.Cell)?.rect ?: return placements
        val others = look.nodes.filter { it.id != node.id }.mapNotNull { (placements[it.id] as? Placement.Cell)?.rect }
        val result = SnapEngine().snapResize(SnapRequest(ElementCatalog.specFor(node).rules, rect, others, GridSpec.of(orientation)))
        return if (result is SnapResult.Fit && result.rect != rect) placements + (node.id to Placement.Cell(result.rect)) else placements
    }

    fun setMotion(id: String, motion: ElementMotion) {
        commit(look.copy(motion = look.motion + (id to motion)))
    }

    fun setTrackTransition(style: com.convx.player.engine.motion.TrackTransitionStyle) {
        commit(look.copy(trackTransition = style))
    }

    /** Gives every element the same way in, keeping each one's own way out and feel. */
    fun setAllEntrances(enter: com.convx.player.engine.motion.EntranceStyle) {
        commit(look.copy(motion = look.nodes.associate { it.id to look.motionFor(it.id).copy(enter = enter) }))
    }

    /** Anything can go except the last thing that plays and pauses. */
    fun canRemove(id: String): Boolean {
        if (node(id) == null) return false
        val without = look.copy(nodes = look.nodes.filter { it.id != id })
        return LookValidator.validate(without).none { it == LookProblem.NoPlayPause }
    }

    fun remove(id: String) {
        if (!canRemove(id)) return
        commit(
            look.copy(
                nodes = look.nodes.filter { it.id != id },
                portrait = look.portrait - id,
                landscape = look.landscape - id,
                motion = look.motion - id,
            ),
        )
        if (selected == id) selected = null
    }

    /** Grows or shrinks [id] by whole cells through the snap engine; false when it can't. */
    fun resizeBy(id: String, orientation: Orientation, dCols: Int, dRows: Int): Boolean {
        val node = node(id) ?: return false
        val rect = cells(id, orientation) ?: return false
        val desired = rect.resize((rect.cols + dCols).coerceAtLeast(1), (rect.rows + dRows).coerceAtLeast(1))
        val others = look.nodes.filter { it.id != id }.mapNotNull { cells(it.id, orientation) }
        val result = SnapEngine().snapProportionalResize(SnapRequest(ElementCatalog.specFor(node).rules, desired, others, GridSpec.of(orientation)), rect)
        if (result !is SnapResult.Fit || result.rect == rect) return false
        place(id, orientation, result.rect)
        return true
    }

    /** Adds [node] at the first free spot in each orientation; false when either has no room. */
    fun add(node: LookNode): Boolean {
        val id = uniqueId(node.type)
        val added = node.copy(id = id)
        val portrait = freeSpot(added, Orientation.Portrait)
        val landscape = freeSpot(added, Orientation.Landscape)
        if (portrait == null || landscape == null) return false
        commit(
            look.copy(
                nodes = look.nodes + added,
                portrait = if (portrait != null) look.portrait + (id to Placement.Cell(portrait)) else look.portrait,
                landscape = if (landscape != null) look.landscape + (id to Placement.Cell(landscape)) else look.landscape,
            ),
        )
        selected = id
        return true
    }

    fun duplicate(id: String): Boolean = node(id)?.let(::add) ?: false

    private fun uniqueId(type: String): String {
        val taken = look.nodes.map { it.id }.toSet()
        return generateSequence(1) { it + 1 }.map { "$type-$it" }.first { it !in taken }
    }

    /** The smallest rect the element allows, at the first place (top to bottom) where nothing sits. */
    private fun freeSpot(node: LookNode, orientation: Orientation): CellRect? {
        val rules = ElementCatalog.specFor(node).rules
        val grid = GridSpec.of(orientation)
        val others = look.nodes.mapNotNull { cells(it.id, orientation) }
        val thin = if (rules.square) maxOf(rules.length.first, rules.thickness.first) else rules.thickness.first
        val long = if (rules.square) thin else rules.length.first
        val shapes = buildList {
            if (Axis.Horizontal in rules.axes || rules.square) add(long to thin)
            if (Axis.Vertical in rules.axes && !rules.square) add(thin to long)
        }
        for (row in 0 until grid.rows) for (col in 0 until grid.columns) for ((cols, rows) in shapes) {
            val rect = CellRect(col, row, cols, rows)
            if (grid.contains(rect) && others.none { it.intersects(rect) }) return rect
        }
        return null
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.add(look)
        look = previous
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(look)
        look = next
    }

    /** Starts editing another look, dropping this one's history. */
    fun open(other: PlayerLook) {
        look = other
        selected = null
        undoStack.clear()
        redoStack.clear()
    }

    private fun commit(next: PlayerLook) {
        if (next == look) return
        undoStack.add(look)
        if (undoStack.size > UNDO_DEPTH) undoStack.removeAt(0)
        redoStack.clear()
        look = next
    }

    /** What to save: a built-in look is saved as the user's own copy that remembers where it came from. */
    fun forSaving(now: Long): PlayerLook {
        val current = look
        if (BuiltInLooks.byId(current.id) == null) return current
        return current.copy(id = "user-$now", name = "My ${current.name}", basedOn = current.id)
    }

    private companion object {
        const val UNDO_DEPTH = 50
    }
}

enum class StudioAlignment { Start, Center, End, Top, Middle, Bottom }
