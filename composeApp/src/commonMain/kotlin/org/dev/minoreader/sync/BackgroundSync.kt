package org.dev.minoreader.sync

/**
 * Hands a sync off to an OS-managed background job that survives the app being killed and waits for
 * connectivity (WorkManager on Android). A no-op where the process isn't killed abruptly (desktop).
 */
interface BackgroundSync {
    fun enqueue()
}
