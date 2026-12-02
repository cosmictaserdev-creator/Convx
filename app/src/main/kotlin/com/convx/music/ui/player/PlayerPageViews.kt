/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.convx.music.R
import com.convx.music.constants.AiProviderKey
import com.convx.music.constants.DeeplApiKey
import com.convx.music.constants.OpenRouterApiKey
import com.convx.music.constants.PlayerBackgroundStyle
import com.convx.music.lyrics.LyricsTranslationHelper
import com.convx.music.ui.component.BottomSheetState
import com.convx.music.ui.component.Lyrics
import com.convx.music.ui.component.expandedAnchor
import com.convx.music.ui.component.rememberBottomSheetState
import com.convx.music.ui.component.SymbolIcon
import com.convx.music.ui.component.sf
import com.convx.music.utils.rememberPreference
import dev.chrisbanes.haze.HazeState

@Composable
internal fun PlayerLyricsPage(
    position: () -> Long?,
    introKey: Int = 1,
    hazeState: HazeState? = null,
    edgeBlurBottom: Boolean = true,
    edgeBlurTopHeight: Dp = 112.dp,
    contentTopInset: Dp = 0.dp,
) {
    val provider by rememberPreference(AiProviderKey, "OpenRouter")
    val openRouterKey by rememberPreference(OpenRouterApiKey, "")
    val deeplKey by rememberPreference(DeeplApiKey, "")
    val hasTranslationKey = if (provider == "DeepL") deeplKey.isNotBlank() else openRouterKey.isNotBlank()

    Box(Modifier.fillMaxSize()) {
        Lyrics(
            sliderPositionProvider = position,
            showLyrics = true,
            introKey = introKey,
            hazeState = hazeState,
            edgeBlurBottom = edgeBlurBottom,
            edgeBlurTopHeight = edgeBlurTopHeight,
            contentTopInset = contentTopInset,
            modifier = Modifier.fillMaxSize(),
        )
        if (hasTranslationKey) {
            val translationsOn by LyricsTranslationHelper.hasActiveTranslations.collectAsStateWithLifecycle()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 32.dp, bottom = 12.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (translationsOn) 0.6f else 0.32f))
                    .clickable {
                        if (translationsOn) LyricsTranslationHelper.triggerClearTranslations()
                        else LyricsTranslationHelper.triggerManualTranslation()
                    },
            ) {
                SymbolIcon(
                    symbol = sf("character.bubble"),
                    contentDescription = stringResource(R.string.ai_lyrics_translation),
                    size = 18.dp,
                    tint = Color(0xFFF5F5F5),
                )
            }
        }
    }
}

@Composable
internal fun PlayerQueuePage(
    playerState: BottomSheetState,
    navController: NavController,
    playerBackground: PlayerBackgroundStyle,
    foreground: Color,
    modifier: Modifier = Modifier,
    onBackground: Color = foreground,
    textButton: Color = foreground,
    iconButton: Color = foreground,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val queueState = rememberBottomSheetState(
            dismissedBound = 0.dp,
            expandedBound = maxHeight,
            initialAnchor = expandedAnchor,
            animateOnMount = false,
        )
        Queue(
            state = queueState,
            playerBottomSheetState = playerState,
            navController = navController,
            background = Color.Transparent,
            onBackgroundColor = onBackground,
            TextBackgroundColor = foreground,
            textButtonColor = textButton,
            iconButtonColor = iconButton,
            pureBlack = false,
            showInlineLyrics = false,
            playerBackground = playerBackground,
            showHeaderRow = false,
            sheetDraggable = false,
            handleBack = false,
            applyTopSystemInset = false,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
