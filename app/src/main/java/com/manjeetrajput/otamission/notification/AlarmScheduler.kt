package com.manjeetrajput.otamission.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.prefs.UserSettings
import com.manjeetrajput.otamission.data.repo.OtaRepository
import com.manjeetrajput.otamission.util.AssignedMission
import com.manjeetrajput.otamission.util.DailyMissionPlanner
import com.manjeetrajput.otamission.util.TimeUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

enum class AlarmEventType {
    DAILY_ACTIVATION,
    PRE_5_MIN,
    SESSION_START,
    SESSION_END,
    BREAK_UPCOMING,
    BREAK_END,
    NAP_COMPLETE,
    NEXT_SUBJECT,
    SUNDAY_MOCK_BRIEFING,
    MIDNIGHT_REFRESH,
    CUSTOM_REMINDER
}

object AlarmScheduler {

    private const val REQ_CODE_TIMER_COMPLETE = 990001
    private const val REQ_CODE_MIDNIGHT = 990002

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    private fun scheduleExactOrInexact(
        context: Context,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        if (triggerAtMillis <= System.currentTimeMillis() + 500L) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun scheduleTimerComplete(context: Context, targetEndMillis: Long) {
        val intent = Intent(context, TimerCompleteReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_CODE_TIMER_COMPLETE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrInexact(context, targetEndMillis, pi)
    }

    fun cancelTimerComplete(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, TimerCompleteReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_CODE_TIMER_COMPLETE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    suspend fun rescheduleAll(context: Context, repository: OtaRepository) {
        val settings = repository.getSettings()
        val sessions = repository.getEnabledSessions()
        val reminders = repository.getEnabledReminders()
        val today = LocalDate.now()
        // Record planned sessions for today and tomorrow in Room (separate from actual study logs)
        if (settings.autoExecutionEnabled) {
            repository.recordPlannedSessionsForDate(today)
            repository.recordPlannedSessionsForDate(today.plusDays(1))
        }
        scheduleAll(context, settings, sessions, reminders)
    }

    fun scheduleAll(
        context: Context,
        settings: UserSettings,
        sessions: List<TimetableSessionEntity>,
        reminders: List<CustomReminderEntity>
    ) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        // Always schedule midnight rollover refresh so planned logs & next-day alarms roll over autonomously
        val midnightTomorrow = today.plusDays(1).atStartOfDay(zone).plusMinutes(1).toInstant().toEpochMilli()
        val midnightIntent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(NotificationHelper.EXTRA_EVENT_TYPE, AlarmEventType.MIDNIGHT_REFRESH.name)
            putExtra(NotificationHelper.EXTRA_DATE_KEY, TimeUtils.dateKeyFor(today.plusDays(1)))
        }
        val midnightPi = PendingIntent.getBroadcast(
            context,
            REQ_CODE_MIDNIGHT,
            midnightIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrInexact(context, midnightTomorrow, midnightPi)

        // If automation is disabled OR notifications disabled, cancel upcoming timetable alarms
        if (!settings.notificationsEnabled || !settings.autoExecutionEnabled) {
            cancelUpcomingTimetableAlarms(context, sessions)
            reminders.filter { it.isEnabled }.forEach { scheduleCustomReminder(context, it, now, zone) }
            return
        }

        // Schedule next 3 days (today, tomorrow, day after) so schedule stays armed even if app stays closed
        for (dayOffset in 0..2) {
            val date = today.plusDays(dayOffset.toLong())
            val dateKey = TimeUtils.dateKeyFor(date)

            // Respect initial setup rule: first activation starts on the next calendar day
            if (!DailyMissionPlanner.isAutomationActiveOn(dateKey, settings.firstActivationDateKey)) {
                continue
            }

            if (settings.sundayMockEnabled && date.dayOfWeek == DayOfWeek.SUNDAY) {
                scheduleSundayMockDay(context, settings, date, dateKey, dayOffset, now, zone)
            } else {
                scheduleRegularDay(context, settings, sessions, date, dateKey, dayOffset, now, zone)
            }
        }

        // Custom reminders stay active regardless of day
        reminders.filter { it.isEnabled }.forEach { reminder ->
            scheduleCustomReminder(context, reminder, now, zone)
        }
    }

    private fun scheduleRegularDay(
        context: Context,
        settings: UserSettings,
        sessions: List<TimetableSessionEntity>,
        date: LocalDate,
        dateKey: String,
        dayOffset: Int,
        now: Long,
        zone: ZoneId
    ) {
        val daySessions = sessions
            .filter { it.isEnabled && TimeUtils.isScheduledOn(it.daysMask, date.dayOfWeek) }
            .sortedBy { it.startMinutes }

        if (daySessions.isEmpty()) return

        val missions = daySessions.map {
            DailyMissionPlanner.assignMissionFor(date, it, settings.autoRotateTopicsEnabled)
        }

        // 1. Automatic Daily Timetable Activation alert at first session start (default 10:30 AM)
        val firstMission = missions.first()
        val activationMillis = TimeUtils.epochMillisFor(date, firstMission.startMinutes, zone)
        val activationReq = dailyReqCode(AlarmEventType.DAILY_ACTIVATION, dayOffset)
        if (settings.notifyDailyActivation && activationMillis > now) {
            val gkToday = DailyMissionPlanner.gkSubjectForDay(date.dayOfWeek)
            val studyCount = missions.count { it.sessionType == SessionType.STUDY }
            val grammarMission = missions.firstOrNull { it.assignedSubject.contains("Grammar", ignoreCase = true) }
            scheduleAlarm(
                context = context,
                requestCode = activationReq,
                triggerAtMillis = activationMillis,
                eventType = AlarmEventType.DAILY_ACTIVATION,
                dateKey = dateKey,
                sessionId = -1L,
                planKey = "DAILY_ACTIVATION",
                title = "Daily CDS OTA Timetable Activated",
                message = "Autonomous schedule live ($studyCount study blocks). Today's GK: $gkToday" +
                    (grammarMission?.let { " • English: ${it.assignedTopic}" } ?: ""),
                subject = gkToday,
                topic = grammarMission?.assignedTopic ?: firstMission.assignedTopic,
                taskTarget = "Full timetable runs automatically from ${TimeUtils.formatMinutesOfDay(firstMission.startMinutes)}. Stay disciplined!",
                startMinutes = firstMission.startMinutes,
                endMinutes = missions.last().endMinutes,
                durationMin = missions.sumOf { it.durationMinutes },
                sessionType = SessionType.STUDY,
                isSundayMock = false
            )
        } else {
            cancelAlarm(context, activationReq)
        }

        // 2. Per-session notifications with full rotated subject, topic, target, and next-session announcement
        missions.forEachIndexed { idx, mission ->
            val startMillis = TimeUtils.epochMillisFor(date, mission.startMinutes, zone)
            val endMillis = TimeUtils.epochMillisFor(date, mission.endMinutes, zone)
            val pre5Millis = startMillis - 5 * 60 * 1000L
            val nextMission = missions.getOrNull(idx + 1)

            // 5-minute warning before EVERY session (study, break, lunch+nap)
            val preEvent = if (mission.sessionType == SessionType.STUDY) AlarmEventType.PRE_5_MIN else AlarmEventType.BREAK_UPCOMING
            val preReq = sessionReqCode(mission.sessionId, preEvent, dayOffset)
            val preEnabled = if (mission.sessionType == SessionType.STUDY) settings.notifyBefore5Min else settings.notifyBreakUpcoming
            if (preEnabled && pre5Millis > now) {
                scheduleAlarm(
                    context = context,
                    requestCode = preReq,
                    triggerAtMillis = pre5Millis,
                    eventType = preEvent,
                    dateKey = dateKey,
                    sessionId = mission.sessionId,
                    planKey = "S_${mission.sessionId}_PRE5",
                    title = "${mission.displayTitle} in 5 Minutes",
                    message = "Get ready for ${mission.assignedSubject}. Topic: ${mission.assignedTopic}",
                    subject = mission.assignedSubject,
                    topic = mission.assignedTopic,
                    taskTarget = mission.taskTarget,
                    startMinutes = mission.startMinutes,
                    endMinutes = mission.endMinutes,
                    durationMin = mission.durationMinutes,
                    sessionType = mission.sessionType,
                    isSundayMock = false
                )
            } else {
                cancelAlarm(context, preReq)
            }

            // Exact session start notification (rich details required by rules)
            if (mission.sessionType == SessionType.STUDY) {
                val startReq = sessionReqCode(mission.sessionId, AlarmEventType.SESSION_START, dayOffset)
                if (settings.notifySessionStart && startMillis > now) {
                    scheduleAlarm(
                        context = context,
                        requestCode = startReq,
                        triggerAtMillis = startMillis + 1500L, // slight offset after daily activation banner
                        eventType = AlarmEventType.SESSION_START,
                        dateKey = dateKey,
                        sessionId = mission.sessionId,
                        planKey = "S_${mission.sessionId}_START",
                        title = "${mission.assignedSubject} Starting Now!",
                        message = "Topic: ${mission.assignedTopic}",
                        subject = mission.assignedSubject,
                        topic = mission.assignedTopic,
                        taskTarget = mission.taskTarget,
                        startMinutes = mission.startMinutes,
                        endMinutes = mission.endMinutes,
                        durationMin = mission.durationMinutes,
                        sessionType = mission.sessionType,
                        isSundayMock = false
                    )
                } else {
                    cancelAlarm(context, startReq)
                }
            }

            // Exact session completion notification + NEXT SESSION announcement
            val endEvent = when (mission.sessionType) {
                SessionType.STUDY -> AlarmEventType.SESSION_END
                SessionType.SHORT_BREAK -> AlarmEventType.BREAK_END
                SessionType.LUNCH_NAP -> AlarmEventType.NAP_COMPLETE
            }
            val endEnabled = when (mission.sessionType) {
                SessionType.STUDY -> settings.notifySessionEnd
                SessionType.SHORT_BREAK -> settings.notifyBreakEnd
                SessionType.LUNCH_NAP -> settings.notifyNapComplete
            }
            val endReq = sessionReqCode(mission.sessionId, endEvent, dayOffset)
            if (endEnabled && endMillis > now) {
                val nextLine = if (nextMission != null && settings.notifyNextSubject) {
                    "Next: ${nextMission.assignedSubject} at ${TimeUtils.formatMinutesOfDay(nextMission.startMinutes)} — ${nextMission.assignedTopic}"
                } else if (nextMission == null) {
                    "All scheduled sessions complete for today! Log your progress in Analytics."
                } else {
                    "Scheduled block finished."
                }
                val endTitle = when (mission.sessionType) {
                    SessionType.STUDY -> "${mission.assignedSubject} Complete!"
                    SessionType.SHORT_BREAK -> "Short Break Over — Back on Duty!"
                    SessionType.LUNCH_NAP -> "Nap Complete — Time to Rise!"
                }
                scheduleAlarm(
                    context = context,
                    requestCode = endReq,
                    triggerAtMillis = endMillis,
                    eventType = endEvent,
                    dateKey = dateKey,
                    sessionId = nextMission?.sessionId ?: mission.sessionId,
                    planKey = "S_${mission.sessionId}_END",
                    title = endTitle,
                    message = nextLine,
                    subject = nextMission?.assignedSubject ?: mission.assignedSubject,
                    topic = nextMission?.assignedTopic ?: "Daily Schedule Complete",
                    taskTarget = nextMission?.taskTarget ?: "Review your completed hours in the Analytics tab.",
                    startMinutes = nextMission?.startMinutes ?: mission.startMinutes,
                    endMinutes = nextMission?.endMinutes ?: mission.endMinutes,
                    durationMin = mission.durationMinutes,
                    sessionType = mission.sessionType,
                    isSundayMock = false
                )
            } else {
                cancelAlarm(context, endReq)
            }
        }
    }

    private fun scheduleSundayMockDay(
        context: Context,
        settings: UserSettings,
        date: LocalDate,
        dateKey: String,
        dayOffset: Int,
        now: Long,
        zone: ZoneId
    ) {
        val slots = DailyMissionPlanner.sundayMockSlots(date)
        // Morning briefing at 10:00 AM
        val briefMillis = TimeUtils.epochMillisFor(date, 10 * 60, zone)
        val briefReq = dailyReqCode(AlarmEventType.SUNDAY_MOCK_BRIEFING, dayOffset)
        if (briefMillis > now) {
            scheduleAlarm(
                context = context,
                requestCode = briefReq,
                triggerAtMillis = briefMillis,
                eventType = AlarmEventType.SUNDAY_MOCK_BRIEFING,
                dateKey = dateKey,
                sessionId = -1L,
                planKey = "SUNDAY_BRIEFING",
                title = "Sunday CDS OTA Mock Test Day!",
                message = "English Paper (10:30 AM) + GK Paper (1:30 PM) + Analysis (3:30 PM).",
                subject = "CDS OTA Full Mock Test",
                topic = "Exam Simulation — OMR & Negative Marking Discipline",
                taskTarget = "Keep pen, OMR sheet, water & quiet desk ready by 10:25 AM.",
                startMinutes = 10 * 60 + 30,
                endMinutes = 16 * 60 + 30,
                durationMin = 300,
                sessionType = SessionType.STUDY,
                isSundayMock = true
            )
        }

        slots.forEachIndexed { idx, slot ->
            val startMillis = TimeUtils.epochMillisFor(date, slot.startMinutes, zone)
            val endMillis = TimeUtils.epochMillisFor(date, slot.endMinutes, zone)
            val pre5Millis = startMillis - 5 * 60 * 1000L
            val nextSlot = slots.getOrNull(idx + 1)

            // 5-min warning
            val preReq = 800000 + dayOffset * 40 + idx * 4 + 1
            if (settings.notifyBefore5Min && pre5Millis > now) {
                scheduleAlarm(
                    context = context,
                    requestCode = preReq,
                    triggerAtMillis = pre5Millis,
                    eventType = AlarmEventType.PRE_5_MIN,
                    dateKey = dateKey,
                    sessionId = -1L,
                    planKey = "${slot.mockCode}_PRE5",
                    title = "${slot.title} in 5 Minutes",
                    message = "Topic: ${slot.topic}",
                    subject = slot.subject,
                    topic = slot.topic,
                    taskTarget = slot.taskTarget,
                    startMinutes = slot.startMinutes,
                    endMinutes = slot.endMinutes,
                    durationMin = slot.endMinutes - slot.startMinutes,
                    sessionType = slot.sessionType,
                    isSundayMock = true
                )
            }

            // Start
            val startReq = 800000 + dayOffset * 40 + idx * 4 + 2
            if (settings.notifySessionStart && startMillis > now) {
                scheduleAlarm(
                    context = context,
                    requestCode = startReq,
                    triggerAtMillis = startMillis,
                    eventType = AlarmEventType.SESSION_START,
                    dateKey = dateKey,
                    sessionId = -1L,
                    planKey = "${slot.mockCode}_START",
                    title = "${slot.title} Starting Now!",
                    message = "Topic: ${slot.topic}",
                    subject = slot.subject,
                    topic = slot.topic,
                    taskTarget = slot.taskTarget,
                    startMinutes = slot.startMinutes,
                    endMinutes = slot.endMinutes,
                    durationMin = slot.endMinutes - slot.startMinutes,
                    sessionType = slot.sessionType,
                    isSundayMock = true
                )
            }

            // End + announce next slot
            val endReq = 800000 + dayOffset * 40 + idx * 4 + 3
            if (settings.notifySessionEnd && endMillis > now) {
                val nextMsg = if (nextSlot != null) {
                    "Next: ${nextSlot.title} at ${TimeUtils.formatMinutesOfDay(nextSlot.startMinutes)}"
                } else {
                    "Sunday Mock Day complete! Save your score & weak topics for Monday's rotation."
                }
                scheduleAlarm(
                    context = context,
                    requestCode = endReq,
                    triggerAtMillis = endMillis,
                    eventType = if (slot.sessionType == SessionType.STUDY) AlarmEventType.SESSION_END else AlarmEventType.NAP_COMPLETE,
                    dateKey = dateKey,
                    sessionId = -1L,
                    planKey = "${slot.mockCode}_END",
                    title = "${slot.title} Complete!",
                    message = nextMsg,
                    subject = nextSlot?.subject ?: slot.subject,
                    topic = nextSlot?.topic ?: "Mock Test Finished",
                    taskTarget = nextSlot?.taskTarget ?: "Record mistakes for weekly revision.",
                    startMinutes = nextSlot?.startMinutes ?: slot.startMinutes,
                    endMinutes = nextSlot?.endMinutes ?: slot.endMinutes,
                    durationMin = slot.endMinutes - slot.startMinutes,
                    sessionType = slot.sessionType,
                    isSundayMock = true
                )
            }
        }
    }

    private fun scheduleCustomReminder(
        context: Context,
        reminder: CustomReminderEntity,
        now: Long,
        zone: ZoneId
    ) {
        val triggerMillis = if (reminder.isRepeating) {
            val today = LocalDate.now(zone)
            var found = 0L
            for (offset in 0..7) {
                val d = today.plusDays(offset.toLong())
                if (TimeUtils.isScheduledOn(reminder.daysMask, d.dayOfWeek)) {
                    val candidate = TimeUtils.epochMillisFor(d, reminder.timeMinutes, zone)
                    if (candidate > now + 1000L) {
                        found = candidate
                        break
                    }
                }
            }
            found
        } else {
            if (reminder.triggerTimeMillis > now + 1000L) reminder.triggerTimeMillis else 0L
        }

        val req = (500000 + (reminder.id % 250000).toInt())
        if (triggerMillis <= 0L) {
            cancelAlarm(context, req)
            return
        }

        val dateKey = TimeUtils.dateKeyFromMillis(triggerMillis, zone)
        scheduleAlarm(
            context = context,
            requestCode = req,
            triggerAtMillis = triggerMillis,
            eventType = AlarmEventType.CUSTOM_REMINDER,
            dateKey = dateKey,
            sessionId = -1L,
            planKey = "REM_${reminder.id}",
            title = reminder.title,
            message = reminder.message.ifBlank { "Scheduled CDS OTA reminder" },
            subject = "Custom Reminder",
            topic = reminder.title,
            taskTarget = reminder.message.ifBlank { "Complete your scheduled custom task." },
            startMinutes = reminder.timeMinutes,
            endMinutes = reminder.timeMinutes,
            durationMin = 0,
            sessionType = SessionType.STUDY,
            isSundayMock = false,
            reminderId = reminder.id
        )
    }

    private fun scheduleAlarm(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        eventType: AlarmEventType,
        dateKey: String,
        sessionId: Long,
        planKey: String,
        title: String,
        message: String,
        subject: String,
        topic: String,
        taskTarget: String,
        startMinutes: Int,
        endMinutes: Int,
        durationMin: Int,
        sessionType: SessionType,
        isSundayMock: Boolean,
        reminderId: Long = -1L
    ) {
        val timeRange = if (durationMin > 0) {
            TimeUtils.formatTimeRange(startMinutes, endMinutes)
        } else {
            TimeUtils.formatMinutesOfDay(startMinutes)
        }
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(NotificationHelper.EXTRA_EVENT_TYPE, eventType.name)
            putExtra(NotificationHelper.EXTRA_SESSION_ID, sessionId)
            putExtra(NotificationHelper.EXTRA_REMINDER_ID, reminderId)
            putExtra(NotificationHelper.EXTRA_DATE_KEY, dateKey)
            putExtra(NotificationHelper.EXTRA_PLAN_KEY, planKey)
            putExtra(NotificationHelper.EXTRA_TITLE, title)
            putExtra(NotificationHelper.EXTRA_MESSAGE, message)
            putExtra(NotificationHelper.EXTRA_SUBJECT, subject)
            putExtra(NotificationHelper.EXTRA_TOPIC, topic)
            putExtra(NotificationHelper.EXTRA_TASK_TARGET, taskTarget)
            putExtra(NotificationHelper.EXTRA_START_TIME, TimeUtils.formatMinutesOfDay(startMinutes))
            putExtra(NotificationHelper.EXTRA_END_TIME, TimeUtils.formatMinutesOfDay(endMinutes))
            putExtra(NotificationHelper.EXTRA_TIME_RANGE, timeRange)
            putExtra(NotificationHelper.EXTRA_DURATION_MIN, durationMin)
            putExtra(NotificationHelper.EXTRA_SESSION_TYPE, sessionType.name)
            putExtra(NotificationHelper.EXTRA_IS_SUNDAY_MOCK, isSundayMock)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrInexact(context, triggerAtMillis, pi)
    }

    private fun cancelUpcomingTimetableAlarms(context: Context, sessions: List<TimetableSessionEntity>) {
        for (dayOffset in 0..2) {
            cancelAlarm(context, dailyReqCode(AlarmEventType.DAILY_ACTIVATION, dayOffset))
            cancelAlarm(context, dailyReqCode(AlarmEventType.SUNDAY_MOCK_BRIEFING, dayOffset))
            sessions.forEach { s ->
                AlarmEventType.entries.forEach { ev ->
                    cancelAlarm(context, sessionReqCode(s.id, ev, dayOffset))
                }
            }
            for (idx in 0..5) {
                for (k in 1..3) cancelAlarm(context, 800000 + dayOffset * 40 + idx * 4 + k)
            }
        }
    }

    private fun cancelAlarm(context: Context, requestCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    private fun dailyReqCode(type: AlarmEventType, dayOffset: Int): Int =
        750000 + type.ordinal * 10 + dayOffset

    private fun sessionReqCode(sessionId: Long, type: AlarmEventType, dayOffset: Int): Int {
        val safeId = ((sessionId % 9999) + 9999) % 9999
        return 10000 + (safeId.toInt() * 40) + (type.ordinal * 3) + dayOffset
    }
}
