// LyricsSourceFooter.kt

package com.convx.music.ui.player.lyricspage

import com.convx.music.ui.player.motion.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.convx.music.R
import com.convx.music.lyrics.EmbeddedLyrics
import com.convx.music.lyrics.LyricsProviderRegistry
import com.convx.music.ui.theme.InterFontFamily
import com.convx.music.ui.utils.safeOpenUri
import com.convx.music.viewmodels.LyricsMenuViewModel

private val LabelColor = Color.White.copy(alpha = 0.55f)
private val ValueColor = Color.White.copy(alpha = 0.38f)
private val StarColor = Color(0xFFFFD60A)

private val FooterTextStyle = TextStyle(
    fontFamily = InterFontFamily,
    fontSize = 17.sp,
    letterSpacing = (-0.01).em,
    color = ValueColor,
)

private val ButtonTextStyle = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
)

/**
 * The end of the lyrics page: where these lyrics came from, a button to pick another source and,
 * when the source is open source, a button that opens its project on GitHub to star it.
 */
@Composable
internal fun LyricsSourceFooter(
    provider: String,
    onSwitchSource: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val project = remember(provider) { LyricsProviderRegistry.getProject(provider) }
    val website = remember(provider) { LyricsProviderRegistry.getWebsite(provider) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LabeledText(
                label = stringResource(R.string.pc_lyrics_source),
                value = sourceName(provider),
                onValueClick = website?.let { url -> { uriHandler.safeOpenUri(context, url) } },
            )
            if (onSwitchSource != null) {
                Spacer(modifier = Modifier.width(10.dp))
                SwitchSourceButton(onClick = onSwitchSource)
            }
        }
        if (project != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabeledText(label = project.name, value = null)
                Spacer(modifier = Modifier.width(10.dp))
                StarOnGitHubButton(onClick = { uriHandler.safeOpenUri(context, project.repoUrl) })
            }
        }
    }
}

/** The name to show for a saved provider, including the two that aren't online sources. */
@Composable
private fun sourceName(provider: String): String = when (provider) {
    EmbeddedLyrics.Provider -> stringResource(R.string.pc_lyrics_song_file)
    "UserEdited" -> stringResource(R.string.pc_lyrics_your_edit)
    else -> LyricsProviderRegistry.getDisplayName(provider)
}

@Composable
private fun LabeledText(label: String, value: String?, onValueClick: (() -> Unit)? = null) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = LabelColor)) { append(label) }
            if (value == null) return@buildAnnotatedString
            append(" ")
            // an underline tells people the source name opens its website
            if (onValueClick != null) {
                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(value) }
            } else {
                append(value)
            }
        },
        style = FooterTextStyle,
        maxLines = 1,
        modifier = if (onValueClick != null) Modifier.clickable(onClick = onValueClick) else Modifier,
    )
}

@Composable
private fun SwitchSourceButton(onClick: () -> Unit) {
    FooterButton(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        background = Color.White.copy(alpha = 0.08f),
    ) {
        FooterIcon(Icons.Rounded.SwapVert, tint = LabelColor)
        Text(text = stringResource(R.string.pc_lyrics_switch), style = ButtonTextStyle.copy(color = LabelColor))
    }
}

// A pill with a gold star, so it reads as something to tap rather than a link.
@Composable
private fun StarOnGitHubButton(onClick: () -> Unit) {
    FooterButton(
        onClick = onClick,
        shape = CircleShape,
        background = Color.White.copy(alpha = 0.12f),
    ) {
        Icon(
            painter = painterResource(R.drawable.github),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(15.dp),
        )
        Text(text = stringResource(R.string.pc_star_github), style = ButtonTextStyle.copy(color = Color.White.copy(alpha = 0.85f)))
        FooterIcon(Icons.Rounded.Star, tint = StarColor)
    }
}

/** Shrinks a little while held, so a tap feels like pressing something. */
@Composable
private fun FooterButton(
    onClick: () -> Unit,
    shape: Shape,
    background: Color,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "footerButtonScale",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        content()
    }
}

@Composable
private fun FooterIcon(icon: ImageVector, tint: Color) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
}
