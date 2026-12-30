package com.manjeetrajput.otamission.util

import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.entity.SubjectEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.SoundProfile
import com.manjeetrajput.otamission.data.model.ThemeMode
import com.manjeetrajput.otamission.data.prefs.UserSettings
import com.manjeetrajput.otamission.data.repo.OtaRepository
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    private const val SCHEMA_VERSION = 1

    suspend fun exportJson(repository: OtaRepository): String {
        val root = JSONObject()
        root.put("app", "OTA MISSION - MANJEET RAJPUT")
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val settings = repository.getSettings()
        root.put(
            "settings",
            JSONObject().apply {
                put("themeMode", settings.themeMode.name)
                put("dailyGoalMinutes", settings.dailyGoalMinutes)
                put("notificationsEnabled", settings.notificationsEnabled)
                put("notifyBefore5Min", settings.notifyBefore5Min)
                put("notifySessionStart", settings.notifySessionStart)
                put("notifySessionEnd", settings.notifySessionEnd)
                put("notifyBreakUpcoming", settings.notifyBreakUpcoming)
                put("notifyBreakEnd", settings.notifyBreakEnd)
                put("notifyNapComplete", settings.notifyNapComplete)
                put("notifyNextSubject", settings.notifyNextSubject)
                put("soundEnabled", settings.soundEnabled)
                put("vibrationEnabled", settings.vibrationEnabled)
                put("soundProfile", settings.soundProfile.name)
                put("autoExecutionEnabled", settings.autoExecutionEnabled)
                put("firstActivationDateKey", settings.firstActivationDateKey)
                put("autoRotateTopicsEnabled", settings.autoRotateTopicsEnabled)
                put("sundayMockEnabled", settings.sundayMockEnabled)
                put("notifyDailyActivation", settings.notifyDailyActivation)
            }
        )

        val subjectsArr = JSONArray()
        repository.getAllSubjects().forEach { s ->
            subjectsArr.put(
                JSONObject().apply {
                    put("name", s.name)
                    put("category", s.category)
                    put("colorHex", s.colorHex)
                    put("isDefault", s.isDefault)
                    put("createdAt", s.createdAt)
                }
            )
        }
        root.put("subjects", subjectsArr)

        val sessionsArr = JSONArray()
        repository.getAllSessions().forEach { s ->
            sessionsArr.put(
                JSONObject().apply {
                    put("title", s.title)
                    put("subjectName", s.subjectName)
                    put("sessionType", s.sessionType.name)
                    put("startMinutes", s.startMinutes)
                    put("endMinutes", s.endMinutes)
                    put("daysMask", s.daysMask)
                    put("sortOrder", s.sortOrder)
                    put("isEnabled", s.isEnabled)
                    put("notes", s.notes)
                }
            )
        }
        root.put("timetableSessions", sessionsArr)

        val logsArr = JSONArray()
        repository.getAllLogs().forEach { l ->
            logsArr.put(
                JSONObject().apply {
                    put("dateKey", l.dateKey)
                    put("sessionTitle", l.sessionTitle)
                    put("subjectName", l.subjectName)
                    put("sessionType", l.sessionType.name)
                    put("plannedDurationSeconds", l.plannedDurationSeconds)
                    put("actualDurationSeconds", l.actualDurationSeconds)
                    put("startedAtMillis", l.startedAtMillis)
                    put("endedAtMillis", l.endedAtMillis ?: JSONObject.NULL)
                    put("status", l.status.name)
                    put("isManual", l.isManual)
                    put("scheduledStartMinutes", l.scheduledStartMinutes)
                    put("scheduledEndMinutes", l.scheduledEndMinutes)
                    put("isClearedFromDashboard", l.isClearedFromDashboard)
                }
            )
        }
        root.put("studyLogs", logsArr)

        val remArr = JSONArray()
        repository.getAllReminders().forEach { r ->
            remArr.put(
                JSONObject().apply {
                    put("title", r.title)
                    put("message", r.message)
                    put("timeMinutes", r.timeMinutes)
                    put("daysMask", r.daysMask)
                    put("triggerTimeMillis", r.triggerTimeMillis)
                    put("isRepeating", r.isRepeating)
                    put("isEnabled", r.isEnabled)
                    put("createdAt", r.createdAt)
                }
            )
        }
        root.put("customReminders", remArr)

        return root.toString(2)
    }

    suspend fun importJson(repository: OtaRepository, rawJson: String): Result<String> = runCatching {
        val root = JSONObject(rawJson)
        val db = repository.database

        // Subjects
        val subjectsArr = root.optJSONArray("subjects") ?: JSONArray()
        val parsedSubjects = buildList {
            for (i in 0 until subjectsArr.length()) {
                val o = subjectsArr.getJSONObject(i)
                add(
                    SubjectEntity(
                        name = o.getString("name"),
                        category = o.optString("category", "OTHER"),
                        colorHex = o.optString("colorHex", "#6E8B3D"),
                        isDefault = o.optBoolean("isDefault", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        if (parsedSubjects.isNotEmpty()) {
            db.subjectDao().deleteAll()
            db.subjectDao().insertAll(parsedSubjects)
        }
        val subjectMap = db.subjectDao().getAll().associate { it.name to it.id }

        // Timetable Sessions
        val sessionsArr = root.optJSONArray("timetableSessions") ?: JSONArray()
        val parsedSessions = buildList {
            for (i in 0 until sessionsArr.length()) {
                val o = sessionsArr.getJSONObject(i)
                val subjectName = o.optString("subjectName", o.getString("title"))
                add(
                    TimetableSessionEntity(
                        title = o.getString("title"),
                        subjectId = subjectMap[subjectName],
                        subjectName = subjectName,
                        sessionType = runCatching { SessionType.valueOf(o.optString("sessionType")) }
                            .getOrDefault(SessionType.STUDY),
                        startMinutes = o.getInt("startMinutes"),
                        endMinutes = o.getInt("endMinutes"),
                        daysMask = o.optInt("daysMask", TimetableSessionEntity.ALL_DAYS_MASK),
                        sortOrder = o.optInt("sortOrder", i),
                        isEnabled = o.optBoolean("isEnabled", true),
                        notes = o.optString("notes", "")
                    )
                )
            }
        }

        if (parsedSessions.isNotEmpty()) {
            db.timetableSessionDao().deleteAll()
            db.timetableSessionDao().insertAll(parsedSessions)
        }

        // Study Logs
        val logsArr = root.optJSONArray("studyLogs") ?: JSONArray()
        val parsedLogs = buildList {
            for (i in 0 until logsArr.length()) {
                val o = logsArr.getJSONObject(i)
                add(
                    StudyLogEntity(
                        dateKey = o.getString("dateKey"),
                        sessionId = null,
                        sessionTitle = o.getString("sessionTitle"),
                        subjectName = o.optString("subjectName", o.getString("sessionTitle")),
                        sessionType = runCatching { SessionType.valueOf(o.optString("sessionType")) }
                            .getOrDefault(SessionType.STUDY),
                        plannedDurationSeconds = o.optInt("plannedDurationSeconds", 0),
                        actualDurationSeconds = o.optInt("actualDurationSeconds", 0),
                        startedAtMillis = o.optLong("startedAtMillis", System.currentTimeMillis()),
                        endedAtMillis = if (o.isNull("endedAtMillis")) null else o.optLong("endedAtMillis"),
                        status = runCatching { SessionStatus.valueOf(o.optString("status")) }
                            .getOrDefault(SessionStatus.COMPLETED),
                        isManual = o.optBoolean("isManual", false),
                        scheduledStartMinutes = o.optInt("scheduledStartMinutes", 0),
                        scheduledEndMinutes = o.optInt("scheduledEndMinutes", 0),
                        isClearedFromDashboard = o.optBoolean("isClearedFromDashboard", false)
                    )
                )
            }
        }
        db.studyLogDao().deleteAll()
        if (parsedLogs.isNotEmpty()) {
            db.studyLogDao().insertAll(parsedLogs)
        }

        // Custom Reminders
        val remArr = root.optJSONArray("customReminders") ?: JSONArray()
        val parsedReminders = buildList {
            for (i in 0 until remArr.length()) {
                val o = remArr.getJSONObject(i)
                add(
                    CustomReminderEntity(
                        title = o.getString("title"),
                        message = o.optString("message", ""),
                        timeMinutes = o.optInt("timeMinutes", 600),
                        daysMask = o.optInt("daysMask", 127),
                        triggerTimeMillis = o.optLong("triggerTimeMillis", 0L),
                        isRepeating = o.optBoolean("isRepeating", true),
                        isEnabled = o.optBoolean("isEnabled", true),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
        db.customReminderDao().deleteAll()
        if (parsedReminders.isNotEmpty()) {
            db.customReminderDao().insertAll(parsedReminders)
        }

        // Settings
        root.optJSONObject("settings")?.let { s ->
            repository.updateSettings {
                UserSettings(
                    themeMode = runCatching { ThemeMode.valueOf(s.optString("themeMode")) }
                        .getOrDefault(ThemeMode.DARK),
                    dailyGoalMinutes = s.optInt("dailyGoalMinutes", 285).coerceIn(30, 960),
                    notificationsEnabled = s.optBoolean("notificationsEnabled", true),
                    notifyBefore5Min = s.optBoolean("notifyBefore5Min", true),
                    notifySessionStart = s.optBoolean("notifySessionStart", true),
                    notifySessionEnd = s.optBoolean("notifySessionEnd", true),
                    notifyBreakUpcoming = s.optBoolean("notifyBreakUpcoming", true),
                    notifyBreakEnd = s.optBoolean("notifyBreakEnd", true),
                    notifyNapComplete = s.optBoolean("notifyNapComplete", true),
                    notifyNextSubject = s.optBoolean("notifyNextSubject", true),
                    soundEnabled = s.optBoolean("soundEnabled", true),
                    vibrationEnabled = s.optBoolean("vibrationEnabled", true),
                    soundProfile = runCatching { SoundProfile.valueOf(s.optString("soundProfile")) }
                        .getOrDefault(SoundProfile.DEFAULT),
                    onboardingPermissionAsked = true,
                    autoExecutionEnabled = s.optBoolean("autoExecutionEnabled", true),
                    firstActivationDateKey = s.optString("firstActivationDateKey", ""),
                    autoRotateTopicsEnabled = s.optBoolean("autoRotateTopicsEnabled", true),
                    sundayMockEnabled = s.optBoolean("sundayMockEnabled", true),
                    notifyDailyActivation = s.optBoolean("notifyDailyActivation", true)
                )
            }
        }

        "Restored ${parsedSessions.size} sessions, ${parsedSubjects.size} subjects, ${parsedLogs.size} logs, and ${parsedReminders.size} reminders."
    }
}
