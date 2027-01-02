package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "discipline_events",
    indices = [Index(value = ["epochDay"])]
)
data class DisciplineEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val epochDay: Long,
    val timestampMillis: Long,
    val eventType: String,
    val packageName: String,
    val sourceName: String,
    val timeBucket: Int
) {
    companion object {
        const val TYPE_BLOCK_ATTEMPT = "BLOCK_ATTEMPT"
        const val TYPE_LIMIT_ATTEMPT = "LIMIT_ATTEMPT"
        const val TYPE_TEMP_UNLOCK_5M = "TEMP_UNLOCK_5M"
        const val TYPE_HEART_UNLOCK_BLOCK = "HEART_UNLOCK_BLOCK"
        const val TYPE_HEART_UNLOCK_LIMIT = "HEART_UNLOCK_LIMIT"
    }
}
