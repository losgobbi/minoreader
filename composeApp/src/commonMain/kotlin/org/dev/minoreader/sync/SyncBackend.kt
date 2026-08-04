package org.dev.minoreader.sync

/** Where/how the sync blob is stored. Transport is pluggable so it can be faked in tests. */
interface SyncBackend {
    /** The current document, or null if it doesn't exist yet. Throws [SyncException] on error. */
    suspend fun load(): RemoteDoc?

    /** Uploads [text]; [prevSha] is the sha last seen (null to create a new file). */
    suspend fun save(text: String, prevSha: String?): SaveResult
}

/** Builds a [SyncBackend] for a config. Implemented in a JVM source set (the GitHub backend). */
fun interface SyncBackendFactory {
    fun create(config: SyncConfig): SyncBackend
}

/** The remote document plus its version fingerprint (git blob sha), used for optimistic locking. */
data class RemoteDoc(val text: String, val sha: String)

sealed interface SaveResult {
    /** Saved; [sha] is the new version to remember for the next update. */
    data class Ok(val sha: String) : SaveResult

    /** The remote changed since [SyncBackend.load] — caller must re-load, re-merge and retry. */
    data object Conflict : SaveResult
}

/** Config for the GitHub backend: which private repo/file, and the token to reach it. */
data class SyncConfig(
    val owner: String,
    val repo: String,
    val token: String,
    val path: String = "state.json",
) {
    val isComplete: Boolean get() = owner.isNotBlank() && repo.isNotBlank() && token.isNotBlank()
}

/** A hard sync error worth surfacing to the user (network, auth, unexpected HTTP status). */
class SyncException(message: String, cause: Throwable? = null) : Exception(message, cause)
