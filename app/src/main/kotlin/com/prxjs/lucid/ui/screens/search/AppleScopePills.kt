/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens.search

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prxjs.lucid.ui.ios.compat.Text
import com.prxjs.lucid.ui.ios.foundation.IosTheme
import com.prxjs.lucid.ui.screens.library.apple.SfStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * Apple Music's search scope row (Top Results · Songs · Albums · …) as one frosted glass track with a single
 * pastel-gold lens that slides between the labels. The lens springs into place, stretches along its direction
 * of travel and swells like a bubble while it is held. Tap a label to jump there, or press and hold the lens
 * and slide it. The row scrolls sideways when the labels do not fit.
 */
@Composable
fun <T> AppleScopePills(
    pills: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = IosTheme.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    var viewport by remember { mutableStateOf(0) }

    /** Left edge and width of each label, in pixels inside the track. */
    val spans = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val index = pills.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val x = remember { Animatable(0f) }
    val w = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val bubble by animateFloatAsState(
        targetValue = if (held || dragging) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 420f),
        label = "scopeBubble",
    )
    val target = spans[index]

    LaunchedEffect(index, target) {
        val t = target ?: return@LaunchedEffect
        if (dragging) return@LaunchedEffect
        if (!placed) {
            x.snapTo(t.first)
            w.snapTo(t.second)
            placed = true
        } else {
            launch { x.animateTo(t.first, spring(dampingRatio = 0.6f, stiffness = 360f)) }
            launch { w.animateTo(t.second, spring(dampingRatio = 0.75f, stiffness = 420f)) }
        }
        // Bring the chosen label into view when the row is wider than the screen.
        scroll.animateScrollTo((t.first + t.second / 2f - viewport / 2f).toInt().coerceIn(0, scroll.maxValue))
    }

    fun indexAt(px: Float): Int {
        var best = 0
        var bestDistance = Float.MAX_VALUE
        spans.forEach { (i, s) ->
            val d = abs(px - (s.first + s.second / 2f))
            if (d < bestDistance) { bestDistance = d; best = i }
        }
        return best
    }

    val trackBrush = Brush.verticalGradient(listOf(Color(0xFFE9E3FF).copy(alpha = 0.22f), Color(0xFFFFE9F2).copy(alpha = 0.10f)))
    val trackGloss = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.5f to Color.White.copy(alpha = 0.03f), 1f to Color.Transparent)
    val trackRim = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.07f)))
    val lensBody = Brush.verticalGradient(listOf(Color(0xFFFBE9B7), Color(0xFFEBC77E)))
    val lensGloss = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f), 0.5f to Color.White.copy(alpha = 0.05f), 1f to Color.Transparent)
    val lensRim = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.1f)))

    Box(modifier.fillMaxWidth().onSizeChanged { viewport = it.width }.horizontalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Box(
            Modifier.clip(CircleShape).background(trackBrush).background(trackGloss)
                .border(0.75.dp, trackRim, CircleShape).padding(3.dp),
        ) {
            // The lens sits under the labels so they stay sharp.
            if (placed) {
                Box(
                    Modifier
                        .offset { androidx.compose.ui.unit.IntOffset(x.value.toInt(), 0) }
                        .width(with(density) { w.value.toDp() })
                        .height(32.dp)
                        .graphicsLayer {
                            // Stretch along the direction of travel, swell while held; the edge it leads with grows.
                            val v = abs(x.velocity)
                            val stretch = 1f + min(v / 9000f, 0.22f)
                            scaleX = stretch * bubble
                            scaleY = (1f + (bubble - 1f) * 0.8f) / (1f + (stretch - 1f) * 0.5f)
                            transformOrigin = TransformOrigin(if (x.velocity >= 0f) 0f else 1f, 0.5f)
                        }
                        .shadow(10.dp, CircleShape, ambientColor = Color(0xFFFFD27A), spotColor = Color(0xFFFFD27A))
                        .clip(CircleShape).background(lensBody).background(lensGloss)
                        .border(0.75.dp, lensRim, CircleShape),
                )
            }
            Row {
                pills.forEachIndexed { i, (_, label) ->
                    val under = i == index
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(32.dp)
                            .onGloballyPositioned { c -> spans[i] = c.positionInParent().x to c.size.width.toFloat() }
                            .padding(horizontal = 14.dp),
                    ) {
                        Text(
                            text = label,
                            style = SfStyle(15.sp, 20.sp, if (under) FontWeight.SemiBold else FontWeight.Medium, (-0.23).sp),
                            color = if (under) Color(0xFF3A2C12) else colors.label,
                            maxLines = 1,
                        )
                    }
                }
            }
            // One layer over the labels takes the touches: a tap picks the nearest label, press-and-hold lifts the lens.
            Box(
                Modifier.matchParentSize()
                    .pointerInput(pills.size) {
                        detectTapGestures(
                            onPress = {
                                held = true
                                tryAwaitRelease()
                                held = false
                            },
                            onTap = { p -> pills.getOrNull(indexAt(p.x))?.let { onSelect(it.first) } },
                        )
                    }
                    .pointerInput(pills.size) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragging = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = {
                                dragging = false
                                val i = indexAt(x.value + w.value / 2f)
                                spans[i]?.let { s ->
                                    scope.launch { x.animateTo(s.first, spring(dampingRatio = 0.6f, stiffness = 360f)) }
                                    scope.launch { w.animateTo(s.second, spring(dampingRatio = 0.75f, stiffness = 420f)) }
                                }
                                pills.getOrNull(i)?.let { onSelect(it.first) }
                            },
                            onDragCancel = { dragging = false },
                            onDrag = { change, drag: Offset ->
                                change.consume()
                                scope.launch { x.snapTo(x.value + drag.x) }
                            },
                        )
                    },
            )
        }
    }
}
