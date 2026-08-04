package org.dev.minoreader.sync

/** In-memory [SecureStore] for tests. */
internal class FakeSecureStore : SecureStore {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
}

/** In-memory [SyncBackend] emulating the GitHub optimistic-lock (sha must match to save). */
internal class FakeBackend : SyncBackend {
    var text: String? = null
        private set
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

/** Records background hand-offs without touching any platform scheduler. */
internal class FakeBackgroundSync : BackgroundSync {
    var enqueued = 0
        private set

    override fun enqueue() { enqueued++ }
}
