/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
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
import com.convx.player.engine.action.ActionSink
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
    look: com.convx.player.engine.look.PlayerLook,
    classicContent: @Composable ((ActionSink) -> Unit)? = null,
) {
    val connection = LocalPlayerConnection.current ?: return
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
    if (look.layout.isClassic && classicContent != null) {
        classicContent(context.actions)
        return
    }
    val tones = rememberPlayerTones(connection)
    // Another look puts its parts elsewhere: the mini player's must not fly to the last one's.
    androidx.compose.runtime.DisposableEffect(look) {
        com.convx.music.ui.player.clearFullFlightRects()
        onDispose { com.convx.music.ui.player.clearFullFlightRects() }
    }
    // Read unobserved, afresh as each flight starts: the mini player's rects move with its own
    // animations and must not recompose this on every frame.
    val flying = com.convx.music.ui.player.PlayerMorph.active
    val mini = remember(look, density, flying) { Snapshot.withoutReadObservation { currentMiniGeometry(density) } }
    CompositionLocalProvider(LocalPlayerTones provides tones) {
        PlayerCanvas(look = look, context = context, openProgress = progress, mini = mini, registerFlightTargets = true)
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

/**
 * A still hold anywhere on the player opens the studio. Read before the elements see the touch,
 * since a tappable element takes it on the way down; once the hold fires, the release is taken
 * too, so the element under the finger doesn't also act on it.
 */
internal fun androidx.compose.ui.Modifier.holdToOpenStudio(enabled: () -> Boolean, onHold: () -> Unit) = composed {
    val current by rememberUpdatedState(onHold)
    val canOpen by rememberUpdatedState(enabled)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val slop = viewConfiguration.touchSlop
            // null when the hold outlasts the timeout without moving, lifting or adding a finger
            val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed || event.changes.size > 1) break
                    if ((change.position - down.position).getDistance() > slop) break
                }
                true
            }
            val held = ended == null
            if (!held || !canOpen()) return@awaitEachGesture
            current()
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
                if (event.changes.none { it.pressed }) break
            }
        }
    }
}

