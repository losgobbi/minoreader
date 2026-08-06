package org.dev.minoreader.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.dev.minoreader.db.MinoDb

/** Bridges the local SQLite DB to/from [SyncState]: reads the current state, applies a merged one. */
class SyncLocalStore(
    private val db: MinoDb,
    private val settings: SyncSettings,
) {
    private val aq = db.articleQueries
    private val fq = db.feedQueries
    private val bq = db.blacklistQueries

    /** Builds the device's current [SyncState] from the DB + tracked set timestamps. */
    suspend fun localState(): SyncState = withContext(Dispatchers.Default) {
        val feeds = fq.selectAllFeeds().executeAsList()
            .map { SyncFeed(url = it.url, title = it.title, category = it.category) }
            .sortedBy { it.url }
        SyncState(
            feedsUpdatedAt = settings.feedsUpdatedAt,
            feeds = feeds,
            read = aq.selectReadGuids().executeAsList().sorted(),
            favoritesUpdatedAt = settings.favoritesUpdatedAt,
            favorites = aq.selectFavoriteGuids().executeAsList().sorted(),
            blacklistUpdatedAt = settings.blacklistUpdatedAt,
            blacklist = bq.selectBlacklist().executeAsList().sorted(),
        )
    }

    /** Applies the merged state to the DB: read is additive; favorites/feeds mirror the merged set. */
    suspend fun apply(merged: SyncState) = withContext(Dispatchers.Default) {
        db.transaction {
            if (merged.read.isNotEmpty()) aq.markReadByGuids(merged.read)

            if (merged.favorites.isEmpty()) {
                aq.clearAllFavorites()
            } else {
                aq.clearFavoritesNotIn(merged.favorites)
                aq.favoriteByGuids(merged.favorites)
            }

            for (f in merged.feeds) {
                // insertFeed is INSERT OR IGNORE; the update covers title/category of existing rows.
                fq.insertFeed(url = f.url, title = f.title, category = f.category, faviconUrl = null, lastFetchedAt = null)
                fq.updateFeedByUrl(title = f.title, category = f.category, url = f.url)
            }
            if (merged.feeds.isNotEmpty()) fq.deleteFeedsNotIn(merged.feeds.map { it.url })

            bq.deleteAllBlacklist()
            for (term in merged.blacklist) bq.insertBlacklistTerm(term)
        }
        settings.feedsUpdatedAt = merged.feedsUpdatedAt
        settings.favoritesUpdatedAt = merged.favoritesUpdatedAt
        settings.blacklistUpdatedAt = merged.blacklistUpdatedAt
    }
}
