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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.convx.player.engine.layout.Scene
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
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
import com.convx.music.ui.player.fullArtworkMorphTarget
import com.convx.music.ui.player.registerFullPlayRect
import com.convx.music.ui.player.registerFullSeekRect
import com.convx.music.ui.player.registerFullTitleRect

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
    registerFlightTargets: Boolean = mini != null,
    // False when drawn inside a frame (the editor) rather than full screen under the system bars.
    applySystemInsets: Boolean = true,
    editPlacement: () -> Pair<String, DpRect>? = { null },
    animateLayout: Boolean = true,
    focusedElement: String? = null,
    focusAmount: () -> Float = { 0f },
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
            MorphPlanner.plan(scene, source, frame.width, frame.height, unmorphable = unmorphableCovers(scene))
        }

        // A changed layout (an edit, a turn of the phone) animates from the scene shown before it.
        val lastScene = remember { arrayOf(scene) }
        val change = remember(scene, animateLayout) {
            lastScene[0].takeIf { animateLayout && it !== scene }?.let { SceneTransition(it, scene) }
        }
        SideEffect { lastScene[0] = scene }
        val layoutProgress = remember(change) {
            if (change == null) emptyMap()
            else (scene.nodes.map { it.node.id } + change.leaving).associateWith { Animatable(0f) }
        }
        var leavingFinished by remember(change) { mutableStateOf(false) }
        val passiveContext = remember(context) { ElementContext(context.connection, context.actions, interactive = false) }
        if (change != null) {
            LaunchedEffect(change) {
                coroutineScope {
                    layoutProgress.forEach { (id, anim) ->
                        val motion = look.motionFor(id)
                        launch {
                            delay(motion.delayMs.toLong())
                            anim.animateTo(1f, spring(motion.spring.dampingRatio, motion.spring.stiffness))
                        }
                    }
                }
                leavingFinished = true
            }
        }

        androidx.compose.runtime.CompositionLocalProvider(
            LocalTrackTransition provides look.trackTransition,
            LocalCanvasOrientation provides scene.orientation,
        ) {
        Box(Modifier.fillMaxSize()) {
            val pageArtworkId = if (registerFlightTargets && context.interactive) {
                scene.nodes.firstOrNull { it.node.string("shape", "") == "hardware_sticker_cover" }?.node?.id
                    ?: scene.nodes.firstOrNull { it.node.type == ElementTypes.ARTWORK }?.node?.id
            } else {
                null
            }
            if (context.interactive) {
                for (zone in scene.gestureExclusions) {
                    Box(Modifier.absoluteOffset(zone.left.dp, zone.top.dp).size(zone.width.dp, zone.height.dp).systemGestureExclusion())
                }
            }
            for (node in scene.nodes) key(node.node.id) {
                val step = plan.stepFor(node.node.id)
                val order = scene.readingOrder.indexOf(node.node.id)
                ElementBox(node, context, order, designScale, flight = if (registerFlightTargets) FlightTarget(step, plan, designScale) else null,
                    soft = focusAmount.takeIf { focusedElement != null && focusedElement != node.node.id },
                    pageArtwork = node.node.id == pageArtworkId,
                ) {
                    val id = node.node.id
                    val t = if (change == null) 1f else layoutProgress[id]?.value ?: 0f
                    // In the sheet the elements sit still: the card they are recorded into grows out
                    // of the mini player, and the cover flies above it, as in every other player.
                    val morph = if (registerFlightTargets || step == null || step.role == MorphRole.None) null
                        else MorphMotion.poseAt(step, node.rect, openProgress(), frame.width, frame.height)
                    val kept = editPlacement()?.takeIf { it.first == id }?.second ?: change?.rectAt(id, t)
                    val entrance = if (change != null && id in change.entering) {
                        Entrances.poseAt(look.motionFor(id).enter, t, node.rect, frame.width, frame.height)
                    } else {
                        null
                    }
                    combinedPose(node.rect, morph, kept, entrance)
                }
            }
            if (!leavingFinished) change?.leaving?.forEach { id ->
                val gone = change.fromNode(id) ?: return@forEach
                key(id) {
                    ElementBox(gone, passiveContext, order = -1, scale = designScale) {
                        val t = layoutProgress[id]?.value ?: 0f
                        combinedPose(gone.rect, null, null, Entrances.poseAt(look.motionFor(id).exit, 1f - t, gone.rect, frame.width, frame.height))
                    }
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

/** The sheet's morph plan for one element, so it can report where the mini player's part lands. */
private class FlightTarget(
    val step: com.convx.player.engine.motion.MorphStep?,
    val plan: com.convx.player.engine.motion.MorphPlan,
    val scale: Float,
)

/** One element placed on its touch area, drawn in its own rect, moved only in the draw phase by [pose]. */
@Composable
private fun ElementBox(
    node: ResolvedNode,
    context: ElementContext,
    order: Int,
    scale: Float,
    flight: FlightTarget? = null,
    soft: (() -> Float)? = null,
    pageArtwork: Boolean = false,
    pose: () -> DrawPose,
) {
    val renderer = ElementRenderers.forType(node.node.type) ?: return
    val hit = node.hitRect
    val tap = tapAction(node)
    Box(
        Modifier
            .absoluteOffset(hit.left.dp, hit.top.dp)
            .size(hit.width.dp, hit.height.dp)
            .graphicsLayer {
                val p = pose()
                val blur = (soft?.invoke() ?: 0f).coerceIn(0f, 1f)
                alpha = p.alpha.coerceIn(0f, 1f) * (1f - 0.56f * blur)
                val radius = 5.dp.toPx() * blur
                renderEffect = if (android.os.Build.VERSION.SDK_INT >= 31 && radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
                translationX = p.dx.dp.toPx()
                translationY = p.dy.dp.toPx()
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    (node.rect.centerX - hit.left) / hit.width.coerceAtLeast(1f),
                    (node.rect.centerY - hit.top) / hit.height.coerceAtLeast(1f),
                )
                scaleX = p.scaleX
                scaleY = p.scaleY
            }
            .semantics { if (order >= 0) traversalIndex = order.toFloat() }
            .then(
                if (context.interactive && tap != null) {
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
                CompositionLocalProvider(
                    LocalPlayerTones provides tones,
                    LocalFlightTargets provides (flight != null && !flight.plan.fallback),
                    LocalPageArtwork provides pageArtwork,
                    LocalLookIconNode provides node.node,
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = inset.dp, vertical = insetVertical.dp)
                            .then(if (flight != null) Modifier.flightTarget(node, flight) else Modifier),
                    ) {
                        renderer.Render(node.inUnits(1f / scale), context)
                    }
                }
            }
        }
    }
}

/** True when the mini player's play and next may fly to this look's transport. */
internal val LocalPageArtwork = androidx.compose.runtime.staticCompositionLocalOf { false }
internal val LocalFlightTargets = androidx.compose.runtime.staticCompositionLocalOf { false }
internal val LocalCanvasOrientation = androidx.compose.runtime.staticCompositionLocalOf { com.convx.player.engine.grid.Orientation.Portrait }

/** Reports where the mini player's parts land on this element, as the planner decided. */
@Composable
private fun Modifier.flightTarget(node: ResolvedNode, flight: FlightTarget): Modifier {
    val step = flight.step ?: return this
    if (node.node.type == ElementTypes.ARTWORK) {
        // Dial registers the album image inside its stationary bezel as the flight target.
        val mode = node.node.string("shape", "")
        if (mode == com.convx.music.ui.player.look.elements.ArtworkElement.SHAPE_DIAL_RECORD ||
            mode in HardwareShapes.all || mode == "hardware_sticker_cover") return this
        val handoff = MorphPlanner.handoff(step, flight.plan)
        val shape = com.convx.music.ui.player.look.elements.ArtworkElement.coverShapeFor(node)
        val density = LocalDensity.current
        val radius = remember(shape, node.rect, density) { cornerRadiusPx(shape, node, flight.scale, density) }
        val plain = com.convx.music.ui.player.look.elements.ArtworkElement.isPlainCover(node)
        return fullArtworkMorphTarget(
            cornerRadiusPx = radius,
            travels = handoff.travels,
            heroMask = handoff.heroMask,
            videoPoster = false,
            // A record or a dissolving hero lands on more than a picture: the hand-off crossfades.
            fadeEndpoints = handoff.travels && (handoff.heroMask || !plain),
            fadeOnly = handoff.fadeOnly,
            reportSquareTop = node.band == com.convx.player.engine.element.Band.Stage,
        )
    }
    // A look whose cover can't fly crossfades as a whole, so nothing else flies either.
    if (flight.plan.fallback) return this
    return when (node.node.type) {
        ElementTypes.TRACK_INFO -> registerFullTitleRect()
        ElementTypes.PLAY_PAUSE -> registerFullPlayRect()
        ElementTypes.SEEK_BAR -> registerFullSeekRect()
        else -> this
    }
}

// [density] is the element's own, scaled by [scale]; the rect is in screen dp.
private fun cornerRadiusPx(shape: androidx.compose.ui.graphics.Shape, node: ResolvedNode, scale: Float, density: Density): Float {
    val size = with(density) { androidx.compose.ui.geometry.Size((node.rect.width / scale).dp.toPx(), (node.rect.height / scale).dp.toPx()) }
    return when (val outline = shape.createOutline(size, LayoutDirection.Ltr, density)) {
        is androidx.compose.ui.graphics.Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
        is androidx.compose.ui.graphics.Outline.Rectangle -> 0f
        is androidx.compose.ui.graphics.Outline.Generic -> minOf(size.width, size.height) / 2f
    }
}

/** Covers that can't grow out of a small square thumbnail: they crossfade instead. */
private fun unmorphableCovers(scene: Scene): Set<String> = scene.nodes
    .filter { it.node.type == ElementTypes.ARTWORK && !com.convx.music.ui.player.look.elements.ArtworkElement.canFly(it) }
    .mapTo(mutableSetOf()) { it.node.id }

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
