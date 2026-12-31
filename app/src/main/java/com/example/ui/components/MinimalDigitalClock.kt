package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ClockTheme
import com.example.ui.theme.AppTheme

// Intrinsic bounding-box ratios for each vector/image clock face
private const val SEVEN_SEG_W_RATIO = 0.52f
private const val SEVEN_SEG_SLANT = 0.115f
private const val SEVEN_SEG_GAP = SEVEN_SEG_W_RATIO * 0.22f
private const val SEVEN_SEG_COLON_W = SEVEN_SEG_W_RATIO * 0.36f
private const val SEVEN_SEG_COLON_GAP = SEVEN_SEG_GAP * 1.25f
private const val SEVEN_SEG_ROW_GAP = 0.12f

private const val LD_MONO_W_RATIO = 0.56f
private const val LD_MONO_COLON_W = 0.22f
private const val LD_MONO_GAP = 0.095f
private const val LD_MONO_ROW_GAP = 0.15f

private const val EDITORIAL_MAX_W_RATIO = (122f * 0.82f) / 352f
private const val EDITORIAL_COLON_W = (40f * 0.82f) / 352f
private const val EDITORIAL_GAP = 0.055f
private const val EDITORIAL_ROW_GAP = 0.12f

private const val WOODWARD_ROW_GAP = 0.10f
private const val WIDE_TECHNO_ROW_GAP = 0.56f
private const val WIDE_TECHNO_LANDSCAPE_SCALE_X = 0.90f
private const val WIDE_TECHNO_LANDSCAPE_SCALE_Y = 1.44f
private const val MINIMAL_ROW_GAP = 0.16f

/**
 * Exact outer width/height aspect ratio of the rendered clock for the given theme & orientation.
 * Used by MainClockScreen to smoothly compute exact remaining-space centering and 90% immersive scaling.
 */
@Composable
fun rememberClockContentAspectRatio(
    clockTheme: ClockTheme,
    isLandscape: Boolean
): Float {
    val woodwardMetrics = rememberWoodwardMetrics()
    val technoMetrics = rememberWideTechnoMetrics()
    val minimalMetrics = rememberMinimalTtfMetrics()

    return remember(clockTheme, isLandscape, woodwardMetrics, technoMetrics, minimalMetrics) {
        when (clockTheme) {
            ClockTheme.RETRO_SPLIT_FLAP -> retroSplitFlapAspectRatio(isLandscape)
            ClockTheme.SEVEN_SEGMENT -> {
                if (isLandscape) {
                    4f * SEVEN_SEG_W_RATIO + 2f * SEVEN_SEG_GAP + SEVEN_SEG_COLON_W + 2f * SEVEN_SEG_COLON_GAP + SEVEN_SEG_SLANT
                } else {
                    val rowW = 2f * SEVEN_SEG_W_RATIO + SEVEN_SEG_GAP + SEVEN_SEG_SLANT
                    rowW / (2f + SEVEN_SEG_ROW_GAP)
                }
            }
            ClockTheme.LD_MONO -> {
                if (isLandscape) {
                    4f * LD_MONO_W_RATIO + LD_MONO_COLON_W + 4f * LD_MONO_GAP
                } else {
                    val rowW = 2f * LD_MONO_W_RATIO + LD_MONO_GAP
                    rowW / (2f + LD_MONO_ROW_GAP)
                }
            }
            ClockTheme.CONDENSED_TALL -> {
                if (isLandscape) {
                    4f * EDITORIAL_MAX_W_RATIO + EDITORIAL_COLON_W + 4f * EDITORIAL_GAP
                } else {
                    val rowW = 2f * EDITORIAL_MAX_W_RATIO + EDITORIAL_GAP
                    rowW / (2f + EDITORIAL_ROW_GAP)
                }
            }
            ClockTheme.WOODWARD_GOTHIC -> {
                if (isLandscape) {
                    woodwardMetrics.rowAspectRatio("88:88")
                } else {
                    woodwardMetrics.rowAspectRatio("88") / (2f + WOODWARD_ROW_GAP)
                }
            }
            ClockTheme.WIDE_TECHNO -> {
                if (isLandscape) {
                    technoMetrics.rowAspectRatio("88:88") * (WIDE_TECHNO_LANDSCAPE_SCALE_X / WIDE_TECHNO_LANDSCAPE_SCALE_Y)
                } else {
                    technoMetrics.rowAspectRatio("88") / (2f + WIDE_TECHNO_ROW_GAP)
                }
            }
            ClockTheme.MINIMAL -> {
                if (isLandscape) {
                    minimalMetrics.rowAspectRatio("88:88")
                } else {
                    minimalMetrics.rowAspectRatio("88") / (2f + MINIMAL_ROW_GAP)
                }
            }
        }
    }
}

@Composable
fun MinimalDigitalClock(
    remainingSeconds: Int,
    isLandscape: Boolean,
    isDimmed: Boolean,
    powerSaveEnabled: Boolean,
    modifier: Modifier = Modifier,
    clockTheme: ClockTheme = ClockTheme.MINIMAL
) {
    // If power save is on and dimmed, update only on even seconds to achieve 0.5Hz
    val displaySeconds = if (isDimmed && powerSaveEnabled) {
        remainingSeconds - (remainingSeconds % 2)
    } else {
        remainingSeconds
    }

    val minutes = displaySeconds / 60
    val seconds = displaySeconds % 60
    val minStr = String.format("%02d", minutes)
    val secStr = String.format("%02d", seconds)

    val textColor by animateColorAsState(
        targetValue = if (isDimmed) AppTheme.clockDigitDimmed else AppTheme.clockDigit,
        animationSpec = tween(durationMillis = 600),
        label = "minimal_clock_color"
    )

    val woodwardMetrics = rememberWoodwardMetrics()
    val technoMetrics = rememberWideTechnoMetrics()
    val minimalMetrics = rememberMinimalTtfMetrics()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (isLandscape) "minimal_clock_landscape" else "minimal_clock_portrait"),
        contentAlignment = Alignment.Center
    ) {
        val availW = maxWidth.value
        val availH = maxHeight.value

        if (isLandscape) {
            when (clockTheme) {
                ClockTheme.SEVEN_SEGMENT -> {
                    val aspect = 4f * SEVEN_SEG_W_RATIO + 2f * SEVEN_SEG_GAP + SEVEN_SEG_COLON_W + 2f * SEVEN_SEG_COLON_GAP + SEVEN_SEG_SLANT
                    val digitH = minOf(availH, availW / aspect).coerceAtLeast(24f)
                    SevenSegmentRow(
                        digits = "$minStr:$secStr",
                        heightDp = digitH,
                        textColor = textColor,
                        showColon = true
                    )
                }
                ClockTheme.CONDENSED_TALL -> {
                    val aspect = 4f * EDITORIAL_MAX_W_RATIO + EDITORIAL_COLON_W + 4f * EDITORIAL_GAP
                    val digitH = minOf(availH, availW / aspect).coerceAtLeast(24f)
                    EditorialDidoneRow(
                        text = "$minStr:$secStr",
                        textColor = textColor,
                        heightDp = digitH.dp,
                        spacingDp = (digitH * EDITORIAL_GAP).dp,
                        isThin = true,
                        modifier = Modifier.graphicsLayer {
                            scaleX = 1.10f
                            scaleY = 0.90f
                        }
                    )
                }
                ClockTheme.LD_MONO -> {
                    val aspect = 4f * LD_MONO_W_RATIO + LD_MONO_COLON_W + 4f * LD_MONO_GAP
                    val digitH = minOf(availH, availW / aspect).coerceAtLeast(24f)
                    LdMonoRow(
                        text = "$minStr:$secStr",
                        textColor = textColor,
                        heightDp = digitH.dp,
                        spacingDp = (digitH * LD_MONO_GAP).dp
                    )
                }
                ClockTheme.WOODWARD_GOTHIC -> {
                    val aspect = woodwardMetrics.rowAspectRatio("88:88")
                    val digitH = minOf(availH, availW / aspect).coerceAtLeast(24f)
                    TtfClockRow(
                        text = "$minStr:$secStr",
                        textColor = textColor,
                        heightDp = digitH.dp,
                        metrics = woodwardMetrics
                    )
                }
                ClockTheme.WIDE_TECHNO -> {
                    val rawAspect = technoMetrics.rowAspectRatio("88:88")
                    val visualAspect = rawAspect * (WIDE_TECHNO_LANDSCAPE_SCALE_X / WIDE_TECHNO_LANDSCAPE_SCALE_Y)
                    val visualH = minOf(availH, availW / visualAspect).coerceAtLeast(24f)
                    val digitH = (visualH / WIDE_TECHNO_LANDSCAPE_SCALE_Y).coerceAtLeast(16f)
                    TtfClockRow(
                        text = "$minStr:$secStr",
                        textColor = textColor,
                        heightDp = digitH.dp,
                        metrics = technoMetrics,
                        modifier = Modifier
                            .wrapContentSize(unbounded = true)
                            .graphicsLayer {
                                scaleX = WIDE_TECHNO_LANDSCAPE_SCALE_X
                                scaleY = WIDE_TECHNO_LANDSCAPE_SCALE_Y
                            }
                    )
                }
                else -> {
                    // MINIMAL (Outfit W100 with exact ink bounds — zero clipping)
                    val aspect = minimalMetrics.rowAspectRatio("88:88")
                    val digitH = minOf(availH, availW / aspect).coerceAtLeast(24f)
                    TtfClockRow(
                        text = "$minStr:$secStr",
                        textColor = textColor,
                        heightDp = digitH.dp,
                        metrics = minimalMetrics
                    )
                }
            }
        } else {
            // Portrait stacked 2x2: MM on top row, SS on bottom row
            when (clockTheme) {
                ClockTheme.SEVEN_SEGMENT -> {
                    val rowW = 2f * SEVEN_SEG_W_RATIO + SEVEN_SEG_GAP + SEVEN_SEG_SLANT
                    val digitH = minOf(availH / (2f + SEVEN_SEG_ROW_GAP), availW / rowW).coerceAtLeast(24f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((digitH * SEVEN_SEG_ROW_GAP).dp)
                    ) {
                        SevenSegmentRow(digits = minStr, heightDp = digitH, textColor = textColor, showColon = false)
                        SevenSegmentRow(digits = secStr, heightDp = digitH, textColor = textColor, showColon = false)
                    }
                }
                ClockTheme.CONDENSED_TALL -> {
                    val rowW = 2f * EDITORIAL_MAX_W_RATIO + EDITORIAL_GAP
                    val digitH = minOf(availH / (2f + EDITORIAL_ROW_GAP), availW / rowW).coerceAtLeast(24f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((digitH * EDITORIAL_ROW_GAP).dp)
                    ) {
                        EditorialDidoneRow(
                            text = minStr,
                            textColor = textColor,
                            heightDp = digitH.dp,
                            spacingDp = (digitH * EDITORIAL_GAP).dp,
                            isThin = true,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 1.10f
                                scaleY = 0.90f
                            }
                        )
                        EditorialDidoneRow(
                            text = secStr,
                            textColor = textColor,
                            heightDp = digitH.dp,
                            spacingDp = (digitH * EDITORIAL_GAP).dp,
                            isThin = true,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 1.10f
                                scaleY = 0.90f
                            }
                        )
                    }
                }
                ClockTheme.LD_MONO -> {
                    val rowW = 2f * LD_MONO_W_RATIO + LD_MONO_GAP
                    val digitH = minOf(availH / (2f + LD_MONO_ROW_GAP), availW / rowW).coerceAtLeast(24f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((digitH * LD_MONO_ROW_GAP).dp)
                    ) {
                        LdMonoRow(text = minStr, textColor = textColor, heightDp = digitH.dp, spacingDp = (digitH * LD_MONO_GAP).dp)
                        LdMonoRow(text = secStr, textColor = textColor, heightDp = digitH.dp, spacingDp = (digitH * LD_MONO_GAP).dp)
                    }
                }
                ClockTheme.WOODWARD_GOTHIC -> {
                    val rowW = woodwardMetrics.rowAspectRatio("88")
                    val digitH = minOf(availH / (2f + WOODWARD_ROW_GAP), availW / rowW).coerceAtLeast(24f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((digitH * WOODWARD_ROW_GAP).dp)
                    ) {
                        TtfClockRow(text = minStr, textColor = textColor, heightDp = digitH.dp, metrics = woodwardMetrics)
                        TtfClockRow(text = secStr, textColor = textColor, heightDp = digitH.dp, metrics = woodwardMetrics)
                    }
                }
                ClockTheme.WIDE_TECHNO -> {
                    val rowW = technoMetrics.rowAspectRatio("88")
                    val digitH = minOf(availH / (2f + WIDE_TECHNO_ROW_GAP), availW / rowW).coerceAtLeast(24f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((digitH * WIDE_TECHNO_ROW_GAP).dp)
                    ) {
                        TtfClockRow(
                            text = minStr,
                            textColor = textColor,
                            heightDp = digitH.dp,
                            metrics = technoMetrics,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 0.90f
                                scaleY = 1.44f
                            }
                        )
                        TtfClockRow(
                            text = secStr,
                            textColor = textColor,
                            heightDp = digitH.dp,
                            metrics = technoMetrics,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 0.90f
                                scaleY = 1.44f
                            }
                        )
                    }
                }
                else -> {
                    // MINIMAL (Outfit W100 with exact ink bounds — zero clipping)
                    val rowW = minimalMetrics.rowAspectRatio("88")
                    val digitH = minOf(availH / (2f + MINIMAL_ROW_GAP), availW / rowW).coerceAtLeast(24f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((digitH * MINIMAL_ROW_GAP).dp)
                    ) {
                        TtfClockRow(text = minStr, textColor = textColor, heightDp = digitH.dp, metrics = minimalMetrics)
                        TtfClockRow(text = secStr, textColor = textColor, heightDp = digitH.dp, metrics = minimalMetrics)
                    }
                }
            }
        }
    }
}

/**
 * Modern slanted 7-segment digital LED clock face matching the classic quartz calculator
 * and Digital LED display specimen. Unlit segments are drawn as dark LCD ghost segments.
 */
@Composable
fun SevenSegmentRow(
    digits: String,
    heightDp: Float,
    textColor: Color,
    showColon: Boolean = false,
    modifier: Modifier = Modifier
) {
    val h = heightDp
    val w = h * SEVEN_SEG_W_RATIO
    val slantRatio = SEVEN_SEG_SLANT
    val slantExtra = h * slantRatio
    val spacing = w * 0.22f
    val colonW = if (showColon) w * 0.36f else 0f
    val colonSpacing = if (showColon) spacing * 1.25f else 0f

    val totalWidth = if (showColon) {
        4 * w + 2 * spacing + colonW + 2 * colonSpacing + slantExtra
    } else {
        2 * w + spacing + slantExtra
    }

    Canvas(
        modifier = modifier.size(width = totalWidth.dp, height = h.dp)
    ) {
        val pxH = size.height
        val pxW = pxH * SEVEN_SEG_W_RATIO
        val pxSpacing = pxW * 0.22f
        val pxColonW = if (showColon) pxW * 0.36f else 0f
        val pxColonSpacing = if (showColon) pxSpacing * 1.25f else 0f
        val ghostColor = textColor.copy(alpha = 0.085f)

        fun pt(x: Float, y: Float): Offset {
            val sx = x + (pxH - y) * slantRatio
            return Offset(sx, y)
        }

        var curX = 0f
        for (char in digits) {
            when (char) {
                ':' -> {
                    val colonCenterX = curX + pxColonSpacing + pxColonW / 2f
                    val dotSize = pxW * 0.20f
                    val hw = dotSize / 2f

                    val topDotY = pxH * 0.35f
                    val topDotPath = Path().apply {
                        val p1 = pt(colonCenterX - hw, topDotY - hw)
                        val p2 = pt(colonCenterX + hw, topDotY - hw)
                        val p3 = pt(colonCenterX + hw, topDotY + hw)
                        val p4 = pt(colonCenterX - hw, topDotY + hw)
                        moveTo(p1.x, p1.y)
                        lineTo(p2.x, p2.y)
                        lineTo(p3.x, p3.y)
                        lineTo(p4.x, p4.y)
                        close()
                    }
                    drawPath(topDotPath, color = textColor)

                    val botDotY = pxH * 0.65f
                    val botDotPath = Path().apply {
                        val p1 = pt(colonCenterX - hw, botDotY - hw)
                        val p2 = pt(colonCenterX + hw, botDotY - hw)
                        val p3 = pt(colonCenterX + hw, botDotY + hw)
                        val p4 = pt(colonCenterX - hw, botDotY + hw)
                        moveTo(p1.x, p1.y)
                        lineTo(p2.x, p2.y)
                        lineTo(p3.x, p3.y)
                        lineTo(p4.x, p4.y)
                        close()
                    }
                    drawPath(botDotPath, color = textColor)

                    curX += pxColonW + pxColonSpacing * 2f
                }
                in '0'..'9' -> {
                    drawSevenSegmentDigit(
                        x0 = curX,
                        y0 = 0f,
                        w = pxW,
                        h = pxH,
                        slantRatio = slantRatio,
                        char = char,
                        activeColor = textColor,
                        ghostColor = ghostColor
                    )
                    curX += pxW + pxSpacing
                }
            }
        }
    }
}

fun DrawScope.drawSevenSegmentDigit(
    x0: Float,
    y0: Float,
    w: Float,
    h: Float,
    slantRatio: Float = SEVEN_SEG_SLANT,
    char: Char,
    activeColor: Color,
    ghostColor: Color
) {
    val activeSegments = when (char) {
        '0' -> booleanArrayOf(true, true, true, true, true, true, false)
        '1' -> booleanArrayOf(false, true, true, false, false, false, false)
        '2' -> booleanArrayOf(true, true, false, true, true, false, true)
        '3' -> booleanArrayOf(true, true, true, true, false, false, true)
        '4' -> booleanArrayOf(false, true, true, false, false, true, true)
        '5' -> booleanArrayOf(true, false, true, true, false, true, true)
        '6' -> booleanArrayOf(true, false, true, true, true, true, true)
        '7' -> booleanArrayOf(true, true, true, false, false, false, false)
        '8' -> booleanArrayOf(true, true, true, true, true, true, true)
        '9' -> booleanArrayOf(true, true, true, true, false, true, true)
        else -> booleanArrayOf(false, false, false, false, false, false, false)
    }

    val t = minOf(w * 0.21f, h * 0.115f)
    val g = t * 0.14f
    val chamfer = t * 0.26f
    val midY = y0 + h / 2f

    fun pt(x: Float, y: Float): Offset {
        val sx = x + (y0 + h - y) * slantRatio
        return Offset(sx, y)
    }

    fun drawSegment(isActive: Boolean, points: List<Offset>) {
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
            close()
        }
        drawPath(path, color = if (isActive) activeColor else ghostColor)
    }

    drawSegment(
        activeSegments[0],
        listOf(pt(x0 + chamfer, y0), pt(x0 + w - chamfer, y0), pt(x0 + w - t - g, y0 + t), pt(x0 + t + g, y0 + t))
    )
    drawSegment(
        activeSegments[1],
        listOf(pt(x0 + w - chamfer, y0), pt(x0 + w, y0 + chamfer), pt(x0 + w, midY - g), pt(x0 + w - t, midY - t * 0.48f - g), pt(x0 + w - t, y0 + t + g))
    )
    drawSegment(
        activeSegments[2],
        listOf(pt(x0 + w - t, midY + t * 0.48f + g), pt(x0 + w, midY + g), pt(x0 + w, y0 + h - chamfer), pt(x0 + w - chamfer, y0 + h), pt(x0 + w - t, y0 + h - t - g))
    )
    drawSegment(
        activeSegments[3],
        listOf(pt(x0 + t + g, y0 + h - t), pt(x0 + w - t - g, y0 + h - t), pt(x0 + w - chamfer, y0 + h), pt(x0 + chamfer, y0 + h))
    )
    drawSegment(
        activeSegments[4],
        listOf(pt(x0, midY + g), pt(x0 + t, midY + t * 0.48f + g), pt(x0 + t, y0 + h - t - g), pt(x0 + chamfer, y0 + h), pt(x0, y0 + h - chamfer))
    )
    drawSegment(
        activeSegments[5],
        listOf(pt(x0, y0 + chamfer), pt(x0 + chamfer, y0), pt(x0 + t, y0 + t + g), pt(x0 + t, midY - t * 0.48f - g), pt(x0, midY - g))
    )
    drawSegment(
        activeSegments[6],
        listOf(pt(x0 + g * 1.2f, midY), pt(x0 + t + g, midY - t * 0.46f), pt(x0 + w - t - g, midY - t * 0.46f), pt(x0 + w - g * 1.2f, midY), pt(x0 + w - t - g, midY + t * 0.46f), pt(x0 + t + g, midY + t * 0.46f))
    )
}
