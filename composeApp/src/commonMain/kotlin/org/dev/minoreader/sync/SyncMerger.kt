package org.dev.minoreader.sync

/**
 * Pure, deterministic merge of two [SyncState]s. No I/O — trivially testable.
 *
 * The `read` union and `favorites` LWW are order-independent (merging in either direction gives
 * the same result); `feeds` takes the newer whole list, keeping the local one on a tie.
 */
object SyncMerger {

    /** Merges [remote] into [local]. If [remote] is null (first sync), [local] is returned as-is. */
    fun merge(local: SyncState, remote: SyncState?): SyncState {
        if (remote == null) return local
        val localFeedsNewer = local.feedsUpdatedAt >= remote.feedsUpdatedAt
        return SyncState(
            schema = maxOf(local.schema, remote.schema),
            feedsUpdatedAt = maxOf(local.feedsUpdatedAt, remote.feedsUpdatedAt),
            feeds = if (localFeedsNewer) local.feeds else remote.feeds,
            read = mergeRead(local.read, remote.read),
            favorites = mergeFavorites(local.favorites, remote.favorites),
        )
    }

    /** Union of read guids; on collision keep the earliest time it was read anywhere. */
    private fun mergeRead(a: Map<String, Long>, b: Map<String, Long>): Map<String, Long> {
        val out = LinkedHashMap(a)
        for ((guid, ts) in b) {
            val existing = out[guid]
            out[guid] = if (existing == null) ts else minOf(existing, ts)
        }
        return out
    }

    /** Per-guid last-writer-wins by [SyncFavorite.updatedAt]. */
    private fun mergeFavorites(
        a: Map<String, SyncFavorite>,
        b: Map<String, SyncFavorite>,
    ): Map<String, SyncFavorite> {
        val out = LinkedHashMap(a)
        for ((guid, fav) in b) {
            val existing = out[guid]
            if (existing == null || fav.updatedAt > existing.updatedAt) out[guid] = fav
        }
        return out
    }
}
