/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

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

    val Starter = PlayerLook(
        id = "builtin-starter",
        name = "Starter",
        nodes = listOf(
            node("bg", ElementTypes.BACKGROUND, "blur"),
            node("art", ElementTypes.ARTWORK, "normal", "shape" to "rounded", "corner" to "20"),
            node("info", ElementTypes.TRACK_INFO, "default"),
            tile("like", ActionIds.LIKE),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_SLIM),
            node("transport", ElementTypes.TRANSPORT, "default"),
            node("lyrics", ElementTypes.LYRICS, "inline"),
            node("volume", ElementTypes.VOLUME, "default"),
            tile("open-lyrics", ActionIds.LYRICS),
            tile("queue", ActionIds.QUEUE),
            tile("sleep", ActionIds.SLEEP_TIMER),
            tile("menu", ActionIds.MENU),
        ),
        portrait = mapOf(
            "bg" to Placement.FullBleed,
            "art" to cell(1, 1, 6, 6),
            "info" to cell(0, 8, 7, 1),
            "like" to cell(7, 8, 1, 1),
            "seek" to cell(0, 9, 8, 1),
            "transport" to cell(1, 10, 6, 2),
            "lyrics" to cell(0, 12, 8, 2),
            "volume" to cell(0, 14, 8, 1),
            "open-lyrics" to cell(0, 15, 2, 1),
            "queue" to cell(2, 15, 2, 1),
            "sleep" to cell(4, 15, 2, 1),
            "menu" to cell(6, 15, 2, 1),
        ),
        landscape = mapOf(
            "bg" to Placement.FullBleed,
            "art" to cell(0, 1, 6, 6),
            "info" to cell(7, 0, 8, 1),
            "like" to cell(15, 0, 1, 1),
            "seek" to cell(7, 1, 8, 1),
            "transport" to cell(7, 2, 6, 2),
            "volume" to cell(7, 4, 6, 1),
            "lyrics" to cell(7, 5, 8, 2),
            "open-lyrics" to cell(7, 7, 2, 1),
            "queue" to cell(9, 7, 2, 1),
            "sleep" to cell(11, 7, 2, 1),
            "menu" to cell(13, 7, 2, 1),
        ),
    )

    val all: List<PlayerLook> = listOf(Starter)

    fun byId(id: String): PlayerLook? = all.firstOrNull { it.id == id }

    private fun node(id: String, type: String, variant: String, vararg config: Pair<String, String>) =
        LookNode(id, type, variant, buildJsonObject { config.forEach { (key, value) -> put(key, JsonPrimitive(value)) } })

    private fun tile(id: String, action: String) = node(id, ElementTypes.ACTION, "tile", ACTION_KEY to action)

    private fun cell(col: Int, row: Int, cols: Int, rows: Int) = Placement.Cell(CellRect(col, row, cols, rows))
}
