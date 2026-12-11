/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Page and card colours follow Mornye's settings pages (LGPL-3.0, github.com/mornyeapp/mornye): plain dark grey,
 * hairline row dividers and a segmented control whose pill is a glass lens.
 */

package com.convx.music.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.convx.music.ui.component.backdrop.Backdrop
import com.convx.music.ui.component.backdrop.backdrops.layerBackdrop
import com.convx.music.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.convx.music.ui.ios.foundation.IosGlassSpec
import com.convx.music.ui.ios.foundation.IosGlassStyle
import com.convx.music.ui.ios.foundation.iosGlass
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PageGrey = Color(0xFF1B1A1D)
private val CardGrey = Color(0xFF2C2B2E)
private val TrackGrey = Color(0xFF1D1C1F)
private val ThumbGrey = Color(0xFF3C3B3E)
private val Rim = Color.White.copy(alpha = 0.08f)

val LocalLucidBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Mornye's dark grey settings page. */
@Composable
fun LucidGlassPage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(PageGrey)) { content() }
}

/** Mornye's grey card with a faint rim. */
@Composable
fun Modifier.lucidGlass(shape: Shape, tint: Color = Color.Unspecified): Modifier =
    this.clip(shape).background(CardGrey).border(0.5.dp, Rim, shape)

/** A hairline under a settings row. */
fun Modifier.rowDivider(): Modifier = drawBehind {
    val y = size.height - 0.5f
    drawLine(Color.White.copy(alpha = 0.07f), Offset(16.dp.toPx(), y), Offset(size.width, y), strokeWidth = 1f)
}

private val Pill = RoundedCornerShape(50)

/**
 * Mornye's segmented control: the selected pill is a liquid-glass lens you can drag, and the labels under it
 * bend as it passes over them.
 */
@Composable
fun LucidSegmented(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().rowDivider().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, color = Color.White, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        val scope = rememberCoroutineScope()
        val backdrop = rememberLayerBackdrop()
        BoxWithConstraints(Modifier.fillMaxWidth().height(46.dp)) {
            val density = LocalDensity.current
            val n = options.size
            val segW = constraints.maxWidth / n
            val index = options.indexOf(selected).coerceAtLeast(0)
            val x = remember { Animatable(index * segW.toFloat()) }
            var dragging by remember { mutableStateOf(false) }
            LaunchedEffect(index, segW) {
                if (!dragging) x.animateTo(index * segW.toFloat(), spring(dampingRatio = 0.8f, stiffness = 420f))
            }
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).clip(Pill).background(TrackGrey).border(0.5.dp, Rim, Pill)) {
                Row(Modifier.fillMaxSize()) {
                    options.forEach { o ->
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text(
                                o, color = Color.White, fontSize = 15.sp,
                                fontWeight = if (o == selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
            Box(
                Modifier.offset { IntOffset(x.value.roundToInt(), 0) }
                    .width(with(density) { segW.toDp() }).fillMaxHeight().padding(2.dp)
                    .iosGlass(
                        shape = Pill,
                        style = IosGlassStyle.Regular,
                        spec = IosGlassSpec.Control,
                        backdrop = backdrop,
                        wash = ThumbGrey.copy(alpha = 0.78f),
                    ),
            )
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(options, segW) {
                        detectTapGestures { p -> onSelect(options[(p.x / segW).toInt().coerceIn(0, n - 1)]) }
                    }
                    .pointerInput(options, segW) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                val i = (x.value / segW).roundToInt().coerceIn(0, n - 1)
                                scope.launch { x.animateTo(i * segW.toFloat(), spring(dampingRatio = 0.8f, stiffness = 420f)) }
                                onSelect(options[i])
                            },
                            onDragCancel = { dragging = false },
                            onHorizontalDrag = { change, dx ->
                                change.consume()
                                scope.launch { x.snapTo((x.value + dx).coerceIn(0f, (n - 1) * segW.toFloat())) }
                            },
                        )
                    },
            )
        }
    }
}
