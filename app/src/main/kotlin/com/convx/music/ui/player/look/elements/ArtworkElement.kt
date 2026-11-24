/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.convx.music.extensions.metadata
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.ElementRenderer
import com.convx.music.ui.player.look.LocalTrackTransition
import com.convx.music.ui.player.look.float
import com.convx.music.ui.player.look.string
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.element.Band
import com.convx.player.engine.layout.ResolvedNode
import com.convx.player.engine.motion.CoverPose
import com.convx.player.engine.motion.TrackTransitionStyle
import com.convx.player.engine.motion.TrackTransitions
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/**
 * The song's cover. Swiping it sideways changes song with the look's transition style, the covers
 * following the finger; a song change from anywhere else plays the same transition.
 */
object ArtworkElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val connection = context.connection
        val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
        val windows by connection.queueWindows.collectAsStateWithLifecycle()
        val index by connection.currentWindowIndex.collectAsStateWithLifecycle()
        val crossfadeMs by connection.crossfadeDurationMs.collectAsStateWithLifecycle()
        val style = LocalTrackTransition.current
        val shape = coverShape(node)
        val scope = rememberCoroutineScope()

        val currentUrl = metadata?.thumbnailUrl
        val nextUrl = windows.getOrNull(index + 1)?.mediaItem?.metadata?.thumbnailUrl
        val previousUrl = windows.getOrNull(index - 1)?.mediaItem?.metadata?.thumbnailUrl

        // Signed change progress: below 0 the next song comes in, above 0 the previous one.
        val swipe = remember { Animatable(0f) }
        var outgoingUrl by remember { mutableStateOf<String?>(null) }
        var lastId by remember { mutableStateOf(metadata?.id) }
        var lastUrl by remember { mutableStateOf(currentUrl) }
        var swiping by remember { mutableStateOf(false) }

        // A song change that wasn't a swipe (a button, the notification, an automix) still animates:
        // the old cover leaves and the new one arrives, forward, over the style's length.
        LaunchedEffect(metadata?.id) {
            val id = metadata?.id
            if (id == lastId) return@LaunchedEffect
            val old = lastUrl
            lastId = id
            lastUrl = currentUrl
            if (swiping || old == null) return@LaunchedEffect
            outgoingUrl = old
            swipe.snapTo(0f)
            swipe.animateTo(-1f, tween(TrackTransitions.durationMs(style, crossfadeMs)))
            outgoingUrl = null
            swipe.snapTo(0f)
        }

        val forward = swipe.value <= 0f
        val incomingUrl = if (swiping) (if (forward) nextUrl else previousUrl) else currentUrl
        val leavingUrl = if (swiping) currentUrl else outgoingUrl

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(style) {
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            swiping = true
                            tracker.resetTracking()
                        },
                        onDragEnd = {
                            val velocity = tracker.calculateVelocity().x / size.width
                            val value = swipe.value
                            val target = if (value < 0f) nextUrl else previousUrl
                            scope.launch {
                                if (target != null && TrackTransitions.commits(value, velocity)) {
                                    val direction = if (value < 0f) -1f else 1f
                                    swipe.animateTo(direction, spring(stiffness = 500f), initialVelocity = velocity)
                                    val before = metadata?.id
                                    context.actions.dispatch(if (direction < 0f) ActionIds.NEXT else ActionIds.PREVIOUS, ActionOrigin(node.node.id))
                                    // A refused skip (a Listen Together guest) leaves the song as it was: spring back.
                                    val changed = withTimeoutOrNull(SKIP_WAIT_MS) {
                                        while (connection.mediaMetadata.value?.id == before) kotlinx.coroutines.delay(16)
                                        true
                                    } ?: false
                                    if (changed) swipe.snapTo(0f) else swipe.animateTo(0f, spring())
                                } else {
                                    swipe.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 400f))
                                }
                                swiping = false
                            }
                        },
                        onDragCancel = {
                            scope.launch { swipe.animateTo(0f, spring()); swiping = false }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val next = (swipe.value + dragAmount / size.width).coerceIn(-1f, 1f)
                            scope.launch { swipe.snapTo(next) }
                        },
                    )
                },
        ) {
            val frame = { TrackTransitions.frameAt(style.forCanvas(), abs(swipe.value), forward = swipe.value <= 0f) }
            if (leavingUrl != null) Cover(leavingUrl, shape) { frame().outgoing }
            Cover(incomingUrl, shape) { if (swiping || outgoingUrl != null || swipe.value != 0f) frame().incoming else CoverPose() }
        }
    }

    private fun coverShape(node: ResolvedNode): Shape = when {
        node.band == Band.Stage -> RectangleShape
        node.node.string("shape", "rounded") == "circle" -> CircleShape
        node.node.string("shape", "rounded") == "square" -> RectangleShape
        else -> RoundedCornerShape(node.node.float("corner", 16f).dp)
    }

    private const val SKIP_WAIT_MS = 1_500L
}

// The shader morph needs the full artwork pipeline; until then an automix cross-fades for its length.
private fun TrackTransitionStyle.forCanvas(): TrackTransitionStyle =
    if (this == TrackTransitionStyle.Automix) TrackTransitionStyle.Crossfade else this

@Composable
private fun Cover(url: String?, shape: Shape, pose: () -> CoverPose) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = pose()
                translationX = p.dx * size.width
                scaleX = p.scale
                scaleY = p.scale
                alpha = p.alpha
                rotationZ = p.rotation
            }
            .clip(shape),
    )
}
