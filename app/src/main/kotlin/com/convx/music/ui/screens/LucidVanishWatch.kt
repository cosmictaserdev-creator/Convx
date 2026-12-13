/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.convx.music.db.entities.Song
import java.io.File
import java.io.FileNotFoundException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Finds out whether songs are really being deleted from the phone or only dropping out of Lucid's list.
 *
 * Every check saves a list of the local songs it saw. The next check compares against that list and logs two kinds
 * of event with the time:
 *  - FILE GONE: the library still lists the song but its file can no longer be opened, so the file was deleted
 *    or moved by something else.
 *  - LEFT LIBRARY: the song is no longer in Lucid's list (scan, cleanup or your own removal).
 * It never deletes, moves or edits any file.
 */
object VanishWatch {
    private fun snapFile(c: Context) = File(c.filesDir, "lucid_snapshot.tsv")
    private fun logFile(c: Context) = File(c.filesDir, "lucid_vanished.log")
    private val stampFormat get() = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    private fun readSnapshot(c: Context): Map<String, String> {
        val f = snapFile(c)
        if (!f.exists()) return emptyMap()
        return f.readLines().mapNotNull {
            val i = it.indexOf('\t')
            if (i <= 0) null else it.substring(0, i) to it.substring(i + 1)
        }.toMap()
    }

    /** Folder and file name of every audio entry MediaStore knows, keyed by its id. */
    private fun mediaPaths(c: Context): Map<Long, String> {
        val out = HashMap<Long, String>()
        try {
            c.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.DISPLAY_NAME),
                null, null, null,
            )?.use { cur ->
                while (cur.moveToNext()) out[cur.getLong(0)] = (cur.getString(1) ?: "") + (cur.getString(2) ?: "")
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun readable(c: Context, id: String): Boolean = try {
        c.contentResolver.openFileDescriptor(Uri.parse(id), "r")?.use { true } ?: true
    } catch (e: FileNotFoundException) {
        false
    } catch (e: Exception) {
        true // permission trouble or unknown: never report a song as gone on a guess
    }

    /** Removes songs the user removed on purpose, so they are not reported as vanished. */
    fun forget(context: Context, ids: Collection<String>) {
        val snap = readSnapshot(context).toMutableMap()
        if (ids.any { snap.remove(it) != null }) writeSnapshot(context, snap)
    }

    private fun writeSnapshot(c: Context, snap: Map<String, String>) {
        snapFile(c).writeText(snap.entries.joinToString("\n") { it.key + "\t" + it.value })
    }

    /** Runs a check and returns the text to show. Call off the main thread. */
    fun run(context: Context, songs: List<Song>): String {
        if (songs.isEmpty()) return "The library is empty or still loading, so nothing was checked."
        val paths = mediaPaths(context)
        fun where(id: String, title: String): String {
            val p = id.substringAfterLast('/').toLongOrNull()?.let { paths[it] }
            return if (p.isNullOrBlank()) title else "$title  ($p)"
        }
        val now = stampFormat.format(Date())
        val old = readSnapshot(context)
        val current = songs.associate { it.song.id to where(it.song.id, it.song.title) }

        val left = old.filterKeys { it !in current }
        val gone = songs.filter { !readable(context, it.song.id) }

        val events = ArrayList<String>()
        gone.forEach { events += "$now  FILE GONE  ${current[it.song.id]}" }
        left.values.forEach { events += "$now  LEFT LIBRARY  $it" }
        if (events.isNotEmpty()) logFile(context).appendText(events.joinToString("\n", postfix = "\n"))
        writeSnapshot(context, current)

        val recent = logFile(context).takeIf { it.exists() }?.readLines()?.takeLast(40).orEmpty()
        return buildString {
            append("Checked ${songs.size} songs.\n")
            append("Files that can no longer be opened: ${gone.size}\n")
            append(if (old.isEmpty()) "First check: the list of songs was saved, so the next check can compare.\n" else "Songs no longer in the library since the last check: ${left.size}\n")
            if (gone.isNotEmpty()) append("\nThe first ones with their files gone:\n" + gone.take(15).joinToString("\n") { "• " + current[it.song.id] } + "\n")
            if (left.isNotEmpty()) append("\nThe first ones that left the library:\n" + left.values.take(15).joinToString("\n") { "• $it" } + "\n")
            append("\nFILE GONE means the file itself was deleted or moved by something other than Lucid. LEFT LIBRARY only means Lucid's list changed, so removals you made yourself in Lucid are not counted.\n")
            if (recent.isNotEmpty()) append("\nLog (latest last):\n" + recent.joinToString("\n"))
        }
    }
}
