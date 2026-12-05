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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.convx.music.LocalDatabase
import com.convx.music.LocalPlayerAwareWindowInsets
import com.convx.music.LocalPlayerConnection
import com.convx.music.db.entities.Song
import com.convx.music.extensions.toMediaItem
import com.convx.music.playback.queues.ListQueue
import com.convx.music.ui.ios.compat.Switch
import com.convx.music.utils.dataStore
import com.convx.music.utils.rememberPreference
import kotlinx.coroutines.launch

private val Blue = Color(0xFF0A84FF)
private val CardBg = Color(0xFF1C1C1E)
private val Dim = Color(0xFF8E8E93)
private val Tile = Color(0xFF2C2C2E)

private val HomeOrderKey = stringPreferencesKey("lucidHomeOrder")
private val HomeHiddenKey = stringPreferencesKey("lucidHomeHidden")
private val HomeLastCountKey = intPreferencesKey("lucidHomeLastCount")

private val AllSections = listOf(
    Triple("top_picks", "Top Picks for You", "Mixes built from your own library"),
    Triple("recent", "Recently Played", "Songs you played lately"),
    Triple("quick", "Quick play", "Your most played songs, one tap to play"),
    Triple("added", "Recently added", "The newest songs in your library"),
)

private fun parse(raw: String) = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }

private fun orderedIds(raw: String): List<String> {
    val saved = parse(raw).filter { id -> AllSections.any { it.first == id } }
    return saved + AllSections.map { it.first }.filter { it !in saved }
}

private class Mix(val title: String, val artists: String, val colors: List<Color>, val songs: List<Song>)

@Composable
fun LucidHomeScreen(navController: NavController) {
    val playerConnection = LocalPlayerConnection.current
    val database = LocalDatabase.current.get()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val added by remember { database.localSongsByCreateDateAsc() }.collectAsState(initial = emptyList())
    val liked by remember { database.likedSongsByRowIdAsc() }.collectAsState(initial = emptyList())
    val top by remember { database.mostPlayedSongs(0L, 24) }.collectAsState(initial = emptyList())
    val events by remember { database.recentEvents(80) }.collectAsState(initial = emptyList())

    val recent = remember(events) { events.map { it.song }.distinctBy { it.id }.take(16) }
    val newest = remember(added) { added.asReversed().take(20) }
    val throwback = remember(added) { added.take(60).shuffled().take(30) }

    val order by rememberPreference(HomeOrderKey, "")
    val hidden by rememberPreference(HomeHiddenKey, "")
    val lastCount by rememberPreference(HomeLastCountKey, -1)
    val startCount = remember { lastCount } // what the library held at the previous visit
    val newSince = if (startCount in 0 until added.size) added.size - startCount else 0

    val sizeNow by rememberUpdatedState(added.size)
    DisposableEffect(Unit) {
        onDispose {
            if (sizeNow > 0) scope.launch { context.dataStore.edit { it[HomeLastCountKey] = sizeNow } }
        }
    }

    fun play(list: List<Song>, index: Int, title: String) {
        val pc = playerConnection ?: return
        if (list.isEmpty()) return
        pc.playQueue(ListQueue(title = title, items = list.map { it.toMediaItem() }, startIndex = index))
    }

    fun names(list: List<Song>) =
        list.flatMap { s -> s.artists.map { it.name } }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(4).joinToString(", ") { it.key }

    val mixes = remember(liked, top, newest, throwback) {
        listOf(
            Mix("Favorites\nMix", names(liked), listOf(Color(0xFF9B5DE5), Color(0xFF5B3FD0)), liked.shuffled()),
            Mix("Most Played\nMix", names(top), listOf(Color(0xFF00B4DB), Color(0xFF0072B5)), top),
            Mix("New Additions\nMix", names(newest), listOf(Color(0xFFFF8008), Color(0xFFFFC837)), newest),
            Mix("Throwback\nMix", names(throwback), listOf(Color(0xFFDD2476), Color(0xFF8E2DE2)), throwback),
        ).filter { it.songs.isNotEmpty() }
    }

    val hiddenSet = parse(hidden).toSet()
    val inset = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(top = maxOf(inset.calculateTopPadding(), 116.dp), bottom = inset.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "sub") {
            Text(
                if (newSince > 0) "$newSince songs added since your last visit" else "${added.size} songs in your library",
                color = Dim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        orderedIds(order).filter { it !in hiddenSet }.forEach { id ->
            when (id) {
                "top_picks" -> if (mixes.isNotEmpty()) item(key = id) {
                    Header("Top Picks for You")
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(mixes) { _, m ->
                            Box(
                                Modifier.width(230.dp).height(290.dp).clip(RoundedCornerShape(22.dp))
                                    .background(Brush.verticalGradient(m.colors))
                                    .clickable { play(m.songs, 0, m.title.replace("\n", " ")) },
                            ) {
                                Text(
                                    m.title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center),
                                )
                                Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                                    Text("Made from your library", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                                    Text(m.artists, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                "recent" -> if (recent.isNotEmpty()) item(key = id) {
                    Header("Recently Played")
                    SongRow(recent) { i -> play(recent, i, "Recently Played") }
                }
                "quick" -> if (top.isNotEmpty()) item(key = id) {
                    Header("Quick play")
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val cols = top.chunked(3)
                        itemsIndexed(cols) { ci, col ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                col.forEachIndexed { ri, s ->
                                    Column(Modifier.width(104.dp).clickable { play(top, ci * 3 + ri, "Quick play") }) {
                                        Art(s, 104.dp, 10.dp)
                                        Text(s.song.title, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                "added" -> if (newest.isNotEmpty()) item(key = id) {
                    Header("Recently added")
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(newest) { i, s -> SongCard(s) { play(newest, i, "Recently added") } }
                        item {
                            Column(
                                Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)).background(Tile)
                                    .clickable { navController.navigate("library") }.padding(14.dp),
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Text("Library", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text("${added.size} tracks", color = Dim, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        item(key = "edit") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "☰  Edit Home", color = Blue, fontSize = 15.sp,
                    modifier = Modifier.clickable { navController.navigate("lucid/edit_home") }.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun Header(t: String) =
    Text(t, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, bottom = 10.dp))

@Composable
private fun Art(s: Song, size: androidx.compose.ui.unit.Dp, corner: androidx.compose.ui.unit.Dp) =
    AsyncImage(
        model = s.song.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(RoundedCornerShape(corner)).background(Tile),
    )

@Composable
private fun SongCard(s: Song, onClick: () -> Unit) =
    Column(Modifier.width(150.dp).clickable(onClick = onClick)) {
        Art(s, 150.dp, 14.dp)
        Text(s.song.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(s.artists.joinToString(", ") { it.name }, color = Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

@Composable
private fun SongRow(list: List<Song>, onPlay: (Int) -> Unit) =
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(list) { i, s -> SongCard(s) { onPlay(i) } }
    }

@Composable
fun LucidEditHomeScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val order by rememberPreference(HomeOrderKey, "")
    val hidden by rememberPreference(HomeHiddenKey, "")
    val ids = orderedIds(order)
    val hiddenSet = parse(hidden).toSet()

    fun save(newOrder: List<String>, newHidden: Set<String>) = scope.launch {
        context.dataStore.edit {
            it[HomeOrderKey] = newOrder.joinToString(",")
            it[HomeHiddenKey] = newHidden.joinToString(",")
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(19.dp)).background(CardBg).clickable { navController.navigateUp() },
                contentAlignment = Alignment.Center,
            ) { Text("‹", color = Color.White, fontSize = 24.sp) }
            Spacer(Modifier.width(12.dp))
            Text("Edit Home", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("Use the arrows to reorder. A section with nothing to show stays off Home.", color = Dim, fontSize = 13.sp)
        ids.forEachIndexed { i, id ->
            val (_, title, sub) = AllSections.first { it.first == id }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBg).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 16.sp)
                    Text(sub, color = Dim, fontSize = 12.sp)
                }
                Text("▲", color = if (i > 0) Blue else Dim, fontSize = 18.sp, modifier = Modifier.clickable(enabled = i > 0) {
                    val l = ids.toMutableList(); l.add(i - 1, l.removeAt(i)); save(l, hiddenSet)
                }.padding(8.dp))
                Text("▼", color = if (i < ids.lastIndex) Blue else Dim, fontSize = 18.sp, modifier = Modifier.clickable(enabled = i < ids.lastIndex) {
                    val l = ids.toMutableList(); l.add(i + 1, l.removeAt(i)); save(l, hiddenSet)
                }.padding(8.dp))
                Switch(checked = id !in hiddenSet, onCheckedChange = { on -> save(ids, if (on) hiddenSet - id else hiddenSet + id) })
            }
        }
        Text(
            "Reset Home", color = Color(0xFFFF453A), fontSize = 16.sp,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBg)
                .clickable { save(emptyList(), emptySet()) }.padding(16.dp),
        )
    }
}
