package com.manjeetrajput.otamission.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.model.SessionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyLogDao {
    @Query("SELECT * FROM study_logs WHERE dateKey = :dateKey ORDER BY startedAtMillis DESC")
    fun observeForDate(dateKey: String): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs WHERE dateKey = :dateKey AND isClearedFromDashboard = 0 ORDER BY startedAtMillis DESC")
    fun observeDashboardForDate(dateKey: String): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs WHERE dateKey = :dateKey ORDER BY startedAtMillis ASC")
    suspend fun getForDate(dateKey: String): List<StudyLogEntity>

    @Query("SELECT * FROM study_logs WHERE dateKey BETWEEN :startDate AND :endDate ORDER BY dateKey ASC, startedAtMillis ASC")
    fun observeRange(startDate: String, endDate: String): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs WHERE dateKey BETWEEN :startDate AND :endDate ORDER BY dateKey ASC, startedAtMillis ASC")
    suspend fun getRange(startDate: String, endDate: String): List<StudyLogEntity>

    @Query("SELECT * FROM study_logs ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs ORDER BY startedAtMillis ASC")
    suspend fun getAll(): List<StudyLogEntity>

    @Query("SELECT * FROM study_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StudyLogEntity?

    @Query("SELECT * FROM study_logs WHERE dateKey = :dateKey AND sessionId = :sessionId AND isClearedFromDashboard = 0 ORDER BY startedAtMillis DESC LIMIT 1")
    suspend fun getLatestForSessionOnDate(dateKey: String, sessionId: Long): StudyLogEntity?

    @Query("SELECT * FROM study_logs WHERE dateKey = :dateKey AND sessionId = :sessionId AND status IN (:statuses) LIMIT 1")
    suspend fun findBySessionAndStatus(dateKey: String, sessionId: Long, statuses: List<SessionStatus>): StudyLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: StudyLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<StudyLogEntity>)

    @Update
    suspend fun update(log: StudyLogEntity)

    @Query("UPDATE study_logs SET isClearedFromDashboard = 1 WHERE dateKey = :dateKey AND isClearedFromDashboard = 0")
    suspend fun clearDashboardForDate(dateKey: String)

    @Query("DELETE FROM study_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM study_logs")
    suspend fun deleteAll()
}
