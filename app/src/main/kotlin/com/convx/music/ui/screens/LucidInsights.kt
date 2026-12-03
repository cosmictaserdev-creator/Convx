/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.convx.music.LocalDatabase
import com.convx.music.db.entities.EventWithSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val Cream = Color(0xFFF2EADF)
private val Dim = Color(0xFF9A948B)
private val CardBg = Color(0xFF1C1C1E)
private val BarOff = Color(0xFF3A3A3C)

class RankRow(val title: String, val subtitle: String, val ms: Long)

class LucidInsights(
    val totalMs: Long,
    val songsPlayed: Int,
    val artistsPlayed: Int,
    val listeningDays: Int,
    val currentStreak: Int,
    val longestStreak: Int,
    val sinceLabel: String,
    val monthMs: Long,
    val monthChangePct: Int?,
    val dailyBars: List<Float>,
    val newArtists: List<String>,
    val yearBars: List<Float>,
    val yearLabels: List<String>,
    val bestMonthLabel: String,
    val bestMonthMs: Long,
    val tags: List<Pair<String, String>>,
    val decades: List<Pair<String, Long>>,
    val dowBars: List<Float>,
    val favoriteDay: String,
    val biggestDayLabel: String,
    val biggestDayMs: Long,
    val avgListeningDayMs: Long,
    val bingeTitle: String,
    val bingeCount: Int,
    val bingeDate: String,
    val topArtists: List<RankRow>,
    val topAlbums: List<RankRow>,
    val topTracks: List<RankRow>,
)

private fun fmtLong(ms: Long): String {
    val minutes = ms / 60_000L
    return if (minutes >= 60) "%.1f h".format(minutes / 60f) else "$minutes min"
}

private fun monthName(d: LocalDate): String =
    d.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + d.year

private fun dateLabel(d: LocalDate): String =
    d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.dayOfMonth + ", " + d.year

internal fun computeInsights(events: List<EventWithSong>, today: LocalDate): LucidInsights? {
    if (events.isEmpty()) return null
    val dayMs = HashMap<LocalDate, Long>()
    val songMs = HashMap<String, Long>()
    val songTitle = HashMap<String, String>()
    val songArtist = HashMap<String, String>()
    val artistMs = HashMap<String, Long>()
    val artistFirst = HashMap<String, LocalDate>()
    val artistName = HashMap<String, String>()
    val albumMs = HashMap<String, Long>()
    val albumTitle = HashMap<String, String>()
    val albumArtist = HashMap<String, String>()
    val decadeMs = HashMap<Int, Long>()
    val dowMs = LongArray(7)
    val dayBySong = HashMap<LocalDate, HashMap<String, Int>>()
    var total = 0L
    var weekendMs = 0L
    var nightMs = 0L
    var morningMs = 0L
    var earliest: LocalDate = today

    for (e in events) {
        val ms = e.event.playTime
        val ts = e.event.timestamp
        val date = ts.toLocalDate()
        val song = e.song
        val sid = song.song.id
        total += ms
        if (date.isBefore(earliest)) earliest = date
        dayMs[date] = (dayMs[date] ?: 0L) + ms
        songMs[sid] = (songMs[sid] ?: 0L) + ms
        songTitle[sid] = song.song.title
        val firstArtist = song.artists.firstOrNull()
        songArtist[sid] = firstArtist?.name ?: ""
        val seenArtists = HashSet<String>()
        for (a in song.artists) {
            if (!seenArtists.add(a.id)) continue
            artistMs[a.id] = (artistMs[a.id] ?: 0L) + ms
            artistName[a.id] = a.name
            val f = artistFirst[a.id]
            if (f == null || date.isBefore(f)) artistFirst[a.id] = date
        }
        val album = song.album
        if (album != null) {
            albumMs[album.id] = (albumMs[album.id] ?: 0L) + ms
            albumTitle[album.id] = album.title
            albumArtist[album.id] = firstArtist?.name ?: ""
        }
        val year = song.song.year
        if (year != null && year in 1900..2100) {
            val dec = year / 10 * 10
            decadeMs[dec] = (decadeMs[dec] ?: 0L) + ms
        }
        val dow = date.dayOfWeek
        dowMs[dow.value - 1] = dowMs[dow.value - 1] + ms
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) weekendMs += ms
        val hour = ts.hour
        if (hour >= 22 || hour < 4) nightMs += ms
        if (hour in 5..8) morningMs += ms
        val m = dayBySong.getOrPut(date) { HashMap() }
        m[sid] = (m[sid] ?: 0) + 1
    }
    if (total <= 0L) return null

    val days = dayMs.keys.sorted()
    var longest = 0
    var run = 0
    var prev: LocalDate? = null
    for (d in days) {
        run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
        if (run > longest) longest = run
        prev = d
    }
    var current = 0
    var cursor: LocalDate? = when {
        dayMs.containsKey(today) -> today
        dayMs.containsKey(today.minusDays(1)) -> today.minusDays(1)
        else -> null
    }
    while (cursor != null && dayMs.containsKey(cursor)) {
        current++
        cursor = cursor.minusDays(1)
    }

    fun rangeMs(from: LocalDate, to: LocalDate): Long {
        var s = 0L
        var d = from
        while (!d.isAfter(to)) {
            s += dayMs[d] ?: 0L
            d = d.plusDays(1)
        }
        return s
    }
    val monthStart = today.minusDays(29)
    val monthMs = rangeMs(monthStart, today)
    val prevMonthMs = rangeMs(monthStart.minusDays(30), monthStart.minusDays(1))
    val changePct = if (prevMonthMs > 0) ((monthMs - prevMonthMs) * 100 / prevMonthMs).toInt() else null
    val dailyRaw = (0 until 30).map { (dayMs[monthStart.plusDays(it.toLong())] ?: 0L).toFloat() }
    val dailyMax = dailyRaw.maxOrNull() ?: 0f
    val dailyBars = dailyRaw.map { if (dailyMax > 0f) it / dailyMax else 0f }

    val newArtistIds = artistFirst.filter { !it.value.isBefore(monthStart) }.keys
        .sortedByDescending { artistMs[it] ?: 0L }
    val newArtists = newArtistIds.map { artistName[it] ?: "" }

    val yearRaw = ArrayList<Long>()
    val yearLabels = ArrayList<String>()
    var bestMs = 0L
    var bestLabel = ""
    for (i in 11 downTo 0) {
        val first = today.withDayOfMonth(1).minusMonths(i.toLong())
        val last = first.plusMonths(1).minusDays(1)
        val ms = rangeMs(first, last)
        yearRaw.add(ms)
        yearLabels.add(first.month.getDisplayName(TextStyle.NARROW, Locale.getDefault()))
        if (ms > bestMs) {
            bestMs = ms
            bestLabel = first.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + first.year
        }
    }
    val yMax = (yearRaw.maxOrNull() ?: 0L).toFloat()
    val yearBars = yearRaw.map { if (yMax > 0f) it / yMax else 0f }

    val weekendShare = (weekendMs * 100 / total).toInt()
    val nightShare = (nightMs * 100 / total).toInt()
    val morningShare = (morningMs * 100 / total).toInt()
    val tags = ArrayList<Pair<String, String>>()
    if (newArtistIds.size >= 8) tags.add("Explorer" to "${newArtistIds.size} new artists in the last 30 days")
    val topArtistShare = (artistMs.values.maxOrNull() ?: 0L) * 100 / total
    if (topArtistShare >= 35) tags.add("Loyalist" to "$topArtistShare% of your listening is one artist")
    if (weekendShare >= 40) tags.add("Weekend listener" to "$weekendShare% of your listening falls on Saturday and Sunday")
    if (nightShare >= 35) tags.add("Night owl" to "$nightShare% of your listening is between 10 pm and 4 am")
    if (morningShare >= 30) tags.add("Early bird" to "$morningShare% of your listening is between 5 and 9 am")
    if (tags.isEmpty()) tags.add("Balanced listener" to "You listen across the whole week")

    val decades = decadeMs.entries.sortedBy { it.key }.map {
        val label = if (it.key >= 2000) "${(it.key % 100).toString().padStart(2, '0')}s" else "${it.key % 100}s"
        label to it.value
    }

    val dowMax = (dowMs.maxOrNull() ?: 0L).toFloat()
    val dowBars = dowMs.map { if (dowMax > 0f) it / dowMax else 0f }
    val favIdx = dowMs.indices.maxByOrNull { dowMs[it] } ?: 0
    val favoriteDay = DayOfWeek.of(favIdx + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())
    val biggest = dayMs.entries.maxByOrNull { it.value }!!
    val bingeEntry = dayBySong[biggest.key]!!.entries.maxByOrNull { it.value }!!

    fun top(map: Map<String, Long>, title: Map<String, String>, sub: Map<String, String>): List<RankRow> =
        map.entries.sortedByDescending { it.value }.take(5).map { RankRow(title[it.key] ?: "", sub[it.key] ?: "", it.value) }

    return LucidInsights(
        totalMs = total,
        songsPlayed = songMs.size,
        artistsPlayed = artistMs.size,
        listeningDays = days.size,
        currentStreak = current,
        longestStreak = longest,
        sinceLabel = monthName(earliest),
        monthMs = monthMs,
        monthChangePct = changePct,
        dailyBars = dailyBars,
        newArtists = newArtists,
        yearBars = yearBars,
        yearLabels = yearLabels,
        bestMonthLabel = bestLabel,
        bestMonthMs = bestMs,
        tags = tags,
        decades = decades,
        dowBars = dowBars,
        favoriteDay = favoriteDay,
        biggestDayLabel = dateLabel(biggest.key),
        biggestDayMs = biggest.value,
        avgListeningDayMs = total / days.size,
        bingeTitle = songTitle[bingeEntry.key] ?: "",
        bingeCount = bingeEntry.value,
        bingeDate = dateLabel(biggest.key),
        topArtists = artistMs.entries.sortedByDescending { it.value }.take(5)
            .map { RankRow(artistName[it.key] ?: "", "", it.value) },
        topAlbums = top(albumMs, albumTitle, albumArtist),
        topTracks = top(songMs, songTitle, songArtist),
    )
}

@Composable
fun LucidInsightsSection(navController: NavController) {
    val database = LocalDatabase.current.get()
    val events by remember { database.events() }.collectAsState(initial = null)
    val insights by produceState<LucidInsights?>(null, events) {
        val list = events
        value = if (list == null) null else withContext(Dispatchers.Default) { computeInsights(list, LocalDate.now()) }
    }
    val context = LocalContext.current
    val taste by produceState<TasteStats?>(null, events) {
        val list = events
        value = if (list == null) null else withContext(Dispatchers.IO) { runCatching { computeTaste(context, list) }.getOrNull() }
    }
    val songCount by remember { database.allSongs().map { it.size } }.collectAsState(initial = 0)
    val albumCount by remember { database.albumsBySongCountAsc().map { it.size } }.collectAsState(initial = 0)
    val playlistCount by remember { database.playlistsBySongCountAsc().map { it.size } }.collectAsState(initial = 0)
    val lovedCount by remember { database.likedSongsCount() }.collectAsState(initial = 0)

    val ins = insights
    if (ins == null) {
        Spacer(Modifier.height(20.dp))
        Text(
            "Play some music and your listening stats will show up here.",
            color = Dim,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        return
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            ins.tags.joinToString("  ·  ") { it.first } + "\nListening since ${ins.sinceLabel}",
            color = Dim,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        InsightSection("All time") {
            StatGrid(
                listOf(
                    fmtLong(ins.totalMs) to "Listening time",
                    "${ins.songsPlayed}" to "Songs played",
                    "${ins.artistsPlayed}" to "Artists played",
                    "${ins.listeningDays} days" to "Listening days",
                    "${ins.currentStreak} days" to "Current streak",
                    "${ins.longestStreak} days" to "Longest streak",
                ),
            )
        }

        InsightSection("Last 30 days") {
            Text(fmtLong(ins.monthMs), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            val pct = ins.monthChangePct
            if (pct != null) {
                Text(
                    if (pct >= 0) "$pct% more than the period before" else "${-pct}% less than the period before",
                    color = Dim,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(12.dp))
            Bars(ins.dailyBars, null, 80.dp)
            if (ins.newArtists.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("New discoveries", color = Dim, fontSize = 13.sp)
                    val shown = ins.newArtists.take(3).joinToString(", ")
                    val more = ins.newArtists.size - 3
                    Text(
                        if (more > 0) "$shown, +$more" else shown,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                    )
                }
            }
        }

        InsightSection("Last 12 months") {
            Bars(ins.yearBars, ins.yearLabels, 80.dp)
            Spacer(Modifier.height(10.dp))
            KeyValue("Best month", ins.bestMonthLabel + "  ·  " + fmtLong(ins.bestMonthMs))
        }

        InsightSection("Listener type") {
            ins.tags.forEach { (title, detail) ->
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, color = Dim, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
            }
        }

        if (ins.decades.isNotEmpty()) {
            val maxDec = (ins.decades.maxOfOrNull { it.second } ?: 1L).toFloat()
            val sumDec = ins.decades.sumOf { it.second }.coerceAtLeast(1L)
            val topDec = ins.decades.maxByOrNull { it.second }!!
            InsightSection("Decades") {
                Bars(ins.decades.map { it.second / maxDec }, ins.decades.map { it.first }, 80.dp)
                Spacer(Modifier.height(10.dp))
                KeyValue("Most played decade", "${topDec.first}  ·  ${topDec.second * 100 / sumDec}%")
                Text("For songs whose release year your library knows.", color = Dim, fontSize = 12.sp)
            }
        }

        taste?.let { t ->
            if (t.genres.isNotEmpty()) InsightSection("Music taste") {
                ShareRows(t.genres)
                Text("From the genre tags in your files.", color = Dim, fontSize = 12.sp)
            }
            if (t.lossless + t.lossy > 0L) InsightSection("Sound quality") {
                ShareRows(listOf("Lossless" to t.lossless, "Lossy" to t.lossy).filter { it.second > 0L })
                Spacer(Modifier.height(10.dp))
                Text("FORMATS", color = Dim, fontSize = 11.sp)
                ShareRows(t.codecs)
            }
        }

        InsightSection("Listening habits") {
            val labels = (1..7).map { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
            Bars(ins.dowBars, labels, 80.dp)
            Spacer(Modifier.height(10.dp))
            KeyValue("Favorite day", ins.favoriteDay)
            KeyValue("Biggest day", ins.biggestDayLabel + "  ·  " + fmtLong(ins.biggestDayMs))
            KeyValue("On a listening day", fmtLong(ins.avgListeningDayMs))
            if (ins.bingeTitle.isNotBlank()) {
                KeyValue("Couldn't stop playing", ins.bingeTitle)
                Text("You played it ${ins.bingeCount} times on ${ins.bingeDate}.", color = Dim, fontSize = 12.sp)
            }
        }

        if (ins.topArtists.isNotEmpty()) InsightSection("Top artists") { RankList(ins.topArtists) }
        if (ins.topAlbums.isNotEmpty()) InsightSection("Top albums") { RankList(ins.topAlbums) }
        if (ins.topTracks.isNotEmpty()) InsightSection("Top tracks") { RankList(ins.topTracks) }

        InsightSection("Your collection") {
            StatGrid(
                listOf(
                    "$songCount" to "Songs",
                    "$albumCount" to "Albums",
                    "$playlistCount" to "Playlists",
                    "$lovedCount" to "Loved",
                ),
            )
        }
    }
}

@Composable
private fun InsightSection(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(24.dp))
    Text(
        title.uppercase(),
        color = Dim,
        fontSize = 13.sp,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp),
    )
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).padding(18.dp),
    ) { content() }
}

@Composable
private fun StatGrid(items: List<Pair<String, String>>) {
    items.chunked(2).forEachIndexed { i, row ->
        if (i > 0) Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            row.forEach { (value, label) ->
                Column(Modifier.weight(1f)) {
                    Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    Text(label, color = Dim, fontSize = 12.sp)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun KeyValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Dim, fontSize = 14.sp)
        Text(
            value,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
        )
    }
}

@Composable
private fun Bars(values: List<Float>, labels: List<String>?, height: Dp) {
    val peak = values.maxOrNull() ?: 0f
    Row(
        Modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEach { v ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(v.coerceIn(0.03f, 1f))
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (v >= peak && peak > 0f) Cream else if (v > 0f) Cream.copy(alpha = 0.55f) else BarOff),
            )
        }
    }
    if (labels != null) {
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            labels.forEach { l ->
                Text(l, color = Dim, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RankList(rows: List<RankRow>) {
    rows.forEachIndexed { i, r ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", color = Dim, fontSize = 14.sp, modifier = Modifier.padding(end = 14.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, color = Color.White, fontSize = 15.sp, maxLines = 1, fontWeight = FontWeight.SemiBold)
                if (r.subtitle.isNotBlank()) Text(r.subtitle, color = Dim, fontSize = 12.sp, maxLines = 1)
            }
            Text(fmtLong(r.ms), color = Dim, fontSize = 13.sp)
        }
    }
}


class TasteStats(
    val genres: List<Pair<String, Long>>,
    val lossless: Long,
    val lossy: Long,
    val codecs: List<Pair<String, Long>>,
)

private val LOSSLESS_MIMES = setOf(
    "audio/flac", "audio/x-flac", "audio/wav", "audio/x-wav", "audio/wave", "audio/aiff", "audio/x-aiff", "audio/alac",
)

private fun codecName(mime: String): String = when {
    mime.contains("flac") -> "FLAC"
    mime.contains("mpeg") || mime.contains("mp3") -> "MP3"
    mime.contains("mp4") || mime.contains("aac") || mime.contains("m4a") -> "AAC"
    mime.contains("opus") -> "Opus"
    mime.contains("ogg") || mime.contains("vorbis") -> "Vorbis"
    mime.contains("wav") || mime.contains("wave") -> "WAV"
    mime.contains("aiff") -> "AIFF"
    mime.contains("alac") -> "ALAC"
    else -> mime.substringAfter('/').uppercase()
}

/** Genre and format of the device files you listened to, weighted by listening time. */
private fun computeTaste(context: android.content.Context, events: List<EventWithSong>): TasteStats {
    val msBySong = HashMap<Long, Long>()
    for (e in events) {
        val id = e.song.song.id.substringAfterLast('/').toLongOrNull() ?: continue
        if (!e.song.song.id.startsWith("content://")) continue
        msBySong[id] = (msBySong[id] ?: 0L) + e.event.playTime
    }
    if (msBySong.isEmpty()) return TasteStats(emptyList(), 0L, 0L, emptyList())

    val hasGenre = android.os.Build.VERSION.SDK_INT >= 30
    val projection = if (hasGenre) arrayOf("_id", "mime_type", "genre") else arrayOf("_id", "mime_type")
    val genreMs = HashMap<String, Long>()
    val codecMs = HashMap<String, Long>()
    var lossless = 0L
    var lossy = 0L
    context.contentResolver.query(
        android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, null,
    )?.use { c ->
        val idCol = c.getColumnIndexOrThrow("_id")
        val mimeCol = c.getColumnIndexOrThrow("mime_type")
        val genreCol = if (hasGenre) c.getColumnIndex("genre") else -1
        while (c.moveToNext()) {
            val ms = msBySong[c.getLong(idCol)] ?: continue
            val mime = (c.getString(mimeCol) ?: "").lowercase()
            if (mime.isNotEmpty()) {
                if (mime in LOSSLESS_MIMES) lossless += ms else lossy += ms
                val codec = codecName(mime)
                codecMs[codec] = (codecMs[codec] ?: 0L) + ms
            }
            if (genreCol >= 0) {
                val raw = c.getString(genreCol)
                if (!raw.isNullOrBlank()) {
                    raw.split(';', ',').map { it.trim() }.filter { it.isNotEmpty() && !it.all { ch -> ch.isDigit() } }.forEach { g ->
                        genreMs[g] = (genreMs[g] ?: 0L) + ms
                    }
                }
            }
        }
    }
    return TasteStats(
        genres = genreMs.entries.sortedByDescending { it.value }.take(6).map { it.key to it.value },
        lossless = lossless,
        lossy = lossy,
        codecs = codecMs.entries.sortedByDescending { it.value }.take(4).map { it.key to it.value },
    )
}

@Composable
private fun ShareRows(rows: List<Pair<String, Long>>) {
    val sum = rows.sumOf { it.second }.coerceAtLeast(1L)
    rows.forEach { (label, v) ->
        val frac = v.toFloat() / sum
        Column(Modifier.padding(vertical = 5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = Color.White, fontSize = 14.sp)
                Text("${(frac * 100).toInt()}%", color = Dim, fontSize = 13.sp)
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(BarOff)) {
                Box(Modifier.fillMaxWidth(frac.coerceIn(0.01f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Cream))
            }
        }
    }
}
