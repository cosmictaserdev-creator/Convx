package com.prxjs.lucid.di

import com.prxjs.lucid.ui.screens.library.LocalMusicViewModel
import com.prxjs.lucid.ui.screens.library.apple.AppleLibraryViewModel
import com.prxjs.lucid.ui.screens.library.apple.AppleLocalSongsViewModel
import com.prxjs.lucid.viewmodels.LocalHomeViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val localLibraryPresentationModule = module {
    viewModelOf(::LocalMusicViewModel)
    viewModelOf(::LocalHomeViewModel)
    viewModelOf(::AppleLibraryViewModel)
    viewModelOf(::AppleLocalSongsViewModel)
}
