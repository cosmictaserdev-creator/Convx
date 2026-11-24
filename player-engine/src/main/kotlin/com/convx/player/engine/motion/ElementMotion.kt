/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import com.convx.player.engine.layout.DpRect
import kotlinx.serialization.Serializable

/** Shared spring feels, so every element in every look moves with the same physics. */
@Serializable
enum class SpringToken(val dampingRatio: Float, val stiffness: Float) {
    Snappy(0.9f, 700f),
    Smooth(1f, 300f),
    Bouncy(0.6f, 400f),
    Gentle(1f, 120f),
}

/** How an element comes in or goes out on its own (a page switch, a layout change, a look being applied). */
@Serializable
enum class EntranceStyle { Fade, Rise, Drop, Zoom, SlideFromEdge, Pop, BlurIn, None }

@Serializable
data class ElementMotion(
    val enter: EntranceStyle = EntranceStyle.Rise,
    val exit: EntranceStyle = EntranceStyle.Fade,
    val spring: SpringToken = SpringToken.Smooth,
    /** Extra wait before it moves, in ms, on top of the look's automatic stagger. */
    val delayMs: Int = 0,
)

/** An entrance's offset and look at [visibility] 0 (hidden) to 1 (in place). Exits play the same pose backwards. */
data class EntrancePose(val dx: Float = 0f, val dy: Float = 0f, val alpha: Float = 1f, val scale: Float = 1f, val blurDp: Float = 0f)

object Entrances {
    private const val TRAVEL_DP = 32f
    private const val EDGE_TRAVEL_DP = 120f
    private const val ZOOM_FROM = 0.85f
    private const val POP_FROM = 0.4f
    private const val BLUR_FROM_DP = 24f

    fun poseAt(style: EntranceStyle, visibility: Float, rect: DpRect, frameWidth: Float, frameHeight: Float): EntrancePose {
        val v = visibility.coerceIn(0f, 1f)
        val hidden = 1f - v
        return when (style) {
            EntranceStyle.None -> EntrancePose()
            EntranceStyle.Fade -> EntrancePose(alpha = v)
            EntranceStyle.Rise -> EntrancePose(dy = hidden * TRAVEL_DP, alpha = v)
            EntranceStyle.Drop -> EntrancePose(dy = settled(-hidden * TRAVEL_DP), alpha = v)
            EntranceStyle.Zoom -> EntrancePose(alpha = v, scale = ZOOM_FROM + (1f - ZOOM_FROM) * v)
            // Overshoot is left to the spring; the pose only says where it starts.
            EntranceStyle.Pop -> EntrancePose(alpha = (v * 3f).coerceAtMost(1f), scale = POP_FROM + (1f - POP_FROM) * v)
            EntranceStyle.BlurIn -> EntrancePose(alpha = v, blurDp = hidden * BLUR_FROM_DP)
            EntranceStyle.SlideFromEdge -> {
                val (dx, dy) = nearestEdgeDirection(rect, frameWidth, frameHeight)
                EntrancePose(dx = settled(dx * hidden * EDGE_TRAVEL_DP), dy = settled(dy * hidden * EDGE_TRAVEL_DP), alpha = v)
            }
        }
    }

    // A negative offset scaled to nothing is -0.0; adding 0 makes it a plain 0 at rest.
    private fun settled(offset: Float): Float = offset + 0f

    /** Unit direction pointing from the element to the screen edge it is closest to. */
    fun nearestEdgeDirection(rect: DpRect, frameWidth: Float, frameHeight: Float): Pair<Float, Float> {
        val toLeft = rect.left
        val toRight = frameWidth - rect.right
        val toTop = rect.top
        val toBottom = frameHeight - rect.bottom
        return when (minOf(toLeft, toRight, toTop, toBottom)) {
            toLeft -> -1f to 0f
            toRight -> 1f to 0f
            toTop -> 0f to -1f
            else -> 0f to 1f
        }
    }
}
