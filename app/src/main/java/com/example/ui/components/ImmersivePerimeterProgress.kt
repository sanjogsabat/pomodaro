package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.PomodoroPhase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ImmersivePerimeterProgress(
    isImmersive: Boolean,
    progress: Float,
    phase: PomodoroPhase,
    modifier: Modifier = Modifier,
    numStripes: Int = 96,
    insetPadding: Dp = 10.dp,
    stripeLength: Dp = 11.dp,
    stripeThickness: Dp = 2.5.dp,
    cornerRadius: Dp = 36.dp
) {
    val smoothEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val alphaAnim by animateFloatAsState(
        targetValue = if (isImmersive) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = smoothEasing),
        label = "perimeter_stripes_alpha"
    )

    if (alphaAnim <= 0.001f) return

    val activeColor = when (phase) {
        PomodoroPhase.FOCUS -> Color(0xFFFF3344)
        PomodoroPhase.SHORT_BREAK -> Color(0xFF00D4FF)
        PomodoroPhase.LONG_BREAK -> Color(0xFF00FF66)
    }
    val depletedColor = Color(0xFF26262A) // Dull dark grey

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaAnim }
    ) {
        val w = size.width
        val h = size.height

        val inset = insetPadding.toPx()
        val len = stripeLength.toPx()
        val strokeW = stripeThickness.toPx()
        val r = cornerRadius.toPx().coerceAtMost(minOf(w, h) / 4f)

        // Center line of the tick marks:
        // Outer tip is at `inset`, inner tip is at `inset + len`
        val refInset = inset + len / 2f

        val left = refInset
        val top = refInset
        val right = w - refInset
        val bottom = h - refInset

        val rectW = right - left
        val rectH = bottom - top

        if (rectW <= 0f || rectH <= 0f) return@Canvas

        val seg1 = (rectW / 2f) - r
        val seg2 = (PI.toFloat() / 2f) * r
        val seg3 = rectH - 2f * r
        val seg4 = (PI.toFloat() / 2f) * r
        val seg5 = rectW - 2f * r
        val seg6 = (PI.toFloat() / 2f) * r
        val seg7 = rectH - 2f * r
        val seg8 = (PI.toFloat() / 2f) * r
        val seg9 = (rectW / 2f) - r

        val totalPerimeter = seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7 + seg8 + seg9

        val cTopRight = Offset(right - r, top + r)
        val cBottomRight = Offset(right - r, bottom - r)
        val cBottomLeft = Offset(left + r, bottom - r)
        val cTopLeft = Offset(left + r, top + r)

        val clampedProgress = progress.coerceIn(0f, 1f)

        for (i in 0 until numStripes) {
            val d = (i.toFloat() / numStripes.toFloat()) * totalPerimeter

            val cx: Float
            val cy: Float
            val nx: Float
            val ny: Float

            when {
                d < seg1 -> {
                    // Top edge right half
                    val t = d
                    cx = left + (rectW / 2f) + t
                    cy = top
                    nx = 0f
                    ny = 1f
                }
                d < seg1 + seg2 -> {
                    // Top-right corner
                    val t = d - seg1
                    val fraction = t / seg2
                    val theta = (-PI / 2f) + fraction * (PI / 2f)
                    val cosT = cos(theta).toFloat()
                    val sinT = sin(theta).toFloat()
                    cx = cTopRight.x + r * cosT
                    cy = cTopRight.y + r * sinT
                    nx = -cosT
                    ny = -sinT
                }
                d < seg1 + seg2 + seg3 -> {
                    // Right edge
                    val t = d - (seg1 + seg2)
                    cx = right
                    cy = top + r + t
                    nx = -1f
                    ny = 0f
                }
                d < seg1 + seg2 + seg3 + seg4 -> {
                    // Bottom-right corner
                    val t = d - (seg1 + seg2 + seg3)
                    val fraction = t / seg4
                    val theta = 0f + fraction * (PI / 2f)
                    val cosT = cos(theta).toFloat()
                    val sinT = sin(theta).toFloat()
                    cx = cBottomRight.x + r * cosT
                    cy = cBottomRight.y + r * sinT
                    nx = -cosT
                    ny = -sinT
                }
                d < seg1 + seg2 + seg3 + seg4 + seg5 -> {
                    // Bottom edge
                    val t = d - (seg1 + seg2 + seg3 + seg4)
                    cx = right - r - t
                    cy = bottom
                    nx = 0f
                    ny = -1f
                }
                d < seg1 + seg2 + seg3 + seg4 + seg5 + seg6 -> {
                    // Bottom-left corner
                    val t = d - (seg1 + seg2 + seg3 + seg4 + seg5)
                    val fraction = t / seg6
                    val theta = (PI / 2f) + fraction * (PI / 2f)
                    val cosT = cos(theta).toFloat()
                    val sinT = sin(theta).toFloat()
                    cx = cBottomLeft.x + r * cosT
                    cy = cBottomLeft.y + r * sinT
                    nx = -cosT
                    ny = -sinT
                }
                d < seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7 -> {
                    // Left edge
                    val t = d - (seg1 + seg2 + seg3 + seg4 + seg5 + seg6)
                    cx = left
                    cy = bottom - r - t
                    nx = 1f
                    ny = 0f
                }
                d < seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7 + seg8 -> {
                    // Top-left corner
                    val t = d - (seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7)
                    val fraction = t / seg8
                    val theta = PI.toFloat() + fraction * (PI / 2f)
                    val cosT = cos(theta).toFloat()
                    val sinT = sin(theta).toFloat()
                    cx = cTopLeft.x + r * cosT
                    cy = cTopLeft.y + r * sinT
                    nx = -cosT
                    ny = -sinT
                }
                else -> {
                    // Top edge left half
                    val t = d - (seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7 + seg8)
                    cx = left + r + t
                    cy = top
                    nx = 0f
                    ny = 1f
                }
            }

            // Normal line extends from outer tip to inner tip
            val pStart = Offset(cx - (len / 2f) * nx, cy - (len / 2f) * ny)
            val pEnd = Offset(cx + (len / 2f) * nx, cy + (len / 2f) * ny)

            val stripeFraction = i.toFloat() / numStripes.toFloat()
            val nextStripeFraction = (i + 1).toFloat() / numStripes.toFloat()

            val stripeColor = when {
                clampedProgress >= nextStripeFraction -> depletedColor
                clampedProgress <= stripeFraction -> activeColor
                else -> {
                    val t = (clampedProgress - stripeFraction) * numStripes.toFloat()
                    lerp(activeColor, depletedColor, t.coerceIn(0f, 1f))
                }
            }

            drawLine(
                color = stripeColor,
                start = pStart,
                end = pEnd,
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}
