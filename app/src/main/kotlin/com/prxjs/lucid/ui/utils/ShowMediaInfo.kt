/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.utils

import androidx.compose.runtime.collectAsState
import com.prxjs.lucid.ui.player.agreesWith
import android.content.ClipData
import android.content.ClipboardManager
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.prxjs.lucid.ui.ios.compat.AppTheme
import com.prxjs.lucid.ui.ios.compat.Text
import com.prxjs.lucid.ui.ios.compat.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.music.innertube.models.MediaInfo
import com.prxjs.lucid.LocalDatabase
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.R
import com.prxjs.lucid.utils.LocalAudioProperties
import com.prxjs.lucid.utils.readLocalAudioProperties
import com.prxjs.lucid.db.entities.FormatEntity
import com.prxjs.lucid.db.entities.Song
import com.prxjs.lucid.ui.component.LocalBottomSheetPageState
import com.prxjs.lucid.ui.component.shimmer.ShimmerHost
import com.prxjs.lucid.ui.component.shimmer.TextPlaceholder
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShowMediaInfo(videoId: String) {
    if (videoId.isBlank() || videoId.isEmpty()) return

    val windowInsets = WindowInsets.systemBars
    var info by remember { mutableStateOf<MediaInfo?>(null) }
    val database = LocalDatabase.current.get()
    var song by remember { mutableStateOf<Song?>(null) }
    var currentFormat by remember { mutableStateOf<FormatEntity?>(null) }
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val sheetState = LocalBottomSheetPageState.current
    val clipboardManager = LocalClipboard.current

    LaunchedEffect(Unit, videoId) {
        info = YouTube.getMediaInfo(videoId).getOrNull()
    }
    LaunchedEffect(Unit, videoId) {
        database.song(videoId).collect { song = it }
    }
    LaunchedEffect(Unit, videoId) {
        database.format(videoId).collect { currentFormat = it }
    }

    // While this song is the one playing, the decoder's format wins over a stale stored row.
    val playingId = playerConnection?.mediaMetadata?.collectAsStateWithLifecycle()?.value?.id
    val liveFormat = com.prxjs.lucid.ui.player.rememberLiveAudioFormat(playerConnection.takeIf { playingId == videoId })
    val shownFormat = currentFormat?.takeIf { it.agreesWith(liveFormat) }
        ?: liveFormat?.sampleMimeType?.let { mime ->
            FormatEntity(
                id = videoId,
                itag = currentFormat?.itag ?: 0,
                mimeType = mime,
                codecs = liveFormat.codecs ?: mime.substringAfterLast('/'),
                bitrate = liveFormat.averageBitrate.takeIf { it > 0 } ?: liveFormat.bitrate.coerceAtLeast(0),
                sampleRate = liveFormat.sampleRate.takeIf { it > 0 },
                contentLength = currentFormat?.contentLength ?: 0L,
                loudnessDb = currentFormat?.loudnessDb,
                playbackUrl = null,
            )
        }

    // Local songs have no FormatEntity row; their IDs are MediaStore URIs. Read the file size
    // on demand so it stays current if the file is replaced.
    var localFileSize by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(song?.song?.isLocal, videoId) {
        localFileSize = if (song?.song?.isLocal != true) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver
                        .openAssetFileDescriptor(videoId.toUri(), "r")
                        ?.use { it.length }
                        ?.takeIf { it >= 0 }
                }.getOrNull()
            }
        }
    }

    // Same reasoning as localFileSize above: only the YouTube playback and download
    // paths write a FormatEntity, so for an on-device file every one of the format rows
    // below (codec, bitrate, sample rate) read "N/A". These come off the file itself.
    var localProperties by remember { mutableStateOf<LocalAudioProperties?>(null) }
    LaunchedEffect(song?.song?.isLocal, videoId) {
        localProperties = if (song?.song?.isLocal != true) {
            null
        } else {
            readLocalAudioProperties(context, videoId)
        }
    }

    val albumArtShape = RoundedCornerShape(24.dp)

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = windowInsets.asPaddingValues().calculateBottomPadding())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.song_info),
                    style = AppTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.colorScheme.onBackground
                )
                TextButton(onClick = { sheetState.dismiss() }) {
                    Text(stringResource(R.string.done))
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(albumArtShape)
                    .background(AppTheme.colorScheme.surfaceVariant)
            ) {
                val imageUrl = song?.thumbnailUrl
                    ?: "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg"

                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }

        if (song != null || info != null) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoItem(
                            label = stringResource(R.string.song_info_title_label),
                            value = song?.title ?: info?.title ?: stringResource(R.string.unknown),
                            modifier = Modifier.weight(1f)
                        )
                        InfoItem(
                            label = stringResource(R.string.artist),
                            value = song?.artists?.joinToString { it.name }
                                ?: info?.author
                                ?: stringResource(R.string.unknown),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val duration = song?.song?.duration?.let { totalSeconds ->
                            val minutes = totalSeconds / 60
                            val seconds = totalSeconds % 60
                            "%d:%02d".format(minutes, seconds)
                        } ?: stringResource(R.string.unknown)
                        InfoItem(
                            label = stringResource(R.string.song_info_duration_label),
                            value = duration,
                            modifier = Modifier.weight(1f)
                        )
                        InfoItem(
                            label = stringResource(R.string.media_id),
                            value = song?.id ?: videoId,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val viewCount = info?.viewCount?.let { shortNumberFormatter(it) } ?: "N/A"
                        InfoItem(
                            label = stringResource(R.string.views),
                            value = stringResource(R.string.song_info_views_count, viewCount),
                            modifier = Modifier.weight(1f)
                        )
                        val likeCount = info?.like?.let { shortNumberFormatter(it) } ?: "N/A"
                        InfoItem(
                            label = stringResource(R.string.likes),
                            value = stringResource(R.string.song_info_likes_count, likeCount),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoItem(
                            label = stringResource(R.string.dislikes),
                            value = info?.dislike?.let { shortNumberFormatter(it) } ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                        InfoItem(
                            label = stringResource(R.string.subscribers),
                            value = info?.subscribers ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoItem(
                            label = stringResource(R.string.song_info_itag_label),
                            value = currentFormat?.itag?.toString() ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                        InfoItem(
                            label = stringResource(R.string.loudness),
                            value = currentFormat?.loudnessDb?.let { "$it dB" } ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoItem(
                            label = stringResource(R.string.mime_type),
                            value = shownFormat?.mimeType?.substringBefore(";")
                                ?: localProperties?.mimeType
                                ?: stringResource(R.string.song_info_standard),
                            modifier = Modifier.weight(1f)
                        )
                        InfoItem(
                            label = stringResource(R.string.bitrate),
                            value = (shownFormat?.bitrate?.takeIf { it > 0 } ?: localProperties?.bitrateBps)
                                ?.let { "${it / 1000} Kbps" } ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoItem(
                            label = stringResource(R.string.codecs),
                            // A local file has no "codecs" string of its own, so the
                            // container subtype stands in for it, with the bit depth
                            // appended when the format declares one.
                            value = shownFormat?.codecs
                                ?: localProperties?.let { props ->
                                    val codec = props.mimeType?.substringAfterLast('/')?.uppercase()
                                    val depth = props.bitsPerSample?.let { "${'$'}it-bit " }.orEmpty()
                                    codec?.let { depth + it }
                                }
                                ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                        InfoItem(
                            label = stringResource(R.string.sample_rate),
                            value = (shownFormat?.sampleRate ?: localProperties?.sampleRateHz)
                                ?.let { rate ->
                                    val channels = localProperties?.channelCount
                                        ?.let { " \u00b7 ${it}ch" }.orEmpty()
                                    "$rate Hz$channels"
                                } ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoItem(
                            label = stringResource(R.string.file_size),
                            value = (localFileSize ?: shownFormat?.contentLength)?.let {
                                Formatter.formatShortFileSize(context, it)
                            } ?: "N/A",
                            modifier = Modifier.weight(1f)
                        )
                        InfoItem(
                            label = stringResource(R.string.volume),
                            value = if (playerConnection != null)
                                "${(playerConnection.player.volume * 100).toInt()}%"
                            else "N/A",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Description (full width at bottom)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.description),
                        style = AppTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AppTheme.colorScheme.onSurfaceVariant
                    )
                    if (info == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            com.prxjs.lucid.ui.component.TextBlockSkeleton(lines = 3)
                        }
                    } else {
                        Text(
                            text = info?.description ?: stringResource(R.string.song_info_no_description),
                            style = AppTheme.typography.bodyMedium,
                            color = AppTheme.colorScheme.onBackground
                        )
                    }
                }
            }

        } else {
            // Loading state before song/info data arrives
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ShimmerHost {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextPlaceholder()
                            TextPlaceholder()
                            TextPlaceholder()
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun InfoItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .padding(end = 8.dp)
            .clickable {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText(label, value))
                Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
            },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = AppTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = AppTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = AppTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = AppTheme.colorScheme.onBackground
        )
    }
}

fun shortNumberFormatter(count: Int): String {
    return when {
        count < 1000 -> count.toString()
        count < 1_000_000 -> String.format("%.1fk", count / 1000.0)
        else -> String.format("%.1fM", count / 1_000_000.0)
    }
}
