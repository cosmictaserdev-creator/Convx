/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.foundation.clickable
import android.media.AudioManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.convx.music.LocalListenTogetherManager
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.player.PlayerInlineLyrics
import com.convx.music.ui.player.UpNextSong
import com.convx.music.ui.player.V2TransportRow
import com.convx.music.ui.player.V2VolumeRow
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.ElementRenderer
import com.convx.music.ui.player.look.LocalPlayerTones
import com.convx.music.ui.player.rememberPlayerUiState
import com.convx.music.ui.player.rememberSystemVolume
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.grid.Axis
import com.convx.player.engine.layout.ResolvedNode
import kotlin.math.roundToInt

/** The Apple-style player's previous / play-pause / next, laid along the element's axis. */
object TransportElement : ElementRenderer {
    const val VARIANT_WHEEL = "wheel"
    const val VARIANT_DIAL = "dial"

    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val tones = LocalPlayerTones.current ?: return
        if (node.node.variant.startsWith("hardware_")) {
            HardwareTransport(node, context, tones.primary)
            return
        }
        if (node.node.variant == VARIANT_DIAL) {
            DialTransport(context, node.node.id)
            return
        }
        if (node.node.variant == VARIANT_WHEEL) {
            RemoteWheel(context, tones, node.node.id)
            return
        }
        val connection = context.connection
        val ui = rememberPlayerUiState(connection)
        val isPlaying by ui.isPlaying
        val isMuted by ui.isMuted
        val canSkipPrevious by ui.canSkipPrevious
        val canSkipNext by ui.canSkipNext
        val canControl = LocalListenTogetherManager.current?.canControl?.collectAsStateWithLifecycle(initialValue = true)
        V2TransportRow(
            tones = tones,
            playerConnection = connection,
            isListenTogetherGuest = !context.interactive || canControl?.value == false,
            canSkipPrevious = canSkipPrevious,
            canSkipNext = canSkipNext,
            glyphPlaying = isPlaying,
            isMuted = isMuted,
            vertical = node.axis == Axis.Vertical,
            registerMorphTargets = com.convx.music.ui.player.look.LocalFlightTargets.current,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

object VolumeElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val tones = LocalPlayerTones.current ?: return
        val volume = rememberSystemVolume()
        val level by volume.volume
        V2VolumeRow(
            tones = tones,
            volume = level,
            enabled = context.interactive,
            onVolumeChange = { target ->
                volume.audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (target * volume.max).roundToInt(), 0)
            },
            vertical = node.axis == Axis.Vertical,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

object UpNextElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val tones = LocalPlayerTones.current ?: return
        UpNextSong(
            playerConnection = context.connection,
            titleColor = tones.primary,
            subtitleColor = tones.secondary,
            modifier = Modifier.fillMaxSize().then(
                if (context.interactive) Modifier.clickable {
                    context.actions.dispatch(ActionIds.QUEUE, ActionOrigin(node.node.id))
                } else Modifier,
            ),
            additiveChrome = tones.additiveChrome,
        )
    }
}

object LyricsElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val connection = context.connection
        PlayerInlineLyrics(
            connection = connection,
            positionMs = { connection.player.currentPosition },
            tint = LocalPlayerTones.current?.primary ?: AppTheme.colorScheme.onSurface,
            onOpenLyrics = { context.actions.dispatch(ActionIds.LYRICS, ActionOrigin(node.node.id)) },
            modifier = Modifier.fillMaxSize(),
            followSetting = false,
        )
    }
}
