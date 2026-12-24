package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.AppleMusicImportViewModel
import com.prxjs.lucid.viewmodels.AutoPlaylistViewModel
import com.prxjs.lucid.viewmodels.PlaylistsViewModel
import com.prxjs.lucid.viewmodels.SpotifyImportViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val playlistPresentationModule = module {
    viewModelOf(::PlaylistsViewModel)
    viewModelOf(::AutoPlaylistViewModel)
    viewModelOf(::SpotifyImportViewModel)
    viewModelOf(::AppleMusicImportViewModel)
}
