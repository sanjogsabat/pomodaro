package com.example.repository

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.GoalDao
import com.example.data.GoalEntity
import com.example.data.GoalLogEntity
import com.example.widget.WidgetUpdateManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class GoalRepository(
    context: Context,
    private val goalDao: GoalDao = AppDatabase.getDatabase(context).goalDao()
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val savedCustomCategories = MutableStateFlow(loadSavedCustomCategories())

    val allGoals: Flow<List<GoalEntity>> = goalDao.getAllGoals()

    val logsByGoalId: Flow<Map<Long, Map<Long, String>>> = goalDao.getAllLogs().map { logs ->
        logs.groupBy { it.goalId }.mapValues { (_, list) ->
            list.associate { it.epochDay to it.status }
        }
    }

    /**
     * Emits custom (non-built-in) categories from both saved preferences and existing goals.
     */
    val customCategories: Flow<List<String>> = combine(
        savedCustomCategories,
        goalDao.getUsedCategories()
    ) { saved, used ->
        (saved + used.filter { cat -> BUILT_IN_CATEGORIES.none { it.equals(cat, ignoreCase = true) } })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }

    suspend fun getGoalById(id: Long): GoalEntity? = goalDao.getGoalById(id)

    suspend fun insertGoal(goal: GoalEntity): Long {
        val trimmed = goal.copy(
            name = goal.name.trim(),
            category = goal.category.trim().ifEmpty { "Other" }
        )
        addCustomCategoryIfNeeded(trimmed.category)
        val newId = goalDao.insertGoal(trimmed)
        WidgetUpdateManager.updateAllGoalWidgets(appContext)
        return newId
    }

    suspend fun updateGoal(goal: GoalEntity) {
        val trimmed = goal.copy(
            name = goal.name.trim(),
            category = goal.category.trim().ifEmpty { "Other" }
        )
        addCustomCategoryIfNeeded(trimmed.category)
        goalDao.updateGoal(trimmed)
        WidgetUpdateManager.updateAllGoalWidgets(appContext)
    }

    /**
     * Deletes a goal (CASCADE removes logs) and returns its logs snapshot for Undo restore.
     */
    suspend fun deleteGoalWithSnapshot(goal: GoalEntity): List<GoalLogEntity> {
        val logsSnapshot = goalDao.getLogsForGoalSnapshot(goal.id)
        goalDao.deleteGoal(goal)
        WidgetUpdateManager.updateAllGoalWidgets(appContext)
        return logsSnapshot
    }

    suspend fun restoreGoal(goal: GoalEntity, logs: List<GoalLogEntity>): Long {
        val restoredId = goalDao.insertGoal(goal)
        if (logs.isNotEmpty()) {
            goalDao.insertLogs(logs.map { it.copy(goalId = restoredId) })
        }
        WidgetUpdateManager.updateAllGoalWidgets(appContext)
        return restoredId
    }

    /**
     * Toggles today's (or any epochDay's) log status between [targetStatus] and unmarked.
     */
    suspend fun toggleGoalStatus(goalId: Long, epochDay: Long, targetStatus: String) {
        val existing = goalDao.getLog(goalId, epochDay)
        if (existing?.status == targetStatus) {
            goalDao.deleteLog(goalId, epochDay)
        } else {
            goalDao.upsertLog(
                GoalLogEntity(
                    goalId = goalId,
                    epochDay = epochDay,
                    status = targetStatus
                )
            )
        }
        WidgetUpdateManager.updateAllGoalWidgets(appContext)
    }

    fun addCustomCategory(categoryName: String) {
        val clean = categoryName.trim()
        if (clean.isEmpty()) return
        if (BUILT_IN_CATEGORIES.any { it.equals(clean, ignoreCase = true) }) return
        val current = savedCustomCategories.value
        if (current.any { it.equals(clean, ignoreCase = true) }) return
        val updated = current + clean
        savedCustomCategories.value = updated
        prefs.edit().putStringSet(KEY_CUSTOM_CATEGORIES, updated.toSet()).apply()
    }

    private fun addCustomCategoryIfNeeded(category: String) {
        if (category.isNotEmpty() && BUILT_IN_CATEGORIES.none { it.equals(category, ignoreCase = true) }) {
            addCustomCategory(category)
        }
    }

    private fun loadSavedCustomCategories(): List<String> {
        return prefs.getStringSet(KEY_CUSTOM_CATEGORIES, emptySet())
            ?.toList()
            ?.sortedBy { it.lowercase() }
            ?: emptyList()
    }

    companion object {
        private const val PREFS_NAME = "goal_tracker_prefs"
        private const val KEY_CUSTOM_CATEGORIES = "custom_categories"

        val BUILT_IN_CATEGORIES = listOf(
            "Art", "Finances", "Fitness", "Health", "Nutrition", "Social",
            "Study", "Work", "Morning", "Day", "Evening", "Other"
        )

        @Volatile
        private var INSTANCE: GoalRepository? = null

        fun getInstance(context: Context): GoalRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GoalRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
