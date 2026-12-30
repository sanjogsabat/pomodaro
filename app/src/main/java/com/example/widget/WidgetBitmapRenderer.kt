package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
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
}
