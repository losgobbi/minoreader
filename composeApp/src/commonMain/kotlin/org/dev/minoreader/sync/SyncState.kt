package org.dev.minoreader.sync

import kotlinx.serialization.Serializable

/**
 * The synced document (state.json). Only logical state is shared — never the article cache.
 *
 * Merge model (see [SyncMerger]), tuned for one-device-at-a-time use:
 *  - [read]:      grow-only **union** of guids (read anywhere ⇒ read everywhere), self-healing.
 *  - [favorites]: whole-set **last-writer-wins** by [favoritesUpdatedAt] (a toggle set, so a
 *                 newer set also propagates un-favorites — no per-item timestamp/DB column needed).
 *  - [feeds]:     whole-list **last-writer-wins** by [feedsUpdatedAt] (no per-feed tombstones).
 *  - [blacklist]: whole-set **last-writer-wins** by [blacklistUpdatedAt] (muted words/phrases).
 *
 * Article state is keyed by `guid` (stable across devices for the same RSS item); feeds by `url`.
 * Lists are kept sorted so the blob has stable, readable diffs in the git repo.
 */
@Serializable
data class SyncState(
    val schema: Int = SCHEMA_VERSION,
    val feedsUpdatedAt: Long = 0L,
    val feeds: List<SyncFeed> = emptyList(),
    val read: List<String> = emptyList(),           // read article guids
    val favoritesUpdatedAt: Long = 0L,
    val favorites: List<String> = emptyList(),       // currently-favorited article guids
    val blacklistUpdatedAt: Long = 0L,
    val blacklist: List<String> = emptyList(),       // muted words/phrases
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
