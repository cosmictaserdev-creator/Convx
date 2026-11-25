/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import com.convx.player.engine.element.ElementCatalog
import com.convx.player.engine.layout.FrameSpec
import com.convx.player.engine.layout.LayoutSolver
import com.convx.player.engine.look.LookValidator
import com.convx.player.engine.look.PlayerLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShippedLooksTest {

    @Test
    fun everyShippedLookIsValid() {
        BuiltInLooks.all.forEach { look ->
            assertEquals("${look.name}: ${LookValidator.validate(look)}", emptyList<Any>(), LookValidator.validate(look))
        }
    }

    @Test
    fun everyShippedLookHasUniqueId() {
        val ids = BuiltInLooks.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun everyShippedLookUsesKnownElements() {
        BuiltInLooks.all.flatMap { it.nodes }.forEach { node -> assertTrue(node.type, ElementCatalog.isKnown(node.type)) }
    }

    @Test
    fun everyShippedLookSurvivesJson() {
        BuiltInLooks.all.forEach { look -> assertEquals(look, PlayerLook.fromJson(look.toJson())) }
    }

    @Test
    fun nothingIsDroppedOnTheReferencePhone() {
        val solver = LayoutSolver()
        BuiltInLooks.all.forEach { look ->
            listOf(FrameSpec(width = 393f, height = 852f), FrameSpec(width = 852f, height = 393f)).forEach { frame ->
                val scene = solver.solve(look, frame)
                assertTrue("${look.name} ${frame.orientation}: ${scene.dropped}", scene.dropped.isEmpty())
            }
        }
    }
}
