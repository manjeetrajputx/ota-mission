package com.manjeetrajput.otamission.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.manjeetrajput.otamission.data.model.SessionType

/**
 * Records every automatically scheduled daily timetable block (planned execution),
 * strictly separated from actual user study hours in [StudyLogEntity].
 */
@Entity(
    tableName = "planned_sessions",
    indices = [
        Index(value = ["dateKey", "planKey"], unique = true),
        Index("dateKey")
    ]
)
data class PlannedSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dateKey: String,
    val planKey: String, // e.g. "S_2" or "SUN_ENG_MOCK"
    val sessionId: Long? = null,
    val title: String,
    val assignedSubject: String,
    val assignedTopic: String,
    val taskTarget: String,
    val sessionType: SessionType,
    val startMinutes: Int,
    val endMinutes: Int,
    val isSundayMock: Boolean = false,
    val activationRecordedAtMillis: Long = System.currentTimeMillis()
)
