package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Exact iOS 26 Beta 6 Liquid Glass Toggle Switch.
 *
 * Visual & physical fidelity:
 * - At rest: crisp elongated white capsule thumb nestled inside a 62x28dp pill track.
 * - On single tap (or row tap): thumb instantaneously liquefies and inflates into a
 *   crystal-clear bulging glass capsule overflowing above, below, and past the track edges.
 * - During motion & arrival: the track beneath is optically magnified and bent inside the
 *   clipped glass lens, paired with chromatic dispersion (rose/cyan/emerald caustics) and
 *   dual curved specular meniscus highlights. Briefly holds its liquid-glass clarity at the
 *   destination before re-solidifying back into the opaque white thumb.
 * - On hold & drag: thumb melts into the glass lens immediately on touch-down, follows the
 *   finger 1:1 with live velocity stretch, rubber-band over-drag, midpoint haptic feedback,
 *   and seamless velocity-seeded spring settle on release.
 */
@Composable
fun Ios26LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdropColor: Color = AppTheme.cardBackground
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentAmberDeep = AppTheme.accentAmberDeep
    val accentCoral = AppTheme.accentCoral
    val outerHaloBrush = remember(isLight, accentAmber, accentCoral) {
        Brush.radialGradient(
            colors = listOf(
                accentAmber.copy(alpha = if (isLight) 0.24f else 0.36f),
                accentCoral.copy(alpha = if (isLight) 0.12f else 0.18f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val innerGlowBrush = remember(isLight, accentAmber, accentCoral) {
        Brush.radialGradient(
            colors = listOf(
                accentAmber.copy(alpha = if (isLight) 0.30f else 0.42f),
                accentCoral.copy(alpha = if (isLight) 0.14f else 0.22f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val currentEnabled by rememberUpdatedState(enabled)

    // Core continuous physics drivers (read strictly in Canvas draw phase -> 0 per-frame recomposition)
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val trackColorMix = remember { Animatable(if (checked) 1f else 0f) }
    val glassAmount = remember { Animatable(0f) }
    val velocityStretch = remember { Animatable(0f) }
    val trackPullX = remember { Animatable(0f) }
    val trackSquash = remember { Animatable(0f) }

    var isDragging by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    var suppressNextExternalAnim by remember { mutableStateOf<Boolean?>(null) }
    var activeSequenceJob by remember { mutableStateOf<Job?>(null) }
    var glassReleaseJob by remember { mutableStateOf<Job?>(null) }

    fun cancelRunningJobs() {
        activeSequenceJob?.cancel()
        activeSequenceJob = null
        glassReleaseJob?.cancel()
        glassReleaseJob = null
    }

    fun launchSingleTapSequence(targetChecked: Boolean) {
        cancelRunningJobs()
        val target = if (targetChecked) 1f else 0f
        val direction = if (targetChecked) 1f else -1f

        activeSequenceJob = scope.launch {
            // 1. Immediately liquefy & bulge into the oversized clear glass capsule
            launch {
                glassAmount.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 1200f)
                )
            }
            // 2. Flip track color smoothly with slight emerald swell
            launch {
                trackColorMix.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
                )
            }
            // 3. Elastic rubber pull on the track itself (signature Beta 6 coupling)
            launch {
                trackPullX.animateTo(
                    targetValue = direction * 1f,
                    animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing)
                )
                trackPullX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 620f)
                )
            }
            // 4. Subtle track vertical/horizontal compression pulse
            launch {
                trackSquash.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing)
                )
                trackSquash.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.64f, stiffness = 650f)
                )
            }
            // 5. Horizontal liquid stretch pulse peaking mid-flight
            launch {
                velocityStretch.animateTo(
                    targetValue = direction * 1.0f,
                    animationSpec = tween(durationMillis = 75, easing = FastOutSlowInEasing)
                )
                velocityStretch.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f)
                )
            }
            // 6. Swift sweep across the track with crisp liquid overshoot
            launch {
                progress.animateTo(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 580f)
                )
            }
            // Hold glass open briefly at ~0.26s, then re-solidify to finish cleanly at ~0.5s
            delay(260L)
            glassAmount.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing)
            )
        }
    }

    // Respond to taps on the parent Settings row (or external state updates)
    LaunchedEffect(checked) {
        if (!initialized) {
            initialized = true
            progress.snapTo(if (checked) 1f else 0f)
            trackColorMix.snapTo(if (checked) 1f else 0f)
            return@LaunchedEffect
        }
        if (suppressNextExternalAnim == checked) {
            suppressNextExternalAnim = null
            return@LaunchedEffect
        }
        suppressNextExternalAnim = null
        if (!isDragging) {
            launchSingleTapSequence(checked)
        }
    }

    // Palette tuned for Refined Matte Glass signature orange in both Light Mode & pure AMOLED Dark Mode
    val trackOffColor = if (isLight) Color(0xFFDADADF) else Color(0xFF39393D)
    val trackOnColor = accentAmber
    val trackOnDeepColor = accentAmberDeep

    // Dimensions (exact iOS 26 elongated pill proportions)
    val layoutWidth = 62.dp
    val layoutHeight = 48.dp // Meets 48dp minimum touch target and holds vertical glass bulge cleanly

    Box(
        modifier = modifier
            .width(layoutWidth)
            .height(layoutHeight)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                stateDescription = if (checked) "On" else "Off"
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    if (!currentEnabled) return@awaitEachGesture
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()

                    cancelRunningJobs()

                    val touchSlop = viewConfiguration.touchSlop
                    val trackWidthPx = size.width.toFloat().coerceAtLeast(1f)
                    val travelPx = (trackWidthPx * (21f / 62f)).coerceAtLeast(1f)

                    val startProgress = progress.value.coerceIn(0f, 1f)
                    var virtualProgress = progress.value
                    var cumulativeDx = 0f
                    var cumulativeDy = 0f
                    var didDrag = false
                    var lastTimeMs = down.uptimeMillis
                    var smoothedVelocity = 0f
                    var lastThresholdOn = startProgress >= 0.5f

                    // Immediately melt & inflate thumb into bulging Liquid Glass on finger down
                    glassReleaseJob = scope.launch {
                        glassAmount.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.60f, stiffness = 500f)
                        )
                    }
                    scope.launch {
                        trackSquash.animateTo(
                            targetValue = 0.45f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f)
                        )
                    }

                    var pointerId = down.id
                    var releasedNormally = false
                    var abortedForVerticalScroll = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId }
                            ?: event.changes.firstOrNull()
                            ?: break
                        pointerId = change.id

                        if (!change.pressed) {
                            releasedNormally = true
                            change.consume()
                            break
                        }

                        val delta = change.positionChange()
                        cumulativeDx += delta.x
                        cumulativeDy += delta.y

                        if (!didDrag) {
                            if (abs(cumulativeDy) > touchSlop * 1.15f && abs(cumulativeDy) > abs(cumulativeDx) * 1.4f) {
                                // Yield smoothly to parent verticalScroll
                                abortedForVerticalScroll = true
                                break
                            }
                            if (abs(cumulativeDx) > touchSlop * 0.45f) {
                                didDrag = true
                                isDragging = true
                                change.consume()
                            } else {
                                // Keep consuming lightly while holding on the switch so tap works crisply
                                change.consume()
                            }
                        } else {
                            change.consume()
                            val dtMs = (change.uptimeMillis - lastTimeMs).coerceAtLeast(1L)
                            lastTimeMs = change.uptimeMillis

                            virtualProgress += delta.x / travelPx
                            val rawVelocity = (delta.x / travelPx) / (dtMs / 1000f)
                            smoothedVelocity = smoothedVelocity * 0.62f + rawVelocity * 0.38f

                            val rubberProgress = rubberBandProgress(virtualProgress, maxOver = 0.16f)
                            val clampedStretch = (smoothedVelocity * 0.22f).coerceIn(-1.25f, 1.25f)
                            val overDragPull = when {
                                virtualProgress < 0f -> (virtualProgress * 1.6f).coerceAtLeast(-1f)
                                virtualProgress > 1f -> ((virtualProgress - 1f) * 1.6f).coerceAtMost(1f)
                                else -> (smoothedVelocity * 0.08f).coerceIn(-0.45f, 0.45f)
                            }

                            scope.launch {
                                progress.snapTo(rubberProgress)
                                velocityStretch.snapTo(clampedStretch)
                                trackPullX.snapTo(overDragPull)
                            }

                            val nowOn = rubberProgress >= 0.5f
                            if (nowOn != lastThresholdOn) {
                                lastThresholdOn = nowOn
                                TactileHaptics.lightTick(view)
                                scope.launch {
                                    trackColorMix.animateTo(
                                        targetValue = if (nowOn) 1f else 0f,
                                        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        }
                    }

                    isDragging = false

                    if (abortedForVerticalScroll) {
                        val restTarget = if (currentChecked) 1f else 0f
                        cancelRunningJobs()
                        activeSequenceJob = scope.launch {
                            launch { progress.animateTo(restTarget, spring(0.75f, 340f)) }
                            launch { trackColorMix.animateTo(restTarget, tween(150)) }
                            launch { velocityStretch.animateTo(0f, spring(0.68f, 320f)) }
                            launch { trackPullX.animateTo(0f, spring(0.68f, 320f)) }
                            launch { trackSquash.animateTo(0f, spring(0.72f, 340f)) }
                            glassAmount.animateTo(0f, spring(0.78f, 300f))
                        }
                    } else if (!didDrag && releasedNormally) {
                        // Single tap directly on switch
                        val nextChecked = !currentChecked
                        suppressNextExternalAnim = nextChecked
                        launchSingleTapSequence(nextChecked)
                        currentOnCheckedChange(nextChecked)
                        // If a locked parent rejects the change, spring cleanly back with a rubbery rebound
                        scope.launch {
                            withFrameNanos { }
                            withFrameNanos { }
                            if (currentChecked != nextChecked && !isDragging) {
                                suppressNextExternalAnim = null
                                launchSingleTapSequence(currentChecked)
                            }
                        }
                    } else {
                        // Drag release: decide final state from position + gentle flick momentum
                        val projected = progress.value + smoothedVelocity.coerceIn(-4f, 4f) * 0.065f
                        val finalChecked = projected >= 0.5f
                        val effectiveChecked: Boolean
                        if (finalChecked != currentChecked) {
                            suppressNextExternalAnim = finalChecked
                            currentOnCheckedChange(finalChecked)
                            effectiveChecked = finalChecked
                            scope.launch {
                                withFrameNanos { }
                                withFrameNanos { }
                                if (currentChecked != finalChecked && !isDragging) {
                                    suppressNextExternalAnim = null
                                    launchSingleTapSequence(currentChecked)
                                }
                            }
                        } else {
                            effectiveChecked = currentChecked
                        }
                        val target = if (effectiveChecked) 1f else 0f
                        val initVel = smoothedVelocity.coerceIn(-3.5f, 3.5f)

                        cancelRunningJobs()
                        activeSequenceJob = scope.launch {
                            launch {
                                trackColorMix.animateTo(
                                    targetValue = target,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                )
                            }
                            launch {
                                velocityStretch.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 250f)
                                )
                            }
                            launch {
                                trackPullX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 260f)
                                )
                            }
                            launch {
                                trackSquash.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 280f)
                                )
                            }
                            val settleJob = launch {
                                progress.animateTo(
                                    targetValue = target,
                                    initialVelocity = initVel,
                                    animationSpec = spring(dampingRatio = 0.66f, stiffness = 230f)
                                )
                            }
                            // Linger briefly in liquid-glass state so refraction visibly settles
                            delay(170L)
                            settleJob.join()
                            delay(110L)
                            glassAmount.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f)
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .width(layoutWidth)
                .height(layoutHeight)
        ) {
            drawIos26LiquidGlassSwitch(
                progress = progress.value,
                colorMix = trackColorMix.value.coerceIn(0f, 1f),
                glass = glassAmount.value.coerceIn(0f, 1.2f),
                stretch = velocityStretch.value,
                pullX = trackPullX.value,
                squash = trackSquash.value,
                isLight = isLight,
                backdropColor = backdropColor,
                trackOffColor = trackOffColor,
                trackOnColor = trackOnColor,
                trackOnDeepColor = trackOnDeepColor,
                accentAmber = accentAmber,
                accentCoral = accentCoral,
                outerHaloBrush = outerHaloBrush,
                innerGlowBrush = innerGlowBrush
            )
        }
    }
}

private fun rubberBandProgress(raw: Float, maxOver: Float): Float {
    return when {
        raw < 0f -> {
            val d = -raw
            -(d * maxOver) / (d + maxOver)
        }
        raw > 1f -> {
            val d = raw - 1f
            1f + (d * maxOver) / (d + maxOver)
        }
        else -> raw
    }
}

private fun DrawScope.drawIos26LiquidGlassSwitch(
    progress: Float,
    colorMix: Float,
    glass: Float,
    stretch: Float,
    pullX: Float,
    squash: Float,
    isLight: Boolean,
    backdropColor: Color,
    trackOffColor: Color,
    trackOnColor: Color,
    trackOnDeepColor: Color,
    accentAmber: Color,
    accentCoral: Color,
    outerHaloBrush: Brush,
    innerGlowBrush: Brush
) {
    val e = glass.coerceIn(0f, 1f)
    val trackW = 62.dp.toPx()
    val trackH = 28.dp.toPx()
    val thumbInset = 2.dp.toPx()

    // Center coordinates of the canvas
    val centerX = size.width / 2f
    val centerY = size.height / 2f

    // Subtle track coupling (elastic horizontal shift + gentle volume squash matching Beta 6)
    val trackShiftPx = pullX * 3.2.dp.toPx()
    val effTrackW = trackW * (1f + abs(pullX) * 0.045f + squash * 0.018f)
    val effTrackH = trackH * (1f - squash * 0.045f - abs(pullX) * 0.025f)
    val trackLeft = centerX - effTrackW / 2f + trackShiftPx
    val trackTop = centerY - effTrackH / 2f
    val trackRadius = effTrackH / 2f
    val trackRect = Rect(trackLeft, trackTop, trackLeft + effTrackW, trackTop + effTrackH)

    val baseTrackColor = lerp(trackOffColor, trackOnColor, colorMix)
    val deepTrackColor = lerp(
        if (isLight) Color(0xFFC8C8CF) else Color(0xFF2C2C30),
        trackOnDeepColor,
        colorMix
    )

    // ---------------------------------------------------------
    // 1. Background Recessed Pill Track
    // ---------------------------------------------------------
    drawRoundRect(
        color = baseTrackColor,
        topLeft = Offset(trackLeft, trackTop),
        size = Size(effTrackW, effTrackH),
        cornerRadius = CornerRadius(trackRadius, trackRadius)
    )
    // Subtle vertical inner shading inside the track for physical depth
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = if (isLight) 0.09f else 0.22f),
                Color.Transparent,
                Color.White.copy(alpha = if (isLight) 0.14f else 0.06f)
            ),
            startY = trackTop,
            endY = trackTop + effTrackH
        ),
        topLeft = Offset(trackLeft, trackTop),
        size = Size(effTrackW, effTrackH),
        cornerRadius = CornerRadius(trackRadius, trackRadius)
    )

    // Subtle track border hairline on dark mode for crisp separation on pure #121214 surface
    if (!isLight && colorMix < 0.9f) {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.08f * (1f - colorMix)),
            topLeft = Offset(trackLeft, trackTop),
            size = Size(effTrackW, effTrackH),
            cornerRadius = CornerRadius(trackRadius, trackRadius),
            style = Stroke(width = 0.75.dp.toPx())
        )
    }

    // ---------------------------------------------------------
    // 2. Thumb / Bulging Liquid Glass Capsule Geometry
    // ---------------------------------------------------------
    val restThumbW = 37.dp.toPx()
    val restThumbH = trackH - thumbInset * 2f // 24.dp

    // Exact iOS 26 Beta 6 oversized glass bubble expansion (visibly overflows track vertically & horizontally)
    val stretchMag = abs(stretch).coerceIn(0f, 1.3f)
    val glassExtraW = 11.4.dp.toPx() * glass + 4.4.dp.toPx() * stretchMag
    val glassExtraH = 15.8.dp.toPx() * glass - 1.6.dp.toPx() * stretchMag

    val thumbW = (restThumbW + glassExtraW).coerceAtLeast(restThumbW * 0.96f)
    val thumbH = (restThumbH + glassExtraH).coerceAtLeast(restThumbH * 0.94f)
    val thumbRadius = thumbH / 2f

    val restMinCenterX = (centerX - trackW / 2f) + thumbInset + restThumbW / 2f
    val restMaxCenterX = (centerX + trackW / 2f) - thumbInset - restThumbW / 2f
    val rawCenterX = restMinCenterX + (restMaxCenterX - restMinCenterX) * progress

    // Slight outward liquid bias when inflated at either end so the glass cleanly overhangs the rounded track cap
    val edgeBias = ((progress.coerceIn(0f, 1f) - 0.5f) * 2f) * 2.4.dp.toPx() * e
    val stretchLead = stretch * 1.8.dp.toPx()
    val thumbCenterX = rawCenterX + edgeBias + stretchLead + trackShiftPx * 0.35f

    val thumbLeft = thumbCenterX - thumbW / 2f
    val thumbTop = centerY - thumbH / 2f
    val thumbRect = Rect(thumbLeft, thumbTop, thumbLeft + thumbW, thumbTop + thumbH)
    val thumbCorner = CornerRadius(thumbRadius, thumbRadius)
    val thumbPath = Path().apply { addRoundRect(RoundRect(thumbRect, thumbCorner)) }

    // Signature orange outer halo bloom (36.dp SignatureGlowRange, +50% luminance matching all buttons)
    if (e > 0.01f) {
        drawSignatureOuterGlow(
            centerX = thumbCenterX,
            centerY = centerY,
            halfWidth = thumbW * 0.5f,
            halfHeight = thumbH * 0.5f,
            brush = outerHaloBrush,
            intensity = e,
            isLight = isLight,
            glowRange = SignatureGlowRange,
            alphaMultiplier = 0.75f / (if (isLight) 0.69f else 0.84f)
        )
    }

    // ---------------------------------------------------------
    // 3. Soft Elevated 3D Cast Shadow (exact dock slider properties)
    // ---------------------------------------------------------
    drawSignatureDockShadow(
        left = thumbLeft,
        top = thumbTop,
        width = thumbW,
        height = thumbH,
        cornerRadius = thumbRadius,
        intensity = e.coerceAtLeast(0.18f),
        isLight = isLight
    )

    // Soft signature orange caustic bounce shadow underneath the lifted glass pill in ON state
    if (e > 0.05f && colorMix > 0.05f) {
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    trackOnColor.copy(alpha = 0.22f * e * colorMix),
                    Color.Transparent
                ),
                center = Offset(thumbCenterX, thumbTop + thumbH + 1.dp.toPx()),
                radius = thumbW * 0.65f
            ),
            topLeft = Offset(thumbLeft - 4.dp.toPx(), thumbTop + thumbH * 0.5f),
            size = Size(thumbW + 8.dp.toPx(), thumbH * 0.9f),
            cornerRadius = thumbCorner
        )
    }

    // ---------------------------------------------------------
    // 4. Optical Liquid Glass Body + Live Refracted Track Inside
    // ---------------------------------------------------------
    if (e > 0.01f) {
        clipPath(thumbPath) {
            // Subtle refracted card backdrop so the top/bottom glass overhang looks authentically clear
            drawRect(
                color = backdropColor.copy(alpha = 0.72f * e),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH)
            )
            // Subtle signature orange glass body tint
            drawRect(
                color = accentAmber.copy(alpha = (if (isLight) 0.17f else 0.20f) * e),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH)
            )

            // Magnified & vertically swelled track drawn INSIDE the glass lens
            // Simulates real convex cylindrical lensing of the track edge through thick glass
            val magScaleX = 1.0f + 0.08f * e
            val magScaleY = 1.0f + 0.24f * e
            val lensTrackW = effTrackW * magScaleX
            val lensTrackH = (effTrackH * magScaleY).coerceAtMost(thumbH - 1.5.dp.toPx())
            // Convex lens gently pulls the track endpoint slightly inward relative to the glass rim
            val lensEdgePull = ((0.5f - progress.coerceIn(0f, 1f)) * 2f) * 2.2.dp.toPx() * e
            val lensTrackLeft = centerX - lensTrackW / 2f + trackShiftPx + lensEdgePull
            val lensTrackTop = centerY - lensTrackH / 2f
            val lensRadius = lensTrackH / 2f

            // Primary refracted track body (vibrant & luminous through crystal clear glass)
            val lensRect = Rect(
                lensTrackLeft,
                lensTrackTop,
                lensTrackLeft + lensTrackW,
                lensTrackTop + lensTrackH
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lerp(baseTrackColor, deepTrackColor, 0.28f).copy(alpha = 0.90f * e),
                        baseTrackColor.copy(alpha = 0.72f * e),
                        lerp(baseTrackColor, Color.White, 0.14f).copy(alpha = 0.88f * e)
                    ),
                    startY = lensTrackTop,
                    endY = lensTrackTop + lensTrackH
                ),
                topLeft = lensRect.topLeft,
                size = lensRect.size,
                cornerRadius = CornerRadius(lensRadius, lensRadius)
            )

            // Inner thick refractive edge ring (the signature curved emerald/gray halo hugging the Beta 6 rim)
            val innerCutInset = 4.6.dp.toPx() * e
            val innerCutRect = Rect(
                thumbLeft + innerCutInset,
                thumbTop + innerCutInset * 0.92f,
                thumbLeft + thumbW - innerCutInset,
                thumbTop + thumbH - innerCutInset * 0.92f
            )
            val ringPath = Path().apply {
                op(
                    thumbPath,
                    Path().apply {
                        addRoundRect(
                            RoundRect(
                                innerCutRect,
                                CornerRadius(
                                    (innerCutRect.height / 2f).coerceAtLeast(1f),
                                    (innerCutRect.height / 2f).coerceAtLeast(1f)
                                )
                            )
                        )
                    },
                    PathOperation.Difference
                )
            }

            // Bend the track hue straight into the outer curved meniscus rim (signature Beta 6 look!)
            val rimTintColor = lerp(
                if (isLight) Color(0xFFB5B5BE) else Color(0xFF707078),
                trackOnDeepColor,
                colorMix
            )
            val rimSweepShift = (progress - 0.5f) * thumbW * 0.25f
            drawPath(
                path = ringPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        rimTintColor.copy(alpha = (if (colorMix > 0.2f) 0.56f else 0.34f) * e),
                        rimTintColor.copy(alpha = 0.18f * e),
                        rimTintColor.copy(alpha = (if (colorMix > 0.2f) 0.62f else 0.36f) * e)
                    ),
                    startX = thumbLeft - rimSweepShift,
                    endX = thumbLeft + thumbW - rimSweepShift
                )
            )

            // Slight signature orange inner radial glow clipped inside the glass body (matching dock)
            withTransform({
                translate(left = thumbCenterX, top = centerY)
                scale(
                    scaleX = (thumbW * 0.62f).coerceAtLeast(1f),
                    scaleY = (thumbH * 0.78f).coerceAtLeast(1f),
                    pivot = Offset.Zero
                )
            }) {
                drawCircle(
                    brush = innerGlowBrush,
                    radius = 1f,
                    center = Offset.Zero,
                    alpha = e * 0.45f
                )
            }
        }
    }

    // ---------------------------------------------------------
    // 5. Opaque Solid White Pill (melts quickly into crystal glass as e -> 1)
    // ---------------------------------------------------------
    val solidWhiteAlpha = (1f - e * 1.22f).coerceIn(0f, 1f).let { it * it }
    if (solidWhiteAlpha > 0.01f) {
        drawRoundRect(
            color = Color.White.copy(alpha = solidWhiteAlpha),
            topLeft = Offset(thumbLeft, thumbTop),
            size = Size(thumbW, thumbH),
            cornerRadius = thumbCorner
        )
        // Subtle tactile bottom bevel shading on resting white thumb
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = solidWhiteAlpha),
                    Color(0xFFF2F2F5).copy(alpha = solidWhiteAlpha * 0.65f)
                ),
                startY = thumbTop,
                endY = thumbTop + thumbH
            ),
            topLeft = Offset(thumbLeft, thumbTop),
            size = Size(thumbW, thumbH),
            cornerRadius = thumbCorner
        )
        // Micro contact border on resting white thumb (keeps crispness on Light Mode gray track)
        drawRoundRect(
            color = Color.Black.copy(alpha = (if (isLight) 0.06f else 0.08f) * solidWhiteAlpha),
            topLeft = Offset(thumbLeft, thumbTop),
            size = Size(thumbW, thumbH),
            cornerRadius = thumbCorner,
            style = Stroke(width = 0.6.dp.toPx())
        )
    }

    // ---------------------------------------------------------
    // 6. Signature Thin Orange Border While Animating (highlights removed, matching dock)
    // ---------------------------------------------------------
    if (e > 0.01f) {
        val inset = 0.5.dp.toPx()
        val baseBorder = accentAmber.copy(alpha = 0.45f)
        val peakBorder = if (isLight) accentCoral.copy(alpha = 0.68f) else accentAmber.copy(alpha = 0.85f)
        val rimColor = lerp(baseBorder, peakBorder, e * 0.85f)
        drawRoundRect(
            color = rimColor.copy(alpha = rimColor.alpha * e),
            topLeft = Offset(thumbLeft + inset, thumbTop + inset),
            size = Size((thumbW - inset * 2f).coerceAtLeast(1f), (thumbH - inset * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((thumbRadius - inset).coerceAtLeast(1f)),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
