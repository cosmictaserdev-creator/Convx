/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.element

import com.convx.player.engine.grid.Axis
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.snap.PlacementRules

/** Drawing layers, back to front. Stickers sit between [Passive] and [Interactive], so they never cover a control. */
enum class Band { Background, Stage, Passive, Interactive }

/** A gesture an element handles over its own touch area; player-wide gestures give way there. */
enum class GestureClaim { Tap, LongPress, DragAlongAxis, Scroll, Rotate }

/**
 * What the engine needs to know about one element type to place it.
 *
 * @param priority higher stays on screen longer when space runs out.
 * @param required never dropped by the solver (the look validator makes sure one exists).
 */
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

/** The built-in element types. Element renderers live in the app; this holds only their placement rules. */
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

    /** An element type this version doesn't know is drawn as a passive decoration it can't place wrongly. */
    fun spec(type: String): ElementSpec = specs[type] ?: ElementSpec(type, Band.Passive, PlacementRules(1..16, 1..16, both))

    fun isKnown(type: String): Boolean = type in specs
}
