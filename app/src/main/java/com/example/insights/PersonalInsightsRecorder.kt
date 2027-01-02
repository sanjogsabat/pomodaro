package com.example.insights

import android.content.Context
import android.content.SharedPreferences
import com.example.data.AppDatabase
import com.example.data.AppLimitDao
import com.example.data.GoalDao
import com.example.data.GoalDateUtils
import com.example.data.GoalLogEntity
import com.example.data.InsightsDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.TimeZone

/**
 * Non-blocking, fire-and-forget recorder for the isolated Personal Insights tables.
 * Every DB call executes on Dispatchers.IO inside try/catch so it can NEVER crash
 * or slow down active timers, app blocks, or midnight resets.
 */
class PersonalInsightsRecorder(
    context: Context,
    private val dao: PersonalInsightsDao = AppDatabase.getDatabase(context).personalInsightsDao(),
    private val goalDao: GoalDao = AppDatabase.getDatabase(context).goalDao(),
    private val appLimitDao: AppLimitDao = AppDatabase.getDatabase(context).appLimitDao(),
    private val legacyInsightsDao: InsightsDao = AppDatabase.getDatabase(context).insightsDao(),
    private val timeZone: TimeZone = TimeZone.getDefault()
) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val debouncer = ImpulseDebouncer()

    /**
     * Records a Pomodoro FOCUS session (NEVER call for break timers).
     * Enforces data hygiene rules before DB insert and idempotently reconciles the daily snapshot.
     */
    fun recordFocusSession(
        startTimestampMs: Long,
        endTimestampMs: Long,
        plannedDurationMin: Int,
        actualFocusedMin: Int,
        completedNaturally: Boolean
    ) {
        // Data hygiene guard before spawning coroutine
        if (plannedDurationMin < PersonalInsightsEngine.MIN_PLANNED_FOCUS_MIN) return
        if (actualFocusedMin < PersonalInsightsEngine.MIN_ACTUAL_FOCUS_MIN) return

        val safeStart = startTimestampMs.coerceAtMost(endTimestampMs)
        val safeEnd = maxOf(startTimestampMs, endTimestampMs)
        val completed = completedNaturally || actualFocusedMin >= (plannedDurationMin * 0.90f)
        val localDateKey = InsightDateUtils.dateKeyFromTimestamp(safeStart, timeZone)
        val dayOfWeek = InsightDateUtils.dayOfWeekIsoFromTimestamp(safeStart, timeZone)

        ioScope.launch {
            try {
                val insertedId = dao.insertFocusSession(
                    InsightFocusSessionEntity(
                        startTimestampMs = safeStart,
                        endTimestampMs = safeEnd,
                        localDateKey = localDateKey,
                        dayOfWeek = dayOfWeek,
                        plannedDurationMin = plannedDurationMin,
                        actualFocusedMin = actualFocusedMin,
                        completed = completed
                    )
                )
                if (insertedId != -1L) {
                    reconcileDailySnapshot(localDateKey)
                }
            } catch (_: Exception) {
                // Isolated analytics must never crash core timer flows
            }
        }
    }

    /**
     * Records a distraction/impulse event with strict in-memory anti-spam debouncing:
     * - BLOCKED_OPEN: drops duplicates for the same package within 60,000 ms
     * - TEMP_UNLOCK_5M / HEART_SPENT: drops duplicates within 10,000 ms
     */
    fun recordImpulseEvent(
        eventType: String,
        packageName: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        if (!debouncer.shouldRecord(eventType, packageName, timestampMs)) {
            return
        }

        val localDateKey = InsightDateUtils.dateKeyFromTimestamp(timestampMs, timeZone)
        val dayOfWeek = InsightDateUtils.dayOfWeekIsoFromTimestamp(timestampMs, timeZone)
        val hourOfDay = InsightDateUtils.hourOfDayFromTimestamp(timestampMs, timeZone)

        ioScope.launch {
            try {
                dao.insertImpulseEvent(
                    InsightImpulseEventEntity(
                        timestampMs = timestampMs,
                        localDateKey = localDateKey,
                        dayOfWeek = dayOfWeek,
                        hourOfDay = hourOfDay,
                        eventType = eventType,
                        packageName = packageName
                    )
                )
                reconcileDailySnapshot(localDateKey)
            } catch (_: Exception) {
                // Isolated analytics must never crash app blocker or unlock flows
            }
        }
    }

    /**
     * Lazily prunes records older than 180 days on app start if not yet pruned today.
     */
    fun pruneIfNeededAsync() {
        ioScope.launch {
            try {
                val todayKey = InsightDateUtils.todayDateKey(timeZone)
                val lastPruned = prefs.getString(KEY_LAST_PRUNED_DATE, null)
                if (lastPruned == todayKey) return@launch
                val cutoffKey = InsightDateUtils.minusDays(todayKey, InsightDateUtils.RETENTION_DAYS)
                dao.pruneOlderThan(cutoffKey)
                prefs.edit().putString(KEY_LAST_PRUNED_DATE, todayKey).apply()
            } catch (_: Exception) {
                // Never crash app startup
            }
        }
    }

    /**
     * Called from the midnight reset receiver on Dispatchers.IO.
     * Prunes records older than 180 days and reconciles today's and yesterday's daily snapshots.
     */
    suspend fun runDailyMaintenance() {
        try {
            val todayKey = InsightDateUtils.todayDateKey(timeZone)
            val yesterdayKey = InsightDateUtils.minusDays(todayKey, 1L)
            val cutoffKey = InsightDateUtils.minusDays(todayKey, InsightDateUtils.RETENTION_DAYS)
            dao.pruneOlderThan(cutoffKey)
            prefs.edit().putString(KEY_LAST_PRUNED_DATE, todayKey).apply()
            reconcileDailySnapshot(yesterdayKey)
            reconcileDailySnapshot(todayKey)
        } catch (_: Exception) {
            // Never crash midnight reset receiver
        }
    }

    /**
     * Rebuilds [localDateKey]'s daily snapshot row idempotently from the isolated tables
     * plus read-only goal and limit counts from existing tables.
     */
    suspend fun reconcileDailySnapshot(localDateKey: String) {
        try {
            val epochDay = InsightDateUtils.epochDayFromDateKey(localDateKey) ?: return
            val dayOfWeek = InsightDateUtils.dayOfWeekIsoFromEpochDay(epochDay)

            val focusSessions = dao.getFocusSessionsForDate(localDateKey)
            val totalFocusMin = focusSessions.sumOf { it.actualFocusedMin }
            val completedSessions = focusSessions.count { it.completed }
            val abandonedSessions = focusSessions.count { !it.completed }

            val impulses = dao.getImpulseEventsForDate(localDateKey)
            val blockedOpenCount = impulses.count { it.eventType == InsightImpulseEventEntity.TYPE_BLOCKED_OPEN }
            val tempUnlockCount = impulses.count { it.eventType == InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M }
            val heartsSpentCount = impulses.count { it.eventType == InsightImpulseEventEntity.TYPE_HEART_SPENT }

            val (goalsCompleted, goalsScheduled) = readGoalCountsForEpochDay(epochDay)
            val limitOverrunCount = readLimitOverrunCountForEpochDay(epochDay)

            dao.upsertDailySnapshot(
                InsightDailySnapshotEntity(
                    localDateKey = localDateKey,
                    dayOfWeek = dayOfWeek,
                    totalFocusMin = totalFocusMin,
                    completedSessions = completedSessions,
                    abandonedSessions = abandonedSessions,
                    goalsCompletedCount = goalsCompleted,
                    goalsScheduledCount = goalsScheduled,
                    limitOverrunCount = limitOverrunCount,
                    blockedOpenCount = blockedOpenCount,
                    tempUnlockCount = tempUnlockCount,
                    heartsSpentCount = heartsSpentCount
                )
            )
        } catch (_: Exception) {
            // Keep isolated analytics completely fault-tolerant
        }
    }

    private suspend fun readGoalCountsForEpochDay(epochDay: Long): Pair<Int, Int> {
        return try {
            val allGoals = goalDao.getAllGoals().first()
            val allLogs = goalDao.getAllLogs().first()
            val scheduledGoals = allGoals.filter {
                GoalDateUtils.epochDayFromTimestamp(it.createdAt, timeZone) <= epochDay
            }
            val completedIds = allLogs
                .asSequence()
                .filter { it.epochDay == epochDay && it.status == GoalLogEntity.STATUS_COMPLETED }
                .map { it.goalId }
                .toSet()
            val completedCount = scheduledGoals.count { it.id in completedIds }
            completedCount to scheduledGoals.size
        } catch (_: Exception) {
            0 to 0
        }
    }

    private suspend fun readLimitOverrunCountForEpochDay(epochDay: Long): Int {
        return try {
            val activeLimits = appLimitDao.getAllLimitsSnapshot().filter { it.isActive }
            if (activeLimits.isEmpty()) return 0
            val summary = legacyInsightsDao.getDailySummary(epochDay) ?: return 0
            val usageByPkg = parseUsageMillisMap(summary.topAppsJson)
            activeLimits.count { limit ->
                (usageByPkg[limit.packageName] ?: 0L) >= limit.limitDurationMillis
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun parseUsageMillisMap(topAppsJson: String): Map<String, Long> {
        if (topAppsJson.isBlank()) return emptyMap()
        return try {
            val arr = JSONArray(topAppsJson)
            val map = mutableMapOf<String, Long>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val pkg = obj.optString("pkg", "")
                if (pkg.isNotBlank()) {
                    map[pkg] = obj.optLong("millis", 0L)
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    companion object {
        private const val PREFS_NAME = "personal_insights_prefs"
        private const val KEY_LAST_PRUNED_DATE = "last_pruned_date_key"

        @Volatile
        private var INSTANCE: PersonalInsightsRecorder? = null

        fun getInstance(context: Context): PersonalInsightsRecorder {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PersonalInsightsRecorder(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
