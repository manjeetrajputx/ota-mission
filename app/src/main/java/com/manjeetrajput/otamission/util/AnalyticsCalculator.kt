package com.manjeetrajput.otamission.util

import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DailyAnalytics(
    val dateKey: String,
    val plannedSeconds: Int,
    val actualSeconds: Int,
    val completedSessions: Int,
    val missedSessions: Int,
    val totalScheduledStudySessions: Int,
    val completionPercent: Int,
    val subjectStats: List<SubjectStat>,
    val logs: List<StudyLogEntity>
)

data class DayBarPoint(
    val dateKey: String,
    val dayLabel: String,
    val actualMinutes: Int,
    val plannedMinutes: Int,
    val completedCount: Int
)

data class SubjectStat(
    val subjectName: String,
    val actualSeconds: Int,
    val sessionsCompleted: Int,
    val sharePercent: Int
)

data class WeeklyAnalytics(
    val startDateKey: String,
    val endDateKey: String,
    val totalPlannedSeconds: Int,
    val totalActualSeconds: Int,
    val completedSessions: Int,
    val missedSessions: Int,
    val consistencyPercent: Int,
    val dailyPoints: List<DayBarPoint>,
    val subjectStats: List<SubjectStat>
)

data class MonthlyAnalytics(
    val monthLabel: String,
    val totalActualSeconds: Int,
    val completedSessions: Int,
    val missedSessions: Int,
    val activeStudyDays: Int,
    val totalDaysElapsed: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val subjectStats: List<SubjectStat>,
    val calendarActivity: Map<Int, Int> // dayOfMonth -> actualMinutes
)

object AnalyticsCalculator {

    private val MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

    private fun isCompleted(status: SessionStatus): Boolean =
        status == SessionStatus.COMPLETED || status == SessionStatus.MANUAL_COMPLETED

    fun computeDaily(
        date: LocalDate,
        sessions: List<TimetableSessionEntity>,
        logs: List<StudyLogEntity>,
        dailyGoalMinutes: Int
    ): DailyAnalytics {
        val dateKey = TimeUtils.dateKeyFor(date)
        val scheduledStudy = sessions.filter {
            it.isEnabled &&
                it.sessionType == SessionType.STUDY &&
                TimeUtils.isScheduledOn(it.daysMask, date.dayOfWeek)
        }
        val timetablePlannedSec = scheduledStudy.sumOf { it.durationSeconds }
        val goalSec = dailyGoalMinutes * 60
        val plannedSeconds = if (timetablePlannedSec > 0) timetablePlannedSec else goalSec

        val dayLogs = logs.filter { it.dateKey == dateKey }
        val studyLogs = dayLogs.filter { it.sessionType == SessionType.STUDY }
        val actualSeconds = studyLogs
            .filter { isCompleted(it.status) || it.status == SessionStatus.IN_PROGRESS }
            .sumOf { it.actualDurationSeconds }
        val completed = studyLogs.count { isCompleted(it.status) }
        val missed = studyLogs.count { it.status == SessionStatus.MISSED }
        val pct = if (plannedSeconds > 0) {
            ((actualSeconds.toFloat() / plannedSeconds.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else 0

        return DailyAnalytics(
            dateKey = dateKey,
            plannedSeconds = plannedSeconds,
            actualSeconds = actualSeconds,
            completedSessions = completed,
            missedSessions = missed,
            totalScheduledStudySessions = scheduledStudy.size,
            completionPercent = pct,
            subjectStats = computeSubjectStats(studyLogs),
            logs = dayLogs.sortedByDescending { it.startedAtMillis }
        )
    }

    fun computeWeekly(
        endDate: LocalDate,
        sessions: List<TimetableSessionEntity>,
        logs: List<StudyLogEntity>,
        dailyGoalMinutes: Int
    ): WeeklyAnalytics {
        val startDate = endDate.minusDays(6)
        val points = mutableListOf<DayBarPoint>()
        val weekLogs = mutableListOf<StudyLogEntity>()
        var totalPlanned = 0
        var totalActual = 0
        var totalCompleted = 0
        var totalMissed = 0
        var daysMetGoal = 0

        for (i in 0..6) {
            val d = startDate.plusDays(i.toLong())
            val key = TimeUtils.dateKeyFor(d)
            val dLogs = logs.filter { it.dateKey == key && it.sessionType == SessionType.STUDY }
            weekLogs.addAll(dLogs)
            val scheduledSec = sessions
                .filter {
                    it.isEnabled &&
                        it.sessionType == SessionType.STUDY &&
                        TimeUtils.isScheduledOn(it.daysMask, d.dayOfWeek)
                }
                .sumOf { it.durationSeconds }
                .takeIf { it > 0 } ?: (dailyGoalMinutes * 60)

            val actualSec = dLogs
                .filter { isCompleted(it.status) || it.status == SessionStatus.IN_PROGRESS }
                .sumOf { it.actualDurationSeconds }
            val completedCount = dLogs.count { isCompleted(it.status) }
            val missedCount = dLogs.count { it.status == SessionStatus.MISSED }

            totalPlanned += scheduledSec
            totalActual += actualSec
            totalCompleted += completedCount
            totalMissed += missedCount
            if (actualSec > 0 && actualSec >= (scheduledSec * 0.5f)) daysMetGoal++

            points.add(
                DayBarPoint(
                    dateKey = key,
                    dayLabel = d.dayOfWeek.name.take(3).lowercase(Locale.US)
                        .replaceFirstChar { it.uppercase(Locale.US) },
                    actualMinutes = actualSec / 60,
                    plannedMinutes = scheduledSec / 60,
                    completedCount = completedCount
                )
            )
        }

        val consistencyPct = ((daysMetGoal / 7f) * 100f).toInt().coerceIn(0, 100)
        return WeeklyAnalytics(
            startDateKey = TimeUtils.dateKeyFor(startDate),
            endDateKey = TimeUtils.dateKeyFor(endDate),
            totalPlannedSeconds = totalPlanned,
            totalActualSeconds = totalActual,
            completedSessions = totalCompleted,
            missedSessions = totalMissed,
            consistencyPercent = consistencyPct,
            dailyPoints = points,
            subjectStats = computeSubjectStats(weekLogs)
        )
    }

    fun computeMonthly(
        today: LocalDate,
        allLogs: List<StudyLogEntity>
    ): MonthlyAnalytics {
        val monthStart = today.withDayOfMonth(1)
        val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
        val startKey = TimeUtils.dateKeyFor(monthStart)
        val endKey = TimeUtils.dateKeyFor(monthEnd)

        val monthStudyLogs = allLogs.filter {
            it.sessionType == SessionType.STUDY && it.dateKey in startKey..endKey
        }
        val completed = monthStudyLogs.count { isCompleted(it.status) }
        val missed = monthStudyLogs.count { it.status == SessionStatus.MISSED }
        val totalActual = monthStudyLogs
            .filter { isCompleted(it.status) || it.status == SessionStatus.IN_PROGRESS }
            .sumOf { it.actualDurationSeconds }

        val byDay = mutableMapOf<Int, Int>()
        monthStudyLogs
            .filter { isCompleted(it.status) || it.status == SessionStatus.IN_PROGRESS }
            .forEach { log ->
                val d = TimeUtils.parseDateKey(log.dateKey)
                byDay[d.dayOfMonth] = (byDay[d.dayOfMonth] ?: 0) + (log.actualDurationSeconds / 60)
            }
        val activeDays = byDay.count { it.value > 0 }
        val (currentStreak, bestStreak) = computeStreaks(today, allLogs)

        return MonthlyAnalytics(
            monthLabel = today.format(MONTH_FMT),
            totalActualSeconds = totalActual,
            completedSessions = completed,
            missedSessions = missed,
            activeStudyDays = activeDays,
            totalDaysElapsed = today.dayOfMonth,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            subjectStats = computeSubjectStats(monthStudyLogs),
            calendarActivity = byDay
        )
    }

    fun computeSubjectStats(studyLogs: List<StudyLogEntity>): List<SubjectStat> {
        val completed = studyLogs.filter {
            it.sessionType == SessionType.STUDY &&
                (isCompleted(it.status) || it.status == SessionStatus.IN_PROGRESS)
        }
        if (completed.isEmpty()) return emptyList()
        val totalSec = completed.sumOf { it.actualDurationSeconds }.coerceAtLeast(1)
        return completed
            .groupBy { it.subjectName.ifBlank { it.sessionTitle } }
            .map { (subject, group) ->
                val sec = group.sumOf { it.actualDurationSeconds }
                SubjectStat(
                    subjectName = subject,
                    actualSeconds = sec,
                    sessionsCompleted = group.count { isCompleted(it.status) },
                    sharePercent = ((sec.toFloat() / totalSec.toFloat()) * 100f).toInt().coerceIn(0, 100)
                )
            }
            .sortedByDescending { it.actualSeconds }
    }

    fun computeStreaks(today: LocalDate, allLogs: List<StudyLogEntity>): Pair<Int, Int> {
        val activeDates = allLogs
            .filter {
                it.sessionType == SessionType.STUDY &&
                    (isCompleted(it.status) || (it.status == SessionStatus.IN_PROGRESS && it.actualDurationSeconds >= 60))
            }
            .map { TimeUtils.parseDateKey(it.dateKey) }
            .toSet()

        if (activeDates.isEmpty()) return 0 to 0

        // Current streak (allow today to not be started yet if yesterday was active)
        var current = 0
        var cursor = if (activeDates.contains(today)) today else today.minusDays(1)
        while (activeDates.contains(cursor)) {
            current++
            cursor = cursor.minusDays(1)
        }

        // Best streak
        val sorted = activeDates.sorted()
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1].plusDays(1)) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }
        return current to best
    }
}
