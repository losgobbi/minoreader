package org.dev.minoreader.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/**
 * Decides *when* to sync so the UI/lifecycle just report events:
 *  - [syncOnOpen] on app foreground/launch — pull + push;
 *  - [onLocalChange] after each edit — a debounced push that coalesces bursts;
 *  - [onEnterBackground] when leaving — push now, and hand off to [BackgroundSync] so the upload
 *    still completes if the process is killed.
 *
 * All triggers no-op until sync is configured. Runs off the UI thread (Default dispatcher).
 */
@OptIn(FlowPreview::class)
class SyncScheduler(
    private val syncService: SyncService,
    private val backgroundSync: BackgroundSync,
    debounceMs: Long = 5_000L,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    // replay=1 so a change emitted before the collector subscribes (startup race) isn't lost.
    private val changes = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    init {
        scope.launch {
            changes.debounce(debounceMs).collect { sync() }
        }
    }

    fun syncOnOpen() {
        if (syncService.isConfigured) scope.launch { sync() }
    }

    fun onLocalChange() {
        if (syncService.isConfigured) changes.tryEmit(Unit)
    }

    fun onEnterBackground() {
        if (!syncService.isConfigured) return
        scope.launch { sync() }
        backgroundSync.enqueue()
    }

    private suspend fun sync() {
        runCatching { syncService.syncNow() }
    }
}
