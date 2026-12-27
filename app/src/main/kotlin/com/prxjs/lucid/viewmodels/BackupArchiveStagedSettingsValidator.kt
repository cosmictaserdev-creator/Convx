package com.prxjs.lucid.viewmodels

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.prxjs.lucid.constants.LucidAvatarPathKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files

internal object BackupArchiveStagedSettingsValidator {
    /** DataStore refuses any file that is not named *.preferences_pb, and a staged file ends in ".staged". */
    private const val CHECK_NAME = "settings.preferences_pb"

    fun validate(file: File) {
        withStore(file, writeBack = false) { store -> store.data.first() }
    }

    /** A profile picture is saved as an absolute path, so it is pointed at this install's profile folder. */
    fun relocateAvatar(file: File, profileDir: File) {
        withStore(file, writeBack = true) { store ->
            store.edit { prefs ->
                val old = prefs[LucidAvatarPathKey]
                if (!old.isNullOrBlank()) {
                    prefs[LucidAvatarPathKey] = File(profileDir, File(old).name).absolutePath
                }
            }
        }
    }

    private fun withStore(
        file: File,
        writeBack: Boolean,
        block: suspend (DataStore<Preferences>) -> Unit,
    ) {
        val directory = Files.createTempDirectory(
            file.absoluteFile.parentFile.toPath(),
            "lucid-settings-check-",
        ).toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val copy = File(directory, CHECK_NAME)
            file.copyTo(copy, overwrite = true)
            val store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { copy })
            runBlocking(Dispatchers.IO) { block(store) }
            if (writeBack) copy.copyTo(file, overwrite = true)
        } finally {
            scope.cancel()
            directory.deleteRecursively()
        }
    }
}
