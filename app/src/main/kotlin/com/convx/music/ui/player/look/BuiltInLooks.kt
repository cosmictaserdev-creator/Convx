/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import com.convx.music.ui.player.look.elements.ActionTileElement
import com.convx.music.ui.player.look.elements.SeekBarElement
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.look.ACTION_KEY
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

object BuiltInLooks {

    /**
     * The Apple-style player's own layout, made of its own parts: cover, title row with like and
     * options, seek section, transport, volume and the lyrics / output / queue tabs. Insets are the
     * margins that player uses, on its 393 dp reference width.
     */
    val Starter = PlayerLook(
        id = "builtin-starter",
        name = "Starter",
        nodes = listOf(
            node("art", ElementTypes.ARTWORK, "normal", "corner" to "10", "inset" to "32", "insetVertical" to "32"),
            node("info", ElementTypes.TRACK_INFO, "default", "inset" to "32"),
            glyph("like", ActionIds.LIKE),
            glyph("more", ActionIds.MENU),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_V2, "inset" to "32"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "45"),
            node("volume", ElementTypes.VOLUME, "default", "inset" to "26"),
            glyph("lyrics", ActionIds.LYRICS),
            glyph("output", ActionIds.AUDIO_OUTPUT),
            glyph("queue", ActionIds.QUEUE),
        ),
        portrait = mapOf(
            "art" to cell(0, 1, 8, 8),
            "info" to cell(0, 9, 6, 1),
            "like" to cell(6, 9, 1, 1),
            "more" to cell(7, 9, 1, 1),
            "seek" to cell(0, 10, 8, 1),
            "transport" to cell(0, 11, 8, 2),
            "volume" to cell(0, 13, 8, 1),
            "lyrics" to cell(0, 15, 3, 1),
            "output" to cell(3, 15, 2, 1),
            "queue" to cell(5, 15, 3, 1),
        ),
        landscape = mapOf(
            "art" to cell(0, 0, 8, 8),
            "info" to cell(9, 1, 5, 1),
            "like" to cell(14, 1, 1, 1),
            "more" to cell(15, 1, 1, 1),
            "seek" to cell(9, 2, 7, 1),
            "transport" to cell(9, 3, 7, 2),
            "volume" to cell(9, 5, 7, 1),
            "lyrics" to cell(9, 7, 2, 1),
            "output" to cell(11, 7, 3, 1),
            "queue" to cell(14, 7, 2, 1),
        ),
    )

    // Lazy: the presets are built from the starter.
    val all: List<PlayerLook> by lazy { listOf(Starter) + PresetLooks.all }

    fun byId(id: String): PlayerLook? = all.firstOrNull { it.id == id }

    private fun node(id: String, type: String, variant: String, vararg config: Pair<String, String>) =
        LookNode(id, type, variant, buildJsonObject { config.forEach { (key, value) -> put(key, JsonPrimitive(value)) } })

    private fun glyph(id: String, action: String) = node(id, ElementTypes.ACTION, ActionTileElement.VARIANT_GLYPH, ACTION_KEY to action)

    private fun cell(col: Int, row: Int, cols: Int, rows: Int) = Placement.Cell(CellRect(col, row, cols, rows))
}
