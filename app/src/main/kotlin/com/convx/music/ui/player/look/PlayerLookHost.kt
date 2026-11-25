/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.CompositionLocalProvider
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
fun PlayerLookHost(
    progress: () -> Float,
    onOpenScreen: (actionId: String, origin: ActionOrigin) -> Unit,
    openPage: () -> String? = { null },
    onOpenStudio: () -> Unit = {},
) {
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
            openPage = openPage,
        )
    }
    val tones = rememberPlayerTones(connection)
    // Read once, unobserved: the mini player's rects move with its own animations and must not recompose this.
    val mini = remember(look, density) { Snapshot.withoutReadObservation { currentMiniGeometry(density) } }
    CompositionLocalProvider(LocalPlayerTones provides tones) {
        // A long press on empty space opens the studio; elements keep their own taps.
        androidx.compose.foundation.layout.Box(
            androidx.compose.ui.Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onOpenStudio() }) },
        ) {
            PlayerCanvas(look = look, context = context, openProgress = progress, mini = mini)
        }
    }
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

/** The same colours the Apple-style player picks for the current background and artwork. */
@Composable
fun rememberPlayerTones(connection: com.convx.music.playback.PlayerConnection): com.convx.music.ui.player.V2Tones {
    val background by com.convx.music.utils.rememberEnumPreference(
        com.convx.music.constants.PlayerBackgroundStyleKey,
        com.convx.music.constants.PlayerBackgroundStyle.GRADIENT,
    )
    val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
    val usesGradient = background == com.convx.music.constants.PlayerBackgroundStyle.APPLE_MUSIC ||
        background == com.convx.music.constants.PlayerBackgroundStyle.GRADIENT
    val gradient by com.convx.music.ui.player.rememberNowPlayingGradient(metadata?.thumbnailUrl?.takeIf { usesGradient }, hero = false)
    return com.convx.music.ui.player.rememberV2Tones(background, gradient)
}
