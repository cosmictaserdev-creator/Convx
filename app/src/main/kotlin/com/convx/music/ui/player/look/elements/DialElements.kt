/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.convx.music.R
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.VinylCoverStyle
import com.convx.music.ui.player.fullArtworkMorphTarget
import com.convx.music.ui.player.auxiliaryArtworkMorph
import com.convx.music.ui.player.LocalPageArtworkBitmaps
import com.convx.music.ui.player.ThumbnailImage
import com.convx.music.ui.utils.resize
import com.convx.music.ui.player.look.LocalPageArtwork
import com.convx.music.ui.player.look.LookIconImage
import com.convx.music.ui.player.look.PauseIcon
import com.convx.music.ui.player.look.rememberLookIcon
import com.convx.music.ui.player.look.ActionVisuals
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.LocalCanvasOrientation
import com.convx.music.ui.player.look.LocalFlightTargets
import com.convx.music.ui.player.look.iconFor
import com.convx.music.ui.player.look.rememberActionState
import com.convx.music.ui.player.rememberCoverRotation
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.grid.Orientation
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DialBlack = Color(0xFF161616)
private val DialPaper = Color(0xFFF3F1EC)
private val DialAccent = Color(0xFFFF3B0B)
private val DialMuted = Color(0xFF8E8E8E)
private val DialMono = FontFamily(Font(R.font.dial_pt_mono))
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val DialInter = FontFamily(
    Font(R.font.dial_inter, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.dial_inter, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.dial_inter, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)
private const val DiskDiameter = 560
private const val StartAngle = 110f
private const val SweepAngle = 174f

@Composable
internal fun DialSurfaceOrnament() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val designWidth = if (wide) 844f else 390f
        val designHeight = if (wide) 390f else 844f
        val scale = minOf(maxWidth.value / designWidth, maxHeight.value / designHeight)
        val left = (maxWidth - (designWidth * scale).dp) / 2
        val top = (maxHeight - (designHeight * scale).dp) / 2
        val railX = if (wide) 423.36f else 26f
        val railY = if (wide) 115.2f else 355f
        val railScale = scale * if (wide) 0.76f else 1f
        Image(painterResource(R.drawable.dial_ember_rail), null,
            Modifier.absoluteOffset(left + (railX * scale).dp, top + (railY * scale).dp).size((22 * railScale).dp, (164 * railScale).dp))
    }
}

@Composable
internal fun DialTrackInfo(context: ElementContext, variant: String, header: String, ink: Color) {
    if (variant == "dial_header") {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            DialText(header, ink, 19, 2.5, mono = false, bold = true)
        }
        return
    }
    val index by context.connection.currentWindowIndex.collectAsStateWithLifecycle()
    if (variant == "dial_channel") {
        DialTag("A·%02d".format((index + 1).coerceAtLeast(1)), ink)
        return
    }

    val track by context.connection.mediaMetadata.collectAsStateWithLifecycle()
    val queue by context.connection.queueWindows.collectAsStateWithLifecycle()
    val title = track?.title.orEmpty()
    val credits = listOfNotNull(
        track?.artists?.joinToString { it.name }?.takeIf { it.isNotBlank() },
        track?.album?.title?.takeIf { it.isNotBlank() },
    ).joinToString(" — ").uppercase()
    Box(Modifier.fillMaxSize()) {
        if (queue.isNotEmpty()) {
            DialText("TRACK %02d / %02d".format(index + 1, queue.size), ink, 17, 0.5, mono = false, bold = true,
                modifier = Modifier.absoluteOffset(2.dp, 2.dp))
        }
        DialTitle(title, Modifier.absoluteOffset(3.dp, 16.dp), Color(0x4D8A2810))
        DialTitle(title, Modifier.absoluteOffset(y = 14.dp), ink)
        DialText(credits, ink, 12, 1.2, modifier = Modifier.absoluteOffset(2.dp, 89.dp))
    }
}

@Composable
private fun DialTitle(title: String, modifier: Modifier, color: Color) {
    Text(title, modifier, color = color, fontFamily = DialInter, fontSize = 60.sp, fontWeight = FontWeight.ExtraBold,
        maxLines = 1, overflow = TextOverflow.Ellipsis, letterSpacing = (-2.5).sp)
}

@Composable
private fun DialTag(label: String, ink: Color, outlined: Boolean = false) {
    val shape = RoundedCornerShape(if (outlined) 5.dp else 3.dp)
    Box(
        Modifier.fillMaxSize().clip(shape)
            .background(if (outlined) Color.Transparent else Color(0xFFDE360D))
            .border(if (outlined) 2.5.dp else 1.dp, ink.copy(alpha = if (outlined) 1f else 0.35f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (outlined) {
            Box(Modifier.fillMaxSize(0.90f).border(1.2.dp, ink, RoundedCornerShape(3.dp)))
        }
        DialText(label, ink, 13, if (outlined) 1.5 else 1.0, bold = true)
    }
}

@Composable
internal fun DialAction(action: String, context: ElementContext, label: String?, outlined: Boolean, ink: Color) {
    val visual = ActionVisuals.forAction(action) ?: return
    val state by rememberActionState(action, context.connection)
    if (label != null) {
        DialTag(label, ink, outlined)
        return
    }
    val asset = when (action) {
        ActionIds.LIKE -> R.drawable.dial_ember_like
        ActionIds.QUEUE -> R.drawable.dial_ember_queue
        ActionIds.LYRICS -> R.drawable.dial_ember_lyrics
        ActionIds.MENU -> R.drawable.dial_ember_options
        else -> null
    }
    val description = stringResource(visual.label)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (asset != null) {
            Image(painterResource(asset), description, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            if (state.active && action == ActionIds.LIKE) {
                Image(painterResource(visual.iconFor(action, state)), null, Modifier.size(11.dp),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(DialAccent))
            }
        } else {
            Box(Modifier.fillMaxSize().background(ink, CircleShape), contentAlignment = Alignment.Center) {
                Image(painterResource(visual.iconFor(action, state)), description, Modifier.fillMaxSize(0.44f),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(DialAccent))
            }
        }
    }
}

@Composable
internal fun DialRecordCover(context: ElementContext) {
    val media by context.connection.mediaMetadata.collectAsStateWithLifecycle()
    val playing by context.connection.isPlaying.collectAsStateWithLifecycle()
    val rotation = rememberCoverRotation(VinylCoverStyle, playing && context.interactive)
    val canRegister = LocalFlightTargets.current && context.interactive
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth, maxHeight)
        val photoDiameter = diameter * 0.84f
        val radius = with(LocalDensity.current) { (photoDiameter / 2).toPx() }
        Image(painterResource(R.drawable.dial_ember_record_base), null, Modifier.size(diameter))
        val photo = (if (LocalPageArtwork.current) Modifier.auxiliaryArtworkMorph() else Modifier)
            .size(photoDiameter)
            .then(if (canRegister) Modifier.fullArtworkMorphTarget(radius, fadeEndpoints = true, videoPoster = false) else Modifier)
            .clip(CircleShape)
            .graphicsLayer { rotationZ = rotation.value }
        val bitmaps = LocalPageArtworkBitmaps.current
        if (bitmaps != null && LocalPageArtwork.current) {
            ThumbnailImage(media?.thumbnailUrl?.resize(1200, 1200), true, photo, contentKey = media?.id, bitmapStore = bitmaps)
        } else {
            AsyncImage(
                model = media?.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.thumbnail_fallback),
                error = painterResource(R.drawable.thumbnail_fallback), modifier = photo,
            )
        }
        Image(painterResource(R.drawable.dial_ember_record_overlay), null, Modifier.size(diameter))
    }
}

@Composable
internal fun DialTransport(context: ElementContext, id: String) {
    val playing by context.connection.isPlaying.collectAsStateWithLifecycle()
    val wide = LocalCanvasOrientation.current == Orientation.Landscape
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Image(painterResource(if (wide) R.drawable.dial_ember_wide_transport else R.drawable.dial_ember_transport), null,
            Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        val metrics = if (wide) WideTransport else PhoneTransport
        DialTransportTarget(context, id, ActionIds.PREVIOUS, stringResource(R.string.previous), metrics.previous, metrics)
        DialTransportTarget(context, id, ActionIds.NEXT, stringResource(R.string.next), metrics.next, metrics)
        DialTransportTarget(context, id, ActionIds.PLAY_PAUSE,
            stringResource(if (playing) R.string.pause else R.string.play), metrics.play, metrics) {
            if (!LookIconImage(if (playing) PauseIcon else ActionIds.PLAY_PAUSE, null, Modifier.fillMaxSize(0.56f))) {
                Image(painterResource(if (playing) R.drawable.dial_ember_pause else R.drawable.dial_ember_play), null,
                    Modifier.fillMaxSize(0.37f))
            }
        }
    }
}

private class DialTransportMetrics(val width: Float, val height: Float, val previous: Rect, val play: Rect, val next: Rect)

private val PhoneTransport = DialTransportMetrics(212f, 86f, Rect(2f, 23f, 51f, 73f), Rect(61f, 2f, 143f, 84f), Rect(160f, 23f, 210f, 73f))
private val WideTransport = DialTransportMetrics(236f, 120f, Rect(2f, 62f, 47f, 108f), Rect(57f, 42f, 133f, 118f), Rect(150f, 62f, 195f, 108f))

@Composable
private fun BoxWithConstraintsScope.DialTransportTarget(
    context: ElementContext, id: String, action: String, label: String,
    bounds: Rect, metrics: DialTransportMetrics, content: @Composable () -> Unit = {},
) {
    Box(
        Modifier.absoluteOffset(maxWidth * (bounds.left / metrics.width), maxHeight * (bounds.top / metrics.height))
            .size(maxWidth * (bounds.width / metrics.width), maxHeight * (bounds.height / metrics.height)).clip(CircleShape)
            .semantics { contentDescription = label }
            .clickable(enabled = context.interactive, onClick = { context.actions.dispatch(action, ActionOrigin(id)) }),
        contentAlignment = Alignment.Center,
    ) {
        val image = if (action == ActionIds.PREVIOUS || action == ActionIds.NEXT) rememberLookIcon(action) else null
        if (image == null) {
            content()
        } else {
            Box(Modifier.fillMaxSize(0.66f).background(Color(0xFFFFB286), CircleShape), contentAlignment = Alignment.Center) {
                Image(image, null, Modifier.fillMaxSize(0.80f), contentScale = ContentScale.Fit)
            }
        }
    }
}

@Composable
internal fun DialSeek(
    context: ElementContext,
    currentValue: () -> Float,
    accent: Color,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val latestSeek by rememberUpdatedState(onSeek)
    val latestFraction by rememberUpdatedState(currentValue)
    val progress by remember { derivedStateOf { (drag ?: latestFraction()).coerceIn(0f, 1f) } }
    val track by context.connection.mediaMetadata.collectAsStateWithLifecycle()
    val fallbackDuration = (track?.duration ?: 0).coerceAtLeast(0) * 1000L
    val active = enabled && context.interactive
    val label = stringResource(R.string.seek_bar_description)
    val face = ImageBitmap.imageResource(R.drawable.dial_ember_disc_face)
    val ticks = ImageBitmap.imageResource(R.drawable.dial_ember_disc_ticks)
    val texture = ImageBitmap.imageResource(R.drawable.dial_disk_texture)
    val circle = remember { Path() }
    val sweep = remember { Path() }
    val wide = LocalCanvasOrientation.current == Orientation.Landscape

    BoxWithConstraints(
        Modifier.fillMaxSize().semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            if (active) setProgress { latestSeek(it); true }
        },
    ) {
        val diameter = if (wide) maxHeight * (425.6f / 351f) else maxHeight
        val scale = diameter / DiskDiameter
        val top = 0.dp
        val left = 0.dp
        val px = with(LocalDensity.current) { diameter.toPx() }
        val origin = with(LocalDensity.current) { Offset(left.toPx(), top.toPx()) }
        val center = origin + Offset(px / 2, px / 2)
        Canvas(
            Modifier.fillMaxSize().then(
                if (active) Modifier
                    .pointerInput(center) {
                        detectTapGestures { point -> angleProgress(point, center)?.let(latestSeek) }
                    }
                    .pointerInput(center) {
                        detectDragGestures(
                            onDragStart = { drag = angleProgress(it, center) },
                            onDragEnd = { drag?.let(latestSeek); drag = null },
                            onDragCancel = { drag = null },
                            onDrag = { change, _ ->
                                change.consume()
                                angleProgress(change.position, center)?.let { drag = it }
                            },
                        )
                    } else Modifier,
            ),
        ) {
            val radius = px / 2f
            val bounds = Rect(origin, Size(px, px))
            val imageSize = IntSize(px.roundToInt().coerceAtLeast(1), px.roundToInt().coerceAtLeast(1))
            val imageOrigin = androidx.compose.ui.unit.IntOffset(origin.x.roundToInt(), origin.y.roundToInt())
            val t = progress
            val unit = px / DiskDiameter
            drawCircle(DialBlack, radius, center)
            circle.reset()
            circle.addOval(bounds)
            clipPath(circle) { drawImage(texture, dstOffset = imageOrigin, dstSize = imageSize, alpha = 0.17f) }
            drawImage(face, dstOffset = imageOrigin, dstSize = imageSize)
            if (t > 0f) {
                sweep.reset()
                sweep.moveTo(center.x, center.y)
                sweep.arcTo(bounds, 270f, t * 360f, false)
                sweep.close()
                clipPath(sweep) { drawImage(ticks, dstOffset = imageOrigin, dstSize = imageSize) }
            }
            val arcRadius = 138f * unit
            val degrees = t * SweepAngle
            drawArc(accent, StartAngle, degrees, false, center - Offset(arcRadius, arcRadius), Size(arcRadius * 2, arcRadius * 2),
                style = Stroke(6f * unit, cap = StrokeCap.Round))
            val knob = pointOnDial(center, arcRadius, StartAngle + degrees)
            drawCircle(DialBlack, 11f * unit, knob)
            drawCircle(accent, 9f * unit, knob)
        }

        val elapsed by remember(track?.id, fallbackDuration) {
            derivedStateOf { ((context.connection.player.duration.takeIf { it > 0 } ?: fallbackDuration) * progress / 1000).toLong() }
        }
        val length = (context.connection.player.duration.takeIf { it > 0 } ?: fallbackDuration) / 1000
        DialReadout(scale, elapsed, length)
        DialCurvedLyrics(context, origin, px / DiskDiameter, active)
    }
}

@Composable
private fun DialReadout(unit: Dp, elapsed: Long, length: Long) {
    fun location(x: Int, y: Int) = Modifier.absoluteOffset(unit * x, unit * y)
    val scale = unit.value

    DialText(stringResource(R.string.dial_elapsed).uppercase(), DialMuted, 12, 1.2, mono = false, bold = true,
        modifier = location(211, 230), scale = scale)
    DialText(dialTime(elapsed, pad = true), DialPaper, 44, -1.0, modifier = location(178, 258), scale = scale)
    Box(location(199, 318).size(unit * 86, unit * 26).background(DialAccent, RoundedCornerShape(50)),
        contentAlignment = Alignment.Center) {
        DialText("-" + dialTime((length - elapsed).coerceAtLeast(0), pad = true), DialBlack, 14, scale = scale)
    }
    DialText(stringResource(R.string.dial_roll_to_seek), Color(0xFF6E6E6E), 9, 1.0, modifier = location(191, 350), scale = scale)
    if (LocalCanvasOrientation.current == Orientation.Portrait) {
        DialText("0:00", Color(0xFF7A7A7A), 10, modifier = location(224, 425), scale = scale)
    }
    DialText(dialTime(length), DialPaper, 22, mono = false, bold = true, modifier = location(30, 266), scale = scale)
    DialText(stringResource(R.string.dial_total).uppercase(), DialMuted, 10, 1.0, modifier = location(30, 298), scale = scale)
}

private fun pointOnDial(center: Offset, radius: Float, angle: Float): Offset {
    val radians = angle * PI / 180.0
    return center + Offset(cos(radians).toFloat() * radius, sin(radians).toFloat() * radius)
}

private fun angleProgress(point: Offset, center: Offset): Float? {
    val delta = point - center
    if (delta.getDistance() < 1f) return null
    val angle = (atan2(delta.y, delta.x) * 180f / PI.toFloat() - StartAngle + 720f) % 360f
    return if (angle > (360f + SweepAngle) / 2f) 0f else (angle / SweepAngle).coerceIn(0f, 1f)
}

private fun dialTime(seconds: Long, pad: Boolean = false): String {
    val minutes = seconds / 60
    val first = if (pad) minutes.toString().padStart(2, '0') else minutes.toString()
    return "$first:${(seconds % 60).toString().padStart(2, '0')}"
}

@Composable
private fun DialText(
    label: String, color: Color, size: Int, tracking: Double = 0.0, mono: Boolean = true, bold: Boolean = false,
    modifier: Modifier = Modifier, scale: Float = 1f,
) {
    Text(label, modifier, color = color, fontFamily = if (mono) DialMono else DialInter, fontSize = (size * scale).sp,
        fontWeight = if (bold) if (mono) FontWeight.Bold else FontWeight.SemiBold else FontWeight.Normal,
        letterSpacing = (tracking * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
