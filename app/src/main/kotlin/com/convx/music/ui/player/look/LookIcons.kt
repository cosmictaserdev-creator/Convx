package com.convx.music.ui.player.look

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.rememberAsyncImagePainter
import com.convx.music.R
import com.convx.music.ui.player.customize.PlayerIconSlot
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.PlayerLook
import com.convx.player.engine.look.actionId
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val ICON_PREFIX = "icon."
internal const val PauseIcon = "pause"
internal data class LookIcon(val action: String, val label: Int)

internal val LocalLookIconNode = staticCompositionLocalOf<LookNode?> { null }

internal fun LookNode.iconChoices(): List<LookIcon> = when (type) {
    ElementTypes.ACTION -> actionId()?.takeUnless { variant == "dial_label" }
        ?.let { action ->
            if (action == ActionIds.PLAY_PAUSE && variant == "hardware_cd_play") {
                listOf(LookIcon(action, R.string.play), LookIcon(PauseIcon, R.string.pause))
            } else {
                ActionVisuals.forAction(action)?.let { listOf(LookIcon(action, it.label)) }
            }
        }.orEmpty()
    ElementTypes.PLAY_PAUSE, ElementTypes.TRANSPORT -> if (variant.startsWith("hardware_")) {
        com.convx.music.ui.player.look.elements.hardwareTransportActions(variant).flatMap { action ->
            if (action == ActionIds.PLAY_PAUSE) listOf(LookIcon(action, R.string.play), LookIcon(PauseIcon, R.string.pause))
            else ActionVisuals.forAction(action)?.let { listOf(LookIcon(action, it.label)) }.orEmpty()
        }
    } else buildList {
        if (type == ElementTypes.TRANSPORT) add(LookIcon(ActionIds.PREVIOUS, R.string.previous))
        add(LookIcon(ActionIds.PLAY_PAUSE, R.string.play))
        add(LookIcon(PauseIcon, R.string.pause))
        if (type == ElementTypes.TRANSPORT) add(LookIcon(ActionIds.NEXT, R.string.next))
    }
    else -> emptyList()
}

internal fun PlayerIconSlot.lookAction(): String? = when (this) {
    PlayerIconSlot.V2_PLAY -> ActionIds.PLAY_PAUSE
    PlayerIconSlot.V2_PAUSE -> PauseIcon
    PlayerIconSlot.V2_PREVIOUS -> ActionIds.PREVIOUS
    PlayerIconSlot.V2_NEXT -> ActionIds.NEXT
    else -> null
}

internal fun LookNode.iconName(action: String): String? =
    (config[ICON_PREFIX + action] as? JsonPrimitive)?.contentOrNull?.takeIf(::isLookIconName)

internal fun LookNode.withIcon(action: String, fileName: String?): LookNode {
    val key = ICON_PREFIX + action
    val entries = config.toMutableMap()
    if (fileName == null) entries.remove(key)
    else if (isLookIconName(fileName)) entries[key] = JsonPrimitive(fileName)
    return copy(config = kotlinx.serialization.json.JsonObject(entries))
}

internal fun PlayerLook.iconNames(): Set<String> = nodes.flatMapTo(mutableSetOf()) { node ->
    node.iconChoices().mapNotNull { node.iconName(it.action) }
}

internal fun isLookIconName(name: String): Boolean =
    name.startsWith("lookicon_") && name.length in 10..72 && name.all { it.isLetterOrDigit() || it in "_.-" }

internal fun lookIconDir(context: Context): File = File(context.filesDir, "look_icons").apply { mkdirs() }

@Composable
internal fun rememberLookIcon(action: String): androidx.compose.ui.graphics.painter.Painter? {
    val name = LocalLookIconNode.current?.iconName(action) ?: return null
    val file = File(lookIconDir(LocalContext.current), name).takeIf { it.isFile } ?: return null
    return rememberAsyncImagePainter(file)
}

@Composable
internal fun LookIconImage(action: String, label: String?, modifier: Modifier): Boolean {
    val painter = rememberLookIcon(action) ?: return false
    Image(painter, label, modifier, contentScale = ContentScale.Fit)
    return true
}
