package org.dev.minoreader.sync

import org.dev.minoreader.db.MinoDb
import org.dev.minoreader.newInMemoryDb
import org.dev.minoreader.runTestBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncServiceTest {

    /** In-memory secure store, pre-configured so SyncSettings.config() is complete. */
    private fun configuredSettings() = SyncSettings(
        FakeSecureStore().apply {
            putString("owner", "o"); putString("repo", "r"); putString("token", "t")
        },
    )

    private fun device(db: MinoDb, backend: SyncBackend): Pair<SyncService, SyncSettings> {
        val settings = configuredSettings()
        val service = SyncService(settings, SyncLocalStore(db, settings), { backend }, now = { NOW })
        return service to settings
    }

    private fun seed(db: MinoDb, feedUrl: String, vararg guids: String) {
        db.feedQueries.insertFeed(feedUrl, "Title", "Cat", null, null)
        val feedId = db.feedQueries.selectFeedByUrl(feedUrl).executeAsOne().id
        guids.forEach { db.articleQueries.insertArticle(feedId, it, "Article", null, null, null, null, null, 0L) }
    }

    @Test
    fun readStatePropagatesBetweenDevices() = runTestBlocking {
        val backend = FakeBackend()

        val dbA = newInMemoryDb()
        seed(dbA, "f1", "g1")
        val (svcA, _) = device(dbA, backend)
        dbA.articleQueries.markReadByGuids(listOf("g1"))
        assertTrue(svcA.syncNow() is SyncOutcome.Success)

        val dbB = newInMemoryDb()
        seed(dbB, "f1", "g1")
        val (svcB, _) = device(dbB, backend)
        svcB.syncNow()

        assertTrue(dbB.articleQueries.selectReadGuids().executeAsList().contains("g1"))
    }

    @Test
    fun favoritePropagatesBetweenDevices() = runTestBlocking {
        val backend = FakeBackend()

        val dbA = newInMemoryDb()
        seed(dbA, "f1", "g1")
        val (svcA, setA) = device(dbA, backend)
        dbA.articleQueries.favoriteByGuids(listOf("g1"))
        setA.favoritesUpdatedAt = 500L
        svcA.syncNow()

        val dbB = newInMemoryDb()
        seed(dbB, "f1", "g1")
        val (svcB, _) = device(dbB, backend)
        svcB.syncNow()

        assertTrue(dbB.articleQueries.selectFavoriteGuids().executeAsList().contains("g1"))
    }

    @Test
    fun firstSyncUnionsFeedsAndThenConverges() = runTestBlocking {
        val backend = FakeBackend()

        val dbA = newInMemoryDb()
        dbA.feedQueries.insertFeed("fA", "A", "c", null, null)
        val (svcA, setA) = device(dbA, backend)
        setA.feedsUpdatedAt = 100L
        svcA.syncNow() // seeds the remote with [fA]

        val dbB = newInMemoryDb()
        dbB.feedQueries.insertFeed("fB", "B", "c", null, null)
        val (svcB, setB) = device(dbB, backend)
        setB.feedsUpdatedAt = 100L
        svcB.syncNow() // first sync on B -> union feeds

        assertEquals(setOf("fA", "fB"), dbB.feedQueries.selectAllFeeds().executeAsList().map { it.url }.toSet())

        svcA.syncNow() // A adopts the newer unioned list
        assertEquals(setOf("fA", "fB"), dbA.feedQueries.selectAllFeeds().executeAsList().map { it.url }.toSet())
    }

    @Test
    fun firstSyncUnionsFavorites() = runTestBlocking {
        val backend = FakeBackend()

        // Both devices hold the same two articles (as if both fetched the feed).
        val dbA = newInMemoryDb()
        seed(dbA, "f1", "gA", "gB")
        val (svcA, setA) = device(dbA, backend)
        dbA.articleQueries.favoriteByGuids(listOf("gA"))
        setA.favoritesUpdatedAt = 0L // untouched-since-tracking on both sides -> tie
        svcA.syncNow()

        val dbB = newInMemoryDb()
        seed(dbB, "f1", "gA", "gB")
        val (svcB, setB) = device(dbB, backend)
        dbB.articleQueries.favoriteByGuids(listOf("gB"))
        setB.favoritesUpdatedAt = 0L
        svcB.syncNow() // first sync on B -> union favorites instead of one clobbering the other

        assertEquals(setOf("gA", "gB"), dbB.articleQueries.selectFavoriteGuids().executeAsList().toSet())
    }

    @Test
    fun blacklistPropagatesBetweenDevices() = runTestBlocking {
        val backend = FakeBackend()

        val dbA = newInMemoryDb()
        val (svcA, setA) = device(dbA, backend)
        dbA.blacklistQueries.insertBlacklistTerm("crypto")
        setA.blacklistUpdatedAt = 500L
        svcA.syncNow()

        val dbB = newInMemoryDb()
        val (svcB, _) = device(dbB, backend)
        svcB.syncNow()

        assertEquals(listOf("crypto"), dbB.blacklistQueries.selectBlacklist().executeAsList())
    }

    @Test
    fun syncSanitizesPollutedCategory() = runTestBlocking {
        val backend = FakeBackend()
        val db = newInMemoryDb()
        db.feedQueries.insertFeed("f1", "Title", "Android\nhttps://x", null, null)
        val (svc, set) = device(db, backend)
        set.feedsUpdatedAt = 100L
        svc.syncNow()
        assertEquals("Android", db.feedQueries.selectFeedByUrl("f1").executeAsOne().category)
    }

    @Test
    fun syncWithoutConfigIsNoOp() = runTestBlocking {
        val db = newInMemoryDb()
        val settings = SyncSettings(FakeSecureStore()) // not configured
        val service = SyncService(settings, SyncLocalStore(db, settings), { FakeBackend() })
        assertEquals(SyncOutcome.NotConfigured, service.syncNow())
    }

    private companion object {
        const val NOW = 1000L
    }
}
