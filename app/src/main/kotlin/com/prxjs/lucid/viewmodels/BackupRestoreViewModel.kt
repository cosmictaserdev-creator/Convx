/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.viewmodels

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase as AndroidSQLiteDatabase
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import com.prxjs.lucid.MainActivity
import com.prxjs.lucid.R
import com.prxjs.lucid.db.InternalDatabase
import com.prxjs.lucid.db.INTERNAL_DATABASE_VERSION
import com.prxjs.lucid.db.MusicDatabase
import com.prxjs.lucid.db.entities.ArtistEntity
import com.prxjs.lucid.db.entities.Song
import com.prxjs.lucid.db.entities.SongEntity
import com.prxjs.lucid.extensions.div
import com.prxjs.lucid.extensions.zipInputStream
import com.prxjs.lucid.extensions.zipOutputStream
import com.prxjs.lucid.playback.MusicService
import com.prxjs.lucid.playback.MusicService.Companion.PERSISTENT_AUTOMIX_FILE
import com.prxjs.lucid.playback.MusicService.Companion.PERSISTENT_PLAYBACK_SNAPSHOT_FILE
import com.prxjs.lucid.playback.MusicService.Companion.PERSISTENT_QUEUE_FILE
import com.prxjs.lucid.playback.MusicService.Companion.PERSISTENT_PLAYER_STATE_FILE
import com.prxjs.lucid.utils.reportException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import kotlin.system.exitProcess

data class CsvImportState(
    val previewRows: List<List<String>> = emptyList(),
    val artistColumnIndex: Int = 0,
    val titleColumnIndex: Int = 1,
    val urlColumnIndex: Int = -1,
    val hasHeader: Boolean = true,
)

data class ConvertedSongLog(
    val title: String,
    val artists: String,
)

class BackupRestoreViewModel(
    val database: MusicDatabase,
) : ViewModel() {
    fun backup(context: Context, uri: Uri) {
        val app = context.applicationContext
        // The database is copied whole, which takes a while on a big library, so it runs off the main thread, in a
        // scope that outlives this screen: leaving the page must not cut the file short.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
            val result = runCatching {
                val sink = app.contentResolver.openOutputStream(uri)
                    ?: error("The chosen location could not be opened for writing")
                sink.use {
                    it.buffered().zipOutputStream().use { outputStream ->
                        val settingsFile = app.filesDir / "datastore" / SETTINGS_FILENAME
                        if (settingsFile.exists()) {
                            settingsFile.inputStream().buffered().use { inputStream ->
                                outputStream.putNextEntry(ZipEntry(SETTINGS_FILENAME))
                                inputStream.copyTo(outputStream)
                            }
                        }
                        // Fold the write-ahead log into the main file so the copy holds everything.
                        runCatching { database.checkpoint() }.onFailure { first ->
                            Timber.w(first, "checkpoint through the DAO failed, retrying directly")
                            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { c -> c.moveToFirst() }
                        }
                        FileInputStream(database.openHelper.writableDatabase.path).use { inputStream ->
                            outputStream.putNextEntry(ZipEntry(InternalDatabase.DB_NAME))
                            inputStream.copyTo(outputStream)
                        }
                        // Background media is stored as files; DataStore saves only its path.
                        app.filesDir.listFiles { file -> file.name.startsWith(HOME_BACKGROUND_FILE_PREFIX) }
                            ?.forEach { bgFile ->
                                bgFile.inputStream().use { inputStream ->
                                    outputStream.putNextEntry(ZipEntry("$HOME_BACKGROUND_ZIP_DIR/${bgFile.name}"))
                                    inputStream.copyTo(outputStream)
                                }
                            }
                        // Stickers, custom player icons, the profile picture, playlist covers and imported fonts.
                        BackupArchiveEntryPolicy.USER_FILE_DIRS.forEach { directory ->
                            File(app.filesDir, directory).listFiles { file -> file.isFile }?.forEach { userFile ->
                                userFile.inputStream().use { inputStream ->
                                    outputStream.putNextEntry(
                                        ZipEntry("${BackupArchiveEntryPolicy.USER_FILES_DIRECTORY}$directory/${userFile.name}"),
                                    )
                                    inputStream.copyTo(outputStream)
                                }
                            }
                        }
                    }
                }
            }
            result.onFailure { reportException(it) }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                result.onSuccess {
                    Toast.makeText(app, R.string.backup_create_success, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    // The reason is shown too, so a failure can be told apart from the next one.
                    val reason = "${it.javaClass.simpleName}: ${it.message.orEmpty()}".take(160)
                    Toast.makeText(app, app.getString(R.string.backup_create_failed) + "\n" + reason, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun restore(context: Context, uri: Uri) {
        var databaseClosed = false
        var restoreCommitted = false
        runCatching {
            Timber.tag("RESTORE").i("Starting restore from URI: $uri")
            val appContext = context.applicationContext
            val databaseFile = File(database.openHelper.writableDatabase.path)
            val stagedFiles = linkedMapOf<File, StagedFileReplacement>()
            try {
                val raw = appContext.contentResolver.openInputStream(uri)
                    ?: error("Could not open backup archive")
                raw.use { archive ->
                    archive.zipInputStream().use { inputStream ->
                        var entry = inputStream.nextEntry
                        while (entry != null) {
                            Timber.tag("RESTORE").i("Found zip entry: ${entry.name}")
                            stageArchiveEntry(
                                entryName = entry.name,
                                inputStream = inputStream,
                                context = appContext,
                                databaseFile = databaseFile,
                                stagedFiles = stagedFiles,
                            )
                            inputStream.closeEntry()
                            entry = inputStream.nextEntry
                        }
                    }
                }

                check(stagedFiles.isNotEmpty()) { "Backup archive contains no supported files" }
                val settingsFile = appContext.filesDir.resolve("datastore").resolve(SETTINGS_FILENAME)
                stagedFiles[settingsFile.canonicalFile]?.let {
                    BackupArchiveStagedSettingsValidator.validate(it.stagedFile)
                    // A backup from the debug app holds paths of the debug app, so point the avatar at this one.
                    runCatching {
                        BackupArchiveStagedSettingsValidator.relocateAvatar(it.stagedFile, appContext.filesDir.resolve("profile"))
                    }.onFailure { e -> Timber.tag("RESTORE").w(e, "Could not relocate the profile picture") }
                }
                stagedFiles.values.firstOrNull { it.destinationFile.canonicalFile == databaseFile.canonicalFile }
                    ?.let {
                        validateStagedDatabase(appContext, it.stagedFile)
                        runCatching { relocatePlaylistCovers(it.stagedFile, appContext.filesDir.resolve("playlist_covers")) }
                            .onFailure { e -> Timber.tag("RESTORE").w(e, "Could not relocate playlist covers") }
                    }

                if (stagedFiles.values.any { it.destinationFile.canonicalFile == databaseFile.canonicalFile }) {
                    appContext.stopService(Intent(appContext, MusicService::class.java))
                    runBlocking(Dispatchers.IO) { database.checkpoint() }
                    com.prxjs.lucid.utils.CrashHandler.databaseCloseExpected = true
                    databaseClosed = true
                    database.close()
                    deleteDatabaseSidecars(databaseFile, required = true)
                }

                AtomicFileReplacement.commit(stagedFiles.values.toList())
                restoreCommitted = true
            } finally {
                stagedFiles.values.forEach { replacement ->
                    replacement.stagedFile.delete()
                    if (replacement.destinationFile.canonicalFile == databaseFile.canonicalFile) {
                        deleteDatabaseSidecars(replacement.stagedFile)
                    }
                }
            }

            appContext.stopService(Intent(appContext, MusicService::class.java))
            clearPersistedPlaybackState(appContext)
            restartApplication(appContext)
            exitProcess(0)
        }.onFailure {
            reportException(it)
            Timber.tag("RESTORE").e(it, "Restore failed")
            val reason = "${it.javaClass.simpleName}: ${it.message.orEmpty()}".take(160)
            Toast.makeText(context, context.getString(R.string.restore_failed) + "\n" + reason, Toast.LENGTH_LONG).show()
            if (databaseClosed || restoreCommitted) {
                restartApplication(context.applicationContext)
                exitProcess(0)
            }
        }
    }

    private fun stageArchiveEntry(
        entryName: String,
        inputStream: InputStream,
        context: Context,
        databaseFile: File,
        stagedFiles: MutableMap<File, StagedFileReplacement>,
    ) {
        val destinationFile = when (entryName) {
            SETTINGS_FILENAME -> context.filesDir.resolve("datastore").resolve(SETTINGS_FILENAME)
            InternalDatabase.DB_NAME -> databaseFile
            else -> {
                val userFile = BackupArchiveEntryPolicy.userFile(entryName)
                if (userFile != null) {
                    context.filesDir.resolve(userFile.first).resolve(userFile.second)
                } else {
                    if (!entryName.startsWith("$HOME_BACKGROUND_ZIP_DIR/")) {
                        Timber.tag("RESTORE").i("Skipping unexpected entry: $entryName")
                        return
                    }
                    val fileName = BackupArchiveEntryPolicy.backgroundFileName(entryName)
                    if (fileName == null) {
                        Timber.tag("RESTORE").w("Skipping invalid home background entry: $entryName")
                        return
                    }
                    context.filesDir.resolve(fileName)
                }
            }
        }

        val canonicalDestination = destinationFile.canonicalFile
        val replacement = stagedFiles[canonicalDestination] ?: run {
            val parent = canonicalDestination.parentFile ?: error("Restore destination has no parent")
            check(parent.isDirectory || parent.mkdirs()) { "Could not create restore directory: $parent" }
            val stagedFile = Files.createTempFile(
                parent.toPath(),
                "lucid-restore-${canonicalDestination.name}-",
                ".staged",
            ).toFile()
            StagedFileReplacement(stagedFile, canonicalDestination).also {
                stagedFiles[canonicalDestination] = it
            }
        }

        Timber.tag("RESTORE").i("Staging archive entry: $entryName")
        replacement.stagedFile.outputStream().buffered().use { outputStream ->
            inputStream.copyTo(outputStream)
        }
    }

    private fun validateStagedDatabase(context: Context, stagedFile: File) {
        val source = AndroidSQLiteDatabase.openDatabase(
            stagedFile.absolutePath,
            null,
            AndroidSQLiteDatabase.OPEN_READONLY,
        )
        val sourceVersion = try {
            source.version
        } finally {
            source.close()
        }
        require(sourceVersion in 1..INTERNAL_DATABASE_VERSION) {
            "Unsupported backup database version: $sourceVersion"
        }

        val stagedDatabase = InternalDatabase.newInstance(
            context = context,
            databaseName = stagedFile.name,
            allowDestructiveMigrationOnDowngrade = false,
        )
        try {
            val migratedVersion = stagedDatabase.openHelper.writableDatabase.version
            check(migratedVersion == INTERNAL_DATABASE_VERSION) {
                "Backup database did not migrate to version $INTERNAL_DATABASE_VERSION"
            }
            runBlocking(Dispatchers.IO) { stagedDatabase.checkpoint() }
        } finally {
            stagedDatabase.close()
        }
    }

    /** Playlist covers are saved as absolute file addresses, so they are pointed at this install's folder. */
    private fun relocatePlaylistCovers(stagedFile: File, coverDirectory: File) {
        val database = AndroidSQLiteDatabase.openDatabase(
            stagedFile.absolutePath,
            null,
            AndroidSQLiteDatabase.OPEN_READWRITE,
        )
        try {
            val rows = mutableListOf<Pair<String, String>>()
            database.rawQuery(
                "SELECT id, thumbnailUrl FROM playlist WHERE thumbnailUrl LIKE '%/playlist_covers/%'",
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) rows += cursor.getString(0) to cursor.getString(1)
            }
            rows.forEach { (id, old) ->
                val moved = "file://" + File(coverDirectory, old.substringAfterLast('/')).absolutePath
                if (moved != old) {
                    database.execSQL("UPDATE playlist SET thumbnailUrl = ? WHERE id = ?", arrayOf(moved, id))
                }
            }
            database.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        } finally {
            database.close()
        }
    }

    private fun deleteDatabaseSidecars(databaseFile: File, required: Boolean = false) {
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val sidecar = File(databaseFile.absolutePath + suffix)
            if (sidecar.exists()) {
                val deleted = sidecar.delete()
                check(deleted || !sidecar.exists() || !required) {
                    "Could not remove database sidecar: $sidecar"
                }
            }
        }
    }

    private fun clearPersistedPlaybackState(context: Context) {
        context.filesDir.resolve(PERSISTENT_QUEUE_FILE).delete()
        context.filesDir.resolve(PERSISTENT_AUTOMIX_FILE).delete()
        context.filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE).delete()
        context.filesDir.resolve(PERSISTENT_PLAYBACK_SNAPSHOT_FILE).delete()
    }

    private fun restartApplication(context: Context) {
        context.startActivity(
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
            ),
        )
    }

    fun previewCsvFile(context: Context, uri: Uri): CsvImportState {
        val previewState = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                val lines = reader.lineSequence().take(6).toList()
                CsvImportState(
                    previewRows = lines.map(::parseCsvLine),
                    hasHeader = lines.firstOrNull()?.contains(",") == true,
                )
            }
        }.onFailure { error ->
            reportException(error)
            Toast.makeText(context, "Failed to preview CSV file", Toast.LENGTH_SHORT).show()
        }.getOrNull()

        return previewState ?: CsvImportState()
    }

    fun importPlaylistFromCsv(
        context: Context,
        uri: Uri,
        columnMapping: CsvImportState,
        onProgress: (Int) -> Unit = {},
        onLogUpdate: (List<ConvertedSongLog>) -> Unit = {},
    ): ArrayList<Song> {
        val songs = arrayListOf<Song>()
        val recentLogs = mutableListOf<ConvertedSongLog>()

        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val lines = stream.bufferedReader().readLines()
                val startIndex = if (columnMapping.hasHeader) 1 else 0
                val totalLines = lines.size - startIndex

                lines.drop(startIndex).forEachIndexed { index, line ->
                    val song = parseCsvSong(parseCsvLine(line), columnMapping)
                    if (song != null) {
                        songs.add(song)
                        val logEntry = ConvertedSongLog(
                            title = song.song.title,
                            artists = song.artists.joinToString(", ") { it.name },
                        )
                        recentLogs.add(0, logEntry)
                        if (recentLogs.size > 3) recentLogs.removeAt(recentLogs.lastIndex)
                        onLogUpdate(recentLogs.toList())
                    }

                    val progress = ((index + 1) * 100) / totalLines
                    onProgress(progress.coerceIn(0, 99))
                }
            }
        }.onFailure {
            reportException(it)
            Timber.tag("CSV_IMPORT").e(it, "CSV import failed")
            Toast.makeText(
                context,
                "Failed to import CSV file",
                Toast.LENGTH_SHORT
            ).show()
        }

        if (songs.isEmpty()) {
            Toast.makeText(
                context,
                "No songs found. Invalid file, or perhaps no song matches were found.",
                Toast.LENGTH_SHORT
            ).show()
        }
        return songs
    }

    private fun parseCsvSong(parts: List<String>, mapping: CsvImportState): Song? {
        if (parts.isEmpty()) return null
        if (mapping.artistColumnIndex >= parts.size || mapping.titleColumnIndex >= parts.size) return null

        val title = parts[mapping.titleColumnIndex].trim()
        val artistNames = parts[mapping.artistColumnIndex].trim()
        if (title.isEmpty() || artistNames.isEmpty()) return null

        val artists = artistNames.split(";", ",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { ArtistEntity(id = "", name = it) }

        return Song(
            song = SongEntity(id = "", title = title),
            artists = artists,
        )
    }

    fun importPlaylistFromCsv(context: Context, uri: Uri): ArrayList<Song> {
        return importPlaylistFromCsv(context, uri, CsvImportState())
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var current = StringBuilder()
        var inQuotes = false

        for (char in line) {
            when {
                char == '"' -> inQuotes = !inQuotes
                char == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current = StringBuilder()
                }
                else -> current.append(char)
            }
        }
        result.add(current.toString())
        return result.map { it.trim().trim('"') }
    }

    fun loadM3UOnline(
        context: Context,
        uri: Uri,
    ): ArrayList<Song> {
        val songs = ArrayList<Song>()

        runCatching {
            context.applicationContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                if (reader.readLine()?.startsWith("#EXTM3U") == true) {
                    reader.forEachLine { line ->
                        parseM3uEntry(line)?.let(songs::add)
                    }
                }
            }
        }.onFailure { reportException(it) }

        if (songs.isEmpty()) {
            Toast.makeText(
                context,
                "No songs found. Invalid file, or perhaps no song matches were found.",
                Toast.LENGTH_SHORT
            ).show()
        }
        return songs
    }

    private fun parseM3uEntry(line: String): Song? {
        if (!line.startsWith("#EXTINF:")) return null

        val metadata = line.substringAfter("#EXTINF:").substringAfter(',')
        val artists = metadata.substringBefore(" - ").split(';')
        val title = metadata.substringAfter(" - ")
        return Song(
            song = SongEntity(id = "", title = title),
            artists = artists.map { ArtistEntity("", it) },
        )
    }

    companion object {
        const val SETTINGS_FILENAME = "settings.preferences_pb"

        // Keep this prefix in sync with HomeBackgroundSettings.copyBackgroundMedia().
        private const val HOME_BACKGROUND_FILE_PREFIX = "home_background_"
        private const val HOME_BACKGROUND_ZIP_DIR = "home_background_files"
    }
}
