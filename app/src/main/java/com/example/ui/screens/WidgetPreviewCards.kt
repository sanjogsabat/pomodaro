package com.example.ui.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import kotlin.math.min

// True-to-widget matte AMOLED palette so previews match the actual Android Home Screen widgets
private val WidgetCardSurface = Color(0xFF121214)
private val WidgetGoalSurface = Color(0xFF18181B)
private val WidgetCardBorder = Color.White.copy(alpha = 0.09f)
private val WidgetSubtleFill = Color.White.copy(alpha = 0.07f)
private val WidgetMutedText = Color(0xFF8E8E93)
private val WidgetSoftIcon = Color(0xFFA3A3A8)
private val WidgetTrackColor = Color.White.copy(alpha = 0.10f)
private val GoalCoralAccent = Color(0xFFF07178)
private val BlockProgressGreen = Color(0xFF4ADE80)
private val LimitProgressAmber = Color(0xFFF59E0B)

/**
 * 4×2 Goal Heatmap preview styled after the reference layout:
 * matte charcoal card with coral-tinted border, title + streak flame on left,
 * circular X + rounded-square Shield on right, and a dense axis-free 7-row heatmap.
 */
@Composable
fun GoalHeatmapWidgetPreview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_goal_desc)
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetGoalSurface)
            .border(1.6.dp, GoalCoralAccent.copy(alpha = 0.65f), shape)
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
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widget_flame),
                        contentDescription = null,
                        tint = GoalCoralAccent,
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

            // Circular tinted X button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(GoalCoralAccent.copy(alpha = 0.16f))
                    .border(1.dp, GoalCoralAccent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_widget_close),
                    contentDescription = null,
                    tint = GoalCoralAccent,
                    modifier = Modifier.size(14.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Slightly larger rounded-square Shield button
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.2.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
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

        // Dense edge-to-edge axis-free 7x24 heatmap matching WidgetBitmapRenderer.renderGoalHeatmap
        GoalPreviewHeatmapCanvas(
            accentColor = GoalCoralAccent,
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        )
    }
}

@Composable
private fun GoalPreviewHeatmapCanvas(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    // Pattern for the active trailing 10 columns (0=neutral, 1=completed, 2=missed)
    // Mirrors the organic look of the reference screenshot without external fixtures
    val activePattern = listOf(
        listOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1), // Mon
        listOf(2, 1, 2, 1, 1, 1, 1, 1, 1, 0), // Tue (col 23 row 1 = today outline)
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
        val corner = CornerRadius(cellSize * 0.20f, cellSize * 0.20f)
        val neutralColor = Color.White.copy(alpha = 0.10f)
        val missedBgColor = Color.White.copy(alpha = 0.11f)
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
                            color = Color.White.copy(alpha = 0.08f),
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
                        drawRoundRect(
                            color = accentColor,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = corner
                        )
                    }
                    state == 2 -> {
                        drawRoundRect(
                            color = missedBgColor,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = corner
                        )
                        val inset = cellSize * 0.28f
                        val xStroke = (cellSize * 0.13f).coerceAtLeast(1.2f)
                        drawLine(
                            color = accentColor,
                            start = Offset(x + inset, y + inset),
                            end = Offset(x + cellSize - inset, y + cellSize - inset),
                            strokeWidth = xStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = accentColor,
                            start = Offset(x + cellSize - inset, y + inset),
                            end = Offset(x + inset, y + cellSize - inset),
                            strokeWidth = xStroke,
                            cap = StrokeCap.Round
                        )
                    }
                    else -> {
                        drawRoundRect(
                            color = neutralColor,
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
 * 4×2 Focus Block preview matching widget_block.xml.
 */
@Composable
fun BlockWidgetPreview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_block_desc)
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetCardSurface)
            .border(1.dp, WidgetCardBorder, shape)
            .padding(16.dp)
            .semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Miniature 2x2 app cube
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(WidgetSubtleFill)
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(12.dp))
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
                    fontWeight = FontWeight.Bold,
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
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(horizontal = 20.dp),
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
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        WidgetPreviewProgressBar(
            progress = 0.69f,
            fillColor = BlockProgressGreen,
            height = 6.dp
        )
    }
}

@Composable
private fun MiniCubeTile(
    tint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(tint.copy(alpha = 0.24f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(9.dp)
        )
    }
}

/**
 * 4×2 App Limit preview matching widget_limit.xml.
 */
@Composable
fun LimitWidgetPreview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_limit_desc)
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetCardSurface)
            .border(1.dp, WidgetCardBorder, shape)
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
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(LimitProgressAmber.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SmartDisplay,
                        contentDescription = null,
                        tint = LimitProgressAmber,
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
                    fontWeight = FontWeight.Bold,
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
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(horizontal = 20.dp),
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
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        WidgetPreviewProgressBar(
            progress = 0.70f,
            fillColor = LimitProgressAmber,
            height = 6.dp
        )
    }
}

/**
 * 2×2 Independent Focus Timer preview matching widget_timer_2x2.xml.
 */
@Composable
fun TimerWidget2x2Preview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_timer_2x2_desc)
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .size(168.dp)
                .clip(shape)
                .background(WidgetCardSurface)
                .border(1.dp, WidgetCardBorder, shape)
                .padding(12.dp)
                .semantics { contentDescription = description },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "TIMER",
                color = WidgetMutedText,
                fontSize = 9.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(92.dp)) {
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
                        color = Color.White,
                        startAngle = -90f,
                        sweepAngle = 252f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "25:00",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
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
                        .background(WidgetSubtleFill),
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
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(WidgetSubtleFill),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+5",
                        color = WidgetSoftIcon,
                        fontSize = 10.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

/**
 * 4×2 Independent Focus Timer preview matching widget_timer_4x2.xml.
 */
@Composable
fun TimerWidget4x2Preview(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.widget_preview_timer_4x2_desc)
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WidgetCardSurface)
            .border(1.dp, WidgetCardBorder, shape)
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
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "25:00",
                    color = Color.White,
                    fontSize = 36.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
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
                            .background(WidgetSubtleFill),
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
            progress = 1.0f,
            fillColor = Color.White.copy(alpha = 0.85f),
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
            .background(if (selected) Color.White.copy(alpha = 0.14f) else WidgetSubtleFill)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else WidgetSoftIcon,
            fontSize = 10.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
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
            .background(WidgetSubtleFill),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = WidgetSoftIcon,
            fontSize = 10.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun WidgetPreviewProgressBar(
    progress: Float,
    fillColor: Color,
    height: androidx.compose.ui.unit.Dp
) {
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
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0f) {
            drawRoundRect(
                color = fillColor,
                size = Size((size.width * clamped).coerceAtLeast(size.height), size.height),
                cornerRadius = radius
            )
        }
    }
}
