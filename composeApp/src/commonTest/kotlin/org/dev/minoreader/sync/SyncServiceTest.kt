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

    private fun seed(db: MinoDb, feedUrl: String, guid: String) {
        db.feedQueries.insertFeed(feedUrl, "Title", "Cat", null, null)
        val feedId = db.feedQueries.selectFeedByUrl(feedUrl).executeAsOne().id
        db.articleQueries.insertArticle(feedId, guid, "Article", null, null, null, null, null, 0L)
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

/** In-memory [SecureStore] for tests. */
private class FakeSecureStore : SecureStore {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
}

/** In-memory [SyncBackend] emulating the GitHub optimistic-lock (sha must match to save). */
private class FakeBackend : SyncBackend {
    private var text: String? = null
    private var sha: String? = null
    private var counter = 0

    override suspend fun load(): RemoteDoc? = text?.let { RemoteDoc(it, sha!!) }

    override suspend fun save(text: String, prevSha: String?): SaveResult {
        if (this.sha != prevSha) return SaveResult.Conflict
        this.text = text
        this.sha = "sha${++counter}"
        return SaveResult.Ok(this.sha!!)
    }
}
