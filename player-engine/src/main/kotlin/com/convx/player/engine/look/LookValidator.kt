/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import com.convx.player.engine.action.ActionCatalog
import com.convx.player.engine.grid.GridSpec
import com.convx.player.engine.grid.Orientation

sealed interface LookProblem {
    data object NoPlayPause : LookProblem
    data class DuplicateId(val id: String) : LookProblem
    data class Unplaced(val nodeId: String, val orientation: Orientation) : LookProblem
    data class OffGrid(val nodeId: String, val orientation: Orientation) : LookProblem
    data class Overlap(val first: String, val second: String, val orientation: Orientation) : LookProblem
    data class MissingHost(val nodeId: String, val host: String, val orientation: Orientation) : LookProblem
    data class UnknownAction(val nodeId: String, val actionId: String?) : LookProblem
}

object LookValidator {

    val PlayPauseTypes = setOf(ElementTypes.PLAY_PAUSE, ElementTypes.TRANSPORT)

    fun validate(look: PlayerLook): List<LookProblem> = buildList {
        val ids = look.nodes.groupingBy { it.id }.eachCount()
        ids.filterValues { it > 1 }.keys.forEach { add(LookProblem.DuplicateId(it)) }
        if (look.nodes.none(::canPlayPause)) add(LookProblem.NoPlayPause)
        look.nodes.filter { it.type == ElementTypes.ACTION }.forEach { node ->
            val actionId = node.actionId()
            if (actionId == null || ActionCatalog.get(actionId) == null) add(LookProblem.UnknownAction(node.id, actionId))
        }
        Orientation.entries.forEach { orientation -> addAll(checkOrientation(look, orientation)) }
    }

    private fun canPlayPause(node: LookNode): Boolean =
        node.type in PlayPauseTypes || (node.type == ElementTypes.ACTION && node.actionId() in ActionCatalog.playPause)

    private fun checkOrientation(look: PlayerLook, orientation: Orientation): List<LookProblem> = buildList {
        val grid = GridSpec.of(orientation)
        val placements = look.placements(orientation)
        val cells = ArrayList<Pair<String, Placement.Cell>>()
        for (node in look.nodes) {
            when (val placement = placements[node.id]) {
                null -> add(LookProblem.Unplaced(node.id, orientation))
                is Placement.Cell -> {
                    if (!grid.contains(placement.rect) || placement.designBounds?.isValid() == false) add(LookProblem.OffGrid(node.id, orientation))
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

// Stored in saved and shared looks: never rename a value.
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

fun LookNode.actionId(): String? =
    (config[ACTION_KEY] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content

const val ACTION_KEY = "action"
