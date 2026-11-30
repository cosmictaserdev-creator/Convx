/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.convx.music.core.changelog

import android.content.Context
import org.json.JSONObject

internal class LucidRelease(val tag: String, val description: String?, val sections: List<ChangelogSection>)

/** Reads the Lucid release notes bundled in assets/lucid_changelog.json, newest first. */
internal fun loadLucidReleases(context: Context): List<LucidRelease> = try {
    val text = context.assets.open("lucid_changelog.json").bufferedReader().use { it.readText() }
    val versions = JSONObject(text).getJSONArray("versions")
    (0 until versions.length()).map { i ->
        val v = versions.getJSONObject(i)
        val groups = v.optJSONArray("changelog")
        val sections = (0 until (groups?.length() ?: 0)).map { j ->
            val g = groups!!.getJSONObject(j)
            val items = g.optJSONArray("items")
            ChangelogSection(
                g.optString("title", ""),
                (0 until (items?.length() ?: 0)).map { k -> items!!.getString(k) },
            )
        }
        LucidRelease(v.getString("tag"), v.optString("description").takeIf { it.isNotBlank() }, sections)
    }
} catch (_: Exception) {
    emptyList()
}
