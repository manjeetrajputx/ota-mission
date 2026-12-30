package com.manjeetrajput.otamission.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manjeetrajput.otamission.data.model.SoundProfile
import com.manjeetrajput.otamission.data.model.ThemeMode
import com.manjeetrajput.otamission.notification.AlarmScheduler
import com.manjeetrajput.otamission.notification.NotificationHelper
import com.manjeetrajput.otamission.ui.OtaViewModel
import com.manjeetrajput.otamission.ui.components.SectionHeader
import com.manjeetrajput.otamission.ui.components.StatusBadge
import com.manjeetrajput.otamission.ui.components.TacticalCard
import com.manjeetrajput.otamission.ui.theme.OtaTheme
import com.manjeetrajput.otamission.util.TimeUtils
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(viewModel: OtaViewModel) {
    val c = OtaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var hasExactAlarm by remember { mutableStateOf(AlarmScheduler.canScheduleExactAlarms(context)) }
    var showResetDayConfirm by remember { mutableStateOf(false) }
    var showRestoreTimetableConfirm by remember { mutableStateOf(false) }

    // Refresh permission badges on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = NotificationHelper.hasNotificationPermission(context)
                hasExactAlarm = AlarmScheduler.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            viewModel.rescheduleAlarmsNow()
            viewModel.notifyMessage("Notification permission granted!")
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                }.onSuccess {
                    viewModel.notifyMessage("Backup JSON exported successfully!")
                }.onFailure {
                    viewModel.notifyMessage("Backup failed: ${it.localizedMessage}")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Empty backup file")
                    viewModel.importBackupJson(text)
                }.onFailure {
                    viewModel.notifyMessage("Restore failed: ${it.localizedMessage}")
                }
            }
        }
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
                    viewModel.notifyMessage("PDF report saved!")
                }.onFailure {
                    viewModel.notifyMessage("PDF export failed: ${it.localizedMessage}")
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
            Column {
                Text(
                    text = "COMMAND SETTINGS",
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.2.sp),
                    color = c.textPrimary
                )
                Text(
                    text = "Alerts, permissions, goals, backup & theme",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = c.textMuted
                )
            }
        }

        // Daily Study Goal
        item {
            TacticalCard {
                SectionHeader(
                    title = "Daily Study Goal",
                    trailing = {
                        Text(
                            text = TimeUtils.formatMinutesShort(settings.dailyGoalMinutes),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.primaryBright
                        )
                    }
                )
                Spacer(Modifier.height(6.dp))
                Slider(
                    value = settings.dailyGoalMinutes.toFloat(),
                    onValueChange = { value ->
                        val snapped = ((value.toInt() + 7) / 15) * 15
                        viewModel.updateSettings { it.copy(dailyGoalMinutes = snapped.coerceIn(60, 720)) }
                    },
                    valueRange = 60f..720f,
                    colors = SliderDefaults.colors(
                        thumbColor = c.secondaryBrass,
                        activeTrackColor = c.primaryBright,
                        inactiveTrackColor = c.surfaceMuted
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(180 to "3h", 285 to "4h 45m", 360 to "6h", 480 to "8h").forEach { (mins, lbl) ->
                        val selected = settings.dailyGoalMinutes == mins
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.updateSettings { it.copy(dailyGoalMinutes = mins) } },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) c.primaryContainer else c.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) c.primaryBright else c.border)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) c.primaryBright else c.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Theme Mode
        item {
            TacticalCard {
                SectionHeader("Appearance Mode")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val active = settings.themeMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.updateSettings { it.copy(themeMode = mode) } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) c.primary else c.surfaceElevated,
                            border = BorderStroke(1.dp, if (active) c.primaryBright else c.border)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                    color = if (active) Color.White else c.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Permissions Health Check
        item {
            TacticalCard(elevated = true) {
                SectionHeader("System Permissions & Reliability")
                Spacer(Modifier.height(10.dp))

                PermissionRow(
                    title = "Notifications (Android 13+)",
                    granted = hasNotifPerm,
                    actionLabel = "Grant",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = c.border)
                PermissionRow(
                    title = "Exact Alarms (Android 12+)",
                    granted = hasExactAlarm,
                    actionLabel = "Allow",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { viewModel.rescheduleAlarmsNow() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, c.secondaryBrass.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, tint = c.secondaryBrass, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SYNC & RESCHEDULE ALL ALARMS", style = MaterialTheme.typography.labelMedium, color = c.secondaryBrass)
                }
            }
        }

        // Smart Notification System Controls
        item {
            TacticalCard {
                SectionHeader("Smart Notification System")
                Spacer(Modifier.height(8.dp))
                SettingToggleRow(
                    title = "Enable Notifications",
                    subtitle = "Master switch for all timetable & break alerts",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notificationsEnabled = v) } }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = c.border)
                SettingToggleRow("5 Minutes Before Session", "Advance prep alert before study blocks", settings.notifyBefore5Min) { v ->
                    viewModel.updateSettings { it.copy(notifyBefore5Min = v) }
                }
                SettingToggleRow("Session Start Alert", "Notify when a study block begins", settings.notifySessionStart) { v ->
                    viewModel.updateSettings { it.copy(notifySessionStart = v) }
                }
                SettingToggleRow("Session End Alert", "Notify when a study block concludes", settings.notifySessionEnd) { v ->
                    viewModel.updateSettings { it.copy(notifySessionEnd = v) }
                }
                SettingToggleRow("Upcoming Break Alert", "5-minute warning for breaks and lunch", settings.notifyBreakUpcoming) { v ->
                    viewModel.updateSettings { it.copy(notifyBreakUpcoming = v) }
                }
                SettingToggleRow("Break End Alert", "Call back to duty when short break ends", settings.notifyBreakEnd) { v ->
                    viewModel.updateSettings { it.copy(notifyBreakEnd = v) }
                }
                SettingToggleRow("Nap Completion Alert", "Wake-up alert when Lunch + Nap ends", settings.notifyNapComplete) { v ->
                    viewModel.updateSettings { it.copy(notifyNapComplete = v) }
                }
                SettingToggleRow("Next Subject Reminder", "Preview the next scheduled study subject", settings.notifyNextSubject) { v ->
                    viewModel.updateSettings { it.copy(notifyNextSubject = v) }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = c.border)
                SettingToggleRow("Alert Sound", "Play tone on study & break alerts", settings.soundEnabled) { v ->
                    viewModel.updateSettings { it.copy(soundEnabled = v) }
                }
                SettingToggleRow("Vibration", "Haptic feedback on alerts", settings.vibrationEnabled) { v ->
                    viewModel.updateSettings { it.copy(vibrationEnabled = v) }
                }
                Spacer(Modifier.height(6.dp))
                Text("Sound Profile", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SoundProfile.entries.forEach { profile ->
                        val active = settings.soundProfile == profile
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.updateSettings { it.copy(soundProfile = profile) } },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) c.primaryContainer else c.surfaceElevated,
                            border = BorderStroke(1.dp, if (active) c.primaryBright else c.border)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.label.substringBefore(" "),
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                    color = if (active) c.primaryBright else c.textSecondary
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.sendTestNotification() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White)
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("SEND TEST NOTIFICATION", fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                }
            }
        }

        // Data, PDF Export, Backup & Reset
        item {
            TacticalCard {
                SectionHeader("Data, Backup & Reports")
                Spacer(Modifier.height(10.dp))
                ActionRowButton("Export Study Report (PDF)", Icons.Filled.PictureAsPdf, c.secondaryBrass) {
                    savePdfLauncher.launch("OTA_MISSION_Report_${TimeUtils.todayKey()}.pdf")
                }
                Spacer(Modifier.height(8.dp))
                ActionRowButton("Backup All Data (JSON)", Icons.Filled.CloudUpload, c.primaryBright) {
                    exportBackupLauncher.launch("OTA_MISSION_Backup_${TimeUtils.todayKey()}.json")
                }
                Spacer(Modifier.height(8.dp))
                ActionRowButton("Restore Data from Backup", Icons.Filled.CloudDownload, c.textPrimary) {
                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                }
                Spacer(Modifier.height(8.dp))
                ActionRowButton("Reset Today's Progress", Icons.Filled.Refresh, c.amber) {
                    showResetDayConfirm = true
                }
                Spacer(Modifier.height(8.dp))
                ActionRowButton("Restore Default CDS OTA Timetable", Icons.Filled.Restore, c.crimson) {
                    showRestoreTimetableConfirm = true
                }
            }
        }

        // Branding Footer Card
        item {
            TacticalCard(elevated = true, borderColor = c.secondaryBrass.copy(alpha = 0.25f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = c.secondaryBrass)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "OTA MISSION – MANJEET RAJPUT",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = c.textPrimary
                        )
                        Text(
                            text = "Version 1.0.0 • 100% Offline CDS OTA Tactical Study Planner",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                            color = c.textMuted
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showResetDayConfirm) {
        AlertDialog(
            onDismissRequest = { showResetDayConfirm = false },
            title = { Text("Reset Today's Progress?") },
            text = { Text("This clears today's dashboard completion % and resets any active timer. All historical records in Analytics remain safely preserved.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetTodayProgressPreserveHistory()
                        showResetDayConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = Color(0xFF1A1100))
                ) { Text("Reset Today") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDayConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showRestoreTimetableConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreTimetableConfirm = false },
            title = { Text("Restore Default Timetable?") },
            text = { Text("Your timetable will be reset to the default CDS OTA schedule (10:30 AM – 4:00 PM). Historical study logs are preserved.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.restoreDefaultTimetable()
                        showRestoreTimetableConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary)
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreTimetableConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val c = OtaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp), color = c.textPrimary)
            Spacer(Modifier.height(3.dp))
            StatusBadge(
                text = if (granted) "Active" else "Needs Permission",
                color = if (granted) c.primaryBright else c.amber
            )
        }
        if (!granted) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, c.primaryBright)
            ) {
                Text(actionLabel, color = c.primaryBright, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = OtaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp), color = c.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = c.primary
            )
        )
    }
}

@Composable
private fun ActionRowButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val c = OtaTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = c.surfaceElevated,
        border = BorderStroke(1.dp, c.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp), color = c.textPrimary)
        }
    }
}
