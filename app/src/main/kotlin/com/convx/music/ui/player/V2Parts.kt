/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.convx.music.R
import com.convx.music.playback.PlayerConnection
import com.convx.music.ui.component.PlayerSliderTrack
import com.convx.music.ui.component.SymbolIcon
import com.convx.music.ui.component.sf
import com.convx.music.ui.player.customize.AnimatedPlayerGlyph
import com.convx.music.ui.player.customize.PlayerGlyph
import com.convx.music.ui.player.customize.PlayerIconSlot
import com.convx.music.ui.utils.flamingoChrome

/**
 * The Apple-style player's previous / play-pause / next, with its press discs, glyph motion and
 * custom icons. [vertical] stacks them for a look that stands the controls up the side.
 *
 * @param registerMorphTargets the main player's controls report where they are so the mini
 *   player's buttons can fly to them; a second copy (an editor preview) must not.
 */
@Composable
internal fun V2TransportRow(
    tones: V2Tones,
    playerConnection: PlayerConnection,
    isListenTogetherGuest: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    glyphPlaying: Boolean,
    isMuted: Boolean,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    registerMorphTargets: Boolean = true,
) {
    val additiveChrome = tones.additiveChrome
    val adaptivePrimary = tones.primary
    val chrome = Modifier
        .flamingoChrome(additiveChrome)
        .graphicsLayer { if (additiveChrome) alpha = ADDITIVE_CHROME_CONTENT_ALPHA }
    val previous: @Composable () -> Unit = {
        val previousInteraction = remember { MutableInteractionSource() }
        IconButton(
            onClick = { if (!isListenTogetherGuest && canSkipPrevious) playerConnection.requestSkip(forward = false) },
            enabled = !isListenTogetherGuest && canSkipPrevious,
            interactionSource = previousInteraction,
            modifier = Modifier
                .size(61.dp)
                .transportPressDisc(previousInteraction, adaptivePrimary.copy(alpha = 0.16f))
                .alpha(if (isListenTogetherGuest || !canSkipPrevious) 0.4f else 1f),
        ) {
            PlayerGlyph(
                slot = PlayerIconSlot.V2_PREVIOUS,
                fallback = R.drawable.flamingo_rewind,
                tint = adaptivePrimary,
                modifier = Modifier.size(44.dp).skipGlyphPress(previousInteraction, direction = -1f),
                contentDescription = "Previous",
            )
        }
    }
    val playPause: @Composable () -> Unit = {
        val playInteraction = remember { MutableInteractionSource() }
        IconButton(
            onClick = {
                if (isListenTogetherGuest) {
                    playerConnection.toggleMute()
                } else {
                    playerConnection.togglePlayPause()
                }
            },
            interactionSource = playInteraction,
            modifier = Modifier
                .size(72.dp)
                .then(if (registerMorphTargets) Modifier.registerFullPlayRect() else Modifier)
                .transportPressDisc(playInteraction, adaptivePrimary.copy(alpha = 0.16f)),
        ) {
            if (isListenTogetherGuest) {
                SymbolIcon(
                    symbol = if (isMuted) sf("speaker.slash.fill") else sf("speaker.wave.3.fill"),
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    size = 38.5.dp,
                    tint = adaptivePrimary,
                )
            } else {
                AnimatedPlayerGlyph(
                    modifier = Modifier.playGlyphPress(playInteraction),
                    isPlaying = glyphPlaying,
                    playSlot = PlayerIconSlot.V2_PLAY,
                    pauseSlot = PlayerIconSlot.V2_PAUSE,
                    playFallback = R.drawable.flamingo_play,
                    pauseFallback = R.drawable.flamingo_pause,
                    tint = adaptivePrimary,
                    playSize = 44.dp,
                    pauseSize = 44.dp,
                    playDescription = "Play",
                    pauseDescription = "Pause",
                )
            }
        }
    }
    val next: @Composable () -> Unit = {
        val nextInteraction = remember { MutableInteractionSource() }
        IconButton(
            onClick = { if (!isListenTogetherGuest && canSkipNext) playerConnection.requestSkip(forward = true) },
            enabled = !isListenTogetherGuest && canSkipNext,
            interactionSource = nextInteraction,
            modifier = Modifier
                .size(61.dp)
                .then(if (registerMorphTargets) Modifier.registerFullNextRect() else Modifier)
                .transportPressDisc(nextInteraction, adaptivePrimary.copy(alpha = 0.16f))
                .alpha(if (isListenTogetherGuest || !canSkipNext) 0.4f else 1f),
        ) {
            PlayerGlyph(
                slot = PlayerIconSlot.V2_NEXT,
                fallback = R.drawable.flamingo_fforward,
                tint = adaptivePrimary,
                modifier = Modifier.size(44.dp).skipGlyphPress(nextInteraction, direction = 1f),
                contentDescription = "Next",
            )
        }
    }
    if (vertical) {
        Column(
            modifier = modifier.then(chrome),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            previous()
            Spacer(Modifier.weight(1f))
            playPause()
            Spacer(Modifier.weight(1f))
            next()
        }
    } else {
        Row(
            modifier = modifier.then(chrome),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            previous()
            Spacer(Modifier.weight(1f))
            playPause()
            Spacer(Modifier.weight(1f))
            next()
        }
    }
}

/**
 * The Apple-style player's volume row: quiet and loud level glyphs around a slim track that
 * thickens under the finger. [vertical] stands it up, loud at the top.
 */
@Composable
internal fun V2VolumeRow(
    tones: V2Tones,
    volume: Float,
    enabled: Boolean,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val adaptivePrimary = tones.primary
    val volumeInteraction = remember { MutableInteractionSource() }
    val volumeDragged by volumeInteraction.collectIsDraggedAsState()
    val volumePressed by volumeInteraction.collectIsPressedAsState()
    val volumeActive = volumeDragged || volumePressed
    var dragVolume by remember { mutableFloatStateOf(volume) }
    LaunchedEffect(volume) { if (!volumeActive) dragVolume = volume }
    val shownVolume = if (volumeActive) dragVolume else volume
    val volumeTrackHeight by animateDpAsState(
        targetValue = if (volumeActive) 14.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f),
        label = "v2VolumeTrackHeight",
    )
    val chrome = Modifier
        .flamingoChrome(tones.additiveChrome, bleed = 8.dp)
        .graphicsLayer { if (tones.additiveChrome) alpha = ADDITIVE_CHROME_CONTENT_ALPHA }
    val slider: @Composable (Modifier) -> Unit = { sliderModifier ->
        Slider(
            value = shownVolume,
            onValueChange = { newValue ->
                if (enabled) {
                    dragVolume = newValue
                    onVolumeChange(newValue)
                }
            },
            modifier = sliderModifier,
            enabled = enabled,
            interactionSource = volumeInteraction,
            thumb = { Spacer(Modifier.size(0.dp)) },
            track = { sliderState ->
                PlayerSliderTrack(
                    sliderState = sliderState,
                    colors = SliderDefaults.colors(
                        activeTrackColor = adaptivePrimary.copy(alpha = 0.7f),
                        inactiveTrackColor = adaptivePrimary.copy(alpha = 0.15f),
                    ),
                    trackHeight = volumeTrackHeight,
                    showAutomix = false,
                )
            },
        )
    }
    if (vertical) {
        Column(modifier.then(chrome), horizontalAlignment = Alignment.CenterHorizontally) {
            PlayerVolumeGlyph(level = shownVolume, tint = adaptivePrimary)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { slider(Modifier.upright()) }
            Spacer(Modifier.height(8.dp))
            PlayerQuietVolumeGlyph(level = shownVolume, tint = adaptivePrimary)
        }
    } else {
        Row(modifier.then(chrome), verticalAlignment = Alignment.CenterVertically) {
            // The glyphs keep their slot size while the track grows; scaling them clipped the row edges.
            PlayerQuietVolumeGlyph(level = shownVolume, tint = adaptivePrimary)
            Spacer(Modifier.width(8.dp))
            slider(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            PlayerVolumeGlyph(level = shownVolume, tint = adaptivePrimary)
        }
    }
}

/** Lays a horizontal control out along the height and turns it to fill from the bottom; touches turn with it. */
internal fun Modifier.upright(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        Constraints(minWidth = constraints.maxHeight, maxWidth = constraints.maxHeight, minHeight = 0, maxHeight = constraints.maxWidth),
    )
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeWithLayer(
            x = (constraints.maxWidth - placeable.width) / 2,
            y = (constraints.maxHeight - placeable.height) / 2,
        ) { rotationZ = -90f }
    }
}

// The additive chrome keeps the reference's content opacity; dimming it again would double the fade.
private const val ADDITIVE_CHROME_CONTENT_ALPHA = 1f
