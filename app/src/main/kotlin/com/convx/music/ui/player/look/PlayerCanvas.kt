/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import com.convx.player.engine.layout.Scene
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.motion.EntrancePose
import com.convx.player.engine.motion.Entrances
import com.convx.player.engine.motion.MorphPose
import com.convx.player.engine.motion.SceneTransition
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.convx.player.engine.layout.FrameSpec
import com.convx.player.engine.layout.Insets
import com.convx.player.engine.layout.LayoutSolver
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.layout.ResolvedNode
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.PlayerLook
import com.convx.player.engine.look.actionId
import com.convx.player.engine.motion.MiniGeometry
import com.convx.player.engine.motion.MorphMotion
import com.convx.player.engine.motion.MorphPlanner
import com.convx.player.engine.motion.MorphRole

/**
 * Draws a [PlayerLook]: the engine places every element, each element draws itself in its rect.
 *
 * @param openProgress the sheet's 0..1 open state, read only while drawing; every element moves with it.
 * @param mini where the mini player's parts are, so elements can come out of them.
 */
@Composable
fun PlayerCanvas(
    look: PlayerLook,
    context: ElementContext,
    modifier: Modifier = Modifier,
    openProgress: () -> Float = { 1f },
    mini: MiniGeometry? = null,
    // False when drawn inside a frame (the editor) rather than full screen under the system bars.
    applySystemInsets: Boolean = true,
    overlay: @Composable BoxScope.(scene: Scene, frame: FrameSpec) -> Unit = { _, _ -> },
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val safe = WindowInsets.safeDrawing
    val gestures = WindowInsets.systemGestures
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = with(density) {
            FrameSpec(
                width = maxWidth.value,
                height = maxHeight.value,
                safe = if (!applySystemInsets) Insets() else Insets(
                    left = safe.getLeft(this, LayoutDirection.Ltr).toDp().value,
                    top = safe.getTop(this).toDp().value,
                    right = safe.getRight(this, LayoutDirection.Ltr).toDp().value,
                    bottom = safe.getBottom(this).toDp().value,
                ),
                gestureEdges = if (!applySystemInsets) Insets() else Insets(
                    left = gestures.getLeft(this, LayoutDirection.Ltr).toDp().value,
                    right = gestures.getRight(this, LayoutDirection.Ltr).toDp().value,
                ),
                rtl = rtl,
            )
        }
        val designScale = remember(frame) {
            val portrait = frame.height >= frame.width
            val referenceWidth = if (portrait) REFERENCE_SHORT else REFERENCE_LONG
            val referenceHeight = if (portrait) REFERENCE_LONG else REFERENCE_SHORT
            minOf(frame.width / referenceWidth, frame.height / referenceHeight).coerceAtLeast(0.1f)
        }
        val solver = remember { LayoutSolver() }
        val scene = remember(look, frame) { solver.solve(look, frame) }
        val plan = remember(scene, mini, frame) {
            val source = mini ?: MiniGeometry(container = DpRect(8f, frame.height - 72f, frame.width - 16f, 64f))
            MorphPlanner.plan(scene, source, frame.width, frame.height)
        }

        // A changed layout (an edit, a turn of the phone) animates from the scene shown before it.
        val lastScene = remember { arrayOf(scene) }
        val change = remember(scene) { lastScene[0].takeIf { it !== scene }?.let { SceneTransition(it, scene) } }
        SideEffect { lastScene[0] = scene }
        val layoutProgress = remember(change) { mutableMapOf<String, Animatable<Float, AnimationVector1D>>() }
        if (change != null) {
            LaunchedEffect(change) {
                val ids = scene.nodes.map { it.node.id } + change.leaving
                coroutineScope {
                    ids.forEach { id ->
                        val motion = look.motionFor(id)
                        val anim = layoutProgress.getOrPut(id) { Animatable(0f) }
                        launch {
                            delay(motion.delayMs.toLong())
                            anim.animateTo(1f, spring(motion.spring.dampingRatio, motion.spring.stiffness))
                        }
                    }
                }
            }
        }

        androidx.compose.runtime.CompositionLocalProvider(LocalTrackTransition provides look.trackTransition) {
        Box(Modifier.fillMaxSize()) {
            for (zone in scene.gestureExclusions) {
                Box(Modifier.absoluteOffset(zone.left.dp, zone.top.dp).size(zone.width.dp, zone.height.dp).systemGestureExclusion())
            }
            for (node in scene.nodes) {
                val step = plan.stepFor(node.node.id)
                val order = scene.readingOrder.indexOf(node.node.id)
                ElementBox(node, context, order, designScale) {
                    val id = node.node.id
                    val t = if (change == null) 1f else layoutProgress[id]?.value ?: 0f
                    val morph = if (step == null || step.role == MorphRole.None) null
                        else MorphMotion.poseAt(step, node.rect, openProgress(), frame.width, frame.height)
                    val kept = change?.rectAt(id, t)
                    val entrance = if (change != null && id in change.entering) {
                        Entrances.poseAt(look.motionFor(id).enter, t, node.rect, frame.width, frame.height)
                    } else {
                        null
                    }
                    combinedPose(node.rect, morph, kept, entrance)
                }
            }
            change?.leaving?.forEach { id ->
                val gone = change.fromNode(id) ?: return@forEach
                ElementBox(gone, context, order = -1, scale = designScale) {
                    val t = layoutProgress[id]?.value ?: 0f
                    combinedPose(gone.rect, null, null, Entrances.poseAt(look.motionFor(id).exit, 1f - t, gone.rect, frame.width, frame.height))
                }
            }
            overlay(scene, frame)
        }
        }
    }
}

/** How one element is drawn this frame, relative to its resting rect. */
private class DrawPose(val dx: Float, val dy: Float, val scaleX: Float, val scaleY: Float, val alpha: Float)

/** Sheet motion, layout glide and entrance combined: offsets add, scale and opacity multiply. */
private fun combinedPose(rest: DpRect, morph: MorphPose?, kept: DpRect?, entrance: EntrancePose?): DrawPose {
    var dx = 0f
    var dy = 0f
    var sx = 1f
    var sy = 1f
    var alpha = 1f
    if (morph != null) {
        dx += morph.rect.centerX - rest.centerX
        dy += morph.rect.centerY - rest.centerY + morph.rise
        sx *= morph.scale * morph.rect.width / rest.width.coerceAtLeast(1f)
        sy *= morph.scale * morph.rect.height / rest.height.coerceAtLeast(1f)
        alpha *= morph.alpha
    }
    if (kept != null) {
        dx += kept.centerX - rest.centerX
        dy += kept.centerY - rest.centerY
        sx *= kept.width / rest.width.coerceAtLeast(1f)
        sy *= kept.height / rest.height.coerceAtLeast(1f)
    }
    if (entrance != null) {
        dx += entrance.dx
        dy += entrance.dy
        sx *= entrance.scale
        sy *= entrance.scale
        alpha *= entrance.alpha
    }
    return DrawPose(dx, dy, sx, sy, alpha)
}

/** One element placed on its touch area, drawn in its own rect, moved only in the draw phase by [pose]. */
@Composable
private fun ElementBox(node: ResolvedNode, context: ElementContext, order: Int, scale: Float, pose: () -> DrawPose) {
    val renderer = ElementRenderers.forType(node.node.type) ?: return
    val hit = node.hitRect
    val tap = tapAction(node)
    Box(
        Modifier
            .absoluteOffset(hit.left.dp, hit.top.dp)
            .size(hit.width.dp, hit.height.dp)
            .graphicsLayer {
                val p = pose()
                alpha = p.alpha.coerceIn(0f, 1f)
                translationX = p.dx.dp.toPx()
                translationY = p.dy.dp.toPx()
                scaleX = p.scaleX
                scaleY = p.scaleY
            }
            .semantics { if (order >= 0) traversalIndex = order.toFloat() }
            .then(
                if (tap != null) {
                    // No ripple over the whole touch area: the element shows its own press.
                    Modifier.clickable(interactionSource = null, indication = null) { context.actions.dispatch(tap, ActionOrigin(node.node.id)) }
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            Modifier
                .absolutePadding(left = (node.rect.left - hit.left).dp, top = (node.rect.top - hit.top).dp)
                .size(node.rect.width.dp, node.rect.height.dp),
        ) {
            // Elements are drawn on the same reference phone the Apple-style player is designed on,
            // so their built-in sizes keep the same proportions on every screen.
            val density = LocalDensity.current
            val scaled = remember(density, scale) { Density(density.density * scale, density.fontScale) }
            CompositionLocalProvider(LocalDensity provides scaled) {
                // The margin an element keeps inside its cells, in the reference phone's dp.
                val inset = node.node.float("inset", 0f).coerceAtLeast(0f)
                val insetVertical = node.node.float("insetVertical", 0f).coerceAtLeast(0f)
                val baseTones = LocalPlayerTones.current
                val tones = remember(baseTones, node.node.config) { baseTones?.tunedFor(node.node) }
                CompositionLocalProvider(LocalPlayerTones provides tones) {
                    Box(Modifier.fillMaxSize().padding(horizontal = inset.dp, vertical = insetVertical.dp)) {
                        renderer.Render(node.inUnits(1f / scale), context)
                    }
                }
            }
        }
    }
}

// Tap-only elements take the tap on their whole touch area, which can be larger than what they draw.
private fun tapAction(node: ResolvedNode): String? = when (node.node.type) {
    ElementTypes.PLAY_PAUSE -> ActionIds.PLAY_PAUSE
    ElementTypes.ACTION -> node.node.actionId()
    else -> null
}

// The reference phone the Apple-style player is laid out on, in dp.
private const val REFERENCE_SHORT = 393f
private const val REFERENCE_LONG = 852f

/** The same node with its rects in scaled units, so elements size themselves against the scaled density. */
private fun ResolvedNode.inUnits(factor: Float): ResolvedNode = copy(
    rect = rect.scaledBy(factor),
    hitRect = hitRect.scaledBy(factor),
)

private fun DpRect.scaledBy(factor: Float) = DpRect(left * factor, top * factor, width * factor, height * factor)
