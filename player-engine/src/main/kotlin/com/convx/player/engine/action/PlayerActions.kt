/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.action

enum class ActionKind { Tap, Toggle, Cycle, Slider, Picker }

enum class ActionCategory { Playback, Queue, Lyrics, Library, Sound, Share, Menu }

data class ActionDescriptor(
    val id: String,
    val category: ActionCategory,
    val kind: ActionKind,
    val glyph: String = id,
)

data class ActionState(
    val enabled: Boolean = true,
    val active: Boolean = false,
    val value: Float = 0f,
)

data class ActionOrigin(val nodeId: String?)

fun interface ActionSink {
    fun dispatch(actionId: String, origin: ActionOrigin)
}

// Stored in saved and shared looks: never rename a value.
object ActionIds {
    const val PLAY_PAUSE = "play_pause"
    const val NEXT = "next"
    const val PREVIOUS = "previous"
    const val SEEK_BACK_10 = "seek_back_10"
    const val SEEK_FORWARD_10 = "seek_forward_10"
    const val LIKE = "like"
    const val SHUFFLE = "shuffle"
    const val REPEAT = "repeat"
    const val LYRICS = "lyrics"
    const val QUEUE = "queue"
    const val MENU = "menu"
    const val SLEEP_TIMER = "sleep_timer"
    const val TEMPO_PITCH = "tempo_pitch"
    const val EQUALIZER = "equalizer"
    const val AUDIO_OUTPUT = "audio_output"
    const val VOLUME = "volume"
    const val SHARE = "share"
    const val ADD_TO_PLAYLIST = "add_to_playlist"
    const val LIBRARY = "library"
    const val OPEN_LIBRARY = "open_library"
    const val DOWNLOAD = "download"
    const val START_RADIO = "start_radio"
    const val VIEW_ARTIST = "view_artist"
    const val VIEW_ALBUM = "view_album"
    const val DETAILS = "details"
    const val LISTEN_TOGETHER = "listen_together"
    const val RINGTONE = "set_as_ringtone"
    const val RETRY_STREAM = "retry_stream"
    const val LOCK_QUEUE = "lock_queue"
    const val CLEAR_QUEUE = "clear_queue"
    const val KEEP_PLAYING = "keep_playing"
    const val CROSSFADE = "crossfade"
    const val AMBIENT_MODE = "ambient_mode"
}

object ActionCatalog {
    val all: List<ActionDescriptor> = listOf(
        ActionDescriptor(ActionIds.PLAY_PAUSE, ActionCategory.Playback, ActionKind.Toggle),
        ActionDescriptor(ActionIds.NEXT, ActionCategory.Playback, ActionKind.Tap),
        ActionDescriptor(ActionIds.PREVIOUS, ActionCategory.Playback, ActionKind.Tap),
        ActionDescriptor(ActionIds.SEEK_BACK_10, ActionCategory.Playback, ActionKind.Tap),
        ActionDescriptor(ActionIds.SEEK_FORWARD_10, ActionCategory.Playback, ActionKind.Tap),
        ActionDescriptor(ActionIds.SHUFFLE, ActionCategory.Playback, ActionKind.Toggle),
        ActionDescriptor(ActionIds.REPEAT, ActionCategory.Playback, ActionKind.Cycle),
        ActionDescriptor(ActionIds.SLEEP_TIMER, ActionCategory.Playback, ActionKind.Picker),
        ActionDescriptor(ActionIds.QUEUE, ActionCategory.Queue, ActionKind.Tap),
        ActionDescriptor(ActionIds.LOCK_QUEUE, ActionCategory.Queue, ActionKind.Toggle),
        ActionDescriptor(ActionIds.CLEAR_QUEUE, ActionCategory.Queue, ActionKind.Tap),
        ActionDescriptor(ActionIds.KEEP_PLAYING, ActionCategory.Queue, ActionKind.Toggle),
        ActionDescriptor(ActionIds.START_RADIO, ActionCategory.Queue, ActionKind.Tap),
        ActionDescriptor(ActionIds.LYRICS, ActionCategory.Lyrics, ActionKind.Tap),
        ActionDescriptor(ActionIds.LIKE, ActionCategory.Library, ActionKind.Toggle),
        ActionDescriptor(ActionIds.LIBRARY, ActionCategory.Library, ActionKind.Toggle),
        ActionDescriptor(ActionIds.OPEN_LIBRARY, ActionCategory.Library, ActionKind.Tap),
        ActionDescriptor(ActionIds.ADD_TO_PLAYLIST, ActionCategory.Library, ActionKind.Tap),
        ActionDescriptor(ActionIds.DOWNLOAD, ActionCategory.Library, ActionKind.Toggle),
        ActionDescriptor(ActionIds.VIEW_ARTIST, ActionCategory.Library, ActionKind.Tap),
        ActionDescriptor(ActionIds.VIEW_ALBUM, ActionCategory.Library, ActionKind.Tap),
        ActionDescriptor(ActionIds.VOLUME, ActionCategory.Sound, ActionKind.Slider),
        ActionDescriptor(ActionIds.TEMPO_PITCH, ActionCategory.Sound, ActionKind.Picker),
        ActionDescriptor(ActionIds.EQUALIZER, ActionCategory.Sound, ActionKind.Tap),
        ActionDescriptor(ActionIds.AUDIO_OUTPUT, ActionCategory.Sound, ActionKind.Picker),
        ActionDescriptor(ActionIds.CROSSFADE, ActionCategory.Sound, ActionKind.Toggle),
        ActionDescriptor(ActionIds.AMBIENT_MODE, ActionCategory.Sound, ActionKind.Toggle),
        ActionDescriptor(ActionIds.SHARE, ActionCategory.Share, ActionKind.Tap),
        ActionDescriptor(ActionIds.LISTEN_TOGETHER, ActionCategory.Share, ActionKind.Tap),
        ActionDescriptor(ActionIds.RINGTONE, ActionCategory.Share, ActionKind.Tap),
        ActionDescriptor(ActionIds.MENU, ActionCategory.Menu, ActionKind.Tap),
        ActionDescriptor(ActionIds.DETAILS, ActionCategory.Menu, ActionKind.Tap),
        ActionDescriptor(ActionIds.RETRY_STREAM, ActionCategory.Menu, ActionKind.Tap),
    )

    private val byId = all.associateBy { it.id }

    fun get(id: String): ActionDescriptor? = byId[id]

    fun inCategory(category: ActionCategory): List<ActionDescriptor> = all.filter { it.category == category }

    val playPause: Set<String> = setOf(ActionIds.PLAY_PAUSE)
}
