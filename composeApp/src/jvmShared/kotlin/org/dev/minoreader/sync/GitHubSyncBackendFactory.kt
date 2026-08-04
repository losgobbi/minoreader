package org.dev.minoreader.sync

/** JVM-side factory that builds the GitHub Contents API backend (shared by Android and desktop). */
class GitHubSyncBackendFactory : SyncBackendFactory {
    override fun create(config: SyncConfig): SyncBackend = GitHubSyncBackend(config)
}
