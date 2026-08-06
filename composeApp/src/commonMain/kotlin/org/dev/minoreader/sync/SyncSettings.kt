package org.dev.minoreader.sync

/** Typed accessors over [SecureStore] for the sync config (owner/repo/token) and bookkeeping. */
class SyncSettings(private val store: SecureStore) {

    var owner: String
        get() = store.getString(OWNER).orEmpty()
        set(value) = store.putString(OWNER, value.trim())

    var repo: String
        get() = store.getString(REPO).orEmpty()
        set(value) = store.putString(REPO, value.trim())

    var token: String
        get() = store.getString(TOKEN).orEmpty()
        set(value) = store.putString(TOKEN, value.trim())

    /** Last blob sha we saw (optimistic-lock hint). Null once cleared or before the first sync. */
    var lastSha: String?
        get() = store.getString(LAST_SHA)
        set(value) { if (value == null) store.remove(LAST_SHA) else store.putString(LAST_SHA, value) }

    var lastSyncedAt: Long
        get() = store.getString(LAST_SYNCED_AT)?.toLongOrNull() ?: 0L
        set(value) = store.putString(LAST_SYNCED_AT, value.toString())

    var feedsUpdatedAt: Long
        get() = store.getString(FEEDS_AT)?.toLongOrNull() ?: 0L
        set(value) = store.putString(FEEDS_AT, value.toString())

    var favoritesUpdatedAt: Long
        get() = store.getString(FAVS_AT)?.toLongOrNull() ?: 0L
        set(value) = store.putString(FAVS_AT, value.toString())

    var blacklistUpdatedAt: Long
        get() = store.getString(BLACKLIST_AT)?.toLongOrNull() ?: 0L
        set(value) = store.putString(BLACKLIST_AT, value.toString())

    /** True once a full sync has completed at least once on this device. */
    val hasSyncedBefore: Boolean get() = lastSyncedAt > 0L

    fun config(): SyncConfig? =
        SyncConfig(owner = owner, repo = repo, token = token).takeIf { it.isComplete }

    private companion object {
        const val OWNER = "owner"
        const val REPO = "repo"
        const val TOKEN = "token"
        const val LAST_SHA = "lastSha"
        const val LAST_SYNCED_AT = "lastSyncedAt"
        const val FEEDS_AT = "feedsUpdatedAt"
        const val FAVS_AT = "favoritesUpdatedAt"
        const val BLACKLIST_AT = "blacklistUpdatedAt"
    }
}
