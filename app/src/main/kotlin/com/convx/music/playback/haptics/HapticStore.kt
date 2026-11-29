/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.convx.music.playback.haptics

import android.content.Context
import androidx.core.net.toUri
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest

/**
 * Remembers each song's pulses so a song is only ever decoded once.
 *
 * Results live in memory for quick skips and on disk for good, so they survive restarts. A decode
 * keeps running when you skip away from its song and is shared with whoever asks for the same
 * song next, so nothing is thrown away half-done. Only jobs for songs that are neither playing
 * nor next in the queue are stopped.
 */
internal class HapticStore(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val dir = File(context.filesDir, "haptics").also { it.mkdirs() }
    private val memory = object : LinkedHashMap<String, HapticTrack>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, HapticTrack>?): Boolean =
            size > MEMORY_SIZE
    }
    private val jobs = HashMap<String, Deferred<HapticTrack?>>()
    private val failed = HashSet<String>()
    private val gate = Semaphore(2)

    /** The pulses for [id] if they are already in memory. */
    fun cached(id: String): HapticTrack? = synchronized(this) { memory[id] }

    /** The pulses for [id] from memory, disk or a fresh decode. Asking again shares the same job. */
    fun request(id: String): Deferred<HapticTrack?> = synchronized(this) {
        val ready = memory[id]
        if (ready != null) return CompletableDeferred<HapticTrack?>(ready)
        if (id in failed) return CompletableDeferred<HapticTrack?>(null)
        val running = jobs[id]
        if (running != null && running.isActive) return running
        val job = scope.async(Dispatchers.Default) {
            val file = fileFor(id)
            val saved = readTrack(file)
            if (saved != null) {
                synchronized(this@HapticStore) { memory[id] = saved }
                return@async saved
            }
            val result = gate.withPermit { analyzeHaptics(context, id.toUri()) }
            synchronized(this@HapticStore) {
                if (result != null) memory[id] = result else failed.add(id)
            }
            if (result != null) writeTrack(file, result)
            result
        }
        job.invokeOnCompletion {
            synchronized(this@HapticStore) {
                if (jobs[id] === job) jobs.remove(id)
            }
        }
        jobs[id] = job
        job
    }

    /** Stops decodes for songs that are not in [keep]. */
    fun cancelExcept(keep: Set<String>) {
        synchronized(this) {
            for ((id, job) in jobs) {
                if (id !in keep) job.cancel()
            }
        }
    }

    fun release() {
        synchronized(this) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
            memory.clear()
            failed.clear()
        }
    }

    private fun fileFor(id: String): File {
        val size = runCatching {
            context.contentResolver.openAssetFileDescriptor(id.toUri(), "r")?.use { it.length }
        }.getOrNull() ?: -1L
        val digest = MessageDigest.getInstance("SHA-1").digest("$VERSION|$id|$size".toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }.take(24)
        return File(dir, "$name.hap")
    }

    private fun readTrack(file: File): HapticTrack? {
        if (!file.exists()) return null
        return try {
            DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
                if (input.readInt() != MAGIC) return@use null
                val count = input.readInt()
                if (count < 0 || count > MAX_PULSES) return@use null
                val times = IntArray(count) { input.readInt() }
                val intensity = IntArray(count) { input.readUnsignedByte() }
                val sharpness = IntArray(count) { input.readUnsignedByte() }
                val scores = FloatArray(count) { input.readFloat() }
                HapticTrack(times, intensity, sharpness, scores)
            }?.also { file.setLastModified(System.currentTimeMillis()) }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeTrack(file: File, track: HapticTrack) {
        val scores = track.scores ?: return
        try {
            val temp = File(file.path + ".tmp")
            DataOutputStream(BufferedOutputStream(temp.outputStream())).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(track.size)
                for (value in track.times) out.writeInt(value)
                for (value in track.intensity) out.writeByte(value)
                for (value in track.sharpness) out.writeByte(value)
                for (value in scores) out.writeFloat(value)
            }
            temp.renameTo(file)
            prune()
        } catch (_: Exception) {
        }
    }

    /** Keeps the folder small by dropping the songs not played for longest. */
    private fun prune() {
        val files = dir.listFiles { f -> f.name.endsWith(".hap") } ?: return
        if (files.size <= MAX_FILES) return
        files.sortedBy { it.lastModified() }.take(files.size - MAX_FILES + 200).forEach { it.delete() }
    }

    private companion object {
        /** Bump to throw away every saved result after the analysis changes. */
        const val VERSION = 2
        const val MAGIC = 0x48415031
        const val MAX_PULSES = 200_000
        const val MAX_FILES = 3000
        const val MEMORY_SIZE = 24
    }
}
