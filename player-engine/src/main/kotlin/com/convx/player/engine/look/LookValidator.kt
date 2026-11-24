/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import com.convx.player.engine.grid.GridSpec
import com.convx.player.engine.grid.Orientation

/** A reason a look can't be saved as it is. */
sealed interface LookProblem {
    /** Every look needs a way to play and pause; the control itself may sit anywhere. */
    data object NoPlayPause : LookProblem
    data class DuplicateId(val id: String) : LookProblem
    data class Unplaced(val nodeId: String, val orientation: Orientation) : LookProblem
    data class OffGrid(val nodeId: String, val orientation: Orientation) : LookProblem
    data class Overlap(val first: String, val second: String, val orientation: Orientation) : LookProblem
    data class MissingHost(val nodeId: String, val host: String, val orientation: Orientation) : LookProblem
}

/** Checks a look before it is saved or applied. The snap engine keeps edits valid; this catches imports and bugs. */
object LookValidator {

    /** Element types that can play and pause on their own. */
    val PlayPauseTypes = setOf(ElementTypes.PLAY_PAUSE, ElementTypes.TRANSPORT)

    fun validate(look: PlayerLook): List<LookProblem> = buildList {
        val ids = look.nodes.groupingBy { it.id }.eachCount()
        ids.filterValues { it > 1 }.keys.forEach { add(LookProblem.DuplicateId(it)) }
        if (look.nodes.none { it.type in PlayPauseTypes }) add(LookProblem.NoPlayPause)
        Orientation.entries.forEach { orientation -> addAll(checkOrientation(look, orientation)) }
    }

    private fun checkOrientation(look: PlayerLook, orientation: Orientation): List<LookProblem> = buildList {
        val grid = GridSpec.of(orientation)
        val placements = look.placements(orientation)
        val cells = ArrayList<Pair<String, Placement.Cell>>()
        for (node in look.nodes) {
            when (val placement = placements[node.id]) {
                null -> add(LookProblem.Unplaced(node.id, orientation))
                is Placement.Cell -> {
                    if (!grid.contains(placement.rect)) add(LookProblem.OffGrid(node.id, orientation))
                    else cells += node.id to placement
                }
                is Placement.Attached -> if (look.nodes.none { it.id == placement.host }) {
                    add(LookProblem.MissingHost(node.id, placement.host, orientation))
                }
                is Placement.EdgeDock, Placement.FullBleed -> Unit
            }
        }
        for (i in cells.indices) {
            for (j in i + 1 until cells.size) {
                if (cells[i].second.rect.intersects(cells[j].second.rect)) {
                    add(LookProblem.Overlap(cells[i].first, cells[j].first, orientation))
                }
            }
        }
    }
}

/** Stable type names used in saved looks. Never rename one: saved and shared looks refer to them. */
object ElementTypes {
    const val BACKGROUND = "background"
    const val ARTWORK = "artwork"
    const val TRACK_INFO = "track_info"
    const val SEEK_BAR = "seek_bar"
    const val PLAY_PAUSE = "play_pause"
    const val TRANSPORT = "transport"
    const val ACTION = "action"
    const val LYRICS = "lyrics"
    const val VOLUME = "volume"
    const val UP_NEXT = "up_next"
}
