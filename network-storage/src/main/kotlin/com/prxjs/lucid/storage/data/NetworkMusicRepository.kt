package com.prxjs.lucid.storage.data

import androidx.media3.datasource.DataSource
import com.prxjs.lucid.storage.domain.*
import com.prxjs.lucid.storage.playback.NetworkDataSourceFactory
import kotlinx.coroutines.Dispatchers

class NetworkMusicRepository(
    private val store: NetworkServerStore,
    private val webDav: WebDavFileSource = WebDavFileSource(),
    private val smb: SmbFileSource = SmbFileSource(),
    private val navidrome: NavidromeFileSource = NavidromeFileSource(),
    private val remote: RemoteNetworkLibraryRepository = RemoteNetworkLibraryRepository(store, webDav, smb, Dispatchers.IO, navidrome),
) : NetworkLibraryRepository by remote, NetworkMediaAccess by remote {
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun dataSourceFactory(downstream: DataSource.Factory): DataSource.Factory = NetworkDataSourceFactory(downstream, store, webDav, smb, navidrome)
}
