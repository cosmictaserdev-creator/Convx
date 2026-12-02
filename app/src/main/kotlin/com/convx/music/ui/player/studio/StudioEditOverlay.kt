/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.unit.dp
import com.convx.music.ui.utils.Motion
import com.convx.player.engine.element.ElementCatalog
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.GridSpec
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.FrameSpec
import com.convx.player.engine.layout.Scene
import com.convx.player.engine.snap.SnapEngine
import com.convx.player.engine.snap.SnapRequest
import com.convx.player.engine.snap.SnapResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class EditDrag(val nodeId: String, val resizing: Boolean, val cells: CellRect, val rect: DpRect)

@Composable
fun BoxScope.StudioEditOverlay(
    state: StudioEditState,
    scene: Scene,
    frame: FrameSpec,
    accent: Color,
    reducedMotion: Boolean,
    layoutEditable: Boolean = true,
    onInspect: (String, Offset) -> Unit,
) {
    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val engine = remember { SnapEngine() }
    val currentScene by rememberUpdatedState(scene)
    val inspect by rememberUpdatedState(onInspect)
    var result by remember { mutableStateOf<SnapResult?>(null) }
    var settle by remember { mutableStateOf<Job?>(null) }
    val grid = GridSpec.of(scene.orientation)

    fun cellRect(cells: CellRect, scene: Scene): DpRect {
        val column = if (frame.rtl) grid.columns - cells.right else cells.col
        return DpRect(
            frame.safe.left + column * scene.cellWidth,
            frame.safe.top + cells.row * scene.cellHeight,
            cells.cols * scene.cellWidth,
            cells.rows * scene.cellHeight,
        )
    }

    fun DpRect.contains(point: Offset): Boolean =
        point.x in left..right && point.y in top..bottom

    fun finish(drag: EditDrag, fit: SnapResult.Fit?) {
        val from = state.editPlacement?.second ?: drag.rect
        val to = fit?.let { cellRect(it.rect, currentScene) } ?: drag.rect
        if (fit != null) state.place(drag.nodeId, currentScene.orientation, fit.rect)
        result = null
        settle = scope.launch {
            if (from != to) {
                animate(0f, 1f, animationSpec = Motion.gate(reducedMotion, Motion.select())) { value, _ ->
                    state.editPlacement = drag.nodeId to from.interpolate(to, value)
                }
            }
            withFrameNanos { }
            state.editPlacement = null
        }
    }

    DisposableEffect(state, frame) {
        onDispose {
            settle?.cancel()
            state.editPlacement = null
        }
    }

    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(state, frame) {
                detectTapGestures { position ->
                    val point = position / density
                    val selected = currentScene.nodes.lastOrNull {
                        it.node.type != com.convx.player.engine.look.ElementTypes.BACKGROUND && it.rect.contains(point)
                    }
                    state.selected = selected?.node?.id
                    if (selected != null) {
                        inspect(selected.node.id, Offset(selected.rect.centerX / frame.width, selected.rect.centerY / frame.height))
                    }
                }
            }
            .pointerInput(state, frame, reducedMotion, layoutEditable) {
                if (!layoutEditable) return@pointerInput
                var drag: EditDrag? = null
                var delta = Offset.Zero
                var target: SnapResult? = null
                detectDragGestures(
                    onDragStart = { start ->
                        settle?.cancel()
                        val layout = currentScene
                        val point = start / density
                        val selected = layout.nodes.firstOrNull { it.node.id == state.selected }
                        val selectedRect = selected?.let {
                            state.editPlacement?.takeIf { placement -> placement.first == it.node.id }?.second ?: it.rect
                        }
                        val handle = selectedRect?.let { Offset(if (frame.rtl) it.left else it.right, it.bottom) }
                        val resizing = handle != null && (handle - point).getDistance() < 20f &&
                            selected?.let { state.cells(it.node.id, layout.orientation) } != null
                        val node = if (resizing) selected else layout.nodes.lastOrNull {
                            state.cells(it.node.id, layout.orientation) != null &&
                                (state.editPlacement?.takeIf { placement -> placement.first == it.node.id }?.second ?: it.rect).contains(point)
                        }
                        val cells = node?.let { state.cells(it.node.id, layout.orientation) }
                        val previous = state.editPlacement
                        state.editPlacement = null
                        if (node != null && cells != null) {
                            state.selected = node.node.id
                            drag = EditDrag(node.node.id, resizing, cells, previous?.takeIf { it.first == node.node.id }?.second ?: node.rect)
                            delta = Offset.Zero
                            target = null
                        }
                    },
                    onDrag = { change, amount ->
                        val active = drag ?: return@detectDragGestures
                        change.consume()
                        val layout = currentScene
                        val node = state.node(active.nodeId) ?: return@detectDragGestures
                        val others = state.look.nodes.filter { it.id != active.nodeId }.mapNotNull { state.cells(it.id, layout.orientation) }
                        val rules = ElementCatalog.specFor(node).rules
                        delta += amount / density
                        val direction = if (frame.rtl) -1f else 1f
                        val raw = if (active.resizing) {
                            val rect = active.rect
                            val scale = (1f + (delta.x * direction * rect.width + delta.y * rect.height) /
                                (rect.width * rect.width + rect.height * rect.height)).coerceIn(0.25f, 2.5f)
                            val width = rect.width * scale
                            DpRect(if (frame.rtl) rect.right - width else rect.left, rect.top, width, rect.height * scale)
                        } else {
                            active.rect.copy(left = active.rect.left + delta.x, top = active.rect.top + delta.y)
                        }
                        state.editPlacement = active.nodeId to raw
                        val desired = if (active.resizing) {
                            active.cells.resize(
                                (raw.width / layout.cellWidth).roundToInt().coerceAtLeast(1),
                                (raw.height / layout.cellHeight).roundToInt().coerceAtLeast(1),
                            )
                        } else {
                            val x = if (frame.rtl) frame.width - frame.safe.right - raw.right else raw.left - frame.safe.left
                            active.cells.moveTo(
                                (x / layout.cellWidth).roundToInt(),
                                ((raw.top - frame.safe.top) / layout.cellHeight).roundToInt(),
                            )
                        }
                        val request = SnapRequest(rules, desired, others, grid)
                        val next = if (active.resizing) engine.snapProportionalResize(request, active.cells) else engine.snapTranslation(request)
                        if (target != null && target != next) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        target = next
                        result = next
                    },
                    onDragEnd = {
                        val active = drag
                        if (active != null) {
                            val fit = target as? SnapResult.Fit
                            if (target == SnapResult.NoFit) haptics.performHapticFeedback(HapticFeedbackType.Reject)
                            finish(active, fit)
                        }
                        drag = null
                    },
                    onDragCancel = {
                        drag?.let { finish(it, null) }
                        drag = null
                    },
                )
            },
    ) {
        val presentation = state.editPlacement
        val candidate = result
        if (candidate == null) {
            scene.nodes.filter {
                it.node.id != state.selected && it.node.type != com.convx.player.engine.look.ElementTypes.BACKGROUND
            }.forEach { node ->
                val rect = node.rect
                drawRoundRect(
                    Color.White.copy(alpha = 0.24f), Offset(rect.left, rect.top) * density,
                    Size(rect.width * density, rect.height * density), CornerRadius(12.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            }
        }
        if (candidate != null && presentation != null) {
            val raw = presentation.second
            val destination = (candidate as? SnapResult.Fit)?.let { cellRect(it.rect, currentScene) }
            val marker = destination ?: raw
            val tint = when (candidate) {
                is SnapResult.Fit -> if (candidate.adjustments.isEmpty()) Color(0xFF34C759) else Color(0xFFFFB020)
                SnapResult.NoFit -> Color(0xFFFF453A)
            }
            drawRoundRect(tint.copy(alpha = 0.7f), Offset(marker.left, marker.top) * density,
                Size(marker.width * density, marker.height * density), CornerRadius(8.dp.toPx()), style = Stroke(1.dp.toPx()))
            val siblings = scene.nodes.filter { it.node.id != presentation.first && state.cells(it.node.id, scene.orientation) != null }
            val columns = siblings.flatMap { listOf(it.rect.left, it.rect.centerX, it.rect.right) } +
                listOf(frame.safe.left, frame.width / 2f, frame.width - frame.safe.right)
            val rows = siblings.flatMap { listOf(it.rect.top, it.rect.centerY, it.rect.bottom) } +
                listOf(frame.safe.top, frame.height / 2f, frame.height - frame.safe.bottom)
            if (destination != null) {
                columns.distinct().filter { x -> listOf(marker.left, marker.centerX, marker.right).any { abs(x - it) < 0.5f } }
                    .forEach { x -> drawLine(accent, Offset(x * density, 0f), Offset(x * density, size.height), 1.dp.toPx()) }
                rows.distinct().filter { y -> listOf(marker.top, marker.centerY, marker.bottom).any { abs(y - it) < 0.5f } }
                    .forEach { y -> drawLine(accent, Offset(0f, y * density), Offset(size.width, y * density), 1.dp.toPx()) }
            }
        }
        val selection = scene.nodes.firstOrNull { it.node.id == state.selected }
        if (selection != null && candidate == null) {
            val rect = presentation?.takeIf { it.first == selection.node.id }?.second ?: selection.rect
            drawRoundRect(accent, Offset(rect.left, rect.top) * density,
                Size(rect.width * density, rect.height * density), CornerRadius(8.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            if (state.cells(selection.node.id, scene.orientation) != null) {
                val handle = Offset(if (frame.rtl) rect.left else rect.right, rect.bottom) * density
                drawCircle(accent, 7.dp.toPx(), handle)
                drawCircle(Color.White, 3.dp.toPx(), handle)
            }
        }
    }
}

private fun DpRect.interpolate(to: DpRect, t: Float) = DpRect(
    left + (to.left - left) * t, top + (to.top - top) * t,
    width + (to.width - width) * t, height + (to.height - height) * t,
)
