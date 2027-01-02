package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.ChronoAccentAmber
import com.example.ui.theme.ChronoAccentCoral
import kotlin.math.min

// True-to-widget matte AMOLED palette with restrained amber-coral accents
private val WidgetCardSurface = Color(0xFF121214)
private val WidgetGoalSurface = Color(0xFF18181B)
private val WidgetGlassBorderTop = Color.White.copy(alpha = 0.14f)
private val WidgetGlassBorderBottom = Color.White.copy(alpha = 0.06f)
private val WidgetSubtleFill = Color.White.copy(alpha = 0.07f)
private val WidgetMutedText = Color(0xFF8E8E93)
private val WidgetSoftIcon = Color(0xFFA3A3A8)
private val WidgetTrackColor = Color(0xFF2C2C2E)
private val WidgetEmptyCell = Color(0xFF1E1E22)
private val BlockRestrainedGreen = Color(0xFF6BD39A)

private fun widgetGlassBorderBrush(): Brush =
    Brush.verticalGradient(listOf(WidgetGlassBorderTop, WidgetGlassBorderBottom))

/**
 * 4×2 Goal Heatmap preview with matte charcoal card, restrained warm coral-amber
 * heatmap cells, and #1E1E22 empty cells.
 */
@Composable
fun GoalHeatmapWidgetPreview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_goal_desc)
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetGoalSurface)
            .border(1.dp, widgetGlassBorderBrush(), shape)
            .padding(start = 16.dp, top = 13.dp, end = 14.dp, bottom = 13.dp)
            .semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Self Control",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widget_flame),
                        contentDescription = null,
                        tint = ChronoAccentAmber,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Streak: 2 days",
                        color = WidgetSoftIcon,
                        fontSize = 12.sp,
                        fontFamily = AppTheme.fontFamily,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }

            // Matte circular X check-in button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(ChronoAccentCoral.copy(alpha = 0.14f))
                    .border(1.dp, ChronoAccentCoral.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_widget_close),
                    contentDescription = null,
                    tint = ChronoAccentCoral,
                    modifier = Modifier.size(14.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Matte rounded-square Shield button
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, widgetGlassBorderBrush(), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_widget_shield),
                    contentDescription = null,
                    tint = WidgetSoftIcon,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        GoalPreviewHeatmapCanvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        )
    }
}

@Composable
private fun GoalPreviewHeatmapCanvas(
    modifier: Modifier = Modifier
) {
    val activePattern = listOf(
        listOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1), // Mon
        listOf(2, 1, 2, 1, 1, 1, 1, 1, 1, 0), // Tue (today outline)
        listOf(0, 1, 1, 1, 1, 2, 1, 1, 1, 0), // Wed
        listOf(0, 1, 2, 1, 1, 1, 2, 2, 1, 0), // Thu
        listOf(1, 1, 1, 1, 1, 2, 1, 1, 2, 0), // Fri
        listOf(1, 1, 1, 2, 1, 1, 1, 1, 2, 0), // Sat
        listOf(2, 1, 2, 1, 2, 1, 1, 1, 1, 0)  // Sun
    )

    Canvas(modifier = modifier) {
        val weeks = 24
        val rows = 7
        val gapRatio = 0.22f
        val cellByW = size.width / (weeks + (weeks - 1) * gapRatio)
        val cellByH = size.height / (rows + (rows - 1) * gapRatio)
        val cellSize = min(cellByW, cellByH)
        val cellGap = cellSize * gapRatio
        val step = cellSize + cellGap
        val gridW = weeks * cellSize + (weeks - 1) * cellGap
        val gridH = rows * cellSize + (rows - 1) * cellGap
        val startX = (size.width - gridW) / 2f
        val startY = (size.height - gridH) / 2f
        val corner = CornerRadius(cellSize * 0.22f, cellSize * 0.22f)
        val strokeWidth = 1.4.dp.toPx()

        for (col in 0 until weeks) {
            val x = startX + col * step
            val patternIndex = col - (weeks - 10)
            for (row in 0 until rows) {
                val y = startY + row * step
                val topLeft = Offset(x, y)
                val rectSize = Size(cellSize, cellSize)
                val isToday = col == weeks - 1 && row == 1

                val state = when {
                    patternIndex < 0 -> 0
                    patternIndex == 0 && row < 2 -> 0
                    patternIndex == 0 && row == 2 -> 2
                    patternIndex == 0 && row > 2 -> 1
                    else -> activePattern[row][patternIndex]
                }

                when {
                    isToday -> {
                        drawRoundRect(
                            color = WidgetEmptyCell,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = corner
                        )
                        val half = strokeWidth / 2f
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(x + half, y + half),
                            size = Size(cellSize - strokeWidth, cellSize - strokeWidth),
                            cornerRadius = corner,
                            style = Stroke(width = strokeWidth)
                        )
                    }
                    state == 1 -> {
                        val intensity = (patternIndex.coerceAtLeast(0) / 9f)
                        val cellColor = lerp(
                            ChronoAccentCoral.copy(alpha = 0.72f),
                            ChronoAccentAmber,
                            intensity * 0.55f
                        )
                        drawRoundRect(
                            color = cellColor,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = corner
                        )
                    }
                    state == 2 -> {
                        drawRoundRect(
                            color = WidgetEmptyCell,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = corner
                        )
                        val inset = cellSize * 0.29f
                        val xStroke = (cellSize * 0.13f).coerceAtLeast(1.1f)
                        drawLine(
                            color = ChronoAccentCoral.copy(alpha = 0.75f),
                            start = Offset(x + inset, y + inset),
                            end = Offset(x + cellSize - inset, y + cellSize - inset),
                            strokeWidth = xStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = ChronoAccentCoral.copy(alpha = 0.75f),
                            start = Offset(x + cellSize - inset, y + inset),
                            end = Offset(x + inset, y + cellSize - inset),
                            strokeWidth = xStroke,
                            cap = StrokeCap.Round
                        )
                    }
                    else -> {
                        drawRoundRect(
                            color = WidgetEmptyCell,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = corner
                        )
                    }
                }
            }
        }
    }
}

/**
 * 4×2 Focus Block preview with matte glass border and animated progress bar.
 */
@Composable
fun BlockWidgetPreview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_block_desc)
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetCardSurface)
            .border(1.dp, widgetGlassBorderBrush(), shape)
            .padding(16.dp)
            .semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(WidgetSubtleFill)
                    .border(1.dp, widgetGlassBorderBrush(), RoundedCornerShape(12.dp))
                    .padding(5.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        MiniCubeTile(Color(0xFFEF4444), Icons.Rounded.SmartDisplay, Modifier.weight(1f))
                        MiniCubeTile(Color(0xFF3B82F6), Icons.Rounded.Public, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        MiniCubeTile(Color(0xFF8B5CF6), Icons.Rounded.Forum, Modifier.weight(1f))
                        MiniCubeTile(Color(0xFF10B981), Icons.Rounded.Apps, Modifier.weight(1f))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 8.dp)
            ) {
                Text(
                    text = "Deep Work",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Active • 4 apps",
                    color = WidgetMutedText,
                    fontSize = 12.sp,
                    fontFamily = AppTheme.fontFamily,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ON",
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "45/60m focus • 2500/4000 steps",
                color = WidgetMutedText,
                fontSize = 12.sp,
                fontFamily = AppTheme.fontFamily,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "69%",
                color = Color.White,
                fontSize = 12.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        WidgetPreviewProgressBar(
            targetProgress = 0.69f,
            brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.88f), BlockRestrainedGreen)),
            height = 6.dp
        )
    }
}

@Composable
private fun MiniCubeTile(
    tint: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(tint.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = 0.9f),
            modifier = Modifier.size(9.dp)
        )
    }
}

/**
 * 4×2 App Limit preview with warm amber-to-coral gradient progress bar.
 */
@Composable
fun LimitWidgetPreview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_limit_desc)
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetCardSurface)
            .border(1.dp, widgetGlassBorderBrush(), shape)
            .padding(16.dp)
            .semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(WidgetSubtleFill)
                    .border(1.dp, widgetGlassBorderBrush(), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ChronoAccentAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SmartDisplay,
                        contentDescription = null,
                        tint = ChronoAccentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 8.dp)
            ) {
                Text(
                    text = "Video App",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "18m left",
                    color = WidgetMutedText,
                    fontSize = 12.sp,
                    fontFamily = AppTheme.fontFamily,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ON",
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "0h 42m / 1h 0m",
                color = WidgetMutedText,
                fontSize = 12.sp,
                fontFamily = AppTheme.fontFamily,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = "70%",
                color = Color.White,
                fontSize = 12.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        WidgetPreviewProgressBar(
            targetProgress = 0.70f,
            brush = Brush.horizontalGradient(listOf(ChronoAccentAmber, ChronoAccentCoral)),
            height = 6.dp
        )
    }
}

/**
 * 2×2 Independent Focus Timer preview with circular precision progress ring.
 */
@Composable
fun TimerWidget2x2Preview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_timer_2x2_desc)
    val shape = RoundedCornerShape(20.dp)

    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }
    val ringSweep by animateFloatAsState(
        targetValue = if (animateIn) 252f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "timer_2x2_ring_sweep"
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .size(176.dp)
                .clip(shape)
                .background(WidgetCardSurface)
                .border(1.dp, widgetGlassBorderBrush(), shape)
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 16.dp)
                .semantics { contentDescription = description },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "TIMER",
                color = WidgetMutedText,
                fontSize = 9.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp
            )

            Box(
                modifier = Modifier.size(86.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(86.dp)) {
                    val strokePx = 4.dp.toPx()
                    val inset = strokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawArc(
                        color = WidgetTrackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(Color.White, ChronoAccentAmber, ChronoAccentCoral, Color.White)
                        ),
                        startAngle = -90f,
                        sweepAngle = ringSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "25:00",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(WidgetSubtleFill)
                        .border(1.dp, widgetGlassBorderBrush(), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widget_reset),
                        contentDescription = null,
                        tint = WidgetSoftIcon,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1F1F24))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(ChronoAccentAmber.copy(alpha = 0.16f), Color.Transparent)
                            )
                        )
                        .border(1.dp, ChronoAccentAmber.copy(alpha = 0.50f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = ChronoAccentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(WidgetSubtleFill)
                        .border(1.dp, widgetGlassBorderBrush(), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+5",
                        color = WidgetSoftIcon,
                        fontSize = 10.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

/**
 * 4×2 Independent Focus Timer preview with matte preset pills and slim progress track.
 */
@Composable
fun TimerWidget4x2Preview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_timer_4x2_desc)
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetCardSurface)
            .border(1.dp, widgetGlassBorderBrush(), shape)
            .padding(16.dp)
            .semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TIMER • READY",
                    color = WidgetMutedText,
                    fontSize = 10.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.0.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "25:00",
                    color = Color.White,
                    fontSize = 36.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    lineHeight = 38.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TimerPresetChip("15m", selected = false)
                    TimerPresetChip("25m", selected = true)
                    TimerPresetChip("45m", selected = false)
                    TimerPresetChip("60m", selected = false)
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TimerSmallControlText("-5")
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(WidgetSubtleFill)
                            .border(1.dp, widgetGlassBorderBrush(), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widget_reset),
                            contentDescription = null,
                            tint = WidgetSoftIcon,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    TimerSmallControlText("+5")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        WidgetPreviewProgressBar(
            targetProgress = 1.0f,
            brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.85f), ChronoAccentAmber)),
            height = 5.dp
        )
    }
}

@Composable
private fun TimerPresetChip(label: String, selected: Boolean) {
    Box(
        modifier = Modifier
            .height(24.dp)
            .clip(CircleShape)
            .background(if (selected) Color(0xFF242429) else WidgetSubtleFill)
            .border(
                width = 1.dp,
                color = if (selected) ChronoAccentAmber.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
                shape = CircleShape
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else WidgetSoftIcon,
            fontSize = 10.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun TimerSmallControlText(label: String) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(WidgetSubtleFill)
            .border(1.dp, widgetGlassBorderBrush(), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = WidgetSoftIcon,
            fontSize = 10.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun WidgetPreviewProgressBar(
    targetProgress: Float,
    brush: Brush,
    height: Dp
) {
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }
    val progress by animateFloatAsState(
        targetValue = if (animateIn) targetProgress.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "widget_preview_progress"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = WidgetTrackColor,
            size = size,
            cornerRadius = radius
        )
        if (progress > 0f) {
            drawRoundRect(
                brush = brush,
                size = Size((size.width * progress).coerceAtLeast(size.height), size.height),
                cornerRadius = radius
            )
        }
    }
}
