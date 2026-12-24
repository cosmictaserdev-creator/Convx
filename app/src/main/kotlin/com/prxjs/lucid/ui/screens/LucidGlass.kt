/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Page and card colours follow Mornye's settings pages (LGPL-3.0, github.com/mornyeapp/mornye): plain dark grey,
 * hairline row dividers and a segmented control whose pill is a glass lens.
 */

package com.prxjs.lucid.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import com.prxjs.lucid.ui.component.hasCustomHomeBackground
import com.prxjs.lucid.ui.component.HomeImageBackground
import com.prxjs.lucid.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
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
import com.prxjs.lucid.ui.component.backdrop.Backdrop
import com.prxjs.lucid.ui.component.backdrop.backdrops.layerBackdrop
import com.prxjs.lucid.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.prxjs.lucid.ui.ios.foundation.IosGlassSpec
import com.prxjs.lucid.ui.ios.foundation.IosGlassStyle
import com.prxjs.lucid.ui.ios.foundation.iosGlass
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PageGrey = Color(0xFF000000)
private val PageGlow = Color(0xFF000000)
private val CardGrey = Color(0xFF1C1C1E)
private val TrackGrey = Color(0xFF0E0E10)
private val ThumbGrey = Color(0xFF48484A)

val LocalLucidBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** A page that shows the user's chosen home background when there is one, and [base] otherwise. */
@Composable
fun LucidBackdrop(base: Color, content: @Composable BoxScope.() -> Unit) {
    val custom = hasCustomHomeBackground()
    Box(Modifier.fillMaxSize().background(if (custom) Color.Black else base)) {
        if (custom) HomeImageBackground()
        content()
    }
}

/** Mornye's dark grey settings page, with a soft glow at the top so the glass cards have something to catch. */
@Composable
fun LucidGlassPage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(PageGrey)) {
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to PageGlow, 0.45f to PageGrey)))
        content()
    }
}

/** A frosted card: translucent fill, a top-lit gradient and a bright-to-faint rim, like iOS glass. */
@Composable
fun Modifier.lucidGlass(shape: Shape, tint: Color = Color.Unspecified): Modifier {
    val fill = CardGrey
    val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.04f)))
    val sheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent))
    return this.clip(shape).background(fill).background(sheen).border(0.75.dp, rim, shape)
}

/** A hairline under a settings row. */
fun Modifier.rowDivider(): Modifier = drawBehind {
    val y = size.height - 0.5f
    drawLine(Color.White.copy(alpha = 0.07f), Offset(16.dp.toPx(), y), Offset(size.width, y), strokeWidth = 1f)
}

/** An iOS Settings style icon: white glyph on a coloured rounded square. */
class RowIcon(val res: Int, val color: Color)

@Composable
fun LucidIconChip(icon: RowIcon) {
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(icon.color.copy(alpha = 0.95f), icon.color.copy(alpha = 0.7f)))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(icon.res), contentDescription = null,
            colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(18.dp),
        )
    }
}

private val Pill = RoundedCornerShape(50)

/**
 * Mornye's segmented control: the selected pill is a glass lens you can drag. The labels sit above the glass,
 * so they stay sharp instead of being blurred by the lens.
 */
@Composable
fun LucidSegmented(
    title: String,
    options: List<String>,
    selected: String,
    icon: RowIcon? = null,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().rowDivider().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { LucidIconChip(icon); Spacer(Modifier.width(12.dp)) }
            Text(title, color = Color.White, fontSize = 16.sp)
        }
        Spacer(Modifier.height(12.dp))
        LucidSegmentedBar(options, selected, Modifier, onSelect)
    }
}

/**
 * The segmented control on its own, used by Local Library and Listening Statistics. The glass lens bounces into
 * place, swells like a bubble while it is pressed or dragged, and settles back with a spring when it lands.
 */
@Composable
fun LucidSegmentedBar(
    options: List<String>,
    selected: String,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop()
    BoxWithConstraints(modifier.fillMaxWidth().height(44.dp)) {
        val density = LocalDensity.current
        val n = options.size
        val segW = constraints.maxWidth / n
        val index = options.indexOf(selected).coerceAtLeast(0)
        val x = remember { Animatable(index * segW.toFloat()) }
        var dragging by remember { mutableStateOf(false) }
        var pressed by remember { mutableStateOf(false) }
        val bubble by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (pressed || dragging) 1.14f else 1f,
            animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
            label = "segBubble",
        )
        LaunchedEffect(index, segW) {
            if (!dragging) x.animateTo(index * segW.toFloat(), spring(dampingRatio = 0.7f, stiffness = 380f))
        }
        // The track only: no text, so the lens has nothing to smear.
        Box(
            Modifier.fillMaxSize().layerBackdrop(backdrop).clip(Pill).background(TrackGrey)
                .border(0.5.dp, Color.White.copy(alpha = 0.08f), Pill),
        )
        val thumbShape = RoundedCornerShape(50)
        Box(
            Modifier.offset { IntOffset(x.value.roundToInt(), 0) }
                .width(with(density) { segW.toDp() }).fillMaxHeight().padding(3.dp)
                .graphicsLayer {
                    scaleX = bubble
                    scaleY = 1f + (bubble - 1f) * 0.8f
                }
                .iosGlass(
                    shape = thumbShape,
                    style = IosGlassStyle.Regular,
                    spec = IosGlassSpec.Control,
                    backdrop = backdrop,
                    wash = ThumbGrey.copy(alpha = 0.92f),
                )
                .border(
                    0.75.dp,
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.06f))),
                    thumbShape,
                ),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, o ->
                val near = kotlin.math.abs(x.value / segW - i) < 0.5f
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text(
                        o,
                        color = if (near) Color.White else Color.White.copy(alpha = 0.55f),
                        fontSize = 15.sp,
                        fontWeight = if (near) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            Modifier.fillMaxSize()
                .pointerInput(options, segW) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            tryAwaitRelease()
                            pressed = false
                        },
                        onTap = { p -> onSelect(options[(p.x / segW).toInt().coerceIn(0, n - 1)]) },
                    )
                }
                .pointerInput(options, segW) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            val i = (x.value / segW).roundToInt().coerceIn(0, n - 1)
                            scope.launch { x.animateTo(i * segW.toFloat(), spring(dampingRatio = 0.7f, stiffness = 380f)) }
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
