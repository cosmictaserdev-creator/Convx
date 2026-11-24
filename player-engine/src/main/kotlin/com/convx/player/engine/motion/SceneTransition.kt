/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.motion

import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.ResolvedNode
import com.convx.player.engine.layout.Scene

/**
 * Moves every element from where it was in [from] to where it is in [to] (lyrics opening, a turn
 * of the phone, a look being edited): kept elements glide, new ones come in, removed ones go out.
 * It only says where each element is drawn; nothing is laid out again while it runs.
 */
class SceneTransition(private val from: Scene, private val to: Scene) {
    private val before = from.nodes.associate { it.node.id to it.rect }
    private val after = to.nodes.associate { it.node.id to it.rect }

    private val fromNodes = from.nodes.associateBy { it.node.id }

    val entering: Set<String> = after.keys - before.keys
    val leaving: Set<String> = before.keys - after.keys

    /** A removed element as it was laid out before the change, to draw it while it leaves. */
    fun fromNode(nodeId: String): ResolvedNode? = fromNodes[nodeId]

    /** Where a kept element is drawn at [t] 0..1; null for elements only in one scene. */
    fun rectAt(nodeId: String, t: Float): DpRect? {
        val a = before[nodeId] ?: return null
        val b = after[nodeId] ?: return null
        val k = t.coerceIn(0f, 1f)
        return DpRect(
            a.left + (b.left - a.left) * k,
            a.top + (b.top - a.top) * k,
            a.width + (b.width - a.width) * k,
            a.height + (b.height - a.height) * k,
        )
    }

    /** 0..1 visibility at [t] for an element that comes or goes; 1 for kept ones. */
    fun visibilityAt(nodeId: String, t: Float): Float {
        val k = t.coerceIn(0f, 1f)
        return when (nodeId) {
            in entering -> k
            in leaving -> 1f - k
            else -> 1f
        }
    }
}
