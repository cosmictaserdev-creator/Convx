package com.convx.music.ui.player

import androidx.compose.runtime.staticCompositionLocalOf
import com.convx.music.constants.PlayerBackgroundStyle
import com.convx.player.engine.look.LegacyDesign
import com.convx.player.engine.look.PlayerLook

internal data class PlayerBackgroundChoice(
    val style: PlayerBackgroundStyle,
    val color: Int,
    val stops: String,
    val angle: Float,
)

internal data class PlayerPreviewOverrides(
    val legacy: LegacyDesign,
    val background: PlayerBackgroundChoice,
    val look: PlayerLook? = null,
)

/** Scoped by the chosen layout, so the cover and its header always agree. */
internal val LocalClassicArtwork = staticCompositionLocalOf<com.convx.music.constants.PlayerArtworkStyle?> { null }

internal val LocalPlayerPreview = staticCompositionLocalOf<PlayerPreviewOverrides?> { null }
