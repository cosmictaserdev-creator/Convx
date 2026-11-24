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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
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
        val enabled = canControl?.value != false
        val fraction = rememberPlaybackFraction(connection.player, playing)
        var dragged by remember { mutableStateOf<Float?>(null) }
        val color = node.node.color("color", AppTheme.colorScheme.onSurface)
        val vertical = node.axis == Axis.Vertical

        fun seek(target: Float) {
            val duration = connection.player.duration
            if (enabled && duration > 0) connection.seekTo((duration * target.coerceIn(0f, 1f)).toLong())
        }

        val shown = { dragged ?: fraction.value }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.standUpright(vertical), contentAlignment = Alignment.Center) {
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

    const val VARIANT_STRAIGHT = "straight"
    const val VARIANT_DEFAULT = "default"
    const val VARIANT_WAVY = "wavy"
    const val VARIANT_SLIM = "slim"
    const val VARIANT_WAVEFORM = "waveform"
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

/** Lays a horizontal control out along the height and turns it, so it fills from the bottom up and touches turn with it. */
private fun Modifier.standUpright(vertical: Boolean): Modifier = if (!vertical) fillMaxSize() else layout { measurable, constraints ->
    val turned = Constraints(
        minWidth = constraints.maxHeight,
        maxWidth = constraints.maxHeight,
        minHeight = 0,
        maxHeight = constraints.maxWidth,
    )
    val placeable = measurable.measure(turned)
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeWithLayer(
            x = (constraints.maxWidth - placeable.width) / 2,
            y = (constraints.maxHeight - placeable.height) / 2,
        ) { rotationZ = -90f }
    }
}
