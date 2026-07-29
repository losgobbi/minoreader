package org.dev.minoreader.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import org.dev.minoreader.db.MinoDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Muted words/phrases used to hide unwanted articles by title. */
class BlacklistRepository(db: MinoDb) {
    private val q = db.blacklistQueries

    fun terms(): Flow<List<String>> = q.selectBlacklist().asFlow().mapToList(Dispatchers.Default)

    suspend fun add(term: String) = withContext(Dispatchers.Default) {
        q.insertBlacklistTerm(term.trim())
    }

    suspend fun remove(term: String) = withContext(Dispatchers.Default) {
        q.deleteBlacklistTerm(term)
    }
}
