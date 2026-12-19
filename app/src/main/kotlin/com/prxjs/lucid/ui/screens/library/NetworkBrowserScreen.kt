/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.prxjs.lucid.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.composables.sfsymbols.SfSymbol
import com.prxjs.lucid.LocalPlayerConnection
import com.prxjs.lucid.R
import com.prxjs.lucid.playback.queues.ListQueue
import com.prxjs.lucid.ui.component.ListItem
import com.prxjs.lucid.ui.component.ScreenLazyPage
import com.prxjs.lucid.ui.component.SymbolIcon
import com.prxjs.lucid.ui.component.sf
import com.prxjs.lucid.ui.ios.compat.AppTheme
import com.prxjs.lucid.ui.ios.compat.CircularProgressIndicator
import com.prxjs.lucid.ui.ios.compat.Text
import com.prxjs.lucid.ui.utils.bounceClick
import com.prxjs.lucid.utils.listItemShape
import com.prxjs.lucid.viewmodels.NetworkBrowserViewModel
import com.prxjs.lucid.storage.domain.NetworkMedia
import com.prxjs.lucid.storage.domain.RemotePath
import kotlinx.coroutines.launch

/** The bundled symbol library decides what exists; sf() throws on a name it lacks. */
internal val FolderSymbol: String by lazy {
    listOf("folder.fill", "folder").firstOrNull { SfSymbol.named(it) != null } ?: "music.note.list"
}

/** One SMB or WebDAV source as a folder tree: folders open in place, audio plays from that folder onward. */
@Composable
fun NetworkBrowserScreen(
    navController: NavController,
    serverId: String,
    viewModel: NetworkBrowserViewModel = koinViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val servers by viewModel.servers.collectAsStateWithLifecycle()
    val listing by viewModel.listing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(serverId) { viewModel.open(serverId, "") }
    BackHandler(enabled = listing.folder.isNotEmpty()) {
        viewModel.open(serverId, RemotePath.parent(listing.folder))
    }

    val title = listing.folder.substringAfterLast('/').ifEmpty { servers.firstOrNull { it.id == serverId }?.name.orEmpty() }
    // A repeated entry would give the lazy list the same key twice, which crashes it.
    val entries = remember(listing.entries) { listing.entries.distinctBy { it.path } }
    val songs = entries.filter { !it.directory && NetworkMedia.isAudio(it.name) }
    val rows = entries.filter { it.directory || NetworkMedia.isAudio(it.name) }

    ScreenLazyPage(title = title, onBack = { navController.navigateUp() }) {
        if (listing.loading || listing.failed || rows.isEmpty()) {
            item(key = "status") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    when {
                        listing.loading -> CircularProgressIndicator()
                        listing.failed -> Text(stringResource(R.string.network_storage_err_connection), color = AppTheme.colorScheme.error)
                        else -> Text(stringResource(R.string.no_results_found), color = AppTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            itemsIndexed(rows, key = { _, entry -> entry.path }) { index, entry ->
                ListItem(
                    title = entry.name,
                    subtitle = entry.size.takeIf { !entry.directory && it > 0 }?.let { "%.1f MB".format(it / 1_048_576.0) } ?: "",
                    thumbnailContent = {
                        SymbolIcon(
                            symbol = sf(if (entry.directory) FolderSymbol else "music.note.list"),
                            contentDescription = null,
                            size = 28.dp,
                        )
                    },
                    shape = listItemShape(index, rows.size),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick {
                            if (entry.directory) {
                                viewModel.open(serverId, entry.path)
                            } else {
                                scope.launch {
                                    val items = viewModel.mediaItems(serverId, songs)
                                    if (items.isNotEmpty()) {
                                        playerConnection.playQueue(
                                            ListQueue(items = items, startIndex = songs.indexOf(entry).coerceAtLeast(0)),
                                        )
                                    }
                                }
                            }
                        },
                )
            }
        }
    }
}
