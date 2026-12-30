package com.manjeetrajput.otamission.data.model

enum class SessionType(val label: String) {
    STUDY("Study"),
    SHORT_BREAK("Short Break"),
    LUNCH_NAP("Lunch + Nap")
}

enum class SessionStatus(val label: String) {
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    MANUAL_COMPLETED("Completed (Manual)"),
    MISSED("Missed")
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

enum class ThemeMode(val label: String) {
    DARK("Tactical Dark"),
    LIGHT("Field Light"),
    SYSTEM("System Default")
}

enum class SoundProfile(val label: String) {
    DEFAULT("Standard Alert"),
    HIGH_PRIORITY("High Alert"),
    SILENT("Silent (Visual Only)")
}

enum class SubjectCategory(val label: String) {
    ENGLISH("English"),
    GK("General Knowledge"),
    REVISION("Revision & PYQ"),
    BREAK("Recovery"),
    OTHER("Custom")
}
