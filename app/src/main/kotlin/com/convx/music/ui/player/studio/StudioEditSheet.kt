package com.convx.music.ui.player.studio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.convx.music.ui.utils.Motion

@Composable
internal fun <T : Any> StudioEditSheet(
    panel: T?,
    surface: Color,
    reduced: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = panel != null,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            fadeIn(Motion.gate(reduced, Motion.appear())) togetherWith
                fadeOut(Motion.gate(reduced, Motion.appearExit()))
        },
        label = "Studio sheet scrim",
    ) { visible ->
        if (visible) Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.20f))
                .clickable(interactionSource = null, indication = null, enabled = panel != null, onClick = onDismiss),
        )
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val panelWidth = (maxWidth * 0.53f).coerceAtMost(440.dp)
        val panelHeight = (maxHeight * 0.55f).coerceAtMost(490.dp)
        val corners = if (wide) RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp)
        else RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        AnimatedContent(
            targetState = panel,
            modifier = if (wide) Modifier.align(Alignment.CenterEnd).width(panelWidth).fillMaxHeight()
            else Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(panelHeight),
            transitionSpec = {
                val enter = fadeIn(Motion.gate(reduced, Motion.appear()))
                val exit = fadeOut(Motion.gate(reduced, Motion.appearExit()))
                val opening = initialState == null
                val closing = targetState == null
                val inMotion = when {
                    reduced || !opening -> enter
                    wide -> enter + slideInHorizontally(Motion.appear()) { it }
                    else -> enter + slideInVertically(Motion.appear()) { it }
                }
                val outMotion = when {
                    reduced || !closing -> exit
                    wide -> exit + slideOutHorizontally(Motion.appearExit()) { it }
                    else -> exit + slideOutVertically(Motion.appearExit()) { it }
                }
                inMotion.togetherWith(outMotion).using(SizeTransform(clip = false))
            },
            label = "Studio sheet",
        ) { shownPanel ->
            if (shownPanel != null) {
                val frame = Modifier.fillMaxSize().clip(corners).background(surface).safeDrawingPadding()
                if (wide) {
                    Row(frame) {
                        StudioSheetHandle(horizontal = true, onDismiss = onDismiss)
                        Box(Modifier.weight(1f).fillMaxHeight()) { content(shownPanel) }
                    }
                } else {
                    Column(frame) {
                        StudioSheetHandle(horizontal = false, onDismiss = onDismiss)
                        Box(Modifier.weight(1f).fillMaxWidth()) { content(shownPanel) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSheetHandle(horizontal: Boolean, onDismiss: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    val touchArea = if (horizontal) Modifier.width(28.dp).fillMaxHeight() else Modifier.height(28.dp).fillMaxWidth()
    val ink = if (horizontal) Modifier.size(4.dp, 34.dp) else Modifier.size(34.dp, 4.dp)
    Box(
        touchArea.pointerInput(horizontal) {
            var travel = 0f
            val threshold = 36.dp.toPx()
            val finish = { if (travel >= threshold) dismiss() }
            if (horizontal) {
                detectHorizontalDragGestures(
                    onDragStart = { travel = 0f },
                    onDragEnd = finish,
                    onHorizontalDrag = { _, amount -> travel += amount },
                )
            } else {
                detectVerticalDragGestures(
                    onDragStart = { travel = 0f },
                    onDragEnd = finish,
                    onVerticalDrag = { _, amount -> travel += amount },
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(ink.background(Color.White.copy(alpha = 0.36f), RoundedCornerShape(4.dp)))
    }
}
