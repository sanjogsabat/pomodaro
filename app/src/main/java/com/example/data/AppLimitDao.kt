package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLimitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLimit(limit: AppLimitEntity)

    @Delete
    suspend fun deleteLimit(limit: AppLimitEntity)

    @Query("SELECT * FROM app_limits")
    fun getAllLimits(): Flow<List<AppLimitEntity>>

    @Query("SELECT * FROM app_limits WHERE packageName = :pkgName")
    suspend fun getLimitByPackage(pkgName: String): AppLimitEntity?

    @Query("UPDATE app_limits SET lockExpirationTimestamp = :expiration WHERE packageName = :pkgName")
    suspend fun updateLockExpiration(pkgName: String, expiration: Long?)

    @Query("UPDATE app_limits SET lockExpirationTimestamp = NULL WHERE lockExpirationTimestamp IS NOT NULL AND lockExpirationTimestamp <= :now")
    suspend fun clearExpiredLocks(now: Long)

    @Query("SELECT * FROM app_limits")
    suspend fun getAllLimitsSnapshot(): List<AppLimitEntity>

    @Query("DELETE FROM app_limits WHERE packageName = :pkgName")
    suspend fun deleteLimitByPackage(pkgName: String): Int

    @Query("DELETE FROM app_limits WHERE packageName IN (:pkgNames)")
    suspend fun deleteLimitsByPackages(pkgNames: List<String>): Int

    @Query("UPDATE app_limits SET isActive = :isActive WHERE packageName = :pkgName")
    suspend fun updateActive(pkgName: String, isActive: Boolean)
}
