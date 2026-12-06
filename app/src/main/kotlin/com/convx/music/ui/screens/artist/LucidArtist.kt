/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens.artist

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.convx.music.LocalDatabase
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.db.entities.ArtistEntity
import com.convx.music.extensions.toMediaItem
import com.convx.music.playback.queues.ListQueue
import com.convx.music.ui.theme.AppleColors
import com.convx.music.ui.utils.albumRoute
import com.convx.music.viewmodels.ArtistViewModel
import com.music.innertube.SearchFilter
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.pages.ArtistPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.music.innertube.models.SongItem
import org.koin.androidx.compose.koinViewModel

private class TrackRow(val id: String, val title: String, val artists: String, val thumb: String?, val item: MediaItem)
private class AlbumCardData(val id: String, val title: String, val thumb: String?, val sub: String, val year: Int?)

private val Soft = Color(0xFFFFFFFF).copy(alpha = 0.66f)

/** Artist page in the Mornye layout: a photo that blurs away as you scroll, quick actions, Popular, then Albums and Singles & EPs. */
@Composable
fun LucidArtistScreen(navController: NavController, viewModel: ArtistViewModel = koinViewModel()) {
    val context = LocalContext.current
    val database = LocalDatabase.current.get()
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
    val artistPage = viewModel.artistPage
    val libraryArtist by viewModel.libraryArtist.collectAsStateWithLifecycle()
    val librarySongs by remember(viewModel.artistId) { database.artistSongsByNameAsc(viewModel.artistId) }
        .collectAsState(initial = emptyList())

    val name = (artistPage?.artist?.title ?: libraryArtist?.artist?.name)?.takeIf { it.isNotBlank() } ?: "Artist"
    val hero = artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl ?: viewModel.thumbArg

    // Artists known only from device files have no photo yet: look one up once and keep it.
    val photoLess = libraryArtist?.artist?.takeIf { it.isLocal && it.thumbnailUrl.isNullOrBlank() }
    LaunchedEffect(photoLess?.id) {
        val a = photoLess
        if (a != null) {
            runCatching { com.convx.music.utils.SongBundle.downloadArtistImage(context, database, a.id, a.name) }
        }
    }

    // A device-only artist has no page of its own. Look the name up on YouTube Music and, only when a result
    // has exactly this name, borrow that artist's real discography, with the sections as the service names them.
    var matchedPage by remember { mutableStateOf<ArtistPage?>(null) }
    val needsLookup = artistPage == null && libraryArtist?.artist?.isLocal == true && name != "Artist"
    LaunchedEffect(name, needsLookup) {
        if (!needsLookup) return@LaunchedEffect
        matchedPage = withContext(Dispatchers.IO) {
            runCatching {
                val hit = YouTube.search(name, SearchFilter.FILTER_ARTIST).getOrNull()
                    ?.items?.filterIsInstance<ArtistItem>()
                    ?.firstOrNull { it.title.trim().equals(name.trim(), ignoreCase = true) }
                hit?.let { YouTube.artist(it.id).getOrNull() }
            }.getOrNull()
        }
    }
    val releasePage = artistPage ?: matchedPage

    val estimated = com.convx.music.utils.rememberEstimatedArtworkBg(hero)
    val tint = AppleColors.color(AppleColors.pageBackground(estimated ?: 0x1C1C1E))

    // Only songs that are in your library. Online data is never used to build a play queue.
    val tracks = remember(librarySongs) {
        librarySongs.sortedByDescending { it.song.totalPlayTime }.map {
            TrackRow(it.song.id, it.song.title, it.artists.joinToString(", ") { a -> a.name }, it.song.thumbnailUrl, it.toMediaItem())
        }
    }

    // Shows only albums you own. The service is asked just for how the artist released each one
    // (Albums, Singles & EPs, ...); an album it does not recognise stays under plain "Albums".
    val releaseGroups = remember(releasePage, librarySongs) {
        val sections = releasePage?.sections.orEmpty().filter { it.items.firstOrNull() is AlbumItem }
        fun label(id: String, title: String): String {
            for (sec in sections) {
                if (sec.items.filterIsInstance<AlbumItem>().any { it.id == id || it.title.trim().equals(title.trim(), true) }) return sec.title
            }
            return "Albums"
        }
        val cards = librarySongs
            .filter { it.song.albumId != null }
            .groupBy { it.song.albumId!! }
            .map { (albumId, list) ->
                val first = list.first().song
                val title = first.albumName ?: first.title
                val year = list.mapNotNull { it.song.year }.maxOrNull()
                label(albumId, title) to AlbumCardData(
                    albumId, title, first.thumbnailUrl ?: list.firstNotNullOfOrNull { it.song.thumbnailUrl },
                    listOfNotNull(year?.toString(), "${list.size} tracks").joinToString(" · "), year,
                )
            }
            .sortedWith(compareByDescending<Pair<String, AlbumCardData>> { it.second.year ?: 0 }.thenBy { it.second.title.lowercase() })
        val order = (sections.map { it.title } + "Albums").distinct()
        order.mapNotNull { t -> cards.filter { it.first == t }.map { it.second }.takeIf { it.isNotEmpty() }?.let { t to it } }
    }
    val latest = remember(releaseGroups) { releaseGroups.flatMap { it.second }.filter { it.year != null }.maxByOrNull { it.year!! } }

    val allItems = remember(tracks) { tracks.map { it.item } }
    val playingThis = isPlaying && queueTitle == name
    val isFollowing = libraryArtist?.artist?.bookmarkedAt != null
    fun start(items: List<MediaItem>, from: Int = 0) {
        if (items.isNotEmpty()) playerConnection.playQueue(ListQueue(title = name, items = items, startIndex = from))
    }
    val onSubscribe: () -> Unit = {
        database.transaction {
            val artist = libraryArtist?.artist
            if (artist != null) {
                update(artist.toggleLike())
            } else {
                artistPage?.artist?.let {
                    insert(ArtistEntity(id = it.id, name = it.title, channelId = it.channelId, thumbnailUrl = it.thumbnail).toggleLike())
                }
            }
        }
    }

    var expandedGroups by remember { mutableStateOf(setOf<String>()) }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val heroHeight = (LocalConfiguration.current.screenWidthDp * 1.12f).dp
    val heroPx = with(density) { heroHeight.toPx() }
    val progress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / (heroPx * 0.62f)).coerceIn(0f, 1f)
        }
    }

    Box(Modifier.fillMaxSize().background(tint)) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 170.dp)) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().height(heroHeight).clipToBounds()) {
                    AsyncImage(
                        model = hero,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            val p = (listState.firstVisibleItemScrollOffset / (heroPx * 0.62f)).coerceIn(0f, 1f)
                            translationY = listState.firstVisibleItemScrollOffset * 0.45f
                            val b = p * 30f
                            if (Build.VERSION.SDK_INT >= 31 && b > 0.5f && listState.firstVisibleItemIndex == 0) {
                                renderEffect = BlurEffect(b, b, TileMode.Decal)
                            }
                        },
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0.42f to Color.Transparent, 0.92f to tint, 1f to tint),
                        ),
                    )
                    Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            name,
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                        val sub = listOfNotNull(
                            librarySongs.size.takeIf { it > 0 }?.let { "$it songs in your library" },
                            releaseGroups.sumOf { it.second.size }.takeIf { it > 0 }?.let { "$it albums" },
                        ).joinToString(" · ")
                        if (sub.isNotBlank()) Text(sub, color = Soft, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                            ActionCircle(R.drawable.shuffle, 50.dp, false) { start(allItems.shuffled()) }
                            ActionCircle(if (playingThis) R.drawable.pause else R.drawable.play, 68.dp, true) {
                                if (playingThis) playerConnection.player.pause() else start(allItems)
                            }
                            ActionCircle(if (isFollowing) R.drawable.favorite else R.drawable.favorite_border, 50.dp, false, onSubscribe)
                        }
                    }
                }
            }

            if (latest != null) item(key = "latest") {
                Row(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable { navController.navigate(albumRoute(latest.id, latest.thumb)) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = latest.thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(66.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f)),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text("Latest release", color = Soft, fontSize = 11.sp)
                        Text(latest.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(latest.sub, color = Soft, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }

            if (tracks.isNotEmpty()) {
                item(key = "popular_title") { Header("Popular", null, null) }
                val shown = tracks.take(5)
                items(shown.size, key = { "pop_${shown[it].id}" }) { i ->
                    val t = shown[i]
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { start(allItems, tracks.indexOf(t).coerceAtLeast(0)) }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = t.thumb,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f)),
                        )
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(t.title, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artists, color = Soft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (libraryArtist != null && librarySongs.size > 5) item(key = "all_songs") {
                    Text(
                        "All songs  ›",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).clickable { navController.navigate("artist/${viewModel.artistId}/songs") },
                    )
                }
            }

            releaseGroups.forEachIndexed { i, (title, list) ->
                val key = "rel$i"
                releaseSection(
                    key, title, list, key in expandedGroups,
                    { expandedGroups = if (key in expandedGroups) expandedGroups - key else expandedGroups + key },
                    navController,
                )
            }
        }

        // Top bar: floating buttons over the photo, a solid title bar once it has scrolled away.
        val barAlpha = ((progress - 0.55f) / 0.35f).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().background(tint.copy(alpha = barAlpha)).statusBarsPadding().height(56.dp).padding(horizontal = 12.dp)) {
            RoundIcon(R.drawable.arrow_back, Modifier.align(Alignment.CenterStart)) { navController.navigateUp() }
            Text(
                name,
                color = Color.White.copy(alpha = barAlpha),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 64.dp),
            )
            RoundIcon(R.drawable.share, Modifier.align(Alignment.CenterEnd)) {
                val link = artistPage?.artist?.shareLink
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, if (link != null) "$name $link" else name)
                }
                context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.releaseSection(
    key: String,
    title: String,
    list: List<AlbumCardData>,
    expanded: Boolean,
    toggle: () -> Unit,
    navController: NavController,
) {
    if (list.isEmpty()) return
    item(key = "${key}_title") { Header(title, list.size, toggle, expanded) }
    if (!expanded) {
        item(key = "${key}_row") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list, key = { it.id }) { a -> ReleaseCard(a, Modifier.width(146.dp), navController) }
            }
        }
    } else {
        val rows = list.chunked(2)
        items(rows.size, key = { "${key}_grid_$it" }) { i ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rows[i].forEach { a -> ReleaseCard(a, Modifier.weight(1f), navController) }
                if (rows[i].size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReleaseCard(a: AlbumCardData, modifier: Modifier, navController: NavController) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).clickable { navController.navigate(albumRoute(a.id, a.thumb)) }) {
        AsyncImage(
            model = a.thumb,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(146.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f)),
        )
        Text(a.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        if (a.sub.isNotBlank()) Text(a.sub, color = Soft, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun Header(title: String, count: Int?, onClick: (() -> Unit)?, expanded: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (count != null) "$title ($count)" else title,
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        if (onClick != null) Text(if (expanded) "  ˅" else "  ›", color = Soft, fontSize = 19.sp)
    }
}

@Composable
private fun ActionCircle(icon: Int, size: androidx.compose.ui.unit.Dp, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (primary) Color(0xFFFFC2B0) else Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (primary) Color(0xFF2A1410) else Color.White),
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

@Composable
private fun RoundIcon(icon: Int, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.32f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), null, colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(22.dp))
    }
}
