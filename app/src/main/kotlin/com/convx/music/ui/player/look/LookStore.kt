/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.convx.music.constants.ActivePlayerLookKey
import com.convx.music.utils.rememberPreference
import com.convx.player.engine.look.LookValidator
import com.convx.player.engine.look.PlayerLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/** Saved player looks, one JSON file each. Built-in looks live in code and are never written here. */
object LookStore {
    private const val TAG = "LookStore"
    internal val revision = MutableStateFlow(0)

    fun dir(context: Context): File = File(context.filesDir, "looks").apply { mkdirs() }

    private fun fileFor(context: Context, id: String): File? =
        id.takeIf(::isSafeId)?.let { File(dir(context), "$it.json") }

    fun load(context: Context, id: String): PlayerLook? {
        BuiltInLooks.byId(id)?.let { return it }
        val file = fileFor(context, id)?.takeIf { it.isFile } ?: return null
        return runCatching { PlayerLook.fromJson(file.readText()) }
            .onFailure { Timber.tag(TAG).w(it, "Unreadable look %s", id) }
            .getOrNull()
    }

    /** Writes to a temporary file first, so a crash mid-write never leaves a half-saved look. */
    fun save(context: Context, look: PlayerLook): Boolean {
        if (BuiltInLooks.byId(look.id) != null || LookValidator.validate(look).isNotEmpty()) return false
        val target = fileFor(context, look.id) ?: return false
        val temp = File(target.parentFile, "${target.name}.tmp")
        return runCatching {
            temp.writeText(look.toJson())
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }.onSuccess { revision.update { it + 1 } }.isSuccess
    }

    fun delete(context: Context, id: String) {
        if (fileFor(context, id)?.delete() == true) revision.update { it + 1 }
    }

    fun list(context: Context): List<PlayerLook> =
        BuiltInLooks.all + dir(context).listFiles { f -> f.extension == "json" }.orEmpty()
            .mapNotNull { file -> load(context, file.nameWithoutExtension) }

    private fun isSafeId(id: String): Boolean =
        id.isNotEmpty() && id.length <= 64 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }
}

/** The look the player shows; falls back to the starter look when the saved one is missing or broken. */
@Composable
fun rememberActiveLook(): PlayerLook {
    val context = LocalContext.current
    val id by rememberPreference(ActivePlayerLookKey, BuiltInLooks.Starter.id)
    val revision by LookStore.revision.collectAsState()
    val look by produceState(BuiltInLooks.byId(id) ?: BuiltInLooks.Starter, id, revision) {
        value = withContext(Dispatchers.IO) { LookStore.load(context, id) } ?: BuiltInLooks.Starter
    }
    return look
}
