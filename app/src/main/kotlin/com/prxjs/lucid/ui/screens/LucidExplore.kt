/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.onEach
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.prxjs.lucid.LocalPlayerAwareWindowInsets
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.R
import com.prxjs.lucid.extensions.toMediaItem
import com.prxjs.lucid.playback.queues.ListQueue
import com.prxjs.lucid.ui.ios.compat.AppTheme
import com.prxjs.lucid.ui.theme.LucidFontFamily
import com.prxjs.lucid.viewmodels.SpotifyExploreSong
import com.music.spotify.SpotifyHomeItem
import com.prxjs.lucid.viewmodels.SpotifyImportViewModel
import org.koin.androidx.compose.koinViewModel

private val Cream = Color(0xFFF2EADF)

/** The albums and artists Explore last showed, drawn at once when you come back while the database is read again. */
private object ExploreData {
    @Volatile var albums: List<com.prxjs.lucid.db.entities.Album> = emptyList()
    @Volatile var artists: List<com.prxjs.lucid.db.entities.Artist> = emptyList()
}

/** Lucid's Explore tab: Spotify's "Made for you" picks, with songs you can play from this device. */
@Composable
fun LucidExploreScreen(
    navController: NavController,
    viewModel: SpotifyImportViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val progress by viewModel.importProgress.collectAsStateWithLifecycle()
    val playerConnection = LocalPlayerConnection.current
    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    LaunchedEffect(state.isAuthenticated) {
        if (state.isAuthenticated && state.homeShelves.isEmpty()) viewModel.loadHomeFeed(force = false)
    }
    LaunchedEffect(state.homeShelves) {
        if (state.homeShelves.isNotEmpty()) viewModel.loadExploreSongs()
    }

    val database = com.prxjs.lucid.LocalDatabase.current.get()
    val libAlbums by androidx.compose.runtime.remember { database.topAlbumsBySongCount(24).onEach { ExploreData.albums = it } }
        .collectAsStateWithLifecycle(initialValue = ExploreData.albums)
    val libArtists by androidx.compose.runtime.remember { database.topArtistsBySongCount(24).onEach { ExploreData.artists = it } }
        .collectAsStateWithLifecycle(initialValue = ExploreData.artists)
    val shownAlbums = androidx.compose.runtime.remember(libAlbums) { libAlbums }
    val shownArtists = androidx.compose.runtime.remember(libArtists) { libArtists.filter { it.songCount > 0 } }
    val shelves = state.homeShelves
    val hero = shelves.firstOrNull()?.items?.firstOrNull()
    val songs = state.exploreSongs.take(30)
    val playable = songs.mapNotNull { it.local }

    LucidBackdrop(AppTheme.colorScheme.background) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = insets.calculateTopPadding() + 8.dp,
            bottom = insets.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Made for you on Spotify",
                        fontSize = 14.sp,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.isAuthenticated) {
                    Text(
                        "Refresh",
                        fontSize = 15.sp,
                        color = AppTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = !state.isHomeFeedLoading) { viewModel.loadHomeFeed() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        if (shownAlbums.isNotEmpty()) {
            item(key = "lib_albums_title") { SectionTitle("Your albums") }
            item(key = "lib_albums") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shownAlbums, key = { it.album.id }) { a ->
                        Column(
                            Modifier
                                .width(136.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { navController.navigate("album/${a.album.id}") },
                        ) {
                            AsyncImage(
                                model = a.album.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppTheme.colorScheme.surfaceContainerLow),
                            )
                            Text(
                                a.album.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AppTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                "${a.album.songCount} songs",
                                fontSize = 12.sp,
                                color = AppTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        if (shownArtists.isNotEmpty()) {
            item(key = "lib_artists_title") { SectionTitle("Your artists") }
            item(key = "lib_artists") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(shownArtists, key = { it.artist.id }) { a ->
                        Column(
                            Modifier
                                .width(100.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { navController.navigate("artist/${a.artist.id}") },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AsyncImage(
                                model = a.artist.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(AppTheme.colorScheme.surfaceContainerLow),
                            )
                            Text(
                                a.artist.name,
                                fontSize = 13.sp,
                                color = AppTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        val running = progress
        if (running != null && !running.isFinished && running.percent < 1f) {
            item(key = "progress") {
                Column(
                    Modifier
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp),
                ) {
                    Text("Importing ${running.playlistName}", fontSize = 14.sp, color = AppTheme.colorScheme.onSurface, maxLines = 1)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(AppTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(running.percent.coerceIn(0.02f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Cream),
                        )
                    }
                }
            }
        }

        if (!state.isAuthenticated && state.isLoading) {
            item(key = "checking") {
                Text("Checking your Spotify account…", fontSize = 14.sp, color = AppTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp))
            }
            return@LazyColumn
        }

        if (!state.isAuthenticated) {
            item(key = "connect") {
                Column(
                    Modifier
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(AppTheme.colorScheme.surfaceContainerLow)
                        .clickable { navController.navigate("settings/spotify") }
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Connect Spotify", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Sign in once to see playlists and songs picked for you. Anything you already have on this device plays straight away.",
                        fontSize = 14.sp,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("Open Spotify settings  ›", fontSize = 15.sp, color = Cream, fontWeight = FontWeight.SemiBold)
                }
            }
            return@LazyColumn
        }

        if (shelves.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = when {
                        state.isHomeFeedLoading -> "Loading your picks…"
                        state.homeFeedErrorMessage != null -> "Couldn't load Spotify right now. Tap Refresh to try again."
                        else -> "Nothing here yet."
                    },
                    fontSize = 15.sp,
                    color = AppTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            }
        }

        if (hero != null) {
            item(key = "hero") {
                Box(
                    Modifier
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .fillMaxWidth()
                        .aspectRatio(1.55f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(AppTheme.colorScheme.surfaceContainerLow)
                        .clickable { openPlaylist(navController, hero) },
                ) {
                    AsyncImage(
                        model = hero.artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = painterResource(R.drawable.spotify),
                        placeholder = painterResource(R.drawable.spotify),
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.35f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.85f),
                                ),
                            ),
                    )
                    Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                        Text(
                            hero.title,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Add to library",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Cream)
                                .clickable { viewModel.importHomePlaylist(hero) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        if (songs.isNotEmpty()) {
            item(key = "songs_title") { SectionTitle("Songs for you") }
            itemsIndexed(songs, key = { i, s -> "song_$i${s.title}" }) { _, song ->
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
        } else if (state.isExploreSongsLoading) {
            item(key = "songs_loading") {
                Text(
                    "Finding songs for you…",
                    fontSize = 14.sp,
                    color = AppTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
        }

        shelves.forEach { shelf ->
            item(key = "title_${shelf.title}_${shelf.sectionUri}") { SectionTitle(shelf.title) }
            item(key = "row_${shelf.title}_${shelf.sectionUri}") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shelf.items, key = { it.uri }) { item ->
                        Column(
                            Modifier
                                .width(150.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { openPlaylist(navController, item) },
                        ) {
                            AsyncImage(
                                model = item.artworkUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(150.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(AppTheme.colorScheme.surfaceContainerLow)
                                    .border(0.75.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))), RoundedCornerShape(22.dp)),
                                error = painterResource(R.drawable.spotify),
                                placeholder = painterResource(R.drawable.spotify),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                item.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = AppTheme.colorScheme.onSurface,
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

private fun openPlaylist(nav: NavController, item: SpotifyHomeItem) {
    val id = item.playlistId ?: return
    nav.navigate(
        "lucid_playlist/" + id +
            "?title=" + android.net.Uri.encode(item.title) +
            "&art=" + android.net.Uri.encode(item.artworkUrl ?: ""),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = AppTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 12.dp),
    )
}

@Composable
internal fun ExploreSongRow(song: SpotifyExploreSong, onClick: () -> Unit) {
    val local = song.local
    val swipeOn = com.prxjs.lucid.ui.component.LocalItemPrefs.current.swipeToSong
    if (local != null && swipeOn) {
        val mediaItem = androidx.compose.runtime.remember(local.song.id) { local.toMediaItem() }
        com.prxjs.lucid.ui.component.SwipeToSongBox(
            mediaItem = mediaItem,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ExploreSongRowBody(song, onClick)
        }
    } else {
        ExploreSongRowBody(song, onClick)
    }
}

@Composable
private fun ExploreSongRowBody(song: SpotifyExploreSong, onClick: () -> Unit) {
    val here = song.local != null
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = here, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 7.dp)
            .alpha(if (here) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(AppTheme.colorScheme.surfaceContainerLow)
                .border(0.75.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))), RoundedCornerShape(14.dp)),
            error = painterResource(R.drawable.spotify),
            placeholder = painterResource(R.drawable.spotify),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                song.artist + if (here) "" else "  ·  Not downloaded",
                fontSize = 13.sp,
                color = AppTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
