/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look.elements

import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.convx.music.R
import com.convx.music.constants.LyricsAnimationStyle
import com.convx.music.constants.LyricsAnimationStyleKey
import com.convx.music.constants.ReduceDynamicBlurKey
import com.convx.music.lyrics.wordsWithSpacing
import com.convx.music.playback.PlayerLyricsPreview
import com.convx.music.playback.currentPreviewLine
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.utils.rememberEnumPreference
import com.convx.music.utils.rememberPreference
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import kotlin.math.pow
import kotlin.math.sin

@Composable
internal fun DialCurvedLyrics(context: ElementContext, origin: Offset, unit: Float, interactive: Boolean) {
    val connection = context.connection
    val player = connection.player
    val track by connection.mediaMetadata.collectAsStateWithLifecycle()
    val lyrics by connection.lyricsPreview.collectAsStateWithLifecycle(PlayerLyricsPreview(null, emptyList()))
    val song by connection.currentSong.collectAsStateWithLifecycle(null)
    val playing by connection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val (style) = rememberEnumPreference(LyricsAnimationStyleKey, LyricsAnimationStyle.FLAMINGO)
    val (reduceMotion) = rememberPreference(ReduceDynamicBlurKey, false)
    val lines = remember(lyrics, track?.id) {
        if (lyrics.mediaId != track?.id) emptyList() else lyrics.lines.filter { !it.isBackground && it.text.isNotBlank() }
    }
    if (lines.isEmpty()) return

    var position by remember(player, track?.id) { mutableLongStateOf(player.currentPosition.coerceAtLeast(0L)) }
    val offset = song?.song?.takeIf { it.id == track?.id }?.lyricsOffset?.toLong() ?: 0L
    DisposableEffect(player, context.interactive) {
        val listener = object : Player.Listener {
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                position = newPosition.positionMs
            }
        }
        if (context.interactive) player.addListener(listener)
        onDispose { if (context.interactive) player.removeListener(listener) }
    }
    LaunchedEffect(playing, track?.id, context.interactive) {
        if (playing && context.interactive) {
            while (true) withFrameNanos { position = player.currentPosition }
        }
    }
    val index by remember(lines, offset) { derivedStateOf { currentPreviewLine(lines, position + offset) } }
    val current = lines.getOrNull(index) ?: return
    val next = lines.getOrNull(index + 1)
    val last = lines.getOrNull(index - 1)
    val words = remember(current) { current.wordsWithSpacing() }
    val app = LocalContext.current
    val face = remember(app) {
        val font = ResourcesCompat.getFont(app, R.font.dial_inter)
        if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(font, 600, false) else Typeface.create(font, Typeface.BOLD)
    }
    val paint = remember(face) { TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face } }
    val activePath = remember { Path().apply { moveTo(125.85f, 191f); cubicTo(164.41f, 124.22f, 241.58f, 89.86f, 317.01f, 105.89f) } }
    val nextPath = remember { Path().apply { moveTo(145.77f, 202.5f); cubicTo(179.35f, 144.35f, 246.55f, 114.43f, 312.23f, 128.39f) } }
    val activeLength = remember(activePath) { PathMeasure(activePath, false).length }
    val nextLength = remember(nextPath) { PathMeasure(nextPath, false).length }
    val motion = if (!context.interactive || reduceMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
        DialLyricMotion(0, 0f, 0f, false)
    } else {
        style.dialMotion()
    }
    val description = current.text

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = description }) {
            if (unit <= 0f) return@Canvas
            val time = position + offset
            val phase = ((time - current.time).toFloat() / motion.millis.coerceAtLeast(1)).coerceIn(0f, 1f)
            val t = if (motion.millis == 0) 1f else 1f - (1f - phase).pow(3)
            val canvas = drawContext.canvas.nativeCanvas
            canvas.save()
            canvas.translate(origin.x, origin.y)
            canvas.scale(unit, unit)
            if (next != null) {
                paint.textSize = 10.5f
                paint.color = 0xFF7A7A7A.toInt()
                canvas.drawCentred(next.text, nextPath, nextLength, 0f, paint)
            }
            paint.textSize = 14.5f
            if (last != null && t < 1f && motion.rise != 0f) {
                paint.color = 0xFFF3F1EC.toInt()
                paint.alpha = (105 * (1f - t)).toInt()
                canvas.drawCentred(last.text, activePath, activeLength, -t * motion.rise, paint)
            }

            val wordInk = 0xFFF3F1EC.toInt()
            paint.color = wordInk
            paint.alpha = (255 * (0.46f + t * 0.54f)).toInt()
            val baseline = (1f - t) * motion.rise
            if (motion.glow > 0f && t < 1f) paint.setShadowLayer(motion.glow, 0f, 0f, 0x99F3F1EC.toInt())
            if (motion.followWords && words.isNotEmpty() && paint.measureText(current.text) <= activeLength) {
                val width = words.sumOf { paint.measureText(it.text).toDouble() }.toFloat()
                var distance = ((activeLength - width) / 2).coerceAtLeast(0f)
                for (word in words) {
                    val length = paint.measureText(word.text)
                    val duration = (word.endTime - word.startTime).coerceAtLeast(0.001)
                    val wordProgress = ((time / 1000.0 - word.startTime) / duration).toFloat().coerceIn(0f, 1f)
                    paint.alpha = (115 + 140 * wordProgress).toInt()
                    val lift = sin(wordProgress * Math.PI).toFloat() * motion.rise * 0.35f
                    canvas.drawTextOnPath(word.text, activePath, distance, baseline - lift, paint)
                    distance += length
                }
            } else {
                canvas.drawCentred(current.text, activePath, activeLength, baseline, paint)
            }
            paint.clearShadowLayer()
            canvas.restore()
        }
        if (interactive) {
            with(LocalDensity.current) {
                Box(
                    Modifier.absoluteOffset((origin.x + 125f * unit).toDp(), (origin.y + 92f * unit).toDp())
                        .size((193f * unit).toDp(), (102f * unit).toDp())
                        .semantics { contentDescription = description }
                        .clickable { context.actions.dispatch(ActionIds.LYRICS, ActionOrigin(null)) },
                )
            }
        }
    }
}

private fun android.graphics.Canvas.drawCentred(text: String, path: Path, length: Float, y: Float, paint: TextPaint) {
    val fitted = TextUtils.ellipsize(text, paint, length, TextUtils.TruncateAt.END).toString()
    drawTextOnPath(fitted, path, ((length - paint.measureText(fitted)) / 2).coerceAtLeast(0f), y, paint)
}

private data class DialLyricMotion(val millis: Int, val rise: Float, val glow: Float, val followWords: Boolean)

/** The line and word treatments from the selected lyrics style projected onto the dial's two arcs. */
private fun LyricsAnimationStyle.dialMotion(): DialLyricMotion = when (this) {
    LyricsAnimationStyle.NONE -> DialLyricMotion(0, 0f, 0f, false)
    LyricsAnimationStyle.FADE -> DialLyricMotion(220, 0f, 0f, false)
    LyricsAnimationStyle.GLOW -> DialLyricMotion(360, 0f, 5f, true)
    LyricsAnimationStyle.SLIDE -> DialLyricMotion(280, 10f, 0f, false)
    LyricsAnimationStyle.KARAOKE -> DialLyricMotion(120, 0f, 0f, true)
    LyricsAnimationStyle.APPLE -> DialLyricMotion(360, 9f, 3f, true)
    LyricsAnimationStyle.APPLE_V2 -> DialLyricMotion(420, 13f, 4f, true)
    LyricsAnimationStyle.BITCHORD -> DialLyricMotion(405, 10f, 5f, true)
    LyricsAnimationStyle.CONVX_1 -> DialLyricMotion(335, 8f, 2f, true)
    LyricsAnimationStyle.LYRICS_V2 -> DialLyricMotion(480, 12f, 2f, true)
    LyricsAnimationStyle.METRO_LYRICS -> DialLyricMotion(250, 5f, 0f, true)
    LyricsAnimationStyle.ARCHIVE_TUNE -> DialLyricMotion(450, 13f, 3f, true)
    LyricsAnimationStyle.FISHEYE -> DialLyricMotion(350, 15f, 1.5f, true)
    LyricsAnimationStyle.FLOW -> DialLyricMotion(340, 10f, 4f, true)
    LyricsAnimationStyle.FLAMINGO -> DialLyricMotion(290, 5f, 3f, true)
}
