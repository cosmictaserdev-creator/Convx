/*
 * Kinetic, Cascade and Fade lyric styles, with Dot Play's moods.
 * Ported from Dot Play (github.com/ansh-logics/Dot-Play, MIT): src/immersive/KineticLyrics.tsx and
 * .css, CascadeLyrics.tsx and .css, FadeLyrics.tsx and .css, src/lib/songMood.ts.
 * Everything is a pure function of song time, read inside graphicsLayer blocks, so the screen only
 * recomposes when the word or the line changes.
 */
package com.prxjs.lucid.ui.component

import android.graphics.Typeface
import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.R
import com.prxjs.lucid.constants.VisualizerDelayKey
import com.prxjs.lucid.constants.VisualizerEnabledKey
import com.prxjs.lucid.lyrics.LyricsEntry
import com.prxjs.lucid.playback.audio.LiveSpectrum
import com.prxjs.lucid.utils.rememberPreference
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// ------------------------------------------------------------------ moods

/**
 * Dot Play's mood presets (songMood.ts). The fonts are the nearest ones Android already has:
 * Dot Play's own faces (Anton, Cormorant, Unbounded and so on) are loaded from Google Fonts there
 * and are not bundled here.
 */
enum class DotMoodId { HIPHOP, ROMANTIC, ROCK, POP, ELECTRONIC, INDIE, DESI, SUFI }

class DotMood(
    val id: DotMoodId,
    val weight: FontWeight,
    val heavy: FontWeight,
    val italic: Boolean,
    val upper: Boolean,
    val tracking: Float, // em
    val motion: Double,
    val entrances: List<DpEntrance>,
    val layouts: List<DpLayout>?,
    val glow: Boolean,
    val halftone: Boolean,
    val condensed: Boolean,
)

object DotMoods {
    private val all = mapOf(
        DotMoodId.HIPHOP to DotMood(
            DotMoodId.HIPHOP, FontWeight.Normal, FontWeight.Normal, false, true, 0.01f, 0.8,
            listOf(DpEntrance.CUT, DpEntrance.SLAM, DpEntrance.STRETCH, DpEntrance.ZOOM, DpEntrance.DROP),
            listOf(DpLayout.HERO, DpLayout.SIDE, DpLayout.STACK), false, false, true,
        ),
        DotMoodId.ROMANTIC to DotMood(
            DotMoodId.ROMANTIC, FontWeight.Medium, FontWeight.SemiBold, true, false, -0.01f, 0.35,
            listOf(DpEntrance.SOFT, DpEntrance.RISE, DpEntrance.FLIP),
            listOf(DpLayout.STACK), true, false, false,
        ),
        DotMoodId.ROCK to DotMood(
            DotMoodId.ROCK, FontWeight.Normal, FontWeight.Normal, false, true, -0.02f, 0.7,
            listOf(DpEntrance.SLAM, DpEntrance.PUNCH, DpEntrance.DROP, DpEntrance.SKEW, DpEntrance.CUT),
            listOf(DpLayout.HERO, DpLayout.STAIR, DpLayout.STACK), false, true, true,
        ),
        DotMoodId.POP to DotMood(
            DotMoodId.POP, FontWeight.SemiBold, FontWeight.Black, false, false, -0.02f, 0.6,
            listOf(DpEntrance.PUNCH, DpEntrance.RISE, DpEntrance.ZOOM, DpEntrance.DROP, DpEntrance.FLIP),
            null, false, false, false,
        ),
        DotMoodId.ELECTRONIC to DotMood(
            DotMoodId.ELECTRONIC, FontWeight.Medium, FontWeight.ExtraBold, false, true, 0.04f, 0.6,
            listOf(DpEntrance.CUT, DpEntrance.STRETCH, DpEntrance.SKEW, DpEntrance.ZOOM),
            listOf(DpLayout.SPLIT, DpLayout.STAIR, DpLayout.STACK), true, false, false,
        ),
        DotMoodId.INDIE to DotMood(
            DotMoodId.INDIE, FontWeight.Normal, FontWeight.Bold, false, false, 0f, 0.3,
            listOf(DpEntrance.SOFT, DpEntrance.RISE, DpEntrance.CUT),
            listOf(DpLayout.LADDER, DpLayout.STACK), false, false, false,
        ),
        DotMoodId.DESI to DotMood(
            DotMoodId.DESI, FontWeight.Normal, FontWeight.Normal, false, false, 0f, 0.55,
            listOf(DpEntrance.PUNCH, DpEntrance.RISE, DpEntrance.ZOOM, DpEntrance.DROP, DpEntrance.SLAM),
            null, false, false, false,
        ),
        DotMoodId.SUFI to DotMood(
            DotMoodId.SUFI, FontWeight.Normal, FontWeight.Normal, false, false, 0f, 0.2,
            listOf(DpEntrance.SOFT, DpEntrance.RISE),
            listOf(DpLayout.STACK), true, false, false,
        ),
    )

    operator fun get(id: DotMoodId): DotMood = all.getValue(id)

    /** A mood from lyric delivery speed and script, as songMood.ts does when no genre tag matches. */
    fun fromWords(words: List<DpWord>): DotMood {
        if (words.isEmpty()) return get(DotMoodId.POP)
        val indic = words.count { DotK.isIndic(it.text) }
        if (indic * 2 > words.size) return get(DotMoodId.DESI)
        val span = words.last().end - words.first().start
        if (span <= 0) return get(DotMoodId.POP)
        val rate = words.size / span
        return get(if (rate >= 2.8) DotMoodId.HIPHOP else if (rate < 1.3) DotMoodId.ROMANTIC else DotMoodId.POP)
    }
}

/** The nearest Android font for a mood's face. */
@Composable
private fun rememberMoodFamily(id: DotMoodId): FontFamily = remember(id) {
    when (id) {
        DotMoodId.HIPHOP -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
        DotMoodId.ROCK -> FontFamily(Typeface.create("sans-serif-black", Typeface.NORMAL))
        DotMoodId.ELECTRONIC -> FontFamily(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        DotMoodId.POP -> FontFamily(Font(R.font.outfit))
        DotMoodId.INDIE -> FontFamily.Monospace
        DotMoodId.ROMANTIC, DotMoodId.DESI, DotMoodId.SUFI -> FontFamily.Serif
    }
}

// ------------------------------------------------------------------ shared

/** "auto" lets the song pick its mood; otherwise the name of a [DotMoodId] to force. */
val DotMoodKey = androidx.datastore.preferences.core.stringPreferencesKey("lucidDotMood")
val DotMoodChoices: List<String> = listOf("auto") + DotMoodId.entries.map { it.name }

fun dotMoodLabel(id: String): String = when (id) {
    "auto" -> "Auto (match the song)"
    "HIPHOP" -> "Hip hop"
    "ROMANTIC" -> "Romantic"
    "ROCK" -> "Rock"
    "POP" -> "Pop"
    "ELECTRONIC" -> "Electronic"
    "INDIE" -> "Indie"
    "DESI" -> "Desi"
    "SUFI" -> "Sufi"
    else -> id
}

class DpModel(val words: List<DpWord>, val track: DpTrack, val mood: DotMood) {
    val cube: DotK.CubeTrack by lazy { DotK.buildCube(words, track) }

    companion object {
        fun of(lines: List<LyricsEntry>, romans: List<String?> = emptyList(), forced: DotMoodId? = null): DpModel {
            // lines arrive in time order; the romanized text is looked up by line index
            val roman: (Int) -> String? = { i -> romans.getOrNull(i) }
            val hasWords = lines.any { !it.words.isNullOrEmpty() }
            val words = if (hasWords) DotK.buildWords(lines, roman) else DotK.buildLineUnits(lines, roman)
            val mood = forced?.let { DotMoods[it] } ?: DotMoods.fromWords(words)
            val track = DotK.buildTrack(words, DotOptions(mood.motion, mood.entrances, mood.layouts))
            return DpModel(words, track, mood)
        }
    }
}

/**
 * The model for these lines. Romanized lyrics (Hindi, Punjabi, Japanese and so on) fill in after
 * the lines load, so it is rebuilt when they arrive; when a line has a romanization, that is
 * what is shown, as it is the readable form.
 */
@Composable
private fun rememberDpModel(lines: List<LyricsEntry>): DpModel {
    val allRomans = lines.map { it.romanizedTextFlow.collectAsStateWithLifecycle().value }
    // "Romanize current track" in the lyrics menu: when it is off, show the original script, as the other styles do.
    val song = LocalPlayerConnection.current?.currentSong?.collectAsStateWithLifecycle(initialValue = null)?.value
    val romans = if (song?.romanizeLyrics ?: true) allRomans else emptyList()
    val (moodPref) = rememberPreference(DotMoodKey, defaultValue = "auto")
    val forced = DotMoodId.entries.firstOrNull { it.name == moodPref }
    return remember(lines, romans, forced) { DpModel.of(lines, romans, forced) }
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

/** The live beat, from Lucid's own audio spectrum. It only runs when the live visualizer is turned on. */
class DotBeat(val pulse: DoubleState, val bass: DoubleState, val live: DoubleState)

@Composable
private fun rememberDotBeat(): DotBeat {
    val (enabled) = rememberPreference(VisualizerEnabledKey, defaultValue = false)
    val (delayMs) = rememberPreference(VisualizerDelayKey, defaultValue = 220f)
    val pulse = remember { mutableDoubleStateOf(0.0) }
    val bass = remember { mutableDoubleStateOf(0.0) }
    val live = remember { mutableDoubleStateOf(0.0) }
    if (enabled) {
        DisposableEffect(Unit) {
            LiveSpectrum.active = true
            onDispose { LiveSpectrum.active = false }
        }
        LaunchedEffect(delayMs) {
            val frame = FloatArray(LiveSpectrum.BANDS)
            var smooth = 0.0
            var lastHit = 0L
            var heard = 0L
            while (true) {
                withFrameNanos { now ->
                    LiveSpectrum.sample(delayMs.toLong(), frame)
                    val low = (frame[0] + frame[1] + frame[2]) / 3.0
                    smooth = smooth * 0.92 + low * 0.08
                    if (low > 0.03) heard = now
                    // a kick: well above the running bass level, not more than ~5 times a second
                    if (low - smooth > 0.12 && now - lastHit > 180_000_000L) {
                        pulse.doubleValue = 1.0
                        lastHit = now
                    } else {
                        pulse.doubleValue *= 0.86
                    }
                    bass.doubleValue = smooth.coerceIn(0.0, 1.0)
                    live.doubleValue = if (now - heard < 1_500_000_000L) 1.0 else 0.0
                }
            }
        }
    }
    return remember { DotBeat(pulse, bass, live) }
}

private fun clamp01(v: Double) = DotK.clamp(v, 0.0, 1.0)
private fun easeOut(p: Double) = 1 - (1 - p).pow(3)
private fun easeOutBack(p: Double): Double {
    val c1 = 1.70158
    val c3 = c1 + 1
    return 1 + c3 * (p - 1).pow(3) + c1 * (p - 1).pow(2)
}

private val EASE_EXPO = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val EASE_IN = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)
private val EASE_SETTLE = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)
private val EASE_CARD_OUT = CubicBezierEasing(0.5f, 0f, 1f, 0.6f)

// ------------------------------------------------------------------ FADE

private val FADE_SERIF = FontFamily.Serif
private val FADE_SCRIPT = FontFamily.Cursive

/**
 * Fade style: a few words at a time, always centred, no camera. A cursive focal word, serif italics
 * for the rest and small tracked capitals for filler words. Each word fades in from soft to sharp;
 * the old card drifts up and blurs away as the next one arrives. The sung word's glow breathes with
 * the bass when the live visualizer is on.
 */
@Composable
private fun DotFadeLyricsBody(
    lines: List<LyricsEntry>,
    positionMs: () -> Long,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val model = rememberDpModel(lines)
    if (model.words.isEmpty()) return
    val time = rememberDpClock(positionMs)
    val beat = rememberDotBeat()
    val active by remember(model) { derivedStateOf { DotK.leadIndex(model.track, time.doubleValue) } }
    val breath by remember(beat) { derivedStateOf { (beat.bass.doubleValue * 4).roundToInt() / 4f } }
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
                FadeCard(model, ci - 1, active, true, outStart, time, vmin, wPx, ink, accent, breath)
            }
            FadeCard(model, ci, active, false, 0.0, time, vmin, wPx, ink, accent, breath)
        }
    }
}

@Composable
private fun FadeCard(
    model: DpModel, ci: Int, active: Int, out: Boolean, outStart: Double, time: DoubleState,
    vmin: Float, wPx: Float, ink: Color, accent: Color, breath: Float,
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
                    val ds = LocalDotStyle.current
                    val dev = if (isDeva(word.text)) ds.devFont(card.from) else null
                    val tintC = ds.tint(i, card.from, card.to, card.hero, model.words)
                    val base = TextStyle(
                        fontFamily = dev?.family ?: if (indic) FontFamily.Default else if (row.tier == 0) FADE_SCRIPT else FADE_SERIF,
                        fontStyle = if (row.tier == 1 && !indic) FontStyle.Italic else FontStyle.Normal,
                        fontWeight = when {
                            dev != null -> FontWeight.Normal
                            row.tier == 0 -> FontWeight.Normal
                            row.tier == 1 && row.heavy -> FontWeight.SemiBold
                            else -> FontWeight.Medium
                        },
                        fontSize = with(density) { sizePx.toSp() },
                        letterSpacing = if (row.tier == 2 && !indic) 0.32.em else 0.em,
                        color = tintC ?: if (row.tier == 2) ink.copy(alpha = ink.alpha * 0.78f) else ink,
                        shadow = if (glow) Shadow(tintC ?: accent, Offset.Zero, (1.6f + 1.4f * breath) * vmin) else null,
                    )
                    Text(
                        text = if (dev != null) Preeti.convert(word.text, dev.missing)
                        else if (row.tier == 2 && !indic) word.text.uppercase() else word.text,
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


// ------------------------------------------------------------------ FONT + ACCENT SETTINGS

val DotFontModeKey = androidx.datastore.preferences.core.stringPreferencesKey("lucidDotFontMode")
val DotFontPickKey = androidx.datastore.preferences.core.stringPreferencesKey("lucidDotFontPick")
val DotAccentKey = androidx.datastore.preferences.core.stringPreferencesKey("lucidDotAccent")

val DotFontModeChoices = listOf("mood", "song", "line", "manual")
fun dotFontModeLabel(id: String) = when (id) {
    "song" -> "Random per song"
    "line" -> "Random per line"
    "manual" -> "Manual"
    else -> "Mood's own font"
}

val DotAccentChoices = listOf("random", "focal", "off")
fun dotAccentLabel(id: String) = when (id) {
    "focal" -> "The big word of each line"
    "off" -> "Off"
    else -> "A random word of each line"
}

/** What the three Dot styles need beyond the lyrics: a Devanagari font choice and one album-coloured word. */
class DotStyle(
    private val fontMode: String,
    private val fontPick: String,
    private val accentMode: String,
    val art: Color?,
    private val seed: Int,
) {
    /** The Devanagari font for a card or line (`unit` is its first word), or null to keep the mood's font. */
    fun devFont(unit: Int): DevFont? = when (fontMode) {
        "manual" -> DevFonts.byId(fontPick)
        "song" -> DevFonts.all[Math.floorMod(seed, DevFonts.all.size)]
        "line" -> DevFonts.all[Math.floorMod(seed + unit * 31 + 7, DevFonts.all.size)]
        else -> null
    }

    /** The album colour when word `i` is the one picked for the bar `from..to`, else null. */
    fun tint(i: Int, from: Int, to: Int, hero: Int, words: List<DpWord>): Color? {
        val c = art ?: return null
        if (accentMode == "off") return null
        val pick = if (accentMode == "focal") hero else {
            val cands = (from..to).filter { it in words.indices && !DotK.isFiller(words[it].text) && DotK.glyphUnits(words[it].text) >= 3.0 }
            if (cands.isEmpty()) hero
            else cands[Math.floorMod(DotK.hash32(from, words[from].text).toInt(), cands.size)]
        }
        return if (i == pick) c else null
    }

    companion object { val Off = DotStyle("mood", "katmandu", "off", null, 0) }
}

val LocalDotStyle = compositionLocalOf { DotStyle.Off }

/** The bundled fonts are Devanagari only. Gurmukhi and the other Indic scripts keep the mood's font. */
private fun isDeva(t: String): Boolean = t.any { it.code in 0x0900..0x097F }

/** A bright colour taken from the current song's cover, or null until it is read. */
@Composable
private fun rememberArtAccent(): Color? {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current ?: return null
    val meta by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val url = meta?.thumbnailUrl
    val color by produceState<Color?>(null, url) {
        value = null
        if (url == null) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val loader = coil3.ImageLoader(context)
                val req = coil3.request.ImageRequest.Builder(context).data(url).allowHardware(false).build()
                val bmp = loader.execute(req).image?.let { it.toBitmap() }
                if (bmp == null) null else {
                    val pal = androidx.palette.graphics.Palette.from(bmp).generate()
                    val total = pal.swatches.sumOf { it.population }.coerceAtLeast(1)
                    val hsv = FloatArray(3)
                    // Only a colour the cover really has: clearly coloured and not a speck. A black and white
                    // or washed-out cover gives none, and the words keep the neutral lyric colour.
                    val sw = pal.swatches
                        .filter { s ->
                            android.graphics.Color.colorToHSV(s.rgb, hsv)
                            hsv[1] >= 0.35f && hsv[2] >= 0.25f && s.population * 100 >= total * 2
                        }
                        .maxByOrNull { it.population }
                    if (sw == null) null else brighten(Color(sw.rgb))
                }
            } catch (_: Exception) {
                null
            }
        }
    }
    return color
}

/** The lyrics sit on a dark, blurred cover, so a dull colour is lifted until it reads. */
private fun brighten(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[1] = max(hsv[1], 0.55f)
    hsv[2] = max(hsv[2], 0.92f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
private fun ProvideDotStyle(lines: List<LyricsEntry>, content: @Composable () -> Unit) {
    val (fontMode) = rememberPreference(DotFontModeKey, defaultValue = "mood")
    val (fontPick) = rememberPreference(DotFontPickKey, defaultValue = "katmandu")
    val (accentMode) = rememberPreference(DotAccentKey, defaultValue = "random")
    val art = if (accentMode == "off") null else rememberArtAccent()
    val seed = remember(lines) {
        var h = lines.size
        for (l in lines.take(6)) h = h * 31 + l.text.hashCode()
        h
    }
    val style = remember(fontMode, fontPick, accentMode, art, seed) { DotStyle(fontMode, fontPick, accentMode, art, seed) }
    CompositionLocalProvider(LocalDotStyle provides style, content = content)
}

@Composable
fun DotFadeLyrics(
    lines: List<LyricsEntry>, positionMs: () -> Long, ink: Color, accent: Color, modifier: Modifier = Modifier,
) = ProvideDotStyle(lines) { DotFadeLyricsBody(lines, positionMs, ink, accent, modifier) }

@Composable
fun DotCascadeLyrics(
    lines: List<LyricsEntry>, fontFamily: FontFamily, positionMs: () -> Long, ink: Color, accent: Color,
    modifier: Modifier = Modifier,
) = ProvideDotStyle(lines) { DotCascadeLyricsBody(lines, fontFamily, positionMs, ink, accent, modifier) }

@Composable
fun DotKineticLyrics(
    lines: List<LyricsEntry>, fontFamily: FontFamily, positionMs: () -> Long, ink: Color, accent: Color,
    modifier: Modifier = Modifier,
) = ProvideDotStyle(lines) { DotKineticLyricsBody(lines, fontFamily, positionMs, ink, accent, modifier) }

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

private val TURN_EASING = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)

private const val FRONT = 0
private const val SIDE = 1
private const val GONE = 2

/**
 * Cascade style: each lyric line is a face of a cube that twists line by line. The line being sung
 * faces the front; the line before it hangs beside it, folded back about the edge they share.
 * Words arrive letter by letter. The hero word is hollow with a small handwritten copy.
 */
@Composable
private fun DotCascadeLyricsBody(
    lines: List<LyricsEntry>,
    fontFamily: FontFamily,
    positionMs: () -> Long,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val model = rememberDpModel(lines)
    if (model.words.isEmpty()) return
    val cube = model.cube
    val moodFont = rememberMoodFamily(model.mood.id)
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
                if (hasGone) CubeFace(model, li - 2, GONE, li, time, active, side, moodFont, ink, accent)
                if (hasPrev) CubeFace(model, li - 1, SIDE, li, time, active, side, moodFont, ink, accent)
                CubeFace(model, li, FRONT, li, time, active, side, moodFont, ink, accent)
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

    // The face's text sits in its top left corner while sung; once it has left it sits against the
    // edge it shares with the next line, so the two read as joined.
    val out = stepOf(outOf(k))
    val atEdge = state != FRONT
    val xAlign = if (atEdge && out.first != 0) 1f else -1f
    val yAlign = if (atEdge && out.second != 0) 1f else -1f

    val sizes = line.rows.map { r ->
        val cap = when (r.row.tier) { 0 -> 20f; 1 -> 10f; else -> 4.6f } * vmin
        min(cap, (0.9f * side) / (r.row.chars.toFloat() * 0.56f))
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
                            CascadeWord(model, i, cr, sizePx, shown, state == FRONT, time, fontFamily, ink, accent, line.from, line.to, line.rows.first().hero)
                        }
                    }
                }
            }
        }
    }
}

// Shaped scripts join their letters, so splitting them would break the shapes: those words arrive whole.
private fun isShaped(text: String): Boolean = text.any {
    it.code in 0x0590..0x08FF || it.code in 0x0900..0x0DFF || it.code in 0x0E00..0x109F || it.code in 0x1780..0x17FF
}

/** Visible letters: a combining mark stays with the letter before it. */
private fun splitLetters(text: String): List<String> {
    if (isShaped(text)) return listOf(text)
    val out = ArrayList<String>()
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val len = Character.charCount(cp)
        val piece = text.substring(i, i + len)
        val type = Character.getType(cp)
        val mark = type == Character.NON_SPACING_MARK.toInt() || type == Character.ENCLOSING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() || cp == 0x200D || cp in 0xFE00..0xFE0F
        if (mark && out.isNotEmpty()) out[out.lastIndex] = out.last() + piece else out += piece
        i += len
    }
    return out
}

@Composable
private fun CascadeWord(
    model: DpModel, i: Int, cr: DotK.CubeRow, sizePx: Float, active: Int, live: Boolean, time: DoubleState,
    fontFamily: FontFamily, ink: Color, accent: Color, lineFrom: Int, lineTo: Int, lineHero: Int,
) {
    val density = LocalDensity.current
    val word = model.words[i]
    val lead = model.track.motion[i].lead
    val hero = i == cr.hero
    val indic = DotK.isIndic(word.text)
    val tier = cr.row.tier
    val ds = LocalDotStyle.current
    val dev = if (isDeva(word.text)) ds.devFont(lineFrom) else null
    val tintC = ds.tint(i, lineFrom, lineTo, lineHero, model.words)
    val shownText = if (dev != null) Preeti.convert(word.text, dev.missing) else word.text
    val base = TextStyle(
        fontFamily = dev?.family ?: fontFamily,
        fontWeight = if (dev != null) FontWeight.Normal else if (tier == 0 || cr.row.heavy) FontWeight.Black else FontWeight.Bold,
        fontSize = with(density) { sizePx.toSp() },
        letterSpacing = if (indic) 0.em else if (tier == 2) 0.06.em else (-0.02).em,
        color = tintC ?: if (tier == 2) ink.copy(alpha = ink.alpha * 0.75f) else ink,
        shadow = Shadow((tintC ?: ink).copy(alpha = 0.28f), Offset.Zero, sizePx * 0.35f),
    )
    val style = if (hero) base.copy(color = tintC ?: accent, drawStyle = Stroke(width = sizePx * 0.035f), shadow = null) else base
    val popping = live && i == active
    val letters = remember(word.text) { splitLetters(word.text) }
    // The word starts `lead` before it is sung; its letters pop in across that lead and a moment more.
    val letterStep = DotK.clamp((lead + 0.05) / letters.size, 0.006, 0.035)

    Box(
        Modifier.graphicsLayer { if (i > active) alpha = 0f },
    ) {
        if (popping && letters.size > 1) {
            Row {
                letters.forEachIndexed { k, ch ->
                    Text(
                        text = ch,
                        style = style,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer {
                            // pops in dim, low and tilted, then turns bright and settles
                            val p = clamp01((time.doubleValue - (word.start - lead + k * letterStep)) / 0.16)
                            val e = easeOut(p).toFloat()
                            alpha = if (hero) 0.4f + 0.6f * min(1f, e / 0.35f) else 0.4f + 0.6f * min(1f, e / 0.35f)
                            translationY = (1f - e) * 0.35f * sizePx
                            rotationZ = -14f * (1f - e)
                            val s = 0.8f + 0.2f * e
                            scaleX = s
                            scaleY = s
                        },
                    )
                }
            }
        } else {
            Text(text = shownText, style = style, maxLines = 1, softWrap = false)
        }
        if (hero && !indic && (i <= active)) {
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
    }
}

// ------------------------------------------------------------------ KINETIC

/** Piecewise value over an entrance: from -> A (45%, ease in) -> B (70%, settle) -> 0 (settle). */
private fun key(p: Double, from: Float, a: Float, b: Float, to: Float): Float {
    val x = p.toFloat()
    return when {
        x >= 1f -> to
        x < 0.45f -> from + (a - from) * EASE_IN.transform(x / 0.45f)
        x < 0.70f -> a + (b - a) * EASE_SETTLE.transform((x - 0.45f) / 0.25f)
        else -> b + (to - b) * EASE_SETTLE.transform((x - 0.70f) / 0.30f)
    }
}

/** Dot Play's word entrances (kl-slam, kl-punch and so on), as keyframes over p = 0..1. */
private fun GraphicsLayerScope.applyEntrance(e: DpEntrance, p: Double, dir: Int, sizePx: Float, dens: Float) {
    val pf = p.toFloat()
    when (e) {
        DpEntrance.CUT -> alpha = if (p > 0) 1f else 0f
        DpEntrance.SLAM -> {
            translationX = dir * key(p, 0.6f, -0.035f, 0.012f, 0f) * sizePx
            scaleX = key(p, 1.25f, 0.97f, 1.01f, 1f)
        }
        DpEntrance.PUNCH -> {
            val s = key(p, 1.5f, 0.955f, 1.015f, 1f)
            scaleX = s; scaleY = s
        }
        DpEntrance.RISE -> {
            translationY = key(p, 1.05f, -0.05f, 0.015f, 0f) * sizePx * 0.9f
            alpha = min(1f, pf * 4f)
        }
        DpEntrance.SNAP -> {
            rotationZ = key(p, -8f, 1.2f, -0.4f, 0f)
            val s = key(p, 1.3f, 0.965f, 1.01f, 1f)
            scaleX = s; scaleY = s
        }
        DpEntrance.SOFT -> {
            val q = easeOut(p).toFloat()
            alpha = 0.3f + 0.7f * min(1f, pf / 0.45f)
            translationY = (1f - q) * 0.2f * sizePx
            val s = 0.96f + 0.04f * q
            scaleX = s; scaleY = s
        }
        DpEntrance.DROP -> translationY = key(p, -0.7f, 0.05f, -0.015f, 0f) * sizePx
        DpEntrance.ZOOM -> {
            val s = key(p, 0.2f, 1.06f, 0.99f, 1f)
            scaleX = s; scaleY = s
        }
        DpEntrance.SKEW -> {
            // Compose has no skew, so the slant is approximated with a small tilt
            translationX = dir * key(p, 0.5f, -0.03f, 0f, 0f) * sizePx
            rotationZ = dir * -key(p, -24f, 3f, -1f, 0f) * 0.35f
        }
        DpEntrance.FLIP -> {
            cameraDistance = 600f * dens
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationX = -key(p, -90f, 8f, -2f, 0f)
        }
        DpEntrance.STRETCH -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleY = key(p, 0.05f, 1.07f, 0.985f, 1f)
            scaleX = key(p, 1.3f, 0.97f, 1.005f, 1f)
        }
    }
}

/** Text that reads top to bottom, turned a quarter turn (kl-card[data-layout=side] hero row). */
private fun Modifier.verticalText(flip: Boolean) = layout { measurable, _ ->
    val p = measurable.measure(Constraints())
    layout(p.height, p.width) {
        p.placeWithLayer((p.height - p.width) / 2, (p.width - p.height) / 2) {
            rotationZ = if (flip) 270f else 90f
        }
    }
}

/**
 * Kinetic style (Dot Play's "Edit"): a few words at a time, big, each arriving its own way on its
 * onset, with a camera that sways with the song's tempo and hits on the beat. The mood sets the
 * face, case, motion and which entrances and layouts are used.
 */
@Composable
private fun DotKineticLyricsBody(
    lines: List<LyricsEntry>,
    fontFamily: FontFamily,
    positionMs: () -> Long,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val model = rememberDpModel(lines)
    if (model.words.isEmpty()) return
    val track = model.track
    val mood = model.mood
    val moodFont = rememberMoodFamily(mood.id)
    val time = rememberDpClock(positionMs)
    val beat = rememberDotBeat()
    val active by remember(model) { derivedStateOf { DotK.leadIndex(track, time.doubleValue) } }
    val density = LocalDensity.current

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val vmin = min(w, h) / 100f
        val vw = w / 100f
        val vh = h / 100f
        val ci = if (active in 0 until track.n) track.cardOf[active] else -1
        if (ci >= 0) {
            val card = track.cards[ci]
            val prevCard = if (ci > 0) track.cards[ci - 1] else null
            val leaving = prevCard != null &&
                model.words[card.from].start - model.words[prevCard.to].end < DotK.BREAK_MIN_S
            val firstLead = track.motion[card.from].lead
            val cardT0 = model.words[card.from].start - firstLead
            val loud = if (mood.id == DotMoodId.HIPHOP) 1.3 else 1.0

            // the camera: everything sits inside it; the back and echo layers counter-move for depth
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        cameraDistance = 1200f * density.density
                        val t = time.doubleValue
                        val cam = DotK.cameraAt(track, t)
                        var scale = cam.scale
                        if (beat.live.doubleValue > 0.5) {
                            scale += 0.04 * beat.pulse.doubleValue * track.amount * loud
                        } else {
                            scale += 0.03 * DotK.wordHit(track, t) * track.amount
                        }
                        translationX = (cam.x * 4.0 * vw).toFloat()
                        translationY = (cam.y * vh).toFloat()
                        rotationY = -cam.tilt.toFloat()
                        rotationZ = cam.roll.toFloat()
                        scaleX = scale.toFloat()
                        scaleY = scale.toFloat()
                    },
            ) {
                // back: texture and the ghost word
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = (-DotK.cameraAt(track, time.doubleValue).x * 3.0 * vw).toFloat() },
                ) {
                    if (mood.halftone) {
                        Box(
                            Modifier.fillMaxSize().drawWithCache {
                                val step = 3.2f * vmin
                                val r = 0.3f * vmin
                                onDrawBehind {
                                    var y = step / 2
                                    while (y < size.height) {
                                        var x = step / 2
                                        while (x < size.width) {
                                            val dx = (x - size.width / 2) / (size.width / 2)
                                            val dy = (y - size.height / 2) / (size.height / 2)
                                            if (dx * dx + dy * dy > 0.2f) drawCircle(accent.copy(alpha = 0.08f), r, Offset(x, y))
                                            x += step
                                        }
                                        y += step
                                    }
                                }
                            },
                        )
                    }
                    val ghostText = model.words[card.ghost].text
                    val ghostIndic = DotK.isIndic(ghostText)
                    val ghostDev = if (isDeva(ghostText)) LocalDotStyle.current.devFont(card.from) else null
                    val ghostShown = if (ghostDev != null) Preeti.convert(ghostText, ghostDev.missing)
                    else if (mood.upper && !ghostIndic) ghostText.uppercase() else ghostText
                    val gk = if (mood.condensed) 0.5f else 0.66f
                    val ghostSize = min(44f * vmin, 1.2f * w / (DotK.glyphUnits(ghostText).toFloat() * gk))
                    Text(
                        text = ghostShown,
                        style = TextStyle(
                            fontFamily = ghostDev?.family ?: moodFont,
                            fontWeight = if (ghostDev != null) FontWeight.Normal else mood.heavy,
                            fontSize = with(density) { ghostSize.toSp() },
                            letterSpacing = if (ghostIndic) 0.em else (-0.03).em,
                            color = ink.copy(alpha = 0.1f),
                            drawStyle = Stroke(width = 2f * density.density),
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer {
                                translationX = when (card.align) { 0 -> 0.22f; 2 -> -0.22f; else -> 0f } * ghostSize * 0.66f *
                                    ghostShown.length
                            },
                    )
                }

                // mid: the outline echo of the card
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = (-DotK.cameraAt(track, time.doubleValue).x * 1.6 * vw).toFloat()
                            alpha = idleAlpha(model, active, time.doubleValue, 0f)
                        },
                ) {
                    KineticCard(model, card, active, true, false, time, ink, accent, moodFont, vmin, vw, vh, w)
                }

                // front: the card that was just cut flies out, the new one whips in
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = idleAlpha(model, active, time.doubleValue, 0.25f) },
                ) {
                    if (leaving && prevCard != null) {
                        val dirOut = track.motion[prevCard.from].dir
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                val p = EASE_CARD_OUT.transform(clamp01((time.doubleValue - cardT0) / 0.09).toFloat())
                                alpha = 1f - p
                                translationX = dirOut * -5f * vw * p
                                val s = 1f - 0.03f * p
                                scaleX = s; scaleY = s
                                if (p > 0.02f && Build.VERSION.SDK_INT >= 31) renderEffect = BlurEffect(4f * p, 4f * p)
                            },
                        ) {
                            KineticCard(model, prevCard, prevCard.to + 1, false, true, time, ink, accent, moodFont, vmin, vw, vh, w)
                        }
                    }
                    val dirIn = track.motion[card.from].dir
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            if (card.whip) {
                                val p = EASE_EXPO.transform(clamp01((time.doubleValue - cardT0) / 0.11).toFloat())
                                translationX = dirIn * 6f * vw * (1f - p)
                            }
                        },
                    ) {
                        KineticCard(model, card, active, false, false, time, ink, accent, moodFont, vmin, vw, vh, w)
                    }
                }
            }
        }
    }
}

/** A long gap with nothing sung: the front card steps back to `rest` (kl-edit.is-idle). */
private fun idleAlpha(model: DpModel, active: Int, t: Double, rest: Float): Float {
    if (active < 0) return 1f
    val words = model.words
    val nextStart = if (active + 1 < words.size) words[active + 1].start else Double.POSITIVE_INFINITY
    if (!(t > words[active].end + 1.2 && nextStart - t > 1.5)) return 1f
    val f = clamp01((t - (words[active].end + 1.2)) / 0.5).toFloat()
    return 1f - (1f - rest) * f
}

@Composable
private fun KineticCard(
    model: DpModel, card: DpCard, active: Int, echo: Boolean, out: Boolean, time: DoubleState,
    ink: Color, accent: Color, family: FontFamily, vmin: Float, vw: Float, vh: Float, wPx: Float,
) {
    val density = LocalDensity.current
    val mood = model.mood
    val words = model.words
    val track = model.track
    val split = card.layout == DpLayout.SPLIT
    val sidePad = 11f * vw
    val colAlign = when (card.align) {
        0 -> Alignment.Start
        2 -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val k = if (mood.condensed) 0.5f else 0.66f
    val pastAlpha = if (mood.id == DotMoodId.ROMANTIC) 0.62f else 0.5f

    @Composable
    fun Word(i: Int, row: DpRow, sizePx: Float, vertical: Boolean) {
        val word = words[i]
        val mo = track.motion[i]
        val indic = DotK.isIndic(word.text)
        val isHero = i == card.hero
        val ds = LocalDotStyle.current
        val dev = if (isDeva(word.text)) ds.devFont(card.from) else null
        val tintC = ds.tint(i, card.from, card.to, card.hero, words)
        val upper = mood.upper && !indic
        val shown = if (dev != null) Preeti.convert(word.text, dev.missing) else if (upper) word.text.uppercase() else word.text
        val heroColor = tintC ?: accent
        val baseColor = when {
            row.tier == 2 -> ink.copy(alpha = ink.alpha * 0.7f)
            else -> ink.copy(alpha = ink.alpha * 0.96f)
        }
        val style = TextStyle(
            fontFamily = dev?.family ?: family,
            fontWeight = if (dev != null) FontWeight.Normal else if (row.tier == 0 || row.heavy) mood.heavy else mood.weight,
            fontStyle = if (mood.italic && !indic) FontStyle.Italic else FontStyle.Normal,
            fontSize = with(density) { sizePx.toSp() },
            letterSpacing = when {
                indic -> 0.em
                row.tier == 2 -> 0.08.em
                else -> mood.tracking.em
            },
            color = when {
                echo -> if (isHero || tintC != null) heroColor else ink.copy(alpha = 0.9f)
                isHero || tintC != null -> heroColor
                else -> baseColor
            },
            drawStyle = if (echo) Stroke(width = 1f * density.density) else null,
            shadow = if (!echo && (isHero || tintC != null) && mood.glow) Shadow(heroColor.copy(alpha = 0.55f), Offset.Zero, sizePx * 0.35f) else null,
        )
        val held = isHero && mo.hold > 0
        val originX = when (card.align) { 0 -> 0f; 2 -> 1f; else -> 0.5f }

        // outer layer: visibility and the hero's swell
        Box(
            Modifier
                .graphicsLayer {
                    val t = time.doubleValue
                    val arrive = words[i].start - mo.lead
                    if (i > active || (!out && t < arrive && i == active)) {
                        alpha = 0f
                    } else {
                        val past = if (out) true else i < active
                        alpha = if (past) pastAlpha else 1f
                    }
                    if (held && i <= active) {
                        transformOrigin = TransformOrigin(originX, 0.6f)
                        val s = if (!out && i == active) 1f + 0.08f * EASE_SETTLE.transform(clamp01((t - word.start) / mo.hold).toFloat()) else 1.08f
                        scaleX = s; scaleY = s
                    }
                }
                .then(
                    if (!echo && isHero) Modifier.drawBehind {
                        // the accent bar grows under the hero word as it is sung
                        val t = time.doubleValue
                        val p = clamp01((t - (word.start - mo.lead)) / 0.2)
                        if (i <= active && p > 0) {
                            val bar = size.height * 0.09f
                            val grow = (1.0 - (1 - p).pow(4)).toFloat()
                            val left = -size.height * 0.06f
                            val full = size.width + size.height * 0.12f
                            drawRect(
                                color = heroColor,
                                topLeft = Offset(left, size.height - bar - size.height * 0.02f),
                                size = androidx.compose.ui.geometry.Size(full * grow, bar),
                            )
                        }
                    } else Modifier,
                ),
        ) {
            // inner layer: the entrance, and the sung word brightening as it is sung
            Text(
                text = shown,
                style = style,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.graphicsLayer {
                    if (echo || out) return@graphicsLayer
                    val t = time.doubleValue
                    if (i == active) {
                        val p = clamp01((t - (word.start - mo.lead)) / mo.dur)
                        transformOrigin = TransformOrigin(0.5f, 0.6f)
                        applyEntrance(mo.entrance, p, mo.dir, sizePx, density.density)
                        val prog = clamp01((t - word.start) / max(word.end - word.start, 0.05))
                        if (!isHero) alpha *= (0.45f + 0.55f * prog.toFloat())
                    }
                },
            )
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (echo) {
                    translationX = 0.9f * vmin
                    translationY = 0.9f * vmin
                    alpha = 0.22f
                }
                if (card.tilt) rotationZ = -3f
                translationY += when (card.shift) { 0 -> -6f * vh; 2 -> 6f * vh; else -> 0f }
            },
    ) {
        val rows = card.rows
        // side layout: the hero word stands vertical at the edge, the other rows stay where they are
        val sideHero = if (card.layout == DpLayout.SIDE) rows.firstOrNull { it.tier == 0 } else null
        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    horizontal = with(density) { sidePad.toDp() },
                    vertical = if (split) with(density) { (16f * vh).toDp() } else 0.dp,
                ),
            horizontalAlignment = colAlign,
            verticalArrangement = if (split) Arrangement.SpaceBetween else Arrangement.spacedBy(
                with(density) { (0.6f * vmin).toDp() }, Alignment.CenterVertically,
            ),
        ) {
            rows.forEachIndexed { r, row ->
                if (row === sideHero) return@forEachIndexed
                val cap = when {
                    row.tier == 0 && card.layout == DpLayout.HERO -> 34f
                    row.tier == 0 -> 24f
                    row.tier == 1 -> 13f
                    else -> 5.5f
                } * vmin
                val sizePx = min(cap, 0.7f * wPx / (row.chars.toFloat() * k))
                val ladder = when {
                    card.layout == DpLayout.LADDER && card.align == 2 ->
                        Modifier.padding(end = with(density) { (r * 4f * vw).toDp() })
                    card.layout == DpLayout.LADDER ->
                        Modifier.padding(start = with(density) { (r * 4f * vw).toDp() })
                    else -> Modifier
                }
                val stair = if (card.layout == DpLayout.STAIR) {
                    Modifier.offset { IntOffset((((r - (rows.size - 1) / 2f) * 5f * vw)).roundToInt(), 0) }
                } else Modifier
                val splitSide = if (split) {
                    if (r < rows.size / 2f) Alignment.Start else Alignment.End
                } else null
                val place = if (splitSide != null) Modifier.align(splitSide) else Modifier
                Row(
                    modifier = place.then(ladder).then(stair),
                    horizontalArrangement = Arrangement.spacedBy(with(density) { (sizePx * 0.28f).toDp() }),
                ) {
                    for (i in row.from..row.to) Word(i, row, sizePx, false)
                }
            }
        }
        if (sideHero != null) {
            val sizePx = min(18f * vmin, 0.8f * (vh * 100f) / (sideHero.chars.toFloat() * k))
            val flip = card.align == 2
            Row(
                modifier = Modifier
                    .align(if (flip) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = with(density) { (6f * vw).toDp() })
                    .verticalText(flip),
                horizontalArrangement = Arrangement.spacedBy(with(density) { (sizePx * 0.28f).toDp() }),
            ) {
                for (i in sideHero.from..sideHero.to) Word(i, sideHero, sizePx, true)
            }
        }
    }
}
