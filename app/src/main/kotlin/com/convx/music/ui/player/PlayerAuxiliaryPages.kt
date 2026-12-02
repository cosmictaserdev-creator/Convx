package com.convx.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.convx.music.constants.ReduceDynamicBlurKey
import com.convx.music.ui.utils.Motion
import com.convx.music.ui.utils.resize
import com.convx.music.utils.rememberPreference

/** Keeps the outgoing pane alive while returning to the classic cover. */
@Stable
class PlayerAuxiliaryPageState : MutableState<PlayerInternalState> {
    var showing by mutableStateOf(false)
        private set
    private var retainedPage by mutableStateOf(PlayerInternalState.QUEUE)

    override var value: PlayerInternalState
        get() = retainedPage
        set(page) {
            showing = page != PlayerInternalState.COVER
            if (showing) retainedPage = page
        }

    fun toggle(page: PlayerInternalState) {
        value = if (showing && value == page) PlayerInternalState.COVER else page
    }

    override fun component1() = value
    override fun component2(): (PlayerInternalState) -> Unit = { value = it }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalAuxiliaryArtworkScope = compositionLocalOf<SharedTransitionScope?> { null }
internal val LocalAuxiliaryVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

private val LocalAuxiliaryReducedMotion = compositionLocalOf { false }
internal val LocalPageArtworkBitmaps = compositionLocalOf<com.convx.artwork.ArtworkBitmapStore?> { null }

@Composable
internal fun playerPageMotionReduced(): Boolean {
    val reduceMotion by rememberPreference(ReduceDynamicBlurKey, false)
    return reduceMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()
}

/** Connects the cover and header inside the same shared transition layout. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun SharedTransitionScope.playerPageArtwork(
    modifier: Modifier,
    visibility: AnimatedVisibilityScope,
    reduced: Boolean,
): Modifier = modifier.sharedElement(
    sharedContentState = rememberSharedContentState("player-page-artwork"),
    animatedVisibilityScope = visibility,
    boundsTransform = { _, _ -> Motion.gate(reduced, Motion.artwork()) },
    zIndexInOverlay = 1f,
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.auxiliaryArtworkMorph(): Modifier {
    val shared = LocalAuxiliaryArtworkScope.current ?: return this
    val visibility = LocalAuxiliaryVisibilityScope.current ?: return this
    return shared.playerPageArtwork(
        this,
        visibility,
        LocalAuxiliaryReducedMotion.current,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.auxiliaryBoundsMorph(key: String, inOverlay: Boolean = true): Modifier {
    val shared = LocalAuxiliaryArtworkScope.current ?: return this
    val visibility = LocalAuxiliaryVisibilityScope.current ?: return this
    val reduced = LocalAuxiliaryReducedMotion.current
    return with(shared) {
        this@auxiliaryBoundsMorph.sharedBounds(
            rememberSharedContentState("classic-player-$key"),
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> Motion.gate(reduced, Motion.artwork()) },
            renderInOverlayDuringTransition = inOverlay,
            zIndexInOverlay = 2f,
        )
    }
}

@Composable
internal fun auxiliaryArtworkTransitionRunning(): Boolean =
    LocalAuxiliaryVisibilityScope.current?.transition?.let {
        it.currentState != it.targetState
    } == true

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PlayerAuxiliaryPages(content: @Composable () -> Unit) {
    val reduced = playerPageMotionReduced()
    val bitmaps = remember { com.convx.artwork.ArtworkBitmapStore() }
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalAuxiliaryArtworkScope provides this,
            LocalAuxiliaryReducedMotion provides reduced,
            LocalPageArtworkBitmaps provides bitmaps,
            content = content,
        )
    }
}

internal fun AnimatedContentTransitionScope<PlayerInternalState>.playerPageTransform(
    reduced: Boolean,
    fadeOnly: Boolean,
): ContentTransform {
    val fadeEnter = fadeIn(Motion.gate(reduced, Motion.artwork()))
    val fadeExit = fadeOut(Motion.gate(reduced, Motion.artwork()))
    val scale = !reduced && !fadeOnly &&
        (initialState == PlayerInternalState.COVER || targetState == PlayerInternalState.COVER)
    val enter = if (scale) fadeEnter + scaleIn(Motion.artwork(), initialScale = 0.95f) else fadeEnter
    val exit = if (scale) fadeExit + scaleOut(Motion.artwork(), targetScale = 0.97f) else fadeExit
    return enter.togetherWith(exit).using(SizeTransform(clip = false)).apply {
        targetContentZIndex = if (targetState == PlayerInternalState.COVER) 0f else 1f
    }
}

internal fun AnimatedContentScope.playerPageBodyMotion(modifier: Modifier, reduced: Boolean): Modifier {
    val enter = fadeIn(Motion.gate(reduced, Motion.appear()))
    val exit = fadeOut(Motion.gate(reduced, Motion.appearExit()))
    return modifier.animateEnterExit(
        enter = if (reduced) enter else enter + slideInVertically(Motion.appear()) { it },
        exit = if (reduced) exit else exit + slideOutVertically(Motion.appearExit()) { it },
    )
}

/** Places the shared page in the classic artwork slot or over the engine's full canvas. */
@Composable
internal fun PlayerPageRegion(
    pages: PlayerAuxiliaryPageState,
    modifier: Modifier = Modifier,
    fadeOnly: Boolean = false,
    cover: @Composable () -> Unit,
    header: @Composable () -> Unit,
    page: @Composable (PlayerInternalState) -> Unit,
) {
    val reduced = LocalAuxiliaryReducedMotion.current
    AnimatedContent(
        targetState = if (pages.showing) pages.value else PlayerInternalState.COVER,
        transitionSpec = { playerPageTransform(reduced, fadeOnly) },
        modifier = modifier.fillMaxSize(),
        label = "player-pages",
    ) { target ->
        CompositionLocalProvider(LocalAuxiliaryVisibilityScope provides this) {
            if (target == PlayerInternalState.COVER) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { cover() }
            } else {
                Column(Modifier.fillMaxSize()) {
                    header()
                    Box(playerPageBodyMotion(Modifier.weight(1f).fillMaxWidth(), reduced)) {
                        page(target)
                    }
                }
            }
        }
    }
}

/** The small cover at the top of a page: the same style as the big one, tapping it goes back. */
@Composable
internal fun PlayerPageHeader(
    artworkUrl: String?,
    mediaId: String?,
    coverStyle: PlayerCoverStyle,
    isPlaying: Boolean,
    cropArtwork: Boolean,
    title: String,
    artist: String,
    textColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    actions: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val rotation = rememberCoverRotation(coverStyle, isPlaying)
    val coverShape = coverStyle.shape(7.dp)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .coverMorph(coverStyle)
                .size(60.dp)
                .fullArtworkMorphTarget(
                    cornerRadiusPx = with(androidx.compose.ui.platform.LocalDensity.current) { 7.dp.toPx() },
                    travels = coverStyle == CardCoverStyle,
                    videoPoster = false,
                )
                .graphicsLayer { rotationZ = rotation.value }
                .clip(coverShape)
                .graphicsLayer { rotationZ = if (coverStyle.artSpinsWithShape) 0f else -rotation.value }
                .clickable(onClickLabel = androidx.compose.ui.res.stringResource(com.convx.music.R.string.now_playing), onClick = onClick),
        ) {
            ThumbnailImage(
                artworkUri = artworkUrl?.resize(1200, 1200),
                cropArtwork = cropArtwork,
                crossfadeMillis = 300,
                contentKey = mediaId,
                bitmapStore = LocalPageArtworkBitmaps.current,
                modifier = Modifier.fillMaxSize(),
            )
            coverStyle.Decoration(Modifier.fillMaxSize())
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            com.convx.music.ui.ios.compat.Text(
                text = title,
                style = com.convx.music.ui.ios.compat.AppTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.auxiliaryBoundsMorph("title"),
            )
            com.convx.music.ui.ios.compat.Text(
                text = artist,
                style = com.convx.music.ui.ios.compat.AppTheme.typography.titleMedium,
                color = textColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.auxiliaryBoundsMorph("artist", inOverlay = false),
            )
        }
        Row(
            modifier = Modifier.auxiliaryBoundsMorph("actionButtons"),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions()
        }
    }
}
