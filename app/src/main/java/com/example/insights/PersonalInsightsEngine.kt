package com.example.insights

import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Kotlin, deterministic Personal Insights calculation engine with zero Android Context dependencies.
 * Uses API 24+ safe ISO date keys ("YYYY-MM-DD") and optional [timeZone] injection for deterministic testing.
 */
class PersonalInsightsEngine(
    private val timeZone: TimeZone = TimeZone.getDefault()
) {

    fun recencyWeight(ageDays: Long): Double = when {
        ageDays < 0L || ageDays >= RETENTION_DAYS -> 0.0
        ageDays < 30L -> 1.00
        ageDays < 90L -> 0.35
        else -> 0.10
    }

    fun computeSnapshot(
        todayDateKey: String,
        sessions: List<InsightFocusSessionEntity>,
        impulses: List<InsightImpulseEventEntity>,
        dailySnapshots: List<InsightDailySnapshotEntity>
    ): PersonalInsightsSnapshot {
        val todayEpoch = InsightDateUtils.epochDayFromDateKey(todayDateKey)
            ?: return PersonalInsightsSnapshot.empty(todayDateKey)

        // Apply strict hygiene + 180-day window + startTimestampMs deduplication
        val validSessions = sessions
            .asSequence()
            .filter { s ->
                s.plannedDurationMin >= MIN_PLANNED_FOCUS_MIN &&
                    s.actualFocusedMin >= MIN_ACTUAL_FOCUS_MIN &&
                    isWithinWindow(s.localDateKey, todayDateKey)
            }
            .distinctBy { it.startTimestampMs }
            .sortedBy { it.startTimestampMs }
            .toList()

        val validImpulses = impulses
            .asSequence()
            .filter { e ->
                e.eventType in InsightImpulseEventEntity.VALID_TYPES &&
                    e.hourOfDay in 0..23 &&
                    isWithinWindow(e.localDateKey, todayDateKey)
            }
            .sortedBy { it.timestampMs }
            .toList()

        val validSnapshots = dailySnapshots
            .asSequence()
            .filter { isWithinWindow(it.localDateKey, todayDateKey) }
            .associateBy { it.localDateKey }
            .values
            .sortedBy { it.localDateKey }

        val bestFocusTime = computeBestFocusTime(todayDateKey, validSessions)
        val distractionPeak = computeDistractionPeak(todayDateKey, validImpulses, validSnapshots)
        val focusPace = computeFocusPace(todayDateKey, todayEpoch, validSessions, validSnapshots)
        val sweetSpot = computeSweetSpot(todayDateKey, validSessions)
        val notes = computePersonalNotes(
            todayDateKey = todayDateKey,
            todayEpoch = todayEpoch,
            validSessions = validSessions,
            validImpulses = validImpulses,
            validSnapshots = validSnapshots,
            distractionPeak = distractionPeak
        )

        return PersonalInsightsSnapshot(
            generatedForDateKey = todayDateKey,
            bestFocusTime = bestFocusTime,
            distractionPeak = distractionPeak,
            focusPace = focusPace,
            sweetSpot = sweetSpot,
            personalNotes = notes
        )
    }

    internal fun computeBestFocusTime(
        todayDateKey: String,
        validSessions: List<InsightFocusSessionEntity>
    ): InsightResult<BestFocusTimeData> {
        val distinctFocusDays = validSessions.map { it.localDateKey }.toSet().size
        if (distinctFocusDays < MIN_CONFIDENCE_DAYS || validSessions.size < MIN_TOTAL_SESSIONS) {
            return InsightResult.Learning(daysCollected = distinctFocusDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val hourScore = DoubleArray(24)
        val distinctDaysPerHour = Array(24) { mutableSetOf<String>() }

        var weightedChainDurationSum = 0.0
        var weightedChainCount = 0.0

        val sessionsByDay = validSessions.groupBy { it.localDateKey }
        for ((dateKey, daySessions) in sessionsByDay) {
            val age = InsightDateUtils.ageDays(dateKey, todayDateKey)
            val weight = recencyWeight(age)
            if (weight <= 0.0) continue

            val sorted = daySessions.sortedBy { it.startTimestampMs }
            val chains = buildChains(sorted)

            for (chain in chains) {
                val completedCount = chain.count { it.completed }
                if (completedCount > 0) {
                    val unbrokenMinutes = chain.filter { it.completed }.sumOf { it.actualFocusedMin }
                    weightedChainDurationSum += unbrokenMinutes * weight
                    weightedChainCount += weight
                }

                for (session in chain) {
                    val multiplier = when {
                        !session.completed -> 0.40
                        completedCount <= 1 -> 1.00
                        completedCount == 2 -> 1.35
                        else -> 1.70
                    }

                    val slices = InsightDateUtils.splitFocusMinutesByHour(
                        startTimestampMs = session.startTimestampMs,
                        endTimestampMs = session.endTimestampMs,
                        actualFocusedMin = session.actualFocusedMin,
                        timeZone = timeZone
                    )
                    for (slice in slices) {
                        val h = slice.hourOfDay.coerceIn(0, 23)
                        hourScore[h] += slice.minutes * multiplier * weight
                        distinctDaysPerHour[h].add(slice.localDateKey)
                    }
                }
            }
        }

        val adjustedHourScore = DoubleArray(24) { h ->
            val consistencyFactor = distinctDaysPerHour[h].size.coerceAtMost(7) / 7.0
            hourScore[h] * consistencyFactor
        }

        var bestStart = -1
        var bestTwoHourScore = -1.0
        for (h in 0 until 24) {
            val hNext = (h + 1) % 24
            if (distinctDaysPerHour[h].size < 3 && distinctDaysPerHour[hNext].size < 3) continue
            val pairScore = adjustedHourScore[h] + adjustedHourScore[hNext]
            val isStrictlyBetter = pairScore > bestTwoHourScore + 1e-6
            val isTieWithStrongerStart = bestStart != -1 &&
                kotlin.math.abs(pairScore - bestTwoHourScore) <= 1e-6 &&
                adjustedHourScore[h] > adjustedHourScore[bestStart]
            if (isStrictlyBetter || isTieWithStrongerStart) {
                bestTwoHourScore = pairScore
                bestStart = h
            }
        }

        if (bestStart == -1 || bestTwoHourScore <= 0.0) {
            return InsightResult.Learning(daysCollected = distinctFocusDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val secondHour = (bestStart + 1) % 24
        val peakHourScore = maxOf(adjustedHourScore[bestStart], adjustedHourScore[secondHour])
        val expandThreshold = 0.55 * peakHourScore

        val prevHour = (bestStart + 23) % 24
        val nextHour = (bestStart + 2) % 24
        val canPrepend = distinctDaysPerHour[prevHour].size >= 3 && adjustedHourScore[prevHour] >= expandThreshold
        val canAppend = distinctDaysPerHour[nextHour].size >= 3 && adjustedHourScore[nextHour] >= expandThreshold

        var windowStart = bestStart
        var windowLength = 2
        when {
            canPrepend && canAppend -> {
                if (adjustedHourScore[prevHour] > adjustedHourScore[nextHour]) {
                    windowStart = prevHour
                }
                windowLength = 3
            }
            canPrepend -> {
                windowStart = prevHour
                windowLength = 3
            }
            canAppend -> {
                windowLength = 3
            }
        }

        val windowEnd = (windowStart + windowLength) % 24
        val windowDays = mutableSetOf<String>()
        for (offset in 0 until windowLength) {
            windowDays.addAll(distinctDaysPerHour[(windowStart + offset) % 24])
        }

        val avgChainMin = if (weightedChainCount > 0.0) {
            (weightedChainDurationSum / weightedChainCount).roundToInt()
        } else {
            validSessions.map { it.actualFocusedMin }.average().roundToInt()
        }

        return InsightResult.Ready(
            BestFocusTimeData(
                startHour = windowStart,
                endHour = windowEnd,
                formattedRange = InsightDateUtils.formatHourRange(windowStart, windowEnd),
                avgUnbrokenChainMin = avgChainMin,
                confidenceDays = windowDays.size
            )
        )
    }

    internal fun computeDistractionPeak(
        todayDateKey: String,
        validImpulses: List<InsightImpulseEventEntity>,
        validSnapshots: List<InsightDailySnapshotEntity>
    ): InsightResult<DistractionPeakData> {
        val activeDays = (validSnapshots.map { it.localDateKey } + validImpulses.map { it.localDateKey })
            .toSet()
            .size

        if (activeDays < MIN_CONFIDENCE_DAYS || validImpulses.size < MIN_IMPULSE_EVENTS) {
            return InsightResult.Learning(daysCollected = activeDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val hourScore = DoubleArray(24)
        val distinctDaysPerHour = Array(24) { mutableSetOf<String>() }
        val typeScorePerHour = Array(24) { mutableMapOf<String, Double>() }
        var totalWeightedScore = 0.0

        for (event in validImpulses) {
            val weight = recencyWeight(InsightDateUtils.ageDays(event.localDateKey, todayDateKey))
            if (weight <= 0.0) continue

            val eventSeverity = when (event.eventType) {
                InsightImpulseEventEntity.TYPE_BLOCKED_OPEN -> 1.0
                InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M -> 2.0
                InsightImpulseEventEntity.TYPE_HEART_SPENT -> 3.0
                else -> continue
            }

            val score = eventSeverity * weight
            val h = event.hourOfDay.coerceIn(0, 23)
            hourScore[h] += score
            totalWeightedScore += score
            distinctDaysPerHour[h].add(event.localDateKey)
            typeScorePerHour[h][event.eventType] = (typeScorePerHour[h][event.eventType] ?: 0.0) + score
        }

        if (totalWeightedScore <= 0.0) {
            return InsightResult.Learning(daysCollected = activeDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        var bestStart = -1
        var bestScore = -1.0
        for (h in 0 until 24) {
            val hNext = (h + 1) % 24
            val pairDays = distinctDaysPerHour[h] + distinctDaysPerHour[hNext]
            if (pairDays.size < 3) continue
            val pairScore = hourScore[h] + hourScore[hNext]
            if (pairScore > bestScore) {
                bestScore = pairScore
                bestStart = h
            }
        }

        if (bestStart == -1 || bestScore <= 0.0) {
            return InsightResult.Learning(daysCollected = activeDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val shareFraction = bestScore / totalWeightedScore
        if (shareFraction < MIN_DISTRACTION_PEAK_SHARE) {
            // Flat / uniform distraction taps — refuse to fabricate a fake peak
            return InsightResult.Learning(daysCollected = activeDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val hNext = (bestStart + 1) % 24
        val mergedTypeScores = mutableMapOf<String, Double>()
        for ((type, score) in typeScorePerHour[bestStart]) {
            mergedTypeScores[type] = (mergedTypeScores[type] ?: 0.0) + score
        }
        for ((type, score) in typeScorePerHour[hNext]) {
            mergedTypeScores[type] = (mergedTypeScores[type] ?: 0.0) + score
        }
        val dominantType = mergedTypeScores.maxByOrNull { it.value }?.key
            ?: InsightImpulseEventEntity.TYPE_BLOCKED_OPEN

        val endHour = (bestStart + 2) % 24
        return InsightResult.Ready(
            DistractionPeakData(
                startHour = bestStart,
                endHour = endHour,
                formattedRange = InsightDateUtils.formatHourRange(bestStart, endHour),
                sharePercent = (shareFraction * 100.0).roundToInt().coerceIn(0, 100),
                dominantEventType = dominantType
            )
        )
    }

    internal fun computeFocusPace(
        todayDateKey: String,
        todayEpoch: Long,
        validSessions: List<InsightFocusSessionEntity>,
        validSnapshots: List<InsightDailySnapshotEntity>
    ): InsightResult<FocusPaceData> {
        val snapshotFocusByDay = validSnapshots.associate { it.localDateKey to it.totalFocusMin }
        val sessionFocusByDay = validSessions
            .groupBy { it.localDateKey }
            .mapValues { (_, list) -> list.sumOf { it.actualFocusedMin } }

        val allRecordedKeys = (snapshotFocusByDay.keys + sessionFocusByDay.keys)
        val firstEpoch = allRecordedKeys
            .mapNotNull { InsightDateUtils.epochDayFromDateKey(it) }
            .minOrNull()
            ?: return InsightResult.Learning(daysCollected = 0, requiredDays = MIN_CONFIDENCE_DAYS)

        val daysSinceFirstData = (todayEpoch - firstEpoch).toInt()
        if (daysSinceFirstData < MIN_CONFIDENCE_DAYS) {
            return InsightResult.Learning(daysCollected = daysSinceFirstData.coerceAtLeast(0), requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val dailyFocusMin = mutableMapOf<Long, Int>()
        for (dateKey in allRecordedKeys) {
            val epochDay = InsightDateUtils.epochDayFromDateKey(dateKey) ?: continue
            val snapVal = snapshotFocusByDay[dateKey]
            val sessVal = sessionFocusByDay[dateKey] ?: 0
            dailyFocusMin[epochDay] = if (snapVal != null && snapVal > 0) snapVal else sessVal
        }

        val currentWeekMonday = InsightDateUtils.weekStartMondayEpochDay(todayEpoch)
        val elapsedDaysInWeek = (todayEpoch - currentWeekMonday).toInt() + 1

        var thisWeekMin = 0
        for (d in currentWeekMonday..todayEpoch) {
            thisWeekMin += dailyFocusMin[d] ?: 0
        }

        var weightedSliceSum = 0.0
        var totalWeekWeight = 0.0
        var priorWeeksCount = 0

        for (w in 1..25) {
            val priorMonday = currentWeekMonday - (w * 7L)
            if (priorMonday < firstEpoch) break
            val weekAgeDays = todayEpoch - priorMonday
            val weight = recencyWeight(weekAgeDays)
            if (weight <= 0.0) continue

            var sliceMin = 0
            for (offset in 0 until elapsedDaysInWeek) {
                sliceMin += dailyFocusMin[priorMonday + offset] ?: 0
            }
            weightedSliceSum += sliceMin * weight
            totalWeekWeight += weight
            priorWeeksCount++
        }

        if (priorWeeksCount == 0 || totalWeekWeight <= 0.0) {
            return InsightResult.Learning(
                daysCollected = daysSinceFirstData.coerceAtMost(MIN_CONFIDENCE_DAYS - 1),
                requiredDays = MIN_CONFIDENCE_DAYS
            )
        }

        val typicalWeekMin = (weightedSliceSum / totalWeekWeight).roundToInt()
        val deltaMin = thisWeekMin - typicalWeekMin
        val status = when {
            abs(deltaMin) < 15 -> PaceStatus.ON_TRACK
            deltaMin >= 15 -> PaceStatus.AHEAD
            else -> PaceStatus.BEHIND
        }

        return InsightResult.Ready(
            FocusPaceData(
                thisWeekMin = thisWeekMin,
                typicalWeekMin = typicalWeekMin,
                deltaMin = deltaMin,
                status = status,
                elapsedDaysInWeek = elapsedDaysInWeek
            )
        )
    }

    internal fun computeSweetSpot(
        todayDateKey: String,
        validSessions: List<InsightFocusSessionEntity>
    ): InsightResult<SweetSpotData> {
        val distinctFocusDays = validSessions.map { it.localDateKey }.toSet().size
        if (distinctFocusDays < MIN_CONFIDENCE_DAYS || validSessions.size < MIN_TOTAL_SESSIONS) {
            return InsightResult.Learning(daysCollected = distinctFocusDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val weightedAttemptsByBucket = mutableMapOf<Int, Double>()
        val weightedCompletedByBucket = mutableMapOf<Int, Double>()
        var totalWeightedAttempts = 0.0
        var totalWeightedCompleted = 0.0

        val weightedActualFocusSamples = mutableListOf<Pair<Int, Double>>()

        for (session in validSessions) {
            val weight = recencyWeight(InsightDateUtils.ageDays(session.localDateKey, todayDateKey))
            if (weight <= 0.0) continue

            val bucket = (((session.plannedDurationMin + 2) / 5) * 5).coerceIn(5, 60)
            weightedAttemptsByBucket[bucket] = (weightedAttemptsByBucket[bucket] ?: 0.0) + weight
            if (session.completed) {
                weightedCompletedByBucket[bucket] = (weightedCompletedByBucket[bucket] ?: 0.0) + weight
                totalWeightedCompleted += weight
            }
            totalWeightedAttempts += weight
            weightedActualFocusSamples.add(session.actualFocusedMin to weight)
        }

        if (totalWeightedAttempts <= 0.0) {
            return InsightResult.Learning(daysCollected = distinctFocusDays, requiredDays = MIN_CONFIDENCE_DAYS)
        }

        val qualifyingBucket = weightedAttemptsByBucket.entries
            .filter { (bucket, attempts) ->
                val share = attempts / totalWeightedAttempts
                val completed = weightedCompletedByBucket[bucket] ?: 0.0
                val rate = if (attempts > 0.0) completed / attempts else 0.0
                attempts >= 3.0 && share >= 0.15 && rate >= 0.75
            }
            .maxByOrNull { it.key }

        if (qualifyingBucket != null) {
            val bucket = qualifyingBucket.key
            val attempts = qualifyingBucket.value
            val completed = weightedCompletedByBucket[bucket] ?: 0.0
            val ratePercent = ((completed / attempts) * 100.0).roundToInt().coerceIn(0, 100)
            return InsightResult.Ready(
                SweetSpotData(
                    recommendedMinutes = bucket,
                    completionRatePercent = ratePercent,
                    source = SweetSpotSource.COMPLETION_BUCKET
                )
            )
        }

        // Smart fallback: recency-weighted median of actualFocusedMin rounded DOWN to nearest 5m mark
        val weightedMedian = computeWeightedMedian(weightedActualFocusSamples)
        val calibratedMinutes = ((weightedMedian.toInt()) / 5 * 5).coerceIn(10, 60)
        val overallRatePercent = ((totalWeightedCompleted / totalWeightedAttempts) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)

        return InsightResult.Ready(
            SweetSpotData(
                recommendedMinutes = calibratedMinutes,
                completionRatePercent = overallRatePercent,
                source = SweetSpotSource.CALIBRATED_FROM_ACTUAL_FOCUS
            )
        )
    }

    internal fun computePersonalNotes(
        todayDateKey: String,
        todayEpoch: Long,
        validSessions: List<InsightFocusSessionEntity>,
        validImpulses: List<InsightImpulseEventEntity>,
        validSnapshots: List<InsightDailySnapshotEntity>,
        distractionPeak: InsightResult<DistractionPeakData>
    ): List<PersonalInsightNote> {
        val notes = mutableListOf<PersonalInsightNote>()

        val firstEpoch = (validSnapshots.map { it.localDateKey } + validSessions.map { it.localDateKey })
            .mapNotNull { InsightDateUtils.epochDayFromDateKey(it) }
            .minOrNull()
        val daysSinceFirst = if (firstEpoch != null) (todayEpoch - firstEpoch) else 0L
        val todayDayOfWeek = InsightDateUtils.dayOfWeekIsoFromEpochDay(todayEpoch)

        var strongestDayNote: PersonalInsightNote? = null

        // 1. STRONGEST_DAY (requires >= 21 days since first data & winning weekday appears >= 3 times)
        if (daysSinceFirst >= 21L && validSnapshots.isNotEmpty()) {
            val weightedSumByDay = DoubleArray(8)
            val weightTotalByDay = DoubleArray(8)
            val countByDay = IntArray(8)
            var overallWeightedSum = 0.0
            var overallWeightTotal = 0.0

            for (snap in validSnapshots) {
                val dow = snap.dayOfWeek
                if (dow !in 1..7) continue
                val weight = recencyWeight(InsightDateUtils.ageDays(snap.localDateKey, todayDateKey))
                if (weight <= 0.0) continue

                val focusPoints = (snap.totalFocusMin / 60.0).coerceAtMost(4.0)
                val goalPoints = if (snap.goalsScheduledCount > 0) {
                    (snap.goalsCompletedCount.toDouble() / snap.goalsScheduledCount.toDouble()) * 2.0
                } else 0.0
                val overrunPenalty = (snap.limitOverrunCount * 0.5) + (snap.heartsSpentCount * 0.75)
                val dayScore = focusPoints + goalPoints - overrunPenalty

                weightedSumByDay[dow] += dayScore * weight
                weightTotalByDay[dow] += weight
                countByDay[dow]++

                overallWeightedSum += dayScore * weight
                overallWeightTotal += weight
            }

            if (overallWeightTotal > 0.0) {
                val overallMean = overallWeightedSum / overallWeightTotal
                var bestDow = -1
                var bestAvg = Double.NEGATIVE_INFINITY

                for (dow in 1..7) {
                    if (countByDay[dow] < 3 || weightTotalByDay[dow] <= 0.0) continue
                    val avg = weightedSumByDay[dow] / weightTotalByDay[dow]
                    if (avg > bestAvg) {
                        bestAvg = avg
                        bestDow = dow
                    }
                }

                val beatsMeanBy10Pct = if (overallMean > 0.0) {
                    bestAvg >= overallMean * 1.10
                } else {
                    bestAvg >= overallMean + 0.10
                }

                if (bestDow in 1..7 && beatsMeanBy10Pct) {
                    val dayName = InsightDateUtils.dayNameFromIso(bestDow)
                    val isToday = bestDow == todayDayOfWeek
                    strongestDayNote = PersonalInsightNote(
                        type = PersonalInsightNoteType.STRONGEST_DAY,
                        title = if (isToday) "Your strongest day is today" else "Strongest day: $dayName",
                        message = if (isToday) {
                            "$dayName is consistently your highest-focus day."
                        } else {
                            "You perform best on ${dayName}s across focus and goals."
                        },
                        priorityDayMatch = isToday
                    )
                }
            }
        }

        // 2. CLEAN_UNLOCK_STREAK (requires >= 3 consecutive days ending today with 0 hearts spent & 0 temp unlocks)
        if (firstEpoch != null) {
            val snapByDate = validSnapshots.associateBy { it.localDateKey }
            val unlocksByDate = validImpulses
                .filter {
                    it.eventType == InsightImpulseEventEntity.TYPE_HEART_SPENT ||
                        it.eventType == InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M
                }
                .groupBy { it.localDateKey }
                .mapValues { it.value.size }

            var streak = 0
            var cursorEpoch = todayEpoch
            while (cursorEpoch >= firstEpoch && streak < RETENTION_DAYS) {
                val dateKey = InsightDateUtils.dateKeyFromEpochDay(cursorEpoch)
                val snap = snapByDate[dateKey]
                val hearts = snap?.heartsSpentCount ?: 0
                val tempUnlocks = snap?.tempUnlockCount ?: 0
                val rawUnlocks = unlocksByDate[dateKey] ?: 0
                if (hearts == 0 && tempUnlocks == 0 && rawUnlocks == 0) {
                    streak++
                    cursorEpoch--
                } else {
                    break
                }
            }

            if (streak >= 3) {
                notes.add(
                    PersonalInsightNote(
                        type = PersonalInsightNoteType.CLEAN_UNLOCK_STREAK,
                        title = "$streak-day clean streak",
                        message = "$streak days without using an emergency unlock."
                    )
                )
            }
        }

        // 3. COMPLETION_RATE_30D (requires >= 10 valid sessions in the last 30 days)
        val sessionsLast30d = validSessions.filter {
            val age = InsightDateUtils.ageDays(it.localDateKey, todayDateKey)
            age in 0L..29L
        }
        if (sessionsLast30d.size >= 10) {
            val completedCount = sessionsLast30d.count { it.completed }
            val pct = ((completedCount.toDouble() / sessionsLast30d.size.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
            notes.add(
                PersonalInsightNote(
                    type = PersonalInsightNoteType.COMPLETION_RATE_30D,
                    title = "$pct% completion rate",
                    message = "You finished $completedCount of ${sessionsLast30d.size} focus sessions in the last 30 days."
                )
            )
        }

        // 4. DISTRACTION_TIP (only when DistractionPeak is Ready)
        if (distractionPeak is InsightResult.Ready) {
            notes.add(
                PersonalInsightNote(
                    type = PersonalInsightNoteType.DISTRACTION_TIP,
                    title = "Peak distraction window",
                    message = "Most distraction urges happen between ${distractionPeak.data.formattedRange}."
                )
            )
        }

        // Smart priority: place STRONGEST_DAY at index 0 when today matches strongestDay
        if (strongestDayNote != null) {
            if (strongestDayNote.priorityDayMatch) {
                notes.add(0, strongestDayNote)
            } else {
                notes.add(strongestDayNote)
            }
        }

        return notes
    }

    private fun buildChains(sortedDaySessions: List<InsightFocusSessionEntity>): List<List<InsightFocusSessionEntity>> {
        if (sortedDaySessions.isEmpty()) return emptyList()
        val chains = mutableListOf<MutableList<InsightFocusSessionEntity>>()
        var currentChain = mutableListOf(sortedDaySessions.first())

        for (i in 1 until sortedDaySessions.size) {
            val prev = sortedDaySessions[i - 1]
            val next = sortedDaySessions[i]
            val gapMs = next.startTimestampMs - prev.endTimestampMs
            if (prev.completed && gapMs in 0L..MAX_CHAIN_GAP_MS) {
                currentChain.add(next)
            } else {
                chains.add(currentChain)
                currentChain = mutableListOf(next)
            }
        }
        chains.add(currentChain)
        return chains
    }

    private fun computeWeightedMedian(samples: List<Pair<Int, Double>>): Double {
        if (samples.isEmpty()) return 0.0
        val sorted = samples.sortedBy { it.first }
        val totalWeight = sorted.sumOf { it.second }
        if (totalWeight <= 0.0) return 0.0
        val half = totalWeight / 2.0
        var cumulative = 0.0
        for ((value, weight) in sorted) {
            cumulative += weight
            if (cumulative >= half) {
                return value.toDouble()
            }
        }
        return sorted.last().first.toDouble()
    }

    private fun isWithinWindow(dateKey: String, todayDateKey: String): Boolean {
        val age = InsightDateUtils.ageDays(dateKey, todayDateKey)
        return age in 0L until RETENTION_DAYS
    }

    companion object {
        const val RETENTION_DAYS = 180L
        const val MIN_CONFIDENCE_DAYS = 7
        const val MIN_TOTAL_SESSIONS = 10
        const val MIN_IMPULSE_EVENTS = 15
        const val MIN_PLANNED_FOCUS_MIN = 5
        const val MIN_ACTUAL_FOCUS_MIN = 3
        const val MAX_CHAIN_GAP_MS = 20L * 60_000L
        const val MIN_DISTRACTION_PEAK_SHARE = 0.16
    }
}
