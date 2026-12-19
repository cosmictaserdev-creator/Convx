package com.prxjs.lucid.di

import com.prxjs.lucid.ui.screens.equalizer.EQViewModel
import com.prxjs.lucid.ui.screens.equalizer.axion.AxionEqViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val equalizerPresentationModule = module {
    viewModelOf(::EQViewModel)
    viewModelOf(::AxionEqViewModel)
}
