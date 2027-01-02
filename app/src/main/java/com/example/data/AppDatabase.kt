package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

import com.example.insights.InsightDailySnapshotEntity
import com.example.insights.InsightFocusSessionEntity
import com.example.insights.InsightImpulseEventEntity
import com.example.insights.PersonalInsightsDao

@Database(
    entities = [
        AppLimitEntity::class,
        GoalEntity::class,
        GoalLogEntity::class,
        FocusSessionEntity::class,
        DisciplineEventEntity::class,
        DailyInsightSummaryEntity::class,
        InsightFocusSessionEntity::class,
        InsightImpulseEventEntity::class,
        InsightDailySnapshotEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appLimitDao(): AppLimitDao
    abstract fun goalDao(): GoalDao
    abstract fun insightsDao(): InsightsDao
    abstract fun personalInsightsDao(): PersonalInsightsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_limits ADD COLUMN lockExpirationTimestamp INTEGER")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_limits ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `isEmoji` INTEGER NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `reminderHour` INTEGER NOT NULL,
                        `reminderMinute` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_logs` (
                        `goalId` INTEGER NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        PRIMARY KEY(`goalId`, `epochDay`),
                        FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_logs_goalId` ON `goal_logs` (`goalId`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `startTimeMillis` INTEGER NOT NULL,
                        `endTimeMillis` INTEGER NOT NULL,
                        `plannedMinutes` INTEGER NOT NULL,
                        `actualSeconds` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `timeBucket` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_epochDay` ON `focus_sessions` (`epochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `discipline_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `sourceName` TEXT NOT NULL,
                        `timeBucket` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_discipline_events_epochDay` ON `discipline_events` (`epochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_insight_summaries` (
                        `epochDay` INTEGER NOT NULL,
                        `totalScreenTimeMillis` INTEGER NOT NULL,
                        `restrictedScreenTimeMillis` INTEGER NOT NULL,
                        `productiveScreenTimeMillis` INTEGER NOT NULL,
                        `otherScreenTimeMillis` INTEGER NOT NULL,
                        `phonePickups` INTEGER NOT NULL,
                        `totalAppOpens` INTEGER NOT NULL,
                        `bucketMorningMillis` INTEGER NOT NULL,
                        `bucketAfternoonMillis` INTEGER NOT NULL,
                        `bucketEveningMillis` INTEGER NOT NULL,
                        `bucketNightMillis` INTEGER NOT NULL,
                        `topAppsJson` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`epochDay`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `insight_focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `startTimestampMs` INTEGER NOT NULL,
                        `endTimestampMs` INTEGER NOT NULL,
                        `localDateKey` TEXT NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `plannedDurationMin` INTEGER NOT NULL,
                        `actualFocusedMin` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_insight_focus_sessions_localDateKey` ON `insight_focus_sessions` (`localDateKey`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_insight_focus_sessions_startTimestampMs` ON `insight_focus_sessions` (`startTimestampMs`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `insight_impulse_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `localDateKey` TEXT NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `hourOfDay` INTEGER NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_insight_impulse_events_localDateKey` ON `insight_impulse_events` (`localDateKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `insight_daily_snapshots` (
                        `localDateKey` TEXT NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `totalFocusMin` INTEGER NOT NULL,
                        `completedSessions` INTEGER NOT NULL,
                        `abandonedSessions` INTEGER NOT NULL,
                        `goalsCompletedCount` INTEGER NOT NULL,
                        `goalsScheduledCount` INTEGER NOT NULL,
                        `limitOverrunCount` INTEGER NOT NULL,
                        `blockedOpenCount` INTEGER NOT NULL,
                        `tempUnlockCount` INTEGER NOT NULL,
                        `heartsSpentCount` INTEGER NOT NULL,
                        PRIMARY KEY(`localDateKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
