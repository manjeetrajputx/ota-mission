package com.manjeetrajput.otamission.data.db

import com.manjeetrajput.otamission.data.entity.SubjectEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionType
import com.manjeetrajput.otamission.data.model.SubjectCategory

object DefaultSeedData {

    fun defaultSubjects(): List<SubjectEntity> = listOf(
        SubjectEntity(name = "English Grammar", category = SubjectCategory.ENGLISH.name, colorHex = "#6E8B3D", isDefault = true),
        SubjectEntity(name = "English Vocabulary", category = SubjectCategory.ENGLISH.name, colorHex = "#7FA048", isDefault = true),
        SubjectEntity(name = "English Lecture", category = SubjectCategory.ENGLISH.name, colorHex = "#8FB359", isDefault = true),
        SubjectEntity(name = "English PYQ", category = SubjectCategory.ENGLISH.name, colorHex = "#5A7532", isDefault = true),
        SubjectEntity(name = "History", category = SubjectCategory.GK.name, colorHex = "#C5A55A", isDefault = true),
        SubjectEntity(name = "Geography", category = SubjectCategory.GK.name, colorHex = "#5E8C7F", isDefault = true),
        SubjectEntity(name = "Indian Polity", category = SubjectCategory.GK.name, colorHex = "#B5844A", isDefault = true),
        SubjectEntity(name = "General Science", category = SubjectCategory.GK.name, colorHex = "#6B8FA3", isDefault = true),
        SubjectEntity(name = "General Knowledge", category = SubjectCategory.GK.name, colorHex = "#A39154", isDefault = true),
        SubjectEntity(name = "Current Affairs", category = SubjectCategory.GK.name, colorHex = "#D99130", isDefault = true),
        SubjectEntity(name = "CDS Previous Year Questions", category = SubjectCategory.REVISION.name, colorHex = "#8E7A9C", isDefault = true),
        SubjectEntity(name = "PYQ + Revision", category = SubjectCategory.REVISION.name, colorHex = "#7F946E", isDefault = true),
        SubjectEntity(name = "Revision", category = SubjectCategory.REVISION.name, colorHex = "#6D8266", isDefault = true),
        SubjectEntity(name = "Short Break", category = SubjectCategory.BREAK.name, colorHex = "#566358", isDefault = true),
        SubjectEntity(name = "Lunch + Nap", category = SubjectCategory.BREAK.name, colorHex = "#4E5B52", isDefault = true)
    )

    /**
     * Exact default CDS OTA timetable requested for Manjeet Rajput:
     * 10:30 AM – 11:00 AM  English Grammar
     * 11:00 AM – 12:00 PM  English Lecture
     * 12:00 PM – 12:15 PM  Short Break
     * 12:15 PM – 01:15 PM  General Knowledge
     * 01:15 PM – 02:00 PM  Lunch + Nap
     * 02:00 PM – 03:00 PM  GK + Current Affairs
     * 03:00 PM – 03:15 PM  Short Break
     * 03:15 PM – 04:00 PM  PYQ + Revision
     */
    fun defaultSessions(subjectIdByName: Map<String, Long>): List<TimetableSessionEntity> = listOf(
        TimetableSessionEntity(
            title = "English Grammar",
            subjectId = subjectIdByName["English Grammar"],
            subjectName = "English Grammar",
            sessionType = SessionType.STUDY,
            startMinutes = 10 * 60 + 30,
            endMinutes = 11 * 60,
            sortOrder = 0,
            notes = "Rules, spotting errors, and sentence improvement drills"
        ),
        TimetableSessionEntity(
            title = "English Lecture",
            subjectId = subjectIdByName["English Lecture"],
            subjectName = "English Lecture",
            sessionType = SessionType.STUDY,
            startMinutes = 11 * 60,
            endMinutes = 12 * 60,
            sortOrder = 1,
            notes = "Core concept lecture + active note-making"
        ),
        TimetableSessionEntity(
            title = "Short Break",
            subjectId = subjectIdByName["Short Break"],
            subjectName = "Short Break",
            sessionType = SessionType.SHORT_BREAK,
            startMinutes = 12 * 60,
            endMinutes = 12 * 60 + 15,
            sortOrder = 2,
            notes = "Hydrate, stretch, rest eyes away from screen"
        ),
        TimetableSessionEntity(
            title = "General Knowledge",
            subjectId = subjectIdByName["General Knowledge"],
            subjectName = "General Knowledge",
            sessionType = SessionType.STUDY,
            startMinutes = 12 * 60 + 15,
            endMinutes = 13 * 60 + 15,
            sortOrder = 3,
            notes = "History / Geography / Polity / General Science rotation"
        ),
        TimetableSessionEntity(
            title = "Lunch + Nap",
            subjectId = subjectIdByName["Lunch + Nap"],
            subjectName = "Lunch + Nap",
            sessionType = SessionType.LUNCH_NAP,
            startMinutes = 13 * 60 + 15,
            endMinutes = 14 * 60,
            sortOrder = 4,
            notes = "Balanced lunch and 20-minute tactical power nap"
        ),
        TimetableSessionEntity(
            title = "GK + Current Affairs",
            subjectId = subjectIdByName["Current Affairs"],
            subjectName = "Current Affairs",
            sessionType = SessionType.STUDY,
            startMinutes = 14 * 60,
            endMinutes = 15 * 60,
            sortOrder = 5,
            notes = "Defence news, national/international updates & static GK"
        ),
        TimetableSessionEntity(
            title = "Short Break",
            subjectId = subjectIdByName["Short Break"],
            subjectName = "Short Break",
            sessionType = SessionType.SHORT_BREAK,
            startMinutes = 15 * 60,
            endMinutes = 15 * 60 + 15,
            sortOrder = 6,
            notes = "Quick reset before final PYQ push"
        ),
        TimetableSessionEntity(
            title = "PYQ + Revision",
            subjectId = subjectIdByName["PYQ + Revision"],
            subjectName = "PYQ + Revision",
            sessionType = SessionType.STUDY,
            startMinutes = 15 * 60 + 15,
            endMinutes = 16 * 60,
            sortOrder = 7,
            notes = "Timed CDS previous year questions & daily key notes recap"
        )
    )
}
