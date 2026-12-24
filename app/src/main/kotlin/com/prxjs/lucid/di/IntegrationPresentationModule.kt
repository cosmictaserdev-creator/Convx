package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.JamViewModel
import com.prxjs.lucid.viewmodels.ListenTogetherViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val integrationPresentationModule = module {
    viewModelOf(::JamViewModel)
    viewModelOf(::ListenTogetherViewModel)
}
