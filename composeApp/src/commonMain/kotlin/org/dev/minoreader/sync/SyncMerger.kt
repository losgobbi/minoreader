package org.dev.minoreader.sync

/**
 * Pure, deterministic merge of two [SyncState]s. No I/O — trivially testable.
 *
 * `read` is a union (order-independent). `feeds` and `favorites` each take the newer whole set by
 * their own timestamp, keeping the local one on a tie.
 */
object SyncMerger {

    /** Merges [remote] into [local]. If [remote] is null (first sync), [local] is returned as-is. */
    fun merge(local: SyncState, remote: SyncState?): SyncState {
        if (remote == null) return local
        return SyncState(
            schema = maxOf(local.schema, remote.schema),
            feedsUpdatedAt = maxOf(local.feedsUpdatedAt, remote.feedsUpdatedAt),
            feeds = if (local.feedsUpdatedAt >= remote.feedsUpdatedAt) local.feeds else remote.feeds,
            read = (local.read + remote.read).distinct().sorted(),
            favoritesUpdatedAt = maxOf(local.favoritesUpdatedAt, remote.favoritesUpdatedAt),
            favorites = if (local.favoritesUpdatedAt >= remote.favoritesUpdatedAt) local.favorites else remote.favorites,
        )
    }
}
