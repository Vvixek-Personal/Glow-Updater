package com.example

import android.app.Application
import com.example.worker.UpdateCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class GlowUpdaterApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.createChannels()

        appScope.launch {
            container.updaterRepository.initialize()
            val prefs = container.preferencesRepository.preferencesFlow.first()
            UpdateCheckWorker.schedule(
                context = this@GlowUpdaterApp,
                enabled = prefs.autoCheckEnabled,
                interval = prefs.checkInterval
            )
        }
    }
}
