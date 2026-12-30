# OTA MISSION – MANJEET RAJPUT

A complete, offline-first, military-inspired Android study planner engineered specifically for **CDS OTA preparation**.

## Download APK (v1.1.0 – Latest)

- **Direct Download (v1.1.0):** [OTA-MISSION-v1.1.0-debug.apk](https://github.com/manjeetrajputx/ota-mission/raw/main/releases/OTA-MISSION-v1.1.0-debug.apk) (18 MB, Android 8.0+)
- **SHA-256 (v1.1.0):** `9df2b8ae595c6371772b1ca3e4f801a5ee476f8572a7b609a1635806e64acc85`
- **Previous Release (v1.0.0):** [OTA-MISSION-v1.0.0-debug.apk](https://github.com/manjeetrajputx/ota-mission/raw/main/releases/OTA-MISSION-v1.0.0-debug.apk)

## Full Automatic Study Execution Mode (New in v1.1.0)

- Automatically sets first activation date to the **next calendar day** after initial setup (configurable in **Settings**).
- Auto-activates the daily timetable at **10:30 AM** every day offline without opening the app.
- Schedules **5-minute advance warnings**, **exact session start alerts** (with Subject, Start/End Time, Duration, Today's Topic, and Question Target), and **completion + next-session announcements** 3 days ahead.
- **Weekly GK Rotation (Mon–Sat):** History (Ancient/Medieval), Geography, Indian Polity, General Science, History (Modern India), Economy/Defence & Static GK.
- **Auto Topic & PYQ Targets:** Rotates English Grammar topics, English Lecture drills, Current Affairs themes, and CDS PYQ practice sets daily.
- **Sunday CDS OTA Mock Test Mode:** Automatically schedules English Paper (10:30 AM), Lunch/Reset (12:30 PM), GK Paper (1:30 PM), and Analysis & Error Log (3:30 PM).
- **Planned vs Actual Separation:** Auto-planned sessions (`planned_sessions`) and notification delivery history (`notification_deliveries`) are logged separately from actual user study hours (`study_logs`).
- **Full Control:** Disable automation, edit the timetable, or change activation date anytime in **Settings**.

## Overview

- **App Name:** OTA MISSION
- **Branding:** MANJEET RAJPUT
- **Platform:** Android 8.0+ (`minSdk 26`, `targetSdk 35`, `compileSdk 35`)
- **Stack:** Kotlin 2.0 • Jetpack Compose • Material 3 • MVVM • Room • DataStore • AlarmManager • WorkManager • NotificationManager
- **Offline-First:** Zero mandatory internet connection, zero paid APIs

## Four Integrated Modules

1. **Live Dashboard (`Home`)**
   - Live digital clock updating every second with date & day
   - Auto-detection of the currently active and next upcoming timetable session from device time
   - Remaining session countdown ring + Quick Start, Pause, Resume, Reset & Manual Complete controls
   - Quick Break (`15m Break`), Power Nap (`45m Lunch + Nap`), and Revision (`30m`) launchers
   - Today's total study time (including live running timer), daily goal progress, completion %, missed sessions, and rotating CDS OTA motivational messages
   - Interactive Today's Order of Battle checklist

2. **Smart Study Timer (`TimerEngine` + `TimerForegroundService`)**
   - Timestamp-based elapsed & remaining time calculation persisted in DataStore
   - Survives screen navigation, backgrounding, app restarts, and device reboots
   - Persistent foreground countdown notification with `Pause`, `Resume`, and `Reset` buttons
   - Exact `AlarmManager` completion trigger (`TimerCompleteReceiver`) for automatic completion even in Doze mode
   - Tracks planned vs actual study durations directly in Room `study_logs`

3. **Smart Notification System (`AlarmScheduler` + `NotificationHelper` + `AlarmReceiver`)**
   - All 7 notification types with individual enable/disable toggles:
     1. 5 minutes before a study session
     2. Session start (with quick `Start Session` action)
     3. Session end
     4. Upcoming break / lunch warning
     5. Short break end
     6. Lunch + Nap completion
     7. Next subject reminder
   - Android 13+ `POST_NOTIFICATIONS` and Android 12+ `SCHEDULE_EXACT_ALARM` permission health checks
   - Deduplication persisted in Room `notification_logs` to prevent duplicate alerts
   - Automatic rescheduling on boot (`BOOT_COMPLETED`), app update, timezone change, time change, and midnight rollover (`BootAndTimeChangeReceiver`)
   - Custom sound profile (`Standard`, `High Alert`, `Silent`) and vibration toggles
   - Built-in **Send Test Notification** button in Settings

4. **Study Analytics (`Analytics`)**
   - **Daily:** Planned vs actual study time, completed & missed counts, completion %, subject breakdown, and full session log
   - **Weekly:** Custom Canvas 7-day progress bar chart, consistency %, weekly totals, and subject statistics
   - **Monthly:** Total study hours, active days calendar heatmap, current & best study streaks, and subject performance
   - **PDF Report Export:** Generates styled offline A4 PDF reports using Android's native `PdfDocument` API (Save via SAF or Share via `FileProvider`)

## Default CDS OTA Timetable

| Time | Session | Type |
| --- | --- | --- |
| 10:30 AM – 11:00 AM | English Grammar | Study (30m) |
| 11:00 AM – 12:00 PM | English Lecture | Study (60m) |
| 12:00 PM – 12:15 PM | Short Break | Break (15m) |
| 12:15 PM – 01:15 PM | General Knowledge | Study (60m) |
| 01:15 PM – 02:00 PM | Lunch + Nap | Recovery (45m) |
| 02:00 PM – 03:00 PM | GK + Current Affairs | Study (60m) |
| 03:00 PM – 03:15 PM | Short Break | Break (15m) |
| 03:15 PM – 04:00 PM | PYQ + Revision | Study (45m) |

All sessions can be **added, edited, deleted, toggled, filtered by weekday, reordered (move up/down), or restored to default**. Includes pre-seeded CDS OTA subjects, custom subject creation, and custom repeating reminders.

## Additional Features

- **Daily Study Goal** slider and quick presets (`3h`, `4h 45m`, `6h`, `8h`)
- **Theme Mode:** Tactical Dark (default olive green + charcoal), Field Light, and System Default
- **Backup & Restore:** Full offline JSON export/import via Storage Access Framework
- **Reset Today's Progress:** Clears today's dashboard completion without deleting historical Room analytics records
- **WorkManager Maintenance (`StudyMaintenanceWorker`):** Battery-efficient periodic check (every 30 min) for missed sessions and alarm sync

## Build Instructions

### Requirements
- JDK 17+ (tested with OpenJDK 21)
- Android SDK Platform 35 & Build-Tools 35.0.0
- Gradle 8.8 (included via wrapper `./gradlew`)

### Build Debug APK & Run Unit Tests

```bash
cd OtaMission
./gradlew testDebugUnitTest assembleDebug
```

Output APK location:
```
app/build/outputs/apk/debug/app-debug.apk
```

Install on a connected Android phone (USB debugging enabled):
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Project Structure

```
OtaMission/
├── app/src/main/java/com/manjeetrajput/otamission/
│   ├── OtaMissionApp.kt                # Application bootstrap
│   ├── MainActivity.kt                 # Compose scaffold & 4-tab navigation
│   ├── data/
│   │   ├── db/                         # OtaDatabase, Converters, DefaultSeedData
│   │   ├── entity/                     # Subject, TimetableSession, StudyLog, CustomReminder, NotificationLog
│   │   ├── dao/                        # Room DAOs
│   │   ├── model/                      # Domain enums
│   │   ├── prefs/                      # DataStore preferences & PersistedTimerState
│   │   └── repo/                       # Unified OtaRepository
│   ├── service/                        # TimerEngine & TimerForegroundService
│   ├── notification/                   # NotificationHelper, AlarmScheduler, BroadcastReceivers
│   ├── worker/                         # StudyMaintenanceWorker (WorkManager)
│   ├── util/                           # TimeUtils, AnalyticsCalculator, BackupManager, PdfReportExporter, MotivationProvider
│   └── ui/
│       ├── theme/                      # Military olive/charcoal Material 3 theme
│       ├── components/                 # Reusable tactical Compose widgets
│       ├── home/                       # Live Dashboard & Smart Timer UI
│       ├── timetable/                  # Schedule CRUD, Reorder, Subjects, Reminders UI
│       ├── analytics/                  # Daily, Weekly Canvas Chart, Monthly Heatmap UI
│       ├── settings/                   # Permissions, Alerts, Backup, PDF, Goal, Theme UI
│       └── OtaViewModel.kt             # Shared MVVM ViewModel
└── app/src/test/java/com/manjeetrajput/otamission/
    └── OtaMissionUnitTest.kt           # Unit tests for schedule, timer math & analytics
```
