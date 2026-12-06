/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.utils

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.MetadataRetriever
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import java.util.concurrent.TimeUnit

/**
 * Reads every artist from a song's own tags. MediaStore keeps one artist per file, so a song tagged with
 * several (ID3 multi-value, repeated Vorbis ARTIST lines, or an ARTISTS tag) loses all but one there.
 */
object LocalArtistTags {
    /** The song's artists in tag order, or null when the file has no readable artist tag. */
    fun read(context: Context, uri: String): List<String>? = try {
        val groups = MetadataRetriever.retrieveMetadata(context, MediaItem.fromUri(uri)).get(6, TimeUnit.SECONDS)
        val artist = ArrayList<String>()
        val artists = ArrayList<String>()
        for (i in 0 until groups.length) {
            val group = groups.get(i)
            for (j in 0 until group.length) {
                val metadata = group.getFormat(j).metadata ?: continue
                for (k in 0 until metadata.length()) {
                    when (val entry = metadata.get(k)) {
                        is TextInformationFrame -> {
                            if (entry.id == "TPE1") artist += entry.values
                            if (entry.id == "TXXX" && entry.description.equals("ARTISTS", ignoreCase = true)) artists += entry.values
                        }
                        is VorbisComment -> {
                            if (entry.key.equals("ARTIST", ignoreCase = true)) artist += entry.value
                            if (entry.key.equals("ARTISTS", ignoreCase = true)) artists += entry.value
                        }
                    }
                }
            }
        }
        // A dedicated ARTISTS tag lists each artist on its own; otherwise split the ARTIST value(s).
        val source = if (artists.isNotEmpty()) artists else artist
        source.flatMap { v -> if (artists.isNotEmpty()) listOf(v.trim()) else ArtistSplitter.split(v) }
            .filter { it.isNotBlank() }.distinct().takeIf { it.isNotEmpty() }
    } catch (e: Exception) {
        null
    }
}
