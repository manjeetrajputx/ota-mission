package com.manjeetrajput.otamission.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey
    val dedupKey: String,
    val firedAtMillis: Long = System.currentTimeMillis()
)
