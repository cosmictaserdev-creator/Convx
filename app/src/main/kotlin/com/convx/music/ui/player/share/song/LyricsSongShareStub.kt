/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.share.song

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.convx.music.lyrics.LyricsEntry
import com.convx.music.models.MediaMetadata
import com.convx.music.ui.player.share.LyricsShareSession

/**
 * Stand-in for the lyric share sheets, which are staged separately (see porting/mochy-parked/share).
 * Closes straight away so holding a line does nothing until they are restored.
 */
@Composable
internal fun LyricsSongShare(
    song: MediaMetadata,
    session: LyricsShareSession,
    lines: List<LyricsEntry>,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(session) { onDismiss() }
}
