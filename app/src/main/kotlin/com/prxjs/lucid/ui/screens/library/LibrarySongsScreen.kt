/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens.library

import com.prxjs.lucid.ui.component.sf
import com.prxjs.lucid.ui.component.SymbolIcon
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import com.prxjs.lucid.ui.utils.bounceClick
import com.prxjs.lucid.ui.utils.combinedBounceClick
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.prxjs.lucid.ui.ios.compat.Button
import androidx.compose.material3.ButtonDefaults
import com.prxjs.lucid.ui.ios.compat.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.prxjs.lucid.ui.ios.compat.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.prxjs.lucid.ui.ios.compat.Icon
import com.prxjs.lucid.ui.ios.compat.IconButton
import com.prxjs.lucid.ui.ios.compat.AppTheme
import com.prxjs.lucid.ui.ios.compat.Text
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFArrowClockwise
import com.composables.sfsymbols.monochrome.SFXmark
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.prxjs.lucid.LocalPlayerAwareWindowInsets
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.R
import com.prxjs.lucid.constants.CONTENT_TYPE_HEADER
import com.prxjs.lucid.constants.CONTENT_TYPE_SONG
import com.prxjs.lucid.constants.HideExplicitKey
import com.prxjs.lucid.constants.HideVideoSongsKey
import com.prxjs.lucid.constants.DataSaverEnabledKey
import com.prxjs.lucid.constants.LibraryIconsOnlyKey
import com.prxjs.lucid.constants.SongFilter
import com.prxjs.lucid.constants.SongFilterKey
import com.prxjs.lucid.constants.SongSortDescendingKey
import com.prxjs.lucid.constants.SongSortType
import com.prxjs.lucid.constants.SongSortTypeKey
import com.prxjs.lucid.constants.YtmSyncKey
import com.prxjs.lucid.extensions.toMediaItem
import com.prxjs.lucid.playback.queues.ListQueue
import com.prxjs.lucid.ui.component.ListScrollRail
import com.prxjs.lucid.ui.component.LargeScreenTitle
import com.prxjs.lucid.ui.component.TopFadeBlur
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.prxjs.lucid.ui.component.buildAlphabetSectionIndex
import com.prxjs.lucid.ui.component.ChipsRow
import com.prxjs.lucid.ui.component.HideOnScrollFAB
import com.prxjs.lucid.ui.component.LocalMenuState
import com.prxjs.lucid.ui.component.SongListItem
import com.prxjs.lucid.ui.component.SortOption
import com.prxjs.lucid.ui.component.SortPopupButton
import com.prxjs.lucid.ui.menu.SongMenu
import com.prxjs.lucid.utils.listItemShape
import com.prxjs.lucid.utils.rememberEnumPreference
import com.prxjs.lucid.utils.rememberPreference
import com.prxjs.lucid.viewmodels.LibrarySongsViewModel
import com.prxjs.lucid.ui.theme.AppleTokens
import com.prxjs.lucid.ui.utils.heroPullZoom
import com.prxjs.lucid.ui.utils.listOverscroll
import com.prxjs.lucid.ui.utils.rememberHeroZoom
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibrarySongsScreen(
    navController: NavController,
    onDeselect: () -> Unit,
    viewModel: LibrarySongsViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val (sortType, onSortTypeChange) = rememberEnumPreference(
        SongSortTypeKey,
        SongSortType.CREATE_DATE
    )
    val (sortDescending, onSortDescendingChange) = rememberPreference(SongSortDescendingKey, true)

    val (ytmSync) = rememberPreference(YtmSyncKey, true)
    val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
    val hideVideoSongs by rememberPreference(key = HideVideoSongsKey, defaultValue = false)
    val dataSaverEnabled by rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
    val (libraryIconsOnly) = rememberPreference(LibraryIconsOnlyKey, defaultValue = true)

    val songsSnapshot by viewModel.allSongs.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val scanResult by viewModel.scanResult.collectAsStateWithLifecycle()

    var storedFilter by rememberEnumPreference(SongFilterKey, SongFilter.LIKED)
    val localOnly = com.prxjs.lucid.LocalLocalOnlyMode.current
    // Mirrors what the view model actually queries while local-only mode is on.
    val filter = if (localOnly) SongFilter.LOCAL else storedFilter
    // Pull-to-refresh only: no hero artwork on this screen, so heroZoom.scale
    // goes unread and the modifier contributes just the rubber-band stretch.
    val heroZoom = rememberHeroZoom()
    // Progressive top blur so the list dissolves under the status bar instead
    // of cutting off hard — same technique as the rest of the app's screens.
    val hazeState = remember { HazeState() }


    var hasStoragePermission by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasStoragePermission = granted
    }

    LaunchedEffect(Unit) {
        if (ytmSync) {
            when (filter) {
                SongFilter.LIKED -> viewModel.syncLikedSongs()
                SongFilter.LIBRARY -> viewModel.syncLibrarySongs()
                SongFilter.UPLOADED -> viewModel.syncUploadedSongs()
                else -> return@LaunchedEffect
            }
        }
    }

    LaunchedEffect(filter) {
        if (filter == SongFilter.LOCAL) {
            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            hasStoragePermission = context.checkSelfPermission(permission) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }

    val lazyListState = rememberLazyListState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop =
        backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            lazyListState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    val filteredSongs = remember(
        songsSnapshot,
        filter,
        sortType,
        sortDescending,
        hideExplicit,
        hideVideoSongs,
        dataSaverEnabled,
    ) {
        val snapshotMatchesScreen = songsSnapshot.filter == filter &&
            songsSnapshot.sortType == sortType &&
            songsSnapshot.descending == sortDescending &&
            songsSnapshot.hideExplicit == hideExplicit &&
            songsSnapshot.hideVideoSongs == (hideVideoSongs || dataSaverEnabled)
        if (snapshotMatchesScreen) songsSnapshot.songs else emptyList()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = lazyListState,
            overscrollEffect = heroZoom.listOverscroll(),
            modifier = Modifier.heroPullZoom(heroZoom).hazeSource(hazeState),
            contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
            item(
                key = "title",
                contentType = CONTENT_TYPE_HEADER,
            ) {
                LargeScreenTitle(title = stringResource(R.string.songs))
            }

            item(
                key = "filter",
                contentType = CONTENT_TYPE_HEADER,
            ) {
                Row {
                    Spacer(Modifier.width(AppleTokens.Gutter))
                    FilterChip(
                        label = { Text(stringResource(R.string.songs)) },
                        selected = true,
                        colors = FilterChipDefaults.filterChipColors(containerColor = AppTheme.colorScheme.surface),
                        onClick = onDeselect,
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = {
                            SymbolIcon(bounceOnEnter = true, symbol = sf("SFXmark"), contentDescription = "")
                        },
                    )
                    // Local-only mode pins the filter to LOCAL in the view model, so
                    // the chips would be inert controls promising something else.
                    if (!localOnly) {
                        ChipsRow(
                            chips =
                            listOf(
                                SongFilter.LIKED to stringResource(R.string.filter_liked),
                                SongFilter.LIBRARY to stringResource(R.string.filter_library),
                                SongFilter.UPLOADED to stringResource(R.string.filter_uploaded),
                                SongFilter.DOWNLOADED to stringResource(R.string.filter_downloaded),
                                SongFilter.LOCAL to stringResource(R.string.filter_local),
                            ),
                            currentValue = filter,
                            onValueUpdate = {
                                storedFilter = it
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (filter == SongFilter.LOCAL && filteredSongs.isEmpty() && !isScanning) {
                item(
                    key = "local_empty",
                    contentType = CONTENT_TYPE_HEADER,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (!hasStoragePermission) {
                            Text(
                                text = stringResource(R.string.local_audio_permission_needed),
                                style = AppTheme.typography.bodyLarge,
                                color = AppTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        Manifest.permission.READ_MEDIA_AUDIO
                                    } else {
                                        Manifest.permission.READ_EXTERNAL_STORAGE
                                    }
                                    permissionLauncher.launch(permission)
                                },
                            ) {
                                Text(stringResource(R.string.enable))
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.no_local_files),
                                style = AppTheme.typography.bodyLarge,
                                color = AppTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { viewModel.scanLocalFiles() },
                            ) {
                                Text(stringResource(R.string.scan_local_files))
                            }
                        }
                    }
                }
            }

            if (filter == SongFilter.LOCAL && isScanning) {
                item(
                    key = "local_scanning",
                    contentType = CONTENT_TYPE_HEADER,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.scanning_local_files),
                            style = AppTheme.typography.bodyLarge,
                            color = AppTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Keep rescan available after the first local scan.
            if (filter == SongFilter.LOCAL && hasStoragePermission &&
                filteredSongs.isNotEmpty() && !isScanning
            ) {
                item(
                    key = "local_rescan",
                    contentType = CONTENT_TYPE_HEADER,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        scanResult?.let { result ->
                            Text(
                                text = stringResource(
                                    R.string.local_files_found,
                                    result.totalFound
                                ),
                                style = AppTheme.typography.bodyMedium,
                                color = AppTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { viewModel.scanLocalFiles() }) {
                            SymbolIcon(bounceOnEnter = true, symbol = sf("SFArrowClockwise"), contentDescription = null, size = 18.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.scan_local_files))
                        }
                    }
                }
            }

            item(
                key = "header",
                contentType = CONTENT_TYPE_HEADER,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(
                        start = AppleTokens.Gutter,
                        end = AppleTokens.Gutter - 8.dp,
                    ),
                ) {
                    // The current sort reads from this label rather than from the control,
                    // which is what lets the control itself shrink to an icon.
                    Text(
                        text = stringResource(
                            when (sortType) {
                                SongSortType.CREATE_DATE -> R.string.sort_by_create_date
                                SongSortType.NAME -> R.string.sort_by_name
                                SongSortType.ARTIST -> R.string.sort_by_artist
                                SongSortType.PLAY_TIME -> R.string.sort_by_play_time
                            }
                        ),
                        style = AppTheme.typography.titleSmall,
                        color = AppTheme.colorScheme.onSurface,
                    )

                    Spacer(Modifier.weight(1f))

                    Text(
                        text = pluralStringResource(
                            R.plurals.n_song,
                            filteredSongs.size,
                            filteredSongs.size
                        ),
                        style = AppTheme.typography.titleSmall,
                        color = AppTheme.colorScheme.secondary,
                    )

                    SortPopupButton(
                        options = songSortOptions,
                        selected = sortType,
                        descending = sortDescending,
                        onSelectedChange = onSortTypeChange,
                        onDescendingChange = onSortDescendingChange,
                    )
                }
            }

            itemsIndexed(
                items = filteredSongs,
                key = { _, item -> item.song.id },
                contentType = { _, _ -> CONTENT_TYPE_SONG },
            ) { index, song ->
                SongListItem(
                    song = song,
                    showInLibraryIcon = true,
                    isActive = song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    showIconOnly = libraryIconsOnly,
                    showLikedIcon = filter != SongFilter.LOCAL,
                    showDownloadIcon = filter != SongFilter.DOWNLOADED && filter != SongFilter.LOCAL,
                    shape = listItemShape(index, filteredSongs.size),
                    trailingContent = {
                        IconButton(
                            onClick = {
                                menuState.show {
                                    SongMenu(
                                        originalSong = song,
                                        navController = navController,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                        ) {
                            SymbolIcon(bounceOnEnter = true, symbol = sf("ellipsis"), contentDescription = null)
                        }
                    },
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .bounceClick {
                            if (song.id == mediaMetadata?.id) {
                                playerConnection.togglePlayPause()
                            } else {
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = context.getString(R.string.queue_all_songs),
                                        items = filteredSongs.map { it.toMediaItem() },
                                        startIndex = index,
                                    ),
                                )
                            }
                        }
                )
            }
        }

        TopFadeBlur(
            hazeState = hazeState,
            pageColor = AppTheme.colorScheme.background,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Fast-scrub rail. Present at every sort: letters when the list is ordered by
        // name, a proportional thumb otherwise. A scrubber that vanishes when you change
        // the sort order is one nobody can rely on.
        ListScrollRail(
            lazyListState = lazyListState,
            itemCount = filteredSongs.size,
            sectionIndexMap = if (sortType == SongSortType.NAME) {
                remember(filteredSongs) { buildAlphabetSectionIndex(filteredSongs) { it.title } }
            } else {
                null
            },
        )

        HideOnScrollFAB(
            visible = filteredSongs.isNotEmpty(),
            lazyListState = lazyListState,
            icon = R.drawable.shuffle,
            onClick = {
                playerConnection.playQueue(
                    ListQueue(
                        title = context.getString(R.string.queue_all_songs),
                        items = filteredSongs.shuffled().map { it.toMediaItem() },
                    ),
                )
            },
            hazeState = hazeState,
        )
    }
}

private val songSortOptions = listOf(
    SortOption(SongSortType.CREATE_DATE, R.string.sort_by_create_date),
    SortOption(SongSortType.NAME, R.string.sort_by_name),
    SortOption(SongSortType.ARTIST, R.string.sort_by_artist),
    SortOption(SongSortType.PLAY_TIME, R.string.sort_by_play_time),
)
