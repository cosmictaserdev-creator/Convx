/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.convx.music.R
import com.convx.music.extensions.togglePlayPause
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.player.V2Tones
import com.convx.music.ui.player.look.ElementContext
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// The gauge sweeps 240 degrees, open at the bottom, like an instrument dial.
private const val GaugeStart = 150f
private const val GaugeSweep = 240f

/**
 * A dial seek: the played part fills the arc and a needle points at the playhead. Dragging round
 * the dial or tapping on it seeks there.
 */
@Composable
internal fun GaugeSeek(fraction: () -> Float, color: Color, track: Color, label: String, onSeek: (Float) -> Unit) {
    val dragged = remember { mutableFloatStateOf(-1f) }
    fun fractionAt(point: Offset, size: Size): Float {
        val c = Offset(size.width / 2f, size.height / 2f)
        var angle = Math.toDegrees(atan2((point.y - c.y).toDouble(), (point.x - c.x).toDouble())).toFloat()
        angle = ((angle - GaugeStart) % 360f + 360f) % 360f
        return (angle / GaugeSweep).coerceIn(0f, 1f)
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectTapGestures { onSeek(fractionAt(it, Size(size.width.toFloat(), size.height.toFloat()))) }
            }
            .pointerInput(Unit) {
                val box = { Size(size.width.toFloat(), size.height.toFloat()) }
                detectDragGestures(
                    onDragStart = { dragged.floatValue = fractionAt(it, box()) },
                    onDrag = { change, _ -> dragged.floatValue = fractionAt(change.position, box()) },
                    onDragEnd = { onSeek(dragged.floatValue); dragged.floatValue = -1f },
                    onDragCancel = { dragged.floatValue = -1f },
                )
            },
    ) {
        val shown = if (dragged.floatValue >= 0f) dragged.floatValue else fraction().coerceIn(0f, 1f)
        val stroke = min(size.width, size.height) * 0.07f
        val radius = min(size.width, size.height) / 2f - stroke
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arc = Size(radius * 2f, radius * 2f)
        drawArc(track, GaugeStart, GaugeSweep, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(color, GaugeStart, GaugeSweep * shown, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        for (i in 0..24) {
            val a = ((GaugeStart + GaugeSweep * i / 24f) * PI / 180f).toFloat()
            val inner = radius - stroke * (if (i % 4 == 0) 2.4f else 1.6f)
            val outer = radius - stroke * 1.0f
            drawLine(
                track,
                Offset(center.x + cos(a) * inner, center.y + sin(a) * inner),
                Offset(center.x + cos(a) * outer, center.y + sin(a) * outer),
                strokeWidth = stroke * 0.22f,
            )
        }
        rotate(GaugeStart + GaugeSweep * shown, center) {
            drawLine(color, center, Offset(center.x + radius * 0.78f, center.y), strokeWidth = stroke * 0.5f, cap = StrokeCap.Round)
        }
        drawCircle(color, radius = stroke * 0.9f, center = center)
    }
}

/**
 * A seek bar of pixel columns, like a contour line, with chapter ticks: the played columns light
 * up. Tapping or dragging seeks.
 */
@Composable
internal fun PixelSeek(fraction: () -> Float, seed: Int, color: Color, track: Color, label: String, onSeek: (Float) -> Unit) {
    val heights = remember(seed) {
        val random = java.util.Random(seed.toLong())
        FloatArray(PixelColumns) { 0.25f + 0.75f * (0.5f + 0.5f * sin(it / 3.1f + random.nextFloat())) * random.nextFloat().coerceAtLeast(0.4f) }
    }
    val dragged = remember { mutableFloatStateOf(-1f) }
    Canvas(
        Modifier
            .fillMaxSize()
            .semantics { contentDescription = label }
            .pointerInput(Unit) { detectTapGestures { onSeek((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragged.floatValue = (it.x / size.width).coerceIn(0f, 1f) },
                    onDrag = { change, _ -> dragged.floatValue = (change.position.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { onSeek(dragged.floatValue); dragged.floatValue = -1f },
                    onDragCancel = { dragged.floatValue = -1f },
                )
            },
    ) {
        val shown = if (dragged.floatValue >= 0f) dragged.floatValue else fraction().coerceIn(0f, 1f)
        val column = size.width / PixelColumns
        val cell = column * 0.72f
        val rows = (size.height / column).toInt().coerceAtLeast(1)
        for (i in 0 until PixelColumns) {
            val lit = (i + 0.5f) / PixelColumns <= shown
            val filled = (heights[i] * rows).toInt().coerceIn(1, rows)
            for (r in 0 until filled) {
                drawRect(
                    if (lit) color else track,
                    topLeft = Offset(i * column, size.height - (r + 1) * column),
                    size = Size(cell, cell),
                )
            }
        }
        ChapterMarks.forEach { at ->
            drawLine(color, Offset(size.width * at, 0f), Offset(size.width * at, size.height), strokeWidth = 1.dp.toPx())
        }
    }
}

private const val PixelColumns = 40
private val ChapterMarks = listOf(0.3f, 0.69f)

/** Two tape reels: the supply reel empties and the take-up one fills as the song plays, both turning while it plays. */
@Composable
internal fun ReelsCover(fraction: () -> Float, angle: State<Float>?, ink: Color, tape: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val r = min(size.width / 4.4f, size.height / 2.2f)
        val left = Offset(size.width / 2f - r * 1.15f, size.height / 2f)
        val right = Offset(size.width / 2f + r * 1.15f, size.height / 2f)
        val p = fraction().coerceIn(0f, 1f)
        val turn = angle?.value ?: 0f
        drawLine(tape, Offset(left.x, left.y + r), Offset(right.x, right.y + r), strokeWidth = r * 0.06f)
        listOf(left to (1f - p), right to p).forEach { (c, full) ->
            drawCircle(tape, radius = r * (0.42f + 0.5f * full), center = c)
            drawCircle(ink, radius = r, center = c, style = Stroke(r * 0.05f))
            rotate(turn * 3f, c) {
                for (k in 0 until 3) {
                    val a = (k * 120f) * PI.toFloat() / 180f
                    drawLine(ink, c, Offset(c.x + cos(a) * r * 0.36f, c.y + sin(a) * r * 0.36f), strokeWidth = r * 0.08f, cap = StrokeCap.Round)
                }
            }
            drawCircle(ink, radius = r * 0.12f, center = c)
        }
    }
}

/** A sculpted shell: two scoops cut out of the right edge, the shape of the cutout study's case. */
internal val CutoutShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(0f, h * .10f)
    quadraticTo(0f, 0f, w * .10f, 0f)
    lineTo(w * .39f, 0f)
    cubicTo(w * .50f, 0f, w * .51f, h * .16f, w * .65f, h * .16f)
    lineTo(w * .90f, h * .16f)
    quadraticTo(w, h * .16f, w, h * .26f)
    lineTo(w, h * .65f)
    quadraticTo(w, h * .74f, w * .91f, h * .74f)
    lineTo(w * .72f, h * .74f)
    cubicTo(w * .56f, h * .74f, w * .56f, h * .87f, w * .72f, h * .87f)
    lineTo(w * .90f, h * .87f)
    quadraticTo(w, h * .87f, w, h * .95f)
    quadraticTo(w, h, w * .90f, h)
    lineTo(w * .10f, h)
    quadraticTo(0f, h, 0f, h * .91f)
    close()
}

/**
 * A round remote: play and pause in the middle, previous and next on the sides, back and
 * forward ten seconds above and below. Every key keeps a 48 dp touch area.
 */
@Composable
internal fun RemoteWheel(context: ElementContext, tones: V2Tones, nodeId: String) {
    val playing by context.connection.isPlaying.collectAsStateWithLifecycle()
    val origin = ActionOrigin(nodeId)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().aspectRatio(1f, matchHeightConstraintsFirst = true).clip(CircleShape).background(tones.surface)) {
            WheelKey(R.drawable.skip_previous, R.string.previous, Alignment.CenterStart, tones) { context.actions.dispatch(ActionIds.PREVIOUS, origin) }
            WheelKey(R.drawable.skip_next, R.string.next, Alignment.CenterEnd, tones) { context.actions.dispatch(ActionIds.NEXT, origin) }
            WheelKey(R.drawable.replay, R.string.action_seek_back_10, Alignment.TopCenter, tones) { context.actions.dispatch(ActionIds.SEEK_BACK_10, origin) }
            WheelKey(R.drawable.fast_forward, R.string.action_seek_forward_10, Alignment.BottomCenter, tones) { context.actions.dispatch(ActionIds.SEEK_FORWARD_10, origin) }
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(tones.primary)
                    .clickable { context.connection.player.togglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (playing) R.drawable.pause else R.drawable.play),
                    contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
                    tint = tones.surface.copy(alpha = 1f),
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.WheelKey(icon: Int, label: Int, alignment: Alignment, tones: V2Tones, onClick: () -> Unit) {
    Box(
        Modifier.align(alignment).size(56.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label), tint = tones.primary, modifier = Modifier.size(24.dp))
    }
}
