package com.manjeetrajput.otamission.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.manjeetrajput.otamission.data.entity.PlannedSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannedSessionDao {
    @Query("SELECT * FROM planned_sessions WHERE dateKey = :dateKey ORDER BY startMinutes ASC")
    fun observeForDate(dateKey: String): Flow<List<PlannedSessionEntity>>

    @Query("SELECT * FROM planned_sessions WHERE dateKey = :dateKey ORDER BY startMinutes ASC")
    suspend fun getForDate(dateKey: String): List<PlannedSessionEntity>

    @Query("SELECT * FROM planned_sessions ORDER BY dateKey DESC, startMinutes ASC LIMIT 200")
    suspend fun getRecent(): List<PlannedSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<PlannedSessionEntity>)

    @Query("DELETE FROM planned_sessions WHERE dateKey = :dateKey")
    suspend fun deleteForDate(dateKey: String)

    @Query("DELETE FROM planned_sessions WHERE dateKey < :cutoffDateKey")
    suspend fun pruneOlderThan(cutoffDateKey: String)
}
