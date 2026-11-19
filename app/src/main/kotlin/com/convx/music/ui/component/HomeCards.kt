/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.convx.music.ui.component.shapes.ContinuousRoundedRectangle
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI

/*
 * Home's tall 3:4 cards, drawn the way BitChord draws its Top Picks: vector artwork on a
 * Canvas, no bitmaps and no video. The mood cards live in MoodArtCards.kt; here:
 *
 *  - [MixCard]       "Your Mixes": crimson / mint gradient with a soft glyph and the artists in it.
 *  - Glass cards     frosted tiles with one live idea: a progress ring, a training arch or bars.
 *
 * Each card holds only what it shows and what a tap needs. The queue behind it is fetched on
 * tap by the caller, never when the card is built.
 */

/** Width over height, shared by every card so a row of mixed cards lines up. */
private const val CARD_RATIO = 3f / 4f

object HomeCardDefaults {
    val Width = 190.dp
    val TopWidth = 230.dp
    val Corner = 16.dp
    val TopCorner = 22.dp
}

@Composable
internal fun CardFrame(
    modifier: Modifier,
    shape: Shape,
    background: Brush,
    rim: Color,
    onClick: (() -> Unit)?,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .aspectRatio(CARD_RATIO)
            .clip(shape)
            .background(background)
            .border(1.dp, rim, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

// ---------------------------------------------------------------------------------------------
// 1. Mix card
// ---------------------------------------------------------------------------------------------

enum class MixGlyph { HEART, RINGS }

/** Colours and glyph for one kind of mix. */
data class MixStyle(
    val top: Color,
    val bottom: Color,
    val ink: Color,
    val glyphLight: Color,
    val glyphDeep: Color,
    val glyph: MixGlyph,
) {
    companion object {
        val Favorites = MixStyle(
            top = Color(0xFF7A0B3F),
            bottom = Color(0xFF5E0830),
            ink = Color.White,
            glyphLight = Color(0xFFFF7AA8),
            glyphDeep = Color(0xFFFF2F6A),
            glyph = MixGlyph.HEART,
        )
        val Chill = MixStyle(
            top = Color(0xFF5FD1A4),
            bottom = Color(0xFF49B08E),
            ink = Color(0xFF0D3A2D),
            glyphLight = Color(0xFFE9FFB8),
            glyphDeep = Color(0xFF7FE0B4),
            glyph = MixGlyph.RINGS,
        )
    }
}

@Composable
fun MixCard(
    title: String,
    artists: String,
    modifier: Modifier = Modifier.width(HomeCardDefaults.Width),
    style: MixStyle = MixStyle.Favorites,
    label: String = "Mix",
    shape: Shape = ContinuousRoundedRectangle(HomeCardDefaults.Corner),
    onClick: (() -> Unit)? = null,
) {
    CardFrame(
        modifier = modifier,
        shape = shape,
        background = Brush.linearGradient(listOf(style.top, style.bottom)),
        rim = Color.White.copy(alpha = 0.08f),
        onClick = onClick,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            when (style.glyph) {
                MixGlyph.HEART -> drawHeartGlyph(style)
                MixGlyph.RINGS -> drawRingStackGlyph(style)
            }
        }
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)) {
            Text(title, color = style.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, color = style.ink.copy(alpha = 0.45f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            artists,
            color = style.ink.copy(alpha = 0.7f),
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        )
    }
}

private fun DrawScope.drawHeartGlyph(style: MixStyle) {
    val w = size.width
    val h = size.height
    val outer = Path().apply {
        moveTo(w * 0.50f, h * 0.31f)
        cubicTo(w * 0.32f, h * 0.27f, w * 0.27f, h * 0.47f, w * 0.35f, h * 0.60f)
        cubicTo(w * 0.39f, h * 0.67f, w * 0.46f, h * 0.73f, w * 0.50f, h * 0.78f)
        cubicTo(w * 0.54f, h * 0.73f, w * 0.61f, h * 0.67f, w * 0.65f, h * 0.60f)
        cubicTo(w * 0.73f, h * 0.47f, w * 0.68f, h * 0.27f, w * 0.50f, h * 0.31f)
        close()
    }
    val inner = Path().apply {
        moveTo(w * 0.50f, h * 0.43f)
        cubicTo(w * 0.44f, h * 0.44f, w * 0.42f, h * 0.51f, w * 0.45f, h * 0.58f)
        cubicTo(w * 0.47f, h * 0.61f, w * 0.49f, h * 0.64f, w * 0.50f, h * 0.66f)
        cubicTo(w * 0.51f, h * 0.64f, w * 0.53f, h * 0.61f, w * 0.55f, h * 0.58f)
        cubicTo(w * 0.58f, h * 0.51f, w * 0.56f, h * 0.44f, w * 0.50f, h * 0.43f)
        close()
    }
    drawPath(
        outer,
        Brush.linearGradient(listOf(style.glyphLight, style.glyphDeep), Offset(w * 0.3f, h * 0.3f), Offset(w * 0.7f, h * 0.8f)),
    )
    drawPath(inner, style.top.copy(alpha = 0.8f))
}

private fun DrawScope.drawRingStackGlyph(style: MixStyle) {
    val w = size.width
    val h = size.height
    val brush = Brush.verticalGradient(listOf(style.glyphLight, style.glyphDeep), startY = h * 0.35f, endY = h * 0.75f)
    val rx = w * 0.24f
    val ry = h * 0.07f
    val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
    repeat(4) { i ->
        val cy = h * (0.41f + 0.095f * i)
        drawOval(
            brush = brush,
            topLeft = Offset(w / 2 - rx, cy - ry),
            size = Size(rx * 2, ry * 2),
            alpha = 0.92f,
            style = stroke,
        )
    }
}

@Composable
internal fun BoxScope.CenteredHeader(title: String, subtitle: String, subtitleAlpha: Float = 0.72f) {
    Column(
        Modifier.align(Alignment.TopCenter).padding(start = 10.dp, end = 10.dp, top = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = Color.White.copy(alpha = subtitleAlpha), fontSize = 12.5.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun BoxScope.CenteredFooter(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 10.dp, end = 10.dp, bottom = 12.dp),
    )
}

// ---------------------------------------------------------------------------------------------
// 4. Glass top cards
// ---------------------------------------------------------------------------------------------

/** Ring card: [progress] of today's mix played, 0..1, shown as a percentage. */
@Composable
fun GlassProgressCard(
    title: String,
    subtitle: String,
    progress: Float,
    footer: String,
    modifier: Modifier = Modifier.width(HomeCardDefaults.TopWidth),
    top: Color = Color(0xFF1D63A8),
    bottom: Color = Color(0xFF0B2A55),
    ring: Color = Color(0xFFBFE8EE),
    shape: Shape = ContinuousRoundedRectangle(HomeCardDefaults.TopCorner),
    onClick: (() -> Unit)? = null,
) {
    val p = progress.coerceIn(0f, 1f)
    CardFrame(
        modifier = modifier,
        shape = shape,
        background = Brush.radialGradient(
            0f to top,
            0.45f to Color(0xFF12407A),
            1f to bottom,
            center = Offset(0f, 0f),
            radius = 700f,
        ),
        rim = Color.White.copy(alpha = 0.18f),
        onClick = onClick,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val radius = w * 0.58f
            val c = Offset(w / 2f, h * 0.96f)
            val stroke = Stroke(width = w * 0.16f)
            val arcTopLeft = Offset(c.x - radius, c.y - radius)
            val arcSize = Size(radius * 2, radius * 2)
            drawArc(Color.White.copy(alpha = 0.10f), 180f, 180f, false, arcTopLeft, arcSize, style = stroke)
            drawArc(ring.copy(alpha = 0.85f), 180f, 180f * p, false, arcTopLeft, arcSize, style = stroke)
        }
        TopLeftTitle(title, subtitle)
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text("${(p * 100).toInt()}", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Light)
            Text("%", color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp, modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
        }
        FooterCaps(footer)
    }
}

/**
 * Workout card from the glass set: seven pill bars on a frosted blue tile with an ember
 * glow in the corner. A bright pill travels along the row, so the whole thing reads as a
 * slow level meter.
 */
@Composable
fun GlassBarsCard(
    title: String,
    subtitle: String,
    footer: String,
    modifier: Modifier = Modifier.width(HomeCardDefaults.TopWidth),
    shape: Shape = ContinuousRoundedRectangle(HomeCardDefaults.TopCorner),
    onClick: (() -> Unit)? = null,
) {
    val phase = rememberLoopPhase(7000)
    val heights = floatArrayOf(0.62f, 0.78f, 0.70f, 0.86f, 1.00f, 0.80f, 0.66f)
    CardFrame(
        modifier = modifier,
        shape = shape,
        background = Brush.verticalGradient(listOf(Color(0xFF6F8FA0), Color(0xFF3F7FA6), Color(0xFF2F6C9A))),
        rim = Color.White.copy(alpha = 0.34f),
        onClick = onClick,
    ) {
        Canvas(Modifier.fillMaxSize().blur(1.5.dp, BlurredEdgeTreatment.Rectangle)) {
            val t = phase.value
            val w = size.width
            val h = size.height
            drawRect(Brush.verticalGradient(listOf(Color(0xFF7A8F96), Color(0xFF4A86AA), Color(0xFF2E6C9C))))
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFE2803A).copy(alpha = 0.75f), Color.Transparent),
                    center = Offset(w * 0.2f, h * 0.04f),
                    radius = w * 0.75f,
                ),
                radius = w * 0.75f,
                center = Offset(w * 0.2f, h * 0.04f),
            )
            val n = heights.size
            val left = 16.dp.toPx()
            val gap = 5.dp.toPx()
            val bottom = h - 36.dp.toPx()
            val maxH = h * 0.42f
            val barW = (w - left * 2 - gap * (n - 1)) / n
            for (i in 0 until n) {
                // 1 when the travelling highlight is on this bar, 0 well away from it.
                val focus = (0.5f + 0.5f * cos(2f * PI.toFloat() * (t - i / n.toFloat()))).let { it * it * it * it }
                val bh = maxH * heights[i] * (0.9f + 0.1f * focus)
                val top = bottom - bh
                val tint = lerp(Color(0xFFB6CCDA).copy(alpha = 0.55f), Color.White, focus)
                val bodyTint = if (i == 2) lerp(Color(0xFF2F6CD8), Color.White, focus) else tint
                drawOval(
                    brush = Brush.verticalGradient(listOf(bodyTint, bodyTint.copy(alpha = bodyTint.alpha * 0.55f)), startY = top, endY = bottom),
                    topLeft = Offset(left + i * (barW + gap), top),
                    size = Size(barW, bh),
                )
            }
        }
        TopLeftTitle(title, subtitle)
        FooterCaps(footer)
    }
}

/**
 * Training card from the glass set: a big light number, a pink tile and an arch of milky
 * light that draws itself over a red glow, then lets go and draws again.
 */
@Composable
fun GlassTrainingCard(
    value: String,
    unit: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier.width(HomeCardDefaults.TopWidth),
    shape: Shape = ContinuousRoundedRectangle(HomeCardDefaults.TopCorner),
    onClick: (() -> Unit)? = null,
) {
    val phase = rememberLoopPhase(8000)
    CardFrame(
        modifier = modifier,
        shape = shape,
        background = Brush.verticalGradient(listOf(Color(0xFFF25FC2), Color(0xFFEE62C0))),
        rim = Color.White.copy(alpha = 0.30f),
        onClick = onClick,
    ) {
        Canvas(Modifier.fillMaxSize().blur(4.dp, BlurredEdgeTreatment.Rectangle)) {
            val t = phase.value
            val w = size.width
            val h = size.height
            drawRect(Brush.verticalGradient(listOf(Color(0xFFF560C4), Color(0xFFEE62C0), Color(0xFFE0507E))))
            val glowC = Offset(w * 0.5f, h * 1.0f)
            val breathe = 1f + 0.08f * sin(2f * PI.toFloat() * t)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFB00A0A), Color(0xFFD02A3A).copy(alpha = 0.5f), Color.Transparent),
                    center = glowC,
                    radius = w * 0.48f * breathe,
                ),
                radius = w * 0.48f * breathe,
                center = glowC,
            )
            val arch = Path().apply {
                moveTo(w * 0.12f, h * 0.97f)
                cubicTo(w * 0.28f, h * 0.60f, w * 0.40f, h * 0.30f, w * 0.60f, h * 0.30f)
                cubicTo(w * 0.74f, h * 0.30f, w * 0.74f, h * 0.42f, w * 0.69f, h * 0.60f)
            }
            val measure = PathMeasure().apply { setPath(arch, false) }
            // Draws on over the first part of the loop, holds, then fades back out.
            val draw = (0.62f + 0.38f * (0.5f - 0.5f * cos(2f * PI.toFloat() * t)))
            val shown = Path().also { measure.getSegment(0f, measure.length * draw, it, true) }
            drawPath(shown, Color.White.copy(alpha = 0.20f), style = Stroke(w * 0.20f, cap = StrokeCap.Round))
            drawPath(shown, Color.White.copy(alpha = 0.46f), style = Stroke(w * 0.13f, cap = StrokeCap.Round))
        }
        Column(Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 14.dp, end = 18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.ExtraLight, maxLines = 1)
                Text(unit, color = Color.White.copy(alpha = 0.45f), fontSize = 22.sp, fontWeight = FontWeight.ExtraLight, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp), maxLines = 1)
            }
            Text(title, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.45f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BoxScope.TopLeftTitle(title: String, subtitle: String) {
    Column(Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 18.dp, end = 18.dp)) {
        Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = Color.White.copy(alpha = 0.45f), fontSize = 17.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BoxScope.FooterCaps(text: String) {
    Text(
        text.uppercase(),
        color = Color.White.copy(alpha = 0.65f),
        fontSize = 11.sp,
        letterSpacing = 0.5.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
    )
}

private const val PREVIEW_BG = 0xFF05080F

@Preview(name = "Mix cards", showBackground = true, backgroundColor = PREVIEW_BG)
@Composable
private fun MixCardsPreview() {
    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        MixCard("Favorites", "Kakeru, tofubeats, Vaundy, Ado…", style = MixStyle.Favorites)
        MixCard("Chill", "Joji, Daniel Caesar, Mac Miller…", style = MixStyle.Chill)
    }
}

@Preview(name = "Glass cards", showBackground = true, backgroundColor = PREVIEW_BG)
@Composable
private fun GlassCardsPreview() {
    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassProgressCard("daily", "mix", 0.68f, "1h 52m left")
        GlassBarsCard("daily", "workout", "28 new songs")
        GlassTrainingCard("28", "/135", "training", "sessions per year")
    }
}
