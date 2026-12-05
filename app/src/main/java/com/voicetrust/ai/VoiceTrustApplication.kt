package com.voicetrust.ai

import android.app.Application
import com.voicetrust.ai.notifications.VoiceTrustNotificationChannels
import com.voicetrust.ai.services.BackgroundWorkScheduler

class VoiceTrustApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        VoiceTrustNotificationChannels.registerAll(this)
        container = DefaultAppContainer(this)
        BackgroundWorkScheduler.schedulePeriodicMaintenance(this)
    }
}
