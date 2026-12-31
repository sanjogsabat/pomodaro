package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp as floatLerp
import com.example.model.PomodoroPhase
import com.example.ui.theme.AppTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable mutable sample struct to guarantee zero per-stripe heap allocations during 60/120fps Canvas draws.
 */
private class MutablePerimeterSample(
    var cx: Float = 0f,
    var cy: Float = 0f,
    var nx: Float = 0f,
    var ny: Float = 0f
)

private fun samplePerimeterInto(
    out: MutablePerimeterSample,
    dRaw: Float,
    totalPerimeter: Float,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    rectW: Float,
    r: Float,
    seg1: Float,
    seg2: Float,
    seg3: Float,
    seg4: Float,
    seg5: Float,
    seg6: Float,
    seg7: Float,
    seg8: Float
) {
    var d = dRaw % totalPerimeter
    if (d < 0f) d += totalPerimeter

    when {
        d < seg1 -> {
            out.cx = left + (rectW / 2f) + d
            out.cy = top
            out.nx = 0f
            out.ny = 1f
        }
        d < seg1 + seg2 -> {
            val fraction = (d - seg1) / seg2.coerceAtLeast(1e-4f)
            val theta = (-PI / 2.0) + fraction * (PI / 2.0)
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            out.cx = (right - r) + r * cosT
            out.cy = (top + r) + r * sinT
            out.nx = -cosT
            out.ny = -sinT
        }
        d < seg1 + seg2 + seg3 -> {
            val t = d - (seg1 + seg2)
            out.cx = right
            out.cy = top + r + t
            out.nx = -1f
            out.ny = 0f
        }
        d < seg1 + seg2 + seg3 + seg4 -> {
            val fraction = (d - (seg1 + seg2 + seg3)) / seg4.coerceAtLeast(1e-4f)
            val theta = fraction * (PI / 2.0)
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            out.cx = (right - r) + r * cosT
            out.cy = (bottom - r) + r * sinT
            out.nx = -cosT
            out.ny = -sinT
        }
        d < seg1 + seg2 + seg3 + seg4 + seg5 -> {
            val t = d - (seg1 + seg2 + seg3 + seg4)
            out.cx = right - r - t
            out.cy = bottom
            out.nx = 0f
            out.ny = -1f
        }
        d < seg1 + seg2 + seg3 + seg4 + seg5 + seg6 -> {
            val fraction = (d - (seg1 + seg2 + seg3 + seg4 + seg5)) / seg6.coerceAtLeast(1e-4f)
            val theta = (PI / 2.0) + fraction * (PI / 2.0)
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            out.cx = (left + r) + r * cosT
            out.cy = (bottom - r) + r * sinT
            out.nx = -cosT
            out.ny = -sinT
        }
        d < seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7 -> {
            val t = d - (seg1 + seg2 + seg3 + seg4 + seg5 + seg6)
            out.cx = left
            out.cy = bottom - r - t
            out.nx = 1f
            out.ny = 0f
        }
        d < seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7 + seg8 -> {
            val fraction = (d - (seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7)) / seg8.coerceAtLeast(1e-4f)
            val theta = PI + fraction * (PI / 2.0)
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            out.cx = (left + r) + r * cosT
            out.cy = (top + r) + r * sinT
            out.nx = -cosT
            out.ny = -sinT
        }
        else -> {
            val t = d - (seg1 + seg2 + seg3 + seg4 + seg5 + seg6 + seg7 + seg8)
            out.cx = left + r + t
            out.cy = top
            out.nx = 0f
            out.ny = 1f
        }
    }
}

/**
 * Symmetric sine ease-in-out: smooth organic acceleration & deceleration with no sluggish dead tails,
 * identical feel going forward (normal -> immersive) and reverse (immersive -> normal).
 */
internal fun immersiveSineInOut(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
    return 0.5f - 0.5f * cos(t * PI.toFloat())
}

/**
 * Tracks the last-colored tick index and smoothly transitions expansion weight from the
 * previous index to the new index whenever a new tick becomes active.
 */
@Immutable
data class ActiveTickTransition(
    val prevIndex: Int = -1,
    val activeIndex: Int = -1,
    val progress: Float = 1f
) {
    fun weightFor(index: Int): Float = when {
        index < 0 -> 0f
        activeIndex == index -> progress
        prevIndex == index -> 1f - progress
        else -> 0f
    }

    fun fillFractionFor(index: Int): Float {
        if (index < 0) return 0f
        if (activeIndex < 0) {
            return if (index == prevIndex) 1f - progress else 0f
        }
        val isForward = activeIndex >= prevIndex
        return when {
            index < activeIndex -> 1f
            index == activeIndex -> if (isForward) progress else 1f
            index == prevIndex && !isForward -> 1f - progress
            else -> 0f
        }
    }
}

@Composable
fun rememberActiveTickTransition(
    targetIndex: Int,
    durationMs: Int = 400
): ActiveTickTransition {
    var prevIndex by remember { mutableIntStateOf(-1) }
    var activeIndex by remember { mutableIntStateOf(targetIndex) }
    val anim = remember { Animatable(1f) }

    LaunchedEffect(targetIndex) {
        if (targetIndex != activeIndex) {
            prevIndex = activeIndex
            activeIndex = targetIndex
            anim.snapTo(0f)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            )
            prevIndex = -1
        }
    }

    return ActiveTickTransition(
        prevIndex = prevIndex,
        activeIndex = activeIndex,
        progress = anim.value
    )
}

internal fun rulerTargetActiveIndex(
    progress: Float,
    tickCount: Int = ImmersiveTransitionSpec.RULER_TICK_COUNT
): Int {
    val safeCount = tickCount.coerceAtLeast(10)
    val clamped = progress.coerceIn(0f, 1f)
    return if (clamped <= 0.002f) {
        -1
    } else {
        (clamped * (safeCount - 1)).toInt().coerceIn(0, safeCount - 1)
    }
}

/**
 * Shared ruler-bar drawing helper used identically in normal mode and as the exact Stage 1 bar
 * in [ImmersivePerimeterProgress], guaranteeing zero visual swap on transition start or end.
 */
internal fun DrawScope.drawPrecisionRulerBar(
    barLeft: Float,
    barWidth: Float,
    centerY: Float,
    progress: Float,
    phase: PomodoroPhase,
    amber: Color,
    coral: Color,
    mutedTick: Color,
    breakElapsedColor: Color,
    tickCount: Int = ImmersiveTransitionSpec.RULER_TICK_COUNT,
    activeTransition: ActiveTickTransition? = null
) {
    val safeCount = tickCount.coerceAtLeast(10)
    val resolvedTransition = activeTransition ?: run {
        val idx = rulerTargetActiveIndex(progress, safeCount)
        ActiveTickTransition(prevIndex = -1, activeIndex = idx, progress = 1f)
    }
    val isFocus = phase == PomodoroPhase.FOCUS

    for (i in 0 until safeCount) {
        val t = i.toFloat() / (safeCount - 1).toFloat()
        val x = barLeft + t * barWidth
        val isMajor = i % 6 == 0 || i == safeCount - 1
        val baseLen = if (isMajor) 10.dp.toPx() else 5.5.dp.toPx()
        val baseStrokeW = if (isMajor) 1.4.dp.toPx() else 1.dp.toPx()

        val activePulse = resolvedTransition.weightFor(i).coerceIn(0f, 1f)
        val fillFraction = resolvedTransition.fillFractionFor(i).coerceIn(0f, 1f)

        val extraLen = if (isMajor) 3.5.dp.toPx() else 6.0.dp.toPx()
        val extraStrokeW = if (isMajor) 0.7.dp.toPx() else 0.9.dp.toPx()
        val len = baseLen + extraLen * activePulse
        val strokeW = baseStrokeW + extraStrokeW * activePulse

        val elapsedColor = if (isFocus) lerp(amber, coral, t) else breakElapsedColor.copy(alpha = 0.85f)
        val activeColor = if (isFocus) amber else breakElapsedColor
        val color = lerp(lerp(mutedTick, elapsedColor, fillFraction), activeColor, activePulse * 0.55f)

        drawLine(
            color = color,
            start = Offset(x, centerY - len / 2f),
            end = Offset(x, centerY + len / 2f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Shared transition timing constants (linear clock 0f = normal, 1f = immersive).
 * Crisp 1350ms timeline (500ms faster) gives fluid two-stage choreography in both directions:
 *   Forward (0 -> 1):
 *     1. Drop phase (0.00..0.38): the exact normal-mode 36-tick ruler bar glides straight down
 *        to the bottom border without changing or swapping.
 *     2. Expand phase (0.34..1.00): that same bar stretches outward along the bottom edge,
 *        rounds the corners, climbs both sides, and smoothly blooms into the 96-stripe border.
 *   Reverse (1 -> 0):
 *     1. Shrink phase (1.00..0.34): the perimeter border retracts cleanly back down into the
 *        bottom edge and settles into the exact 36-tick ruler bar before reaching the bottom.
 *     2. Float phase (0.38..0.00): that exact unchanged ruler bar glides straight back up to
 *        its resting slot below the clock with zero mid-flight swap.
 */
object ImmersiveTransitionSpec {
    const val DURATION_MS = 1350
    const val RULER_TICK_COUNT = 36
    const val CHROME_END = 0.34f
    const val DROP_START = 0.00f
    const val DROP_END = 0.38f
    const val EXPAND_START = 0.34f
    const val EXPAND_END = 1.00f
    const val RAIL_END = 0.42f
    const val CLOCK_END = 0.62f
}

/**
 * Single continuous Canvas drawing the normal-mode horizontal ruler bar, the two-stage morph
 * animation, and the full-screen immersive perimeter border.
 *
 * Because one Canvas owns the bar across the entire 0f..1f range (no crossfade between two
 * different bars), starting and ending the animation stays completely seamless.
 */
@Composable
fun ImmersivePerimeterProgress(
    isImmersive: Boolean,
    progress: Float,
    phase: PomodoroPhase,
    modifier: Modifier = Modifier,
    numStripes: Int = 136,
    insetPadding: Dp = 10.dp,
    stripeLength: Dp = 11.dp,
    stripeThickness: Dp = 2.5.dp,
    cornerRadius: Dp = 36.dp,
    morphProgressProvider: (() -> Float)? = null,
    barProgress: Float = progress,
    rulerActiveTransition: ActiveTickTransition? = null,
    sourceBarLeftPx: Float = 0f,
    sourceBarRightPx: Float = 0f,
    sourceBarCenterYPx: Float = 0f,
    drawRestingBar: Boolean = true
) {
    val fallbackMorph by animateFloatAsState(
        targetValue = if (isImmersive) 1f else 0f,
        animationSpec = tween(
            durationMillis = ImmersiveTransitionSpec.DURATION_MS,
            easing = LinearEasing
        ),
        label = "perimeter_stripes_fallback_morph"
    )
    val readProgress by androidx.compose.runtime.rememberUpdatedState(
        morphProgressProvider ?: { fallbackMorph }
    )

    val resolvedRulerTransition = rulerActiveTransition ?: rememberActiveTickTransition(
        targetIndex = rulerTargetActiveIndex(barProgress)
    )
    val clampedPerimTarget = progress.coerceIn(0f, 1f)
    val perimTargetIndex = if (clampedPerimTarget <= 0.002f || clampedPerimTarget >= 0.998f) {
        -1
    } else {
        (clampedPerimTarget * numStripes).toInt().coerceIn(0, numStripes - 1)
    }
    val perimActiveTransition = rememberActiveTickTransition(
        targetIndex = perimTargetIndex
    )

    val activeColor = when (phase) {
        PomodoroPhase.FOCUS -> AppTheme.accentAmber
        PomodoroPhase.SHORT_BREAK -> Color(0xFF00D4FF)
        PomodoroPhase.LONG_BREAK -> Color(0xFF00FF66)
    }
    val depletedColor = Color(0xFF26262A)
    val barMutedColor = AppTheme.mutedTickColor
    val barFocusAmber = AppTheme.accentAmber
    val barFocusCoral = AppTheme.accentCoral
    val breakElapsedColor = AppTheme.primaryText
    val isFocus = phase == PomodoroPhase.FOCUS

    // Pre-allocate reusable sample buffers outside the draw lambda (zero GC pressure per frame)
    val endSample = remember { MutablePerimeterSample() }
    val wrapSample = remember { MutablePerimeterSample() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = readProgress().coerceIn(0f, 1f)
        val hasSourceBar = sourceBarRightPx > sourceBarLeftPx && sourceBarCenterYPx > 0f

        // Resting normal-mode state: render the exact 36-tick ruler bar directly with zero morph overhead
        if (p <= 0.0005f) {
            if (drawRestingBar && hasSourceBar) {
                drawPrecisionRulerBar(
                    barLeft = sourceBarLeftPx,
                    barWidth = (sourceBarRightPx - sourceBarLeftPx).coerceAtLeast(1f),
                    centerY = sourceBarCenterYPx,
                    progress = barProgress,
                    phase = phase,
                    amber = barFocusAmber,
                    coral = barFocusCoral,
                    mutedTick = barMutedColor,
                    breakElapsedColor = breakElapsedColor,
                    activeTransition = resolvedRulerTransition
                )
            }
            return@Canvas
        }

        val w = size.width
        val h = size.height

        val inset = insetPadding.toPx()
        val endLen = stripeLength.toPx()
        val endStrokeW = stripeThickness.toPx()
        val r = cornerRadius.toPx().coerceAtMost(minOf(w, h) / 4f)

        val refInset = inset + endLen / 2f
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
        val halfPerimeter = totalPerimeter / 2f
        val clampedPerimeterProgress = progress.coerceIn(0f, 1f)
        val clampedBarProgress = barProgress.coerceIn(0f, 1f)

        // Two cleanly sequenced C1/C2 stages with a tiny 0.04 fluid cushion so there is no dead stop:
        //   Stage 1 (dropT): the exact 36-tick bar glides straight between normal barY and bottom border.
        //   Stage 2 (expandT): horizontal bar expands along bottom edge & borders <-> full perimeter.
        val dropT = immersiveSineInOut(
            ImmersiveTransitionSpec.DROP_START,
            ImmersiveTransitionSpec.DROP_END,
            p
        )
        val expandT = immersiveSineInOut(
            ImmersiveTransitionSpec.EXPAND_START,
            ImmersiveTransitionSpec.EXPAND_END,
            p
        )
        val shapeT = immersiveSineInOut(
            ImmersiveTransitionSpec.EXPAND_START + 0.04f,
            0.94f,
            p
        )
        val colorT = immersiveSineInOut(
            ImmersiveTransitionSpec.EXPAND_START + 0.04f,
            0.94f,
            p
        )
        // Cross-dissolve strictly inside the expanded border wrap so:
        //   - Forward: pure 36-tick ruler drops down & starts stretching before 96 stripes bloom in.
        //   - Reverse: 96 stripes fully dissolve back into the exact 36-tick ruler before it settles
        //     onto the bottom edge, so the float back up never changes bar appearance mid-flight.
        val rulerAlpha = if (hasSourceBar) {
            1f - immersiveSineInOut(0.14f, 0.68f, expandT)
        } else {
            0f
        }
        val perimeterAlpha = if (hasSourceBar) {
            immersiveSineInOut(0.10f, 0.64f, expandT)
        } else {
            1f
        }
        val expandWave = sin(expandT * PI.toFloat()).coerceIn(0f, 1f)

        val barLeft = if (hasSourceBar) sourceBarLeftPx else left + rectW * 0.14f
        val barRight = if (hasSourceBar) sourceBarRightPx else right - rectW * 0.14f
        val barY = if (hasSourceBar) sourceBarCenterYPx else bottom - 48.dp.toPx()
        val barWidth = (barRight - barLeft).coerceAtLeast(1f)
        // Keep the settled bottom bar inside the flat bottom segment between the corner arcs
        val flatBottomHalfSpan = (barWidth / 2f).coerceAtMost((seg5 / 2f).coerceAtLeast(1f))
        val currentHalfSpan = floatLerp(flatBottomHalfSpan, halfPerimeter, expandT)

        fun perimeterColorAt(fraction: Float, spanStep: Float): Color {
            val nextFraction = fraction + spanStep
            return when {
                clampedPerimeterProgress >= nextFraction -> depletedColor
                clampedPerimeterProgress <= fraction -> activeColor
                else -> {
                    val t = ((clampedPerimeterProgress - fraction) / spanStep.coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
                    lerp(activeColor, depletedColor, t)
                }
            }
        }

        // Layer A: Exact 96-stripe immersive perimeter border (invisible during entire drop/float stage)
        // Cardinal bars at 12, 3, 6, and 9 o'clock sit longer inward, and the active color bar
        // smoothly expands inward while the previous bar shrinks back to its resting length.
        if (perimeterAlpha > 0.002f) {
            val stripeStep = 1f / numStripes.toFloat()
            val quarterStep = if (numStripes % 4 == 0) numStripes / 4 else -1
            val isCompactStripes = endLen < 8.dp.toPx()
            val cardinalExtraLen = if (isCompactStripes) 4.dp.toPx() else 5.dp.toPx()
            val cardinalExtraStroke = 0.6.dp.toPx()
            val activeExtraLen = if (isCompactStripes) 3.dp.toPx() else 4.dp.toPx()
            val cardinalActiveExtraLen = if (isCompactStripes) 3.5.dp.toPx() else 4.5.dp.toPx()
            val activeExtraStroke = 0.5.dp.toPx()

            for (i in 0 until numStripes) {
                val stripeFraction = i.toFloat() * stripeStep
                val targetD = stripeFraction * totalPerimeter
                val isCardinal = quarterStep > 0 && i % quarterStep == 0
                val perimActivePulse = perimActiveTransition.weightFor(i).coerceIn(0f, 1f)

                val targetPerimLen = endLen +
                    (if (isCardinal) cardinalExtraLen else 0f) +
                    (if (isCardinal) cardinalActiveExtraLen else activeExtraLen) * perimActivePulse
                val targetPerimStroke = endStrokeW +
                    (if (isCardinal) cardinalExtraStroke else 0f) +
                    activeExtraStroke * perimActivePulse

                samplePerimeterInto(
                    out = endSample,
                    dRaw = targetD,
                    totalPerimeter = totalPerimeter,
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    rectW = rectW,
                    r = r,
                    seg1 = seg1,
                    seg2 = seg2,
                    seg3 = seg3,
                    seg4 = seg4,
                    seg5 = seg5,
                    seg6 = seg6,
                    seg7 = seg7,
                    seg8 = seg8
                )

                val rawPerimeterColor = perimeterColorAt(stripeFraction, stripeStep)
                val perimeterColor = if (perimActivePulse > 0.005f) {
                    lerp(rawPerimeterColor, activeColor, perimActivePulse * 0.85f)
                } else {
                    rawPerimeterColor
                }

                if (!hasSourceBar || p >= 0.999f) {
                    // Anchor outer tip flush with the perimeter ring so cardinal & active bars grow cleanly inward
                    val outerHalf = endLen / 2f
                    val pStart = Offset(
                        endSample.cx - outerHalf * endSample.nx,
                        endSample.cy - outerHalf * endSample.ny
                    )
                    val pEnd = Offset(
                        endSample.cx + (targetPerimLen - outerHalf) * endSample.nx,
                        endSample.cy + (targetPerimLen - outerHalf) * endSample.ny
                    )
                    drawLine(
                        color = perimeterColor,
                        start = pStart,
                        end = pEnd,
                        strokeWidth = targetPerimStroke,
                        cap = StrokeCap.Round
                    )
                    continue
                }

                // Symmetric mapping from perimeter to horizontal bar (zero clock crossover):
                //   bottom-center (d = 0.5P)  <-> bar center (0.5)
                //   left edge -> top-center   <-> left side of bar (0.5 -> 0.0)
                //   right edge -> top-center  <-> right side of bar (0.5 -> 1.0)
                val signedFromBottom = targetD - halfPerimeter
                val screenU = -(signedFromBottom / halfPerimeter)
                val barFraction = ((screenU + 1f) / 2f).coerceIn(0f, 1f)
                val distFromCenterNorm = abs(screenU)

                val wrappedD = halfPerimeter - screenU * currentHalfSpan
                samplePerimeterInto(
                    out = wrapSample,
                    dRaw = wrappedD,
                    totalPerimeter = totalPerimeter,
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    rectW = rectW,
                    r = r,
                    seg1 = seg1,
                    seg2 = seg2,
                    seg3 = seg3,
                    seg4 = seg4,
                    seg5 = seg5,
                    seg6 = seg6,
                    seg7 = seg7,
                    seg8 = seg8
                )

                val startX = barLeft + barFraction * barWidth
                val cx = floatLerp(startX, wrapSample.cx, dropT)
                val cy = floatLerp(barY, wrapSample.cy, dropT)
                val nx = wrapSample.nx
                val ny = wrapSample.ny

                // Keep emerging stripes uniform so they blend cleanly into the widening gaps between ruler ticks
                val startLen = 5.5.dp.toPx()
                val startStrokeW = 1.0.dp.toPx()

                val distToBarProgress = abs(barFraction - clampedBarProgress)
                val distToPerimProgress = abs(stripeFraction - clampedPerimeterProgress)
                val boundaryDist = floatLerp(distToBarProgress, distToPerimProgress, expandT)
                val boundaryBoost = (1f - (boundaryDist / 0.045f)).coerceIn(0f, 1f) * expandWave

                val len = floatLerp(startLen, targetPerimLen, shapeT) + (boundaryBoost * 2.5.dp.toPx())
                val strokeW = floatLerp(startStrokeW, targetPerimStroke, shapeT) + (boundaryBoost * 0.4.dp.toPx())
                val outerHalf = floatLerp(len / 2f, endLen / 2f, shapeT)

                val barColor = if (barFraction <= clampedBarProgress && clampedBarProgress > 0.002f) {
                    if (isFocus) lerp(barFocusAmber, barFocusCoral, barFraction) else breakElapsedColor.copy(alpha = 0.85f)
                } else {
                    barMutedColor
                }

                var tickColor = lerp(barColor, perimeterColor, colorT)
                val tipHighlight = immersiveSineInOut(0.86f, 1.0f, distFromCenterNorm) * expandWave *
                    (if (clampedPerimeterProgress < 0.98f) 0.28f else 0f)
                val highlight = (boundaryBoost * 0.45f + tipHighlight).coerceIn(0f, 0.65f)
                if (highlight > 0.01f) {
                    tickColor = lerp(tickColor, if (isFocus) barFocusAmber else breakElapsedColor, highlight)
                }

                drawLine(
                    color = tickColor.copy(alpha = tickColor.alpha * perimeterAlpha),
                    start = Offset(cx - outerHalf * nx, cy - outerHalf * ny),
                    end = Offset(cx + (len - outerHalf) * nx, cy + (len - outerHalf) * ny),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
        }

        // Layer B: Exact 36-tick normal-mode ruler bar (100% opaque during entire drop & float stages)
        if (rulerAlpha > 0.002f && hasSourceBar) {
            val safeCount = ImmersiveTransitionSpec.RULER_TICK_COUNT
            val perimStep = 1f / numStripes.toFloat()

            for (i in 0 until safeCount) {
                val barFraction = i.toFloat() / (safeCount - 1).toFloat()
                val screenU = barFraction * 2f - 1f // -1 left end .. 0 center .. +1 right end
                val wrappedD = halfPerimeter - screenU * currentHalfSpan

                samplePerimeterInto(
                    out = wrapSample,
                    dRaw = wrappedD,
                    totalPerimeter = totalPerimeter,
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    rectW = rectW,
                    r = r,
                    seg1 = seg1,
                    seg2 = seg2,
                    seg3 = seg3,
                    seg4 = seg4,
                    seg5 = seg5,
                    seg6 = seg6,
                    seg7 = seg7,
                    seg8 = seg8
                )

                val startX = barLeft + barFraction * barWidth
                val cx = floatLerp(startX, wrapSample.cx, dropT)
                val cy = floatLerp(barY, wrapSample.cy, dropT)
                val nx = wrapSample.nx
                val ny = wrapSample.ny

                val isMajor = i % 6 == 0 || i == safeCount - 1
                val baseLen = if (isMajor) 10.dp.toPx() else 5.5.dp.toPx()
                val baseStrokeW = if (isMajor) 1.4.dp.toPx() else 1.dp.toPx()

                val activePulse = resolvedRulerTransition.weightFor(i).coerceIn(0f, 1f)
                val fillFraction = resolvedRulerTransition.fillFractionFor(i).coerceIn(0f, 1f)

                val extraLen = if (isMajor) 3.5.dp.toPx() else 6.0.dp.toPx()
                val extraStrokeW = if (isMajor) 0.7.dp.toPx() else 0.9.dp.toPx()
                val startLen = baseLen + extraLen * activePulse
                val startStrokeW = baseStrokeW + extraStrokeW * activePulse

                val elapsedColor = if (isFocus) lerp(barFocusAmber, barFocusCoral, barFraction) else breakElapsedColor.copy(alpha = 0.85f)
                val activeColorRuler = if (isFocus) barFocusAmber else breakElapsedColor
                val barColor = lerp(lerp(barMutedColor, elapsedColor, fillFraction), activeColorRuler, activePulse * 0.55f)

                // Destination perimeter coordinate so colors stay matched with emerging perimeter stripes
                var destD = (halfPerimeter - screenU * halfPerimeter) % totalPerimeter
                if (destD < 0f) destD += totalPerimeter
                val destFraction = (destD / totalPerimeter).coerceIn(0f, 1f)
                val perimeterColor = perimeterColorAt(destFraction, perimStep)

                val len = floatLerp(startLen, endLen, shapeT)
                val strokeW = floatLerp(startStrokeW, endStrokeW, shapeT)
                val outerHalf = floatLerp(len / 2f, endLen / 2f, shapeT)
                val distFromCenterNorm = abs(screenU)
                val tipHighlight = immersiveSineInOut(0.86f, 1.0f, distFromCenterNorm) * expandWave *
                    (if (clampedPerimeterProgress < 0.98f) 0.28f else 0f)

                var tickColor = lerp(barColor, perimeterColor, colorT)
                if (tipHighlight > 0.01f) {
                    tickColor = lerp(tickColor, if (isFocus) barFocusAmber else breakElapsedColor, tipHighlight)
                }

                drawLine(
                    color = tickColor.copy(alpha = tickColor.alpha * rulerAlpha),
                    start = Offset(cx - outerHalf * nx, cy - outerHalf * ny),
                    end = Offset(cx + (len - outerHalf) * nx, cy + (len - outerHalf) * ny),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

