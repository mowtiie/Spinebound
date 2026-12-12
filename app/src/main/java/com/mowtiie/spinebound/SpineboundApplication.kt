package com.mowtiie.spinebound

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.mowtiie.spinebound.data.crash.CrashHandler
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SpineboundApplication :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var readerSessions: ReaderSessionStore

    // A book kept open for a quick return is the first thing to give up.
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) readerSessions.releaseKept()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        // Before super.onCreate(), where Hilt builds the app's objects.
        CrashHandler.install(this)
        super.onCreate()
    }
}
