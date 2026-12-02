package com.convx.music.ui.player.look.elements

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.convx.music.R
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.look.ActionVisuals
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.LookIconImage
import com.convx.music.ui.player.look.PauseIcon
import com.convx.music.ui.player.look.iconFor
import com.convx.music.ui.player.look.rememberActionState
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.layout.ResolvedNode

/**
 * The face uses artwork as the AGSL input. The middle stays sharp while the surrounding colors
 * gather into a soft, warm halo before falling off into the glass.
 */
@Composable
internal fun MeshArtwork(context: ElementContext) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val disc = minOf(maxWidth, maxHeight)
        Canvas(Modifier.size(disc * .81f)) {
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF37302C), Color(0xFF151515), Color(0xFF070707))),
            )
        }
        Image(
            painterResource(R.drawable.hardware_mesh_ring), null, Modifier.size(disc),
            contentScale = ContentScale.Fit,
        )
        HardwarePhoto(
            context = context,
            modifier = Modifier.size(disc * .64f),
            artworkTreatment = Modifier.meshArtworkShader(),
        )
    }
}

@Composable
private fun Modifier.meshArtworkShader(): Modifier {
    val shaderEffect = if (Build.VERSION.SDK_INT >= 33) remember {
        runCatching { RuntimeShader(MeshHaloShader) }.getOrNull()
    } else null
    if (Build.VERSION.SDK_INT >= 33 && shaderEffect != null) {
        return graphicsLayer {
            if (size.width > 0 && size.height > 0) {
                shaderEffect.setFloatUniform("resolution", size.width, size.height)
                renderEffect = RenderEffect.createRuntimeShaderEffect(shaderEffect, "artwork").asComposeRenderEffect()
            }
        }
    }
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val edge = Brush.radialGradient(
            .45f to Color.White, .76f to Color.White.copy(alpha = .63f), 1f to Color.Transparent,
        )
        onDrawWithContent {
            drawContent()
            drawRect(edge, blendMode = BlendMode.DstIn)
        }
    }
}

private const val MeshHaloShader = """
uniform shader artwork;
uniform float2 resolution;

half4 sampleArt(float2 p) {
    return artwork.eval(clamp(p, float2(0.5), resolution - 0.5));
}

half4 main(float2 p) {
    float2 n = (p - resolution * 0.5) / (resolution * 0.5);
    float r = length(n);
    float edge = smoothstep(0.30, 0.82, r);
    float2 d = resolution * (0.016 + 0.095 * edge);
    half4 sharp = sampleArt(p);
    half4 haze = (sampleArt(p+d*float2(1,0)) + sampleArt(p+d*float2(-1,0)) +
        sampleArt(p+d*float2(0,1)) + sampleArt(p+d*float2(0,-1)) +
        sampleArt(p+d*float2(0.7,0.7)) + sampleArt(p+d*float2(-0.7,0.7)) +
        sampleArt(p+d*float2(0.7,-0.7)) + sampleArt(p+d*float2(-0.7,-0.7))) * 0.125;
    half3 glow = clamp(haze.rgb * half3(1.28, 1.16, 1.03), half3(0), half3(1));
    half3 rgb = mix(sharp.rgb, glow, half(edge));
    half coverage = half(1.0-smoothstep(0.66, 1.0, r));
    return half4(rgb * coverage, coverage);
}
"""

@Composable
internal fun HardwareBackdrop(variant: String, base: Color) {
    BoxWithConstraints(Modifier.fillMaxSize().background(base), contentAlignment = Alignment.Center) {
        val wide = maxWidth > maxHeight
        val fw = if (wide) 844 else 390
        val fh = if (wide) 390 else 844
        val unit = minOf(maxWidth / fw.toFloat(), maxHeight / fh.toFloat())
        Box(Modifier.size(unit * fw, unit * fh)) {
            when (variant) {
                "hardware_groove" -> {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF3B60BB), Color(0xFF0C214D), Color(0xFF070E22)))))
                    Box(frame(unit, if (wide) 400 else 19, if (wide) 25 else 463, if (wide) 414 else 352, if (wide) 343 else 326)
                        .clip(RoundedCornerShape(43.dp)).background(Brush.linearGradient(listOf(Color(0xFF406DF2), Color(0xFF2451B6)))))
                    Box(frame(unit, if (wide) 418 else 29, if (wide) 36 else 472, if (wide) 384 else 332, if (wide) 108 else 149)
                        .clip(RoundedCornerShape(32.dp)).background(Color(0x34312070)))
                }
                "hardware_pocket" -> Box(
                    Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1E132D), Color(0xFF111017), Color.Black))),
                )
                "hardware_hifi" -> Box(
                    frame(unit, if (wide) 34 else 20, if (wide) 60 else 71, if (wide) 374 else 350, if (wide) 268 else 253)
                        .clip(RoundedCornerShape(33.dp)).background(Brush.linearGradient(listOf(Color(0xFF27594F), Color(0xFF131E21))))
                        .border(1.dp, Color(0xFF43796E), RoundedCornerShape(33.dp)),
                )
                "hardware_tape" -> {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF333038), Color(0xFF1D1B23), Color(0xFF111218)))))
                    Box(frame(unit, 16, if (wide) 38 else 105, if (wide) 385 else 358, if (wide) 309 else 310)
                        .clip(RoundedCornerShape(28.dp)).background(Color(0xFF14151C))
                        .border(1.dp, Color(0xFF4D4C56), RoundedCornerShape(28.dp)))
                }
                "hardware_cd" -> {
                    Image(
                        painterResource(R.drawable.hardware_cd_body), null,
                        frame(unit, 0, if (wide) 0 else 470, if (wide) 300 else 390, if (wide) 390 else 374),
                        contentScale = ContentScale.FillBounds,
                    )
                    if (!wide) {
                        Box(frame(unit, 74, 499, 42, 9), contentAlignment = Alignment.Center) {
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                repeat(3) { i -> Box(Modifier.size(5.dp).clip(CircleShape)
                                    .background(if (i == 0) Color(0xFFFF829A) else Color(0xFF565456))) }
                            }
                        }
                    }
                }
                "hardware_sticker" -> {
                    Image(painterResource(R.drawable.hardware_sticker_board), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = .47f)
                    Image(
                        painterResource(R.drawable.hardware_sticker_paper), null,
                        frame(unit, if (wide) 12 else 14, if (wide) 106 else 178, if (wide) 383 else 362, if (wide) 242 else 366)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Text(
                        "CONVX STUDIO", modifier = Modifier.absoluteOffset(unit * 21, unit * (if (wide) 50 else 79)),
                        color = Color(0xFFF4E6C9), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 33.sp,
                    )
                    Box(
                        Modifier.absoluteOffset(unit * (if (wide) 122 else 154), unit * (if (wide) 103 else 196))
                            .background(Color(0xFFE75F35), RoundedCornerShape(5.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(stringResource(R.string.now_playing), color = Color(0xFFFFEAD0), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                "hardware_dj-deck", "hardware_turntable" ->
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(base, Color(0xFF131315)))))
            }
        }
    }
}

private fun frame(unit: Dp, x: Int, y: Int, w: Int, h: Int) =
    Modifier.absoluteOffset(unit * x, unit * y).size(unit * w, unit * h)

internal fun hardwareTransportActions(variant: String): List<String> = when (variant) {
    "hardware_clickwheel" -> listOf(ActionIds.PREVIOUS, ActionIds.NEXT, ActionIds.PLAY_PAUSE, ActionIds.QUEUE)
    "hardware_cd" -> listOf(ActionIds.LYRICS, ActionIds.PREVIOUS, ActionIds.LIKE, ActionIds.NEXT, ActionIds.QUEUE, ActionIds.MENU)
    "hardware_sticker" -> listOf(ActionIds.LIKE, ActionIds.LYRICS, ActionIds.PLAY_PAUSE, ActionIds.QUEUE, ActionIds.MENU)
    "hardware_groove" -> listOf(ActionIds.REPEAT, ActionIds.PREVIOUS, ActionIds.PLAY_PAUSE, ActionIds.NEXT, ActionIds.LIKE)
    "hardware_cassette" -> listOf(ActionIds.PREVIOUS, ActionIds.SEEK_BACK_10, ActionIds.PLAY_PAUSE, ActionIds.SEEK_FORWARD_10, ActionIds.NEXT)
    else -> listOf(ActionIds.PREVIOUS, ActionIds.PLAY_PAUSE, ActionIds.NEXT)
}

@Composable
internal fun HardwareTransport(node: ResolvedNode, context: ElementContext, ink: Color) {
    val variant = node.node.variant
    if (variant == "hardware_clickwheel") {
        Wheel(node, context, ink)
        return
    }
    val actions = remember(variant) { hardwareTransportActions(variant) }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        actions.forEach { action ->
            val play = action == ActionIds.PLAY_PAUSE
            val molded = variant == "hardware_cassette" || variant == "hardware_deck"
            val shape = if (variant == "hardware_sticker" || play && !molded) CircleShape else RoundedCornerShape(10.dp)
            val surface = when {
                variant == "hardware_sticker" -> Color(0xFFD7C8A2)
                play && variant == "hardware_groove" -> ink
                molded -> Color(0xFF333236)
                else -> Color.Transparent
            }
            HardwareButton(
                context, node.node.id, action, if (play && variant == "hardware_groove") Color(0xFF2E55C9) else ink,
                modifier = Modifier.weight(if (play && variant == "hardware_groove") 1.3f else 1f).fillMaxHeight()
                    .clip(shape).background(surface),
                iconSize = if (play) 24.dp else if (variant == "hardware_cd") 16.dp else 20.dp,
            )
        }
    }
}

@Composable
private fun Wheel(node: ResolvedNode, context: ElementContext, ink: Color) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight)
        val shade = Brush.radialGradient(listOf(Color(0xFF33343A), Color(0xFF222025), Color(0xFF171518)))
        Box(
            Modifier.size(w).clip(CircleShape).background(shade).border(1.dp, Color(0xCC4C4852), CircleShape),
        ) {
            val key = w * .21f
            HardwareButton(context, node.node.id, ActionIds.PREVIOUS, ink, Modifier.align(Alignment.CenterStart).size(key))
            HardwareButton(context, node.node.id, ActionIds.NEXT, ink, Modifier.align(Alignment.CenterEnd).size(key))
            HardwareButton(context, node.node.id, ActionIds.QUEUE, ink, Modifier.align(Alignment.TopCenter).size(key))
            HardwareButton(
                context, node.node.id, ActionIds.PLAY_PAUSE, ink,
                Modifier.align(Alignment.Center).size(w * .39f).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF100F10), Color(0xFF252327))))
                    .border(1.dp, Color(0xFF4B4550), CircleShape),
                iconSize = 28.dp,
            )
        }
    }
}

@Composable
internal fun HardwareButton(
    context: ElementContext,
    id: String,
    action: String,
    ink: Color,
    modifier: Modifier,
    iconSize: Dp = 19.dp,
) {
    val visual = ActionVisuals.forAction(action) ?: return
    val actionState by rememberActionState(action, context.connection)
    val label = stringResource(if (action == ActionIds.PLAY_PAUSE && actionState.active) R.string.pause else visual.label)
    val slot = if (action == ActionIds.PLAY_PAUSE && actionState.active) PauseIcon else action
    Box(
        modifier.clickable(enabled = context.interactive, onClickLabel = label) {
            context.actions.dispatch(action, ActionOrigin(id))
        },
        contentAlignment = Alignment.Center,
    ) {
        val icon = Modifier.size(iconSize)
        if (!LookIconImage(slot, label, icon)) {
            Icon(painterResource(visual.iconFor(action, actionState)), label, tint = ink, modifier = icon)
        }
    }
}

@Composable
internal fun CdPlayKey(context: ElementContext, ink: Color) {
    val playing by context.connection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val label = stringResource(if (playing) R.string.pause else R.string.play)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.hardware_cd_play), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        if (!LookIconImage(if (playing) PauseIcon else ActionIds.PLAY_PAUSE, label, Modifier.size(22.dp))) {
            Icon(painterResource(if (playing) R.drawable.pause else R.drawable.play), label, tint = ink, modifier = Modifier.size(22.dp))
        }
    }
}
