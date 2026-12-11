/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.utils

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.MetadataRetriever
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * Reads every artist from a song's own tags. MediaStore keeps one artist per file, so a song tagged with
 * several loses all but one there.
 *
 * Opus, Ogg Vorbis and FLAC files are read directly (a file with `ARTIST=A` and `ARTIST=B` has two artists);
 * MP3 and M4A go through Media3, which understands ID3 and MP4 tags.
 */
object LocalArtistTags {
    /** The song's artists in tag order, or null when the file has no readable artist tag. */
    fun read(context: Context, uri: String): List<String>? =
        runCatching { readVorbisStyle(context, uri) }.getOrNull() ?: runCatching { readWithMedia3(context, uri) }.getOrNull()

    private fun fromTags(artist: List<String>, artists: List<String>): List<String>? {
        // A dedicated ARTISTS tag lists each artist on its own; otherwise split the ARTIST value(s).
        val names = if (artists.isNotEmpty()) artists.map { it.trim() } else artist.flatMap { ArtistSplitter.split(it) }
        return names.filter { it.isNotBlank() }.distinct().takeIf { it.isNotEmpty() }
    }

    // ---- Opus, Ogg Vorbis, FLAC ----

    private const val MAX_BYTES = 24 * 1024 * 1024

    private fun readVorbisStyle(context: Context, uri: String): List<String>? {
        val raw = context.contentResolver.openInputStream(Uri.parse(uri)) ?: return null
        raw.use { stream ->
            val input = BufferedInputStream(stream, 64 * 1024)
            input.mark(8)
            val magic = ByteArray(4)
            if (input.read(magic) != 4) return null
            input.reset()
            val tags = when {
                String(magic, Charsets.ISO_8859_1) == "OggS" -> oggComments(input)
                String(magic, Charsets.ISO_8859_1) == "fLaC" -> flacComments(input)
                else -> return null
            } ?: return null
            val artist = tags.filter { it.first == "ARTIST" }.map { it.second }
            val artists = tags.filter { it.first == "ARTISTS" }.map { it.second }
            return fromTags(artist, artists)
        }
    }

    /** The comment packet is the second packet of an Ogg stream (after OpusHead / the Vorbis identification). */
    private fun oggComments(input: InputStream): List<Pair<String, String>>? {
        val data = DataInputStream(input)
        val packets = ArrayList<ByteArray>()
        var current = ByteArrayOutputStream()
        var total = 0
        while (packets.size < 2) {
            val header = ByteArray(27)
            data.readFully(header)
            if (header[0] != 'O'.code.toByte() || header[1] != 'g'.code.toByte()) return null
            val segments = ByteArray(header[26].toInt() and 0xff)
            data.readFully(segments)
            for (segment in segments) {
                val length = segment.toInt() and 0xff
                val chunk = ByteArray(length)
                data.readFully(chunk)
                current.write(chunk)
                total += length
                if (total > MAX_BYTES) return null
                if (length < 255) {
                    packets += current.toByteArray()
                    current = ByteArrayOutputStream()
                    if (packets.size == 2) break
                }
            }
        }
        val p = packets[1]
        val start = when {
            p.size > 8 && String(p, 0, 8, Charsets.ISO_8859_1) == "OpusTags" -> 8
            p.size > 7 && p[0].toInt() == 3 && String(p, 1, 6, Charsets.ISO_8859_1) == "vorbis" -> 7
            else -> return null
        }
        return parseComments(p, start)
    }

    private fun flacComments(input: InputStream): List<Pair<String, String>>? {
        val data = DataInputStream(input)
        data.skipBytes(4) // "fLaC"
        var read = 0
        while (true) {
            val head = data.readUnsignedByte()
            val length = (data.readUnsignedByte() shl 16) or (data.readUnsignedByte() shl 8) or data.readUnsignedByte()
            val last = head and 0x80 != 0
            if (head and 0x7f == 4) {
                if (length > MAX_BYTES) return null
                val block = ByteArray(length)
                data.readFully(block)
                return parseComments(block, 0)
            }
            read += length
            if (last || read > MAX_BYTES) return null
            var left = length
            while (left > 0) {
                val skipped = data.skipBytes(left)
                if (skipped <= 0) { data.readUnsignedByte(); left-- } else left -= skipped
            }
        }
    }

    /** vendor string, then count and "KEY=value" entries, all little-endian. */
    private fun parseComments(b: ByteArray, start: Int): List<Pair<String, String>>? {
        fun int(at: Int): Int =
            (b[at].toInt() and 0xff) or ((b[at + 1].toInt() and 0xff) shl 8) or
                ((b[at + 2].toInt() and 0xff) shl 16) or ((b[at + 3].toInt() and 0xff) shl 24)
        var o = start
        if (o + 4 > b.size) return null
        o += 4 + int(o) // vendor
        if (o + 4 > b.size) return null
        val count = int(o)
        o += 4
        val out = ArrayList<Pair<String, String>>()
        repeat(count) {
            if (o + 4 > b.size) return out
            val len = int(o)
            o += 4
            if (len < 0 || o + len > b.size) return out
            val text = String(b, o, len, Charsets.UTF_8)
            o += len
            val eq = text.indexOf('=')
            if (eq > 0) out += text.substring(0, eq).uppercase() to text.substring(eq + 1)
        }
        return out
    }

    // ---- MP3, M4A ----

    private fun readWithMedia3(context: Context, uri: String): List<String>? {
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
        return fromTags(artist, artists)
    }
}
