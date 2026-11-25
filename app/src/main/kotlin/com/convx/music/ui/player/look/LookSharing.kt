/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.convx.music.R
import com.convx.player.engine.element.ElementCatalog
import com.convx.player.engine.look.LookValidator
import com.convx.player.engine.look.PlayerLook
import kotlinx.serialization.json.JsonPrimitive

/**
 * Looks travel as a `convx://look?data=…` link: the look's JSON, compressed and base64url-encoded.
 * A received link is checked like anything from outside: size caps, a schema this app can read,
 * only known elements and actions, short config values, a valid layout. It is offered, never
 * applied on its own.
 */
object LookSharing {
    const val HOST = "look"
    private const val DATA = "data"

    // Caps on what a link may carry.
    private const val MAX_LINK_CHARS = 64 * 1024
    private const val MAX_JSON_BYTES = 256 * 1024
    private const val MAX_NODES = 64
    private const val MAX_CONFIG_KEYS = 24
    private const val MAX_VALUE_CHARS = 128

    /** A look that arrived by link and waits for the user to add it. */
    var pending by mutableStateOf<PlayerLook?>(null)

    fun linkFor(look: PlayerLook): String {
        val json = look.copy(basedOn = null).toJson().toByteArray(Charsets.UTF_8)
        val packed = java.io.ByteArrayOutputStream().also { out ->
            java.util.zip.DeflaterOutputStream(out).use { it.write(json) }
        }.toByteArray()
        val data = Base64.encodeToString(packed, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "convx://$HOST?$DATA=$data"
    }

    fun share(context: Context, look: PlayerLook) {
        val text = context.getString(R.string.studio_share_text, look.name, linkFor(look))
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, look.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun isLookLink(uri: Uri): Boolean =
        uri.scheme.equals("convx", ignoreCase = true) && uri.host.equals(HOST, ignoreCase = true)

    /** The look a link carries, or null when it's malformed, too big or not safe to offer. */
    fun decode(uri: Uri): PlayerLook? = runCatching {
        val data = uri.getQueryParameter(DATA)?.takeIf { it.length <= MAX_LINK_CHARS } ?: return null
        val packed = Base64.decode(data, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val json = java.util.zip.InflaterInputStream(packed.inputStream()).use { input ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(chunk)
                if (read < 0) break
                buffer.write(chunk, 0, read)
                if (buffer.size() > MAX_JSON_BYTES) return null
            }
            buffer.toString(Charsets.UTF_8.name())
        }
        PlayerLook.fromJson(json).takeIf(::isSafe)
    }.getOrNull()

    private fun isSafe(look: PlayerLook): Boolean =
        look.nodes.size <= MAX_NODES &&
            look.name.length <= MAX_VALUE_CHARS &&
            look.nodes.all { node ->
                ElementCatalog.isKnown(node.type) &&
                    node.id.length <= MAX_VALUE_CHARS &&
                    node.variant.length <= MAX_VALUE_CHARS &&
                    node.config.size <= MAX_CONFIG_KEYS &&
                    node.config.values.all { (it as? JsonPrimitive)?.content?.let { value -> value.length <= MAX_VALUE_CHARS } ?: false }
            } &&
            LookValidator.validate(look).isEmpty()

    /** Saves a received look as the user's own, under a fresh id; false when it can't be saved. */
    fun accept(context: Context, look: PlayerLook): PlayerLook? {
        val own = look.copy(id = "user-${System.currentTimeMillis()}", basedOn = null)
        return own.takeIf { LookStore.save(context, it) }
    }
}
