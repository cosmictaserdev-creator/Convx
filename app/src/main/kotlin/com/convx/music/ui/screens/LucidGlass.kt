/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.convx.music.ui.component.backdrop.Backdrop
import com.convx.music.ui.component.backdrop.backdrops.layerBackdrop
import com.convx.music.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.convx.music.ui.ios.foundation.IosGlassSpec
import com.convx.music.ui.ios.foundation.IosGlassStyle
import com.convx.music.ui.ios.foundation.iosGlass

/** The layer the glass cards of the current Lucid page refract. Null outside a [LucidGlassPage]. */
val LocalLucidBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * A page with a soft colour field behind it. Glass needs something to refract; on a flat black page
 * it looks like a dull grey box. Cards drawn with [lucidGlass] inside this page pick up the colour.
 */
@Composable
fun LucidGlassPage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val backdrop = rememberLayerBackdrop()
    Box(modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier.matchParentSize().layerBackdrop(backdrop).drawBehind {
                val w = size.width
                val h = size.height
                fun blob(c: Color, x: Float, y: Float, r: Float) =
                    drawCircle(
                        Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(x, y), radius = r),
                        radius = r,
                        center = Offset(x, y),
                    )
                drawRect(Color.Black)
                blob(Color(0xFF2F5BFF).copy(alpha = 0.55f), w * 0.10f, h * 0.10f, w * 0.95f)
                blob(Color(0xFF8E3DFF).copy(alpha = 0.45f), w * 0.95f, h * 0.38f, w * 0.90f)
                blob(Color(0xFFFF3D7F).copy(alpha = 0.34f), w * 0.05f, h * 0.68f, w * 0.85f)
                blob(Color(0xFF14B8A6).copy(alpha = 0.30f), w * 0.85f, h * 0.95f, w * 0.80f)
            },
        )
        CompositionLocalProvider(LocalLucidBackdrop provides backdrop) { content() }
    }
}

/** Liquid glass for a card: blurred, refracting and rimmed like the app's nav bar. */
@Composable
fun Modifier.lucidGlass(shape: Shape, tint: Color = Color.Unspecified): Modifier {
    val backdrop = LocalLucidBackdrop.current
        ?: return this.clip(shape).background(Color(0xFF1C1C1E).copy(alpha = 0.85f))
    return this.iosGlass(
        shape = shape,
        style = IosGlassStyle.Regular,
        spec = GlassCard,
        tint = tint,
        backdrop = backdrop,
        wash = Color.White.copy(alpha = 0.04f),
    )
}

private val GlassCard = IosGlassSpec(
    blurRadius = 16.dp,
    refractionHeight = 10.dp,
    refractionAmount = 18.dp,
    saturation = 1.7f,
    shadow = null,
)
