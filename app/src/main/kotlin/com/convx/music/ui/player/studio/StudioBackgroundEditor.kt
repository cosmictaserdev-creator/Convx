package com.convx.music.ui.player.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.convx.music.R
import com.convx.music.constants.PlayerBackgroundStyle
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.PlayerBackdropPreview
import com.convx.music.ui.player.PlayerBackgroundChoice
import com.convx.music.ui.player.PlayerLookSpec
import com.convx.music.ui.screens.settings.backgroundLabel
import com.convx.music.ui.theme.decodeGradientStops
import com.convx.music.ui.theme.encodeGradientStops

internal fun PlayerLookSpec.withBackground(choice: PlayerBackgroundChoice) = copy(
    background = choice.style,
    staticColor = Color(choice.color),
    gradientStops = decodeGradientStops(choice.stops),
    gradientAngle = choice.angle,
)

@Composable
internal fun StudioBackgroundEditor(
    choice: PlayerBackgroundChoice,
    spec: PlayerLookSpec,
    artworkUrl: String?,
    onChange: (PlayerBackgroundChoice) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.studio_background), color = Color.White)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (style in PlayerBackgroundStyle.entries) {
                    val card = choice.copy(style = style)
                    androidx.compose.material3.FilterChip(
                        selected = choice.style == style,
                        onClick = { onChange(card) },
                        label = { Text(backgroundLabel(style)) },
                        leadingIcon = {
                            Box(Modifier.size(25.dp).clip(RoundedCornerShape(5.dp)).background(Color.DarkGray)) {
                                PlayerBackdropPreview(style, artworkUrl, false, spec.withBackground(card), Modifier.fillMaxSize(), heroArtwork = false)
                            }
                        },
                    )
                }
            }
            if (choice.style == PlayerBackgroundStyle.STATIC || choice.style == PlayerBackgroundStyle.CUSTOM_GRADIENT) {
                val gradient = choice.style == PlayerBackgroundStyle.CUSTOM_GRADIENT
                val stops = decodeGradientStops(choice.stops).ifEmpty { listOf(Color(0xFF3A1C71), Color(0xFFD76D77)) }
                var stop by remember { mutableIntStateOf(0) }
                if (gradient) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        stops.forEachIndexed { index, color ->
                            androidx.compose.material3.FilterChip(
                                selected = stop == index,
                                onClick = { stop = index },
                                label = { Text(stringResource(R.string.studio_gradient_stop, index + 1)) },
                                leadingIcon = { Box(Modifier.size(16.dp).clip(RoundedCornerShape(8.dp)).background(color)) },
                            )
                        }
                    }
                }
                val index = stop.coerceIn(stops.indices)
                val color = if (gradient) stops[index] else Color(choice.color)
                val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }
                fun setChannel(channel: Int, value: Float) {
                    val next = hsv.copyOf().also { it[channel] = value }
                    val updated = android.graphics.Color.HSVToColor(next)
                    if (gradient) {
                        onChange(choice.copy(stops = encodeGradientStops(stops.mapIndexed { i, old -> if (i == index) Color(updated) else old })))
                    } else onChange(choice.copy(color = updated))
                }
                BackgroundSlider(R.string.studio_hue, hsv[0], 0f..359.99f) { setChannel(0, it) }
                BackgroundSlider(R.string.studio_saturation, hsv[1], 0f..1f) { setChannel(1, it) }
                BackgroundSlider(R.string.studio_brightness, hsv[2], 0f..1f) { setChannel(2, it) }
                if (gradient) BackgroundSlider(R.string.studio_gradient_angle, choice.angle, 0f..360f) {
                    onChange(choice.copy(angle = it))
                }
            }
        }
        androidx.compose.material3.Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.done))
        }
    }
}

@Composable
private fun BackgroundSlider(label: Int, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(stringResource(label), color = Color.White)
    androidx.compose.material3.Slider(value.coerceIn(range), onChange, Modifier.fillMaxWidth().height(36.dp), valueRange = range)
}
