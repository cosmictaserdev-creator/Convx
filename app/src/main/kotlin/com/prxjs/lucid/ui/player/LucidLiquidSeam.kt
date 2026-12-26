/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * The liquid edge between two slides follows React Bits' LiquidDrag (MIT, github.com/DavidHDev/react-bits):
 * the same edge curve, lens, colour split and travelling highlights, rewritten from its WebGL shader as AGSL.
 * LiquidDrag draws two slide textures; here the artwork carousel already holds both artworks, so the shader
 * bends and splits what the carousel has drawn around the seam between them.
 */

package com.prxjs.lucid.ui.player

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.min

private const val SEAM = """
uniform shader content;
uniform float2 uSize;
uniform float uEdge;
uniform float uAmount;
uniform float uSpeed;
uniform float uShine;

float bell(float x) { return exp(-x * x); }
float th(float x) { float e = exp(2.0 * clamp(x, -4.0, 4.0)); return (e - 1.0) / (e + 1.0); }

half4 main(float2 fc) {
  float2 uv = fc / uSize;
  float speed = clamp(uSpeed, -3.0, 3.0);
  float y = uv.y - 0.5;
  float bow = bell(y * 3.45);
  float curl = cos(uv.y * 6.28318 - 0.45) * 0.017;
  float edge = uEdge + uAmount * (curl + 0.035 * speed - 0.185 * th(speed * 0.62) * bow);
  float d = uv.x - edge;
  float w = 1.0 + 0.08 * sin(uv.y * 5.4 - uEdge * 4.0) - 0.16 * bow;
  float x = d / w;
  float lens = bell(x * (14.0 + 2.0 * bow));
  float band = bell(x * 6.2);
  float2 p = uv;
  p.x += (x * 1.22 * lens - 0.004 * sin(x * 48.0) * band + 0.012 * speed * band) * uAmount;
  p.y += (y * 0.023 * lens + 0.013 * sin(uv.y * 7.5 + x * 21.0) * band) * uAmount;
  float split = (0.006 * lens + 0.0018 * band) * uAmount;
  half4 c = content.eval(p * uSize);
  half4 r = content.eval((p - float2(split, 0.0)) * uSize);
  half4 b = content.eval((p + float2(split, 0.0)) * uSize);
  half4 o = half4(r.r, c.g, b.b, max(c.a, max(r.a, b.a)));

  float ridge = x + 0.023 * cos(uv.y * 6.28318) + 0.008 + 0.008 * sin(uv.y * 14.0);
  float glint = smoothstep(-1.25, 1.25, speed);
  float gleam = 0.19 * bell(ridge * 63.0) + 0.095 * bell(ridge * 34.0);
  gleam += mix(0.23, 0.035, glint) * bell((ridge + 0.083) * 90.0);
  gleam += mix(0.052, 0.223, glint) * bell((ridge - 0.134) * 92.0);
  gleam += 0.075 * bell((ridge - 0.207) * 52.0) + 0.061 * bell((ridge + 0.174) * 44.0);
  float a = clamp(uAmount * uShine * (gleam + 0.03 * band) * 1.6, 0.0, 0.85);
  return half4(half3(a) + o.rgb * (1.0 - a), a + o.a * (1.0 - a));
}
"""

private class SeamTracker {
    private var lastP = -1f
    private var lastAt = 0L
    var speed = 0f
        private set

    fun reset() {
        lastP = -1f
        speed = 0f
    }

    /** The seam's speed in slides per second, smoothed; a jump to the next slide does not count as speed. */
    fun update(p: Float, now: Long): Float {
        if (lastP >= 0f) {
            val dt = ((now - lastAt) / 1e9f).coerceIn(0.001f, 0.05f)
            val jump = abs(p - lastP) > 0.5f
            val raw = if (jump) 0f else (p - lastP) / dt
            speed += (raw - speed) * 0.35f
        }
        lastP = p
        lastAt = now
        return speed
    }
}

private fun smooth(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * While the artwork carousel moves from one song to the next, a liquid edge bends and splits the seam between
 * the two covers, with highlights that travel along it. At rest, and before Android 13, nothing is changed.
 */
@Composable
fun Modifier.liquidSongSeam(state: LazyGridState): Modifier {
    if (Build.VERSION.SDK_INT < 33) return this
    val shader = remember { RuntimeShader(SEAM) }
    val tracker = remember { SeamTracker() }
    return graphicsLayer {
        val first = state.layoutInfo.visibleItemsInfo.firstOrNull()
        val itemWidth = first?.size?.width ?: 0
        val offset = state.firstVisibleItemScrollOffset
        if (itemWidth <= 0 || offset <= 0 || size.width <= 0f) {
            tracker.reset()
            renderEffect = null
            return@graphicsLayer
        }
        val p = (offset.toFloat() / itemWidth).coerceIn(0f, 1f)
        val speed = tracker.update(p, System.nanoTime())
        shader.setFloatUniform("uSize", size.width, size.height)
        shader.setFloatUniform("uEdge", ((itemWidth - offset) / size.width).coerceIn(0f, 1f))
        shader.setFloatUniform("uAmount", smooth(0f, 0.18f, min(p, 1f - p)))
        shader.setFloatUniform("uSpeed", speed)
        shader.setFloatUniform("uShine", 1f)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}
