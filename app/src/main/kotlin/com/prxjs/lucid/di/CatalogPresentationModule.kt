package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.AlbumViewModel
import com.prxjs.lucid.viewmodels.AiDjSetViewModel
import com.prxjs.lucid.viewmodels.ArtistAlbumsViewModel
import com.prxjs.lucid.viewmodels.ArtistViewModel
import com.prxjs.lucid.viewmodels.ArtistSongsViewModel
import com.prxjs.lucid.viewmodels.SongInsightViewModel
import com.prxjs.lucid.viewmodels.TopPlaylistViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val catalogPresentationModule = module {
    viewModelOf(::AlbumViewModel)
    viewModelOf(::ArtistViewModel)
    viewModelOf(::ArtistSongsViewModel)
    viewModelOf(::ArtistAlbumsViewModel)
    viewModelOf(::TopPlaylistViewModel)
    viewModelOf(::AiDjSetViewModel)
    viewModelOf(::SongInsightViewModel)
}
