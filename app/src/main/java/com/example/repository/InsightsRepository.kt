package com.example.repository

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import com.example.data.AppDatabase
import com.example.data.AppLimitDao
import com.example.data.DailyInsightSummaryEntity
import com.example.data.DisciplineEventEntity
import com.example.data.FocusSessionEntity
import com.example.data.GoalDao
import com.example.data.GoalDateUtils
import com.example.data.GoalLogEntity
import com.example.data.InsightsDao
import com.example.model.Goal
import com.example.util.hasUsageStatsPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

enum class AppCategory {
    RESTRICTED,
    PRODUCTIVE,
    OTHER
}

data class SegregatedAppUsage(
    val name: String,
    val packageName: String,
    val minutes: Int,
    val opens: Int,
    val category: AppCategory,
    val isRestricted: Boolean
)

data class BucketImpulsePoint(
    val bucketIndex: Int,
    val label: String,
    val restrictedMinutes: Int,
    val blockedAttempts: Int
)

data class DailyInsightPoint(
    val epochDay: Long,
    val screenTimeMinutes: Int,
    val restrictedTimeMinutes: Int,
    val focusTimeMinutes: Int,
    val blockedAttempts: Int
)

data class TodayInsightsSnapshot(
    val deepFocusMinutes: Int,
    val longestFocusStretchMinutes: Int,
    val completedSessions: Int,
    val totalSessions: Int,
    val totalScreenTimeMinutes: Int,
    val restrictedMinutes: Int,
    val productiveMinutes: Int,
    val otherMinutes: Int,
    val screenTimeDeltaPercentVs7dAvg: Int?,
    val focusDeltaMinutesVsYesterday: Int,
    val blockedAttemptsCount: Int,
    val topTriggerAppName: String?,
    val topTriggerAttempts: Int,
    val phonePickups: Int,
    val impulseByBucket: List<BucketImpulsePoint>,
    val goalsCompletedToday: Int,
    val goalsTotalToday: Int,
    val limitsUnderToday: Int,
    val limitsTotalActive: Int,
    val tempUnlocksToday: Int,
    val heartsUsedToday: Int,
    val appBreakdown: List<SegregatedAppUsage>
)

data class WeekInsightsSnapshot(
    val dailyAvgFocusMinutes: Int,
    val dailyAvgScreenTimeMinutes: Int,
    val dailyAvgRestrictedMinutes: Int,
    val totalFocusMinutes: Int,
    val sessionCompletionPercent: Int,
    val completedSessions: Int,
    val totalSessions: Int,
    val totalBlockedAttempts: Int,
    val topTriggerAppName: String?,
    val avgDailyPickups: Int,
    val tempUnlocksWeek: Int,
    val heartsUsedWeek: Int,
    val goalsCompletionRate: Int,
    val dailyPoints: List<DailyInsightPoint>,
    val impulseByBucket: List<BucketImpulsePoint>,
    val appBreakdown: List<SegregatedAppUsage>
)

class InsightsRepository(
    context: Context,
    private val insightsDao: InsightsDao = AppDatabase.getDatabase(context).insightsDao(),
    private val appLimitDao: AppLimitDao = AppDatabase.getDatabase(context).appLimitDao(),
    private val goalDao: GoalDao = AppDatabase.getDatabase(context).goalDao()
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lastAttemptTimestampByPackage = ConcurrentHashMap<String, Long>()

    // Reactive streams exposed directly from DAO for future UI integration
    fun observeFocusSessionsInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<FocusSessionEntity>> =
        insightsDao.observeFocusSessionsInRange(startEpochDay, endEpochDay)

    fun observeDisciplineEventsInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DisciplineEventEntity>> =
        insightsDao.observeDisciplineEventsInRange(startEpochDay, endEpochDay)

    fun observeDailySummariesInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyInsightSummaryEntity>> =
        insightsDao.observeDailySummariesInRange(startEpochDay, endEpochDay)

    suspend fun logFocusSession(
        startTimeMillis: Long,
        endTimeMillis: Long,
        plannedMinutes: Int,
        actualSeconds: Int,
        isCompleted: Boolean
    ) = withContext(Dispatchers.IO) {
        if (actualSeconds < 60) return@withContext
        val safeStart = startTimeMillis.coerceAtMost(endTimeMillis)
        val epochDay = GoalDateUtils.epochDayFromTimestamp(endTimeMillis)
        val timeBucket = FocusSessionEntity.timeBucketFor(safeStart)
        insightsDao.insertFocusSession(
            FocusSessionEntity(
                epochDay = epochDay,
                startTimeMillis = safeStart,
                endTimeMillis = endTimeMillis,
                plannedMinutes = plannedMinutes.coerceAtLeast(1),
                actualSeconds = actualSeconds,
                isCompleted = isCompleted,
                timeBucket = timeBucket
            )
        )
    }

    suspend fun logDisciplineEvent(
        eventType: String,
        packageName: String,
        sourceName: String,
        timestampMillis: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        val epochDay = GoalDateUtils.epochDayFromTimestamp(timestampMillis)
        insightsDao.insertDisciplineEvent(
            DisciplineEventEntity(
                epochDay = epochDay,
                timestampMillis = timestampMillis,
                eventType = eventType,
                packageName = packageName,
                sourceName = sourceName,
                timeBucket = FocusSessionEntity.timeBucketFor(timestampMillis)
            )
        )
    }

    /**
     * Logs a block/limit attempt with a 15-second per-package debounce so rapid re-taps
     * on the same restricted app do not inflate temptation counts.
     */
    suspend fun logAttemptDebounced(
        eventType: String,
        packageName: String,
        sourceName: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        val prev = lastAttemptTimestampByPackage[packageName] ?: 0L
        if (timestampMillis - prev < ATTEMPT_DEBOUNCE_MILLIS) {
            return@withContext false
        }
        lastAttemptTimestampByPackage[packageName] = timestampMillis
        logDisciplineEvent(
            eventType = eventType,
            packageName = packageName,
            sourceName = sourceName,
            timestampMillis = timestampMillis
        )
        true
    }

    suspend fun pruneOldLogsIfNeeded(todayEpochDay: Long = GoalDateUtils.todayEpochDay()) =
        withContext(Dispatchers.IO) {
            val lastPruneDay = prefs.getLong(KEY_LAST_PRUNE_EPOCH_DAY, Long.MIN_VALUE)
            if (lastPruneDay >= todayEpochDay) return@withContext
            val cutoffEpochDay = todayEpochDay - RAW_LOG_RETENTION_DAYS
            insightsDao.deleteFocusSessionsBefore(cutoffEpochDay)
            insightsDao.deleteDisciplineEventsBefore(cutoffEpochDay)
            prefs.edit().putLong(KEY_LAST_PRUNE_EPOCH_DAY, todayEpochDay).apply()
        }

    suspend fun getTodayInsights(): TodayInsightsSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val todayEpochDay = GoalDateUtils.todayEpochDay()
        pruneOldLogsIfNeeded(todayEpochDay)

        val restrictedPackages = getRestrictedPackageSet()
        val productivePackages = getProductivePackageSet()

        val todaySummary = getOrComputeDailySummary(
            epochDay = todayEpochDay,
            todayEpochDay = todayEpochDay,
            nowMillis = now,
            restrictedPackages = restrictedPackages,
            productivePackages = productivePackages
        )

        // Prior 7 days (excluding today) for delta comparison
        val priorSummaries = mutableListOf<DailyInsightSummaryEntity>()
        for (offset in 1..7) {
            val d = todayEpochDay - offset
            val s = getOrComputeDailySummary(
                epochDay = d,
                todayEpochDay = todayEpochDay,
                nowMillis = now,
                restrictedPackages = restrictedPackages,
                productivePackages = productivePackages
            )
            if (s.totalScreenTimeMillis > 0L) {
                priorSummaries.add(s)
            }
        }
        val screenTimeDeltaPct = if (priorSummaries.isNotEmpty()) {
            val avgPrior = priorSummaries.map { it.totalScreenTimeMillis }.average()
            if (avgPrior > 0.0) {
                (((todaySummary.totalScreenTimeMillis - avgPrior) / avgPrior) * 100.0).roundToInt()
            } else null
        } else null

        // Focus sessions today & yesterday
        val todayFocusSessions = insightsDao.getFocusSessionsForDay(todayEpochDay)
        val yesterdayFocusSessions = insightsDao.getFocusSessionsForDay(todayEpochDay - 1L)
        val deepFocusMinutes = (todayFocusSessions.sumOf { it.actualSeconds } / 60)
        val yesterdayFocusMinutes = (yesterdayFocusSessions.sumOf { it.actualSeconds } / 60)
        val longestFocusStretchMinutes = (todayFocusSessions.maxOfOrNull { it.actualSeconds } ?: 0) / 60
        val completedSessions = todayFocusSessions.count { it.isCompleted }
        val totalSessions = todayFocusSessions.size

        // Discipline events today
        val todayEvents = insightsDao.getDisciplineEventsForDay(todayEpochDay)
        val blockedAttempts = todayEvents.filter { isAttemptEvent(it.eventType) }
        val topTrigger = resolveTopTrigger(blockedAttempts)
        val tempUnlocksToday = todayEvents.count { it.eventType == DisciplineEventEntity.TYPE_TEMP_UNLOCK_5M }
        val heartsUsedToday = todayEvents.count {
            it.eventType == DisciplineEventEntity.TYPE_HEART_UNLOCK_BLOCK ||
                it.eventType == DisciplineEventEntity.TYPE_HEART_UNLOCK_LIMIT
        }

        // 4 time-of-day impulse buckets (restricted usage + blocked attempts)
        val impulseByBucket = buildImpulseBuckets(
            morningMillis = todaySummary.bucketMorningMillis,
            afternoonMillis = todaySummary.bucketAfternoonMillis,
            eveningMillis = todaySummary.bucketEveningMillis,
            nightMillis = todaySummary.bucketNightMillis,
            attemptEvents = blockedAttempts
        )

        // Daily goals completion today
        val allGoals = goalDao.getAllGoals().first()
        val allLogs = goalDao.getAllLogs().first()
        val completedGoalIdsToday = allLogs
            .asSequence()
            .filter { it.epochDay == todayEpochDay && it.status == GoalLogEntity.STATUS_COMPLETED }
            .map { it.goalId }
            .toSet()
        val goalsTotalToday = allGoals.size
        val goalsCompletedToday = allGoals.count { it.id in completedGoalIdsToday }

        // Active App Limits under budget today
        val appBreakdown = parseTopAppsJson(todaySummary.topAppsJson)
        val usageMillisByPkg = parseRawUsageMillisFromJson(todaySummary.topAppsJson)
        val activeLimits = appLimitDao.getAllLimitsSnapshot().filter { it.isActive }
        val limitsTotalActive = activeLimits.size
        val limitsUnderToday = activeLimits.count { limit ->
            (usageMillisByPkg[limit.packageName] ?: 0L) < limit.limitDurationMillis
        }

        TodayInsightsSnapshot(
            deepFocusMinutes = deepFocusMinutes,
            longestFocusStretchMinutes = longestFocusStretchMinutes,
            completedSessions = completedSessions,
            totalSessions = totalSessions,
            totalScreenTimeMinutes = (todaySummary.totalScreenTimeMillis / 60_000L).toInt(),
            restrictedMinutes = (todaySummary.restrictedScreenTimeMillis / 60_000L).toInt(),
            productiveMinutes = (todaySummary.productiveScreenTimeMillis / 60_000L).toInt(),
            otherMinutes = (todaySummary.otherScreenTimeMillis / 60_000L).toInt(),
            screenTimeDeltaPercentVs7dAvg = screenTimeDeltaPct,
            focusDeltaMinutesVsYesterday = deepFocusMinutes - yesterdayFocusMinutes,
            blockedAttemptsCount = blockedAttempts.size,
            topTriggerAppName = topTrigger?.first,
            topTriggerAttempts = topTrigger?.second ?: 0,
            phonePickups = todaySummary.phonePickups,
            impulseByBucket = impulseByBucket,
            goalsCompletedToday = goalsCompletedToday,
            goalsTotalToday = goalsTotalToday,
            limitsUnderToday = limitsUnderToday,
            limitsTotalActive = limitsTotalActive,
            tempUnlocksToday = tempUnlocksToday,
            heartsUsedToday = heartsUsedToday,
            appBreakdown = appBreakdown
        )
    }

    suspend fun getWeekInsights(): WeekInsightsSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val todayEpochDay = GoalDateUtils.todayEpochDay()
        val startEpochDay = todayEpochDay - 6L
        pruneOldLogsIfNeeded(todayEpochDay)

        val restrictedPackages = getRestrictedPackageSet()
        val productivePackages = getProductivePackageSet()

        val summaries = (startEpochDay..todayEpochDay).map { epochDay ->
            getOrComputeDailySummary(
                epochDay = epochDay,
                todayEpochDay = todayEpochDay,
                nowMillis = now,
                restrictedPackages = restrictedPackages,
                productivePackages = productivePackages
            )
        }

        val weekFocusSessions = insightsDao.getFocusSessionsInRange(startEpochDay, todayEpochDay)
        val weekEvents = insightsDao.getDisciplineEventsInRange(startEpochDay, todayEpochDay)
        val focusByDay = weekFocusSessions.groupBy { it.epochDay }
        val attemptsByDay = weekEvents.filter { isAttemptEvent(it.eventType) }.groupBy { it.epochDay }
        val allBlockedAttempts = weekEvents.filter { isAttemptEvent(it.eventType) }

        val dailyPoints = summaries.map { summary ->
            val dayFocusMins = ((focusByDay[summary.epochDay]?.sumOf { it.actualSeconds } ?: 0) / 60)
            val dayAttempts = attemptsByDay[summary.epochDay]?.size ?: 0
            DailyInsightPoint(
                epochDay = summary.epochDay,
                screenTimeMinutes = (summary.totalScreenTimeMillis / 60_000L).toInt(),
                restrictedTimeMinutes = (summary.restrictedScreenTimeMillis / 60_000L).toInt(),
                focusTimeMinutes = dayFocusMins,
                blockedAttempts = dayAttempts
            )
        }

        val daysCount = 7
        val totalFocusMinutes = weekFocusSessions.sumOf { it.actualSeconds } / 60
        val completedSessions = weekFocusSessions.count { it.isCompleted }
        val totalSessions = weekFocusSessions.size
        val sessionCompletionPercent = if (totalSessions > 0) {
            ((completedSessions.toFloat() / totalSessions) * 100f).roundToInt()
        } else 0

        val totalScreenTimeMillis = summaries.sumOf { it.totalScreenTimeMillis }
        val totalRestrictedMillis = summaries.sumOf { it.restrictedScreenTimeMillis }
        val totalPickups = summaries.sumOf { it.phonePickups }

        val tempUnlocksWeek = weekEvents.count { it.eventType == DisciplineEventEntity.TYPE_TEMP_UNLOCK_5M }
        val heartsUsedWeek = weekEvents.count {
            it.eventType == DisciplineEventEntity.TYPE_HEART_UNLOCK_BLOCK ||
                it.eventType == DisciplineEventEntity.TYPE_HEART_UNLOCK_LIMIT
        }

        val topTrigger = resolveTopTrigger(allBlockedAttempts)

        val impulseByBucket = buildImpulseBuckets(
            morningMillis = summaries.sumOf { it.bucketMorningMillis },
            afternoonMillis = summaries.sumOf { it.bucketAfternoonMillis },
            eveningMillis = summaries.sumOf { it.bucketEveningMillis },
            nightMillis = summaries.sumOf { it.bucketNightMillis },
            attemptEvents = allBlockedAttempts
        )

        // Goals completion rate across the 7-day window (bounded by each goal's createdAt day)
        val allGoals = goalDao.getAllGoals().first()
        val allLogs = goalDao.getAllLogs().first()
        val completedKeys = allLogs
            .asSequence()
            .filter { it.epochDay in startEpochDay..todayEpochDay && it.status == GoalLogEntity.STATUS_COMPLETED }
            .map { it.goalId to it.epochDay }
            .toSet()

        var possibleGoalDays = 0
        var completedGoalDays = 0
        for (goal in allGoals) {
            val createdDay = GoalDateUtils.epochDayFromTimestamp(goal.createdAt)
            val firstDay = maxOf(startEpochDay, createdDay)
            for (d in firstDay..todayEpochDay) {
                possibleGoalDays += 1
                if ((goal.id to d) in completedKeys) {
                    completedGoalDays += 1
                }
            }
        }
        val goalsCompletionRate = if (possibleGoalDays > 0) {
            ((completedGoalDays.toFloat() / possibleGoalDays) * 100f).roundToInt()
        } else 0

        val appBreakdown = aggregateWeekApps(summaries)

        WeekInsightsSnapshot(
            dailyAvgFocusMinutes = totalFocusMinutes / daysCount,
            dailyAvgScreenTimeMinutes = (totalScreenTimeMillis / 60_000L / daysCount).toInt(),
            dailyAvgRestrictedMinutes = (totalRestrictedMillis / 60_000L / daysCount).toInt(),
            totalFocusMinutes = totalFocusMinutes,
            sessionCompletionPercent = sessionCompletionPercent,
            completedSessions = completedSessions,
            totalSessions = totalSessions,
            totalBlockedAttempts = allBlockedAttempts.size,
            topTriggerAppName = topTrigger?.first,
            avgDailyPickups = totalPickups / daysCount,
            tempUnlocksWeek = tempUnlocksWeek,
            heartsUsedWeek = heartsUsedWeek,
            goalsCompletionRate = goalsCompletionRate,
            dailyPoints = dailyPoints,
            impulseByBucket = impulseByBucket,
            appBreakdown = appBreakdown
        )
    }

    private suspend fun getOrComputeDailySummary(
        epochDay: Long,
        todayEpochDay: Long,
        nowMillis: Long,
        restrictedPackages: Set<String>,
        productivePackages: Set<String>
    ): DailyInsightSummaryEntity {
        val isToday = epochDay == todayEpochDay
        if (!isToday) {
            val cached = insightsDao.getDailySummary(epochDay)
            if (cached != null) return cached
        }

        val (dayStart, dayEndFull) = epochDayToBoundsMillis(epochDay)
        val dayEnd = if (isToday) minOf(nowMillis, dayEndFull) else dayEndFull

        val computed = if (hasUsageStatsPermission(appContext) && dayEnd > dayStart) {
            computeSummaryFromUsageEvents(
                epochDay = epochDay,
                dayStart = dayStart,
                dayEnd = dayEnd,
                isLiveToday = isToday,
                nowMillis = nowMillis,
                restrictedPackages = restrictedPackages,
                productivePackages = productivePackages
            )
        } else {
            emptyDailySummary(epochDay, nowMillis)
        }

        // Cache past days permanently once computed; upsert today's live summary row
        if (!isToday || hasUsageStatsPermission(appContext)) {
            insightsDao.upsertDailySummary(computed)
        }
        return computed
    }

    private fun computeSummaryFromUsageEvents(
        epochDay: Long,
        dayStart: Long,
        dayEnd: Long,
        isLiveToday: Boolean,
        nowMillis: Long,
        restrictedPackages: Set<String>,
        productivePackages: Set<String>
    ): DailyInsightSummaryEntity {
        val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyDailySummary(epochDay, nowMillis)

        val (launchablePackages, excludedPackages) = getFilteredPackageSets()
        val queryStart = dayStart - (2 * ONE_HOUR_MILLIS)
        val events = try {
            usm.queryEvents(queryStart, dayEnd) ?: return emptyDailySummary(epochDay, nowMillis)
        } catch (_: Exception) {
            return emptyDailySummary(epochDay, nowMillis)
        }

        val durationByPkg = mutableMapOf<String, Long>()
        val opensByPkg = mutableMapOf<String, Int>()
        val lastOpenTimestampByPkg = mutableMapOf<String, Long>()
        val restrictedBuckets = LongArray(4)

        var keyguardHiddenPickups = 0
        var screenInteractivePickups = 0

        var isScreenInteractive = true
        var isKeyguardLocked = false
        var currentForegroundPkg: String? = null
        var currentForegroundClass: String? = null
        var sessionStartTime = 0L

        fun isValidUserApp(pkg: String): Boolean {
            return pkg in launchablePackages && pkg !in excludedPackages
        }

        fun resolveCategory(pkg: String): AppCategory {
            return when {
                pkg in restrictedPackages -> AppCategory.RESTRICTED
                pkg in productivePackages -> AppCategory.PRODUCTIVE
                else -> AppCategory.OTHER
            }
        }

        fun closeCurrentSession(timestamp: Long) {
            val pkg = currentForegroundPkg
            if (pkg != null && isScreenInteractive && !isKeyguardLocked) {
                val effectiveStart = maxOf(sessionStartTime, dayStart)
                val effectiveEnd = minOf(timestamp, dayEnd)
                if (effectiveEnd > effectiveStart) {
                    val duration = effectiveEnd - effectiveStart
                    if (isValidUserApp(pkg)) {
                        durationByPkg[pkg] = (durationByPkg[pkg] ?: 0L) + duration
                        if (resolveCategory(pkg) == AppCategory.RESTRICTED) {
                            distributeDurationAcrossBuckets(effectiveStart, effectiveEnd, restrictedBuckets)
                        }
                    }
                }
            }
            sessionStartTime = timestamp
        }

        fun maybeRecordAppOpen(pkg: String, timestamp: Long) {
            if (timestamp < dayStart || timestamp > dayEnd) return
            if (!isValidUserApp(pkg)) return
            val lastOpen = lastOpenTimestampByPkg[pkg] ?: 0L
            if (timestamp - lastOpen >= OPEN_DEBOUNCE_MILLIS) {
                opensByPkg[pkg] = (opensByPkg[pkg] ?: 0) + 1
                lastOpenTimestampByPkg[pkg] = timestamp
            }
        }

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val timestamp = event.timeStamp
            if (timestamp < queryStart) continue
            if (timestamp > dayEnd) break

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    val pkg = event.packageName
                    if (pkg != null) {
                        if (pkg != currentForegroundPkg) {
                            closeCurrentSession(timestamp)
                            currentForegroundPkg = pkg
                            currentForegroundClass = event.className
                            sessionStartTime = timestamp
                            if (isScreenInteractive && !isKeyguardLocked) {
                                maybeRecordAppOpen(pkg, timestamp)
                            }
                        } else {
                            currentForegroundClass = event.className
                        }
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED -> {
                    val pausedPkg = event.packageName
                    if (pausedPkg == currentForegroundPkg &&
                        (currentForegroundClass == null || event.className == currentForegroundClass)
                    ) {
                        closeCurrentSession(timestamp)
                        currentForegroundPkg = null
                        currentForegroundClass = null
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN -> {
                    closeCurrentSession(timestamp)
                    when (event.eventType) {
                        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> isScreenInteractive = false
                        UsageEvents.Event.KEYGUARD_SHOWN -> isKeyguardLocked = true
                        else -> {
                            isScreenInteractive = false
                            isKeyguardLocked = true
                        }
                    }
                }
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    if (timestamp >= dayStart && timestamp <= dayEnd) {
                        screenInteractivePickups += 1
                    }
                    isScreenInteractive = true
                    if (!isKeyguardLocked && currentForegroundPkg != null) {
                        sessionStartTime = timestamp
                    }
                }
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    if (timestamp >= dayStart && timestamp <= dayEnd) {
                        keyguardHiddenPickups += 1
                    }
                    isKeyguardLocked = false
                    if (isScreenInteractive && currentForegroundPkg != null) {
                        sessionStartTime = timestamp
                    }
                }
            }
        }

        val canCloseOpenAtEnd = if (isLiveToday) {
            val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val keyguardManager = appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            powerManager?.isInteractive == true && keyguardManager?.isKeyguardLocked != true
        } else {
            true
        }

        if (canCloseOpenAtEnd && isScreenInteractive && !isKeyguardLocked && currentForegroundPkg != null) {
            closeCurrentSession(dayEnd)
        }

        var totalMillis = 0L
        var restrictedMillis = 0L
        var productiveMillis = 0L
        var otherMillis = 0L
        var totalOpens = 0

        val pm = appContext.packageManager
        val topAppsArray = JSONArray()

        val sortedApps = durationByPkg.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }

        for ((pkg, millis) in sortedApps) {
            val category = resolveCategory(pkg)
            val opens = opensByPkg[pkg] ?: 0
            totalMillis += millis
            totalOpens += opens
            when (category) {
                AppCategory.RESTRICTED -> restrictedMillis += millis
                AppCategory.PRODUCTIVE -> productiveMillis += millis
                AppCategory.OTHER -> otherMillis += millis
            }

            val label = resolveAppLabel(pm, pkg)
            val obj = JSONObject().apply {
                put("pkg", pkg)
                put("name", label)
                put("millis", millis)
                put("opens", opens)
                put("category", category.name)
            }
            topAppsArray.put(obj)
        }

        val phonePickups = if (keyguardHiddenPickups > 0) keyguardHiddenPickups else screenInteractivePickups

        return DailyInsightSummaryEntity(
            epochDay = epochDay,
            totalScreenTimeMillis = totalMillis,
            restrictedScreenTimeMillis = restrictedMillis,
            productiveScreenTimeMillis = productiveMillis,
            otherScreenTimeMillis = otherMillis,
            phonePickups = phonePickups,
            totalAppOpens = totalOpens,
            bucketMorningMillis = restrictedBuckets[FocusSessionEntity.BUCKET_MORNING],
            bucketAfternoonMillis = restrictedBuckets[FocusSessionEntity.BUCKET_AFTERNOON],
            bucketEveningMillis = restrictedBuckets[FocusSessionEntity.BUCKET_EVENING],
            bucketNightMillis = restrictedBuckets[FocusSessionEntity.BUCKET_NIGHT],
            topAppsJson = topAppsArray.toString(),
            updatedAtMillis = nowMillis
        )
    }

    /**
     * Splits a foreground interval [startMs, endMs) precisely across the 4 local time-of-day buckets:
     * 0 = Morning (05:00-10:59), 1 = Afternoon (11:00-16:59), 2 = Evening (17:00-21:59), 3 = Night (22:00-04:59).
     */
    private fun distributeDurationAcrossBuckets(startMs: Long, endMs: Long, buckets: LongArray) {
        if (endMs <= startMs) return
        val cal = Calendar.getInstance()
        var cursor = startMs
        while (cursor < endMs) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val bucketIdx = when (hour) {
                in 5..10 -> FocusSessionEntity.BUCKET_MORNING
                in 11..16 -> FocusSessionEntity.BUCKET_AFTERNOON
                in 17..21 -> FocusSessionEntity.BUCKET_EVENING
                else -> FocusSessionEntity.BUCKET_NIGHT
            }

            // Advance calendar to the next bucket boundary
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            when (hour) {
                in 0..4 -> cal.set(Calendar.HOUR_OF_DAY, 5)
                in 5..10 -> cal.set(Calendar.HOUR_OF_DAY, 11)
                in 11..16 -> cal.set(Calendar.HOUR_OF_DAY, 17)
                in 17..21 -> cal.set(Calendar.HOUR_OF_DAY, 22)
                else -> {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 5)
                }
            }

            val nextBoundary = cal.timeInMillis
            val segmentEnd = if (nextBoundary > cursor) minOf(nextBoundary, endMs) else endMs
            val segmentDuration = segmentEnd - cursor
            if (segmentDuration > 0L) {
                buckets[bucketIdx] += segmentDuration
            }
            if (segmentEnd <= cursor) break
            cursor = segmentEnd
        }
    }

    private suspend fun getRestrictedPackageSet(): Set<String> {
        val fromBlocks = BlockRepository.getInstance(appContext).blocks.value
            .flatMap { it.restrictedApps }
        val fromLimits = appLimitDao.getAllLimitsSnapshot()
            .map { it.packageName }
        return (fromBlocks + fromLimits).filter { it.isNotBlank() }.toSet()
    }

    private fun getProductivePackageSet(): Set<String> {
        val fromTaskGoals = BlockRepository.getInstance(appContext).blocks.value
            .flatMap { block ->
                block.goals.filterIsInstance<Goal.AppTime>().map { it.packageName }
            }
        return (fromTaskGoals + appContext.packageName).filter { it.isNotBlank() }.toSet()
    }

    /**
     * Exact same launchable-user-app & system-package exclusion filter as AnalyticsWindow.kt.
     */
    private fun getFilteredPackageSets(): Pair<Set<String>, Set<String>> {
        val pm = appContext.packageManager
        val launchablePackages = mutableSetOf<String>()
        try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val launcherActivities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
            for (res in launcherActivities) {
                res.activityInfo?.packageName?.let { launchablePackages.add(it) }
            }

            val infoIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_INFO)
            val infoActivities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(infoIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(infoIntent, 0)
            }
            for (res in infoActivities) {
                res.activityInfo?.packageName?.let { launchablePackages.add(it) }
            }
        } catch (_: Exception) {}

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val defaultLauncherPkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )?.activityInfo?.packageName
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }

        val excludedPackages = setOfNotNull(
            defaultLauncherPkg,
            "com.sec.android.app.launcher",
            "com.android.systemui",
            "android",
            "com.google.android.permissioncontroller",
            "com.samsung.android.permissioncontroller",
            "com.samsung.android.honeyboard",
            "com.samsung.android.app.aodservice",
            "com.samsung.android.app.cocktailbarservice"
        )

        return launchablePackages to excludedPackages
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return try {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }

    private fun resolveTopTrigger(attempts: List<DisciplineEventEntity>): Pair<String, Int>? {
        if (attempts.isEmpty()) return null
        val pm = appContext.packageManager
        val topEntry = attempts
            .filter { it.packageName.isNotBlank() }
            .groupBy { it.packageName }
            .maxByOrNull { it.value.size }
            ?: return null
        val pkg = topEntry.key
        val count = topEntry.value.size
        val fallbackSource = topEntry.value.firstOrNull()?.sourceName?.takeIf { it.isNotBlank() } ?: pkg
        val appLabel = try {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            fallbackSource
        }
        return appLabel to count
    }

    private fun buildImpulseBuckets(
        morningMillis: Long,
        afternoonMillis: Long,
        eveningMillis: Long,
        nightMillis: Long,
        attemptEvents: List<DisciplineEventEntity>
    ): List<BucketImpulsePoint> {
        val restrictedByBucket = listOf(morningMillis, afternoonMillis, eveningMillis, nightMillis)
        val attemptsByBucket = IntArray(4)
        for (ev in attemptEvents) {
            if (ev.timeBucket in 0..3) {
                attemptsByBucket[ev.timeBucket] += 1
            }
        }
        return List(4) { idx ->
            BucketImpulsePoint(
                bucketIndex = idx,
                label = BUCKET_LABELS[idx],
                restrictedMinutes = (restrictedByBucket[idx] / 60_000L).toInt(),
                blockedAttempts = attemptsByBucket[idx]
            )
        }
    }

    private fun parseTopAppsJson(json: String): List<SegregatedAppUsage> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val result = mutableListOf<SegregatedAppUsage>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val pkg = obj.optString("pkg", "")
                if (pkg.isBlank()) continue
                val name = obj.optString("name", pkg)
                val millis = obj.optLong("millis", 0L)
                val opens = obj.optInt("opens", 0)
                val catStr = obj.optString("category", AppCategory.OTHER.name)
                val category = runCatching { AppCategory.valueOf(catStr) }.getOrDefault(AppCategory.OTHER)
                val minutes = (millis / 60_000L).toInt()
                if (minutes > 0 || opens > 0) {
                    result.add(
                        SegregatedAppUsage(
                            name = name,
                            packageName = pkg,
                            minutes = minutes,
                            opens = opens,
                            category = category,
                            isRestricted = category == AppCategory.RESTRICTED
                        )
                    )
                }
            }
            result.sortedWith(compareByDescending<SegregatedAppUsage> { it.minutes }.thenByDescending { it.opens })
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseRawUsageMillisFromJson(json: String): Map<String, Long> {
        if (json.isBlank()) return emptyMap()
        return try {
            val arr = JSONArray(json)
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

    private fun aggregateWeekApps(summaries: List<DailyInsightSummaryEntity>): List<SegregatedAppUsage> {
        data class MutableAgg(var name: String, var millis: Long, var opens: Int, var category: AppCategory)
        val merged = mutableMapOf<String, MutableAgg>()
        for (summary in summaries) {
            if (summary.topAppsJson.isBlank()) continue
            try {
                val arr = JSONArray(summary.topAppsJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pkg = obj.optString("pkg", "")
                    if (pkg.isBlank()) continue
                    val name = obj.optString("name", pkg)
                    val millis = obj.optLong("millis", 0L)
                    val opens = obj.optInt("opens", 0)
                    val catStr = obj.optString("category", AppCategory.OTHER.name)
                    val category = runCatching { AppCategory.valueOf(catStr) }.getOrDefault(AppCategory.OTHER)
                    val existing = merged[pkg]
                    if (existing == null) {
                        merged[pkg] = MutableAgg(name, millis, opens, category)
                    } else {
                        existing.millis += millis
                        existing.opens += opens
                        if (category == AppCategory.RESTRICTED) {
                            existing.category = AppCategory.RESTRICTED
                        } else if (category == AppCategory.PRODUCTIVE && existing.category == AppCategory.OTHER) {
                            existing.category = AppCategory.PRODUCTIVE
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        return merged.entries
            .map { (pkg, agg) ->
                SegregatedAppUsage(
                    name = agg.name,
                    packageName = pkg,
                    minutes = (agg.millis / 60_000L).toInt(),
                    opens = agg.opens,
                    category = agg.category,
                    isRestricted = agg.category == AppCategory.RESTRICTED
                )
            }
            .filter { it.minutes > 0 || it.opens > 0 }
            .sortedWith(compareByDescending<SegregatedAppUsage> { it.minutes }.thenByDescending { it.opens })
    }

    private fun epochDayToBoundsMillis(epochDay: Long): Pair<Long, Long> {
        val civil = GoalDateUtils.civilFromDays(epochDay)
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, civil.year)
            set(Calendar.MONTH, civil.month - 1)
            set(Calendar.DAY_OF_MONTH, civil.day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    private fun emptyDailySummary(epochDay: Long, updatedAtMillis: Long): DailyInsightSummaryEntity {
        return DailyInsightSummaryEntity(
            epochDay = epochDay,
            totalScreenTimeMillis = 0L,
            restrictedScreenTimeMillis = 0L,
            productiveScreenTimeMillis = 0L,
            otherScreenTimeMillis = 0L,
            phonePickups = 0,
            totalAppOpens = 0,
            bucketMorningMillis = 0L,
            bucketAfternoonMillis = 0L,
            bucketEveningMillis = 0L,
            bucketNightMillis = 0L,
            topAppsJson = "[]",
            updatedAtMillis = updatedAtMillis
        )
    }

    private fun isAttemptEvent(eventType: String): Boolean {
        return eventType == DisciplineEventEntity.TYPE_BLOCK_ATTEMPT ||
            eventType == DisciplineEventEntity.TYPE_LIMIT_ATTEMPT
    }

    companion object {
        private const val PREFS_NAME = "insights_repo_prefs"
        private const val KEY_LAST_PRUNE_EPOCH_DAY = "last_prune_epoch_day"
        private const val ONE_HOUR_MILLIS = 3_600_000L
        private const val OPEN_DEBOUNCE_MILLIS = 3_000L
        private const val ATTEMPT_DEBOUNCE_MILLIS = 15_000L
        private const val RAW_LOG_RETENTION_DAYS = 60L

        private val BUCKET_LABELS = listOf("Morning", "Afternoon", "Evening", "Late Night")

        @Volatile
        private var INSTANCE: InsightsRepository? = null

        fun getInstance(context: Context): InsightsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: InsightsRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
