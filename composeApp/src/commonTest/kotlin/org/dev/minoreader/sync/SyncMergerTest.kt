package org.dev.minoreader.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncMergerTest {

    @Test
    fun nullRemoteReturnsLocalUnchanged() {
        val local = SyncState(read = mapOf("a" to 1L))
        assertEquals(local, SyncMerger.merge(local, null))
    }

    @Test
    fun readIsUnioned() {
        val local = SyncState(read = mapOf("a" to 1L))
        val remote = SyncState(read = mapOf("b" to 2L))
        val merged = SyncMerger.merge(local, remote)
        assertEquals(mapOf("a" to 1L, "b" to 2L), merged.read)
    }

    @Test
    fun readCollisionKeepsEarliestTime() {
        val local = SyncState(read = mapOf("a" to 5L))
        val remote = SyncState(read = mapOf("a" to 2L))
        assertEquals(mapOf("a" to 2L), SyncMerger.merge(local, remote).read)
    }

    @Test
    fun readMergeIsOrderIndependent() {
        val local = SyncState(read = mapOf("a" to 5L, "b" to 3L))
        val remote = SyncState(read = mapOf("a" to 2L, "c" to 9L))
        assertEquals(
            SyncMerger.merge(local, remote).read,
            SyncMerger.merge(remote, local).read,
        )
    }

    @Test
    fun favoriteNewerTimestampWins_remoteNewer() {
        val local = SyncState(favorites = mapOf("x" to SyncFavorite(on = true, updatedAt = 10L)))
        val remote = SyncState(favorites = mapOf("x" to SyncFavorite(on = false, updatedAt = 20L)))
        assertEquals(SyncFavorite(on = false, updatedAt = 20L), SyncMerger.merge(local, remote).favorites["x"])
    }

    @Test
    fun favoriteNewerTimestampWins_localNewer() {
        val local = SyncState(favorites = mapOf("x" to SyncFavorite(on = false, updatedAt = 30L)))
        val remote = SyncState(favorites = mapOf("x" to SyncFavorite(on = true, updatedAt = 20L)))
        assertEquals(SyncFavorite(on = false, updatedAt = 30L), SyncMerger.merge(local, remote).favorites["x"])
    }

    @Test
    fun favoriteOnlyOnOneSideIsKept() {
        val local = SyncState(favorites = mapOf("x" to SyncFavorite(on = true, updatedAt = 10L)))
        val remote = SyncState(favorites = mapOf("y" to SyncFavorite(on = true, updatedAt = 10L)))
        val merged = SyncMerger.merge(local, remote)
        assertEquals(SyncFavorite(on = true, updatedAt = 10L), merged.favorites["x"])
        assertEquals(SyncFavorite(on = true, updatedAt = 10L), merged.favorites["y"])
    }

    @Test
    fun favoriteMergeIsOrderIndependent() {
        val local = SyncState(favorites = mapOf("x" to SyncFavorite(true, 30L), "y" to SyncFavorite(false, 5L)))
        val remote = SyncState(favorites = mapOf("x" to SyncFavorite(false, 20L), "z" to SyncFavorite(true, 8L)))
        assertEquals(
            SyncMerger.merge(local, remote).favorites,
            SyncMerger.merge(remote, local).favorites,
        )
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
        // Remote (newer) dropped feed "b" -> merged must not resurrect it.
        val local = SyncState(feedsUpdatedAt = 10L, feeds = listOf(SyncFeed("a", "A", "c"), SyncFeed("b", "B", "c")))
        val remote = SyncState(feedsUpdatedAt = 20L, feeds = listOf(SyncFeed("a", "A", "c")))
        assertEquals(listOf(SyncFeed("a", "A", "c")), SyncMerger.merge(local, remote).feeds)
    }

    @Test
    fun feedsTieKeepsLocal() {
        val local = SyncState(feedsUpdatedAt = 10L, feeds = listOf(SyncFeed("a", "A", "c")))
        val remote = SyncState(feedsUpdatedAt = 10L, feeds = listOf(SyncFeed("b", "B", "c")))
        assertEquals(listOf(SyncFeed("a", "A", "c")), SyncMerger.merge(local, remote).feeds)
    }

    @Test
    fun mergeIsIdempotent() {
        val local = SyncState(
            feedsUpdatedAt = 10L,
            feeds = listOf(SyncFeed("a", "A", "c")),
            read = mapOf("r1" to 1L),
            favorites = mapOf("f1" to SyncFavorite(true, 5L)),
        )
        val remote = SyncState(
            feedsUpdatedAt = 20L,
            feeds = listOf(SyncFeed("b", "B", "c")),
            read = mapOf("r2" to 2L),
            favorites = mapOf("f1" to SyncFavorite(false, 9L)),
        )
        val once = SyncMerger.merge(local, remote)
        val twice = SyncMerger.merge(once, remote)
        assertEquals(once, twice)
    }

    @Test
    fun fullMergeCombinesEverything() {
        val local = SyncState(
            feedsUpdatedAt = 5L,
            feeds = listOf(SyncFeed("a", "A", "c")),
            read = mapOf("r1" to 100L),
            favorites = mapOf("f1" to SyncFavorite(true, 1L)),
        )
        val remote = SyncState(
            feedsUpdatedAt = 9L,
            feeds = listOf(SyncFeed("a", "A", "c"), SyncFeed("b", "B", "c")),
            read = mapOf("r2" to 200L),
            favorites = mapOf("f1" to SyncFavorite(false, 2L)),
        )
        val merged = SyncMerger.merge(local, remote)
        assertEquals(2, merged.feeds.size) // remote's list (newer) wins
        assertEquals(setOf("r1", "r2"), merged.read.keys) // union
        assertTrue(merged.favorites["f1"]!!.on.not()) // remote newer -> off
    }
}
