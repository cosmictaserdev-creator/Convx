package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.LibraryAlbumsViewModel
import com.prxjs.lucid.viewmodels.LibraryArtistsViewModel
import com.prxjs.lucid.viewmodels.LibraryMixViewModel
import com.prxjs.lucid.viewmodels.LibraryPlaylistsViewModel
import com.prxjs.lucid.viewmodels.LibrarySongsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val librarySectionsPresentationModule = module {
    viewModelOf(::LibrarySongsViewModel)
    viewModelOf(::LibraryArtistsViewModel)
    viewModelOf(::LibraryAlbumsViewModel)
    viewModelOf(::LibraryPlaylistsViewModel)
    viewModelOf(::LibraryMixViewModel)
}
