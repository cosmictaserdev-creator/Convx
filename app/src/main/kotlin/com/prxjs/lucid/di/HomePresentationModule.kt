package com.prxjs.lucid.di

import com.prxjs.lucid.viewmodels.NewReleaseViewModel
import com.prxjs.lucid.viewmodels.HomeViewModel
import com.prxjs.lucid.history.ListenHistoryRepository
import com.prxjs.lucid.history.ListenHistorySettingsRepository
import com.prxjs.lucid.utils.SyncUtils
import com.prxjs.lucid.ui.screens.wrapped.WrappedAudioService
import com.prxjs.lucid.ui.screens.wrapped.WrappedManager
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val homePresentationModule = module {
    viewModelOf(::NewReleaseViewModel)
    viewModel {
        val koin = getKoin()
        HomeViewModel(
            context = get(),
            database = get(),
            listenHistoryRepository = ValueProvider { koin.get<ListenHistoryRepository>() },
            listenHistorySettingsRepository = ValueProvider { koin.get<ListenHistorySettingsRepository>() },
            syncUtils = ValueProvider { koin.get<SyncUtils>() },
            wrappedManager = get<WrappedManager>(),
            wrappedAudioService = get<WrappedAudioService>(),
        )
    }
}
