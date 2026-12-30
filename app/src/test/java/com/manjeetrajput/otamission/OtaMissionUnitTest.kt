package com.manjeetrajput.otamission

import com.manjeetrajput.otamission.data.db.DefaultSeedData
import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.TimerStatus
import com.manjeetrajput.otamission.data.prefs.PersistedTimerState
import com.manjeetrajput.otamission.util.AnalyticsCalculator
import com.manjeetrajput.otamission.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class OtaMissionUnitTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val defaultSessions = DefaultSeedData.defaultSessions(
        DefaultSeedData.defaultSubjects().mapIndexed { idx, s -> s.name to (idx + 1L) }.toMap()
    ).mapIndexed { idx, s -> s.copy(id = idx + 1L) }

    @Test
    fun defaultTimetable_matchesRequestedCdsOtaSchedule() {
        assertEquals(8, defaultSessions.size)
        assertEquals("English Grammar", defaultSessions[0].title)
        assertEquals(10 * 60 + 30, defaultSessions[0].startMinutes)
        assertEquals(11 * 60, defaultSessions[0].endMinutes)
        assertEquals("English Lecture", defaultSessions[1].title)
        assertEquals("Short Break", defaultSessions[2].title)
        assertEquals(SessionType.SHORT_BREAK, defaultSessions[2].sessionType)
        assertEquals("General Knowledge", defaultSessions[3].title)
        assertEquals("Lunch + Nap", defaultSessions[4].title)
        assertEquals(SessionType.LUNCH_NAP, defaultSessions[4].sessionType)
        assertEquals("GK + Current Affairs", defaultSessions[5].title)
        assertEquals("Short Break", defaultSessions[6].title)
        assertEquals("PYQ + Revision", defaultSessions[7].title)
        assertEquals(16 * 60, defaultSessions[7].endMinutes)
    }

    @Test
    fun activeAndNextSession_detectedCorrectlyFromDeviceTime() {
        val date = LocalDate.of(2026, 12, 30)
        val duringEnglishLecture = date.atTime(LocalTime.of(11, 25)).atZone(zone).toInstant().toEpochMilli()
        val active = TimeUtils.findActiveSession(defaultSessions, duringEnglishLecture, zone)
        assertNotNull(active)
        assertEquals("English Lecture", active!!.title)

        val remainingMs = TimeUtils.scheduledSessionRemainingMillis(active, duringEnglishLecture, zone)
        assertEquals(35 * 60 * 1000L, remainingMs)

        val next = TimeUtils.findNextSession(defaultSessions, duringEnglishLecture, zone)
        assertNotNull(next)
        assertEquals("Short Break", next!!.first.title)
        assertEquals("Today", next.second)

        val afterHours = date.atTime(LocalTime.of(20, 0)).atZone(zone).toInstant().toEpochMilli()
        assertNull(TimeUtils.findActiveSession(defaultSessions, afterHours, zone))
        val tomorrowFirst = TimeUtils.findNextSession(defaultSessions, afterHours, zone)
        assertNotNull(tomorrowFirst)
        assertEquals("English Grammar", tomorrowFirst!!.first.title)
        assertEquals("Tomorrow", tomorrowFirst.second)
    }

    @Test
    fun timestampTimerState_survivesPauseResumeAndRestart() {
        val start = 1_000_000L
        val running = PersistedTimerState(
            status = TimerStatus.RUNNING,
            sessionId = 2L,
            sessionTitle = "English Lecture",
            subjectName = "English Lecture",
            sessionType = SessionType.STUDY,
            plannedSeconds = 3600,
            startedAtMillis = start,
            segmentStartMillis = start,
            accumulatedMillis = 0L,
            targetEndMillis = start + 3_600_000L
        )
        // Simulate 10 minutes passing while app is killed
        val after10Min = start + 600_000L
        assertEquals(600_000L, running.elapsedMillisAt(after10Min))
        assertEquals(3_000_000L, running.remainingMillisAt(after10Min))
        assertEquals(600f / 3600f, running.progressAt(after10Min), 0.001f)

        // Pause at 10 min, wait 2 hours, verify elapsed does not jump
        val paused = running.copy(
            status = TimerStatus.PAUSED,
            accumulatedMillis = running.elapsedMillisAt(after10Min),
            segmentStartMillis = 0L,
            targetEndMillis = 0L
        )
        val after2Hours = after10Min + 7_200_000L
        assertEquals(600_000L, paused.elapsedMillisAt(after2Hours))
        assertEquals(3_000_000L, paused.remainingMillisAt(after2Hours))

        // Resume and pass remaining 50 minutes -> clamped at plannedMillis
        val resumed = paused.copy(
            status = TimerStatus.RUNNING,
            segmentStartMillis = after2Hours,
            targetEndMillis = after2Hours + 3_000_000L
        )
        assertEquals(3_600_000L, resumed.elapsedMillisAt(after2Hours + 4_000_000L))
        assertEquals(0L, resumed.remainingMillisAt(after2Hours + 4_000_000L))
    }

    @Test
    fun analyticsCalculator_computesDailyWeeklyMonthlyAndStreaks() {
        val today = LocalDate.of(2026, 12, 30)
        val logs = listOf(
            StudyLogEntity(
                dateKey = TimeUtils.dateKeyFor(today),
                sessionTitle = "English Grammar",
                subjectName = "English Grammar",
                sessionType = SessionType.STUDY,
                plannedDurationSeconds = 1800,
                actualDurationSeconds = 1800,
                startedAtMillis = 1000L,
                endedAtMillis = 1801000L,
                status = SessionStatus.COMPLETED
            ),
            StudyLogEntity(
                dateKey = TimeUtils.dateKeyFor(today),
                sessionTitle = "General Knowledge",
                subjectName = "General Knowledge",
                sessionType = SessionType.STUDY,
                plannedDurationSeconds = 3600,
                actualDurationSeconds = 0,
                startedAtMillis = 2000L,
                endedAtMillis = 3000L,
                status = SessionStatus.MISSED
            ),
            StudyLogEntity(
                dateKey = TimeUtils.dateKeyFor(today.minusDays(1)),
                sessionTitle = "PYQ + Revision",
                subjectName = "PYQ + Revision",
                sessionType = SessionType.STUDY,
                plannedDurationSeconds = 2700,
                actualDurationSeconds = 2700,
                startedAtMillis = 4000L,
                endedAtMillis = 2704000L,
                status = SessionStatus.COMPLETED
            ),
            StudyLogEntity(
                dateKey = TimeUtils.dateKeyFor(today.minusDays(2)),
                sessionTitle = "Current Affairs",
                subjectName = "Current Affairs",
                sessionType = SessionType.STUDY,
                plannedDurationSeconds = 3600,
                actualDurationSeconds = 3600,
                startedAtMillis = 5000L,
                endedAtMillis = 3605000L,
                status = SessionStatus.MANUAL_COMPLETED,
                isManual = true
            )
        )

        val daily = AnalyticsCalculator.computeDaily(today, defaultSessions, logs, 285)
        assertEquals(1800, daily.actualSeconds)
        assertEquals(1, daily.completedSessions)
        assertEquals(1, daily.missedSessions)
        assertEquals(5, daily.totalScheduledStudySessions)

        val weekly = AnalyticsCalculator.computeWeekly(today, defaultSessions, logs, 285)
        assertEquals(8100, weekly.totalActualSeconds)
        assertEquals(3, weekly.completedSessions)
        assertEquals(7, weekly.dailyPoints.size)

        val monthly = AnalyticsCalculator.computeMonthly(today, logs)
        assertEquals(3, monthly.currentStreakDays)
        assertEquals(3, monthly.bestStreakDays)
        assertEquals(3, monthly.activeStudyDays)
        assertTrue(monthly.subjectStats.isNotEmpty())
        assertEquals("Current Affairs", monthly.subjectStats.first().subjectName)
    }

    @Test
    fun timeFormatting_outputsExpectedStrings() {
        assertEquals("10:30 AM – 11:00 AM", TimeUtils.formatTimeRange(630, 660))
        assertEquals("05:00", TimeUtils.formatCountdown(300_000L))
        assertEquals("01:02:03", TimeUtils.formatCountdown((3600 + 120 + 3) * 1000L))
        assertEquals("4h 45m", TimeUtils.formatMinutesShort(285))
    }

    @Test
    fun dailyMissionPlanner_rotatesGkSubjectsAcrossWeek() {
        val monday = LocalDate.of(2026, 12, 28) // Monday
        val gkSlot = defaultSessions[3] // General Knowledge 12:15 – 1:15

        val monMission = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(monday, gkSlot, true)
        val tueMission = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(monday.plusDays(1), gkSlot, true)
        val wedMission = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(monday.plusDays(2), gkSlot, true)
        val thuMission = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(monday.plusDays(3), gkSlot, true)
        val friMission = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(monday.plusDays(4), gkSlot, true)
        val satMission = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(monday.plusDays(5), gkSlot, true)

        assertTrue(monMission.assignedSubject.contains("History"))
        assertEquals("Geography", tueMission.assignedSubject)
        assertEquals("Indian Polity", wedMission.assignedSubject)
        assertEquals("General Science", thuMission.assignedSubject)
        assertTrue(friMission.assignedSubject.contains("Modern"))
        assertTrue(satMission.assignedSubject.contains("Defence"))
        assertTrue(monMission.taskTarget.isNotBlank())
        assertTrue(wedMission.assignedTopic.isNotBlank())
    }

    @Test
    fun dailyMissionPlanner_assignsGrammarAndPyqTargetsAndSundayMocks() {
        val wed = LocalDate.of(2026, 12, 30)
        val grammarSlot = defaultSessions[0]
        val pyqSlot = defaultSessions[7]

        val grammar = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(wed, grammarSlot, true)
        assertEquals("English Grammar", grammar.assignedSubject)
        assertTrue(grammar.assignedTopic.isNotBlank())
        assertTrue(grammar.taskTarget.contains("Target:"))

        val pyq = com.manjeetrajput.otamission.util.DailyMissionPlanner.assignMissionFor(wed, pyqSlot, true)
        assertTrue(pyq.assignedSubject.contains("PYQ"))
        assertTrue(pyq.taskTarget.contains("Target:"))

        val sunday = LocalDate.of(2027, 1, 3)
        val mockSlots = com.manjeetrajput.otamission.util.DailyMissionPlanner.sundayMockSlots(sunday)
        assertEquals(4, mockSlots.size)
        assertTrue(mockSlots[0].title.contains("English Paper"))
        assertTrue(mockSlots[2].title.contains("GK Paper"))
        assertTrue(mockSlots[3].title.contains("Analysis"))
    }

    @Test
    fun firstActivationDate_startsOnNextCalendarDay() {
        val activation = "2026-12-31"
        assertEquals(false, com.manjeetrajput.otamission.util.DailyMissionPlanner.isAutomationActiveOn("2026-12-30", activation))
        assertEquals(true, com.manjeetrajput.otamission.util.DailyMissionPlanner.isAutomationActiveOn("2026-12-31", activation))
        assertEquals(true, com.manjeetrajput.otamission.util.DailyMissionPlanner.isAutomationActiveOn("2027-01-01", activation))
    }
}
