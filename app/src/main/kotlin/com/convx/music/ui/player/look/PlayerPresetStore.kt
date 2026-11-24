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
import com.convx.player.engine.look.LegacyDesign
import com.convx.player.engine.look.PlayerPreset

/** Switches the player between today's designs and engine looks, through the settings each one reads. */
object PlayerPresetStore {

    fun all(context: Context): List<PlayerPreset> =
        LegacyDesign.entries.map(PlayerPreset::Legacy) + LookStore.list(context).map(PlayerPreset::Composed)

    suspend fun apply(context: Context, preset: PlayerPreset) {
        context.dataStore.edit { prefs ->
            when (preset) {
                is PlayerPreset.Legacy -> {
                    prefs[PlayerEngineEnabledKey] = false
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
    fun current(prefs: Preferences): PlayerPreset {
        if (prefs[PlayerEngineEnabledKey] == true) {
            val id = prefs[ActivePlayerLookKey] ?: BuiltInLooks.Starter.id
            return PlayerPreset.Composed(BuiltInLooks.byId(id) ?: BuiltInLooks.Starter)
        }
        val design = LegacyDesign.from(
            appleStyle = prefs[UseAppleMusicPlayerKey] ?: true,
            artwork = prefs[PlayerArtworkStyleKey],
            look = prefs[PlayerLookKey],
        )
        return PlayerPreset.Legacy(design)
    }
}
