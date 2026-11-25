/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.convx.music.constants.PlayerBackgroundStyle
import com.convx.music.constants.PlayerGradientStopsKey
import com.convx.music.constants.PlayerStaticColorKey
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.theme.decodeGradientStops
import com.convx.music.utils.rememberPreference

/**
 * The Apple-style player's colours for the current background: ink for controls and text, the
 * quieter tiers, and whether controls are drawn with the additive chrome glow.
 */
@Immutable
data class V2Tones(
    val primary: Color,
    val secondary: Color,
    val time: Color,
    val artistLabel: Color,
    val surface: Color,
    val additiveChrome: Boolean,
    val vibrantTimeline: Boolean,
)

@Composable
internal fun rememberV2Tones(playerBackground: PlayerBackgroundStyle, referenceGradient: NowPlayingGradient?): V2Tones {
    val staticColorInt by rememberPreference(PlayerStaticColorKey, defaultValue = 0xFF1A1A1A.toInt())
    val gradientStopsRaw by rememberPreference(PlayerGradientStopsKey, defaultValue = "")
    val gradientStops = remember(gradientStopsRaw) { decodeGradientStops(gradientStopsRaw) }
    val flatOnColor = remember(playerBackground, staticColorInt, gradientStops) {
        val luminance = when (playerBackground) {
            PlayerBackgroundStyle.CUSTOM_GRADIENT ->
                gradientStops.map { it.luminance() }.average().toFloat()
            else -> Color(staticColorInt).luminance()
        }
        if (luminance > 0.5f) Color.Black else Color.White
    }

    val adaptivePrimary by animateColorAsState(
        targetValue = when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> AppTheme.colorScheme.onSurface
            PlayerBackgroundStyle.BLUR,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.GLOW_ANIMATED,
            PlayerBackgroundStyle.APPLE_MUSIC,
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.FLUID_MESH,
            PlayerBackgroundStyle.GLASS -> Color.White
            PlayerBackgroundStyle.STATIC,
            PlayerBackgroundStyle.CUSTOM_GRADIENT -> flatOnColor
        },
        label = "adaptivePrimary"
    )
    val additiveChrome = adaptivePrimary.luminance() > 0.5f
    val referenceBackground = playerBackground == PlayerBackgroundStyle.APPLE_MUSIC ||
        playerBackground == PlayerBackgroundStyle.GRADIENT
    // Avoid color dodge on nearly black artwork, where it produces no visible contrast.
    // Chrome stays on while the gradient is still loading; waiting for it dropped the seek bar to plain
    // white for a second every time the controls came back.
    val vibrantTimeline = additiveChrome && (!referenceBackground || (referenceGradient?.let {
        Color(it.top).luminance() > 0.025f && Color(it.bottom).luminance() > 0.008f
    } ?: true))
    val adaptiveSecondary by animateColorAsState(
        targetValue = when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> AppTheme.colorScheme.onSurfaceVariant
            PlayerBackgroundStyle.BLUR -> Color.White.copy(alpha = FlamingoSecondaryAlpha)
            PlayerBackgroundStyle.GRADIENT -> Color.White.copy(alpha = FlamingoSecondaryAlpha)
            PlayerBackgroundStyle.GLOW_ANIMATED -> Color.White.copy(alpha = FlamingoSecondaryAlpha)
            PlayerBackgroundStyle.APPLE_MUSIC -> Color.White.copy(alpha = FlamingoSecondaryAlpha)
            PlayerBackgroundStyle.LIVE_MESH -> Color.White.copy(alpha = FlamingoSecondaryAlpha)
            PlayerBackgroundStyle.FLUID_MESH -> Color.White.copy(alpha = FlamingoSecondaryAlpha)
            PlayerBackgroundStyle.GLASS -> Color.White.copy(alpha = FlamingoSecondaryAlpha)
            PlayerBackgroundStyle.STATIC,
            PlayerBackgroundStyle.CUSTOM_GRADIENT -> flatOnColor.copy(alpha = FlamingoSecondaryAlpha)
        },
        label = "adaptiveSecondary"
    )
    // Use lower contrast for playback time labels than for track metadata.
    val adaptiveTime = if (additiveChrome) {
        Color.White.copy(alpha = FlamingoTimeAlpha)
    } else {
        adaptiveSecondary
    }
    // Artist text is real metadata, not decorative chrome: color-dodge on the
    // grey ink disappears over dark artwork. Keep a strong contrast-safe tier.
    val artistLabelColor = if (additiveChrome) adaptivePrimary.copy(alpha = 0.78f) else adaptiveSecondary
    val adaptiveSurface by animateColorAsState(
        targetValue = when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> AppTheme.colorScheme.surfaceVariant
            PlayerBackgroundStyle.BLUR,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.GLOW_ANIMATED,
            PlayerBackgroundStyle.APPLE_MUSIC,
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.FLUID_MESH,
            PlayerBackgroundStyle.GLASS -> Color.White.copy(alpha = 0.2f)
            PlayerBackgroundStyle.STATIC,
            PlayerBackgroundStyle.CUSTOM_GRADIENT -> flatOnColor.copy(alpha = 0.2f)
        },
        label = "adaptiveSurface"
    )
    return V2Tones(
        primary = adaptivePrimary,
        secondary = adaptiveSecondary,
        time = adaptiveTime,
        artistLabel = artistLabelColor,
        surface = adaptiveSurface,
        additiveChrome = additiveChrome,
        vibrantTimeline = vibrantTimeline,
    )
}

/** Reference utility icons and elapsed/remaining labels use the secondary tier. */
private const val FlamingoSecondaryAlpha = 0.35f

/** Elapsed/remaining under the seek bar, quieter again than the artist line. */
private const val FlamingoTimeAlpha = 0.3f
