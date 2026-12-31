package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppTheme

private val BarOrangeColor = Color(0xFFFF7A33)
private val ChartHeightDp = 166.dp
private val YAxisColumnWidthDp = 44.dp

/**
 * Interactive "Screen time by week" bar-graph card shown exclusively under the Week tab
 * in Insights (Window 2). Fully compatible with Dark Mode and Light Mode via [AppTheme].
 */
@Composable
fun WeeklyScreenTimeGraphCard(
    state: WeeklyScreenTimeState,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    val entries = state.dailyEntries
    val monthlyAverages = state.monthlyDayOfWeekAverages
    if (entries.size < 7) return

    val initialSelectedIndex = state.todayIndex.coerceIn(0, 6)
    var selectedDayIndex by rememberSaveable(state.todayIndex) {
        mutableIntStateOf(initialSelectedIndex)
    }
    val safeSelectedIndex = selectedDayIndex.coerceIn(0, 6)
    val selectedEntry = entries[safeSelectedIndex]

    val maxDataMillis = remember(entries, monthlyAverages, state.dailyAverageMillis) {
        maxOf(
            entries.maxOfOrNull { it.durationMillis } ?: 0L,
            monthlyAverages.maxOfOrNull { it } ?: 0L,
            state.dailyAverageMillis
        )
    }
    val yAxisMaxHours = remember(maxDataMillis) {
        computeWeeklyYAxisMaxHours(maxDataMillis)
    }
    val yAxisMaxMillis = remember(yAxisMaxHours) {
        yAxisMaxHours * 3_600_000L
    }
    val midHours = yAxisMaxHours / 2

    // Subtle bar rise entrance animation scoped strictly inside this card
    var animationPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        animationPlayed = true
    }
    val barProgress by animateFloatAsState(
        targetValue = if (animationPlayed) 1f else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "weekly_bar_entrance"
    )

    val isLight = AppTheme.isLight
    val tooltipBgColor = if (isLight) Color(0xFFE4E4EA) else Color(0xFF2E2E32)
    val tooltipBorderColor = if (isLight) Color(0xFFD4D4DC) else Color(0xFF3E3E44)
    val bandEvenColor = if (isLight) Color(0xFFFFFFFF) else Color(0xFF000000)
    val bandOddColor = if (isLight) Color(0xFFE7E7ED) else Color(0xFF1F1F23)
    val gridLineColor = AppTheme.primaryText.copy(alpha = if (isLight) 0.14f else 0.18f)
    val hatchLineColor = AppTheme.secondaryText.copy(alpha = if (isLight) 0.42f else 0.56f)
    val hatchBaseFillColor = AppTheme.secondaryText.copy(alpha = if (isLight) 0.08f else 0.07f)
    val avgLineColor = AppTheme.primaryText.copy(alpha = if (isLight) 0.52f else 0.65f)
    val avgBadgeBgColor = if (isLight) Color(0xFFD8D8E0) else Color(0xFF6B6B70)
    val avgBadgeTextColor = if (isLight) Color(0xFF111111) else Color(0xFF0A0A0C)
    val indicatorLineColor = AppTheme.primaryText.copy(alpha = if (isLight) 0.42f else 0.50f)
    val emptyBarColor = AppTheme.secondaryText.copy(alpha = if (isLight) 0.50f else 0.65f)
    val density = LocalDensity.current

    val chartHeightDp = if (isCompact) 148.dp else ChartHeightDp
    val yAxisWidthDp = if (isCompact) 40.dp else YAxisColumnWidthDp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
            .padding(
                horizontal = if (isCompact) 16.dp else 20.dp,
                vertical = if (isCompact) 16.dp else 22.dp
            )
            .testTag("weekly_screen_time_graph_card")
    ) {
        // ==========================================
        // 1. HEADER
        // ==========================================
        Text(
            text = "Screen time by week",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = if (isCompact) 14.sp else 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(if (isCompact) 6.dp else 10.dp))

        Text(
            text = formatDurationMillis(state.dailyAverageMillis),
            color = if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber,
            fontFamily = AppTheme.fontFamily,
            fontSize = if (isCompact) 28.sp else 32.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.5).sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            modifier = Modifier.testTag("weekly_daily_average_value")
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = "Daily average screen time",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = if (isCompact) 12.sp else 13.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(if (isCompact) 12.dp else 18.dp))

        // ==========================================
        // 2. INTERACTIVE TOOLTIP PILL + CONNECTOR
        // ==========================================
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = yAxisWidthDp)
        ) {
            val chartWidthDp = maxWidth
            var pillWidthPx by remember { mutableIntStateOf(0) }
            val pillWidthDp = with(density) { pillWidthPx.toDp() }
            val colWidthDp = chartWidthDp / 7f
            val selectedCenterDp = colWidthDp * (safeSelectedIndex + 0.5f)

            val rawOffsetDp = selectedCenterDp - (pillWidthDp / 2f)
            val maxOffsetDp = (chartWidthDp - pillWidthDp).coerceAtLeast(0.dp)
            val targetOffsetDp = if (pillWidthPx == 0) 0.dp else rawOffsetDp.coerceIn(0.dp, maxOffsetDp)

            val animatedOffsetDp by animateDpAsState(
                targetValue = targetOffsetDp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "tooltip_offset_x"
            )

            val animatedConnectorXDp by animateDpAsState(
                targetValue = selectedCenterDp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "tooltip_connector_x"
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .offset(x = animatedOffsetDp)
                        .onSizeChanged { pillWidthPx = it.width }
                        .clip(RoundedCornerShape(999.dp))
                        .background(tooltipBgColor)
                        .border(0.5.dp, tooltipBorderColor, RoundedCornerShape(999.dp))
                        .padding(
                            horizontal = if (isCompact) 10.dp else 14.dp,
                            vertical = if (isCompact) 5.dp else 6.dp
                        )
                        .testTag("weekly_graph_tooltip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
                ) {
                    Text(
                        text = selectedEntry.formattedDate,
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = if (isCompact) 11.sp else 12.sp,
                        fontWeight = FontWeight.Normal,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = formatDurationMillis(selectedEntry.durationMillis),
                        color = if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = if (isCompact) 12.sp else 13.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Short connector gap with vertical dashed tick joining tooltip pill to the chart top
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val xPx = animatedConnectorXDp.toPx().coerceIn(0f, size.width)
                        drawLine(
                            color = indicatorLineColor,
                            start = Offset(xPx, 2.dp.toPx()),
                            end = Offset(xPx, size.height),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(2.5.dp.toPx(), 2.5.dp.toPx()),
                                0f
                            )
                        )
                    }
                }
            }
        }

        // ==========================================
        // 3. CANVAS BAR CHART + RIGHT Y-AXIS LABELS
        // ==========================================
        val avgRatio = if (yAxisMaxMillis > 0L) {
            (state.dailyAverageMillis.toFloat() / yAxisMaxMillis.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeightDp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Main Chart Canvas
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(entries) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                val tappedCol = ((offset.x / size.width.toFloat()) * 7f)
                                    .toInt()
                                    .coerceIn(0, 6)
                                selectedDayIndex = tappedCol
                            }
                        }
                    }
                    .semantics {
                        contentDescription = "Weekly screen time bar chart. Selected day: ${selectedEntry.formattedDate}, ${formatDurationMillis(selectedEntry.durationMillis)}"
                    }
                    .testTag("weekly_graph_canvas")
            ) {
                val chartW = size.width
                val chartH = size.height
                val colW = chartW / 7f

                // 3a. Alternating subtle vertical column background bands
                for (i in 0 until 7) {
                    drawRect(
                        color = if (i % 2 == 0) bandEvenColor else bandOddColor,
                        topLeft = Offset(i * colW, 0f),
                        size = Size(colW + 0.5f, chartH)
                    )
                }

                // 3b. Horizontal grid lines (top ceiling and midpoint)
                drawLine(
                    color = gridLineColor,
                    start = Offset(0f, 0f),
                    end = Offset(chartW, 0f),
                    strokeWidth = 0.8.dp.toPx()
                )
                drawLine(
                    color = gridLineColor,
                    start = Offset(0f, chartH * 0.5f),
                    end = Offset(chartW, chartH * 0.5f),
                    strokeWidth = 0.8.dp.toPx()
                )

                // 3c. Background smooth filled path for monthlyDayOfWeekAverages clipped with diagonal hatch lines
                val hasMonthlyData = monthlyAverages.any { it > 0L }
                if (hasMonthlyData && yAxisMaxMillis > 0L) {
                    val points = List(7) { i ->
                        val avgVal = monthlyAverages.getOrElse(i) { 0L }.coerceAtLeast(0L)
                        val ratio = (avgVal.toFloat() / yAxisMaxMillis.toFloat()).coerceIn(0f, 1f) * barProgress
                        val x = (i + 0.5f) * colW
                        val y = chartH * (1f - ratio)
                        Offset(x, y)
                    }

                    val areaPath = Path().apply {
                        moveTo(0f, chartH)
                        lineTo(0f, points.first().y)
                        lineTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val ctrlX = (p0.x + p1.x) / 2f
                            cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                        }
                        lineTo(chartW, points.last().y)
                        lineTo(chartW, chartH)
                        close()
                    }

                    drawPath(path = areaPath, color = hatchBaseFillColor)

                    val spacingPx = 5.dp.toPx()
                    val strokePx = 1.25.dp.toPx()
                    clipPath(areaPath) {
                        var startX = -chartH
                        while (startX < chartW + chartH) {
                            drawLine(
                                color = hatchLineColor,
                                start = Offset(startX, chartH),
                                end = Offset(startX + chartH, 0f),
                                strokeWidth = strokePx
                            )
                            startX += spacingPx
                        }
                    }
                }

                // 3d. Horizontal dashed average line at dailyAverageMillis
                val avgLineY = chartH * (1f - avgRatio)
                if (state.dailyAverageMillis > 0L) {
                    drawLine(
                        color = avgLineColor,
                        start = Offset(0f, avgLineY),
                        end = Offset(chartW, avgLineY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(4.dp.toPx(), 4.dp.toPx()),
                            0f
                        )
                    )
                }

                // 3e. Compute bar dimensions & vertical dashed indicator line down to selected bar
                val barWidthPx = (colW * 0.36f).coerceIn(10.dp.toPx(), 18.dp.toPx())
                val minVisibleBarHeightPx = barWidthPx
                val zeroStubHeightPx = 3.5.dp.toPx()

                fun computeBarTopY(durationMillis: Long): Float {
                    if (durationMillis <= 0L) return chartH - zeroStubHeightPx
                    val rawRatio = (durationMillis.toFloat() / yAxisMaxMillis.toFloat()).coerceIn(0f, 1f)
                    val targetHeight = maxOf(rawRatio * chartH, minVisibleBarHeightPx) * barProgress
                    return (chartH - targetHeight).coerceIn(0f, chartH)
                }

                val selectedCenterX = (safeSelectedIndex + 0.5f) * colW
                val selectedBarTopY = computeBarTopY(entries[safeSelectedIndex].durationMillis)
                if (selectedBarTopY > 0f) {
                    drawLine(
                        color = indicatorLineColor,
                        start = Offset(selectedCenterX, 0f),
                        end = Offset(selectedCenterX, selectedBarTopY - 4.dp.toPx().coerceAtMost(selectedBarTopY)),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.5.dp.toPx(), 4.dp.toPx()),
                            0f
                        )
                    )
                }

                // 3f. Foreground rounded pill bars
                for (i in 0 until 7) {
                    val duration = entries[i].durationMillis
                    val barLeft = (i + 0.5f) * colW - (barWidthPx / 2f)
                    if (duration <= 0L) {
                        val stubTop = chartH - zeroStubHeightPx
                        drawRoundRect(
                            color = emptyBarColor,
                            topLeft = Offset(barLeft, stubTop),
                            size = Size(barWidthPx, zeroStubHeightPx),
                            cornerRadius = CornerRadius(zeroStubHeightPx / 2f, zeroStubHeightPx / 2f)
                        )
                    } else {
                        val barTop = computeBarTopY(duration)
                        val barHeight = (chartH - barTop).coerceAtLeast(1f)
                        val radius = minOf(barWidthPx / 2f, barHeight / 2f)
                        drawRoundRect(
                            color = BarOrangeColor,
                            topLeft = Offset(barLeft, barTop),
                            size = Size(barWidthPx, barHeight),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
                }
            }

            // Right-aligned Y-Axis Labels + "Avg." badge
            BoxWithConstraints(
                modifier = Modifier
                    .width(yAxisWidthDp)
                    .fillMaxHeight()
                    .padding(start = if (isCompact) 4.dp else 6.dp)
            ) {
                val labelHeight = maxHeight
                val avgCollidesWithTop = isCompact && state.dailyAverageMillis > 0L && avgRatio > 0.86f
                val avgCollidesWithMid = isCompact && state.dailyAverageMillis > 0L && kotlin.math.abs(avgRatio - 0.5f) < 0.13f

                // Top ceiling label (e.g., "20h")
                if (!avgCollidesWithTop) {
                    Text(
                        text = "${yAxisMaxHours}h",
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Normal,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = (-6).dp)
                    )
                }

                // Midpoint label (e.g., "10h")
                if (!avgCollidesWithMid) {
                    Text(
                        text = "${midHours}h",
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Normal,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = (labelHeight * 0.5f) - 7.dp)
                    )
                }

                // Compact "Avg." badge aligned vertically with the dashed average line
                if (state.dailyAverageMillis > 0L) {
                    val avgBadgeOffset = (labelHeight * (1f - avgRatio) - 10.dp)
                        .coerceIn(0.dp, (labelHeight - 20.dp).coerceAtLeast(0.dp))

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = avgBadgeOffset)
                            .clip(RoundedCornerShape(6.dp))
                            .background(avgBadgeBgColor)
                            .padding(horizontal = if (isCompact) 4.dp else 5.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Avg.",
                            color = avgBadgeTextColor,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ==========================================
        // 4. X-AXIS DAY LETTERS (S  M  T  W  T  F  S)
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = yAxisWidthDp)
        ) {
            entries.forEachIndexed { index, entry ->
                Text(
                    text = entry.dayLetter,
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.sp,
                    fontWeight = if (index == safeSelectedIndex) {
                        FontWeight.Medium
                    } else {
                        FontWeight.Normal
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 12.dp else 18.dp))

        // ==========================================
        // 5. FOOTER LEGEND (2 COMPACT ROWS)
        // ==========================================
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(BarOrangeColor)
                )
                Text(
                    text = "Daily screen time",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = if (isCompact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(3.dp))
                ) {
                    val s = size.width
                    val step = 3.5.dp.toPx()
                    val stroke = 1.2.dp.toPx()
                    var x = -s
                    while (x < s * 2f) {
                        drawLine(
                            color = hatchLineColor,
                            start = Offset(x, s),
                            end = Offset(x + s, 0f),
                            strokeWidth = stroke
                        )
                        x += step
                    }
                }
                Text(
                    text = "Monthly average by day of week",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = if (isCompact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
