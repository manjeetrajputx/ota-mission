package com.manjeetrajput.otamission.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.SoundProfile
import com.manjeetrajput.otamission.data.model.ThemeMode
import com.manjeetrajput.otamission.data.model.TimerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Context.otaDataStore: DataStore<Preferences> by preferencesDataStore(name = "ota_mission_prefs")

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFY_BEFORE_5_MIN = booleanPreferencesKey("notify_before_5_min")
        val NOTIFY_SESSION_START = booleanPreferencesKey("notify_session_start")
        val NOTIFY_SESSION_END = booleanPreferencesKey("notify_session_end")
        val NOTIFY_BREAK_UPCOMING = booleanPreferencesKey("notify_break_upcoming")
        val NOTIFY_BREAK_END = booleanPreferencesKey("notify_break_end")
        val NOTIFY_NAP_COMPLETE = booleanPreferencesKey("notify_nap_complete")
        val NOTIFY_NEXT_SUBJECT = booleanPreferencesKey("notify_next_subject")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val SOUND_PROFILE = stringPreferencesKey("sound_profile")
        val ONBOARDING_PERMISSION_ASKED = booleanPreferencesKey("onboarding_permission_asked")

        // Full Automatic Study Execution Mode keys
        val AUTO_EXECUTION_ENABLED = booleanPreferencesKey("auto_execution_enabled")
        val FIRST_ACTIVATION_DATE = stringPreferencesKey("first_activation_date_key")
        val AUTO_ROTATE_TOPICS = booleanPreferencesKey("auto_rotate_topics_enabled")
        val SUNDAY_MOCK_ENABLED = booleanPreferencesKey("sunday_mock_enabled")
        val NOTIFY_DAILY_ACTIVATION = booleanPreferencesKey("notify_daily_activation")

        // Timer state keys (timestamp-based for full restart survival)
        val TIMER_STATUS = stringPreferencesKey("timer_status")
        val TIMER_SESSION_ID = longPreferencesKey("timer_session_id")
        val TIMER_SESSION_TITLE = stringPreferencesKey("timer_session_title")
        val TIMER_SUBJECT_NAME = stringPreferencesKey("timer_subject_name")
        val TIMER_SESSION_TYPE = stringPreferencesKey("timer_session_type")
        val TIMER_PLANNED_SECONDS = intPreferencesKey("timer_planned_seconds")
        val TIMER_STARTED_AT = longPreferencesKey("timer_started_at")
        val TIMER_SEGMENT_START = longPreferencesKey("timer_segment_start")
        val TIMER_ACCUMULATED_MS = longPreferencesKey("timer_accumulated_ms")
        val TIMER_TARGET_END = longPreferencesKey("timer_target_end")
        val TIMER_ACTIVE_LOG_ID = longPreferencesKey("timer_active_log_id")
        val TIMER_DATE_KEY = stringPreferencesKey("timer_date_key")
        val TIMER_SCHED_START_MIN = intPreferencesKey("timer_sched_start_min")
        val TIMER_SCHED_END_MIN = intPreferencesKey("timer_sched_end_min")
    }

    private fun readSettings(prefs: Preferences): UserSettings = UserSettings(
        themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "") }
            .getOrDefault(ThemeMode.DARK),
        dailyGoalMinutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 285).coerceIn(30, 960),
        notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
        notifyBefore5Min = prefs[Keys.NOTIFY_BEFORE_5_MIN] ?: true,
        notifySessionStart = prefs[Keys.NOTIFY_SESSION_START] ?: true,
        notifySessionEnd = prefs[Keys.NOTIFY_SESSION_END] ?: true,
        notifyBreakUpcoming = prefs[Keys.NOTIFY_BREAK_UPCOMING] ?: true,
        notifyBreakEnd = prefs[Keys.NOTIFY_BREAK_END] ?: true,
        notifyNapComplete = prefs[Keys.NOTIFY_NAP_COMPLETE] ?: true,
        notifyNextSubject = prefs[Keys.NOTIFY_NEXT_SUBJECT] ?: true,
        soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
        vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
        soundProfile = runCatching { SoundProfile.valueOf(prefs[Keys.SOUND_PROFILE] ?: "") }
            .getOrDefault(SoundProfile.DEFAULT),
        onboardingPermissionAsked = prefs[Keys.ONBOARDING_PERMISSION_ASKED] ?: false,
        autoExecutionEnabled = prefs[Keys.AUTO_EXECUTION_ENABLED] ?: true,
        firstActivationDateKey = prefs[Keys.FIRST_ACTIVATION_DATE] ?: "",
        autoRotateTopicsEnabled = prefs[Keys.AUTO_ROTATE_TOPICS] ?: true,
        sundayMockEnabled = prefs[Keys.SUNDAY_MOCK_ENABLED] ?: true,
        notifyDailyActivation = prefs[Keys.NOTIFY_DAILY_ACTIVATION] ?: true
    )

    val settingsFlow: Flow<UserSettings> = context.otaDataStore.data.map { readSettings(it) }

    val timerStateFlow: Flow<PersistedTimerState> = context.otaDataStore.data.map { prefs ->
        PersistedTimerState(
            status = runCatching { TimerStatus.valueOf(prefs[Keys.TIMER_STATUS] ?: "") }
                .getOrDefault(TimerStatus.IDLE),
            sessionId = prefs[Keys.TIMER_SESSION_ID] ?: -1L,
            sessionTitle = prefs[Keys.TIMER_SESSION_TITLE] ?: "",
            subjectName = prefs[Keys.TIMER_SUBJECT_NAME] ?: "",
            sessionType = runCatching { SessionType.valueOf(prefs[Keys.TIMER_SESSION_TYPE] ?: "") }
                .getOrDefault(SessionType.STUDY),
            plannedSeconds = prefs[Keys.TIMER_PLANNED_SECONDS] ?: 0,
            startedAtMillis = prefs[Keys.TIMER_STARTED_AT] ?: 0L,
            segmentStartMillis = prefs[Keys.TIMER_SEGMENT_START] ?: 0L,
            accumulatedMillis = prefs[Keys.TIMER_ACCUMULATED_MS] ?: 0L,
            targetEndMillis = prefs[Keys.TIMER_TARGET_END] ?: 0L,
            activeLogId = prefs[Keys.TIMER_ACTIVE_LOG_ID] ?: -1L,
            dateKey = prefs[Keys.TIMER_DATE_KEY] ?: "",
            scheduledStartMinutes = prefs[Keys.TIMER_SCHED_START_MIN] ?: 0,
            scheduledEndMinutes = prefs[Keys.TIMER_SCHED_END_MIN] ?: 0
        )
    }

    /**
     * On initial setup, sets first activation date to the NEXT calendar day.
     * Subsequent launches keep the stored activation date unchanged.
     */
    suspend fun ensureFirstActivationDateInitialized() {
        val tomorrowKey = LocalDate.now().plusDays(1)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US))
        context.otaDataStore.edit { prefs ->
            if (prefs[Keys.FIRST_ACTIVATION_DATE].isNullOrBlank()) {
                prefs[Keys.FIRST_ACTIVATION_DATE] = tomorrowKey
            }
        }
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun getTimerState(): PersistedTimerState = timerStateFlow.first()

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        context.otaDataStore.edit { prefs ->
            val current = readSettings(prefs)
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.DAILY_GOAL_MINUTES] = updated.dailyGoalMinutes.coerceIn(30, 960)
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
            prefs[Keys.NOTIFY_BEFORE_5_MIN] = updated.notifyBefore5Min
            prefs[Keys.NOTIFY_SESSION_START] = updated.notifySessionStart
            prefs[Keys.NOTIFY_SESSION_END] = updated.notifySessionEnd
            prefs[Keys.NOTIFY_BREAK_UPCOMING] = updated.notifyBreakUpcoming
            prefs[Keys.NOTIFY_BREAK_END] = updated.notifyBreakEnd
            prefs[Keys.NOTIFY_NAP_COMPLETE] = updated.notifyNapComplete
            prefs[Keys.NOTIFY_NEXT_SUBJECT] = updated.notifyNextSubject
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.VIBRATION_ENABLED] = updated.vibrationEnabled
            prefs[Keys.SOUND_PROFILE] = updated.soundProfile.name
            prefs[Keys.ONBOARDING_PERMISSION_ASKED] = updated.onboardingPermissionAsked
            prefs[Keys.AUTO_EXECUTION_ENABLED] = updated.autoExecutionEnabled
            prefs[Keys.FIRST_ACTIVATION_DATE] = updated.firstActivationDateKey
            prefs[Keys.AUTO_ROTATE_TOPICS] = updated.autoRotateTopicsEnabled
            prefs[Keys.SUNDAY_MOCK_ENABLED] = updated.sundayMockEnabled
            prefs[Keys.NOTIFY_DAILY_ACTIVATION] = updated.notifyDailyActivation
        }
    }

    suspend fun saveTimerState(state: PersistedTimerState) {
        context.otaDataStore.edit { prefs ->
            prefs[Keys.TIMER_STATUS] = state.status.name
            prefs[Keys.TIMER_SESSION_ID] = state.sessionId
            prefs[Keys.TIMER_SESSION_TITLE] = state.sessionTitle
            prefs[Keys.TIMER_SUBJECT_NAME] = state.subjectName
            prefs[Keys.TIMER_SESSION_TYPE] = state.sessionType.name
            prefs[Keys.TIMER_PLANNED_SECONDS] = state.plannedSeconds
            prefs[Keys.TIMER_STARTED_AT] = state.startedAtMillis
            prefs[Keys.TIMER_SEGMENT_START] = state.segmentStartMillis
            prefs[Keys.TIMER_ACCUMULATED_MS] = state.accumulatedMillis
            prefs[Keys.TIMER_TARGET_END] = state.targetEndMillis
            prefs[Keys.TIMER_ACTIVE_LOG_ID] = state.activeLogId
            prefs[Keys.TIMER_DATE_KEY] = state.dateKey
            prefs[Keys.TIMER_SCHED_START_MIN] = state.scheduledStartMinutes
            prefs[Keys.TIMER_SCHED_END_MIN] = state.scheduledEndMinutes
        }
    }

    suspend fun clearTimerState() {
        saveTimerState(PersistedTimerState())
    }
}
