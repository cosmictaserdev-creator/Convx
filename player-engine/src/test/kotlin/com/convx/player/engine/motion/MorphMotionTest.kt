/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import com.convx.player.engine.layout.DpRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphMotionTest {

    private val mini = DpRect(16f, 728f, 48f, 48f)
    private val cover = DpRect(50f, 50f, 300f, 300f)

    private fun pose(role: MorphRole, target: DpRect, p: Float, from: DpRect? = mini, delay: Float = 0f) =
        MorphMotion.poseAt(MorphStep("n", role, from, delay), target, p, 400f, 800f)

    @Test
    fun `a travelling cover sits on the mini cover and on its place during the hand-offs`() {
        assertEquals(mini, pose(MorphRole.Travel, cover, 0.05f).rect)
        assertEquals(cover, pose(MorphRole.Travel, cover, 0.95f).rect)
    }

    @Test
    fun `it moves and resizes together, half way at the middle`() {
        val mid = pose(MorphRole.Travel, cover, 0.5f).rect
        assertEquals((mini.width + cover.width) / 2f, mid.width, 0.01f)
        assertEquals((mini.centerY + cover.centerY) / 2f, mid.centerY, 0.01f)
    }

    @Test
    fun `assembling elements fade, rise and grow into place, later ones waiting their turn`() {
        val start = pose(MorphRole.Assemble, cover, 0f)
        assertEquals(0f, start.alpha)
        assertEquals(MorphMotion.ASSEMBLE_RISE_DP, start.rise)
        val end = pose(MorphRole.Assemble, cover, 1f)
        assertEquals(MorphPose(cover), end)
        assertEquals(0f, pose(MorphRole.Assemble, cover, 0.2f, delay = 0.3f).alpha)
    }

    @Test
    fun `a docked record travels on screen first, then slides out past the edge`() {
        val docked = DpRect(280f, 200f, 300f, 300f)
        val beforeSlide = pose(MorphRole.DockOut, docked, 0.6f).rect
        assertTrue(beforeSlide.right <= 400f + 0.01f)
        assertEquals(docked, pose(MorphRole.DockOut, docked, 1f).rect)
    }

    @Test
    fun `an element with nowhere to fly from assembles instead`() {
        val pose = pose(MorphRole.Travel, cover, 0f, from = null)
        assertEquals(0f, pose.alpha)
    }

    @Test
    fun `nothing moves for the background`() {
        assertEquals(MorphPose(cover), pose(MorphRole.None, cover, 0.3f))
    }
}
