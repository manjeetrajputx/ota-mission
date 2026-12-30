package com.manjeetrajput.otamission.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.manjeetrajput.otamission.OtaMissionApp
import com.manjeetrajput.otamission.data.model.SessionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as OtaMissionApp
        val repo = app.repository

        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.ensureSeeded()
                val eventName = intent.getStringExtra(NotificationHelper.EXTRA_EVENT_TYPE) ?: return@launch
                val eventType = runCatching { AlarmEventType.valueOf(eventName) }.getOrNull() ?: return@launch
                val dateKey = intent.getStringExtra(NotificationHelper.EXTRA_DATE_KEY) ?: ""
                val sessionId = intent.getLongExtra(NotificationHelper.EXTRA_SESSION_ID, -1L)
                val reminderId = intent.getLongExtra(NotificationHelper.EXTRA_REMINDER_ID, -1L)
                val title = intent.getStringExtra(NotificationHelper.EXTRA_TITLE) ?: "CDS OTA Alert"
                val message = intent.getStringExtra(NotificationHelper.EXTRA_MESSAGE) ?: ""
                val timeRange = intent.getStringExtra(NotificationHelper.EXTRA_TIME_RANGE) ?: ""
                val durationMin = intent.getIntExtra(NotificationHelper.EXTRA_DURATION_MIN, 0)
                val sessionType = runCatching {
                    SessionType.valueOf(intent.getStringExtra(NotificationHelper.EXTRA_SESSION_TYPE) ?: "")
                }.getOrDefault(SessionType.STUDY)

                if (eventType == AlarmEventType.MIDNIGHT_REFRESH) {
                    repo.recordMissedSessionsForToday(System.currentTimeMillis() - 5 * 60 * 1000L)
                    AlarmScheduler.rescheduleAll(context, repo)
                    return@launch
                }

                val settings = repo.getSettings()
                if (!settings.notificationsEnabled) return@launch

                val enabledForType = when (eventType) {
                    AlarmEventType.PRE_5_MIN -> settings.notifyBefore5Min
                    AlarmEventType.SESSION_START -> settings.notifySessionStart
                    AlarmEventType.SESSION_END -> settings.notifySessionEnd
                    AlarmEventType.BREAK_UPCOMING -> settings.notifyBreakUpcoming
                    AlarmEventType.BREAK_END -> settings.notifyBreakEnd
                    AlarmEventType.NAP_COMPLETE -> settings.notifyNapComplete
                    AlarmEventType.NEXT_SUBJECT -> settings.notifyNextSubject
                    AlarmEventType.CUSTOM_REMINDER -> true
                    AlarmEventType.MIDNIGHT_REFRESH -> false
                }
                if (!enabledForType) return@launch

                // Deduplicate strictly in Room so retries/reboots never send duplicate alerts
                val targetId = if (eventType == AlarmEventType.CUSTOM_REMINDER) reminderId else sessionId
                val dedupKey = "${dateKey}_${eventType.name}_${targetId}_${timeRange}"
                if (!repo.markNotificationFiredIfFirst(dedupKey)) return@launch

                val isBreak = eventType in setOf(
                    AlarmEventType.BREAK_UPCOMING,
                    AlarmEventType.BREAK_END,
                    AlarmEventType.NAP_COMPLETE
                ) || sessionType != SessionType.STUDY

                val lines = buildList {
                    if (durationMin > 0) add("Allocated Duration: $durationMin Minutes")
                    if (timeRange.isNotBlank() && !message.contains(timeRange)) add("Time: $timeRange")
                    if (message.isNotBlank()) add(message)
                }

                val notifId = (dedupKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(2000)
                NotificationHelper.postRichAlert(
                    context = context,
                    settings = settings,
                    notificationId = notifId,
                    headline = title,
                    bodyLines = lines,
                    isBreak = isBreak,
                    isCustomReminder = eventType == AlarmEventType.CUSTOM_REMINDER,
                    startSessionId = if (eventType == AlarmEventType.SESSION_START || eventType == AlarmEventType.NEXT_SUBJECT) sessionId else -1L
                )

                // If a study session just ended, refresh missed check and reschedule chain
                if (eventType == AlarmEventType.SESSION_END) {
                    repo.recordMissedSessionsForToday()
                }
                if (eventType == AlarmEventType.CUSTOM_REMINDER && reminderId > 0L) {
                    repo.getAllReminders().firstOrNull { it.id == reminderId }?.let { rem ->
                        if (!rem.isRepeating) {
                            repo.updateReminder(rem.copy(isEnabled = false))
                        }
                    }
                }
                AlarmScheduler.rescheduleAll(context, repo)
            } finally {
                pending.finish()
            }
        }
    }
}
