/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.component

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prxjs.lucid.R
import com.prxjs.lucid.ui.ios.compat.Text
import com.prxjs.lucid.ui.theme.LucidFontFamily
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val TOTAL_MS = 3400f
private const val FADE_START = 2800f
private const val MAX_STEP_MS = 90f
/** A frame this short or shorter means the first heavy frames of a cold start are over. */
private const val SETTLED_FRAME_MS = 40f
/** The clock never waits longer than this for the app to settle. */
private const val MAX_SETTLE_MS = 700f
private val TICKS_MS = floatArrayOf(620f, 1000f)
private const val WORD = "LUCID"
private val Cream = Color(0xFFF2EADF)

private fun lucidPhase(t: Float, start: Float, end: Float) = ((t - start) / (end - start)).coerceIn(0f, 1f)
private fun lucidOutCubic(x: Float) = 1f - (1f - x).pow(3)
private fun lucidInOutCubic(x: Float) = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
private fun lucidOutBack(x: Float): Float {
    val c1 = 1.4f
    val c3 = c1 + 1f
    return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
}

/**
 * Cold-start intro: the record spins in out of the dark and lands, a star catches the light on its
 * edge, the record lifts and shrinks while the name rises letter by letter, a glint sweeps across
 * the word, and the whole thing dissolves onto the live app. One clock drives every layer and it
 * advances per frame (capped), so a startup stall pauses it rather than skipping it.
 */
@Composable
fun LucidIntro(onFinished: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val reducedMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            var last = withFrameNanos { it }
            // On a cold start the app composes behind the intro and its first frames are long. The clock waits
            // for them (up to MAX_SETTLE_MS), then follows real time, so the intro runs at the speed it has
            // when the app is already open instead of crawling through the stalls.
            val began = last
            while (true) {
                val now = withFrameNanos { it }
                val settled = (now - last) / 1e6f <= SETTLED_FRAME_MS
                last = now
                if (settled || (now - began) / 1e6f > MAX_SETTLE_MS) break
            }
            while (clock.floatValue < TOTAL_MS) {
                val now = withFrameNanos { it }
                val before = clock.floatValue
                val after = (before + ((now - last) / 1e6f).coerceAtMost(MAX_STEP_MS)).coerceAtMost(TOTAL_MS)
                last = now
                clock.floatValue = after
                if (TICKS_MS.any { it > before && it <= after }) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
        }
        onFinished()
    }
    if (reducedMotion) return

    val disc = ImageBitmap.imageResource(R.drawable.lucid_disc)
    val star = remember { Path() }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - lucidOutCubic(lucidPhase(clock.floatValue, FADE_START, TOTAL_MS)) }
            .background(Color.Black)
            // Swallow touches until the app is revealed.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    ) {
        val screenHeight = maxHeight
        val fullDp = minOf(maxWidth, maxHeight) * 0.58f
        val heightPx = constraints.maxHeight.toFloat()

        // Soft glow under the record while it is on stage.
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.floatValue
            val land = lucidOutBack(lucidPhase(t, 0f, 750f))
            val lift = lucidInOutCubic(lucidPhase(t, 950f, 1700f))
            val fade = lucidPhase(t, 0f, 260f)
            val full = min(size.width, size.height) * 0.58f
            val r = full * land * (1f - 0.4f * lift) / 2f
            if (r > 1f) {
                val c = Offset(size.width / 2f, size.height * (0.5f - 0.1f * lift))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Cream.copy(alpha = 0.10f * fade), Color.Transparent),
                        center = c,
                        radius = r * 1.9f,
                    ),
                    radius = r * 1.9f,
                    center = c,
                )
            }
        }

        // The record is a GPU layer: spinning and scaling it costs no redraw.
        Image(
            bitmap = disc,
            contentDescription = null,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier
                .align(Alignment.Center)
                .size(fullDp)
                .graphicsLayer {
                    val t = clock.floatValue
                    val land = lucidOutBack(lucidPhase(t, 0f, 750f))
                    val lift = lucidInOutCubic(lucidPhase(t, 950f, 1700f))
                    val scale = land * (1f - 0.4f * lift)
                    scaleX = scale
                    scaleY = scale
                    translationY = -heightPx * 0.1f * lift
                    rotationZ = -540f * (1f - lucidOutCubic(lucidPhase(t, 0f, 900f))) + t * 0.025f
                    alpha = lucidPhase(t, 0f, 260f)
                },
        )

        // The star on the record's edge: pops in, then twinkles.
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.floatValue
            val land = lucidOutBack(lucidPhase(t, 0f, 750f))
            val lift = lucidInOutCubic(lucidPhase(t, 950f, 1700f))
            val full = min(size.width, size.height) * 0.58f
            val r = full * land * (1f - 0.4f * lift) / 2f
            val cx = size.width / 2f
            val cy = size.height * (0.5f - 0.1f * lift)
            val pop = lucidOutBack(lucidPhase(t, 800f, 1200f))
            if (pop > 0f) {
                val twinkle = 1f + 0.12f * sin(t / 220f * PI.toFloat())
                val sr = r * 0.30f * pop * twinkle
                val sx = cx + r * 0.99f
                val sy = cy - r * 0.07f
                star.reset()
                star.moveTo(sx, sy - sr)
                star.quadraticTo(sx, sy, sx + sr, sy)
                star.quadraticTo(sx, sy, sx, sy + sr)
                star.quadraticTo(sx, sy, sx - sr, sy)
                star.quadraticTo(sx, sy, sx, sy - sr)
                star.close()
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Cream.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(sx, sy),
                        radius = sr * 2.2f,
                    ),
                    radius = sr * 2.2f,
                    center = Offset(sx, sy),
                )
                drawPath(star, Color.White)
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = screenHeight * 0.1f)
                .graphicsLayer {
                    // The glint needs an offscreen buffer; the rest of the time the word draws directly.
                    val g = lucidPhase(clock.floatValue, 1550f, 2250f)
                    compositingStrategy = if (g > 0f && g < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                }
                .drawWithContent {
                    drawContent()
                    val p = lucidPhase(clock.floatValue, 1550f, 2250f)
                    if (p > 0f && p < 1f) {
                        val w = size.width
                        val x = -w * 0.3f + w * 1.6f * p
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.95f), Color.Transparent),
                                start = Offset(x - w * 0.12f, 0f),
                                end = Offset(x + w * 0.12f, size.height * 0.35f),
                            ),
                            blendMode = BlendMode.SrcAtop,
                        )
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WORD.forEachIndexed { i, ch ->
                Text(
                    text = ch.toString(),
                    fontFamily = LucidFontFamily,
                    fontSize = 76.sp,
                    color = Cream,
                    modifier = Modifier.graphicsLayer {
                        val p = lucidOutCubic(lucidPhase(clock.floatValue, 1000f + i * 95f, 1550f + i * 95f))
                        alpha = p
                        translationY = (1f - p) * 36.dp.toPx()
                        scaleX = 0.88f + 0.12f * p
                        scaleY = 0.88f + 0.12f * p
                    },
                )
            }
        }
    }
}
