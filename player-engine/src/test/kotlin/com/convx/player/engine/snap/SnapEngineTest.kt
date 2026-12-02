/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.snap

import com.convx.player.engine.grid.Axis
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.GridSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapEngineTest {

    private val engine = SnapEngine()
    private val grid = GridSpec.Portrait

    // A seek bar: 3..8 cells long, one thick, either way up.
    private val seekBar = PlacementRules(length = 3..8, thickness = 1..1, axes = setOf(Axis.Horizontal, Axis.Vertical))

    // Play/pause: a 1×1 or 2×2 button.
    private val playPause = PlacementRules(length = 1..2, thickness = 1..2, square = true)

    // Artwork: square, 4..8 cells, top 10 rows only.
    private val artwork = PlacementRules(length = 4..8, thickness = 4..8, square = true, region = CellRect(0, 0, 8, 10))

    private fun move(rules: PlacementRules, desired: CellRect, others: List<CellRect> = emptyList(), blocked: List<CellRect> = emptyList()) =
        engine.snapMove(SnapRequest(rules, desired, others, grid, blocked))

    @Test
    fun `drops exactly where asked when the space is free`() {
        val result = move(seekBar, CellRect(1, 12, 6, 1))
        assertEquals(SnapResult.Fit(CellRect(1, 12, 6, 1), emptySet()), result)
    }

    @Test
    fun `nudges one cell when the drop overlaps by one`() {
        val controls = CellRect(0, 13, 8, 2)
        val result = move(seekBar, CellRect(1, 13, 6, 1), others = listOf(controls))
        result as SnapResult.Fit
        assertEquals(setOf(Adjustment.Moved), result.adjustments)
        assertEquals(12, result.rect.row)
    }

    @Test
    fun `shrinks a little to fit a gap one cell too small`() {
        // A 5-cell gap between two buttons on row 14; the bar wants 6.
        val left = CellRect(0, 14, 1, 1)
        val right = CellRect(6, 14, 2, 1)
        val blockedAround = listOf(CellRect(0, 13, 8, 1), CellRect(0, 15, 8, 1))
        val result = move(seekBar, CellRect(1, 14, 6, 1), others = listOf(left, right) + blockedAround)
        result as SnapResult.Fit
        assertEquals(CellRect(1, 14, 5, 1), result.rect)
        assertEquals(setOf(Adjustment.Shrunk), result.adjustments)
    }

    @Test
    fun `turns vertical when dropped on a side rail too thin for horizontal`() {
        // Only the right-most column is free on rows 4..11.
        val taken = listOf(CellRect(0, 0, 7, 16), CellRect(7, 0, 1, 4), CellRect(7, 12, 1, 4))
        // The finger drops the bar's centre on the rail: a 6-wide bar starting at col 4 is centred on col 7.
        val result = move(seekBar, CellRect(4, 7, 6, 1), others = taken)
        result as SnapResult.Fit
        assertEquals(Axis.Vertical, result.rect.axis)
        assertEquals(7, result.rect.col)
        assertTrue(Adjustment.Turned in result.adjustments)
    }

    @Test
    fun `refuses a drop when nothing nearby fits`() {
        val full = listOf(CellRect(0, 0, 8, 16))
        assertEquals(SnapResult.NoFit, move(playPause, CellRect(3, 7, 2, 2), others = full))
    }

    @Test
    fun `never shrinks below the element's minimum`() {
        // Only a 2-cell gap: a seek bar needs at least 3.
        val taken = listOf(CellRect(0, 0, 8, 14), CellRect(0, 15, 8, 1), CellRect(0, 14, 3, 1), CellRect(5, 14, 3, 1))
        assertEquals(SnapResult.NoFit, move(seekBar, CellRect(3, 14, 3, 1), others = taken))
    }

    @Test
    fun `play pause can sit anywhere, including the top corner`() {
        val result = move(playPause, CellRect(0, 0, 2, 2))
        assertEquals(SnapResult.Fit(CellRect(0, 0, 2, 2), emptySet()), result)
    }

    @Test
    fun `stays inside the element's region`() {
        // Artwork may not go below row 10: a drop at row 9 with 6 rows is nudged or shrunk back inside.
        val result = move(artwork, CellRect(1, 5, 6, 6))
        result as SnapResult.Fit
        assertTrue(result.rect.bottom <= 10)
    }

    @Test
    fun `keeps off blocked gesture cells`() {
        val edge = CellRect(7, 0, 1, 16)
        val result = move(seekBar, CellRect(7, 4, 1, 6), blocked = listOf(edge))
        result as SnapResult.Fit
        assertTrue(result.rect.right <= 7)
    }

    @Test
    fun `resize shrinks toward its corner when blocked`() {
        val other = CellRect(5, 12, 3, 1)
        val result = engine.snapResize(SnapRequest(seekBar, CellRect(0, 12, 8, 1), listOf(other), grid))
        assertEquals(SnapResult.Fit(CellRect(0, 12, 5, 1), setOf(Adjustment.Shrunk)), result)
    }

    @Test
    fun `studio movement does not shrink or turn elements`() {
        val taken = listOf(CellRect(0, 0, 7, 16), CellRect(7, 0, 1, 4), CellRect(7, 12, 1, 4))
        assertEquals(SnapResult.NoFit, engine.snapTranslation(SnapRequest(seekBar, CellRect(4, 7, 6, 1), taken, grid)))
    }

    @Test
    fun `studio resize preserves a non square ratio when nearest size is blocked`() {
        val original = CellRect(0, 1, 4, 2)
        val wanted = original.resize(7, 5)
        val taken = listOf(CellRect(6, 1, 2, 5))
        val rules = PlacementRules(2..8, 1..8)
        val result = engine.snapProportionalResize(SnapRequest(rules, wanted, taken, grid), original) as SnapResult.Fit
        assertEquals(CellRect(0, 1, 6, 3), result.rect)
    }

    @Test
    fun `a size from a drag handle is clamped into the element's range`() {
        val result = move(playPause, CellRect(3, 3, 4, 4))
        result as SnapResult.Fit
        assertEquals(2, result.rect.cols)
        assertEquals(2, result.rect.rows)
    }
}
