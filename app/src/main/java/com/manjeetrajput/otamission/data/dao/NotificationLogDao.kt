package com.manjeetrajput.otamission.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.manjeetrajput.otamission.data.entity.NotificationLogEntity

@Dao
interface NotificationLogDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entry: NotificationLogEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM notification_logs WHERE dedupKey = :dedupKey)")
    suspend fun exists(dedupKey: String): Boolean

    @Query("DELETE FROM notification_logs WHERE firedAtMillis < :olderThanMillis")
    suspend fun pruneOlderThan(olderThanMillis: Long)
}
