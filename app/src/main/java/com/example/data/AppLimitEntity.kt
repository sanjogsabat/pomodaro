package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_limits")
data class AppLimitEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val limitDurationMillis: Long,
    val lockExpirationTimestamp: Long? = null,
    val isActive: Boolean = true
) {
    fun isLockedNow(now: Long = System.currentTimeMillis()): Boolean {
        return lockExpirationTimestamp != null && now < lockExpirationTimestamp
    }
}
