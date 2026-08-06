package org.dev.minoreader.sync

/**
 * Pure, deterministic merge of two [SyncState]s. No I/O — trivially testable.
 *
 * `read` is a union (order-independent). `feeds`, `favorites` and `blacklist` take the newer whole
 * set by their own timestamp; on a **tie they union** — equal timestamps only occur before anyone
 * edits (both 0), where combining both sides is what we want (and keeps a set added in a later app
 * version from being wiped by an older, empty one). Once edited, the newer set wins, removals and all.
 */
object SyncMerger {

    /** Merges [remote] into [local]. If [remote] is null (first sync), [local] is returned as-is. */
    fun merge(local: SyncState, remote: SyncState?): SyncState {
        if (remote == null) return local
        return SyncState(
            schema = maxOf(local.schema, remote.schema),
            feedsUpdatedAt = maxOf(local.feedsUpdatedAt, remote.feedsUpdatedAt),
            feeds = when {
                local.feedsUpdatedAt > remote.feedsUpdatedAt -> local.feeds
                remote.feedsUpdatedAt > local.feedsUpdatedAt -> remote.feeds
                else -> (local.feeds + remote.feeds).distinctBy { it.url }.sortedBy { it.url }
            },
            read = (local.read + remote.read).distinct().sorted(),
            favoritesUpdatedAt = maxOf(local.favoritesUpdatedAt, remote.favoritesUpdatedAt),
            favorites = pickSet(local.favoritesUpdatedAt, local.favorites, remote.favoritesUpdatedAt, remote.favorites),
            blacklistUpdatedAt = maxOf(local.blacklistUpdatedAt, remote.blacklistUpdatedAt),
            blacklist = pickSet(local.blacklistUpdatedAt, local.blacklist, remote.blacklistUpdatedAt, remote.blacklist),
        )
    }

    /** Newer set wins; a tie unions the two (safe, since a tie means neither was edited). */
    private fun pickSet(localAt: Long, local: List<String>, remoteAt: Long, remote: List<String>): List<String> =
        when {
            localAt > remoteAt -> local
            remoteAt > localAt -> remote
            else -> (local + remote).distinct().sorted()
        }
}
