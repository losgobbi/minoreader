package org.dev.minoreader.sync

import kotlin.test.Test
import kotlin.test.assertEquals

class SyncMergerTest {

    @Test
    fun nullRemoteReturnsLocalUnchanged() {
        val local = SyncState(read = listOf("a"))
        assertEquals(local, SyncMerger.merge(local, null))
    }

    @Test
    fun readIsUnioned() {
        val local = SyncState(read = listOf("a"))
        val remote = SyncState(read = listOf("b"))
        assertEquals(listOf("a", "b"), SyncMerger.merge(local, remote).read)
    }

    @Test
    fun readDedupesAndSorts() {
        val local = SyncState(read = listOf("c", "a"))
        val remote = SyncState(read = listOf("a", "b"))
        assertEquals(listOf("a", "b", "c"), SyncMerger.merge(local, remote).read)
    }

    @Test
    fun readMergeIsOrderIndependent() {
        val local = SyncState(read = listOf("a", "b"))
        val remote = SyncState(read = listOf("a", "c"))
        assertEquals(
            SyncMerger.merge(local, remote).read,
            SyncMerger.merge(remote, local).read,
        )
    }

    @Test
    fun favoritesTakeNewerSet_remoteNewer() {
        val local = SyncState(favoritesUpdatedAt = 10L, favorites = listOf("x"))
        val remote = SyncState(favoritesUpdatedAt = 20L, favorites = listOf("y"))
        val merged = SyncMerger.merge(local, remote)
        assertEquals(listOf("y"), merged.favorites)
        assertEquals(20L, merged.favoritesUpdatedAt)
    }

    @Test
    fun favoritesTakeNewerSet_localNewer() {
        val local = SyncState(favoritesUpdatedAt = 30L, favorites = listOf("x"))
        val remote = SyncState(favoritesUpdatedAt = 20L, favorites = listOf("y"))
        assertEquals(listOf("x"), SyncMerger.merge(local, remote).favorites)
    }

    @Test
    fun unfavoritePropagatesViaNewerSet() {
        // Remote (newer) dropped "x" -> merged set must not resurrect it.
        val local = SyncState(favoritesUpdatedAt = 10L, favorites = listOf("x", "y"))
        val remote = SyncState(favoritesUpdatedAt = 20L, favorites = listOf("y"))
        assertEquals(listOf("y"), SyncMerger.merge(local, remote).favorites)
    }

    @Test
    fun feedsTakeNewerWholeList() {
        val local = SyncState(feedsUpdatedAt = 10L, feeds = listOf(SyncFeed("a", "A", "cat")))
        val remote = SyncState(feedsUpdatedAt = 20L, feeds = listOf(SyncFeed("b", "B", "cat")))
        val merged = SyncMerger.merge(local, remote)
        assertEquals(listOf(SyncFeed("b", "B", "cat")), merged.feeds)
        assertEquals(20L, merged.feedsUpdatedAt)
    }

    @Test
    fun feedsDeletionPropagatesViaNewerList() {
        val local = SyncState(feedsUpdatedAt = 10L, feeds = listOf(SyncFeed("a", "A", "c"), SyncFeed("b", "B", "c")))
        val remote = SyncState(feedsUpdatedAt = 20L, feeds = listOf(SyncFeed("a", "A", "c")))
        assertEquals(listOf(SyncFeed("a", "A", "c")), SyncMerger.merge(local, remote).feeds)
    }

    @Test
    fun equalTimestampsUnionTheSets() {
        // A tie (e.g. both still 0 before any edit) must combine, not clobber.
        val local = SyncState(
            feedsUpdatedAt = 0L, feeds = listOf(SyncFeed("a", "A", "c")),
            favoritesUpdatedAt = 0L, favorites = listOf("x"),
            blacklistUpdatedAt = 0L, blacklist = listOf("m"),
        )
        val remote = SyncState(
            feedsUpdatedAt = 0L, feeds = listOf(SyncFeed("b", "B", "c")),
            favoritesUpdatedAt = 0L, favorites = listOf("y"),
            blacklistUpdatedAt = 0L, blacklist = listOf("n"),
        )
        val merged = SyncMerger.merge(local, remote)
        assertEquals(setOf("a", "b"), merged.feeds.map { it.url }.toSet())
        assertEquals(listOf("x", "y"), merged.favorites)
        assertEquals(listOf("m", "n"), merged.blacklist)
    }

    @Test
    fun blacklistTakesNewerSet() {
        val local = SyncState(blacklistUpdatedAt = 10L, blacklist = listOf("a"))
        val remote = SyncState(blacklistUpdatedAt = 20L, blacklist = listOf("b", "c"))
        val merged = SyncMerger.merge(local, remote)
        assertEquals(listOf("b", "c"), merged.blacklist)
        assertEquals(20L, merged.blacklistUpdatedAt)
    }

    @Test
    fun mergeIsIdempotent() {
        val local = SyncState(
            feedsUpdatedAt = 10L, feeds = listOf(SyncFeed("a", "A", "c")),
            read = listOf("r1"), favoritesUpdatedAt = 5L, favorites = listOf("f1"),
        )
        val remote = SyncState(
            feedsUpdatedAt = 20L, feeds = listOf(SyncFeed("b", "B", "c")),
            read = listOf("r2"), favoritesUpdatedAt = 9L, favorites = listOf("f2"),
        )
        val once = SyncMerger.merge(local, remote)
        assertEquals(once, SyncMerger.merge(once, remote))
    }

    @Test
    fun fullMergeCombinesEverything() {
        val local = SyncState(
            feedsUpdatedAt = 5L, feeds = listOf(SyncFeed("a", "A", "c")),
            read = listOf("r1"), favoritesUpdatedAt = 1L, favorites = listOf("old"),
        )
        val remote = SyncState(
            feedsUpdatedAt = 9L, feeds = listOf(SyncFeed("a", "A", "c"), SyncFeed("b", "B", "c")),
            read = listOf("r2"), favoritesUpdatedAt = 2L, favorites = listOf("new"),
        )
        val merged = SyncMerger.merge(local, remote)
        assertEquals(2, merged.feeds.size)                 // remote's list (newer) wins
        assertEquals(listOf("r1", "r2"), merged.read)      // union
        assertEquals(listOf("new"), merged.favorites)      // remote's set (newer) wins
    }
}
