/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

/** Today's player designs, still drawn by the classic and Apple-style players until each is rebuilt as a look. */
enum class LegacyDesign(val appleStyle: Boolean, val artwork: String, val look: String) {
    Card(appleStyle = false, artwork = "CARD", look = "SQUARED"),
    Vinyl(appleStyle = false, artwork = "VINYL", look = "SQUARED"),
    Clover(appleStyle = false, artwork = "CLOVER", look = "SQUARED"),
    AppleSquared(appleStyle = true, artwork = "CARD", look = "SQUARED"),
    AppleHero(appleStyle = true, artwork = "CARD", look = "HERO"),
    ;

    companion object {
        /** The design the old settings describe. */
        fun from(appleStyle: Boolean, artwork: String?, look: String?): LegacyDesign = when {
            appleStyle && look == AppleHero.look -> AppleHero
            appleStyle -> AppleSquared
            artwork == Vinyl.artwork -> Vinyl
            artwork == Clover.artwork -> Clover
            else -> Card
        }
    }
}

/** One choice in the player picker: a look drawn by the engine, or one of today's designs. */
sealed interface PlayerPreset {
    val id: String

    data class Composed(val look: PlayerLook) : PlayerPreset {
        override val id: String get() = look.id
    }

    data class Legacy(val design: LegacyDesign) : PlayerPreset {
        override val id: String get() = LEGACY_PREFIX + design.name

        companion object {
            const val LEGACY_PREFIX = "legacy-"

            fun fromId(id: String): Legacy? =
                id.takeIf { it.startsWith(LEGACY_PREFIX) }
                    ?.let { name -> LegacyDesign.entries.firstOrNull { LEGACY_PREFIX + it.name == name } }
                    ?.let(::Legacy)
        }
    }
}
