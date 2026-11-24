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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.convx.music.ui.component.AnimatedPlayPauseIcon
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.look.ActionVisuals
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.ElementRenderer
import com.convx.music.ui.player.look.color
import com.convx.music.ui.player.look.float
import com.convx.music.ui.player.look.iconFor
import com.convx.music.ui.player.look.rememberActionState
import com.convx.music.ui.player.look.string
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.element.Band
import com.convx.player.engine.layout.ResolvedNode
import com.convx.player.engine.look.actionId
import kotlin.math.min

object BackgroundElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val base = node.node.color("color", AppTheme.colorScheme.background)
        Box(Modifier.fillMaxSize().background(base)) {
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

object TrackInfoElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val metadata by context.connection.mediaMetadata.collectAsStateWithLifecycle()
        val align = when (node.node.string("align", "start")) {
            "center" -> TextAlign.Center
            "end" -> TextAlign.End
            else -> TextAlign.Start
        }
        val ink = node.node.color("color", AppTheme.colorScheme.onSurface)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Text(
                text = metadata?.title.orEmpty(),
                style = AppTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ink,
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = metadata?.artists?.joinToString { it.name }.orEmpty(),
                style = AppTheme.typography.bodyMedium,
                color = ink.copy(alpha = 0.6f),
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

object PlayPauseElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val state by rememberActionState(ActionIds.PLAY_PAUSE, context.connection)
        val side = min(node.rect.width, node.rect.height)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AnimatedPlayPauseIcon(
                isPlaying = state.active,
                tint = node.node.color("color", AppTheme.colorScheme.onSurface),
                size = (side * node.node.float("scale", 0.6f)).dp,
            )
        }
    }
}

/** A Control Center style tile: icon, a label when it is wide enough, accent fill while on. */
object ActionTileElement : ElementRenderer {
    @Composable
    override fun Render(node: ResolvedNode, context: ElementContext) {
        val actionId = node.node.actionId() ?: return
        val visual = ActionVisuals.forAction(actionId) ?: return
        val state by rememberActionState(actionId, context.connection)
        val accent = node.node.color("accent", AppTheme.colorScheme.primary)
        val fill = if (state.active) accent else node.node.color("fill", AppTheme.colorScheme.secondaryContainer)
        val ink = if (state.active) AppTheme.colorScheme.onPrimary else node.node.color("color", AppTheme.colorScheme.onSurface)
        val wide = node.rect.width >= node.rect.height * 2f
        val iconSize = (min(node.rect.width, node.rect.height) * 0.42f).dp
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
                modifier = Modifier.size(iconSize),
            )
            if (wide) {
                Box(Modifier.width(10.dp))
                Text(text = label, style = AppTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
