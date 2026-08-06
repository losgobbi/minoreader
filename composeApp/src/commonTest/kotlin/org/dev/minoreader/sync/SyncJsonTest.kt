package org.dev.minoreader.sync

import kotlin.test.Test
import kotlin.test.assertEquals

class SyncJsonTest {

    @Test
    fun roundTripPreservesState() {
        val state = SyncState(
            feedsUpdatedAt = 1730000000000L,
            feeds = listOf(
                SyncFeed("https://lwn.net/headlines/newrss", "LWN.net", "LWN"),
                SyncFeed("https://example.com/feed", "Example", "General"),
            ),
            read = listOf("guid-1", "guid-2"),
            favoritesUpdatedAt = 1730000500000L,
            favorites = listOf("guid-3"),
            blacklistUpdatedAt = 1730000600000L,
            blacklist = listOf("crypto", "nft"),
        )
        assertEquals(state, SyncJson.decode(SyncJson.encode(state)))
    }

    @Test
    fun emptyStateRoundTrips() {
        assertEquals(SyncState.EMPTY, SyncJson.decode(SyncJson.encode(SyncState.EMPTY)))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val withExtra = """{ "schema": 1, "feedsUpdatedAt": 0, "somethingNew": 123 }"""
        assertEquals(SyncState.EMPTY, SyncJson.decode(withExtra))
    }
}
