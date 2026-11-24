/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.player

import android.app.Activity
import android.app.Instrumentation
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import android.os.IBinder
import android.view.Choreographer
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.convx.music.MainActivity
import com.convx.music.constants.DiyLayoutKey
import com.convx.music.constants.PlayerArtworkStyle
import com.convx.music.constants.PlayerArtworkStyleKey
import com.convx.music.constants.PlayerBackgroundStyle
import com.convx.music.constants.PlayerBackgroundStyleKey
import com.convx.music.constants.PlayerIconsKey
import com.convx.music.constants.PlayerInlineLyricsKey
import com.convx.music.constants.PlayerLook
import com.convx.music.constants.PlayerLookKey
import com.convx.music.constants.UseAppleMusicPlayerKey
import com.convx.music.constants.V2PlayerIconsKey
import com.convx.music.db.entities.Song
import com.convx.music.db.entities.SongEntity
import com.convx.music.extensions.toMediaItem
import com.convx.music.playback.MusicService
import com.convx.music.playback.queues.ListQueue
import com.convx.music.ui.player.PlayerMorph
import com.convx.music.ui.player.customize.DiyLayout
import com.convx.music.ui.player.customize.DiySticker
import com.convx.music.ui.player.customize.DiyStickerKind
import com.convx.music.ui.player.customize.DiyTransform
import com.convx.music.ui.player.customize.PlayerIconOverride
import com.convx.music.ui.player.customize.PlayerIconSet
import com.convx.music.ui.player.customize.PlayerIconSlot
import com.convx.music.ui.player.customize.PlayerIconStore
import com.convx.music.utils.dataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Records or checks screenshots of every current player design on the real, expanded player.
 *
 * `-e mode record` writes PNGs to `files/player-goldens/actual`. `-e mode verify` also compares
 * them with the PNGs pushed to `files/player-goldens/reference` and writes a diff image for each
 * mismatch. `tools/player-goldens.sh` drives both and keeps the references in the repository.
 * System bars are cropped off so the clock and notification icons never cause a mismatch.
 */
class PlayerGoldenInstrumentation : Instrumentation() {

    private data class Design(val name: String, val v2: Boolean, val artwork: PlayerArtworkStyle, val look: PlayerLook)

    private data class Case(val design: Design, val landscape: Boolean, val decorated: Boolean) {
        val fileName: String
            get() = buildString {
                append(design.name)
                append(if (landscape) "_landscape" else "_portrait")
                if (decorated) append("_stickers-icons")
                append(".png")
            }
    }

    private var mode = MODE_RECORD
    private var goldenItem: androidx.media3.common.MediaItem? = null

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        mode = arguments?.getString("mode") ?: MODE_RECORD
        start()
    }

    override fun onStart() {
        val report = StringBuilder()
        val store = targetContext.dataStore
        val previous = runBlocking { store.data.first() }
        val root = File(targetContext.getExternalFilesDir(null), "player-goldens")
        val actualDir = File(root, "actual").apply { deleteRecursively(); mkdirs() }
        val referenceDir = File(root, "reference")
        val diffDir = File(root, "diff").apply { deleteRecursively(); mkdirs() }
        val artwork = File(targetContext.cacheDir, "golden-art.png")
        val audio = File(targetContext.cacheDir, "golden-track.wav")
        val iconFile = File(PlayerIconStore.dir(targetContext), GOLDEN_ICON)
        val v2IconFile = File(PlayerIconStore.v2Dir(targetContext), GOLDEN_ICON)
        var music: MusicService? = null
        val connected = CountDownLatch(1)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                music = (binder as MusicService.MusicBinder).service
                connected.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                music = null
            }
        }
        var bound = false
        var activity: Activity? = null
        var oldItems = emptyList<androidx.media3.common.MediaItem>()
        var oldIndex = 0
        var oldPosition = 0L
        var failures = 0
        val audioManager = targetContext.getSystemService(AudioManager::class.java)
        val previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        var succeeded = false
        try {
            audioManager.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2,
                0,
            )
            writeSilentWav(audio)
            writeArtwork(artwork)
            writeIcon(iconFile)
            writeIcon(v2IconFile)

            activity = startActivitySync(
                Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            bound = targetContext.bindService(Intent(targetContext, MusicService::class.java), connection, Context.BIND_AUTO_CREATE)
            check(bound && connected.await(20, TimeUnit.SECONDS)) { "Playback service did not connect" }
            val service = requireNotNull(music)
            runBlocking { withTimeout(20_000) { service.isPlayerReady.first { it } } }
            runOnMainSync {
                val player = service.player
                oldItems = (0 until player.mediaItemCount).map(player::getMediaItemAt)
                oldIndex = player.currentMediaItemIndex.coerceAtLeast(0)
                oldPosition = player.currentPosition
                player.pause()
                val item = Song(
                        SongEntity(
                            id = android.net.Uri.fromFile(audio).toString(),
                            title = "Golden Hour Signal",
                            thumbnailUrl = android.net.Uri.fromFile(artwork).toString(),
                            duration = 1,
                            isLocal = true,
                        ),
                        emptyList(),
                    ).toMediaItem()
                goldenItem = item
            }
            playGolden(service)
            awaitMiniPlayer()

            for (case in cases()) {
                val message = if (!ensureGolden(service)) {
                    "FAILED ${case.fileName}: another queue kept replacing the test track (leave Listen Together and stop playback)"
                } else if (mode == MODE_MOTION) {
                    if (case.landscape || case.decorated) continue
                    captureMotion(case, File(root, "motion").apply { mkdirs() })
                } else {
                    runCase(case, requireNotNull(activity), actualDir, referenceDir, diffDir)
                }
                if (message.startsWith("MISMATCH") || message.startsWith("MISSING") || message.startsWith("FAILED")) failures++
                report.appendLine(message)
                sendStatus(1, Bundle().apply { putString("stream", message + "\n") })
            }
            succeeded = failures == 0
            report.appendLine(if (succeeded) "All ${cases().size} cases OK ($mode)" else "$failures case(s) failed")
        } catch (error: Exception) {
            report.appendLine("FAILED: ${error.javaClass.simpleName}: ${error.message}")
        } finally {
            runBlocking { store.edit { current -> restore(current, previous) } }
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, previousVolume, 0)
            music?.let { service ->
                runOnMainSync {
                    if (oldItems.isEmpty()) service.player.clearMediaItems()
                    else service.player.setMediaItems(oldItems, oldIndex.coerceAtMost(oldItems.lastIndex), oldPosition)
                }
            }
            runOnMainSync { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
            if (bound) targetContext.unbindService(connection)
            artwork.delete()
            audio.delete()
            iconFile.delete()
            v2IconFile.delete()
        }
        finish(
            if (succeeded) Activity.RESULT_OK else Activity.RESULT_CANCELED,
            Bundle().apply { putString("stream", report.toString()) },
        )
    }

    private fun cases(): List<Case> {
        val designs = listOf(
            Design("v1-card", v2 = false, PlayerArtworkStyle.CARD, PlayerLook.SQUARED),
            Design("v1-vinyl", v2 = false, PlayerArtworkStyle.VINYL, PlayerLook.SQUARED),
            Design("v1-clover", v2 = false, PlayerArtworkStyle.CLOVER, PlayerLook.SQUARED),
            Design("v2-squared", v2 = true, PlayerArtworkStyle.CARD, PlayerLook.SQUARED),
            Design("v2-hero", v2 = true, PlayerArtworkStyle.CARD, PlayerLook.HERO),
        )
        return designs.flatMap { design ->
            listOf(
                Case(design, landscape = false, decorated = false),
                Case(design, landscape = true, decorated = false),
                Case(design, landscape = false, decorated = true),
            )
        }
    }

    private fun playGolden(service: MusicService) {
        val item = requireNotNull(goldenItem)
        runOnMainSync {
            service.playQueue(ListQueue(title = GOLDEN_QUEUE_TITLE, items = listOf(item)), playWhenReady = false)
        }
    }

    /** Puts the test track back if something else (a shared session, a restored queue) replaced it. */
    private fun ensureGolden(service: MusicService): Boolean {
        val id = requireNotNull(goldenItem).mediaId
        repeat(GOLDEN_ATTEMPTS) {
            var current: String? = null
            runOnMainSync { current = service.player.currentMediaItem?.mediaId }
            if (current == id) {
                Thread.sleep(GOLDEN_STABLE_MS)
                runOnMainSync { current = service.player.currentMediaItem?.mediaId }
                if (current == id) return true
            }
            playGolden(service)
            Thread.sleep(GOLDEN_STABLE_MS)
        }
        return false
    }

    private fun runCase(case: Case, activity: Activity, actualDir: File, referenceDir: File, diffDir: File): String {
        runBlocking {
            targetContext.dataStore.edit { prefs ->
                prefs[UseAppleMusicPlayerKey] = case.design.v2
                prefs[PlayerArtworkStyleKey] = case.design.artwork.name
                prefs[PlayerLookKey] = case.design.look.name
                prefs[PlayerBackgroundStyleKey] = PlayerBackgroundStyle.DEFAULT.name
                prefs[PlayerInlineLyricsKey] = false
                if (case.decorated) {
                    prefs[DiyLayoutKey] = goldenStickers().toJson()
                    prefs[PlayerIconsKey] = PlayerIconSet(mapOf(PlayerIconSlot.PLAY to PlayerIconOverride(GOLDEN_ICON, tint = false))).toJson()
                    prefs[V2PlayerIconsKey] = PlayerIconSet(mapOf(PlayerIconSlot.V2_PLAY to PlayerIconOverride(GOLDEN_ICON, tint = false))).toJson()
                } else {
                    prefs.remove(DiyLayoutKey)
                    prefs.remove(PlayerIconsKey)
                    prefs.remove(V2PlayerIconsKey)
                }
            }
        }
        runOnMainSync {
            activity.requestedOrientation = if (case.landscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
        Thread.sleep(ORIENTATION_SETTLE_MS)
        if (!expandPlayer()) {
            val debug = uiAutomation.takeScreenshot()
            debug?.let { shot ->
                File(diffDir, "debug_" + case.fileName).outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                shot.recycle()
            }
            var progress = 0f
            runOnMainSync { progress = PlayerMorph.progress }
            return "FAILED ${case.fileName}: player did not expand (progress=$progress)"
        }
        Thread.sleep(DESIGN_SETTLE_MS)
        awaitFrame()

        val shot = requireNotNull(uiAutomation.takeScreenshot()) { "No rendered frame for ${case.fileName}" }
        val cropped = cropSystemBars(shot)
        shot.recycle()
        val actual = File(actualDir, case.fileName)
        actual.outputStream().use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }

        if (mode != MODE_VERIFY) {
            cropped.recycle()
            return "RECORDED ${case.fileName}"
        }
        val referenceFile = File(referenceDir, case.fileName)
        if (!referenceFile.isFile) {
            cropped.recycle()
            return "MISSING reference for ${case.fileName}"
        }
        val reference = requireNotNull(BitmapFactory.decodeFile(referenceFile.path)) { "Unreadable ${referenceFile.name}" }
        val result = compare(reference, cropped, File(diffDir, case.fileName))
        reference.recycle()
        cropped.recycle()
        return result.let { (matches, detail) -> if (matches) "OK ${case.fileName} $detail" else "MISMATCH ${case.fileName} $detail" }
    }

    /** Frames of the sheet opening then closing, for checking the cover's flight by eye. */
    private fun captureMotion(case: Case, dir: File): String {
        runBlocking {
            targetContext.dataStore.edit { prefs ->
                prefs[UseAppleMusicPlayerKey] = case.design.v2
                prefs[PlayerArtworkStyleKey] = case.design.artwork.name
                prefs[PlayerLookKey] = case.design.look.name
                prefs[PlayerBackgroundStyleKey] = PlayerBackgroundStyle.DEFAULT.name
                prefs.remove(DiyLayoutKey)
            }
        }
        runOnMainSync { PlayerMorph.onCollapseRequest() }
        Thread.sleep(MOTION_SETTLE_MS)
        val name = case.design.name
        runOnMainSync { PlayerMorph.onExpandRequest() }
        captureFrames(dir, "${name}_open")
        Thread.sleep(MOTION_SETTLE_MS)
        runOnMainSync { PlayerMorph.onCollapseRequest() }
        captureFrames(dir, "${name}_close")
        return "MOTION $name"
    }

    private fun captureFrames(dir: File, prefix: String) {
        val start = System.nanoTime()
        var index = 0
        var settledFrames = 0
        while (System.nanoTime() - start < MOTION_WINDOW_NS && settledFrames < SETTLED_FRAMES) {
            var progress = 0f
            runOnMainSync { progress = PlayerMorph.progress }
            val shot = uiAutomation.takeScreenshot() ?: continue
            if (progress <= 0f || progress >= 1f) settledFrames++ else settledFrames = 0
            val file = File(dir, "%s_%03d_p%04d.png".format(prefix, index++, (progress * 1000).toInt()))
            val small = Bitmap.createScaledBitmap(shot, shot.width / 3, shot.height / 3, true)
            file.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
            small.recycle()
            shot.recycle()
        }
    }

    private fun goldenStickers() = DiyLayout(
        listOf(
            DiySticker(
                id = "golden-star",
                kind = DiyStickerKind.EMOJI,
                source = "⭐",
                z = 1,
                portrait = DiyTransform(x = 0.8f, y = 0.2f, scale = 0.12f, rotation = 12f),
                landscape = DiyTransform(x = 0.9f, y = 0.25f, scale = 0.12f, rotation = 12f),
            ),
            DiySticker(
                id = "golden-heart",
                kind = DiyStickerKind.EMOJI,
                source = "❤️",
                z = -1,
                portrait = DiyTransform(x = 0.2f, y = 0.35f, scale = 0.1f),
                landscape = DiyTransform(x = 0.1f, y = 0.5f, scale = 0.1f),
            ),
        ),
    )

    private fun awaitMiniPlayer() {
        var ready = false
        repeat(100) {
            if (!ready) {
                runOnMainSync { ready = PlayerMorph.miniLayer != null }
                if (!ready) Thread.sleep(100)
            }
        }
        check(ready) { "Mini player did not render" }
    }

    /** @return true once the sheet is fully open; asks again a few times in case a design switch collapsed it. */
    private fun expandPlayer(): Boolean {
        repeat(EXPAND_ATTEMPTS) {
            var expanded = false
            runOnMainSync { expanded = PlayerMorph.progress >= 0.99f }
            if (expanded) return true
            runOnMainSync { PlayerMorph.onExpandRequest() }
            repeat(30) {
                Thread.sleep(100)
                runOnMainSync { expanded = PlayerMorph.progress >= 0.99f }
                if (expanded) return true
            }
        }
        return false
    }

    private fun awaitFrame() {
        val frame = CountDownLatch(1)
        runOnMainSync { Choreographer.getInstance().postFrameCallback { frame.countDown() } }
        check(frame.await(5, TimeUnit.SECONDS)) { "UI stopped producing frames" }
    }

    private fun cropSystemBars(shot: Bitmap): Bitmap {
        val landscape = shot.width > shot.height
        val top = dimen("status_bar_height")
        val nav = dimen(if (landscape) "navigation_bar_height_landscape" else "navigation_bar_height")
        val height = (shot.height - top - nav).coerceAtLeast(1)
        return Bitmap.createBitmap(shot, 0, top.coerceIn(0, shot.height - 1), shot.width, height)
    }

    private fun dimen(name: String): Int {
        val resources = targetContext.resources
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id != 0) resources.getDimensionPixelSize(id) else 0
    }

    /** @return whether the images match within tolerance, and a short description of the difference. */
    private fun compare(reference: Bitmap, actual: Bitmap, diffFile: File): Pair<Boolean, String> {
        if (reference.width != actual.width || reference.height != actual.height) {
            return false to "size ${actual.width}x${actual.height} vs reference ${reference.width}x${reference.height}"
        }
        val width = reference.width
        val height = reference.height
        val expected = IntArray(width * height).also { reference.getPixels(it, 0, width, 0, 0, width, height) }
        val got = IntArray(width * height).also { actual.getPixels(it, 0, width, 0, 0, width, height) }
        val diff = IntArray(width * height)
        var changed = 0
        for (i in expected.indices) {
            val a = expected[i]
            val b = got[i]
            val delta = maxOf(
                abs(Color.red(a) - Color.red(b)),
                abs(Color.green(a) - Color.green(b)),
                abs(Color.blue(a) - Color.blue(b)),
            )
            if (delta > CHANNEL_TOLERANCE) {
                changed++
                diff[i] = Color.RED
            } else {
                diff[i] = Color.argb(60, Color.red(a), Color.green(a), Color.blue(a))
            }
        }
        val share = changed.toFloat() / expected.size
        val detail = "%.3f%% pixels differ".format(share * 100)
        if (share <= MAX_CHANGED_SHARE) return true to detail
        Bitmap.createBitmap(diff, width, height, Bitmap.Config.ARGB_8888).apply {
            diffFile.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
        return false to detail
    }

    private fun restore(current: MutablePreferences, previous: Preferences) {
        @Suppress("UNCHECKED_CAST")
        val keys = listOf(
            UseAppleMusicPlayerKey, PlayerArtworkStyleKey, PlayerLookKey, PlayerBackgroundStyleKey,
            PlayerInlineLyricsKey, DiyLayoutKey, PlayerIconsKey, V2PlayerIconsKey,
        ) as List<Preferences.Key<Any>>
        keys.forEach { key -> previous[key]?.let { current[key] = it } ?: current.remove(key) }
    }

    private fun writeSilentWav(file: File) {
        val dataBytes = 16_000
        val wav = java.nio.ByteBuffer.allocate(44 + dataBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(36 + dataBytes).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(8000).putInt(16_000).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(dataBytes)
        file.writeBytes(wav.array())
    }

    /** A fixed four-quadrant cover, so crops, shapes and palette extraction all have something to show. */
    private fun writeArtwork(file: File) {
        val size = 512
        val pixels = IntArray(size * size) { i ->
            val x = i % size
            val y = i / size
            when {
                x < size / 2 && y < size / 2 -> Color.rgb(214, 74, 52)
                x >= size / 2 && y < size / 2 -> Color.rgb(242, 178, 63)
                x < size / 2 -> Color.rgb(46, 92, 158)
                else -> Color.rgb(30, 41, 59)
            }
        }
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).apply {
            file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
    }

    private fun writeIcon(file: File) {
        file.parentFile?.mkdirs()
        val size = 96
        val pixels = IntArray(size * size) { i ->
            val x = i % size - size / 2
            val y = i / size - size / 2
            if (x * x + y * y <= (size / 2) * (size / 2)) Color.rgb(120, 220, 140) else Color.TRANSPARENT
        }
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).apply {
            file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
    }

    private companion object {
        const val MODE_RECORD = "record"
        const val MODE_VERIFY = "verify"
        const val MODE_MOTION = "motion"
        const val MOTION_SETTLE_MS = 6_000L
        const val MOTION_WINDOW_NS = 12_000_000_000L
        const val SETTLED_FRAMES = 12
        const val GOLDEN_ICON = "golden_play.png"
        const val GOLDEN_QUEUE_TITLE = "Golden Mix"
        const val EXPAND_ATTEMPTS = 3
        const val GOLDEN_ATTEMPTS = 3
        const val GOLDEN_STABLE_MS = 1_000L
        const val ORIENTATION_SETTLE_MS = 1_500L
        const val DESIGN_SETTLE_MS = 2_000L
        const val CHANNEL_TOLERANCE = 12
        const val MAX_CHANGED_SHARE = 0.005f
    }
}
