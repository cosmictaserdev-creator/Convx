/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import com.convx.music.ui.component.rememberPlaybackFraction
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
import com.convx.music.ui.player.auxiliaryArtworkMorph
import com.convx.music.ui.player.auxiliaryArtworkTransitionRunning
import com.convx.music.ui.player.LocalPageArtworkBitmaps
import com.convx.music.ui.player.ThumbnailImage
import com.convx.music.ui.utils.resize
import com.convx.music.ui.player.look.LocalPageArtwork
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.HardwareShapes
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
        if (shapeOf(node) in HardwareShapes.all) {
            HardwareArtwork(node.node, context)
            return
        }
        if (shapeOf(node) == "hardware_sticker_cover") {
            HardwarePhoto(context, Modifier.fillMaxSize().graphicsLayer { rotationZ = -5f }
                .background(androidx.compose.ui.graphics.Color(0xFFF5E8C9), RoundedCornerShape(12.dp)).padding(6.dp), circular = false)
            return
        }
        if (shapeOf(node) == SHAPE_DIAL_RECORD) {
            DialRecordCover(context)
            return
        }
        val connection = context.connection
        val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
        val windows by connection.queueWindows.collectAsStateWithLifecycle()
        val index by connection.currentWindowIndex.collectAsStateWithLifecycle()
        val crossfadeMs by connection.crossfadeDurationMs.collectAsStateWithLifecycle()
        val style = LocalTrackTransition.current
        if (context.interactive && node.node.string("shape", "rounded") == SHAPE_VIDEO && VideoCover(node, context)) return
        if (node.node.string("shape", "rounded") == SHAPE_REELS) {
            val playing by connection.isPlaying.collectAsStateWithLifecycle()
            val fraction = rememberPlaybackFraction(connection.player, playing && context.interactive)
            val angle = com.convx.music.ui.player.rememberCoverRotation(com.convx.music.ui.player.VinylCoverStyle, playing && context.interactive)
            val tones = com.convx.music.ui.player.look.LocalPlayerTones.current
            val ink = tones?.primary ?: androidx.compose.ui.graphics.Color.White
            Box(Modifier.fillMaxSize()) {
                ReelsCover({ fraction.value }, angle, ink, ink.copy(alpha = 0.35f))
                // The cassette draws no album picture. The header image emerges from its position.
                if (LocalPageArtwork.current) Box(Modifier.matchParentSize().auxiliaryArtworkMorph())
            }
            return
        }
        val record = recordStyle(node)
        val shape = record?.shape(0.dp) ?: coverShape(node)
        val hero = node.band == Band.Stage
        val pageArtwork = LocalPageArtwork.current
        val artworkBounds = if (hero) {
            (if (pageArtwork) Modifier.auxiliaryArtworkMorph() else Modifier).heroSquare()
        } else {
            Modifier.fillMaxSize()
        }
        if (!context.interactive) {
            Box(artworkBounds) {
                Cover(metadata?.thumbnailUrl, shape) { CoverPose() }
                record?.Decoration(Modifier.fillMaxSize())
            }
            return
        }
        val playing by connection.isPlaying.collectAsStateWithLifecycle()
        val angle = record?.let { com.convx.music.ui.player.rememberCoverRotation(it, playing) }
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
            artworkBounds
                .graphicsLayer { if (angle != null) rotationZ = angle.value }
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
            Cover(
                incomingUrl,
                shape,
                modifier = if (pageArtwork && !hero) Modifier.auxiliaryArtworkMorph() else Modifier,
            ) { if (swiping || outgoingUrl != null || swipe.value != 0f) frame().incoming else CoverPose() }
            record?.Decoration(Modifier.fillMaxSize())
        }
    }

    /** The old players' record and clover covers, drawn by their own parts so they look the same. */
    private fun recordStyle(node: ResolvedNode): com.convx.music.ui.player.PlayerCoverStyle? =
        when (node.node.string("shape", "rounded")) {
            SHAPE_VINYL -> com.convx.music.ui.player.VinylCoverStyle
            SHAPE_CLOVER -> com.convx.music.ui.player.CloverCoverStyle
            else -> null
        }

    const val SHAPE_VINYL = "vinyl"
    const val SHAPE_CLOVER = "clover"
    const val SHAPE_REELS = "reels"
    const val SHAPE_VIDEO = "video"
    const val SHAPE_CUTOUT = "cutout"
    const val SHAPE_DIAL_RECORD = "dial_record"

    internal fun coverShapeFor(node: ResolvedNode): Shape = coverShape(node)

    private fun shapeOf(node: ResolvedNode) = node.node.string("shape", "rounded")

    /** Tape reels and a cut-out cover aren't a picture a thumbnail can grow into. */
    internal fun canFly(node: ResolvedNode): Boolean = shapeOf(node) != SHAPE_REELS && shapeOf(node) != SHAPE_CUTOUT

    /** Just the picture in a plain frame, so the flying cover is exactly what it lands on. */
    internal fun isPlainCover(node: ResolvedNode): Boolean =
        node.band != Band.Stage && shapeOf(node) in setOf("rounded", "circle", "square")

    private fun coverShape(node: ResolvedNode): Shape = when {
        node.band == Band.Stage -> RectangleShape
        node.node.string("shape", "rounded") == "circle" -> CircleShape
        node.node.string("shape", "rounded") == "square" -> RectangleShape
        node.node.string("shape", "rounded") == SHAPE_CUTOUT -> CutoutShape
        else -> RoundedCornerShape(node.node.float("corner", 16f).dp)
    }

    private const val SKIP_WAIT_MS = 1_500L
}

// The shader morph needs the full artwork pipeline; until then an automix cross-fades for its length.
private fun TrackTransitionStyle.forCanvas(): TrackTransitionStyle =
    if (this == TrackTransitionStyle.Automix) TrackTransitionStyle.Crossfade else this

@Composable
private fun Cover(url: String?, shape: Shape, modifier: Modifier = Modifier, pose: () -> CoverPose) {
    val bounds = modifier.fillMaxSize()
            .graphicsLayer {
                val p = pose()
                translationX = p.dx * size.width
                scaleX = p.scale
                scaleY = p.scale
                alpha = p.alpha
                rotationZ = p.rotation
            }
            .clip(shape)
    val bitmaps = LocalPageArtworkBitmaps.current
    if (bitmaps != null && LocalPageArtwork.current) {
        ThumbnailImage(url?.resize(1200, 1200), true, bounds, morphOnChange = false, bitmapStore = bitmaps)
    } else {
        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = bounds)
    }
}

/**
 * A hero cover: a square across the top of the screen whose lower part dissolves into whatever
 * background is behind it, so it works on every player background.
 */
private fun Modifier.heroSquare(): Modifier = this
    .fillMaxWidth()
    .aspectRatio(1f, matchHeightConstraintsFirst = false)
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                HeroFadeFrom to androidx.compose.ui.graphics.Color.Black,
                1f to androidx.compose.ui.graphics.Color.Transparent,
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

// Where the hero cover starts dissolving, from the top of its square.
private const val HeroFadeFrom = 0.55f

/**
 * The song's video in the cover's place, kept in time with the song, while the player is open.
 * Returns false (and draws nothing) when the song has no video, so the cover is drawn instead.
 */
@Composable
private fun VideoCover(node: ResolvedNode, context: ElementContext): Boolean {
    val connection = context.connection
    val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
    val playing by connection.isPlaying.collectAsStateWithLifecycle()
    val collapsed by androidx.compose.runtime.remember {
        androidx.compose.runtime.derivedStateOf { com.convx.music.ui.player.PlayerMorph.progress < VideoOpenFrom }
    }
    val video = com.convx.music.ui.player.rememberClassicVideo(connection, metadata, playing, collapsed, isPreviewOnly = false)
    LaunchedEffect(video.canWatch, metadata?.id) {
        if (video.canWatch && !video.watch) video.select(true)
    }
    val stream = video.stream ?: return false
    if (!video.active) return false
    Box(Modifier.fillMaxSize().clip(ArtworkElement.coverShapeFor(node))) {
        com.convx.music.ui.player.YouTubeVideoPane(
            stream = stream,
            connection = connection,
            videoController = video.controller,
            visible = !collapsed,
            onClose = { video.select(false) },
        )
        if (LocalPageArtwork.current) {
            Box(Modifier.matchParentSize().auxiliaryArtworkMorph()) {
                if (auxiliaryArtworkTransitionRunning()) ThumbnailImage(
                    metadata?.thumbnailUrl?.resize(1200, 1200), true, Modifier.fillMaxSize(),
                    bitmapStore = LocalPageArtworkBitmaps.current,
                )
            }
        }
    }
    return true
}

// The video only plays once the player is mostly open.
private const val VideoOpenFrom = 0.6f

