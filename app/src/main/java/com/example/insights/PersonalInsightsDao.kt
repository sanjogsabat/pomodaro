package com.example.insights

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalInsightsDao {

    // Focus sessions
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFocusSession(session: InsightFocusSessionEntity): Long

    @Query("SELECT * FROM insight_focus_sessions WHERE localDateKey >= :cutoffDateKey ORDER BY startTimestampMs ASC")
    fun observeFocusSessionsSince(cutoffDateKey: String): Flow<List<InsightFocusSessionEntity>>

    @Query("SELECT * FROM insight_focus_sessions WHERE localDateKey = :dateKey ORDER BY startTimestampMs ASC")
    suspend fun getFocusSessionsForDate(dateKey: String): List<InsightFocusSessionEntity>

    @Query("DELETE FROM insight_focus_sessions WHERE localDateKey < :cutoffDateKey")
    suspend fun pruneFocusSessionsOlderThan(cutoffDateKey: String): Int

    // Impulse events
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertImpulseEvent(event: InsightImpulseEventEntity): Long

    @Query("SELECT * FROM insight_impulse_events WHERE localDateKey >= :cutoffDateKey ORDER BY timestampMs ASC")
    fun observeImpulseEventsSince(cutoffDateKey: String): Flow<List<InsightImpulseEventEntity>>

    @Query("SELECT * FROM insight_impulse_events WHERE localDateKey = :dateKey ORDER BY timestampMs ASC")
    suspend fun getImpulseEventsForDate(dateKey: String): List<InsightImpulseEventEntity>

    @Query("DELETE FROM insight_impulse_events WHERE localDateKey < :cutoffDateKey")
    suspend fun pruneImpulseEventsOlderThan(cutoffDateKey: String): Int

    // Daily snapshots
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailySnapshot(snapshot: InsightDailySnapshotEntity)

    @Query("SELECT * FROM insight_daily_snapshots WHERE localDateKey = :dateKey LIMIT 1")
    suspend fun getDailySnapshot(dateKey: String): InsightDailySnapshotEntity?

    @Query("SELECT * FROM insight_daily_snapshots WHERE localDateKey >= :cutoffDateKey ORDER BY localDateKey ASC")
    fun observeDailySnapshotsSince(cutoffDateKey: String): Flow<List<InsightDailySnapshotEntity>>

    @Query("DELETE FROM insight_daily_snapshots WHERE localDateKey < :cutoffDateKey")
    suspend fun pruneDailySnapshotsOlderThan(cutoffDateKey: String): Int

    @Transaction
    suspend fun pruneOlderThan(cutoffDateKey: String): Int {
        val f = pruneFocusSessionsOlderThan(cutoffDateKey)
        val i = pruneImpulseEventsOlderThan(cutoffDateKey)
        val d = pruneDailySnapshotsOlderThan(cutoffDateKey)
        return f + i + d
    }
}
