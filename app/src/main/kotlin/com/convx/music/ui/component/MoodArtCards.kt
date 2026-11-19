                    /**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.convx.music.ui.component.shapes.ContinuousRoundedRectangle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * The mood cards: ten tall, softly lit scenes, each one a small looping animation drawn straight
 * onto a Canvas (no bitmaps, no video, no shaders, so it runs on every supported API level).
 *
 * Every scene is a function of one loop phase `t` in 0..1 and only uses whole-number multiples of
 * 2π, so the loop closes seamlessly. The phase is read inside the draw block, which means a running
 * card redraws without recomposing.
 */

/** The ten scenes. A mood is given one by its position, so neighbours never repeat. */
enum class MoodArt(val loopMillis: Int, val blur: Dp = 3.dp) {
    Body(7000, blur = 2.5.dp),
    Breath(9000, blur = 2.dp),
    Count(8000, blur = 2.dp),
    Listen(10000, blur = 0.dp),
    Support(9000),
    Pause(8000, blur = 1.5.dp),
    Layers(9000, blur = 1.dp),
    Gratitude(10000, blur = 0.8.dp),
    Walk(24000, blur = 3.dp),
    Drift(14000, blur = 14.dp),
    ;

    companion object {
        fun forIndex(index: Int): MoodArt = entries[((index % entries.size) + entries.size) % entries.size]
    }
}

object MoodArtDefaults {
    val Width = 190.dp
    val Corner = 22.dp
}

/**
 * One clock for every card on screen. Each visible card keeps it ticking, all of them write the
 * same frame time, and Compose sees a single state change per frame however many cards are up.
 * Cards read it only while drawing, so nothing recomposes.
 */
private object MoodClock {
    val nanos = mutableLongStateOf(0L)
}

/** A loop phase in 0..1 that restarts every [millis], derived from the shared clock. */
@Composable
internal fun rememberLoopPhase(millis: Int): State<Float> {
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frame -> if (frame != MoodClock.nanos.longValue) MoodClock.nanos.longValue = frame }
        }
    }
    return remember(millis) {
        derivedStateOf { ((MoodClock.nanos.longValue / 1_000_000L) % millis).toFloat() / millis }
    }
}

@Composable
fun MoodArtCard(
    title: String,
    subtitle: String,
    meta: String,
    art: MoodArt,
    modifier: Modifier = Modifier.width(MoodArtDefaults.Width),
    shape: Shape = ContinuousRoundedRectangle(MoodArtDefaults.Corner),
    onClick: (() -> Unit)? = null,
) {
    val phase = rememberLoopPhase(art.loopMillis)
    CardFrame(
        modifier = modifier,
        shape = shape,
        background = Brush.verticalGradient(listOf(Color(0xFF1B2A4A), Color(0xFF101A30))),
        rim = Color.White.copy(alpha = 0.10f),
        onClick = onClick,
    ) {
        // The blur softens the art only; the text above it stays sharp. It is a no-op below
        // Android 12, where the layered gradient glows carry the soft look alone.
        Canvas(Modifier.fillMaxSize().blur(art.blur, BlurredEdgeTreatment.Rectangle)) {
            val t = phase.value
            when (art) {
                MoodArt.Body -> drawBody(t)
                MoodArt.Breath -> drawBreath(t)
                MoodArt.Count -> drawCount(t)
                MoodArt.Listen -> drawListen(t)
                MoodArt.Support -> drawSupport(t)
                MoodArt.Pause -> drawPause(t)
                MoodArt.Layers -> drawLayers(t)
                MoodArt.Gratitude -> drawGratitude(t)
                MoodArt.Walk -> drawWalk(t)
                MoodArt.Drift -> drawDrift(t)
            }
        }
        CenteredHeader(title, subtitle)
        CenteredFooter(meta)
    }
}

// ---------------------------------------------------------------------------------------------
// Drawing helpers
// ---------------------------------------------------------------------------------------------

private const val TAU = (2 * PI).toFloat()

/** sin of `k` whole turns of the loop, shifted by [shift] radians. */
private fun wave(t: Float, k: Int = 1, shift: Float = 0f): Float = sin(TAU * k * t + shift)

private fun DrawScope.fillVertical(vararg stops: Pair<Float, Color>) {
    drawRect(Brush.verticalGradient(colorStops = arrayOf(*stops), startY = 0f, endY = size.height))
}

private fun DrawScope.glow(center: Offset, radius: Float, color: Color, alpha: Float) {
    drawCircle(
        brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center = center, radius = radius),
        radius = radius,
        center = center,
    )
}

// ---------------------------------------------------------------------------------------------
// 1. Body: a candle-like flame rising from an orange horizon
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawBody(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(
        0f to Color(0xFFE2363B),
        0.30f to Color(0xFFD04466),
        0.55f to Color(0xFFA9548C),
        1f to Color(0xFF86508A),
    )
    glow(Offset(w / 2, h * 1.0f), w * 0.78f, Color(0xFFF58A2E), 0.98f + 0.02f * wave(t, 2))
    glow(Offset(w / 2, h * 0.86f), w * 0.34f, Color(0xFFFFB060), 0.55f)
    glow(Offset(w / 2, h * 0.60f), w * 0.30f, Color(0xFFFFE0E0), 0.34f + 0.06f * wave(t, 3, 1f))

    val flicker = 1f + 0.07f * wave(t, 3) + 0.04f * wave(t, 5, 1.3f)
    val sway = w * 0.012f * wave(t, 2, 0.6f)
    val bottom = h * 0.78f
    val top = bottom - h * 0.34f * flicker
    val half = w * 0.032f
    val flame = Path().apply {
        moveTo(w / 2 + sway, top)
        cubicTo(w / 2 + half * 1.7f, top + (bottom - top) * 0.32f, w / 2 + half, bottom - h * 0.07f, w / 2, bottom)
        cubicTo(w / 2 - half, bottom - h * 0.07f, w / 2 - half * 1.7f, top + (bottom - top) * 0.32f, w / 2 + sway, top)
        close()
    }
    drawPath(
        flame,
        Brush.verticalGradient(
            listOf(Color.White, Color(0xFFFFE6D0), Color(0xFFFFA860).copy(alpha = 0.55f)),
            startY = top,
            endY = bottom,
        ),
    )
}

// ---------------------------------------------------------------------------------------------
// 2. Breath: ripples that open outward from a gold core
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawBreath(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(0f to Color(0xFF2E4D86), 0.5f to Color(0xFF2A5C8C), 1f to Color(0xFF2C4F86))
    val c = Offset(w / 2, h * 0.52f)
    glow(c, w * 0.8f, Color(0xFFBFE6EE), 0.20f)
    repeat(5) { i ->
        val radius = w * (0.17f + 0.062f * i) + w * 0.012f * wave(t, 1, -i * 0.85f)
        val cream = i % 2 == 0
        drawCircle(
            color = (if (cream) Color(0xFFEBF0D8) else Color(0xFF3FA0B0)).copy(alpha = (0.78f - 0.10f * i).coerceAtLeast(0.2f)),
            radius = radius,
            center = c,
            style = Stroke(width = w * 0.048f),
        )
    }
    // Darker troughs between the bands, and a faint outer ripple.
    repeat(4) { i ->
        drawCircle(Color(0xFF1E4170).copy(alpha = 0.30f), w * (0.2f + 0.062f * i + 0.031f), c, style = Stroke(w * 0.016f))
    }
    drawCircle(Color(0xFF6FB6C4).copy(alpha = 0.10f), w * 0.50f, c, style = Stroke(w * 0.05f))
    // A wave that leaves the core once per loop and fades as it goes.
    drawCircle(Color.White.copy(alpha = 0.28f * (1f - t)), w * (0.2f + 0.3f * t), c, style = Stroke(w * 0.012f))
    val core = w * 0.2f * (1f + 0.04f * wave(t))
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFF8E2A8), Color(0xFFD8C890), Color(0xFF5E9CB8)), center = c, radius = core),
        radius = core,
        center = c,
    )
    drawCircle(Color(0xFFD9ECF7).copy(alpha = 0.55f), core, c, style = Stroke(1.5.dp.toPx()))
    val dot = w * 0.055f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF1A5FC4), Color(0xFF0B3F96)), center = c, radius = dot), dot, c)
}

// ---------------------------------------------------------------------------------------------
// 3. Count: a golden ring breathing around a tall pearl
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawCount(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(0f to Color(0xFF53517A), 0.5f to Color(0xFF675F86), 1f to Color(0xFF4A4A70))
    val c = Offset(w / 2, h * 0.50f)
    val k = 1f + 0.06f * wave(t)
    val r = w * 0.335f * k
    glow(c, r, Color(0xFF3A3A60), 0.55f)
    drawCircle(Color(0xFFF2DDA6).copy(alpha = 0.10f), r, c, style = Stroke(w * 0.20f))
    drawCircle(Color(0xFFF2DDA6).copy(alpha = 0.22f), r, c, style = Stroke(w * 0.12f))
    drawCircle(Color(0xFFF6E4B0).copy(alpha = 0.55f), r, c, style = Stroke(w * 0.06f))
    drawCircle(Color(0xFFFFF4D2).copy(alpha = 0.90f), r, c, style = Stroke(w * 0.022f))

    val ph = h * 0.38f * (1f + 0.06f * wave(t, 1, 1f))
    val pw = w * 0.085f
    glow(c, w * 0.22f, Color(0xFFD8D0FF), 0.35f)
    drawOval(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFEDE8FF).copy(alpha = 0.95f), Color(0xFFB4A8E0).copy(alpha = 0.9f), Color(0xFF7E74B8).copy(alpha = 0.2f)),
            startY = c.y - ph / 2,
            endY = c.y + ph / 2,
        ),
        topLeft = Offset(c.x - pw / 2, c.y - ph / 2),
        size = Size(pw, ph),
    )
}

// ---------------------------------------------------------------------------------------------
// 4. Listen: a calm blue sphere in a haze of grain
// ---------------------------------------------------------------------------------------------

/** Unit-space grain: angle, radius (as a fraction of width), per twinkle group. */
private class Grain(val groups: List<FloatArray>)

private val ListenGrain = Random(7).let { rnd ->
    Grain(
        List(3) {
            FloatArray(700) { i -> if (i % 2 == 0) rnd.nextFloat() * TAU else 0.22f + rnd.nextFloat().let { r -> r * r } * 0.46f }
        },
    )
}

/** Pixel positions for [ListenGrain], rebuilt only when the card width changes. */
private object GrainCache {
    var width = 0f
    var points: List<List<Offset>> = emptyList()
}

private fun grainPoints(c: Offset, w: Float): List<List<Offset>> {
    if (GrainCache.width != w || GrainCache.points.isEmpty()) {
        GrainCache.width = w
        GrainCache.points = ListenGrain.groups.map { g ->
            List(g.size / 2) { i -> Offset(c.x + cos(g[2 * i]) * w * g[2 * i + 1], c.y + sin(g[2 * i]) * w * g[2 * i + 1]) }
        }
    }
    return GrainCache.points
}

private fun DrawScope.drawListen(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(0f to Color(0xFF29477A), 0.5f to Color(0xFF24497C), 1f to Color(0xFF2A5788))
    val c = Offset(w / 2, h * 0.50f)
    val pulse = 1f + 0.05f * wave(t)
    glow(c, w * 0.70f * pulse, Color(0xFF6FC0BE), 0.50f)
    drawCircle(Color(0xFF7FCBC4).copy(alpha = 0.16f), w * 0.36f * pulse, c, style = Stroke(w * 0.14f))
    grainPoints(c, w).forEachIndexed { g, pts ->
        val a = 0.30f + 0.45f * (0.5f + 0.5f * sin(TAU * t + g * 2.1f))
        drawPoints(pts, PointMode.Points, Color(0xFFA8E4D8).copy(alpha = a), 1.3.dp.toPx(), StrokeCap.Round)
    }
    val r = w * 0.225f * (1f + 0.03f * wave(t, 1, 1.6f))
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF4A98D0), Color(0xFF2468A6), Color(0xFF184C86)),
            center = Offset(c.x - r * 0.25f, c.y - r * 0.3f),
            radius = r * 1.5f,
        ),
        r,
        c,
    )
    drawCircle(Color(0xFFBFE6FF).copy(alpha = 0.40f), r, c, style = Stroke(1.5.dp.toPx()))
}

// ---------------------------------------------------------------------------------------------
// 5. Support: a large pale moon holding a small warm sun
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawSupport(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(0f to Color(0xFFC9BBE0), 0.45f to Color(0xFFA59ADA), 0.8f to Color(0xFF8A7EC6), 1f to Color(0xFF7A70B8))
    val big = Offset(w / 2, h * 0.21f + h * 0.008f * wave(t))
    val bigR = w * 0.47f
    drawCircle(
        Brush.verticalGradient(
            listOf(Color(0xFFF2E8D2).copy(alpha = 0.82f), Color(0xFFD8D0EE).copy(alpha = 0.55f), Color(0xFFB0A4E0).copy(alpha = 0.30f)),
            startY = big.y - bigR,
            endY = big.y + bigR,
        ),
        bigR,
        big,
    )
    drawCircle(Color.White.copy(alpha = 0.28f), bigR, big, style = Stroke(1.5.dp.toPx()))

    val small = Offset(w / 2, h * 0.695f + h * 0.022f * wave(t, 1, PI.toFloat()))
    val r = w * 0.19f
    glow(small, w * 0.36f, Color(0xFFFFF59A), 0.38f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFFDB8), Color(0xFFF4E574), Color(0xFFD9CA66)), center = small, radius = r * 1.2f),
        r,
        small,
    )
    drawCircle(Color(0xFFFFFBD0).copy(alpha = 0.55f), r, small, style = Stroke(1.5.dp.toPx()))
    // The shadow where the two touch, tilting a little as the small one floats.
    drawArc(
        color = Color(0xFF4A2E66).copy(alpha = 0.88f),
        startAngle = 205f + 4f * wave(t, 1, 0.5f),
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(small.x - r * 1.04f, small.y - r * 1.04f),
        size = Size(r * 2.08f, r * 2.08f),
        style = Stroke(w * 0.028f, cap = StrokeCap.Round),
    )
}

// ---------------------------------------------------------------------------------------------
// 6. Pause: a drop of ember travelling through a blue disc
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawPause(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(0f to Color(0xFF2F4E84), 1f to Color(0xFF223C72))
    val r = w * 0.245f
    val upper = Offset(w / 2, h * 0.50f)
    val lowerCenter = Offset(w / 2, h * 0.705f)
    drawCircle(
        Brush.verticalGradient(listOf(Color(0xFF2F6CB0), Color(0xFF1B4C94), Color(0xFF163E7E)), startY = upper.y - r, endY = upper.y + r),
        r * (1f + 0.02f * wave(t)),
        upper,
    )
    // The half disc below, its centre slowly darkening and lightening.
    drawArc(
        brush = Brush.verticalGradient(listOf(Color(0xFF3470B8), Color(0xFF2252A0), Color(0xFF162E66)), startY = lowerCenter.y, endY = lowerCenter.y + r),
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(lowerCenter.x - r, lowerCenter.y - r),
        size = Size(r * 2, r * 2),
    )
    glow(Offset(w / 2, lowerCenter.y + r * 0.45f), r * 0.7f, Color(0xFF0E2C60), 0.45f + 0.2f * wave(t, 1, 0.8f))
    // The ember drifts down into the disc and back.
    val ember = Offset(w / 2, upper.y + h * 0.12f * wave(t, 1, -1.2f) - h * 0.02f)
    val ew = w * 0.075f
    val eh = h * 0.14f
    drawOval(
        Brush.verticalGradient(listOf(Color(0xFFEE9A62), Color(0xFFC85E4C)), startY = ember.y - eh / 2, endY = ember.y + eh / 2),
        Offset(ember.x - ew / 2, ember.y - eh / 2),
        Size(ew, eh),
    )
}

// ---------------------------------------------------------------------------------------------
// 7. Layers: a stack of glowing discs that breathe apart and together
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawLayers(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(
        0f to Color(0xFF6C8A4E),
        0.38f to Color(0xFF8A94A8),
        0.52f to Color(0xFF8180BC),
        0.74f to Color(0xFF4C5490),
        1f to Color(0xFF2E3B66),
    )
    val k = 1f + 0.13f * wave(t)
    val rx = w * 0.275f
    val ry = h * 0.058f
    for (i in 4 downTo 0) {
        val cy = h * 0.36f + i * h * 0.082f * k
        val lift = 0.85f + 0.15f * wave(t, 1, -i * 0.7f)
        val a = (0.95f - 0.17f * i) * lift
        val tl = Offset(w / 2 - rx, cy - ry)
        val sz = Size(rx * 2, ry * 2)
        drawOval(Brush.verticalGradient(listOf(Color(0xFF9CF4DC).copy(alpha = a * 0.85f), Color(0xFF4CB8AE).copy(alpha = a * 0.5f)), cy - ry, cy + ry), tl, sz)
        drawOval(Color(0xFFD0FFF0).copy(alpha = a * 0.95f), tl, sz, style = Stroke(1.6.dp.toPx()))
        // The darker well in the middle of each disc.
        drawOval(
            Color(0xFF2A7480).copy(alpha = a * 0.55f),
            Offset(w / 2 - rx * 0.55f, cy - ry * 0.45f),
            Size(rx * 1.1f, ry * 0.9f),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 8. Gratitude: a half sun over a stair of light
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawGratitude(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(0f to Color(0xFF8E8AA2), 0.28f to Color(0xFFD8546A), 0.55f to Color(0xFFF07A38), 1f to Color(0xFFE8782E))
    val rise = h * 0.014f * wave(t)
    val base = h * 0.51f
    val sunC = Offset(w / 2, base - rise)
    val r = w * 0.18f
    glow(sunC, w * 0.55f, Color(0xFFFFC060), 0.45f + 0.1f * wave(t, 1, 0.5f))
    drawArc(
        brush = Brush.verticalGradient(listOf(Color(0xFFFFCB68), Color(0xFFF58A32)), startY = sunC.y - r, endY = sunC.y),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(sunC.x - r, sunC.y - r),
        size = Size(r * 2, r * 2),
    )
    repeat(8) { i ->
        val stepH = h * 0.026f
        val sw = w * (0.36f + 0.055f * i)
        val y = base + 2f + i * (stepH + h * 0.012f)
        val a = (0.92f - 0.09f * i) * (0.85f + 0.15f * wave(t, 1, -i * 0.6f))
        drawRoundRect(
            Color(0xFFFBB058).copy(alpha = a.coerceIn(0f, 1f)),
            Offset(w / 2 - sw / 2, y),
            Size(sw, stepH),
            androidx.compose.ui.geometry.CornerRadius(stepH * 0.3f),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 9. Walk: a slow cream swirl over a dusk landscape
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawWalk(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(0f to Color(0xFF2B6CA0), 0.30f to Color(0xFF6D8FA0), 0.58f to Color(0xFFB88C58), 0.82f to Color(0xFF8A5A40), 1f to Color(0xFF6A3A38))
    val c = Offset(w / 2, h * 0.56f)
    glow(c, w * 0.5f, Color(0xFFF6E2BC), 0.18f)
    val arms = 6
    for (i in 0 until arms) {
        val start = TAU * (i.toFloat() / arms + t)
        val path = Path()
        val steps = 22
        for (s in 0..steps) {
            val u = s / steps.toFloat()
            val radius = w * (0.05f + 0.30f * u)
            val ang = start + u * 1.5f
            val p = Offset(c.x + cos(ang) * radius, c.y + sin(ang) * radius)
            if (s == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, Color(0xFFF6E2BC).copy(alpha = 0.12f), style = Stroke(w * 0.05f, cap = StrokeCap.Round))
        drawPath(path, Color(0xFFFFF0D4).copy(alpha = 0.26f), style = Stroke(w * 0.014f, cap = StrokeCap.Round))
    }
}

// ---------------------------------------------------------------------------------------------
// 10. Drift: slow bands of sea and sky, doing nothing at all
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawDrift(t: Float) {
    val w = size.width
    val h = size.height
    fillVertical(
        0f to Color(0xFF2D9CE0),
        0.28f to Color(0xFF35B4D0),
        0.50f to Color(0xFF8FCDD8),
        0.74f to Color(0xFF6FBED0),
        1f to Color(0xFF3E8BD0),
    )
    fun band(center: Float, height: Float, color: Color, alpha: Float) {
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, color.copy(alpha = alpha), Color.Transparent),
                startY = center - height / 2,
                endY = center + height / 2,
            ),
            Offset(0f, center - height / 2),
            Size(w, height),
        )
    }
    band(h * (0.30f + 0.03f * wave(t, 1, 0f)), h * 0.34f, Color(0xFF1FC8C0), 0.35f)
    band(h * (0.52f + 0.035f * wave(t, 1, 2.1f)), h * 0.40f, Color.White, 0.30f)
    band(h * (0.80f + 0.03f * wave(t, 1, 4.2f)), h * 0.34f, Color(0xFF2E6CD8), 0.40f)
}

/** All ten scenes in a grid. Click the preview's Interactive button to see them move. */
@Preview(name = "All mood scenes", showBackground = true, backgroundColor = 0xFF05080F, widthDp = 420, heightDp = 1180)
@Composable
private fun MoodArtGridPreview() {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MoodArt.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { art -> MoodArtCard(art.name, "Mood", "Tap to explore", art) }
            }
        }
    }
}
