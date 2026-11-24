/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.compose.ui.graphics.Color
import com.convx.player.engine.look.LookNode
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull

fun LookNode.string(key: String, default: String): String =
    (config[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: default

fun LookNode.float(key: String, default: Float): Float =
    (config[key] as? JsonPrimitive)?.floatOrNull ?: default

/** A colour stored as "#RRGGBB" or "#AARRGGBB"; anything else falls back to [default]. */
fun LookNode.color(key: String, default: Color): Color {
    val raw = string(key, "").removePrefix("#")
    val value = raw.toLongOrNull(16) ?: return default
    return when (raw.length) {
        6 -> Color(0xFF000000 or value)
        8 -> Color(value)
        else -> default
    }
}
