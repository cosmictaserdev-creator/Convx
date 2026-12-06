/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * The way these mixes are chosen follows Mornye's library mixes (LGPL-3.0, github.com/mornyeapp/mornye,
 * services/library_mixes.dart): the same kinds, sizes and limits, built only from your own library,
 * stable for the day. Genre mixes need genre tags Lucid does not store yet, so they are not here.
 */

package com.convx.music.ui.screens

import com.convx.music.db.entities.Song
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.ln
import kotlin.random.Random

enum class MixKind { Favorites, Artist, Decade, Fresh, Rediscover, Discover, Year, DeepCuts }

class LibMix(val kind: MixKind, val key: String, val label: String, val artists: List<String>, val songs: List<Song>) {
    val title: String
        get() = when (kind) {
            MixKind.Favorites -> "Favorites Mix"
            MixKind.Artist -> "$label Mix"
            MixKind.Decade -> "${label}s Mix"
            MixKind.Fresh -> "New Additions Mix"
            MixKind.Rediscover -> "Rediscover Mix"
            MixKind.Discover -> "Discover Mix"
            MixKind.Year -> "$label Mix"
            MixKind.DeepCuts -> "Deep Cuts Mix"
        }
    val subtitle: String
        get() = when (artists.size) {
            0 -> ""
            1 -> artists[0]
            2 -> "${artists[0]} and ${artists[1]}"
            else -> "${artists[0]}, ${artists[1]} and more"
        }
}

private const val MIN_LIBRARY = 30
private const val MAX_MIXES = 12
private const val MAX_ARTIST_MIXES = 2
private const val MIN_ANCHOR_SONGS = 5
private const val ANCHOR_CHOICES = 4
private const val DEEP_CUT_ARTISTS = 10
private const val FRESH_DAYS = 30L
private const val MIN_DECADE_SONGS = 25
private const val MIN_MIX_SONGS = 20
private const val TARGET_SONGS = 40
private const val ARTIST_SHARE = 0.2
private const val FAVORITES_MIN_PLAYED = 8
private const val MAX_OVERLAP = 0.6

private fun names(s: Song) = s.artists.map { it.name }

/**
 * @param plays how much each song was played lately (by id; recent plays count more)
 * @param pastPlays plays older than that
 */
fun buildLibraryMixes(
    songs: List<Song>,
    plays: Map<String, Double>,
    pastPlays: Map<String, Double>,
    today: LocalDate = LocalDate.now(),
): List<LibMix> {
    if (songs.size < MIN_LIBRARY) return emptyList()
    val day = today.year * 10000 + today.monthValue * 100 + today.dayOfMonth
    val maxPlays = plays.values.maxOrNull() ?: 0.0

    fun heard(s: Song) = plays[s.song.id] ?: 0.0

    /** Ranked by how much it is played, a little daily variety, and at most [ARTIST_SHARE] of the mix per artist. */
    fun pick(pool: List<Song>, salt: String, capArtists: Boolean = true): List<Song> {
        val rnd = Random(day xor salt.hashCode())
        val ranked = pool.sortedByDescending { s ->
            val play = if (heard(s) > 0 && maxPlays > 0) 2.5 * ln(1 + heard(s)) / ln(1 + maxPlays) else 0.0
            play + (if (s.song.liked) 1.0 else 0.0) + rnd.nextDouble() * 0.8
        }
        if (!capArtists) return ranked.take(TARGET_SONGS)
        val cap = maxOf(2, (TARGET_SONGS * ARTIST_SHARE).toInt())
        val perArtist = HashMap<String, Int>()
        val out = ArrayList<Song>()
        for (s in ranked) {
            val a = names(s).firstOrNull().orEmpty().lowercase()
            val n = perArtist.getOrDefault(a, 0)
            if (n >= cap) continue
            perArtist[a] = n + 1
            out += s
            if (out.size >= TARGET_SONGS) break
        }
        // A small library may not fill the mix under the cap; top up so it is not left short.
        if (out.size < MIN_MIX_SONGS) for (s in ranked) { if (s !in out) out += s; if (out.size >= TARGET_SONGS) break }
        return out.shuffled(rnd)
    }

    fun topArtists(list: List<Song>): List<String> =
        list.flatMap { names(it) }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3).map { it.key }

    val result = ArrayList<LibMix>()
    fun add(kind: MixKind, key: String, label: String, picked: List<Song>) {
        if (picked.size < MIN_MIX_SONGS || result.size >= MAX_MIXES) return
        val ids = picked.mapTo(HashSet()) { it.song.id }
        // Mixes sharing most of their songs are one mix twice.
        if (result.any { m ->
                val shared = m.songs.count { it.song.id in ids }
                shared.toDouble() / minOf(m.songs.size, picked.size) > MAX_OVERLAP
            }
        ) return
        result += LibMix(kind, key, label, topArtists(picked), picked)
    }

    // Favorites: the songs played most and the ones you loved.
    val played = songs.filter { heard(it) > 0 || it.song.liked }
    if (played.size >= FAVORITES_MIN_PLAYED) add(MixKind.Favorites, "favorites", "", pick(played.ifEmpty { songs }, "fav", false))

    // Artist mixes: the artists played most, two of the top few chosen by the day.
    val byArtist = songs.flatMap { s -> names(s).map { it to s } }.groupBy({ it.first }, { it.second })
    val anchors = byArtist.entries
        .filter { it.value.size >= MIN_ANCHOR_SONGS }
        .sortedByDescending { e -> e.value.sumOf { heard(it) } + e.value.size * 0.01 }
        .take(ANCHOR_CHOICES)
    val dayPick = anchors.shuffled(Random(day)).take(MAX_ARTIST_MIXES)
    dayPick.forEach { (artist, list) -> add(MixKind.Artist, artist.lowercase(), artist, pick(list, "artist$artist", false)) }

    // New Additions: songs added in the last 30 days.
    val now = LocalDateTime.now()
    val fresh = songs.filter { s -> s.song.inLibrary?.let { ChronoUnit.DAYS.between(it, now) in 0..FRESH_DAYS } == true }
    add(MixKind.Fresh, "fresh", "", pick(fresh, "fresh"))

    // Decades: songs of one decade, most played decades first.
    songs.filter { (it.song.year ?: 0) > 1900 }
        .groupBy { (it.song.year!! / 10) * 10 }
        .filter { it.value.size >= MIN_DECADE_SONGS }
        .entries.sortedByDescending { e -> e.value.sumOf { heard(it) } }
        .take(2)
        .forEach { (decade, list) -> add(MixKind.Decade, decade.toString(), decade.toString(), pick(list, "dec$decade")) }

    // Rediscover: played often before the last 90 days and not since.
    val rediscover = songs.filter { (pastPlays[it.song.id] ?: 0.0) >= 2 && heard(it) == 0.0 }
        .sortedByDescending { pastPlays[it.song.id] ?: 0.0 }.take(TARGET_SONGS * 2)
    add(MixKind.Rediscover, "rediscover", "", pick(rediscover, "red"))

    // Discover and Deep cuts: unplayed songs of the artists played most.
    val favArtists = byArtist.entries.sortedByDescending { e -> e.value.sumOf { heard(it) } }
        .filter { e -> e.value.sumOf { heard(it) } > 0 }.take(DEEP_CUT_ARTISTS).map { it.key }.toSet()
    val unplayed = songs.filter { heard(it) == 0.0 && (pastPlays[it.song.id] ?: 0.0) == 0.0 }
    add(MixKind.Discover, "discover", "", pick(unplayed.filter { s -> names(s).any { it in favArtists } }, "disc"))
    add(MixKind.DeepCuts, "deepcuts", "", pick(songs.filter { s -> heard(s) == 0.0 && names(s).any { it in favArtists } }, "deep"))

    // Year: this one, or the last.
    for (y in listOf(today.year, today.year - 1)) {
        val list = songs.filter { it.song.year == y }
        if (list.size >= MIN_MIX_SONGS) { add(MixKind.Year, y.toString(), y.toString(), pick(list, "year$y")); break }
    }
    return result
}
