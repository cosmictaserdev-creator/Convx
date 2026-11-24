/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.convx.music.LocalListenTogetherManager
import com.convx.music.LocalPlayerConnection
import com.convx.music.ui.player.miniPlayerContainerRect
import com.convx.music.ui.player.miniPlayerCoverRect
import com.convx.music.ui.player.miniPlayerPlayRect
import com.convx.music.ui.player.miniPlayerTitleRect
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.motion.MiniGeometry

/**
 * The active look inside the player sheet. Elements move with [progress] as the sheet is dragged,
 * coming out of the mini player's parts; [onOpenScreen] opens the same pages and sheets every look uses.
 */
@Composable
fun PlayerLookHost(progress: () -> Float, onOpenScreen: (actionId: String, origin: ActionOrigin) -> Unit) {
    val connection = LocalPlayerConnection.current ?: return
    val look = rememberActiveLook()
    val density = LocalDensity.current
    val openScreen by rememberUpdatedState(onOpenScreen)
    val canControl = LocalListenTogetherManager.current?.canControl?.collectAsStateWithLifecycle(initialValue = true)
    val canControlNow by rememberUpdatedState(canControl?.value != false)
    val context = remember(connection) {
        ElementContext(
            connection,
            PlayerActionRouter(connection, canControlPlayback = { canControlNow }) { id, origin -> openScreen(id, origin) },
        )
    }
    // Read once, unobserved: the mini player's rects move with its own animations and must not recompose this.
    val mini = remember(look, density) { Snapshot.withoutReadObservation { currentMiniGeometry(density) } }
    PlayerCanvas(look = look, context = context, openProgress = progress, mini = mini)
}

private fun currentMiniGeometry(density: Density): MiniGeometry? {
    val container = miniPlayerContainerRect?.toDp(density) ?: return null
    return MiniGeometry(
        container = container,
        cover = miniPlayerCoverRect?.toDp(density),
        title = miniPlayerTitleRect?.toDp(density),
        play = miniPlayerPlayRect?.toDp(density),
    )
}

private fun Rect.toDp(density: Density): DpRect =
    DpRect(left / density.density, top / density.density, width / density.density, height / density.density)
