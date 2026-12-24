package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.YouTubeBrowseViewModel
import com.prxjs.lucid.viewmodels.BrowseViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val browsePresentationModule = module {
    viewModelOf(::YouTubeBrowseViewModel)
    viewModelOf(::BrowseViewModel)
}
