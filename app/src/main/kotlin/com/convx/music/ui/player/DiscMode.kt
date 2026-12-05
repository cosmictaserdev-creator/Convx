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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.convx.music.utils.dataStore
import kotlinx.coroutines.flow.first
import coil3.compose.AsyncImage
import com.convx.music.playback.PlayerConnection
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

/** The disc turns this many degrees a second at normal speed, like a 33 rpm record. */
private const val IDLE_DEGREES_PER_SECOND = 200f

private fun PlayerConnection.exo() = runCatching { player }.getOrNull()

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

/** Gives the song back to the normal player at the spot the disc left it. */
private fun handBack(pc: PlayerConnection, engine: DiscEngine) {
    val position = engine.positionMs
    val wasPlaying = engine.playing
    engine.stop()
    val exo = pc.exo() ?: return
    exo.seekTo(position)
    if (wasPlaying) exo.play() else exo.pause()
}

@Composable
private fun DiscModeScreen(pc: PlayerConnection, onClose: () -> Unit) {
    val context = LocalContext.current
    val meta by pc.mediaMetadata.collectAsState()
    val scope = rememberCoroutineScope()

    var engine by remember { mutableStateOf<DiscEngine?>(null) }
    var status by remember { mutableStateOf("Loading song…") }
    var wantPlay by remember { mutableStateOf(pc.exo()?.playWhenReady == true) }
    var enginePlaying by remember { mutableStateOf(wantPlay) }
    var angle by remember { mutableFloatStateOf(0f) }
    var touching by remember { mutableStateOf(false) }
    var repeating by remember { mutableStateOf<Int?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var shownRate by remember { mutableFloatStateOf(0f) }
    var bpm by remember { mutableFloatStateOf(120f) }
    val taps = remember { mutableListOf<Long>() }
    val latestEngine = rememberUpdatedState(engine)

    // Load the song into the disc's own player whenever the song changes.
    val mediaId = meta?.id
    LaunchedEffect(mediaId) {
        engine?.stop()
        engine = null
        val id = mediaId ?: return@LaunchedEffect
        if (!(id.startsWith("content://") || id.startsWith("file://"))) {
            status = "Disc Mode needs a song stored on this device"
            return@LaunchedEffect
        }
        status = "Loading song…"
        val pcm = decodeDiscPcm(context, id.toUri())
        if (pcm == null) {
            status = "Couldn't read this song" + if (lastDiscError.isNotBlank()) "\n($lastDiscError)" else ""
            return@LaunchedEffect
        }
        val exo = pc.exo() ?: return@LaunchedEffect
        val startMs = exo.currentPosition
        // From here the disc's player is the one you hear; the normal player waits paused.
        exo.pause()
        val created = DiscEngine(pcm)
        created.start(startMs, wantPlay)
        engine = created
        enginePlaying = wantPlay
        status = ""
    }

    DisposableEffect(Unit) {
        onDispose { latestEngine.value?.let { handBack(pc, it) } }
    }

    LaunchedEffect(engine) {
        val e = engine ?: return@LaunchedEffect
        while (true) {
            position = e.positionMs
            shownRate = e.currentRate
            kotlinx.coroutines.delay(50)
        }
    }

    // The disc turns with the song when nobody is holding it.
    LaunchedEffect(engine) {
        val e = engine ?: return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            if (!touching) angle = (angle + e.currentRate * IDLE_DEGREES_PER_SECOND * (now - last) / 1e9f) % 360f
            last = now
        }
    }

    // Beat haptics. The normal player waits paused while the disc plays, so the disc fires them itself.
    LaunchedEffect(engine, mediaId) {
        val e = engine ?: return@LaunchedEffect
        val id = mediaId ?: return@LaunchedEffect
        val prefs = context.dataStore.data.first()
        if (prefs[com.convx.music.constants.MusicHapticsKey] != true) return@LaunchedEffect
        val strength = prefs[com.convx.music.constants.MusicHapticsStrengthKey] ?: 0.5f
        val sensitivity = prefs[com.convx.music.constants.MusicHapticsSensitivityKey] ?: 0.5f
        val track = com.convx.music.playback.haptics.analyzeHaptics(context, id.toUri())
            ?.select(sensitivity) ?: return@LaunchedEffect
        val motor = discVibrator(context) ?: return@LaunchedEffect
        val gain = 0.4f + 1.2f * strength.coerceIn(0f, 1f)
        var next = track.indexAt(e.positionMs)
        var lastPos = e.positionMs
        var lastTick = angle
        while (true) {
            kotlinx.coroutines.delay(10)
            val pos = e.positionMs
            val rate = e.currentRate
            if (kotlin.math.abs(pos - lastPos) > 300 || rate < 0.3f) next = track.indexAt(pos)
            lastPos = pos
            if (rate >= 0.3f) {
                while (next < track.size && track.times[next] <= pos + 14) {
                    if (track.times[next] >= pos - 40) {
                        discPulse(motor, (track.intensity[next] / 255f * gain).coerceIn(0f, 1f), track.sharpness[next] / 255f, false)
                    }
                    next++
                }
            }
            // Scratching: a soft tick for every few degrees the platter turns under your finger.
            val a = angle
            val moved = ((a - lastTick + 540f) % 360f) - 180f
            if (touching && kotlin.math.abs(moved) >= 14f) {
                discPulse(motor, (0.35f * gain).coerceIn(0f, 1f), 0.9f, true)
                lastTick = a
            } else if (!touching) {
                lastTick = a
            }
        }
    }

    val durationMs = engine?.durationMs ?: ((meta?.duration ?: 0) * 1000L)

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
                    .pointerInput(engine) {
                        val e = engine ?: return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val center = Offset(size.width / 2f, size.height / 2f)
                            // A hand on the record stops it, as on a real deck.
                            touching = true
                            e.touchRate = 0f
                            e.touchStamp = SystemClock.uptimeMillis()
                            e.touching = true
                            var previous = atan2(down.position.y - center.y, down.position.x - center.x)
                            var lastTime = down.uptimeMillis
                            var velocity = 0f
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
                                    velocity = velocity * 0.5f + (delta / dt * 1000f) * 0.5f
                                    // The song moves exactly as fast and as far as your finger turns the disc.
                                    e.touchRate = (velocity / IDLE_DEGREES_PER_SECOND).coerceIn(-8f, 8f)
                                    e.touchStamp = SystemClock.uptimeMillis()
                                    change.consume()
                                }
                            } while (change.pressed)
                            e.touching = false
                            touching = false
                        }
                    },
            )
            if (status.isNotEmpty()) {
                Text(
                    status,
                    color = Color.White,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        Text(
            "${formatTime(position)}  /  ${formatTime(durationMs)}    ×${"%.2f".format(shownRate)}",
            color = Color(0xFFAAAAAA),
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        Text(
            "BEAT REPEAT  ·  hold a pad",
            color = Color(0xFF888888),
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 8, 16).forEach { denominator ->
                Pad(
                    label = "1/$denominator",
                    active = repeating == denominator,
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(denominator, bpm, engine) {
                            detectTapGestures(
                                onPress = {
                                    val e = engine ?: return@detectTapGestures
                                    // 1/4 note = one beat, 1/8 = half a beat, 1/16 = a quarter of a beat.
                                    val seconds = 60f / bpm * 4f / denominator
                                    e.beginLoop((seconds * e.sampleRate).toInt().coerceAtLeast(200))
                                    repeating = denominator
                                    tryAwaitRelease()
                                    e.endLoop()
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
            Chip("−") { bpm = (bpm - 1f).coerceAtLeast(60f) }
            Text("${bpm.roundToInt()} BPM", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Chip("+") { bpm = (bpm + 1f).coerceAtMost(200f) }
            Chip("TAP") {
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
                Modifier.size(64.dp).clip(CircleShape).background(Color.White).clickable {
                    val e = engine
                    if (e != null) {
                        e.playing = !e.playing
                        wantPlay = e.playing
                        enginePlaying = e.playing
                    } else {
                        wantPlay = !wantPlay
                        enginePlaying = wantPlay
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (enginePlaying) "❚❚" else "▶", color = Color.Black, fontSize = 22.sp)
            }
            Text("⏭", color = Color.White, fontSize = 30.sp, modifier = Modifier.clip(CircleShape).clickable { pc.seekToNext() }.padding(10.dp))
        }
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF26262B))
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


private fun discVibrator(context: android.content.Context): android.os.Vibrator? =
    if (android.os.Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
    }

private fun discPulse(motor: android.os.Vibrator, intensity: Float, sharpness: Float, tick: Boolean) {
    if (!motor.hasVibrator() || intensity <= 0f) return
    runCatching {
        var effect: android.os.VibrationEffect? = null
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val primitive = when {
                tick -> android.os.VibrationEffect.Composition.PRIMITIVE_TICK
                sharpness < 0.5f -> android.os.VibrationEffect.Composition.PRIMITIVE_THUD
                else -> android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
            }
            if (motor.areAllPrimitivesSupported(primitive)) {
                effect = android.os.VibrationEffect.startComposition().addPrimitive(primitive, intensity).compose()
            }
        }
        if (effect == null) {
            effect = if (motor.hasAmplitudeControl()) {
                android.os.VibrationEffect.createOneShot(
                    if (tick) 10L else (20 + 20 * (1 - sharpness)).toLong(),
                    (70 + (255 - 70) * intensity).toInt().coerceIn(70, 255),
                )
            } else if (intensity >= 0.3f) {
                android.os.VibrationEffect.createOneShot(if (tick) 12L else (25 + 25 * intensity).toLong(), android.os.VibrationEffect.DEFAULT_AMPLITUDE)
            } else {
                return
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            motor.vibrate(effect, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_MEDIA))
        } else {
            @Suppress("DEPRECATION")
            motor.vibrate(
                effect,
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
        }
    }
}
