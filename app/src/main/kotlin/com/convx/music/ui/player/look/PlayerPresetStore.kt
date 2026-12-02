/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.convx.music.constants.ActivePlayerLookKey
import com.convx.music.constants.PlayerArtworkStyleKey
import com.convx.music.constants.PlayerEngineEnabledKey
import com.convx.music.constants.PlayerLookKey
import com.convx.music.constants.UseAppleMusicPlayerKey
import com.convx.music.utils.dataStore
import com.convx.music.ui.player.PlayerBackgroundChoice
import com.convx.music.constants.PlayerBackgroundStyleKey
import com.convx.music.constants.PlayerStaticColorKey
import com.convx.music.constants.PlayerGradientStopsKey
import com.convx.music.constants.PlayerGradientAngleKey
import com.convx.player.engine.look.LegacyDesign
import com.convx.player.engine.look.PlayerPreset
import com.convx.player.engine.look.PlayerLook
import com.convx.player.engine.look.LookLayout

/** Switches the player between today's designs and engine looks, through the settings each one reads. */
object PlayerPresetStore {

    fun all(context: Context): List<PlayerPreset> =
        LegacyDesign.entries.filter { it.appleStyle }.map(PlayerPreset::Legacy) +
            LookStore.list(context).filterNot { it.id == PresetLooks.AppleHero.id }.map(PlayerPreset::Composed)

    internal fun classicLook(design: LegacyDesign): PlayerLook? = when (design) {
        LegacyDesign.Card -> PresetLooks.Card
        LegacyDesign.Vinyl -> PresetLooks.Vinyl
        LegacyDesign.Clover -> PresetLooks.Clover
        else -> null
    }

    internal fun lockedDesign(preset: PlayerPreset): LegacyDesign? = when (preset) {
        is PlayerPreset.Legacy -> preset.design
        is PlayerPreset.Composed -> preset.look.layout.classicDesign()
    }

    internal fun LookLayout.classicDesign(): LegacyDesign? = when (this) {
        LookLayout.ClassicCard -> LegacyDesign.Card
        LookLayout.ClassicVinyl -> LegacyDesign.Vinyl
        LookLayout.ClassicClover -> LegacyDesign.Clover
        LookLayout.Grid -> null
    }

    suspend fun apply(context: Context, preset: PlayerPreset) = apply(context, preset, null)

    internal suspend fun apply(context: Context, preset: PlayerPreset, background: PlayerBackgroundChoice?) {
        context.dataStore.edit { prefs ->
            if (background != null) {
                prefs[PlayerBackgroundStyleKey] = background.style.name
                prefs[PlayerStaticColorKey] = background.color
                prefs[PlayerGradientStopsKey] = background.stops
                prefs[PlayerGradientAngleKey] = background.angle
            }
            when (preset) {
                is PlayerPreset.Legacy -> {
                    val classic = classicLook(preset.design)
                    prefs[PlayerEngineEnabledKey] = classic != null
                    if (classic != null) prefs[ActivePlayerLookKey] = classic.id
                    prefs[UseAppleMusicPlayerKey] = preset.design.appleStyle
                    prefs[PlayerArtworkStyleKey] = preset.design.artwork
                    prefs[PlayerLookKey] = preset.design.look
                }
                is PlayerPreset.Composed -> {
                    prefs[PlayerEngineEnabledKey] = true
                    prefs[ActivePlayerLookKey] = preset.look.id
                }
            }
        }
    }

    /** The preset the current settings describe; a user who never chose one sees their current design. */
    fun currentId(prefs: Preferences): String = if (prefs[PlayerEngineEnabledKey] == true) {
        val id = prefs[ActivePlayerLookKey] ?: BuiltInLooks.Starter.id
        if (id == PresetLooks.AppleHero.id) PlayerPreset.Legacy(LegacyDesign.AppleHero).id else id
    } else {
        current(prefs).id
    }

    fun current(prefs: Preferences): PlayerPreset {
        if (prefs[PlayerEngineEnabledKey] == true) {
            val id = prefs[ActivePlayerLookKey] ?: BuiltInLooks.Starter.id
            return if (id == PresetLooks.AppleHero.id) PlayerPreset.Legacy(LegacyDesign.AppleHero)
            else PlayerPreset.Composed(BuiltInLooks.byId(id) ?: BuiltInLooks.Starter)
        }
        val design = LegacyDesign.from(
            appleStyle = prefs[UseAppleMusicPlayerKey] ?: true,
            artwork = prefs[PlayerArtworkStyleKey],
            look = prefs[PlayerLookKey],
        )
        return classicLook(design)?.let(PlayerPreset::Composed) ?: PlayerPreset.Legacy(design)
    }
}
