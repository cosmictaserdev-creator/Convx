/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.Orientation
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLookTest {

    private val look = PlayerLook(
        id = "user-1",
        name = "Bottom controls",
        basedOn = "classic-card",
        nodes = listOf(
            LookNode("bg", ElementTypes.BACKGROUND, "blur"),
            LookNode("art", ElementTypes.ARTWORK, "normal", buildJsonObject { put("shape", JsonPrimitive("circle")) }),
            LookNode("play", ElementTypes.PLAY_PAUSE, "glass"),
            LookNode("seek", ElementTypes.SEEK_BAR, "straight"),
        ),
        portrait = mapOf(
            "bg" to Placement.FullBleed,
            "art" to Placement.Cell(CellRect(1, 1, 6, 6)),
            "play" to Placement.Cell(CellRect(3, 14, 2, 2)),
            "seek" to Placement.Cell(CellRect(1, 12, 6, 1)),
        ),
        landscape = mapOf(
            "bg" to Placement.FullBleed,
            "art" to Placement.Cell(CellRect(1, 1, 6, 6)),
            "play" to Placement.Cell(CellRect(14, 3, 2, 2)),
            "seek" to Placement.Cell(CellRect(13, 0, 1, 8)),
        ),
    )

    @Test
    fun `survives a save and load unchanged`() {
        assertEquals(look, PlayerLook.fromJson(look.toJson()))
    }

    @Test
    fun `classic layout survives a save and load unchanged`() {
        val classic = look.copy(layout = LookLayout.ClassicVinyl)
        assertEquals(classic, PlayerLook.fromJson(classic.toJson()))
    }

    @Test
    fun `older looks without a layout continue to use the grid`() {
        val olderJson = look.toJson().replace(",\"layout\":\"Grid\"", "")
        assertEquals(look, PlayerLook.fromJson(olderJson))
    }

    @Test
    fun `keeps an element type this version does not know`() {
        val withFuture = look.copy(nodes = look.nodes + LookNode("x", "hologram", "v3"))
        val loaded = PlayerLook.fromJson(withFuture.toJson())
        assertTrue(loaded.nodes.any { it.type == "hologram" })
    }

    @Test
    fun `ignores fields written by a newer version`() {
        val json = look.toJson().replaceFirst("{", "{\"futureField\":42,")
        assertEquals(look, PlayerLook.fromJson(json))
    }

    @Test(expected = NewerLookException::class)
    fun `a look from a newer app version is refused`() {
        PlayerLook.fromJson(look.copy(schemaVersion = PlayerLook.CURRENT_SCHEMA + 1).toJson())
    }

    @Test
    fun `a valid look has no problems`() {
        assertEquals(emptyList<LookProblem>(), LookValidator.validate(look))
    }

    @Test
    fun `a look without play pause can't be saved`() {
        val noPlay = look.copy(nodes = look.nodes.filterNot { it.type == ElementTypes.PLAY_PAUSE })
        assertTrue(LookProblem.NoPlayPause in LookValidator.validate(noPlay))
    }

    @Test
    fun `overlapping elements are reported per orientation`() {
        val overlapping = look.copy(portrait = look.portrait + ("seek" to Placement.Cell(CellRect(3, 14, 4, 1))))
        val problems = LookValidator.validate(overlapping)
        assertTrue(LookProblem.Overlap("play", "seek", Orientation.Portrait) in problems)
    }

    @Test
    fun `an element missing from one orientation is reported`() {
        val missing = look.copy(landscape = look.landscape - "seek")
        assertTrue(LookProblem.Unplaced("seek", Orientation.Landscape) in LookValidator.validate(missing))
    }
}
