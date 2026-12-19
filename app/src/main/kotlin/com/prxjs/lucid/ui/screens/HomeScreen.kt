/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens

import com.prxjs.lucid.catalog.HomeSection

import com.prxjs.lucid.ui.ios.component.AppleContextMenu
import com.prxjs.lucid.ui.ios.component.IosGlyph
import com.prxjs.lucid.ui.ios.component.IosMenuItem
import com.prxjs.lucid.ui.ios.component.IosMenuSection
import com.prxjs.lucid.ui.screens.library.apple.Cover
import com.prxjs.lucid.ui.screens.library.apple.SfStyle
import com.prxjs.lucid.ui.screens.library.apple.songMenu
import com.prxjs.lucid.ui.menu.AddToPlaylistDialog
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.Intent
import com.composables.sfsymbols.monochrome.SFSquareAndArrowUp
import com.composables.sfsymbols.monochrome.SFTextLineFirstAndArrowtriangleForward
import com.composables.sfsymbols.monochrome.SFTextLineLastAndArrowtriangleForward
import com.composables.sfsymbols.monochrome.SFDotRadiowavesLeftAndRight
import com.composables.sfsymbols.monochrome.SFPlay
import com.composables.sfsymbols.monochrome.SFShuffle
import com.composables.sfsymbols.monochrome.SFSquareStack
import com.composables.sfsymbols.monochrome.SFMusicMicrophone
import com.composables.sfsymbols.monochrome.SFEllipsis
import com.prxjs.lucid.ui.utils.sharedArtworkSource
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import com.prxjs.lucid.constants.GridCardArtShape
import com.prxjs.lucid.ui.component.shapes.ContinuousRoundedRectangle
import com.prxjs.lucid.ui.component.LocalItemPrefs
import com.prxjs.lucid.ui.component.BlurredBackdropImage
import com.prxjs.lucid.ui.component.flipAndMultiply
import com.prxjs.lucid.ui.utils.rememberGridSpacing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.prxjs.lucid.ui.ios.compat.Button
import androidx.compose.material3.ButtonDefaults
import com.prxjs.lucid.ui.ios.compat.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.prxjs.lucid.ui.ios.compat.Icon
import com.prxjs.lucid.ui.ios.compat.LocalContentColor
import com.prxjs.lucid.ui.ios.compat.AppTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.surfaceColorAtElevation
import com.prxjs.lucid.ui.ios.compat.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import org.koin.androidx.compose.koinViewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.crossfade
import coil3.request.ImageRequest
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.pages.ExplorePage
import com.music.innertube.pages.MoodAndGenres
import com.music.innertube.utils.parseCookieString
import com.music.innertube.YouTube
import com.prxjs.lucid.constants.InnerTubeCookieKey
import com.prxjs.lucid.constants.HomeSignInCardDismissedKey
import com.prxjs.lucid.ui.ios.foundation.IosTheme
import com.prxjs.lucid.constants.ListThumbnailSize
import com.prxjs.lucid.constants.LocalSongSortDescendingKey
import com.prxjs.lucid.constants.HideHomeFavoriteIconKey
import com.prxjs.lucid.constants.LocalSongSortTypeKey
import com.prxjs.lucid.constants.RandomizeHomeOrderKey
import com.prxjs.lucid.constants.SongSortType
import com.prxjs.lucid.constants.ShowHomeFabKey
import com.prxjs.lucid.ui.component.homeCardRim
import com.prxjs.lucid.ui.component.rememberHomeCardShape
import com.prxjs.lucid.constants.HomeHeroCardEnabledKey
import com.prxjs.lucid.constants.HomeSectionHiddenKey
import com.prxjs.lucid.constants.HomeSectionOrderKey
import com.prxjs.lucid.constants.ShowHomeMoodFiltersKey
import com.prxjs.lucid.constants.ThumbnailCornerRadius
import com.prxjs.lucid.db.MusicDatabase
import com.prxjs.lucid.ui.component.SpotlightCard
import com.prxjs.lucid.ui.component.SpotlightCardArtworkSize
import com.prxjs.lucid.ui.component.SpotlightCardInfoHeight
import com.prxjs.lucid.db.entities.Album
import com.prxjs.lucid.db.entities.Artist
import com.prxjs.lucid.db.entities.Playlist
import com.prxjs.lucid.db.entities.PlaylistEntity
import com.prxjs.lucid.db.entities.Song
import com.prxjs.lucid.extensions.toMediaItem
import com.prxjs.lucid.ui.utils.bleedStart
import com.prxjs.lucid.ui.utils.plusStart
import com.prxjs.lucid.ui.utils.bounceClick
import com.prxjs.lucid.utils.LocalFolderIndex
import com.prxjs.lucid.ui.utils.combinedBounceClick
import com.prxjs.lucid.ui.utils.albumRoute
import com.prxjs.lucid.ui.utils.artistRoute
import com.prxjs.lucid.ui.utils.localPlaylistRoute
import com.prxjs.lucid.ui.utils.onlinePlaylistRoute
import com.prxjs.lucid.LocalDatabase
import com.prxjs.lucid.LocalPlayerAwareWindowInsets
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.models.MediaMetadata
import com.prxjs.lucid.models.SimilarRecommendation
import com.prxjs.lucid.models.toMediaMetadata
import com.prxjs.lucid.playback.PlayerConnection
import com.prxjs.lucid.playback.queues.ListQueue
import com.prxjs.lucid.playback.queues.LocalAlbumRadio
import com.prxjs.lucid.playback.queues.YouTubeAlbumRadio
import com.prxjs.lucid.playback.queues.YouTubeQueue
import com.prxjs.lucid.R
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFXmark
import com.composables.sfsymbols.monochrome.SFMusicNote
import com.composables.sfsymbols.monochrome.SFPersonCropCircle
import com.prxjs.lucid.ui.component.AlbumGridItem
import com.prxjs.lucid.ui.component.ListItem
import com.prxjs.lucid.ui.component.PlaylistListItem
import com.prxjs.lucid.ui.component.ArtistGridItem
import com.prxjs.lucid.ui.component.HideOnScrollFAB
import com.prxjs.lucid.ui.component.HomeHeroCard
import com.prxjs.lucid.ui.component.HomeImageBackground
import com.prxjs.lucid.ui.component.hasCustomHomeBackground
import com.prxjs.lucid.ui.component.LocalBottomSheetPageState
import com.prxjs.lucid.ui.component.LocalMenuState
import com.prxjs.lucid.ui.component.MenuState
import com.prxjs.lucid.ui.component.NavigationTitle
import com.prxjs.lucid.ui.component.YouTubeGridItem
import com.music.innertube.pages.ChartsPage.ChartType
import com.prxjs.lucid.viewmodels.ChartsViewModel
import com.prxjs.lucid.viewmodels.NewReleaseViewModel
import com.prxjs.lucid.ui.component.rememberAppBackgroundColor
import com.prxjs.lucid.ui.component.rememberTitleCollapseProgress
import com.prxjs.lucid.ui.component.shimmer.GridItemPlaceHolder
import com.prxjs.lucid.ui.component.shimmer.ShimmerHost
import com.prxjs.lucid.ui.component.shimmer.TextPlaceholder
import com.prxjs.lucid.ui.component.SongGridItem
import com.prxjs.lucid.ui.component.SortHeader
import com.prxjs.lucid.ui.menu.AlbumMenu
import com.prxjs.lucid.ui.menu.ArtistMenu
import com.prxjs.lucid.ui.menu.SongMenu
import com.prxjs.lucid.ui.menu.YouTubeAlbumMenu
import com.prxjs.lucid.ui.menu.YouTubeArtistMenu
import com.prxjs.lucid.ui.menu.YouTubePlaylistMenu
import com.prxjs.lucid.ui.menu.YouTubeSongMenu
import com.prxjs.lucid.ui.theme.AppleTokens
import com.prxjs.lucid.ui.theme.AppPage
import com.prxjs.lucid.ui.theme.LocalPageMetrics
import com.prxjs.lucid.ui.theme.LocalMetadataColor
import com.prxjs.lucid.ui.theme.BrandName
import com.prxjs.lucid.ui.theme.rememberBrandFontFamily
import com.prxjs.lucid.ui.theme.rememberGlobalAccentColors
import com.prxjs.lucid.utils.listItemShape
import com.prxjs.lucid.utils.rememberPreference
import com.prxjs.lucid.viewmodels.CommunityPlaylistItem
import com.prxjs.lucid.viewmodels.HomeViewModel
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.prxjs.lucid.viewmodels.DailyDiscoverItem


/** Maximum number of recommendation sections included in the home feed. */
internal const val MaxSimilarSections = 4

/** Maximum number of browse sections included in the home feed. */
internal const val MaxHomePageSections = 6

/** Keep local grids to two rows; deeper browsing is available in Library. */
internal const val LocalShelfRows = 2

/** Playlist and folder rows on Home. The rest are one tap away in Library. */
internal const val LocalListPreview = 6

/** Picks the Home for the current mode before either view model exists, so local mode never builds the online feed. */
@Composable
fun HomeRoute(navController: NavController, snackbarHostState: SnackbarHostState) {
    LucidHomeScreen(navController)
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    navController: NavController,
    snackbarHostState: SnackbarHostState,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val database = LocalDatabase.current.get()
    val playerConnection = LocalPlayerConnection.current ?: return
    val haptic = LocalHapticFeedback.current

    // Kept as State and read only inside rows and click handlers: delegating them here
    // recomposed all of Home (and rebuilt every shelf) on each play/pause or track change.
    val isPlayingState = playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadataState = playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    // One immutable snapshot: one State read, one collector — was ~26 separate collectors.
    val homeState by viewModel.uiState.collectAsStateWithLifecycle()

    val quickPicks = homeState.quickPicks
    val forgottenFavorites = homeState.forgottenFavorites
    val topSongs = homeState.topSongs
    val similarRecommendations = homeState.similarRecommendations
    val accountPlaylists = homeState.accountPlaylists
    val homePage = homeState.homePage
    val explorePage = homeState.explorePage
    val dailyDiscover = homeState.dailyDiscover
    val communityPlaylists = homeState.communityPlaylists
    val allLocalItems = homeState.allLocalItems
    val allYtItems = homeState.allYtItems

    val selectedChip = homeState.selectedChip
    val pendingChip by viewModel.pendingChip.collectAsStateWithLifecycle()
    val shownChip = pendingChip ?: selectedChip

    val isLoading = homeState.isLoading
    val isRefreshing = homeState.isRefreshing
    val pullRefreshState = rememberPullToRefreshState()


    val accountImageUrl = homeState.accountImageUrl
    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    val (randomizeHomeOrder) = rememberPreference(RandomizeHomeOrderKey, true)

    val shouldShowWrappedCard = homeState.showWrappedCard
    val wrappedState by viewModel.wrappedManager.state.collectAsStateWithLifecycle()
    val isWrappedDataReady = wrappedState.isDataReady

    val isLoggedIn = remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }
    val url = if (isLoggedIn) accountImageUrl else null
    val (signInCardDismissed, setSignInCardDismissed) = rememberPreference(HomeSignInCardDismissedKey, false)

    val scope = rememberCoroutineScope()
    // Track randomization job. MutableState<Job?> so SpeedDial's section composable
    // (a LazyListScope extension, not a @Composable) can swap the job in and out.
    val randomizeJob = remember { mutableStateOf<Job?>(null) }

    val lazylistState = rememberLazyListState()
    val filterScrollState = rememberScrollState()
    val feedScroll = remember { mutableFloatStateOf(0f) }
    val feedScrollTracker = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                feedScroll.floatValue = (feedScroll.floatValue - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    var previousChip by remember { mutableStateOf(shownChip) }
    LaunchedEffect(shownChip) {
        if (shownChip != previousChip) {
            lazylistState.scrollToItem(0)
            feedScroll.floatValue = 0f
            previousChip = shownChip
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop =
        backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()

    val wrappedDismissed by backStackEntry?.savedStateHandle?.getStateFlow("wrapped_seen", false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    var randomSeed by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            randomSeed = System.currentTimeMillis()
        }
    }

    val foundInSettings = stringResource(R.string.found_in_settings_content)
    val categoryLoadFailed = stringResource(R.string.home_category_load_failed)
    LaunchedEffect(viewModel) {
        viewModel.chipLoadFailures.collect {
            snackbarHostState.showSnackbar(categoryLoadFailed)
        }
    }
    LaunchedEffect(wrappedDismissed) {
        if (wrappedDismissed) {
            viewModel.markWrappedAsSeen()
            scope.launch {
                snackbarHostState.showSnackbar(foundInSettings)
            }
            backStackEntry?.savedStateHandle?.set("wrapped_seen", false)
        }
    }

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            lazylistState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    val homeContinuation by rememberUpdatedState(homePage?.continuation)
    LaunchedEffect(Unit) {
        snapshotFlow {
            val info = lazylistState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow null
            homeContinuation.takeIf { last >= info.totalItemsCount - 3 }
        }
            .collect(viewModel::loadMoreYouTubeItems)
    }

    NetworkReload(
        onReload = viewModel::refresh
    )

    if (selectedChip != null) {
        BackHandler {
            // if a chip is selected, go back to the normal homepage first
            viewModel.toggleChip(selectedChip)
        }
    }

    val itemHandlers = rememberHomeItemHandlers(
        navController, playerConnection, menuState, haptic, scope, mediaMetadataState, isPlayingState,
    )
    val onLocalItemClick = itemHandlers.onLocalItemClick
    val localGridItem = itemHandlers.localGridItem

    val (heroCardEnabled) = rememberPreference(HomeHeroCardEnabledKey, true)
    val (savedSectionOrder) = rememberPreference(HomeSectionOrderKey, "")
    val (hiddenSectionIds) = rememberPreference(HomeSectionHiddenKey, "")
    val (showMoodFilters) = rememberPreference(ShowHomeMoodFiltersKey, true)

    val homeSections = remember(
        heroCardEnabled,
        randomizeHomeOrder,
        // Without this key a reorder saved in settings would not reach Home until
        // something else invalidated the list.
        savedSectionOrder,
        hiddenSectionIds,
        randomSeed,
        // Rebuild section order only when its available sections change.
        quickPicks.isNullOrEmpty(),
        homeState.speedDialItems.isEmpty(),
        communityPlaylists.isNullOrEmpty(),
        dailyDiscover.isNullOrEmpty(),
        homeState.listenAgain?.items.isNullOrEmpty(),
        topSongs.isNullOrEmpty(),
        accountPlaylists.isNullOrEmpty(),
        forgottenFavorites.isNullOrEmpty(),
        (similarRecommendations?.size ?: 0).coerceAtMost(MaxSimilarSections),
        (homePage?.sections?.size ?: 0).coerceAtMost(MaxHomePageSections),
        explorePage?.moodAndGenres != null,
    ) {
        buildHomeSections(homeState, heroCardEnabled, randomizeHomeOrder, savedSectionOrder, hiddenSectionIds, randomSeed)
    }

    // Batch each section lookup into one flow while keeping row updates live.
    val quickPicksSongMap = rememberSongsById(
        database,
        remember(quickPicks) { quickPicks.orEmpty().map { it.id } },
    )
    val forgottenFavoritesSongMap = rememberSongsById(
        database,
        remember(forgottenFavorites) { forgottenFavorites.orEmpty().map { it.id } },
    )

    val chartsViewModel: ChartsViewModel = koinViewModel()
    val chartsPage by chartsViewModel.chartsPage.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        if (chartsPage == null) chartsViewModel.loadCharts()
    }
    val newReleaseViewModel: NewReleaseViewModel = koinViewModel()
    val newReleaseAlbums by newReleaseViewModel.newReleaseAlbums.collectAsStateWithLifecycle()
    val topPicks = remember(chartsPage) {
        chartsPage?.sections?.firstOrNull { it.chartType == ChartType.TOP }?.items.orEmpty()
    }
    val trending = remember(chartsPage) {
        chartsPage?.sections?.firstOrNull { it.chartType == ChartType.TRENDING }?.items.orEmpty()
    }
    val topPicksTitle = stringResource(R.string.top_picks_for_you)
    val newReleaseTitle = stringResource(R.string.new_release_albums)
    val trendingTitle = stringResource(R.string.trending)

    val homePrefs = rememberHomePrefs()
    val sideInset = LocalPlayerAwareWindowInsets.current.asPaddingValues()
        .calculateStartPadding(LocalLayoutDirection.current)
    val deps = HomeSectionDeps(
        context = LocalContext.current,
        randomItem = viewModel::getRandomItem,
        navController = navController,
        playerConnection = playerConnection,
        menuState = menuState,
        haptic = haptic,
        scope = scope,
        sideInset = sideInset,
        localGridItem = localGridItem,
        onLocalItemClick = onLocalItemClick,
        isScrolling = remember(lazylistState) { { lazylistState.isScrollInProgress } },
    )
    HomeContent(
        state = HomeContentState(homeState, shownChip, pendingChip, homeSections, topPicks, trending,
            newReleaseAlbums.orEmpty(), quickPicksSongMap, forgottenFavoritesSongMap, isLoggedIn,
            signInCardDismissed, isWrappedDataReady, url, homePrefs),
        actions = HomeActions(
            onRefresh = viewModel::refresh,
            onToggleChip = viewModel::toggleChip,
            onSignIn = { navController.navigate("login") },
            onDismissSignIn = { setSignInCardDismissed(true) },
            onOpenWrapped = { navController.navigate("wrapped") },
            onOpenRecognition = { navController.navigate("recognition") },
            onLuckyPlay = {
                            val local = when {
                                allLocalItems.isNotEmpty() && allYtItems.isNotEmpty() -> Random.nextFloat() < 0.5
                                allLocalItems.isNotEmpty() -> true
                                else -> false
                            }
                            scope.launch(Dispatchers.Main) {
                                if (local) {
                                    when (val luckyItem = allLocalItems.random()) {
                                        is Song -> playerConnection.playQueue(YouTubeQueue.radio(luckyItem.toMediaMetadata()))
                                        is Album -> {
                                            val albumWithSongs = withContext(Dispatchers.IO) {
                                                database.albumWithSongs(luckyItem.id).first()
                                            }
                                            albumWithSongs?.let {
                                                playerConnection.playQueue(LocalAlbumRadio(it))
                                            }
                                        }
                                        is Artist -> {}
                                        is Playlist -> {}
                                    }
                                } else {
                                    when (val luckyItem = allYtItems.random()) {
                                        is SongItem -> playerConnection.playQueue(YouTubeQueue.radio(luckyItem.toMediaMetadata()))
                                        is AlbumItem -> playerConnection.playQueue(YouTubeAlbumRadio(luckyItem.playlistId))
                                        is ArtistItem -> luckyItem.radioEndpoint?.let {
                                            playerConnection.playQueue(YouTubeQueue(it))
                                        }
                                        is PlaylistItem -> luckyItem.playEndpoint?.let {
                                            playerConnection.playQueue(YouTubeQueue(it))
                                        }
                                    }
                                }
                            }
                                    },
        ),
        deps = deps,
        lazylistState = lazylistState,
        mediaMetadataState = mediaMetadataState,
        isPlayingState = isPlayingState,
        randomizeJob = randomizeJob,
    )
}
