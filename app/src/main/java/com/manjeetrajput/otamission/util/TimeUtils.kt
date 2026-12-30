package com.manjeetrajput.otamission.util

import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeUtils {

    private val DATE_KEY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val DISPLAY_DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)
    private val DISPLAY_DAY_FMT = DateTimeFormatter.ofPattern("EEEE", Locale.US)
    private val CLOCK_FMT = DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.US)
    private val SHORT_CLOCK_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun todayKey(zoneId: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.now(zoneId).format(DATE_KEY_FMT)

    fun dateKeyFor(date: LocalDate): String = date.format(DATE_KEY_FMT)

    fun dateKeyFromMillis(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().format(DATE_KEY_FMT)

    fun parseDateKey(dateKey: String): LocalDate =
        runCatching { LocalDate.parse(dateKey, DATE_KEY_FMT) }.getOrDefault(LocalDate.now())

    fun formatDisplayDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(DISPLAY_DATE_FMT)

    fun formatDisplayDay(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(DISPLAY_DAY_FMT)

    fun formatLiveClock(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(CLOCK_FMT).uppercase(Locale.US)

    fun formatMinutesOfDay(minutes: Int): String {
        val clamped = ((minutes % 1440) + 1440) % 1440
        val hour = clamped / 60
        val min = clamped % 60
        return LocalTime.of(hour, min).format(SHORT_CLOCK_FMT).uppercase(Locale.US)
    }

    fun formatTimeRange(startMinutes: Int, endMinutes: Int): String =
        "${formatMinutesOfDay(startMinutes)} – ${formatMinutesOfDay(endMinutes)}"

    fun formatCountdown(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatHoursMinutes(seconds: Int): String {
        val safeSec = seconds.coerceAtLeast(0)
        val hours = safeSec / 3600
        val minutes = (safeSec % 3600) / 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatMinutesShort(minutes: Int): String = formatHoursMinutes(minutes * 60)

    fun dayBitFor(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1) // Mon=1 .. Sun=64

    fun isScheduledOn(daysMask: Int, dayOfWeek: DayOfWeek): Boolean =
        (daysMask and dayBitFor(dayOfWeek)) != 0

    fun daysMaskLabel(daysMask: Int): String {
        if (daysMask == 127) return "Daily"
        if (daysMask == 0b0011111) return "Mon – Fri"
        if (daysMask == 0b0111111) return "Mon – Sat"
        if (daysMask == 0b1100000) return "Weekends"
        val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return names.filterIndexed { index, _ -> (daysMask and (1 shl index)) != 0 }
            .joinToString(", ")
            .ifEmpty { "None" }
    }

    fun currentMinutesOfDay(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Int {
        val time = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalTime()
        return time.hour * 60 + time.minute
    }

    fun findActiveSession(
        sessions: List<TimetableSessionEntity>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): TimetableSessionEntity? {
        val zdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val nowMin = zdt.hour * 60 + zdt.minute
        val dow = zdt.dayOfWeek
        return sessions
            .filter { it.isEnabled && isScheduledOn(it.daysMask, dow) }
            .sortedBy { it.startMinutes }
            .firstOrNull { nowMin >= it.startMinutes && nowMin < it.endMinutes }
    }

    fun findNextSession(
        sessions: List<TimetableSessionEntity>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<TimetableSessionEntity, String>? {
        val zdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val nowMin = zdt.hour * 60 + zdt.minute
        val enabled = sessions.filter { it.isEnabled }.sortedBy { it.startMinutes }
        if (enabled.isEmpty()) return null

        // Check later today
        val todayNext = enabled.firstOrNull {
            isScheduledOn(it.daysMask, zdt.dayOfWeek) && it.startMinutes > nowMin
        }
        if (todayNext != null) return todayNext to "Today"

        // Check next 7 days
        for (offset in 1..7) {
            val futureDate = zdt.toLocalDate().plusDays(offset.toLong())
            val next = enabled.firstOrNull { isScheduledOn(it.daysMask, futureDate.dayOfWeek) }
            if (next != null) {
                val label = if (offset == 1) "Tomorrow" else futureDate.dayOfWeek.name
                    .lowercase(Locale.US)
                    .replaceFirstChar { it.uppercase(Locale.US) }
                    .take(3)
                return next to label
            }
        }
        return null
    }

    fun scheduledSessionRemainingMillis(
        session: TimetableSessionEntity,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val zdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val endZdt = zdt.toLocalDate()
            .atTime((session.endMinutes / 60).coerceIn(0, 23), (session.endMinutes % 60).coerceIn(0, 59))
            .atZone(zoneId)
        val adjustedEnd = if (session.endMinutes >= 1440) {
            zdt.toLocalDate().plusDays(1).atStartOfDay(zoneId)
        } else endZdt
        return (adjustedEnd.toInstant().toEpochMilli() - nowMillis).coerceAtLeast(0L)
    }

    fun epochMillisFor(
        date: LocalDate,
        minutesOfDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val extraDays = minutesOfDay / 1440
        val remMin = ((minutesOfDay % 1440) + 1440) % 1440
        return date.plusDays(extraDays.toLong())
            .atTime(remMin / 60, remMin % 60)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }
}
