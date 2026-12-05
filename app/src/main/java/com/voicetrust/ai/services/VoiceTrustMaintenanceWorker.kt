package com.voicetrust.ai.services

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.voicetrust.ai.VoiceTrustApplication
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Deferrable, battery-conscious WorkManager job for lightweight VoiceTrust AI upkeep:
 * - Verifies local DataStore readability without waking network or audio hardware.
 * - Requests a Quick Settings tile state refresh so tile subtitles stay truthful after OS updates
 *   or device restarts.
 * - Records the real timestamp of the completed maintenance check.
 *
 * Does NOT capture audio, start a foreground service, or poll telephony state in the background.
 */
class VoiceTrustMaintenanceWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            val container = (applicationContext as? VoiceTrustApplication)?.container
            val completedAt = System.currentTimeMillis()
            if (container != null) {
                // Verify preferences store is readable and record real maintenance timestamp
                container.configurationStore.userPreferences.first()
                container.configurationStore.setLastMaintenanceEpochMs(completedAt)
                container.notificationManager.notifyEvent(
                    com.voicetrust.ai.notifications.VoiceTrustNotificationEvent.BackgroundTaskCompleted(
                        taskRunId = id.toString(),
                        summary = "Scheduled local upkeep and Quick Settings tile sync completed."
                    )
                )
            }

            // Keep Quick Settings tile synchronized without holding any persistent service
            QuickTileHelper.requestTileRefresh(applicationContext)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

/**
 * Schedules only the genuinely required deferrable WorkManager upkeep with battery constraints.
 */
object BackgroundWorkScheduler {

    private const val UNIQUE_MAINTENANCE_WORK_NAME = "voicetrust_periodic_maintenance"

    fun schedulePeriodicMaintenance(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<VoiceTrustMaintenanceWorker>(
            repeatInterval = 24L,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    UNIQUE_MAINTENANCE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
        }
    }
}
