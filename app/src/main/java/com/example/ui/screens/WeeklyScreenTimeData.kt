package com.example.ui.screens

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.util.getExactUsageMap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

/**
 * Represents a single day's screen time entry for the Sunday–Saturday weekly chart.
 */
data class DailyScreenTimeEntry(
    val dayLetter: String,
    val formattedDate: String,
    val durationMillis: Long
)

/**
 * Structured state object for the "Screen time by week" interactive bar-graph card.
 */
data class WeeklyScreenTimeState(
    val dailyEntries: List<DailyScreenTimeEntry>,
    val dailyAverageMillis: Long,
    val monthlyDayOfWeekAverages: List<Long>,
    val todayIndex: Int = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
)

private val WEEK_DAY_LETTERS = listOf("S", "M", "T", "W", "T", "F", "S")
private const val ONE_HOUR_MILLIS = 3_600_000L
private const val ONE_DAY_MILLIS = 86_400_000L
private const val MAX_EVENTS_LOOKBACK_DAYS = 9

/**
 * Formats a duration in milliseconds into a compact string like "7h 44m", "8h", or "45m".
 */
fun formatDurationMillis(durationMillis: Long): String {
    val totalMinutes = (durationMillis / 60_000L).toInt().coerceAtLeast(0)
    return if (totalMinutes >= 60) {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    } else {
        "${totalMinutes}m"
    }
}

/**
 * Computes a clean dynamic Y-axis ceiling (in hours) above the highest value so that
 * both the ceiling and midpoint labels are whole hours.
 */
internal fun computeWeeklyYAxisMaxHours(maxDurationMillis: Long): Int {
    val maxHours = maxDurationMillis.toDouble() / ONE_HOUR_MILLIS.toDouble()
    if (maxHours <= 0.0) return 2
    val rawEvenCeiling = (ceil(maxHours / 2.0).toInt() * 2).coerceAtLeast(2)
    return when {
        rawEvenCeiling <= 2 -> 2
        rawEvenCeiling <= 4 -> 4
        rawEvenCeiling <= 6 -> 6
        rawEvenCeiling <= 8 -> 8
        rawEvenCeiling <= 10 -> 10
        rawEvenCeiling <= 12 -> 12
        rawEvenCeiling <= 14 -> 14
        rawEvenCeiling <= 16 -> 16
        rawEvenCeiling <= 20 -> 20
        else -> 24
    }
}

/**
 * Builds the exact same launchable and excluded package sets used by Insights [fetchRealUsageStats]
 * so daily totals match the Insights screen accurately.
 */
private fun getFilteredPackageSets(context: Context): Pair<Set<String>, Set<String>> {
    val pm = context.packageManager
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

/**
 * Computes filtered exact screen time millis for a single day window using [getExactUsageMap].
 */
private fun queryFilteredExactDayMillis(
    context: Context,
    dayStart: Long,
    dayEnd: Long,
    launchablePackages: Set<String>,
    excludedPackages: Set<String>
): Long {
    if (dayEnd <= dayStart) return 0L
    return try {
        val usageMap = getExactUsageMap(context, dayStart, dayEnd)
        usageMap.entries
            .filter { (pkg, millis) ->
                millis > 0L && pkg in launchablePackages && pkg !in excludedPackages
            }
            .sumOf { it.value }
    } catch (_: Exception) {
        0L
    }
}

/**
 * Fallback query for historical days beyond OS UsageEvents retention using daily UsageStats buckets.
 * Returns 0L when historical stats are unavailable for that day.
 */
private fun queryFilteredDailyBucketFallbackMillis(
    usm: UsageStatsManager?,
    dayStart: Long,
    dayEnd: Long,
    targetYear: Int,
    targetDayOfYear: Int,
    launchablePackages: Set<String>,
    excludedPackages: Set<String>
): Long {
    if (usm == null || dayEnd <= dayStart) return 0L
    return try {
        val queryStart = dayStart - (2 * ONE_HOUR_MILLIS)
        val queryEnd = dayEnd + (2 * ONE_HOUR_MILLIS)
        val statsList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, queryStart, queryEnd)
            ?: return 0L
        if (statsList.isEmpty()) return 0L

        val cal = Calendar.getInstance()
        val perPackageMax = mutableMapOf<String, Long>()
        for (stat in statsList) {
            val pkg = stat.packageName ?: continue
            if (pkg !in launchablePackages || pkg in excludedPackages) continue
            val foreground = stat.totalTimeInForeground
            if (foreground <= 0L) continue

            // Attribute the bucket to the calendar day containing its midpoint (or start)
            val midpoint = (stat.firstTimeStamp + stat.lastTimeStamp) / 2L
            cal.timeInMillis = midpoint
            if (cal.get(Calendar.YEAR) == targetYear && cal.get(Calendar.DAY_OF_YEAR) == targetDayOfYear) {
                val clamped = foreground.coerceAtMost(ONE_DAY_MILLIS)
                val existing = perPackageMax[pkg] ?: 0L
                if (clamped > existing) {
                    perPackageMax[pkg] = clamped
                }
            }
        }
        perPackageMax.values.sum().coerceAtMost(ONE_DAY_MILLIS)
    } catch (_: Exception) {
        0L
    }
}

/**
 * Computes exact per-day screen time for the current week (Sunday to Saturday)
 * and 28-day day-of-week averages using the exact same UsageStats filtering logic
 * as the Insights screen.
 */
fun fetchWeeklyScreenTimeStats(context: Context): WeeklyScreenTimeState {
    val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
    val nowMillis = System.currentTimeMillis()
    val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val todayIndex = (todayCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6) // Sun = 0 .. Sat = 6

    val weekStartCal = (todayCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, -todayIndex)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    return try {
        val (launchablePackages, excludedPackages) = getFilteredPackageSets(context)
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

        val dailyEntries = mutableListOf<DailyScreenTimeEntry>()
        val currentWeekMillisByDay = LongArray(7)

        for (dayIdx in 0 until 7) {
            val dayCal = (weekStartCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayIdx)
            }
            val dayStart = dayCal.timeInMillis
            val nextMidnight = (dayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis

            val durationMillis = if (dayIdx > todayIndex) {
                0L
            } else {
                val effectiveEnd = minOf(nextMidnight, nowMillis)
                queryFilteredExactDayMillis(
                    context = context,
                    dayStart = dayStart,
                    dayEnd = effectiveEnd,
                    launchablePackages = launchablePackages,
                    excludedPackages = excludedPackages
                )
            }

            currentWeekMillisByDay[dayIdx] = durationMillis
            dailyEntries.add(
                DailyScreenTimeEntry(
                    dayLetter = WEEK_DAY_LETTERS[dayIdx],
                    formattedDate = dateFormat.format(dayCal.time),
                    durationMillis = durationMillis
                )
            )
        }

        val elapsedDaysCount = (todayIndex + 1).coerceAtLeast(1)
        val elapsedTotalMillis = (0..todayIndex).sumOf { currentWeekMillisByDay[it] }
        val dailyAverageMillis = elapsedTotalMillis / elapsedDaysCount

        // Past 28 days weekday averages (Sun=0 .. Sat=6)
        val weekdaySums = LongArray(7)
        val weekdayCounts = IntArray(7)

        // Reuse already-computed exact totals for elapsed days of the current week
        for (dayIdx in 0..todayIndex) {
            val millis = currentWeekMillisByDay[dayIdx]
            if (millis > 0L) {
                weekdaySums[dayIdx] += millis
                weekdayCounts[dayIdx] += 1
            }
        }

        // Gather remaining historical days up to 28 days back (from yesterday - todayIndex down)
        for (daysAgo in (todayIndex + 1) until 28) {
            val dayCal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayStart = dayCal.timeInMillis
            val dayEnd = (dayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis
            val weekdayIdx = (dayCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)

            val exactMillis = if (daysAgo <= MAX_EVENTS_LOOKBACK_DAYS) {
                queryFilteredExactDayMillis(
                    context = context,
                    dayStart = dayStart,
                    dayEnd = dayEnd,
                    launchablePackages = launchablePackages,
                    excludedPackages = excludedPackages
                )
            } else {
                0L
            }

            val dayTotalMillis = if (exactMillis > 0L) {
                exactMillis
            } else {
                queryFilteredDailyBucketFallbackMillis(
                    usm = usm,
                    dayStart = dayStart,
                    dayEnd = dayEnd,
                    targetYear = dayCal.get(Calendar.YEAR),
                    targetDayOfYear = dayCal.get(Calendar.DAY_OF_YEAR),
                    launchablePackages = launchablePackages,
                    excludedPackages = excludedPackages
                )
            }

            if (dayTotalMillis > 0L) {
                weekdaySums[weekdayIdx] += dayTotalMillis
                weekdayCounts[weekdayIdx] += 1
            }
        }

        val monthlyAverages = List(7) { idx ->
            if (weekdayCounts[idx] > 0) weekdaySums[idx] / weekdayCounts[idx] else 0L
        }

        WeeklyScreenTimeState(
            dailyEntries = dailyEntries,
            dailyAverageMillis = dailyAverageMillis,
            monthlyDayOfWeekAverages = monthlyAverages,
            todayIndex = todayIndex
        )
    } catch (_: Exception) {
        emptyWeeklyScreenTimeState(dateFormat, weekStartCal, todayIndex)
    }
}

private fun emptyWeeklyScreenTimeState(
    dateFormat: SimpleDateFormat,
    weekStartCal: Calendar,
    todayIndex: Int
): WeeklyScreenTimeState {
    val entries = List(7) { idx ->
        val dayCal = (weekStartCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, idx)
        }
        DailyScreenTimeEntry(
            dayLetter = WEEK_DAY_LETTERS[idx],
            formattedDate = dateFormat.format(dayCal.time),
            durationMillis = 0L
        )
    }
    return WeeklyScreenTimeState(
        dailyEntries = entries,
        dailyAverageMillis = 0L,
        monthlyDayOfWeekAverages = List(7) { 0L },
        todayIndex = todayIndex
    )
}

/**
 * Preview fallback state used ONLY when Usage Access permission is not granted.
 */
fun getFallbackWeeklyScreenTimeState(): WeeklyScreenTimeState {
    val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
    val todayCal = Calendar.getInstance()
    val todayIndex = (todayCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
    val weekStartCal = (todayCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, -todayIndex)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    // Representative weekly durations in minutes matching the visual cadence of the Insights screen
    val sampleMinutes = listOf(0L, 535L, 560L, 675L, 527L, 380L, 540L)
    val monthlyAvgMinutes = listOf(420L, 480L, 515L, 545L, 510L, 495L, 530L)

    val entries = List(7) { idx ->
        val dayCal = (weekStartCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, idx)
        }
        DailyScreenTimeEntry(
            dayLetter = WEEK_DAY_LETTERS[idx],
            formattedDate = dateFormat.format(dayCal.time),
            durationMillis = sampleMinutes[idx] * 60_000L
        )
    }

    val nonZeroElapsed = sampleMinutes.filter { it > 0L }
    val avgMillis = if (nonZeroElapsed.isNotEmpty()) {
        (nonZeroElapsed.average() * 60_000.0).toLong()
    } else {
        0L
    }

    return WeeklyScreenTimeState(
        dailyEntries = entries,
        dailyAverageMillis = avgMillis,
        monthlyDayOfWeekAverages = monthlyAvgMinutes.map { it * 60_000L },
        todayIndex = todayIndex
    )
}
