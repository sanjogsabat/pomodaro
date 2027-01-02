package com.example.insights

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Isolated table storing valid Pomodoro FOCUS sessions only (never break timers).
 * Unique index on [startTimestampMs] enforces deduplication at the SQLite level.
 */
@Entity(
    tableName = "insight_focus_sessions",
    indices = [
        Index(value = ["localDateKey"]),
        Index(value = ["startTimestampMs"], unique = true)
    ]
)
data class InsightFocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startTimestampMs: Long,
    val endTimestampMs: Long,
    val localDateKey: String,
    val dayOfWeek: Int,
    val plannedDurationMin: Int,
    val actualFocusedMin: Int,
    val completed: Boolean
)

/**
 * Isolated table storing debounced distraction/impulse events.
 */
@Entity(
    tableName = "insight_impulse_events",
    indices = [
        Index(value = ["localDateKey"])
    ]
)
data class InsightImpulseEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestampMs: Long,
    val localDateKey: String,
    val dayOfWeek: Int,
    val hourOfDay: Int,
    val eventType: String,
    val packageName: String
) {
    companion object {
        const val TYPE_BLOCKED_OPEN = "BLOCKED_OPEN"
        const val TYPE_TEMP_UNLOCK_5M = "TEMP_UNLOCK_5M"
        const val TYPE_HEART_SPENT = "HEART_SPENT"

        val VALID_TYPES = setOf(
            TYPE_BLOCKED_OPEN,
            TYPE_TEMP_UNLOCK_5M,
            TYPE_HEART_SPENT
        )
    }
}

/**
 * Isolated daily rollup table for fast 180-day analytical queries (< 2 MB footprint).
 */
@Entity(tableName = "insight_daily_snapshots")
data class InsightDailySnapshotEntity(
    @PrimaryKey
    val localDateKey: String,
    val dayOfWeek: Int,
    val totalFocusMin: Int,
    val completedSessions: Int,
    val abandonedSessions: Int,
    val goalsCompletedCount: Int,
    val goalsScheduledCount: Int,
    val limitOverrunCount: Int,
    val blockedOpenCount: Int,
    val tempUnlockCount: Int,
    val heartsSpentCount: Int
)
