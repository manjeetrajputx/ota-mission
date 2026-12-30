package com.manjeetrajput.otamission.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TimetableSessionDao {
    @Query("SELECT * FROM timetable_sessions ORDER BY sortOrder ASC, startMinutes ASC")
    fun observeAll(): Flow<List<TimetableSessionEntity>>

    @Query("SELECT * FROM timetable_sessions ORDER BY sortOrder ASC, startMinutes ASC")
    suspend fun getAll(): List<TimetableSessionEntity>

    @Query("SELECT * FROM timetable_sessions WHERE isEnabled = 1 ORDER BY startMinutes ASC, sortOrder ASC")
    suspend fun getEnabled(): List<TimetableSessionEntity>

    @Query("SELECT * FROM timetable_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TimetableSessionEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM timetable_sessions")
    suspend fun getNextSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: TimetableSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<TimetableSessionEntity>): List<Long>

    @Update
    suspend fun update(session: TimetableSessionEntity)

    @Update
    suspend fun updateAll(sessions: List<TimetableSessionEntity>)

    @Delete
    suspend fun delete(session: TimetableSessionEntity)

    @Query("DELETE FROM timetable_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM timetable_sessions")
    suspend fun deleteAll()
}
