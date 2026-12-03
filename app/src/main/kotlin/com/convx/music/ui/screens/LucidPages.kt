/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.convx.music.LocalDatabase
import com.convx.music.constants.LocalExcludedFoldersKey
import com.convx.music.constants.LocalIncludedFoldersKey
import com.convx.music.constants.LocalOnlyModeKey
import com.convx.music.ui.theme.LucidFontFamily
import com.convx.music.utils.decodeExcludedFolders
import com.convx.music.utils.rememberPreference
import kotlinx.coroutines.flow.map

private val Cream = Color(0xFFF2EADF)
private val Dim = Color(0xFF9A948B)
private val Card = Color(0xFF1C1C1E)

@Composable
private fun LucidPage(navController: NavController, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            "‹  Back",
            color = Cream,
            fontSize = 17.sp,
            modifier = Modifier.clickable { navController.navigateUp() }.padding(vertical = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(title, fontFamily = LucidFontFamily, fontWeight = FontWeight.Normal, fontSize = 40.sp, color = Cream)
        Spacer(Modifier.height(20.dp))
        content()
        Spacer(Modifier.height(140.dp))
    }
}

@Composable
private fun LucidGroup(label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (label != null) {
        Text(label.uppercase(), color = Dim, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp))
    } else {
        Spacer(Modifier.height(20.dp))
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)) { content() }
}

@Composable
private fun LucidRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, color = Dim, fontSize = 13.sp)
        }
        if (onClick != null) Text("›", color = Dim, fontSize = 22.sp)
    }
}

@Composable
private fun LucidTiles(items: List<Pair<String, String>>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { (value, label) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp),
            ) {
                Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text(label, color = Dim, fontSize = 12.sp)
            }
        }
    }
}

/** The four Lucid pages, as one card on the Settings screen. */
@Composable
fun LucidShortcuts(navController: NavController) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)) {
        LucidRow("Local library", "Songs on this device and where they come from") { navController.navigate("lucid/local") }
        LucidRow("Network", "Connection and network storage") { navController.navigate("lucid/network") }
        LucidRow("Lyrics", "Look, language and sources") { navController.navigate("lucid/lyrics") }
        LucidRow("Devices", "Where your sound is going") { navController.navigate("lucid/devices") }
    }
}

@Composable
fun LucidLocalLibraryScreen(navController: NavController) {
    val database = LocalDatabase.current.get()
    val localCount by remember { database.allSongs().map { list -> list.count { it.song.isLocal } } }.collectAsState(initial = 0)
    val (included) = rememberPreference(LocalIncludedFoldersKey, "")
    val (excluded) = rememberPreference(LocalExcludedFoldersKey, "")
    val includedCount = remember(included) { decodeExcludedFolders(included).size }
    val excludedCount = remember(excluded) { decodeExcludedFolders(excluded).size }

    LucidPage(navController, "Local library") {
        LucidTiles(listOf("$localCount" to "Songs on device", "$includedCount" to "Music folders"))
        LucidGroup("Where music comes from") {
            LucidRow(
                "Scan device",
                if (includedCount == 0) "Choose a folder to start" else "$includedCount folder${if (includedCount == 1) "" else "s"} chosen",
            ) { navController.navigate("settings/scan_music") }
            LucidRow(
                "Excluded folders",
                if (excludedCount == 0) "None" else "$excludedCount excluded",
            ) { navController.navigate("settings/player/local_folders") }
            LucidRow("Network storage", "Add a server or NAS") { navController.navigate("settings/network_storage") }
        }
        LucidGroup("Housekeeping") {
            LucidRow("Storage and cache", "See what the app is using") { navController.navigate("settings/storage") }
            LucidRow("Backup and restore", "Move your library to another phone") { navController.navigate("settings/backup_restore") }
        }
    }
}

private fun connectionLabel(context: Context): String {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "Offline"
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Connected"
    }
}

@Composable
fun LucidNetworkScreen(navController: NavController) {
    val context = LocalContext.current
    val (localOnly) = rememberPreference(LocalOnlyModeKey, false)
    var tick by remember { mutableIntStateOf(0) }
    val connection = remember(tick) { connectionLabel(context) }

    LucidPage(navController, "Network") {
        LucidTiles(listOf(connection to "Connection", (if (localOnly) "Local only" else "Online") to "Mode"))
        LucidGroup("Settings") {
            LucidRow("Network settings", "Proxy, data saver and more") { navController.navigate("settings/network") }
            LucidRow("Network storage", "Servers, NAS and shared folders") { navController.navigate("settings/network_storage") }
            LucidRow("Check connection again") { tick++ }
        }
        Text(
            if (localOnly) "Local only mode is on, so songs play from this device and nothing streams."
            else "Local only mode is off, so online sources can stream.",
            color = Dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 4.dp, top = 12.dp),
        )
    }
}

@Composable
fun LucidLyricsScreen(navController: NavController) {
    LucidPage(navController, "Lyrics") {
        LucidGroup {
            LucidRow("Lyrics settings", "Sources, sync and display") { navController.navigate("settings/lyrics") }
            LucidRow("Romanization", "Show lyrics in Latin letters") { navController.navigate("settings/content/romanization") }
            LucidRow("Content settings", "Language and region") { navController.navigate("settings/content") }
        }
        Text(
            "Open a song's lyrics in the player to try your changes.",
            color = Dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 4.dp, top = 12.dp),
        )
    }
}

private fun deviceKind(type: Int): String? = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone speaker"
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headphones"
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB audio"
    AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI"
    else -> null
}

@Composable
fun LucidDevicesScreen(navController: NavController) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val outputs = remember(tick) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).mapNotNull { d ->
            val kind = deviceKind(d.type) ?: return@mapNotNull null
            val name = d.productName?.toString()?.takeIf { it.isNotBlank() }
            kind to name
        }.distinct()
    }

    LucidPage(navController, "Devices") {
        LucidGroup("Connected outputs") {
            if (outputs.isEmpty()) {
                LucidRow("Nothing found", "Connect headphones or a speaker, then refresh")
            } else {
                outputs.forEach { (kind, name) -> LucidRow(kind, name) }
            }
            LucidRow("Refresh") { tick++ }
        }
        LucidGroup("Sound") {
            LucidRow("Equalizer", "Shape the sound") { navController.navigate("settings/equalizer") }
            LucidRow("Listen together", "Play in sync with a friend") { navController.navigate("settings/integrations/listen_together") }
            LucidRow("Bluetooth settings", "Pair or switch a device") {
                context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
