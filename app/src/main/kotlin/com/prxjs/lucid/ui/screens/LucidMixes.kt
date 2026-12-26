/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * The way these mixes are chosen follows Mornye's library mixes (LGPL-3.0, github.com/mornyeapp/mornye,
 * services/library_mixes.dart): the same kinds, sizes and limits, built only from your own library,
 * stable for the day. Genre mixes need genre tags Lucid does not store yet, so they are not here.
 */

package com.prxjs.lucid.ui.screens

import com.prxjs.lucid.db.entities.Song
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.ln
import kotlin.random.Random

enum class MixKind { Favorites, Genre, Artist, Decade, Fresh, Rediscover, Discover, Year, DeepCuts }

class LibMix(val kind: MixKind, val key: String, val label: String, val artists: List<String>, val songs: List<Song>) {
    val title: String
        get() = when (kind) {
            MixKind.Favorites -> "Favorites Mix"
            MixKind.Genre -> "$label Mix"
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
private const val MAX_LEAD_MIXES = 2

private fun names(s: Song) = s.artists.map { it.name }

/**
 * @param plays how much each song was played lately (by id; recent plays count more)
 * @param pastPlays plays older than that
 */
fun buildLibraryMixes(
    songs: List<Song>,
    plays: Map<String, Double>,
    pastPlays: Map<String, Double>,
    /** Raw genre tags by the song's MediaStore audio id; empty when the phone has none. */
    genreTags: Map<String, String> = emptyMap(),
    today: LocalDate = LocalDate.now(),
    /** Songs played in the last 36 hours: they rank lower, and a mix made mostly of them is left out. */
    justPlayed: Set<String> = emptySet(),
): List<LibMix> {
    if (songs.size < MIN_LIBRARY) return emptyList()
    val day = today.year * 10000 + today.monthValue * 100 + today.dayOfMonth
    val maxPlays = plays.values.maxOrNull() ?: 0.0

    fun heard(s: Song) = plays[s.song.id] ?: 0.0

    /** How many of the mixes made so far feature each artist: later mixes lean away from them so the row varies. */
    val usage = HashMap<String, Int>()

    /** Ranked by how much it is played, a little daily variety, and at most [ARTIST_SHARE] of the mix per artist. */
    fun pick(pool: List<Song>, salt: String, capArtists: Boolean = true): List<Song> {
        val rnd = Random(day xor salt.hashCode())
        // Each song's score is worked out once. Drawing a new random number on every comparison made the
        // sort inconsistent and crashed it.
        val ranked = pool.map { s ->
            val play = if (heard(s) > 0 && maxPlays > 0) 2.5 * ln(1 + heard(s)) / ln(1 + maxPlays) else 0.0
            val seen = names(s).maxOfOrNull { usage[it.lowercase()] ?: 0 } ?: 0
            s to (play + (if (s.song.liked) 1.0 else 0.0) + rnd.nextDouble() * 1.1 - (if (s.song.id in justPlayed) 1.2 else 0.0) -
                0.9 * seen)
        }.sortedByDescending { it.second }.map { it.first }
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

    fun make(kind: MixKind, key: String, label: String, picked: List<Song>): LibMix? =
        if (picked.size < MIN_MIX_SONGS) null else LibMix(kind, key, label, topArtists(picked), picked)

    val made = ArrayList<LibMix>()
    /** Mixes sharing most of their songs are one mix twice; the earlier one keeps them. */
    fun accept(m: LibMix?): Boolean {
        if (m == null || made.size >= MAX_MIXES) return false
        // A mix you have just played through is used up: skip it until it has had a day to rest.
        if (m.kind != MixKind.Favorites && m.songs.count { it.song.id in justPlayed } * 100 >= m.songs.size * 60) return false
        val ids = m.songs.mapTo(HashSet()) { it.song.id }
        if (made.any { o -> o.songs.count { it.song.id in ids }.toDouble() / minOf(o.songs.size, m.songs.size) > MAX_OVERLAP }) return false
        // One artist leads at most two mixes (artist mixes and Favorites are about someone on purpose).
        if (m.kind != MixKind.Artist && m.kind != MixKind.Favorites) {
            val lead = m.artists.firstOrNull()
            if (lead != null && made.count { it.kind != MixKind.Artist && it.kind != MixKind.Favorites && it.artists.firstOrNull() == lead } >= MAX_LEAD_MIXES) return false
        }
        made += m
        m.songs.flatMap { names(it) }.groupingBy { it.lowercase() }.eachCount().forEach { (a, n) ->
            if (n >= 3) usage[a] = (usage[a] ?: 0) + 1
        }
        return true
    }
    fun <T> take(keys: Iterable<T>, count: Int, build: (T) -> LibMix?): List<LibMix> {
        val out = ArrayList<LibMix>()
        for (k in keys) { if (out.size == count) break; val m = build(k); if (accept(m)) out += m!! }
        return out
    }

    val now = LocalDateTime.now()
    val byArtist = songs.flatMap { s -> names(s).map { it to s } }.groupBy({ it.first }, { it.second })

    // Genre families of every song, from its tag.
    val families = HashMap<String, List<String>>()
    val familyLabels = HashMap<String, String>()
    for (s in songs) {
        val tag = genreTags[audioId(s)]
        val f = genreFamilies(tag, familyLabels)
        if (f.isNotEmpty()) families[s.song.id] = f
    }
    val familySongs = HashMap<String, MutableList<Song>>()
    for (s in songs) families[s.song.id]?.forEach { familySongs.getOrPut(it) { ArrayList() } += s }
    val rankedFamilies = familySongs.entries
        .filter { it.value.size >= MIN_CLUSTER_CORE }
        .sortedByDescending { e -> e.value.sumOf { heard(it) } + e.value.size * 0.001 }
        .map { it.key }
    fun genreMix(f: String) = make(
        MixKind.Genre, f, labelOfFamily(f, familyLabels),
        pick(familySongs[f].orEmpty(), "genre$f"),
    )

    val favorites = take(listOf(0), 1) {
        val played = songs.filter { heard(it) > 0 || it.song.liked }
        if (played.size >= FAVORITES_MIN_PLAYED) make(MixKind.Favorites, "favorites", "", pick(played, "fav", false)) else null
    }
    val tried = HashSet<String>()
    val genres = take(rankedFamilies, MAX_GENRE_MIXES) { tried += it; genreMix(it) }

    // Discoveries: new, forgotten, unplayed and the year.
    val fresh = songs.filter { s -> s.song.inLibrary?.let { ChronoUnit.DAYS.between(it, now) in 0..FRESH_DAYS } == true }
    val rediscover = songs.filter { (pastPlays[it.song.id] ?: 0.0) >= 2 && heard(it) == 0.0 }
        .sortedByDescending { pastPlays[it.song.id] ?: 0.0 }.take(TARGET_SONGS * 2)
    val favArtists = byArtist.entries.filter { e -> e.value.sumOf { heard(it) } > 0 }
        .sortedByDescending { e -> e.value.sumOf { heard(it) } }.take(DEEP_CUT_ARTISTS).map { it.key }.toSet()
    val unplayed = songs.filter { heard(it) == 0.0 && (pastPlays[it.song.id] ?: 0.0) == 0.0 }
    val year = listOf(today.year, today.year - 1).firstOrNull { y -> songs.count { it.song.year == y } >= MIN_MIX_SONGS }
    val found = take(
        listOf<() -> LibMix?>(
            { make(MixKind.Fresh, "fresh", "", pick(fresh, "fresh")) },
            { make(MixKind.Rediscover, "rediscover", "", pick(rediscover, "red")) },
            { make(MixKind.Discover, "discover", "", pick(unplayed.filter { s -> names(s).any { it in favArtists } }, "disc")) },
            { make(MixKind.DeepCuts, "deepcuts", "", pick(songs.filter { s -> heard(s) == 0.0 && names(s).any { it in favArtists } }, "deep")) },
            { year?.let { make(MixKind.Year, it.toString(), it.toString(), pick(songs.filter { s -> s.song.year == it }, "year$it")) } },
        ),
        5,
    ) { it() }

    val decades = take(
        songs.filter { (it.song.year ?: 0) > 1900 }.groupBy { (it.song.year!! / 10) * 10 }
            .filter { it.value.size >= MIN_DECADE_SONGS }
            .entries.sortedByDescending { e -> e.value.sumOf { heard(it) } }.map { it.key },
        MAX_DECADE_MIXES,
    ) { d -> make(MixKind.Decade, d.toString(), d.toString(), pick(songs.filter { (it.song.year ?: 0) / 10 * 10 == d }, "dec$d")) }

    // Artists played most; three of them where tags give little else.
    val sparse = made.size < 3 || families.size * 2 < songs.size
    val anchors = byArtist.entries.filter { it.value.size >= MIN_ANCHOR_SONGS }
        .sortedByDescending { e -> e.value.sumOf { heard(it) } + e.value.size * 0.01 }.take(ANCHOR_CHOICES)
        .shuffled(Random(day))
    val artists = take(anchors, if (sparse) 3 else MAX_ARTIST_MIXES) { (a, list) ->
        make(MixKind.Artist, a.lowercase(), a, pick(list, "artist$a", false))
    }
    // One more genre, a different one each day.
    val extra = take(rankedFamilies.filter { it !in tried }.shuffled(Random(day xor 0x5eed)), 1) { genreMix(it) }

    // Every kind gets a turn before any gets more, as Mornye orders its shelf.
    val ordered = favorites + genres.take(LEAD_GENRE_MIXES) + found + decades.take(1) + artists.take(1) +
        genres.drop(LEAD_GENRE_MIXES) + decades.drop(1) + artists.drop(1) + extra
    return ordered.take(MAX_MIXES)
}

private fun audioId(s: Song): String = android.net.Uri.parse(s.song.id).lastPathSegment.orEmpty()

private const val MAX_GENRE_MIXES = 5
private const val LEAD_GENRE_MIXES = 3
private const val MAX_DECADE_MIXES = 2
private const val MIN_CLUSTER_CORE = 12

// Genre families ported from Mornye: each name matches whole words of a tag. When several match,
// the one ending last wins, and the longer name breaks a tie.
private val GenreFamilies: List<Triple<String, String, List<String>>> = listOf(
    Triple("hiphop", "Hip-Hop", listOf("hip hop", "hiphop", "rap", "trap", "drill", "grime", "boom bap", "phonk", "gangsta")),
    Triple("rnb", "R&B", listOf("rnb", "soul", "neo soul", "funk", "motown", "new jack swing")),
    Triple("pop", "Pop", listOf("pop", "synthpop", "electropop", "europop", "teen pop", "top 40", "mandopop", "cantopop", "opm")),
    Triple("kpop", "K-Pop", listOf("k pop", "kpop", "korean pop")),
    Triple("jpop", "J-Pop", listOf("j pop", "jpop", "j rock", "jrock", "anime", "anisong", "city pop", "vocaloid", "visual kei")),
    Triple("rock", "Rock", listOf("rock", "grunge", "rockabilly", "britpop", "garage rock", "post rock")),
    Triple("metal", "Metal", listOf("metal", "metalcore", "deathcore", "djent", "thrash", "doom")),
    Triple("punk", "Punk", listOf("punk", "emo", "hardcore", "screamo")),
    Triple("indie", "Indie & Alternative", listOf("indie", "alternative", "alt", "shoegaze", "dream pop", "bedroom pop", "indie pop", "indie rock", "alternative rock", "alt rock")),
    Triple("electronic", "Electronic", listOf("electronic", "electronica", "edm", "house", "techno", "trance", "dubstep", "dnb", "jungle", "electro", "dance", "disco", "garage", "synthwave", "idm", "hardstyle", "future bass", "eurodance", "breakbeat", "club")),
    Triple("chill", "Chill & Lo-Fi", listOf("lofi", "lo fi", "chillhop", "chill", "chillout", "chillwave", "ambient", "downtempo", "trip hop", "new age", "lounge")),
    Triple("jazz", "Jazz", listOf("jazz", "bebop", "swing", "bossa nova", "big band", "smooth jazz")),
    Triple("blues", "Blues", listOf("blues")),
    Triple("classical", "Classical", listOf("classical", "orchestral", "orchestra", "baroque", "opera", "symphony", "chamber music")),
    Triple("soundtrack", "Soundtrack", listOf("soundtrack", "ost", "score", "film score", "video game music", "game music", "vgm", "musical", "show tunes")),
    Triple("country", "Country", listOf("country", "bluegrass", "americana", "honky tonk", "country pop")),
    Triple("folk", "Folk & Acoustic", listOf("folk", "acoustic", "singer songwriter", "indie folk")),
    Triple("latin", "Latin", listOf("latin", "latino", "latin pop", "reggaeton", "salsa", "bachata", "cumbia", "merengue", "dembow", "corridos", "regional mexican", "banda", "urbano latino", "samba", "sertanejo", "mpb", "tango")),
    Triple("reggae", "Reggae", listOf("reggae", "dancehall", "dub", "ska")),
    Triple("afro", "Afrobeats", listOf("afrobeats", "afrobeat", "afropop", "afro pop", "afro", "amapiano", "highlife", "afroswing")),
    Triple("gospel", "Gospel & Worship", listOf("gospel", "worship", "christian", "ccm", "praise")),
    Triple("dangdut", "Dangdut", listOf("dangdut", "koplo", "campursari")),
)

private val IgnoredGenres = setOf(
    "other", "others", "unknown", "misc", "miscellaneous", "music", "general", "various", "none", "genre",
    "default", "undefined", "unclassifiable",
)

private fun labelOfFamily(f: String, labels: Map<String, String>): String =
    GenreFamilies.firstOrNull { it.first == f }?.second ?: labels[f] ?: f.removePrefix("tag:")

/** The families a tag such as "Hip-Hop/Rap; R&B" names, in order; a part outside the families keeps its own. */
private fun genreFamilies(tag: String?, labels: MutableMap<String, String>): List<String> {
    if (tag.isNullOrBlank()) return emptyList()
    val protectedTag = tag
        .replace(Regex("\\br\\s*(?:&|'n'|n|and)\\s*b\\b", RegexOption.IGNORE_CASE), "RnB")
        .replace(Regex("\\bdrum\\s*(?:&|n|and)\\s*bass\\b", RegexOption.IGNORE_CASE), "DnB")
    val out = ArrayList<String>()
    for (part in protectedTag.split(Regex("[,;/|&\\\\\\u0000]"))) {
        val text = part.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        if (text.isEmpty() || text.length > 40 || text.all { it.isDigit() } || text in IgnoredGenres) continue
        val family = familyOf(text) ?: "tag:$text".also { labels.putIfAbsent(it, part.trim()) }
        if (family !in out) out += family
    }
    return out
}

private fun familyOf(text: String): String? {
    val padded = " $text "
    var best: String? = null
    var bestEnd = -1
    var bestLength = 0
    for ((family, _, names) in GenreFamilies) {
        for (name in names) {
            val at = padded.lastIndexOf(" $name ")
            if (at < 0) continue
            val end = at + name.length
            if (end > bestEnd || (end == bestEnd && name.length > bestLength)) {
                best = family; bestEnd = end; bestLength = name.length
            }
        }
    }
    return best
}

/** Genre tags of the songs on the phone, from Android's own genre list: audio id to its genres. */
object LocalGenres {
    private const val KEEP_MS = 15 * 60 * 1000L
    @Volatile private var kept: Pair<Long, Map<String, String>>? = null

    /** Reading Android's genre list takes a while on a big library, so a read is reused for 15 minutes. */
    fun load(context: android.content.Context): Map<String, String> {
        kept?.let { (at, map) -> if (System.currentTimeMillis() - at < KEEP_MS && map.isNotEmpty()) return map }
        return read(context).also { if (it.isNotEmpty()) kept = System.currentTimeMillis() to it }
    }

    private fun read(context: android.content.Context): Map<String, String> {
        val out = HashMap<String, String>()
        try {
            val volumes = if (android.os.Build.VERSION.SDK_INT >= 29) {
                android.provider.MediaStore.getExternalVolumeNames(context).toList()
            } else {
                listOf("external")
            }
            val resolver = context.contentResolver
            for (volume in volumes) {
                val genres = android.provider.MediaStore.Audio.Genres.getContentUri(volume)
                resolver.query(
                    genres,
                    arrayOf(android.provider.MediaStore.Audio.Genres._ID, android.provider.MediaStore.Audio.Genres.NAME),
                    null, null, null,
                )?.use { g ->
                    while (g.moveToNext()) {
                        val genreId = g.getLong(0)
                        val name = g.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                        val members = android.provider.MediaStore.Audio.Genres.Members.getContentUri(volume, genreId)
                        resolver.query(
                            members,
                            arrayOf(android.provider.MediaStore.Audio.Genres.Members.AUDIO_ID),
                            null, null, null,
                        )?.use { m ->
                            while (m.moveToNext()) {
                                val id = m.getLong(0).toString()
                                out[id] = out[id]?.let { "$it;$name" } ?: name
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // no genre list on this phone: mixes simply have no genres
        }
        return out
    }
}

// ---- Album picks ----

/** An album of the user's own library (downloads included) offered beside the mixes, as Mornye offers albums. */
class AlbumPick(val id: String, val title: String, val artist: String, val cover: String?, val songCount: Int)

private const val MIN_ALBUM_SONGS = 4
private const val ALBUM_PICKS = 4

/**
 * Up to [ALBUM_PICKS] albums, one per artist, chosen the way Mornye picks its albums: stable for the day and
 * changing with the next. Albums you play, albums that arrived lately and a little daily luck rank higher;
 * an album you have just played through rests for a day. Only albums with a cover and at least
 * [MIN_ALBUM_SONGS] songs of yours are offered, so a stray single is never an "album".
 */
fun buildAlbumPicks(
    songs: List<Song>,
    plays: Map<String, Double>,
    justPlayed: Set<String>,
    today: LocalDate = LocalDate.now(),
): List<AlbumPick> {
    val day = today.year * 10000 + today.monthValue * 100 + today.dayOfMonth
    val now = LocalDateTime.now()
    val rnd = Random(day xor 0xA1B0)
    val groups = songs.groupBy { it.album?.id ?: it.song.albumId }
    val scored = ArrayList<Pair<AlbumPick, Double>>()
    for ((id, list) in groups) {
        if (id.isNullOrBlank() || list.size < MIN_ALBUM_SONGS) continue
        val first = list.first()
        val title = first.album?.title ?: first.song.albumName ?: continue
        val cover = first.album?.thumbnailUrl ?: list.firstNotNullOfOrNull { it.song.thumbnailUrl }
        if (cover.isNullOrBlank()) continue
        val artist = list.flatMap { names(it) }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key.orEmpty()
        val played = list.sumOf { plays[it.song.id] ?: 0.0 }
        val newest = list.minOf { s -> s.song.inLibrary?.let { ChronoUnit.DAYS.between(it, now) } ?: 999L }
        val rested = list.count { it.song.id in justPlayed } * 2 >= list.size
        val score = 1.6 * ln(1 + played) + (if (newest in 0..45) 1.0 else 0.0) +
            (if (list.any { it.song.liked }) 0.6 else 0.0) + rnd.nextDouble() * 1.4 - (if (rested) 1.5 else 0.0)
        scored += AlbumPick(id, title, artist, cover, list.size) to score
    }
    val seen = HashSet<String>()
    val out = ArrayList<AlbumPick>()
    for ((pick, _) in scored.sortedByDescending { it.second }) {
        if (!seen.add(pick.artist.lowercase())) continue
        out += pick
        if (out.size == ALBUM_PICKS) break
    }
    return out
}

