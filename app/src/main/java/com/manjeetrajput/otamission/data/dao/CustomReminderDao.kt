package com.manjeetrajput.otamission.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomReminderDao {
    @Query("SELECT * FROM custom_reminders ORDER BY isEnabled DESC, timeMinutes ASC")
    fun observeAll(): Flow<List<CustomReminderEntity>>

    @Query("SELECT * FROM custom_reminders")
    suspend fun getAll(): List<CustomReminderEntity>

    @Query("SELECT * FROM custom_reminders WHERE isEnabled = 1")
    suspend fun getEnabled(): List<CustomReminderEntity>

    @Query("SELECT * FROM custom_reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: CustomReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<CustomReminderEntity>)

    @Update
    suspend fun update(reminder: CustomReminderEntity)

    @Delete
    suspend fun delete(reminder: CustomReminderEntity)

    @Query("DELETE FROM custom_reminders")
    suspend fun deleteAll()
}
