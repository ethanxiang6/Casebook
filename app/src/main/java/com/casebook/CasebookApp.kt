package com.casebook

import android.app.Application
import android.util.Log
import com.casebook.work.RefreshWorker
import com.casebook.work.ReminderWorker

class CasebookApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        runCatching {
            container.notifier.ensureChannels()
            RefreshWorker.schedule(this)
            ReminderWorker.schedule(this)
        }.onFailure {
            Log.e("CasebookApp", "Startup setup failed", it)
            CrashReporter.save(this, it, "startup setup (non-fatal)")
        }
    }
}
