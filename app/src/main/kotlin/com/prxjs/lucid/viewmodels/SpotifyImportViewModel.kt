package com.prxjs.lucid.viewmodels

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.spotify.Spotify
import com.music.spotify.SpotifyAuth
import com.music.spotify.SpotifyHomeItem
import com.music.spotify.SpotifyHomeItemType
import com.music.spotify.SpotifyHomeShelf
import com.music.spotify.SpotifyMapper
import com.music.spotify.models.SpotifyPlaylist
import com.music.spotify.models.SpotifyImage
import com.music.spotify.models.SpotifyTrack
import com.prxjs.lucid.constants.SpotifySessionKey
import com.prxjs.lucid.db.MusicDatabase
import com.prxjs.lucid.db.entities.ArtistEntity
import com.prxjs.lucid.db.entities.PlaylistEntity
import com.prxjs.lucid.db.entities.PlaylistSongMap
import com.prxjs.lucid.db.entities.Song
import com.prxjs.lucid.db.entities.SongEntity
import com.prxjs.lucid.models.MediaMetadata
import com.prxjs.lucid.models.toMediaMetadata
import com.music.innertube.SearchFilter
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.prxjs.lucid.utils.SyncUtils
import com.prxjs.lucid.utils.dataStore
import com.prxjs.lucid.utils.reportException
import com.prxjs.lucid.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

@Serializable
data class SpotifySession(
    val spDc: String,
    val spKey: String? = null,
    val accessToken: String? = null,
    val expiresAt: Long = 0,
    val clientId: String? = null,
    val accountName: String? = null,
    val accountAvatarUrl: String? = null,
)

data class SpotifyExploreSong(
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val durationSec: Int,
    val local: Song?,
)

data class SpotifyImportUiState(
    val isAuthenticated: Boolean = false,
    val accountName: String = "",
    val accountAvatarUrl: String? = null,
    val playlists: List<SpotifyPlaylist> = emptyList(),
    val likedSongsCount: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val homeShelves: List<SpotifyHomeShelf> = emptyList(),
    val isHomeFeedLoading: Boolean = false,
    val homeFeedErrorMessage: String? = null,
    val exploreSongs: List<SpotifyExploreSong> = emptyList(),
    val isExploreSongsLoading: Boolean = false,
)

data class SpotifyImportProgress(
    val playlistName: String,
    val currentSongIndex: Int,
    val totalSongs: Int,
    val percent: Float,
    val isFinished: Boolean = false
)

private data class PlaylistImportData(
    val title: String,
    val songs: List<Song>,
    val localPlaylistId: String,
    val thumbnailUrl: String?
)

class SpotifyImportViewModel(
    private val context: Context,
    private val database: MusicDatabase,
    private val syncUtils: SyncUtils,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpotifyImportUiState(isLoading = true))
    val uiState: StateFlow<SpotifyImportUiState> = _uiState.asStateFlow()

    private val _importProgress = MutableStateFlow<SpotifyImportProgress?>(null)
    val importProgress: StateFlow<SpotifyImportProgress?> = _importProgress.asStateFlow()

    private var importJob: Job? = null
    private var homeFeedJob: Job? = null
    private var exploreSongsJob: Job? = null

    private companion object {
        /** The last home feed and the Explore songs built from it, kept while the app runs. */
        class HomeCache(val shelves: List<SpotifyHomeShelf>, val songs: List<SpotifyExploreSong>, val at: Long)

        @Volatile var homeCache: HomeCache? = null
        const val HOME_CACHE_MS = 30 * 60 * 1000L
    }
    private val authMutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
    }

    init {
        restoreSession()
    }

    private suspend fun getSession(): SpotifySession? {
        val prefs = context.dataStore.data.first()
        val sessionJson = prefs[SpotifySessionKey]
        return if (!sessionJson.isNullOrBlank()) {
            json.decodeFromString<SpotifySession>(sessionJson)
        } else {
            null
        }
    }

    private suspend fun saveSession(session: SpotifySession) {
        context.dataStore.edit { prefs ->
            prefs[SpotifySessionKey] = json.encodeToString(session)
        }
    }

    private suspend fun ensureAuthenticated(forceRefresh: Boolean = false): SpotifySession = authMutex.withLock {
        val session = getSession() ?: throw IllegalStateException("Not connected to Spotify")
        if (!forceRefresh && session.accessToken != null && session.expiresAt > System.currentTimeMillis() + 60_000L) {
            Spotify.accessToken = session.accessToken
            Spotify.clientId = session.clientId.orEmpty()
            session
        } else {
            refreshSession(session.spDc, session.spKey.orEmpty())
        }
    }

    private suspend fun refreshWithCookies(spDc: String, spKey: String): SpotifySession =
        authMutex.withLock { refreshSession(spDc, spKey) }

    private suspend fun refreshSession(spDc: String, spKey: String): SpotifySession = withContext(Dispatchers.IO) {
        val token = SpotifyAuth.fetchAccessToken(spDc, spKey).getOrThrow()
        Spotify.accessToken = token.accessToken
        Spotify.clientId = token.clientId
        val profileResult = Spotify.me()
        if ((profileResult.exceptionOrNull() as? Spotify.SpotifyException)?.statusCode == 401) profileResult.getOrThrow()
        val profile = profileResult.getOrNull()

        val newSession = SpotifySession(
            spDc = spDc,
            spKey = spKey,
            accessToken = token.accessToken,
            expiresAt = token.accessTokenExpirationTimestampMs,
            clientId = token.clientId,
            accountName = profile?.displayName,
            accountAvatarUrl = profile?.images?.firstOrNull()?.url
        )
        saveSession(newSession)
        _uiState.update {
            it.copy(
                isAuthenticated = true,
                accountName = newSession.accountName.orEmpty(),
                accountAvatarUrl = newSession.accountAvatarUrl,
                isLoading = false
            )
        }
        newSession
    }

    fun restoreSession() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val session = getSession()
                if (session == null) {
                    _uiState.update { it.copy(isAuthenticated = false, isLoading = false) }
                    return@launch
                }
                if (session.accessToken != null && session.expiresAt > System.currentTimeMillis() + 60_000L) {
                    Spotify.accessToken = session.accessToken
                    Spotify.clientId = session.clientId.orEmpty()
                    _uiState.update {
                        it.copy(
                            isAuthenticated = true,
                            accountName = session.accountName.orEmpty(),
                            accountAvatarUrl = session.accountAvatarUrl,
                            isLoading = false
                        )
                    }
                    loadSources()
                    loadHomeFeed()
                } else {
                    runCatching { refreshWithCookies(session.spDc, session.spKey.orEmpty()) }
                        .onSuccess {
                            loadSources()
                            loadHomeFeed()
                        }
                        .onFailure { error ->
                            if (error is kotlinx.coroutines.CancellationException) throw error
                            val expired = (error as? Spotify.SpotifyException)?.statusCode == 401
                            if (expired) {
                                context.dataStore.edit { it.remove(SpotifySessionKey) }
                                Spotify.accessToken = null
                                Spotify.clientId = ""
                            }
                            _uiState.update {
                                it.copy(
                                    isAuthenticated = false,
                                    isLoading = false,
                                    errorMessage = if (expired) "Session expired. Please log in again."
                                        else "Spotify is temporarily unavailable. Your saved session has been kept; try connecting again."
                                )
                            }
                        }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAuthenticated = false,
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to restore session"
                    )
                }
            }
        }
    }

    fun connectWithCookies(spDc: String, spKey: String) {
        if (spDc.isBlank()) return
        homeFeedJob?.cancel()
        homeFeedJob = null
        _uiState.update { SpotifyImportUiState(isLoading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { refreshWithCookies(spDc, spKey) }
                .onSuccess {
                    loadSources()
                    loadHomeFeed()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to connect to Spotify"
                        )
                    }
                }
        }
    }

    fun loadSources() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                ensureAuthenticated()
                val meResult = Spotify.me().getOrThrow()
                val likedSongsResult = Spotify.likedSongs(limit = 1, offset = 0).getOrThrow()

                val playlistsList = mutableListOf<SpotifyPlaylist>()
                var offset = 0
                val limit = 50
                while (true) {
                    val page = spotifyCallWithTokenRetry {
                        Spotify.myPlaylists(limit = limit, offset = offset).getOrThrow()
                    }
                    if (page.items.isEmpty()) break
                    playlistsList.addAll(page.items)
                    offset += page.items.size
                    if (offset >= page.total || page.items.size < limit) break
                }

                _uiState.update {
                    it.copy(
                        playlists = playlistsList.distinctBy { it.id },
                        likedSongsCount = likedSongsResult.total,
                        isLoading = false,
                        accountName = meResult.displayName.orEmpty(),
                        accountAvatarUrl = meResult.images.firstOrNull()?.url
                    )
                }
            } catch (e: Exception) {
                reportException(e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to fetch playlists"
                    )
                }
            }
        }
    }

    /** With [force] false, a feed fetched in the last 30 minutes is shown at once and nothing is requested. */
    fun loadHomeFeed(force: Boolean = true) {
        if (homeFeedJob?.isActive == true) return
        // An old feed is still shown at once and renewed quietly, with no spinner.
        var quiet = false
        if (!force) {
            val cached = homeCache
            if (cached != null) {
                _uiState.update { it.copy(homeShelves = cached.shelves, isHomeFeedLoading = false, homeFeedErrorMessage = null) }
                if (System.currentTimeMillis() - cached.at < HOME_CACHE_MS) return
                quiet = true
            }
        }
        homeFeedJob = viewModelScope.launch(Dispatchers.IO) {
            if (!quiet) _uiState.update { it.copy(isHomeFeedLoading = true, homeFeedErrorMessage = null) }
            try {
                var session = ensureAuthenticated()
                if (session.clientId.isNullOrBlank()) {
                    session = refreshWithCookies(session.spDc, session.spKey.orEmpty())
                }

                val language = Locale.getDefault().toLanguageTag().ifBlank { "en" }
                val shelves = try {
                    Spotify.homeFeed(
                        clientId = session.clientId.orEmpty(),
                        timeZone = ZoneId.systemDefault().id,
                        language = language,
                    ).getOrThrow()
                } catch (error: Exception) {
                    if ((error as? Spotify.SpotifyException)?.statusCode != 401) throw error
                    session = refreshWithCookies(session.spDc, session.spKey.orEmpty())
                    Spotify.homeFeed(
                        clientId = session.clientId.orEmpty(),
                        timeZone = ZoneId.systemDefault().id,
                        language = language,
                    ).getOrThrow()
                }

                val playlistShelves = shelves.mapNotNull { shelf ->
                    val playlists = shelf.items.filter { it.type == SpotifyHomeItemType.PLAYLIST }.distinctBy { it.uri }
                    shelf.copy(items = playlists).takeIf { playlists.isNotEmpty() }
                }
                _uiState.update {
                    it.copy(
                        homeShelves = playlistShelves,
                        isHomeFeedLoading = false,
                        homeFeedErrorMessage = null,
                    )
                }
                homeCache = HomeCache(playlistShelves, emptyList(), System.currentTimeMillis())
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    reportException(e)
                    _uiState.update {
                        it.copy(
                            isHomeFeedLoading = false,
                            homeFeedErrorMessage = if (quiet) null else (e.message ?: "Failed to load Spotify recommendations"),
                        )
                    }
                }
            }
        }
    }

    /** Pulls the first tracks of the top picks and marks which ones are already on this device. */
    fun loadExploreSongs() {
        if (exploreSongsJob?.isActive == true) return
        val cached = homeCache
        if (cached != null && cached.songs.isNotEmpty() && cached.shelves == _uiState.value.homeShelves &&
            System.currentTimeMillis() - cached.at < HOME_CACHE_MS
        ) {
            if (_uiState.value.exploreSongs != cached.songs) {
                _uiState.update { it.copy(exploreSongs = cached.songs, isExploreSongsLoading = false) }
            }
            return
        }
        exploreSongsJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isExploreSongsLoading = true) }
            try {
                val picks = _uiState.value.homeShelves.flatMap { it.items }.distinctBy { it.uri }.take(5)
                // The library and the five playlists are read at the same time, and only 10 tracks are asked for.
                coroutineScope {
                    val libraryJob = async { database.allSongs().first().filter { it.song.isLocal || it.song.isDownloaded } }
                    val trackJobs = picks.map { pick ->
                        async { pick.playlistId?.let { id -> runCatching { fetchPlaylistTracks(id, 10) }.getOrDefault(emptyList()) }.orEmpty() }
                    }
                val local = libraryJob.await()
                val byFirstWord = HashMap<String, MutableList<Song>>()
                for (candidate in local) {
                    val first = normTitle(candidate.song.title).substringBefore(' ')
                    if (first.isNotEmpty()) byFirstWord.getOrPut(first) { mutableListOf() }.add(candidate)
                }
                val out = ArrayList<SpotifyExploreSong>()
                val seen = HashSet<String>()
                // Songs appear as each playlist arrives, in the same order as before, not after the slowest one.
                for (job in trackJobs) {
                    val tracks = job.await()
                    for (song in tracks) {
                        val title = normTitle(song.title)
                        val artistText = song.artists.joinToString(" ") { it.name }
                        if (!seen.add(title + "|" + normTitle(artistText))) continue
                        var best: Song? = null
                        var bestScore = 0.0
                        for (c in byFirstWord[title.substringBefore(' ')].orEmpty()) {
                            val score = SpotifyMapper.matchScore(
                                spotifyTitle = song.title,
                                spotifyArtist = artistText,
                                spotifyDurationMs = song.song.duration * 1000,
                                candidateTitle = c.song.title,
                                candidateArtist = c.artists.joinToString(" ") { it.name },
                                candidateDurationSec = c.song.duration.takeIf { it > 0 },
                            )
                            val sameTitle = normTitle(c.song.title) == title
                            val closeLength = c.song.duration > 0 && song.song.duration > 0 &&
                                kotlin.math.abs(c.song.duration - song.song.duration) <= 5
                            if ((score >= 0.72 || (sameTitle && closeLength)) && score >= bestScore) {
                                best = c
                                bestScore = score
                            }
                        }
                        out.add(
                            SpotifyExploreSong(
                                title = song.title,
                                artist = song.artists.joinToString { it.name },
                                thumbnailUrl = song.song.thumbnailUrl,
                                durationSec = song.song.duration,
                                local = best,
                            ),
                        )
                    }
                    _uiState.update { it.copy(exploreSongs = out.toList(), isExploreSongsLoading = false) }
                }
                _uiState.update { it.copy(exploreSongs = out.toList(), isExploreSongsLoading = false) }
                homeCache = homeCache?.let { HomeCache(it.shelves, out.toList(), it.at) }
                }
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    _uiState.update { it.copy(isExploreSongsLoading = false) }
                }
            }
        }
    }

    /** Every track of a playlist, each marked with the matching song on this device if there is one. */
    suspend fun previewPlaylist(playlistId: String): List<SpotifyExploreSong> = withContext(Dispatchers.IO) {
        val tracks = fetchPlaylistTracks(playlistId)
        val local = database.allSongs().first().filter { it.song.isLocal || it.song.isDownloaded }
        val byFirstWord = HashMap<String, MutableList<Song>>()
        for (candidate in local) {
            val first = normTitle(candidate.song.title).substringBefore(' ')
            if (first.isNotEmpty()) byFirstWord.getOrPut(first) { mutableListOf() }.add(candidate)
        }
        tracks.map { song ->
            val title = normTitle(song.title)
            val artistText = song.artists.joinToString(" ") { it.name }
            var best: Song? = null
            var bestScore = 0.0
            for (c in byFirstWord[title.substringBefore(' ')].orEmpty()) {
                val score = SpotifyMapper.matchScore(
                    spotifyTitle = song.title,
                    spotifyArtist = artistText,
                    spotifyDurationMs = song.song.duration * 1000,
                    candidateTitle = c.song.title,
                    candidateArtist = c.artists.joinToString(" ") { it.name },
                    candidateDurationSec = c.song.duration.takeIf { it > 0 },
                )
                val sameTitle = normTitle(c.song.title) == title
                val closeLength = c.song.duration > 0 && song.song.duration > 0 &&
                    kotlin.math.abs(c.song.duration - song.song.duration) <= 5
                if ((score >= 0.72 || (sameTitle && closeLength)) && score >= bestScore) {
                    best = c
                    bestScore = score
                }
            }
            SpotifyExploreSong(
                title = song.title,
                artist = song.artists.joinToString { it.name },
                thumbnailUrl = song.song.thumbnailUrl,
                durationSec = song.song.duration,
                local = best,
            )
        }
    }

    /** Adds a playlist opened from Explore to the library (local songs only, like every import). */
    fun importPlaylistDirect(playlistId: String, title: String, artworkUrl: String) {
        val item = SpotifyHomeItem(
            uri = "spotify:playlist:" + playlistId,
            type = SpotifyHomeItemType.PLAYLIST,
            title = title,
            artworkUrl = artworkUrl.takeIf { it.isNotBlank() },
        )
        _uiState.update { it.copy(homeShelves = it.homeShelves + SpotifyHomeShelf(title = "", items = listOf(item))) }
        startImport(listOf(playlistId))
    }

    fun importHomePlaylist(item: SpotifyHomeItem) {
        val playlistId = item.playlistId ?: return
        startImport(listOf(playlistId))
    }

    fun logout() {
        homeFeedJob?.cancel()
        homeFeedJob = null
        viewModelScope.launch(Dispatchers.IO) {
            SpotifyAuth.clearWebSession()
            context.dataStore.edit { prefs ->
                prefs.remove(SpotifySessionKey)
            }
            Spotify.accessToken = null
            Spotify.clientId = ""
            _uiState.update {
                SpotifyImportUiState(
                    isAuthenticated = false,
                    isLoading = false
                )
            }
        }
    }

    private suspend fun <T> spotifyCallWithTokenRetry(block: suspend () -> T): T =
        runCatching { block() }
            .getOrElse { error ->
                if ((error as? Spotify.SpotifyException)?.statusCode != 401) {
                    throw error
                }
                ensureAuthenticated(forceRefresh = true)
                block()
            }

    suspend fun fetchPlaylistTracks(playlistId: String, maxTracks: Int = Int.MAX_VALUE): List<Song> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<SpotifyTrack>()
        var offset = 0
        val limit = minOf(100, maxTracks)
        while (true) {
            val page = spotifyCallWithTokenRetry {
                Spotify.playlistTracks(playlistId, limit = limit, offset = offset).getOrThrow()
            }
            if (page.items.isEmpty()) break
            tracks.addAll(page.items.mapNotNull { it.track })
            offset += page.items.size
            if (tracks.size >= maxTracks || offset >= page.total || page.items.size < limit) break
        }

        return@withContext tracks.take(maxTracks).map { track ->
            Song(
                song = SongEntity(
                    id = "",
                    title = track.name,
                    duration = track.durationMs / 1000,
                    thumbnailUrl = SpotifyMapper.getTrackThumbnail(track),
                ),
                artists = track.artists.map { ArtistEntity(id = "", name = it.name) },
            )
        }
    }

    suspend fun fetchLikedSongsTracks(): List<Song> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<SpotifyTrack>()
        var offset = 0
        val limit = 50
        while (true) {
            val page = spotifyCallWithTokenRetry {
                Spotify.likedSongs(limit = limit, offset = offset).getOrThrow()
            }
            if (page.items.isEmpty()) break
            tracks.addAll(page.items.map { it.track })
            offset += page.items.size
            if (offset >= page.total || page.items.size < limit) break
        }

        return@withContext tracks.map { track ->
            Song(
                song = SongEntity(
                    id = "",
                    title = track.name,
                    duration = track.durationMs / 1000,
                    thumbnailUrl = SpotifyMapper.getTrackThumbnail(track),
                ),
                artists = track.artists.map { ArtistEntity(id = "", name = it.name) },
            )
        }
    }

    private suspend fun loadImportData(id: String): PlaylistImportData? {
        if (id == "liked_songs") {
            return PlaylistImportData(
                title = context.getString(R.string.spotify_liked_songs),
                songs = fetchLikedSongsTracks(),
                localPlaylistId = "SPOTIFY_LIKED_SONGS",
                thumbnailUrl = null,
            )
        }

        val playlist = _uiState.value.playlists.firstOrNull { it.id == id }
            ?: _uiState.value.homeShelves.asSequence()
                .flatMap { it.items.asSequence() }
                .firstOrNull { it.playlistId == id }
                ?.asSpotifyPlaylist()
            ?: return null
        return PlaylistImportData(
            title = playlist.name,
            songs = fetchPlaylistTracks(playlist.id),
            localPlaylistId = "SPOTIFY_PLAYLIST_${playlist.id}",
            thumbnailUrl = SpotifyMapper.getPlaylistThumbnail(playlist),
        )
    }

    private fun normTitle(s: String): String =
        s.lowercase()
            .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    /**
     * Matches every Spotify track with a song already on this device (files or downloads).
     * A track with no match becomes a "not downloaded" placeholder that keeps its place in the
     * playlist but never plays or streams.
     */
    private suspend fun matchSongs(
        importData: PlaylistImportData,
        totalSongs: Int,
    ): List<MediaMetadata> {
        val local = database.allSongs().first().filter { it.song.isLocal || it.song.isDownloaded }
        val byFirstWord = HashMap<String, MutableList<Song>>()
        for (candidate in local) {
            val first = normTitle(candidate.song.title).substringBefore(' ')
            if (first.isNotEmpty()) byFirstWord.getOrPut(first) { mutableListOf() }.add(candidate)
        }
        val out = ArrayList<MediaMetadata>(importData.songs.size)
        importData.songs.forEachIndexed { index, song ->
            val title = normTitle(song.title)
            val artistText = song.artists.joinToString(" ") { it.name }
            val candidates = byFirstWord[title.substringBefore(' ')].orEmpty()
            var best: Song? = null
            var bestScore = 0.0
            for (c in candidates) {
                val score = SpotifyMapper.matchScore(
                    spotifyTitle = song.title,
                    spotifyArtist = artistText,
                    spotifyDurationMs = song.song.duration * 1000,
                    candidateTitle = c.song.title,
                    candidateArtist = c.artists.joinToString(" ") { it.name },
                    candidateDurationSec = c.song.duration.takeIf { it > 0 },
                )
                val sameTitle = normTitle(c.song.title) == title
                val closeLength = c.song.duration > 0 && song.song.duration > 0 &&
                    kotlin.math.abs(c.song.duration - song.song.duration) <= 5
                if ((score >= 0.72 || (sameTitle && closeLength)) && score >= bestScore) {
                    best = c
                    bestScore = score
                }
            }
            val chosen = best
            out.add(
                if (chosen != null) {
                    chosen.toMediaMetadata()
                } else {
                    MediaMetadata(
                        id = "SPOTIFY_MISSING_" + Integer.toHexString((title + "|" + normTitle(artistText)).hashCode()),
                        title = song.title,
                        artists = song.artists.map { MediaMetadata.Artist(id = null, name = it.name) },
                        duration = song.song.duration,
                        thumbnailUrl = song.song.thumbnailUrl,
                    )
                },
            )
            val completed = index + 1
            _importProgress.update {
                SpotifyImportProgress(
                    playlistName = importData.title,
                    currentSongIndex = completed,
                    totalSongs = totalSongs,
                    percent = completed.toFloat() / totalSongs,
                )
            }
        }
        return out
    }

    fun startImport(selectedIds: List<String>) {
        importJob?.cancel()
        importJob = viewModelScope.launch(Dispatchers.IO) {
            _importProgress.update { null }

            try {
                for (id in selectedIds) {
                    val importData = loadImportData(id) ?: continue

                    val totalSongs = importData.songs.size
                    if (totalSongs == 0) {
                        database.withTransaction {
                            val now = LocalDateTime.now()
                            saveImportedPlaylistHeader(importData, now)
                            clearPlaylist(importData.localPlaylistId)
                        }

                        _importProgress.update {
                            SpotifyImportProgress(
                                playlistName = importData.title,
                                currentSongIndex = 0,
                                totalSongs = 0,
                                percent = 1.0f
                            )
                        }
                        continue
                    }

                    _importProgress.update {
                        SpotifyImportProgress(
                            playlistName = importData.title,
                            currentSongIndex = 0,
                            totalSongs = totalSongs,
                            percent = 0.0f
                        )
                    }

                    val matchedMedia = matchSongs(importData, totalSongs)

                    var hasRemoteCopy = false
                    database.withTransaction {
                        val now = LocalDateTime.now()
                        val entity = saveImportedPlaylistHeader(importData, now)

                        matchedMedia.forEach { metadata ->
                            insert(metadata)
                        }

                        clearPlaylist(importData.localPlaylistId)
                        matchedMedia.forEachIndexed { index, metadata ->
                            insert(
                                PlaylistSongMap(
                                    playlistId = importData.localPlaylistId,
                                    songId = metadata.id,
                                    position = index,
                                    setVideoId = metadata.setVideoId,
                                )
                            )
                        }
                        update(entity.copy(lastUpdateTime = now))
                        hasRemoteCopy = entity.browseId != null
                    }
                    // A playlist that already has a remote copy is left alone so re-importing does not duplicate its songs there.
                    // Nothing is uploaded: the playlist points at files on this device.
                }
                _importProgress.update { old ->
                    old?.copy(isFinished = true) ?: SpotifyImportProgress(
                        playlistName = "",
                        currentSongIndex = 0,
                        totalSongs = 0,
                        percent = 1.0f,
                        isFinished = true
                    )
                }
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    reportException(e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to import playlists") }
                }
            } finally {
                if (_importProgress.value?.isFinished != true) {
                    _importProgress.update { null }
                }
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        importJob = null
        _importProgress.update { null }
    }

    fun dismissImportProgress() {
        _importProgress.update { null }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}

private fun SpotifyHomeItem.asSpotifyPlaylist(): SpotifyPlaylist = SpotifyPlaylist(
    id = playlistId.orEmpty(),
    name = title,
    images = artworkUrl?.let { listOf(SpotifyImage(url = it)) }.orEmpty(),
    uri = uri,
)

private suspend fun MusicDatabase.saveImportedPlaylistHeader(
    importData: PlaylistImportData,
    updatedAt: LocalDateTime,
): PlaylistEntity {
    val existing = playlist(importData.localPlaylistId).first()
    val entity = existing?.playlist?.copy(
        name = importData.title,
        bookmarkedAt = existing.playlist.bookmarkedAt ?: updatedAt,
        lastUpdateTime = updatedAt,
        thumbnailUrl = importData.thumbnailUrl,
        isEditable = true,
    ) ?: PlaylistEntity(
        id = importData.localPlaylistId,
        name = importData.title,
        bookmarkedAt = updatedAt,
        lastUpdateTime = updatedAt,
        thumbnailUrl = importData.thumbnailUrl,
        isEditable = true,
    )

    if (existing == null) insert(entity) else update(entity)
    return entity
}
