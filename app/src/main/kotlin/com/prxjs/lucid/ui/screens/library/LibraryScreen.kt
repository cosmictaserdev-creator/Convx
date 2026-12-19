/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.prxjs.lucid.constants.ChipSortTypeKey
import com.prxjs.lucid.constants.LibraryFilter
import com.prxjs.lucid.ui.screens.library.apple.AppleAlbumsPage
import com.prxjs.lucid.ui.screens.library.apple.AppleArtistsPage
import com.prxjs.lucid.ui.screens.library.apple.AppleLibraryDestination
import com.prxjs.lucid.ui.screens.library.apple.AppleLibraryScreen
import com.prxjs.lucid.ui.screens.library.apple.ApplePlaylistsPage
import com.prxjs.lucid.ui.screens.library.apple.AppleSongsPage
import com.prxjs.lucid.ui.screens.library.apple.AppleLocalSongsPage
import com.prxjs.lucid.utils.rememberEnumPreference

@Composable
fun LibraryScreen(navController: NavController) {
    var filterType by rememberEnumPreference(ChipSortTypeKey, LibraryFilter.LIBRARY)

    val back = { filterType = LibraryFilter.LIBRARY }
    Box(modifier = Modifier.fillMaxSize()) {
        // Apple Music's Library and its lists: new screens on the plain system background.
        when (filterType) {
            LibraryFilter.LIBRARY -> AppleLibraryScreen(
                navController = navController,
                onOpen = { destination ->
                    when (destination) {
                        AppleLibraryDestination.Playlists -> filterType = LibraryFilter.PLAYLISTS
                        AppleLibraryDestination.Artists -> filterType = LibraryFilter.ARTISTS
                        AppleLibraryDestination.Albums -> filterType = LibraryFilter.ALBUMS
                        AppleLibraryDestination.Songs -> filterType = LibraryFilter.SONGS
                        AppleLibraryDestination.Local -> filterType = LibraryFilter.LOCAL
                        AppleLibraryDestination.Downloaded -> navController.navigate("auto_playlist/downloaded")
                        AppleLibraryDestination.Liked -> navController.navigate("auto_playlist/liked")
                        AppleLibraryDestination.Podcasts -> navController.navigate("auto_playlist/podcasts")
                        AppleLibraryDestination.Cached -> navController.navigate("cache_playlist/cached")
                        AppleLibraryDestination.Top -> navController.navigate("top_playlist/50")
                        AppleLibraryDestination.Uploaded -> navController.navigate("auto_playlist/uploaded")
                        AppleLibraryDestination.History -> navController.navigate("history")
                    }
                },
            )
            LibraryFilter.PLAYLISTS -> ApplePlaylistsPage(navController, back)
            LibraryFilter.SONGS -> AppleSongsPage(navController, back)
            LibraryFilter.ALBUMS -> AppleAlbumsPage(navController, back)
            LibraryFilter.ARTISTS -> AppleArtistsPage(navController, back)
            LibraryFilter.LOCAL -> AppleLocalSongsPage(navController, back)
        }
    }
}
