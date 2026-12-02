package com.convx.music.ui.player

import com.convx.music.ui.player.look.HardwareFinishes
import com.convx.music.ui.player.look.HardwareLooks
import com.convx.music.ui.player.look.HardwareShapes
import com.convx.music.ui.player.look.string
import com.convx.music.ui.player.look.with
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.FrameSpec
import com.convx.player.engine.layout.LayoutSolver
import com.convx.player.engine.look.LookValidator
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareLooksTest {
    @Test
    fun authoredHardwareFramesKeepEveryPartInBothOrientations() {
        assertEquals(9, HardwareLooks.all.size)
        val solver = LayoutSolver()
        val frames = mapOf(
            Orientation.Portrait to FrameSpec(390f, 844f),
            Orientation.Landscape to FrameSpec(844f, 390f),
        )

        for (look in HardwareLooks.all) {
            assertTrue("${look.name}: ${LookValidator.validate(look)}", LookValidator.validate(look).isEmpty())
            for ((orientation, frame) in frames) {
                val scene = solver.solve(look, frame)
                assertTrue("${look.name}, $orientation: ${scene.dropped}", scene.dropped.isEmpty())
                for (node in scene.nodes) {
                    val placement = look.placements(orientation).getValue(node.node.id)
                    val bounds = (placement as? Placement.Cell)?.designBounds ?: continue
                    assertEquals(
                        "${look.name}, $orientation: ${node.node.id}",
                        DpRect(bounds.x, bounds.y, bounds.width, bounds.height),
                        node.rect,
                    )
                }
            }
        }
    }

    @Test
    fun savedDjFinishChangesKeepTheDeckGeometryAndReferenceTheSameVinylOptions() {
        val look = HardwareLooks.all.first { it.id.endsWith("dj-deck") }
        val device = look.nodes.first { it.string("shape", "") == HardwareShapes.Dj }
        assertEquals(HardwareFinishes.vinyl, HardwareFinishes.options(device))
        val edited = device.with("finish", JsonPrimitive("yellow")).with("deck", JsonPrimitive("rugged"))
        val saved = look.copy(nodes = look.nodes.map { if (it.id == device.id) edited else it })
        val restored = PlayerLook.fromJson(saved.toJson())

        assertEquals(look.portrait, restored.portrait)
        assertEquals(look.landscape, restored.landscape)
        val restoredDevice = restored.nodes.first { it.id == device.id }
        assertEquals("yellow", HardwareFinishes.selected(restoredDevice)?.id)
        assertEquals("rugged", HardwareFinishes.deck(restoredDevice).id)
    }
}
