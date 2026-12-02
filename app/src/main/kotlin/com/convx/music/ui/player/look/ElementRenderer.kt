/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.convx.music.playback.PlayerConnection
import com.convx.music.ui.player.look.elements.ActionTileElement
import com.convx.music.ui.player.look.elements.ArtworkElement
import com.convx.music.ui.player.look.elements.BackgroundElement
import com.convx.music.ui.player.look.elements.LyricsElement
import com.convx.music.ui.player.look.elements.PlayPauseElement
import com.convx.music.ui.player.look.elements.SeekBarElement
import com.convx.music.ui.player.look.elements.TrackInfoElement
import com.convx.music.ui.player.look.elements.TransportElement
import com.convx.music.ui.player.look.elements.UpNextElement
import com.convx.music.ui.player.look.elements.VolumeElement
import com.convx.player.engine.action.ActionSink
import com.convx.player.engine.layout.ResolvedNode
import com.convx.player.engine.look.ElementTypes

/** What every element can read and do; elements never reach for the player directly. */
@Stable
class ElementContext(
    val connection: PlayerConnection,
    val actions: ActionSink,
    /** The action whose page is open right now (lyrics, queue), so its control can show it is on. */
    val openPage: () -> String? = { null },
    val interactive: Boolean = true,
)

/** Not a placeable action: the quality chip under the seek bar asks the host to open audio quality settings. */
const val OPEN_AUDIO_QUALITY = "audio_quality"

/** The Apple-style player's colours for the current background; every element draws in them. */
val LocalPlayerTones = androidx.compose.runtime.staticCompositionLocalOf<com.convx.music.ui.player.V2Tones?> { null }

/** The look's song-change style, for the elements that animate one. */
val LocalTrackTransition = androidx.compose.runtime.staticCompositionLocalOf { com.convx.player.engine.motion.TrackTransitionStyle.Card }

fun interface ElementRenderer {
    @Composable
    fun Render(node: ResolvedNode, context: ElementContext)
}

object ElementRenderers {
    private val renderers: Map<String, ElementRenderer> = mapOf(
        ElementTypes.BACKGROUND to BackgroundElement,
        ElementTypes.ARTWORK to ArtworkElement,
        ElementTypes.TRACK_INFO to TrackInfoElement,
        ElementTypes.SEEK_BAR to SeekBarElement,
        ElementTypes.PLAY_PAUSE to PlayPauseElement,
        ElementTypes.ACTION to ActionTileElement,
        ElementTypes.TRANSPORT to TransportElement,
        ElementTypes.VOLUME to VolumeElement,
        ElementTypes.UP_NEXT to UpNextElement,
        ElementTypes.LYRICS to LyricsElement,
    )

    fun forType(type: String): ElementRenderer? = renderers[type]
}
