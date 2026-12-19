/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prxjs.lucid.ui.ios.compat.Text
import com.prxjs.lucid.ui.ios.foundation.IosTheme
import com.prxjs.lucid.ui.screens.library.apple.SfStyle

/**
 * Apple Music's search scope pills (Top Results · Songs · Albums · …): one row, the same
 * on the catalogue and the library results. 32dp capsules, 14dp in; unselected a grey
 * fill with the label colour, selected the accent with white. No checkmark — the fill
 * alone says which one is on.
 */
@Composable
fun <T> AppleScopePills(
    pills: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = IosTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        pills.forEach { (value, label) ->
            val on = value == selected
            // Liquid glass: a pastel body, a bright top edge and a gloss band; the selected pill is
            // pastel gold with a soft glow. No dark fills, no hard shadows.
            val body = if (on) {
                Brush.verticalGradient(listOf(Color(0xFFFBE9B7), Color(0xFFEBC77E)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFFE9E3FF).copy(alpha = 0.26f), Color(0xFFFFE9F2).copy(alpha = 0.12f)))
            }
            val gloss = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (on) 0.55f else 0.28f),
                0.5f to Color.White.copy(alpha = 0.05f),
                1f to Color.Transparent,
            )
            val rim = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (on) 0.9f else 0.5f), Color.White.copy(alpha = 0.08f)),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(32.dp)
                    .then(
                        if (on) Modifier.shadow(10.dp, CircleShape, ambientColor = Color(0xFFFFD27A), spotColor = Color(0xFFFFD27A))
                        else Modifier
                    )
                    .clip(CircleShape)
                    .background(body)
                    .background(gloss)
                    .border(0.75.dp, rim, CircleShape)
                    .clickable(interactionSource = null, indication = null) { onSelect(value) }
                    .padding(horizontal = 14.dp),
            ) {
                Text(
                    text = label,
                    style = SfStyle(15.sp, 20.sp, if (on) FontWeight.SemiBold else FontWeight.Medium, (-0.23).sp),
                    color = if (on) Color(0xFF3A2C12) else colors.label,
                    maxLines = 1,
                )
            }
        }
    }
}
