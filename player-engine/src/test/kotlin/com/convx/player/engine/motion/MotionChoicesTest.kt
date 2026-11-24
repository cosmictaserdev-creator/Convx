/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.FrameSpec
import com.convx.player.engine.layout.LayoutSolver
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionChoicesTest {

    @Test
    fun `slide from edge picks the edge the element is closest to`() {
        assertEquals(1f to 0f, Entrances.nearestEdgeDirection(DpRect(350f, 300f, 40f, 40f), 400f, 800f))
        assertEquals(0f to 1f, Entrances.nearestEdgeDirection(DpRect(150f, 740f, 100f, 40f), 400f, 800f))
    }

    @Test
    fun `every entrance ends at rest`() {
        EntranceStyle.entries.forEach { style ->
            assertEquals(style.name, EntrancePose(), Entrances.poseAt(style, 1f, DpRect(0f, 0f, 10f, 10f), 400f, 800f))
        }
    }

    @Test
    fun `a slide swaps the words half way and both covers meet the edges`() {
        val start = TrackTransitions.frameAt(TrackTransitionStyle.Slide, 0f, forward = true)
        val end = TrackTransitions.frameAt(TrackTransitionStyle.Slide, 1f, forward = true)
        assertFalse(start.swapInfo)
        assertTrue(end.swapInfo)
        assertEquals(-1f, end.outgoing.dx)
        assertEquals(0f, end.incoming.dx)
        assertEquals(1f, TrackTransitions.frameAt(TrackTransitionStyle.Slide, 1f, forward = false).outgoing.dx)
    }

    @Test
    fun `an automix runs as long as the audio crossfade, within limits`() {
        assertEquals(3000, TrackTransitions.durationMs(TrackTransitionStyle.Automix, 3000))
        assertEquals(450, TrackTransitions.durationMs(TrackTransitionStyle.Automix, 0))
        assertEquals(8000, TrackTransitions.durationMs(TrackTransitionStyle.Automix, 20_000))
        assertEquals(0.4f, TrackTransitions.frameAt(TrackTransitionStyle.Automix, 0.4f, true).morph)
    }

    @Test
    fun `a short slow swipe springs back, a long or fast one commits`() {
        assertFalse(TrackTransitions.commits(0.2f, 0.3f))
        assertTrue(TrackTransitions.commits(0.5f, 0f))
        assertTrue(TrackTransitions.commits(0.1f, 2f))
    }

    @Test
    fun `a layout change glides kept elements and fades the others`() {
        val solver = LayoutSolver()
        val frame = FrameSpec(400f, 800f)
        val art = LookNode("art", ElementTypes.ARTWORK, "n")
        val lyrics = LookNode("lyrics", ElementTypes.LYRICS, "n")
        val coverOnly = PlayerLook("a", "a", nodes = listOf(art), portrait = mapOf("art" to Placement.Cell(CellRect(1, 1, 6, 6))))
        val withLyrics = PlayerLook("a", "a", nodes = listOf(art, lyrics), portrait = mapOf(
            "art" to Placement.Cell(CellRect(0, 0, 4, 4)),
            "lyrics" to Placement.Cell(CellRect(0, 5, 8, 8)),
        ))
        val change = SceneTransition(solver.solve(coverOnly, frame), solver.solve(withLyrics, frame))
        val mid = change.rectAt("art", 0.5f)!!
        assertEquals(250f, mid.width, 0.01f)
        assertEquals(setOf("lyrics"), change.entering)
        assertEquals(0.25f, change.visibilityAt("lyrics", 0.25f))
        assertNull(change.rectAt("lyrics", 0.5f))
    }

    @Test
    fun `a look keeps its motion choices when saved`() {
        val look = PlayerLook(
            "m", "m", nodes = listOf(LookNode("play", ElementTypes.PLAY_PAUSE, "n")),
            portrait = mapOf("play" to Placement.Cell(CellRect(3, 14, 2, 2))),
            motion = mapOf("play" to ElementMotion(EntranceStyle.Pop, EntranceStyle.Fade, SpringToken.Bouncy, 80)),
            trackTransition = TrackTransitionStyle.Automix,
        )
        assertEquals(look, PlayerLook.fromJson(look.toJson()))
        assertEquals(ElementMotion(), look.motionFor("missing"))
    }
}
