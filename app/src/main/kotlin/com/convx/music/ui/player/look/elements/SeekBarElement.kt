/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import com.convx.player.engine.action.ActionOrigin
import com.convx.music.ui.player.look.LocalPlayerTones
import com.convx.music.ui.player.look.OPEN_AUDIO_QUALITY
import com.convx.music.ui.player.upright
import com.convx.music.ui.player.V2SeekSection
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.convx.music.LocalListenTogetherManager
import com.convx.music.R
import com.convx.music.ui.component.PlayerSliderTrack
import com.convx.music.ui.component.ScrollingWaveformSeekBar
import com.convx.music.ui.component.WavySlider
import com.convx.music.ui.component.rememberPlaybackFraction
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.player.customize.PlayerIconSlot
import com.convx.music.ui.player.customize.rememberPlayerIcon
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.ElementRenderer
import com.convx.music.ui.player.look.color
import com.convx.music.ui.player.look.float
import com.convx.music.ui.theme.PlayerSliderColors
import com.convx.player.engine.grid.Axis
import com.convx.player.engine.layout.ResolvedNode

/**
 * Every seek bar style the app has. The styles from the classic player are its own renderers,
 * so they look and behave exactly the same; placed upright, any of them is turned to stand vertically.
 */
object SeekBarElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val connection = context.connection
        val playing by connection.isEffectivelyPlaying.collectAsStateWithLifecycle()
        val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
        val canControl = LocalListenTogetherManager.current?.canControl?.collectAsStateWithLifecycle(initialValue = true)
        val enabled = context.interactive && canControl?.value != false
        val fraction = rememberPlaybackFraction(connection.player, playing && context.interactive)
        var dragged by remember { mutableStateOf<Float?>(null) }
        val tones = com.convx.music.ui.player.look.LocalPlayerTones.current
        val color = node.node.color("color", tones?.primary ?: AppTheme.colorScheme.onSurface)
        val vertical = node.axis == Axis.Vertical

        fun seek(target: Float) {
            val duration = connection.player.duration
            if (enabled && duration > 0) connection.seekTo((duration * target.coerceIn(0f, 1f)).toLong())
        }

        if (node.node.variant == VARIANT_V2) {
            V2Seek(context, vertical, enabled)
            return
        }
        val label = stringResource(R.string.seek_bar_description)
        if (node.node.variant == VARIANT_DIAL) {
            DialSeek(context, { fraction.value }, color, enabled, ::seek)
            return
        }
        if (node.node.variant == VARIANT_GAUGE) {
            GaugeSeek({ fraction.value }, color, color.copy(alpha = 0.22f), label, ::seek)
            return
        }
        if (node.node.variant == VARIANT_PIXEL) {
            PixelSeek({ fraction.value }, metadata?.id.hashCode(), color, color.copy(alpha = 0.2f), label, ::seek)
            return
        }
        val shown = { dragged ?: fraction.value }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(if (vertical) Modifier.upright() else Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (node.node.variant) {
                    VARIANT_DEFAULT -> Slider(
                        value = shown(),
                        onValueChange = { if (enabled) dragged = it },
                        onValueChangeFinished = { dragged?.let(::seek); dragged = null },
                        enabled = enabled,
                        colors = PlayerSliderColors.getSliderColors(color),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    VARIANT_WAVY -> WavySlider(
                        value = shown(),
                        onValueChange = { if (enabled) dragged = it },
                        onValueChangeFinished = { dragged?.let(::seek); dragged = null },
                        enabled = enabled,
                        colors = PlayerSliderColors.getSliderColors(color),
                        isPlaying = playing,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    VARIANT_SLIM -> SlimSeekBar(shown(), enabled, color, onDrag = { dragged = it }, onRelease = { dragged?.let(::seek); dragged = null })
                    VARIANT_WAVEFORM -> {
                        val colors = PlayerSliderColors.getSliderColors(color)
                        ScrollingWaveformSeekBar(
                            progress = shown,
                            onSeek = ::seek,
                            playedColor = colors.activeTrackColor,
                            trackColor = colors.inactiveTrackColor,
                            seed = metadata?.id.hashCode(),
                            totalBars = 160,
                            visibleBars = 44,
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                        )
                    }
                    else -> AxisSlider(
                        value = shown,
                        vertical = false,
                        color = color,
                        thickness = node.node.float("thickness", 6f).dp,
                        label = stringResource(R.string.seek_bar_description),
                        onCommit = ::seek,
                    )
                }
            }
        }
    }

    const val VARIANT_V2 = "v2"
    const val VARIANT_STRAIGHT = "straight"
    const val VARIANT_DEFAULT = "default"
    const val VARIANT_WAVY = "wavy"
    const val VARIANT_SLIM = "slim"
    const val VARIANT_WAVEFORM = "waveform"
    const val VARIANT_GAUGE = "gauge"
    const val VARIANT_DIAL = "dial"
    const val VARIANT_PIXEL = "pixel"
}

@Composable
private fun SlimSeekBar(value: Float, enabled: Boolean, color: Color, onDrag: (Float) -> Unit, onRelease: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val dragging by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val trackHeight by animateDpAsState(
        targetValue = if (dragging || pressed) 16.dp else 10.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "trackHeight",
    )
    Slider(
        value = value,
        onValueChange = { if (enabled) onDrag(it) },
        onValueChangeFinished = onRelease,
        enabled = enabled,
        interactionSource = interaction,
        thumb = {
            val seekThumb = rememberPlayerIcon(PlayerIconSlot.SEEK_THUMB)
            if (seekThumb.isCustom) {
                Image(seekThumb.painter, contentDescription = null, colorFilter = seekThumb.colorFilterFor(color), modifier = Modifier.size(18.dp))
            } else {
                Spacer(Modifier.size(0.dp))
            }
        },
        track = { state -> PlayerSliderTrack(sliderState = state, trackHeight = trackHeight, colors = PlayerSliderColors.getSliderColors(color)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The Apple-style player's own seek section: the bar, both times and the quality chip. */
@Composable
private fun V2Seek(context: ElementContext, vertical: Boolean, enabled: Boolean) {
    val tones = LocalPlayerTones.current ?: return
    val connection = context.connection
    val playing by connection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(playing) {
        while (isActive) {
            position = connection.player.currentPosition.coerceAtLeast(0L)
            duration = connection.player.duration.takeIf { it > 0 } ?: 0L
            delay(if (playing) 50L else 500L)
        }
    }
    Column(
        Modifier.fillMaxSize().then(if (vertical) Modifier.upright() else Modifier),
        verticalArrangement = Arrangement.Center,
    ) {
        V2SeekSection(
            positionProvider = { scrubbing ?: position },
            durationProvider = { duration },
            enabled = enabled,
            onScrub = { scrubbing = it },
            onScrubEnd = {
                scrubbing?.let { target ->
                    connection.seekTo(target)
                    position = target
                }
                scrubbing = null
            },
            additiveChrome = tones.vibrantTimeline,
            activeColor = tones.primary,
            timeColor = if (tones.vibrantTimeline) tones.time else tones.primary.copy(alpha = 0.65f),
            playerConnection = connection,
            onOpenQualitySettings = { context.actions.dispatch(OPEN_AUDIO_QUALITY, ActionOrigin(null)) },
        )
    }
}
