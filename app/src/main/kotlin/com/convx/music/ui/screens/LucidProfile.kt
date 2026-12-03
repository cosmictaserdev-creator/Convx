/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import com.convx.music.LocalDatabase
import com.convx.music.constants.LucidAvatarPathKey
import com.convx.music.constants.LucidNameKey
import com.convx.music.ui.component.AccountAvatar
import com.convx.music.ui.component.LucidField
import com.convx.music.ui.theme.LucidFontFamily
import com.convx.music.utils.dataStore
import com.convx.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Cream = Color(0xFFF2EADF)
private val Dim = Color(0xFF9A948B)
private val Card = Color(0xFF1C1C1E)
private const val DAY_MS = 24L * 60 * 60 * 1000

/** Reads the picked photo, crops it to a centred square and stores it in app storage. */
private suspend fun saveAvatar(context: android.content.Context, uri: android.net.Uri): String? = withContext(Dispatchers.IO) {
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@withContext null
        val side = minOf(bmp.width, bmp.height)
        val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val out = Bitmap.createScaledBitmap(square, 512, 512, true)
        val dir = File(context.filesDir, "profile").also { it.mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        file.absolutePath
    } catch (_: Exception) {
        null
    }
}

private fun formatTime(ms: Long?): String {
    val minutes = (ms ?: 0L) / 60_000L
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "$h h $m min" else "$m min"
}

@Composable
fun LucidProfileScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (name) = rememberPreference(LucidNameKey, defaultValue = "")
    val avatar by remember { context.dataStore.data.map { it[LucidAvatarPathKey] ?: "" } }.collectAsState(initial = "")
    var draft by remember(name) { mutableStateOf(name) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = saveAvatar(context, uri)
            if (path != null) context.dataStore.edit { it[LucidAvatarPathKey] = path }
        }
    }

    val database = LocalDatabase.current.get()
    val now = remember { System.currentTimeMillis() }
    val allTime by remember { database.getTotalPlayTimeInRange(0L, now) }.collectAsState(initial = null)
    val month by remember { database.getTotalPlayTimeInRange(now - 30 * DAY_MS, now) }.collectAsState(initial = null)
    val year by remember { database.getTotalPlayTimeInRange(now - 365 * DAY_MS, now) }.collectAsState(initial = null)

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "‹  Settings",
            color = Cream,
            fontSize = 17.sp,
            modifier = Modifier.align(Alignment.Start).clickable { navController.navigateUp() }.padding(vertical = 8.dp),
        )
        Spacer(Modifier.height(12.dp))
        var showPhoto by remember { mutableStateOf(false) }
        var editing by remember { mutableStateOf(false) }
        AccountAvatar(
            imageUrl = avatar.takeIf { it.isNotBlank() }?.let { "file://$it" },
            name = name,
            size = 108.dp,
            modifier = Modifier.clickable { showPhoto = true },
        )
        Spacer(Modifier.height(4.dp))
        Column(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable { draft = name; editing = true }
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (name.isBlank()) "LUCID" else name.uppercase(),
                fontFamily = LucidFontFamily,
                fontSize = 44.sp,
                color = Cream,
            )
        }
        if (showPhoto) {
            LucidGlassDialog(onDismiss = { showPhoto = false }) {
                Text("Profile photo", color = Cream, fontSize = 20.sp, modifier = Modifier.padding(top = 22.dp, bottom = 10.dp).align(Alignment.CenterHorizontally))
                GlassAction("Choose photo") {
                    showPhoto = false
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (avatar.isNotBlank()) {
                    GlassAction("Remove photo", Color(0xFFFF6B63)) {
                        showPhoto = false
                        scope.launch {
                            withContext(Dispatchers.IO) { File(context.filesDir, "profile").listFiles()?.forEach { it.delete() } }
                            context.dataStore.edit { it[LucidAvatarPathKey] = "" }
                        }
                    }
                }
                GlassAction("Cancel", Dim) { showPhoto = false }
            }
        }
        if (editing) {
            LucidGlassDialog(onDismiss = { editing = false }) {
                Text("Your name", color = Cream, fontSize = 20.sp, modifier = Modifier.padding(top = 22.dp, bottom = 14.dp).align(Alignment.CenterHorizontally))
                Box(Modifier.padding(horizontal = 20.dp)) {
                    LucidField(value = draft, onValueChange = { if (it.length <= 32) draft = it }, placeholder = "Your name")
                }
                Spacer(Modifier.height(14.dp))
                GlassAction("Save") {
                    scope.launch { context.dataStore.edit { it[LucidNameKey] = draft.trim() } }
                    editing = false
                }
                GlassAction("Cancel", Dim) { editing = false }
            }
        }

        val (insights, taste) = rememberLucidInsightsData()
        if (insights != null) {
            if (insights.tags.isNotEmpty()) {
                Text(
                    insights.tags.joinToString(" · ") { it.first },
                    color = Color(0xFF0A84FF),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            val mix = taste?.genres?.take(3)?.joinToString(", ") { it.first }
            if (!mix.isNullOrBlank()) {
                Text("A mix of $mix", color = Dim, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            Text("Listening since ${insights.sinceLabel}", color = Dim, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        NowPlayingCard()

        Spacer(Modifier.height(28.dp))
        Text("LISTENING TIME", color = Dim, fontSize = 13.sp, modifier = Modifier.align(Alignment.Start).padding(start = 4.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)) {
            StatRow("All time", formatTime(allTime))
            StatRow("Last 30 days", formatTime(month))
            StatRow("Last 12 months", formatTime(year))
        }

        LucidInsightsSection(navController, insights, taste)

        Spacer(Modifier.height(24.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)) {
            LinkRow("Top songs, artists and albums") { navController.navigate("stats") }
            LinkRow("Share profile") { navController.navigate("lucid/share_profile") }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 16.sp)
        Text(value, color = Color(0xFF0A84FF), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Color.White, fontSize = 16.sp)
        Text("›", color = Dim, fontSize = 18.sp)
    }
}


/** A frosted-glass popup: blurs what is behind the window and layers a translucent sheet on top. */
@Composable
private fun LucidGlassDialog(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val window = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        androidx.compose.runtime.SideEffect {
            window?.let { w ->
                w.setDimAmount(0.3f)
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    w.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    val a = w.attributes
                    a.blurBehindRadius = 40
                    w.attributes = a
                }
            }
        }
        val shape = RoundedCornerShape(30.dp)
        Column(
            Modifier
                .padding(horizontal = 36.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xCC161618))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x08FFFFFF))))
                .border(1.dp, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x14FFFFFF))), shape)
                .padding(bottom = 6.dp),
            content = content,
        )
    }
}

@Composable
private fun GlassAction(label: String, color: Color = Cream, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = color, fontSize = 17.sp) }
}


@Composable
private fun androidx.compose.foundation.layout.ColumnScope.NowPlayingCard() {
    val pc = com.convx.music.LocalPlayerConnection.current ?: return
    val meta by pc.mediaMetadata.collectAsState()
    val m = meta ?: return
    var pos by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var dur by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    LaunchedEffect(m.id) {
        while (true) {
            pos = pc.player.currentPosition.coerceAtLeast(0L)
            dur = pc.player.duration.takeIf { it > 0 } ?: (m.duration * 1000L)
            kotlinx.coroutines.delay(500)
        }
    }
    Spacer(Modifier.height(22.dp))
    Text("NOW PLAYING", color = Dim, fontSize = 13.sp, modifier = Modifier.align(Alignment.Start).padding(start = 4.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Card).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            coil3.compose.AsyncImage(
                model = m.thumbnailUrl,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2C2C2E)),
            )
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(m.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(m.artists.joinToString(", ") { it.name }, color = Dim, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF3A3A3C))) {
            Box(Modifier.fillMaxWidth(if (dur > 0) (pos.toFloat() / dur).coerceIn(0.01f, 1f) else 0.01f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF0A84FF)))
        }
    }
}
