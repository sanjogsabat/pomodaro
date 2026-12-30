package com.example.ui.components

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.annotation.FontRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R

/**
 * Exact ink-bounds metrics for a bundled TTF display font.
 * Eliminates invisible ascent/descent padding and ensures tabular zero-jitter cells
 * so clocks center accurately and scale cleanly to 90% in immersive mode on any screen.
 */
data class TtfClockMetrics(
    val typeface: Typeface?,
    val capHeightFactor: Float,
    val digitAdvanceFactor: Float,
    val colonAdvanceFactor: Float,
    val horizontalScaleX: Float,
    val gapFactor: Float
) {
    /**
     * Exact width / height ratio of a rendered string like "25" or "25:00"
     * using fixed tabular digit cells (zero jitter when digits change).
     */
    fun rowAspectRatio(text: String, colonExtraRatio: Float = 0f): Float {
        var total = 0f
        var count = 0
        for (ch in text) {
            if (count > 0) total += gapFactor
            total += when (ch) {
                ':' -> colonAdvanceFactor + colonExtraRatio * 2f
                ' ' -> gapFactor * 1.4f
                else -> digitAdvanceFactor
            }
            count++
        }
        return total.coerceAtLeast(0.4f)
    }
}

private val cachedMetricsMap = mutableMapOf<Int, TtfClockMetrics>()

fun getTtfClockMetrics(
    context: Context,
    @FontRes fontRes: Int,
    horizontalScaleX: Float = 1.0f,
    gapFactor: Float = 0.055f,
    colonWidthMultiplier: Float = 0.90f
): TtfClockMetrics {
    val cacheKey = fontRes * 31 + (horizontalScaleX * 100f).toInt()
    cachedMetricsMap[cacheKey]?.let { return it }

    val tf = try {
        ResourcesCompat.getFont(context, fontRes)
    } catch (_: Exception) {
        Typeface.DEFAULT_BOLD
    }

    val refSize = 200f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = tf
        textSize = refSize
        textScaleX = horizontalScaleX
    }

    // Measure true visible ink height using '0' and '8'
    val bounds = Rect()
    paint.getTextBounds("08", 0, 2, bounds)
    val inkH = bounds.height().toFloat().coerceAtLeast(refSize * 0.55f)
    val capHeightFactor = inkH / refSize

    // Tabular max width across 0..9 in units of inkH
    var maxDigitW = 0f
    for (c in '0'..'9') {
        val chBounds = Rect()
        paint.getTextBounds(c.toString(), 0, 1, chBounds)
        val visualW = maxOf(chBounds.width().toFloat(), paint.measureText(c.toString()) * 0.88f)
        if (visualW > maxDigitW) maxDigitW = visualW
    }

    val colonBounds = Rect()
    paint.getTextBounds(":", 0, 1, colonBounds)
    val colonW = (colonBounds.width().toFloat().coerceAtLeast(inkH * 0.12f)) * colonWidthMultiplier

    val metrics = TtfClockMetrics(
        typeface = tf,
        capHeightFactor = capHeightFactor,
        digitAdvanceFactor = maxDigitW / inkH,
        colonAdvanceFactor = colonW / inkH,
        horizontalScaleX = horizontalScaleX,
        gapFactor = gapFactor
    )
    cachedMetricsMap[cacheKey] = metrics
    return metrics
}

@Composable
fun rememberWoodwardMetrics(): TtfClockMetrics {
    val context = LocalContext.current
    return remember(context) {
        // 108 Woodward: condensed all-caps gothic with ~45% slimmer stroke weight
        getTtfClockMetrics(
            context = context,
            fontRes = R.font.bebas_neue,
            horizontalScaleX = 0.90f,
            gapFactor = 0.055f,
            colonWidthMultiplier = 0.92f
        )
    }
}

@Composable
fun rememberWideTechnoMetrics(): TtfClockMetrics {
    val context = LocalContext.current
    return remember(context) {
        // Extended geometric square-rounded futuristic numerals
        getTtfClockMetrics(
            context = context,
            fontRes = R.font.michroma,
            horizontalScaleX = 1.04f,
            gapFactor = 0.12f,
            colonWidthMultiplier = 0.85f
        )
    }
}

@Composable
fun rememberMinimalTtfMetrics(): TtfClockMetrics {
    val context = LocalContext.current
    return remember(context) {
        // Outfit W100: scaleX = 1 / 1.16 preserves the tall slender aesthetic with exact true ink bounds (zero clipping)
        getTtfClockMetrics(
            context = context,
            fontRes = R.font.outfit,
            horizontalScaleX = 1f / 1.16f,
            gapFactor = 0.06f,
            colonWidthMultiplier = 0.85f
        )
    }
}

/**
 * Renders a crisp, jitter-free tabular row of digits from a bundled TTF font,
 * sized precisely by visible ink height ([heightDp]) with zero vertical font padding.
 */
@Composable
fun TtfClockRow(
    text: String,
    textColor: Color,
    heightDp: Dp,
    metrics: TtfClockMetrics,
    modifier: Modifier = Modifier,
    colonExtraRatio: Float = 0f
) {
    val totalAspect = metrics.rowAspectRatio(text, colonExtraRatio)
    val widthDp = (heightDp.value * totalAspect).dp
    val paint = remember(metrics) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = metrics.typeface
            textAlign = Paint.Align.CENTER
            textScaleX = metrics.horizontalScaleX
        }
    }

    Canvas(
        modifier = modifier.size(width = widthDp, height = heightDp)
    ) {
        val h = size.height
        if (h <= 0f || size.width <= 0f) return@Canvas

        val textSizePx = h / metrics.capHeightFactor
        paint.textSize = textSizePx
        paint.color = textColor.toArgb()

        // Vertically center the visible numeral cap height strictly inside [0, h]
        val refBounds = Rect()
        paint.getTextBounds("0", 0, 1, refBounds)
        val baselineY = (h / 2f) - (refBounds.exactCenterY())

        val digitW = h * metrics.digitAdvanceFactor
        val colonW = h * metrics.colonAdvanceFactor
        val gapW = h * metrics.gapFactor
        val colonExtraPx = h * colonExtraRatio

        var curX = 0f
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            text.forEachIndexed { idx, ch ->
                if (idx > 0) curX += gapW
                when (ch) {
                    ':' -> {
                        curX += colonExtraPx
                        val cx = curX + colonW / 2f
                        // Vertically align colon strictly to midpoint of cap height
                        val cBounds = Rect()
                        paint.getTextBounds(":", 0, 1, cBounds)
                        val colonBaselineY = (h / 2f) - cBounds.exactCenterY()
                        native.drawText(":", cx, colonBaselineY, paint)
                        curX += colonW + colonExtraPx
                    }
                    ' ' -> {
                        curX += gapW * 1.4f
                    }
                    else -> {
                        val cx = curX + digitW / 2f
                        native.drawText(ch.toString(), cx, baselineY, paint)
                        curX += digitW
                    }
                }
            }
        }
    }
}
