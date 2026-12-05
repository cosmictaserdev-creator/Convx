/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.convx.music.LocalDatabase
import com.convx.music.constants.PauseListenHistoryKey
import com.convx.music.db.entities.EventWithSong
import com.convx.music.ui.ios.compat.Switch
import com.convx.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max

private val Blue = Color(0xFF0A84FF)
private val CardBg = Color(0xFF1C1C1E)
private val Dim = Color(0xFF8E8E93)
private val Track = Color(0xFF3A3A3C)

private class StatSong(val title: String, val art: String?, val artists: String, val ms: Long)
private class StatArtist(val name: String, val art: String?, val ms: Long)
private class PeriodStats(
    val totalMs: Long,
    val plays: Int,
    val tracks: Int,
    val activeDays: Int,
    val days: List<Pair<String, Long>>,
    val artists: List<StatArtist>,
    val songs: List<StatSong>,
)

private fun minutes(ms: Long): String {
    val m = ms / 60_000L
    return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"
}

private fun computePeriod(events: List<EventWithSong>, from: LocalDateTime): PeriodStats {
    val inRange = events.filter { it.event.timestamp >= from && it.event.playTime > 0 }
    val dayMs = java.util.TreeMap<LocalDate, Long>()
    val songMs = HashMap<String, Long>()
    val songRef = HashMap<String, EventWithSong>()
    val artistMs = HashMap<String, Long>()
    val artistArt = HashMap<String, String?>()
    var plays = 0
    for (e in inRange) {
        val ms = e.event.playTime
        if (ms >= 30_000L) plays++
        val d = e.event.timestamp.toLocalDate()
        dayMs[d] = (dayMs[d] ?: 0L) + ms
        val id = e.song.song.id
        songMs[id] = (songMs[id] ?: 0L) + ms
        songRef.putIfAbsent(id, e)
        for (a in e.song.artists) {
            artistMs[a.name] = (artistMs[a.name] ?: 0L) + ms
            if (artistArt[a.name] == null) artistArt[a.name] = a.thumbnailUrl
        }
    }
    val days = dayMs.entries.toList().takeLast(7).map { (d, ms) ->
        (d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.dayOfMonth) to ms
    }
    val artists = artistMs.entries.sortedByDescending { it.value }.take(8)
        .map { StatArtist(it.key, artistArt[it.key], it.value) }
    val songs = songMs.entries.sortedByDescending { it.value }.take(25).mapNotNull { (id, ms) ->
        val e = songRef[id] ?: return@mapNotNull null
        StatSong(e.song.song.title, e.song.song.thumbnailUrl, e.song.artists.joinToString(", ") { it.name }, ms)
    }
    return PeriodStats(inRange.sumOf { it.event.playTime }, plays, songMs.size, dayMs.size, days, artists, songs)
}

@Composable
fun LucidStatsScreen(navController: NavController) {
    val database = LocalDatabase.current.get()
    val events by remember { database.events() }.collectAsState(initial = null)
    var period by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val (paused, setPaused) = rememberPreference(PauseListenHistoryKey, false)
    val stats by produceState<PeriodStats?>(null, events, period) {
        val list = events
        value = if (list == null) null else withContext(Dispatchers.Default) {
            val from = when (period) {
                0 -> LocalDateTime.now().minusDays(7)
                1 -> LocalDateTime.now().minusDays(30)
                else -> LocalDate.now().withDayOfYear(1).atStartOfDay()
            }
            computePeriod(list, from)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2C2C2E))
                    .clickable { navController.navigateUp() },
                contentAlignment = Alignment.Center,
            ) { Text("‹", color = Color.White, fontSize = 28.sp) }
            Text("Listening statistics", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(14.dp))

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardBg).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Record listening", color = Color.White, fontSize = 17.sp)
                Text("Stored only on this device. A play counts after 30 seconds.", color = Dim, fontSize = 13.sp)
            }
            Switch(checked = !paused, onCheckedChange = { setPaused(!it) })
        }
        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).padding(4.dp)) {
            listOf("7 days", "30 days", LocalDate.now().year.toString()).forEachIndexed { i, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (period == i) Track else Color.Transparent)
                        .clickable { period = i }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (period == i) Color.White else Dim, fontSize = 15.sp, fontWeight = if (period == i) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }

        val s = stats
        if (s == null || s.totalMs == 0L) {
            Spacer(Modifier.height(40.dp))
            Text(
                if (s == null) "Loading…" else "Nothing recorded in this period yet.",
                color = Dim,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Spacer(Modifier.height(26.dp))
            Text(minutes(s.totalMs), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
            Text(
                "${s.plays} plays · ${s.tracks} tracks · ${s.activeDays} active days",
                color = Color(0xFFD1D1D6),
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp),
            )

            if (s.days.isNotEmpty()) {
                Header("Recent listening days · minutes")
                val top = max(1L, s.days.maxOf { it.second })
                Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 6.dp)) {
                    s.days.forEach { (label, ms) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.width(62.dp))
                            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Track)) {
                                Box(Modifier.fillMaxWidth((ms.toFloat() / top).coerceIn(0.03f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Blue))
                            }
                            Text("${ms / 60_000L}", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.width(40.dp))
                        }
                    }
                }
            }

            if (s.artists.isNotEmpty()) {
                Header("Top artists")
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    s.artists.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                            AsyncImage(
                                model = a.art,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(54.dp).clip(CircleShape).background(CardBg),
                            )
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(a.name, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(minutes(a.ms), color = Dim, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            if (s.songs.isNotEmpty()) {
                Header("Top tracks")
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    s.songs.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                            AsyncImage(
                                model = t.art,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)).background(CardBg),
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(t.title, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(t.artists, color = Dim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(minutes(t.ms), color = Dim, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(30.dp))
        Text(
            "Clear listening statistics",
            color = Color(0xFFFF6B63),
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { confirmClear = true }.padding(vertical = 14.dp),
        )
        Spacer(Modifier.height(140.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear listening statistics?") },
            text = { Text("This deletes your recorded listening history on this device. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    database.query { clearListenHistory() }
                }) { Text("Clear", color = Color(0xFFFF6B63)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Header(text: String) {
    Text(text, color = Dim, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 28.dp, bottom = 14.dp))
}
