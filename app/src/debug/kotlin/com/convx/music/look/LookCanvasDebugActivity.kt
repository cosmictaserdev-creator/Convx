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
import com.convx.music.ui.player.look.PlayerCanvas
import com.convx.music.ui.theme.ConvxTheme
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.look.ACTION_KEY
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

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
                    PlayerCanvas(sampleLook, context, openProgress = { open.value })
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

private fun node(id: String, type: String, variant: String = "default", vararg config: Pair<String, String>) =
    LookNode(id, type, variant, buildJsonObject { config.forEach { (k, v) -> put(k, JsonPrimitive(v)) } })

private fun tile(id: String, action: String) = node(id, ElementTypes.ACTION, "tile", ACTION_KEY to action)

private fun cell(col: Int, row: Int, cols: Int, rows: Int) = Placement.Cell(CellRect(col, row, cols, rows))

private val sampleLook = PlayerLook(
    id = "debug-sample",
    name = "Debug sample",
    nodes = listOf(
        node("bg", ElementTypes.BACKGROUND, "blur"),
        node("art", ElementTypes.ARTWORK, "normal", "shape" to "rounded", "corner" to "20"),
        node("info", ElementTypes.TRACK_INFO),
        node("seek", ElementTypes.SEEK_BAR, "straight"),
        node("vseek", ElementTypes.SEEK_BAR, "straight"),
        tile("prev", ActionIds.PREVIOUS),
        node("play", ElementTypes.PLAY_PAUSE),
        tile("next", ActionIds.NEXT),
        tile("like", ActionIds.LIKE),
        tile("lyrics", ActionIds.LYRICS),
        tile("queue", ActionIds.QUEUE),
        tile("sleep", ActionIds.SLEEP_TIMER),
        tile("shuffle", ActionIds.SHUFFLE),
        tile("repeat", ActionIds.REPEAT),
    ),
    portrait = mapOf(
        "bg" to Placement.FullBleed,
        "art" to cell(0, 1, 6, 6),
        "vseek" to cell(7, 1, 1, 6),
        "info" to cell(0, 8, 6, 1),
        "like" to cell(7, 8, 1, 1),
        "seek" to cell(0, 10, 8, 1),
        "prev" to cell(1, 11, 2, 2),
        "play" to cell(3, 11, 2, 2),
        "next" to cell(5, 11, 2, 2),
        "lyrics" to cell(0, 14, 4, 1),
        "queue" to cell(4, 14, 4, 1),
        "sleep" to cell(0, 15, 4, 1),
        "shuffle" to cell(4, 15, 2, 1),
        "repeat" to cell(6, 15, 2, 1),
    ),
    landscape = mapOf(
        "bg" to Placement.FullBleed,
        "art" to cell(0, 1, 6, 6),
        "info" to cell(7, 1, 7, 1),
        "like" to cell(15, 1, 1, 1),
        "seek" to cell(7, 3, 8, 1),
        "vseek" to cell(15, 3, 1, 5),
        "prev" to cell(7, 4, 2, 2),
        "play" to cell(9, 4, 2, 2),
        "next" to cell(11, 4, 2, 2),
        "lyrics" to cell(7, 7, 2, 1),
        "queue" to cell(9, 7, 2, 1),
        "sleep" to cell(11, 7, 2, 1),
        "shuffle" to cell(13, 6, 1, 1),
        "repeat" to cell(14, 6, 1, 1),
    ),
)
