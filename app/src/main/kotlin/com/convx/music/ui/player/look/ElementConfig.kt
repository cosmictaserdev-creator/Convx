/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import androidx.compose.ui.graphics.Color
import com.convx.player.engine.look.LookNode
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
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

fun LookNode.bool(key: String, default: Boolean): Boolean =
    (config[key] as? JsonPrimitive)?.booleanOrNull ?: default

/** This node with [key] set to [value], or removed when [value] is null. */
fun LookNode.with(key: String, value: JsonElement?): LookNode =
    copy(config = JsonObject(if (value == null) config - key else config + (key to value)))

fun Color.toConfigHex(): String = "#%08X".format(
    ((alpha * 255).toInt() shl 24) or ((red * 255).toInt() shl 16) or ((green * 255).toInt() shl 8) or (blue * 255).toInt(),
)

/**
 * The tones one element draws with: its own colour when the look gives it one, and the
 * additive chrome blend only when the element keeps it on and has no colour of its own.
 */
fun com.convx.music.ui.player.V2Tones.tunedFor(node: LookNode): com.convx.music.ui.player.V2Tones {
    val tint = node.color(TINT_KEY, Color.Unspecified)
    val chrome = node.bool(CHROME_KEY, true)
    if (tint == Color.Unspecified && chrome) return this
    val base = if (tint == Color.Unspecified) this else copy(
        primary = tint,
        secondary = tint.copy(alpha = secondary.alpha),
        time = tint.copy(alpha = time.alpha),
        artistLabel = tint.copy(alpha = artistLabel.alpha),
        surface = tint.copy(alpha = surface.alpha),
    )
    return base.copy(additiveChrome = false, vibrantTimeline = base.vibrantTimeline && chrome && tint == Color.Unspecified)
}

const val TINT_KEY = "tint"
const val CHROME_KEY = "chrome"
const val INSET_KEY = "inset"

