/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import com.convx.music.extensions.toggleRepeatMode
import com.convx.music.playback.PlayerConnection
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.action.ActionSink

/**
 * Routes every control's action. Playback actions go straight to the player; anything that opens
 * a screen or sheet goes to [openScreen], which the player host supplies once, so every look opens
 * the same lyrics page, sleep timer and menus.
 */
class PlayerActionRouter(
    private val connection: PlayerConnection,
    // False for a Listen Together member who may not drive playback; screens still open for them.
    private val canControlPlayback: () -> Boolean = { true },
    private val openScreen: (actionId: String, origin: ActionOrigin) -> Unit,
) : ActionSink {

    override fun dispatch(actionId: String, origin: ActionOrigin) {
        if (actionId in PLAYBACK_ACTIONS && !canControlPlayback()) return
        val player = connection.player
        when (actionId) {
            ActionIds.PLAY_PAUSE -> connection.togglePlayPause()
            ActionIds.NEXT -> connection.seekToNext()
            ActionIds.PREVIOUS -> connection.seekToPrevious()
            ActionIds.SEEK_BACK_10 -> connection.seekTo((player.currentPosition - SEEK_STEP_MS).coerceAtLeast(0L))
            ActionIds.SEEK_FORWARD_10 -> connection.seekTo(player.currentPosition + SEEK_STEP_MS)
            ActionIds.LIKE -> connection.toggleLike()
            ActionIds.LIBRARY -> connection.toggleLibrary()
            ActionIds.SHUFFLE -> player.shuffleModeEnabled = !player.shuffleModeEnabled
            ActionIds.REPEAT -> player.toggleRepeatMode()
            ActionIds.START_RADIO -> connection.startRadioSeamlessly()
            else -> openScreen(actionId, origin)
        }
    }

    private companion object {
        const val SEEK_STEP_MS = 10_000L
        val PLAYBACK_ACTIONS = setOf(
            ActionIds.PLAY_PAUSE, ActionIds.NEXT, ActionIds.PREVIOUS, ActionIds.SEEK_BACK_10,
            ActionIds.SEEK_FORWARD_10, ActionIds.SHUFFLE, ActionIds.REPEAT, ActionIds.START_RADIO,
        )
    }
}
