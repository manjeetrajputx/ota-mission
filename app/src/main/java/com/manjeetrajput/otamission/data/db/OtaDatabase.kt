package com.manjeetrajput.otamission.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.manjeetrajput.otamission.data.dao.CustomReminderDao
import com.manjeetrajput.otamission.data.dao.NotificationLogDao
import com.manjeetrajput.otamission.data.dao.StudyLogDao
import com.manjeetrajput.otamission.data.dao.SubjectDao
import com.manjeetrajput.otamission.data.dao.TimetableSessionDao
import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import com.manjeetrajput.otamission.data.entity.NotificationLogEntity
import com.manjeetrajput.otamission.data.entity.StudyLogEntity
import com.manjeetrajput.otamission.data.entity.SubjectEntity
import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        SubjectEntity::class,
        TimetableSessionEntity::class,
        StudyLogEntity::class,
        CustomReminderEntity::class,
        NotificationLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class OtaDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun timetableSessionDao(): TimetableSessionDao
    abstract fun studyLogDao(): StudyLogDao
    abstract fun customReminderDao(): CustomReminderDao
    abstract fun notificationLogDao(): NotificationLogDao

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            if (subjectDao().getAll().isEmpty()) {
                subjectDao().insertAll(DefaultSeedData.defaultSubjects())
            }
            if (timetableSessionDao().getAll().isEmpty()) {
                val map = subjectDao().getAll().associate { it.name to it.id }
                timetableSessionDao().insertAll(DefaultSeedData.defaultSessions(map))
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: OtaDatabase? = null
        private val seedMutex = Mutex()

        fun getInstance(context: Context): OtaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OtaDatabase::class.java,
                    "ota_mission.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
