package org.dev.minoreader.sync

import org.dev.minoreader.newInMemoryDb
import org.dev.minoreader.runTestBlocking
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncSchedulerTest {

    private fun service(backend: SyncBackend, configured: Boolean): SyncService {
        val store = FakeSecureStore()
        if (configured) {
            store.putString("owner", "o"); store.putString("repo", "r"); store.putString("token", "t")
        }
        val settings = SyncSettings(store)
        return SyncService(settings, SyncLocalStore(newInMemoryDb(), settings), { backend }, now = { 1L })
    }

    private suspend fun waitUntil(cond: () -> Boolean) {
        repeat(200) { if (cond()) return; delay(10) }
    }

    @Test
    fun syncOnOpenPushes() = runTestBlocking {
        val backend = FakeBackend()
        SyncScheduler(service(backend, configured = true), FakeBackgroundSync(), debounceMs = 20L).syncOnOpen()
        waitUntil { backend.text != null }
        assertTrue(backend.text != null)
    }

    @Test
    fun localChangePushesAfterDebounce() = runTestBlocking {
        val backend = FakeBackend()
        SyncScheduler(service(backend, configured = true), FakeBackgroundSync(), debounceMs = 20L).onLocalChange()
        waitUntil { backend.text != null }
        assertTrue(backend.text != null)
    }

    @Test
    fun enterBackgroundPushesAndHandsOff() = runTestBlocking {
        val backend = FakeBackend()
        val bg = FakeBackgroundSync()
        SyncScheduler(service(backend, configured = true), bg, debounceMs = 20L).onEnterBackground()
        waitUntil { backend.text != null }
        assertTrue(backend.text != null)
        assertTrue(bg.enqueued == 1)
    }

    @Test
    fun unconfiguredDoesNothing() = runTestBlocking {
        val backend = FakeBackend()
        val bg = FakeBackgroundSync()
        val scheduler = SyncScheduler(service(backend, configured = false), bg, debounceMs = 20L)
        scheduler.syncOnOpen()
        scheduler.onLocalChange()
        scheduler.onEnterBackground()
        delay(100)
        assertNull(backend.text)
        assertTrue(bg.enqueued == 0)
    }
}
