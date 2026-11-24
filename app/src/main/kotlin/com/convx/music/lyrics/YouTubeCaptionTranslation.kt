/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.lyrics

/**
 * Stand-in for translations taken from a video's own captions. The real lookup (which needs the
 * video matching code) is staged in porting/mochy-parked/lyrics, so for now it finds nothing and
 * the lyrics translate the usual way.
 */
object YouTubeCaptionTranslation {

    class Request(
        val songId: String,
        val title: String,
        val artist: String,
        val isVideo: Boolean,
        val lines: List<LyricsEntry>,
        val targetLanguage: String,
        val matchAudio: (suspend (videoId: String) -> Any?)? = null,
    )

    /** How a translation taken from video captions is tagged in the database. */
    fun storedLanguageTag(targetLanguage: String): String = "yt:$targetLanguage"

    suspend fun translate(request: Request): List<String?>? = null
}
