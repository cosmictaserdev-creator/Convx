/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.look

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.convx.music.constants.PlayerEngineEnabledKey
import com.convx.music.ui.ios.compat.Text
import com.convx.music.utils.rememberPreference
import com.convx.music.playback.PlaybackServiceConnector
import com.convx.music.playback.PlayerConnection
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.PlayerActionRouter
import com.convx.music.ui.player.look.BuiltInLooks
import com.convx.music.ui.player.look.LocalPlayerTones
import com.convx.music.ui.player.look.PlayerCanvas
import com.convx.music.ui.player.look.rememberPlayerTones
import androidx.compose.runtime.CompositionLocalProvider
import com.convx.music.ui.theme.ConvxTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Shows the new player canvas with a sample look on the real playback session, outside the current players. */
@AndroidEntryPoint
class LookCanvasDebugActivity : ComponentActivity() {

    @Inject
    lateinit var connector: PlaybackServiceConnector

    private var connection by mutableStateOf<PlayerConnection?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        connector.bind(this, lifecycleScope) { connection = it }
        setContent {
            ConvxTheme(darkTheme = true) {
                val current = connection ?: return@ConvxTheme
                val context = remember(current) {
                    ElementContext(
                        connection = current,
                        actions = PlayerActionRouter(current) { id, _ -> Toast.makeText(this, "Opens: $id", Toast.LENGTH_SHORT).show() },
                    )
                }
                val open = remember { Animatable(0f) }
                LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessVeryLow)) }
                Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalPlayerTones provides rememberPlayerTones(current)) {
                        PlayerCanvas(BuiltInLooks.Starter, context, openProgress = { open.value })
                    }
                    var engineEnabled by rememberPreference(PlayerEngineEnabledKey, false)
                    Text(
                        text = if (engineEnabled) "New player in app: ON" else "New player in app: OFF",
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .clickable { engineEnabled = !engineEnabled }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        connector.unbind(this)
        super.onDestroy()
    }
}
