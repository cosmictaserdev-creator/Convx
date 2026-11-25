/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.convx.player.engine.element.ElementCatalog
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.GridSpec
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.FrameSpec
import com.convx.player.engine.layout.Scene
import com.convx.player.engine.look.Placement
import com.convx.player.engine.snap.SnapEngine
import com.convx.player.engine.snap.SnapRequest
import com.convx.player.engine.snap.SnapResult
import kotlin.math.floor
import kotlin.math.hypot

/** A drag in progress: which element, the rect the finger asks for, and where it would land. */
private data class DragPreview(val nodeId: String, val desired: CellRect, val result: SnapResult)

/**
 * Editing on top of the live player: tap selects an element, dragging moves it and resizing
 * changes its span, both through the snap engine, which shows before the finger lifts whether the
 * element lands exactly (green), lands adjusted (amber) or springs back (red).
 */
@Composable
fun BoxScope.StudioEditOverlay(state: StudioEditState, scene: Scene, frame: FrameSpec, accent: Color) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val engine = remember { SnapEngine() }
    val grid = GridSpec.of(scene.orientation)
    val currentScene by rememberUpdatedState(scene)
    var drag by remember { mutableStateOf<DragPreview?>(null) }

    fun cellsOf(nodeId: String): CellRect? = (state.look.placements(scene.orientation)[nodeId] as? Placement.Cell)?.rect

    fun toPx(rect: DpRect): Pair<Offset, Size> = with(density) {
        Offset(rect.left * this.density, rect.top * this.density) to Size(rect.width * this.density, rect.height * this.density)
    }

    fun cellToDp(rect: CellRect) = DpRect(
        frame.safe.left + rect.col * scene.cellWidth,
        frame.safe.top + rect.row * scene.cellHeight,
        rect.cols * scene.cellWidth,
        rect.rows * scene.cellHeight,
    )

    fun cellAt(point: Offset): Pair<Int, Int> {
        val xDp = point.x / density.density - frame.safe.left
        val yDp = point.y / density.density - frame.safe.top
        return floor(xDp / scene.cellWidth).toInt() to floor(yDp / scene.cellHeight).toInt()
    }

    /** The topmost element under [point] that sits on the grid and so can be moved. */
    fun elementAt(point: Offset): String? = currentScene.nodes.asReversed().firstOrNull { node ->
        cellsOf(node.node.id) != null && run {
            val (topLeft, size) = toPx(node.rect)
            point.x in topLeft.x..(topLeft.x + size.width) && point.y in topLeft.y..(topLeft.y + size.height)
        }
    }?.node?.id

    fun preview(nodeId: String, desired: CellRect, resizing: Boolean): DragPreview {
        val rules = ElementCatalog.spec(state.look.nodes.first { it.id == nodeId }.type).rules
        val others = state.look.nodes.filter { it.id != nodeId }.mapNotNull { cellsOf(it.id) }
        val request = SnapRequest(rules, desired, others, grid)
        val result = if (resizing) engine.snapResize(request) else engine.snapMove(request)
        return DragPreview(nodeId, desired, result)
    }

    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(state, scene) {
                detectTapGestures { point -> state.selected = elementAt(point) }
            }
            .pointerInput(state, scene) {
                var nodeId: String? = null
                var resizing = false
                var grabCol = 0
                var grabRow = 0
                var origin = CellRect(0, 0, 1, 1)
                var last: SnapResult? = null
                detectDragGestures(
                    onDragStart = { start ->
                        val selected = state.selected
                        val selectedRect = selected?.let(::cellsOf)
                        val handle = selectedRect?.let { r -> toPx(cellToDp(r)).let { (o, s) -> Offset(o.x + s.width, o.y + s.height) } }
                        resizing = handle != null && hypot(start.x - handle.x, start.y - handle.y) < HANDLE_GRAB_PX * density.density
                        nodeId = if (resizing) selected else elementAt(start)
                        val id = nodeId ?: return@detectDragGestures
                        state.selected = id
                        origin = cellsOf(id) ?: return@detectDragGestures
                        val (col, row) = cellAt(start)
                        grabCol = col - origin.col
                        grabRow = row - origin.row
                        last = null
                    },
                    onDrag = { change, _ ->
                        val id = nodeId ?: return@detectDragGestures
                        val (col, row) = cellAt(change.position)
                        val desired = if (resizing) {
                            origin.resize((col - origin.col + 1).coerceAtLeast(1), (row - origin.row + 1).coerceAtLeast(1))
                        } else {
                            origin.moveTo(col - grabCol, row - grabRow)
                        }
                        val next = preview(id, desired, resizing)
                        if (next.result != last) {
                            if (last != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            last = next.result
                        }
                        drag = next
                    },
                    onDragEnd = {
                        val result = drag?.result
                        val id = nodeId
                        if (id != null && result is SnapResult.Fit && result.rect != origin) {
                            state.place(id, currentScene.orientation, result.rect)
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        } else if (result is SnapResult.NoFit) {
                            haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        }
                        drag = null
                        nodeId = null
                    },
                    onDragCancel = {
                        drag = null
                        nodeId = null
                    },
                )
            },
    ) {
        val active = drag
        if (active != null) {
            val dot = 1.6f * density.density
            for (row in 0 until grid.rows) for (col in 0 until grid.columns) {
                val center = toPx(cellToDp(CellRect(col, row, 1, 1))).let { (o, s) -> Offset(o.x + s.width / 2f, o.y + s.height / 2f) }
                drawCircle(Color.White.copy(alpha = 0.28f), radius = dot, center = center)
            }
            val (rect, tint) = when (val result = active.result) {
                is SnapResult.Fit -> result.rect to (if (result.adjustments.isEmpty()) FitColor else AdjustedColor)
                SnapResult.NoFit -> active.desired to NoFitColor
            }
            val (topLeft, size) = toPx(cellToDp(rect))
            val radius = CornerRadius(12f * density.density)
            drawRoundRect(tint.copy(alpha = 0.22f), topLeft, size, radius)
            drawRoundRect(tint, topLeft, size, radius, style = Stroke(width = 2f * density.density))
        }
        val selectedRect = state.selected?.let(::cellsOf)
        if (selectedRect != null && active == null) {
            val (topLeft, size) = toPx(cellToDp(selectedRect))
            drawRoundRect(accent, topLeft, size, CornerRadius(12f * density.density), style = Stroke(width = 2f * density.density))
            drawCircle(accent, radius = 7f * density.density, center = Offset(topLeft.x + size.width, topLeft.y + size.height))
            drawCircle(Color.White, radius = 4f * density.density, center = Offset(topLeft.x + size.width, topLeft.y + size.height))
        }
    }
}

private val FitColor = Color(0xFF34C759)
private val AdjustedColor = Color(0xFFFFB020)
private val NoFitColor = Color(0xFFFF453A)

// How close to the corner handle, in dp, a drag counts as resizing.
private const val HANDLE_GRAB_PX = 28f
