/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.FrameSpec
import com.convx.player.engine.layout.LayoutSolver
import com.convx.player.engine.look.Edge
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphPlannerTest {

    private val frame = FrameSpec(400f, 800f)
    private val mini = MiniGeometry(
        container = DpRect(8f, 720f, 384f, 64f),
        cover = DpRect(16f, 728f, 48f, 48f),
        title = DpRect(72f, 732f, 200f, 40f),
        play = DpRect(300f, 728f, 48f, 48f),
    )

    private fun plan(
        vararg nodes: Pair<LookNode, Placement>,
        overrides: Map<String, MorphRole> = emptyMap(),
        unmorphable: Set<String> = emptySet(),
    ): MorphPlan {
        val look = PlayerLook("t", "t", nodes = nodes.map { it.first }, portrait = nodes.associate { it.first.id to it.second })
        val scene = LayoutSolver().solve(look, frame)
        return MorphPlanner.plan(scene, mini, frame.width, frame.height, overrides, unmorphable)
    }

    private fun node(id: String, type: String) = LookNode(id, type, "default")
    private fun cell(col: Int, row: Int, cols: Int, rows: Int) = Placement.Cell(CellRect(col, row, cols, rows))

    @Test
    fun `cover, title and play fly from their mini counterparts`() {
        val result = plan(
            node("art", ElementTypes.ARTWORK) to cell(1, 1, 6, 6),
            node("info", ElementTypes.TRACK_INFO) to cell(0, 8, 6, 1),
            node("play", ElementTypes.PLAY_PAUSE) to cell(3, 13, 2, 2),
        )
        assertEquals(MorphRole.Travel, result.stepFor("art")!!.role)
        assertEquals(mini.cover, result.stepFor("art")!!.from)
        assertEquals(mini.title, result.stepFor("info")!!.from)
        assertEquals(mini.play, result.stepFor("play")!!.from)
        assertFalse(result.fallback)
    }

    @Test
    fun `hero artwork grows out of the mini cover`() {
        val result = plan(node("art", ElementTypes.ARTWORK) to Placement.FullBleed, node("play", ElementTypes.PLAY_PAUSE) to cell(3, 13, 2, 2))
        assertEquals(MorphRole.Reveal, result.stepFor("art")!!.role)
        assertEquals(mini.cover, result.stepFor("art")!!.from)
    }

    @Test
    fun `a record docked at the side slides out past the edge`() {
        val result = plan(node("disc", ElementTypes.ARTWORK) to Placement.EdgeDock(Edge.End, 0.3f, 0.4f))
        assertEquals(MorphRole.DockOut, result.stepFor("disc")!!.role)
    }

    @Test
    fun `elements without a mini counterpart assemble, nearest to the mini player first`() {
        val result = plan(
            node("seek", ElementTypes.SEEK_BAR) to cell(1, 13, 6, 1),
            node("like", ElementTypes.ACTION) to cell(7, 0, 1, 1),
        )
        val seek = result.stepFor("seek")!!
        val like = result.stepFor("like")!!
        assertEquals(MorphRole.Assemble, seek.role)
        assertTrue(seek.delay < like.delay)
        assertTrue(like.delay <= MorphPlanner.MAX_STAGGER)
    }

    @Test
    fun `an artwork style that can't morph makes everything assemble instead`() {
        val result = plan(
            node("art", ElementTypes.ARTWORK) to cell(1, 1, 6, 6),
            node("play", ElementTypes.PLAY_PAUSE) to cell(3, 14, 2, 2),
            unmorphable = setOf("art"),
        )
        assertTrue(result.fallback)
        assertEquals(MorphRole.Assemble, result.stepFor("art")!!.role)
        assertEquals(MorphRole.Assemble, result.stepFor("play")!!.role)
    }

    @Test
    fun `a cover in a far corner still flies`() {
        val result = plan(node("art", ElementTypes.ARTWORK) to cell(4, 0, 4, 4), node("play", ElementTypes.PLAY_PAUSE) to cell(0, 14, 2, 2))
        assertFalse(result.fallback)
        assertEquals(MorphRole.Travel, result.stepFor("art")!!.role)
    }

    @Test
    fun `the user's choice in the editor wins`() {
        val result = plan(node("art", ElementTypes.ARTWORK) to cell(1, 1, 6, 6), overrides = mapOf("art" to MorphRole.Assemble))
        assertEquals(MorphRole.Assemble, result.stepFor("art")!!.role)
    }

    @Test
    fun `the background doesn't move`() {
        val result = plan(node("bg", ElementTypes.BACKGROUND) to Placement.FullBleed)
        assertEquals(MorphRole.None, result.stepFor("bg")!!.role)
    }

    @Test
    fun `the cover's hand-off follows its role`() {
        val card = plan(node("art", ElementTypes.ARTWORK) to cell(1, 1, 6, 6))
        assertEquals(ArtworkHandoff(travels = true, heroMask = false, fadeOnly = false), MorphPlanner.handoff(card.stepFor("art"), card))

        val hero = plan(node("art", ElementTypes.ARTWORK) to Placement.FullBleed)
        assertEquals(ArtworkHandoff(travels = true, heroMask = true, fadeOnly = false), MorphPlanner.handoff(hero.stepFor("art"), hero))

        val reels = plan(node("art", ElementTypes.ARTWORK) to cell(1, 1, 6, 6), unmorphable = setOf("art"))
        assertTrue(MorphPlanner.handoff(reels.stepFor("art"), reels).fadeOnly)
    }
}
