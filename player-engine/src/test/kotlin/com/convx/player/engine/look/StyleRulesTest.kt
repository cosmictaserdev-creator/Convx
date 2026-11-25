/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import com.convx.player.engine.element.ElementCatalog
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleRulesTest {
    @Test
    fun dialSeekIsABigSquare() {
        val rules = ElementCatalog.specFor(LookNode("s", ElementTypes.SEEK_BAR, "gauge")).rules
        assertTrue(rules.square)
        assertEquals(3, rules.thickness.first)
    }

    @Test
    fun plainSeekKeepsOneRow() {
        assertEquals(1..1, ElementCatalog.specFor(LookNode("s", ElementTypes.SEEK_BAR, "v2")).rules.thickness)
    }

    @Test
    fun reelsCoverIsNotSquare() {
        val node = LookNode("a", ElementTypes.ARTWORK, "normal", JsonObject(mapOf("shape" to JsonPrimitive("reels"))))
        assertTrue(!ElementCatalog.specFor(node).rules.square)
    }
}
