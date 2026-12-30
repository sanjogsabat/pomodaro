package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY createdAt ASC, id ASC")
    fun getAllGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: Long): GoalEntity?

    @Query("SELECT * FROM goal_logs")
    fun getAllLogs(): Flow<List<GoalLogEntity>>

    @Query("SELECT * FROM goal_logs WHERE goalId = :goalId")
    suspend fun getLogsForGoalSnapshot(goalId: Long): List<GoalLogEntity>

    @Query("SELECT * FROM goal_logs WHERE goalId = :goalId AND epochDay = :epochDay LIMIT 1")
    suspend fun getLog(goalId: Long, epochDay: Long): GoalLogEntity?

    @Query("SELECT DISTINCT category FROM goals WHERE category != '' ORDER BY category ASC")
    fun getUsedCategories(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity): Long

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Delete
    suspend fun deleteGoal(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :goalId")
    suspend fun deleteGoalById(goalId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: GoalLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<GoalLogEntity>)

    @Query("DELETE FROM goal_logs WHERE goalId = :goalId AND epochDay = :epochDay")
    suspend fun deleteLog(goalId: Long, epochDay: Long)
}
