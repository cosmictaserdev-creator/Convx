/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import com.convx.player.engine.element.Band
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.ResolvedNode
import com.convx.player.engine.layout.Scene
import com.convx.player.engine.look.ElementTypes
import kotlin.math.hypot

enum class MorphRole {
    /** Flies from its mini player counterpart to its place, resizing on the way. */
    Travel,
    /** Grows from the mini cover into a full-screen layer. */
    Reveal,
    /** Travels to the edge, then slides out past it. */
    DockOut,
    /** Fades and rises into place in a wave starting at the mini player. */
    Assemble,
    None,
}

/** The mini player's parts, in the same coordinates as the scene. */
data class MiniGeometry(
    val container: DpRect,
    val cover: DpRect? = null,
    val title: DpRect? = null,
    val play: DpRect? = null,
)

/**
 * @param from where the element starts at the mini end, for the roles that fly.
 * @param delay share of the sheet's travel it waits before moving, 0 to [MorphPlanner.MAX_STAGGER].
 */
data class MorphStep(val nodeId: String, val role: MorphRole, val from: DpRect?, val delay: Float)

/**
 * How the cover is handed from the mini player to the full one: [travels] flies one cover between
 * the two slots, [heroMask] grows it with the sheet and dissolves its foot, [fadeOnly] leaves both
 * in place and crossfades.
 */
data class ArtworkHandoff(val travels: Boolean, val heroMask: Boolean, val fadeOnly: Boolean)

/** @param fallback true when a flight would look wrong and every element assembles instead. */
data class MorphPlan(val steps: List<MorphStep>, val fallback: Boolean) {
    fun stepFor(nodeId: String): MorphStep? = steps.firstOrNull { it.nodeId == nodeId }
}

object MorphPlanner {
    const val MAX_STAGGER = 0.3f

    fun plan(
        scene: Scene,
        mini: MiniGeometry,
        frameWidth: Float,
        frameHeight: Float,
        overrides: Map<String, MorphRole> = emptyMap(),
        // Artwork styles that can't grow out of a small square cover (tape reels, a cartridge screen).
        unmorphable: Set<String> = emptySet(),
    ): MorphPlan {
        val farthest = scene.nodes.maxOfOrNull { distance(it.rect, mini.container) }?.coerceAtLeast(1f) ?: 1f
        fun delayOf(node: ResolvedNode) = MAX_STAGGER * distance(node.rect, mini.container) / farthest

        val artwork = scene.nodes.firstOrNull { it.node.type == ElementTypes.ARTWORK }
        val fallback = artwork != null && artwork.node.id in unmorphable

        val steps = scene.nodes.map { node ->
            val auto = if (fallback) autoFallback(node) else autoRole(node, mini, frameWidth, frameHeight)
            val role = overrides[node.node.id] ?: auto
            val from = when (role) {
                MorphRole.Travel, MorphRole.Reveal, MorphRole.DockOut -> counterpart(node, mini) ?: mini.container
                else -> null
            }
            val delay = if (role == MorphRole.Assemble) delayOf(node) else 0f
            MorphStep(node.node.id, role, from, delay)
        }
        return MorphPlan(steps, fallback)
    }

    private fun autoRole(node: ResolvedNode, mini: MiniGeometry, width: Float, height: Float): MorphRole = when {
        node.band == Band.Background -> MorphRole.None
        node.node.type == ElementTypes.ARTWORK && node.band == Band.Stage -> if (mini.cover != null) MorphRole.Reveal else MorphRole.Assemble
        node.node.type == ElementTypes.ARTWORK && runsPastFrame(node.rect, width, height) -> MorphRole.DockOut
        counterpart(node, mini) != null -> MorphRole.Travel
        else -> MorphRole.Assemble
    }

    private fun autoFallback(node: ResolvedNode): MorphRole =
        if (node.band == Band.Background) MorphRole.None else MorphRole.Assemble

    private fun counterpart(node: ResolvedNode, mini: MiniGeometry): DpRect? = when (node.node.type) {
        ElementTypes.ARTWORK -> mini.cover
        ElementTypes.TRACK_INFO -> mini.title
        ElementTypes.PLAY_PAUSE -> mini.play
        else -> null
    }

    fun handoff(step: MorphStep?, plan: MorphPlan): ArtworkHandoff = when {
        step == null || plan.fallback || step.role == MorphRole.Assemble || step.role == MorphRole.None ->
            ArtworkHandoff(travels = false, heroMask = false, fadeOnly = true)
        step.role == MorphRole.Reveal -> ArtworkHandoff(travels = true, heroMask = true, fadeOnly = false)
        else -> ArtworkHandoff(travels = true, heroMask = false, fadeOnly = false)
    }

    private fun runsPastFrame(rect: DpRect, width: Float, height: Float): Boolean =
        rect.left < 0f || rect.top < 0f || rect.right > width || rect.bottom > height

    private fun distance(a: DpRect, b: DpRect): Float = hypot(a.centerX - b.centerX, a.centerY - b.centerY)
}
