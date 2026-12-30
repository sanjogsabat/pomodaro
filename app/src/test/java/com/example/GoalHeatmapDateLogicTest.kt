package com.example

import com.example.data.GoalDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalHeatmapDateLogicTest {

    @Test
    fun dec2026BeforeNewYear_neverShowsJan27HeaderOrBoundary() {
        val weeks = 21
        val datesToCheck = listOf(
            GoalDateUtils.daysFromCivil(2026, 12, 28), // Mon 28 Dec 2026
            GoalDateUtils.daysFromCivil(2026, 12, 29), // Tue 29 Dec 2026
            GoalDateUtils.daysFromCivil(2026, 12, 30), // Wed 30 Dec 2026
            GoalDateUtils.daysFromCivil(2026, 12, 31)  // Thu 31 Dec 2026
        )

        for (today in datesToCheck) {
            val layout = GoalDateUtils.computeHeatmapMonthLayout(todayEpochDay = today, weeks = weeks)
            assertEquals(
                listOf("Aug '26", "Sep '26", "Oct '26", "Nov '26", "Dec '26"),
                layout.markers.map { it.fullLabel }
            )
            assertEquals(listOf(0, 3, 7, 11, 16), layout.markers.map { it.col })
            assertEquals(setOf(3, 7, 11, 16), layout.boundaryCols)
            assertFalse(layout.boundaryCols.contains(20))
            assertTrue(layout.markers.none { it.month == 1 && it.year == 2027 })
        }
    }

    @Test
    fun jan1To3_2027_showsJan27MarkerAndBoundaryAtLastColumn() {
        val weeks = 21
        val datesToCheck = listOf(
            GoalDateUtils.daysFromCivil(2027, 1, 1), // Fri 1 Jan 2027
            GoalDateUtils.daysFromCivil(2027, 1, 2), // Sat 2 Jan 2027
            GoalDateUtils.daysFromCivil(2027, 1, 3)  // Sun 3 Jan 2027
        )

        for (today in datesToCheck) {
            val layout = GoalDateUtils.computeHeatmapMonthLayout(todayEpochDay = today, weeks = weeks)
            assertEquals(
                listOf("Aug '26", "Sep '26", "Oct '26", "Nov '26", "Dec '26", "Jan '27"),
                layout.markers.map { it.fullLabel }
            )
            assertEquals(setOf(3, 7, 11, 16, 20), layout.boundaryCols)
            assertEquals(20, layout.markers.last().col)
            assertEquals("Jan", layout.markers.last().shortLabel)
        }
    }

    @Test
    fun trailingNewMonthLabel_rightAlignsShortLabelWithoutClippingOrOverlap() {
        val today = GoalDateUtils.daysFromCivil(2027, 1, 1)
        val layout = GoalDateUtils.computeHeatmapMonthLayout(todayEpochDay = today, weeks = 21)

        // Simulate realistic 276dp-wide grid where cell=9.8, gap=2.5, monthGap=6.5
        val cell = 9.8f
        val gap = 2.5f
        val monthGap = 6.5f
        val colX = FloatArray(21)
        var cursor = 0f
        for (col in 0 until 21) {
            if (col > 0) cursor += if (col in layout.boundaryCols) monthGap else gap
            colX[col] = cursor
            cursor += cell
        }
        val gridWidth = cursor

        val measure: (String) -> Float = { it.length * 4.8f }
        val placed = GoalDateUtils.resolveHeatmapLabelPlacements(
            markers = layout.markers,
            colXPositions = colX,
            gridWidthPx = gridWidth,
            minSpacingPx = 4f,
            useFullLabel = true,
            measureWidth = measure
        )

        val last = placed.last()
        assertEquals("Jan", last.text)
        assertEquals(gridWidth - measure("Jan"), last.xPx, 0.01f)
        assertTrue(last.xPx + measure(last.text) <= gridWidth + 0.01f)

        // Verify strictly no overlaps between adjacent placed labels
        for (i in 1 until placed.size) {
            val prev = placed[i - 1]
            val curr = placed[i]
            assertTrue(curr.xPx >= prev.xPx + measure(prev.text) + 4f - 0.01f)
        }
    }

    @Test
    fun narrowGrid_shortensPreviousLabelToKeepTrailingJanVisible() {
        val today = GoalDateUtils.daysFromCivil(2027, 1, 1)
        val layout = GoalDateUtils.computeHeatmapMonthLayout(todayEpochDay = today, weeks = 21)

        val cell = 7.0f
        val gap = 2.5f
        val monthGap = 6.5f
        val colX = FloatArray(21)
        var cursor = 0f
        for (col in 0 until 21) {
            if (col > 0) cursor += if (col in layout.boundaryCols) monthGap else gap
            colX[col] = cursor
            cursor += cell
        }
        val gridWidth = cursor

        val measure: (String) -> Float = { it.length * 4.8f }
        val placed = GoalDateUtils.resolveHeatmapLabelPlacements(
            markers = layout.markers,
            colXPositions = colX,
            gridWidthPx = gridWidth,
            minSpacingPx = 4f,
            useFullLabel = true,
            measureWidth = measure
        )

        assertEquals("Jan", placed.last().text)
        assertTrue(placed.last().xPx + measure("Jan") <= gridWidth + 0.01f)
        for (i in 1 until placed.size) {
            val prev = placed[i - 1]
            val curr = placed[i]
            assertTrue(curr.xPx >= prev.xPx + measure(prev.text) + 4f - 0.01f)
        }
    }

    @Test
    fun weekAnchoring_usesMondayAsRow0ThroughSundayAsRow6() {
        val mon = GoalDateUtils.daysFromCivil(2026, 12, 28)
        val tue = GoalDateUtils.daysFromCivil(2026, 12, 29)
        val sun = GoalDateUtils.daysFromCivil(2027, 1, 3)

        assertEquals(0, GoalDateUtils.dayOfWeekIndexMondayFirst(mon))
        assertEquals(1, GoalDateUtils.dayOfWeekIndexMondayFirst(tue))
        assertEquals(6, GoalDateUtils.dayOfWeekIndexMondayFirst(sun))
        assertEquals(mon, GoalDateUtils.weekStartMonday(tue))
        assertEquals(mon, GoalDateUtils.weekStartMonday(sun))
    }
}
