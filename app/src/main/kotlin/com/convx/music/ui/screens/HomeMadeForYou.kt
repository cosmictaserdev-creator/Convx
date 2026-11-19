/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.convx.music.R
import com.convx.music.db.entities.Song
import com.convx.music.extensions.toMediaItem
import com.convx.music.models.toMediaMetadata
import com.convx.music.playback.queues.ListQueue
import com.convx.music.ui.component.GlassBarsCard
import com.convx.music.ui.component.MixCard
import com.convx.music.ui.component.MixStyle
import com.convx.music.ui.component.GlassTrainingCard
import com.convx.music.ui.component.MoodArt
import com.convx.music.ui.component.MoodArtCard
import com.convx.music.ui.component.NavigationTitle
import com.convx.music.ui.theme.AppPage
import com.convx.music.ui.utils.bleedStart
import com.convx.music.ui.utils.plusStart
import com.convx.music.ui.utils.youtubeBrowseRoute
import com.convx.music.viewmodels.DailyDiscoverItem
import com.music.innertube.models.SongItem
import com.music.innertube.pages.ExplorePage

/** Names for a mix card's footer: the first few distinct artists across [songs]. */
private fun artistLine(songs: List<Song>): String =
    songs.asSequence()
        .flatMap { song -> song.artists.asSequence().map { it.name } }
        .distinct()
        .take(4)
        .joinToString(", ")

/**
 * "Made for You": the tall mix cards, built only from what Home has already loaded.
 * Favorites comes from the top songs, Rewind from the forgotten favourites and the
 * discovery card from the daily discover picks. A card with nothing behind it is left out.
 * Queues are built on tap, not ahead of time.
 */
internal fun LazyListScope.madeForYouSection(
    deps: HomeSectionDeps,
    topSongs: List<Song>?,
    forgottenFavorites: List<Song>?,
    dailyDiscover: List<DailyDiscoverItem>?,
    quickPicks: List<Song>? = null,
) {
    // Quick Picks stand in for Favorites until there is enough listening history for top songs.
    val favorites = topSongs.orEmpty().ifEmpty { quickPicks.orEmpty() }
    val rewind = forgottenFavorites.orEmpty()
    val discover = dailyDiscover.orEmpty().mapNotNull { (it.recommendation as? SongItem)?.toMediaMetadata() }
    if (favorites.isEmpty() && rewind.isEmpty() && discover.isEmpty()) return

    item(key = "made_for_you_title", contentType = "section_title") {
        NavigationTitle(title = stringResource(R.string.home_made_for_you))
    }
    item(key = "made_for_you_row", contentType = "made_for_you_row") {
        val label = stringResource(R.string.home_mix_label)
        val favoritesTitle = stringResource(R.string.home_mix_favorites)
        val rewindTitle = stringResource(R.string.home_mix_rewind)
        val rewindUnit = stringResource(R.string.home_rewind_unit)
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppPage.Gutter).plusStart(deps.sideInset),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.bleedStart(deps.sideInset),
        ) {
            if (favorites.isNotEmpty()) item(key = "mix_favorites") {
                MixCard(
                    title = favoritesTitle,
                    label = label,
                    artists = artistLine(favorites),
                    style = MixStyle.Favorites,
                    onClick = {
                        deps.playerConnection.playQueue(
                            ListQueue(title = "$favoritesTitle $label", items = favorites.map { it.toMediaItem() }),
                        )
                    },
                )
            }
            if (rewind.isNotEmpty()) item(key = "mix_rewind") {
                GlassTrainingCard(
                    value = rewind.size.toString(),
                    unit = rewindUnit,
                    title = rewindTitle.lowercase(),
                    subtitle = label.lowercase(),
                    onClick = {
                        deps.playerConnection.playQueue(
                            ListQueue(title = "$rewindTitle $label", items = rewind.map { it.toMediaItem() }),
                        )
                    },
                )
            }
            if (discover.isNotEmpty()) item(key = "mix_discover") {
                GlassBarsCard(
                    title = stringResource(R.string.home_discover_title),
                    subtitle = stringResource(R.string.home_discover_subtitle),
                    footer = stringResource(R.string.home_discover_footer, discover.size),
                    onClick = {
                        deps.playerConnection.playQueue(
                            ListQueue(title = "Discover", items = discover.map { it.toMediaItem() }),
                        )
                    },
                )
            }
        }
    }
}

/**
 * The mood tiles as cards: ten animated canvas scenes, handed out in order so neighbours differ.
 */
internal fun LazyListScope.moodCardsRow(
    deps: HomeSectionDeps,
    explorePage: ExplorePage?,
) {
    val moods = explorePage?.moodAndGenres
        ?.distinctBy { it.title }
        ?.filter { it.endpoint.browseId.isNotBlank() }
        .orEmpty()
    if (moods.isEmpty()) return
    item(key = "mood_cards_row", contentType = "mood_cards_row") {
        val subtitle = stringResource(R.string.home_mood_subtitle)
        val meta = stringResource(R.string.home_mood_explore)
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppPage.Gutter).plusStart(deps.sideInset),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.bleedStart(deps.sideInset),
        ) {
            itemsIndexed(
                items = moods,
                key = { _, mood -> "mood_card_${mood.endpoint.browseId}_${mood.endpoint.params}" },
                contentType = { _, _ -> "mood_card" },
            ) { index, mood ->
                val open = {
                    deps.navController.navigate(youtubeBrowseRoute(mood.endpoint.browseId, mood.endpoint.params))
                }
                MoodArtCard(mood.title, subtitle, meta, art = MoodArt.forIndex(index), onClick = open)
            }
        }
    }
}
