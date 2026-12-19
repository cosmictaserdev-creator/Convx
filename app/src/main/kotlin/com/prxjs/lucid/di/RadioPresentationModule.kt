package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.RadioStationViewModel
import com.prxjs.lucid.viewmodels.RadioViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val radioPresentationModule = module {
    viewModelOf(::RadioStationViewModel)
    viewModelOf(::RadioViewModel)
}
