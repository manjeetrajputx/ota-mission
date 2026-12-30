package com.manjeetrajput.otamission.util

import java.time.LocalDate

object MotivationProvider {
    private val messages = listOf(
        "Discipline today earns the olive green tomorrow. Execute the plan.",
        "Every completed hour brings Officer Manjeet Rajput closer to OTA Chennai.",
        "Consistency beats intensity. Show up on time, every single slot.",
        "No excuses. Read the concept, drill the PYQ, lock the score.",
        "Officers do not wait for motivation — they run on standard operating procedure.",
        "Small tactical wins every hour win the CDS written examination.",
        "Focus on accuracy, guard your breaks, and finish what you start.",
        "Hard prep in silence. Commissioned glory in uniform.",
        "Your timetable is your order of battle. Hold the line for this session.",
        "Revision turns effort into rank. Trust the process and stay steady."
    )

    fun messageForSlot(dayOfYear: Int, slotIndex: Int): String {
        val idx = ((dayOfYear + slotIndex) % messages.size + messages.size) % messages.size
        return messages[idx]
    }

    fun dailyMessage(date: LocalDate = LocalDate.now()): String =
        messageForSlot(date.dayOfYear, 0)
}
