package com.example.insights

sealed interface InsightResult<out T> {
    data class Learning(val daysCollected: Int, val requiredDays: Int) : InsightResult<Nothing>
    data class Ready<T>(val data: T) : InsightResult<T>
}

data class BestFocusTimeData(
    val startHour: Int,
    val endHour: Int,
    val formattedRange: String,
    val avgUnbrokenChainMin: Int,
    val confidenceDays: Int
)

data class DistractionPeakData(
    val startHour: Int,
    val endHour: Int,
    val formattedRange: String,
    val sharePercent: Int,
    val dominantEventType: String
)

enum class PaceStatus {
    AHEAD,
    ON_TRACK,
    BEHIND
}

data class FocusPaceData(
    val thisWeekMin: Int,
    val typicalWeekMin: Int,
    val deltaMin: Int,
    val status: PaceStatus,
    val elapsedDaysInWeek: Int
)

enum class SweetSpotSource {
    COMPLETION_BUCKET,
    CALIBRATED_FROM_ACTUAL_FOCUS
}

data class SweetSpotData(
    val recommendedMinutes: Int,
    val completionRatePercent: Int,
    val source: SweetSpotSource
)

enum class PersonalInsightNoteType {
    STRONGEST_DAY,
    CLEAN_UNLOCK_STREAK,
    COMPLETION_RATE_30D,
    DISTRACTION_TIP
}

data class PersonalInsightNote(
    val type: PersonalInsightNoteType,
    val title: String,
    val message: String,
    val priorityDayMatch: Boolean = false
)

data class PersonalInsightsSnapshot(
    val generatedForDateKey: String,
    val bestFocusTime: InsightResult<BestFocusTimeData>,
    val distractionPeak: InsightResult<DistractionPeakData>,
    val focusPace: InsightResult<FocusPaceData>,
    val sweetSpot: InsightResult<SweetSpotData>,
    val personalNotes: List<PersonalInsightNote>
) {
    companion object {
        fun empty(todayDateKey: String = InsightDateUtils.todayDateKey()): PersonalInsightsSnapshot {
            return PersonalInsightsSnapshot(
                generatedForDateKey = todayDateKey,
                bestFocusTime = InsightResult.Learning(daysCollected = 0, requiredDays = 7),
                distractionPeak = InsightResult.Learning(daysCollected = 0, requiredDays = 7),
                focusPace = InsightResult.Learning(daysCollected = 0, requiredDays = 7),
                sweetSpot = InsightResult.Learning(daysCollected = 0, requiredDays = 7),
                personalNotes = emptyList()
            )
        }
    }
}
