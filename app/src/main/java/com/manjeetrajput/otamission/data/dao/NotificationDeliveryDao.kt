package com.manjeetrajput.otamission.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.manjeetrajput.otamission.data.entity.NotificationDeliveryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDeliveryDao {
    @Query("SELECT * FROM notification_deliveries WHERE dateKey = :dateKey ORDER BY deliveredAtMillis DESC")
    fun observeForDate(dateKey: String): Flow<List<NotificationDeliveryEntity>>

    @Query("SELECT * FROM notification_deliveries ORDER BY deliveredAtMillis DESC LIMIT 100")
    fun observeRecent(): Flow<List<NotificationDeliveryEntity>>

    @Query("SELECT * FROM notification_deliveries ORDER BY deliveredAtMillis DESC LIMIT 100")
    suspend fun getRecent(): List<NotificationDeliveryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: NotificationDeliveryEntity): Long

    @Query("DELETE FROM notification_deliveries WHERE deliveredAtMillis < :olderThanMillis")
    suspend fun pruneOlderThan(olderThanMillis: Long)
}
