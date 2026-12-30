package com.manjeetrajput.otamission

import android.app.Application
import com.manjeetrajput.otamission.data.db.OtaDatabase
import com.manjeetrajput.otamission.data.prefs.AppPreferencesRepository
import com.manjeetrajput.otamission.data.repo.OtaRepository
import com.manjeetrajput.otamission.notification.AlarmScheduler
import com.manjeetrajput.otamission.notification.NotificationHelper
import com.manjeetrajput.otamission.service.TimerEngine
import com.manjeetrajput.otamission.worker.StudyMaintenanceWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OtaMissionApp : Application() {

    lateinit var database: OtaDatabase
        private set

    lateinit var preferencesRepository: AppPreferencesRepository
        private set

    lateinit var repository: OtaRepository
        private set

    lateinit var timerEngine: TimerEngine
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = OtaDatabase.getInstance(this)
        preferencesRepository = AppPreferencesRepository(this)
        repository = OtaRepository(database, preferencesRepository)
        timerEngine = TimerEngine(this, repository)

        NotificationHelper.ensureChannels(this)
        StudyMaintenanceWorker.enqueuePeriodic(this)

        appScope.launch {
            repository.ensureSeeded()
            timerEngine.restoreAndSyncState()
            repository.recordPlannedSessionsForDate()
            repository.recordMissedSessionsForToday()
            AlarmScheduler.rescheduleAll(this@OtaMissionApp, repository)
        }
    }
}
