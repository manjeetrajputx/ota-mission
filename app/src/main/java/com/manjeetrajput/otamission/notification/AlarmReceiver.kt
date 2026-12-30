package com.manjeetrajput.otamission.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.manjeetrajput.otamission.OtaMissionApp
import com.manjeetrajput.otamission.data.model.SessionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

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
                val planKey = intent.getStringExtra(NotificationHelper.EXTRA_PLAN_KEY) ?: ""
                val title = intent.getStringExtra(NotificationHelper.EXTRA_TITLE) ?: "CDS OTA Alert"
                val message = intent.getStringExtra(NotificationHelper.EXTRA_MESSAGE) ?: ""
                val subject = intent.getStringExtra(NotificationHelper.EXTRA_SUBJECT) ?: title
                val topic = intent.getStringExtra(NotificationHelper.EXTRA_TOPIC) ?: ""
                val taskTarget = intent.getStringExtra(NotificationHelper.EXTRA_TASK_TARGET) ?: ""
                val startTime = intent.getStringExtra(NotificationHelper.EXTRA_START_TIME) ?: ""
                val endTime = intent.getStringExtra(NotificationHelper.EXTRA_END_TIME) ?: ""
                val timeRange = intent.getStringExtra(NotificationHelper.EXTRA_TIME_RANGE) ?: ""
                val durationMin = intent.getIntExtra(NotificationHelper.EXTRA_DURATION_MIN, 0)
                val sessionType = runCatching {
                    SessionType.valueOf(intent.getStringExtra(NotificationHelper.EXTRA_SESSION_TYPE) ?: "")
                }.getOrDefault(SessionType.STUDY)

                if (eventType == AlarmEventType.MIDNIGHT_REFRESH) {
                    repo.recordMissedSessionsForToday(System.currentTimeMillis() - 5 * 60 * 1000L)
                    repo.recordPlannedSessionsForDate(LocalDate.now())
                    AlarmScheduler.rescheduleAll(context, repo)
                    return@launch
                }

                val settings = repo.getSettings()
                if (!settings.notificationsEnabled) return@launch

                val isAutonomousEvent = eventType != AlarmEventType.CUSTOM_REMINDER
                if (isAutonomousEvent && !settings.autoExecutionEnabled) return@launch

                val enabledForType = when (eventType) {
                    AlarmEventType.DAILY_ACTIVATION -> settings.notifyDailyActivation
                    AlarmEventType.PRE_5_MIN -> settings.notifyBefore5Min
                    AlarmEventType.SESSION_START -> settings.notifySessionStart
                    AlarmEventType.SESSION_END -> settings.notifySessionEnd
                    AlarmEventType.BREAK_UPCOMING -> settings.notifyBreakUpcoming
                    AlarmEventType.BREAK_END -> settings.notifyBreakEnd
                    AlarmEventType.NAP_COMPLETE -> settings.notifyNapComplete
                    AlarmEventType.NEXT_SUBJECT -> settings.notifyNextSubject
                    AlarmEventType.SUNDAY_MOCK_BRIEFING -> settings.sundayMockEnabled
                    AlarmEventType.CUSTOM_REMINDER -> true
                    AlarmEventType.MIDNIGHT_REFRESH -> false
                }
                if (!enabledForType) return@launch

                // Deduplicate strictly in Room so retries/reboots never send duplicate alerts
                val targetId = if (eventType == AlarmEventType.CUSTOM_REMINDER) reminderId else sessionId
                val dedupKey = "${dateKey}_${eventType.name}_${planKey}_${targetId}_${timeRange}"
                if (!repo.markNotificationFiredIfFirst(dedupKey)) return@launch

                val isBreak = eventType in setOf(
                    AlarmEventType.BREAK_UPCOMING,
                    AlarmEventType.BREAK_END,
                    AlarmEventType.NAP_COMPLETE
                ) || (eventType == AlarmEventType.SESSION_START && sessionType != SessionType.STUDY)

                // Build structured rich notification body required by Full Automatic Study Execution Mode
                val lines = buildList {
                    when (eventType) {
                        AlarmEventType.SESSION_START -> {
                            add("Subject: $subject")
                            if (startTime.isNotBlank() && endTime.isNotBlank()) {
                                add("Time: $startTime – $endTime")
                            } else if (timeRange.isNotBlank()) {
                                add("Time: $timeRange")
                            }
                            if (durationMin > 0) add("Allocated Duration: $durationMin Minutes")
                            if (topic.isNotBlank()) add("Today's Topic: $topic")
                            if (taskTarget.isNotBlank()) add("Target: $taskTarget")
                        }

                        AlarmEventType.PRE_5_MIN, AlarmEventType.BREAK_UPCOMING -> {
                            add("Subject: $subject • $timeRange ($durationMin min)")
                            if (topic.isNotBlank()) add("Topic: $topic")
                            if (taskTarget.isNotBlank()) add("Target: $taskTarget")
                        }

                        AlarmEventType.DAILY_ACTIVATION, AlarmEventType.SUNDAY_MOCK_BRIEFING -> {
                            if (message.isNotBlank()) add(message)
                            if (topic.isNotBlank()) add("Focus: $topic")
                            if (taskTarget.isNotBlank()) add(taskTarget)
                        }

                        AlarmEventType.SESSION_END, AlarmEventType.BREAK_END, AlarmEventType.NAP_COMPLETE -> {
                            if (message.isNotBlank()) add(message)
                            if (taskTarget.isNotBlank()) add("Next Target: $taskTarget")
                        }

                        else -> {
                            if (durationMin > 0) add("Duration: $durationMin Minutes")
                            if (timeRange.isNotBlank()) add("Time: $timeRange")
                            if (message.isNotBlank()) add(message)
                        }
                    }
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

                // Record notification delivery in Room audit table (strictly NOT creating fake study logs!)
                repo.recordNotificationDelivery(
                    dedupKey = dedupKey,
                    dateKey = dateKey,
                    eventType = eventType.name,
                    title = title,
                    assignedSubject = subject,
                    assignedTopic = topic,
                    taskTarget = taskTarget,
                    timeRange = timeRange
                )

                if (eventType == AlarmEventType.DAILY_ACTIVATION || eventType == AlarmEventType.SUNDAY_MOCK_BRIEFING) {
                    repo.recordPlannedSessionsForDate(LocalDate.now())
                }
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
