/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.component

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/**
 * The player's background colour at its top and bottom edge, so the blur strips over the lyrics
 * fade into the page instead of into black. Unspecified until the player supplies them.
 */
@Immutable
data class PlayerEdgeTints(val top: Color, val bottom: Color)

val LocalPlayerEdgeTints = compositionLocalOf { PlayerEdgeTints(Color.Unspecified, Color.Unspecified) }

/** Edge tints for the artwork gradient the player paints (top, middle, bottom, under a 20% black veil). */
fun playerEdgeTints(colors: List<Color>): PlayerEdgeTints {
    if (colors.isEmpty()) return PlayerEdgeTints(Color.Unspecified, Color.Unspecified)
    val top = lerp(colors.first(), Color.Black, 0.2f)
    val bottom = if (colors.size >= 3) lerp(colors[2], Color.Black, 0.2f) else Color.Black
    return PlayerEdgeTints(top, bottom)
}

/** Which edge of the lyrics the strip sits on: the blur is strongest at that edge and fades inward. */
enum class LyricsEdge { Top, Bottom }

/**
 * A progressive blur over one edge of the lyrics, so lines scrolling toward the title above or the
 * transport controls below go soft and out of focus instead of being cut off or faded to nothing.
 * The blur is full strength at the edge and clears over [height]; a light scrim keeps what sits
 * on top of it (the title, the controls) readable.
 *
 * [hazeState] must be the state of the `hazeSource` that wraps the lyrics, and this strip must sit
 * outside that source.
 */
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
@Composable
fun LyricsEdgeBlur(
    hazeState: HazeState,
    edge: LyricsEdge,
    modifier: Modifier = Modifier,
    height: Dp? = 112.dp,
    tint: Color = Color.Unspecified,
) {
    val tints = LocalPlayerEdgeTints.current
    val tint = tint.takeOrElse { if (edge == LyricsEdge.Top) tints.top else tints.bottom }.takeOrElse { Color.Black }
    val progressive = remember(edge) {
        HazeProgressive.verticalGradient(
            startIntensity = if (edge == LyricsEdge.Top) 1f else 0f,
            endIntensity = if (edge == LyricsEdge.Top) 0f else 1f,
            easing = EaseOutCubic,
            preferPerformance = true,
        )
    }
    val scrim = remember(edge, tint) {
        val stops = Array(10) { i ->
            val t = i / 9f
            val strength = if (edge == LyricsEdge.Top) 1f - EaseOutCubic.transform(t) else EaseOutCubic.transform(t)
            t to tint.copy(alpha = 0.7f * strength)
        }
        Brush.verticalGradient(colorStops = stops)
    }
    Box(modifier.fillMaxWidth().then(if (height != null) Modifier.height(height) else Modifier)) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer()
                .hazeEffect(state = hazeState, style = HazeMaterials.ultraThin(tint)) {
                    this.progressive = progressive
                    noiseFactor = 0f
                    inputScale = HazeInputScale.Fixed(0.5f)
                },
        )
        Box(Modifier.matchParentSize().background(scrim))
    }
}
