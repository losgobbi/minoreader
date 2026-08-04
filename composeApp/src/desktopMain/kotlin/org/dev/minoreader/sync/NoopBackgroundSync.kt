package org.dev.minoreader.sync

/** Desktop syncs inline on window close, so there's no OS job to hand off to. */
class NoopBackgroundSync : BackgroundSync {
    override fun enqueue() = Unit
}
