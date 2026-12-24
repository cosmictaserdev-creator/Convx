package com.prxjs.lucid.di

import com.prxjs.lucid.ui.screens.search.AppleSearchViewModel
import com.prxjs.lucid.ui.screens.search.suggestions.SuggestionsViewModel
import com.prxjs.lucid.viewmodels.MoodAndGenresViewModel
import com.prxjs.lucid.viewmodels.OnlineSearchViewModel
import com.prxjs.lucid.viewmodels.OnlineSearchSuggestionViewModel
import com.prxjs.lucid.viewmodels.ExploreViewModel
import com.prxjs.lucid.viewmodels.LocalSearchViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val searchPresentationModule = module {
    viewModelOf(::AppleSearchViewModel)
    viewModelOf(::SuggestionsViewModel)
    viewModelOf(::MoodAndGenresViewModel)
    viewModelOf(::OnlineSearchViewModel)
    viewModelOf(::OnlineSearchSuggestionViewModel)
    viewModelOf(::ExploreViewModel)
    viewModelOf(::LocalSearchViewModel)
}
