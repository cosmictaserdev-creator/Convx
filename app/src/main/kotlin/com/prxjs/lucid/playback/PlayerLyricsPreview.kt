package com.prxjs.lucid.playback

import com.prxjs.lucid.lyrics.LyricsEntry

data class PlayerLyricsPreview(val mediaId: String?, val lines: List<LyricsEntry>)

internal fun currentPreviewLine(lines: List<LyricsEntry>, positionMs: Long): Int {
    val index = lines.binarySearch { it.time.compareTo(positionMs) }
    return if (index >= 0) index else -index - 2
}
