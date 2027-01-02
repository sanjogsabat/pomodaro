package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppTheme
import com.example.ui.components.liquidPressContentTint
import kotlinx.coroutines.channels.Channel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Zero-allocation, frame-locked semi-implicit damped spring integrator for the Liquid Glass dock.
 *
 * All animated outputs are read strictly inside `graphicsLayer {}` and `Canvas {}` draw phases,
 * eliminating per-frame recompositions, coroutine cancellations, and spring velocity resets.
 * Automatically parks when settled (0% idle CPU).
 */
@Stable
internal class LiquidDockPhysics(initialSlot: Float, slotCount: Int = 3) {
    private val maxSlot = (slotCount - 1).coerceAtLeast(0)
    private val maxSlotF = maxSlot.toFloat()

    // Public snapshot state read ONLY in draw/layer phases
    var left by mutableFloatStateOf(initialSlot.coerceIn(0f, maxSlotF))
    var right by mutableFloatStateOf(initialSlot.coerceIn(0f, maxSlotF) + 1f)
    var glass by mutableFloatStateOf(0f)
    var breath by mutableFloatStateOf(0f)
    var lean by mutableFloatStateOf(0f)
    var driftY by mutableFloatStateOf(0f)
    var bloom by mutableFloatStateOf(0f)

    // Internal continuous velocities
    private var leftVel = 0f
    private var rightVel = 0f
    private var glassVel = 0f
    private var breathVel = 0f
    private var leanVel = 0f
    private var driftYVel = 0f

    // Continuous targets written directly from pointer/effects (no coroutine churn!)
    var targetLeft = initialSlot.coerceIn(0f, maxSlotF)
    var targetRight = initialSlot.coerceIn(0f, maxSlotF) + 1f
    var targetGlass = 0f
    var targetBreath = 0f
    var targetLean = 0f
    var targetDriftY = 0f

    // Dynamic motion tuning
    var isDragging = false
    var isPressed = false
    var movingRight = true
    var glassHoldTimerSec = 0f
    var externalSyncActive = false

    // Magnetic logo attraction state (always anchored to a valid slot 0..maxSlot)
    var magneticAnchor = initialSlot.roundToInt().coerceIn(0, maxSlot)
    private var lastSnapDir = 0
    private var arrivalDir = 0

    val wakeSignal = Channel<Unit>(Channel.CONFLATED)

    fun wake() {
        wakeSignal.trySend(Unit)
    }

    fun setTargetSlot(slot: Float, holdGlassSec: Float, boostVel: Float = 0f, isTap: Boolean = false) {
        val safeSlot = slot.coerceIn(0f, maxSlotF)
        val currentCenter = (left + right) * 0.5f - 0.5f
        val newMovingRight = safeSlot >= currentCenter
        movingRight = newMovingRight
        magneticAnchor = safeSlot.roundToInt().coerceIn(0, maxSlot)
        lastSnapDir = 0
        arrivalDir = 0
        targetLeft = safeSlot
        targetRight = safeSlot + 1f
        if (boostVel != 0f) {
            leftVel += boostVel
            rightVel += boostVel
        }
        targetGlass = 1f
        glassHoldTimerSec = maxOf(glassHoldTimerSec, holdGlassSec)
        if (isTap) {
            bloom = 1f
            targetBreath = 0.85f
            val span = abs(slot - currentCenter).coerceAtLeast(0.45f)
            val dir = if (newMovingRight) 1f else -1f
            leanVel += dir * (3.6f * span).coerceAtMost(6.5f)
            breathVel += 3.8f
        }
        wake()
    }

    /**
     * Applies magnetic logo attraction during continuous drags or full-screen page swipes:
     * 1. Leaving a logo: the trailing edge clings to the previous logo while the front stretches out.
     * 2. Passing halfway (0.50): snaps loose with a rubbery recoil impulse, and the leading edge
     *    reaches ahead to latch onto the next logo before the finger gets there.
     * 3. Approaching the next logo: the trailing edge pulls in so the droplet shrinks back to 1.0 width.
     *
     * Returns true when the magnetic anchor snaps to a new logo (for synchronized haptic tick).
     */
    fun updateDragTarget(
        overProg: Float,
        smoothedVel: Float,
        dyNorm: Float
    ): Boolean {
        val clampedProg = overProg.coerceIn(0f, maxSlotF)
        var snapped = false

        // Reset reverse-direction hysteresis once safely seated near current anchor
        if (abs(clampedProg - magneticAnchor) < 0.30f) {
            lastSnapDir = 0
        }

        // Hysteresis prevents rapid midpoint chatter if finger lingers right at 0.50
        val rightBreak = if (lastSnapDir == -1) 0.55f else 0.50f
        val leftBreak = if (lastSnapDir == 1) 0.55f else 0.50f

        val nextAnchor = when {
            clampedProg >= magneticAnchor + rightBreak && magneticAnchor < maxSlot -> {
                clampedProg.roundToInt().coerceIn(magneticAnchor + 1, maxSlot)
            }
            clampedProg <= magneticAnchor - leftBreak && magneticAnchor > 0 -> {
                clampedProg.roundToInt().coerceIn(0, magneticAnchor - 1)
            }
            else -> magneticAnchor
        }

        if (nextAnchor != magneticAnchor) {
            val dir = if (nextAnchor > magneticAnchor) 1f else -1f
            val jumpScale = abs(nextAnchor - magneticAnchor).coerceAtLeast(1).toFloat()
            magneticAnchor = nextAnchor
            lastSnapDir = if (dir > 0f) 1 else -1
            arrivalDir = lastSnapDir
            movingRight = dir > 0f
            snapped = true

            // Crisp rubbery detach & stretch-to-attach impulse fed into the existing spring loop
            if (dir > 0f) {
                leftVel += 4.2f * jumpScale
                rightVel += 2.6f * jumpScale
            } else {
                rightVel -= 4.2f * jumpScale
                leftVel -= 2.6f * jumpScale
            }
            breathVel += 2.6f
            leanVel += dir * 1.6f
            bloom = maxOf(bloom, 0.72f)
        } else if (abs(smoothedVel) > 0.08f) {
            movingRight = smoothedVel >= 0f
        }

        // Compute magnetically anchored droplet edges
        val anchor = magneticAnchor.toFloat()
        val delta = overProg - anchor

        if (overProg < 0f) {
            // Rubber-band edge tension clinging to first slot (15% tighter)
            targetLeft = overProg
            targetRight = 1f + overProg * 0.49f
        } else if (overProg > maxSlotF) {
            // Rubber-band edge tension clinging to last slot (15% tighter)
            val ex = overProg - maxSlotF
            targetRight = overProg + 1f
            targetLeft = maxSlotF + ex * 0.49f
        } else {
            val absD = abs(delta).coerceIn(0f, 0.55f)
            val u = (absD / 0.50f).coerceIn(0f, 1.08f)
            val uSq = u * u

            // Clear arrival mode cleanly once the finger arrives at the logo or moves past it
            if (abs(delta) < 0.04f || (arrivalDir == 1 && delta > 0f) || (arrivalDir == -1 && delta < 0f)) {
                arrivalDir = 0
            }

            // Decide whether we are pulling away from `anchor` or settling onto `anchor`:
            // - Moving forward after snapping (arrivalDir == +1, delta < 0): front latched onto logo ahead, tail shrinks in.
            // - Moving backward after snapping (arrivalDir == -1, delta > 0): front latched onto logo ahead, tail shrinks in.
            // - Otherwise: departure side (tail clings to `anchor`, front stretches toward next logo).
            val isArrivingRight = arrivalDir == 1 && delta < 0f
            val isArrivingLeft = arrivalDir == -1 && delta > 0f

            if (isArrivingRight) {
                // Front edge latched cleanly onto the logo ahead (anchor + 1), tail shrinks in from left (15% tighter)
                targetRight = anchor + 1f - 0.034f * uSq
                targetLeft = anchor - 0.255f * u
            } else if (isArrivingLeft) {
                // Front edge latched cleanly onto the logo ahead (anchor), tail shrinks in from right (15% tighter)
                targetLeft = anchor + 0.034f * uSq
                targetRight = anchor + 1f + 0.255f * u
            } else if (delta >= 0f) {
                // Pulling RIGHT away from `anchor`: tail clings via quadratic tension, front reaches ahead (15% tighter)
                targetLeft = anchor + 0.12f * uSq
                targetRight = anchor + 1f + 0.425f * u
            } else {
                // Pulling LEFT away from `anchor`: tail clings via quadratic tension, front reaches ahead (15% tighter)
                targetRight = anchor + 1f - 0.12f * uSq
                targetLeft = anchor - 0.425f * u
            }
        }

        targetGlass = 1f
        targetBreath = 0.9f
        targetDriftY = dyNorm * 0.7f
        targetLean = when {
            overProg < 0f -> (overProg * 3.0f).coerceAtLeast(-0.85f)
            overProg > maxSlotF -> ((overProg - maxSlotF) * 3.0f).coerceAtMost(0.85f)
            else -> (smoothedVel * 0.08f).coerceIn(-0.55f, 0.55f)
        }
        wake()
        return snapped
    }

    fun releaseDrag(targetSlot: Float, releaseVel: Float) {
        isDragging = false
        isPressed = false
        val safeTarget = targetSlot.coerceIn(0f, maxSlotF)
        val currentCenter = (left + right) * 0.5f - 0.5f
        val newAnchor = safeTarget.roundToInt().coerceIn(0, maxSlot)
        val didSnapOnRelease = newAnchor != magneticAnchor
        magneticAnchor = newAnchor
        lastSnapDir = 0
        arrivalDir = 0
        movingRight = safeTarget >= currentCenter
        targetLeft = safeTarget
        targetRight = safeTarget + 1f
        leftVel = leftVel * 0.45f + releaseVel * 0.55f
        rightVel = rightVel * 0.45f + releaseVel * 0.55f
        if (didSnapOnRelease) {
            val dir = if (movingRight) 1f else -1f
            if (dir > 0f) leftVel += 3.0f else rightVel -= 3.0f
            breathVel += 2.2f
            bloom = maxOf(bloom, 0.75f)
        }
        targetBreath = 0f
        targetLean = 0f
        targetDriftY = 0f
        glassHoldTimerSec = 0.30f
        wake()
    }

    /**
     * Advances all coupled springs by dtSec using 2 sub-steps for rock-solid stability
     * across 60/90/120Hz displays and any frame hitch. Returns true while still moving.
     */
    fun step(rawDtSec: Float): Boolean {
        val dtTotal = rawDtSec.coerceIn(0.001f, 0.032f)

        // Countdown glass linger before gracefully re-solidifying
        if (!isPressed && !isDragging && !externalSyncActive) {
            if (glassHoldTimerSec > 0f) {
                glassHoldTimerSec = (glassHoldTimerSec - dtTotal).coerceAtLeast(0f)
                if (glassHoldTimerSec == 0f) {
                    targetGlass = 0f
                    targetBreath = 0f
                }
            }
            if (bloom > 0f) {
                bloom = (bloom - dtTotal * 2.5f).coerceAtLeast(0f)
            }
        }

        // Fast snappy lead edge + slightly tighter rubber-band trailing edge (~15% less stretchy)
        val leadStiff: Float
        val leadDamp: Float
        val trailStiff: Float
        val trailDamp: Float
        if (isDragging) {
            leadStiff = 860f
            leadDamp = 0.88f
            trailStiff = 255f
            trailDamp = 0.62f
        } else {
            leadStiff = 415f
            leadDamp = 0.66f
            trailStiff = 210f
            trailDamp = 0.56f
        }

        val leftStiff = if (movingRight) trailStiff else leadStiff
        val leftDamp = if (movingRight) trailDamp else leadDamp
        val rightStiff = if (movingRight) leadStiff else trailStiff
        val rightDamp = if (movingRight) leadDamp else trailDamp

        val glassStiff = if (targetGlass > glass) 520f else 175f
        val glassDamp = if (targetGlass > glass) 0.62f else 0.82f

        val subSteps = 2
        val dt = dtTotal / subSteps

        for (i in 0 until subSteps) {
            // Semi-implicit Euler spring integration (unconditionally smooth, zero velocity drops)
            run {
                val c = 2f * leftDamp * sqrt(leftStiff)
                val a = (targetLeft - left) * leftStiff - leftVel * c
                leftVel += a * dt
                left += leftVel * dt
            }
            run {
                val c = 2f * rightDamp * sqrt(rightStiff)
                val a = (targetRight - right) * rightStiff - rightVel * c
                rightVel += a * dt
                right += rightVel * dt
            }
            run {
                val c = 2f * glassDamp * sqrt(glassStiff)
                val a = (targetGlass - glass) * glassStiff - glassVel * c
                glassVel += a * dt
                glass += glassVel * dt
            }
            run {
                val k = 320f
                val c = 2f * 0.58f * sqrt(k)
                val a = (targetBreath - breath) * k - breathVel * c
                breathVel += a * dt
                breath += breathVel * dt
            }
            run {
                val k = 260f
                val c = 2f * 0.54f * sqrt(k)
                val a = (targetLean - lean) * k - leanVel * c
                leanVel += a * dt
                lean += leanVel * dt
            }
            run {
                val k = 360f
                val c = 2f * 0.58f * sqrt(k)
                val a = (targetDriftY - driftY) * k - driftYVel * c
                driftYVel += a * dt
                driftY += driftYVel * dt
            }
        }

        // Gentle spring-back on tap breath once pulse crests
        if (!isPressed && !isDragging && abs(targetBreath) > 0f && abs(breath - targetBreath) < 0.08f) {
            targetBreath = 0f
        }

        val stillMoving =
            isPressed || isDragging || externalSyncActive || glassHoldTimerSec > 0f || bloom > 0.002f ||
                abs(left - targetLeft) > 0.0005f || abs(leftVel) > 0.002f ||
                abs(right - targetRight) > 0.0005f || abs(rightVel) > 0.002f ||
                abs(glass - targetGlass) > 0.001f || abs(glassVel) > 0.003f ||
                abs(breath - targetBreath) > 0.001f || abs(breathVel) > 0.003f ||
                abs(lean - targetLean) > 0.001f || abs(leanVel) > 0.003f ||
                abs(driftY - targetDriftY) > 0.001f || abs(driftYVel) > 0.003f

        if (!stillMoving) {
            left = targetLeft
            right = targetRight
            glass = targetGlass
            breath = targetBreath
            lean = targetLean
            driftY = targetDriftY
            bloom = 0f
            leftVel = 0f
            rightVel = 0f
            glassVel = 0f
            breathVel = 0f
            leanVel = 0f
            driftYVel = 0f
        }
        return stillMoving
    }
}

/**
 * iOS 26 LIQUID GLASS BOTTOM DOCK (120Hz ZERO-RECOMPOSITION EDITION)
 *
 * Keeps the exact translucent smoky glass dock, dual-edge rubbery jelly droplet physics,
 * volume-conserving squash-and-bulge, full-scene dock-edge + icon refraction shader,
 * and preserved warm amber/orange tint—while running entirely inside a single frame-locked
 * `withFrameNanos` integrator with zero per-frame recompositions or allocations.
 */
@Composable
fun MagnifierGlassBottomDock(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onHapticFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    dockProgress: Float = selectedTab.toFloat(),
    dockProgressProvider: (() -> Float)? = null,
    onDragProgress: (Float) -> Unit = {},
    onDragStateChanged: (Boolean) -> Unit = {},
    enabled: Boolean = true,
    isExternallyDragging: Boolean = false
) {
    val density = LocalDensity.current
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val currentOnHaptic by rememberUpdatedState(onHapticFeedback)
    val currentOnDragProgress by rememberUpdatedState(onDragProgress)
    val currentOnDragStateChanged by rememberUpdatedState(onDragStateChanged)
    val currentDockProgressProvider by rememberUpdatedState(dockProgressProvider ?: { dockProgress })
    val currentExternalDragging by rememberUpdatedState(isExternallyDragging)

    val dockWidth = 250.dp
    val dockHeight = 64.dp
    val innerPadding = 5.dp
    val slotCount = 3
    val usableWidth = dockWidth - (innerPadding * 2) // 240.dp
    val slotWidth = usableWidth / slotCount // 80.dp
    val iconSize = 26.dp

    val lensPadX = 34.dp
    val lensPadY = 26.dp
    val overlayWidth = dockWidth + lensPadX * 2
    val overlayHeight = dockHeight + lensPadY * 2

    val dockWidthPx = with(density) { dockWidth.toPx() }
    val dockHeightPx = with(density) { dockHeight.toPx() }
    val innerPaddingPx = with(density) { innerPadding.toPx() }
    val slotWidthPx = with(density) { slotWidth.toPx() }
    val lensPadXPx = with(density) { lensPadX.toPx() }
    val lensPadYPx = with(density) { lensPadY.toPx() }
    val iconSizePx = with(density) { iconSize.toPx() }
    val baseLensHeightPx = with(density) { 54.dp.toPx() }
    val glassExtraHPx = with(density) { 21.dp.toPx() }
    val maxLensHeightPx = with(density) { 86.dp.toPx() }
    val lipOverhangMaxPx = with(density) { 10.dp.toPx() }
    val edgeBiasMaxPx = with(density) { 3.5.dp.toPx() }
    val dockLeanMaxPx = with(density) { 4.2.dp.toPx() }
    val driftYMaxPx = with(density) { 3.6.dp.toPx() }
    val refractPx = with(density) { 8.5.dp.toPx() }
    val fallbackDispPx = with(density) { 1.6.dp.toPx() }

    val slotCentersPx = remember(innerPaddingPx, slotWidthPx) {
        FloatArray(slotCount) { index ->
            innerPaddingPx + (index + 0.5f) * slotWidthPx
        }
    }

    val physics = remember { LiquidDockPhysics(selectedTab.toFloat().coerceIn(0f, 2f)) }
    val lastHapticZoneRef = remember { intArrayOf(selectedTab) }
    val lastTargetTabRef = remember { intArrayOf(selectedTab) }
    val prevExternalProgRef = remember { floatArrayOf(selectedTab.toFloat()) }
    val extSmoothedVelRef = remember { floatArrayOf(0f) }

    // Reusable Path objects (zero per-frame allocations!)
    val reusableCutoutPath = remember { Path() }
    val reusableLensPath = remember { Path() }
    val reusableDockPath = remember { Path() }

    // Theme palette (preserving existing warm orange accent tint)
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val isLight = AppTheme.isLight
    val dockSliderBg = AppTheme.dockSliderBg
    val dockActiveRimColor = AppTheme.dockActiveRimColor
    val unselectedTint = AppTheme.dockIconUnselected
    val activeIconFilter = remember(accentAmber) { ColorFilter.tint(accentAmber) }

    // Pre-allocated unit radial glow brushes matching the timer Play button's signature amber-to-coral bloom
    val outerHaloBrush = remember(isLight, accentAmber, accentCoral) {
        Brush.radialGradient(
            colors = listOf(
                accentAmber.copy(alpha = if (isLight) 0.28f else 0.42f),
                accentCoral.copy(alpha = if (isLight) 0.14f else 0.20f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val innerGlowBrush = remember(isLight, accentAmber, accentCoral) {
        Brush.radialGradient(
            colors = listOf(
                accentAmber.copy(alpha = if (isLight) 0.40f else 0.56f),
                accentCoral.copy(alpha = if (isLight) 0.18f else 0.28f),
                accentCoral.copy(alpha = 0.06f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }

    val lensShader = remember {
        if (supportsLiquidGlassShader()) LiquidGlassLensShader() else null
    }
    val tintStrength = if (isLight) 0.45f else 0.58f

    val dockGlassTop = if (isLight) {
        Color(0xFFFFFFFF).copy(alpha = 0.68f)
    } else {
        Color(0xFF28282E).copy(alpha = 0.58f)
    }
    val dockGlassMid = if (isLight) {
        Color(0xFFF0F0F5).copy(alpha = 0.58f)
    } else {
        Color(0xFF1A1A20).copy(alpha = 0.48f)
    }
    val dockGlassBottom = if (isLight) {
        Color(0xFFE6E6ED).copy(alpha = 0.64f)
    } else {
        Color(0xFF222228).copy(alpha = 0.56f)
    }
    // Dock edge highlights reduced by 40%
    val dockRimTop = if (isLight) Color.Black.copy(alpha = 0.084f) else Color.White.copy(alpha = 0.168f)
    val dockRimBottom = if (isLight) Color.Black.copy(alpha = 0.048f) else Color.White.copy(alpha = 0.096f)
    val refractDockTop = dockGlassTop.copy(alpha = (dockGlassTop.alpha * 1.18f).coerceAtMost(0.85f))
    val refractDockMid = dockGlassMid.copy(alpha = (dockGlassMid.alpha * 1.15f).coerceAtMost(0.75f))
    val refractDockBottom = dockGlassBottom.copy(alpha = (dockGlassBottom.alpha * 1.18f).coerceAtMost(0.82f))
    val refractRimTop = if (isLight) Color.Black.copy(alpha = 0.132f) else Color.White.copy(alpha = 0.264f)
    val refractRimBottom = if (isLight) Color.Black.copy(alpha = 0.084f) else Color.White.copy(alpha = 0.18f)

    // Single frame-locked 120Hz physics loop — parks cleanly when idle
    LaunchedEffect(physics) {
        while (true) {
            var lastNs = 0L
            while (true) {
                var running = false
                withFrameNanos { frameNs ->
                    val dt = if (lastNs == 0L) 1f / 60f else (frameNs - lastNs) / 1_000_000_000f
                    lastNs = frameNs

                    // Sync external page-swipe progress directly through the same magnetic attraction physics
                    if (!physics.isDragging && currentExternalDragging) {
                        val extProg = currentDockProgressProvider().coerceIn(0f, 2f)
                        val delta = extProg - prevExternalProgRef[0]
                        prevExternalProgRef[0] = extProg
                        val rawVel = if (dt > 0.001f) (delta / dt).coerceIn(-12f, 12f) else 0f
                        val smVel = extSmoothedVelRef[0] * 0.60f + rawVel * 0.40f
                        extSmoothedVelRef[0] = smVel
                        physics.externalSyncActive = true
                        physics.updateDragTarget(
                            overProg = extProg,
                            smoothedVel = smVel,
                            dyNorm = 0f
                        )
                        physics.targetBreath = 0.65f
                    } else if (physics.externalSyncActive && !currentExternalDragging) {
                        physics.externalSyncActive = false
                        extSmoothedVelRef[0] = 0f
                        val targetSlot = currentSelectedTab.toFloat().coerceIn(0f, 2f)
                        prevExternalProgRef[0] = targetSlot
                        physics.setTargetSlot(slot = targetSlot, holdGlassSec = 0.26f)
                    }

                    running = physics.step(dt)
                }
                if (!running) break
            }
            physics.wakeSignal.receive()
        }
    }

    // Wake physics smoothly on external full-screen swipe start/stop
    LaunchedEffect(isExternallyDragging) {
        if (isExternallyDragging) {
            val startProg = currentDockProgressProvider().coerceIn(0f, 2f)
            prevExternalProgRef[0] = startProg
            extSmoothedVelRef[0] = 0f
            physics.magneticAnchor = currentSelectedTab.coerceIn(0, 2)
            physics.externalSyncActive = true
            physics.targetGlass = 1f
            physics.targetBreath = 0.65f
            physics.wake()
        } else if (!physics.isPressed && !physics.isDragging) {
            physics.externalSyncActive = false
            extSmoothedVelRef[0] = 0f
            physics.glassHoldTimerSec = maxOf(physics.glassHoldTimerSec, 0.22f)
            physics.wake()
        }
    }

    // Trigger liquid glass sweep on tab selection changes (tap, back press, deep link)
    LaunchedEffect(selectedTab) {
        if (!physics.isDragging && selectedTab != lastTargetTabRef[0]) {
            lastTargetTabRef[0] = selectedTab
            lastHapticZoneRef[0] = selectedTab
            if (!isExternallyDragging) {
                physics.setTargetSlot(slot = selectedTab.toFloat(), holdGlassSec = 0.36f, isTap = true)
            }
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled && physics.isDragging) {
            physics.releaseDrag(currentSelectedTab.toFloat(), releaseVel = 0f)
            currentOnDragStateChanged(false)
        }
    }

    val tabIcons = remember {
        listOf(
            Icons.Default.Schedule to "Focus Window",
            Icons.Default.TaskAlt to "Execution Window",
            Icons.Default.BarChart to "Insights Window"
        )
    }
    val painters = listOf(
        rememberVectorPainter(tabIcons[0].first),
        rememberVectorPainter(tabIcons[1].first),
        rememberVectorPainter(tabIcons[2].first)
    )

    // Helper computing exact current droplet geometry purely inside draw/layer lambdas (0 recomposition!)
    fun computeLensRectInOverlay(): Rect {
        val lProg = physics.left
        val rProg = physics.right
        val centerProg = (lProg + rProg) * 0.5f - 0.5f
        val rawSpan = (rProg - lProg).coerceAtLeast(0.58f)
        val glass = physics.glass.coerceIn(0f, 1.3f)
        val e = glass.coerceIn(0f, 1f)
        val stretchAmount = rawSpan - 1f
        val lean = physics.lean.coerceIn(-1f, 1f)
        val dockShiftPx = lean * dockLeanMaxPx

        val baseEdgeLeftPx = innerPaddingPx + lProg * slotWidthPx
        val baseEdgeRightPx = innerPaddingPx + rProg * slotWidthPx
        val dropletBaseW = (baseEdgeRightPx - baseEdgeLeftPx).coerceAtLeast(slotWidthPx * 0.58f)
        val lipOverhangX = lipOverhangMaxPx * e
        val lensWidthPx = dropletBaseW + lipOverhangX * 2f

        val volumeBulge = (1f / (1f + stretchAmount * 0.30f)).coerceIn(0.86f, 1.18f)
        val lensHeightPx = ((baseLensHeightPx + glassExtraHPx * glass) * volumeBulge)
            .coerceIn(baseLensHeightPx * 0.90f, maxLensHeightPx)

        val edgeBiasPx = ((centerProg.coerceIn(0f, 2f) - 1f) * edgeBiasMaxPx) * e
        val cx = lensPadXPx + (baseEdgeLeftPx + baseEdgeRightPx) * 0.5f + edgeBiasPx + dockShiftPx * 0.35f
        val cy = lensPadYPx + dockHeightPx / 2f + physics.driftY * driftYMaxPx

        return Rect(
            left = cx - lensWidthPx * 0.5f,
            top = cy - lensHeightPx * 0.5f,
            right = cx + lensWidthPx * 0.5f,
            bottom = cy + lensHeightPx * 0.5f
        )
    }

    // ==========================================
    // ROOT DOCK CONTAINER (250x64dp footprint; zero per-frame recompositions!)
    // ==========================================
    Box(
        modifier = modifier
            .size(width = dockWidth, height = dockHeight)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var isDragging = false
                    var lastX = down.position.x
                    var lastTimeMs = down.uptimeMillis
                    var smoothedVel = 0f

                    physics.isPressed = true
                    physics.targetGlass = 1f
                    physics.targetBreath = 0.95f
                    physics.bloom = 1f
                    physics.wake()

                    val rawDownCenterProg = ((down.position.x - innerPaddingPx) / slotWidthPx - 0.5f).coerceIn(0f, 2f)
                    lastHapticZoneRef[0] = rawDownCenterProg.roundToInt().coerceIn(0, 2)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            if (isDragging) {
                                val rawProg = (lastX - innerPaddingPx) / slotWidthPx - 0.5f
                                val clamped = rawProg.coerceIn(0f, 2f)
                                val projected = clamped + (smoothedVel * 0.055f).coerceIn(-0.55f, 0.55f)
                                val finalZone = if (abs(smoothedVel) > 1.8f) {
                                    projected.roundToInt().coerceIn(0, 2)
                                } else {
                                    physics.magneticAnchor.coerceIn(0, 2)
                                }
                                currentOnDragStateChanged(false)
                                lastHapticZoneRef[0] = finalZone
                                lastTargetTabRef[0] = finalZone
                                currentOnSelectTab(finalZone)
                                physics.releaseDrag(
                                    targetSlot = finalZone.toFloat(),
                                    releaseVel = (smoothedVel * 0.45f).coerceIn(-4.5f, 4.5f)
                                )
                            } else {
                                val tapZone = ((down.position.x - innerPaddingPx) / slotWidthPx)
                                    .toInt()
                                    .coerceIn(0, 2)
                                if (tapZone == currentSelectedTab) {
                                    currentOnHaptic()
                                }
                                lastHapticZoneRef[0] = tapZone
                                lastTargetTabRef[0] = tapZone
                                physics.isPressed = false
                                currentOnSelectTab(tapZone)
                                physics.setTargetSlot(
                                    slot = tapZone.toFloat(),
                                    holdGlassSec = 0.36f,
                                    isTap = true
                                )
                            }
                            break
                        } else {
                            val dragDist = abs(change.position.x - down.position.x)
                            if (!isDragging && dragDist > viewConfiguration.touchSlop * 0.6f) {
                                isDragging = true
                                physics.isDragging = true
                                currentOnDragStateChanged(true)
                            }

                            val dyNorm = ((change.position.y - dockHeightPx / 2f) / (dockHeightPx * 0.8f)).coerceIn(-1f, 1f)
                            if (!isDragging) {
                                physics.targetDriftY = dyNorm * 0.5f
                                physics.wake()
                            } else {
                                change.consume()
                                val nowMs = change.uptimeMillis
                                val dtSec = ((nowMs - lastTimeMs).coerceAtLeast(1L)) / 1000f
                                val dx = change.position.x - lastX
                                lastX = change.position.x
                                lastTimeMs = nowMs

                                val rawProg = (change.position.x - innerPaddingPx) / slotWidthPx - 0.5f
                                val clampedProg = rawProg.coerceIn(0f, 2f)
                                val overProg = when {
                                    rawProg < 0f -> -(abs(rawProg) * 0.28f) / (abs(rawProg) + 0.36f)
                                    rawProg > 2f -> 2f + ((rawProg - 2f) * 0.28f) / ((rawProg - 2f) + 0.36f)
                                    else -> rawProg
                                }

                                val rawVel = (dx / slotWidthPx) / dtSec
                                smoothedVel = smoothedVel * 0.58f + rawVel * 0.42f

                                val snappedAnchor = physics.updateDragTarget(
                                    overProg = overProg,
                                    smoothedVel = smoothedVel,
                                    dyNorm = dyNorm
                                )

                                currentOnDragProgress(clampedProg)

                                if (snappedAnchor && physics.magneticAnchor != lastHapticZoneRef[0]) {
                                    lastHapticZoneRef[0] = physics.magneticAnchor
                                    currentOnHaptic()
                                }
                            }
                        }
                    }
                }
            }
            .testTag("magnifier_glass_bottom_dock"),
        contentAlignment = Alignment.Center
    ) {
        // ==========================================
        // LAYER 1: TRANSLUCENT LIQUID-GLASS DOCK CAPSULE
        // ==========================================
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val lean = physics.lean.coerceIn(-1f, 1f)
                    val breath = physics.breath.coerceIn(0f, 1.2f)
                    translationX = lean * dockLeanMaxPx
                    scaleX = 1f + breath * 0.032f + abs(lean) * 0.018f
                    scaleY = 1f + breath * 0.048f - abs(lean) * 0.016f
                }
        ) {
            val e = physics.glass.coerceIn(0f, 1f)
            val lean = physics.lean.coerceIn(-1f, 1f)
            val lensCenterX = computeLensRectInOverlay().center.x - lensPadXPx - lean * dockLeanMaxPx
            drawTranslucentGlassDockBar(
                dockRect = Rect(0f, 0f, size.width, size.height),
                path = reusableDockPath,
                topColor = dockGlassTop,
                midColor = dockGlassMid,
                bottomColor = dockGlassBottom,
                rimTop = dockRimTop,
                rimBottom = dockRimBottom,
                isLight = isLight,
                accentAmber = accentAmber,
                lensCenterX = lensCenterX,
                lensGlow = e
            )
        }

        // ==========================================
        // LAYER 2: ELEVATED LIQUID DROPLET SHADOW & RESTING MATTE PILL
        // ==========================================
        Canvas(
            modifier = Modifier
                .requiredSize(width = overlayWidth, height = overlayHeight)
                .testTag("magnifier_glass_slider_pill")
        ) {
            val e = physics.glass.coerceIn(0f, 1f)
            val bloom = physics.bloom.coerceIn(0f, 1f)
            drawLiquidDropletBackdrop(
                lensRect = computeLensRectInOverlay(),
                path = reusableLensPath,
                e = e,
                bloom = bloom,
                isLight = isLight,
                dockSliderBg = dockSliderBg,
                dockActiveRimColor = dockActiveRimColor,
                outerHaloBrush = outerHaloBrush,
                innerGlowBrush = innerGlowBrush
            )
        }

        // ==========================================
        // LAYER 3a: UNSELECTED ICONS (cut out smoothly inside droplet)
        // ==========================================
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val lean = physics.lean.coerceIn(-1f, 1f)
                    val breath = physics.breath.coerceIn(0f, 1.2f)
                    translationX = lean * dockLeanMaxPx
                    scaleX = 1f + breath * 0.032f + abs(lean) * 0.018f
                    scaleY = 1f + breath * 0.048f - abs(lean) * 0.016f
                }
                .testTag("dock_icons_row")
        ) {
            val lean = physics.lean.coerceIn(-1f, 1f)
            val dockShiftPx = lean * dockLeanMaxPx
            val lensOverlay = computeLensRectInOverlay()
            val cutRect = Rect(
                left = lensOverlay.left - lensPadXPx - dockShiftPx,
                top = lensOverlay.top - lensPadYPx,
                right = lensOverlay.right - lensPadXPx - dockShiftPx,
                bottom = lensOverlay.bottom - lensPadYPx
            )
            val cutR = cutRect.height * 0.5f
            reusableCutoutPath.reset()
            reusableCutoutPath.addRoundRect(RoundRect(cutRect, CornerRadius(cutR, cutR)))

            clipPath(path = reusableCutoutPath, clipOp = ClipOp.Difference) {
                for (index in 0..2) {
                    val left = slotCentersPx[index] - iconSizePx * 0.5f
                    val top = (size.height - iconSizePx) * 0.5f
                    translate(left = left, top = top) {
                        with(painters[index]) {
                            draw(
                                size = Size(iconSizePx, iconSizePx),
                                colorFilter = ColorFilter.tint(unselectedTint)
                            )
                        }
                    }
                }
            }
        }

        // ==========================================
        // LAYER 3b: FULL-SCENE REFRACTED LIQUID GLASS LENS (zero-recomposition layer!)
        // ==========================================
        Box(
            modifier = Modifier
                .requiredSize(width = overlayWidth, height = overlayHeight)
                .graphicsLayer {
                    val e = physics.glass.coerceIn(0f, 1f)
                    if (lensShader != null && e > 0.015f) {
                        val lr = computeLensRectInOverlay()
                        val rawSpan = (physics.right - physics.left).coerceAtLeast(0.58f)
                        val stretch = ((rawSpan - 1f).coerceIn(-0.6f, 0.9f)) * 1.4f
                        renderEffect = lensShader.createRenderEffect(
                            centerX = lr.center.x,
                            centerY = lr.center.y,
                            halfWidth = lr.width * 0.5f,
                            halfHeight = lr.height * 0.5f,
                            cornerRadius = lr.height * 0.5f,
                            glassAmount = e,
                            velocityStretch = stretch,
                            refractPx = refractPx,
                            chromatic = 0.68f,
                            magnifyScale = 1.20f,
                            tintStrength = tintStrength,
                            tintR = accentAmber.red,
                            tintG = accentAmber.green,
                            tintB = accentAmber.blue,
                            isLight = isLight
                        )
                    } else {
                        renderEffect = null
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val e = physics.glass.coerceIn(0f, 1f)
                val lean = physics.lean.coerceIn(-1f, 1f)
                val breath = physics.breath.coerceIn(0f, 1.2f)
                val dockShiftPx = lean * dockLeanMaxPx
                val dockScaleX = 1f + breath * 0.032f + abs(lean) * 0.018f
                val dockScaleY = 1f + breath * 0.048f - abs(lean) * 0.016f
                val lensRect = computeLensRectInOverlay()
                val useShader = lensShader != null && e > 0.015f

                val dockRectInOverlay = Rect(
                    left = lensPadXPx + dockShiftPx - (dockWidthPx * (dockScaleX - 1f)) * 0.5f,
                    top = lensPadYPx - (dockHeightPx * (dockScaleY - 1f)) * 0.5f,
                    right = lensPadXPx + dockShiftPx + dockWidthPx + (dockWidthPx * (dockScaleX - 1f)) * 0.5f,
                    bottom = lensPadYPx + dockHeightPx + (dockHeightPx * (dockScaleY - 1f)) * 0.5f
                )

                val drawActiveIcons: DrawScope.(ColorFilter, Float) -> Unit = { filter, xOff ->
                    val dropletCX = lensRect.center.x - lensPadXPx
                    for (index in 0..2) {
                        val dist = abs(dropletCX - slotCentersPx[index])
                        val proximity = (1f - (dist / (slotWidthPx * 1.15f))).coerceIn(0f, 1f)
                        val smoothProx = (1f - cos(proximity * PI.toFloat())) * 0.5f
                        val iconScale = if (useShader) {
                            1f + 0.08f * smoothProx * e + (if (currentSelectedTab == index && e < 0.05f) 0.07f else 0f)
                        } else {
                            1f + 0.22f * smoothProx * e + (if (currentSelectedTab == index && e < 0.05f) 0.07f else 0f)
                        }
                        val drawSize = iconSizePx * iconScale
                        val cx = lensPadXPx + slotCentersPx[index] + dockShiftPx + xOff
                        val cy = lensPadYPx + dockHeightPx * 0.5f
                        translate(left = cx - drawSize * 0.5f, top = cy - drawSize * 0.5f) {
                            with(painters[index]) {
                                draw(size = Size(drawSize, drawSize), colorFilter = filter)
                            }
                        }
                    }
                }

                if (useShader) {
                    drawTranslucentGlassDockBar(
                        dockRect = dockRectInOverlay,
                        path = reusableDockPath,
                        topColor = refractDockTop,
                        midColor = refractDockMid,
                        bottomColor = refractDockBottom,
                        rimTop = refractRimTop,
                        rimBottom = refractRimBottom,
                        isLight = isLight,
                        accentAmber = accentAmber,
                        lensCenterX = lensRect.center.x,
                        lensGlow = e
                    )
                    drawActiveIcons(activeIconFilter, 0f)
                } else {
                    reusableLensPath.reset()
                    val r = lensRect.height * 0.5f
                    reusableLensPath.addRoundRect(RoundRect(lensRect, CornerRadius(r, r)))
                    clipPath(reusableLensPath) {
                        if (e > 0.04f) {
                            val disp = fallbackDispPx * e
                            drawActiveIcons(ColorFilter.tint(accentAmber.copy(alpha = 0.50f * e)), -disp)
                            drawActiveIcons(ColorFilter.tint(Color(0xFF6AD5FF).copy(alpha = 0.32f * e)), disp)
                        }
                        drawActiveIcons(activeIconFilter, 0f)
                    }
                }
            }
        }

        // Invisible testTag anchors preserving automated test compatibility
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = innerPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (index in 0..2) {
                Box(
                    modifier = Modifier
                        .width(slotWidth)
                        .height(dockHeight)
                        .testTag("dock_icon_$index")
                )
            }
        }

        // ==========================================
        // LAYER 4: SIGNATURE LIGHT ORANGE GLOW THIN BORDER (border highlights removed)
        // ==========================================
        Canvas(
            modifier = Modifier.requiredSize(width = overlayWidth, height = overlayHeight)
        ) {
            val e = physics.glass.coerceIn(0f, 1f)
            val bloom = physics.bloom.coerceIn(0f, 1f)
            if (e > 0.01f || bloom > 0.01f) {
                drawLiquidDropletGlowBorder(
                    lensRect = computeLensRectInOverlay(),
                    e = e,
                    bloom = bloom,
                    isLight = isLight,
                    accentAmber = accentAmber,
                    accentCoral = accentCoral
                )
            }
        }
    }
}

internal fun DrawScope.drawTranslucentGlassDockBar(
    dockRect: Rect,
    path: Path,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    rimTop: Color,
    rimBottom: Color,
    isLight: Boolean,
    accentAmber: Color,
    lensCenterX: Float,
    lensGlow: Float
) {
    val r = dockRect.height * 0.5f
    val corner = CornerRadius(r, r)
    path.reset()
    path.addRoundRect(RoundRect(dockRect, corner))

    clipPath(path) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(topColor, midColor, bottomColor),
                startY = dockRect.top,
                endY = dockRect.bottom
            ),
            topLeft = dockRect.topLeft,
            size = dockRect.size
        )

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isLight) 0.144f else 0.066f),
                    Color.Transparent
                ),
                startY = dockRect.top,
                endY = dockRect.top + dockRect.height * 0.42f
            ),
            topLeft = dockRect.topLeft,
            size = Size(dockRect.width, dockRect.height * 0.42f)
        )

        if (lensGlow > 0.02f) {
            val warmGlow = lerp(Color.White, accentAmber, 0.55f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        warmGlow.copy(alpha = (if (isLight) 0.084f else 0.096f) * lensGlow),
                        Color.Transparent
                    ),
                    center = Offset(lensCenterX, dockRect.center.y),
                    radius = dockRect.height * 1.45f
                ),
                topLeft = dockRect.topLeft,
                size = dockRect.size
            )
        }
    }

    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(rimTop, rimTop.copy(alpha = rimTop.alpha * 0.35f), rimBottom),
            startY = dockRect.top,
            endY = dockRect.bottom
        ),
        topLeft = dockRect.topLeft,
        size = dockRect.size,
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx())
    )
}

internal fun DrawScope.drawLiquidDropletBackdrop(
    lensRect: Rect,
    path: Path,
    e: Float,
    bloom: Float,
    isLight: Boolean,
    dockSliderBg: Color,
    dockActiveRimColor: Color,
    outerHaloBrush: Brush,
    innerGlowBrush: Brush,
    metricScale: Float = 1f
) {
    val l = lensRect.left
    val t = lensRect.top
    val w = lensRect.width
    val h = lensRect.height
    val r = h * 0.5f
    val corner = CornerRadius(r, r)
    val glow = maxOf(e * 0.90f, bloom).coerceIn(0f, 1f)

    // Soft outer amber-to-coral halo bloom around the sliding slab (matching Play button halo)
    if (glow > 0.01f) {
        val haloScale = 0.85f + 0.35f * glow
        val haloRx = (w * 0.5f + h * 0.44f) * haloScale
        val haloRy = (h * 0.95f) * haloScale
        withTransform({
            translate(left = lensRect.center.x, top = lensRect.center.y)
            scale(scaleX = haloRx, scaleY = haloRy, pivot = Offset.Zero)
        }) {
            drawCircle(
                brush = outerHaloBrush,
                radius = 1f,
                center = Offset.Zero,
                alpha = glow * 0.55f
            )
        }
    }

    if (e > 0.02f) {
        val layers = 3
        for (i in layers downTo 1) {
            val frac = i / layers.toFloat()
            val spread = (1.6f + e * 4.2f) * frac.dp.toPx() * metricScale
            val yOff = (1.6f + e * 3.8f) * frac.dp.toPx() * metricScale
            val a = ((if (isLight) 0.08f else 0.30f) * e / frac).coerceIn(0.02f, 0.30f)
            drawRoundRect(
                color = Color.Black.copy(alpha = a),
                topLeft = Offset(l - spread, t - spread * 0.25f + yOff),
                size = Size(w + spread * 2f, h + spread * 1.35f),
                cornerRadius = CornerRadius(r + spread, r + spread)
            )
        }
    }

    val restAlpha = (1f - e * 0.88f).coerceIn(0f, 1f)
    if (restAlpha > 0.01f) {
        drawRoundRect(
            color = dockSliderBg.copy(alpha = restAlpha * (if (isLight) 0.92f else 0.72f)),
            topLeft = Offset(l, t),
            size = Size(w, h),
            cornerRadius = corner
        )
        drawRoundRect(
            color = dockActiveRimColor.copy(alpha = dockActiveRimColor.alpha * restAlpha),
            topLeft = Offset(l, t),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx())
        )
    }

    // Inner amber-to-coral radial glow clipped inside the slab (matching Play button glow)
    if (glow > 0.01f) {
        path.reset()
        path.addRoundRect(RoundRect(lensRect, corner))
        clipPath(path) {
            withTransform({
                translate(left = lensRect.center.x, top = lensRect.center.y)
                scale(
                    scaleX = (w * 0.62f).coerceAtLeast(1f),
                    scaleY = (h * 0.78f).coerceAtLeast(1f),
                    pivot = Offset.Zero
                )
            }) {
                drawCircle(
                    brush = innerGlowBrush,
                    radius = 1f,
                    center = Offset.Zero,
                    alpha = glow * 0.65f
                )
            }
        }
    }
}

internal fun DrawScope.drawLiquidDropletGlowBorder(
    lensRect: Rect,
    e: Float,
    bloom: Float,
    isLight: Boolean,
    accentAmber: Color,
    accentCoral: Color
) {
    val l = lensRect.left
    val t = lensRect.top
    val w = lensRect.width
    val h = lensRect.height
    val r = h * 0.5f
    val inset = 0.5.dp.toPx()

    val glow = maxOf(e * 0.90f, bloom).coerceIn(0f, 1f)
    val borderPresence = maxOf(e, bloom).coerceIn(0f, 1f)
    val baseBorder = accentAmber.copy(alpha = 0.45f)
    val peakBorder = if (isLight) accentCoral.copy(alpha = 0.68f) else accentAmber.copy(alpha = 0.85f)
    val rimColor = lerp(baseBorder, peakBorder, glow * 0.85f)

    // Signature uniform thin 1dp border around the slab while animating (matching timer Play button)
    drawRoundRect(
        color = rimColor.copy(alpha = rimColor.alpha * borderPresence),
        topLeft = Offset(l + inset, t + inset),
        size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius((r - inset).coerceAtLeast(1f)),
        style = Stroke(width = 1.dp.toPx())
    )
}

/**
 * Compact vertical floating pill rail used in landscape mode for Execution (Window 1)
 * and Insights (Window 2), mirroring the exact dark/light surface pill, active circular
 * highlight, and iconography of [MagnifierGlassBottomDock].
 */
@Composable
fun LandscapeVerticalDockRail(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onHapticFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val railWidth = 56.dp
    val slotSize = 48.dp
    val innerPadding = 4.dp
    val slotGap = 4.dp
    val railHeight = (innerPadding * 2) + (slotSize * 3) + (slotGap * 2)

    val safeSelectedTab = selectedTab.coerceIn(0, 2)
    val targetIndicatorY = innerPadding + (slotSize + slotGap) * safeSelectedTab
    val animatedIndicatorY by animateDpAsState(
        targetValue = targetIndicatorY,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "vertical_rail_indicator_y"
    )

    val tabIcons = listOf(
        Icons.Default.Schedule to "Focus Window",
        Icons.Default.TaskAlt to "Execution Window",
        Icons.Default.BarChart to "Insights Window"
    )

    val railBorderBrush = Brush.verticalGradient(
        listOf(AppTheme.glassBorderTopColor, AppTheme.glassBorderBottomColor)
    )
    Box(
        modifier = modifier
            .size(width = railWidth, height = railHeight)
            .background(AppTheme.dockCapsuleBg, CircleShape)
            .border(1.dp, railBorderBrush, CircleShape)
            .testTag("landscape_vertical_dock_rail"),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .offset(y = animatedIndicatorY)
                .size(slotSize)
                .clip(CircleShape)
                .background(AppTheme.dockSliderBg)
                .border(1.dp, AppTheme.dockActiveRimColor, CircleShape)
                .testTag("landscape_dock_active_highlight")
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(slotGap)
        ) {
            tabIcons.forEachIndexed { index, (icon, desc) ->
                val isSelected = safeSelectedTab == index
                val iconTint = if (isSelected) AppTheme.accentAmber else AppTheme.dockIconUnselected
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                    label = "vertical_rail_icon_scale_$index"
                )

                val slotInteraction = remember { MutableInteractionSource() }
                val slotPhysics = rememberLiquidJellyPhysics()
                Box(
                    modifier = Modifier
                        .size(slotSize)
                        .liquidPressBloom(
                            interactionSource = slotInteraction,
                            shape = CircleShape,
                            expandAmount = 0.09f,
                            consumeDragInsideDetach = true,
                            externalPhysics = slotPhysics
                        )
                        .clickable(
                            enabled = enabled,
                            interactionSource = slotInteraction,
                            indication = null
                        ) {
                            if (index == safeSelectedTab) {
                                onHapticFeedback()
                            }
                            onSelectTab(index)
                        }
                        .testTag("landscape_dock_icon_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = desc,
                        tint = iconTint,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                            .liquidPressContentTint(
                                interactionSource = slotInteraction,
                                physics = slotPhysics
                            )
                    )
                }
            }
        }
    }
}
