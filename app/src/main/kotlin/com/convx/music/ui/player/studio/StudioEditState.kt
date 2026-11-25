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
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook

/** The look being edited, the selected element, and undo / redo over whole looks. */
@Stable
class StudioEditState(initial: PlayerLook) {
    var look by mutableStateOf(initial)
        private set
    var selected by mutableStateOf<String?>(null)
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
