package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_insight_summaries")
data class DailyInsightSummaryEntity(
    @PrimaryKey
    val epochDay: Long,
    val totalScreenTimeMillis: Long,
    val restrictedScreenTimeMillis: Long,
    val productiveScreenTimeMillis: Long,
    val otherScreenTimeMillis: Long,
    val phonePickups: Int,
    val totalAppOpens: Int,
    val bucketMorningMillis: Long,
    val bucketAfternoonMillis: Long,
    val bucketEveningMillis: Long,
    val bucketNightMillis: Long,
    val topAppsJson: String,
    val updatedAtMillis: Long
)
