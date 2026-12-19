/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | https://github.com/Singh-prxj/Lucid/blob/main/LICENSE
 */
package com.prxjs.lucid.playback

import android.content.Context

/**
 * Plays that could not be reported to YouTube Music (no connection, or no tracking link yet) wait here and are
 * sent when a later report succeeds. The local history never waits: it is written when the play ends.
 * YouTube stamps a play with the time it receives it, so a late report cannot carry the original time there.
 */
object PendingPlays {
    private const val FILE = "lucid_pending_plays"
    private const val KEY = "plays"
    private const val MAX = 200
    private const val MAX_AGE_MS = 14L * 24 * 60 * 60 * 1000

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Adds a play once: the same song and time is never queued twice. */
    @Synchronized
    fun add(context: Context, songId: String, at: Long) {
        val all = prefs(context).getStringSet(KEY, emptySet()).orEmpty().toMutableSet()
        all.add("$songId|$at")
        val kept = all.sortedBy { it.substringAfterLast('|').toLongOrNull() ?: 0L }.takeLast(MAX)
        prefs(context).edit().putStringSet(KEY, kept.toSet()).apply()
    }

    /** The waiting plays, oldest first. Plays older than two weeks are dropped. */
    @Synchronized
    fun all(context: Context): List<Pair<String, Long>> {
        val now = System.currentTimeMillis()
        val out = prefs(context).getStringSet(KEY, emptySet()).orEmpty().mapNotNull {
            val i = it.lastIndexOf('|')
            val at = it.substring(i + 1).toLongOrNull()
            if (i <= 0 || at == null || now - at > MAX_AGE_MS) null else it.substring(0, i) to at
        }.sortedBy { it.second }
        return out
    }

    @Synchronized
    fun remove(context: Context, songId: String, at: Long) {
        val all = prefs(context).getStringSet(KEY, emptySet()).orEmpty().toMutableSet()
        if (all.remove("$songId|$at")) prefs(context).edit().putStringSet(KEY, all.toSet()).apply()
    }
}
