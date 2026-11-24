/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import android.media.AudioManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.convx.music.R
import com.convx.music.ui.component.AnimatedPlayPauseIcon
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.player.PlayerInlineLyrics
import com.convx.music.ui.player.UpNextSong
import com.convx.music.ui.player.look.ActionVisuals
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.ElementRenderer
import com.convx.music.ui.player.look.color
import com.convx.music.ui.player.look.float
import com.convx.music.ui.player.look.rememberActionState
import com.convx.music.ui.player.rememberSystemVolume
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.grid.Axis
import com.convx.player.engine.layout.ResolvedNode
import kotlin.math.min
import kotlin.math.roundToInt

/** Previous, play/pause and next laid along the element's axis; the "extended" style adds ±10 s. */
object TransportElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val buttons = if (node.node.variant == "extended") {
            listOf(ActionIds.PREVIOUS, ActionIds.SEEK_BACK_10, ActionIds.PLAY_PAUSE, ActionIds.SEEK_FORWARD_10, ActionIds.NEXT)
        } else {
            listOf(ActionIds.PREVIOUS, ActionIds.PLAY_PAUSE, ActionIds.NEXT)
        }
        val ink = node.node.color("color", AppTheme.colorScheme.onSurface)
        val vertical = node.axis == Axis.Vertical
        val slot = (if (vertical) node.rect.height else node.rect.width) / buttons.size
        val glyph = (min(slot, if (vertical) node.rect.width else node.rect.height) * node.node.float("scale", 0.55f)).dp
        val content: @Composable (Modifier) -> Unit = { slotModifier ->
            buttons.forEach { actionId ->
                Box(
                    slotModifier.clickable { context.actions.dispatch(actionId, ActionOrigin(node.node.id)) },
                    contentAlignment = Alignment.Center,
                ) { TransportGlyph(actionId, context, ink, glyph) }
            }
        }
        if (vertical) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) { content(Modifier.fillMaxWidth().weight(1f)) }
        } else {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) { content(Modifier.fillMaxSize().weight(1f)) }
        }
    }
}

@Composable
private fun TransportGlyph(actionId: String, context: ElementContext, ink: androidx.compose.ui.graphics.Color, size: androidx.compose.ui.unit.Dp) {
    if (actionId == ActionIds.PLAY_PAUSE) {
        val state by rememberActionState(actionId, context.connection)
        AnimatedPlayPauseIcon(isPlaying = state.active, tint = ink, size = size)
        return
    }
    val visual = ActionVisuals.forAction(actionId) ?: return
    Icon(painterResource(visual.icon), contentDescription = stringResource(visual.label), tint = ink, modifier = Modifier.size(size))
}

object VolumeElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val volume = rememberSystemVolume()
        val level by volume.volume
        AxisSlider(
            value = { level },
            vertical = node.axis == Axis.Vertical,
            color = node.node.color("color", AppTheme.colorScheme.onSurface),
            thickness = node.node.float("thickness", 6f).dp,
            label = stringResource(R.string.volume),
            onScrub = { target -> volume.audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (target * volume.max).roundToInt(), 0) },
            onCommit = { target -> volume.audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (target * volume.max).roundToInt(), 0) },
        )
    }
}

object UpNextElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val ink = node.node.color("color", AppTheme.colorScheme.onSurface)
        UpNextSong(
            playerConnection = context.connection,
            titleColor = ink,
            subtitleColor = ink.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxSize(),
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
            tint = node.node.color("color", AppTheme.colorScheme.onSurface),
            onOpenLyrics = { context.actions.dispatch(ActionIds.LYRICS, ActionOrigin(node.node.id)) },
            modifier = Modifier.fillMaxSize(),
            followSetting = false,
        )
    }
}
