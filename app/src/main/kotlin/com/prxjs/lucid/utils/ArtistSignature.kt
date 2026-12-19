package com.prxjs.lucid.utils

/** Android entry point for the shared artist wordmark lookup. */
object ArtistSignature {
    suspend fun findUrl(artistName: String): String? = com.prxjs.lucid.canvas.ArtistSignature.findUrl(artistName)
}
