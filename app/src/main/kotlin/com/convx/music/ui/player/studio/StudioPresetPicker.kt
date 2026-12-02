/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.convx.music.ui.utils.Motion
import com.convx.player.engine.look.PlayerPreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The expanded sheet and its selector share one continuous card position. */
@Stable
internal class StudioPickerPosition {
    var page by mutableFloatStateOf(0f)
    var liveIndex by mutableIntStateOf(0)
    var handoff by mutableFloatStateOf(0f)
}


private val CardCorner = 34.dp
private val CardGap = 18.dp
internal val StudioCardSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 210f)

private fun cardScale(width: Float, height: Float) = if (width > height) 0.54f else 0.72f

internal fun GraphicsLayerScope.studioCardTransform(distance: Float, amount: Float) {
    val progress = amount.coerceIn(0f, 1f)
    val scale = 1f + (cardScale(size.width, size.height) - 1f) * progress
    val center = if (size.width > size.height) 0.485f else 0.465f
    scaleX = scale
    scaleY = scale
    translationX = distance * (size.width * scale + CardGap.toPx())
    translationY = size.height * (center - 0.5f) * progress
    alpha = 1f - (abs(distance) * 0.26f).coerceAtMost(1f) * progress
    shape = if (progress > 0f) RoundedCornerShape(CardCorner * progress / scale)
        else androidx.compose.ui.graphics.RectangleShape
    clip = progress > 0f
}

@Composable
internal fun StudioPresetPicker(
    presets: List<PlayerPreset>,
    position: StudioPickerPosition,
    transition: () -> Float,
    liveSheet: Boolean,
    reducedMotion: Boolean,
    enabled: Boolean,
    onPick: (PlayerPreset) -> Unit,
    preview: @Composable (PlayerPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (presets.isEmpty()) return
    val scope = rememberCoroutineScope()
    val focus by remember(position, presets) { derivedStateOf { position.page.roundToInt().coerceIn(0, presets.lastIndex) } }
    val animation = remember { mutableStateOf<Job?>(null) }
    var stridePx by remember { mutableFloatStateOf(1f) }
    val gapPx = with(LocalDensity.current) { CardGap.toPx() }

    fun settle(target: Int, velocity: Float = 0f) {
        animation.value?.cancel()
        animation.value = scope.launch {
            animate(position.page, target.toFloat(), velocity, Motion.gate(reducedMotion, StudioCardSpring)) { value, _ ->
                position.page = value
            }
            animation.value = null
        }
    }

    val drag = rememberDraggableState { delta ->
        val pageDelta = -delta / stridePx
        val next = position.page + pageDelta
        position.page += if (next < 0f || next > presets.lastIndex) pageDelta * 0.24f else pageDelta
    }
    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { stridePx = (it.width * cardScale(it.width.toFloat(), it.height.toFloat()) + gapPx).coerceAtLeast(1f) }
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                enabled = enabled,
                startDragImmediately = animation.value != null,
                onDragStarted = {
                    animation.value?.cancel()
                    animation.value = null
                },
                onDragStopped = { pixelsPerSecond ->
                    val velocity = (-pixelsPerSecond / stridePx).coerceIn(-5f, 5f)
                    settle((position.page + velocity * 0.20f).roundToInt().coerceIn(0, presets.lastIndex), velocity)
                },
            ),
    ) {
        // Keep the immediate neighbours warm, and discard compositions well outside the viewport.
        for (index in (focus - 1).coerceAtLeast(0)..(focus + 1).coerceAtMost(presets.lastIndex)) {
            val preset = presets[index]
            key(preset.id) {
                val label = presetName(preset)
                val depth = abs(index - focus)
                val isLiveCard = liveSheet && !reducedMotion && index == position.liveIndex
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex((4 - depth).toFloat())
                        .graphicsLayer {
                            val t = transition().coerceIn(0f, 1f)
                            val distance = (index - position.page) * if (isLiveCard) t else 1f
                            val delay = (abs(distance) * 0.09f).coerceAtMost(0.22f)
                            val previewEntry = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
                            studioCardTransform(distance, if (reducedMotion) 1f else if (isLiveCard) t else previewEntry)
                            alpha *= if (isLiveCard) position.handoff else previewEntry
                        }
                        .background(Color(0xFF151519))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(CardCorner)),
                ) {
                    if (!isLiveCard || position.handoff > 0f) {
                        Box(Modifier.fillMaxSize().clearAndSetSemantics { }) { preview(preset) }
                    }
                    Box(
                        Modifier.fillMaxSize()
                            .clickable(interactionSource = null, indication = null, enabled = enabled) {
                                if (enabled) {
                                    if (focus == index) onPick(preset) else settle(index)
                                }
                            }
                            .semantics { contentDescription = label },
                    )
                }
            }
        }
    }
}
