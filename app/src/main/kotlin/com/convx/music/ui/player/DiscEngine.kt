/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.convx.music.ui.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max

/** A whole song as 16-bit stereo samples, held in memory so it can be played in any direction. */
class DiscPcm(val data: ShortArray, val frames: Int, val sampleRate: Int)

private const val MAX_SECONDS = 600L

/** Why the last decode failed, shown on the Disc Mode screen. */
@Volatile
var lastDiscError: String = ""

/** Decodes up to the first ten minutes of the song at [uri], or returns null if it cannot be read. */
suspend fun decodeDiscPcm(context: Context, uri: Uri): DiscPcm? = withContext(Dispatchers.Default) {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var inputFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                trackIndex = i
                inputFormat = format
                break
            }
        }
        val format = inputFormat ?: run { lastDiscError = "no audio track found"; return@withContext null }
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext null
        extractor.selectTrack(trackIndex)

        val decoder = MediaCodec.createDecoderByType(mime)
        codec = decoder
        decoder.configure(format, null, null, 0)
        decoder.start()

        val info = MediaCodec.BufferInfo()
        val limitUs = MAX_SECONDS * 1_000_000L
        var channels = 2
        var floatPcm = false
        var rate = 44100
        var frames = 0
        var maxFrames = Int.MAX_VALUE
        val estSeconds = if (format.containsKey(MediaFormat.KEY_DURATION)) minOf(format.getLong(MediaFormat.KEY_DURATION) / 1_000_000L, MAX_SECONDS) else 240L
        val estRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
        var data = ShortArray(((estSeconds + 2) * estRate * 2).toInt().coerceAtLeast(1 shl 20))
        var inputDone = false
        var outputDone = false
        var idle = 0

        fun readOutputFormat() {
            val out = decoder.outputFormat
            channels = if (out.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) max(1, out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)) else 2
            floatPcm = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            rate = if (out.containsKey(MediaFormat.KEY_SAMPLE_RATE)) out.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            maxFrames = (rate * MAX_SECONDS).toInt()
        }

        fun room(extraFrames: Int) {
            val needed = (frames + extraFrames) * 2
            if (needed > data.size) data = data.copyOf(max(data.size + data.size / 4, needed))
        }

        var formatRead = false
        while (!outputDone) {
            ensureActive()
            var worked = false
            while (!inputDone) {
                val inputIndex = decoder.dequeueInputBuffer(0)
                if (inputIndex < 0) break
                val inputBuffer = decoder.getInputBuffer(inputIndex)
                val size = if (inputBuffer != null) extractor.readSampleData(inputBuffer, 0) else -1
                if (size < 0 || extractor.sampleTime > limitUs) {
                    decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    inputDone = true
                } else {
                    decoder.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
                worked = true
            }
            while (true) {
                val outputIndex = decoder.dequeueOutputBuffer(info, if (worked) 0L else 3_000L)
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    readOutputFormat()
                    formatRead = true
                    worked = true
                    continue
                }
                if (outputIndex < 0) {
                    if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone && !worked) {
                        if (++idle > 1000) outputDone = true
                    }
                    break
                }
                idle = 0
                worked = true
                val buffer = decoder.getOutputBuffer(outputIndex)
                if (buffer != null && info.size > 0) {
                    if (!formatRead) {
                        readOutputFormat()
                        formatRead = true
                    }
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)
                    buffer.order(ByteOrder.LITTLE_ENDIAN)
                    if (floatPcm) {
                        val samples = FloatArray(info.size / 4)
                        buffer.asFloatBuffer().get(samples)
                        val count = samples.size / channels
                        room(count)
                        for (k in 0 until count) {
                            val l = samples[k * channels]
                            val r = if (channels > 1) samples[k * channels + 1] else l
                            data[frames * 2] = (l * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                            data[frames * 2 + 1] = (r * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                            frames++
                        }
                    } else {
                        val samples = ShortArray(info.size / 2)
                        buffer.asShortBuffer().get(samples)
                        val count = samples.size / channels
                        room(count)
                        for (k in 0 until count) {
                            val l = samples[k * channels]
                            val r = if (channels > 1) samples[k * channels + 1] else l
                            data[frames * 2] = l
                            data[frames * 2 + 1] = r
                            frames++
                        }
                    }
                }
                decoder.releaseOutputBuffer(outputIndex, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || frames >= maxFrames) {
                    outputDone = true
                    break
                }
            }
        }
        if (frames < 1000) { lastDiscError = "decoded almost nothing"; null } else DiscPcm(data, frames, rate)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Throwable) {
        lastDiscError = e.javaClass.simpleName + (e.message?.let { ": " + it.take(60) } ?: "")
        null
    } finally {
        try {
            codec?.stop()
        } catch (_: Exception) {
        }
        try {
            codec?.release()
        } catch (_: Exception) {
        }
        extractor.release()
    }
}

/**
 * Plays a decoded song through its own audio track so it can run at any speed, forwards or
 * backwards, like a record under a hand. The platter's speed follows [touchRate] while
 * [touching]; otherwise the song runs at normal speed when [playing] and stops when not.
 * Speed changes are smoothed over a few milliseconds so they never click.
 */
class DiscEngine(private val pcm: DiscPcm) {
    private val lock = Any()
    private var track: AudioTrack? = null
    private var thread: Thread? = null
    private var pos = 0.0
    private var rate = 0f
    private var loopStart = 0.0
    private var loopEnd = 0.0

    @Volatile private var running = false

    @Volatile private var looping = false

    /** The speed the song is actually moving at: 1 is normal, negative is backwards. */
    @Volatile var currentRate = 0f
        private set

    @Volatile var playing = false

    @Volatile var touching = false

    /** Platter speed while touched, in multiples of normal speed. */
    @Volatile var touchRate = 0f

    @Volatile var touchStamp = 0L

    val sampleRate: Int get() = pcm.sampleRate
    val durationMs: Long get() = pcm.frames * 1000L / pcm.sampleRate
    val positionMs: Long get() = synchronized(lock) { (pos * 1000.0 / pcm.sampleRate).toLong() }

    fun start(positionMs: Long, play: Boolean) {
        if (running) return
        synchronized(lock) {
            pos = (positionMs * pcm.sampleRate / 1000.0).coerceIn(0.0, (pcm.frames - 2).toDouble())
            rate = 0f
        }
        playing = play
        val minBuffer = AudioTrack.getMinBufferSize(
            pcm.sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val created = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(pcm.sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setBufferSizeInBytes(max(minBuffer, BLOCK * 4 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        track = created
        running = true
        created.play()
        thread = Thread({ run(created) }, "DiscEngine").also { it.start() }
    }

    /** Loops the last [lengthFrames] frames until [endLoop], for the beat repeat pads. */
    fun beginLoop(lengthFrames: Int) {
        synchronized(lock) {
            loopEnd = pos
            loopStart = max(0.0, pos - lengthFrames)
            pos = loopStart
            looping = true
        }
    }

    fun endLoop() {
        looping = false
    }

    fun stop() {
        running = false
        try {
            thread?.join(400)
        } catch (_: InterruptedException) {
        }
        try {
            track?.stop()
        } catch (_: Exception) {
        }
        track?.release()
        track = null
        thread = null
    }

    private fun run(audio: AudioTrack) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val out = ShortArray(BLOCK * 2)
        val data = pcm.data
        val last = (pcm.frames - 2).toDouble()
        while (running) {
            val now = SystemClock.uptimeMillis()
            val target = when {
                looping -> 1f
                touching -> if (now - touchStamp > TOUCH_IDLE_MS) 0f else touchRate
                playing -> 1f
                else -> 0f
            }
            synchronized(lock) {
                for (f in 0 until BLOCK) {
                    rate += (target - rate) * SMOOTHING
                    pos += rate
                    if (looping && pos >= loopEnd) pos -= (loopEnd - loopStart)
                    if (pos < 0.0) {
                        pos = 0.0
                        rate = 0f
                    }
                    if (pos > last) {
                        pos = last
                        rate = 0f
                    }
                    val i = pos.toInt()
                    val frac = (pos - i).toFloat()
                    val a = i * 2
                    val l = data[a] + (data[a + 2] - data[a]) * frac
                    val r = data[a + 1] + (data[a + 3] - data[a + 1]) * frac
                    // A record at a standstill is silent, so fade out as the speed nears zero.
                    val speed = abs(rate)
                    val gain = if (speed < FADE_BELOW) speed / FADE_BELOW else 1f
                    out[f * 2] = (l * gain).toInt().coerceIn(-32768, 32767).toShort()
                    out[f * 2 + 1] = (r * gain).toInt().coerceIn(-32768, 32767).toShort()
                }
                currentRate = rate
            }
            audio.write(out, 0, out.size)
        }
    }

    private companion object {
        const val BLOCK = 256
        const val SMOOTHING = 0.003f
        const val FADE_BELOW = 0.03f
        const val TOUCH_IDLE_MS = 60L
    }
}
