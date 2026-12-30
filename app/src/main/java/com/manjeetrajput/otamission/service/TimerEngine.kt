package com.manjeetrajput.otamission.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.TimerStatus
import com.manjeetrajput.otamission.data.prefs.PersistedTimerState
import com.manjeetrajput.otamission.data.repo.OtaRepository
import com.manjeetrajput.otamission.notification.AlarmScheduler
import com.manjeetrajput.otamission.notification.NotificationHelper
import com.manjeetrajput.otamission.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TimerEngine(
    private val context: Context,
    private val repository: OtaRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _timerState = MutableStateFlow(PersistedTimerState())
    val timerState: StateFlow<PersistedTimerState> = _timerState.asStateFlow()

    suspend fun restoreAndSyncState() = mutex.withLock {
        val saved = repository.getTimerState()
        _timerState.value = saved
        if (saved.status == TimerStatus.RUNNING) {
            val now = System.currentTimeMillis()
            if (now >= saved.targetEndMillis && saved.targetEndMillis > 0L) {
                completeTimerLocked(saved, autoCompleted = true)
            } else {
                // Re-arm exact alarm & foreground service in case process/device restarted
                AlarmScheduler.scheduleTimerComplete(context, saved.targetEndMillis)
                startOrUpdateForegroundService(saved)
            }
        }
    }

    fun startSession(session: TimetableSessionEntity) {
        scope.launch {
            startCustom(
                sessionId = session.id,
                title = session.title,
                subjectName = session.subjectName,
                sessionType = session.sessionType,
                durationMinutes = session.durationMinutes,
                scheduledStartMinutes = session.startMinutes,
                scheduledEndMinutes = session.endMinutes
            )
        }
    }

    suspend fun startCustom(
        sessionId: Long = -1L,
        title: String,
        subjectName: String,
        sessionType: SessionType,
        durationMinutes: Int,
        scheduledStartMinutes: Int = 0,
        scheduledEndMinutes: Int = 0
    ) = mutex.withLock {
        val now = System.currentTimeMillis()
        val current = _timerState.value

        // If another timer was running/paused with elapsed time, save partial progress cleanly
        if (current.status == TimerStatus.RUNNING || current.status == TimerStatus.PAUSED) {
            savePartialIfAnyLocked(current, now)
        }

        val plannedSeconds = (durationMinutes.coerceAtLeast(1)) * 60
        val targetEnd = now + plannedSeconds * 1000L
        val dateKey = TimeUtils.dateKeyFromMillis(now)

        val logId = repository.insertLog(
            StudyLogEntity(
                dateKey = dateKey,
                sessionId = if (sessionId > 0L) sessionId else null,
                sessionTitle = title,
                subjectName = subjectName.ifBlank { title },
                sessionType = sessionType,
                plannedDurationSeconds = plannedSeconds,
                actualDurationSeconds = 0,
                startedAtMillis = now,
                endedAtMillis = null,
                status = SessionStatus.IN_PROGRESS,
                isManual = false,
                scheduledStartMinutes = scheduledStartMinutes,
                scheduledEndMinutes = scheduledEndMinutes
            )
        )

        val newState = PersistedTimerState(
            status = TimerStatus.RUNNING,
            sessionId = sessionId,
            sessionTitle = title,
            subjectName = subjectName.ifBlank { title },
            sessionType = sessionType,
            plannedSeconds = plannedSeconds,
            startedAtMillis = now,
            segmentStartMillis = now,
            accumulatedMillis = 0L,
            targetEndMillis = targetEnd,
            activeLogId = logId,
            dateKey = dateKey,
            scheduledStartMinutes = scheduledStartMinutes,
            scheduledEndMinutes = scheduledEndMinutes
        )

        repository.saveTimerState(newState)
        _timerState.value = newState
        AlarmScheduler.scheduleTimerComplete(context, targetEnd)
        startOrUpdateForegroundService(newState)
    }

    suspend fun pause() = mutex.withLock {
        val current = _timerState.value
        if (current.status != TimerStatus.RUNNING) return@withLock

        val now = System.currentTimeMillis()
        val elapsed = current.elapsedMillisAt(now)
        val updated = current.copy(
            status = TimerStatus.PAUSED,
            accumulatedMillis = elapsed,
            segmentStartMillis = 0L,
            targetEndMillis = 0L
        )
        repository.saveTimerState(updated)
        _timerState.value = updated

        // Update in-progress log actual seconds
        if (updated.activeLogId > 0L) {
            repository.getLogById(updated.activeLogId)?.let { log ->
                repository.updateLog(log.copy(actualDurationSeconds = (elapsed / 1000L).toInt()))
            }
        }

        AlarmScheduler.cancelTimerComplete(context)
        startOrUpdateForegroundService(updated)
    }

    suspend fun resume() = mutex.withLock {
        val current = _timerState.value
        if (current.status != TimerStatus.PAUSED) return@withLock

        val now = System.currentTimeMillis()
        val remaining = current.remainingMillisAt(now)
        if (remaining <= 0L) {
            completeTimerLocked(current, autoCompleted = true)
            return@withLock
        }
        val targetEnd = now + remaining
        val updated = current.copy(
            status = TimerStatus.RUNNING,
            segmentStartMillis = now,
            targetEndMillis = targetEnd
        )
        repository.saveTimerState(updated)
        _timerState.value = updated
        AlarmScheduler.scheduleTimerComplete(context, targetEnd)
        startOrUpdateForegroundService(updated)
    }

    suspend fun reset() = mutex.withLock {
        val current = _timerState.value
        if (current.activeLogId > 0L && (current.status == TimerStatus.RUNNING || current.status == TimerStatus.PAUSED)) {
            val now = System.currentTimeMillis()
            val elapsedSec = (current.elapsedMillisAt(now) / 1000L).toInt()
            repository.getLogById(current.activeLogId)?.let { log ->
                if (elapsedSec < 30) {
                    // Discard accidental tiny tap
                    repository.database.studyLogDao().deleteById(log.id)
                } else {
                    repository.updateLog(
                        log.copy(
                            actualDurationSeconds = elapsedSec,
                            endedAtMillis = now
                        )
                    )
                }
            }
        }

        AlarmScheduler.cancelTimerComplete(context)
        stopForegroundService()
        repository.clearTimerState()
        _timerState.value = PersistedTimerState()
    }

    suspend fun completeNow(autoCompleted: Boolean = false) = mutex.withLock {
        val current = _timerState.value
        if (current.status == TimerStatus.IDLE || current.status == TimerStatus.COMPLETED) return@withLock
        completeTimerLocked(current, autoCompleted = autoCompleted)
    }

    suspend fun syncTick() = mutex.withLock {
        val current = _timerState.value
        if (current.status == TimerStatus.RUNNING) {
            val now = System.currentTimeMillis()
            if (now >= current.targetEndMillis && current.targetEndMillis > 0L) {
                completeTimerLocked(current, autoCompleted = true)
            }
        }
    }

    private suspend fun savePartialIfAnyLocked(current: PersistedTimerState, now: Long) {
        if (current.activeLogId <= 0L) return
        val elapsedSec = (current.elapsedMillisAt(now) / 1000L).toInt()
        repository.getLogById(current.activeLogId)?.let { log ->
            if (elapsedSec >= 30) {
                repository.updateLog(
                    log.copy(
                        actualDurationSeconds = elapsedSec,
                        endedAtMillis = now,
                        status = if (elapsedSec >= log.plannedDurationSeconds * 0.9) {
                            SessionStatus.COMPLETED
                        } else {
                            SessionStatus.IN_PROGRESS
                        }
                    )
                )
            } else {
                repository.database.studyLogDao().deleteById(log.id)
            }
        }
    }

    private suspend fun completeTimerLocked(current: PersistedTimerState, autoCompleted: Boolean) {
        val now = System.currentTimeMillis()
        val elapsedSec = if (autoCompleted) {
            current.plannedSeconds
        } else {
            (current.elapsedMillisAt(now) / 1000L).toInt().coerceAtLeast(1)
        }

        if (current.activeLogId > 0L) {
            repository.getLogById(current.activeLogId)?.let { log ->
                repository.updateLog(
                    log.copy(
                        actualDurationSeconds = elapsedSec,
                        endedAtMillis = now,
                        status = SessionStatus.COMPLETED
                    )
                )
            }
        } else {
            repository.insertLog(
                StudyLogEntity(
                    dateKey = current.dateKey.ifBlank { TimeUtils.dateKeyFromMillis(now) },
                    sessionId = if (current.sessionId > 0L) current.sessionId else null,
                    sessionTitle = current.sessionTitle,
                    subjectName = current.subjectName,
                    sessionType = current.sessionType,
                    plannedDurationSeconds = current.plannedSeconds,
                    actualDurationSeconds = elapsedSec,
                    startedAtMillis = current.startedAtMillis.takeIf { it > 0L } ?: (now - elapsedSec * 1000L),
                    endedAtMillis = now,
                    status = SessionStatus.COMPLETED,
                    isManual = !autoCompleted,
                    scheduledStartMinutes = current.scheduledStartMinutes,
                    scheduledEndMinutes = current.scheduledEndMinutes
                )
            )
        }

        val completedState = current.copy(
            status = TimerStatus.COMPLETED,
            accumulatedMillis = current.plannedMillis,
            segmentStartMillis = 0L,
            targetEndMillis = 0L
        )
        repository.saveTimerState(completedState)
        _timerState.value = completedState

        AlarmScheduler.cancelTimerComplete(context)
        stopForegroundService()

        // Send completion notification (deduplicated)
        val settings = repository.getSettings()
        if (settings.notificationsEnabled) {
            val shouldNotify = when (current.sessionType) {
                SessionType.STUDY -> settings.notifySessionEnd
                SessionType.SHORT_BREAK -> settings.notifyBreakEnd
                SessionType.LUNCH_NAP -> settings.notifyNapComplete
            }
            if (shouldNotify) {
                val dedupKey = "TIMER_DONE_${current.activeLogId}_${current.startedAtMillis}"
                if (repository.markNotificationFiredIfFirst(dedupKey)) {
                    val headline = when (current.sessionType) {
                        SessionType.STUDY -> "${current.sessionTitle} Complete!"
                        SessionType.SHORT_BREAK -> "Short Break Finished — Resume Duty!"
                        SessionType.LUNCH_NAP -> "Lunch + Nap Complete — Time to Rise!"
                    }
                    val actualMin = (elapsedSec / 60).coerceAtLeast(1)
                    NotificationHelper.postRichAlert(
                        context = context,
                        settings = settings,
                        notificationId = NotificationHelper.NOTIF_ID_TIMER_COMPLETE,
                        headline = headline,
                        bodyLines = listOf(
                            "Subject: ${current.subjectName}",
                            "Recorded Duration: $actualMin Minutes",
                            if (autoCompleted) "Auto-completed and logged to Analytics." else "Manually completed and logged to Analytics."
                        ),
                        isBreak = current.sessionType != SessionType.STUDY
                    )
                }
            }
        }
    }

    private fun startOrUpdateForegroundService(state: PersistedTimerState) {
        val intent = Intent(context, TimerForegroundService::class.java).apply {
            action = TimerForegroundService.ACTION_SYNC
        }
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private fun stopForegroundService() {
        runCatching {
            context.stopService(Intent(context, TimerForegroundService::class.java))
        }
        NotificationHelper.cancelTimerNotification(context)
    }
}
