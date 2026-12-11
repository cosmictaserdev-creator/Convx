/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.lifecycleScope
import com.convx.music.constants.AppLanguageKey
import com.convx.music.constants.DisableScreenshotKey
import com.convx.music.constants.HideStatusBarKey
import com.convx.music.constants.SYSTEM_DEFAULT
import com.convx.music.constants.StopMusicOnTaskClearKey
import com.convx.music.db.MusicDatabase
import com.convx.music.di.ValueProvider
import com.convx.music.history.ListenHistoryRepository
import com.convx.music.history.ListenHistorySettingsRepository
import com.convx.music.library.ObservePlaylists
import com.convx.music.playback.DownloadUtil
import com.convx.music.playback.MusicService
import com.convx.music.playback.PlaybackServiceConnector
import com.convx.music.playback.PlayerConnection
import com.convx.music.utils.SyncUtils
import com.convx.music.utils.dataStore
import com.convx.music.utils.get
import com.convx.music.utils.setAppLocale
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private var hideStatusBar = false

    /** Hides the status bar when the setting is on; a swipe from the top edge still reveals it briefly. */
    private fun applyStatusBarVisibility() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (hideStatusBar) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Dialogs and the keyboard bring the bars back; put them away again when the window regains focus.
        if (hasFocus) applyStatusBarVisibility()
    }

    companion object {
        const val EXTRA_PLAY_INTRO = "com.convx.music.extra.PLAY_INTRO"
        internal const val ACTION_SEARCH = "com.convx.music.action.SEARCH"
        internal const val ACTION_LIBRARY = "com.convx.music.action.LIBRARY"
    }

    private val database: MusicDatabase by inject()
    private val downloadUtil: DownloadUtil by inject()
    private val syncUtils: SyncUtils by inject()
    private val listenHistoryRepository: ListenHistoryRepository by inject()
    private val listenHistorySettingsRepository: ListenHistorySettingsRepository by inject()
    private val observePlaylists: ObservePlaylists by inject()
    private val listenTogetherManager: com.convx.music.listentogether.ListenTogetherManager by inject()
    private val partyManager: com.convx.music.jam.JamManager by inject()
    private val playbackServiceConnector: PlaybackServiceConnector by inject()

    private var pendingIntent: Intent? = null

    private var playerConnection by mutableStateOf<PlayerConnection?>(null)
    private var activityStarted = false
    private var pendingPlaybackBind: Runnable? = null

    override fun onStart() {
        super.onStart()
        activityStarted = true
        if (MusicService.isRunning) {
            bindPlaybackService()
        } else {
            val bind = Runnable {
                pendingPlaybackBind = null
                if (activityStarted) bindPlaybackService()
            }
            pendingPlaybackBind = bind
            window.decorView.postDelayed(bind, 32L)
        }
    }

    override fun onStop() {
        activityStarted = false
        pendingPlaybackBind?.let(window.decorView::removeCallbacks)
        pendingPlaybackBind = null
        playbackServiceConnector.unbind(this)
        super.onStop()
    }

    private fun bindPlaybackService() {
        // The service promotes itself when bound, so bind only while this activity is visible.
        playbackServiceConnector.bind(this, lifecycleScope) { connection ->
            playerConnection = connection
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Handle back navigation here; swiping the task away is handled by the service.
        if (dataStore.get(StopMusicOnTaskClearKey, false) &&
            playerConnection?.isPlaying?.value == true &&
            isFinishing
        ) {
            // onStop already unbound the connection; only stop the service here.
            stopService(Intent(this, MusicService::class.java))
            playerConnection = null
        }
    }

    internal fun takePendingIntent(): Intent? {
        val current = pendingIntent
        pendingIntent = null
        return current
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Retain the intent until Compose's listener is ready to handle it.
        pendingIntent = intent
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            com.convx.music.ui.component.MenuAnchor.lastDown =
                androidx.compose.ui.geometry.Offset(ev.x, ev.y)
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val locale = dataStore[AppLanguageKey]
                ?.takeUnless { it == SYSTEM_DEFAULT }
                ?.let { Locale.forLanguageTag(it) }
                ?: Locale.getDefault()
            setAppLocale(this, locale)
        }

        lifecycleScope.launch {
            dataStore.data
                .map { it[HideStatusBarKey] ?: false }
                .distinctUntilChanged()
                .collect {
                    hideStatusBar = it
                    applyStatusBarVisibility()
                }
        }
        lifecycleScope.launch {
            dataStore.data
                .map { it[DisableScreenshotKey] ?: false }
                .distinctUntilChanged()
                .collectLatest {
                    if (it) {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE,
                        )
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
        }

        // Cold launch from the launcher only (WelcomeActivity hands off with this extra);
        // notification/deep-link opens go straight to the app.
        val playIntro = savedInstanceState == null && intent.getBooleanExtra(EXTRA_PLAY_INTRO, false)
        setContent {
            var showIntro by rememberSaveable { mutableStateOf(playIntro) }
            Box(Modifier.fillMaxSize()) {
                AppRootContent(
                    activity = this@MainActivity,
                    intentRouter = deepLinkRouter,
                    playerConnection = playerConnection,
                    database = ValueProvider { database },
                    downloadUtil = ValueProvider { downloadUtil },
                    syncUtils = ValueProvider { syncUtils },
                    listenHistoryRepository = ValueProvider { listenHistoryRepository },
                    listenHistorySettingsRepository = ValueProvider { listenHistorySettingsRepository },
                    observePlaylists = observePlaylists,
                )
                if (showIntro) com.convx.music.ui.component.LucidIntro(onFinished = { showIntro = false })
                if (!showIntro) com.convx.music.ui.component.LucidWelcome()
                com.convx.music.ui.player.DiscModeHost(playerConnection)
            }
        }
        window.decorView.doOnPreDraw {
            // A frame-clock callback runs before drawing. Post first, then wait for
            // the queue to become idle so optional startup never competes for that frame.
            window.decorView.post {
                android.os.Looper.myQueue().addIdleHandler {
                    (application as App).initializeAfterFirstDraw()
                    false
                }
            }
        }
    }

    internal val deepLinkRouter by lazy {
        AppIntentRouter(
            this,
            { playerConnection },
            ValueProvider { listenTogetherManager },
            ValueProvider { partyManager },
        )
    }
}
