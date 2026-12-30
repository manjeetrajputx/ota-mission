package com.manjeetrajput.otamission.ui.analytics

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.ui.OtaViewModel
import com.manjeetrajput.otamission.ui.components.MetricPillCard
import com.manjeetrajput.otamission.ui.components.SectionHeader
import com.manjeetrajput.otamission.ui.components.StatusBadge
import com.manjeetrajput.otamission.ui.components.TacticalCard
import com.manjeetrajput.otamission.ui.theme.OtaTheme
import com.manjeetrajput.otamission.util.AnalyticsCalculator
import com.manjeetrajput.otamission.util.DayBarPoint
import com.manjeetrajput.otamission.util.SubjectStat
import com.manjeetrajput.otamission.util.TimeUtils
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class AnalyticsRange(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

@Composable
fun AnalyticsScreen(viewModel: OtaViewModel) {
    val c = OtaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val allLogs by viewModel.allLogs.collectAsStateWithLifecycle()
    val todayPlanned by viewModel.todayPlannedSessions.collectAsStateWithLifecycle()
    val recentDeliveries by viewModel.recentDeliveries.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()

    var selectedRange by remember { mutableStateOf(AnalyticsRange.DAILY) }
    val today = remember(nowMillis / 60_000L) { TimeUtils.parseDateKey(TimeUtils.dateKeyFromMillis(nowMillis)) }

    val daily = remember(today, sessions, allLogs, settings.dailyGoalMinutes) {
        AnalyticsCalculator.computeDaily(today, sessions, allLogs, settings.dailyGoalMinutes)
    }
    val weekly = remember(today, sessions, allLogs, settings.dailyGoalMinutes) {
        AnalyticsCalculator.computeWeekly(today, sessions, allLogs, settings.dailyGoalMinutes)
    }
    val monthly = remember(today, allLogs) {
        AnalyticsCalculator.computeMonthly(today, allLogs)
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bytes = viewModel.generatePdfBytes()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.onSuccess {
                    viewModel.notifyMessage("PDF study report saved!")
                }.onFailure {
                    viewModel.notifyMessage("Could not save PDF: ${it.localizedMessage}")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STUDY ANALYTICS",
                        style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.2.sp),
                        color = c.textPrimary
                    )
                    Text(
                        text = "Historical debrief • All logs stored locally",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = c.textMuted
                    )
                }
                Row {
                    IconButton(onClick = { savePdfLauncher.launch("OTA_MISSION_${today}.pdf") }) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Save PDF", tint = c.secondaryBrass)
                    }
                    IconButton(onClick = { viewModel.sharePdfReport() }) {
                        Icon(Icons.Filled.Share, contentDescription = "Share PDF", tint = c.primaryBright)
                    }
                }
            }
        }

        // Range Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surfaceElevated)
                    .border(1.dp, c.border, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnalyticsRange.entries.forEach { range ->
                    val active = range == selectedRange
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) c.primary else Color.Transparent)
                            .clickable { selectedRange = range }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = range.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                            color = if (active) Color.White else c.textSecondary
                        )
                    }
                }
            }
        }

        when (selectedRange) {
            AnalyticsRange.DAILY -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPillCard(
                            label = "Planned",
                            value = TimeUtils.formatHoursMinutes(daily.plannedSeconds),
                            sublabel = "${daily.totalScheduledStudySessions} study blocks",
                            accent = c.secondaryBrass,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillCard(
                            label = "Actual",
                            value = TimeUtils.formatHoursMinutes(daily.actualSeconds),
                            sublabel = "${daily.completionPercent}% achieved",
                            accent = c.primaryBright,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPillCard(
                            label = "Completed",
                            value = "${daily.completedSessions}",
                            sublabel = "Sessions logged",
                            accent = c.primaryBright,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillCard(
                            label = "Missed",
                            value = "${daily.missedSessions}",
                            sublabel = if (daily.missedSessions == 0) "Clean slate" else "Auto-tracked",
                            accent = if (daily.missedSessions > 0) c.crimson else c.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    SubjectBreakdownCard("Today's Subject Breakdown", daily.subjectStats)
                }
                item { SectionHeader("Today's Session Log (${daily.logs.size})") }
                if (daily.logs.isEmpty()) {
                    item {
                        TacticalCard {
                            Text(
                                text = "No actual study sessions recorded yet today. Scheduled alerts alone never add fake study hours — start the timer or mark complete when you study.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary
                            )
                        }
                    }
                } else {
                    items(daily.logs, key = { it.id }) { log ->
                        val statusColor = when (log.status) {
                            SessionStatus.COMPLETED, SessionStatus.MANUAL_COMPLETED -> c.primaryBright
                            SessionStatus.MISSED -> c.crimson
                            SessionStatus.IN_PROGRESS -> c.amber
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = c.surface,
                            border = BorderStroke(1.dp, c.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.sessionTitle, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = c.textPrimary)
                                    Text(
                                        text = "${log.subjectName} • Actual: ${TimeUtils.formatHoursMinutes(log.actualDurationSeconds)} / ${TimeUtils.formatHoursMinutes(log.plannedDurationSeconds)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                                        color = c.textSecondary
                                    )
                                }
                                StatusBadge(text = log.status.label, color = statusColor)
                            }
                        }
                    }
                }

                // Auto-Planned Schedule Records (strictly separate from actual study hours)
                item {
                    SectionHeader("Auto-Planned Schedule (${todayPlanned.size})")
                }
                if (todayPlanned.isEmpty()) {
                    item {
                        TacticalCard {
                            Text(
                                text = if (settings.autoExecutionEnabled && settings.firstActivationDateKey.isNotBlank() &&
                                    TimeUtils.dateKeyFor(today) < settings.firstActivationDateKey
                                ) {
                                    "First autonomous activation is scheduled for ${settings.firstActivationDateKey} at 10:30 AM."
                                } else {
                                    "No auto-planned sessions recorded for today yet."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary
                            )
                        }
                    }
                } else {
                    items(todayPlanned, key = { "p_${it.id}" }) { p ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = c.surfaceElevated,
                            border = BorderStroke(1.dp, c.border)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = p.assignedSubject,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = TimeUtils.formatTimeRange(p.startMinutes, p.endMinutes),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                                        color = c.secondaryBrass
                                    )
                                }
                                Text(
                                    text = "Topic: ${p.assignedTopic}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                                    color = c.textSecondary
                                )
                                Text(
                                    text = p.taskTarget,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    color = c.primaryBright
                                )
                            }
                        }
                    }
                }

                // Notification Delivery Audit Log
                item {
                    SectionHeader("Notification Delivery Log (${recentDeliveries.size})")
                }
                if (recentDeliveries.isEmpty()) {
                    item {
                        TacticalCard {
                            Text(
                                text = "Delivered session alerts will be recorded here automatically. Tap 'Send Test Notification' in Settings to preview.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textMuted
                            )
                        }
                    }
                } else {
                    items(recentDeliveries.take(15), key = { "d_${it.id}" }) { d ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = c.surface,
                            border = BorderStroke(1.dp, c.border)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = d.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp),
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = TimeUtils.formatLiveClock(d.deliveredAtMillis),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                        color = c.textMuted
                                    )
                                }
                                Text(
                                    text = "${d.eventType} • ${d.assignedSubject} • ${d.dateKey}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    color = c.secondaryBrass
                                )
                                if (d.assignedTopic.isNotBlank()) {
                                    Text(
                                        text = d.assignedTopic,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                        color = c.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnalyticsRange.WEEKLY -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPillCard(
                            label = "7-Day Study",
                            value = TimeUtils.formatHoursMinutes(weekly.totalActualSeconds),
                            sublabel = "of ${TimeUtils.formatHoursMinutes(weekly.totalPlannedSeconds)}",
                            accent = c.primaryBright,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillCard(
                            label = "Consistency",
                            value = "${weekly.consistencyPercent}%",
                            sublabel = "${weekly.completedSessions} completed",
                            accent = c.secondaryBrass,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    TacticalCard(elevated = true) {
                        SectionHeader("7-Day Progress Chart (Minutes)")
                        Spacer(Modifier.height(14.dp))
                        WeeklyBarChart(points = weekly.dailyPoints)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(color = c.primaryBright, label = "Actual")
                            LegendDot(color = c.surfaceMuted, label = "Planned")
                        }
                    }
                }
                item {
                    SubjectBreakdownCard("Weekly Subject Statistics", weekly.subjectStats)
                }
            }

            AnalyticsRange.MONTHLY -> {
                item {
                    TacticalCard(elevated = true, borderColor = c.secondaryBrass.copy(alpha = 0.35f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = monthly.monthLabel.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.secondaryBrass
                                )
                                Text(
                                    text = TimeUtils.formatHoursMinutes(monthly.totalActualSeconds),
                                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp),
                                    color = c.textPrimary
                                )
                                Text(
                                    text = "${monthly.completedSessions} completed • ${monthly.missedSessions} missed • ${monthly.activeStudyDays}/${monthly.totalDaysElapsed} active days",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = c.textSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = c.primaryContainer,
                                border = BorderStroke(1.dp, c.secondaryBrass.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = c.secondaryBrass)
                                    Text(
                                        text = "${monthly.currentStreakDays}d",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.textPrimary
                                    )
                                    Text(
                                        text = "Best ${monthly.bestStreakDays}d",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                        color = c.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    MonthlyCalendarHeatmap(
                        today = today,
                        activityByDay = monthly.calendarActivity
                    )
                }
                item {
                    SubjectBreakdownCard("Monthly Subject Performance", monthly.subjectStats)
                }
                item {
                    Button(
                        onClick = { savePdfLauncher.launch("OTA_MISSION_${today}.pdf") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White)
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("EXPORT MONTHLY REPORT (PDF)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun WeeklyBarChart(points: List<DayBarPoint>) {
    val c = OtaTheme.colors
    val maxMinutes = (points.maxOfOrNull { maxOf(it.actualMinutes, it.plannedMinutes) } ?: 60).coerceAtLeast(60)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = points.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barW = (slotWidth * 0.44f).coerceAtMost(34.dp.toPx())
                val chartH = size.height - 6.dp.toPx()

                // Horizontal reference grid lines
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = chartH * (1f - frac)
                    drawLine(
                        color = c.border.copy(alpha = 0.5f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                points.forEachIndexed { i, pt ->
                    val centerX = slotWidth * i + slotWidth / 2f
                    val plannedH = (pt.plannedMinutes.toFloat() / maxMinutes) * chartH
                    val actualH = (pt.actualMinutes.toFloat() / maxMinutes) * chartH

                    // Planned bar
                    drawRoundRect(
                        color = c.surfaceMuted,
                        topLeft = Offset(centerX - barW / 2f, chartH - plannedH),
                        size = Size(barW, plannedH.coerceAtLeast(2.dp.toPx())),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    // Actual bar
                    if (actualH > 0f) {
                        drawRoundRect(
                            color = c.primaryBright,
                            topLeft = Offset(centerX - barW * 0.36f, chartH - actualH),
                            size = Size(barW * 0.72f, actualH.coerceAtLeast(4.dp.toPx())),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${pt.actualMinutes}m",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp, fontFeatureSettings = "tnum"),
                        color = if (pt.actualMinutes > 0) c.primaryBright else c.textMuted
                    )
                    Text(
                        text = pt.dayLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = c.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val c = OtaTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp), color = c.textSecondary)
    }
}

@Composable
private fun MonthlyCalendarHeatmap(
    today: LocalDate,
    activityByDay: Map<Int, Int>
) {
    val c = OtaTheme.colors
    val daysInMonth = today.lengthOfMonth()
    val firstOffset = today.withDayOfMonth(1).dayOfWeek.value - 1 // Mon=0..Sun=6
    val totalCells = firstOffset + daysInMonth
    val rows = (totalCells + 6) / 7

    TacticalCard {
        SectionHeader("Monthly Study Consistency")
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(
                    text = it,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = c.textMuted
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        for (r in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (col in 0 until 7) {
                    val cellIdx = r * 7 + col
                    val dayNum = cellIdx - firstOffset + 1
                    if (dayNum in 1..daysInMonth) {
                        val mins = activityByDay[dayNum] ?: 0
                        val bg = when {
                            mins >= 240 -> c.primaryBright
                            mins >= 120 -> c.primary
                            mins >= 30 -> c.primary.copy(alpha = 0.5f)
                            mins > 0 -> c.primary.copy(alpha = 0.25f)
                            else -> c.surfaceElevated
                        }
                        val isToday = dayNum == today.dayOfMonth
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .border(
                                    width = if (isToday) 1.5.dp else 0.dp,
                                    color = if (isToday) c.secondaryBrass else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$dayNum",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                color = if (mins >= 120) Color(0xFF0E1409) else c.textSecondary
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectBreakdownCard(title: String, stats: List<SubjectStat>) {
    val c = OtaTheme.colors
    TacticalCard {
        SectionHeader(title)
        Spacer(Modifier.height(10.dp))
        if (stats.isEmpty()) {
            Text(
                text = "Complete study sessions to populate subject-wise statistics.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textMuted
            )
        } else {
            stats.forEachIndexed { idx, stat ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stat.subjectName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${TimeUtils.formatHoursMinutes(stat.actualSeconds)} • ${stat.sharePercent}%",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                            color = c.secondaryBrass
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (stat.sharePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (idx == 0) c.primaryBright else c.primary,
                        trackColor = c.surfaceMuted
                    )
                    if (idx < stats.lastIndex) Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}
