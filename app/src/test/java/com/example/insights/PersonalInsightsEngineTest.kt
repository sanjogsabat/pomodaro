package com.example.insights

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PersonalInsightsEngineTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val engine = PersonalInsightsEngine(timeZone = utc)

    private fun timestampUtc(dateKey: String, hour: Int, minute: Int): Long {
        val epochDay = InsightDateUtils.epochDayFromDateKey(dateKey)!!
        val parts = dateKey.split("-").map { it.toInt() }
        val cal = Calendar.getInstance(utc).apply {
            clear()
            set(Calendar.YEAR, parts[0])
            set(Calendar.MONTH, parts[1] - 1)
            set(Calendar.DAY_OF_MONTH, parts[2])
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Guard sanity check with epochDay helper
        assertEquals(epochDay, InsightDateUtils.epochDayFromDateKey(InsightDateUtils.dateKeyFromTimestamp(cal.timeInMillis, utc)))
        return cal.timeInMillis
    }

    private fun makeSession(
        dateKey: String,
        startHour: Int,
        startMin: Int,
        plannedMin: Int,
        actualMin: Int,
        completed: Boolean = true
    ): InsightFocusSessionEntity {
        val startMs = timestampUtc(dateKey, startHour, startMin)
        val endMs = startMs + actualMin * 60_000L
        return InsightFocusSessionEntity(
            startTimestampMs = startMs,
            endTimestampMs = endMs,
            localDateKey = dateKey,
            dayOfWeek = InsightDateUtils.dayOfWeekIsoFromDateKey(dateKey),
            plannedDurationMin = plannedMin,
            actualFocusedMin = actualMin,
            completed = completed
        )
    }

    private fun makeImpulse(
        dateKey: String,
        hour: Int,
        minute: Int = 10,
        eventType: String = InsightImpulseEventEntity.TYPE_BLOCKED_OPEN,
        packageName: String = "com.example.distract"
    ): InsightImpulseEventEntity {
        return InsightImpulseEventEntity(
            timestampMs = timestampUtc(dateKey, hour, minute),
            localDateKey = dateKey,
            dayOfWeek = InsightDateUtils.dayOfWeekIsoFromDateKey(dateKey),
            hourOfDay = hour,
            eventType = eventType,
            packageName = packageName
        )
    }

    private fun makeSnapshot(
        dateKey: String,
        totalFocusMin: Int = 0,
        completedSessions: Int = 0,
        abandonedSessions: Int = 0,
        goalsCompleted: Int = 0,
        goalsScheduled: Int = 0,
        limitOverruns: Int = 0,
        blockedOpens: Int = 0,
        tempUnlocks: Int = 0,
        heartsSpent: Int = 0
    ): InsightDailySnapshotEntity {
        return InsightDailySnapshotEntity(
            localDateKey = dateKey,
            dayOfWeek = InsightDateUtils.dayOfWeekIsoFromDateKey(dateKey),
            totalFocusMin = totalFocusMin,
            completedSessions = completedSessions,
            abandonedSessions = abandonedSessions,
            goalsCompletedCount = goalsCompleted,
            goalsScheduledCount = goalsScheduled,
            limitOverrunCount = limitOverruns,
            blockedOpenCount = blockedOpens,
            tempUnlockCount = tempUnlocks,
            heartsSpentCount = heartsSpent
        )
    }

    @Test
    fun confidenceGating_lessThan7Days_returnsLearningAcrossAllInsights() {
        val today = "2027-01-10"
        val sessions = (0..5).flatMap { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            listOf(
                makeSession(day, 9, 0, plannedMin = 25, actualMin = 25, completed = true),
                makeSession(day, 10, 0, plannedMin = 25, actualMin = 25, completed = true)
            )
        }
        val impulses = (0..5).flatMap { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            listOf(
                makeImpulse(day, 21, 5),
                makeImpulse(day, 21, 20),
                makeImpulse(day, 22, 5)
            )
        }
        val snapshots = (0..5).map { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            makeSnapshot(day, totalFocusMin = 50, completedSessions = 2)
        }

        val result = engine.computeSnapshot(today, sessions, impulses, snapshots)

        assertTrue(result.bestFocusTime is InsightResult.Learning)
        assertEquals(6, (result.bestFocusTime as InsightResult.Learning).daysCollected)
        assertEquals(7, (result.bestFocusTime as InsightResult.Learning).requiredDays)

        assertTrue(result.distractionPeak is InsightResult.Learning)
        assertTrue(result.focusPace is InsightResult.Learning)
        assertTrue(result.sweetSpot is InsightResult.Learning)
        assertTrue(result.personalNotes.none { it.type == PersonalInsightNoteType.STRONGEST_DAY })
        assertTrue(result.personalNotes.none { it.type == PersonalInsightNoteType.DISTRACTION_TIP })
    }

    @Test
    fun unbrokenChainPriority_consistentEveningChainsBeatRandomMorningSession() {
        val today = "2027-01-20"
        val sessions = mutableListOf<InsightFocusSessionEntity>()

        // 7 days of consistent 30m + 5m break + 30m evening chains (19:00-19:30, 19:35-20:05)
        for (offset in 0..6) {
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            sessions.add(makeSession(day, 19, 0, plannedMin = 30, actualMin = 30, completed = true))
            sessions.add(makeSession(day, 19, 35, plannedMin = 30, actualMin = 30, completed = true))
        }
        // 1 massive random morning outlier (2 hours standalone)
        sessions.add(makeSession(today, 8, 0, plannedMin = 120, actualMin = 120, completed = true))

        val result = engine.computeSnapshot(today, sessions, emptyList(), emptyList())
        assertTrue(result.bestFocusTime is InsightResult.Ready)
        val peak = (result.bestFocusTime as InsightResult.Ready).data

        assertEquals(19, peak.startHour)
        assertEquals(21, peak.endHour)
        assertEquals("7 PM \u2013 9 PM", peak.formattedRange)
        assertEquals(7, peak.confidenceDays)
    }

    @Test
    fun unbrokenChainPriority_chainMultiplierBreaksTieAgainstEqualStandaloneMinutes() {
        val today = "2027-01-20"
        val sessions = mutableListOf<InsightFocusSessionEntity>()

        for (offset in 0..6) {
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            // Evening: 2 chained 30m sessions (5m break) -> 1.35x multiplier
            sessions.add(makeSession(day, 18, 0, plannedMin = 30, actualMin = 30, completed = true))
            sessions.add(makeSession(day, 18, 35, plannedMin = 30, actualMin = 30, completed = true))
            // Morning: 2 standalone 30m sessions separated by 35m gap (> 20m) -> 1.00x multiplier
            sessions.add(makeSession(day, 8, 0, plannedMin = 30, actualMin = 30, completed = true))
            sessions.add(makeSession(day, 9, 5, plannedMin = 30, actualMin = 30, completed = true))
        }

        val result = engine.computeSnapshot(today, sessions, emptyList(), emptyList())
        assertTrue(result.bestFocusTime is InsightResult.Ready)
        val peak = (result.bestFocusTime as InsightResult.Ready).data
        assertEquals(18, peak.startHour)
        assertEquals(20, peak.endHour)
        assertEquals("6 PM \u2013 8 PM", peak.formattedRange)
    }

    @Test
    fun midnightCrossover_splits30MinIntoHour23And30MinIntoHour0() {
        val startMs = timestampUtc("2027-01-09", 23, 30)
        val endMs = timestampUtc("2027-01-10", 0, 30)

        val slices = InsightDateUtils.splitFocusMinutesByHour(
            startTimestampMs = startMs,
            endTimestampMs = endMs,
            actualFocusedMin = 60,
            timeZone = utc
        )

        assertEquals(2, slices.size)
        assertEquals(23, slices[0].hourOfDay)
        assertEquals("2027-01-09", slices[0].localDateKey)
        assertEquals(30.0, slices[0].minutes, 0.001)

        assertEquals(0, slices[1].hourOfDay)
        assertEquals("2027-01-10", slices[1].localDateKey)
        assertEquals(30.0, slices[1].minutes, 0.001)
    }

    @Test
    fun recencyWeighting_holidayOutlier4MonthsAgoDoesNotOverrideLast30Days() {
        val today = "2027-01-20"
        val sessions = mutableListOf<InsightFocusSessionEntity>()

        // Steady recent routine (last 20 days): morning 9:00-10:00 (2x25m chain)
        for (offset in 0..19) {
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            sessions.add(makeSession(day, 9, 0, plannedMin = 25, actualMin = 25, completed = true))
            sessions.add(makeSession(day, 9, 30, plannedMin = 25, actualMin = 25, completed = true))
        }

        // Massive holiday outlier week 120 days ago (~4 months, weight = 0.10): 3h every afternoon
        for (offset in 120..126) {
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            sessions.add(makeSession(day, 14, 0, plannedMin = 60, actualMin = 60, completed = true))
            sessions.add(makeSession(day, 15, 5, plannedMin = 60, actualMin = 60, completed = true))
            sessions.add(makeSession(day, 16, 10, plannedMin = 60, actualMin = 60, completed = true))
        }

        val result = engine.computeSnapshot(today, sessions, emptyList(), emptyList())
        assertTrue(result.bestFocusTime is InsightResult.Ready)
        val peak = (result.bestFocusTime as InsightResult.Ready).data
        assertEquals("Morning routine should beat 4-month-old holiday outlier", 9, peak.startHour)
    }

    @Test
    fun recencyWeighting_switchingFromEveningToMorningShiftsPeakWithin3Weeks() {
        val today = "2027-02-15"
        val sessions = mutableListOf<InsightFocusSessionEntity>()

        // Prior 38 days (days 21..58 ago): evening routine 19:00-21:00
        for (offset in 21..58) {
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            sessions.add(makeSession(day, 19, 0, plannedMin = 50, actualMin = 50, completed = true))
            sessions.add(makeSession(day, 20, 0, plannedMin = 50, actualMin = 50, completed = true))
        }

        // Last 21 days (days 0..20 ago = 3 weeks): switched to morning routine 08:00-10:00
        for (offset in 0..20) {
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            sessions.add(makeSession(day, 8, 0, plannedMin = 50, actualMin = 50, completed = true))
            sessions.add(makeSession(day, 9, 0, plannedMin = 50, actualMin = 50, completed = true))
        }

        val result = engine.computeSnapshot(today, sessions, emptyList(), emptyList())
        assertTrue(result.bestFocusTime is InsightResult.Ready)
        val peak = (result.bestFocusTime as InsightResult.Ready).data
        assertEquals(8, peak.startHour)
        assertEquals(10, peak.endHour)
        assertEquals("8 AM \u2013 10 AM", peak.formattedRange)
    }

    @Test
    fun distractionDebounce_dropsDuplicateBlockedOpenWithin60sAndUnlocksWithin10s() {
        val debouncer = ImpulseDebouncer()
        val t0 = 1_700_000_000_000L

        assertTrue(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_BLOCKED_OPEN, "com.ig", t0))
        assertFalse(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_BLOCKED_OPEN, "com.ig", t0 + 15_000L))
        assertFalse(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_BLOCKED_OPEN, "com.ig", t0 + 59_999L))
        assertTrue(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_BLOCKED_OPEN, "com.ig", t0 + 60_000L))
        // Different package is NOT suppressed
        assertTrue(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_BLOCKED_OPEN, "com.tiktok", t0 + 5_000L))

        // TEMP_UNLOCK_5M and HEART_SPENT use 10s debounce
        assertTrue(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M, "com.ig", t0))
        assertFalse(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M, "com.ig", t0 + 9_999L))
        assertTrue(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M, "com.ig", t0 + 10_000L))

        assertTrue(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_HEART_SPENT, "focus_block", t0))
        assertFalse(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_HEART_SPENT, "focus_block", t0 + 5_000L))
        assertTrue(debouncer.shouldRecord(InsightImpulseEventEntity.TYPE_HEART_SPENT, "focus_block", t0 + 10_000L))
    }

    @Test
    fun distractionFlatnessGuard_uniformTapsDoNotFabricatePeak() {
        val today = "2027-01-20"
        val snapshots = (0..9).map { offset ->
            makeSnapshot(InsightDateUtils.minusDays(today, offset.toLong()))
        }
        // Exactly 1 tap per hour across all 24 hours on 3 days -> 2-hour share = 2/24 = 8.3% (< 16%)
        val impulses = mutableListOf<InsightImpulseEventEntity>()
        for (offset in 0..2) {
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            for (h in 0..23) {
                impulses.add(makeImpulse(day, h, 10))
            }
        }

        val result = engine.computeSnapshot(today, emptyList(), impulses, snapshots)
        assertTrue(
            "Uniform distraction taps (<16% 2-hour share) must not fabricate a peak",
            result.distractionPeak is InsightResult.Learning
        )
        assertTrue(result.personalNotes.none { it.type == PersonalInsightNoteType.DISTRACTION_TIP })
    }

    @Test
    fun alignedFocusPace_wednesdayComparesMonWedAgainstPriorMonWed() {
        // 2027-01-20 is Wednesday (Mon=2027-01-18, Tue=2027-01-19, Wed=2027-01-20)
        val wednesday = "2027-01-20"
        assertEquals(3, InsightDateUtils.dayOfWeekIsoFromDateKey(wednesday))

        val snapshots = listOf(
            // Prior week (2027-01-11 .. 2027-01-17): Mon-Wed = 30 + 30 + 30 = 90m, Thu-Sun = 500m (must be ignored!)
            makeSnapshot("2027-01-11", totalFocusMin = 30),
            makeSnapshot("2027-01-12", totalFocusMin = 30),
            makeSnapshot("2027-01-13", totalFocusMin = 30),
            makeSnapshot("2027-01-14", totalFocusMin = 120),
            makeSnapshot("2027-01-15", totalFocusMin = 120),
            makeSnapshot("2027-01-16", totalFocusMin = 130),
            makeSnapshot("2027-01-17", totalFocusMin = 130),
            // Current week (Mon-Wed): 40 + 40 + 40 = 120m
            makeSnapshot("2027-01-18", totalFocusMin = 40),
            makeSnapshot("2027-01-19", totalFocusMin = 40),
            makeSnapshot("2027-01-20", totalFocusMin = 40)
        )

        val result = engine.computeSnapshot(wednesday, emptyList(), emptyList(), snapshots)
        assertTrue(result.focusPace is InsightResult.Ready)
        val pace = (result.focusPace as InsightResult.Ready).data

        assertEquals(3, pace.elapsedDaysInWeek)
        assertEquals(120, pace.thisWeekMin)
        assertEquals(90, pace.typicalWeekMin)
        assertEquals(30, pace.deltaMin)
        assertEquals(PaceStatus.AHEAD, pace.status)
    }

    @Test
    fun sweetSpotFallback_chronicallyOverScheduled50mQuittingAt28mRecommends25m() {
        val today = "2027-01-20"
        val sessions = (0..9).map { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            makeSession(
                dateKey = day,
                startHour = 10,
                startMin = 0,
                plannedMin = 50,
                actualMin = 28,
                completed = false
            )
        }

        val result = engine.computeSnapshot(today, sessions, emptyList(), emptyList())
        assertTrue(result.sweetSpot is InsightResult.Ready)
        val sweetSpot = (result.sweetSpot as InsightResult.Ready).data

        assertEquals(25, sweetSpot.recommendedMinutes)
        assertEquals(0, sweetSpot.completionRatePercent)
        assertEquals(SweetSpotSource.CALIBRATED_FROM_ACTUAL_FOCUS, sweetSpot.source)
    }

    @Test
    fun cutoff180Days_recordsOlderThan180DaysReceiveZeroWeightAndAreExcluded() {
        val today = "2027-01-20"
        assertEquals(1.00, engine.recencyWeight(0), 0.0001)
        assertEquals(1.00, engine.recencyWeight(29), 0.0001)
        assertEquals(0.35, engine.recencyWeight(30), 0.0001)
        assertEquals(0.35, engine.recencyWeight(89), 0.0001)
        assertEquals(0.10, engine.recencyWeight(90), 0.0001)
        assertEquals(0.10, engine.recencyWeight(179), 0.0001)
        assertEquals(0.0, engine.recencyWeight(180), 0.0001)
        assertEquals(0.0, engine.recencyWeight(250), 0.0001)
        assertEquals(0.0, engine.recencyWeight(-1), 0.0001)

        // All sessions strictly >= 180 days ago must be excluded -> Learning(0, 7)
        val oldSessions = (180..195).map { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            makeSession(day, 10, 0, plannedMin = 25, actualMin = 25, completed = true)
        }
        val oldImpulses = (180..195).map { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            makeImpulse(day, 21, 0)
        }
        val oldSnapshots = (180..195).map { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            makeSnapshot(day, totalFocusMin = 25, completedSessions = 1)
        }

        val result = engine.computeSnapshot(today, oldSessions, oldImpulses, oldSnapshots)
        assertTrue(result.bestFocusTime is InsightResult.Learning)
        assertEquals(0, (result.bestFocusTime as InsightResult.Learning).daysCollected)
        assertTrue(result.distractionPeak is InsightResult.Learning)
        assertTrue(result.focusPace is InsightResult.Learning)
        assertTrue(result.sweetSpot is InsightResult.Learning)
        assertTrue(result.personalNotes.isEmpty())
    }

    @Test
    fun hygieneAndStrongestDayPriority_skipsNoiseAndPrioritizesMatchingWeekday() {
        // 2027-01-27 is Wednesday
        val today = "2027-01-27"
        assertEquals(3, InsightDateUtils.dayOfWeekIsoFromDateKey(today))

        val snapshots = (0..27).map { offset ->
            val day = InsightDateUtils.minusDays(today, offset.toLong())
            val dow = InsightDateUtils.dayOfWeekIsoFromDateKey(day)
            if (dow == 3) {
                makeSnapshot(day, totalFocusMin = 180, goalsCompleted = 4, goalsScheduled = 4)
            } else {
                makeSnapshot(day, totalFocusMin = 30, goalsCompleted = 1, goalsScheduled = 4, heartsSpent = 0, tempUnlocks = 0)
            }
        }
        // Include noise sessions (< 5m planned or < 3m actual) + duplicate startTimestampMs
        val dupSession = makeSession(today, 9, 0, plannedMin = 25, actualMin = 25, completed = true)
        val sessions = listOf(
            makeSession(today, 7, 0, plannedMin = 4, actualMin = 4, completed = true),
            makeSession(today, 8, 0, plannedMin = 25, actualMin = 2, completed = false),
            dupSession,
            dupSession
        )

        val result = engine.computeSnapshot(today, sessions, emptyList(), snapshots)
        assertTrue("Noise + single valid session should stay Learning", result.bestFocusTime is InsightResult.Learning)
        assertEquals(1, (result.bestFocusTime as InsightResult.Learning).daysCollected)

        assertTrue(result.personalNotes.isNotEmpty())
        val firstNote = result.personalNotes.first()
        assertEquals(PersonalInsightNoteType.STRONGEST_DAY, firstNote.type)
        assertTrue(firstNote.priorityDayMatch)
        assertTrue(result.personalNotes.any { it.type == PersonalInsightNoteType.CLEAN_UNLOCK_STREAK })
    }
}
