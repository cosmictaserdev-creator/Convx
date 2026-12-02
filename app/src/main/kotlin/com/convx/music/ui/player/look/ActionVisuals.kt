/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.convx.music.R
import com.convx.music.playback.PlayerConnection
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionState

data class ActionVisual(@DrawableRes val icon: Int, @StringRes val label: Int, @DrawableRes val activeIcon: Int = icon)

object ActionVisuals {
    private val visuals = mapOf(
        ActionIds.PLAY_PAUSE to ActionVisual(R.drawable.play, R.string.play, activeIcon = R.drawable.pause),
        ActionIds.NEXT to ActionVisual(R.drawable.skip_next, R.string.next),
        ActionIds.PREVIOUS to ActionVisual(R.drawable.skip_previous, R.string.previous),
        ActionIds.SEEK_BACK_10 to ActionVisual(R.drawable.replay, R.string.action_seek_back_10),
        ActionIds.SEEK_FORWARD_10 to ActionVisual(R.drawable.fast_forward, R.string.action_seek_forward_10),
        ActionIds.LIKE to ActionVisual(R.drawable.favorite_border, R.string.like, activeIcon = R.drawable.favorite),
        ActionIds.SHUFFLE to ActionVisual(R.drawable.shuffle, R.string.shuffle),
        ActionIds.REPEAT to ActionVisual(R.drawable.repeat, R.string.repeat),
        ActionIds.LYRICS to ActionVisual(R.drawable.lyrics, R.string.lyrics),
        ActionIds.QUEUE to ActionVisual(R.drawable.queue_music, R.string.queue),
        ActionIds.MENU to ActionVisual(R.drawable.more_horiz, R.string.more_options),
        ActionIds.SLEEP_TIMER to ActionVisual(R.drawable.bedtime, R.string.sleep_timer),
        ActionIds.TEMPO_PITCH to ActionVisual(R.drawable.speed, R.string.tempo_and_pitch),
        ActionIds.EQUALIZER to ActionVisual(R.drawable.equalizer, R.string.equalizer),
        ActionIds.AUDIO_OUTPUT to ActionVisual(R.drawable.cast, R.string.audio_devices),
        ActionIds.VOLUME to ActionVisual(R.drawable.volume_up, R.string.volume),
        ActionIds.SHARE to ActionVisual(R.drawable.share, R.string.share),
        ActionIds.ADD_TO_PLAYLIST to ActionVisual(R.drawable.playlist_add, R.string.add_to_an_playlist),
        ActionIds.LIBRARY to ActionVisual(R.drawable.library_add, R.string.add_to_library, activeIcon = R.drawable.library_add_check),
        ActionIds.OPEN_LIBRARY to ActionVisual(R.drawable.accord_library, R.string.filter_library),
        ActionIds.DOWNLOAD to ActionVisual(R.drawable.download, R.string.download),
        ActionIds.START_RADIO to ActionVisual(R.drawable.radio, R.string.start_an_radio),
        ActionIds.VIEW_ARTIST to ActionVisual(R.drawable.person, R.string.view_artist),
        ActionIds.VIEW_ALBUM to ActionVisual(R.drawable.album, R.string.view_album),
        ActionIds.DETAILS to ActionVisual(R.drawable.info, R.string.details),
        ActionIds.LISTEN_TOGETHER to ActionVisual(R.drawable.group, R.string.listen_together),
        ActionIds.RINGTONE to ActionVisual(R.drawable.music_note, R.string.set_as_ringtone),
        ActionIds.RETRY_STREAM to ActionVisual(R.drawable.refresh, R.string.retry_stream),
        ActionIds.LOCK_QUEUE to ActionVisual(R.drawable.lock_open, R.string.lock_queue, activeIcon = R.drawable.lock),
        ActionIds.CLEAR_QUEUE to ActionVisual(R.drawable.clear_all, R.string.queue_clear),
        ActionIds.KEEP_PLAYING to ActionVisual(R.drawable.radio, R.string.queue_keep_playing),
        ActionIds.CROSSFADE to ActionVisual(R.drawable.sync, R.string.queue_crossfade),
        ActionIds.AMBIENT_MODE to ActionVisual(R.drawable.music_note, R.string.ambient_mode),
    )

    fun forAction(id: String): ActionVisual? = visuals[id]
}

/** Live state for the actions that have one; everything else is plainly enabled. */
@Composable
fun rememberActionState(id: String, connection: PlayerConnection): State<ActionState> = when (id) {
    ActionIds.PLAY_PAUSE -> {
        val playing by connection.isEffectivelyPlaying.collectAsStateWithLifecycle()
        rememberUpdatedState(ActionState(active = playing))
    }
    ActionIds.SHUFFLE -> {
        val on by connection.shuffleModeEnabled.collectAsStateWithLifecycle()
        rememberUpdatedState(ActionState(active = on))
    }
    ActionIds.REPEAT -> {
        val mode by connection.repeatMode.collectAsStateWithLifecycle()
        rememberUpdatedState(ActionState(active = mode != Player.REPEAT_MODE_OFF, value = mode.toFloat()))
    }
    ActionIds.LIKE, ActionIds.LIBRARY -> {
        val song by connection.currentSong.collectAsStateWithLifecycle(null)
        val active = if (id == ActionIds.LIKE) song?.song?.liked == true else song?.song?.inLibrary != null
        rememberUpdatedState(ActionState(active = active))
    }
    else -> remember { mutableStateOf(ActionState()) }
}

/** The icon to draw for [id] in [state]: repeat-one gets its own glyph, toggles their filled one. */
@DrawableRes
fun ActionVisual.iconFor(id: String, state: ActionState): Int = when {
    id == ActionIds.REPEAT && state.value.toInt() == Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
    state.active -> activeIcon
    else -> icon
}
