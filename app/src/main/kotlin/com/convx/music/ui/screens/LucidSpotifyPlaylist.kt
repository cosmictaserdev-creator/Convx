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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.convx.music.LocalPlayerAwareWindowInsets
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.extensions.toMediaItem
import com.convx.music.playback.queues.ListQueue
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.viewmodels.SpotifyExploreSong
import com.convx.music.viewmodels.SpotifyImportViewModel
import org.koin.androidx.compose.koinViewModel

private val Cream = Color(0xFFF2EADF)

private fun csvCell(v: String): String = "\"" + v.replace("\"", "\"\"") + "\""

/** Writes the playlist to Downloads as a CSV; returns the file name, or null if it could not be saved. */
private fun saveCsv(context: android.content.Context, title: String, songs: List<SpotifyExploreSong>): String? {
    val safe = title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "playlist" }
    val name = "$safe.csv"
    val text = buildString {
        append("Track Name,Artist Name(s),Duration (s)\n")
        songs.forEach { append(csvCell(it.title)).append(',').append(csvCell(it.artist)).append(',').append(it.durationSec).append('\n') }
    }
    return try {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
            put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: return null
        name
    } catch (_: Exception) {
        null
    }
}

/** A Spotify playlist opened from Explore: its songs, which of them are on this device, and a way to keep it. */
@Composable
fun LucidSpotifyPlaylistScreen(
    navController: NavController,
    playlistId: String,
    title: String,
    artworkUrl: String,
    viewModel: SpotifyImportViewModel = koinViewModel(),
) {
    val progress by viewModel.importProgress.collectAsStateWithLifecycle()
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    var songs by remember { mutableStateOf<List<SpotifyExploreSong>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(playlistId) {
        val result = runCatching { viewModel.previewPlaylist(playlistId) }.getOrNull()
        songs = result
        failed = result == null
    }

    val list = songs.orEmpty()
    val playable = list.mapNotNull { it.local }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(AppTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = insets.calculateTopPadding() + 8.dp,
            bottom = insets.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item(key = "back") {
            Text(
                "‹  Explore",
                fontSize = 17.sp,
                color = Cream,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { navController.navigateUp() }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
        item(key = "head") {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AsyncImage(
                    model = artworkUrl.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(AppTheme.colorScheme.surfaceContainerLow),
                    error = painterResource(R.drawable.spotify),
                    placeholder = painterResource(R.drawable.spotify),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        failed -> "Couldn't load this playlist"
                        songs == null -> "Loading songs…"
                        else -> "${list.size} songs  ·  ${playable.size} on this device"
                    },
                    fontSize = 14.sp,
                    color = AppTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Play",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Black,
                        modifier = Modifier
                            .alpha(if (playable.isEmpty()) 0.4f else 1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Cream)
                            .clickable(enabled = playable.isNotEmpty()) {
                                playerConnection?.playQueue(
                                    ListQueue(items = playable.map { it.toMediaItem() }, startIndex = 0),
                                )
                            }
                            .padding(horizontal = 28.dp, vertical = 11.dp),
                    )
                    Text(
                        "Add to library",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Cream,
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(AppTheme.colorScheme.surfaceContainerLow)
                            .clickable { viewModel.importPlaylistDirect(playlistId, title, artworkUrl) }
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Export CSV",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Cream,
                        modifier = Modifier
                            .alpha(if (list.isEmpty()) 0.4f else 1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(AppTheme.colorScheme.surfaceContainerLow)
                            .clickable(enabled = list.isNotEmpty()) {
                                val saved = saveCsv(context, title, list)
                                android.widget.Toast.makeText(
                                    context,
                                    if (saved != null) "Saved $saved to Downloads" else "Couldn't save the CSV",
                                    android.widget.Toast.LENGTH_LONG,
                                ).show()
                            }
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                    )
                    Text(
                        "Open Mornye",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Cream,
                        modifier = Modifier
                            .alpha(if (list.isEmpty()) 0.4f else 1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(AppTheme.colorScheme.surfaceContainerLow)
                            .clickable(enabled = list.isNotEmpty()) {
                                val saved = saveCsv(context, title, list)
                                val launch = context.packageManager.getLaunchIntentForPackage("com.zarz.mornye")
                                if (launch != null) {
                                    android.widget.Toast.makeText(
                                        context,
                                        if (saved != null) "Saved $saved to Downloads. Pick it in Mornye." else "Couldn't save the CSV",
                                        android.widget.Toast.LENGTH_LONG,
                                    ).show()
                                    launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(launch)
                                } else {
                                    android.widget.Toast.makeText(context, "Mornye isn't installed", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                    )
                }
                val running = progress
                if (running != null && !running.isFinished && running.percent < 1f) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Adding ${running.playlistName}…  ${(running.percent * 100).toInt()}%",
                        fontSize = 13.sp,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        itemsIndexed(list, key = { i, s -> "pl_$i${s.title}" }) { _, song ->
            ExploreSongRow(song) {
                val local = song.local
                if (local != null) {
                    val start = playable.indexOfFirst { it.id == local.id }.coerceAtLeast(0)
                    playerConnection?.playQueue(
                        ListQueue(items = playable.map { it.toMediaItem() }, startIndex = start),
                    )
                }
            }
        }
    }
}
