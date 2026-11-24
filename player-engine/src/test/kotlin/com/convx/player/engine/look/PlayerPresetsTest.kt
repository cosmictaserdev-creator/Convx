/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerPresetsTest {

    @Test
    fun `old settings map to the design they show`() {
        assertEquals(LegacyDesign.AppleHero, LegacyDesign.from(appleStyle = true, artwork = "CARD", look = "HERO"))
        assertEquals(LegacyDesign.AppleSquared, LegacyDesign.from(appleStyle = true, artwork = "VINYL", look = "SQUARED"))
        assertEquals(LegacyDesign.Vinyl, LegacyDesign.from(appleStyle = false, artwork = "VINYL", look = null))
        assertEquals(LegacyDesign.Clover, LegacyDesign.from(appleStyle = false, artwork = "CLOVER", look = "HERO"))
        assertEquals(LegacyDesign.Card, LegacyDesign.from(appleStyle = false, artwork = null, look = null))
    }

    @Test
    fun `every legacy design round-trips through its id`() {
        LegacyDesign.entries.forEach { design ->
            val preset = PlayerPreset.Legacy(design)
            assertEquals(preset, PlayerPreset.Legacy.fromId(preset.id))
        }
    }

    @Test
    fun `an id that isn't a legacy design is not mistaken for one`() {
        assertNull(PlayerPreset.Legacy.fromId("builtin-starter"))
        assertNull(PlayerPreset.Legacy.fromId("legacy-Teleporter"))
    }
}
