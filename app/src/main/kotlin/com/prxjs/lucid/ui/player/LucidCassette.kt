/*
 * Cassette cover for the player. The tape is ported from Dot Play (github.com/ansh-logics/Dot-Play,
 * MIT): src/components/now-playing/CassetteTape.tsx and cassette.css. Both reels hold the same
 * tape, so the pack on one side grows as the other shrinks while the song plays; a seek winds the
 * reels fast, and the motor eases in and out when playback starts and stops.
 */
package com.prxjs.lucid.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil3.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// Tape geometry, in % of the cassette's width. Both reels hold the same tape, so r_left² + r_right² stays constant.
private const val HUB_R = 4.6f
private const val FULL_R = 17f

private fun packRadius(share: Float) = sqrt(HUB_R * HUB_R + (FULL_R * FULL_R - HUB_R * HUB_R) * share)

/** Tape runs past the head at a constant speed, so a reel turns faster the less tape it holds (degrees per ms / radius). */
private const val TAPE_SPEED = 1.9f
/** A seek winds the tape: a full song's worth turns a mid-sized reel about 12 times. */
private const val SEEK_WIND = 40000f
private const val MOTOR_EASE_MS = 450f
private const val WIND_EASE_MS = 420f

private val PAPER = Color(241, 233, 214)
private val INK = Color(38, 32, 44)
private val ACCENT = Color(236, 108, 44)
private val HANDWRITING = FontFamily.Cursive

/**
 * A cassette, 100 x 64 in its own units, filling the width it is given. [live] is true only for the
 * song that is playing: the other pages of the cover carousel show an unplayed tape.
 */
@Composable
internal fun LucidCassette(
    artworkUri: String?,
    title: String,
    artist: String,
    live: Boolean,
    isPlaying: Boolean,
    positionMs: () -> Long,
    durationMs: () -> Long,
    modifier: Modifier = Modifier,
) {
    fun progressNow(): Float {
        val d = durationMs()
        return if (d > 0) (positionMs().toFloat() / d).coerceIn(0f, 1f) else 0f
    }

    val wound = remember { mutableFloatStateOf(if (live) progressNow() else 0f) }
    val leftAngle = remember { mutableFloatStateOf(0f) }
    val rightAngle = remember { mutableFloatStateOf(0f) }
    val motor = remember { floatArrayOf(0f) }
    val playing = rememberUpdatedState(isPlaying)

    LaunchedEffect(live) {
        if (!live) {
            wound.floatValue = 0f
            return@LaunchedEffect
        }
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 16f else ((now - last) / 1_000_000f).coerceAtMost(64f)
            last = now
            val target = progressNow()
            val before = wound.floatValue
            val after = if (abs(target - before) < 1e-5f) target else before + (target - before) * (1f - exp(-dt / WIND_EASE_MS))
            wound.floatValue = after

            motor[0] += ((if (playing.value) 1f else 0f) - motor[0]) * min(1f, dt / MOTOR_EASE_MS)
            if (!playing.value && motor[0] < 0.002f) motor[0] = 0f
            // Playing turns the reels at tape speed; any extra change in position (a seek) winds them,
            // backwards for a rewind.
            val wind = (after - before) * SEEK_WIND
            val play = motor[0] * TAPE_SPEED * dt
            leftAngle.floatValue = (leftAngle.floatValue + (play + wind) / packRadius(1f - after)) % 360f
            rightAngle.floatValue = (rightAngle.floatValue + (play + wind) / packRadius(after)) % 360f
        }
    }

    val measurer = rememberTextMeasurer()

    BoxWithConstraints(
        modifier
            .aspectRatio(100f / 64f)
    ) {
        val u = maxWidth / 100f
        val shellShape = RoundedCornerShape(u * 3.2f)

        Box(
            Modifier
                .fillMaxSize()
                .shadow(14.dp, shellShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black),
        )

        // shell, screws, paper label, handwriting
        Canvas(Modifier.fillMaxSize()) {
            val s = size.width / 100f
            drawShell(s)
            drawLabel(s, measurer, title, artist)
        }

        // the cover is the colour band across the label, printed a little faded like old card
        val sat = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.85f) }) }
        Box(
            Modifier
                .offset(u * 5f, u * 17f)
                .size(u * 90f, u * 28f)
                .clip(RoundedCornerShape(bottomStart = u * 1.4f, bottomEnd = u * 1.4f)),
        ) {
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = sat,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // window with the turning reels, the mouth, and a fixed light over the plastic
        Canvas(Modifier.fillMaxSize()) {
            val s = size.width / 100f
            drawBandFinish(s, measurer)
            drawWindow(s, wound.floatValue, leftAngle.floatValue, rightAngle.floatValue)
            drawMouth(s)
            drawSheen(s)
        }
    }
}

private fun DrawScope.drawShell(s: Float) {
    val w = size.width
    val h = 64f * s
    val r = 3.2f * s
    // dark smoked plastic
    drawRoundRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF34333A), 0.55f to Color(0xFF24232A), 1f to Color(0xFF1C1B21),
            startY = 0f, endY = h,
        ),
        size = Size(w, h),
        cornerRadius = CornerRadius(r),
    )
    // faint moulding texture
    var x = 0f
    while (x < w) {
        drawRect(Color.White.copy(alpha = 0.012f), Offset(x, 0f), Size(0.35f * s, h))
        x += 0.7f * s
    }
    // inner top light and bottom shade
    drawRoundRect(
        color = Color.White.copy(alpha = 0.12f),
        topLeft = Offset(0.2f * s, 0.25f * s),
        size = Size(w - 0.4f * s, h * 0.02f),
        cornerRadius = CornerRadius(r),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.6f),
        size = Size(w, h),
        cornerRadius = CornerRadius(r),
        style = Stroke(0.15f * s),
    )
    // Phillips screws, each turned a little differently
    screw(s, 3.3f, 3.3f, 12f)
    screw(s, 96.7f, 3.3f, 47f)
    screw(s, 3.3f, 60.7f, 71f)
    screw(s, 96.7f, 60.7f, 28f)
}

private fun DrawScope.screw(s: Float, cx: Float, cy: Float, turn: Float) {
    val c = Offset(cx * s, cy * s)
    val r = 1.3f * s
    drawCircle(Color.Black.copy(alpha = 0.35f), r + 0.3f * s, c)
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFFD6D6DC), 0.6f to Color(0xFF8A8A92), 1f to Color(0xFF55555C),
            center = Offset(c.x - r * 0.3f, c.y - r * 0.4f), radius = r * 1.4f,
        ),
        radius = r, center = c,
    )
    for (a in listOf(turn, turn + 90f)) {
        val rad = a * PI.toFloat() / 180f
        val dx = cos(rad) * r * 0.85f
        val dy = sin(rad) * r * 0.85f
        drawLine(Color.Black.copy(alpha = 0.7f), Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), strokeWidth = 0.32f * s)
    }
}

private fun DrawScope.drawLabel(s: Float, measurer: androidx.compose.ui.text.TextMeasurer, title: String, artist: String) {
    // paper
    drawRoundRect(PAPER, Offset(5f * s, 4f * s), Size(90f * s, 41f * s), CornerRadius(1.4f * s))
    drawRoundRect(
        color = Color(120, 90, 50).copy(alpha = 0.2f),
        topLeft = Offset(5.6f * s, 4.6f * s),
        size = Size(88.8f * s, 39.8f * s),
        cornerRadius = CornerRadius(1.2f * s),
        style = Stroke(1.2f * s),
    )
    // the band the cover is printed on: blank card until it arrives
    drawRect(Color(226, 214, 190), Offset(5f * s, 17f * s), Size(90f * s, 28f * s))

    // the ruled writing line, the side letter, the title in felt-tip
    drawLine(INK.copy(alpha = 0.28f), Offset(7.4f * s, 11.6f * s), Offset(92.6f * s, 11.6f * s), strokeWidth = 0.18f * s)
    drawText(
        measurer, "A", Offset(7.4f * s, 5.6f * s),
        TextStyle(fontSize = (5f * s).toSp(), fontWeight = FontWeight.ExtraBold, color = ACCENT),
    )
    rotate(-1f, pivot = Offset(12.8f * s, 11.6f * s)) {
        drawText(
            measurer, title, Offset(12.8f * s, 6.0f * s),
            TextStyle(fontFamily = HANDWRITING, fontSize = (4.6f * s).toSp(), fontWeight = FontWeight.Bold, color = INK),
            overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
            size = Size(79.8f * s, 6.4f * s),
        )
    }
    drawText(
        measurer, artist, Offset(14.4f * s, 12.2f * s),
        TextStyle(fontFamily = HANDWRITING, fontSize = (2.8f * s).toSp(), color = INK.copy(alpha = 0.72f)),
        overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
        size = Size(78f * s, 4f * s),
    )
}

/** Printed ink sits on paper: a soft vignette over the cover, and the two small marks. */
private fun DrawScope.drawBandFinish(s: Float, measurer: androidx.compose.ui.text.TextMeasurer) {
    val top = 17f * s
    drawRect(
        brush = Brush.radialGradient(
            0.55f to Color.Transparent, 1f to Color(40, 25, 10).copy(alpha = 0.35f),
            center = Offset(50f * s, top + 14f * s), radius = 50f * s,
        ),
        topLeft = Offset(5f * s, top), size = Size(90f * s, 28f * s),
    )
    drawLine(Color.Black.copy(alpha = 0.25f), Offset(5f * s, top), Offset(95f * s, top), strokeWidth = 0.18f * s)
    mark(s, measurer, "lucid", 7f, false)
    mark(s, measurer, "C60", 93f, true)
}

private fun DrawScope.mark(s: Float, measurer: androidx.compose.ui.text.TextMeasurer, text: String, x: Float, rightAligned: Boolean) {
    val style = TextStyle(fontSize = (2.2f * s).toSp(), fontWeight = FontWeight.Bold, color = PAPER, letterSpacing = 0.04.em)
    val layout = measurer.measure(text, style)
    val w = layout.size.width + 2f * s
    val h = layout.size.height + 0.6f * s
    val left = if (rightAligned) x * s - w else x * s
    val topY = 43.6f * s - h
    drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(left, topY), Size(w, h), CornerRadius(0.6f * s))
    drawText(measurer, text, Offset(left + 1f * s, topY + 0.3f * s), style)
}

private fun DrawScope.drawWindow(s: Float, wound: Float, leftAngle: Float, rightAngle: Float) {
    val wx = 23f * s
    val wy = 21f * s
    val ww = 54f * s
    val wh = 18f * s
    val rr = 1.6f * s
    // the frame around the window
    drawRoundRect(Color(0xFF1D1C22), Offset(wx - 0.5f * s, wy - 0.5f * s), Size(ww + s, wh + s), CornerRadius(rr + 0.5f * s))
    val clip = Path().apply { addRoundRect(RoundRect(wx, wy, wx + ww, wy + wh, CornerRadius(rr))) }
    clipPath(clip) {
        drawRect(
            Brush.radialGradient(0f to Color(0xFF241F1C), 1f to Color(0xFF120F0E), center = Offset(wx + ww / 2, wy + wh / 2), radius = ww * 0.65f),
            Offset(wx, wy), Size(ww, wh),
        )
        val leftC = Offset(wx + 9f * s, wy + 9f * s)
        val rightC = Offset(wx + 45f * s, wy + 9f * s)
        pack(s, leftC, packRadius(1f - wound))
        pack(s, rightC, packRadius(wound))
        hub(s, leftC, leftAngle)
        hub(s, rightC, rightAngle)
        // smoked glass over the reels, with a streak of reflection
        drawRect(
            Brush.linearGradient(
                0.20f to Color.Transparent, 0.26f to Color.White.copy(alpha = 0.10f), 0.34f to Color.Transparent,
                start = Offset(wx, wy), end = Offset(wx + ww * 0.6f, wy + wh * 1.6f),
            ),
            Offset(wx, wy), Size(ww, wh),
        )
        drawRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.07f), 1f to Color.Black.copy(alpha = 0.2f), startY = wy, endY = wy + wh),
            Offset(wx, wy), Size(ww, wh),
        )
    }
    drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(wx, wy), Size(ww, wh), CornerRadius(rr), style = Stroke(0.4f * s))
}

/** Wound tape: brown, with faint rings, at the current pack radius. */
private fun DrawScope.pack(s: Float, c: Offset, radiusUnits: Float) {
    val r = radiusUnits * s
    drawCircle(
        Brush.radialGradient(0.30f to Color(0xFF4A2F1E), 0.70f to Color(0xFF3A2416), 1f to Color(0xFF2E1C12), center = c, radius = r),
        radius = r, center = c,
    )
    var ring = HUB_R * s + 0.6f * s
    while (ring < r) {
        drawCircle(Color(255, 220, 180).copy(alpha = 0.035f), ring, c, style = Stroke(0.25f * s))
        ring += 0.6f * s
    }
    drawCircle(Color.Black.copy(alpha = 0.35f), r, c, style = Stroke(0.2f * s))
}

/** The white plastic hub with its six drive teeth: this is what you see turning. */
private fun DrawScope.hub(s: Float, c: Offset, angle: Float) {
    val r = 4.6f * s
    drawCircle(Color.Black.copy(alpha = 0.5f), r + 0.3f * s, c.copy(y = c.y + 0.3f * s))
    drawCircle(Color(0xFFE4E2DB), r, c)
    drawCircle(Color(0xFFB9B6AD), r - 0.15f * s, c, style = Stroke(0.3f * s))
    drawCircle(Color(0xFFECEBE6), 2.9f * s, c)
    // the spindle hole, dark, with six teeth pointing in
    drawCircle(Color(0xFF14100E), 1.9f * s, c)
    rotate(angle, pivot = c) {
        for (k in 0 until 6) {
            rotate(k * 60f, pivot = c) {
                drawRect(Color(0xFFECEBE6), Offset(c.x - 0.5f * s, c.y - 1.9f * s), Size(1.0f * s, 1.1f * s))
            }
        }
        // a mark on the ring so the turning can be seen
        drawCircle(Color(0xFF8E8B83), 0.35f * s, Offset(c.x, c.y - 3.6f * s))
    }
}

private fun DrawScope.drawMouth(s: Float) {
    val top = 48f * s
    val bottom = 64f * s
    val path = Path().apply {
        moveTo((15f + 70f * 0.08f) * s, top)
        lineTo((15f + 70f * 0.92f) * s, top)
        lineTo(85f * s, bottom)
        lineTo(15f * s, bottom)
        close()
    }
    drawPath(path, Brush.verticalGradient(0f to Color(0xFF2B2A31), 1f to Color(0xFF1E1D23), startY = top, endY = bottom))
    // the two drive holes
    for (cx in listOf(26.8f, 73.2f)) {
        val c = Offset(cx * s, 59.4f * s)
        drawCircle(Brush.radialGradient(0.55f to Color(0xFF050506), 0.7f to Color(0xFF2A2930), 1f to Color(0xFF121116), center = c, radius = 2f * s), 2f * s, c)
    }
    // the brown tape running across the head opening
    drawRoundRect(Color(0xFF0B0B0D), Offset(43f * s, 59f * s), Size(14f * s, 5f * s), CornerRadius(0.6f * s))
    drawRect(Color(0xFF5A3A24), Offset(43f * s, 62.1f * s), Size(14f * s, 0.6f * s))
    screw(s, 50f, 60.5f, 58f)
}

private fun DrawScope.drawSheen(s: Float) {
    val h = 64f * s
    drawRoundRect(
        Brush.radialGradient(0f to Color.White.copy(alpha = 0.12f), 1f to Color.Transparent, center = Offset(78f * s, 5f * s), radius = 55f * s),
        size = Size(size.width, h), cornerRadius = CornerRadius(3.2f * s),
    )
    drawRoundRect(
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.04f), 0.4f to Color.Transparent, startY = 0f, endY = h),
        size = Size(size.width, h), cornerRadius = CornerRadius(3.2f * s),
    )
}
