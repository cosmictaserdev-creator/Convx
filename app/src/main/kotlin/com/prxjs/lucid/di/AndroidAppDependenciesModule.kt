package com.prxjs.lucid.di

import android.content.Context
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.prxjs.lucid.db.DatabaseDao
import com.prxjs.lucid.db.InternalDatabase
import com.prxjs.lucid.db.MusicDatabase
import com.prxjs.lucid.eq.EqualizerService
import com.prxjs.lucid.eq.data.EQProfileRepository
import com.prxjs.lucid.history.HistoryLocalDataSource
import com.prxjs.lucid.history.DataStoreListenHistorySettingsRepository
import com.prxjs.lucid.history.ListenHistoryRepository
import com.prxjs.lucid.history.ListenHistorySettingsRepository
import com.prxjs.lucid.history.RoomHistoryLocalDataSource
import com.prxjs.lucid.library.LocalPlaylistSongDataSource
import com.prxjs.lucid.library.MusicLibraryRemoteDataSource
import com.prxjs.lucid.library.MusicPlaylistRemoteDataSource
import com.music.innertube.InnertubeRepository
import com.music.innertube.YouTube
import com.music.innertube.library.InnertubeMusicLibraryDataSource
import com.music.innertube.library.InnertubeMusicPlaylistDataSource
import com.prxjs.lucid.library.DataStorePlaylistDisplayPreferencesRepository
import com.prxjs.lucid.library.DataStorePendingPlaylistDeletionRepository
import com.prxjs.lucid.library.PendingPlaylistDeletionRepository
import com.prxjs.lucid.library.PlaylistDisplayPreferencesRepository
import com.prxjs.lucid.library.PlaylistRepository
import com.prxjs.lucid.library.RoomPlaylistRepository
import com.prxjs.lucid.search.RoomSearchHistoryRepository
import com.prxjs.lucid.search.SearchHistoryRepository
import com.prxjs.lucid.search.DataStoreSearchHistorySettingsRepository
import com.prxjs.lucid.search.SearchHistorySettingsRepository
import com.prxjs.lucid.jam.JamManager
import com.prxjs.lucid.listentogether.ListenTogetherClient
import com.prxjs.lucid.listentogether.ListenTogetherManager
import com.prxjs.lucid.listentogether.ListenTogetherPlayerConnectionBridge
import com.prxjs.lucid.lyrics.LyricsHelper
import com.prxjs.lucid.lyrics.LyricsProviderRepository
import com.prxjs.lucid.playback.DownloadUtil
import com.prxjs.lucid.playback.MediaLibrarySessionCallback
import com.prxjs.lucid.playback.PlaybackServiceConnector
import com.prxjs.lucid.playback.PolicyCacheEvictor
import com.prxjs.lucid.playback.PlayerCacheBudgetRegistry
import com.prxjs.lucid.utils.NetworkConnectivityObserver
import com.prxjs.lucid.utils.SyncUtils
import com.prxjs.lucid.utils.dataStore
import com.prxjs.lucid.utils.get
import com.prxjs.lucid.widget.ConvxWidgetManager
import com.prxjs.lucid.storage.data.EncryptedNetworkServerStore
import com.prxjs.lucid.storage.data.NetworkMusicRepository
import com.prxjs.lucid.storage.domain.NetworkServerStore
import com.prxjs.lucid.ui.screens.wrapped.WrappedAudioService
import com.prxjs.lucid.ui.screens.wrapped.WrappedManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module

val androidAppDependenciesModule = module {
    single<CoroutineScope> { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single<MusicDatabase> { InternalDatabase.newInstance(androidContext()) }
    single<InternalDatabase> { get<MusicDatabase>().delegate }
    single<DatabaseDao> { get<InternalDatabase>().dao }
    // Must be the signed-in global client; a new instance has no session.
    single<InnertubeRepository> { YouTube }
    single<com.prxjs.lucid.playback.PlaybackSettingsRepository> {
        com.prxjs.lucid.data.settings.DataStorePlaybackSettingsRepository(androidContext().dataStore)
    }
    single<com.prxjs.lucid.playback.ReleaseStore> {
        com.prxjs.lucid.playback.data.JsonFileReleaseStore(androidContext().filesDir.resolve("release_radar.json"))
    }
    single {
        val watched = com.prxjs.lucid.releases.WatchedArtistsFromLibrary(get())
        com.prxjs.lucid.playback.ReleaseRadarSync(
            com.prxjs.lucid.playback.data.InnertubeReleaseArtistSource(get()) { watched(it) },
            com.prxjs.lucid.playback.data.JvmDeezerReleaseDates(), get(),
            com.prxjs.lucid.releases.ReleaseRadarNotifier(androidContext()),
        )
    }
    single<MusicLibraryRemoteDataSource> { InnertubeMusicLibraryDataSource(get()) }
    single<MusicPlaylistRemoteDataSource> { InnertubeMusicPlaylistDataSource(get()) }
    single<DatabaseProvider> { StandaloneDatabaseProvider(androidContext()) }
    single<SimpleCache>(named("playerCache")) {
        val context: Context = androidContext()
        val evictor = PolicyCacheEvictor({ com.prxjs.lucid.playback.cachePolicy(context) })
        SimpleCache(
            context.filesDir.resolve("exoplayer"),
            evictor,
            get(),
        ).also { PlayerCacheBudgetRegistry.register(context, it, evictor) }
    }
    single<SimpleCache>(named("downloadCache")) {
        val context: Context = androidContext()
        SimpleCache(context.filesDir.resolve("download"), NoOpCacheEvictor(), get())
    }
    single<NetworkServerStore> { EncryptedNetworkServerStore(androidContext()) }
    single { NetworkMusicRepository(get()) }
    single { NetworkConnectivityObserver(androidContext()) }
    single { RoomHistoryLocalDataSource(get()) }
    single<HistoryLocalDataSource> { get<RoomHistoryLocalDataSource>() }
    single<ListenHistoryRepository> { get<RoomHistoryLocalDataSource>() }
    single<ListenHistorySettingsRepository> {
        DataStoreListenHistorySettingsRepository(androidContext())
    }
    single<RoomPlaylistRepository> { RoomPlaylistRepository(get()) }
    single<PlaylistRepository> { get<RoomPlaylistRepository>() }
    single<LocalPlaylistSongDataSource> { get<RoomPlaylistRepository>() }
    single<PlaylistDisplayPreferencesRepository> {
        DataStorePlaylistDisplayPreferencesRepository(androidContext())
    }
    single<PendingPlaylistDeletionRepository> {
        DataStorePendingPlaylistDeletionRepository(androidContext())
    }
    single<SearchHistoryRepository> { RoomSearchHistoryRepository(get()) }
    single<SearchHistorySettingsRepository> {
        DataStoreSearchHistorySettingsRepository(androidContext())
    }
    single { ListenTogetherPlayerConnectionBridge() }
    single { ListenTogetherClient(androidContext()) }
    single { ListenTogetherManager(get(), androidContext(), get()) }
    single { JamManager(androidContext(), get(), ValueProvider { getKoin().get() }) }
    single { LyricsProviderRepository(androidContext()) }
    single { LyricsHelper(androidContext(), get(), get()) }
    single { SyncUtils(androidContext(), get(), get(), get()) }
    single { EqualizerService() }
    single { EQProfileRepository(androidContext()) }
    single { WrappedManager(get(), androidContext()) }
    single { WrappedAudioService(androidContext()) }
    single {
        DownloadUtil(
            context = androidContext(),
            database = get(),
            databaseProvider = get(),
            downloadCache = get(named("downloadCache")),
            playerCache = get(named("playerCache")),
            lyricsHelper = get(),
        )
    }
    single { MediaLibrarySessionCallback(androidContext(), get(), get()) }
    single { ConvxWidgetManager(androidContext(), get()) }
    factory { PlaybackServiceConnector(ValueProvider { getKoin().get() }, get()) }
}
