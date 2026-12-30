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
import com.manjeetrajput.otamission.util.TimeUtils
import java.time.LocalDate
import java.time.ZoneId

enum class AlarmEventType {
    PRE_5_MIN,
    SESSION_START,
    SESSION_END,
    BREAK_UPCOMING,
    BREAK_END,
    NAP_COMPLETE,
    NEXT_SUBJECT,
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

        // Always schedule midnight rollover refresh so daily alarms & missed logs stay accurate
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

        // Schedule upcoming events for next 2 days (today + tomorrow)
        if (settings.notificationsEnabled) {
            for (dayOffset in 0..1) {
                val date = today.plusDays(dayOffset.toLong())
                val dateKey = TimeUtils.dateKeyFor(date)
                val daySessions = sessions
                    .filter { it.isEnabled && TimeUtils.isScheduledOn(it.daysMask, date.dayOfWeek) }
                    .sortedBy { it.startMinutes }

                daySessions.forEachIndexed { idx, session ->
                    val startMillis = TimeUtils.epochMillisFor(date, session.startMinutes, zone)
                    val endMillis = TimeUtils.epochMillisFor(date, session.endMinutes, zone)
                    val pre5Millis = startMillis - 5 * 60 * 1000L
                    val timeRange = TimeUtils.formatTimeRange(session.startMinutes, session.endMinutes)
                    val durationMin = session.durationMinutes

                    when (session.sessionType) {
                        SessionType.STUDY -> {
                            // 1. 5 min before study session
                            val pre5Req = reqCode(session.id, AlarmEventType.PRE_5_MIN, dayOffset)
                            if (settings.notifyBefore5Min && pre5Millis > now) {
                                scheduleSessionAlarm(
                                    context, pre5Req, pre5Millis, session,
                                    AlarmEventType.PRE_5_MIN, dateKey,
                                    "${session.title} starts in 5 Minutes",
                                    "Prepare your material for $timeRange ($durationMin Minutes).",
                                    timeRange, durationMin
                                )
                            } else {
                                cancelAlarm(context, pre5Req)
                            }

                            // 2. Study session start
                            val startReq = reqCode(session.id, AlarmEventType.SESSION_START, dayOffset)
                            if (settings.notifySessionStart && startMillis > now) {
                                scheduleSessionAlarm(
                                    context, startReq, startMillis, session,
                                    AlarmEventType.SESSION_START, dateKey,
                                    "${session.title} Starting Now!",
                                    "Allocated Duration: $durationMin Minutes\nTime: $timeRange",
                                    timeRange, durationMin
                                )
                            } else {
                                cancelAlarm(context, startReq)
                            }

                            // 3. Study session end
                            val endReq = reqCode(session.id, AlarmEventType.SESSION_END, dayOffset)
                            if (settings.notifySessionEnd && endMillis > now) {
                                scheduleSessionAlarm(
                                    context, endReq, endMillis, session,
                                    AlarmEventType.SESSION_END, dateKey,
                                    "${session.title} Complete!",
                                    "Completed block: $timeRange ($durationMin Minutes).",
                                    timeRange, durationMin
                                )
                            } else {
                                cancelAlarm(context, endReq)
                            }
                        }

                        SessionType.SHORT_BREAK -> {
                            // 4. Upcoming break (5 min before)
                            val preBreakReq = reqCode(session.id, AlarmEventType.BREAK_UPCOMING, dayOffset)
                            if (settings.notifyBreakUpcoming && pre5Millis > now) {
                                scheduleSessionAlarm(
                                    context, preBreakReq, pre5Millis, session,
                                    AlarmEventType.BREAK_UPCOMING, dateKey,
                                    "Short Break in 5 Minutes",
                                    "Wrap up current notes. Break: $timeRange ($durationMin Minutes).",
                                    timeRange, durationMin
                                )
                            } else {
                                cancelAlarm(context, preBreakReq)
                            }

                            // 5. Break end
                            val breakEndReq = reqCode(session.id, AlarmEventType.BREAK_END, dayOffset)
                            if (settings.notifyBreakEnd && endMillis > now) {
                                scheduleSessionAlarm(
                                    context, breakEndReq, endMillis, session,
                                    AlarmEventType.BREAK_END, dateKey,
                                    "Break Over — Back on Duty!",
                                    "Short break ($timeRange) has ended. Return to study desk.",
                                    timeRange, durationMin
                                )
                            } else {
                                cancelAlarm(context, breakEndReq)
                            }
                        }

                        SessionType.LUNCH_NAP -> {
                            // 4. Upcoming Lunch + Nap (5 min before)
                            val preNapReq = reqCode(session.id, AlarmEventType.BREAK_UPCOMING, dayOffset)
                            if (settings.notifyBreakUpcoming && pre5Millis > now) {
                                scheduleSessionAlarm(
                                    context, preNapReq, pre5Millis, session,
                                    AlarmEventType.BREAK_UPCOMING, dateKey,
                                    "Lunch + Nap in 5 Minutes",
                                    "Finish current section. Recovery: $timeRange ($durationMin Minutes).",
                                    timeRange, durationMin
                                )
                            } else {
                                cancelAlarm(context, preNapReq)
                            }

                            // 6. Nap completion notification
                            val napEndReq = reqCode(session.id, AlarmEventType.NAP_COMPLETE, dayOffset)
                            if (settings.notifyNapComplete && endMillis > now) {
                                scheduleSessionAlarm(
                                    context, napEndReq, endMillis, session,
                                    AlarmEventType.NAP_COMPLETE, dateKey,
                                    "Nap Complete — Time to Rise!",
                                    "Lunch + Nap ($timeRange) finished. Hydrate and attack next subject.",
                                    timeRange, durationMin
                                )
                            } else {
                                cancelAlarm(context, napEndReq)
                            }
                        }
                    }

                    // 7. Next subject reminder (fires 1 min after a break/nap/session ends if next is STUDY)
                    val nextStudy = daySessions.drop(idx + 1).firstOrNull { it.sessionType == SessionType.STUDY }
                    val nextReq = reqCode(session.id, AlarmEventType.NEXT_SUBJECT, dayOffset)
                    val nextTrigger = if (nextStudy != null) {
                        val nextStartMillis = TimeUtils.epochMillisFor(date, nextStudy.startMinutes, zone)
                        if (nextStartMillis - endMillis >= 2 * 60 * 1000L) {
                            endMillis + 10_000L
                        } else {
                            // Back-to-back: fire 2 minutes before next subject
                            nextStartMillis - 2 * 60 * 1000L
                        }
                    } else 0L

                    if (settings.notifyNextSubject && nextStudy != null && nextTrigger > now &&
                        session.sessionType != SessionType.STUDY
                    ) {
                        val nextRange = TimeUtils.formatTimeRange(nextStudy.startMinutes, nextStudy.endMinutes)
                        scheduleSessionAlarm(
                            context, nextReq, nextTrigger, nextStudy,
                            AlarmEventType.NEXT_SUBJECT, dateKey,
                            "Next Subject: ${nextStudy.title}",
                            "Upcoming at ${TimeUtils.formatMinutesOfDay(nextStudy.startMinutes)} • $nextRange (${nextStudy.durationMinutes} min)",
                            nextRange, nextStudy.durationMinutes
                        )
                    } else {
                        cancelAlarm(context, nextReq)
                    }
                }
            }
        }

        // Schedule custom reminders
        reminders.filter { it.isEnabled }.forEach { reminder ->
            scheduleCustomReminder(context, reminder, now, zone)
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

        val req = (500000 + (reminder.id % 400000).toInt())
        if (triggerMillis <= 0L) {
            cancelAlarm(context, req)
            return
        }

        val dateKey = TimeUtils.dateKeyFromMillis(triggerMillis, zone)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(NotificationHelper.EXTRA_EVENT_TYPE, AlarmEventType.CUSTOM_REMINDER.name)
            putExtra(NotificationHelper.EXTRA_REMINDER_ID, reminder.id)
            putExtra(NotificationHelper.EXTRA_DATE_KEY, dateKey)
            putExtra(NotificationHelper.EXTRA_TITLE, reminder.title)
            putExtra(NotificationHelper.EXTRA_MESSAGE, reminder.message.ifBlank { "Scheduled CDS OTA reminder" })
            putExtra(NotificationHelper.EXTRA_TIME_RANGE, TimeUtils.formatMinutesOfDay(reminder.timeMinutes))
        }
        val pi = PendingIntent.getBroadcast(
            context,
            req,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrInexact(context, triggerMillis, pi)
    }

    private fun scheduleSessionAlarm(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        session: TimetableSessionEntity,
        eventType: AlarmEventType,
        dateKey: String,
        title: String,
        message: String,
        timeRange: String,
        durationMin: Int
    ) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(NotificationHelper.EXTRA_EVENT_TYPE, eventType.name)
            putExtra(NotificationHelper.EXTRA_SESSION_ID, session.id)
            putExtra(NotificationHelper.EXTRA_DATE_KEY, dateKey)
            putExtra(NotificationHelper.EXTRA_TITLE, title)
            putExtra(NotificationHelper.EXTRA_MESSAGE, message)
            putExtra(NotificationHelper.EXTRA_TIME_RANGE, timeRange)
            putExtra(NotificationHelper.EXTRA_DURATION_MIN, durationMin)
            putExtra(NotificationHelper.EXTRA_SESSION_TYPE, session.sessionType.name)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrInexact(context, triggerAtMillis, pi)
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

    private fun reqCode(sessionId: Long, type: AlarmEventType, dayOffset: Int): Int {
        val safeId = ((sessionId % 9999) + 9999) % 9999
        return 10000 + (safeId.toInt() * 20) + (type.ordinal * 2) + dayOffset
    }
}
