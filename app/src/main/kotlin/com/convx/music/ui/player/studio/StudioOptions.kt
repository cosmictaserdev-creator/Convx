/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.convx.music.R
import com.convx.music.ui.player.look.elements.SeekBarElement
import com.convx.music.ui.player.look.elements.ActionTileElement.VARIANT_GLYPH
import com.convx.music.ui.player.look.elements.ActionTileElement.VARIANT_TILE
import com.convx.player.engine.action.ActionCategory
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.motion.EntranceStyle
import com.convx.player.engine.motion.SpringToken

/** One choice in the inspector: what's stored, and what it's called. */
data class StudioChoice(val value: String, @StringRes val label: Int)

/** What the studio can say about and offer for each kind of element. */
object StudioOptions {
    @StringRes
    fun nameOf(type: String): Int = when (type) {
        ElementTypes.ARTWORK -> R.string.studio_el_artwork
        ElementTypes.TRACK_INFO -> R.string.studio_el_track_info
        ElementTypes.SEEK_BAR -> R.string.studio_el_seek_bar
        ElementTypes.PLAY_PAUSE -> R.string.studio_el_play_pause
        ElementTypes.TRANSPORT -> R.string.studio_el_transport
        ElementTypes.ACTION -> R.string.studio_el_action
        ElementTypes.LYRICS -> R.string.studio_el_lyrics
        ElementTypes.VOLUME -> R.string.studio_el_volume
        ElementTypes.UP_NEXT -> R.string.studio_el_up_next
        else -> R.string.studio_el_background
    }

    /** The node's looks, stored in its variant. */
    fun variants(type: String): List<StudioChoice> = when (type) {
        ElementTypes.SEEK_BAR -> listOf(
            StudioChoice(SeekBarElement.VARIANT_V2, R.string.studio_seek_v2),
            StudioChoice(SeekBarElement.VARIANT_DEFAULT, R.string.studio_seek_default),
            StudioChoice(SeekBarElement.VARIANT_STRAIGHT, R.string.studio_seek_straight),
            StudioChoice(SeekBarElement.VARIANT_WAVY, R.string.studio_seek_wavy),
            StudioChoice(SeekBarElement.VARIANT_SLIM, R.string.studio_seek_slim),
            StudioChoice(SeekBarElement.VARIANT_WAVEFORM, R.string.studio_seek_waveform),
            StudioChoice(SeekBarElement.VARIANT_GAUGE, R.string.studio_seek_gauge),
            StudioChoice(SeekBarElement.VARIANT_PIXEL, R.string.studio_seek_pixel),
            StudioChoice(SeekBarElement.VARIANT_DIAL, R.string.studio_dial),
        )
        ElementTypes.TRANSPORT -> listOf(
            StudioChoice("default", R.string.studio_transport_row),
            StudioChoice(com.convx.music.ui.player.look.elements.TransportElement.VARIANT_WHEEL, R.string.studio_transport_wheel),
            StudioChoice(com.convx.music.ui.player.look.elements.TransportElement.VARIANT_DIAL, R.string.studio_dial),
        )
        ElementTypes.ACTION -> listOf(
            StudioChoice(VARIANT_GLYPH, R.string.studio_action_glyph),
            StudioChoice(VARIANT_TILE, R.string.studio_action_tile),
            StudioChoice("dial_button", R.string.studio_dial),
        )
        ElementTypes.BACKGROUND -> listOf(
            StudioChoice("solid", R.string.studio_bg_solid),
            StudioChoice("blur", R.string.studio_bg_blur),
        )
        else -> emptyList()
    }

    /** Cover shapes, stored in the node's "shape". */
    val shapes = listOf(
        StudioChoice("rounded", R.string.studio_shape_rounded),
        StudioChoice("square", R.string.studio_shape_square),
        StudioChoice("circle", R.string.studio_shape_circle),
        StudioChoice(com.convx.music.ui.player.look.elements.ArtworkElement.SHAPE_VINYL, R.string.player_theme_vinyl),
        StudioChoice(com.convx.music.ui.player.look.elements.ArtworkElement.SHAPE_DIAL_RECORD, R.string.studio_dial),
        StudioChoice(com.convx.music.ui.player.look.elements.ArtworkElement.SHAPE_CLOVER, R.string.player_theme_clover),
        StudioChoice(com.convx.music.ui.player.look.elements.ArtworkElement.SHAPE_REELS, R.string.studio_shape_reels),
        StudioChoice(com.convx.music.ui.player.look.elements.ArtworkElement.SHAPE_CUTOUT, R.string.studio_shape_cutout),
        StudioChoice(com.convx.music.ui.player.look.elements.ArtworkElement.SHAPE_VIDEO, R.string.studio_shape_video),
    )

    /** Elements the gallery can add, with the variant each starts as. */
    val addable: List<Pair<String, String>> = listOf(
        ElementTypes.SEEK_BAR to SeekBarElement.VARIANT_V2,
        ElementTypes.VOLUME to "default",
        ElementTypes.TRACK_INFO to "default",
        ElementTypes.UP_NEXT to "default",
        ElementTypes.LYRICS to "default",
        ElementTypes.ARTWORK to "normal",
    )

    val entrances = listOf(
        EntranceStyle.Rise to R.string.studio_motion_rise,
        EntranceStyle.Fade to R.string.studio_motion_fade,
        EntranceStyle.Drop to R.string.studio_motion_drop,
        EntranceStyle.Zoom to R.string.studio_motion_zoom,
        EntranceStyle.SlideFromEdge to R.string.studio_motion_slide,
        EntranceStyle.Pop to R.string.studio_motion_pop,
        EntranceStyle.BlurIn to R.string.studio_motion_blur,
        EntranceStyle.None to R.string.studio_motion_none,
    )

    val springs = listOf(
        SpringToken.Smooth to R.string.studio_spring_smooth,
        SpringToken.Snappy to R.string.studio_spring_snappy,
        SpringToken.Bouncy to R.string.studio_spring_bouncy,
        SpringToken.Gentle to R.string.studio_spring_gentle,
    )

    @StringRes
    fun categoryName(category: ActionCategory): Int = when (category) {
        ActionCategory.Playback -> R.string.studio_cat_playback
        ActionCategory.Queue -> R.string.studio_cat_queue
        ActionCategory.Lyrics -> R.string.studio_cat_lyrics
        ActionCategory.Library -> R.string.studio_cat_library
        ActionCategory.Sound -> R.string.studio_cat_sound
        ActionCategory.Share -> R.string.studio_cat_share
        ActionCategory.Menu -> R.string.studio_cat_menu
    }

    /** Colours offered besides automatic. */
    val tints = listOf(
        Color.White,
        Color(0xFFFF453A),
        Color(0xFFFF9F0A),
        Color(0xFFFFD60A),
        Color(0xFF30D158),
        Color(0xFF64D2FF),
        Color(0xFF0A84FF),
        Color(0xFFBF5AF2),
        Color(0xFFFF375F),
    )
}
