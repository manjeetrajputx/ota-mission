package com.manjeetrajput.otamission.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Audit trail of every scheduled notification delivered to the user,
 * recording event type, subject, assigned topic, target, and exact delivery timestamp.
 */
@Entity(
    tableName = "notification_deliveries",
    indices = [Index("dateKey"), Index("dedupKey")]
)
data class NotificationDeliveryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dedupKey: String,
    val dateKey: String,
    val eventType: String,
    val title: String,
    val assignedSubject: String,
    val assignedTopic: String,
    val taskTarget: String,
    val timeRange: String,
    val deliveredAtMillis: Long = System.currentTimeMillis()
)
