package com.manjeetrajput.otamission.data.db

import androidx.room.TypeConverter
import com.manjeetrajput.otamission.data.model.SessionStatus
import com.manjeetrajput.otamission.data.model.SessionType

class Converters {
    @TypeConverter
    fun fromSessionType(value: SessionType): String = value.name

    @TypeConverter
    fun toSessionType(value: String): SessionType =
        runCatching { SessionType.valueOf(value) }.getOrDefault(SessionType.STUDY)

    @TypeConverter
    fun fromSessionStatus(value: SessionStatus): String = value.name

    @TypeConverter
    fun toSessionStatus(value: String): SessionStatus =
        runCatching { SessionStatus.valueOf(value) }.getOrDefault(SessionStatus.COMPLETED)
}
