package com.manjeetrajput.otamission.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.manjeetrajput.otamission.OtaMissionApp
import com.manjeetrajput.otamission.notification.AlarmScheduler
import java.util.concurrent.TimeUnit

class StudyMaintenanceWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as OtaMissionApp
            app.repository.ensureSeeded()
            app.timerEngine.syncTick()
            app.repository.recordPlannedSessionsForDate()
            app.repository.recordMissedSessionsForToday()
            AlarmScheduler.rescheduleAll(applicationContext, app.repository)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "ota_mission_maintenance_work"

        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<StudyMaintenanceWorker>(30, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
