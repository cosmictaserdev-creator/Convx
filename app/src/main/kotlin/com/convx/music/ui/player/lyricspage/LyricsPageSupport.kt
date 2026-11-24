/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.lyricspage

import com.convx.music.lyrics.LyricsProviderRegistry

/** Where a lyrics source's project lives, shown in the source footer. */
data class LyricsProject(val name: String, val repoUrl: String)

internal fun LyricsProviderRegistry.getProject(name: String): LyricsProject? = when (name) {
    "YouLyPlus" -> LyricsProject("LyricsPlus", "https://github.com/ibratabian17/LyricsPlus")
    "BetterLyrics" -> LyricsProject("Better Lyrics", "https://github.com/better-lyrics/better-lyrics")
    "LrcLib" -> LyricsProject("LRCLIB", "https://github.com/tranxuanthang/lrclib")
    "SimpMusic" -> LyricsProject("SimpMusic", "https://github.com/maxrave-dev/SimpMusic")
    else -> null
}

// lrc.red lets anyone use its lyrics as long as the app links back to it wherever they show
internal fun LyricsProviderRegistry.getWebsite(name: String): String? = when (name) {
    "LrcRed" -> "https://lrc.red"
    else -> null
}
