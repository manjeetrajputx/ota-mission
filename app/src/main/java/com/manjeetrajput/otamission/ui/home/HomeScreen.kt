package com.manjeetrajput.otamission.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.TimerStatus
import com.manjeetrajput.otamission.ui.OtaViewModel
import com.manjeetrajput.otamission.ui.components.BrandHeaderBar
import com.manjeetrajput.otamission.ui.components.CountdownRing
import com.manjeetrajput.otamission.ui.components.MetricPillCard
import com.manjeetrajput.otamission.ui.components.SectionHeader
import com.manjeetrajput.otamission.ui.components.StatusBadge
import com.manjeetrajput.otamission.ui.components.TacticalCard
import com.manjeetrajput.otamission.ui.theme.OtaTheme
import com.manjeetrajput.otamission.util.AnalyticsCalculator
import com.manjeetrajput.otamission.util.AssignedMission
import com.manjeetrajput.otamission.util.DailyMissionPlanner
import com.manjeetrajput.otamission.util.MotivationProvider
import com.manjeetrajput.otamission.util.TimeUtils
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun HomeScreen(viewModel: OtaViewModel) {
    val c = OtaTheme.colors
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val dashboardLogs by viewModel.todayDashboardLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val todayDate = remember(nowMillis / 60_000L) {
        TimeUtils.parseDateKey(TimeUtils.dateKeyFromMillis(nowMillis))
    }
    val activeSlot = remember(sessions, nowMillis / 10_000L) {
        TimeUtils.findActiveSession(sessions, nowMillis)
    }
    val nextSlotPair = remember(sessions, nowMillis / 10_000L) {
        TimeUtils.findNextSession(sessions, nowMillis)
    }
    val todaySessions = remember(sessions, todayDate) {
        sessions.filter { it.isEnabled && TimeUtils.isScheduledOn(it.daysMask, todayDate.dayOfWeek) }
            .sortedBy { it.startMinutes }
    }
    val todayMissions = remember(todaySessions, todayDate, settings.autoRotateTopicsEnabled) {
        todaySessions.map { DailyMissionPlanner.assignMissionFor(todayDate, it, settings.autoRotateTopicsEnabled) }
    }
    val activeMission = remember(todayMissions, activeSlot?.id) {
        activeSlot?.let { slot -> todayMissions.firstOrNull { it.sessionId == slot.id } }
    }
    val todayGkSubject = remember(todayDate, settings.sundayMockEnabled) {
        if (settings.sundayMockEnabled && todayDate.dayOfWeek == DayOfWeek.SUNDAY) {
            "CDS OTA Full Mock Test"
        } else {
            DailyMissionPlanner.gkSubjectForDay(todayDate.dayOfWeek)
        }
    }
    val todayKey = remember(todayDate) { TimeUtils.dateKeyFor(todayDate) }
    val isAutomationArmedForToday = remember(settings.autoExecutionEnabled, settings.firstActivationDateKey, todayKey) {
        settings.autoExecutionEnabled &&
            DailyMissionPlanner.isAutomationActiveOn(todayKey, settings.firstActivationDateKey)
    }
    val dailyStats = remember(todayDate, sessions, dashboardLogs, settings.dailyGoalMinutes) {
        AnalyticsCalculator.computeDaily(todayDate, sessions, dashboardLogs, settings.dailyGoalMinutes)
    }
    val motivationalLine = remember(todayDate, activeSlot?.id) {
        MotivationProvider.messageForSlot(todayDate.dayOfYear, activeSlot?.sortOrder ?: 0)
    }

    // Status badge in header
    val (headerBadge, headerColor) = when {
        timerState.status == TimerStatus.RUNNING && timerState.sessionType == SessionType.STUDY -> "STUDYING" to c.primaryBright
        timerState.status == TimerStatus.RUNNING -> "RECOVERY" to c.secondaryBrass
        timerState.status == TimerStatus.PAUSED -> "PAUSED" to c.amber
        isAutomationArmedForToday && activeSlot != null -> "AUTO LIVE" to c.primaryBright
        isAutomationArmedForToday -> "AUTO ON" to c.secondaryBrass
        activeSlot != null -> "SLOT NOW" to c.primaryBright
        else -> "MANUAL" to c.textMuted
    }

    // Determine what the central Smart Timer card displays
    val isTimerActive = timerState.status == TimerStatus.RUNNING || timerState.status == TimerStatus.PAUSED
    val liveElapsedMs = if (isTimerActive) timerState.elapsedMillisAt(nowMillis) else 0L
    val displayTitle = when {
        isTimerActive || timerState.status == TimerStatus.COMPLETED -> timerState.sessionTitle
        activeMission != null -> activeMission.assignedSubject
        activeSlot != null -> activeSlot.title
        nextSlotPair != null -> nextSlotPair.first.title
        else -> "No Active Session"
    }
    val displaySubject = when {
        isTimerActive || timerState.status == TimerStatus.COMPLETED -> timerState.subjectName
        activeMission != null -> activeMission.assignedTopic
        activeSlot != null -> activeSlot.subjectName
        nextSlotPair != null -> "Next: ${nextSlotPair.second} at ${TimeUtils.formatMinutesOfDay(nextSlotPair.first.startMinutes)}"
        else -> "Add sessions in Timetable"
    }
    val displayType = when {
        isTimerActive || timerState.status == TimerStatus.COMPLETED -> timerState.sessionType
        activeSlot != null -> activeSlot.sessionType
        nextSlotPair != null -> nextSlotPair.first.sessionType
        else -> SessionType.STUDY
    }
    val ringAccent by animateColorAsState(
        targetValue = when {
            timerState.status == TimerStatus.PAUSED -> c.amber
            timerState.status == TimerStatus.COMPLETED -> c.primaryBright
            displayType == SessionType.SHORT_BREAK -> c.secondaryBrass
            displayType == SessionType.LUNCH_NAP -> Color(0xFF6B8FA3)
            else -> c.primaryBright
        },
        label = "ringAccent"
    )

    val countdownMillis = when {
        isTimerActive -> timerState.remainingMillisAt(nowMillis)
        timerState.status == TimerStatus.COMPLETED -> 0L
        activeSlot != null -> TimeUtils.scheduledSessionRemainingMillis(activeSlot, nowMillis)
        nextSlotPair != null -> nextSlotPair.first.durationSeconds * 1000L
        else -> 0L
    }
    val ringProgress = when {
        isTimerActive -> timerState.progressAt(nowMillis)
        timerState.status == TimerStatus.COMPLETED -> 1f
        activeSlot != null -> {
            val total = (activeSlot.durationSeconds * 1000L).coerceAtLeast(1L)
            val rem = TimeUtils.scheduledSessionRemainingMillis(activeSlot, nowMillis)
            ((total - rem).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
        else -> 0f
    }
    val ringSubtitle = when (timerState.status) {
        TimerStatus.RUNNING -> if (displayType == SessionType.STUDY) "Remaining" else "Break Left"
        TimerStatus.PAUSED -> "Paused"
        TimerStatus.COMPLETED -> "Completed"
        TimerStatus.IDLE -> if (activeSlot != null) "Slot Remaining" else "Scheduled"
    }

    val statusBySessionId = remember(dashboardLogs) {
        dashboardLogs
            .filter { it.sessionId != null }
            .groupBy { it.sessionId!! }
            .mapValues { (_, logs) ->
                when {
                    logs.any { it.status == SessionStatus.COMPLETED || it.status == SessionStatus.MANUAL_COMPLETED } -> SessionStatus.COMPLETED
                    logs.any { it.status == SessionStatus.IN_PROGRESS } -> SessionStatus.IN_PROGRESS
                    logs.any { it.status == SessionStatus.MISSED } -> SessionStatus.MISSED
                    else -> null
                }
            }
    }

    // Total study time today includes live active study timer seconds without double-counting paused segments
    val activeLogRecordedSec = if (isTimerActive && timerState.activeLogId > 0L) {
        dashboardLogs.firstOrNull { it.id == timerState.activeLogId }?.actualDurationSeconds ?: 0
    } else 0
    val liveActiveStudySeconds = if (isTimerActive && timerState.sessionType == SessionType.STUDY) {
        (liveElapsedMs / 1000L).toInt()
    } else 0
    val displayedTodaySeconds = if (isTimerActive && timerState.sessionType == SessionType.STUDY) {
        (dailyStats.actualSeconds - activeLogRecordedSec).coerceAtLeast(0) + liveActiveStudySeconds
    } else {
        dailyStats.actualSeconds
    }
    val goalSeconds = (settings.dailyGoalMinutes * 60).coerceAtLeast(1)
    val goalProgress = (displayedTodaySeconds.toFloat() / goalSeconds.toFloat()).coerceIn(0f, 1f)
    val goalPct = (goalProgress * 100f).toInt().coerceIn(0, 100)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Brand Header
        item {
            BrandHeaderBar(badgeText = headerBadge, badgeColor = headerColor)
        }

        // Live Digital Clock + Date + Motivation
        item {
            TacticalCard(elevated = true, borderColor = c.secondaryBrass.copy(alpha = 0.25f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = TimeUtils.formatLiveClock(nowMillis),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = c.textPrimary
                        )
                        Text(
                            text = "${TimeUtils.formatDisplayDay(nowMillis)} • ${TimeUtils.formatDisplayDate(nowMillis)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                            color = c.secondaryBrass
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.primaryContainer,
                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "GOAL",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                color = c.textMuted
                            )
                            Text(
                                text = "$goalPct%",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = c.primaryBright
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceMuted.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.FormatQuote,
                        contentDescription = null,
                        tint = c.secondaryBrass,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = motivationalLine,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = c.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Autonomous Daily Execution Status Banner
        item {
            val autoColor = when {
                !settings.autoExecutionEnabled -> c.textMuted
                isAutomationArmedForToday -> c.primaryBright
                else -> c.secondaryBrass
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = autoColor.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, autoColor.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !settings.autoExecutionEnabled -> "AUTONOMOUS MODE DISABLED"
                                isAutomationArmedForToday -> "AUTONOMOUS SCHEDULE ACTIVE"
                                else -> "FIRST ACTIVATION: ${settings.firstActivationDateKey}"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, letterSpacing = 0.9.sp),
                            color = autoColor
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                !settings.autoExecutionEnabled -> "Enable in Settings for automatic daily timetable alerts."
                                isAutomationArmedForToday -> "Today's GK: $todayGkSubject • Auto alerts armed (10:30 AM)"
                                else -> "Starts automatically next calendar day at 10:30 AM • Today's GK: $todayGkSubject"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                            color = c.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (settings.autoExecutionEnabled && !isAutomationArmedForToday) {
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.setFirstActivationDate(todayDate) },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, c.secondaryBrass),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("START TODAY", style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp), color = c.secondaryBrass)
                        }
                    }
                }
            }
        }

        // Smart Timer / Scheduled Countdown Hero Card
        item {
            TacticalCard(borderColor = ringAccent.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTimerActive) {
                                "STUDY TIMER RUNNING (LOGGING ACTUAL TIME)"
                            } else if (activeSlot != null) {
                                "TIMETABLE COUNTDOWN (NOT RECORDING YET)"
                            } else {
                                "UPCOMING SCHEDULED SESSION"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                            color = if (isTimerActive) c.primaryBright else c.secondaryBrass
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (activeSlot != null && !isTimerActive) {
                                "$displaySubject • ${TimeUtils.formatTimeRange(activeSlot.startMinutes, activeSlot.endMinutes)}"
                            } else displaySubject,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                            color = c.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (activeMission != null && !isTimerActive) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = activeMission.taskTarget,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                                color = c.secondaryBrass,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    StatusBadge(
                        text = when (timerState.status) {
                            TimerStatus.RUNNING -> "Tracking"
                            TimerStatus.PAUSED -> "Paused"
                            TimerStatus.COMPLETED -> "Done"
                            TimerStatus.IDLE -> if (activeSlot != null) "Auto" else "Ready"
                        },
                        color = ringAccent
                    )
                }

                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CountdownRing(
                        progress = ringProgress,
                        timeText = TimeUtils.formatCountdown(countdownMillis),
                        subtitle = ringSubtitle,
                        accentColor = ringAccent
                    )
                }
                Spacer(Modifier.height(14.dp))

                // Timer Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (timerState.status) {
                        TimerStatus.IDLE, TimerStatus.COMPLETED -> {
                            val targetSession = activeSlot ?: nextSlotPair?.first
                            Button(
                                onClick = {
                                    if (targetSession != null) {
                                        viewModel.startSession(targetSession)
                                    } else {
                                        viewModel.startQuickTimer("Focused Study", "General Knowledge", SessionType.STUDY, 45)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.primary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (activeSlot != null) "START SESSION" else "START TIMER",
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }

                        TimerStatus.RUNNING -> {
                            Button(
                                onClick = { viewModel.pauseTimer() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.amber,
                                    contentColor = Color(0xFF1B1200)
                                )
                            ) {
                                Icon(Icons.Filled.Pause, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("PAUSE", fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            }
                            OutlinedButton(
                                onClick = { viewModel.completeTimerNow() },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.primaryBright)
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = "Finish", tint = c.primaryBright)
                            }
                            OutlinedButton(
                                onClick = { viewModel.resetTimer() },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.border)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reset", tint = c.textSecondary)
                            }
                        }

                        TimerStatus.PAUSED -> {
                            Button(
                                onClick = { viewModel.resumeTimer() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.primary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("RESUME", fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            }
                            OutlinedButton(
                                onClick = { viewModel.completeTimerNow() },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.primaryBright)
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = "Finish", tint = c.primaryBright)
                            }
                            OutlinedButton(
                                onClick = { viewModel.resetTimer() },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.border)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reset", tint = c.textSecondary)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                // Quick Break / Nap / Focus launchers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickTimerChip("15m Break", Icons.Filled.Coffee, c.secondaryBrass) {
                        viewModel.startQuickTimer("Short Break", "Short Break", SessionType.SHORT_BREAK, 15)
                    }
                    QuickTimerChip("45m Lunch + Nap", Icons.Filled.Bedtime, Color(0xFF7CA4BA)) {
                        viewModel.startQuickTimer("Lunch + Nap", "Lunch + Nap", SessionType.LUNCH_NAP, 45)
                    }
                    QuickTimerChip("30m Revision", Icons.Filled.Timer, c.primaryBright) {
                        viewModel.startQuickTimer("Quick Revision", "Revision", SessionType.STUDY, 30)
                    }
                }
            }
        }

        // Next Upcoming Session Banner
        if (nextSlotPair != null) {
            val (nextSession, dayLabel) = nextSlotPair
            item {
                TacticalCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.secondaryBrass.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = null,
                                    tint = c.secondaryBrass
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "NEXT UP • $dayLabel",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                    color = c.secondaryBrass
                                )
                                Text(
                                    text = nextSession.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${TimeUtils.formatTimeRange(nextSession.startMinutes, nextSession.endMinutes)} • ${nextSession.durationMinutes} min",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = c.textSecondary
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.startSession(nextSession) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, c.primaryBright.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("START", style = MaterialTheme.typography.labelMedium, color = c.primaryBright)
                        }
                    }
                }
            }
        }

        // Daily Metrics Summary Row
        item {
            SectionHeader("Today's Briefing")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPillCard(
                    label = "Study Time",
                    value = TimeUtils.formatHoursMinutes(displayedTodaySeconds),
                    sublabel = "of ${TimeUtils.formatMinutesShort(settings.dailyGoalMinutes)} goal",
                    accent = c.primaryBright,
                    modifier = Modifier.weight(1f)
                )
                MetricPillCard(
                    label = "Completion",
                    value = "${goalPct}%",
                    sublabel = "${dailyStats.completedSessions}/${dailyStats.totalScheduledStudySessions} sessions",
                    accent = c.secondaryBrass,
                    modifier = Modifier.weight(1f)
                )
                MetricPillCard(
                    label = "Missed",
                    value = "${dailyStats.missedSessions}",
                    sublabel = if (dailyStats.missedSessions == 0) "On target" else "Needs catch-up",
                    accent = if (dailyStats.missedSessions > 0) c.crimson else c.primaryBright,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { goalProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = c.primaryBright,
                trackColor = c.surfaceMuted
            )
        }

        // Today's Full Timetable Checklist
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Today's Order of Battle",
                trailing = {
                    Text(
                        text = "${todaySessions.size} slots",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textMuted
                    )
                }
            )
        }

        if (todaySessions.isEmpty()) {
            item {
                TacticalCard {
                    Text(
                        text = "No sessions scheduled for today. Open Timetable to configure your plan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                }
            }
        } else {
            items(todaySessions, key = { it.id }) { session ->
                val isCurrent = activeSlot?.id == session.id
                val status = statusBySessionId[session.id]
                TodaySlotRow(
                    session = session,
                    isCurrent = isCurrent,
                    status = status,
                    onStart = { viewModel.startSession(session) },
                    onComplete = { viewModel.markSessionCompleteManually(session) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickTimerChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val c = OtaTheme.colors
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = c.surfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp, letterSpacing = 0.4.sp),
                color = c.textPrimary
            )
        }
    }
}

@Composable
private fun TodaySlotRow(
    session: TimetableSessionEntity,
    isCurrent: Boolean,
    status: SessionStatus?,
    onStart: () -> Unit,
    onComplete: () -> Unit
) {
    val c = OtaTheme.colors
    val accent = when (session.sessionType) {
        SessionType.STUDY -> c.primaryBright
        SessionType.SHORT_BREAK -> c.secondaryBrass
        SessionType.LUNCH_NAP -> Color(0xFF7CA4BA)
    }
    val borderCol = when {
        isCurrent -> c.primaryBright
        status == SessionStatus.COMPLETED -> c.primary.copy(alpha = 0.4f)
        status == SessionStatus.MISSED -> c.crimson.copy(alpha = 0.4f)
        else -> c.border
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isCurrent) c.primaryContainer.copy(alpha = 0.55f) else c.surface,
        border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, borderCol)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Status icon
            IconButton(
                onClick = onComplete,
                enabled = status != SessionStatus.COMPLETED,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = when (status) {
                        SessionStatus.COMPLETED, SessionStatus.MANUAL_COMPLETED -> Icons.Filled.CheckCircle
                        SessionStatus.MISSED -> Icons.Outlined.Cancel
                        else -> Icons.Outlined.RadioButtonUnchecked
                    },
                    contentDescription = "Mark complete",
                    tint = when (status) {
                        SessionStatus.COMPLETED, SessionStatus.MANUAL_COMPLETED -> c.primaryBright
                        SessionStatus.MISSED -> c.crimson
                        else -> c.textMuted
                    },
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isCurrent) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(c.primaryBright)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${TimeUtils.formatTimeRange(session.startMinutes, session.endMinutes)} • ${session.durationMinutes} min",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = c.textSecondary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onStart)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Start",
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "GO",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = accent
                    )
                }
            }
        }
    }
}
