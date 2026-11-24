/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.lyrics

import kotlinx.coroutines.flow.MutableStateFlow

data class WordTimestamp(
    val text: String,
    val startTime: Double,
    val endTime: Double
)

/**
 * One reading positioned over the characters it belongs to: [start] inclusive, [end] exclusive,
 * both indices into the line's own text.
 */
data class RubyToken(
    val start: Int,
    val end: Int,
    val text: String,
)

data class LyricsEntry(
    val time: Long,
    val text: String,
    val words: List<WordTimestamp>? = null,
    val romanizedTextFlow: MutableStateFlow<String?> = MutableStateFlow(null),
    /** Per-word readings drawn above the line. Null when this script isn't romanised as ruby. */
    val rubyFlow: MutableStateFlow<List<RubyToken>?> = MutableStateFlow(null),
    val translatedTextFlow: MutableStateFlow<String?> = MutableStateFlow(null),
    /** The timed pieces of [romanizedTextFlow], when the line has word timing. */
    val romanizedWordsFlow: MutableStateFlow<List<WordTimestamp>?> = MutableStateFlow(null),
    val agent: String? = null,
    val isBackground: Boolean = false,
    /** The timed pieces as the source sent them, when they were syllables merged into whole [words]. */
    val syllables: List<WordTimestamp>? = null,
) : Comparable<LyricsEntry> {
    override operator fun compareTo(other: LyricsEntry): Int = (time - other.time).toInt()

    companion object {
        val HEAD_LYRICS_ENTRY = LyricsEntry(0L, "")
    }
}
