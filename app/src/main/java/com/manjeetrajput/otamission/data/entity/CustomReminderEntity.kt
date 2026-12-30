package com.manjeetrajput.otamission.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_reminders")
data class CustomReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val message: String,
    val timeMinutes: Int,        // Used for repeating reminders
    val daysMask: Int = 127,     // Mon=1 .. Sun=64
    val triggerTimeMillis: Long = 0L, // Used for one-time reminders
    val isRepeating: Boolean = true,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
