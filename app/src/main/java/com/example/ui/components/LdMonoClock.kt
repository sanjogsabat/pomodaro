package com.example.ui.components

import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * LD_MONO Medium (Tabular Lining) vector numerals matching the reference specimen:
 * - Slim, tall tabular proportions (w = h * 0.56) with sleek uniform stroke (sw = h * 0.078)
 * - Smooth macro-rounded bowls paired with subtle micro-rounded corners/terminals
 * - Guaranteed open counters on 0, 4, 6, 8, 9 via EVEN_ODD fill without draw-time PathEffect
 */
@Composable
fun LdMonoDigit(
    digit: Char,
    textColor: Color,
    heightDp: Dp,
    modifier: Modifier = Modifier
) {
    val aspectRatio = if (digit == ':') 0.22f else 0.56f
    val widthDp = (heightDp.value * aspectRatio).dp

    val pathCache = remember { LdMonoPathCache() }
    val fillPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    Canvas(
        modifier = modifier.size(width = widthDp, height = heightDp)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        if (digit == ':') {
            drawLdMonoColon(w = w, h = h, color = textColor)
        } else if (digit in '0'..'9') {
            val glyphPath = pathCache.getOrBuild(digit, w, h)
            fillPaint.color = textColor.toArgb()
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawPath(glyphPath, fillPaint)
            }
        }
    }
}

@Composable
fun LdMonoRow(
    text: String,
    textColor: Color,
    heightDp: Dp,
    modifier: Modifier = Modifier,
    spacingDp: Dp = (heightDp.value * 0.095f).coerceIn(1.5f, 22f).dp,
    colonSpacing: Dp = 0.dp
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacingDp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (ch in text) {
            when (ch) {
                ' ' -> Spacer(modifier = Modifier.width(spacingDp * 1.5f))
                ':' -> {
                    if (colonSpacing > 0.dp) {
                        Spacer(modifier = Modifier.width(colonSpacing))
                    }
                    LdMonoDigit(
                        digit = ch,
                        textColor = textColor,
                        heightDp = heightDp
                    )
                    if (colonSpacing > 0.dp) {
                        Spacer(modifier = Modifier.width(colonSpacing))
                    }
                }
                else -> {
                    LdMonoDigit(
                        digit = ch,
                        textColor = textColor,
                        heightDp = heightDp
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawLdMonoColon(w: Float, h: Float, color: Color) {
    val sw = h * 0.078f
    val dotSize = sw * 1.25f
    val corner = dotSize * 0.20f
    val left = (w - dotSize) / 2f
    val topCenterY = h * 0.34f
    val botCenterY = h * 0.66f

    drawRoundRect(
        color = color,
        topLeft = Offset(left, topCenterY - dotSize / 2f),
        size = Size(dotSize, dotSize),
        cornerRadius = CornerRadius(corner, corner)
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(left, botCenterY - dotSize / 2f),
        size = Size(dotSize, dotSize),
        cornerRadius = CornerRadius(corner, corner)
    )
}

private class LdMonoPathCache {
    private var cachedDigit: Char = '\u0000'
    private var cachedW: Float = -1f
    private var cachedH: Float = -1f
    private var cachedPath: AndroidPath? = null

    fun getOrBuild(digit: Char, w: Float, h: Float): AndroidPath {
        val existing = cachedPath
        if (existing != null && cachedDigit == digit && cachedW == w && cachedH == h) {
            return existing
        }
        val built = buildLdMonoGlyphPath(digit, w, h)
        cachedDigit = digit
        cachedW = w
        cachedH = h
        cachedPath = built
        return built
    }
}

private fun strokeToFill(centerline: AndroidPath, sw: Float): AndroidPath {
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = sw
        strokeCap = Paint.Cap.BUTT
        strokeJoin = Paint.Join.MITER
        strokeMiter = 4f
    }
    val out = AndroidPath()
    strokePaint.getFillPath(centerline, out)
    return out
}

/**
 * Bakes subtle corner rounding onto a hole-free filled path so that draw-time Paint
 * never needs a CornerPathEffect over multi-contour EVEN_ODD paths.
 */
private fun bakeMicroRounding(simpleFillPath: AndroidPath, radius: Float): AndroidPath {
    if (radius <= 0.2f) return simpleFillPath
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        pathEffect = CornerPathEffect(radius)
    }
    val out = AndroidPath()
    paint.getFillPath(simpleFillPath, out)
    return out
}

private fun buildLdMonoGlyphPath(digit: Char, w: Float, h: Float): AndroidPath {
    val sw = h * 0.078f
    val half = sw / 2f
    val left = half
    val right = w - half
    val top = half
    val bot = h - half
    val cy = h / 2f
    val rBend = h * 0.115f
    val microRadius = (h * 0.016f).coerceAtLeast(0.5f)

    return when (digit) {
        '0' -> buildDigit0(w, h, sw, left, right, top, bot, rBend, microRadius)
        '1' -> bakeMicroRounding(buildDigit1(w, sw, left, right, top, bot), microRadius)
        '2' -> bakeMicroRounding(buildDigit2(w, h, sw, left, right, top, bot, rBend), microRadius)
        '3' -> bakeMicroRounding(buildDigit3(w, h, sw, left, right, top, bot, cy, rBend), microRadius)
        '4' -> buildDigit4(w, h, sw, microRadius)
        '5' -> bakeMicroRounding(buildDigit5(w, h, sw, left, right, top, bot, rBend), microRadius)
        '6' -> buildDigit6(w, h, sw, rBend, microRadius)
        '7' -> bakeMicroRounding(buildDigit7(w, h, sw, left, right, top), microRadius)
        '8' -> buildDigit8(w, h, sw, cy, rBend)
        '9' -> {
            val path6 = buildDigit6(w, h, sw, rBend, microRadius)
            val matrix = android.graphics.Matrix().apply {
                setRotate(180f, w / 2f, h / 2f)
            }
            AndroidPath(path6).apply {
                transform(matrix)
                fillType = AndroidPath.FillType.EVEN_ODD
            }
        }
        else -> AndroidPath()
    }
}

private fun buildDigit0(
    w: Float,
    h: Float,
    sw: Float,
    left: Float,
    right: Float,
    top: Float,
    bot: Float,
    rBend: Float,
    microRadius: Float
): AndroidPath {
    val half = sw / 2f
    val rOut = rBend + half
    val rIn = (rBend - half).coerceAtLeast(sw * 0.35f)

    val outer = AndroidPath().apply {
        addRoundRect(RectF(0f, 0f, w, h), rOut, rOut, AndroidPath.Direction.CW)
    }

    val innerRect = AndroidPath().apply {
        addRoundRect(RectF(sw, sw, w - sw, h - sw), rIn, rIn, AndroidPath.Direction.CW)
    }
    val slashCenter = AndroidPath().apply {
        moveTo(right, top)
        lineTo(left, bot)
    }
    val slashFill = strokeToFill(slashCenter, sw * 0.92f)
    // Subtract slash from inner rounded rect -> yields two disjoint triangular hole regions
    innerRect.op(slashFill, AndroidPath.Op.DIFFERENCE)
    val roundedHoles = bakeMicroRounding(innerRect, microRadius)

    return AndroidPath().apply {
        fillType = AndroidPath.FillType.EVEN_ODD
        addPath(outer)
        addPath(roundedHoles)
    }
}

private fun buildDigit1(
    w: Float,
    sw: Float,
    left: Float,
    right: Float,
    top: Float,
    bot: Float
): AndroidPath {
    val stemX = w * 0.53f
    val half = sw / 2f
    val flagStemCenter = AndroidPath().apply {
        moveTo(left + 0.02f * w, top)
        lineTo(stemX, top)
        lineTo(stemX, bot + half * 0.2f)
    }
    val flagStemFill = strokeToFill(flagStemCenter, sw)

    val baseCenter = AndroidPath().apply {
        moveTo(left + 0.01f * w, bot)
        lineTo(right - 0.01f * w, bot)
    }
    val baseFill = strokeToFill(baseCenter, sw)

    flagStemFill.op(baseFill, AndroidPath.Op.UNION)
    return flagStemFill
}

private fun buildDigit2(
    w: Float,
    h: Float,
    sw: Float,
    left: Float,
    right: Float,
    top: Float,
    bot: Float,
    rBend: Float
): AndroidPath {
    val turnTopY = h * 0.40f
    val turnBotY = h * 0.75f
    val t = 0.22f
    val diagStartX = right + t * (left - right)
    val diagStartY = turnTopY + t * (turnBotY - turnTopY)
    val diagEndX = right + (1f - t) * (left - right)
    val diagEndY = turnTopY + (1f - t) * (turnBotY - turnTopY)

    val center = AndroidPath().apply {
        moveTo(left + 0.03f * w, top)
        lineTo(right - rBend, top)
        quadTo(right, top, right, top + rBend)
        lineTo(right, turnTopY - 0.07f * h)
        quadTo(right, turnTopY, diagStartX, diagStartY)
        lineTo(diagEndX, diagEndY)
        quadTo(left, turnBotY, left, turnBotY + 0.07f * h)
        lineTo(left, bot)
        lineTo(w, bot)
    }
    return strokeToFill(center, sw)
}

private fun buildDigit3(
    w: Float,
    h: Float,
    sw: Float,
    left: Float,
    right: Float,
    top: Float,
    bot: Float,
    cy: Float,
    rBend: Float
): AndroidPath {
    val pinchX = right - 0.04f * w
    val outerCenter = AndroidPath().apply {
        moveTo(left + 0.05f * w, top)
        lineTo(right - rBend, top)
        quadTo(right, top, right, top + rBend)
        lineTo(right, cy - 0.11f * h)
        quadTo(right, cy - 0.03f * h, pinchX, cy)
        quadTo(right, cy + 0.03f * h, right, cy + 0.11f * h)
        lineTo(right, bot - rBend)
        quadTo(right, bot, right - rBend, bot)
        lineTo(left + rBend, bot)
        quadTo(left, bot, left, bot - rBend)
        lineTo(left, h - 0.16f * h)
    }
    val outerFill = strokeToFill(outerCenter, sw)

    val midCenter = AndroidPath().apply {
        moveTo(w * 0.34f, cy)
        lineTo(pinchX + sw * 0.25f, cy)
    }
    val midFill = strokeToFill(midCenter, sw)

    outerFill.op(midFill, AndroidPath.Op.UNION)
    return outerFill
}

private fun buildDigit4(
    w: Float,
    h: Float,
    sw: Float,
    microRadius: Float
): AndroidPath {
    val half = sw / 2f
    val stemX = w * 0.69f
    val stemLeft = stemX - half
    val stemRight = stemX + half
    val crossY = h * 0.64f
    val crossTop = crossY - half
    val crossBot = crossY + half
    val topLeftX = w * 0.53f

    val len = hypot(topLeftX.toDouble(), crossTop.toDouble()).toFloat()
    val hThick = sw * len / crossTop

    // Hole-free outer silhouette
    val outer4 = AndroidPath().apply {
        moveTo(topLeftX, 0f)
        lineTo(stemRight, 0f)
        lineTo(stemRight, crossTop)
        lineTo(w, crossTop)
        lineTo(w, crossBot)
        lineTo(stemRight, crossBot)
        lineTo(stemRight, h)
        lineTo(stemLeft, h)
        lineTo(stemLeft, crossBot)
        lineTo(0f, crossBot)
        lineTo(0f, crossTop)
        close()
    }
    val roundedOuter4 = bakeMicroRounding(outer4, microRadius)

    // Simple triangular hole
    val innerLeftX = hThick
    val innerTopY = (((topLeftX + hThick - stemLeft) / topLeftX) * crossTop).coerceAtLeast(sw * 0.9f)
    val hole4 = AndroidPath().apply {
        moveTo(stemLeft, innerTopY)
        lineTo(stemLeft, crossTop)
        lineTo(innerLeftX, crossTop)
        close()
    }
    val roundedHole4 = bakeMicroRounding(hole4, microRadius * 0.85f)

    return AndroidPath().apply {
        fillType = AndroidPath.FillType.EVEN_ODD
        addPath(roundedOuter4)
        addPath(roundedHole4)
    }
}

private fun buildDigit5(
    w: Float,
    h: Float,
    sw: Float,
    left: Float,
    right: Float,
    top: Float,
    bot: Float,
    rBend: Float
): AndroidPath {
    val startLeftX = left + 0.03f * w
    val bridgeY = h * 0.415f
    val center = AndroidPath().apply {
        moveTo(right - 0.04f * w, top)
        lineTo(startLeftX, top)
        lineTo(startLeftX, bridgeY)
        lineTo(right - rBend, bridgeY)
        quadTo(right, bridgeY, right, bridgeY + rBend)
        lineTo(right, bot - rBend)
        quadTo(right, bot, right - rBend, bot)
        lineTo(left + 0.02f * w, bot)
    }
    return strokeToFill(center, sw)
}

private fun buildDigit6(
    w: Float,
    h: Float,
    sw: Float,
    rBend: Float,
    microRadius: Float
): AndroidPath {
    val half = sw / 2f
    val rOut = rBend + half
    val rIn = (rBend - half).coerceAtLeast(sw * 0.35f)
    val midY = h * 0.45f
    val midTop = midY - half
    val midBot = midY + half
    val topRightEnd = w - 0.06f * w

    // Hole-free outer silhouette of 6
    val outer6 = AndroidPath().apply {
        moveTo(rOut, 0f)
        lineTo(topRightEnd, 0f)
        lineTo(topRightEnd, sw)
        lineTo(sw + rIn, sw)
        quadTo(sw, sw, sw, sw + rIn)
        lineTo(sw, midTop)
        lineTo(w - rOut, midTop)
        quadTo(w, midTop, w, midTop + rOut)
        lineTo(w, h - rOut)
        quadTo(w, h, w - rOut, h)
        lineTo(rOut, h)
        quadTo(0f, h, 0f, h - rOut)
        lineTo(0f, rOut)
        quadTo(0f, 0f, rOut, 0f)
        close()
    }
    val roundedOuter6 = bakeMicroRounding(outer6, microRadius)

    // Lower bowl cutout
    val hole6 = AndroidPath().apply {
        addRoundRect(RectF(sw, midBot, w - sw, h - sw), rIn, rIn, AndroidPath.Direction.CW)
    }

    return AndroidPath().apply {
        fillType = AndroidPath.FillType.EVEN_ODD
        addPath(roundedOuter6)
        addPath(hole6)
    }
}

private fun buildDigit7(
    w: Float,
    h: Float,
    sw: Float,
    left: Float,
    right: Float,
    top: Float
): AndroidPath {
    val shoulderY = h * 0.145f
    val footX = w * 0.22f
    val ankleY = h * 0.77f
    val t = 0.12f
    val diagStartX = right + t * (footX - right)
    val diagStartY = shoulderY + t * (ankleY - shoulderY)
    val diagEndX = right + (1f - t) * (footX - right)
    val diagEndY = shoulderY + (1f - t) * (ankleY - shoulderY)

    val center = AndroidPath().apply {
        moveTo(0f, top)
        lineTo(right, top)
        lineTo(right, shoulderY - 0.04f * h)
        quadTo(right, shoulderY, diagStartX, diagStartY)
        lineTo(diagEndX, diagEndY)
        quadTo(footX, ankleY, footX, ankleY + 0.05f * h)
        lineTo(footX, h + sw * 0.2f)
    }
    val fill = strokeToFill(center, sw)
    val clip = AndroidPath().apply {
        addRect(0f, 0f, w, h, AndroidPath.Direction.CW)
    }
    fill.op(clip, AndroidPath.Op.INTERSECT)
    return fill
}

private fun buildDigit8(
    w: Float,
    h: Float,
    sw: Float,
    cy: Float,
    rBend: Float
): AndroidPath {
    val half = sw / 2f
    val rOut = rBend + half
    val rOutTop = rBend * 0.90f + half
    val rIn = (rBend - half).coerceAtLeast(sw * 0.35f)
    val rInTop = (rBend * 0.90f - half).coerceAtLeast(sw * 0.30f)
    val topInset = w * 0.03f
    val midTop = cy - half
    val midBot = cy + half
    val pinchOffset = sw * 0.22f

    // Hole-free outer silhouette of 8
    val outer8 = AndroidPath().apply {
        moveTo(topInset + rOutTop, 0f)
        lineTo(w - topInset - rOutTop, 0f)
        quadTo(w - topInset, 0f, w - topInset, rOutTop)
        lineTo(w - topInset, cy - 0.11f * h)
        quadTo(w - topInset, cy - 0.03f * h, w - pinchOffset, cy)
        quadTo(w, cy + 0.03f * h, w, cy + 0.11f * h)
        lineTo(w, h - rOut)
        quadTo(w, h, w - rOut, h)
        lineTo(rOut, h)
        quadTo(0f, h, 0f, h - rOut)
        lineTo(0f, cy + 0.11f * h)
        quadTo(0f, cy + 0.03f * h, pinchOffset, cy)
        quadTo(topInset, cy - 0.03f * h, topInset, cy - 0.11f * h)
        lineTo(topInset, rOutTop)
        quadTo(topInset, 0f, topInset + rOutTop, 0f)
        close()
    }

    val topHole8 = AndroidPath().apply {
        addRoundRect(
            RectF(topInset + sw, sw, w - topInset - sw, midTop),
            rInTop,
            rInTop,
            AndroidPath.Direction.CW
        )
    }
    val botHole8 = AndroidPath().apply {
        addRoundRect(
            RectF(sw, midBot, w - sw, h - sw),
            rIn,
            rIn,
            AndroidPath.Direction.CW
        )
    }

    return AndroidPath().apply {
        fillType = AndroidPath.FillType.EVEN_ODD
        addPath(outer8)
        addPath(topHole8)
        addPath(botHole8)
    }
}
