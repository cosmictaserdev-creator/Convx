/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.convx.music.constants.LucidAvatarPathKey
import com.convx.music.constants.LucidNameKey
import com.convx.music.ui.component.AccountAvatar
import com.convx.music.utils.dataStore
import com.convx.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Blue = Color(0xFF0A84FF)
private val Chip = Color(0xFF1C1C1E)
private val ChipOn = Color(0xFF3A3A3C)
private val Dim = Color(0xFF8E8E93)

private class Look(val top: Color, val bottom: Color, val dark: Boolean)

private val Looks = listOf(
    Look(Color(0xFFA67C37), Color(0xFF6B4A1D), true),
    Look(Color(0xFF2E7BEA), Color(0xFF0B2E66), true),
    Look(Color(0xFF2A2A2E), Color(0xFF000000), true),
    Look(Color(0xFFF2EADF), Color(0xFFD8CDBD), false),
)

private val GenreColors = listOf(
    Color(0xFF3B82F6), Color(0xFFE05A2B), Color(0xFF22A67A), Color(0xFFD99A1A), Color(0xFFD6508A),
)

private fun hours(ms: Long): String {
    val m = ms / 60_000L
    return if (m >= 60) "%.1f h".format(m / 60f) else "$m min"
}

@Composable
fun LucidShareProfileScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (name) = rememberPreference(LucidNameKey, defaultValue = "")
    val avatar by remember { context.dataStore.data.map { it[LucidAvatarPathKey] ?: "" } }.collectAsState(initial = "")
    val (ins, taste) = rememberLucidInsightsData()

    var showName by remember { mutableStateOf(true) }
    var showType by remember { mutableStateOf(true) }
    var showTaste by remember { mutableStateOf(true) }
    var showArtists by remember { mutableStateOf(true) }
    var showTracks by remember { mutableStateOf(true) }
    var showQuality by remember { mutableStateOf(false) }
    var look by remember { mutableIntStateOf(0) }
    var story by remember { mutableStateOf(true) }
    val layer = rememberGraphicsLayer()

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(
                "✕",
                color = Blue,
                fontSize = 22.sp,
                modifier = Modifier.align(Alignment.CenterStart).clip(CircleShape).clickable { navController.navigateUp() }.padding(8.dp),
            )
            Text("Share profile", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(if (story) 0.62f else 0.8f)
                    .aspectRatio(if (story) 0.56f else 0.9f)
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    },
            ) {
                ShareCard(
                    look = Looks[look],
                    name = name.ifBlank { "Lucid" },
                    avatar = avatar,
                    ins = ins,
                    taste = taste,
                    showName = showName,
                    showType = showType,
                    showTaste = showTaste,
                    showArtists = showArtists,
                    showTracks = showTracks,
                    showQuality = showQuality,
                )
            }

            Text("Show", color = Dim, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Toggle("Name and photo", showName, Modifier.weight(1f)) { showName = !showName }
                Toggle("Listener type", showType, Modifier.weight(1f)) { showType = !showType }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Toggle("Music taste", showTaste, Modifier.weight(1f)) { showTaste = !showTaste }
                Toggle("Sound quality", showQuality, Modifier.weight(1f)) { showQuality = !showQuality }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Toggle("Top artists", showArtists, Modifier.weight(1f)) { showArtists = !showArtists }
                Toggle("Top tracks", showTracks, Modifier.weight(1f)) { showTracks = !showTracks }
            }

            Text("Background", color = Dim, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(40.dp)).background(Chip).padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Looks.forEachIndexed { i, l ->
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(l.top, l.bottom)))
                            .border(if (look == i) 3.dp else 1.dp, if (look == i) Blue else Color(0x33FFFFFF), CircleShape)
                            .clickable { look = i },
                        contentAlignment = Alignment.Center,
                    ) { if (look == i) Text("✓", color = if (l.dark) Color.White else Color.Black, fontSize = 20.sp) }
                }
            }

            Text("Shape", color = Dim, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Toggle("Story", story, Modifier.weight(1f)) { story = true }
                Toggle("Square", !story, Modifier.weight(1f)) { story = false }
            }
            Spacer(Modifier.height(24.dp))
        }

        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton("Save", false, Modifier.weight(1f)) {
                scope.launch {
                    val bmp = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
                    val ok = bmp != null && saveToPictures(context, bmp)
                    Toast.makeText(context, if (ok) "Saved to Pictures/Lucid" else "Couldn't save the image", Toast.LENGTH_SHORT).show()
                }
            }
            ActionButton("Share", true, Modifier.weight(1f)) {
                scope.launch {
                    val bmp = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
                    if (bmp == null || !shareImage(context, bmp)) {
                        Toast.makeText(context, "Couldn't share the image", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (on) ChipOn else Chip)
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) Color.White else Dim, fontSize = 16.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
}

@Composable
private fun ActionButton(label: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (primary) Blue else Chip)
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun ShareCard(
    look: Look,
    name: String,
    avatar: String,
    ins: LucidInsights?,
    taste: TasteStats?,
    showName: Boolean,
    showType: Boolean,
    showTaste: Boolean,
    showArtists: Boolean,
    showTracks: Boolean,
    showQuality: Boolean,
) {
    val ink = if (look.dark) Color.White else Color(0xFF1A1A1A)
    val soft = ink.copy(alpha = 0.7f)
    val line = ink.copy(alpha = 0.18f)
    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(36.dp))
            .background(Brush.verticalGradient(listOf(look.top, look.bottom)))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showName) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccountAvatar(imageUrl = avatar.takeIf { it.isNotBlank() }?.let { "file://$it" }, name = name, size = 46.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(name, color = ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (ins != null) Text("Listening since ${ins.sinceLabel}", color = soft, fontSize = 11.sp, maxLines = 1)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        }
        if (ins == null) {
            Text("Play some music and your card fills in.", color = soft, fontSize = 14.sp)
            return@Column
        }
        if (showType && ins.tags.isNotEmpty()) {
            Text("Listener type", color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(ins.tags.first().first, color = ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(ins.tags.first().second, color = soft, fontSize = 11.sp)
            if (ins.tags.size > 1) Text(ins.tags.drop(1).joinToString(" · ") { it.first }, color = ink, fontSize = 11.sp)
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text(hours(ins.totalMs), color = ink, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("Listening time", color = soft, fontSize = 10.sp)
            }
            Column { Text("${ins.songsPlayed}", color = ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold); Text("Songs played", color = soft, fontSize = 10.sp) }
            Column { Text("${ins.artistsPlayed}", color = ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold); Text("Artists played", color = soft, fontSize = 10.sp) }
        }
        if (showTaste && taste != null && taste.genres.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            Text("Music taste", color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            val shown = taste.genres.take(5)
            val total = shown.sumOf { it.second }.coerceAtLeast(1L)
            Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
                shown.forEachIndexed { i, g ->
                    Box(Modifier.weight(g.second.toFloat().coerceAtLeast(1f)).fillMaxSize().background(GenreColors[i % GenreColors.size]))
                }
            }
            Text(
                shown.joinToString("  ") { "${it.first} ${(it.second * 100 / total)}%" },
                color = soft,
                fontSize = 10.sp,
                maxLines = 2,
            )
        }
        if (showQuality && taste != null && taste.lossless + taste.lossy > 0L) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            val all = (taste.lossless + taste.lossy).coerceAtLeast(1L)
            Text("Sound quality", color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("Lossless ${taste.lossless * 100 / all}% · Lossy ${taste.lossy * 100 / all}%", color = soft, fontSize = 11.sp)
        }
        if (showArtists || showTracks) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (showArtists) RankColumn("Top artists", ins.topArtists.take(3).map { it.title to hours(it.ms) }, ink, soft, Modifier.weight(1f))
                if (showTracks) RankColumn("Top tracks", ins.topTracks.take(3).map { it.title to it.subtitle }, ink, soft, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "Lucid",
            color = ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(ink.copy(alpha = 0.16f)).padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun RankColumn(title: String, rows: List<Pair<String, String>>, ink: Color, soft: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        rows.forEachIndexed { i, (a, b) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", color = ink, fontSize = 11.sp, modifier = Modifier.width(14.dp))
                Column {
                    Text(a, color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(b, color = soft, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private suspend fun saveToPictures(context: Context, bmp: Bitmap): Boolean = withContext(Dispatchers.IO) {
    try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "lucid_profile_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Lucid")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return@withContext false
        true
    } catch (_: Exception) {
        false
    }
}

private suspend fun shareImage(context: Context, bmp: Bitmap): Boolean {
    val file = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "share").also { it.mkdirs() }
            File(dir, "lucid_profile.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        } catch (_: Exception) {
            null
        }
    } ?: return false
    return try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share profile").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }
}
