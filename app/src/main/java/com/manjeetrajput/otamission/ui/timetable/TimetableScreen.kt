package com.manjeetrajput.otamission.ui.timetable

import android.app.TimePickerDialog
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import com.manjeetrajput.otamission.data.entity.SubjectEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.SubjectCategory
import com.manjeetrajput.otamission.ui.OtaViewModel
import com.manjeetrajput.otamission.ui.components.SectionHeader
import com.manjeetrajput.otamission.ui.components.StatusBadge
import com.manjeetrajput.otamission.ui.components.TacticalCard
import com.manjeetrajput.otamission.ui.components.parseColorHex
import com.manjeetrajput.otamission.ui.theme.OtaTheme
import com.manjeetrajput.otamission.util.TimeUtils
import java.time.DayOfWeek

private enum class TimetableTab(val label: String) {
    SCHEDULE("Schedule"),
    SUBJECTS("Subjects"),
    REMINDERS("Reminders")
}

@Composable
fun TimetableScreen(viewModel: OtaViewModel) {
    val c = OtaTheme.colors
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(TimetableTab.SCHEDULE) }
    var selectedDayFilter by remember { mutableStateOf<DayOfWeek?>(null) }

    var editingSession by remember { mutableStateOf<TimetableSessionEntity?>(null) }
    var showSessionDialog by remember { mutableStateOf(false) }
    var showSubjectDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val filteredSessions = remember(sessions, selectedDayFilter) {
        val day = selectedDayFilter
        if (day == null) sessions
        else sessions.filter { TimeUtils.isScheduledOn(it.daysMask, day) }
    }

    Scaffold(
        containerColor = c.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        TimetableTab.SCHEDULE -> {
                            editingSession = null
                            showSessionDialog = true
                        }
                        TimetableTab.SUBJECTS -> showSubjectDialog = true
                        TimetableTab.REMINDERS -> showReminderDialog = true
                    }
                },
                containerColor = c.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TIMETABLE & OPS",
                        style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.2.sp),
                        color = c.textPrimary
                    )
                    Text(
                        text = "Weekly schedule, subjects & custom reminders",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = c.textMuted
                    )
                }
                if (selectedTab == TimetableTab.SCHEDULE) {
                    IconButton(onClick = { showRestoreConfirm = true }) {
                        Icon(Icons.Filled.Restore, contentDescription = "Restore default timetable", tint = c.secondaryBrass)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // Sub-Tab Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surfaceElevated)
                    .border(1.dp, c.border, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TimetableTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) c.primary else Color.Transparent)
                            .clickable { selectedTab = tab }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                            color = if (active) Color.White else c.textSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                TimetableTab.SCHEDULE -> {
                    // Weekly Day Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DayFilterChip("ALL", selectedDayFilter == null) { selectedDayFilter = null }
                        DayOfWeek.entries.forEach { dow ->
                            val short = dow.name.take(3)
                            DayFilterChip(short, selectedDayFilter == dow) { selectedDayFilter = dow }
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        itemsIndexed(filteredSessions, key = { _, s -> s.id }) { index, session ->
                            SessionManageCard(
                                session = session,
                                canMoveUp = selectedDayFilter == null && index > 0,
                                canMoveDown = selectedDayFilter == null && index < filteredSessions.lastIndex,
                                onMoveUp = { viewModel.moveSession(session, -1) },
                                onMoveDown = { viewModel.moveSession(session, 1) },
                                onToggle = { viewModel.toggleSessionEnabled(session) },
                                onStart = { viewModel.startSession(session) },
                                onEdit = {
                                    editingSession = session
                                    showSessionDialog = true
                                },
                                onDelete = { viewModel.deleteSession(session) }
                            )
                        }
                        if (filteredSessions.isEmpty()) {
                            item {
                                TacticalCard {
                                    Text(
                                        text = "No timetable slots scheduled for this filter. Tap + to add one.",
                                        color = c.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                TimetableTab.SUBJECTS -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        item {
                            SectionHeader("CDS OTA Subject Roster (${subjects.size})")
                        }
                        itemsIndexed(subjects, key = { _, s -> s.id }) { _, subject ->
                            SubjectCard(
                                subject = subject,
                                onDelete = { viewModel.deleteSubject(subject) }
                            )
                        }
                    }
                }

                TimetableTab.REMINDERS -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        item {
                            SectionHeader("Custom Tactical Reminders (${reminders.size})")
                        }
                        if (reminders.isEmpty()) {
                            item {
                                TacticalCard {
                                    Text(
                                        text = "No custom reminders yet. Tap + to create daily mock test, vocabulary, or newspaper alerts.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.textSecondary
                                    )
                                }
                            }
                        }
                        itemsIndexed(reminders, key = { _, r -> r.id }) { _, reminder ->
                            ReminderCard(
                                reminder = reminder,
                                onToggle = { viewModel.toggleReminder(reminder) },
                                onDelete = { viewModel.deleteReminder(reminder) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSessionDialog) {
        SessionEditorDialog(
            initial = editingSession,
            subjects = subjects,
            onDismiss = { showSessionDialog = false },
            onSave = { session ->
                viewModel.saveSession(session)
                showSessionDialog = false
            }
        )
    }

    if (showSubjectDialog) {
        AddSubjectDialog(
            onDismiss = { showSubjectDialog = false },
            onAdd = { name, cat, color ->
                viewModel.addSubject(name, cat, color)
                showSubjectDialog = false
            }
        )
    }

    if (showReminderDialog) {
        AddReminderDialog(
            onDismiss = { showReminderDialog = false },
            onSave = { rem ->
                viewModel.saveReminder(rem)
                showReminderDialog = false
            }
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("Restore Default Timetable?") },
            text = { Text("This replaces the current schedule with the official default CDS OTA timetable (10:30 AM – 4:00 PM). Historical analytics remain safe.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.restoreDefaultTimetable()
                        showRestoreConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary)
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DayFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = OtaTheme.colors
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) c.primaryContainer else c.surface,
        border = BorderStroke(1.dp, if (selected) c.primaryBright else c.border)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
            color = if (selected) c.primaryBright else c.textSecondary
        )
    }
}

@Composable
private fun SessionManageCard(
    session: TimetableSessionEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggle: () -> Unit,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val c = OtaTheme.colors
    val accent = when (session.sessionType) {
        SessionType.STUDY -> c.primaryBright
        SessionType.SHORT_BREAK -> c.secondaryBrass
        SessionType.LUNCH_NAP -> Color(0xFF7CA4BA)
    }

    TacticalCard(borderColor = if (session.isEnabled) c.border else c.border.copy(alpha = 0.4f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (session.isEnabled) accent else c.textMuted.copy(alpha = 0.4f))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (session.isEnabled) c.textPrimary else c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${TimeUtils.formatTimeRange(session.startMinutes, session.endMinutes)} • ${session.durationMinutes} min",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                    color = accent.copy(alpha = if (session.isEnabled) 1f else 0.5f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${session.subjectName} • ${TimeUtils.daysMaskLabel(session.daysMask)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = session.isEnabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = c.primary
                )
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.ArrowUpward,
                        contentDescription = "Move up",
                        tint = if (canMoveUp) c.textSecondary else c.textMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.ArrowDownward,
                        contentDescription = "Move down",
                        tint = if (canMoveDown) c.textSecondary else c.textMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                StatusBadge(text = session.sessionType.label, color = accent)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onStart, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Start", tint = c.primaryBright, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = c.secondaryBrass, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = c.crimson, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SubjectCard(subject: SubjectEntity, onDelete: () -> Unit) {
    val c = OtaTheme.colors
    val dotColor = parseColorHex(subject.colorHex, c.primary)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(subject.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Text(
                    text = subject.category + if (subject.isDefault) " • Default" else " • Custom",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                    color = c.textMuted
                )
            }
            if (!subject.isDefault) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete subject", tint = c.crimson)
                }
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: CustomReminderEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val c = OtaTheme.colors
    TacticalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.secondaryBrass.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = c.secondaryBrass)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(reminder.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Text(
                    text = "${TimeUtils.formatMinutesOfDay(reminder.timeMinutes)} • ${TimeUtils.daysMaskLabel(reminder.daysMask)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = c.secondaryBrass
                )
                if (reminder.message.isNotBlank()) {
                    Text(reminder.message, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = c.textSecondary)
                }
            }
            Switch(checked = reminder.isEnabled, onCheckedChange = { onToggle() })
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete reminder", tint = c.crimson)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionEditorDialog(
    initial: TimetableSessionEntity?,
    subjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (TimetableSessionEntity) -> Unit
) {
    val context = LocalContext.current
    val c = OtaTheme.colors
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var subjectName by remember { mutableStateOf(initial?.subjectName ?: (subjects.firstOrNull()?.name ?: "English Grammar")) }
    var sessionType by remember { mutableStateOf(initial?.sessionType ?: SessionType.STUDY) }
    var startMinutes by remember { mutableIntStateOf(initial?.startMinutes ?: (16 * 60)) }
    var endMinutes by remember { mutableIntStateOf(initial?.endMinutes ?: (17 * 60)) }
    var daysMask by remember { mutableIntStateOf(initial?.daysMask ?: TimetableSessionEntity.ALL_DAYS_MASK) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var subjectMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Timetable Session" else "Edit Timetable Session") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Session Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = subjectMenuOpen,
                    onExpandedChange = { subjectMenuOpen = !subjectMenuOpen }
                ) {
                    OutlinedTextField(
                        value = subjectName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Subject") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectMenuOpen) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = subjectMenuOpen,
                        onDismissRequest = { subjectMenuOpen = false }
                    ) {
                        subjects.forEach { subj ->
                            DropdownMenuItem(
                                text = { Text(subj.name) },
                                onClick = {
                                    subjectName = subj.name
                                    if (title.isBlank()) title = subj.name
                                    subjectMenuOpen = false
                                }
                            )
                        }
                    }
                }

                // Type selector
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SessionType.entries.forEach { t ->
                        val active = t == sessionType
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { sessionType = t },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) c.primaryContainer else c.surfaceElevated,
                            border = BorderStroke(1.dp, if (active) c.primaryBright else c.border)
                        ) {
                            Text(
                                text = t.label,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                color = if (active) c.primaryBright else c.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Time pickers
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    startMinutes = h * 60 + m
                                    if (endMinutes <= startMinutes) endMinutes = (startMinutes + 30).coerceAtMost(1439)
                                },
                                startMinutes / 60,
                                startMinutes % 60,
                                false
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start: ${TimeUtils.formatMinutesOfDay(startMinutes)}", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m -> endMinutes = (h * 60 + m).coerceAtLeast(startMinutes + 5) },
                                endMinutes / 60,
                                endMinutes % 60,
                                false
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("End: ${TimeUtils.formatMinutesOfDay(endMinutes)}", fontSize = 12.sp)
                    }
                }

                // Day mask selector
                Text("Repeat Days", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, letter ->
                        val bit = 1 shl i
                        val on = (daysMask and bit) != 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (on) c.primary else c.surfaceElevated)
                                .clickable {
                                    daysMask = if (on) daysMask and bit.inv() else daysMask or bit
                                    if (daysMask == 0) daysMask = bit
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (on) Color.White else c.textMuted
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeTitle = title.trim().ifBlank { subjectName }
                    val safeEnd = if (endMinutes <= startMinutes) (startMinutes + 30).coerceAtMost(1439) else endMinutes
                    val subjId = subjects.firstOrNull { it.name == subjectName }?.id
                    onSave(
                        TimetableSessionEntity(
                            id = initial?.id ?: 0L,
                            title = safeTitle,
                            subjectId = subjId,
                            subjectName = subjectName,
                            sessionType = sessionType,
                            startMinutes = startMinutes,
                            endMinutes = safeEnd,
                            daysMask = daysMask,
                            sortOrder = initial?.sortOrder ?: 0,
                            isEnabled = initial?.isEnabled ?: true,
                            notes = notes.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.primary)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddSubjectDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String) -> Unit
) {
    val c = OtaTheme.colors
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SubjectCategory.OTHER) }
    val palette = listOf("#6E8B3D", "#C5A55A", "#5E8C7F", "#B5844A", "#6B8FA3", "#8E7A9C", "#D99130")
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Subject") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubjectCategory.entries.forEach { cat ->
                        val active = cat == category
                        Surface(
                            modifier = Modifier.clickable { category = cat },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) c.primaryContainer else c.surfaceElevated,
                            border = BorderStroke(1.dp, if (active) c.primaryBright else c.border)
                        ) {
                            Text(
                                text = cat.label,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                color = if (active) c.primaryBright else c.textSecondary
                            )
                        }
                    }
                }
                Text("Badge Color", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseColorHex(hex))
                                .border(
                                    width = if (hex == selectedColor) 2.5.dp else 0.dp,
                                    color = if (hex == selectedColor) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onAdd(name.trim(), category.name, selectedColor) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary)
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (CustomReminderEntity) -> Unit
) {
    val context = LocalContext.current
    val c = OtaTheme.colors
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var timeMinutes by remember { mutableIntStateOf(7 * 60 + 30) }
    var daysMask by remember { mutableIntStateOf(127) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Reminder Title (e.g., Daily Hindu Vocab)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, h, m -> timeMinutes = h * 60 + m },
                            timeMinutes / 60,
                            timeMinutes % 60,
                            false
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Time: ${TimeUtils.formatMinutesOfDay(timeMinutes)}")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, letter ->
                        val bit = 1 shl i
                        val on = (daysMask and bit) != 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (on) c.primary else c.surfaceElevated)
                                .clickable {
                                    daysMask = if (on) daysMask and bit.inv() else daysMask or bit
                                    if (daysMask == 0) daysMask = bit
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(letter, style = MaterialTheme.typography.labelMedium, color = if (on) Color.White else c.textMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CustomReminderEntity(
                            title = title.trim(),
                            message = message.trim(),
                            timeMinutes = timeMinutes,
                            daysMask = daysMask,
                            isRepeating = true,
                            isEnabled = true
                        )
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
