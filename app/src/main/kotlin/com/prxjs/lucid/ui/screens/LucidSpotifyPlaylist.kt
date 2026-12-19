/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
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
import com.prxjs.lucid.LocalPlayerAwareWindowInsets
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.R
import com.prxjs.lucid.extensions.toMediaItem
import com.prxjs.lucid.playback.queues.ListQueue
import com.prxjs.lucid.ui.ios.compat.AppTheme
import com.prxjs.lucid.viewmodels.SpotifyExploreSong
import com.prxjs.lucid.viewmodels.SpotifyImportViewModel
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
    val isPlaying = playerConnection?.isEffectivelyPlaying?.collectAsStateWithLifecycle()?.value ?: false
    val nowId = playerConnection?.mediaMetadata?.collectAsStateWithLifecycle()?.value?.id
    val isCurrent = nowId != null && playable.any { it.id == nowId }
    val showPause = isCurrent && isPlaying

    LucidBackdrop(AppTheme.colorScheme.background) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 4.dp,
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
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.75.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.05f))), RoundedCornerShape(20.dp))
                    .clickable { navController.navigateUp() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        item(key = "head") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    AsyncImage(
                        model = artworkUrl.takeIf { it.isNotBlank() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(150.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(AppTheme.colorScheme.surfaceContainerLow),
                        error = painterResource(R.drawable.spotify),
                        placeholder = painterResource(R.drawable.spotify),
                    )
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(
                            title,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppTheme.colorScheme.onSurface,
                            maxLines = 3,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when {
                                failed -> "Couldn't load"
                                songs == null -> "Loading…"
                                else -> "${list.size} songs · ${playable.size} here"
                            },
                            fontSize = 13.sp,
                            color = AppTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HeaderIcon(R.drawable.library_add, "Add to library", true) {
                        viewModel.importPlaylistDirect(playlistId, title, artworkUrl)
                    }
                    HeaderIcon(R.drawable.download, "Export CSV", list.isNotEmpty()) {
                        val saved = saveCsv(context, title, list)
                        android.widget.Toast.makeText(
                            context,
                            if (saved != null) "Saved $saved to Downloads" else "Couldn't save the CSV",
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                    }
                    HeaderIcon(R.drawable.share, "Open in Mornye", list.isNotEmpty()) {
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
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(58.dp)
                            .alpha(if (playable.isEmpty()) 0.4f else 1f)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Cream)
                            .clickable(enabled = playable.isNotEmpty()) {
                                if (isCurrent) playerConnection?.togglePlayPause()
                                else playerConnection?.playQueue(
                                    ListQueue(items = playable.map { it.toMediaItem() }, startIndex = 0),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.foundation.Image(
                            painterResource(if (showPause) R.drawable.pause else R.drawable.play),
                            contentDescription = if (showPause) "Pause" else "Play",
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.Black),
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                val running = progress
                if (running != null && !running.isFinished && running.percent < 1f) {
                    Spacer(Modifier.height(10.dp))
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
}


@Composable
private fun HeaderIcon(res: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.75.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.05f))), androidx.compose.foundation.shape.CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painterResource(res),
            contentDescription = description,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Cream),
            modifier = Modifier.size(26.dp),
        )
    }
}
