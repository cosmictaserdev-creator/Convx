/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.Orientation
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * One player look as saved data: which elements it has and where each sits in each orientation.
 * Element settings stay as raw JSON here; each element decodes its own, so adding an element type
 * never changes this class, and an element this version doesn't know is kept rather than dropped.
 */
@Serializable
data class PlayerLook(
    val id: String,
    val name: String,
    val schemaVersion: Int = CURRENT_SCHEMA,
    /** The built-in preset this look was made from, for "Reset to preset". */
    val basedOn: String? = null,
    val nodes: List<LookNode>,
    val portrait: Map<String, Placement> = emptyMap(),
    val landscape: Map<String, Placement> = emptyMap(),
) {
    fun placements(orientation: Orientation): Map<String, Placement> = when (orientation) {
        Orientation.Portrait -> portrait
        Orientation.Landscape -> landscape
    }

    fun toJson(): String = LookJson.encodeToString(serializer(), this)

    companion object {
        const val CURRENT_SCHEMA = 1

        fun fromJson(text: String): PlayerLook = LookJson.decodeFromString(serializer(), text)
    }
}

/** One element in a look: its stable [id], what it is ([type]), which style ([variant]) and its own settings. */
@Serializable
data class LookNode(
    val id: String,
    val type: String,
    val variant: String,
    val config: JsonObject = JsonObject(emptyMap()),
)

/** Where an element sits in one orientation. */
@Serializable
sealed interface Placement {
    /** On the grid; the snap engine decides which rects are allowed. */
    @Serializable
    @SerialName("cell")
    data class Cell(val rect: CellRect) : Placement

    /** Pinned to another element, such as an arc seek bar following a vinyl record's rim. */
    @Serializable
    @SerialName("attached")
    data class Attached(val host: String, val anchor: String) : Placement

    /**
     * Docked to a screen edge and allowed to run past it, such as a record peeking out from the side.
     *
     * @param along where its centre sits along that edge, 0 at the start, 1 at the end.
     * @param overhang how much of it runs past the edge, 0 to 0.6.
     * @param size its side as a share of the player's shorter edge.
     */
    @Serializable
    @SerialName("edge")
    data class EdgeDock(val edge: Edge, val along: Float, val overhang: Float, val size: Float = 0.8f) : Placement

    /** Covers the whole player, such as hero artwork or a music video. */
    @Serializable
    @SerialName("full")
    data object FullBleed : Placement
}

enum class Edge { Start, End, Top, Bottom }

internal val LookJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "kind"
}
