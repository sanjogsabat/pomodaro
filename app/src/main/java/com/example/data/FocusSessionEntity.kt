package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Calendar

@Entity(
    tableName = "focus_sessions",
    indices = [Index(value = ["epochDay"])]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val epochDay: Long,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val isCompleted: Boolean,
    val timeBucket: Int
) {
    companion object {
        const val BUCKET_MORNING = 0    // 05:00 - 10:59
        const val BUCKET_AFTERNOON = 1  // 11:00 - 16:59
        const val BUCKET_EVENING = 2    // 17:00 - 21:59
        const val BUCKET_NIGHT = 3      // 22:00 - 04:59

        fun timeBucketFor(timestampMillis: Long): Int {
            val hour = Calendar.getInstance().apply {
                timeInMillis = timestampMillis
            }.get(Calendar.HOUR_OF_DAY)
            return when (hour) {
                in 5..10 -> BUCKET_MORNING
                in 11..16 -> BUCKET_AFTERNOON
                in 17..21 -> BUCKET_EVENING
                else -> BUCKET_NIGHT
            }
        }
    }
}
