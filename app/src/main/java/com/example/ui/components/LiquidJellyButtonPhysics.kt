package com.example.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.channels.Channel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Shared frame-locked semi-implicit Euler spring integrator implementing the exact same
 * jelly, stretchy, rubbery drag-pull physics as the bottom dock slider for EVERY button.
 *
 * - On press: inflates with a luminous amber-to-coral outer halo and 3-layer 3D cast shadow.
 * - On drag: stretches elastically toward the finger (polar stretch on circular/compact buttons,
 *   clean axis-aligned stretch-and-bulge on wide pills/rows) while its glow & shadow dynamically
 *   deform in lockstep with the exact button shape.
 * - On dragging far enough away (detach radius) OR lifting: recoils with an underdamped
 *   rubbery jelly overshoot back to 1.0x rest size and smoothly fades the glow/shadow.
 *
 * All animated outputs are read strictly inside draw phases -> 0 per-frame recompositions,
 * 0% CPU when settled (parks on [wakeSignal]).
 */
@Stable
class LiquidJellyButtonPhysics {
    // Public snapshot states read ONLY inside drawWithContent {}
    var press by mutableFloatStateOf(0f)
        private set
    var glow by mutableFloatStateOf(0f)
        private set
    var pullX by mutableFloatStateOf(0f)
        private set
    var pullY by mutableFloatStateOf(0f)
        private set
    var stretch by mutableFloatStateOf(0f)
        private set
    var angleDeg by mutableFloatStateOf(0f)
        private set
    var axisStretchX by mutableFloatStateOf(0f)
        private set
    var axisStretchY by mutableFloatStateOf(0f)
        private set

    // Flipped at most twice per gesture (start / full settle) for zIndex elevation
    var isElevated by mutableStateOf(false)
        private set

    // Continuous spring velocities
    private var pressVel = 0f
    private var pullXVel = 0f
    private var pullYVel = 0f
    private var stretchVel = 0f
    private var axisXVel = 0f
    private var axisYVel = 0f

    // Targets
    private var targetPress = 0f
    private var targetPullX = 0f
    private var targetPullY = 0f
    private var targetStretch = 0f
    private var targetAxisX = 0f
    private var targetAxisY = 0f

    // Gesture & bloom decay state
    var isTracking = false
        private set
    var isDetached = false
        private set
    private var externalPressed = false
    private var glowHoldTimerSec = 0f
    private var lastDirX = 0f
    private var lastDirY = 0f

    val wakeSignal = Channel<Unit>(Channel.CONFLATED)

    private fun wake() {
        if (!isElevated) isElevated = true
        wakeSignal.trySend(Unit)
    }

    fun setExternalPressed(pressed: Boolean) {
        if (externalPressed == pressed) return
        externalPressed = pressed
        if (isTracking) return // Pointer drag loop owns state when actively tracking
        if (pressed) {
            targetPress = 1f
            glow = 1f
            glowHoldTimerSec = maxOf(glowHoldTimerSec, 0.26f)
            wake()
        } else {
            targetPress = 0f
            targetPullX = 0f
            targetPullY = 0f
            targetStretch = 0f
            targetAxisX = 0f
            targetAxisY = 0f
            glowHoldTimerSec = maxOf(glowHoldTimerSec, 0.26f)
            wake()
        }
    }

    fun onPointerDown(pos: Offset, size: Size, maxShiftPx: Float, detachMarginPx: Float) {
        isTracking = true
        isDetached = false
        targetPress = 1f
        glow = 1f
        glowHoldTimerSec = maxOf(glowHoldTimerSec, 0.26f)
        updatePullTarget(pos, size, maxShiftPx, detachMarginPx)
        wake()
    }

    fun onPointerMove(pos: Offset, size: Size, maxShiftPx: Float, detachMarginPx: Float) {
        if (!isTracking) return
        val edgeDist = edgeDistance(pos, size)

        if (!isDetached && edgeDist > detachMarginPx) {
            // Finger went far enough away: tight elastic detach with crisp snap-back impulse
            isDetached = true
            pullXVel -= lastDirX * 175f
            pullYVel -= lastDirY * 175f
            stretchVel -= 3.4f
            axisXVel -= abs(lastDirX) * 2.5f
            axisYVel -= abs(lastDirY) * 2.5f
            pressVel -= 2.4f
            targetPress = 0f
            targetPullX = 0f
            targetPullY = 0f
            targetStretch = 0f
            targetAxisX = 0f
            targetAxisY = 0f
            glowHoldTimerSec = minOf(glowHoldTimerSec, 0.14f)
            wake()
            return
        }

        if (isDetached) {
            // Hysteresis re-latch if finger comes back onto the button
            if (edgeDist < detachMarginPx * 0.45f) {
                isDetached = false
                targetPress = 1f
                glow = maxOf(glow, 0.85f)
                glowHoldTimerSec = maxOf(glowHoldTimerSec, 0.32f)
                updatePullTarget(pos, size, maxShiftPx, detachMarginPx)
                wake()
            }
            return
        }

        updatePullTarget(pos, size, maxShiftPx, detachMarginPx)
        wake()
    }

    fun onPointerUp() {
        val wasAttached = isTracking && !isDetached
        isTracking = false
        isDetached = false
        if (wasAttached) {
            val mag = hypot(pullX, pullY)
            if (mag > 1.5f) {
                // Crisp, taut rubbery snap-back recoil on lift
                pullXVel -= lastDirX * 105f
                pullYVel -= lastDirY * 105f
                stretchVel -= 2.1f
            }
            glowHoldTimerSec = maxOf(glowHoldTimerSec, 0.26f)
        }
        targetPress = if (externalPressed) 1f else 0f
        targetPullX = 0f
        targetPullY = 0f
        targetStretch = 0f
        targetAxisX = 0f
        targetAxisY = 0f
        wake()
    }

    private fun updatePullTarget(pos: Offset, size: Size, maxShiftPx: Float, detachMarginPx: Float) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val dx = pos.x - cx
        val dy = pos.y - cy
        val dist = hypot(dx, dy)

        if (dist > 2f) {
            val ux = dx / dist
            val uy = dy / dist
            lastDirX = ux
            lastDirY = uy
            angleDeg = (atan2(uy, ux) * (180.0 / PI)).toFloat()

            // Hyperbolic rubber-band pull matching MagnifierGlassBottomDock's over-drag resistance
            val shiftMag = rubberBand(dist, maxShiftPx)
            targetPullX = ux * shiftMag
            targetPullY = uy * shiftMag

            val pullNorm = (shiftMag / maxShiftPx.coerceAtLeast(1f)).coerceIn(0f, 1.0f)
            val edgeDist = edgeDistance(pos, size)
            val edgeNorm = (edgeDist / detachMarginPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val tension = maxOf(pullNorm * 0.72f, (pullNorm * 0.45f + edgeNorm * 0.50f)).coerceIn(0f, 0.95f)

            targetStretch = tension
            targetAxisX = abs(ux) * tension
            targetAxisY = abs(uy) * tension
        } else {
            targetPullX = 0f
            targetPullY = 0f
            targetStretch = 0f
            targetAxisX = 0f
            targetAxisY = 0f
        }

        targetPress = 1f
        glow = 1f
    }

    /**
     * Advances coupled springs using 2 sub-steps per frame for rock-solid 60/90/120Hz stability.
     * Returns true while any state is still moving or glowing.
     */
    fun step(rawDtSec: Float): Boolean {
        val dtTotal = rawDtSec.coerceIn(0.001f, 0.032f)
        val pulling = (isTracking && !isDetached) || (externalPressed && !isTracking)

        // Smooth glow bloom attack while active; crisp 260ms decay after release/detach
        if (pulling) {
            glow = (glow + dtTotal * 12f).coerceAtMost(1f)
        } else {
            if (glowHoldTimerSec > 0f) {
                glowHoldTimerSec = (glowHoldTimerSec - dtTotal).coerceAtLeast(0f)
                glow = (glowHoldTimerSec / 0.26f).coerceIn(0f, 1f)
            } else {
                glow = 0f
            }
        }

        // Tighter, more resistant stretch and snappier shrink-back
        val pressStiff = if (pulling) 660f else 420f
        val pressDamp = if (pulling) 0.70f else 0.58f

        val pullStiff = if (pulling) 560f else 460f
        val pullDamp = if (pulling) 0.66f else 0.54f

        val stretchStiff = if (pulling) 540f else 440f
        val stretchDamp = if (pulling) 0.64f else 0.54f

        val subSteps = 2
        val dt = dtTotal / subSteps

        for (i in 0 until subSteps) {
            run {
                val c = 2f * pressDamp * sqrt(pressStiff)
                val a = (targetPress - press) * pressStiff - pressVel * c
                pressVel += a * dt
                press += pressVel * dt
            }
            run {
                val c = 2f * pullDamp * sqrt(pullStiff)
                val ax = (targetPullX - pullX) * pullStiff - pullXVel * c
                val ay = (targetPullY - pullY) * pullStiff - pullYVel * c
                pullXVel += ax * dt
                pullYVel += ay * dt
                pullX += pullXVel * dt
                pullY += pullYVel * dt
            }
            run {
                val c = 2f * stretchDamp * sqrt(stretchStiff)
                val a = (targetStretch - stretch) * stretchStiff - stretchVel * c
                stretchVel += a * dt
                stretch += stretchVel * dt
            }
            run {
                val c = 2f * stretchDamp * sqrt(stretchStiff)
                val ax = (targetAxisX - axisStretchX) * stretchStiff - axisXVel * c
                val ay = (targetAxisY - axisStretchY) * stretchStiff - axisYVel * c
                axisXVel += ax * dt
                axisYVel += ay * dt
                axisStretchX += axisXVel * dt
                axisStretchY += axisYVel * dt
            }
        }

        val stillMoving =
            pulling || glowHoldTimerSec > 0f || glow > 0.004f ||
                abs(press - targetPress) > 0.001f || abs(pressVel) > 0.005f ||
                abs(pullX - targetPullX) > 0.05f || abs(pullXVel) > 0.5f ||
                abs(pullY - targetPullY) > 0.05f || abs(pullYVel) > 0.5f ||
                abs(stretch - targetStretch) > 0.001f || abs(stretchVel) > 0.005f ||
                abs(axisStretchX - targetAxisX) > 0.001f || abs(axisXVel) > 0.005f ||
                abs(axisStretchY - targetAxisY) > 0.001f || abs(axisYVel) > 0.005f

        if (!stillMoving) {
            press = targetPress
            pullX = targetPullX
            pullY = targetPullY
            stretch = targetStretch
            axisStretchX = targetAxisX
            axisStretchY = targetAxisY
            pressVel = 0f
            pullXVel = 0f
            pullYVel = 0f
            stretchVel = 0f
            axisXVel = 0f
            axisYVel = 0f
            if (!isTracking && glow <= 0.004f) {
                glow = 0f
                isElevated = false
            }
        }
        return stillMoving
    }

    /**
     * Applies the exact jelly deformation transform around the element center.
     * Used identically for outer halo glow, 3-layer 3D cast shadow, AND the button content
     * (background, border, icon/text, inner glow) so glow and shadow stay locked to the shape.
     */
    fun DrawScope.withJellyTransform(
        expandAmount: Float,
        extraScale: Float = 1f,
        block: DrawScope.() -> Unit
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val baseScale = (1f + expandAmount * press) * extraScale
        val aspect = maxOf(w, h) / minOf(w, h).coerceAtLeast(1f)

        if (aspect <= 1.65f) {
            // Compact / circular / near-square button: tight 360-degree polar jelly stretch toward finger
            val maxStretchGain = (0.14f + expandAmount * 0.40f).coerceIn(0.11f, 0.20f)
            val s = stretch.coerceIn(-0.40f, 0.95f)
            val alongScale = (baseScale + s * maxStretchGain).coerceAtLeast(0.82f)
            val perpScale = (baseScale / (1f + s * maxStretchGain * 0.58f)).coerceIn(0.82f, 1.18f)
            val angle = angleDeg

            withTransform({
                translate(left = pullX, top = pullY)
                rotate(degrees = angle, pivot = Offset(cx, cy))
                scale(scaleX = alongScale, scaleY = perpScale, pivot = Offset(cx, cy))
                rotate(degrees = -angle, pivot = Offset(cx, cy))
            }) {
                block()
            }
        } else {
            // Wide pill / row / card: tight axis-aligned stretch-and-bulge with legible text
            val sxGain = (expandAmount * 0.72f).coerceIn(0.025f, 0.09f)
            val syGain = (expandAmount * 1.10f).coerceIn(0.04f, 0.14f)
            val ax = axisStretchX.coerceIn(-0.35f, 0.95f)
            val ay = axisStretchY.coerceIn(-0.35f, 0.95f)
            val sx = (baseScale + ax * sxGain - ay * syGain * 0.24f).coerceAtLeast(0.91f)
            val sy = (baseScale + ay * syGain - ax * sxGain * 0.30f).coerceAtLeast(0.89f)

            withTransform({
                translate(left = pullX * 0.62f, top = pullY * 0.62f)
                scale(scaleX = sx, scaleY = sy, pivot = Offset(cx, cy))
            }) {
                block()
            }
        }
    }

    private companion object {
        fun edgeDistance(pos: Offset, size: Size): Float {
            val outX = maxOf(0f, -pos.x, pos.x - size.width)
            val outY = maxOf(0f, -pos.y, pos.y - size.height)
            return hypot(outX, outY)
        }

        fun rubberBand(value: Float, maxLimit: Float): Float {
            val absV = abs(value)
            if (absV < 0.001f || maxLimit <= 0.001f) return 0f
            val sign = if (value >= 0f) 1f else -1f
            return sign * (absV * maxLimit) / (absV + maxLimit * 2.15f)
        }
    }
}

/**
 * Remembers and drives a single [LiquidJellyButtonPhysics] instance on a frame-locked
 * `withFrameNanos` loop that parks completely when idle (0% idle CPU, 0 recompositions).
 */
@Composable
fun rememberLiquidJellyPhysics(): LiquidJellyButtonPhysics {
    val physics = remember { LiquidJellyButtonPhysics() }
    LaunchedEffect(physics) {
        while (true) {
            var lastNs = 0L
            while (true) {
                var running = false
                withFrameNanos { frameNs ->
                    val dt = if (lastNs == 0L) 1f / 60f else (frameNs - lastNs) / 1_000_000_000f
                    lastNs = frameNs
                    running = physics.step(dt)
                }
                if (!running) break
            }
            physics.wakeSignal.receive()
        }
    }
    return physics
}

/**
 * Unified jelly drag-pull interaction modifier with dynamic glow & shadow deformation.
 *
 * - Observes pointer events passively in [PointerEventPass.Initial] so `clickable` taps,
 *   accessibility, and parent scrolling stay 100% intact.
 * - When [consumeDragInsideDetach] is true (standalone floating/header/transport/dialog buttons),
 *   pointer moves beyond `touchSlop` inside the detach radius are consumed so parent horizontal
 *   page swipes never hijack the button stretch.
 * - Both the outer signature amber-to-coral halo glow AND the 3-layer 3D cast shadow are drawn
 *   inside the exact same jelly transform matrix as the button content so they dynamically warp,
 *   elongate, and recoil with the button's exact shape!
 */
fun Modifier.liquidJellyPressBloom(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    expandAmount: Float = 0.08f,
    whiteAlpha: Float = 0.24f,
    amberAlpha: Float = 0.14f,
    primaryGlowColor: Color? = null,
    secondaryGlowColor: Color? = null,
    glowRange: Dp = SignatureGlowRange,
    shadowCornerRadius: Dp? = null,
    restingShadowIntensity: Float = 0f,
    shadowOffsetX: Dp = 0.dp,
    shadowOffsetY: Dp = 0.dp,
    detachMargin: Dp = 52.dp,
    consumeDragInsideDetach: Boolean = false,
    extraGlowProvider: (() -> Float)? = null,
    extraScaleProvider: (() -> Float)? = null,
    clipBeforeTransform: Boolean = true,
    enabled: Boolean = true,
    enableStretch: Boolean = true,
    externalPhysics: LiquidJellyButtonPhysics? = null
): Modifier = composed {
    val physics = externalPhysics ?: rememberLiquidJellyPhysics()
    val isPressed by interactionSource.collectIsPressedAsState()
    val density = LocalDensity.current

    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val resolvedPrimary = primaryGlowColor ?: accentAmber
    val resolvedSecondary = secondaryGlowColor ?: accentCoral

    LaunchedEffect(isPressed, enabled) {
        if (enabled) {
            physics.setExternalPressed(isPressed)
        } else {
            physics.setExternalPressed(false)
            physics.onPointerUp()
        }
    }

    val outerHaloBrush = remember(isLight, resolvedPrimary, resolvedSecondary) {
        Brush.radialGradient(
            colors = listOf(
                resolvedPrimary.copy(alpha = if (isLight) 0.30f else 0.44f),
                resolvedSecondary.copy(alpha = if (isLight) 0.15f else 0.22f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }

    val resolvedPrimaryAlpha = if (isLight) whiteAlpha * 1.25f else whiteAlpha
    val resolvedSecondaryAlpha = if (isLight) amberAlpha * 1.1f else amberAlpha

    val detachMarginPx = with(density) { detachMargin.toPx() }
    val minShiftPx = with(density) { 7.dp.toPx() }
    val maxShiftCapPx = with(density) { 15.dp.toPx() }

    val innerContentModifier = if (clipBeforeTransform) {
        Modifier
            .clip(shape)
            .drawWithContent {
                drawContent()
                val extraG = extraGlowProvider?.invoke() ?: 0f
                val glowNow = maxOf(physics.glow, extraG).coerceIn(0f, 1f)
                if (glowNow > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                resolvedPrimary.copy(alpha = resolvedPrimaryAlpha * glowNow),
                                resolvedSecondary.copy(alpha = resolvedSecondaryAlpha * glowNow),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = (maxOf(size.width, size.height) * 0.72f).coerceAtLeast(1f)
                        )
                    )
                }
            }
    } else {
        Modifier
    }

    this
        .zIndex(if (physics.isElevated) 1f else 0f)
        .pointerInput(interactionSource, consumeDragInsideDetach, detachMarginPx, enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                val compSize = Size(size.width.toFloat(), size.height.toFloat())
                val maxShiftPx = (minOf(compSize.width, compSize.height) * 0.26f)
                    .coerceIn(minShiftPx, maxShiftCapPx)
                val touchSlop = viewConfiguration.touchSlop

                physics.onPointerDown(down.position, compSize, maxShiftPx, detachMarginPx)

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: event.changes.firstOrNull()
                        ?: break

                    if (!change.pressed) {
                        physics.onPointerUp()
                        break
                    }

                    val dragDist = (change.position - down.position).getDistance()
                    if (consumeDragInsideDetach && !physics.isDetached && dragDist > touchSlop) {
                        change.consume()
                    }
                    physics.onPointerMove(change.position, compSize, maxShiftPx, detachMarginPx)
                }
            }
        }
        .drawWithContent {
            val extraG = extraGlowProvider?.invoke() ?: 0f
            val extraS = extraScaleProvider?.invoke() ?: 1f
            val glowNow = maxOf(physics.glow, extraG).coerceIn(0f, 1f)
            val shadowIntensity = maxOf(glowNow, restingShadowIntensity).coerceIn(0f, 1f)
            val cornerPx = shadowCornerRadius?.toPx() ?: (minOf(size.width, size.height) * 0.5f)
            val offXPx = shadowOffsetX.toPx()
            val offYPx = shadowOffsetY.toPx()

            val drawLayerContent: DrawScope.() -> Unit = {
                if (glowNow > 0.01f) {
                    drawSignatureOuterGlow(
                        centerX = size.width * 0.5f,
                        centerY = size.height * 0.5f,
                        halfWidth = size.width * 0.5f,
                        halfHeight = size.height * 0.5f,
                        brush = outerHaloBrush,
                        intensity = glowNow,
                        isLight = isLight,
                        glowRange = glowRange
                    )
                }
                if (shadowIntensity > 0.02f) {
                    drawSignatureDockShadow(
                        left = 0f,
                        top = 0f,
                        width = size.width,
                        height = size.height,
                        cornerRadius = cornerPx,
                        intensity = shadowIntensity,
                        isLight = isLight,
                        offsetX = offXPx,
                        offsetY = offYPx
                    )
                }
                this@drawWithContent.drawContent()
            }

            if (enableStretch) {
                with(physics) {
                    withJellyTransform(
                        expandAmount = expandAmount,
                        extraScale = extraS
                    ) {
                        drawLayerContent()
                    }
                }
            } else {
                drawLayerContent()
            }
        }
        .then(innerContentModifier)
}

/**
 * Zero-recomposition foreground tint modifier that smoothly shifts an Icon or Text color
 * to the signature orange accent in lockstep with a shared [LiquidJellyButtonPhysics] glow.
 */
fun Modifier.liquidGlowContentTint(
    activeColor: Color? = null,
    glowProvider: () -> Float
): Modifier = composed {
    val resolvedColor = activeColor ?: if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
    this
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            val g = glowProvider().coerceIn(0f, 1f)
            if (g > 0.01f) {
                drawRect(
                    color = resolvedColor,
                    alpha = g,
                    blendMode = BlendMode.SrcAtop
                )
            }
        }
}

/**
 * Zero-recomposition foreground tint modifier driven by a [MutableInteractionSource],
 * shifting button logos/text from their resting color to signature orange on press and
 * decaying smoothly over 260ms to match the outer bloom.
 */
fun Modifier.liquidPressContentTint(
    interactionSource: MutableInteractionSource,
    activeColor: Color? = null,
    enabled: Boolean = true,
    physics: LiquidJellyButtonPhysics? = null,
    extraGlowProvider: (() -> Float)? = null
): Modifier = composed {
    val resolvedColor = activeColor ?: if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
    if (physics != null) {
        this.liquidGlowContentTint(
            activeColor = resolvedColor,
            glowProvider = {
                val extra = extraGlowProvider?.invoke() ?: 0f
                maxOf(physics.glow, extra).coerceIn(0f, 1f)
            }
        )
    } else {
        val isPressed by interactionSource.collectIsPressedAsState()
        val anim = remember { Animatable(0f) }
        LaunchedEffect(isPressed, enabled) {
            if (enabled && isPressed) {
                anim.animateTo(1f, tween(durationMillis = 55, easing = FastOutSlowInEasing))
            } else {
                anim.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
            }
        }
        this.liquidGlowContentTint(
            activeColor = resolvedColor,
            glowProvider = {
                val extra = extraGlowProvider?.invoke() ?: 0f
                maxOf(anim.value, extra).coerceIn(0f, 1f)
            }
        )
    }
}
