package com.example.widget

import android.graphics.BlurMaskFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.haptics.TactileHaptics
import com.example.ui.components.RollingOdometerText
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Translucent matte-glass overlay triggered when tapping the Independent Focus Timer widget's
 * time digits or curved dial center. Features the app's per-digit vertical flipping animation
 * and a 120Hz interactive curved rotating amber dial scrubber (1..60m).
 * Completely isolated from Window 0 / Window 1 Pomodoro timer state.
 */
class QuickTimerEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialState = IndependentTimerStore.readState(applicationContext)
        val initialMinutes = (initialState.totalMs / 60_000L).toInt().coerceIn(1, 60)

        setContent {
            MyApplicationTheme(isLightMode = false) {
                val view = LocalView.current
                var minutes by remember { mutableIntStateOf(initialMinutes) }
                var rawScrubMinutes by remember { mutableFloatStateOf(initialMinutes.toFloat()) }
                var isDragging by remember { mutableStateOf(false) }

                val animatedScrubMinutes by animateFloatAsState(
                    targetValue = if (isDragging) rawScrubMinutes else minutes.toFloat(),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "timer_dial_snap"
                )
                val dialMinutes = if (isDragging) rawScrubMinutes else animatedScrubMinutes

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { finish() }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 340.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xF016171A),
                                        Color(0xF4101114)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(top = 22.dp, bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "TIMER DURATION",
                            color = Color(0xFF8A8A92),
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.2.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Exact per-digit vertical flipping/rolling animation from Window 1 shared components
                        RollingOdometerText(
                            text = "%02d:00".format(minutes),
                            color = Color(0xFFF5F5F7),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppTheme.fontFamily,
                            modifier = Modifier.testTag("quick_timer_readout")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Interactive 120Hz Curved Rotating Dial Scrubber (edge-to-edge inside card)
                        val pxPerMinute = with(LocalDensity.current) { 10.dp.toPx() }
                        CurvedTimerDialScrubber(
                            currentMinutes = dialMinutes,
                            maxMinutes = 60f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(98.dp)
                                .pointerInput(pxPerMinute) {
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            isDragging = true
                                            rawScrubMinutes = minutes.toFloat()
                                        },
                                        onDragEnd = {
                                            isDragging = false
                                            val snapped = rawScrubMinutes.roundToInt().coerceIn(1, 60)
                                            minutes = snapped
                                            rawScrubMinutes = snapped.toFloat()
                                        },
                                        onDragCancel = {
                                            isDragging = false
                                            val snapped = rawScrubMinutes.roundToInt().coerceIn(1, 60)
                                            minutes = snapped
                                            rawScrubMinutes = snapped.toFloat()
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            val next = (rawScrubMinutes - dragAmount / pxPerMinute)
                                                .coerceIn(1f, 60f)
                                            rawScrubMinutes = next
                                            val rounded = next.roundToInt().coerceIn(1, 60)
                                            if (rounded != minutes) {
                                                minutes = rounded
                                                TactileHaptics.lightTick(view)
                                            }
                                        }
                                    )
                                }
                                .testTag("quick_timer_curved_dial")
                        )

                        Text(
                            text = "Slide to adjust · 1–60 min",
                            color = Color(0xFF7A7A82),
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { finish() },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF1C1C22))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                                    .testTag("quick_timer_cancel")
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = Color(0xFFD0D0D8),
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Button(
                                onClick = {
                                    IndependentTimerStore.setDurationMinutes(applicationContext, minutes)
                                    WidgetUpdateManager.updateAllTimerWidgets(applicationContext)
                                    finish()
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF2A365),
                                    contentColor = Color(0xFF0A0A0C)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("quick_timer_save")
                            ) {
                                Text(
                                    text = "Set Timer",
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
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
private fun CurvedTimerDialScrubber(
    currentMinutes: Float,
    maxMinutes: Float,
    modifier: Modifier = Modifier
) {
    val amberStart = remember { Color(0xFFF2A365) }
    val amberEnd = remember { Color(0xFFE86F51) }
    val trackColor = remember { Color(0x22FFFFFF) }
    val majorGrey = remember { Color(0xFFB0B0B8) }
    val minorGrey = remember { Color(0xFF4A4A52) }
    val glowPaintOuter = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            color = android.graphics.Color.argb(34, 242, 163, 101)
            maskFilter = BlurMaskFilter(24f, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val glowPaintInner = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            color = android.graphics.Color.argb(66, 242, 163, 101)
            maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h + w * 0.56f
        val radius = w * 0.72f
        val bandThickness = (h * 0.28f).coerceAtLeast(18f)
        val topLeft = Offset(cx - radius, cy - radius)
        val arcSize = Size(radius * 2f, radius * 2f)

        val trackStartDeg = 224f
        val trackSweepDeg = 92f
        val pinAngleDeg = 270f
        val halfSpanDeg = 46f

        // Base recessed curved track
        drawArc(
            color = trackColor,
            startAngle = trackStartDeg,
            sweepAngle = trackSweepDeg,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = bandThickness, cap = StrokeCap.Butt)
        )

        val ratio = (currentMinutes / maxMinutes.coerceAtLeast(1f)).coerceIn(0f, 1f)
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

            val oval = android.graphics.RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            drawIntoCanvas { canvas ->
                glowPaintOuter.strokeWidth = bandThickness * 1.85f
                canvas.nativeCanvas.drawArc(oval, drawStart, drawSweep, false, glowPaintOuter)
                glowPaintInner.strokeWidth = bandThickness * 1.32f
                canvas.nativeCanvas.drawArc(oval, drawStart, drawSweep, false, glowPaintInner)
            }

            drawArc(
                brush = Brush.horizontalGradient(
                    colors = listOf(amberEnd, amberStart),
                    startX = 0f,
                    endX = cx
                ),
                startAngle = drawStart,
                sweepAngle = drawSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = bandThickness, cap = StrokeCap.Round)
            )
        }

        // Rotating radial tick marks past fixed 270° center pin
        val degPerMinute = 2.6f
        val minVisibleM = floor(currentMinutes - (halfSpanDeg / degPerMinute) - 1f).toInt()
        val maxVisibleM = ceil(currentMinutes + (halfSpanDeg / degPerMinute) + 1f).toInt()
        val majorLen = bandThickness * 0.48f
        val minorLen = bandThickness * 0.28f
        val majorStroke = 2.2.dp.toPx()
        val minorStroke = 1.2.dp.toPx()

        for (m in minVisibleM..maxVisibleM) {
            val angleDeg = pinAngleDeg + (m - currentMinutes) * degPerMinute
            if (angleDeg < trackStartDeg || angleDeg > trackStartDeg + trackSweepDeg) continue
            if (abs(angleDeg - pinAngleDeg) < 0.85f) continue

            val rad = Math.toRadians(angleDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val isMajor = ((m % 5) + 5) % 5 == 0
            val insideFill = fillSweepDeg > 0f && angleDeg >= fillStartDeg && angleDeg <= pinAngleDeg
            val len = if (isMajor) majorLen else minorLen
            val rInner = radius - len / 2f
            val rOuter = radius + len / 2f

            drawLine(
                color = when {
                    insideFill && isMajor -> Color(0xDDFFFFFF)
                    insideFill -> Color(0x6EFFFFFF)
                    isMajor -> majorGrey
                    else -> minorGrey
                },
                start = Offset(cx + cosA * rInner, cy + sinA * rInner),
                end = Offset(cx + cosA * rOuter, cy + sinA * rOuter),
                strokeWidth = if (isMajor) majorStroke else minorStroke,
                cap = StrokeCap.Round
            )
        }

        // Fixed Center Pointer Pin at x = w / 2f
        val pinTopY = 6.dp.toPx()
        val triH = 7.dp.toPx()
        val triHalfW = 5.5.dp.toPx()
        val bandBottomY = (cy - radius) + bandThickness * 0.62f

        val triPath = Path().apply {
            moveTo(cx - triHalfW, pinTopY)
            lineTo(cx + triHalfW, pinTopY)
            lineTo(cx, pinTopY + triH)
            close()
        }
        drawLine(
            color = amberStart,
            start = Offset(cx, pinTopY + triH * 0.65f),
            end = Offset(cx, bandBottomY),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawPath(path = triPath, color = amberStart)
    }
}
