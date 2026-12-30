package com.manjeetrajput.otamission.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.manjeetrajput.otamission.OtaMissionApp
import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import com.manjeetrajput.otamission.data.entity.NotificationDeliveryEntity
import com.manjeetrajput.otamission.data.entity.PlannedSessionEntity
import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.entity.SubjectEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.prefs.PersistedTimerState
import com.manjeetrajput.otamission.data.prefs.UserSettings
import com.manjeetrajput.otamission.notification.AlarmScheduler
import com.manjeetrajput.otamission.notification.NotificationHelper
import com.manjeetrajput.otamission.util.BackupManager
import com.manjeetrajput.otamission.util.DailyMissionPlanner
import com.manjeetrajput.otamission.util.PdfReportExporter
import com.manjeetrajput.otamission.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class OtaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OtaMissionApp
    private val repo = app.repository
    private val timerEngine = app.timerEngine

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val settings: StateFlow<UserSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val subjects: StateFlow<List<SubjectEntity>> = repo.subjectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<TimetableSessionEntity>> = repo.sessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<CustomReminderEntity>> = repo.remindersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLogs: StateFlow<List<StudyLogEntity>> = repo.allLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentDeliveries: StateFlow<List<NotificationDeliveryEntity>> = repo.recentDeliveriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val todayDashboardLogs: StateFlow<List<StudyLogEntity>> = _nowMillis
        .map { TimeUtils.dateKeyFromMillis(it) }
        .flatMapLatest { dateKey -> repo.observeDashboardLogs(dateKey) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val todayPlannedSessions: StateFlow<List<PlannedSessionEntity>> = _nowMillis
        .map { TimeUtils.dateKeyFromMillis(it) }
        .flatMapLatest { dateKey -> repo.observePlannedForDate(dateKey) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val timerState: StateFlow<PersistedTimerState> = timerEngine.timerState

    init {
        viewModelScope.launch {
            repo.ensureSeeded()
            timerEngine.restoreAndSyncState()
            repo.recordPlannedSessionsForDate()
            repo.recordMissedSessionsForToday()
            AlarmScheduler.rescheduleAll(app, repo)
        }
        // 1-second UI tick solely for live clock & timestamp-derived countdown display
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                timerEngine.syncTick()
                delay(1000L)
            }
        }
    }

    // --- Timer Controls ---
    fun startSession(session: TimetableSessionEntity) {
        timerEngine.startSession(session)
        emitMessage("Started: ${session.title}")
    }

    fun startQuickTimer(title: String, subjectName: String, type: SessionType, durationMinutes: Int) {
        viewModelScope.launch {
            timerEngine.startCustom(
                title = title,
                subjectName = subjectName,
                sessionType = type,
                durationMinutes = durationMinutes
            )
            emitMessage("$title timer started ($durationMinutes min)")
        }
    }

    fun pauseTimer() {
        viewModelScope.launch { timerEngine.pause() }
    }

    fun resumeTimer() {
        viewModelScope.launch { timerEngine.resume() }
    }

    fun resetTimer() {
        viewModelScope.launch {
            timerEngine.reset()
            emitMessage("Timer reset")
        }
    }

    fun completeTimerNow() {
        viewModelScope.launch {
            timerEngine.completeNow(autoCompleted = false)
            emitMessage("Session logged as completed!")
        }
    }

    fun markSessionCompleteManually(session: TimetableSessionEntity) {
        viewModelScope.launch {
            repo.markSessionManuallyCompleted(session)
            emitMessage("Marked complete: ${session.title}")
        }
    }

    // --- Timetable CRUD & Reorder ---
    fun saveSession(session: TimetableSessionEntity) {
        viewModelScope.launch {
            if (session.id == 0L) {
                repo.addSession(session)
                emitMessage("Added session: ${session.title}")
            } else {
                repo.updateSession(session)
                emitMessage("Updated session: ${session.title}")
            }
            AlarmScheduler.rescheduleAll(app, repo)
        }
    }

    fun deleteSession(session: TimetableSessionEntity) {
        viewModelScope.launch {
            repo.deleteSession(session)
            AlarmScheduler.rescheduleAll(app, repo)
            emitMessage("Removed: ${session.title}")
        }
    }

    fun moveSession(session: TimetableSessionEntity, direction: Int) {
        viewModelScope.launch {
            val list = sessions.value.toMutableList()
            val idx = list.indexOfFirst { it.id == session.id }
            val targetIdx = idx + direction
            if (idx in list.indices && targetIdx in list.indices) {
                val item = list.removeAt(idx)
                list.add(targetIdx, item)
                repo.reorderSessions(list)
                AlarmScheduler.rescheduleAll(app, repo)
            }
        }
    }

    fun toggleSessionEnabled(session: TimetableSessionEntity) {
        viewModelScope.launch {
            repo.updateSession(session.copy(isEnabled = !session.isEnabled))
            AlarmScheduler.rescheduleAll(app, repo)
        }
    }

    fun restoreDefaultTimetable() {
        viewModelScope.launch {
            repo.restoreDefaultTimetable()
            AlarmScheduler.rescheduleAll(app, repo)
            emitMessage("Restored default CDS OTA timetable")
        }
    }

    // --- Subjects CRUD ---
    fun addSubject(name: String, category: String, colorHex: String) {
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            val id = repo.addSubject(name, category, colorHex)
            if (id == -1L) emitMessage("Subject already exists") else emitMessage("Added subject: $name")
        }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            repo.deleteSubject(subject)
            emitMessage("Deleted subject: ${subject.name}")
        }
    }

    // --- Custom Reminders CRUD ---
    fun saveReminder(reminder: CustomReminderEntity) {
        viewModelScope.launch {
            if (reminder.id == 0L) repo.addReminder(reminder) else repo.updateReminder(reminder)
            AlarmScheduler.rescheduleAll(app, repo)
            emitMessage("Saved reminder: ${reminder.title}")
        }
    }

    fun toggleReminder(reminder: CustomReminderEntity) {
        viewModelScope.launch {
            repo.updateReminder(reminder.copy(isEnabled = !reminder.isEnabled))
            AlarmScheduler.rescheduleAll(app, repo)
        }
    }

    fun deleteReminder(reminder: CustomReminderEntity) {
        viewModelScope.launch {
            repo.deleteReminder(reminder)
            AlarmScheduler.rescheduleAll(app, repo)
            emitMessage("Deleted reminder")
        }
    }

    // --- Settings & Autonomous Execution ---
    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            repo.updateSettings(transform)
            repo.recordPlannedSessionsForDate(LocalDate.now())
            repo.recordPlannedSessionsForDate(LocalDate.now().plusDays(1))
            AlarmScheduler.rescheduleAll(app, repo)
        }
    }

    fun setFirstActivationDate(date: LocalDate) {
        val key = TimeUtils.dateKeyFor(date)
        viewModelScope.launch {
            repo.updateSettings { it.copy(firstActivationDateKey = key, autoExecutionEnabled = true) }
            repo.recordPlannedSessionsForDate(date)
            AlarmScheduler.rescheduleAll(app, repo)
            emitMessage("Autonomous timetable starts on $key")
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            val s = repo.getSettings()
            val today = LocalDate.now()
            val sampleSession = repo.getEnabledSessions().firstOrNull { it.sessionType == SessionType.STUDY }
            val mission = if (sampleSession != null) {
                DailyMissionPlanner.assignMissionFor(today, sampleSession, s.autoRotateTopicsEnabled)
            } else null

            val subject = mission?.assignedSubject ?: DailyMissionPlanner.gkSubjectForDay(today.dayOfWeek)
            val topic = mission?.assignedTopic ?: "Spotting Errors — Subject-Verb Agreement"
            val target = mission?.taskTarget ?: "Target: 25 Spotting Errors Qs + revise 5 core rules"
            val timeRange = if (mission != null) {
                TimeUtils.formatTimeRange(mission.startMinutes, mission.endMinutes)
            } else "10:30 AM – 11:00 AM"
            val durationMin = mission?.durationMinutes ?: 30
            val headline = "$subject Starting Now! (Test Alert)"

            NotificationHelper.postRichAlert(
                context = app,
                settings = s,
                notificationId = NotificationHelper.NOTIF_ID_TEST,
                headline = headline,
                bodyLines = listOf(
                    "Subject: $subject",
                    "Time: $timeRange",
                    "Allocated Duration: $durationMin Minutes",
                    "Today's Topic: $topic",
                    "Target: $target"
                ),
                isBreak = false
            )
            repo.recordNotificationDelivery(
                dedupKey = "TEST_${System.currentTimeMillis()}",
                dateKey = TimeUtils.dateKeyFor(today),
                eventType = "TEST_ALERT",
                title = headline,
                assignedSubject = subject,
                assignedTopic = topic,
                taskTarget = target,
                timeRange = timeRange
            )
            emitMessage(
                if (NotificationHelper.hasNotificationPermission(app)) {
                    "Rich autonomous test notification dispatched & logged"
                } else {
                    "Notification permission not granted yet"
                }
            )
        }
    }

    fun rescheduleAlarmsNow() {
        viewModelScope.launch {
            repo.recordPlannedSessionsForDate(LocalDate.now())
            repo.recordPlannedSessionsForDate(LocalDate.now().plusDays(1))
            repo.recordMissedSessionsForToday()
            AlarmScheduler.rescheduleAll(app, repo)
            emitMessage("Autonomous schedule & alarms synced")
        }
    }

    fun resetTodayProgressPreserveHistory() {
        viewModelScope.launch {
            timerEngine.reset()
            repo.resetTodayProgressPreserveHistory()
            emitMessage("Today's dashboard reset. Historical analytics preserved.")
        }
    }

    // --- Export PDF & Backup/Restore ---
    suspend fun generatePdfBytes(): ByteArray = withContext(Dispatchers.IO) {
        PdfReportExporter.generateReportBytes(repo)
    }

    fun sharePdfReport() {
        viewModelScope.launch {
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    PdfReportExporter.saveReportToCache(app, repo)
                }
                val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "OTA MISSION – MANJEET RAJPUT Study Report")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                app.startActivity(Intent.createChooser(share, "Share CDS OTA Study Report").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.onFailure {
                emitMessage("Failed to share PDF: ${it.localizedMessage}")
            }
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        BackupManager.exportJson(repo)
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                BackupManager.importJson(repo, rawJson)
            }
            result.onSuccess { summary ->
                AlarmScheduler.rescheduleAll(app, repo)
                emitMessage(summary)
            }.onFailure { err ->
                emitMessage("Restore failed: ${err.localizedMessage ?: "Invalid backup file"}")
            }
        }
    }

    fun notifyMessage(msg: String) = emitMessage(msg)

    private fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }
}
