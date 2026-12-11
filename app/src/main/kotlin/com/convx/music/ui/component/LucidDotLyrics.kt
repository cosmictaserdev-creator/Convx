/*
 * Kinetic, Cascade and Fade lyric styles.
 * Ported from Dot Play (github.com/ansh-logics/Dot-Play, MIT): src/immersive/KineticLyrics.tsx,
 * CascadeLyrics.tsx and FadeLyrics.tsx. Everything is a pure function of song time, read inside
 * graphicsLayer blocks, so the screen only recomposes when the word or line changes.
 */
package com.convx.music.ui.component

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DoubleState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.convx.music.lyrics.LyricsEntry
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// ------------------------------------------------------------------ shared

class DpModel(val words: List<DpWord>, val track: DpTrack) {
    val cube: DotK.CubeTrack by lazy { DotK.buildCube(words, track) }

    companion object {
        fun of(lines: List<LyricsEntry>): DpModel {
            val sorted = lines.sortedBy { it.time }
            val hasWords = sorted.any { !it.words.isNullOrEmpty() }
            val words = if (hasWords) DotK.buildWords(sorted) else DotK.buildLineUnits(sorted)
            return DpModel(words, DotK.buildTrack(words))
        }
    }
}

/** Song time in seconds, refreshed every frame. Read it inside graphicsLayer blocks, not in composition. */
@Composable
private fun rememberDpClock(positionMs: () -> Long): DoubleState {
    val state = remember { mutableDoubleStateOf(positionMs() / 1000.0) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { state.doubleValue = positionMs() / 1000.0 }
        }
    }
    return state
}

private fun clamp01(v: Double) = DotK.clamp(v, 0.0, 1.0)
private fun easeOut(p: Double) = 1 - (1 - p).pow(3)
private fun easeOutBack(p: Double): Double {
    val c1 = 1.70158
    val c3 = c1 + 1
    return 1 + c3 * (p - 1).pow(3) + c1 * (p - 1).pow(2)
}

// ------------------------------------------------------------------ FADE

private val FADE_SERIF = FontFamily.Serif
private val FADE_SCRIPT = FontFamily.Cursive

/**
 * Fade style: a few words at a time, always centred, no camera. A cursive focal word, serif italics
 * for the rest and small tracked capitals for filler words. Each word fades in from soft to sharp;
 * the old card drifts up and blurs away as the next one arrives.
 */
@Composable
fun DotFadeLyrics(
    lines: List<LyricsEntry>,
    positionMs: () -> Long,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val model = remember(lines) { DpModel.of(lines) }
    if (model.words.isEmpty()) return
    val time = rememberDpClock(positionMs)
    val active by remember(model) { derivedStateOf { DotK.leadIndex(model.track, time.doubleValue) } }
    val track = model.track

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val wPx = constraints.maxWidth.toFloat()
        val vmin = min(constraints.maxWidth, constraints.maxHeight) / 100f
        val ci = if (active in 0 until track.n) track.cardOf[active] else -1
        if (ci >= 0) {
            val prev = if (ci > 0) track.cards[ci - 1] else null
            val card = track.cards[ci]
            val afterBreak = prev != null && model.words[card.from].start - model.words[prev.to].end >= DotK.BREAK_MIN_S
            if (prev != null && !afterBreak) {
                val outStart = model.words[card.from].start - track.motion[card.from].lead
                FadeCard(model, ci - 1, active, true, outStart, time, vmin, wPx, ink, accent)
            }
            FadeCard(model, ci, active, false, 0.0, time, vmin, wPx, ink, accent)
        }
    }
}

@Composable
private fun FadeCard(
    model: DpModel, ci: Int, active: Int, out: Boolean, outStart: Double, time: DoubleState,
    vmin: Float, wPx: Float, ink: Color, accent: Color,
) {
    val card = model.track.cards[ci]
    val density = LocalDensity.current
    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .graphicsLayer {
                if (out) {
                    val p = clamp01((time.doubleValue - outStart) / 0.45).toFloat()
                    alpha = 1f - p
                    translationY = -2.2f * vmin * p
                    if (p > 0.02f && Build.VERSION.SDK_INT >= 31) renderEffect = BlurEffect(12f * p, 12f * p)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        for (row in card.rows) {
            val (maxV, k) = when (row.tier) {
                0 -> 24f to 0.78f
                1 -> 12f to 0.5f
                else -> 4.2f to 0.9f
            }
            val sizePx = min(maxV * vmin, 0.76f * wPx / (row.chars.toFloat() * k))
            val gap = with(density) { (sizePx * 0.26f).toDp() }
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                for (i in row.from..row.to) {
                    val word = model.words[i]
                    val indic = DotK.isIndic(word.text)
                    val lead = model.track.motion[i].lead
                    val glow = !out && i == active
                    val base = TextStyle(
                        fontFamily = if (indic) FontFamily.Default else if (row.tier == 0) FADE_SCRIPT else FADE_SERIF,
                        fontStyle = if (row.tier == 1 && !indic) FontStyle.Italic else FontStyle.Normal,
                        fontWeight = when {
                            row.tier == 0 -> FontWeight.Normal
                            row.tier == 1 && row.heavy -> FontWeight.SemiBold
                            else -> FontWeight.Medium
                        },
                        fontSize = with(density) { sizePx.toSp() },
                        letterSpacing = if (row.tier == 2 && !indic) 0.32.em else 0.em,
                        color = if (row.tier == 2) ink.copy(alpha = ink.alpha * 0.78f) else ink,
                        shadow = if (glow) Shadow(accent, Offset.Zero, 1.6f * vmin) else null,
                    )
                    Text(
                        text = if (row.tier == 2 && !indic) word.text.uppercase() else word.text,
                        style = base,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer {
                            val p = if (out) 1.0 else clamp01((time.doubleValue - (word.start - lead)) / 0.32)
                            val e = easeOut(p)
                            val dim = if (out || i < active) 0.8 else 1.0
                            alpha = (e * dim).toFloat()
                            translationY = ((1 - e) * 0.9 * vmin).toFloat()
                        },
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ CASCADE

private const val SIDE_VMIN = 58f
private const val FOLD = 68f
private const val DEPTH = 2.4f
private const val FACE_PAD = 0.03f

private class Dir(val ax: Int, val ay: Int)

/** Faces leave left, then up, then left, then up: the cube climbs like a staircase. */
private fun outOf(line: Int) = if (((line % 2) + 2) % 2 == 0) Dir(0, -1) else Dir(1, 0)

/** Which way a face moves on screen when it leaves in `dir`: x to the right, y down. */
private fun stepOf(dir: Dir) = Pair(dir.ay, -dir.ax)

private fun turnStart(cube: DotK.CubeTrack, li: Int): Double {
    val line = cube.lines[li]
    val gap = if (li > 0) max(0.0, line.start - cube.lines[li - 1].end) else Double.POSITIVE_INFINITY
    return line.start - min(line.turn, gap)
}

private val TURN_EASING = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)

private const val FRONT = 0
private const val SIDE = 1
private const val GONE = 2

/**
 * Cascade style: each lyric line is a face of a cube that twists line by line. The line being sung
 * faces the front; the line before it hangs beside it, folded back about the edge they share.
 */
@Composable
fun DotCascadeLyrics(
    lines: List<LyricsEntry>,
    fontFamily: FontFamily,
    positionMs: () -> Long,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val model = remember(lines) { DpModel.of(lines) }
    if (model.words.isEmpty()) return
    val cube = model.cube
    val time = rememberDpClock(positionMs)
    val active by remember(model) { derivedStateOf { DotK.leadIndex(model.track, time.doubleValue) } }
    val face by remember(model) { derivedStateOf { DotK.cubeFaceAt(cube, active, time.doubleValue) } }
    val density = LocalDensity.current

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val side = SIDE_VMIN * min(w, h) / 100f
        val li = face
        if (li in cube.lines.indices) {
            fun joined(k: Int) = k > 0 && cube.lines[k].start - cube.lines[k - 1].end < DotK.BREAK_MIN_S
            val hasPrev = joined(li)
            val hasGone = hasPrev && joined(li - 1)
            Box(
                Modifier
                    .offset { IntOffset((0.56f * w - side / 2).roundToInt(), (0.58f * h - side / 2).roundToInt()) }
                    .size(with(density) { side.toDp() }),
            ) {
                if (hasGone) CubeFace(model, li - 2, GONE, li, time, active, side, fontFamily, ink, accent)
                if (hasPrev) CubeFace(model, li - 1, SIDE, li, time, active, side, fontFamily, ink, accent)
                CubeFace(model, li, FRONT, li, time, active, side, fontFamily, ink, accent)
            }
        }
    }
}

@Composable
private fun CubeFace(
    model: DpModel, k: Int, state: Int, front: Int, time: DoubleState, active: Int, side: Float,
    fontFamily: FontFamily, ink: Color, accent: Color,
) {
    val cube = model.cube
    val line = cube.lines[k]
    val density = LocalDensity.current
    val vmin = side / SIDE_VMIN
    val came = outOf(front - 1) // the way the line before the front one left
    val myDir = if (state == FRONT) came else outOf(k)
    val step = stepOf(if (state == FRONT) came else outOf(k))
    val t0 = turnStart(cube, front)
    val turn = cube.lines[front].turn
    val twists = state != GONE && front > 0 &&
        cube.lines[front].start - cube.lines[front - 1].end < DotK.BREAK_MIN_S
    val pivot = TransformOrigin(0.5f + 0.5f * step.first, 0.5f + 0.5f * step.second)

    // The face's own send-off edge for the text: the one shared with the next line
    val out = stepOf(outOf(k))
    val atEdge = state != FRONT
    val xAlign = if (atEdge && out.first != 0) 1f else -1f
    val yAlign = if (atEdge && out.second != 0) 1f else -1f

    val sizes = line.rows.map { r ->
        val max = when (r.row.tier) { 0 -> 20f; 1 -> 10f; else -> 4.6f } * vmin
        min(max, (0.9f * side) / (r.row.chars.toFloat() * 0.56f))
    }
    val tall = sizes.sumOf { (it * 1.05f).toDouble() }.toFloat()
    val fit = min(1f, (0.88f * side) / tall)

    var bw by remember { mutableIntStateOf(0) }
    var bh by remember { mutableIntStateOf(0) }
    val sidePx = with(density) { side.toDp() }

    Box(
        Modifier
            .size(sidePx)
            .graphicsLayer {
                transformOrigin = pivot
                cameraDistance = side * DEPTH
                val p = if (twists) TURN_EASING.transform(clamp01((time.doubleValue - t0) / turn).toFloat()) else 1f
                when (state) {
                    FRONT -> {
                        // arrives from folded back on the far side to flat in the middle
                        val f = 1f - p
                        rotationX = came.ax * FOLD * f
                        rotationY = came.ay * FOLD * f
                        translationX = -step.first * side * f
                        translationY = -step.second * side * f
                    }
                    SIDE -> {
                        rotationX = -myDir.ax * FOLD * p
                        rotationY = -myDir.ay * FOLD * p
                        translationX = -step.first * side * (1f - p)
                        translationY = -step.second * side * (1f - p)
                        alpha = 1f - 0.4f * p
                    }
                    else -> {
                        rotationX = -myDir.ax * FOLD
                        rotationY = -myDir.ay * FOLD
                        val fade = clamp01((time.doubleValue - t0) / 0.25).toFloat()
                        alpha = 0.6f * (1f - fade)
                    }
                }
            },
    ) {
        Box(
            Modifier
                .then(
                    if (state == FRONT) Modifier
                    else Modifier.offset { IntOffset((step.first * side).roundToInt(), (step.second * side).roundToInt()) },
                )
                .size(sidePx)
                .padding(with(density) { (FACE_PAD * side).toDp() }),
            contentAlignment = BiasAlignment(xAlign, yAlign),
        ) {
            val room = side * (1f - 2 * FACE_PAD)
            Column(
                Modifier
                    .onSizeChanged { bw = it.width; bh = it.height }
                    .graphicsLayer {
                        if (state == SIDE && twists) {
                            val p = TURN_EASING.transform(clamp01((time.doubleValue - t0) / turn).toFloat())
                            translationX = if (out.first != 0) -(room - bw) * (1f - p) else 0f
                            translationY = if (out.second != 0) -(room - bh) * (1f - p) else 0f
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(with(density) { (0.6f * vmin).toDp() }),
                horizontalAlignment = Alignment.Start,
            ) {
                line.rows.forEachIndexed { r, cr ->
                    val sizePx = sizes[r] * fit
                    val shown = if (state == FRONT) active else Int.MAX_VALUE
                    Row(horizontalArrangement = Arrangement.spacedBy(with(density) { (sizePx * 0.26f).toDp() })) {
                        for (i in cr.row.from..cr.row.to) {
                            CascadeWord(
                                model, i, cr, sizePx, shown, state == FRONT, time, fontFamily, ink, accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CascadeWord(
    model: DpModel, i: Int, cr: DotK.CubeRow, sizePx: Float, active: Int, live: Boolean, time: DoubleState,
    fontFamily: FontFamily, ink: Color, accent: Color,
) {
    val density = LocalDensity.current
    val word = model.words[i]
    val lead = model.track.motion[i].lead
    val hero = i == cr.hero
    val indic = DotK.isIndic(word.text)
    val tier = cr.row.tier
    val style = TextStyle(
        fontFamily = fontFamily,
        fontWeight = if (tier == 0 || cr.row.heavy) FontWeight.Black else FontWeight.Bold,
        fontSize = with(density) { sizePx.toSp() },
        letterSpacing = if (indic) 0.em else if (tier == 2) 0.06.em else (-0.02).em,
        color = if (tier == 2) ink.copy(alpha = ink.alpha * 0.75f) else ink,
        shadow = Shadow(ink.copy(alpha = 0.28f), Offset.Zero, sizePx * 0.35f),
    )
    Box(
        Modifier.graphicsLayer {
            if (i > active) {
                alpha = 0f
            } else if (live && i == active) {
                // pops in dim, low and tilted, then settles
                val p = clamp01((time.doubleValue - (word.start - lead)) / 0.2)
                val e = easeOut(p).toFloat()
                alpha = 0.4f + 0.6f * e
                translationY = (1f - e) * 0.35f * sizePx
                rotationZ = -14f * (1f - e)
                val s = 0.8f + 0.2f * e
                scaleX = s
                scaleY = s
            }
        },
    ) {
        if (hero) {
            Text(
                text = word.text,
                style = style.copy(
                    color = accent,
                    drawStyle = Stroke(width = sizePx * 0.035f),
                    shadow = null,
                ),
                maxLines = 1,
                softWrap = false,
            )
            if (!indic) {
                Text(
                    text = word.text,
                    style = TextStyle(
                        fontFamily = FontFamily.Cursive,
                        fontSize = with(density) { (sizePx * 0.3f).toSp() },
                        color = accent,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset { IntOffset((sizePx * 0.2f).roundToInt(), (sizePx * 0.3f).roundToInt()) }
                        .graphicsLayer { rotationZ = -8f },
                )
            }
        } else {
            Text(text = word.text, style = style, maxLines = 1, softWrap = false)
        }
    }
}

// ------------------------------------------------------------------ KINETIC

private fun GraphicsLayerScope.applyEntrance(e: DpEntrance, p: Double, dir: Int, sizePx: Float, dens: Float) {
    val q = easeOut(p).toFloat()
    val pf = p.toFloat()
    when (e) {
        DpEntrance.CUT -> alpha = if (p > 0) 1f else 0f
        DpEntrance.SLAM -> {
            val s = 1.7f - 0.7f * q
            scaleX = s; scaleY = s
            alpha = min(1f, pf * 4f)
        }
        DpEntrance.PUNCH -> {
            val s = 0.55f + 0.45f * easeOutBack(p).toFloat()
            scaleX = s; scaleY = s
            alpha = min(1f, pf * 4f)
        }
        DpEntrance.RISE -> {
            translationY = (1f - q) * 0.5f * sizePx
            alpha = q
        }
        DpEntrance.SNAP -> {
            val s = 1f + 1.2f * (1f - q)
            scaleX = s; scaleY = s
            alpha = min(1f, pf * 3f)
        }
        DpEntrance.SOFT -> {
            alpha = q
            translationY = (1f - q) * 0.12f * sizePx
        }
        DpEntrance.DROP -> {
            translationY = -(1f - q) * 0.7f * sizePx
            alpha = min(1f, pf * 3f)
        }
        DpEntrance.ZOOM -> {
            val s = 0.25f + 0.75f * q
            scaleX = s; scaleY = s
            alpha = q
        }
        DpEntrance.SKEW -> {
            rotationZ = dir * 10f * (1f - q)
            translationX = dir * 0.3f * sizePx * (1f - q)
            alpha = min(1f, pf * 4f)
        }
        DpEntrance.FLIP -> {
            cameraDistance = 12f * dens
            rotationX = 90f * (1f - q)
            alpha = min(1f, pf * 3f)
        }
        DpEntrance.STRETCH -> {
            scaleX = 2.2f - 1.2f * q
            scaleY = 0.8f + 0.2f * q
            alpha = min(1f, pf * 4f)
        }
    }
}

/**
 * Kinetic style: a few words at a time, big, each arriving its own way on its onset, with a camera
 * that sways with the song's tempo and kicks on the focal word.
 */
@Composable
fun DotKineticLyrics(
    lines: List<LyricsEntry>,
    fontFamily: FontFamily,
    positionMs: () -> Long,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val model = remember(lines) { DpModel.of(lines) }
    if (model.words.isEmpty()) return
    val track = model.track
    val time = rememberDpClock(positionMs)
    val active by remember(model) { derivedStateOf { DotK.leadIndex(track, time.doubleValue) } }
    val density = LocalDensity.current

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val vmin = min(w, h) / 100f
        val ci = if (active in 0 until track.n) track.cardOf[active] else -1
        if (ci >= 0) {
            val card = track.cards[ci]
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val cam = DotK.cameraAt(track, time.doubleValue)
                        translationX = (cam.x * 6.0 * vmin).toFloat()
                        translationY = (cam.y * 1.5 * vmin).toFloat()
                        rotationZ = (cam.tilt + cam.roll).toFloat()
                        scaleX = cam.scale.toFloat()
                        scaleY = cam.scale.toFloat()
                    }
                    .padding(horizontal = (6f * vmin / density.density).dp, vertical = (8f * vmin / density.density).dp),
                contentAlignment = BiasAlignment((card.align - 1) * 0.0f, (card.shift - 1) * 0.5f),
            ) {
                // the back ghost: the focal (or longest) word, huge and faint
                val ghost = model.words[card.ghost].text.uppercase()
                val ghostSize = min(60f * vmin, 0.9f * w / (max(1, ghost.length) * 0.6f))
                Text(
                    text = ghost,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = with(density) { ghostSize.toSp() },
                        color = ink.copy(alpha = ink.alpha * 0.06f),
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.align(Alignment.Center),
                )
                val colAlign = when (card.align) {
                    0 -> Alignment.Start
                    2 -> Alignment.End
                    else -> Alignment.CenterHorizontally
                }
                Column(
                    horizontalAlignment = colAlign,
                    verticalArrangement = Arrangement.spacedBy(with(density) { (1.2f * vmin).toDp() }),
                    modifier = Modifier.graphicsLayer { if (card.tilt) rotationZ = -3f },
                ) {
                    card.rows.forEachIndexed { r, row ->
                        val (maxV, k) = when (row.tier) {
                            0 -> 26f to 0.6f
                            1 -> 13f to 0.55f
                            else -> 5f to 0.55f
                        }
                        val sizePx = min(maxV * vmin, 0.86f * w / (row.chars.toFloat() * k))
                        val rowMod = when (card.layout) {
                            DpLayout.LADDER -> Modifier.offset { IntOffset(((r - (card.rows.size - 1) / 2f) * 5f * vmin).roundToInt(), 0) }
                            DpLayout.STAIR -> Modifier.offset { IntOffset((r * 6f * vmin).roundToInt(), 0) }
                            DpLayout.SPLIT -> Modifier.offset { IntOffset(((if (r % 2 == 0) -1 else 1) * 4f * vmin).roundToInt(), 0) }
                            DpLayout.SIDE -> if (row.tier == 0) Modifier.offset { IntOffset((6f * vmin).roundToInt(), 0) } else Modifier
                            else -> Modifier
                        }
                        Row(
                            modifier = rowMod,
                            horizontalArrangement = Arrangement.spacedBy(with(density) { (sizePx * 0.26f).toDp() }),
                        ) {
                            for (i in row.from..row.to) {
                                val word = model.words[i]
                                val mo = track.motion[i]
                                val indic = DotK.isIndic(word.text)
                                val style = TextStyle(
                                    fontFamily = fontFamily,
                                    fontWeight = if (row.tier == 0 || row.heavy) FontWeight.Black else FontWeight.Bold,
                                    fontSize = with(density) { sizePx.toSp() },
                                    letterSpacing = if (indic) 0.em else if (row.tier == 2) 0.12.em else (-0.02).em,
                                    color = when {
                                        i == card.hero -> accent
                                        row.tier == 2 -> ink.copy(alpha = ink.alpha * 0.7f)
                                        else -> ink
                                    },
                                    shadow = if (i == active) Shadow(accent.copy(alpha = 0.55f), Offset.Zero, sizePx * 0.4f) else null,
                                )
                                Text(
                                    text = if (row.tier == 2 && !indic) word.text.uppercase() else word.text,
                                    style = style,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.graphicsLayer {
                                        val p = clamp01((time.doubleValue - (word.start - mo.lead)) / mo.dur)
                                        if (i > active && p <= 0.0) {
                                            alpha = 0f
                                        } else {
                                            applyEntrance(mo.entrance, p, mo.dir, sizePx, density.density)
                                            if (i < active) alpha *= 0.9f
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
