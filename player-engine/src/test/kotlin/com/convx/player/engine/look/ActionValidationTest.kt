/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import com.convx.player.engine.action.ActionCatalog
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.grid.CellRect
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionValidationTest {

    private fun action(id: String, actionId: String?) = LookNode(
        id, ElementTypes.ACTION, "tile",
        buildJsonObject { if (actionId != null) put(ACTION_KEY, JsonPrimitive(actionId)) },
    )

    private fun look(vararg nodes: LookNode): PlayerLook {
        val placements = nodes.mapIndexed { i, node -> node.id to Placement.Cell(CellRect(i, 0, 1, 1)) }.toMap()
        val landscape = nodes.mapIndexed { i, node -> node.id to Placement.Cell(CellRect(i, 0, 1, 1)) }.toMap()
        return PlayerLook("t", "t", nodes = nodes.toList(), portrait = placements, landscape = landscape)
    }

    @Test
    fun `a play pause tile alone satisfies the play pause rule`() {
        val problems = LookValidator.validate(look(action("p", ActionIds.PLAY_PAUSE)))
        assertFalse(LookProblem.NoPlayPause in problems)
    }

    @Test
    fun `a repeat tile alone does not`() {
        val problems = LookValidator.validate(look(action("r", ActionIds.REPEAT)))
        assertTrue(LookProblem.NoPlayPause in problems)
    }

    @Test
    fun `a tile without an action, or with an unknown one, is reported`() {
        val problems = LookValidator.validate(look(action("p", ActionIds.PLAY_PAUSE), action("a", null), action("b", "teleport")))
        assertTrue(LookProblem.UnknownAction("a", null) in problems)
        assertTrue(LookProblem.UnknownAction("b", "teleport") in problems)
    }

    @Test
    fun `menu items and queue features are all placeable`() {
        listOf(ActionIds.SLEEP_TIMER, ActionIds.REPEAT, ActionIds.SHUFFLE, ActionIds.LOCK_QUEUE, ActionIds.START_RADIO,
            ActionIds.EQUALIZER, ActionIds.TEMPO_PITCH, ActionIds.SHARE, ActionIds.DOWNLOAD, ActionIds.VIEW_ARTIST)
            .forEach { assertNotNull(it, ActionCatalog.get(it)) }
    }

    @Test
    fun `action ids are unique`() {
        assertEquals(ActionCatalog.all.size, ActionCatalog.all.map { it.id }.toSet().size)
    }
}
