package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.NetworkBrowserViewModel
import com.prxjs.lucid.viewmodels.NetworkStorageViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val networkStoragePresentationModule = module {
    viewModelOf(::NetworkStorageViewModel)
    viewModelOf(::NetworkBrowserViewModel)
}
