/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.convx.music.R
import com.convx.music.ui.component.sf
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.FadeSwapText
import com.convx.music.ui.player.LikeGlyphSwap
import com.convx.music.ui.player.V2TabGlyph
import com.convx.music.ui.player.V2Tones
import com.convx.music.ui.player.customize.AnimatedPlayerGlyph
import com.convx.music.ui.player.customize.PlayerGlyph
import com.convx.music.ui.player.customize.PlayerIconSlot
import com.convx.music.ui.player.likePop
import com.convx.music.ui.player.look.ActionVisuals
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.ElementRenderer
import com.convx.music.ui.player.look.LocalPlayerTones
import com.convx.music.ui.player.look.LookIconImage
import com.convx.music.ui.player.look.color
import com.convx.music.ui.player.look.string
import com.convx.music.ui.player.look.float
import com.convx.music.ui.player.look.iconFor
import com.convx.music.ui.player.look.iconName
import com.convx.music.ui.player.look.rememberActionState
import com.convx.music.ui.utils.flamingoChrome
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.layout.ResolvedNode
import com.convx.player.engine.look.actionId

/**
 * A background of the look's own. Looks normally leave this out: inside the player the sheet
 * already draws the background chosen in the player theme settings.
 */
object BackgroundElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val base = node.node.color("color", AppTheme.colorScheme.background)
        if (node.node.variant.startsWith("hardware_")) {
            HardwareBackdrop(node.node.variant, base)
            return
        }
        Box(Modifier.fillMaxSize().background(base)) {
            if (node.node.variant == "dial_paper") DialSurfaceOrnament()
            if (node.node.variant == "blur") {
                val metadata by context.connection.mediaMetadata.collectAsStateWithLifecycle()
                AsyncImage(
                    model = metadata?.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(node.node.float("blur", 60f).dp),
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = node.node.float("dim", 0.35f))))
            }
        }
    }
}

/** Title and artist exactly as the Apple-style player draws them: fading between songs, scrolling when too long. */
object TrackInfoElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val tones = LocalPlayerTones.current ?: return
        when (val variant = node.node.variant) {
            "dial_header", "dial_track", "dial_channel" -> {
                DialTrackInfo(context, variant, node.node.string("label", ""), tones.primary)
                return
            }
        }
        val metadata by context.connection.mediaMetadata.collectAsStateWithLifecycle()
        // A look can set the typeface, the title size and the alignment; the defaults are the Apple-style player's.
        val family = when (node.node.string("font", "")) {
            "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
            "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
            else -> null
        }
        val titleSize = node.node.float("titleSize", 17f)
        val centered = node.node.string("align", "") == "center"
        val base = AppTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.43).sp)
            .let { if (family != null) it.copy(fontFamily = family) else it }
            .let { if (centered) it.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center) else it }
        val titleStyle = if (titleSize == 17f) base else base.copy(fontSize = titleSize.sp, lineHeight = (titleSize * 1.15f).sp, letterSpacing = 0.sp)
        val titleWeight = if (node.node.string("weight", "") == "black") FontWeight.Black else FontWeight.SemiBold
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            FadeSwapText(metadata?.title ?: "", style = titleStyle, color = tones.primary, fontWeight = titleWeight)
            FadeSwapText(
                metadata?.artists?.joinToString { it.name }.orEmpty(),
                style = base,
                color = tones.artistLabel,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}

object PlayPauseElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val tones = LocalPlayerTones.current ?: return
        val state by rememberActionState(ActionIds.PLAY_PAUSE, context.connection)
        Box(Modifier.fillMaxSize().chrome(tones), contentAlignment = Alignment.Center) {
            AnimatedPlayerGlyph(
                isPlaying = state.active,
                playSlot = PlayerIconSlot.V2_PLAY,
                pauseSlot = PlayerIconSlot.V2_PAUSE,
                playFallback = R.drawable.flamingo_play,
                pauseFallback = R.drawable.flamingo_pause,
                tint = tones.primary,
                playSize = 44.dp,
                pauseSize = 44.dp,
                playDescription = "Play",
                pauseDescription = "Pause",
            )
        }
    }
}

/**
 * A control bound to any action. The "glyph" style is the Apple-style player's own button (its
 * icons, custom icon slots, like pop and tab highlight); "tile" is a Control Center style tile.
 */
object ActionTileElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val actionId = node.node.actionId() ?: return
        val tones = LocalPlayerTones.current ?: return
        if (node.node.variant == "hardware_cd_play") {
            CdPlayKey(context, tones.primary)
            return
        }
        val customIcon = node.node.variant != "dial_label" && node.node.iconName(actionId) != null
        if (customIcon) {
            val label = ActionVisuals.forAction(actionId)?.let { stringResource(it.label) }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!LookIconImage(actionId, label, Modifier.fillMaxSize(0.78f))) ActionContent(node, actionId, context, tones)
            }
        } else {
            ActionContent(node, actionId, context, tones)
        }
    }

    @Composable
    private fun ActionContent(node: ResolvedNode, actionId: String, context: ElementContext, tones: V2Tones) {
        when (node.node.variant) {
            "dial_label", "dial_button" -> DialAction(
                actionId, context, node.node.string("label", "").ifBlank { null },
                node.node.string("outline", "") == "true", tones.primary,
            )
            VARIANT_TILE -> Tile(node, actionId, context, tones)
            else -> Glyph(actionId, context, tones)
        }
    }

    const val VARIANT_GLYPH = "glyph"
    const val VARIANT_TILE = "tile"
}

@Composable
private fun Glyph(actionId: String, context: ElementContext, tones: V2Tones) {
    val bottomTint = if (tones.additiveChrome) tones.primary.copy(alpha = 0.62f) else tones.secondary
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (actionId) {
            ActionIds.LIKE -> {
                val song by context.connection.currentSong.collectAsStateWithLifecycle(null)
                val like = song?.song?.let { it.id to it.liked }
                Box(Modifier.chrome(tones)) {
                    LikeGlyphSwap(like) { isLiked, songId ->
                        PlayerGlyph(
                            slot = if (isLiked) PlayerIconSlot.V2_LIKED else PlayerIconSlot.V2_LIKE,
                            fallback = if (isLiked) R.drawable.flamingo_favorited else R.drawable.flamingo_favorite,
                            tint = tones.primary,
                            modifier = Modifier.size(28.dp).likePop(isLiked, songId),
                            contentDescription = "Like",
                        )
                    }
                }
            }
            ActionIds.MENU -> PlayerGlyph(
                slot = PlayerIconSlot.V2_MORE,
                fallback = R.drawable.flamingo_more,
                tint = tones.primary,
                modifier = Modifier.size(28.dp).chrome(tones),
                contentDescription = "Options",
            )
            ActionIds.LYRICS, ActionIds.QUEUE -> {
                val lyrics = actionId == ActionIds.LYRICS
                V2TabGlyph(active = context.openPage() == actionId, tint = bottomTint, chrome = Modifier.chrome(tones)) { m, c ->
                    PlayerGlyph(
                        slot = if (lyrics) PlayerIconSlot.V2_LYRICS else PlayerIconSlot.V2_QUEUE,
                        fallbackSymbol = sf(if (lyrics) "quote.bubble" else "list.bullet"),
                        size = 24.dp,
                        bounce = true,
                        tint = c,
                        modifier = m,
                        contentDescription = if (lyrics) "Lyrics" else "Queue",
                    )
                }
            }
            ActionIds.AUDIO_OUTPUT -> PlayerGlyph(
                slot = PlayerIconSlot.V2_VOLUME_DOWN,
                fallbackSymbol = sf("airplayaudio"),
                tint = bottomTint,
                modifier = Modifier.size(22.dp).chrome(tones),
                size = 20.dp,
                contentDescription = "Speaker",
            )
            else -> {
                val visual = ActionVisuals.forAction(actionId) ?: return@Box
                val state by rememberActionState(actionId, context.connection)
                Icon(
                    painter = painterResource(visual.iconFor(actionId, state)),
                    contentDescription = stringResource(visual.label),
                    tint = if (state.active) tones.primary else bottomTint,
                    modifier = Modifier.size(24.dp).chrome(tones),
                )
            }
        }
    }
}

@Composable
private fun Tile(node: ResolvedNode, actionId: String, context: ElementContext, tones: V2Tones) {
    val visual = ActionVisuals.forAction(actionId) ?: return
    val state by rememberActionState(actionId, context.connection)
    val fill = if (state.active) tones.primary else tones.surface
    val ink = if (state.active) Color.Black.copy(alpha = 0.82f) else tones.primary
    val wide = node.rect.width >= node.rect.height * 2f
    val label = stringResource(visual.label)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp)
            .clip(RoundedCornerShape(node.node.float("corner", 18f).dp))
            .background(fill)
            .padding(horizontal = 12.dp),
        horizontalArrangement = if (wide) Arrangement.Start else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(visual.iconFor(actionId, state)),
            contentDescription = if (wide) null else label,
            tint = ink,
            modifier = Modifier.size(22.dp),
        )
        if (wide) {
            Box(Modifier.width(10.dp))
            Text(text = label, style = AppTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The Apple-style player's additive glow on controls drawn over the artwork's colours. */
internal fun Modifier.chrome(tones: V2Tones): Modifier =
    flamingoChrome(tones.additiveChrome)
