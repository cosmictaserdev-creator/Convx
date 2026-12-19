package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.AccountViewModel
import com.prxjs.lucid.viewmodels.AccountSettingsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val accountPresentationModule = module {
    viewModelOf(::AccountViewModel)
    viewModelOf(::AccountSettingsViewModel)
}
