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
            read = mapOf("guid-1" to 1L, "guid-2" to 2L),
            favorites = mapOf("guid-3" to SyncFavorite(on = true, updatedAt = 42L)),
        )
        assertEquals(state, SyncJson.decode(SyncJson.encode(state)))
    }

    @Test
    fun emptyStateRoundTrips() {
        assertEquals(SyncState.EMPTY, SyncJson.decode(SyncJson.encode(SyncState.EMPTY)))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        // A blob written by a newer client with an extra top-level field must still decode.
        val withExtra = """{ "schema": 1, "feedsUpdatedAt": 0, "somethingNew": 123 }"""
        assertEquals(SyncState.EMPTY, SyncJson.decode(withExtra))
    }
}
