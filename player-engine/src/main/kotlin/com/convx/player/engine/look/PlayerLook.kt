/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.player.engine.look

import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.motion.ElementMotion
import com.convx.player.engine.motion.TrackTransitionStyle
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

@Serializable
data class PlayerLook(
    val id: String,
    val name: String,
    val schemaVersion: Int = CURRENT_SCHEMA,
    val basedOn: String? = null,
    val nodes: List<LookNode>,
    val portrait: Map<String, Placement> = emptyMap(),
    val landscape: Map<String, Placement> = emptyMap(),
    val motion: Map<String, ElementMotion> = emptyMap(),
    val trackTransition: TrackTransitionStyle = TrackTransitionStyle.Card,
) {
    fun motionFor(nodeId: String): ElementMotion = motion[nodeId] ?: ElementMotion()

    fun placements(orientation: Orientation): Map<String, Placement> = when (orientation) {
        Orientation.Portrait -> portrait
        Orientation.Landscape -> landscape
    }

    fun toJson(): String = LookJson.encodeToString(serializer(), this)

    companion object {
        const val CURRENT_SCHEMA = 1

        fun fromJson(text: String): PlayerLook {
            val look = LookJson.decodeFromString(serializer(), text)
            if (look.schemaVersion > CURRENT_SCHEMA) throw NewerLookException(look.schemaVersion)
            return look
        }
    }
}

@Serializable
data class LookNode(
    val id: String,
    val type: String,
    val variant: String,
    val config: JsonObject = JsonObject(emptyMap()),
)

@Serializable
sealed interface Placement {
    @Serializable
    @SerialName("cell")
    data class Cell(val rect: CellRect) : Placement

    @Serializable
    @SerialName("attached")
    data class Attached(val host: String, val anchor: String) : Placement

    @Serializable
    @SerialName("edge")
    data class EdgeDock(val edge: Edge, val along: Float, val overhang: Float, val size: Float = 0.8f) : Placement

    @Serializable
    @SerialName("full")
    data object FullBleed : Placement
}

enum class Edge { Start, End, Top, Bottom }

class NewerLookException(val version: Int) :
    IllegalArgumentException("Look was saved by a newer version (schema $version, this app reads up to ${PlayerLook.CURRENT_SCHEMA})")

internal val LookJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "kind"
}
