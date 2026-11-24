/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import kotlinx.serialization.Serializable
import kotlin.math.abs

/** How the artwork changes when the song changes. */
@Serializable
enum class TrackTransitionStyle {
    /** The next card slides in from behind, the current one leaves on top, like a deck. */
    Card,
    /** Both covers slide side by side, like a carousel. */
    Slide,
    /** The covers dissolve into each other in place. */
    Crossfade,
    /** A shader morph timed to the audio crossfade between the two songs. */
    Automix,
}

/** One cover's offset (in shares of its own width), scale, opacity and turn during a change. */
data class CoverPose(val dx: Float = 0f, val scale: Float = 1f, val alpha: Float = 1f, val rotation: Float = 0f)

/**
 * @param outgoing the cover that is leaving; [incoming] the one arriving.
 * @param morph how far a shader morph has run, 0..1, for [TrackTransitionStyle.Automix].
 * @param swapInfo true once the title, artist and colours should show the new song.
 */
data class TransitionFrame(val outgoing: CoverPose, val incoming: CoverPose, val morph: Float, val swapInfo: Boolean)

object TrackTransitions {
    // The point of a change at which the words and colours switch to the new song.
    private const val INFO_SWAP_AT = 0.5f
    private const val CARD_BACK_SCALE = 0.9f
    private const val CARD_TILT = 6f

    /**
     * @param progress how far the change has gone, 0..1: a swipe's distance while dragging, then the settle.
     * @param forward true for the next song (the outgoing cover leaves to the start side).
     */
    fun frameAt(style: TrackTransitionStyle, progress: Float, forward: Boolean): TransitionFrame {
        val p = progress.coerceIn(0f, 1f)
        val away = if (forward) -1f else 1f
        val swap = p >= INFO_SWAP_AT
        return when (style) {
            TrackTransitionStyle.Slide -> TransitionFrame(
                outgoing = CoverPose(dx = away * p),
                incoming = CoverPose(dx = -away * (1f - p)),
                morph = 0f,
                swapInfo = swap,
            )
            TrackTransitionStyle.Card -> TransitionFrame(
                outgoing = CoverPose(dx = away * p * 1.1f, rotation = away * CARD_TILT * p, alpha = 1f - p * 0.3f),
                incoming = CoverPose(scale = CARD_BACK_SCALE + (1f - CARD_BACK_SCALE) * p, alpha = 0.6f + 0.4f * p),
                morph = 0f,
                swapInfo = swap,
            )
            TrackTransitionStyle.Crossfade -> TransitionFrame(
                outgoing = CoverPose(alpha = 1f - p),
                incoming = CoverPose(alpha = p),
                morph = 0f,
                swapInfo = swap,
            )
            TrackTransitionStyle.Automix -> TransitionFrame(
                outgoing = CoverPose(),
                incoming = CoverPose(alpha = 0f),
                morph = p,
                swapInfo = swap,
            )
        }
    }

    /**
     * How long an automatic change should run: an automix follows the audio crossfade, clamped so a
     * long DJ blend doesn't drag and a cut still reads; other styles use their own fixed length.
     */
    fun durationMs(style: TrackTransitionStyle, audioCrossfadeMs: Long): Int = when (style) {
        TrackTransitionStyle.Automix -> audioCrossfadeMs.coerceIn(AUTOMIX_MIN_MS, AUTOMIX_MAX_MS).toInt()
        TrackTransitionStyle.Crossfade -> 450
        TrackTransitionStyle.Slide, TrackTransitionStyle.Card -> 380
    }

    /** A released swipe completes the change past this distance or this speed, otherwise it springs back. */
    fun commits(progress: Float, velocity: Float): Boolean =
        abs(progress) > COMMIT_DISTANCE || abs(velocity) > COMMIT_VELOCITY

    private const val AUTOMIX_MIN_MS = 450L
    private const val AUTOMIX_MAX_MS = 8_000L
    private const val COMMIT_DISTANCE = 0.35f
    // In shares of the cover's width per second.
    private const val COMMIT_VELOCITY = 1.2f
}
