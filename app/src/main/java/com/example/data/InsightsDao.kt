package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InsightsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDisciplineEvent(event: DisciplineEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailySummary(summary: DailyInsightSummaryEntity)

    // Single epochDay queries (suspend + Flow)
    @Query("SELECT * FROM focus_sessions WHERE epochDay = :epochDay ORDER BY startTimeMillis DESC")
    suspend fun getFocusSessionsForDay(epochDay: Long): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE epochDay = :epochDay ORDER BY startTimeMillis DESC")
    fun observeFocusSessionsForDay(epochDay: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM discipline_events WHERE epochDay = :epochDay ORDER BY timestampMillis DESC")
    suspend fun getDisciplineEventsForDay(epochDay: Long): List<DisciplineEventEntity>

    @Query("SELECT * FROM discipline_events WHERE epochDay = :epochDay ORDER BY timestampMillis DESC")
    fun observeDisciplineEventsForDay(epochDay: Long): Flow<List<DisciplineEventEntity>>

    @Query("SELECT * FROM daily_insight_summaries WHERE epochDay = :epochDay LIMIT 1")
    suspend fun getDailySummary(epochDay: Long): DailyInsightSummaryEntity?

    @Query("SELECT * FROM daily_insight_summaries WHERE epochDay = :epochDay LIMIT 1")
    fun observeDailySummary(epochDay: Long): Flow<DailyInsightSummaryEntity?>

    // Inclusive range queries (suspend + Flow)
    @Query("SELECT * FROM focus_sessions WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY startTimeMillis DESC")
    suspend fun getFocusSessionsInRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY startTimeMillis DESC")
    fun observeFocusSessionsInRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM discipline_events WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY timestampMillis DESC")
    suspend fun getDisciplineEventsInRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): List<DisciplineEventEntity>

    @Query("SELECT * FROM discipline_events WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY timestampMillis DESC")
    fun observeDisciplineEventsInRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<DisciplineEventEntity>>

    @Query("SELECT * FROM daily_insight_summaries WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY epochDay ASC")
    suspend fun getDailySummariesInRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): List<DailyInsightSummaryEntity>

    @Query("SELECT * FROM daily_insight_summaries WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY epochDay ASC")
    fun observeDailySummariesInRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<DailyInsightSummaryEntity>>

    // Raw log retention pruning
    @Query("DELETE FROM focus_sessions WHERE epochDay < :cutoffEpochDay")
    suspend fun deleteFocusSessionsBefore(cutoffEpochDay: Long): Int

    @Query("DELETE FROM discipline_events WHERE epochDay < :cutoffEpochDay")
    suspend fun deleteDisciplineEventsBefore(cutoffEpochDay: Long): Int
}
