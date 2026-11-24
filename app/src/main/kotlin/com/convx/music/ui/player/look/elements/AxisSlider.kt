/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp

/**
 * A slider laid along either axis; vertical ones fill from the bottom. [value] is read only while
 * drawing, so a value that changes every frame redraws the bar without recomposing it.
 *
 * @param onScrub called while the finger moves; [onCommit] when it lifts or taps.
 */
@Composable
fun AxisSlider(
    value: () -> Float,
    vertical: Boolean,
    color: Color,
    thickness: Dp,
    label: String,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onScrub: (Float) -> Unit = {},
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val track = color.copy(alpha = 0.22f)

    fun fractionAt(offset: Offset, width: Float, height: Float): Float =
        if (vertical) (1f - offset.y / height).coerceIn(0f, 1f) else (offset.x / width).coerceIn(0f, 1f)

    Canvas(
        modifier
            .fillMaxSize()
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value(), 0f..1f)
                setProgress { target -> onCommit(target.coerceIn(0f, 1f)); true }
            }
            .pointerInput(vertical) {
                detectTapGestures { offset -> onCommit(fractionAt(offset, size.width.toFloat(), size.height.toFloat())) }
            }
            .pointerInput(vertical) {
                detectDragGestures(
                    onDragStart = { offset ->
                        dragging = fractionAt(offset, size.width.toFloat(), size.height.toFloat()).also(onScrub)
                    },
                    onDragEnd = {
                        dragging?.let(onCommit)
                        dragging = null
                    },
                    onDragCancel = { dragging = null },
                    onDrag = { change, _ ->
                        dragging = fractionAt(change.position, size.width.toFloat(), size.height.toFloat()).also(onScrub)
                    },
                )
            },
    ) {
        val shown = dragging ?: value()
        val stroke = thickness.toPx()
        val radius = CornerRadius(stroke / 2f)
        if (vertical) {
            val x = (size.width - stroke) / 2f
            drawRoundRect(track, Offset(x, 0f), Size(stroke, size.height), radius)
            val filled = size.height * shown
            drawRoundRect(color, Offset(x, size.height - filled), Size(stroke, filled), radius)
        } else {
            val y = (size.height - stroke) / 2f
            drawRoundRect(track, Offset(0f, y), Size(size.width, stroke), radius)
            drawRoundRect(color, Offset(0f, y), Size(size.width * shown, stroke), radius)
        }
    }
}
