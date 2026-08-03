package org.dev.minoreader.sync

import kotlinx.serialization.json.Json

/** (De)serialization of [SyncState] to/from the state.json blob stored in the sync repo. */
object SyncJson {
    // prettyPrint keeps the blob readable/diff-able in the git repo; ignoreUnknownKeys lets an
    // older client tolerate fields added by a newer one.
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: SyncState): String = json.encodeToString(SyncState.serializer(), state)

    fun decode(text: String): SyncState = json.decodeFromString(SyncState.serializer(), text)
}
