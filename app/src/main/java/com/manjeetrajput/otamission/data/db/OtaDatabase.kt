package com.manjeetrajput.otamission.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.manjeetrajput.otamission.data.dao.CustomReminderDao
import com.manjeetrajput.otamission.data.dao.NotificationDeliveryDao
import com.manjeetrajput.otamission.data.dao.NotificationLogDao
import com.manjeetrajput.otamission.data.dao.PlannedSessionDao
import com.manjeetrajput.otamission.data.dao.StudyLogDao
import com.manjeetrajput.otamission.data.dao.SubjectDao
import com.manjeetrajput.otamission.data.dao.TimetableSessionDao
import com.manjeetrajput.otamission.data.entity.CustomReminderEntity
import com.manjeetrajput.otamission.data.entity.NotificationDeliveryEntity
import com.manjeetrajput.otamission.data.entity.NotificationLogEntity
import com.manjeetrajput.otamission.data.entity.PlannedSessionEntity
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
        NotificationLogEntity::class,
        PlannedSessionEntity::class,
        NotificationDeliveryEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class OtaDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun timetableSessionDao(): TimetableSessionDao
    abstract fun studyLogDao(): StudyLogDao
    abstract fun customReminderDao(): CustomReminderDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun plannedSessionDao(): PlannedSessionDao
    abstract fun notificationDeliveryDao(): NotificationDeliveryDao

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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `planned_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `planKey` TEXT NOT NULL,
                        `sessionId` INTEGER,
                        `title` TEXT NOT NULL,
                        `assignedSubject` TEXT NOT NULL,
                        `assignedTopic` TEXT NOT NULL,
                        `taskTarget` TEXT NOT NULL,
                        `sessionType` TEXT NOT NULL,
                        `startMinutes` INTEGER NOT NULL,
                        `endMinutes` INTEGER NOT NULL,
                        `isSundayMock` INTEGER NOT NULL,
                        `activationRecordedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_planned_sessions_dateKey_planKey` ON `planned_sessions` (`dateKey`, `planKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_planned_sessions_dateKey` ON `planned_sessions` (`dateKey`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_deliveries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dedupKey` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `assignedSubject` TEXT NOT NULL,
                        `assignedTopic` TEXT NOT NULL,
                        `taskTarget` TEXT NOT NULL,
                        `timeRange` TEXT NOT NULL,
                        `deliveredAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notification_deliveries_dateKey` ON `notification_deliveries` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notification_deliveries_dedupKey` ON `notification_deliveries` (`dedupKey`)"
                )
            }
        }

        fun getInstance(context: Context): OtaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OtaDatabase::class.java,
                    "ota_mission.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
