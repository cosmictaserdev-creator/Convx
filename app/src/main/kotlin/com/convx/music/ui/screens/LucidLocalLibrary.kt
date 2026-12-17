/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.convx.music.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.navigation.NavController
import com.convx.music.LocalDatabase
import com.convx.music.constants.LocalIncludedFoldersKey
import com.convx.music.constants.SwipeToSongKey
import com.convx.music.db.entities.Song
import com.convx.music.ui.ios.compat.Switch
import com.convx.music.ui.screens.library.LocalMusicViewModel
import com.convx.music.utils.LocalFolderIndex
import com.convx.music.utils.dataStore
import com.convx.music.utils.decodeExcludedFolders
import com.convx.music.utils.encodeExcludedFolders
import com.convx.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

private val Blue = Color(0xFFE5E5EA)
private val Red = Color(0xFFFF453A)
private val CardBg = Color(0xFF1C1C1E)
private val Dim = Color(0xFF8E8E93)

private val LibEnabledKey = androidx.datastore.preferences.core.booleanPreferencesKey("lucidLocalEnabled")
private val LibDefaultViewKey = stringPreferencesKey("lucidLocalDefaultView")
private val LibQualityKey = stringPreferencesKey("lucidLocalAudioQuality")
private val LibShowFormatKey = androidx.datastore.preferences.core.booleanPreferencesKey("lucidLocalShowFormat")
private val LibDurationKey = stringPreferencesKey("lucidLocalTrackDuration")
private val LibTapKey = stringPreferencesKey("lucidLocalTapAction")
private val LibDupIndicatorKey = androidx.datastore.preferences.core.booleanPreferencesKey("lucidLocalDupIndicator")
private val LibAutoScanKey = stringPreferencesKey("lucidLocalAutoScan")
private val LibLastScanKey = longPreferencesKey("lucidLocalLastScan")

private val DefaultViews = listOf("Last used", "Songs", "Albums", "Singles", "Artists", "Genres", "Playlists", "Folders")
private val Qualities = listOf("Bitrate", "Bit Depth", "Bit Depth & Sample Rate", "Bit Depth & Bitrate", "File format", "Simple")
private val AutoScans = listOf("Off", "Every app open", "Daily", "Weekly")

private fun ago(ms: Long): String {
    if (ms <= 0) return "never"
    val s = (System.currentTimeMillis() - ms) / 1000
    return when {
        s < 60 -> "just now"
        s < 3600 -> "${s / 60}m ago"
        s < 86400 -> "${s / 3600}h ago"
        else -> "${s / 86400}d ago"
    }
}

private fun songExists(context: android.content.Context, id: String): Boolean = try {
    context.contentResolver.query(Uri.parse(id), arrayOf(MediaStore.MediaColumns._ID), null, null, null)
        ?.use { it.count > 0 } ?: true // null cursor = unknown, never treat as missing
} catch (e: SecurityException) {
    true
} catch (e: Exception) {
    true
}

private fun pathOf(context: android.content.Context, id: String): String = try {
    context.contentResolver.query(
        Uri.parse(id),
        arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DISPLAY_NAME),
        null, null, null,
    )?.use { c -> if (c.moveToFirst()) (c.getString(0) ?: "") + (c.getString(1) ?: "") else id } ?: id
} catch (e: Exception) {
    id
}

private fun dupKey(s: Song): String =
    s.song.title.trim().lowercase() + "|" + (s.artists.firstOrNull()?.name ?: "").trim().lowercase() + "|" + s.song.duration

/** Best copy of a duplicate group: liked, then has artwork, then most played, then stable id order. */
private fun best(group: List<Song>): Song =
    group.sortedWith(
        compareByDescending<Song> { it.song.liked }
            .thenByDescending { it.song.thumbnailUrl != null }
            .thenByDescending { it.song.totalPlayTime }
            .thenBy { it.song.id },
    ).first()

@Composable
fun LucidLocalLibraryScreen(
    navController: NavController,
    viewModel: LocalMusicViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val database = LocalDatabase.current.get()
    val scope = rememberCoroutineScope()
    val songs by viewModel.songs.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val permission = com.convx.music.ui.component.rememberLocalAudioPermission { }

    var enabled by rememberPreference(LibEnabledKey, true)
    var defaultView by rememberPreference(LibDefaultViewKey, "Last used")
    var quality by rememberPreference(LibQualityKey, "Simple")
    var showFormat by rememberPreference(LibShowFormatKey, false)
    var duration by rememberPreference(LibDurationKey, "3:46")
    var tap by rememberPreference(LibTapKey, "Open details")
    var swipe by rememberPreference(SwipeToSongKey, true)
    var dupIndicator by rememberPreference(LibDupIndicatorKey, true)
    var autoScan by rememberPreference(LibAutoScanKey, "Off")
    val lastScan by rememberPreference(LibLastScanKey, 0L)

    val included by remember {
        context.dataStore.data.let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { emit(decodeExcludedFolders(it[LocalIncludedFoldersKey] ?: "")) }
            }
        }
    }.collectAsState(initial = emptySet())

    fun runScan() {
        viewModel.scanDevice(context, force = true)
        scope.launch { context.dataStore.edit { it[LibLastScanKey] = System.currentTimeMillis() } }
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            val path = runCatching { DocumentsContract.getTreeDocumentId(uri).substringAfter(':', "").trim('/') }.getOrDefault("")
            if (path.isBlank()) {
                Toast.makeText(context, "Pick a folder inside your storage, not the root", Toast.LENGTH_LONG).show()
            } else scope.launch {
                context.dataStore.edit {
                    val now = decodeExcludedFolders(it[LocalIncludedFoldersKey] ?: "")
                    it[LocalIncludedFoldersKey] = encodeExcludedFolders(now + path)
                }
                runScan()
            }
        }
    }

    val folderCounts by produceState<Map<String, Int>>(emptyMap(), isScanning, songs.size, permission.granted) {
        value = if (!permission.granted || isScanning) emptyMap() else withContext(Dispatchers.IO) {
            runCatching {
                val ids = songs.mapTo(hashSetOf()) { it.id }
                val folders = LocalFolderIndex.load(context)
                included.associateWith { root ->
                    folders.filter { it.path == root || it.path.startsWith("$root/") }
                        .sumOf { f -> f.songIds.count { it in ids } }
                }
            }.getOrDefault(emptyMap())
        }
    }

    val duplicateGroups = remember(songs) {
        songs.groupBy { dupKey(it) }.values.filter { it.size > 1 }
    }

    var sheet by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var missing by remember { mutableStateOf<List<Song>>(emptyList()) }
    var removeFolder by remember { mutableStateOf<String?>(null) }
    // Running in LucidTasks, so it carries on when you leave this page, and cannot be started twice.
    val activeTasks by com.convx.music.utils.LucidTasks.active.collectAsState()
    val fixing = "fix_artists" in activeTasks
    var watchReport by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(songs.size) {
        if (songs.isNotEmpty()) withContext(Dispatchers.IO) { runCatching { VanishWatch.run(context, songs) } }
    }

    fun removeEntries(list: List<Song>, done: String) {
        scope.launch {
            withContext(Dispatchers.IO) {
                list.forEach { s -> database.query { delete(s.song) } }
                runCatching { VanishWatch.forget(context, list.map { it.song.id }) }
            }
            Toast.makeText(context, done, Toast.LENGTH_SHORT).show()
        }
    }

    LucidGlassPage {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).lucidGlass(RoundedCornerShape(19.dp))
                        .clickable { navController.navigateUp() },
                    contentAlignment = Alignment.Center,
                ) { Text("‹", color = Color.White, fontSize = 24.sp) }
                Spacer(Modifier.size(12.dp))
                Text("Local Library", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }

            // Stats hero
            Column(Modifier.fillMaxWidth().lucidGlass(RoundedCornerShape(28.dp)).padding(20.dp)) {
                Text("${songs.size} tracks", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (isScanning) "Scanning…" else "Last scanned: ${ago(lastScan)}",
                    color = Dim, fontSize = 14.sp,
                )
                if (duplicateGroups.isNotEmpty()) {
                    Text("${duplicateGroups.size} possible duplicate groups", color = Dim, fontSize = 14.sp)
                }
            }

            Card {
                ValueRow("Default view", defaultView, RowIcon(R.drawable.grid_view, Color(0xFF48484A))) { sheet = "view" }
                ValueRow("Audio quality", quality, RowIcon(R.drawable.equalizer, Color(0xFF48484A))) { sheet = "quality" }
                ToggleRow("Show file format in albums", showFormat, RowIcon(R.drawable.music_note, Color(0xFF48484A))) { showFormat = it }
                Segmented("Track duration in albums", listOf("3:46", "03:46", "Off"), duration, RowIcon(R.drawable.timer, Color(0xFF48484A))) { duration = it }
                ToggleRow("Swipe songs to queue", swipe, RowIcon(R.drawable.swipe, Color(0xFF48484A))) { swipe = it }
                Segmented("Tapping a song", listOf("Open details", "Play song"), tap, RowIcon(R.drawable.queue_music, Color(0xFF48484A))) { tap = it }
            }

            Label("Scan Settings")
            Card {
                ToggleRow("Enable Local Library", enabled, RowIcon(R.drawable.library_music, Color(0xFF48484A))) { enabled = it }
                if (included.isEmpty()) {
                    Text("No folder added yet. Add the folder where your music is stored.", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
                }
                included.sorted().forEach { path ->
                    Column(Modifier.fillMaxWidth().clickable { removeFolder = path }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(path.substringAfterLast('/'), color = Color.White, fontSize = 16.sp)
                        Text(path, color = Dim, fontSize = 12.sp)
                        Text("${folderCounts[path] ?: 0} tracks · tap to remove", color = Dim, fontSize = 12.sp)
                    }
                }
                ActionRow("Add library folder", Blue, RowIcon(R.drawable.add, Color(0xFF48484A))) { pickFolder.launch(null) }
                ToggleRow("Show Duplicate Indicator", dupIndicator, RowIcon(R.drawable.content_copy, Color(0xFF48484A))) { dupIndicator = it }
                ValueRow("Review duplicates", if (duplicateGroups.isEmpty()) "None" else "${duplicateGroups.size} groups", RowIcon(R.drawable.clear_all, Color(0xFFFF453A))) {
                    if (duplicateGroups.isEmpty()) Toast.makeText(context, "No duplicates found", Toast.LENGTH_SHORT).show()
                    else sheet = "dups"
                }
                ValueRow("Auto Scan", autoScan, RowIcon(R.drawable.sync, Color(0xFF48484A))) { sheet = "auto" }
            }

            Label("Actions")
            Card {
                ActionRow(if (isScanning) "Scanning…" else "Scan Library", Blue, RowIcon(R.drawable.refresh, Color(0xFF48484A))) { if (!isScanning) runScan() }
                ActionRow("Force Full Scan", Blue, RowIcon(R.drawable.sync, Color(0xFF48484A))) { if (!isScanning) runScan() }
                ActionRow("Cleanup Missing Files", Blue, RowIcon(R.drawable.delete_history, Color(0xFF48484A))) {
                    if (!permission.granted) {
                        Toast.makeText(context, "Allow audio access first", Toast.LENGTH_SHORT).show()
                    } else scope.launch {
                        val gone = withContext(Dispatchers.IO) { songs.filter { !songExists(context, it.id) || isLyricFile(pathOf(context, it.id)) } }
                        if (gone.isEmpty()) Toast.makeText(context, "No missing files", Toast.LENGTH_SHORT).show()
                        else { missing = gone; confirm = "missing" }
                    }
                }
                ActionRow(if (fixing) "Re-reading artist tags…" else "Fix Artist Names", Blue, RowIcon(R.drawable.person, Color(0xFF48484A))) {
                    val appContext = context.applicationContext
                    val snapshot = songs
                    com.convx.music.utils.LucidTasks.start("fix_artists") {
                        val (changed, readable, total) = fixArtistTags(appContext, database, snapshot)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                appContext,
                                "Fixed $changed songs. Artist tags were readable in $readable of $total.",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                }
                ActionRow("Check for vanished songs", Blue, RowIcon(R.drawable.search, Color(0xFF48484A))) {
                    scope.launch { watchReport = withContext(Dispatchers.IO) { VanishWatch.run(context, songs) } }
                }
                ActionRow("Clear Library", Red, RowIcon(R.drawable.delete, Color(0xFFFF453A))) { confirm = "clear" }
            }

            Column(Modifier.fillMaxWidth().lucidGlass(RoundedCornerShape(20.dp)).padding(16.dp)) {
                Text("About Local Library", color = Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Plays FLAC, ALAC, M4A, MP3, Opus, OGG, WAV, AIFF and APE straight from your device. " +
                        "Title, artist, album and artwork are read from the file's own tags. Nothing here ever deletes your files.",
                    color = Dim, fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    // ---- pickers ----
    when (sheet) {
        "view" -> Picker("Default view", DefaultViews, defaultView, { sheet = null }) { defaultView = it; sheet = null }
        "quality" -> Picker("Audio quality", Qualities, quality, { sheet = null }) { quality = it; sheet = null }
        "auto" -> Picker("Auto Scan", AutoScans, autoScan, { sheet = null }) { autoScan = it; sheet = null }
        "dups" -> AlertDialog(
            onDismissRequest = { sheet = null },
            containerColor = CardBg,
            title = { Text("Duplicates", color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { confirm = "keepAll" }) { Text("Keep best for all", color = Red) }
                    duplicateGroups.forEach { g ->
                        val keep = best(g)
                        Column {
                            Text(g.first().song.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(g.first().artists.firstOrNull()?.name ?: "", color = Dim, fontSize = 12.sp)
                            g.forEach { s ->
                                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pathOf(context, s.id), color = Dim, fontSize = 11.sp)
                                        if (s.id == keep.id) Text("Best", color = Blue, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = {
                                        removeEntries(listOf(s), "Removed from library (file kept)")
                                    }) { Text("Remove", color = Red) }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { sheet = null }) { Text("Done", color = Blue) } },
        )
    }

    when (confirm) {
        "keepAll" -> Confirm(
            "Keep best for all?",
            "For each duplicate group the best copy stays; the others are removed from your library list. Files on your device are not touched.",
            "Remove extras", { confirm = null },
        ) {
            val extras = duplicateGroups.flatMap { g -> val k = best(g); g.filter { it.id != k.id } }
            confirm = null; sheet = null
            removeEntries(extras, "Removed ${extras.size} duplicate entries")
        }
        "missing" -> Confirm(
            "Remove ${missing.size} missing songs?",
            "These songs are no longer on your device. Only their library entries are removed.",
            "Remove", { confirm = null },
        ) { val m = missing; confirm = null; removeEntries(m, "Removed ${m.size} entries") }
        "clear" -> Confirm(
            "Clear Library?",
            "Removes every local song from Lucid, including their likes, play counts and playlist spots. Your files stay on the device and a scan re-adds the songs, but that history is lost. Make a backup first.",
            "Clear", { confirm = null },
        ) { val all = songs; confirm = null; removeEntries(all, "Library cleared") }
    }

    watchReport?.let { report ->
        AlertDialog(
            onDismissRequest = { watchReport = null },
            containerColor = CardBg,
            title = { Text("Vanished songs", color = Color.White) },
            text = { Text(report, color = Dim, fontSize = 13.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { watchReport = null }) { Text("Close", color = Blue) } },
        )
    }
    removeFolder?.let { path ->
        Confirm(
            "Stop scanning this folder?",
            "$path will no longer be scanned. Songs already in your library stay until you clear or clean them.",
            "Remove", { removeFolder = null },
        ) {
            removeFolder = null
            scope.launch {
                context.dataStore.edit {
                    val now = decodeExcludedFolders(it[LocalIncludedFoldersKey] ?: "")
                    it[LocalIncludedFoldersKey] = encodeExcludedFolders(now - path)
                }
            }
        }
    }
}

@Composable
private fun Label(t: String) =
    Text(t.uppercase(), color = Color(0xFF9A9AA2), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, modifier = Modifier.padding(start = 8.dp, top = 12.dp))

@Composable
private fun Card(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth().lucidGlass(RoundedCornerShape(26.dp))) { content() }

@Composable
private fun ValueRow(title: String, value: String, icon: RowIcon? = null, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().rowDivider().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { LucidIconChip(icon); Spacer(Modifier.width(12.dp)) }
        Text(title, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("$value ›", color = Dim, fontSize = 15.sp)
    }

@Composable
private fun ToggleRow(title: String, value: Boolean, icon: RowIcon? = null, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().rowDivider().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { LucidIconChip(icon); Spacer(Modifier.width(12.dp)) }
        Text(title, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }

@Composable
private fun ActionRow(title: String, color: Color, icon: RowIcon? = null, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().rowDivider().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { LucidIconChip(icon); Spacer(Modifier.width(12.dp)) }
        Text(title, color = color, fontSize = 16.sp)
    }

@Composable
private fun Segmented(title: String, options: List<String>, selected: String, icon: RowIcon? = null, onSelect: (String) -> Unit) =
    LucidSegmented(title, options, selected, icon, onSelect)

@Composable
private fun Picker(title: String, options: List<String>, selected: String, onDismiss: () -> Unit, onPick: (String) -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text(title, color = Color.White) },
        text = {
            Column {
                options.forEach { o ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(o) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(o, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        if (o == selected) Text("✓", color = Blue, fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Blue) } },
    )

@Composable
private fun Confirm(title: String, body: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text(title, color = Color.White) },
        text = { Text(body, color = Dim) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action, color = Red) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Blue) } },
    )


/**
 * MediaStore keeps a single artist per file. This reads every artist from the file's own tags and rewrites only
 * the song-to-artist links. Songs, likes, play counts and playlists are not touched, and neither are your files.
 * Returns songs changed, songs whose tags could be read, and songs checked.
 */
private fun fixArtistTags(
    context: android.content.Context,
    database: com.convx.music.db.MusicDatabase,
    songs: List<Song>,
): Triple<Int, Int, Int> {
    var changed = 0
    var readable = 0
    for (s in songs) {
        val names = com.convx.music.utils.LocalArtistTags.read(context, s.id) ?: continue
        readable++
        val current = s.artists.map { it.name.lowercase() }
        if (names.map { it.lowercase() } == current) continue
        database.transaction {
            s.artists.forEach { delete(com.convx.music.db.entities.SongArtistMap(s.song.id, it.id, 0)) }
            names.forEachIndexed { i, name ->
                val id = "local_artist_${name.hashCode()}"
                insert(com.convx.music.db.entities.ArtistEntity(id = id, name = name, isLocal = true))
                insert(com.convx.music.db.entities.SongArtistMap(songId = s.song.id, artistId = id, position = i))
            }
        }
        changed++
    }
    return Triple(changed, readable, songs.size)
}

private fun isLyricFile(path: String): Boolean {
    val p = path.lowercase()
    return listOf(".lrc", ".srt", ".txt", ".vtt", ".ass", ".ttml", ".jpg", ".png", ".cue").any { p.endsWith(it) }
}
