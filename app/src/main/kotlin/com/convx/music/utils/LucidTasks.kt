/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | https://github.com/Singh-prxj/Lucid/blob/main/LICENSE
 */
package com.convx.music.utils

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Long jobs (re-reading artist tags, generating lyrics) run here, not in a screen. They keep going while you
 * browse elsewhere, a screen can read [active] to show them, and the same job cannot be started twice.
 * They end with the app process, like any background work in the app.
 */
object LucidTasks {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = ConcurrentHashMap.newKeySet<String>()
    private val _active = MutableStateFlow<Set<String>>(emptySet())

    /** The names of the jobs running now. */
    val active: StateFlow<Set<String>> = _active

    /** Starts [block] under [name]. Returns false, and does nothing, if a job with that name is already running. */
    fun start(name: String, block: suspend () -> Unit): Boolean {
        if (!running.add(name)) return false
        _active.value = running.toSet()
        scope.launch {
            try {
                block()
            } finally {
                running.remove(name)
                _active.value = running.toSet()
            }
        }
        return true
    }
}
