package com.prxjs.lucid.data.settings

import androidx.datastore.preferences.core.Preferences
import com.prxjs.lucid.constants.AutoDjMixingEnabledKey
import com.prxjs.lucid.constants.BitPerfectKey
import com.prxjs.lucid.constants.CreativeTransitionsEnabledKey
import com.prxjs.lucid.constants.CrossfadeDurationKey
import com.prxjs.lucid.constants.CrossfadeEnabledKey
import com.prxjs.lucid.constants.CrossfadeGaplessKey
import com.prxjs.lucid.constants.DjDelayTypeKey
import com.prxjs.lucid.constants.DjReverbTypeKey
import com.prxjs.lucid.extensions.toEnum
import com.prxjs.lucid.playback.DjDelayType
import com.prxjs.lucid.playback.DjReverbType
import com.prxjs.lucid.playback.PlaybackSettings as SharedPlaybackSettings

internal fun Preferences.readPlaybackTransitionSettings(): SharedPlaybackSettings {
    val defaults = SharedPlaybackSettings()
    val seconds = this[CrossfadeDurationKey]
        ?.takeIf(Float::isFinite)
        ?: (defaults.crossfadeDurationMs / 1_000f)
    return defaults.copy(
        crossfadeEnabled = this[CrossfadeEnabledKey] ?: defaults.crossfadeEnabled,
        crossfadeDurationMs = (seconds.coerceIn(
            SharedPlaybackSettings.MIN_CROSSFADE_DURATION_MS / 1_000f,
            SharedPlaybackSettings.MAX_CROSSFADE_DURATION_MS / 1_000f,
        ) * 1_000).toLong(),
        crossfadeGapless = this[CrossfadeGaplessKey] ?: defaults.crossfadeGapless,
        autoMixEnabled = this[AutoDjMixingEnabledKey] ?: defaults.autoMixEnabled,
        creativeTransitionsEnabled = this[CreativeTransitionsEnabledKey] ?: defaults.creativeTransitionsEnabled,
        reverbType = this[DjReverbTypeKey].toEnum(DjReverbType.AUTO),
        delayType = this[DjDelayTypeKey].toEnum(DjDelayType.AUTO),
        bitPerfectEnabled = this[BitPerfectKey] ?: defaults.bitPerfectEnabled,
    ).normalized()
}
