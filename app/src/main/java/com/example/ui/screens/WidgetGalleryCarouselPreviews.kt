package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

internal enum class WidgetPreviewSize(val label: String) {
    SMALL_2X2("2×2"),
    MEDIUM_2X3("2×3"),
    LARGE_2X4("2×4")
}

// Palette aligned with WidgetBitmapRenderer.kt & bg_widget_matte_glass_card.xml
private val MatteCardTop = Color(0xF016171A)
private val MatteCardBottom = Color(0xF4101114)
private val MattePillBg = Color(0xFF1C1C22)
private val MattePillBorder = Color(0x1FFFFFFF)
private val WidgetTitleWhite = Color(0xFFF5F5F7)
private val WidgetBodyLight = Color(0xFFD1D1D6)
private val WidgetSubMuted = Color(0xFF8A8A92)
private val WidgetTrackDark = Color(0x26FFFFFF)

private val GoalGreen = Color(0xFF34C759)
private val GoalGreenSoftText = Color(0xFF8FE8A4)
private val BlockAmber = Color(0xFFF2A365)
private val BlockAmberEnd = Color(0xFFE86F51)
private val BlockAmberText = Color(0xFFF8C89E)
private val LimitGreen = Color(0xFF22C55E)
private val LimitOrange = Color(0xFFF26538)
private val LimitCyan = Color(0xFF00D4FF)

private val TnumStyle = TextStyle(fontFeatureSettings = "tnum")

/**
 * Shared dark matte-glass widget card surface matching `bg_widget_matte_glass_card.xml`.
 */
@Composable
internal fun WidgetPreviewCardSurface(
    width: Dp,
    height: Dp,
    shadowElevation: Dp = 0.dp,
    borderAlpha: Float = 0.133f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val shadowPx = with(LocalDensity.current) { shadowElevation.toPx() }
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                this.shadowElevation = shadowPx
                this.shape = shape
                this.clip = false
                this.ambientShadowColor = Color.Black
                this.spotShadowColor = Color(0xCC000000)
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(MatteCardTop, MatteCardBottom)))
            .border(1.dp, Color.White.copy(alpha = borderAlpha), shape),
        content = content
    )
}

@Composable
private fun PreviewBadgeBox(
    accent: Color,
    size: Dp = 30.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = 0.20f))
            .border(1.dp, accent.copy(alpha = 0.48f), shape),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun PreviewPillTag(
    text: String,
    fill: Color = MattePillBg,
    border: Color = MattePillBorder,
    textColor: Color = WidgetBodyLight,
    fontSize: Float = 9.5f,
    horizontalPadding: Dp = 7.dp,
    verticalPadding: Dp = 2.5.dp
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = fontSize.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.Medium,
            style = TnumStyle,
            maxLines = 1,
            softWrap = false,
            lineHeight = (fontSize + 1.5f).sp
        )
    }
}

@Composable
private fun GoalDonePill(modifier: Modifier = Modifier, height: Dp = 26.dp) {
    Row(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(GoalGreen.copy(alpha = 0.22f))
            .border(1.dp, GoalGreen.copy(alpha = 0.60f), CircleShape)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Done",
            color = GoalGreenSoftText,
            fontSize = 10.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.width(3.dp))
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = GoalGreenSoftText,
            modifier = Modifier.size(11.dp)
        )
    }
}

// =========================================================================
// A. GOAL WIDGET PREVIEWS (Green #34C759 Accent)
// =========================================================================

@Composable
internal fun GoalPreview2x2() {
    val days = listOf("M", "T", "W", "T", "F", "S", "S")
    val active = listOf(true, true, true, true, true, false, false)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PreviewBadgeBox(accent = GoalGreen, size = 30.dp) {
                Icon(
                    imageVector = Icons.Rounded.Eco,
                    contentDescription = null,
                    tint = GoalGreenSoftText,
                    modifier = Modifier.size(16.dp)
                )
            }
            PreviewPillTag(text = "12d streak", fontSize = 9f)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Meditation",
            color = WidgetTitleWhite,
            fontSize = 13.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEachIndexed { idx, letter ->
                val isToday = idx == 4
                val isDone = active[idx]
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = letter,
                        color = if (isToday) WidgetTitleWhite else WidgetSubMuted,
                        fontSize = 8.5.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        lineHeight = 10.sp
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val r = 4.6.dp.toPx()
                        if (isDone) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(GoalGreen.copy(alpha = 0.50f), Color.Transparent),
                                    center = center,
                                    radius = r * 2.0f
                                ),
                                radius = r * 2.0f
                            )
                            drawCircle(color = GoalGreen, radius = r)
                            drawCircle(color = Color.White, radius = r * 0.42f)
                        } else {
                            drawCircle(color = Color(0xFF2C2C32), radius = r * 0.90f)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(CircleShape)
                .background(Color(0xFF242428))
                .border(1.dp, Color(0x22FFFFFF), CircleShape),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = WidgetTitleWhite,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Check in",
                color = WidgetTitleWhite,
                fontSize = 11.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
internal fun GoalPreview2x3() {
    val days = listOf("M", "T", "W", "T", "F", "S", "S")
    val grid = listOf(
        listOf(1, 1, 0, 1, 1, 1, 1),
        listOf(1, 1, 1, 1, 0, 1, 1),
        listOf(0, 1, 1, 1, 1, 1, 0),
        listOf(1, 1, 1, 1, 1, 1, 1),
        listOf(1, 1, 1, 1, 2, 0, 0) // 2 = today (white outline)
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight()
        ) {
            PreviewBadgeBox(accent = GoalGreen, size = 28.dp) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = GoalGreenSoftText,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = "Read Books",
                color = WidgetTitleWhite,
                fontSize = 12.5.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            PreviewPillTag(text = "14d streak", fontSize = 8.5f, horizontalPadding = 6.dp, verticalPadding = 2.dp)
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "Goal / Target: 30m",
                color = WidgetSubMuted,
                fontSize = 8.5.sp,
                fontFamily = AppTheme.fontFamily,
                style = TnumStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.weight(1f))
            GoalDonePill(modifier = Modifier.fillMaxWidth(), height = 26.dp)
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                days.forEachIndexed { idx, d ->
                    Text(
                        text = d,
                        color = if (idx == 4) WidgetTitleWhite else WidgetSubMuted,
                        fontSize = 8.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = if (idx == 4) FontWeight.Bold else FontWeight.Normal,
                        lineHeight = 9.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val cols = 7
                val rows = 5
                val gap = 3.dp.toPx()
                val cell = min((size.width - (cols - 1) * gap) / cols, (size.height - (rows - 1) * gap) / rows)
                val gridW = cols * cell + (cols - 1) * gap
                val gridH = rows * cell + (rows - 1) * gap
                val startX = (size.width - gridW) / 2f
                val startY = (size.height - gridH) / 2f
                val cr = CornerRadius(cell * 0.26f)
                val sheenBrush = Brush.verticalGradient(listOf(Color(0xFF56DA76), GoalGreen))

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val x = startX + c * (cell + gap)
                        val y = startY + r * (cell + gap)
                        when (grid[r][c]) {
                            1, 2 -> {
                                drawRoundRect(
                                    color = GoalGreen.copy(alpha = 0.22f),
                                    topLeft = Offset(x - 1f, y - 1f),
                                    size = Size(cell + 2f, cell + 2f),
                                    cornerRadius = cr
                                )
                                drawRoundRect(
                                    brush = sheenBrush,
                                    topLeft = Offset(x, y),
                                    size = Size(cell, cell),
                                    cornerRadius = cr
                                )
                                if (grid[r][c] == 2) {
                                    drawRoundRect(
                                        color = Color.White,
                                        topLeft = Offset(x + 0.6.dp.toPx(), y + 0.6.dp.toPx()),
                                        size = Size(cell - 1.2.dp.toPx(), cell - 1.2.dp.toPx()),
                                        cornerRadius = cr,
                                        style = Stroke(width = 1.4.dp.toPx())
                                    )
                                }
                            }
                            else -> {
                                drawRoundRect(
                                    color = Color(0x16FFFFFF),
                                    topLeft = Offset(x, y),
                                    size = Size(cell, cell),
                                    cornerRadius = cr
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GoalPreview2x4() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewBadgeBox(accent = GoalGreen, size = 28.dp) {
                Icon(
                    imageVector = Icons.Rounded.LaptopMac,
                    contentDescription = null,
                    tint = GoalGreenSoftText,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Coding Practice",
                    color = WidgetTitleWhite,
                    fontSize = 12.5.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "28d streak · 94% consistency",
                    color = WidgetSubMuted,
                    fontSize = 9.sp,
                    fontFamily = AppTheme.fontFamily,
                    style = TnumStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            GoalDonePill(height = 24.dp)
        }

        Spacer(modifier = Modifier.height(7.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Nov  ·  Dec  ·  Jan",
                color = Color(0xFF7A7A82),
                fontSize = 8.sp,
                fontFamily = AppTheme.fontFamily
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                Text(text = "Less", color = Color(0xFF7A7A82), fontSize = 7.5.sp, fontFamily = AppTheme.fontFamily)
                listOf(Color(0xFF1F2024), Color(0xFF1E5C31), Color(0xFF289646), GoalGreen).forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(c)
                    )
                }
                Text(text = "More", color = Color(0xFF7A7A82), fontSize = 7.5.sp, fontFamily = AppTheme.fontFamily)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val weeks = 20
            val rows = 7
            val gap = 2.4.dp.toPx()
            val monthGap = 5.dp.toPx()
            val boundaries = setOf(6, 13)
            val totalGapW = (weeks - 1 - boundaries.size) * gap + boundaries.size * monthGap
            val cellW = (size.width - totalGapW) / weeks
            val cellH = min((size.height - (rows - 1) * gap) / rows, cellW * 1.1f)
            val rowGap = if (rows * cellH < size.height) (size.height - rows * cellH) / (rows - 1) else gap
            val startY = (size.height - (rows * cellH + (rows - 1) * rowGap)) / 2f
            val cr = CornerRadius(min(cellW, cellH) * 0.25f)

            var cx = 0f
            for (w in 0 until weeks) {
                if (w > 0) cx += if (w in boundaries) monthGap else gap
                for (r in 0 until rows) {
                    // Leave a few future cells in the final week blank
                    if (w == weeks - 1 && r > 4) continue
                    val y = startY + r * (cellH + rowGap)
                    val isToday = w == weeks - 1 && r == 4
                    val hash = (w * 13 + r * 7 + (w * r) % 5) % 11
                    val fillColor = when {
                        isToday -> GoalGreen
                        hash == 0 -> Color(0x16FFFFFF)
                        hash == 1 || hash == 2 -> Color(0xFF1E5C31)
                        hash in 3..5 -> Color(0xFF289646)
                        else -> GoalGreen
                    }
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(cx, y),
                        size = Size(cellW, cellH),
                        cornerRadius = cr
                    )
                    if (isToday) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(cx + 0.5.dp.toPx(), y + 0.5.dp.toPx()),
                            size = Size(cellW - 1.dp.toPx(), cellH - 1.dp.toPx()),
                            cornerRadius = cr,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }
                }
                cx += cellW
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "Weekly Avg: 1.8h/day · 24 of 28 days completed",
            color = WidgetSubMuted,
            fontSize = 8.5.sp,
            fontFamily = AppTheme.fontFamily,
            style = TnumStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// =========================================================================
// B. BLOCK WIDGET PREVIEWS (Warm Amber #F2A365 Accent)
// =========================================================================

private enum class MiniGoalGlyph { WALK, STOPWATCH, PHONE }

private fun DrawScope.drawMiniGoalGlyph(kind: MiniGoalGlyph, cx: Float, cy: Float, glyphSize: Float, color: Color) {
    val u = glyphSize / 24f
    val strokeW = (2.1f * u).coerceAtLeast(1.2f)
    val left = cx - glyphSize / 2f
    val top = cy - glyphSize / 2f
    fun pt(x: Float, y: Float) = Offset(left + x * u, top + y * u)

    when (kind) {
        MiniGoalGlyph.WALK -> {
            drawCircle(color = color, radius = 2.1f * u, center = pt(14.5f, 5.2f))
            drawLine(color, pt(13.2f, 8.6f), pt(10.6f, 13.8f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, pt(10.6f, 13.8f), pt(14.5f, 16.4f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, pt(14.5f, 16.4f), pt(14.8f, 20.6f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, pt(10.6f, 13.8f), pt(6.2f, 19.2f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, pt(8.2f, 10.8f), pt(17.6f, 9.8f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }
        MiniGoalGlyph.STOPWATCH -> {
            drawCircle(color = color, radius = 7.4f * u, center = pt(12f, 13f), style = Stroke(width = strokeW))
            drawLine(color, pt(12f, 9.2f), pt(12f, 13f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, pt(12f, 13f), pt(15.2f, 14.8f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(color, pt(9.5f, 3.0f), pt(14.5f, 3.0f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }
        MiniGoalGlyph.PHONE -> {
            drawRoundRect(
                color = color,
                topLeft = pt(7f, 3.5f),
                size = Size(10f * u, 17f * u),
                cornerRadius = CornerRadius(2.2f * u),
                style = Stroke(width = strokeW)
            )
            drawCircle(color = color, radius = 1.1f * u, center = pt(12f, 17.6f))
        }
    }
}

@Composable
private fun BlockGoalMetricRow(kind: MiniGoalGlyph, label: String, glyphSize: Dp = 11.dp, fontSize: Float = 9.5f) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(modifier = Modifier.size(glyphSize)) {
            drawMiniGoalGlyph(kind, size.width / 2f, size.height / 2f, size.minDimension, BlockAmber)
        }
        Text(
            text = label,
            color = WidgetBodyLight,
            fontSize = fontSize.sp,
            fontFamily = AppTheme.fontFamily,
            style = TnumStyle,
            maxLines = 1,
            softWrap = false,
            lineHeight = (fontSize + 2f).sp
        )
    }
}

@Composable
internal fun BlockPreview2x2() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PreviewBadgeBox(accent = BlockAmber, size = 30.dp) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = BlockAmber,
                    modifier = Modifier.size(16.dp)
                )
            }
            PreviewPillTag(
                text = "78% complete",
                fill = BlockAmber.copy(alpha = 0.18f),
                border = BlockAmber.copy(alpha = 0.45f),
                textColor = BlockAmberText,
                fontSize = 8f,
                horizontalPadding = 6.dp,
                verticalPadding = 2.dp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Study Mode",
            color = WidgetTitleWhite,
            fontSize = 13.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Slim glowing amber average progress bar (78%)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val trackH = 4.5.dp.toPx()
            val y = (size.height - trackH) / 2f
            val cr = CornerRadius(trackH / 2f)
            drawRoundRect(
                color = Color(0x24FFFFFF),
                topLeft = Offset(0f, y),
                size = Size(size.width, trackH),
                cornerRadius = cr
            )
            val fillW = size.width * 0.78f
            // Soft ambient halo
            drawRoundRect(
                color = BlockAmber.copy(alpha = 0.28f),
                topLeft = Offset(0f, y - 2.5.dp.toPx()),
                size = Size(fillW + 2.dp.toPx(), trackH + 5.dp.toPx()),
                cornerRadius = CornerRadius((trackH + 5.dp.toPx()) / 2f)
            )
            drawRoundRect(
                color = BlockAmber,
                topLeft = Offset(0f, y),
                size = Size(fillW, trackH),
                cornerRadius = cr
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(verticalArrangement = Arrangement.spacedBy(3.5.dp)) {
            BlockGoalMetricRow(MiniGoalGlyph.WALK, "0.2k / 1k")
            BlockGoalMetricRow(MiniGoalGlyph.STOPWATCH, "25m / 45m")
            BlockGoalMetricRow(MiniGoalGlyph.PHONE, "15m / 30m")
        }
    }
}

@Composable
internal fun BlockPreview2x3() {
    BlockSplitPreviewContent(
        title = "Deep Focus",
        completeText = "72% complete",
        restrictedText = "3 apps restricted",
        leftWeight = 0.47f,
        rightWeight = 0.53f,
        titleSize = 12f,
        metricSize = 8.8f
    )
}

@Composable
internal fun BlockPreview2x4() {
    BlockSplitPreviewContent(
        title = "Social Media Block",
        completeText = "84% complete",
        restrictedText = "4 apps restricted",
        leftWeight = 0.50f,
        rightWeight = 0.50f,
        titleSize = 12.5f,
        metricSize = 9.5f
    )
}

@Composable
private fun BlockSplitPreviewContent(
    title: String,
    completeText: String,
    restrictedText: String,
    leftWeight: Float,
    rightWeight: Float,
    titleSize: Float,
    metricSize: Float
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(leftWeight)
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PreviewBadgeBox(accent = BlockAmber, size = 24.dp) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = BlockAmber,
                        modifier = Modifier.size(13.dp)
                    )
                }
                PreviewPillTag(
                    text = completeText,
                    fill = BlockAmber.copy(alpha = 0.18f),
                    border = BlockAmber.copy(alpha = 0.45f),
                    textColor = BlockAmberText,
                    fontSize = 7.2f,
                    horizontalPadding = 5.dp,
                    verticalPadding = 2.dp
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = title,
                color = WidgetTitleWhite,
                fontSize = titleSize.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.weight(1f))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                BlockGoalMetricRow(MiniGoalGlyph.WALK, "0.2k / 1k", glyphSize = 10.dp, fontSize = metricSize)
                BlockGoalMetricRow(MiniGoalGlyph.STOPWATCH, "35m / 45m", glyphSize = 10.dp, fontSize = metricSize)
                BlockGoalMetricRow(MiniGoalGlyph.PHONE, "15m / 30m", glyphSize = 10.dp, fontSize = metricSize)
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = restrictedText,
                color = WidgetSubMuted,
                fontSize = 8.sp,
                fontFamily = AppTheme.fontFamily,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Right: 3 glowing warm-amber rings in exact 2x2 grid (bottom-right quadrant empty)
        val rings = listOf(
            Triple(MiniGoalGlyph.WALK, 0.70f, "70%"),
            Triple(MiniGoalGlyph.STOPWATCH, 0.66f, "66%"),
            Triple(MiniGoalGlyph.PHONE, 0.80f, "80%")
        )
        Canvas(
            modifier = Modifier
                .weight(rightWeight)
                .fillMaxHeight()
        ) {
            val slotW = size.width / 2f
            val slotH = size.height / 2f
            val ringD = min(slotW, slotH) * 0.80f
            val strokeW = ringD * 0.11f
            val r = (ringD - strokeW) / 2f
            val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#F5F5F7")
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = ringD * 0.21f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                fontFeatureSettings = "tnum"
            }

            rings.forEachIndexed { idx, (glyph, progress, pctLabel) ->
                val col = idx % 2
                val row = idx / 2
                val cx = col * slotW + slotW / 2f
                val cy = row * slotH + slotH / 2f
                val ovalTopLeft = Offset(cx - r, cy - r)
                val ovalSize = Size(r * 2f, r * 2f)
                val sweep = 360f * progress

                drawCircle(
                    color = WidgetTrackDark,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = strokeW)
                )
                drawCircle(
                    color = BlockAmber.copy(alpha = 0.08f),
                    radius = (r - strokeW * 0.5f).coerceAtLeast(1f),
                    center = Offset(cx, cy)
                )
                drawArc(
                    color = BlockAmber.copy(alpha = 0.26f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = strokeW * 2.0f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = BlockAmber,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                val tipRad = Math.toRadians((-90f + sweep).toDouble())
                val tip = Offset(cx + cos(tipRad).toFloat() * r, cy + sin(tipRad).toFloat() * r)
                drawCircle(color = Color.White, radius = strokeW * 0.42f, center = tip)

                drawMiniGoalGlyph(glyph, cx, cy - r * 0.24f, ringD * 0.30f, BlockAmberText)
                val baseline = cy + r * 0.38f
                drawContext.canvas.nativeCanvas.drawText(pctLabel, cx, baseline, textPaint)
            }
        }
    }
}

// =========================================================================
// C. LIMIT WIDGET PREVIEWS (Solid Theme Colors, ZERO Gradients, ZERO Axis)
// =========================================================================

private enum class SampleLimitApp { YOUTUBE, INSTAGRAM, TIKTOK }

private fun DrawScope.drawSampleAppBadge(app: SampleLimitApp, topLeft: Offset, badgeSize: Float) {
    val cr = CornerRadius(badgeSize * 0.25f)
    val sz = Size(badgeSize, badgeSize)
    val cx = topLeft.x + badgeSize / 2f
    val cy = topLeft.y + badgeSize / 2f

    when (app) {
        SampleLimitApp.YOUTUBE -> {
            drawRoundRect(color = Color(0xFFFF0000), topLeft = topLeft, size = sz, cornerRadius = cr)
            val tri = Path().apply {
                moveTo(cx - badgeSize * 0.14f, cy - badgeSize * 0.18f)
                lineTo(cx + badgeSize * 0.20f, cy)
                lineTo(cx - badgeSize * 0.14f, cy + badgeSize * 0.18f)
                close()
            }
            drawPath(tri, color = Color.White)
        }
        SampleLimitApp.INSTAGRAM -> {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFEDA75), Color(0xFFD62976), Color(0xFF962FBF), Color(0xFF4F5BD5)),
                    start = Offset(topLeft.x, topLeft.y + badgeSize),
                    end = Offset(topLeft.x + badgeSize, topLeft.y)
                ),
                topLeft = topLeft,
                size = sz,
                cornerRadius = cr
            )
            val inset = badgeSize * 0.21f
            val inner = badgeSize - inset * 2f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
                size = Size(inner, inner),
                cornerRadius = CornerRadius(inner * 0.28f),
                style = Stroke(width = (badgeSize * 0.08f).coerceAtLeast(1.2f))
            )
            drawCircle(
                color = Color.White,
                radius = badgeSize * 0.14f,
                center = Offset(cx, cy),
                style = Stroke(width = (badgeSize * 0.08f).coerceAtLeast(1.2f))
            )
            drawCircle(
                color = Color.White,
                radius = badgeSize * 0.045f,
                center = Offset(topLeft.x + badgeSize * 0.69f, topLeft.y + badgeSize * 0.31f)
            )
        }
        SampleLimitApp.TIKTOK -> {
            drawRoundRect(color = Color(0xFF0A0A0E), topLeft = topLeft, size = sz, cornerRadius = cr)
            drawRoundRect(
                color = Color(0x2EFFFFFF),
                topLeft = topLeft,
                size = sz,
                cornerRadius = cr,
                style = Stroke(width = 1.dp.toPx())
            )
            val sw = (badgeSize * 0.10f).coerceAtLeast(1.2f)
            fun note(dx: Float, dy: Float, c: Color) {
                val nx = cx + dx
                val ny = cy + dy
                drawCircle(color = c, radius = badgeSize * 0.11f, center = Offset(nx - badgeSize * 0.07f, ny + badgeSize * 0.15f))
                drawLine(c, Offset(nx + badgeSize * 0.02f, ny + badgeSize * 0.14f), Offset(nx + badgeSize * 0.02f, ny - badgeSize * 0.22f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, Offset(nx + badgeSize * 0.02f, ny - badgeSize * 0.22f), Offset(nx + badgeSize * 0.18f, ny - badgeSize * 0.11f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            note(-badgeSize * 0.03f, -badgeSize * 0.02f, LimitCyan)
            note(badgeSize * 0.03f, badgeSize * 0.02f, Color(0xFFFF2E63))
            note(0f, 0f, Color.White)
        }
    }
}

@Composable
private fun SampleAppBadge(app: SampleLimitApp, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        drawSampleAppBadge(app, Offset.Zero, this.size.minDimension)
    }
}

@Composable
internal fun LimitPreview2x2() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SampleAppBadge(SampleLimitApp.YOUTUBE, size = 30.dp)
            PreviewPillTag(
                text = "72% used",
                fill = BlockAmber.copy(alpha = 0.18f),
                border = BlockAmber.copy(alpha = 0.45f),
                textColor = BlockAmberText,
                fontSize = 8.5f,
                horizontalPadding = 7.dp,
                verticalPadding = 2.5.dp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "YouTube",
            color = WidgetTitleWhite,
            fontSize = 13.5.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "72% · 25m left",
            color = Color(0xFFC8C8D0),
            fontSize = 10.sp,
            fontFamily = AppTheme.fontFamily,
            style = TnumStyle,
            maxLines = 1
        )
        Text(
            text = "Limit: 1h 00m",
            color = WidgetSubMuted,
            fontSize = 9.sp,
            fontFamily = AppTheme.fontFamily,
            style = TnumStyle,
            maxLines = 1
        )

        Spacer(modifier = Modifier.weight(1f))

        // Thick recessed matte track filled 72% with SOLID glowing neon-green capsule (zero gradient)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val glowPad = size.height * 0.18f
            val trackW = size.width - glowPad * 2f
            val trackH = size.height - glowPad * 2f
            val trackTopLeft = Offset(glowPad, glowPad)
            val cr = CornerRadius(trackH * 0.34f)

            drawRoundRect(color = Color(0x1CFFFFFF), topLeft = trackTopLeft, size = Size(trackW, trackH), cornerRadius = cr)
            drawRoundRect(
                color = Color(0x2EFFFFFF),
                topLeft = trackTopLeft,
                size = Size(trackW, trackH),
                cornerRadius = cr,
                style = Stroke(width = 1.dp.toPx())
            )

            val fillW = trackW * 0.72f
            // Soft outer same-color neon glow layers
            drawRoundRect(
                color = LimitGreen.copy(alpha = 0.20f),
                topLeft = Offset(glowPad - glowPad * 0.65f, glowPad - glowPad * 0.65f),
                size = Size(fillW + glowPad * 1.3f, trackH + glowPad * 1.3f),
                cornerRadius = CornerRadius(trackH * 0.48f)
            )
            drawRoundRect(
                color = LimitGreen.copy(alpha = 0.32f),
                topLeft = Offset(glowPad - glowPad * 0.30f, glowPad - glowPad * 0.30f),
                size = Size(fillW + glowPad * 0.6f, trackH + glowPad * 0.6f),
                cornerRadius = CornerRadius(trackH * 0.40f)
            )
            // Solid neon-green fill (ZERO gradient)
            drawRoundRect(color = LimitGreen, topLeft = trackTopLeft, size = Size(fillW, trackH), cornerRadius = cr)
            // Subtle 6% white inner rim
            drawRoundRect(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(glowPad + 0.8.dp.toPx(), glowPad + 0.8.dp.toPx()),
                size = Size(fillW - 1.6.dp.toPx(), trackH - 1.6.dp.toPx()),
                cornerRadius = cr,
                style = Stroke(width = 0.8.dp.toPx())
            )
        }
    }
}

private data class LimitSampleItem(
    val app: SampleLimitApp,
    val name: String,
    val sub: String,
    val cap: String,
    val progress: Float,
    val color: Color
)

@Composable
internal fun LimitPreview2x3() {
    val items = listOf(
        LimitSampleItem(SampleLimitApp.YOUTUBE, "YouTube", "72% · 25m left", "Limit: 1h", 0.72f, LimitGreen),
        LimitSampleItem(SampleLimitApp.INSTAGRAM, "Instagram", "60% · 20m left", "Limit: 50m", 0.60f, LimitOrange)
    )
    LimitSplitPreviewContent(items = items, leftWeight = 0.54f, rightWeight = 0.46f, badgeSize = 26.dp, verticalPad = 10.dp)
}

@Composable
internal fun LimitPreview2x4() {
    val items = listOf(
        LimitSampleItem(SampleLimitApp.YOUTUBE, "YouTube", "72% · 25m left", "Limit: 1h", 0.72f, LimitGreen),
        LimitSampleItem(SampleLimitApp.INSTAGRAM, "Instagram", "60% · 20m left", "Limit: 50m", 0.60f, LimitOrange),
        LimitSampleItem(SampleLimitApp.TIKTOK, "TikTok", "40% · 45m left", "Limit: 1h 15m", 0.40f, LimitCyan)
    )
    LimitSplitPreviewContent(items = items, leftWeight = 0.52f, rightWeight = 0.48f, badgeSize = 23.dp, verticalPad = 8.dp)
}

@Composable
private fun LimitSplitPreviewContent(
    items: List<LimitSampleItem>,
    leftWeight: Float,
    rightWeight: Float,
    badgeSize: Dp,
    verticalPad: Dp
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = verticalPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Equal-weight vertically centered rows (ZERO bottom counters)
        Column(
            modifier = Modifier
                .weight(leftWeight)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SampleAppBadge(item.app, size = badgeSize)
                    Spacer(modifier = Modifier.width(7.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            color = WidgetTitleWhite,
                            fontSize = if (items.size <= 2) 11.5.sp else 10.5.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 13.sp
                        )
                        Text(
                            text = item.sub,
                            color = Color(0xFFC4C4CC),
                            fontSize = if (items.size <= 2) 9.sp else 8.sp,
                            fontFamily = AppTheme.fontFamily,
                            style = TnumStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 10.5.sp
                        )
                        Text(
                            text = item.cap,
                            color = WidgetSubMuted,
                            fontSize = if (items.size <= 2) 8.sp else 7.2.sp,
                            fontFamily = AppTheme.fontFamily,
                            style = TnumStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 9.5.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right: Vertical bottom-up SOLID glowing capsule bars with centered icons directly above
        Canvas(
            modifier = Modifier
                .weight(rightWeight)
                .fillMaxHeight()
        ) {
            val count = items.size
            val glowPad = 6.dp.toPx()
            val iconSz = (size.height * (if (count <= 2) 0.175f else 0.16f)).coerceIn(14.dp.toPx(), 22.dp.toPx())
            val iconTopY = 2.dp.toPx()
            val iconToBarGap = 6.dp.toPx()
            val trackTopY = iconTopY + iconSz + iconToBarGap
            val trackBottomY = size.height - glowPad
            val trackH = (trackBottomY - trackTopY).coerceAtLeast(24.dp.toPx())
            val gap = if (count <= 2) 10.dp.toPx() else 7.dp.toPx()
            val maxBarW = if (count <= 2) trackH * 0.36f else trackH * 0.30f
            val barW = min((size.width - glowPad * 2f - gap * (count - 1)) / count, maxBarW)
            val cornerR = CornerRadius(barW * 0.32f)
            val totalW = count * barW + (count - 1) * gap
            val startX = (size.width - totalW) / 2f

            items.forEachIndexed { idx, item ->
                val cx = startX + idx * (barW + gap) + barW / 2f
                drawSampleAppBadge(item.app, Offset(cx - iconSz / 2f, iconTopY), iconSz)

                val trackTL = Offset(cx - barW / 2f, trackTopY)
                drawRoundRect(color = Color(0x1CFFFFFF), topLeft = trackTL, size = Size(barW, trackH), cornerRadius = cornerR)
                drawRoundRect(
                    color = Color(0x2EFFFFFF),
                    topLeft = trackTL,
                    size = Size(barW, trackH),
                    cornerRadius = cornerR,
                    style = Stroke(width = 1.dp.toPx())
                )

                val fillH = (trackH * item.progress).coerceAtLeast(barW * 0.6f)
                val fillTopY = trackBottomY - fillH
                val fillTL = Offset(trackTL.x, fillTopY)

                // Soft same-color outer glow (ZERO gradient)
                drawRoundRect(
                    color = item.color.copy(alpha = 0.22f),
                    topLeft = Offset(fillTL.x - 4.dp.toPx(), fillTopY - 4.dp.toPx()),
                    size = Size(barW + 8.dp.toPx(), fillH + 8.dp.toPx()),
                    cornerRadius = CornerRadius(barW * 0.45f)
                )
                drawRoundRect(
                    color = item.color.copy(alpha = 0.34f),
                    topLeft = Offset(fillTL.x - 2.dp.toPx(), fillTopY - 2.dp.toPx()),
                    size = Size(barW + 4.dp.toPx(), fillH + 4.dp.toPx()),
                    cornerRadius = CornerRadius(barW * 0.38f)
                )
                // Solid theme-color capsule
                drawRoundRect(
                    color = item.color,
                    topLeft = fillTL,
                    size = Size(barW, fillH),
                    cornerRadius = cornerR
                )
            }
        }
    }
}

// =========================================================================
// D. TIMER WIDGET PREVIEWS (Warm Amber #F2A365 -> #E86F51 Accent)
// =========================================================================

@Composable
internal fun TimerPreview2x2() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "7:59",
            color = Color.White,
            fontSize = 20.sp,
            fontFamily = AppTheme.fontFamily,
            fontWeight = FontWeight.Medium,
            style = TnumStyle,
            maxLines = 1
        )

        // Edge-to-edge curved glowing amber dial arc with fixed center pointer pin
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 2.dp)
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h + w * 0.48f
            val radius = w * 0.72f
            val band = (h * 0.28f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            val ovalTL = Offset(cx - radius, cy - radius)
            val ovalSz = Size(radius * 2f, radius * 2f)

            val trackStartDeg = 224f
            val trackSweepDeg = 92f
            val pinAngleDeg = 270f
            val halfSpanDeg = 46f

            // Right-side dark recessed track
            drawArc(
                color = Color(0x22FFFFFF),
                startAngle = trackStartDeg,
                sweepAngle = trackSweepDeg,
                useCenter = false,
                topLeft = ovalTL,
                size = ovalSz,
                style = Stroke(width = band, cap = StrokeCap.Butt)
            )

            val ratio = 0.78f
            val fillSweep = halfSpanDeg * ratio
            val fillStart = pinAngleDeg - fillSweep
            val drawEnd = pinAngleDeg - 4.5f
            val drawSweep = (drawEnd - fillStart).coerceAtLeast(1f)

            // Soft concentric warm amber outer glows
            drawArc(
                color = BlockAmber.copy(alpha = 0.14f),
                startAngle = fillStart - 4f,
                sweepAngle = drawSweep + 4f,
                useCenter = false,
                topLeft = ovalTL,
                size = ovalSz,
                style = Stroke(width = band * 1.9f, cap = StrokeCap.Round)
            )
            drawArc(
                color = BlockAmber.copy(alpha = 0.26f),
                startAngle = fillStart - 2f,
                sweepAngle = drawSweep + 2f,
                useCenter = false,
                topLeft = ovalTL,
                size = ovalSz,
                style = Stroke(width = band * 1.38f, cap = StrokeCap.Round)
            )
            // Main glowing warm-amber arc
            drawArc(
                brush = Brush.horizontalGradient(
                    colors = listOf(BlockAmberEnd, BlockAmber),
                    startX = 0f,
                    endX = cx
                ),
                startAngle = fillStart - 2f,
                sweepAngle = drawSweep + 2f,
                useCenter = false,
                topLeft = ovalTL,
                size = ovalSz,
                style = Stroke(width = band, cap = StrokeCap.Round)
            )

            // Tick marks moving across curved band
            val clampedMins = 8f
            val degPerMinute = 2.6f
            val minM = floor(clampedMins - (halfSpanDeg / degPerMinute) - 1f).toInt()
            val maxM = ceil(clampedMins + (halfSpanDeg / degPerMinute) + 1f).toInt()
            for (m in minM..maxM) {
                val angle = pinAngleDeg + (m - clampedMins) * degPerMinute
                if (angle < trackStartDeg || angle > trackStartDeg + trackSweepDeg) continue
                if (abs(angle - pinAngleDeg) < 1.2f) continue

                val rad = Math.toRadians(angle.toDouble())
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val isMajor = ((m % 5) + 5) % 5 == 0
                val inFill = angle in fillStart..pinAngleDeg
                val len = if (isMajor) band * 0.48f else band * 0.28f
                val rIn = radius - len / 2f
                val rOut = radius + len / 2f

                val tickColor = when {
                    inFill && isMajor -> Color(0xDDFFFFFF)
                    inFill -> Color(0x6EFFFFFF)
                    isMajor -> Color(0xFFB0B0B8)
                    else -> Color(0xFF4A4A52)
                }
                drawLine(
                    color = tickColor,
                    start = Offset(cx + cosA * rIn, cy + sinA * rIn),
                    end = Offset(cx + cosA * rOut, cy + sinA * rOut),
                    strokeWidth = if (isMajor) 1.4.dp.toPx() else 0.9.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Fixed vertical glowing amber center pointer pin
            val pinTopY = (cy - radius) - band * 0.85f
            val triH = 5.dp.toPx()
            val triHalfW = 4.dp.toPx()
            val bandBottomY = (cy - radius) + band * 0.65f
            val pinTri = Path().apply {
                moveTo(cx - triHalfW, pinTopY)
                lineTo(cx + triHalfW, pinTopY)
                lineTo(cx, pinTopY + triH)
                close()
            }
            drawLine(
                color = BlockAmber,
                start = Offset(cx, pinTopY + triH * 0.6f),
                end = Offset(cx, bandBottomY),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawPath(pinTri, color = BlockAmber)
        }

        // Single circular dark matte Pause button
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MattePillBg)
                .border(1.dp, Color(0x2AFFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            PauseBarsGlyph(color = Color.White, barWidth = 3.2.dp, barHeight = 11.dp, gap = 3.dp)
        }
    }
}

@Composable
internal fun TimerPreview2x3() {
    TimerSplitPreviewContent(digitsSize = 26f, stopWidth = 72.dp, stopHeight = 26.dp, horizontalPad = 12.dp)
}

@Composable
internal fun TimerPreview2x4() {
    TimerSplitPreviewContent(digitsSize = 33f, stopWidth = 84.dp, stopHeight = 30.dp, horizontalPad = 14.dp)
}

@Composable
private fun TimerSplitPreviewContent(
    digitsSize: Float,
    stopWidth: Dp,
    stopHeight: Dp,
    horizontalPad: Dp
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPad, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(0.52f)
                .padding(start = 4.dp, end = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Timer",
                color = WidgetSubMuted,
                fontSize = if (digitsSize > 30f) 12.5.sp else 11.sp,
                fontFamily = AppTheme.fontFamily
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "16:15",
                color = Color.White,
                fontSize = digitsSize.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium,
                style = TnumStyle,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(stopWidth)
                    .height(stopHeight)
                    .clip(CircleShape)
                    .background(Color(0xFF222226))
                    .border(1.dp, Color(0x2AFFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Stop",
                    color = WidgetTitleWhite,
                    fontSize = 11.5.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Right: Rounded-square warm-amber tinted glass panel with glowing circular ring + black pause button
        Box(
            modifier = Modifier
                .weight(0.48f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            val panelShape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .clip(panelShape)
                    .background(Color(0xFF161412))
                    .background(Color(0x24F2A365))
                    .border(1.dp, Color(0x52F2A365), panelShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val s = size.minDimension
                    val ringR = s * 0.34f
                    val ringStroke = s * 0.105f
                    val ovalTL = Offset(center.x - ringR, center.y - ringR)
                    val ovalSz = Size(ringR * 2f, ringR * 2f)
                    val sweep = 360f * 0.75f

                    drawCircle(
                        color = WidgetTrackDark,
                        radius = ringR,
                        center = center,
                        style = Stroke(width = ringStroke)
                    )
                    // 2 soft concentric outer glow arcs
                    drawArc(
                        color = BlockAmber.copy(alpha = 0.18f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = ovalTL,
                        size = ovalSz,
                        style = Stroke(width = ringStroke * 1.9f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = BlockAmber.copy(alpha = 0.30f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = ovalTL,
                        size = ovalSz,
                        style = Stroke(width = ringStroke * 1.4f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFFF6BE88),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = ovalTL,
                        size = ovalSz,
                        style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                    )
                    // Pitch-black center circle button
                    drawCircle(
                        color = Color(0xFF0A0A0C),
                        radius = s * 0.22f,
                        center = center
                    )
                }
                PauseBarsGlyph(color = Color.White, barWidth = 3.2.dp, barHeight = 11.dp, gap = 3.dp)
            }
        }
    }
}

@Composable
private fun PauseBarsGlyph(color: Color, barWidth: Dp, barHeight: Dp, gap: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(barHeight)
                .clip(CircleShape)
                .background(color)
        )
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(barHeight)
                .clip(CircleShape)
                .background(color)
        )
    }
}
