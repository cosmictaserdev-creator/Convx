/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * The Top Picks banner (colour field shader and layout) is ported from Mornye
 * (LGPL-3.0, github.com/mornyeapp/mornye: widgets/mornye_mix_banner.dart and
 * assets/shaders/mornye_banner_silk.frag).
 */

package com.prxjs.lucid.ui.screens

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.prxjs.lucid.LocalDatabase
import com.prxjs.lucid.LocalPlayerAwareWindowInsets
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.db.entities.Song
import com.prxjs.lucid.extensions.toMediaItem
import com.prxjs.lucid.playback.queues.ListQueue
import com.prxjs.lucid.ui.component.LocalMenuState
import com.prxjs.lucid.ui.ios.compat.Switch
import com.prxjs.lucid.ui.menu.SongMenu
import com.prxjs.lucid.ui.theme.LucidFontFamily
import com.prxjs.lucid.utils.dataStore
import com.prxjs.lucid.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

private val Blue = Color(0xFF0A84FF)
private val Dim = Color(0xFF8E8E93)
private val Tile = Color(0xFF2C2C2E)

private val HomeOrderKey = stringPreferencesKey("lucidHomeOrder")
private val HomeHiddenKey = stringPreferencesKey("lucidHomeHidden")
private val HomeLastCountKey = intPreferencesKey("lucidHomeLastCount")
private val HomeSwapKey = androidx.datastore.preferences.core.booleanPreferencesKey("lucidHomeSwapV1")

/** How many Quick play tiles Home shows: 10 to 14 (Settings > Appearance). */
val QuickPlayCountKey = intPreferencesKey("lucidQuickPlayCount")

private val AllSections = listOf(
    Triple("top_picks", "Top Picks for You", "Mixes made from your own library, updated daily"),
    Triple("added", "Recently added", "The newest songs in your library"),
    Triple("quick", "Quick play", "Your most played songs, one tap to play"),
    Triple("recent", "Recently Played", "Songs you played lately"),
)

private fun parse(raw: String) = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }

private fun orderedIds(raw: String): List<String> {
    val saved = parse(raw).filter { id -> AllSections.any { it.first == id } }
    return saved + AllSections.map { it.first }.filter { it !in saved }
}

// ---- Mornye banner ----

private class Palette(val start: Long, val end: Long, val glow: Long, val depth: Long)

private val Palettes = listOf(
    Palette(0xFFF7A823, 0xFFDF5F12, 0xFFFFDC55, 0xFFB8320C), // Amber
    Palette(0xFFF0507A, 0xFFAE1450, 0xFFFFA08F, 0xFF6B1258), // Rose
    Palette(0xFF7A5CF0, 0xFF3A219E, 0xFFC993FF, 0xFF1F1566), // Violet
    Palette(0xFF1F9FE0, 0xFF0D50B4, 0xFF82E4F2, 0xFF0B2E7C), // Ocean
    Palette(0xFF1CAE9C, 0xFF0F6569, 0xFF58D6C0, 0xFF1E4E4F), // Teal
    Palette(0xFFEE4A3A, 0xFF9C1D22, 0xFFFFA45C, 0xFF5E1030), // Ember
)

/** A stable number for a key (FNV-1a), so a mix keeps its colours from one day to the next. */
private fun bannerSeed(key: String): Long {
    var hash = 0x811c9dc5L
    for (c in key) hash = ((hash xor c.code.toLong()) * 0x01000193L) and 0xffffffffL
    return hash
}

/** Neighbouring banners never share a palette. */
private fun bannerSeeds(keys: List<String>): List<Long> {
    val seeds = ArrayList<Long>()
    for (k in keys) {
        var s = bannerSeed(k)
        if (seeds.isNotEmpty() && s % Palettes.size == seeds.last() % Palettes.size) s++
        seeds += s
    }
    return seeds
}

private fun titleSize(title: String, width: Float): Float {
    val longest = title.split(Regex("\\s+")).fold(1) { l, w -> max(l, w.length) }
    val line = (width - 40f) / 0.58f
    return max(11f, minOf(width * 0.17f, line / longest, line * 2.4f / title.length.coerceAtLeast(1)))
}

private const val SILK = """
uniform float uWidth; uniform float uHeight; uniform float uPhase;
uniform float3 uSeed; uniform float3 uStart; uniform float3 uEnd; uniform float3 uGlow; uniform float3 uDepth;
const float kTurn = 6.28318530718;
half4 main(float2 fragCoord) {
  float2 p = fragCoord / uWidth;
  float a = uSeed.y; float b = uSeed.z; float t = uSeed.x * uPhase;
  float2 q = p + float2(0.17 * sin(kTurn * (p.y * 0.55 + t + a)), 0.15 * cos(kTurn * (p.x * 0.60 - t + b)));
  float2 r = q + float2(0.10 * sin(kTurn * (q.y * 1.05 - 2.0 * t + b)), 0.09 * cos(kTurn * (q.x * 0.95 + t + a)));
  float angle = (0.62 + 0.5 * a) * uSeed.x;
  float s = fract(dot(r, float2(cos(angle), sin(angle))) * 1.35 + a + t);
  float soft = 0.5 + 0.5 * sin(kTurn * (r.x * 0.7 - r.y * 0.5 + b + t));
  float rise = smoothstep(0.0, 0.05 + 0.22 * soft * soft, s);
  float fold = rise * pow(1.0 - s, 2.3);
  float lit = max(smoothstep(0.55, 1.0, s), 1.0 - rise);
  float across = angle + 1.9;
  float s2 = fract(dot(r, float2(cos(across), sin(across))) * 0.75 + b - t);
  float sheet = smoothstep(0.0, 0.4, s2) * pow(1.0 - s2, 1.3);
  float3 color = mix(mix(uStart, uGlow, 0.5), uStart, 0.15 + 0.75 * sheet);
  color = mix(color, uGlow, lit * 0.4);
  color = mix(color, uEnd, min(fold * 1.25, 1.0));
  color = mix(color, uDepth, fold * fold * 0.4);
  float caption = clamp((fragCoord.y / uHeight - 0.68) / 0.32, 0.0, 1.0);
  return half4(half3(color * (1.0 - 0.26 * caption)), 1.0);
}
"""

private fun rgb(c: Long) = floatArrayOf(((c shr 16) and 0xff) / 255f, ((c shr 8) and 0xff) / 255f, (c and 0xff) / 255f)

/** The banner's colour field: flowing silk folds on Android 13+, a plain wash before that. */
private fun Modifier.silkField(seed: Long, phase: State<Float>): Modifier {
    val palette = Palettes[(seed % Palettes.size).toInt()]
    if (Build.VERSION.SDK_INT < 33) {
        return background(
            Brush.linearGradient(listOf(Color(palette.start), Color(palette.end))),
        )
    }
    return drawWithCache {
        val shader = RuntimeShader(SILK)
        shader.setFloatUniform("uWidth", size.width)
        shader.setFloatUniform("uHeight", size.height)
        val flow = if (((seed shr 3) and 1L) == 0L) 1f else -1f
        shader.setFloatUniform("uSeed", flow, ((seed shr 8) and 0xff) / 255f, ((seed shr 16) and 0xff) / 255f)
        rgb(palette.start).let { shader.setFloatUniform("uStart", it[0], it[1], it[2]) }
        rgb(palette.end).let { shader.setFloatUniform("uEnd", it[0], it[1], it[2]) }
        rgb(palette.glow).let { shader.setFloatUniform("uGlow", it[0], it[1], it[2]) }
        rgb(palette.depth).let { shader.setFloatUniform("uDepth", it[0], it[1], it[2]) }
        val brush = ShaderBrush(shader)
        onDrawBehind {
            shader.setFloatUniform("uPhase", phase.value)
            drawRect(brush)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MixBanner(mix: LibMix, seed: Long, width: Dp, phase: State<Float>, onClick: () -> Unit) {
    Box(
        Modifier.width(width).height(width * 4f / 3f).clip(RoundedCornerShape(12.dp))
            .silkField(seed, phase).clickable(onClick = onClick),
    ) {
        Text(
            "Lucid", color = Color.White.copy(alpha = 0.92f), fontFamily = LucidFontFamily, fontSize = 20.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
        )
        Text(
            mix.title, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            fontSize = titleSize(mix.title, width.value).sp, lineHeight = (titleSize(mix.title, width.value) * 1.04f).sp,
            letterSpacing = (-0.6).sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 20.dp),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text("Made for You", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (mix.subtitle.isNotEmpty()) {
                Text(mix.subtitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** An album of yours as a Top Pick: the cover fills the card and goes dark toward the caption. */
@Composable
private fun AlbumBanner(pick: AlbumPick, width: Dp, onClick: () -> Unit) {
    Box(Modifier.width(width).height(width * 4f / 3f).clip(RoundedCornerShape(12.dp)).background(Tile).clickable(onClick = onClick)) {
        AsyncImage(model = pick.cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.45f to Color.Transparent, 0.78f to Color.Black.copy(alpha = 0.55f), 1f to Color.Black.copy(alpha = 0.86f),
                ),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text("Album", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(pick.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (pick.artist.isNotEmpty()) {
                Text(pick.artist, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** What Home last showed. Coming back to Home draws this at once while the database is read again. */
private object HomeData {
    @Volatile var added: List<Song> = emptyList()
    @Volatile var top: List<Song> = emptyList()
    @Volatile var events: List<com.prxjs.lucid.db.entities.EventWithSong> = emptyList()
}

private class MixCache(val key: String, val mixes: List<LibMix>, val albums: List<AlbumPick>, val note: String)

@Volatile private var mixCache: MixCache? = null

// ---- Home ----

@Composable
fun LucidHomeScreen(navController: NavController) {
    val playerConnection = LocalPlayerConnection.current
    val database = LocalDatabase.current.get()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current

    val added by remember { database.localSongsByCreateDateAsc().onEach { HomeData.added = it } }.collectAsState(initial = HomeData.added)
    val top by remember { database.mostPlayedSongs(0L, 24).onEach { HomeData.top = it } }.collectAsState(initial = HomeData.top)
    val events by remember { database.recentEvents(4000).onEach { HomeData.events = it } }.collectAsState(initial = HomeData.events)

    val genreTags by produceState<Map<String, String>>(emptyMap()) {
        value = kotlinx.coroutines.withContext(Dispatchers.IO) { LocalGenres.load(context) }
    }

    val recent = remember(events) { events.map { it.song }.distinctBy { it.id }.take(16) }
    val newest = remember(added) { added.asReversed().take(20) }

    // How much each song was played in the last 90 days (the last two weeks count double), and before that.
    var mixNote by remember { mutableStateOf("") }
    var albumPicks by remember { mutableStateOf(emptyList<AlbumPick>()) }
    val mixes by produceState<List<LibMix>>(emptyList(), added, events, genreTags) {
        // The same library, plays and day give the same mixes, so reopening Home reuses the last ones at once.
        val cacheKey = "${added.size}/${events.size}/${events.firstOrNull()?.event?.timestamp}/${genreTags.size}/${LocalDate.now()}"
        mixCache?.let { c ->
            if (c.key == cacheKey && added.isNotEmpty()) {
                albumPicks = c.albums
                mixNote = c.note
                value = c.mixes
                return@produceState
            }
        }
        value = kotlinx.coroutines.withContext(Dispatchers.Default) {
            val now = LocalDateTime.now()
            val plays = HashMap<String, Double>()
            val past = HashMap<String, Double>()
            val justPlayed = HashSet<String>()
            for (e in events) {
                val age = ChronoUnit.DAYS.between(e.event.timestamp, now)
                val id = e.event.songId
                if (ChronoUnit.HOURS.between(e.event.timestamp, now) < 36) justPlayed.add(id)
                if (age < 90) plays[id] = (plays[id] ?: 0.0) + if (age < 14) 2.0 else 1.0
                else past[id] = (past[id] ?: 0.0) + 1.0
            }
            albumPicks = try {
                buildAlbumPicks(added, plays, justPlayed)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                emptyList()
            }
            try {
                buildLibraryMixes(added, plays, past, genreTags, justPlayed = justPlayed).also {
                    mixNote = if (it.isEmpty()) "No mix could be made from ${added.size} songs (Lucid needs 30 songs, and 20 for each mix)." else ""
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                try {
                    buildLibraryMixes(added, plays, past, emptyMap(), justPlayed = justPlayed).also {
                        mixNote = "Genre mixes were skipped (${e.javaClass.simpleName}: ${e.message})."
                    }
                } catch (e2: kotlinx.coroutines.CancellationException) {
                    throw e2
                } catch (e2: Throwable) {
                    mixNote = "Top Picks failed (${e2.javaClass.simpleName}: ${e2.message})."
                    emptyList()
                }
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(mixes, albumPicks) {
        if (added.isNotEmpty() && (mixes.isNotEmpty() || albumPicks.isNotEmpty())) {
            mixCache = MixCache(
                "${added.size}/${events.size}/${events.firstOrNull()?.event?.timestamp}/${genreTags.size}/${LocalDate.now()}",
                mixes, albumPicks, mixNote,
            )
        }
    }

    val order by rememberPreference(HomeOrderKey, "")
    val hidden by rememberPreference(HomeHiddenKey, "")
    val lastCount by rememberPreference(HomeLastCountKey, -1)
    val quickCount by rememberPreference(QuickPlayCountKey, 12)
    // Recently Played and Recently added trade places once, also in a Home order saved earlier.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        context.dataStore.edit { prefs ->
            if (prefs[HomeSwapKey] != true) {
                val raw = prefs[HomeOrderKey]
                if (!raw.isNullOrBlank()) {
                    val ids = orderedIds(raw).toMutableList()
                    val a = ids.indexOf("recent")
                    val b = ids.indexOf("added")
                    if (a >= 0 && b >= 0) {
                        ids[a] = "added"
                        ids[b] = "recent"
                        prefs[HomeOrderKey] = ids.joinToString(",")
                    }
                }
                prefs[HomeSwapKey] = true
            }
        }
    }
    val startCount = remember { lastCount }
    val newSince = if (startCount in 0 until added.size) added.size - startCount else 0

    val sizeNow by rememberUpdatedState(added.size)
    DisposableEffect(Unit) {
        onDispose {
            if (sizeNow > 0) scope.launch { context.dataStore.edit { it[HomeLastCountKey] = sizeNow } }
        }
    }

    fun play(list: List<Song>, index: Int, title: String) {
        val pc = playerConnection ?: return
        if (list.isEmpty()) return
        pc.playQueue(ListQueue(title = title, items = list.map { it.toMediaItem() }, startIndex = index))
    }

    fun openMenu(song: Song) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
            SongMenu(originalSong = song, navController = navController, onDismiss = menuState::dismiss)
        }
    }

    val rawPhase = rememberInfiniteTransition(label = "silk").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Restart), label = "silkPhase",
    )
    // The silk drifts slowly, so the banners are redrawn about 20 times a second, not on every frame.
    val phase = remember { derivedStateOf { (rawPhase.value * 440f).toInt() / 440f } }
    val seeds = remember(mixes) { bannerSeeds(mixes.map { "${it.kind}/${it.key}" }) }
    val bannerWidth = min(LocalConfiguration.current.screenWidthDp * 0.61f, 280f).dp

    val hiddenSet = parse(hidden).toSet()
    val inset = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    LucidBackdrop(Color.Black) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = maxOf(inset.calculateTopPadding(), 116.dp), bottom = inset.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "sub") {
            Text(
                if (newSince > 0) "$newSince songs added since your last visit" else "${added.size} songs in your library",
                color = Dim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        orderedIds(order).filter { it !in hiddenSet }.forEach { id ->
            when (id) {
                "top_picks" -> if (mixes.isEmpty() && mixNote.isNotEmpty() && added.isNotEmpty()) item(key = id) {
                    Header("Top Picks for You")
                    Text(mixNote, color = Dim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
                } else if (mixes.isNotEmpty() || albumPicks.isNotEmpty()) item(key = id) {
                    Header("Top Picks for You")
                    // Mixes and albums take turns, as Mornye's Top Picks do.
                    val picks = remember(mixes, albumPicks) {
                        val out = ArrayList<Any>()
                        var a = 0
                        mixes.forEachIndexed { i, m ->
                            out += m
                            if (i % 2 == 1 || mixes.size == 1) albumPicks.getOrNull(a++)?.let { out += it }
                        }
                        while (a < albumPicks.size) out += albumPicks[a++]
                        out
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        itemsIndexed(picks) { i, p ->
                            if (p is LibMix) {
                                MixBanner(p, seeds.getOrElse(mixes.indexOf(p)) { 0L }, bannerWidth, phase) {
                                    // A mix opens to its songs first; Play and Shuffle are on that page.
                                    MixHolder.current = p
                                    navController.navigate("lucid_mix")
                                }
                            } else if (p is AlbumPick) {
                                AlbumBanner(p, bannerWidth) { navController.navigate("album/${p.id}") }
                            }
                        }
                    }
                    if (mixNote.isNotEmpty()) Text(mixNote, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp))
                }
                "recent" -> if (recent.isNotEmpty()) item(key = id) {
                    Header("Recently Played")
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(recent) { i, s -> SongCard(s, onLong = { openMenu(s) }) { play(recent, i, "Recently Played") } }
                    }
                }
                "quick" -> if (top.isNotEmpty()) item(key = id) {
                    Header("Quick play")
                    // Three rows. The most played songs come first and newer songs fill in when fewer are played.
                    // A count that does not fill the last column ends with an "All songs" tile.
                    val shown = remember(top, newest, quickCount) {
                        (top + newest.filter { n -> top.none { it.id == n.id } }).take(quickCount.coerceIn(9, 15))
                    }
                    val cells = (shown.size + 2) / 3 * 3
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(cells / 3) { ci ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (ri in 0..2) {
                                    val idx = ci * 3 + ri
                                    if (idx < shown.size) {
                                        val s = shown[idx]
                                        QuickTile(s, onLong = { openMenu(s) }) { play(shown, idx, "Quick play") }
                                    } else if (idx > shown.size) {
                                        Spacer(Modifier.width(104.dp).height(120.dp))
                                    } else {
                                        Box(
                                            Modifier.width(104.dp).height(120.dp).clip(RoundedCornerShape(10.dp)).background(Tile)
                                                .clickable { navController.navigate("library") },
                                            contentAlignment = Alignment.Center,
                                        ) { Text("All songs", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                            }
                        }
                    }
                }
                "added" -> if (newest.isNotEmpty()) item(key = id) {
                    Header("Recently added")
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(newest) { i, s -> SongCard(s, onLong = { openMenu(s) }) { play(newest, i, "Recently added") } }
                        item {
                            Column(
                                Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)).background(Tile)
                                    .clickable { navController.navigate("library") }.padding(14.dp),
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Text("Library", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text("${added.size} tracks", color = Dim, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        item(key = "edit") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "☰  Edit Home", color = Blue, fontSize = 15.sp,
                    modifier = Modifier.clickable { navController.navigate("lucid/edit_home") }.padding(12.dp),
                )
            }
        }
    }
    }
}

@Composable
private fun Header(t: String) =
    Text(t, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, bottom = 10.dp))

@Composable
private fun Art(s: Song, size: Dp, corner: Dp) =
    AsyncImage(
        model = s.song.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(RoundedCornerShape(corner)).background(Tile),
    )

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongCard(s: Song, onLong: () -> Unit, onClick: () -> Unit) =
    Column(Modifier.width(150.dp).combinedClickable(onClick = onClick, onLongClick = onLong)) {
        Art(s, 150.dp, 14.dp)
        Text(s.song.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(s.artists.joinToString(", ") { it.name }, color = Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickTile(s: Song, onLong: () -> Unit, onClick: () -> Unit) =
    Column(Modifier.width(104.dp).combinedClickable(onClick = onClick, onLongClick = onLong)) {
        Art(s, 104.dp, 10.dp)
        Text(s.song.title, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

@Composable
fun LucidEditHomeScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val order by rememberPreference(HomeOrderKey, "")
    val hidden by rememberPreference(HomeHiddenKey, "")
    val ids = orderedIds(order)
    val hiddenSet = parse(hidden).toSet()

    fun save(newOrder: List<String>, newHidden: Set<String>) = scope.launch {
        context.dataStore.edit {
            it[HomeOrderKey] = newOrder.joinToString(",")
            it[HomeHiddenKey] = newHidden.joinToString(",")
        }
    }

    LucidGlassPage {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).lucidGlass(RoundedCornerShape(19.dp)).clickable { navController.navigateUp() },
                    contentAlignment = Alignment.Center,
                ) { Text("‹", color = Color.White, fontSize = 24.sp) }
                Spacer(Modifier.width(12.dp))
                Text("Edit Home", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text("Use the arrows to reorder. A section with nothing to show stays off Home.", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
            ids.forEachIndexed { i, id ->
                val (_, title, sub) = AllSections.first { it.first == id }
                Row(
                    Modifier.fillMaxWidth().lucidGlass(RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Color.White, fontSize = 16.sp)
                        Text(sub, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                    Text("▲", color = if (i > 0) Blue else Dim, fontSize = 18.sp, modifier = Modifier.clickable(enabled = i > 0) {
                        val l = ids.toMutableList(); l.add(i - 1, l.removeAt(i)); save(l, hiddenSet)
                    }.padding(8.dp))
                    Text("▼", color = if (i < ids.lastIndex) Blue else Dim, fontSize = 18.sp, modifier = Modifier.clickable(enabled = i < ids.lastIndex) {
                        val l = ids.toMutableList(); l.add(i + 1, l.removeAt(i)); save(l, hiddenSet)
                    }.padding(8.dp))
                    Switch(checked = id !in hiddenSet, onCheckedChange = { on -> save(ids, if (on) hiddenSet - id else hiddenSet + id) })
                }
            }
            Text(
                "Reset Home", color = Color(0xFFFF453A), fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth().lucidGlass(RoundedCornerShape(20.dp))
                    .clickable { save(emptyList(), emptySet()) }.padding(16.dp),
            )
        }
    }
}
