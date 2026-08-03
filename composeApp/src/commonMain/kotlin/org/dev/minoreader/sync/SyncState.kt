package org.dev.minoreader.sync

import kotlinx.serialization.Serializable

/**
 * The synced document (state.json). Only logical state is shared — never the article cache.
 *
 * Merge model (see [SyncMerger]), tuned for one-device-at-a-time use:
 *  - [read]:      grow-only union (read anywhere ⇒ read everywhere), self-healing.
 *  - [favorites]: last-writer-wins per guid (a toggle, so order matters → [SyncFavorite.updatedAt]).
 *  - [feeds]:     whole-list last-writer-wins by [feedsUpdatedAt] (no per-feed tombstones needed).
 *
 * Article state is keyed by `guid` (stable across devices for the same RSS item); feeds by `url`.
 */
@Serializable
data class SyncState(
    val schema: Int = SCHEMA_VERSION,
    val feedsUpdatedAt: Long = 0L,
    val feeds: List<SyncFeed> = emptyList(),
    val read: Map<String, Long> = emptyMap(),            // guid -> readAt (epoch millis)
    val favorites: Map<String, SyncFavorite> = emptyMap(), // guid -> favorite state
) {
    companion object {
        const val SCHEMA_VERSION = 1
        val EMPTY = SyncState()
    }
}

@Serializable
data class SyncFeed(
    val url: String,
    val title: String,
    val category: String,
)

@Serializable
data class SyncFavorite(
    val on: Boolean,
    val updatedAt: Long, // epoch millis of the last favorite/unfavorite
)
