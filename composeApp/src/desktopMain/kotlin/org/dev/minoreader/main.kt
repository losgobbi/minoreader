package org.dev.minoreader

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.res.useResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.dev.minoreader.di.appModules
import org.dev.minoreader.sync.SyncScheduler
import org.dev.minoreader.sync.SyncService
import org.koin.core.context.startKoin

fun main() {
    val koin = startKoin {
        modules(appModules())
    }.koin

    // Pull + push on launch; on close, sync once (best-effort, time-boxed) before exiting.
    koin.get<SyncScheduler>().syncOnOpen()
    val syncService = koin.get<SyncService>()

    application {
        val density = LocalDensity.current
        val icon = remember(density) {
            useResource("minoreader.svg") { loadSvgPainter(it, density) }
        }
        Window(
            onCloseRequest = {
                runBlocking { withTimeoutOrNull(10_000) { syncService.syncNow() } }
                exitApplication()
            },
            state = rememberWindowState(width = 1000.dp, height = 720.dp),
            title = "minoreader",
            icon = icon,
        ) {
            App()
        }
    }
}
