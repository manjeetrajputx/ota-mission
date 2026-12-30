package com.manjeetrajput.otamission.data.repo

import com.manjeetrajput.otamission.data.db.DefaultSeedData
import com.manjeetrajput.otamission.data.db.OtaDatabase
import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import com.manjeetrajput.otamission.data.entity.NotificationLogEntity
import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.entity.SubjectEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.prefs.AppPreferencesRepository
import com.manjeetrajput.otamission.data.prefs.PersistedTimerState
import com.manjeetrajput.otamission.data.prefs.UserSettings
import com.manjeetrajput.otamission.util.TimeUtils
import kotlinx.coroutines.flow.Flow

class OtaRepository(
    val database: OtaDatabase,
    val prefs: AppPreferencesRepository
) {
    private val subjectDao = database.subjectDao()
    private val sessionDao = database.timetableSessionDao()
    private val logDao = database.studyLogDao()
    private val reminderDao = database.customReminderDao()
    private val notifLogDao = database.notificationLogDao()

    val subjectsFlow: Flow<List<SubjectEntity>> = subjectDao.observeAll()
    val sessionsFlow: Flow<List<TimetableSessionEntity>> = sessionDao.observeAll()
    val allLogsFlow: Flow<List<StudyLogEntity>> = logDao.observeAll()
    val remindersFlow: Flow<List<CustomReminderEntity>> = reminderDao.observeAll()
    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow
    val timerStateFlow: Flow<PersistedTimerState> = prefs.timerStateFlow

    fun observeDashboardLogs(dateKey: String): Flow<List<StudyLogEntity>> =
        logDao.observeDashboardForDate(dateKey)

    fun observeLogsForDate(dateKey: String): Flow<List<StudyLogEntity>> =
        logDao.observeForDate(dateKey)

    suspend fun ensureSeeded() = database.ensureSeeded()

    suspend fun getAllSubjects(): List<SubjectEntity> = subjectDao.getAll()
    suspend fun getAllSessions(): List<TimetableSessionEntity> = sessionDao.getAll()
    suspend fun getEnabledSessions(): List<TimetableSessionEntity> = sessionDao.getEnabled()
    suspend fun getSessionById(id: Long): TimetableSessionEntity? = sessionDao.getById(id)
    suspend fun getAllLogs(): List<StudyLogEntity> = logDao.getAll()
    suspend fun getLogsForDate(dateKey: String): List<StudyLogEntity> = logDao.getForDate(dateKey)
    suspend fun getAllReminders(): List<CustomReminderEntity> = reminderDao.getAll()
    suspend fun getEnabledReminders(): List<CustomReminderEntity> = reminderDao.getEnabled()

    // Subject CRUD
    suspend fun addSubject(name: String, category: String, colorHex: String): Long =
        subjectDao.insert(
            SubjectEntity(
                name = name.trim(),
                category = category,
                colorHex = colorHex,
                isDefault = false
            )
        )

    suspend fun updateSubject(subject: SubjectEntity) = subjectDao.update(subject)
    suspend fun deleteSubject(subject: SubjectEntity) = subjectDao.delete(subject)

    // Timetable CRUD & Reorder
    suspend fun addSession(session: TimetableSessionEntity): Long {
        val nextOrder = sessionDao.getNextSortOrder()
        return sessionDao.insert(session.copy(sortOrder = nextOrder))
    }

    suspend fun updateSession(session: TimetableSessionEntity) = sessionDao.update(session)

    suspend fun deleteSession(session: TimetableSessionEntity) = sessionDao.delete(session)

    suspend fun reorderSessions(ordered: List<TimetableSessionEntity>) {
        val reindexed = ordered.mapIndexed { idx, s -> s.copy(sortOrder = idx) }
        sessionDao.updateAll(reindexed)
    }

    suspend fun restoreDefaultTimetable() {
        ensureSeeded()
        val subjectMap = subjectDao.getAll().associate { it.name to it.id }
        sessionDao.deleteAll()
        sessionDao.insertAll(DefaultSeedData.defaultSessions(subjectMap))
    }

    // Study Logs
    suspend fun insertLog(log: StudyLogEntity): Long = logDao.insert(log)
    suspend fun updateLog(log: StudyLogEntity) = logDao.update(log)
    suspend fun getLogById(id: Long): StudyLogEntity? = logDao.getById(id)

    suspend fun markSessionManuallyCompleted(session: TimetableSessionEntity, dateKey: String = TimeUtils.todayKey()) {
        val existing = logDao.findBySessionAndStatus(
            dateKey = dateKey,
            sessionId = session.id,
            statuses = listOf(SessionStatus.COMPLETED, SessionStatus.MANUAL_COMPLETED)
        )
        if (existing != null && !existing.isClearedFromDashboard) return

        val now = System.currentTimeMillis()
        logDao.insert(
            StudyLogEntity(
                dateKey = dateKey,
                sessionId = session.id,
                sessionTitle = session.title,
                subjectName = session.subjectName,
                sessionType = session.sessionType,
                plannedDurationSeconds = session.durationSeconds,
                actualDurationSeconds = session.durationSeconds,
                startedAtMillis = now - (session.durationSeconds * 1000L),
                endedAtMillis = now,
                status = SessionStatus.MANUAL_COMPLETED,
                isManual = true,
                scheduledStartMinutes = session.startMinutes,
                scheduledEndMinutes = session.endMinutes
            )
        )
    }

    suspend fun recordMissedSessionsForToday(nowMillis: Long = System.currentTimeMillis()): Int {
        val dateKey = TimeUtils.dateKeyFromMillis(nowMillis)
        val date = TimeUtils.parseDateKey(dateKey)
        val nowMin = TimeUtils.currentMinutesOfDay(nowMillis)
        val enabled = sessionDao.getEnabled().filter {
            it.sessionType == SessionType.STUDY &&
                TimeUtils.isScheduledOn(it.daysMask, date.dayOfWeek) &&
                it.endMinutes <= nowMin
        }
        var added = 0
        for (session in enabled) {
            val existing = logDao.findBySessionAndStatus(
                dateKey = dateKey,
                sessionId = session.id,
                statuses = listOf(
                    SessionStatus.COMPLETED,
                    SessionStatus.MANUAL_COMPLETED,
                    SessionStatus.IN_PROGRESS,
                    SessionStatus.MISSED
                )
            )
            if (existing == null) {
                logDao.insert(
                    StudyLogEntity(
                        dateKey = dateKey,
                        sessionId = session.id,
                        sessionTitle = session.title,
                        subjectName = session.subjectName,
                        sessionType = session.sessionType,
                        plannedDurationSeconds = session.durationSeconds,
                        actualDurationSeconds = 0,
                        startedAtMillis = TimeUtils.epochMillisFor(date, session.startMinutes),
                        endedAtMillis = TimeUtils.epochMillisFor(date, session.endMinutes),
                        status = SessionStatus.MISSED,
                        isManual = false,
                        scheduledStartMinutes = session.startMinutes,
                        scheduledEndMinutes = session.endMinutes
                    )
                )
                added++
            }
        }
        return added
    }

    /**
     * Resets today's dashboard progress WITHOUT deleting historical analytics records!
     */
    suspend fun resetTodayProgressPreserveHistory() {
        val today = TimeUtils.todayKey()
        logDao.clearDashboardForDate(today)
    }

    // Custom Reminders CRUD
    suspend fun addReminder(reminder: CustomReminderEntity): Long = reminderDao.insert(reminder)
    suspend fun updateReminder(reminder: CustomReminderEntity) = reminderDao.update(reminder)
    suspend fun deleteReminder(reminder: CustomReminderEntity) = reminderDao.delete(reminder)

    // Notification Deduplication
    suspend fun markNotificationFiredIfFirst(dedupKey: String): Boolean {
        val rowId = notifLogDao.insertIfAbsent(NotificationLogEntity(dedupKey = dedupKey))
        // Prune logs older than 14 days
        val cutoff = System.currentTimeMillis() - (14L * 24 * 60 * 60 * 1000L)
        notifLogDao.pruneOlderThan(cutoff)
        return rowId != -1L
    }

    // Preferences
    suspend fun getSettings(): UserSettings = prefs.getSettings()
    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) = prefs.updateSettings(transform)
    suspend fun getTimerState(): PersistedTimerState = prefs.getTimerState()
    suspend fun saveTimerState(state: PersistedTimerState) = prefs.saveTimerState(state)
    suspend fun clearTimerState() = prefs.clearTimerState()
}
