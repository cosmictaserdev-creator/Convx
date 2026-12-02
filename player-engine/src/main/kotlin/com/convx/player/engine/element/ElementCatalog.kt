/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.element

import com.convx.player.engine.grid.Axis
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.snap.PlacementRules

enum class Band { Background, Stage, Passive, Interactive }

enum class GestureClaim { Tap, LongPress, DragAlongAxis, Scroll, Rotate }

data class ElementSpec(
    val type: String,
    val band: Band,
    val rules: PlacementRules,
    val claims: Set<GestureClaim> = emptySet(),
    val priority: Int = 0,
    val required: Boolean = false,
) {
    val interactive: Boolean get() = band == Band.Interactive
}

object ElementCatalog {
    private val both = setOf(Axis.Horizontal, Axis.Vertical)

    private val specs: Map<String, ElementSpec> = listOf(
        ElementSpec(ElementTypes.BACKGROUND, Band.Background, PlacementRules(1..16, 1..16, both)),
        ElementSpec(ElementTypes.ARTWORK, Band.Passive, PlacementRules(4..8, 4..8, square = true), setOf(GestureClaim.LongPress), priority = 60),
        ElementSpec(ElementTypes.TRACK_INFO, Band.Passive, PlacementRules(4..8, 1..2), priority = 70),
        ElementSpec(ElementTypes.SEEK_BAR, Band.Interactive, PlacementRules(3..8, 1..1, both), setOf(GestureClaim.DragAlongAxis, GestureClaim.Tap), priority = 80),
        ElementSpec(ElementTypes.PLAY_PAUSE, Band.Interactive, PlacementRules(1..2, 1..2, square = true), setOf(GestureClaim.Tap), priority = 100, required = true),
        ElementSpec(ElementTypes.TRANSPORT, Band.Interactive, PlacementRules(3..8, 1..2, both), setOf(GestureClaim.Tap), priority = 100, required = true),
        ElementSpec(ElementTypes.ACTION, Band.Interactive, PlacementRules(1..4, 1..2, both), setOf(GestureClaim.Tap, GestureClaim.LongPress), priority = 40),
        ElementSpec(ElementTypes.LYRICS, Band.Passive, PlacementRules(6..16, 2..12), setOf(GestureClaim.Scroll, GestureClaim.Tap), priority = 30),
        ElementSpec(ElementTypes.VOLUME, Band.Interactive, PlacementRules(3..8, 1..1, both), setOf(GestureClaim.DragAlongAxis), priority = 20),
        ElementSpec(ElementTypes.UP_NEXT, Band.Interactive, PlacementRules(6..8, 1..1), setOf(GestureClaim.Tap), priority = 10),
    ).associateBy { it.type }

    fun spec(type: String): ElementSpec = specs[type] ?: ElementSpec(type, Band.Passive, PlacementRules(1..16, 1..16, both))

    fun isKnown(type: String): Boolean = type in specs

    /**
     * The spec for one placed element: some styles take a different shape than their element
     * usually does (a dial seek is a big square, a remote wheel too, tape reels a wide box).
     */
    fun specFor(node: com.convx.player.engine.look.LookNode): ElementSpec {
        val base = spec(node.type)
        val shape = (node.config["shape"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        val rules = when {
            node.type == ElementTypes.TRACK_INFO && node.variant == "dial_channel" -> PlacementRules(2..4, 1..1)
            node.type == ElementTypes.SEEK_BAR && node.variant == "dial" ->
                return base.copy(band = Band.Stage, rules = PlacementRules(4..8, 3..8))
            node.type == ElementTypes.SEEK_BAR && node.variant == "gauge" -> PlacementRules(3..8, 3..8, square = true)
            node.type == ElementTypes.SEEK_BAR && node.variant == "pixel" -> PlacementRules(4..8, 1..2)
            node.type == ElementTypes.TRANSPORT && node.variant.startsWith("hardware_") -> PlacementRules(3..8, 1..8)
            node.type == ElementTypes.ARTWORK && shape?.startsWith("hardware_") == true -> PlacementRules(4..8, 4..8)
            node.type == ElementTypes.LYRICS && node.variant == "hardware" -> PlacementRules(4..8, 2..8)
            node.type == ElementTypes.TRANSPORT && node.variant == "wheel" -> PlacementRules(3..8, 3..8, square = true)
            node.type == ElementTypes.ARTWORK && shape == "reels" -> PlacementRules(4..8, 2..6)
            node.type == ElementTypes.ARTWORK && shape == "cutout" -> PlacementRules(4..8, 4..10, both)
            else -> return base
        }
        return base.copy(rules = rules)
    }
}
