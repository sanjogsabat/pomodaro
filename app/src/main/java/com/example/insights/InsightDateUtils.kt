package com.example.insights

import com.example.data.GoalDateUtils
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure Kotlin, API 24+ safe date/time helpers for Personal Insights (no java.time desugaring required).
 * Produces ISO-8601 local date keys ("YYYY-MM-DD") and ISO weekdays (1 = Monday .. 7 = Sunday).
 */
object InsightDateUtils {

    const val ONE_MINUTE_MS = 60_000L
    const val RETENTION_DAYS = 180L

    private val DAY_NAMES = arrayOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    )

    private val DATE_KEY_REGEX = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")

    fun epochDayFromDateKey(dateKey: String): Long? {
        val match = DATE_KEY_REGEX.matchEntire(dateKey) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return GoalDateUtils.daysFromCivil(year, month, day)
    }

    fun dateKeyFromEpochDay(epochDay: Long): String {
        val civil = GoalDateUtils.civilFromDays(epochDay)
        return String.format(Locale.US, "%04d-%02d-%02d", civil.year, civil.month, civil.day)
    }

    fun dateKeyFromTimestamp(
        timestampMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val epochDay = GoalDateUtils.epochDayFromTimestamp(timestampMs, timeZone)
        return dateKeyFromEpochDay(epochDay)
    }

    fun todayDateKey(timeZone: TimeZone = TimeZone.getDefault()): String {
        return dateKeyFromEpochDay(GoalDateUtils.todayEpochDay(timeZone))
    }

    fun minusDays(dateKey: String, days: Long): String {
        val epochDay = epochDayFromDateKey(dateKey) ?: return dateKey
        return dateKeyFromEpochDay(epochDay - days)
    }

    fun ageDays(recordDateKey: String, todayDateKey: String): Long {
        val recordEpoch = epochDayFromDateKey(recordDateKey) ?: return Long.MAX_VALUE
        val todayEpoch = epochDayFromDateKey(todayDateKey) ?: return Long.MAX_VALUE
        return todayEpoch - recordEpoch
    }

    /**
     * Returns ISO day of week: 1 = Monday .. 7 = Sunday.
     */
    fun dayOfWeekIsoFromEpochDay(epochDay: Long): Int {
        return GoalDateUtils.dayOfWeekIndexMondayFirst(epochDay) + 1
    }

    fun dayOfWeekIsoFromDateKey(dateKey: String): Int {
        val epochDay = epochDayFromDateKey(dateKey) ?: return 1
        return dayOfWeekIsoFromEpochDay(epochDay)
    }

    fun dayOfWeekIsoFromTimestamp(
        timestampMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val epochDay = GoalDateUtils.epochDayFromTimestamp(timestampMs, timeZone)
        return dayOfWeekIsoFromEpochDay(epochDay)
    }

    fun dayNameFromIso(dayOfWeek: Int): String {
        return DAY_NAMES[(dayOfWeek - 1).coerceIn(0, 6)]
    }

    fun hourOfDayFromTimestamp(
        timestampMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = timestampMs
        }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun weekStartMondayEpochDay(epochDay: Long): Long {
        return GoalDateUtils.weekStartMonday(epochDay)
    }

    fun formatHour12(hour24: Int): String {
        val normalized = ((hour24 % 24) + 24) % 24
        return when (normalized) {
            0 -> "12 AM"
            in 1..11 -> "$normalized AM"
            12 -> "12 PM"
            else -> "${normalized - 12} PM"
        }
    }

    fun formatHourRange(startHour: Int, endHour: Int): String {
        return "${formatHour12(startHour)} \u2013 ${formatHour12(endHour)}"
    }

    data class HourlyFocusSlice(
        val hourOfDay: Int,
        val localDateKey: String,
        val minutes: Double
    )

    /**
     * Splits [actualFocusedMin] proportionally across exact local clock hours (0..23)
     * between [startTimestampMs] and [endTimestampMs], handling midnight crossover accurately.
     */
    fun splitFocusMinutesByHour(
        startTimestampMs: Long,
        endTimestampMs: Long,
        actualFocusedMin: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<HourlyFocusSlice> {
        if (actualFocusedMin <= 0) return emptyList()
        val totalWallMs = endTimestampMs - startTimestampMs
        if (totalWallMs <= 0L) {
            val cal = Calendar.getInstance(timeZone).apply { timeInMillis = startTimestampMs }
            val dateKey = dateKeyFromTimestamp(startTimestampMs, timeZone)
            return listOf(HourlyFocusSlice(cal.get(Calendar.HOUR_OF_DAY), dateKey, actualFocusedMin.toDouble()))
        }

        val result = mutableListOf<HourlyFocusSlice>()
        val cal = Calendar.getInstance(timeZone)
        var cursor = startTimestampMs

        while (cursor < endTimestampMs) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val dateKey = dateKeyFromEpochDay(
                GoalDateUtils.daysFromCivil(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
            )

            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.HOUR_OF_DAY, 1)

            val nextHourBoundary = cal.timeInMillis
            val segmentEnd = if (nextHourBoundary > cursor) minOf(nextHourBoundary, endTimestampMs) else endTimestampMs
            val segmentMs = segmentEnd - cursor
            if (segmentMs > 0L) {
                val proportionalMinutes = actualFocusedMin.toDouble() * (segmentMs.toDouble() / totalWallMs.toDouble())
                result.add(HourlyFocusSlice(hour, dateKey, proportionalMinutes))
            }
            if (segmentEnd <= cursor) break
            cursor = segmentEnd
        }

        return result
    }
}
