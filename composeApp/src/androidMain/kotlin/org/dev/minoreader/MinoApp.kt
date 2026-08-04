package org.dev.minoreader

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import org.dev.minoreader.di.appModules
import org.dev.minoreader.sync.SyncScheduler
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class MinoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val koin = startKoin {
            androidContext(this@MinoApp)
            modules(appModules())
        }.koin

        // Sync when the app comes to the foreground and again when it leaves.
        val scheduler = koin.get<SyncScheduler>()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = scheduler.syncOnOpen()
            override fun onStop(owner: LifecycleOwner) = scheduler.onEnterBackground()
        })
    }
}
