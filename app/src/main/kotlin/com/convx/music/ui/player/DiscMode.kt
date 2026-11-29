package com.convx.music.ui.player

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.PlaybackParameters
import coil3.compose.AsyncImage
import com.convx.music.playback.PlayerConnection
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Flip [visible] from anywhere (the player's "more" menu does) to open Disc Mode. */
object DiscModeState {
    var visible by mutableStateOf(false)
}

/** Hosts the full-screen turntable. Call once, high in the UI tree, next to the app content. */
@Composable
fun DiscModeHost(playerConnection: PlayerConnection?) {
    if (!DiscModeState.visible || playerConnection == null) return
    Dialog(
        onDismissRequest = { DiscModeState.visible = false },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        DiscModeScreen(playerConnection) { DiscModeState.visible = false }
    }
}

private enum class DiscTouchMode(val label: String) {
    SCRUB("Silent scrub"),
    SCRATCH("Scratch"),
}

/** One full turn of the platter moves the song by this much, like a 33 rpm record. */
private const val MS_PER_REVOLUTION = 1800f
private const val IDLE_DEGREES_PER_SECOND = 200f
private const val SEEK_INTERVAL_MS = 45L
private const val SCRATCH_BURST_MS = 90L

private fun PlayerConnection.exo() = runCatching { player }.getOrNull()

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
private fun DiscModeScreen(pc: PlayerConnection, onClose: () -> Unit) {
    val meta by pc.mediaMetadata.collectAsState()
    val playing by pc.isPlaying.collectAsState()
    val scope = rememberCoroutineScope()

    var touchMode by remember { mutableStateOf(DiscTouchMode.SCRATCH) }
    var angle by remember { mutableFloatStateOf(0f) }
    var touching by remember { mutableStateOf(false) }
    var repeating by remember { mutableStateOf<Int?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var bpm by remember { mutableFloatStateOf(120f) }
    val taps = remember { mutableListOf<Long>() }

    LaunchedEffect(Unit) {
        while (true) {
            pc.exo()?.let { position = it.currentPosition.coerceAtLeast(0L) }
            delay(100)
        }
    }

    // The record turns by itself while music plays and nobody is holding it.
    LaunchedEffect(playing, touching) {
        if (playing && !touching) {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                angle = (angle + (now - last) / 1e9f * IDLE_DEGREES_PER_SECOND) % 360f
                last = now
            }
        }
    }

    val durationMs = (meta?.duration ?: 0) * 1000L

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0D))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("DISC MODE", color = Color(0xFFFF6A3D), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
            Text(
                "✕",
                color = Color.White,
                fontSize = 22.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        Text(
            meta?.title.orEmpty(),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            meta?.artists?.joinToString { it.name }.orEmpty(),
            color = Color(0xFFAAAAAA),
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Disc(
                artwork = meta?.thumbnailUrl,
                angle = angle,
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .aspectRatio(1f)
                    .pointerInput(touchMode) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val exo = pc.exo()
                            val wasPlaying = exo?.playWhenReady == true
                            val originalParams = exo?.playbackParameters ?: PlaybackParameters.DEFAULT
                            val scratch = touchMode == DiscTouchMode.SCRATCH
                            touching = true
                            // A hand on the record stops it, as on a real deck.
                            exo?.pause()
                            var previous = atan2(down.position.y - center.y, down.position.x - center.x)
                            var lastTime = down.uptimeMillis
                            var velocity = 0f
                            var pendingMs = 0f
                            var lastSeek = 0L
                            var idle: Job? = null
                            var lastSpeed = 1f
                            do {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (change.pressed) {
                                    val current = atan2(change.position.y - center.y, change.position.x - center.x)
                                    var delta = Math.toDegrees((current - previous).toDouble()).toFloat()
                                    if (delta > 180f) delta -= 360f
                                    if (delta < -180f) delta += 360f
                                    previous = current
                                    angle += delta
                                    val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L)
                                    lastTime = change.uptimeMillis
                                    velocity = velocity * 0.6f + (delta / dt * 1000f) * 0.4f
                                    pendingMs += delta / 360f * MS_PER_REVOLUTION
                                    val e = pc.exo()
                                    if (scratch && e != null) {
                                        if (velocity > 20f) {
                                            // Forward: the song runs faster and higher-pitched, like a pushed record.
                                            val speed = (velocity / IDLE_DEGREES_PER_SECOND).coerceIn(0.25f, 4f)
                                            if (kotlin.math.abs(speed - lastSpeed) > 0.08f) {
                                                e.playbackParameters = PlaybackParameters(speed, speed)
                                                lastSpeed = speed
                                            }
                                            e.play()
                                            pendingMs = 0f
                                        } else if (velocity < -20f) {
                                            // Backward: hop back in small steps while playing, so it replays chunks.
                                            if (lastSpeed != 1f) {
                                                e.playbackParameters = PlaybackParameters(1f, 1f)
                                                lastSpeed = 1f
                                            }
                                            val now = SystemClock.uptimeMillis()
                                            if (now - lastSeek >= 110L) {
                                                pc.seekTo((e.currentPosition + pendingMs.toLong()).coerceAtLeast(0L))
                                                pendingMs = 0f
                                                lastSeek = now
                                            }
                                            e.play()
                                        } else {
                                            e.pause()
                                        }
                                    } else if (e != null) {
                                        // Silent scrub: just move the playhead.
                                        val now = SystemClock.uptimeMillis()
                                        if (now - lastSeek >= SEEK_INTERVAL_MS && pendingMs != 0f) {
                                            val target = (e.currentPosition + pendingMs.toLong())
                                                .coerceIn(0L, if (durationMs > 0) durationMs else Long.MAX_VALUE)
                                            pc.seekTo(target)
                                            pendingMs = 0f
                                            lastSeek = now
                                        }
                                    }
                                    // Holding the record still stops the sound.
                                    idle?.cancel()
                                    idle = scope.launch {
                                        delay(120)
                                        pc.exo()?.pause()
                                    }
                                    change.consume()
                                }
                            } while (change.pressed)
                            idle?.cancel()
                            touching = false
                            pc.exo()?.playbackParameters = originalParams
                            if (wasPlaying) pc.exo()?.play() else pc.exo()?.pause()
                        }
                    },
            )
        }

        Text(
            "${formatTime(position)}  /  ${formatTime(durationMs)}",
            color = Color(0xFFAAAAAA),
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 10.dp),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DiscTouchMode.entries.forEach { m ->
                Chip(m.label, selected = touchMode == m) { touchMode = m }
            }
        }

        Text(
            "BEAT REPEAT  ·  hold a pad",
            color = Color(0xFF888888),
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 8, 16).forEach { denominator ->
                Pad(
                    label = "1/$denominator",
                    active = repeating == denominator,
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(denominator, bpm) {
                            detectTapGestures(
                                onPress = {
                                    val exo = pc.exo() ?: return@detectTapGestures
                                    // 1/4 note = one beat, 1/8 = half a beat, 1/16 = a quarter of a beat.
                                    val lengthMs = (60000f / bpm * 4f / denominator).coerceAtLeast(40f)
                                    val start = (exo.currentPosition - lengthMs.toLong()).coerceAtLeast(0L)
                                    exo.play()
                                    repeating = denominator
                                    val job = scope.launch {
                                        while (isActive) {
                                            pc.seekTo(start)
                                            delay(lengthMs.toLong())
                                        }
                                    }
                                    tryAwaitRelease()
                                    job.cancel()
                                    repeating = null
                                },
                            )
                        },
                )
            }
        }
        Row(
            Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Chip("−", selected = false) { bpm = (bpm - 1f).coerceAtLeast(60f) }
            Text("${bpm.roundToInt()} BPM", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Chip("+", selected = false) { bpm = (bpm + 1f).coerceAtMost(200f) }
            Chip("TAP", selected = false) {
                val now = SystemClock.uptimeMillis()
                if (taps.isNotEmpty() && now - taps.last() > 2000) taps.clear()
                taps.add(now)
                if (taps.size > 5) taps.removeAt(0)
                if (taps.size >= 2) {
                    val avg = (taps.last() - taps.first()).toFloat() / (taps.size - 1)
                    bpm = (60000f / avg).coerceIn(60f, 200f)
                }
            }
        }

        Row(
            Modifier.padding(top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Text("⏮", color = Color.White, fontSize = 30.sp, modifier = Modifier.clip(CircleShape).clickable { pc.seekToPrevious() }.padding(10.dp))
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(Color.White).clickable { pc.togglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (playing) "❚❚" else "▶", color = Color.Black, fontSize = 22.sp)
            }
            Text("⏭", color = Color.White, fontSize = 30.sp, modifier = Modifier.clip(CircleShape).clickable { pc.seekToNext() }.padding(10.dp))
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.Black else Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(0xFFFF6A3D) else Color(0xFF26262B))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun Pad(label: String, active: Boolean, modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color(0xFFFF6A3D) else Color(0xFF26262B))
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (active) Color.Black else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Disc(artwork: String?, angle: Float, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().rotate(angle), contentAlignment = Alignment.Center) {
            // Vinyl: black body, fine grooves, then the cover as the centre label.
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(Color(0xFF111114), radius = r)
                var ring = r * 0.97f
                while (ring > r * 0.36f) {
                    drawCircle(Color(0x22FFFFFF), radius = ring, style = Stroke(width = 1f))
                    ring -= r * 0.022f
                }
                drawCircle(Color(0x33FFFFFF), radius = r, style = Stroke(width = 3f))
                // A bright notch so the turning is visible even when the cover is plain.
                drawLine(Color(0x55FFFFFF), Offset(center.x, center.y - r * 0.97f), Offset(center.x, center.y - r * 0.80f), strokeWidth = 6f)
            }
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(0.38f).clip(CircleShape),
            )
            Box(Modifier.size(14.dp).clip(CircleShape).background(Color(0xFF0B0B0D)))
        }
    }
}
