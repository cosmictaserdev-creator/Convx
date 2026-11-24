/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.playback

import androidx.media3.common.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.time.TimeSource

/** A short gain envelope for manual transport commands, on the player's application thread. */
internal class TransportFade(
    private val scope: CoroutineScope,
    private val player: () -> Player,
    private val onManualTransport: () -> Unit,
    private val onGainChanged: (Float) -> Unit,
    private val onError: (Exception) -> Unit,
    private val fadesEnabled: () -> Boolean,
) {
    private var job: Job? = null
    private var generation = 0L
    private var gain = 1f
    private var playTarget: Boolean? = null
    private var queuedSeeks: ArrayDeque<(Player) -> Unit>? = null

    val isRunning: Boolean get() = playTarget != null

    fun toggle() = setPlaying(!(playTarget ?: player().playWhenReady))

    fun setPlaying(playing: Boolean) {
        if (playing) {
            start(playing = true) { target ->
                if (!target.isPlaying) setGain(0f)
                when (target.playbackState) {
                    Player.STATE_IDLE -> target.prepare()
                    Player.STATE_ENDED -> if (target.currentMediaItem != null) {
                        target.seekTo(target.currentMediaItemIndex, 0)
                    }
                }
                target.play()
                fadeInWhenPlaying(target)
            }
        } else {
            fadeOut { it.pause() }
        }
    }

    fun stop() = fadeOut { it.stop() }

    fun fadeInCurrentTrack() = start(playing = true, muteBeforeLaunch = true) { target ->
        target.play()
        fadeInWhenPlaying(target)
    }

    private fun fadeOut(action: (Player) -> Unit) = start(playing = false) { target ->
        if (target.isPlaying) rampTo(0f, FADE_OUT_MS)
        action(target)
    }

    fun seek(playAfterSeek: Boolean? = null, action: (Player) -> Unit) {
        queuedSeeks?.let {
            it.addLast(action)
            return
        }
        val seeks = ArrayDeque(listOf(action))
        val resume = playAfterSeek ?: playTarget ?: player().playWhenReady
        start(playing = resume, seeks = seeks) { target ->
            if (target.isPlaying) rampTo(0f, FADE_OUT_MS)
            setGain(0f)
            queuedSeeks = null
            for (seek in seeks) seek(target)
            if (resume) {
                target.play()
                fadeInWhenPlaying(target)
            } else if (target.playWhenReady) {
                target.pause()
            }
        }
    }

    fun onPausedExternally() {
        if (playTarget == true) cancel()
    }

    fun cancel() {
        generation++
        job?.cancel()
        job = null
        clear()
    }

    private fun start(
        playing: Boolean,
        muteBeforeLaunch: Boolean = false,
        seeks: ArrayDeque<(Player) -> Unit>? = null,
        action: suspend (Player) -> Unit,
    ) {
        val currentGeneration = ++generation
        job?.cancel()
        playTarget = playing
        queuedSeeks = seeks
        if (muteBeforeLaunch) setGain(0f)
        onManualTransport()
        job = scope.launch {
            try {
                action(player())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onError(error)
            } finally {
                if (generation == currentGeneration) clear()
            }
        }
    }

    private fun clear() {
        playTarget = null
        queuedSeeks = null
        setGain(1f)
    }

    private suspend fun fadeInWhenPlaying(target: Player) {
        // A network seek can wait in BUFFERING. Keep the gain down until the new audio is ready.
        if (!fadesEnabled()) return
        target.awaitPlaying()
        if (target.isPlaying) rampTo(1f, FADE_IN_MS)
    }

    private suspend fun rampTo(end: Float, durationMillis: Long) {
        val from = gain
        if (from == end || !fadesEnabled()) return
        val started = TimeSource.Monotonic.markNow()
        val duration = (durationMillis * abs(end - from)).coerceAtLeast(1f)
        do {
            val progress = (started.elapsedNow().inWholeMilliseconds / duration).coerceIn(0f, 1f)
            val eased = progress * progress * (3f - 2f * progress)
            setGain(from + (end - from) * eased)
            if (progress < 1f) delay(STEP_MS)
        } while (progress < 1f)
    }

    private fun setGain(gain: Float) {
        val effectiveGain = if (fadesEnabled()) gain else 1f
        if (this.gain == effectiveGain) return
        this.gain = effectiveGain
        onGainChanged(effectiveGain)
    }

    private suspend fun Player.awaitPlaying() {
        fun settled() = isPlaying || !playWhenReady || playerError != null ||
            playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED

        if (settled()) return
        suspendCancellableCoroutine { continuation ->
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    if (!settled()) return
                    removeListener(this)
                    continuation.resume(Unit)
                }
            }
            addListener(listener)
            continuation.invokeOnCancellation { removeListener(listener) }
        }
    }

    private companion object {
        const val FADE_OUT_MS = 140L
        const val FADE_IN_MS = 230L
        const val STEP_MS = 12L
    }
}
