/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.layout

import com.convx.player.engine.element.Band
import com.convx.player.engine.grid.Axis
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.look.Edge
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.DesignBounds
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutSolverTest {

    private val solver = LayoutSolver()

    // 400 × 800 dp phone, 32 dp status bar, 48 dp navigation bar: the grid gets 400 × 720, cells 50 × 45.
    private val phone = FrameSpec(width = 400f, height = 800f, safe = Insets(top = 32f, bottom = 48f))

    private fun look(vararg nodes: Pair<LookNode, Placement>) = PlayerLook(
        id = "t",
        name = "test",
        nodes = nodes.map { it.first },
        portrait = nodes.associate { it.first.id to it.second },
    )

    private fun node(id: String, type: String) = LookNode(id, type, "default")
    private fun cell(col: Int, row: Int, cols: Int, rows: Int) = Placement.Cell(CellRect(col, row, cols, rows))
    private fun Scene.of(id: String) = nodes.first { it.node.id == id }

    @Test
    fun `cells map to dp inside the safe area`() {
        val scene = solver.solve(look(node("play", ElementTypes.PLAY_PAUSE) to cell(3, 14, 2, 2)), phone)
        assertEquals(50f, scene.cellWidth)
        assertEquals(45f, scene.cellHeight)
        assertEquals(DpRect(150f, 32f + 14 * 45f, 100f, 90f), scene.of("play").rect)
    }

    @Test
    fun `design bounds retain their aspect ratio and are centered on the authored frame`() {
        val authored = DesignBounds(20f, 215f, 168f, 168f, 390f, 844f)
        val scene = solver.solve(
            look(node("art", ElementTypes.ARTWORK) to Placement.Cell(CellRect(0, 3, 4, 4), authored)),
            FrameSpec(390f, 884f, safe = Insets(top = 35f, bottom = 24f)),
        )
        assertEquals(DpRect(20f, 235f, 168f, 168f), scene.of("art").rect)
    }

    @Test
    fun `right-to-left mirrors placements`() {
        val scene = solver.solve(look(node("play", ElementTypes.PLAY_PAUSE) to cell(0, 0, 1, 1)), phone.copy(rtl = true))
        assertEquals(350f, scene.of("play").rect.left)
    }

    @Test
    fun `full bleed covers the whole screen, behind stickers`() {
        val scene = solver.solve(
            look(node("art", ElementTypes.ARTWORK) to Placement.FullBleed, node("play", ElementTypes.PLAY_PAUSE) to cell(3, 14, 2, 2)),
            phone,
        )
        assertEquals(DpRect(0f, 0f, 400f, 800f), scene.of("art").rect)
        assertEquals(Band.Stage, scene.of("art").band)
        assertEquals("art", scene.nodes.first().node.id)
    }

    @Test
    fun `small controls get a 48 dp touch area`() {
        // A 1-cell button on a tiny grid would be under 48 dp; its touch area grows, the drawing doesn't.
        val small = phone.copy(width = 320f)
        val scene = solver.solve(look(node("like", ElementTypes.ACTION) to cell(3, 8, 1, 1)), small)
        val like = scene.of("like")
        assertEquals(40f, like.rect.width)
        assertEquals(48f, like.hitRect.width)
    }

    @Test
    fun `neighbouring touch areas split the gap instead of overlapping`() {
        val small = phone.copy(width = 320f)
        val scene = solver.solve(
            look(node("a", ElementTypes.ACTION) to cell(3, 8, 1, 1), node("b", ElementTypes.ACTION) to cell(4, 8, 1, 1)),
            small,
        )
        assertFalse(scene.of("a").hitRect.intersects(scene.of("b").hitRect))
    }

    @Test
    fun `overlapping saved places are fixed, most important element keeps its spot`() {
        val scene = solver.solve(
            look(
                node("play", ElementTypes.PLAY_PAUSE) to cell(3, 14, 2, 2),
                node("next", ElementTypes.UP_NEXT) to cell(0, 14, 8, 1),
            ),
            phone,
        )
        assertEquals(32f + 14 * 45f, scene.of("play").rect.top)
        // Up next is nudged one row up, clear of play/pause.
        assertEquals(32f + 13 * 45f, scene.of("next").rect.top)
        assertFalse(scene.of("next").rect.intersects(scene.of("play").rect))
    }

    @Test
    fun `an optional element with no room is dropped, never overlapped`() {
        val scene = solver.solve(
            look(
                node("transport", ElementTypes.TRANSPORT) to cell(0, 0, 8, 2),
                node("lyrics", ElementTypes.LYRICS) to cell(0, 2, 8, 12),
                node("info", ElementTypes.TRACK_INFO) to cell(0, 14, 8, 2),
                node("next", ElementTypes.UP_NEXT) to cell(0, 0, 8, 1),
            ),
            phone,
        )
        assertTrue(scene.dropped.any { it.nodeId == "next" && it.reason == DropReason.NoSpace })
        val rects = scene.nodes.map { it.rect }
        for (i in rects.indices) for (j in i + 1 until rects.size) assertFalse(rects[i].intersects(rects[j]))
    }

    @Test
    fun `an attached element follows its host`() {
        val scene = solver.solve(
            look(
                node("disc", ElementTypes.ARTWORK) to cell(1, 1, 6, 6),
                node("arc", ElementTypes.SEEK_BAR) to Placement.Attached(host = "disc", anchor = "rim"),
                node("play", ElementTypes.PLAY_PAUSE) to cell(3, 14, 2, 2),
            ),
            phone,
        )
        assertEquals(scene.of("disc").rect, scene.of("arc").rect)
    }

    @Test
    fun `an attached element without a host is reported`() {
        val scene = solver.solve(look(node("arc", ElementTypes.SEEK_BAR) to Placement.Attached("gone", "rim")), phone)
        assertEquals(DropReason.MissingHost, scene.dropped.single().reason)
    }

    @Test
    fun `an edge-docked record runs past the edge`() {
        val scene = solver.solve(
            look(node("disc", ElementTypes.ARTWORK) to Placement.EdgeDock(Edge.End, along = 0.3f, overhang = 0.4f, size = 0.9f)),
            phone,
        )
        val disc = scene.of("disc").rect
        assertTrue(disc.right > 400f)
        assertEquals(360f, disc.width)
    }

    @Test
    fun `a vertical seek bar on the right edge keeps the back gesture off it, within 200 dp`() {
        val withGestures = phone.copy(gestureEdges = Insets(left = 24f, right = 24f))
        val scene = solver.solve(look(node("seek", ElementTypes.SEEK_BAR) to cell(7, 2, 1, 8)), withGestures)
        assertEquals(Axis.Vertical, scene.of("seek").axis)
        val exclusion = scene.gestureExclusions.single()
        assertEquals(376f, exclusion.left)
        assertEquals(200f, exclusion.height)
    }

    @Test
    fun `screen readers go top to bottom, then left to right`() {
        val scene = solver.solve(
            look(
                node("play", ElementTypes.PLAY_PAUSE) to cell(3, 14, 2, 2),
                node("info", ElementTypes.TRACK_INFO) to cell(0, 10, 6, 1),
                node("like", ElementTypes.ACTION) to cell(7, 10, 1, 1),
                node("bg", ElementTypes.BACKGROUND) to Placement.FullBleed,
            ),
            phone,
        )
        assertEquals(listOf("info", "like", "play"), scene.readingOrder)
    }

    @Test
    fun `an element this version doesn't know still gets a place`() {
        val scene = solver.solve(look(node("x", "hologram") to cell(0, 0, 2, 2)), phone)
        assertEquals(Band.Passive, scene.of("x").band)
    }
}
