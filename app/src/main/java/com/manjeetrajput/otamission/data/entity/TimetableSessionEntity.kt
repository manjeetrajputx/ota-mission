package com.manjeetrajput.otamission.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.manjeetrajput.otamission.data.model.SessionType

@Entity(
    tableName = "timetable_sessions",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("sortOrder")]
)
data class TimetableSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val subjectId: Long? = null,
    val subjectName: String,
    val sessionType: SessionType = SessionType.STUDY,
    val startMinutes: Int, // Minutes from midnight (0..1439)
    val endMinutes: Int,   // Minutes from midnight (1..1440)
    val daysMask: Int = ALL_DAYS_MASK, // Bit 0 = Mon .. Bit 6 = Sun
    val sortOrder: Int = 0,
    val isEnabled: Boolean = true,
    val notes: String = ""
) {
    val durationMinutes: Int
        get() = (endMinutes - startMinutes).coerceAtLeast(1)

    val durationSeconds: Int
        get() = durationMinutes * 60

    companion object {
        const val ALL_DAYS_MASK = 0b1111111 // 127
    }
}
