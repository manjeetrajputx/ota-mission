package com.manjeetrajput.otamission.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType

@Entity(
    tableName = "study_logs",
    foreignKeys = [
        ForeignKey(
            entity = TimetableSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("dateKey"),
        Index("sessionId"),
        Index("subjectName"),
        Index("status")
    ]
)
data class StudyLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dateKey: String, // yyyy-MM-dd
    val sessionId: Long? = null,
    val sessionTitle: String,
    val subjectName: String,
    val sessionType: SessionType = SessionType.STUDY,
    val plannedDurationSeconds: Int,
    val actualDurationSeconds: Int,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null,
    val status: SessionStatus,
    val isManual: Boolean = false,
    val scheduledStartMinutes: Int = 0,
    val scheduledEndMinutes: Int = 0,
    val isClearedFromDashboard: Boolean = false
)
