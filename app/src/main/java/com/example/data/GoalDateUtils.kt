package com.example.data

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure JVM epoch-day and calendar utilities (API 24+ safe without coreLibraryDesugaring).
 * Produces epochDay values identical to java.time.LocalDate.toEpochDay().
 */
object GoalDateUtils {
    private val SHORT_MONTHS = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    data class CivilDate(val year: Int, val month: Int, val day: Int)

    fun todayEpochDay(timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        return daysFromCivil(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Howard Hinnant's civil-from-days algorithm: exact proleptic Gregorian epoch day.
     */
    fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val y = year - if (month <= 2) 1 else 0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = (y - era * 400).toLong()
        val m = month.toLong()
        val doy = (153L * (m + if (m > 2) -3L else 9L) + 2L) / 5L + day - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era.toLong() * 146097L + doe - 719468L
    }

    /**
     * Inverse of [daysFromCivil]: converts epoch day back to (year, month 1..12, day 1..31).
     */
    fun civilFromDays(epochDay: Long): CivilDate {
        val z = epochDay + 719468L
        val era = (if (z >= 0) z else z - 146096L) / 146097L
        val doe = (z - era * 146097L)
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = doy - (153L * mp + 2L) / 5L + 1L
        val m = mp + if (mp < 10L) 3L else -9L
        val year = (y + if (m <= 2L) 1L else 0L).toInt()
        return CivilDate(year, m.toInt(), d.toInt())
    }

    /**
     * Returns ISO day of week: Monday = 0, Tuesday = 1, ..., Sunday = 6.
     * Note: epochDay 0 (1970-01-01) was Thursday (index 3).
     */
    fun dayOfWeekIndexMondayFirst(epochDay: Long): Int {
        return (((epochDay + 3L) % 7L + 7L) % 7L).toInt()
    }

    /**
     * Returns short month + 2-digit year label, e.g., "Dec '26".
     */
    fun shortMonthYear(epochDay: Long): String {
        val date = civilFromDays(epochDay)
        val monthLabel = SHORT_MONTHS[(date.month - 1).coerceIn(0, 11)]
        val yy = ((date.year % 100) + 100) % 100
        return "$monthLabel '${yy.toString().padStart(2, '0')}"
    }

    /**
     * Converts an epoch timestamp in milliseconds to a local calendar epoch day.
     * API 24+ safe equivalent of Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay().
     */
    fun epochDayFromTimestamp(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = timestampMillis
        }
        return daysFromCivil(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Computes consecutive met days bounded by [createdEpochDay].
     * Past unmarked days and COMPLETED days count as met; today counts only once explicitly COMPLETED
     * (it auto-passes after the end of the day). Marking today MISSED resets the streak to 0.
     */
    fun calculateStreak(
        createdEpochDay: Long,
        todayEpochDay: Long,
        logsByDay: Map<Long, String>
    ): Int {
        val todayStatus = logsByDay[todayEpochDay]
        if (todayStatus == GoalLogEntity.STATUS_MISSED) return 0

        var day = if (todayStatus == GoalLogEntity.STATUS_COMPLETED) {
            todayEpochDay
        } else {
            todayEpochDay - 1L
        }

        var streak = 0
        while (day >= createdEpochDay) {
            if (logsByDay[day] == GoalLogEntity.STATUS_MISSED) {
                break
            }
            streak++
            day--
        }
        return streak
    }

    /**
     * Returns short month label, e.g., "Dec".
     */
    fun shortMonth(epochDay: Long): String {
        val date = civilFromDays(epochDay)
        return SHORT_MONTHS[(date.month - 1).coerceIn(0, 11)]
    }

    /**
     * Returns the Monday epochDay for the week containing [epochDay].
     */
    fun weekStartMonday(epochDay: Long): Long {
        return epochDay - dayOfWeekIndexMondayFirst(epochDay)
    }

    data class HeatmapMonthMarker(
        val col: Int,
        val fullLabel: String,
        val shortLabel: String,
        val year: Int,
        val month: Int
    )

    data class HeatmapMonthLayout(
        val firstWeekMonday: Long,
        val boundaryCols: Set<Int>,
        val markers: List<HeatmapMonthMarker>
    )

    data class PlacedHeatmapLabel(
        val col: Int,
        val text: String,
        val xPx: Float
    )

    /**
     * Computes month boundary columns and header markers anchored strictly to [todayEpochDay]
     * with Monday as row 0 through Sunday as row 6. Future dates (> [todayEpochDay]) never
     * produce a month header label or month boundary divider.
     */
    fun computeHeatmapMonthLayout(
        todayEpochDay: Long,
        weeks: Int
    ): HeatmapMonthLayout {
        val currentWeekMonday = weekStartMonday(todayEpochDay)
        val firstWeekMonday = currentWeekMonday - (weeks - 1) * 7L
        val boundaryCols = linkedSetOf<Int>()
        val markers = mutableListOf<HeatmapMonthMarker>()
        var lastMonthKey = -1

        for (col in 0 until weeks) {
            val weekStart = firstWeekMonday + col * 7L
            // Check if the 1st of any month falls within this week AND is <= todayEpochDay
            var firstOfMonthEpoch: Long? = null
            for (d in 0 until 7) {
                val ed = weekStart + d
                if (ed > todayEpochDay) break
                val civil = civilFromDays(ed)
                if (civil.day == 1) {
                    firstOfMonthEpoch = ed
                    break
                }
            }

            if (firstOfMonthEpoch != null) {
                val civil = civilFromDays(firstOfMonthEpoch)
                val monthKey = civil.year * 12 + civil.month
                if (monthKey != lastMonthKey) {
                    if (col > 0 && lastMonthKey != -1) {
                        boundaryCols.add(col)
                    }
                    // Avoid cramped collision if col 0 label is immediately adjacent to col 1
                    if (markers.isNotEmpty() && col - markers.last().col <= 1) {
                        markers.removeAt(markers.lastIndex)
                    }
                    markers.add(
                        HeatmapMonthMarker(
                            col = col,
                            fullLabel = shortMonthYear(firstOfMonthEpoch),
                            shortLabel = shortMonth(firstOfMonthEpoch),
                            year = civil.year,
                            month = civil.month
                        )
                    )
                    lastMonthKey = monthKey
                }
            } else if (col == 0) {
                val startCivil = civilFromDays(weekStart)
                lastMonthKey = startCivil.year * 12 + startCivil.month
                markers.add(
                    HeatmapMonthMarker(
                        col = 0,
                        fullLabel = shortMonthYear(weekStart),
                        shortLabel = shortMonth(weekStart),
                        year = startCivil.year,
                        month = startCivil.month
                    )
                )
            }
        }

        return HeatmapMonthLayout(
            firstWeekMonday = firstWeekMonday,
            boundaryCols = boundaryCols,
            markers = markers
        )
    }

    /**
     * Resolves non-overlapping, non-clipping month label X positions aligned to the left edge
     * of each separated month section. If a trailing month label would clip at the right edge,
     * falls back to a short right-aligned label (e.g., "Jan") and shortens/drops a colliding
     * previous label if needed.
     */
    fun resolveHeatmapLabelPlacements(
        markers: List<HeatmapMonthMarker>,
        colXPositions: FloatArray,
        gridWidthPx: Float,
        minSpacingPx: Float,
        useFullLabel: Boolean = true,
        measureWidth: (String) -> Float
    ): List<PlacedHeatmapLabel> {
        if (markers.isEmpty() || gridWidthPx <= 0f) return emptyList()

        data class MutablePlacement(
            val marker: HeatmapMonthMarker,
            var text: String,
            var width: Float,
            var x: Float
        )

        val placed = mutableListOf<MutablePlacement>()

        for (i in markers.indices) {
            val marker = markers[i]
            if (marker.col !in colXPositions.indices) continue

            val preferredText = if (useFullLabel) marker.fullLabel else marker.shortLabel
            val preferredWidth = measureWidth(preferredText)
            val startX = colXPositions[marker.col]
            val isLast = i == markers.lastIndex

            val text: String
            val width: Float
            val x: Float

            if (startX + preferredWidth <= gridWidthPx) {
                text = preferredText
                width = preferredWidth
                x = startX
            } else if (isLast) {
                val shortText = marker.shortLabel
                val shortWidth = measureWidth(shortText)
                text = shortText
                width = shortWidth
                x = (gridWidthPx - shortWidth).coerceAtLeast(0f)
            } else {
                val shortText = marker.shortLabel
                val shortWidth = measureWidth(shortText)
                if (startX + shortWidth <= gridWidthPx) {
                    text = shortText
                    width = shortWidth
                    x = startX
                } else {
                    continue
                }
            }

            if (placed.isNotEmpty()) {
                val prev = placed.last()
                if (x < prev.x + prev.width + minSpacingPx) {
                    if (prev.text != prev.marker.shortLabel) {
                        val prevShort = prev.marker.shortLabel
                        val prevShortW = measureWidth(prevShort)
                        if (x >= prev.x + prevShortW + minSpacingPx) {
                            prev.text = prevShort
                            prev.width = prevShortW
                        } else if (isLast) {
                            placed.removeAt(placed.lastIndex)
                        } else {
                            continue
                        }
                    } else if (isLast) {
                        placed.removeAt(placed.lastIndex)
                    } else {
                        continue
                    }
                }
            }

            placed.add(MutablePlacement(marker, text, width, x))
        }

        return placed.map { PlacedHeatmapLabel(it.marker.col, it.text, it.x) }
    }
}
