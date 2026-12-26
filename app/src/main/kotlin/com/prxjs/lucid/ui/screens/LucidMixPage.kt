/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.prxjs.lucid.LocalPlayerAwareWindowInsets
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.db.entities.Song
import com.prxjs.lucid.extensions.toMediaItem
import com.prxjs.lucid.playback.queues.ListQueue
import com.prxjs.lucid.ui.component.LocalMenuState
import com.prxjs.lucid.ui.menu.SongMenu

/** The mix a Top Picks card opened. Mixes are made on Home and kept only in memory, so the page reads it from here. */
object MixHolder {
    @Volatile var current: LibMix? = null
}

private val MixDim = Color(0xFF9A9AA0)
private val MixTile = Color(0xFF1C1C1E)

private fun clock(seconds: Int): String =
    if (seconds <= 0) "" else "%d:%02d".format(seconds / 60, seconds % 60)

/** What a mix holds: a header with Play and Shuffle, then every song, so the list is seen before anything plays. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LucidMixScreen(navController: NavController) {
    val mix = MixHolder.current
    if (mix == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { navController.navigateUp() }
        return
    }
    val playerConnection = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val inset = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    fun play(list: List<Song>, index: Int) {
        val pc = playerConnection ?: return
        if (list.isEmpty()) return
        pc.playQueue(ListQueue(title = mix.title, items = list.map { it.toMediaItem() }, startIndex = index))
    }

    LucidBackdrop(Color.Black) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = inset.calculateTopPadding() + 12.dp, bottom = inset.calculateBottomPadding() + 24.dp),
        ) {
            item(key = "header") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Box(
                        Modifier.size(38.dp).lucidGlass(RoundedCornerShape(19.dp)).clickable { navController.navigateUp() },
                        contentAlignment = Alignment.Center,
                    ) { Text("‹", color = Color.White, fontSize = 24.sp) }
                    Spacer(Modifier.height(18.dp))
                    Text(mix.title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (mix.subtitle.isNotEmpty()) {
                        Text(mix.subtitle, color = MixDim, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                    Text("Made for You · ${mix.songs.size} songs", color = MixDim, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Play" to false, "Shuffle" to true).forEach { (label, shuffle) ->
                            Box(
                                Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(MixTile)
                                    .clickable { if (shuffle) play(mix.songs.shuffled(), 0) else play(mix.songs, 0) },
                                contentAlignment = Alignment.Center,
                            ) { Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            itemsIndexed(mix.songs, key = { i, s -> "${i}_${s.id}" }) { index, song ->
                Row(
                    Modifier.fillMaxWidth()
                        .combinedClickable(
                            onClick = { play(mix.songs, index) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuState.show { SongMenu(originalSong = song, navController = navController, onDismiss = menuState::dismiss) }
                            },
                        )
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = song.song.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(MixTile),
                    )
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(song.song.title, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artists.joinToString(", ") { it.name }, color = MixDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(clock(song.song.duration), color = MixDim, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
