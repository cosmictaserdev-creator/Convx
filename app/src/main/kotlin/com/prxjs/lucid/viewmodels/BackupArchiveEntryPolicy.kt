package com.prxjs.lucid.viewmodels

/** Resolves only generated background filenames from the Android backup format. */
internal object BackupArchiveEntryPolicy {
    private const val BACKGROUND_DIRECTORY = "home_background_files/"
    private const val BACKGROUND_FILE_PREFIX = "home_background_"

    /** Files the listener made or imported, kept in these folders of the app's files directory. */
    const val USER_FILES_DIRECTORY = "user_files/"
    val USER_FILE_DIRS = listOf(
        "diy_stickers",
        "player_icons",
        "v2_player_icons",
        "profile",
        "playlist_covers",
        "custom_fonts",
        "lyrics-fonts",
    )

    fun backgroundFileName(entryName: String): String? {
        if (!entryName.startsWith(BACKGROUND_DIRECTORY)) return null

        val fileName = entryName.removePrefix(BACKGROUND_DIRECTORY)
        if (fileName.isBlank() || fileName != fileName.substringAfterLast('/')) return null
        if ('\\' in fileName || fileName == "." || fileName == "..") return null
        if (!fileName.startsWith(BACKGROUND_FILE_PREFIX)) return null

        return fileName
    }

    /** Returns (folder, file name) for a known folder and a plain file name, otherwise null. */
    fun userFile(entryName: String): Pair<String, String>? {
        if (!entryName.startsWith(USER_FILES_DIRECTORY)) return null
        val rest = entryName.removePrefix(USER_FILES_DIRECTORY)
        val directory = rest.substringBefore('/', "")
        val name = rest.substringAfter('/', "")
        if (directory !in USER_FILE_DIRS) return null
        if (name.isBlank() || '/' in name || '\\' in name || name == "." || name == "..") return null
        return directory to name
    }
}
