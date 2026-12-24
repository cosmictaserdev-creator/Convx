package com.prxjs.lucid.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prxjs.lucid.constants.HomeHeroCardEnabledKey
import com.prxjs.lucid.constants.HomeSectionHiddenKey
import com.prxjs.lucid.constants.HomeSectionOrderKey
import com.prxjs.lucid.constants.InnerTubeCookieKey
import com.prxjs.lucid.constants.RandomizeHomeOrderKey
import com.prxjs.lucid.constants.ShowHomeFabKey
import com.prxjs.lucid.constants.ShowHomeMoodFiltersKey
import com.prxjs.lucid.utils.cachedPreferenceSnapshot
import com.prxjs.lucid.utils.dataStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Every read-only setting Home reacts to, behind one collector instead of one per key. */
@Immutable
internal data class HomePrefs(
    val innerTubeCookie: String = "",
    val randomizeOrder: Boolean = true,
    val heroCard: Boolean = true,
    val sectionOrder: String = "",
    val hiddenSections: String = "",
    val moodFilters: Boolean = true,
    val fab: Boolean = true,
)

internal fun Preferences.toHomePrefs() = HomePrefs(
    innerTubeCookie = this[InnerTubeCookieKey] ?: "",
    randomizeOrder = this[RandomizeHomeOrderKey] ?: true,
    heroCard = this[HomeHeroCardEnabledKey] ?: true,
    sectionOrder = this[HomeSectionOrderKey] ?: "",
    hiddenSections = this[HomeSectionHiddenKey] ?: "",
    moodFilters = this[ShowHomeMoodFiltersKey] ?: true,
    fab = this[ShowHomeFabKey] ?: true,
)

@Composable
internal fun rememberHomePrefs(): HomePrefs {
    val store = LocalContext.current.dataStore
    val initial = remember(store) { store.cachedPreferenceSnapshot()?.toHomePrefs() ?: HomePrefs() }
    return remember(store) { store.data.map { it.toHomePrefs() }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initial).value
}
