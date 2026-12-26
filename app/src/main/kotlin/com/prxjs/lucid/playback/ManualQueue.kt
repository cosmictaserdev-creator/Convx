/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.playback

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player

/**
 * Spotify-style "manual queue".
 *
 * Songs the listener adds by hand (Play next / Add to queue) are tagged with a flag and a unique token.
 * They form one block that always sits directly after the song that is playing, ahead of the rest of
 * the album, playlist or autoplay. A manual song stops being manual once it has played (its token is
 * spent), so it stays in the timeline as history but is no longer "next in queue".
 */
object ManualQueue {
    const val FLAG = "lucid_user_queued"
    private const val TOKEN = "lucid_user_queued_token"

    private val spent = java.util.Collections.synchronizedSet(HashSet<String>())
    private var counter = 0L

    fun isManual(item: MediaItem): Boolean {
        val extras = item.mediaMetadata.extras ?: return false
        if (!extras.getBoolean(FLAG)) return false
        val token = extras.getString(TOKEN) ?: return false
        return token !in spent
    }

    fun mark(item: MediaItem): MediaItem {
        val extras = Bundle(item.mediaMetadata.extras ?: Bundle.EMPTY).apply {
            putBoolean(FLAG, true)
            putString(TOKEN, "${System.nanoTime()}-${counter++}")
        }
        return item.buildUpon().setMediaMetadata(item.mediaMetadata.buildUpon().setExtras(extras).build()).build()
    }

    /** The song is no longer part of the manual queue (it played, or the listener moved it into the context). */
    fun spend(item: MediaItem) {
        item.mediaMetadata.extras?.getString(TOKEN)?.let { spent.add(it) }
    }

    /**
     * Moves every unplayed manual song to sit directly after the current song, keeping their order.
     * Moving a song that is not playing never interrupts playback. Skipped while shuffle is on, because
     * shuffle plays in its own order.
     */
    fun keepNextBlock(player: Player) {
        if (player.shuffleModeEnabled) return
        repeat(64) {
            val c = player.currentMediaItemIndex
            val n = player.mediaItemCount
            if (c < 0 || c >= n) return
            var end = c + 1
            while (end < n && isManual(player.getMediaItemAt(end))) end++
            var from = -1
            for (i in 0 until c) {
                if (isManual(player.getMediaItemAt(i))) { from = i; break }
            }
            if (from == -1) {
                for (i in end until n) {
                    if (isManual(player.getMediaItemAt(i))) { from = i; break }
                }
            }
            if (from == -1) return
            player.moveMediaItem(from, if (from < c) end - 1 else end)
        }
    }

    /**
     * After the listener drags a song: one dropped inside the manual block becomes manual, one dropped
     * below the context songs becomes a context song, so the block rule above does not undo the drag.
     */
    fun reconcileAfterDrag(player: Player, toIndex: Int) {
        if (player.shuffleModeEnabled) return
        val c = player.currentMediaItemIndex
        if (toIndex <= c || toIndex >= player.mediaItemCount) return
        val item = player.getMediaItemAt(toIndex)
        var insideBlock = true
        for (i in (c + 1) until toIndex) {
            if (!isManual(player.getMediaItemAt(i))) { insideBlock = false; break }
        }
        val manual = isManual(item)
        when {
            manual && !insideBlock -> spend(item)
            !manual && insideBlock -> player.replaceMediaItem(toIndex, mark(item))
        }
    }
}
