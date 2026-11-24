/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.motion

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The bottom card's visible height. The lyrics and queue pages grow out of it. */
internal val PlayerCardHeight = 54.dp
internal val PlayerCardCorner = 28.dp

// how the card is drawn; the page growing out of it starts from exactly the front card's look
@Immutable
internal class PlayerCardLook(
    val corner: Dp,
    val frontFill: Float,
    val frontBorder: Float,
    val backFill: Float,
    val backBorder: Float,
    val borderWidth: Dp,
)

// the classic's glassy card
internal val ClassicCardLook = PlayerCardLook(PlayerCardCorner, 0.11f, 0.20f, 0.06f, 0.10f, 1.dp)
