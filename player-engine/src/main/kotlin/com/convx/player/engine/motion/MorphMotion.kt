/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import com.convx.player.engine.layout.DpRect

/**
 * Where an element is drawn at one point of the sheet's travel: [rect] is where its content sits,
 * [rise] an extra downward offset in dp, [alpha] and [scale] applied about its centre.
 */
data class MorphPose(val rect: DpRect, val alpha: Float = 1f, val scale: Float = 1f, val rise: Float = 0f)

object MorphMotion {
    /** Flights finish this far from each end, so a flying element sits still on its real self during the hand-off. */
    const val HANDOFF = 0.1f

    const val ASSEMBLE_RISE_DP = 28f
    const val ASSEMBLE_MIN_SCALE = 0.94f

    // A record sliding out past the edge does its travel first, then the slide.
    private const val DOCK_SLIDE_FROM = 0.65f

    fun poseAt(step: MorphStep, target: DpRect, progress: Float, frameWidth: Float, frameHeight: Float): MorphPose {
        val p = progress.coerceIn(0f, 1f)
        val from = step.from
        return when (step.role) {
            MorphRole.None -> MorphPose(target)
            MorphRole.Assemble -> assemble(target, p, step.delay)
            MorphRole.Travel, MorphRole.Reveal -> if (from == null) assemble(target, p, 0f) else MorphPose(lerp(from, target, flight(p)))
            MorphRole.DockOut -> if (from == null) assemble(target, p, 0f) else dockOut(from, target, p, frameWidth, frameHeight)
        }
    }

    fun flight(progress: Float): Float = ((progress - HANDOFF) / (1f - 2f * HANDOFF)).coerceIn(0f, 1f)

    private fun assemble(target: DpRect, p: Float, delay: Float): MorphPose {
        val local = ((p - delay) / (1f - delay)).coerceIn(0f, 1f)
        val eased = 1f - (1f - local) * (1f - local)
        return MorphPose(
            rect = target,
            alpha = eased,
            scale = ASSEMBLE_MIN_SCALE + (1f - ASSEMBLE_MIN_SCALE) * eased,
            rise = (1f - eased) * ASSEMBLE_RISE_DP,
        )
    }

    private fun dockOut(from: DpRect, target: DpRect, p: Float, width: Float, height: Float): MorphPose {
        val onScreen = clampInto(target, width, height)
        val t = flight(p)
        val split = (DOCK_SLIDE_FROM - HANDOFF) / (1f - 2f * HANDOFF)
        return if (t <= split) {
            MorphPose(lerp(from, onScreen, t / split))
        } else {
            MorphPose(lerp(onScreen, target, (t - split) / (1f - split)))
        }
    }

    /** The same rect pushed back inside the frame, keeping its size. */
    private fun clampInto(rect: DpRect, width: Float, height: Float): DpRect {
        val left = rect.left.coerceIn(0f, (width - rect.width).coerceAtLeast(0f))
        val top = rect.top.coerceIn(0f, (height - rect.height).coerceAtLeast(0f))
        return DpRect(left, top, rect.width, rect.height)
    }

    private fun lerp(a: DpRect, b: DpRect, t: Float) = DpRect(
        a.left + (b.left - a.left) * t,
        a.top + (b.top - a.top) * t,
        a.width + (b.width - a.width) * t,
        a.height + (b.height - a.height) * t,
    )
}
