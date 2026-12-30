package com.manjeetrajput.otamission.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.manjeetrajput.otamission.MainActivity
import com.manjeetrajput.otamission.R
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.SoundProfile
import com.manjeetrajput.otamission.data.prefs.UserSettings

object NotificationHelper {

    const val CHANNEL_TIMER = "ota_timer_live_v1"
    const val CHANNEL_SESSIONS = "ota_sessions_alert_v1"
    const val CHANNEL_SESSIONS_SILENT = "ota_sessions_silent_v1"
    const val CHANNEL_SESSIONS_HIGH = "ota_sessions_high_v1"
    const val CHANNEL_BREAKS = "ota_breaks_alert_v1"
    const val CHANNEL_REMINDERS = "ota_custom_reminders_v1"

    const val NOTIF_ID_TIMER_FOREGROUND = 1001
    const val NOTIF_ID_TIMER_COMPLETE = 1002
    const val NOTIF_ID_TEST = 1099

    const val ACTION_START_SESSION = "com.manjeetrajput.otamission.action.START_SESSION"
    const val ACTION_PAUSE_TIMER = "com.manjeetrajput.otamission.action.PAUSE_TIMER"
    const val ACTION_RESUME_TIMER = "com.manjeetrajput.otamission.action.RESUME_TIMER"
    const val ACTION_RESET_TIMER = "com.manjeetrajput.otamission.action.RESET_TIMER"
    const val ACTION_STOP_SERVICE = "com.manjeetrajput.otamission.action.STOP_SERVICE"

    const val EXTRA_SESSION_ID = "extra_session_id"
    const val EXTRA_EVENT_TYPE = "extra_event_type"
    const val EXTRA_DATE_KEY = "extra_date_key"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_MESSAGE = "extra_message"
    const val EXTRA_TIME_RANGE = "extra_time_range"
    const val EXTRA_DURATION_MIN = "extra_duration_min"
    const val EXTRA_SESSION_TYPE = "extra_session_type"
    const val EXTRA_SUBJECT = "extra_subject"
    const val EXTRA_TOPIC = "extra_topic"
    const val EXTRA_TASK_TARGET = "extra_task_target"
    const val EXTRA_START_TIME = "extra_start_time"
    const val EXTRA_END_TIME = "extra_end_time"
    const val EXTRA_IS_SUNDAY_MOCK = "extra_is_sunday_mock"
    const val EXTRA_PLAN_KEY = "extra_plan_key"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val audioNotif = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        val audioAlarm = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_ALARM)
            .build()

        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            "Active Study Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent countdown timer while a study, break, or nap session is running"
            setShowBadge(false)
            enableVibration(false)
        }

        val sessionChannel = NotificationChannel(
            CHANNEL_SESSIONS,
            "Study Session Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "5-minute warnings, session start/end, and next subject alerts"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 120, 250)
            setSound(notifUri, audioNotif)
        }

        val sessionHighChannel = NotificationChannel(
            CHANNEL_SESSIONS_HIGH,
            "High Alert Study Notifications",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Stronger alarm-tone alerts for strict CDS OTA timetable discipline"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 150, 400, 150, 400)
            setSound(alarmUri, audioAlarm)
        }

        val sessionSilentChannel = NotificationChannel(
            CHANNEL_SESSIONS_SILENT,
            "Silent Study Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Visual-only session alerts without sound"
            setSound(null, null)
            enableVibration(false)
        }

        val breakChannel = NotificationChannel(
            CHANNEL_BREAKS,
            "Break & Nap Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Upcoming break, break end, and power nap completion reminders"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 200, 100, 200)
            setSound(notifUri, audioNotif)
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Custom Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Personal CDS OTA reminders created in the timetable"
            enableVibration(true)
            setSound(notifUri, audioNotif)
        }

        manager.createNotificationChannels(
            listOf(
                timerChannel,
                sessionChannel,
                sessionHighChannel,
                sessionSilentChannel,
                breakChannel,
                reminderChannel
            )
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    private fun resolveChannel(settings: UserSettings, isBreak: Boolean): String {
        if (!settings.soundEnabled || settings.soundProfile == SoundProfile.SILENT) {
            return CHANNEL_SESSIONS_SILENT
        }
        return when {
            settings.soundProfile == SoundProfile.HIGH_PRIORITY -> CHANNEL_SESSIONS_HIGH
            isBreak -> CHANNEL_BREAKS
            else -> CHANNEL_SESSIONS
        }
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionReceiverIntent(
        context: Context,
        action: String,
        requestCode: Int,
        sessionId: Long = -1L
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            if (sessionId > 0L) putExtra(EXTRA_SESSION_ID, sessionId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildTimerNotification(
        context: Context,
        title: String,
        subjectName: String,
        sessionType: SessionType,
        isRunning: Boolean,
        targetEndMillis: Long,
        remainingMillis: Long
    ): Notification {
        ensureChannels(context)
        val statusLabel = if (isRunning) {
            when (sessionType) {
                SessionType.STUDY -> "Active Study Session"
                SessionType.SHORT_BREAK -> "Short Break Active"
                SessionType.LUNCH_NAP -> "Lunch & Power Nap Active"
            }
        } else {
            "Paused"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_ota)
            .setContentTitle("OTA MISSION – $title")
            .setContentText("$statusLabel • $subjectName")
            .setContentIntent(openAppPendingIntent(context, 1001))
            .setOngoing(isRunning)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (isRunning && targetEndMillis > System.currentTimeMillis()) {
            builder
                .setWhen(targetEndMillis)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
            builder.addAction(
                android.R.drawable.ic_media_pause,
                "Pause",
                actionReceiverIntent(context, ACTION_PAUSE_TIMER, 2001)
            )
        } else {
            val min = (remainingMillis / 60000L)
            val sec = (remainingMillis / 1000L) % 60L
            builder
                .setShowWhen(false)
                .setSubText(String.format("%02d:%02d left", min, sec))
            builder.addAction(
                android.R.drawable.ic_media_play,
                "Resume",
                actionReceiverIntent(context, ACTION_RESUME_TIMER, 2002)
            )
        }

        builder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Reset",
            actionReceiverIntent(context, ACTION_RESET_TIMER, 2003)
        )

        return builder.build()
    }

    fun postRichAlert(
        context: Context,
        settings: UserSettings,
        notificationId: Int,
        headline: String,
        bodyLines: List<String>,
        isBreak: Boolean = false,
        isCustomReminder: Boolean = false,
        startSessionId: Long = -1L
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val channelId = if (isCustomReminder && settings.soundEnabled && settings.soundProfile != SoundProfile.SILENT) {
            CHANNEL_REMINDERS
        } else {
            resolveChannel(settings, isBreak)
        }

        val fullText = bodyLines.joinToString("\n")
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_ota)
            .setContentTitle("OTA MISSION – MANJEET RAJPUT")
            .setContentText(headline)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("OTA MISSION – MANJEET RAJPUT")
                    .bigText("$headline\n\n$fullText")
            )
            .setContentIntent(openAppPendingIntent(context, notificationId))
            .setAutoCancel(true)
            .setCategory(if (isBreak) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(
                if (!settings.soundEnabled || settings.soundProfile == SoundProfile.SILENT) {
                    NotificationCompat.PRIORITY_DEFAULT
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (!settings.vibrationEnabled) {
            builder.setVibrate(longArrayOf(0L))
        } else if (settings.soundProfile == SoundProfile.HIGH_PRIORITY) {
            builder.setVibrate(longArrayOf(0, 400, 150, 400, 150, 400))
        } else {
            builder.setVibrate(longArrayOf(0, 250, 120, 250))
        }

        if (!settings.soundEnabled || settings.soundProfile == SoundProfile.SILENT) {
            builder.setSilent(true)
        }

        if (startSessionId > 0L) {
            builder.addAction(
                android.R.drawable.ic_media_play,
                "Start Session",
                actionReceiverIntent(context, ACTION_START_SESSION, notificationId + 50000, startSessionId)
            )
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun cancelTimerNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_TIMER_FOREGROUND)
    }
}
