package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.LyricsAppearanceViewModel
import com.prxjs.lucid.viewmodels.LyricsMenuViewModel
import com.prxjs.lucid.viewmodels.LyricsProviderViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val lyricsPresentationModule = module {
    viewModelOf(::LyricsAppearanceViewModel)
    viewModelOf(::LyricsMenuViewModel)
    viewModelOf(::LyricsProviderViewModel)
}
