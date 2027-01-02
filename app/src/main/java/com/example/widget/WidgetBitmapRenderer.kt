package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.data.GoalDateUtils
import com.example.data.GoalLogEntity
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Binder-safe high-DPI Canvas bitmap renderers for all 4 Home Screen Widgets.
 * Strict caps:
 * - App & vector icons: <= 96x96 px (ARGB_8888)
 * - Toggle pills: <= 140x70 px (ARGB_8888)
 * - Progress bars: <= 560x12 px (ARGB_8888)
 * - Edge-to-edge heatmaps: <= 900x360 px (ARGB_8888)
 */
object WidgetBitmapRenderer {

    private const val MAX_ICON_PX = 96
    private const val MAX_PILL_WIDTH_PX = 140
    private const val MAX_PILL_HEIGHT_PX = 70
    private const val MAX_BAR_WIDTH_PX = 560
    private const val MAX_BAR_HEIGHT_PX = 12
    private const val MAX_BITMAP_WIDTH_PX = 900
    private const val MAX_BITMAP_HEIGHT_PX = 360

    private val TRACK_COLOR = Color.argb(0x22, 255, 255, 255) // #22FFFFFF

    enum class TogglePillState {
        ON,
        OFF,
        LOCKED
    }

    private fun dpToPx(context: Context, dp: Float): Float {
        return dp * context.resources.displayMetrics.density
    }

    private fun scaledBitmapSize(
        context: Context,
        widthDp: Float,
        heightDp: Float,
        maxPixels: Int,
        maxWidthPx: Int = MAX_BITMAP_WIDTH_PX,
        maxHeightPx: Int = MAX_BITMAP_HEIGHT_PX,
        minWidthPx: Int = 96,
        minHeightPx: Int = 10
    ): Pair<Int, Int> {
        val safeW = widthDp.coerceAtLeast(16f)
        val safeH = heightDp.coerceAtLeast(3.5f)
        var w = dpToPx(context, safeW)
        var h = dpToPx(context, safeH)

        if (w > maxWidthPx) {
            val scale = maxWidthPx / w
            w *= scale
            h *= scale
        }
        if (h > maxHeightPx) {
            val scale = maxHeightPx / h
            w *= scale
            h *= scale
        }
        val pixels = w * h
        if (pixels > maxPixels) {
            val scale = sqrt(maxPixels / pixels)
            w *= scale
            h *= scale
        }

        return w.roundToInt().coerceIn(minWidthPx, maxWidthPx) to
            h.roundToInt().coerceIn(minHeightPx, maxHeightPx)
    }

    /**
     * Renders a crisp flat monochrome ON/OFF/LOCK toggle pill as a lightweight Bitmap (<= 140x70 px)
     * so RemoteViews never needs complex XML layers, tint calls, or Switch widgets.
     */
    fun renderTogglePillBitmap(
        context: Context,
        state: TogglePillState,
        widthDp: Float = 52f,
        heightDp: Float = 26f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(36f)
        val safeH = heightDp.coerceAtLeast(18f)
        val density = context.resources.displayMetrics.density
        var wPx = safeW * density
        var hPx = safeH * density
        if (wPx > MAX_PILL_WIDTH_PX) {
            val s = MAX_PILL_WIDTH_PX / wPx
            wPx *= s
            hPx *= s
        }
        if (hPx > MAX_PILL_HEIGHT_PX) {
            val s = MAX_PILL_HEIGHT_PX / hPx
            wPx *= s
            hPx *= s
        }
        val w = wPx.roundToInt().coerceIn(72, MAX_PILL_WIDTH_PX)
        val h = hPx.roundToInt().coerceIn(36, MAX_PILL_HEIGHT_PX)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val scale = h.toFloat() / safeH
        val strokeW = (1f * scale).coerceAtLeast(1.2f)
        val halfStroke = strokeW / 2f
        val pillRect = RectF(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
        val cornerR = h / 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = when (state) {
                TogglePillState.ON -> Color.WHITE
                TogglePillState.OFF -> Color.parseColor("#1E1E22")
                TogglePillState.LOCKED -> Color.parseColor("#26E5534B")
            }
        }
        canvas.drawRoundRect(pillRect, cornerR, cornerR, bgPaint)

        if (state != TogglePillState.ON) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = if (state == TogglePillState.OFF) {
                    Color.parseColor("#26FFFFFF")
                } else {
                    Color.parseColor("#59E5534B")
                }
            }
            canvas.drawRoundRect(pillRect, cornerR, cornerR, borderPaint)
        }

        val dotRadius = (h * 0.28f).coerceAtLeast(5f)
        val dotPad = (h - dotRadius * 2f) / 2f
        val dotCx = when (state) {
            TogglePillState.ON -> w - dotPad - dotRadius
            TogglePillState.OFF, TogglePillState.LOCKED -> dotPad + dotRadius
        }
        val dotCy = h / 2f

        val dotColor = when (state) {
            TogglePillState.ON -> Color.parseColor("#0A0A0C")
            TogglePillState.OFF -> Color.parseColor("#8A8A92")
            TogglePillState.LOCKED -> Color.parseColor("#E5534B")
        }
        canvas.drawCircle(
            dotCx,
            dotCy,
            dotRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
        )

        val label = when (state) {
            TogglePillState.ON -> "ON"
            TogglePillState.OFF -> "OFF"
            TogglePillState.LOCKED -> "LOCK"
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColor
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = (if (state == TogglePillState.LOCKED) h * 0.30f else h * 0.36f).coerceIn(10f, 26f)
            textAlign = Paint.Align.CENTER
        }
        val availTextStart = when (state) {
            TogglePillState.ON -> dotPad * 0.7f
            TogglePillState.OFF, TogglePillState.LOCKED -> dotCx + dotRadius + (h * 0.06f)
        }
        val availTextEnd = when (state) {
            TogglePillState.ON -> dotCx - dotRadius - (h * 0.06f)
            TogglePillState.OFF, TogglePillState.LOCKED -> w - dotPad * 0.7f
        }
        val textCx = (availTextStart + availTextEnd) / 2f
        val fm = labelPaint.fontMetrics
        val textBaseline = h / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, textCx, textBaseline, labelPaint)

        return bitmap
    }

    /**
     * Renders a vector drawable tinted in pure Canvas (<= 96x96 px) so RemoteViews never needs
     * setInt(..., "setColorFilter", ...) or android:tint / app:tint.
     */
    fun renderTintedVectorIconBitmap(
        context: Context,
        drawableResId: Int,
        tintColorInt: Int,
        sizePx: Int = 48
    ): Bitmap? {
        val safePx = sizePx.coerceIn(24, MAX_ICON_PX)
        return try {
            val drawable = ContextCompat.getDrawable(context, drawableResId)?.mutate() ?: return null
            val bitmap = Bitmap.createBitmap(safePx, safePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, safePx, safePx)
            drawable.colorFilter = PorterDuffColorFilter(tintColorInt, PorterDuff.Mode.SRC_IN)
            drawable.draw(canvas)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Renders an edge-to-edge 7-row Goal contribution heatmap strictly matching auto-met semantics:
     * - Automatically computes the exact number of week columns that fills 100% of [innerWidthDp]
     *   flush from the left margin to the right margin with ZERO empty side bands.
     * - Days after [todayEpochDay] are hidden (transparent).
     * - Days before [createdEpochDay] are muted dark (#16FFFFFF).
     * - Unmarked active days up to [todayEpochDay] are solid [goalColorInt] (today unmarked is subtle).
     * - MISSED days are dark (#1EFFFFFF) with a crisp [goalColorInt] X.
     * - Today has a crisp 1.5dp white rounded outline.
     */
    fun renderGoalHeatmapEdgeToEdge(
        context: Context,
        goalColorInt: Int,
        logsByDay: Map<Long, String>,
        createdEpochDay: Long,
        todayEpochDay: Long,
        innerWidthDp: Float,
        innerHeightDp: Float,
        gapDp: Float = 2.6f,
        showMonthDividers: Boolean = false,
        showMonthLabels: Boolean = false,
        minWeeks: Int = 8,
        maxWeeks: Int = 22,
        maxPixelsBudget: Int = 36_000
    ): Bitmap {
        val safeW = innerWidthDp.coerceAtLeast(60f)
        val safeH = innerHeightDp.coerceAtLeast(40f)
        // Generate bitmap at the EXACT aspect ratio of the inner ImageView container
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = maxPixelsBudget,
            maxWidthPx = MAX_BITMAP_WIDTH_PX,
            maxHeightPx = MAX_BITMAP_HEIGHT_PX,
            minWidthPx = 120,
            minHeightPx = 64
        )
        val pxPerDpX = w.toFloat() / safeW
        val pxPerDpY = h.toFloat() / safeH
        val effectiveScale = min(pxPerDpX, pxPerDpY)

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueGoal = goalColorInt or 0xFF000000.toInt()

        val labelBandPx = if (showMonthLabels) (14f * effectiveScale).coerceIn(12f, 26f) else 0f
        val availGridW = w.toFloat()
        val availGridH = (h - labelBandPx).coerceAtLeast(32f)
        val cellGap = (gapDp * effectiveScale).coerceIn(1.5f, 6f)
        val monthGap = if (showMonthDividers || showMonthLabels) {
            (4.5f * effectiveScale).coerceAtLeast(cellGap + 1.8f)
        } else {
            cellGap
        }

        // Initial cell size fills all 7 rows vertically
        val heightCellSize = ((availGridH - 6f * cellGap) / 7f).coerceAtLeast(3f)
        // Estimate exact column count so width fills ~100% edge-to-edge
        val approxCols = floor((availGridW + cellGap) / (heightCellSize + cellGap)).toInt()
        var bestWeeks = approxCols.coerceIn(minWeeks, maxWeeks)

        // Refine column count accounting for actual month gaps so cells stay near-square & span full width
        fun measureForWeeks(candidateWeeks: Int): Triple<GoalDateUtils.HeatmapMonthLayout, Float, Float> {
            val layout = GoalDateUtils.computeHeatmapMonthLayout(todayEpochDay, candidateWeeks)
            val bCount = if (showMonthDividers || showMonthLabels) layout.boundaryCols.size else 0
            val totalGapW = (candidateWeeks - 1 - bCount) * cellGap + bCount * monthGap
            val cellW = (availGridW - totalGapW) / candidateWeeks.toFloat()
            val fillRatio = (cellW / heightCellSize)
            return Triple(layout, totalGapW, fillRatio)
        }

        var (monthLayout, totalGapW, _) = measureForWeeks(bestWeeks)
        // If cells would be narrower or wider than ideal square, test +/-1..2 columns to hug 100% width
        var bestScore = Float.MAX_VALUE
        for (delta in -2..2) {
            val candidate = (bestWeeks + delta).coerceIn(minWeeks, maxWeeks)
            val (layout, gaps, ratio) = measureForWeeks(candidate)
            // Prefer cells that are square-to-slightly-wide (0.90..1.18) so horizontal space is 100% filled
            val score = kotlin.math.abs(ratio - 1.0f)
            if (score < bestScore) {
                bestScore = score
                bestWeeks = candidate
                monthLayout = layout
                totalGapW = gaps
            }
        }

        val weeks = bestWeeks
        val boundaryCols = if (showMonthDividers || showMonthLabels) {
            monthLayout.boundaryCols
        } else {
            emptySet()
        }

        // Exact edge-to-edge cell width & square-capped height (cells span exact X=0 .. X=w)
        val cellW = ((availGridW - totalGapW) / weeks.toFloat()).coerceAtLeast(3f)
        val cellH = min(heightCellSize, cellW * 1.12f).coerceAtLeast(3f)
        val rowGap = if (7f * cellH < availGridH) {
            ((availGridH - 7f * cellH) / 6f).coerceIn(cellGap * 0.85f, cellGap * 1.6f)
        } else {
            cellGap
        }
        val actualGridH = 7f * cellH + 6f * rowGap
        val gridStartX = 0f
        val gridStartY = labelBandPx + (availGridH - actualGridH) / 2f

        val colXPositions = FloatArray(weeks)
        var cursorX = 0f
        for (col in 0 until weeks) {
            if (col > 0) {
                cursorX += if (col in boundaryCols) monthGap else cellGap
            }
            colXPositions[col] = cursorX
            cursorX += cellW
        }

        if (showMonthLabels) {
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A7A82")
                textSize = (9f * effectiveScale).coerceIn(9f, 18f)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textAlign = Paint.Align.LEFT
            }
            val baselineY = (gridStartY - (5f * effectiveScale)).coerceAtLeast(labelPaint.textSize)
            val placedLabels = GoalDateUtils.resolveHeatmapLabelPlacements(
                markers = monthLayout.markers,
                colXPositions = colXPositions,
                gridWidthPx = availGridW,
                minSpacingPx = 4f * effectiveScale,
                useFullLabel = true,
                measureWidth = { labelPaint.measureText(it) }
            )
            placedLabels.forEach { placed ->
                canvas.drawText(placed.text, gridStartX + placed.xPx, baselineY, labelPaint)
            }
        }

        if (showMonthDividers && boundaryCols.isNotEmpty()) {
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(0x14, 255, 255, 255) // #14FFFFFF subtle hairline
                strokeWidth = (1f * effectiveScale).coerceAtLeast(1f)
            }
            for (col in boundaryCols) {
                val dividerX = gridStartX + colXPositions[col] - monthGap / 2f
                canvas.drawLine(dividerX, gridStartY, dividerX, gridStartY + actualGridH, dividerPaint)
            }
        }

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val todayStrokeWidth = (1.5f * effectiveScale).coerceIn(1.5f, 3.2f)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = todayStrokeWidth
        }
        val minDim = min(cellW, cellH)
        val xPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = opaqueGoal
            strokeWidth = (minDim * 0.14f).coerceIn(1.2f, 3.2f)
            strokeCap = Paint.Cap.ROUND
        }

        val neutralCellColor = Color.argb(0x16, 255, 255, 255)
        val missedBgColor = Color.argb(0x1E, 255, 255, 255)
        val unmarkedTodayColor = ColorUtils.setAlphaComponent(opaqueGoal, 0x1A)
        val cornerRadius = (minDim * 0.24f).coerceIn(1.5f, 5.5f)
        val rect = RectF()
        val rowStep = cellH + rowGap

        for (col in 0 until weeks) {
            val weekStart = monthLayout.firstWeekMonday + col * 7L
            val x = gridStartX + colXPositions[col]
            for (row in 0 until 7) {
                val epochDay = weekStart + row
                if (epochDay > todayEpochDay) continue

                val y = gridStartY + row * rowStep
                val isToday = epochDay == todayEpochDay
                rect.set(x, y, x + cellW, y + cellH)

                if (epochDay < createdEpochDay) {
                    cellPaint.color = neutralCellColor
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)
                } else {
                    val status = logsByDay[epochDay]
                    when {
                        status == GoalLogEntity.STATUS_MISSED -> {
                            cellPaint.color = missedBgColor
                            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)
                            val insetX = cellW * 0.27f
                            val insetY = cellH * 0.27f
                            canvas.drawLine(
                                x + insetX, y + insetY,
                                x + cellW - insetX, y + cellH - insetY,
                                xPaint
                            )
                            canvas.drawLine(
                                x + cellW - insetX, y + insetY,
                                x + insetX, y + cellH - insetY,
                                xPaint
                            )
                        }
                        isToday && status != GoalLogEntity.STATUS_COMPLETED -> {
                            cellPaint.color = unmarkedTodayColor
                            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)
                        }
                        else -> {
                            cellPaint.color = opaqueGoal
                            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)
                        }
                    }
                }

                if (isToday) {
                    val half = strokePaint.strokeWidth / 2f
                    rect.set(x + half, y + half, x + cellW - half, y + cellH - half)
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, strokePaint)
                }
            }
        }

        return bitmap
    }

    /**
     * Renders a flat matte 2x2 App Cube badge (<= 96x96 px) for Focus Block widgets.
     */
    fun renderBlockAppCube(
        context: Context,
        packageNames: List<String>,
        sizeDp: Float = 36f
    ): Bitmap {
        val px = dpToPx(context, sizeDp).roundToInt().coerceIn(48, MAX_ICON_PX)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(0x18, 255, 255, 255)
            style = Paint.Style.FILL
        }
        val strokeW = (px * 0.028f).coerceAtLeast(1.2f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(0x1A, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
        }
        val outerR = px * 0.26f
        val half = strokeW / 2f
        val outerRect = RectF(half, half, px - half, px - half)
        canvas.drawRoundRect(outerRect, outerR, outerR, bgPaint)
        canvas.drawRoundRect(outerRect, outerR, outerR, borderPaint)

        val iconFetchPx = (px * 0.44f).roundToInt().coerceIn(20, MAX_ICON_PX)
        val icons = packageNames.take(4).mapNotNull { pkg ->
            loadAppIconBitmap(context, pkg, iconFetchPx)
        }

        when {
            icons.isEmpty() -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#8A8A92")
                }
                val s = px * 0.16f
                val gap = px * 0.08f
                val total = s * 2 + gap
                val start = (px - total) / 2f
                val r = s * 0.26f
                for (rIdx in 0..1) {
                    for (cIdx in 0..1) {
                        val x = start + cIdx * (s + gap)
                        val y = start + rIdx * (s + gap)
                        canvas.drawRoundRect(RectF(x, y, x + s, y + s), r, r, dotPaint)
                    }
                }
            }
            icons.size == 1 -> {
                val targetSize = (px * 0.64f).roundToInt().coerceAtLeast(16)
                val offset = (px - targetSize) / 2f
                val rounded = roundBitmapCorners(icons[0], targetSize, targetSize * 0.22f)
                canvas.drawBitmap(rounded, offset, offset, null)
            }
            else -> {
                val pad = px * 0.14f
                val gap = px * 0.07f
                val cell = ((px - pad * 2f - gap) / 2f).roundToInt().coerceAtLeast(10)
                val corner = cell * 0.24f
                icons.forEachIndexed { idx, icon ->
                    val col = idx % 2
                    val row = idx / 2
                    val x = pad + col * (cell + gap)
                    val y = pad + row * (cell + gap)
                    val rounded = roundBitmapCorners(icon, cell, corner)
                    canvas.drawBitmap(rounded, x, y, null)
                }
            }
        }

        return bitmap
    }

    /**
     * Renders a single app icon inside a flat matte 10dp-radius badge (<= 96x96 px) for App Limit widgets.
     */
    fun renderAppIconBadge(
        context: Context,
        packageName: String,
        sizeDp: Float = 36f
    ): Bitmap {
        val px = dpToPx(context, sizeDp).roundToInt().coerceIn(48, MAX_ICON_PX)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(0x18, 255, 255, 255)
            style = Paint.Style.FILL
        }
        val strokeW = (px * 0.028f).coerceAtLeast(1.2f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(0x1A, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
        }
        val outerR = px * 0.26f
        val half = strokeW / 2f
        val outerRect = RectF(half, half, px - half, px - half)
        canvas.drawRoundRect(outerRect, outerR, outerR, bgPaint)
        canvas.drawRoundRect(outerRect, outerR, outerR, borderPaint)

        val targetSize = (px * 0.64f).roundToInt().coerceIn(20, MAX_ICON_PX)
        val icon = loadAppIconBitmap(context, packageName, targetSize)
        if (icon != null) {
            val offset = (px - targetSize) / 2f
            val rounded = roundBitmapCorners(icon, targetSize, targetSize * 0.22f)
            canvas.drawBitmap(rounded, offset, offset, null)
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8A8A92")
                style = Paint.Style.STROKE
                strokeWidth = (px * 0.045f).coerceAtLeast(1.8f)
            }
            canvas.drawCircle(px / 2f, px / 2f, px * 0.2f, paint)
        }

        return bitmap
    }

    /**
     * Renders a slim rounded horizontal progress bar (zero stop dot, <= 560x12 px) with solid fill.
     */
    fun renderHorizontalProgressBar(
        context: Context,
        progress: Float,
        fillColorInt: Int,
        trackColorInt: Int = TRACK_COLOR,
        widthDp: Float = 240f,
        heightDp: Float = 3.5f
    ): Bitmap {
        return renderHorizontalGradientBar(
            context = context,
            progress = progress,
            gradientColors = intArrayOf(fillColorInt, fillColorInt),
            trackColorInt = trackColorInt,
            widthDp = widthDp,
            heightDp = heightDp
        )
    }

    /**
     * Renders a slim rounded horizontal progress bar with a smooth multi-stop linear gradient
     * (Red->Amber->Green for Block, Green->Amber->Red for Limit) and ZERO stop dot.
     * Strictly capped at <= 560x12 px.
     */
    fun renderHorizontalGradientBar(
        context: Context,
        progress: Float,
        gradientColors: IntArray,
        trackColorInt: Int = TRACK_COLOR,
        widthDp: Float = 240f,
        heightDp: Float = 4f
    ): Bitmap {
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = widthDp,
            heightDp = heightDp,
            maxPixels = MAX_BAR_WIDTH_PX * MAX_BAR_HEIGHT_PX,
            maxWidthPx = MAX_BAR_WIDTH_PX,
            maxHeightPx = MAX_BAR_HEIGHT_PX,
            minWidthPx = 120,
            minHeightPx = 8
        )
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val r = h / 2f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColorInt }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, trackPaint)

        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0f) {
            val fillW = (w * clamped).coerceAtLeast(h.toFloat())
            val safeColors = if (gradientColors.size >= 2) {
                gradientColors
            } else {
                val c = gradientColors.firstOrNull() ?: Color.WHITE
                intArrayOf(c, c)
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, fillW, 0f,
                    safeColors,
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(RectF(0f, 0f, fillW, h.toFloat()), r, r, fillPaint)
        }
        return bitmap
    }

    /**
     * Renders a crisp thin circular progress ring (3.5dp stroke) for the 2x2 Independent Focus Timer.
     */
    fun renderTimerRing(
        context: Context,
        remainingProgress: Float,
        isComplete: Boolean,
        sizeDp: Float = 82f
    ): Bitmap {
        val px = dpToPx(context, sizeDp).roundToInt().coerceIn(136, 220)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokePx = ((3.5f / sizeDp.coerceAtLeast(24f)) * px).coerceIn(5.5f, 11f)
        val inset = strokePx / 2f + 2f
        val oval = RectF(inset, inset, px - inset, px - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TRACK_COLOR
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)

        val clamped = if (isComplete) 1f else remainingProgress.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val arcColor = if (isComplete) Color.parseColor("#34C759") else Color.WHITE
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = arcColor
                style = Paint.Style.STROKE
                strokeWidth = strokePx
                strokeCap = Paint.Cap.ROUND
            }
            val sweep = (360f * clamped).coerceAtMost(360f)
            canvas.drawArc(oval, -90f, sweep, false, arcPaint)
        }

        return bitmap
    }

    private fun loadAppIconBitmap(context: Context, packageName: String, sizePx: Int): Bitmap? {
        val safePx = sizePx.coerceIn(16, MAX_ICON_PX)
        return try {
            val drawable: Drawable = context.packageManager.getApplicationIcon(packageName)
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                Bitmap.createScaledBitmap(drawable.bitmap, safePx, safePx, true)
            } else {
                val bmp = Bitmap.createBitmap(safePx, safePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, safePx, safePx)
                drawable.draw(canvas)
                bmp
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun roundBitmapCorners(source: Bitmap, targetSize: Int, cornerPx: Float): Bitmap {
        val safeSize = targetSize.coerceIn(8, MAX_ICON_PX)
        val scaled = if (source.width == safeSize && source.height == safeSize) {
            source
        } else {
            Bitmap.createScaledBitmap(source, safeSize, safeSize, true)
        }
        val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, safeSize.toFloat(), safeSize.toFloat())
        canvas.drawRoundRect(rect, cornerPx, cornerPx, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        return output
    }

    /**
     * Renders a rounded-square Goal badge (<= 72x72 px) with translucent goal-colored glass fill,
     * crisp colored rim, and either a centered emoji or matching vector icon glyph.
     */
    fun renderGoalBadgeBitmap(
        context: Context,
        iconKey: String?,
        isEmoji: Boolean,
        goalColorInt: Int,
        sizeDp: Float = 32f
    ): Bitmap {
        val safeSizeDp = sizeDp.coerceAtLeast(24f)
        val px = dpToPx(context, safeSizeDp).roundToInt().coerceIn(48, 72)
        val scale = px.toFloat() / safeSizeDp
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueGoal = goalColorInt or 0xFF000000.toInt()

        val strokeW = (1f * scale).coerceIn(1.2f, 2.6f)
        val half = strokeW / 2f
        val rect = RectF(half, half, px - half, px - half)
        val cornerR = px * 0.28f

        canvas.drawRoundRect(
            rect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = ColorUtils.setAlphaComponent(opaqueGoal, (0.22f * 255f).roundToInt())
            }
        )
        canvas.drawRoundRect(
            rect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = ColorUtils.setAlphaComponent(opaqueGoal, (0.52f * 255f).roundToInt())
            }
        )

        if (isEmoji && !iconKey.isNullOrBlank()) {
            val emojiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (px * 0.48f).coerceIn(18f, 38f)
                textAlign = Paint.Align.CENTER
            }
            val fm = emojiPaint.fontMetrics
            val baseline = px / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(iconKey, px / 2f, baseline, emojiPaint)
        } else {
            val glyphTint = ColorUtils.blendARGB(opaqueGoal, Color.WHITE, 0.45f)
            val drawn = drawGoalIconGlyph(canvas, iconKey?.trim()?.lowercase().orEmpty(), px.toFloat(), glyphTint)
            if (!drawn) {
                val fallbackRes = if (iconKey?.trim()?.lowercase() == "flame") {
                    R.drawable.ic_widget_flame
                } else {
                    R.drawable.ic_widget_shield
                }
                val iconBmp = renderTintedVectorIconBitmap(
                    context = context,
                    drawableResId = fallbackRes,
                    tintColorInt = glyphTint,
                    sizePx = (px * 0.56f).roundToInt().coerceIn(24, 48)
                )
                if (iconBmp != null) {
                    val left = (px - iconBmp.width) / 2f
                    val top = (px - iconBmp.height) / 2f
                    canvas.drawBitmap(iconBmp, left, top, null)
                }
            }
        }

        return bitmap
    }

    /**
     * Renders the 7-day Monday-Sunday weekly indicator strip (<= 240x68 px) for the 2x2 Goal widget.
     * Completed/auto-met days feature a radial halo, vibrant goal dot, and crisp white glowing core.
     */
    fun renderGoalWeeklyDotsBitmap(
        context: Context,
        goalColorInt: Int,
        logsByDay: Map<Long, String>,
        createdEpochDay: Long,
        todayEpochDay: Long,
        widthDp: Float = 128f,
        heightDp: Float = 36f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(96f)
        val safeH = heightDp.coerceAtLeast(28f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 240 * 68,
            maxWidthPx = 240,
            maxHeightPx = 68,
            minWidthPx = 120,
            minHeightPx = 36
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueGoal = goalColorInt or 0xFF000000.toInt()

        val monday = GoalDateUtils.weekStartMonday(todayEpochDay)
        val dayLetters = arrayOf("M", "T", "W", "T", "F", "S", "S")
        val colW = w.toFloat() / 7f

        val normalLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8A92")
            textSize = (9f * scale).coerceIn(10f, 18f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val todayLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F5F7")
            textSize = (9f * scale).coerceIn(10f, 18f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val labelBaseline = (h * 0.30f).coerceAtLeast(normalLabelPaint.textSize * 0.95f)
        val dotCy = h * 0.69f
        val maxHaloByH = min(dotCy - labelBaseline * 1.15f, h - dotCy)
        val dotR = min(colW * 0.25f, (maxHaloByH / 2.1f).coerceAtLeast(3.2f))
            .coerceIn(3.5f * scale.coerceAtLeast(0.8f), 6.5f * scale.coerceAtLeast(1f))
        val haloR = dotR * 2.1f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.4f * scale).coerceIn(1.5f, 3.2f)
            color = ColorUtils.setAlphaComponent(opaqueGoal, (0.70f * 255f).roundToInt())
        }
        val xPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = opaqueGoal
            strokeWidth = (dotR * 0.30f).coerceIn(1.3f, 2.8f)
            strokeCap = Paint.Cap.ROUND
        }

        val mutedFutureColor = Color.argb(0x22, 255, 255, 255)
        val missedBgColor = Color.argb(0x1E, 255, 255, 255)
        val todayFillHint = ColorUtils.setAlphaComponent(opaqueGoal, (0.18f * 255f).roundToInt())
        val haloCenterColor = ColorUtils.setAlphaComponent(opaqueGoal, (0.48f * 255f).roundToInt())

        for (i in 0 until 7) {
            val epochDay = monday + i
            val cx = colW * i + colW / 2f
            val isToday = epochDay == todayEpochDay
            val isFuture = epochDay > todayEpochDay
            val isBeforeCreated = epochDay < createdEpochDay
            val status = logsByDay[epochDay]

            canvas.drawText(
                dayLetters[i],
                cx,
                labelBaseline,
                if (isToday) todayLabelPaint else normalLabelPaint
            )

            when {
                isFuture || isBeforeCreated -> {
                    fillPaint.color = mutedFutureColor
                    canvas.drawCircle(cx, dotCy, dotR * 0.86f, fillPaint)
                }
                status == GoalLogEntity.STATUS_MISSED -> {
                    fillPaint.color = missedBgColor
                    canvas.drawCircle(cx, dotCy, dotR, fillPaint)
                    val xHalf = dotR * 0.44f
                    canvas.drawLine(cx - xHalf, dotCy - xHalf, cx + xHalf, dotCy + xHalf, xPaint)
                    canvas.drawLine(cx + xHalf, dotCy - xHalf, cx - xHalf, dotCy + xHalf, xPaint)
                }
                isToday && status != GoalLogEntity.STATUS_COMPLETED -> {
                    fillPaint.color = todayFillHint
                    canvas.drawCircle(cx, dotCy, dotR, fillPaint)
                    val ringR = (dotR - ringPaint.strokeWidth / 2f).coerceAtLeast(1.5f)
                    canvas.drawCircle(cx, dotCy, ringR, ringPaint)
                }
                else -> {
                    // Completed or auto-met active day: halo + colored dot + crisp white glowing core
                    haloPaint.shader = RadialGradient(
                        cx,
                        dotCy,
                        haloR,
                        haloCenterColor,
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(cx, dotCy, haloR, haloPaint)
                    fillPaint.color = opaqueGoal
                    canvas.drawCircle(cx, dotCy, dotR, fillPaint)
                    fillPaint.color = Color.WHITE
                    canvas.drawCircle(cx, dotCy, dotR * 0.46f, fillPaint)
                }
            }
        }

        return bitmap
    }

    /**
     * Renders a crisp 5-row x 7-column recent 5-week calendar grid (<= 210x186 px, max 28,000 px)
     * for the 3x2 Goal widget, oldest week at row 0 and current week at row 4.
     */
    fun renderGoal5WeekGridBitmap(
        context: Context,
        goalColorInt: Int,
        logsByDay: Map<Long, String>,
        createdEpochDay: Long,
        todayEpochDay: Long,
        widthDp: Float = 118f,
        heightDp: Float = 104f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(80f)
        val safeH = heightDp.coerceAtLeast(70f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 28_000,
            maxWidthPx = 210,
            maxHeightPx = 186,
            minWidthPx = 100,
            minHeightPx = 88
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueGoal = goalColorInt or 0xFF000000.toInt()
        val sheenTopColor = ColorUtils.blendARGB(opaqueGoal, Color.WHITE, 0.16f)

        val currentWeekMonday = GoalDateUtils.weekStartMonday(todayEpochDay)
        val firstWeekMonday = currentWeekMonday - 4L * 7L
        val todayDow = GoalDateUtils.dayOfWeekIndexMondayFirst(todayEpochDay)
        val dayLetters = arrayOf("M", "T", "W", "T", "F", "S", "S")

        val normalHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8A92")
            textSize = (8.5f * scale).coerceIn(9f, 16f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val todayHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F5F7")
            textSize = (8.5f * scale).coerceIn(9f, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val headerHeight = (14f * scale).coerceIn(13f, 24f)
        val gap = (3f * scale).coerceIn(2f, 6f)
        val availW = w.toFloat()
        val availH = (h - headerHeight).coerceAtLeast(36f)
        val maxCellW = (availW - 6f * gap) / 7f
        val maxCellH = (availH - 4f * gap) / 5f
        val cellSize = min(maxCellW, maxCellH).coerceAtLeast(5f)

        val gridW = 7f * cellSize + 6f * gap
        val gridH = 5f * cellSize + 4f * gap
        val startX = (w - gridW) / 2f
        val startY = headerHeight + (availH - gridH) / 2f
        val headerBaseline = (startY - 4.5f * scale).coerceAtLeast(normalHeaderPaint.textSize * 0.9f)

        val step = cellSize + gap
        for (col in 0 until 7) {
            val cx = startX + col * step + cellSize / 2f
            canvas.drawText(
                dayLetters[col],
                cx,
                headerBaseline,
                if (col == todayDow) todayHeaderPaint else normalHeaderPaint
            )
        }

        val cornerR = (cellSize * 0.26f).coerceIn(2f, 7f)
        val mutedTileColor = Color.argb(0x16, 255, 255, 255)
        val missedBgColor = Color.argb(0x1E, 255, 255, 255)
        val todayHintFill = ColorUtils.setAlphaComponent(opaqueGoal, (0.18f * 255f).roundToInt())

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val todayStrokeW = (1.5f * scale).coerceIn(1.5f, 3.2f)
        val todayRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = todayStrokeW
        }
        val xPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = opaqueGoal
            strokeWidth = (cellSize * 0.14f).coerceIn(1.3f, 2.8f)
            strokeCap = Paint.Cap.ROUND
        }

        val rect = RectF()
        for (row in 0 until 5) {
            val weekStart = firstWeekMonday + row * 7L
            val y = startY + row * step
            for (col in 0 until 7) {
                val epochDay = weekStart + col
                val x = startX + col * step
                val isToday = epochDay == todayEpochDay
                val isFuture = epochDay > todayEpochDay
                val isBeforeCreated = epochDay < createdEpochDay
                rect.set(x, y, x + cellSize, y + cellSize)

                if (isFuture || isBeforeCreated) {
                    fillPaint.color = mutedTileColor
                    canvas.drawRoundRect(rect, cornerR, cornerR, fillPaint)
                } else {
                    val status = logsByDay[epochDay]
                    when {
                        status == GoalLogEntity.STATUS_MISSED -> {
                            fillPaint.color = missedBgColor
                            canvas.drawRoundRect(rect, cornerR, cornerR, fillPaint)
                            val inset = cellSize * 0.28f
                            canvas.drawLine(
                                x + inset,
                                y + inset,
                                x + cellSize - inset,
                                y + cellSize - inset,
                                xPaint
                            )
                            canvas.drawLine(
                                x + cellSize - inset,
                                y + inset,
                                x + inset,
                                y + cellSize - inset,
                                xPaint
                            )
                        }
                        isToday && status != GoalLogEntity.STATUS_COMPLETED -> {
                            fillPaint.color = todayHintFill
                            canvas.drawRoundRect(rect, cornerR, cornerR, fillPaint)
                        }
                        else -> {
                            sheenPaint.shader = LinearGradient(
                                x,
                                y,
                                x,
                                y + cellSize,
                                sheenTopColor,
                                opaqueGoal,
                                Shader.TileMode.CLAMP
                            )
                            canvas.drawRoundRect(rect, cornerR, cornerR, sheenPaint)
                        }
                    }
                }

                if (isToday) {
                    val half = todayStrokeW / 2f
                    rect.set(x + half, y + half, x + cellSize - half, y + cellSize - half)
                    canvas.drawRoundRect(rect, cornerR, cornerR, todayRimPaint)
                }
            }
        }

        return bitmap
    }

    /**
     * Renders a crisp Check-in / Done pill button (<= 190x52 px) as a Canvas Bitmap
     * so RemoteViews never needs tints, LayerDrawables, or complex Button styling.
     */
    fun renderGoalActionPillBitmap(
        context: Context,
        isCompleted: Boolean,
        goalColorInt: Int,
        widthDp: Float,
        heightDp: Float = 28f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(64f)
        val safeH = heightDp.coerceAtLeast(22f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 190 * 52,
            maxWidthPx = 190,
            maxHeightPx = 52,
            minWidthPx = 96,
            minHeightPx = 32
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueGoal = goalColorInt or 0xFF000000.toInt()

        val strokeW = (1f * scale).coerceIn(1.2f, 2.4f)
        val half = strokeW / 2f
        val pillRect = RectF(half, half, w - half, h - half)
        val cornerR = h / 2f

        val fillColor = if (isCompleted) {
            ColorUtils.setAlphaComponent(opaqueGoal, (0.22f * 255f).roundToInt())
        } else {
            Color.parseColor("#202026")
        }
        val borderColor = if (isCompleted) {
            ColorUtils.setAlphaComponent(opaqueGoal, (0.60f * 255f).roundToInt())
        } else {
            Color.parseColor("#2AFFFFFF")
        }
        val contentColor = if (isCompleted) {
            ColorUtils.blendARGB(opaqueGoal, Color.WHITE, 0.35f)
        } else {
            Color.parseColor("#F5F5F7")
        }

        canvas.drawRoundRect(
            pillRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = fillColor
            }
        )
        canvas.drawRoundRect(
            pillRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = borderColor
            }
        )

        val label = if (isCompleted) "Done" else "Check in"
        val maxContentW = w * 0.84f
        var textSize = (h * 0.42f).coerceIn(12f, 24f)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = contentColor
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            this.textSize = textSize
            textAlign = Paint.Align.LEFT
        }
        var iconSize = h * 0.39f
        var gap = (h * 0.16f).coerceAtLeast(3f)
        var textW = textPaint.measureText(label)
        var totalW = iconSize + gap + textW
        if (totalW > maxContentW && totalW > 0f) {
            val shrink = maxContentW / totalW
            textSize = (textSize * shrink).coerceAtLeast(10f)
            textPaint.textSize = textSize
            iconSize *= shrink
            gap *= shrink
            textW = textPaint.measureText(label)
            totalW = iconSize + gap + textW
        }

        val startX = (w - totalW) / 2f
        val cy = h / 2f
        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f

        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = contentColor
            style = Paint.Style.STROKE
            strokeWidth = (iconSize * 0.145f).coerceIn(1.3f, 2.8f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        if (!isCompleted) {
            // Leading circle-check glyph + "Check in"
            val iconCx = startX + iconSize / 2f
            val r = iconSize * 0.46f
            canvas.drawCircle(iconCx, cy, r, glyphPaint)
            val checkPath = Path().apply {
                moveTo(iconCx - r * 0.42f, cy + r * 0.04f)
                lineTo(iconCx - r * 0.10f, cy + r * 0.36f)
                lineTo(iconCx + r * 0.44f, cy - r * 0.28f)
            }
            canvas.drawPath(checkPath, glyphPaint)
            canvas.drawText(label, startX + iconSize + gap, baseline, textPaint)
        } else {
            // "Done" + trailing crisp checkmark glyph
            canvas.drawText(label, startX, baseline, textPaint)
            val iconCx = startX + textW + gap + iconSize / 2f
            val r = iconSize * 0.44f
            val checkPath = Path().apply {
                moveTo(iconCx - r * 0.85f, cy + r * 0.04f)
                lineTo(iconCx - r * 0.22f, cy + r * 0.68f)
                lineTo(iconCx + r * 0.90f, cy - r * 0.56f)
            }
            canvas.drawPath(checkPath, glyphPaint)
        }

        return bitmap
    }

    /**
     * Draws clean vector-style glyphs on a 24x24 virtual canvas for GoalCatalog icon keys.
     * Returns false for unknown keys so the caller can fall back to drawable resources.
     */
    private fun drawGoalIconGlyph(canvas: Canvas, key: String, badgePx: Float, color: Int): Boolean {
        val glyphSize = badgePx * 0.54f
        val offset = (badgePx - glyphSize) / 2f
        val unit = glyphSize / 24f

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = (2.0f * unit).coerceAtLeast(1.5f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

        canvas.save()
        canvas.translate(offset, offset)
        canvas.scale(unit, unit)

        val handled = when (key) {
            "block", "smoke_free", "no_drinks", "no_food", "tv_off", "phone_off" -> {
                canvas.drawCircle(12f, 12f, 8.5f, stroke)
                canvas.drawLine(6.2f, 6.2f, 17.8f, 17.8f, stroke)
                true
            }
            "fitness" -> {
                canvas.drawLine(5.5f, 12f, 18.5f, 12f, stroke)
                canvas.drawLine(4.5f, 8.5f, 4.5f, 15.5f, stroke)
                canvas.drawLine(7f, 7f, 7f, 17f, stroke)
                canvas.drawLine(17f, 7f, 17f, 17f, stroke)
                canvas.drawLine(19.5f, 8.5f, 19.5f, 15.5f, stroke)
                true
            }
            "book", "study" -> {
                val p = Path().apply {
                    moveTo(3f, 6f)
                    quadTo(7.5f, 4.5f, 12f, 7f)
                    quadTo(16.5f, 4.5f, 21f, 6f)
                    lineTo(21f, 18.5f)
                    quadTo(16.5f, 17f, 12f, 19.5f)
                    quadTo(7.5f, 17f, 3f, 18.5f)
                    close()
                }
                canvas.drawPath(p, stroke)
                canvas.drawLine(12f, 7f, 12f, 19.5f, stroke)
                true
            }
            "water" -> {
                val p = Path().apply {
                    moveTo(12f, 3.5f)
                    cubicTo(12f, 3.5f, 5.5f, 10.5f, 5.5f, 14.5f)
                    cubicTo(5.5f, 18.1f, 8.4f, 21f, 12f, 21f)
                    cubicTo(15.6f, 21f, 18.5f, 18.1f, 18.5f, 14.5f)
                    cubicTo(18.5f, 10.5f, 12f, 3.5f, 12f, 3.5f)
                    close()
                }
                canvas.drawPath(p, stroke)
                true
            }
            "heart" -> {
                val p = Path().apply {
                    moveTo(12f, 20f)
                    cubicTo(12f, 20f, 4f, 14.8f, 4f, 9.2f)
                    cubicTo(4f, 6.2f, 6.3f, 4f, 9f, 4f)
                    cubicTo(10.6f, 4f, 11.6f, 4.9f, 12f, 5.8f)
                    cubicTo(12.4f, 4.9f, 13.4f, 4f, 15f, 4f)
                    cubicTo(17.7f, 4f, 20f, 6.2f, 20f, 9.2f)
                    cubicTo(20f, 14.8f, 12f, 20f, 12f, 20f)
                    close()
                }
                canvas.drawPath(p, stroke)
                true
            }
            "meditation", "spa" -> {
                canvas.drawCircle(12f, 6.2f, 2.1f, stroke)
                val p = Path().apply {
                    moveTo(5f, 18.5f)
                    quadTo(8f, 14f, 12f, 14f)
                    quadTo(16f, 14f, 19f, 18.5f)
                    close()
                }
                canvas.drawPath(p, stroke)
                canvas.drawLine(12f, 8.8f, 12f, 14f, stroke)
                canvas.drawLine(7.5f, 12.2f, 16.5f, 12.2f, stroke)
                true
            }
            "sleep" -> {
                val p = Path().apply {
                    moveTo(16.5f, 15.2f)
                    cubicTo(12.3f, 16.1f, 8.4f, 13.2f, 8.2f, 9f)
                    cubicTo(8.1f, 6.9f, 9.0f, 5.0f, 10.6f, 3.8f)
                    cubicTo(6.4f, 4.5f, 3.5f, 8.2f, 3.8f, 12.5f)
                    cubicTo(4.1f, 17.0f, 8.0f, 20.5f, 12.6f, 20.2f)
                    cubicTo(15.9f, 20.0f, 18.7f, 17.9f, 19.9f, 14.9f)
                    cubicTo(18.8f, 15.2f, 17.7f, 15.3f, 16.5f, 15.2f)
                    close()
                }
                canvas.drawPath(p, stroke)
                true
            }
            "sun" -> {
                canvas.drawCircle(12f, 12f, 4.2f, stroke)
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val cos = kotlin.math.cos(angle).toFloat()
                    val sin = kotlin.math.sin(angle).toFloat()
                    canvas.drawLine(12f + cos * 6.8f, 12f + sin * 6.8f, 12f + cos * 9.6f, 12f + sin * 9.6f, stroke)
                }
                true
            }
            "alarm", "timer" -> {
                canvas.drawCircle(12f, 12.8f, 7.6f, stroke)
                canvas.drawLine(12f, 9.2f, 12f, 12.8f, stroke)
                canvas.drawLine(12f, 12.8f, 15f, 14.8f, stroke)
                canvas.drawLine(9.5f, 3.2f, 14.5f, 3.2f, stroke)
                true
            }
            "run", "walk" -> {
                canvas.drawCircle(14.5f, 5.2f, 1.9f, fill)
                canvas.drawLine(13.2f, 8.4f, 10.6f, 13.8f, stroke)
                canvas.drawLine(10.6f, 13.8f, 14.5f, 16.2f, stroke)
                canvas.drawLine(14.5f, 16.2f, 14.8f, 20.5f, stroke)
                canvas.drawLine(10.6f, 13.8f, 6.2f, 19.2f, stroke)
                canvas.drawLine(8.2f, 10.5f, 17.5f, 9.8f, stroke)
                true
            }
            "bike" -> {
                canvas.drawCircle(6.8f, 16.2f, 3.4f, stroke)
                canvas.drawCircle(17.2f, 16.2f, 3.4f, stroke)
                canvas.drawLine(6.8f, 16.2f, 11.5f, 10.5f, stroke)
                canvas.drawLine(11.5f, 10.5f, 17.2f, 16.2f, stroke)
                canvas.drawLine(6.8f, 16.2f, 12.5f, 16.2f, stroke)
                canvas.drawLine(12.5f, 16.2f, 15.2f, 9.5f, stroke)
                true
            }
            "code" -> {
                val left = Path().apply {
                    moveTo(9f, 7f)
                    lineTo(4f, 12f)
                    lineTo(9f, 17f)
                }
                val right = Path().apply {
                    moveTo(15f, 7f)
                    lineTo(20f, 12f)
                    lineTo(15f, 17f)
                }
                canvas.drawPath(left, stroke)
                canvas.drawPath(right, stroke)
                true
            }
            "journal" -> {
                canvas.drawRoundRect(RectF(5.5f, 3.8f, 18.5f, 20.2f), 2f, 2f, stroke)
                canvas.drawLine(8.5f, 8.8f, 15.5f, 8.8f, stroke)
                canvas.drawLine(8.5f, 12.6f, 15.5f, 12.6f, stroke)
                canvas.drawLine(8.5f, 16.2f, 12.8f, 16.2f, stroke)
                true
            }
            "work" -> {
                canvas.drawRoundRect(RectF(4f, 7.5f, 20f, 19f), 2f, 2f, stroke)
                canvas.drawRoundRect(RectF(8.8f, 4.5f, 15.2f, 7.5f), 1.2f, 1.2f, stroke)
                canvas.drawLine(4f, 12.5f, 20f, 12.5f, stroke)
                true
            }
            "savings" -> {
                canvas.drawCircle(12f, 12f, 8.5f, stroke)
                canvas.drawLine(12f, 7f, 12f, 17f, stroke)
                val s = Path().apply {
                    moveTo(14.8f, 9.2f)
                    cubicTo(14.2f, 7.8f, 9.4f, 7.8f, 9.4f, 10.2f)
                    cubicTo(9.4f, 12.6f, 15f, 11.6f, 15f, 14.3f)
                    cubicTo(15f, 16.4f, 9.6f, 16.6f, 9.1f, 15f)
                }
                canvas.drawPath(s, stroke)
                true
            }
            "music" -> {
                canvas.drawCircle(7.5f, 17.5f, 2.6f, stroke)
                canvas.drawCircle(16.5f, 15.5f, 2.6f, stroke)
                canvas.drawLine(10.1f, 17.5f, 10.1f, 6.2f, stroke)
                canvas.drawLine(19.1f, 15.5f, 19.1f, 4.5f, stroke)
                canvas.drawLine(10.1f, 6.2f, 19.1f, 4.5f, stroke)
                true
            }
            "headphones" -> {
                canvas.drawArc(RectF(4.8f, 4.5f, 19.2f, 18.5f), 180f, 180f, false, stroke)
                canvas.drawRoundRect(RectF(4.2f, 12.2f, 7.8f, 19f), 1.6f, 1.6f, stroke)
                canvas.drawRoundRect(RectF(16.2f, 12.2f, 19.8f, 19f), 1.6f, 1.6f, stroke)
                true
            }
            "palette" -> {
                canvas.drawCircle(12f, 12f, 8.5f, stroke)
                canvas.drawCircle(8.5f, 10.5f, 1.3f, fill)
                canvas.drawCircle(12f, 7.8f, 1.3f, fill)
                canvas.drawCircle(15.6f, 10.5f, 1.3f, fill)
                canvas.drawCircle(14.5f, 15.2f, 1.8f, stroke)
                true
            }
            "cafe" -> {
                canvas.drawRoundRect(RectF(5f, 8f, 16f, 16.8f), 2.2f, 2.2f, stroke)
                canvas.drawArc(RectF(14.5f, 9.5f, 19.5f, 14.5f), -90f, 180f, false, stroke)
                canvas.drawLine(4.5f, 19.5f, 17.5f, 19.5f, stroke)
                true
            }
            "star" -> {
                val p = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 8.8f else 4.0f
                    val angle = Math.toRadians((-90 + i * 36).toDouble())
                    val px = 12f + (kotlin.math.cos(angle) * r).toFloat()
                    val py = 12f + (kotlin.math.sin(angle) * r).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
                canvas.drawPath(p, stroke)
                true
            }
            else -> false
        }

        canvas.restore()
        return handled
    }

    enum class BlockGoalKind {
        STEPS,
        FOCUS,
        APP_TIME
    }

    data class BlockGoalRingSpec(
        val kind: BlockGoalKind,
        val progress: Float,
        val compactText: String
    )

    /**
     * Renders a Focus Block squircle badge (<= 72x72 px) matching in-app BlockIconBadge:
     * custom icon/emoji via [renderGoalBadgeBitmap], or themed 2x2 restricted app cluster.
     */
    fun renderBlockBadgeBitmap(
        context: Context,
        iconKey: String?,
        isEmoji: Boolean,
        restrictedApps: List<String>,
        themeColorInt: Int,
        sizeDp: Float = 32f
    ): Bitmap {
        if (!iconKey.isNullOrBlank()) {
            return renderGoalBadgeBitmap(
                context = context,
                iconKey = iconKey,
                isEmoji = isEmoji,
                goalColorInt = themeColorInt,
                sizeDp = sizeDp
            )
        }

        val safeSizeDp = sizeDp.coerceAtLeast(24f)
        val px = dpToPx(context, safeSizeDp).roundToInt().coerceIn(48, 72)
        val scale = px.toFloat() / safeSizeDp
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueTheme = themeColorInt or 0xFF000000.toInt()

        val strokeW = (1f * scale).coerceIn(1.2f, 2.4f)
        val half = strokeW / 2f
        val rect = RectF(half, half, px - half, px - half)
        val cornerR = px * 0.28f

        canvas.drawRoundRect(
            rect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = ColorUtils.setAlphaComponent(opaqueTheme, (0.18f * 255f).roundToInt())
            }
        )
        canvas.drawRoundRect(
            rect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = ColorUtils.setAlphaComponent(opaqueTheme, (0.44f * 255f).roundToInt())
            }
        )

        val fetchPx = (px * 0.44f).roundToInt().coerceIn(20, MAX_ICON_PX)
        val icons = restrictedApps.take(4).mapNotNull { pkg ->
            loadAppIconBitmap(context, pkg, fetchPx)
        }

        when {
            icons.isEmpty() -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorUtils.blendARGB(opaqueTheme, Color.WHITE, 0.32f)
                }
                val s = px * 0.16f
                val gap = px * 0.09f
                val total = s * 2f + gap
                val start = (px - total) / 2f
                val r = s * 0.28f
                for (rIdx in 0..1) {
                    for (cIdx in 0..1) {
                        val x = start + cIdx * (s + gap)
                        val y = start + rIdx * (s + gap)
                        canvas.drawRoundRect(RectF(x, y, x + s, y + s), r, r, dotPaint)
                    }
                }
            }
            icons.size == 1 -> {
                val targetSize = (px * 0.62f).roundToInt().coerceAtLeast(18)
                val offset = (px - targetSize) / 2f
                val rounded = roundBitmapCorners(icons[0], targetSize, targetSize * 0.22f)
                canvas.drawBitmap(rounded, offset, offset, null)
            }
            else -> {
                val pad = px * 0.15f
                val gap = px * 0.07f
                val cell = ((px - pad * 2f - gap) / 2f).roundToInt().coerceAtLeast(10)
                val corner = cell * 0.24f
                icons.forEachIndexed { idx, icon ->
                    val col = idx % 2
                    val row = idx / 2
                    val x = pad + col * (cell + gap)
                    val y = pad + row * (cell + gap)
                    val rounded = roundBitmapCorners(icon, cell, corner)
                    canvas.drawBitmap(rounded, x, y, null)
                }
            }
        }

        return bitmap
    }

    /**
     * Renders a crisp % complete glass pill (<= 112x48 px) for the Focus Block widget.
     */
    fun renderBlockPercentPillBitmap(
        context: Context,
        percent: Int,
        themeColorInt: Int,
        isLocked: Boolean,
        isActive: Boolean,
        widthDp: Float = 46f,
        heightDp: Float = 20f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(36f)
        val safeH = heightDp.coerceAtLeast(18f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 112 * 48,
            maxWidthPx = 112,
            maxHeightPx = 48,
            minWidthPx = 68,
            minHeightPx = 30
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueTheme = themeColorInt or 0xFF000000.toInt()
        val clampedPct = percent.coerceIn(0, 100)

        val fillColor: Int
        val borderColor: Int
        val contentColor: Int
        when {
            isLocked -> {
                fillColor = Color.parseColor("#26E5534B")
                borderColor = Color.parseColor("#59E5534B")
                contentColor = Color.parseColor("#F08B86")
            }
            clampedPct >= 100 -> {
                fillColor = Color.parseColor("#2634C759")
                borderColor = Color.parseColor("#5934C759")
                contentColor = Color.parseColor("#7CE8A0")
            }
            isActive -> {
                fillColor = ColorUtils.setAlphaComponent(opaqueTheme, (0.20f * 255f).roundToInt())
                borderColor = ColorUtils.setAlphaComponent(opaqueTheme, (0.52f * 255f).roundToInt())
                contentColor = ColorUtils.blendARGB(opaqueTheme, Color.WHITE, 0.35f)
            }
            else -> {
                fillColor = Color.parseColor("#1C1C22")
                borderColor = Color.parseColor("#22FFFFFF")
                contentColor = Color.parseColor("#B0B0B8")
            }
        }

        val strokeW = (1f * scale).coerceIn(1.2f, 2.2f)
        val half = strokeW / 2f
        val pillRect = RectF(half, half, w - half, h - half)
        val cornerR = h / 2f

        canvas.drawRoundRect(
            pillRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        )
        canvas.drawRoundRect(
            pillRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = borderColor
            }
        )

        val label = "$clampedPct%"
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = contentColor
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = (h * 0.44f).coerceIn(11f, 22f)
            textAlign = Paint.Align.CENTER
        }
        val fm = textPaint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, w / 2f, baseline, textPaint)

        return bitmap
    }

    /**
     * Renders the signature glowing white-core dot progress bar (<= 320x24 px)
     * matching the in-app Focus Block card indicator.
     */
    fun renderBlockGlowingDotBarBitmap(
        context: Context,
        progress: Float,
        themeColorInt: Int,
        widthDp: Float,
        heightDp: Float = 12f,
        dotCount: Int = 21
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(80f)
        val safeH = heightDp.coerceAtLeast(10f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 320 * 24,
            maxWidthPx = 320,
            maxHeightPx = 24,
            minWidthPx = 120,
            minHeightPx = 18
        )
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueTheme = themeColorInt or 0xFF000000.toInt()
        val clamped = progress.coerceIn(0f, 1f)
        val safeDots = dotCount.coerceIn(7, 31)

        val cy = h / 2f
        val maxR = (h * 0.23f).coerceIn(2.6f, 5.2f)
        val minR = (maxR * 0.64f).coerceIn(1.8f, 3.4f)
        val hPad = maxR * 2.1f
        val usableW = (w - hPad * 2f).coerceAtLeast(1f)

        val emptyColor = Color.argb(0x4A, 255, 255, 255)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        for (i in 0 until safeDots) {
            val t = if (safeDots > 1) i.toFloat() / (safeDots - 1).toFloat() else 0f
            val cx = hPad + t * usableW
            val fill = ((clamped * safeDots.toFloat()) - i).coerceIn(0f, 1f)

            if (fill > 0.01f) {
                val r = minR + (maxR - minR) * fill
                val haloR = r * 2.25f
                val haloCenter = ColorUtils.setAlphaComponent(opaqueTheme, (0.60f * fill * 255f).roundToInt())
                haloPaint.shader = RadialGradient(
                    cx,
                    cy,
                    haloR,
                    haloCenter,
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, haloR, haloPaint)

                dotPaint.color = ColorUtils.blendARGB(emptyColor, opaqueTheme, fill)
                canvas.drawCircle(cx, cy, r, dotPaint)

                dotPaint.color = ColorUtils.setAlphaComponent(Color.WHITE, (fill * 255f).roundToInt())
                canvas.drawCircle(cx, cy, r * 0.62f, dotPaint)
            } else {
                dotPaint.color = emptyColor
                canvas.drawCircle(cx, cy, minR, dotPaint)
            }
        }

        return bitmap
    }

    /**
     * Renders 1..3 glowing circular goal progress rings side-by-side (or wrapped on narrow 3x2)
     * with centered Canvas icons and optional tabular compact labels.
     */
    fun renderBlockGoalRingsBitmap(
        context: Context,
        goals: List<BlockGoalRingSpec>,
        themeColorInt: Int,
        widthDp: Float,
        heightDp: Float,
        showLabels: Boolean = true,
        maxPixelsBudget: Int = 18_000,
        maxWidthPx: Int = 280,
        maxHeightPx: Int = 152
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(64f)
        val safeH = heightDp.coerceAtLeast(36f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = maxPixelsBudget,
            maxWidthPx = maxWidthPx,
            maxHeightPx = maxHeightPx,
            minWidthPx = 96,
            minHeightPx = 56
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueTheme = themeColorInt or 0xFF000000.toInt()

        val displayGoals = goals.take(3)
        if (displayGoals.isEmpty()) {
            val ringD = min(w * 0.56f, h * 0.72f).coerceAtLeast(24f)
            val strokeW = (ringD * 0.11f).coerceIn(2.5f, 5.5f)
            val r = (ringD - strokeW) / 2f
            val cx = w / 2f
            val cy = if (showLabels) h * 0.42f else h / 2f
            canvas.drawCircle(
                cx,
                cy,
                r,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                    color = Color.argb(0x24, 255, 255, 255)
                }
            )
            drawBlockGoalGlyph(canvas, BlockGoalKind.FOCUS, cx, cy, ringD * 0.38f, Color.parseColor("#8A8A92"))
            if (showLabels) {
                val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#8A8A92")
                    textSize = (9f * scale).coerceIn(9.5f, 15f)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("No goals", cx, cy + r + p.textSize * 1.25f, p)
            }
            return bitmap
        }

        val count = displayGoals.size
        // On tall narrow containers (e.g., 3x2 right column) with 3 goals, arrange as 2 top + 1 centered bottom
        val useTriangleLayout = count == 3 && (w.toFloat() / h.toFloat()) < 1.85f
        val labelSpacePx = if (showLabels) (13f * scale).coerceIn(12f, 20f) else 0f

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1D1D6")
            textSize = (8.8f * scale).coerceIn(9.5f, 15.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        fun drawSingleRing(
            spec: BlockGoalRingSpec,
            cx: Float,
            ringCy: Float,
            ringDiameter: Float,
            labelMaxW: Float
        ) {
            val accent = when (spec.kind) {
                BlockGoalKind.STEPS -> Color.parseColor("#6EE7A0")
                BlockGoalKind.FOCUS -> opaqueTheme
                BlockGoalKind.APP_TIME -> Color.parseColor("#6CA8FF")
            }
            val progress = spec.progress.coerceIn(0f, 1f)
            val strokeW = (ringDiameter * 0.115f).coerceIn(2.6f, 6.2f)
            val haloPad = strokeW * 1.2f
            val r = (ringDiameter - strokeW - haloPad * 0.4f).coerceAtLeast(8f) / 2f
            val oval = RectF(cx - r, ringCy - r, cx + r, ringCy + r)

            // Soft track
            canvas.drawCircle(
                cx,
                ringCy,
                r,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                    color = Color.argb(0x26, 255, 255, 255)
                }
            )

            // Subtle interior tint fill
            canvas.drawCircle(
                cx,
                ringCy,
                (r - strokeW * 0.5f).coerceAtLeast(2f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = ColorUtils.setAlphaComponent(accent, (0.08f * 255f).roundToInt())
                }
            )

            if (progress > 0.008f) {
                val sweep = (360f * progress).coerceAtMost(360f)
                // Glow halo arc underneath
                canvas.drawArc(
                    oval,
                    -90f,
                    sweep,
                    false,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokeW * 2.0f
                        strokeCap = Paint.Cap.ROUND
                        color = ColorUtils.setAlphaComponent(accent, (0.28f * 255f).roundToInt())
                    }
                )
                // Crisp main arc
                canvas.drawArc(
                    oval,
                    -90f,
                    sweep,
                    false,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokeW
                        strokeCap = Paint.Cap.ROUND
                        color = accent
                    }
                )
                // Glowing white-core head dot at arc tip
                val tipRad = Math.toRadians((-90f + sweep).toDouble())
                val tipX = cx + (kotlin.math.cos(tipRad) * r).toFloat()
                val tipY = ringCy + (kotlin.math.sin(tipRad) * r).toFloat()
                val haloR = strokeW * 1.45f
                canvas.drawCircle(
                    tipX,
                    tipY,
                    haloR,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            tipX,
                            tipY,
                            haloR,
                            ColorUtils.setAlphaComponent(accent, (0.65f * 255f).roundToInt()),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                    }
                )
                canvas.drawCircle(
                    tipX,
                    tipY,
                    strokeW * 0.44f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                )
            }

            // Center icon glyph
            val glyphColor = if (progress > 0.02f) {
                ColorUtils.blendARGB(accent, Color.WHITE, 0.42f)
            } else {
                Color.parseColor("#A5A5AD")
            }
            drawBlockGoalGlyph(canvas, spec.kind, cx, ringCy, r * 0.92f, glyphColor)

            if (showLabels) {
                val baseline = (ringCy + r + strokeW * 0.7f + labelPaint.textSize * 0.98f)
                    .coerceAtMost(h - 2f)
                val fitted = fitTextWithEllipsis(spec.compactText, labelPaint, labelMaxW)
                canvas.drawText(fitted, cx, baseline, labelPaint)
            }
        }

        if (useTriangleLayout) {
            val slotW = w / 2f
            val rowH = h / 2f
            val ringD = min(slotW * 0.76f, (rowH - labelSpacePx) * 0.92f).coerceAtLeast(22f)
            val topCy = (rowH - labelSpacePx) / 2f + rowH * 0.04f
            val botCy = rowH + (rowH - labelSpacePx) / 2f
            drawSingleRing(displayGoals[0], slotW * 0.5f, topCy, ringD, slotW * 0.94f)
            drawSingleRing(displayGoals[1], slotW * 1.5f, topCy, ringD, slotW * 0.94f)
            drawSingleRing(displayGoals[2], w * 0.5f, botCy, ringD, w * 0.70f)
        } else {
            val slotW = w.toFloat() / count.toFloat()
            val ringD = min(slotW * 0.78f, (h - labelSpacePx) * 0.90f).coerceAtLeast(22f)
            val ringCy = if (showLabels) {
                (h - labelSpacePx) / 2f + h * 0.02f
            } else {
                h / 2f
            }
            displayGoals.forEachIndexed { idx, spec ->
                val cx = slotW * idx + slotW / 2f
                drawSingleRing(spec, cx, ringCy, ringD, slotW * 0.94f)
            }
        }

        return bitmap
    }

    private fun fitTextWithEllipsis(text: String, paint: TextPaint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 2 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return if (trimmed.length <= 2) text else "$trimmed…"
    }

    private fun drawBlockGoalGlyph(
        canvas: Canvas,
        kind: BlockGoalKind,
        cx: Float,
        cy: Float,
        size: Float,
        color: Int
    ) {
        val unit = size / 24f
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = (2.2f * unit).coerceAtLeast(1.4f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

        canvas.save()
        canvas.translate(cx - size / 2f, cy - size / 2f)
        canvas.scale(unit, unit)

        when (kind) {
            BlockGoalKind.STEPS -> {
                // Crisp walking / stride glyph
                canvas.drawCircle(14.5f, 5.2f, 2.0f, fill)
                canvas.drawLine(13.2f, 8.6f, 10.6f, 13.8f, stroke)
                canvas.drawLine(10.6f, 13.8f, 14.5f, 16.4f, stroke)
                canvas.drawLine(14.5f, 16.4f, 14.8f, 20.6f, stroke)
                canvas.drawLine(10.6f, 13.8f, 6.2f, 19.2f, stroke)
                canvas.drawLine(8.2f, 10.8f, 17.6f, 9.8f, stroke)
            }
            BlockGoalKind.FOCUS -> {
                // Crisp timer/clock glyph
                canvas.drawCircle(12f, 12.6f, 7.6f, stroke)
                canvas.drawLine(12f, 8.8f, 12f, 12.6f, stroke)
                canvas.drawLine(12f, 12.6f, 15.2f, 14.6f, stroke)
                canvas.drawLine(9.5f, 2.8f, 14.5f, 2.8f, stroke)
            }
            BlockGoalKind.APP_TIME -> {
                // Crisp hourglass glyph
                canvas.drawLine(6.5f, 4f, 17.5f, 4f, stroke)
                canvas.drawLine(6.5f, 20f, 17.5f, 20f, stroke)
                val p = Path().apply {
                    moveTo(7.5f, 4f)
                    lineTo(7.5f, 8.2f)
                    lineTo(12f, 12f)
                    lineTo(16.5f, 8.2f)
                    lineTo(16.5f, 4f)
                }
                canvas.drawPath(p, stroke)
                val b = Path().apply {
                    moveTo(7.5f, 20f)
                    lineTo(7.5f, 15.8f)
                    lineTo(12f, 12f)
                    lineTo(16.5f, 15.8f)
                    lineTo(16.5f, 20f)
                }
                canvas.drawPath(b, stroke)
            }
        }

        canvas.restore()
    }

    data class LimitBarSpec(
        val packageName: String,
        val progress: Float,
        val themeColorInt: Int,
        val isActive: Boolean
    )

    /**
     * Renders the top-right status/usage pill for the 2x2 App Limit widget (strict cap: <= 160x52 px).
     * Pure Canvas Bitmap so RemoteViews never needs tints or custom background drawables.
     */
    fun renderLimitUsedPillBitmap(
        context: Context,
        labelText: String,
        accentColorInt: Int,
        isAlert: Boolean,
        isPaused: Boolean,
        widthDp: Float = 68f,
        heightDp: Float = 22f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(48f)
        val safeH = heightDp.coerceAtLeast(18f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 160 * 52,
            maxWidthPx = 160,
            maxHeightPx = 52,
            minWidthPx = 88,
            minHeightPx = 32
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val opaqueAccent = accentColorInt or 0xFF000000.toInt()

        val fillColor: Int
        val borderColor: Int
        val textColor: Int
        when {
            isAlert -> {
                fillColor = Color.parseColor("#2AE5534B")
                borderColor = Color.parseColor("#88E5534B")
                textColor = Color.parseColor("#FF7A72")
            }
            isPaused -> {
                fillColor = Color.parseColor("#1E1E24")
                borderColor = Color.parseColor("#26FFFFFF")
                textColor = Color.parseColor("#9A9AA2")
            }
            else -> {
                fillColor = ColorUtils.setAlphaComponent(opaqueAccent, 42)
                borderColor = ColorUtils.setAlphaComponent(opaqueAccent, 110)
                textColor = ColorUtils.blendARGB(opaqueAccent, Color.WHITE, 0.35f)
            }
        }

        val strokeW = (1f * scale).coerceIn(1.2f, 2.2f)
        val half = strokeW / 2f
        val pillRect = RectF(half, half, w - half, h - half)
        val cornerR = h / 2f

        canvas.drawRoundRect(
            pillRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = fillColor
            }
        )
        canvas.drawRoundRect(
            pillRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = borderColor
            }
        )

        val maxTextW = w * 0.84f
        var textSize = (h * 0.44f).coerceIn(10f, 22f)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
            this.textSize = textSize
            textAlign = Paint.Align.CENTER
        }
        val measured = textPaint.measureText(labelText)
        if (measured > maxTextW && measured > 0f) {
            textSize = (textSize * (maxTextW / measured)).coerceAtLeast(9f)
            textPaint.textSize = textSize
        }
        val fm = textPaint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(labelText, w / 2f, baseline, textPaint)

        return bitmap
    }

    /**
     * Renders the thick glowing solid-color horizontal capsule progress bar for the 2x2 App Limit widget.
     * Reserves explicit inner glow bleed padding on all 4 sides so outer glows never hard-clip.
     * Strict cap: <= 280x96 px. ZERO axis numbers, ZERO multi-color gradients.
     */
    fun renderLimitThickHorizontalBarBitmap(
        context: Context,
        progress: Float,
        themeColorInt: Int,
        isActive: Boolean,
        widthDp: Float = 124f,
        heightDp: Float = 42f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(80f)
        val safeH = heightDp.coerceAtLeast(28f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 280 * 96,
            maxWidthPx = 280,
            maxHeightPx = 96,
            minWidthPx = 140,
            minHeightPx = 48
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val glowPad = (h * 0.16f).coerceIn(4f, 12f)
        val trackRect = RectF(glowPad, glowPad, w - glowPad, h - glowPad)
        val trackR = trackRect.height() * 0.30f
        val strokeW = (1f * scale).coerceIn(1.2f, 2.2f)

        // Recessed matte track
        canvas.drawRoundRect(
            trackRect,
            trackR,
            trackR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#1CFFFFFF")
            }
        )
        canvas.drawRoundRect(
            trackRect,
            trackR,
            trackR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = Color.parseColor("#2EFFFFFF")
            }
        )

        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val fillW = (trackRect.width() * clamped)
                .coerceAtLeast(trackR * 1.4f)
                .coerceAtMost(trackRect.width())
            val fillRect = RectF(trackRect.left, trackRect.top, trackRect.left + fillW, trackRect.bottom)
            val opaqueColor = themeColorInt or 0xFF000000.toInt()
            val baseColor = if (isActive) opaqueColor else ColorUtils.setAlphaComponent(opaqueColor, 110)

            // Soft same-color ambient glow strictly inside reserved glowPad
            if (isActive) {
                val outerBlurR = (glowPad * 0.80f).coerceAtLeast(2.5f)
                canvas.drawRoundRect(
                    fillRect,
                    trackR,
                    trackR,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = ColorUtils.setAlphaComponent(opaqueColor, (0.42f * 255f).roundToInt())
                        maskFilter = BlurMaskFilter(outerBlurR, BlurMaskFilter.Blur.NORMAL)
                    }
                )
                val innerBlurR = (glowPad * 0.38f).coerceAtLeast(1.5f)
                canvas.drawRoundRect(
                    fillRect,
                    trackR,
                    trackR,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = ColorUtils.setAlphaComponent(opaqueColor, (0.34f * 255f).roundToInt())
                        maskFilter = BlurMaskFilter(innerBlurR, BlurMaskFilter.Blur.NORMAL)
                    }
                )
            }

            // Crisp solid theme-color capsule fill (zero multi-color gradient)
            canvas.drawRoundRect(
                fillRect,
                trackR,
                trackR,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = baseColor
                }
            )

            // Subtle 6% white inner top highlight hairline for matte-lit richness
            val rimInset = strokeW * 0.7f
            val innerRect = RectF(
                fillRect.left + rimInset,
                fillRect.top + rimInset,
                fillRect.right - rimInset,
                fillRect.bottom - rimInset
            )
            if (innerRect.width() > 2f && innerRect.height() > 2f) {
                canvas.drawRoundRect(
                    innerRect,
                    (trackR - rimInset).coerceAtLeast(1f),
                    (trackR - rimInset).coerceAtLeast(1f),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = (0.9f * scale).coerceIn(1f, 1.8f)
                        color = ColorUtils.setAlphaComponent(Color.WHITE, (0.06f * 255f).roundToInt())
                    }
                )
            }
        }

        return bitmap
    }

    /**
     * Renders the entire right-hand vertical bar panel for 3x2 (1-2 bars) and 4x2 (1-3 bars)
     * as one aspect-matched Canvas Bitmap so app logos stay pixel-centered directly above each bar.
     * Strict cap: <= 280x220 px, maxPixels = 48_000. ZERO axis numbers, ZERO multi-color gradients.
     */
    fun renderLimitVerticalBarsBitmap(
        context: Context,
        bars: List<LimitBarSpec>,
        panelWidthDp: Float,
        panelHeightDp: Float
    ): Bitmap {
        val safeW = panelWidthDp.coerceAtLeast(60f)
        val safeH = panelHeightDp.coerceAtLeast(70f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 48_000,
            maxWidthPx = 280,
            maxHeightPx = 220,
            minWidthPx = 100,
            minHeightPx = 100
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (bars.isEmpty()) return bitmap

        val count = bars.size.coerceIn(1, 3)
        val displayBars = bars.take(count)

        val glowPad = (min(w, h) * 0.055f).coerceIn(5f, 12f)
        val iconSize = (h * (if (count <= 2) 0.175f else 0.165f)).roundToInt().coerceIn(22, 42)
        val iconTopY = glowPad * 0.45f
        val iconToBarGap = (h * 0.055f).coerceIn(5f, 12f)

        val trackTopY = iconTopY + iconSize + iconToBarGap
        val trackBottomY = h - glowPad
        val trackHeight = (trackBottomY - trackTopY).coerceAtLeast(36f)

        val gap: Float
        val barW: Float
        when (count) {
            1 -> {
                gap = 0f
                barW = min(w * 0.44f, trackHeight * 0.42f)
            }
            2 -> {
                gap = (w * 0.11f).coerceAtLeast(glowPad * 1.4f)
                barW = min((w - glowPad * 2f - gap) / 2f, trackHeight * 0.36f)
            }
            else -> {
                gap = (w * 0.075f).coerceAtLeast(glowPad * 1.25f)
                barW = min((w - glowPad * 2f - gap * 2f) / 3f, trackHeight * 0.31f)
            }
        }
        val cornerR = barW * 0.32f
        val totalRowW = count * barW + (count - 1) * gap
        val startX = (w - totalRowW) / 2f
        val strokeW = (1f * scale).coerceIn(1.2f, 2.2f)

        val trackFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#1CFFFFFF")
        }
        val trackStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            color = Color.parseColor("#2EFFFFFF")
        }
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#1CFFFFFF")
        }
        val placeholderStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            color = Color.parseColor("#2EFFFFFF")
        }

        displayBars.forEachIndexed { idx, bar ->
            val cx = startX + idx * (barW + gap) + barW / 2f

            // App logo centered directly above vertical bar
            val iconX = cx - iconSize / 2f
            val rawIcon = loadAppIconBitmap(context, bar.packageName, iconSize)
            if (rawIcon != null) {
                val rounded = roundBitmapCorners(rawIcon, iconSize, iconSize * 0.24f)
                canvas.drawBitmap(rounded, iconX, iconTopY, null)
            } else {
                val phRect = RectF(iconX, iconTopY, iconX + iconSize, iconTopY + iconSize)
                val phR = iconSize * 0.24f
                canvas.drawRoundRect(phRect, phR, phR, placeholderPaint)
                canvas.drawRoundRect(phRect, phR, phR, placeholderStrokePaint)
            }

            // Vertical recessed matte track
            val trackRect = RectF(cx - barW / 2f, trackTopY, cx + barW / 2f, trackBottomY)
            canvas.drawRoundRect(trackRect, cornerR, cornerR, trackFillPaint)
            canvas.drawRoundRect(trackRect, cornerR, cornerR, trackStrokePaint)

            // Bottom-up solid theme-color glowing fill
            val clamped = bar.progress.coerceIn(0f, 1f)
            if (clamped > 0.005f) {
                val fillH = (trackHeight * clamped)
                    .coerceAtLeast(cornerR * 1.5f)
                    .coerceAtMost(trackHeight)
                val fillRect = RectF(
                    trackRect.left,
                    trackRect.bottom - fillH,
                    trackRect.right,
                    trackRect.bottom
                )
                val opaqueColor = bar.themeColorInt or 0xFF000000.toInt()
                val baseColor = if (bar.isActive) {
                    opaqueColor
                } else {
                    ColorUtils.setAlphaComponent(opaqueColor, 110)
                }

                if (bar.isActive) {
                    val outerBlurR = (glowPad * 0.78f).coerceAtLeast(2.2f)
                    canvas.drawRoundRect(
                        fillRect,
                        cornerR,
                        cornerR,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = ColorUtils.setAlphaComponent(opaqueColor, (0.44f * 255f).roundToInt())
                            maskFilter = BlurMaskFilter(outerBlurR, BlurMaskFilter.Blur.NORMAL)
                        }
                    )
                    val innerBlurR = (glowPad * 0.36f).coerceAtLeast(1.4f)
                    canvas.drawRoundRect(
                        fillRect,
                        cornerR,
                        cornerR,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = ColorUtils.setAlphaComponent(opaqueColor, (0.34f * 255f).roundToInt())
                            maskFilter = BlurMaskFilter(innerBlurR, BlurMaskFilter.Blur.NORMAL)
                        }
                    )
                }

                // Solid theme-color body (zero gradient)
                canvas.drawRoundRect(
                    fillRect,
                    cornerR,
                    cornerR,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = baseColor
                    }
                )

                // Whisper-subtle 6% white inner rim for matte-lit richness
                val rimInset = strokeW * 0.65f
                val innerRect = RectF(
                    fillRect.left + rimInset,
                    fillRect.top + rimInset,
                    fillRect.right - rimInset,
                    fillRect.bottom - rimInset
                )
                if (innerRect.width() > 2f && innerRect.height() > 2f) {
                    canvas.drawRoundRect(
                        innerRect,
                        (cornerR - rimInset).coerceAtLeast(1f),
                        (cornerR - rimInset).coerceAtLeast(1f),
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = (0.85f * scale).coerceIn(1f, 1.6f)
                            color = ColorUtils.setAlphaComponent(Color.WHITE, (0.06f * 255f).roundToInt())
                        }
                    )
                }
            }
        }

        return bitmap
    }

    private val TIMER_AMBER_START = Color.parseColor("#F2A365")
    private val TIMER_AMBER_END = Color.parseColor("#E86F51")
    private val TIMER_GREEN_DONE = Color.parseColor("#34C759")

    /**
     * Renders the curved rotating 1..60m dial for the 2x2 Independent Focus Timer widget.
     * Strict cap: <= 300x136 px. Pure Canvas Bitmap with zero RemoteViews tints.
     */
    fun renderTimerCurvedDialBitmap(
        context: Context,
        remainingMinutes: Float,
        maxMinutes: Float = 60f,
        isComplete: Boolean,
        widthDp: Float = 140f,
        heightDp: Float = 62f
    ): Bitmap {
        val safeW = widthDp.coerceAtLeast(96f)
        val safeH = heightDp.coerceAtLeast(44f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeW,
            heightDp = safeH,
            maxPixels = 300 * 136,
            maxWidthPx = 300,
            maxHeightPx = 136,
            minWidthPx = 140,
            minHeightPx = 62
        )
        val scale = min(w.toFloat() / safeW, h.toFloat() / safeH)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accentStart = if (isComplete) TIMER_GREEN_DONE else TIMER_AMBER_START
        val accentEnd = if (isComplete) ColorUtils.blendARGB(TIMER_GREEN_DONE, Color.parseColor("#1E9E43"), 0.5f) else TIMER_AMBER_END

        val cx = w / 2f
        val cy = h + w * 0.56f
        val radius = w * 0.72f
        val bandThickness = (h * 0.28f).coerceIn(10f, 38f)
        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        // Full visible edge-to-edge track sweep slightly wider than 232..308 so arcs bleed cleanly off edges
        val trackStartDeg = 224f
        val trackSweepDeg = 92f // 224 -> 316
        val pinAngleDeg = 270f
        val halfSpanDeg = 46f // 224 -> 270 and 270 -> 316

        // Right-side (and full base) dark matte recessed curved track
        canvas.drawArc(
            oval,
            trackStartDeg,
            trackSweepDeg,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = bandThickness
                strokeCap = Paint.Cap.BUTT
                color = Color.parseColor("#22FFFFFF")
            }
        )

        val safeMax = maxMinutes.coerceAtLeast(1f)
        val clampedMins = remainingMinutes.coerceIn(0f, safeMax)
        val ratio = if (isComplete) 1f else (clampedMins / safeMax).coerceIn(0f, 1f)
        val fillSweepDeg = if (ratio > 0.005f) {
            (halfSpanDeg * ratio).coerceAtLeast(3.5f).coerceAtMost(halfSpanDeg)
        } else {
            0f
        }
        val fillStartDeg = pinAngleDeg - fillSweepDeg

        if (fillSweepDeg > 0f) {
            val capHalfAngleDeg = Math.toDegrees((bandThickness / 2f / radius).toDouble()).toFloat()
            val arcRightEnd = pinAngleDeg - (capHalfAngleDeg * 0.85f).coerceAtMost(fillSweepDeg * 0.45f)
            val drawStart = (fillStartDeg - 2f).coerceAtLeast(218f)
            val drawSweep = (arcRightEnd - drawStart).coerceAtLeast(1f)

            // Soft concentric warm amber outer glow (24% and 12% alpha)
            canvas.drawArc(
                oval,
                drawStart,
                drawSweep,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = bandThickness * 1.85f
                    strokeCap = Paint.Cap.ROUND
                    color = ColorUtils.setAlphaComponent(accentStart, (0.12f * 255f).roundToInt())
                    maskFilter = BlurMaskFilter((bandThickness * 0.45f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                }
            )
            canvas.drawArc(
                oval,
                drawStart,
                drawSweep,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = bandThickness * 1.32f
                    strokeCap = Paint.Cap.ROUND
                    color = ColorUtils.setAlphaComponent(accentStart, (0.24f * 255f).roundToInt())
                    maskFilter = BlurMaskFilter((bandThickness * 0.24f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
                }
            )

            // Main vibrant glowing amber arc (#F2A365 -> #E86F51) with rounded end cap at center pin
            val arcGradient = LinearGradient(
                0f,
                cy - radius,
                cx,
                cy - radius,
                accentEnd,
                accentStart,
                Shader.TileMode.CLAMP
            )
            canvas.drawArc(
                oval,
                drawStart,
                drawSweep,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = bandThickness
                    strokeCap = Paint.Cap.ROUND
                    shader = arcGradient
                }
            )
        }

        // Rotating radial tick marks moving past the fixed 270° center pin
        val degPerMinute = 2.6f
        val minVisibleM = kotlin.math.floor(clampedMins - (halfSpanDeg / degPerMinute) - 1f).toInt()
        val maxVisibleM = kotlin.math.ceil(clampedMins + (halfSpanDeg / degPerMinute) + 1f).toInt()
        val majorLen = bandThickness * 0.48f
        val minorLen = bandThickness * 0.28f
        val majorStroke = (1.6f * scale).coerceIn(1.5f, 3.0f)
        val minorStroke = (1.0f * scale).coerceIn(1.0f, 1.8f)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        for (m in minVisibleM..maxVisibleM) {
            val angleDeg = pinAngleDeg + (m - clampedMins) * degPerMinute
            if (angleDeg < trackStartDeg || angleDeg > trackStartDeg + trackSweepDeg) continue
            // Leave tiny breathing gap right under the fixed pin stem
            if (kotlin.math.abs(angleDeg - pinAngleDeg) < 0.85f) continue

            val rad = Math.toRadians(angleDeg.toDouble())
            val cos = kotlin.math.cos(rad).toFloat()
            val sin = kotlin.math.sin(rad).toFloat()
            val isMajor = ((m % 5) + 5) % 5 == 0
            val insideFill = fillSweepDeg > 0f && angleDeg >= fillStartDeg && angleDeg <= pinAngleDeg

            val len = if (isMajor) majorLen else minorLen
            val rInner = radius - len / 2f
            val rOuter = radius + len / 2f

            tickPaint.strokeWidth = if (isMajor) majorStroke else minorStroke
            tickPaint.color = when {
                insideFill && isMajor -> Color.argb(0xDD, 255, 255, 255)
                insideFill -> Color.argb(0x6E, 255, 255, 255)
                isMajor -> Color.parseColor("#B0B0B8")
                else -> Color.parseColor("#4A4A52")
            }

            canvas.drawLine(
                cx + cos * rInner,
                cy + sin * rInner,
                cx + cos * rOuter,
                cy + sin * rOuter,
                tickPaint
            )
        }

        // Fixed Center Pointer Pin at x = w / 2f (downward triangle + vertical stem through band)
        val pinTopY = (2f * scale).coerceIn(2f, 8f)
        val triH = (5f * scale).coerceIn(5f, 12f)
        val triHalfW = (4.2f * scale).coerceIn(4f, 10f)
        val bandBottomY = (cy - radius) + bandThickness * 0.62f

        val triPath = Path().apply {
            moveTo(cx - triHalfW, pinTopY)
            lineTo(cx + triHalfW, pinTopY)
            lineTo(cx, pinTopY + triH)
            close()
        }
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = accentStart
        }
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.8f * scale).coerceIn(1.8f, 3.6f)
            strokeCap = Paint.Cap.ROUND
            color = accentStart
        }
        canvas.drawLine(cx, pinTopY + triH * 0.65f, cx, bandBottomY, stemPaint)
        canvas.drawPath(triPath, pinPaint)

        return bitmap
    }

    /**
     * Renders the dark matte circular Play/Pause button for the 2x2 Timer widget (strict cap: <= 96x96 px).
     */
    fun renderTimerCircleButtonBitmap(
        context: Context,
        isRunning: Boolean,
        sizeDp: Float = 40f
    ): Bitmap {
        val px = dpToPx(context, sizeDp).roundToInt().coerceIn(56, MAX_ICON_PX)
        val scale = px.toFloat() / sizeDp.coerceAtLeast(24f)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokeW = (1f * scale).coerceIn(1.2f, 2.4f)
        val radius = (px - strokeW) / 2f
        val cx = px / 2f
        val cy = px / 2f

        canvas.drawCircle(
            cx,
            cy,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#1C1C22")
            }
        )
        canvas.drawCircle(
            cx,
            cy,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = Color.parseColor("#2AFFFFFF")
            }
        )

        drawTimerPlayPauseGlyph(
            canvas = canvas,
            cx = cx,
            cy = cy,
            glyphRadius = px * 0.165f,
            isRunning = isRunning,
            color = Color.WHITE
        )

        return bitmap
    }

    /**
     * Renders the entire right-hand warm-amber rounded-square glowing progress ring panel
     * with centered pitch-black Play/Pause circle button for 3x2 and 4x2 Timer widgets.
     * Strict cap: <= 220x220 px, maxPixels = 42_000.
     */
    fun renderTimerRightRingPanelBitmap(
        context: Context,
        remainingFraction: Float,
        isRunning: Boolean,
        isComplete: Boolean,
        sizeDp: Float = 108f
    ): Bitmap {
        val safeDp = sizeDp.coerceAtLeast(64f)
        val (w, h) = scaledBitmapSize(
            context = context,
            widthDp = safeDp,
            heightDp = safeDp,
            maxPixels = 42_000,
            maxWidthPx = 220,
            maxHeightPx = 220,
            minWidthPx = 112,
            minHeightPx = 112
        )
        val size = min(w, h).toFloat()
        val scale = size / safeDp
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = w / 2f
        val cy = h / 2f
        val accentBase = if (isComplete) TIMER_GREEN_DONE else TIMER_AMBER_START
        val accentBright = ColorUtils.blendARGB(accentBase, Color.parseColor("#FFD099"), if (isComplete) 0.18f else 0.34f)

        // Rounded-square tinted matte glass container
        val strokeW = (1f * scale).coerceIn(1.2f, 2.2f)
        val halfBox = size / 2f - strokeW / 2f - 1f
        val boxRect = RectF(cx - halfBox, cy - halfBox, cx + halfBox, cy + halfBox)
        val cornerR = size * 0.20f

        val baseMatte = Color.parseColor("#161412")
        val fillColor = ColorUtils.compositeColors(
            ColorUtils.setAlphaComponent(accentBase, 38),
            baseMatte
        )
        val borderColor = ColorUtils.setAlphaComponent(accentBase, 82)

        canvas.drawRoundRect(
            boxRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = fillColor
            }
        )
        canvas.drawRoundRect(
            boxRect,
            cornerR,
            cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = borderColor
            }
        )

        // Thick glowing circular progress ring
        val ringRadius = size * 0.34f
        val ringStroke = size * 0.105f
        val oval = RectF(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)

        canvas.drawCircle(
            cx,
            cy,
            ringRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = ringStroke
                color = Color.parseColor("#26FFFFFF")
            }
        )

        val clamped = if (isComplete) 1f else remainingFraction.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val sweep = (360f * clamped).coerceAtMost(360f)
            // 2 soft concentric outer glow arcs
            canvas.drawArc(
                oval,
                -90f,
                sweep,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = ringStroke * 1.9f
                    strokeCap = Paint.Cap.ROUND
                    color = ColorUtils.setAlphaComponent(accentBase, (0.16f * 255f).roundToInt())
                    maskFilter = BlurMaskFilter((ringStroke * 0.42f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                }
            )
            canvas.drawArc(
                oval,
                -90f,
                sweep,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = ringStroke * 1.4f
                    strokeCap = Paint.Cap.ROUND
                    color = ColorUtils.setAlphaComponent(accentBase, (0.28f * 255f).roundToInt())
                    maskFilter = BlurMaskFilter((ringStroke * 0.22f).coerceAtLeast(1.4f), BlurMaskFilter.Blur.NORMAL)
                }
            )
            // Crisp main arc
            canvas.drawArc(
                oval,
                -90f,
                sweep,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = ringStroke
                    strokeCap = Paint.Cap.ROUND
                    color = accentBright
                }
            )
        }

        // Center pitch-black circle button + pure white Play/Pause glyph
        val centerRadius = size * 0.22f
        canvas.drawCircle(
            cx,
            cy,
            centerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#0A0A0C")
            }
        )
        drawTimerPlayPauseGlyph(
            canvas = canvas,
            cx = cx,
            cy = cy,
            glyphRadius = centerRadius * 0.44f,
            isRunning = isRunning,
            color = Color.WHITE
        )

        return bitmap
    }

    private fun drawTimerPlayPauseGlyph(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        glyphRadius: Float,
        isRunning: Boolean,
        color: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        if (isRunning) {
            val barW = (glyphRadius * 0.56f).coerceAtLeast(2.2f)
            val barH = (glyphRadius * 1.78f).coerceAtLeast(6f)
            val gap = (glyphRadius * 0.46f).coerceAtLeast(2f)
            val r = barW / 2f
            canvas.drawRoundRect(
                RectF(cx - gap / 2f - barW, cy - barH / 2f, cx - gap / 2f, cy + barH / 2f),
                r, r, paint
            )
            canvas.drawRoundRect(
                RectF(cx + gap / 2f, cy - barH / 2f, cx + gap / 2f + barW, cy + barH / 2f),
                r, r, paint
            )
        } else {
            val h = glyphRadius * 1.85f
            val w = glyphRadius * 1.55f
            // Slight optical shift right so the triangle feels dead-center inside a circle
            val leftX = cx - w * 0.40f
            val path = Path().apply {
                moveTo(leftX, cy - h / 2f)
                lineTo(leftX + w, cy)
                lineTo(leftX, cy + h / 2f)
                close()
            }
            paint.strokeJoin = Paint.Join.ROUND
            paint.pathEffect = android.graphics.CornerPathEffect((glyphRadius * 0.24f).coerceAtLeast(1.2f))
            canvas.drawPath(path, paint)
        }
    }
}
