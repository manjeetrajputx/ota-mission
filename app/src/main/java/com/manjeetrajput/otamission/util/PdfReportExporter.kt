package com.manjeetrajput.otamission.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.manjeetrajput.otamission.data.repo.OtaRepository
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

object PdfReportExporter {

    private const val PAGE_WIDTH = 595  // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 38f

    suspend fun generateReportBytes(repository: OtaRepository): ByteArray {
        val today = LocalDate.now()
        val sessions = repository.getAllSessions()
        val allLogs = repository.getAllLogs()
        val settings = repository.getSettings()

        val daily = AnalyticsCalculator.computeDaily(today, sessions, allLogs, settings.dailyGoalMinutes)
        val weekly = AnalyticsCalculator.computeWeekly(today, sessions, allLogs, settings.dailyGoalMinutes)
        val monthly = AnalyticsCalculator.computeMonthly(today, allLogs)

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val olivePaint = Paint().apply {
            color = Color.parseColor("#4B6329")
            style = Paint.Style.FILL
        }
        val brassPaint = Paint().apply {
            color = Color.parseColor("#C5A55A")
            style = Paint.Style.FILL
        }
        val cardPaint = Paint().apply {
            color = Color.parseColor("#F4F5EF")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD1C2")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#E8DFC5")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#2E3D19")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E241E")
            textSize = 10f
            isAntiAlias = true
        }
        val bodyBoldPaint = Paint().apply {
            color = Color.parseColor("#1E241E")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#5C665A")
            textSize = 9f
            isAntiAlias = true
        }

        // Header Banner
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, olivePaint)
        canvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 96f, brassPaint)
        canvas.drawText("OTA MISSION – CDS PREPARATION REPORT", MARGIN, 42f, titlePaint)
        canvas.drawText("CADET: MANJEET RAJPUT   |   GENERATED: ${today}", MARGIN, 64f, subtitlePaint)
        canvas.drawText("Daily Goal: ${TimeUtils.formatMinutesShort(settings.dailyGoalMinutes)}   |   Offline Tactical Study Log", MARGIN, 80f, mutedPaint.apply { color = Color.parseColor("#D6DFCC") })
        mutedPaint.color = Color.parseColor("#5C665A")

        var y = 122f

        // Summary KPI cards row
        val boxW = (PAGE_WIDTH - MARGIN * 2 - 24f) / 3f
        drawKpiBox(
            canvas, MARGIN, y, boxW, 64f, cardPaint, borderPaint, mutedPaint, bodyBoldPaint,
            "TODAY (${daily.dateKey})",
            TimeUtils.formatHoursMinutes(daily.actualSeconds),
            "${daily.completionPercent}% • ${daily.completedSessions} done / ${daily.missedSessions} missed"
        )
        drawKpiBox(
            canvas, MARGIN + boxW + 12f, y, boxW, 64f, cardPaint, borderPaint, mutedPaint, bodyBoldPaint,
            "LAST 7 DAYS",
            TimeUtils.formatHoursMinutes(weekly.totalActualSeconds),
            "Consistency: ${weekly.consistencyPercent}% • ${weekly.completedSessions} done"
        )
        drawKpiBox(
            canvas, MARGIN + (boxW + 12f) * 2, y, boxW, 64f, cardPaint, borderPaint, mutedPaint, bodyBoldPaint,
            monthly.monthLabel.uppercase(),
            TimeUtils.formatHoursMinutes(monthly.totalActualSeconds),
            "Streak: ${monthly.currentStreakDays}d (Best ${monthly.bestStreakDays}d)"
        )
        y += 88f

        // Weekly 7-Day Progress Table
        canvas.drawText("7-DAY PROGRESS BREAKDOWN", MARGIN, y, sectionPaint)
        y += 12f
        val barAreaLeft = MARGIN
        val barAreaW = PAGE_WIDTH - MARGIN * 2
        val maxMin = (weekly.dailyPoints.maxOfOrNull { maxOf(it.actualMinutes, it.plannedMinutes) } ?: 60).coerceAtLeast(60)
        canvas.drawRect(barAreaLeft, y, barAreaLeft + barAreaW, y + 112f, cardPaint)
        canvas.drawRect(barAreaLeft, y, barAreaLeft + barAreaW, y + 112f, borderPaint)

        val colW = barAreaW / 7f
        val barMaxH = 68f
        val baseline = y + 86f
        weekly.dailyPoints.forEachIndexed { idx, pt ->
            val cx = barAreaLeft + colW * idx + colW / 2f
            val pH = (pt.plannedMinutes.toFloat() / maxMin) * barMaxH
            val aH = (pt.actualMinutes.toFloat() / maxMin) * barMaxH

            // Planned background bar
            canvas.drawRect(
                cx - 14f, baseline - pH, cx + 14f, baseline,
                Paint().apply { color = Color.parseColor("#DDE2D6") }
            )
            // Actual olive bar
            canvas.drawRect(
                cx - 10f, baseline - aH, cx + 10f, baseline,
                olivePaint
            )
            val valTxt = "${pt.actualMinutes}m"
            canvas.drawText(valTxt, cx - mutedPaint.measureText(valTxt) / 2f, baseline - maxOf(aH, 4f) - 4f, mutedPaint)
            canvas.drawText(pt.dayLabel, cx - bodyBoldPaint.measureText(pt.dayLabel) / 2f, baseline + 16f, bodyBoldPaint)
        }
        y += 136f

        // Subject-Wise Performance (Monthly)
        canvas.drawText("SUBJECT-WISE STUDY STATISTICS (${monthly.monthLabel.uppercase()})", MARGIN, y, sectionPaint)
        y += 16f
        if (monthly.subjectStats.isEmpty()) {
            canvas.drawText("No completed sessions recorded for this month yet.", MARGIN, y + 4f, mutedPaint)
            y += 26f
        } else {
            monthly.subjectStats.take(8).forEach { stat ->
                canvas.drawText(stat.subjectName, MARGIN, y, bodyBoldPaint)
                val rightLabel = "${TimeUtils.formatHoursMinutes(stat.actualSeconds)}  (${stat.sharePercent}% • ${stat.sessionsCompleted} sessions)"
                canvas.drawText(rightLabel, PAGE_WIDTH - MARGIN - bodyPaint.measureText(rightLabel), y, bodyPaint)
                y += 6f
                val trackW = PAGE_WIDTH - MARGIN * 2
                canvas.drawRect(MARGIN, y, MARGIN + trackW, y + 7f, Paint().apply { color = Color.parseColor("#DDE2D6") })
                canvas.drawRect(MARGIN, y, MARGIN + (trackW * stat.sharePercent / 100f), y + 7f, olivePaint)
                y += 20f
            }
        }
        y += 10f

        // Daily Timetable Overview
        canvas.drawText("ACTIVE TIMETABLE CONFIGURATION", MARGIN, y, sectionPaint)
        y += 16f
        sessions.sortedBy { it.startMinutes }.take(10).forEach { s ->
            val line = "${TimeUtils.formatTimeRange(s.startMinutes, s.endMinutes)}   |   ${s.title} (${s.durationMinutes} min)   [${s.sessionType.label}]"
            canvas.drawText(line, MARGIN, y, bodyPaint)
            y += 15f
        }

        // Footer
        canvas.drawLine(MARGIN, PAGE_HEIGHT - 42f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 42f, borderPaint)
        canvas.drawText(
            "OTA MISSION – MANJEET RAJPUT  •  CDS OTA Personal Study Management System  •  100% Offline",
            MARGIN,
            PAGE_HEIGHT - 24f,
            mutedPaint
        )

        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    suspend fun saveReportToCache(context: Context, repository: OtaRepository): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "OTA_MISSION_Report_${TimeUtils.todayKey()}.pdf")
        val bytes = generateReportBytes(repository)
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    private fun drawKpiBox(
        canvas: android.graphics.Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        bg: Paint,
        border: Paint,
        labelPaint: Paint,
        valuePaint: Paint,
        label: String,
        value: String,
        sub: String
    ) {
        canvas.drawRect(x, y, x + w, y + h, bg)
        canvas.drawRect(x, y, x + w, y + h, border)
        canvas.drawText(label, x + 10f, y + 17f, labelPaint)
        val bigPaint = Paint(valuePaint).apply { textSize = 18f; color = Color.parseColor("#2E3D19") }
        canvas.drawText(value, x + 10f, y + 40f, bigPaint)
        canvas.drawText(sub, x + 10f, y + 55f, labelPaint)
    }
}
