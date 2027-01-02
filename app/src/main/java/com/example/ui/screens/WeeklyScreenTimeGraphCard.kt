package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GoalDateUtils
import com.example.haptics.TactileHaptics
import com.example.repository.DailyInsightPoint
import com.example.repository.WeekInsightsSnapshot
import com.example.ui.components.LiquidSegmentedTabsSlider
import com.example.ui.components.formatInsightDuration
import com.example.ui.components.insightsRubberLightTile
import com.example.ui.theme.AppTheme

private val WeeklyCardShape = RoundedCornerShape(22.dp)
private val ShortWeekdayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val SingleWeekdayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

private data class WeeklyChartDay(
    val epochDay: Long,
    val dayShortLabel: String,
    val dayLetter: String,
    val screenMinutes: Int,
    val focusMinutes: Int
)

private fun normalizeDailyPoints(points: List<DailyInsightPoint>): List<WeeklyChartDay> {
    val today = GoalDateUtils.todayEpochDay()
    val byDay = points.associateBy { it.epochDay }
    val source = if (points.size >= 7) {
        points.takeLast(7)
    } else {
        (today - 6L..today).map { epochDay ->
            byDay[epochDay] ?: DailyInsightPoint(
                epochDay = epochDay,
                screenTimeMinutes = 0,
                restrictedTimeMinutes = 0,
                focusTimeMinutes = 0,
                blockedAttempts = 0
            )
        }
    }
    return source.map { pt ->
        val dowIdx = GoalDateUtils.dayOfWeekIndexMondayFirst(pt.epochDay).coerceIn(0, 6)
        WeeklyChartDay(
            epochDay = pt.epochDay,
            dayShortLabel = ShortWeekdayLabels[dowIdx],
            dayLetter = SingleWeekdayLetters[dowIdx],
            screenMinutes = pt.screenTimeMinutes.coerceAtLeast(0),
            focusMinutes = pt.focusTimeMinutes.coerceAtLeast(0)
        )
    }
}

/**
 * Card 1 (Week): WEEKLY PULSE — Interactive switchable `Screen | Focus` spotlight bar chart.
 * Supports tap and horizontal scrubbing with a floating matte-glass tooltip pill, dashed average line,
 * glowing selected pill bar, and pure-white glowing tip dot.
 */
@Composable
fun WeeklyScreenTimeGraphCard(
    weekInsights: WeekInsightsSnapshot,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val primaryText = AppTheme.primaryText
    val secondaryText = AppTheme.secondaryText
    val cardBorder = AppTheme.cardBorder
    val dividerColor = AppTheme.dividerColor

    val days = remember(weekInsights.dailyPoints) {
        normalizeDailyPoints(weekInsights.dailyPoints)
    }
    val modeTabs = remember { listOf("screen" to "Screen", "focus" to "Focus") }
    var activeMode by rememberSaveable { mutableStateOf("screen") }
    val isFocusMode = activeMode == "focus"

    var selectedDayIndex by rememberSaveable { mutableIntStateOf(days.lastIndex.coerceAtLeast(0)) }
    val safeSelectedIndex = selectedDayIndex.coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val selectedDay = days[safeSelectedIndex]

    val values = remember(days, isFocusMode) {
        days.map { if (isFocusMode) it.focusMinutes else it.screenMinutes }
    }
    val selectedValue = values[safeSelectedIndex]
    val weeklyTotal = remember(values) { values.sum() }
    val avgMinutes = if (isFocusMode) {
        weekInsights.dailyAvgFocusMinutes
    } else {
        weekInsights.dailyAvgScreenTimeMinutes
    }
    val maxMinutes = remember(values, avgMinutes) {
        maxOf(values.maxOrNull() ?: 0, avgMinutes, 1)
    }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val inactiveTop = if (isLight) Color(0xFFE4E4E7) else Color(0xFF28282E)
    val inactiveBottom = if (isLight) Color(0xFFD4D4D8) else Color(0xFF1A1A1F)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .insightsRubberLightTile(
                tileId = "week_pulse",
                cornerRadius = 22.dp,
                expandAmount = 0.03f
            )
            .clip(WeeklyCardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, cardBorder, WeeklyCardShape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentAmber.copy(alpha = if (isLight) 0.05f else 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(0f, 0f),
                        radius = size.minDimension * 0.9f
                    ),
                    center = Offset(0f, 0f),
                    radius = size.minDimension * 0.9f
                )
            }
            .padding(if (isCompact) 16.dp else 18.dp)
            .testTag("weekly_screen_time_graph_card")
    ) {
        // Header Row: Left readout | Right Screen/Focus segmented slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WEEKLY PULSE",
                    color = secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatInsightDuration(avgMinutes),
                        color = primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = if (isCompact) 24.sp else 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        modifier = Modifier.testTag("total_screen_time_value")
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isFocusMode) "focus/day" else "avg/day",
                        color = secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Total: ${formatInsightDuration(weeklyTotal)} · Last 7 days",
                    color = secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            LiquidSegmentedTabsSlider(
                tabs = modeTabs,
                activeTabKey = activeMode,
                onSelectTab = { key ->
                    if (key != activeMode) {
                        TactileHaptics.lightTick(view)
                        activeMode = key
                    }
                },
                compact = true,
                horizontalTabPadding = 11.dp,
                verticalTabPadding = 5.dp,
                tabTagProvider = { key -> "weekly_mode_$key" }
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Interactive 7-day Spotlight Bar Chart (174.dp height area: tooltip + bars + labels)
        val barsAreaHeight = if (isCompact) 114.dp else 120.dp
        val tooltipSlotHeight = 28.dp

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 168.dp else 174.dp)
                .pointerInput(days.size) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            val idx = ((offset.x / size.width.toFloat()) * days.size)
                                .toInt()
                                .coerceIn(0, days.lastIndex)
                            if (idx != selectedDayIndex) {
                                TactileHaptics.lightTick(view)
                                selectedDayIndex = idx
                            }
                        }
                    }
                }
                .pointerInput(days.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            val idx = ((change.position.x / size.width.toFloat()) * days.size)
                                .toInt()
                                .coerceIn(0, days.lastIndex)
                            if (idx != selectedDayIndex) {
                                TactileHaptics.lightTick(view)
                                selectedDayIndex = idx
                            }
                        }
                    }
                }
                .semantics {
                    contentDescription = "Weekly pulse chart. Selected ${selectedDay.dayShortLabel}, ${formatInsightDuration(selectedValue)}"
                }
                .testTag("weekly_graph_canvas")
        ) {
            val totalWidthDp = maxWidth
            val colWidthDp = totalWidthDp / days.size.toFloat()
            var pillWidthPx by remember { mutableIntStateOf(0) }
            val pillWidthDp = with(density) { pillWidthPx.toDp() }
            val selectedCenterDp = colWidthDp * (safeSelectedIndex + 0.5f)
            val maxTooltipOffset = (totalWidthDp - pillWidthDp).coerceAtLeast(0.dp)
            val targetTooltipX = if (pillWidthPx == 0) 0.dp else (selectedCenterDp - pillWidthDp / 2f).coerceIn(0.dp, maxTooltipOffset)
            val animatedTooltipX by animateDpAsState(
                targetValue = targetTooltipX,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 320f),
                label = "weekly_tooltip_x"
            )

            Column(modifier = Modifier.fillMaxSize()) {
                // Floating matte-glass tooltip pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(tooltipSlotHeight)
                ) {
                    Box(
                        modifier = Modifier
                            .offset(x = animatedTooltipX)
                            .onSizeChanged { pillWidthPx = it.width }
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppTheme.surfaceColor)
                            .border(
                                1.dp,
                                accentAmber.copy(alpha = if (isLight) 0.45f else 0.40f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("weekly_graph_tooltip")
                    ) {
                        Text(
                            text = "${selectedDay.dayShortLabel} · ${formatInsightDuration(selectedValue)}",
                            color = primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Dashed avg line + 7 thick soft-rounded pill bars
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barsAreaHeight)
                ) {
                    val avgFraction = if (avgMinutes > 0 && maxMinutes > 0) {
                        (avgMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.08f, 0.92f)
                    } else {
                        0f
                    }

                    // Dashed average line + quiet label behind bars
                    if (avgFraction > 0f) {
                        val lineTopDp = barsAreaHeight * (1f - avgFraction)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val yPx = size.height * (1f - avgFraction)
                            drawLine(
                                color = dividerColor.copy(alpha = if (isLight) 0.25f else 0.22f),
                                start = Offset(0f, yPx),
                                end = Offset(size.width, yPx),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            )
                        }
                        Text(
                            text = "Avg: ${formatInsightDuration(avgMinutes)}",
                            color = secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Normal,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(y = (lineTopDp - 14.dp).coerceAtLeast(0.dp))
                        )
                    }

                    // 7 thick pill bars with animated heights + glowing selected bar
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val barWidthDp = if (isCompact) 22.dp else 26.dp
                        val maxBarHeightPx = with(density) { (barsAreaHeight - 10.dp).toPx() }
                        val minBarHeightPx = with(density) { 10.dp.toPx() }

                        values.forEachIndexed { idx, valueMins ->
                            val isSelected = idx == safeSelectedIndex
                            val targetRatio = if (entered && valueMins > 0 && maxMinutes > 0) {
                                (valueMins.toFloat() / maxMinutes.toFloat()).coerceIn(0.08f, 1f)
                            } else {
                                0f
                            }
                            val animRatio by animateFloatAsState(
                                targetValue = targetRatio,
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 240f),
                                label = "weekly_bar_$idx"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(barsAreaHeight),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .width(barWidthDp)
                                        .height(barsAreaHeight)
                                ) {
                                    val barH = if (valueMins > 0) {
                                        maxOf(animRatio * maxBarHeightPx, minBarHeightPx)
                                    } else {
                                        minBarHeightPx * 0.65f
                                    }
                                    val barTop = size.height - barH
                                    val radius = minOf(12.dp.toPx(), size.width / 2f, barH / 2f)

                                    if (isSelected) {
                                        // Unclipped ambient radial bloom halo
                                        val haloCenter = Offset(size.width / 2f, barTop + minOf(barH * 0.3f, 22.dp.toPx()))
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    accentAmber.copy(alpha = if (isLight) 0.28f else 0.42f),
                                                    accentCoral.copy(alpha = if (isLight) 0.12f else 0.18f),
                                                    Color.Transparent
                                                ),
                                                center = haloCenter,
                                                radius = size.width * 1.35f
                                            ),
                                            radius = size.width * 1.35f,
                                            center = haloCenter
                                        )
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(accentAmber, accentCoral),
                                                startY = barTop,
                                                endY = size.height
                                            ),
                                            topLeft = Offset(0f, barTop),
                                            size = Size(size.width, barH),
                                            cornerRadius = CornerRadius(radius, radius)
                                        )
                                        // Signature pure-white glowing dot centered at top tip
                                        val tipCenter = Offset(size.width / 2f, barTop)
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    accentAmber.copy(alpha = if (isLight) 0.55f else 0.85f),
                                                    Color.Transparent
                                                ),
                                                center = tipCenter,
                                                radius = 8.dp.toPx()
                                            ),
                                            radius = 8.dp.toPx(),
                                            center = tipCenter
                                        )
                                        drawCircle(
                                            color = Color.White,
                                            radius = 3.5.dp.toPx(),
                                            center = tipCenter
                                        )
                                    } else {
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(inactiveTop, inactiveBottom),
                                                startY = barTop,
                                                endY = size.height
                                            ),
                                            topLeft = Offset(0f, barTop),
                                            size = Size(size.width, barH),
                                            cornerRadius = CornerRadius(radius, radius)
                                        )
                                        drawRoundRect(
                                            color = cardBorder,
                                            topLeft = Offset(0.5.dp.toPx(), barTop + 0.5.dp.toPx()),
                                            size = Size(
                                                (size.width - 1.dp.toPx()).coerceAtLeast(1f),
                                                (barH - 1.dp.toPx()).coerceAtLeast(1f)
                                            ),
                                            cornerRadius = CornerRadius(radius, radius),
                                            style = Stroke(width = 1.dp.toPx())
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Day letter labels
                Row(modifier = Modifier.fillMaxWidth()) {
                    days.forEachIndexed { idx, day ->
                        val isSelected = idx == safeSelectedIndex
                        Text(
                            text = day.dayLetter,
                            color = if (isSelected) {
                                if (isLight) AppTheme.accentAmberDeep else accentAmber
                            } else {
                                secondaryText
                            },
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
