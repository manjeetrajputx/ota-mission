package com.manjeetrajput.otamission.data.prefs

import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.SoundProfile
import com.manjeetrajput.otamission.data.model.ThemeMode
import com.manjeetrajput.otamission.data.model.TimerStatus

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dailyGoalMinutes: Int = 285, // 4h 45m (matches default study blocks)
    val notificationsEnabled: Boolean = true,
    val notifyBefore5Min: Boolean = true,
    val notifySessionStart: Boolean = true,
    val notifySessionEnd: Boolean = true,
    val notifyBreakUpcoming: Boolean = true,
    val notifyBreakEnd: Boolean = true,
    val notifyNapComplete: Boolean = true,
    val notifyNextSubject: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val soundProfile: SoundProfile = SoundProfile.DEFAULT,
    val onboardingPermissionAsked: Boolean = false,
    // Full Automatic Study Execution Mode
    val autoExecutionEnabled: Boolean = true,
    val firstActivationDateKey: String = "", // Set to next calendar day after initial setup
    val autoRotateTopicsEnabled: Boolean = true,
    val sundayMockEnabled: Boolean = true,
    val notifyDailyActivation: Boolean = true
)

data class PersistedTimerState(
    val status: TimerStatus = TimerStatus.IDLE,
    val sessionId: Long = -1L,
    val sessionTitle: String = "",
    val subjectName: String = "",
    val sessionType: SessionType = SessionType.STUDY,
    val plannedSeconds: Int = 0,
    val startedAtMillis: Long = 0L,
    val segmentStartMillis: Long = 0L,
    val accumulatedMillis: Long = 0L,
    val targetEndMillis: Long = 0L,
    val activeLogId: Long = -1L,
    val dateKey: String = "",
    val scheduledStartMinutes: Int = 0,
    val scheduledEndMinutes: Int = 0
) {
    val plannedMillis: Long
        get() = plannedSeconds.toLong() * 1000L

    fun elapsedMillisAt(nowMillis: Long): Long {
        val raw = when (status) {
            TimerStatus.RUNNING -> accumulatedMillis + (nowMillis - segmentStartMillis).coerceAtLeast(0L)
            TimerStatus.PAUSED -> accumulatedMillis
            TimerStatus.COMPLETED -> plannedMillis
            TimerStatus.IDLE -> 0L
        }
        return if (plannedMillis > 0L) raw.coerceIn(0L, plannedMillis) else raw.coerceAtLeast(0L)
    }

    fun remainingMillisAt(nowMillis: Long): Long {
        if (status == TimerStatus.IDLE) return plannedMillis
        if (status == TimerStatus.COMPLETED) return 0L
        return (plannedMillis - elapsedMillisAt(nowMillis)).coerceAtLeast(0L)
    }

    fun progressAt(nowMillis: Long): Float {
        if (plannedMillis <= 0L) return 0f
        return (elapsedMillisAt(nowMillis).toFloat() / plannedMillis.toFloat()).coerceIn(0f, 1f)
    }
}
