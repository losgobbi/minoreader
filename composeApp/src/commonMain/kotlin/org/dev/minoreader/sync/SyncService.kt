package org.dev.minoreader.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.dev.minoreader.util.currentTimeMillis

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Ok(val at: Long) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

sealed interface SyncOutcome {
    data object NotConfigured : SyncOutcome
    data class Success(val feeds: Int, val read: Int, val favorites: Int) : SyncOutcome
    data class Failed(val message: String) : SyncOutcome
}

/**
 * One full sync cycle: pull the remote blob, merge with local, apply to the DB, push back — with
 * a bounded retry if the remote changed underneath us (409). Transport is injected so it can be faked.
 */
class SyncService(
    private val settings: SyncSettings,
    private val local: SyncLocalStore,
    private val backendFactory: SyncBackendFactory,
    private val now: () -> Long = { currentTimeMillis() },
) {
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    val isConfigured: Boolean get() = settings.config() != null

    suspend fun syncNow(): SyncOutcome {
        val config = settings.config() ?: return SyncOutcome.NotConfigured
        val backend = backendFactory.create(config)
        _status.value = SyncStatus.Syncing
        return try {
            runSync(backend).also { _status.value = SyncStatus.Ok(settings.lastSyncedAt) }
        } catch (e: SyncException) {
            val message = e.message ?: "Sync failed"
            _status.value = SyncStatus.Error(message)
            SyncOutcome.Failed(message)
        }
    }

    private suspend fun runSync(backend: SyncBackend): SyncOutcome {
        repeat(MAX_ATTEMPTS) {
            val remoteDoc = backend.load()
            val remote = remoteDoc?.text?.let { runCatching { SyncJson.decode(it) }.getOrNull() }
            val localState = local.localState()

            var merged = SyncMerger.merge(localState, remote)
            // Bootstrap: on this device's first sync, union feeds so neither side loses subscriptions.
            if (!settings.hasSyncedBefore && remote != null) {
                val union = (localState.feeds + remote.feeds).distinctBy { it.url }.sortedBy { it.url }
                merged = merged.copy(feeds = union, feedsUpdatedAt = maxOf(merged.feedsUpdatedAt, now()))
            }

            local.apply(merged)

            when (val result = backend.save(SyncJson.encode(merged), remoteDoc?.sha)) {
                is SaveResult.Ok -> {
                    settings.lastSha = result.sha
                    settings.lastSyncedAt = now()
                    return SyncOutcome.Success(
                        feeds = merged.feeds.size,
                        read = merged.read.size,
                        favorites = merged.favorites.size,
                    )
                }
                SaveResult.Conflict -> Unit // remote moved; loop to re-load, re-merge, retry
            }
        }
        throw SyncException("Sync kept conflicting — please try again")
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
    }
}
