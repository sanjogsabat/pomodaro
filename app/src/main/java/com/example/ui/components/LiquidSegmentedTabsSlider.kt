package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Mutable slot geometry holder shared between layout measurement, pointer gesture handling,
 * and draw/layer phases so pointer loops always see fresh coordinates without restarting.
 */
private class SegmentedSlotMetrics(slotCount: Int) {
    val count = slotCount.coerceAtLeast(1)
    val lefts = FloatArray(count)
    val rights = FloatArray(count)
    val centers = FloatArray(count)
    val bounds = FloatArray(count + 1)

    var trackWidthPx = 0f
    var trackHeightPx = 0f
    var innerPaddingPx = 0f
    var isReady = false

    fun updateSlot(index: Int, leftPx: Float, widthPx: Float, innerPadPx: Float) {
        if (index !in 0 until count) return
        innerPaddingPx = innerPadPx
        val l = innerPadPx + leftPx
        val r = l + widthPx
        lefts[index] = l
        rights[index] = r
        centers[index] = (l + r) * 0.5f
        recomputeBounds()
    }

    private fun recomputeBounds() {
        var allValid = true
        for (i in 0 until count) {
            if (rights[i] - lefts[i] <= 0.5f) {
                allValid = false
                break
            }
        }
        if (!allValid) {
            isReady = false
            return
        }
        bounds[0] = lefts[0]
        for (i in 1 until count) {
            bounds[i] = (rights[i - 1] + lefts[i]) * 0.5f
        }
        bounds[count] = rights[count - 1]
        isReady = true
    }

    fun avgSlotWidthPx(): Float {
        if (!isReady) return 1f
        return ((bounds[count] - bounds[0]) / count.toFloat()).coerceAtLeast(1f)
    }

    fun slotWidthAt(index: Int): Float {
        if (!isReady) return 1f
        val i = index.coerceIn(0, count - 1)
        return (bounds[i + 1] - bounds[i]).coerceAtLeast(1f)
    }

    fun boundAt(edgeProg: Float): Float {
        if (!isReady) return 0f
        return when {
            edgeProg < 0f -> bounds[0] + edgeProg * (bounds[1] - bounds[0])
            edgeProg > count.toFloat() -> {
                bounds[count] + (edgeProg - count.toFloat()) * (bounds[count] - bounds[count - 1])
            }
            else -> {
                val idx = edgeProg.toInt().coerceIn(0, count - 1)
                val frac = edgeProg - idx
                bounds[idx] + (bounds[idx + 1] - bounds[idx]) * frac
            }
        }
    }

    fun xToRawProgress(x: Float): Float {
        if (!isReady) return 0f
        val maxF = (count - 1).toFloat()
        return when {
            x < bounds[0] -> (x - bounds[0]) / slotWidthAt(0) - 0.5f
            x > bounds[count] -> maxF + 0.5f + (x - bounds[count]) / slotWidthAt(count - 1)
            else -> {
                var seg = count - 1
                for (i in 0 until count) {
                    if (x <= bounds[i + 1]) {
                        seg = i
                        break
                    }
                }
                val segW = (bounds[seg + 1] - bounds[seg]).coerceAtLeast(1f)
                (seg + (x - bounds[seg]) / segW) - 0.5f
            }
        }
    }

    fun xToSlotIndex(x: Float): Int {
        if (!isReady) return 0
        for (i in 0 until count) {
            if (x <= bounds[i + 1]) return i
        }
        return count - 1
    }
}

/**
 * Interactive segmented pill slider for Window 2 ("Goals | Blocks | Limits") and
 * Window 3 ("Today | Week"), running the EXACT same [LiquidDockPhysics] engine,
 * magnetic anchor attraction, dual-edge rubbery droplet stretch, volume-conserving
 * squash-and-bulge, capsule breathing/lean, vertical drift, amber-to-coral bloom &
 * 3-layer cast shadow, cutout labels, AGSL [LiquidGlassLensShader] refraction, and
 * gesture/velocity/haptic logic as [MagnifierGlassBottomDock].
 */
@Composable
fun LiquidSegmentedTabsSlider(
    tabs: List<Pair<String, String>>,
    activeTabKey: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    horizontalTabPadding: Dp = if (compact) 16.dp else 12.dp,
    verticalTabPadding: Dp = if (compact) 7.dp else 9.dp,
    accentedActivePill: Boolean = false,
    tabTagProvider: (String) -> String = { key -> "tab_$key" }
) {
    if (tabs.isEmpty()) return
    val slotCount = tabs.size
    val maxIndex = (slotCount - 1).coerceAtLeast(0)
    val maxIndexF = maxIndex.toFloat()

    val density = LocalDensity.current
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()

    val activeIndex = tabs.indexOfFirst { it.first == activeTabKey }.coerceAtLeast(0)
    val currentActiveIndex by rememberUpdatedState(activeIndex)
    val currentTabs by rememberUpdatedState(tabs)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)

    val innerPadding = 4.dp
    val lensPadX = 34.dp
    val lensPadY = 26.dp

    val innerPaddingPx = with(density) { innerPadding.toPx() }
    val lensPadXPx = with(density) { lensPadX.toPx() }
    val lensPadYPx = with(density) { lensPadY.toPx() }
    val dockRefInnerHeightPx = with(density) { 54.dp.toPx() }
    val dockRefGlassExtraHPx = with(density) { 21.dp.toPx() }
    val dockRefMaxLensHeightPx = with(density) { 86.dp.toPx() }
    val dockRefLipOverhangMaxPx = with(density) { 10.dp.toPx() }
    val dockRefEdgeBiasMaxPx = with(density) { 3.5.dp.toPx() }
    val dockRefLeanMaxPx = with(density) { 4.2.dp.toPx() }
    val dockRefDriftYMaxPx = with(density) { 3.6.dp.toPx() }
    val dockRefRefractPx = with(density) { 8.5.dp.toPx() }
    val dockRefFallbackDispPx = with(density) { 1.6.dp.toPx() }

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var metricsReady by remember { mutableStateOf(false) }
    var isElevated by remember { mutableStateOf(false) }

    val metrics = remember(slotCount) { SegmentedSlotMetrics(slotCount) }
    val physics = remember(slotCount) { LiquidDockPhysics(activeIndex.toFloat(), slotCount = slotCount) }
    val lastHapticZoneRef = remember(slotCount) { intArrayOf(activeIndex) }
    val lastTargetTabRef = remember(slotCount) { intArrayOf(activeIndex) }

    // Reusable Path objects (zero per-frame allocations!)
    val reusableCutoutPath = remember { Path() }
    val reusableLensPath = remember { Path() }
    val reusableDockPath = remember { Path() }

    // Exact same theme palette as MagnifierGlassBottomDock
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val isLight = AppTheme.isLight
    val dockSliderBg = AppTheme.dockSliderBg
    val dockActiveRimColor = AppTheme.dockActiveRimColor
    val unselectedTint = AppTheme.dockIconUnselected
    val secondaryTextColor = AppTheme.secondaryText
    val glassBorderTop = AppTheme.glassBorderTopColor
    val glassBorderBottom = AppTheme.glassBorderBottomColor
    val hairlineDividerColor = AppTheme.hairlineDividerColor
    val accentedTrackBg = if (isLight) {
        Color(0xFFEBEBF0).copy(alpha = 0.92f)
    } else {
        Color(0xFF17171B).copy(alpha = 0.88f)
    }
    val accentedRestPillBg = if (isLight) {
        Color(0xFFFFFFFF).copy(alpha = 0.94f)
    } else {
        dockSliderBg.copy(alpha = 0.82f)
    }
    val accentedActiveLabelColor = if (isLight) AppTheme.accentAmberDeep else accentAmber

    // Identical unit radial glow brushes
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
    val dockRimTop = if (isLight) Color.Black.copy(alpha = 0.084f) else Color.White.copy(alpha = 0.168f)
    val dockRimBottom = if (isLight) Color.Black.copy(alpha = 0.048f) else Color.White.copy(alpha = 0.096f)
    val refractDockTop = dockGlassTop.copy(alpha = (dockGlassTop.alpha * 1.18f).coerceAtMost(0.85f))
    val refractDockMid = dockGlassMid.copy(alpha = (dockGlassMid.alpha * 1.15f).coerceAtMost(0.75f))
    val refractDockBottom = dockGlassBottom.copy(alpha = (dockGlassBottom.alpha * 1.18f).coerceAtMost(0.82f))
    val refractRimTop = if (isLight) Color.Black.copy(alpha = 0.132f) else Color.White.copy(alpha = 0.264f)
    val refractRimBottom = if (isLight) Color.Black.copy(alpha = 0.084f) else Color.White.copy(alpha = 0.18f)

    // Pre-measured tab labels using identical Medium weight so Layer 3a cutout aligns sub-pixel with Layer 3b
    val fontFamily = AppTheme.fontFamily
    val labelStyle = remember(fontFamily) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
    val activeLabelStyle = remember(fontFamily) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
    val labelLayouts: List<TextLayoutResult> = remember(tabs, labelStyle, textMeasurer) {
        tabs.map { (_, label) ->
            textMeasurer.measure(
                text = AnnotatedString(label),
                style = labelStyle,
                maxLines = 1
            )
        }
    }
    val activeLabelLayouts: List<TextLayoutResult> = remember(tabs, activeLabelStyle, textMeasurer) {
        tabs.map { (_, label) ->
            textMeasurer.measure(
                text = AnnotatedString(label),
                style = activeLabelStyle,
                maxLines = 1
            )
        }
    }

    // Proportional scale factor matching dock silhouette identically across pill heights
    val baseLensHeightPx = (trackHeightPx - innerPaddingPx * 2f).coerceAtLeast(1f)
    val scaleRatio = if (trackHeightPx > 0f) {
        (baseLensHeightPx / dockRefInnerHeightPx).coerceIn(0.45f, 1.35f)
    } else {
        1f
    }
    val glassExtraHPx = dockRefGlassExtraHPx * scaleRatio
    val maxLensHeightPx = dockRefMaxLensHeightPx * scaleRatio
    val lipOverhangMaxPx = dockRefLipOverhangMaxPx * scaleRatio
    val edgeBiasMaxPx = dockRefEdgeBiasMaxPx * scaleRatio
    val dockLeanMaxPx = dockRefLeanMaxPx * scaleRatio
    val driftYMaxPx = dockRefDriftYMaxPx * scaleRatio
    val refractPx = dockRefRefractPx * scaleRatio
    val fallbackDispPx = dockRefFallbackDispPx * scaleRatio

    // Single frame-locked 120Hz physics loop — parks cleanly when idle (0% idle CPU)
    LaunchedEffect(physics) {
        while (true) {
            var lastNs = 0L
            isElevated = true
            while (true) {
                var running = false
                withFrameNanos { frameNs ->
                    val dt = if (lastNs == 0L) 1f / 60f else (frameNs - lastNs) / 1_000_000_000f
                    lastNs = frameNs
                    running = physics.step(dt)
                }
                if (!running) break
            }
            isElevated = false
            physics.wakeSignal.receive()
        }
    }

    // Trigger identical liquid glass sweep on external tab selection changes
    LaunchedEffect(activeTabKey, tabs) {
        val targetIdx = tabs.indexOfFirst { it.first == activeTabKey }.coerceAtLeast(0)
        if (!physics.isDragging && targetIdx != lastTargetTabRef[0]) {
            lastTargetTabRef[0] = targetIdx
            lastHapticZoneRef[0] = targetIdx
            physics.setTargetSlot(slot = targetIdx.toFloat(), holdGlassSec = 0.36f, isTap = true)
        }
    }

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

        val baseEdgeLeftPx = metrics.boundAt(lProg)
        val baseEdgeRightPx = metrics.boundAt(rProg)
        val minDropletW = metrics.avgSlotWidthPx() * 0.58f
        val dropletBaseW = (baseEdgeRightPx - baseEdgeLeftPx).coerceAtLeast(minDropletW)
        val lipOverhangX = lipOverhangMaxPx * e
        val lensWidthPx = dropletBaseW + lipOverhangX * 2f

        val volumeBulge = (1f / (1f + stretchAmount * 0.30f)).coerceIn(0.86f, 1.18f)
        val lensHeightPx = ((baseLensHeightPx + glassExtraHPx * glass) * volumeBulge)
            .coerceIn(baseLensHeightPx * 0.90f, maxLensHeightPx)

        val normCenterPos = if (maxIndex > 0) {
            (centerProg.coerceIn(0f, maxIndexF) / maxIndexF) * 2f - 1f
        } else {
            0f
        }
        val edgeBiasPx = (normCenterPos * edgeBiasMaxPx) * e
        val cx = lensPadXPx + (baseEdgeLeftPx + baseEdgeRightPx) * 0.5f + edgeBiasPx + dockShiftPx * 0.35f
        val cy = lensPadYPx + trackHeightPx * 0.5f + physics.driftY * driftYMaxPx

        return Rect(
            left = cx - lensWidthPx * 0.5f,
            top = cy - lensHeightPx * 0.5f,
            right = cx + lensWidthPx * 0.5f,
            bottom = cy + lensHeightPx * 0.5f
        )
    }

    val overlayWidth = with(density) { (trackWidthPx + lensPadXPx * 2f).toDp() }
    val overlayHeight = with(density) { (trackHeightPx + lensPadYPx * 2f).toDp() }
    val hasVisualMetrics = metricsReady && trackWidthPx > 0f && trackHeightPx > 0f

    // ==========================================
    // ROOT SLIDER CONTAINER (zero per-frame recompositions!)
    // ==========================================
    Box(
        modifier = modifier
            .zIndex(if (isElevated) 2f else 0f)
            .onSizeChanged { sz ->
                trackWidthPx = sz.width.toFloat()
                trackHeightPx = sz.height.toFloat()
                metrics.trackWidthPx = trackWidthPx
                metrics.trackHeightPx = trackHeightPx
            }
            .pointerInput(slotCount) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Prevent parent SwipeableWindowsTrack from stealing slider taps/drags
                    down.consume()

                    var isDragging = false
                    var lastX = down.position.x
                    var lastTimeMs = down.uptimeMillis
                    var smoothedVel = 0f

                    physics.isPressed = true
                    physics.targetGlass = 1f
                    physics.targetBreath = 0.95f
                    physics.bloom = 1f
                    physics.wake()

                    val rawDownCenterProg = metrics.xToRawProgress(down.position.x).coerceIn(0f, maxIndexF)
                    lastHapticZoneRef[0] = rawDownCenterProg.roundToInt().coerceIn(0, maxIndex)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            change.consume()
                            val activeTabsNow = currentTabs
                            if (isDragging) {
                                val rawProg = metrics.xToRawProgress(lastX)
                                val clamped = rawProg.coerceIn(0f, maxIndexF)
                                val projected = clamped + (smoothedVel * 0.055f).coerceIn(-0.55f, 0.55f)
                                val finalZone = if (abs(smoothedVel) > 1.8f) {
                                    projected.roundToInt().coerceIn(0, maxIndex)
                                } else {
                                    physics.magneticAnchor.coerceIn(0, maxIndex)
                                }
                                lastHapticZoneRef[0] = finalZone
                                lastTargetTabRef[0] = finalZone
                                currentOnSelectTab(activeTabsNow[finalZone].first)
                                physics.releaseDrag(
                                    targetSlot = finalZone.toFloat(),
                                    releaseVel = (smoothedVel * 0.45f).coerceIn(-4.5f, 4.5f)
                                )
                            } else {
                                val tapZone = metrics.xToSlotIndex(down.position.x).coerceIn(0, maxIndex)
                                if (tapZone == currentActiveIndex) {
                                    TactileHaptics.lightTick(view)
                                }
                                lastHapticZoneRef[0] = tapZone
                                lastTargetTabRef[0] = tapZone
                                physics.isPressed = false
                                currentOnSelectTab(activeTabsNow[tapZone].first)
                                physics.setTargetSlot(
                                    slot = tapZone.toFloat(),
                                    holdGlassSec = 0.36f,
                                    isTap = true
                                )
                            }
                            break
                        } else {
                            change.consume()
                            val dragDist = abs(change.position.x - down.position.x)
                            if (!isDragging && dragDist > viewConfiguration.touchSlop * 0.6f) {
                                isDragging = true
                                physics.isDragging = true
                            }

                            val hPx = metrics.trackHeightPx.coerceAtLeast(1f)
                            val dyNorm = ((change.position.y - hPx / 2f) / (hPx * 0.8f)).coerceIn(-1f, 1f)
                            if (!isDragging) {
                                physics.targetDriftY = dyNorm * 0.5f
                                physics.wake()
                            } else {
                                val nowMs = change.uptimeMillis
                                val dtSec = ((nowMs - lastTimeMs).coerceAtLeast(1L)) / 1000f
                                val dx = change.position.x - lastX
                                lastX = change.position.x
                                lastTimeMs = nowMs

                                val rawProg = metrics.xToRawProgress(change.position.x)
                                val overProg = when {
                                    rawProg < 0f -> -(abs(rawProg) * 0.28f) / (abs(rawProg) + 0.36f)
                                    rawProg > maxIndexF -> maxIndexF + ((rawProg - maxIndexF) * 0.28f) / ((rawProg - maxIndexF) + 0.36f)
                                    else -> rawProg
                                }

                                val rawVel = (dx / metrics.avgSlotWidthPx()) / dtSec
                                smoothedVel = smoothedVel * 0.58f + rawVel * 0.42f

                                val snappedAnchor = physics.updateDragTarget(
                                    overProg = overProg,
                                    smoothedVel = smoothedVel,
                                    dyNorm = dyNorm
                                )

                                if (snappedAnchor && physics.magneticAnchor != lastHapticZoneRef[0]) {
                                    lastHapticZoneRef[0] = physics.magneticAnchor
                                    TactileHaptics.lightTick(view)
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (hasVisualMetrics) {
            Box(
                modifier = Modifier.matchParentSize(),
                contentAlignment = Alignment.Center
            ) {
                // ==========================================
                // LAYER 1: TRANSLUCENT LIQUID-GLASS CAPSULE
                // ==========================================
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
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
                    if (accentedActivePill) {
                        val cornerR = size.height * 0.5f
                        drawRoundRect(
                            color = accentedTrackBg,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(cornerR, cornerR)
                        )
                        val strokePx = 1.dp.toPx()
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(glassBorderTop, glassBorderBottom)
                            ),
                            topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                            size = androidx.compose.ui.geometry.Size(
                                (size.width - strokePx).coerceAtLeast(1f),
                                (size.height - strokePx).coerceAtLeast(1f)
                            ),
                            cornerRadius = CornerRadius(
                                (cornerR - strokePx * 0.5f).coerceAtLeast(1f),
                                (cornerR - strokePx * 0.5f).coerceAtLeast(1f)
                            ),
                            style = Stroke(width = strokePx)
                        )
                        // Subtle 0.5.dp vertical hairline dividers between inactive slots
                        val lensOverlay = computeLensRectInOverlay()
                        val dockShiftPx = lean * dockLeanMaxPx
                        val pillL = lensOverlay.left - lensPadXPx - dockShiftPx
                        val pillR = lensOverlay.right - lensPadXPx - dockShiftPx
                        val divH = size.height * 0.50f
                        val divTop = (size.height - divH) * 0.5f
                        val divStroke = 0.5.dp.toPx()
                        val fadeRange = 18.dp.toPx()
                        for (i in 1 until slotCount) {
                            val divX = metrics.bounds[i]
                            val insidePill = divX in (pillL - 2f)..(pillR + 2f)
                            val distToEdge = minOf(abs(divX - pillL), abs(divX - pillR))
                            val visAlpha = if (insidePill) {
                                0f
                            } else {
                                (distToEdge / fadeRange).coerceIn(0f, 1f)
                            }
                            if (visAlpha > 0.02f) {
                                drawLine(
                                    color = hairlineDividerColor.copy(alpha = hairlineDividerColor.alpha * visAlpha),
                                    start = Offset(divX, divTop),
                                    end = Offset(divX, divTop + divH),
                                    strokeWidth = divStroke
                                )
                            }
                        }
                    } else {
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
                }

                // ==========================================
                // LAYER 2: ELEVATED LIQUID DROPLET SHADOW & RESTING MATTE PILL
                // ==========================================
                Canvas(
                    modifier = Modifier.requiredSize(width = overlayWidth, height = overlayHeight)
                ) {
                    val e = physics.glass.coerceIn(0f, 1f)
                    val bloom = physics.bloom.coerceIn(0f, 1f)
                    val lensRect = computeLensRectInOverlay()
                    if (accentedActivePill) {
                        val glowEnergy = maxOf(e * 0.90f, bloom).coerceIn(0f, 1f)
                        val activeEnergy = maxOf(e, bloom).coerceIn(0f, 1f)
                        val cornerR = lensRect.height * 0.5f

                        // Unclipped 36.dp amber-to-coral outer halo strictly on press/drag/slide
                        if (activeEnergy > 0.01f) {
                            drawSignatureOuterGlow(
                                centerX = lensRect.center.x,
                                centerY = lensRect.center.y,
                                halfWidth = lensRect.width * 0.5f,
                                halfHeight = lensRect.height * 0.5f,
                                brush = outerHaloBrush,
                                intensity = activeEnergy,
                                isLight = isLight,
                                glowRange = SignatureGlowRange
                            )
                        }

                        // Soft resting dock shadow (0.18f) blooming smoothly into 3-layer cast shadow
                        val shadowIntensity = (0.18f + activeEnergy * 0.82f).coerceIn(0f, 1f)
                        drawSignatureDockShadow(
                            left = lensRect.left,
                            top = lensRect.top,
                            width = lensRect.width,
                            height = lensRect.height,
                            cornerRadius = cornerR,
                            intensity = shadowIntensity,
                            isLight = isLight
                        )

                        // Calm smoked matte-glass resting pill fading into translucent liquid glass lens
                        val restPresence = (1f - e * 0.72f).coerceIn(0.28f, 1f)
                        drawRoundRect(
                            color = accentedRestPillBg.copy(alpha = accentedRestPillBg.alpha * restPresence),
                            topLeft = lensRect.topLeft,
                            size = lensRect.size,
                            cornerRadius = CornerRadius(cornerR, cornerR)
                        )
                        // Whisper-subtle warm amber gradient wash (NEVER solid bright orange)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    accentAmber.copy(alpha = (if (isLight) 0.13f else 0.11f) * restPresence),
                                    accentCoral.copy(alpha = (if (isLight) 0.06f else 0.05f) * restPresence)
                                ),
                                startY = lensRect.top,
                                endY = lensRect.bottom
                            ),
                            topLeft = lensRect.topLeft,
                            size = lensRect.size,
                            cornerRadius = CornerRadius(cornerR, cornerR)
                        )

                        // Warm inner radial wash blooming during interaction
                        if (glowEnergy > 0.01f) {
                            reusableLensPath.reset()
                            reusableLensPath.addRoundRect(RoundRect(lensRect, CornerRadius(cornerR, cornerR)))
                            clipPath(reusableLensPath) {
                                withTransform({
                                    translate(left = lensRect.center.x, top = lensRect.center.y)
                                    scale(
                                        scaleX = (lensRect.width * 0.62f).coerceAtLeast(1f),
                                        scaleY = (lensRect.height * 0.80f).coerceAtLeast(1f),
                                        pivot = Offset.Zero
                                    )
                                }) {
                                    drawCircle(
                                        brush = innerGlowBrush,
                                        radius = 1f,
                                        center = Offset.Zero,
                                        alpha = glowEnergy * 0.62f
                                    )
                                }
                            }
                        }

                        // Subtle 1.dp vertical hairline rim at rest, crisp accentAmber rim during interaction
                        val rimStroke = 1.dp.toPx()
                        val rimTopColor = lerp(accentAmber.copy(alpha = 0.34f), accentAmber, activeEnergy)
                        val rimBottomColor = lerp(dockActiveRimColor, accentAmber.copy(alpha = 0.85f), activeEnergy)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(rimTopColor, rimBottomColor),
                                startY = lensRect.top,
                                endY = lensRect.bottom
                            ),
                            topLeft = Offset(lensRect.left + rimStroke * 0.5f, lensRect.top + rimStroke * 0.5f),
                            size = androidx.compose.ui.geometry.Size(
                                (lensRect.width - rimStroke).coerceAtLeast(1f),
                                (lensRect.height - rimStroke).coerceAtLeast(1f)
                            ),
                            cornerRadius = CornerRadius(
                                (cornerR - rimStroke * 0.5f).coerceAtLeast(1f),
                                (cornerR - rimStroke * 0.5f).coerceAtLeast(1f)
                            ),
                            style = Stroke(width = rimStroke)
                        )
                    } else {
                        drawLiquidDropletBackdrop(
                            lensRect = lensRect,
                            path = reusableLensPath,
                            e = e,
                            bloom = bloom,
                            isLight = isLight,
                            dockSliderBg = dockSliderBg,
                            dockActiveRimColor = dockActiveRimColor,
                            outerHaloBrush = outerHaloBrush,
                            innerGlowBrush = innerGlowBrush,
                            metricScale = scaleRatio
                        )
                    }
                }

                // ==========================================
                // LAYER 3a: UNSELECTED LABELS (cut out smoothly inside droplet)
                // ==========================================
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val lean = physics.lean.coerceIn(-1f, 1f)
                            val breath = physics.breath.coerceIn(0f, 1.2f)
                            translationX = lean * dockLeanMaxPx
                            scaleX = 1f + breath * 0.032f + abs(lean) * 0.018f
                            scaleY = 1f + breath * 0.048f - abs(lean) * 0.016f
                        }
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
                        val cy = size.height * 0.5f
                        val cp = (physics.left + physics.right) * 0.5f - 0.5f
                        for (index in 0 until slotCount) {
                            if (accentedActivePill) {
                                val prox = (1f - abs(cp - index)).coerceIn(0f, 1f)
                                val layout = labelLayouts[index]
                                val tx = metrics.centers[index] - layout.size.width * 0.5f
                                val ty = cy - layout.size.height * 0.5f
                                val color = lerp(secondaryTextColor, accentedActiveLabelColor, prox)
                                drawText(
                                    textLayoutResult = layout,
                                    color = color,
                                    topLeft = Offset(tx, ty)
                                )
                            } else {
                                val layout = labelLayouts[index]
                                val tx = metrics.centers[index] - layout.size.width * 0.5f
                                val ty = cy - layout.size.height * 0.5f
                                drawText(
                                    textLayoutResult = layout,
                                    color = unselectedTint,
                                    topLeft = Offset(tx, ty)
                                )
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
                            if (!accentedActivePill && lensShader != null && e > 0.015f) {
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
                        val useShader = !accentedActivePill && lensShader != null && e > 0.015f

                        val dockRectInOverlay = Rect(
                            left = lensPadXPx + dockShiftPx - (trackWidthPx * (dockScaleX - 1f)) * 0.5f,
                            top = lensPadYPx - (trackHeightPx * (dockScaleY - 1f)) * 0.5f,
                            right = lensPadXPx + dockShiftPx + trackWidthPx + (trackWidthPx * (dockScaleX - 1f)) * 0.5f,
                            bottom = lensPadYPx + trackHeightPx + (trackHeightPx * (dockScaleY - 1f)) * 0.5f
                        )

                        val drawActiveLabels: DrawScope.(Color, Float) -> Unit = { color, xOff ->
                            val dropletCX = lensRect.center.x - lensPadXPx
                            val cy = lensPadYPx + trackHeightPx * 0.5f
                            val cp = (physics.left + physics.right) * 0.5f - 0.5f
                            for (index in 0 until slotCount) {
                                val prox = (1f - abs(cp - index)).coerceIn(0f, 1f)
                                val layout = labelLayouts[index]
                                val slotW = metrics.slotWidthAt(index)
                                val dist = abs(dropletCX - metrics.centers[index])
                                val proximity = (1f - (dist / (slotW * 1.15f))).coerceIn(0f, 1f)
                                val smoothProx = (1f - cos(proximity * PI.toFloat())) * 0.5f
                                val labelScale = if (useShader) {
                                    1f + 0.08f * smoothProx * e + (if (currentActiveIndex == index && e < 0.05f) 0.07f else 0f)
                                } else if (accentedActivePill) {
                                    1f + 0.05f * smoothProx * e
                                } else {
                                    1f + 0.22f * smoothProx * e + (if (currentActiveIndex == index && e < 0.05f) 0.07f else 0f)
                                }
                                val cx = lensPadXPx + metrics.centers[index] + dockShiftPx + xOff
                                val resolvedColor = if (accentedActivePill) {
                                    lerp(secondaryTextColor, accentedActiveLabelColor, prox)
                                } else {
                                    color
                                }
                                withTransform({
                                    translate(left = cx, top = cy)
                                    scale(scaleX = labelScale, scaleY = labelScale, pivot = Offset.Zero)
                                    translate(
                                        left = -layout.size.width * 0.5f,
                                        top = -layout.size.height * 0.5f
                                    )
                                }) {
                                    drawText(
                                        textLayoutResult = layout,
                                        color = resolvedColor,
                                        topLeft = Offset.Zero
                                    )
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
                            drawActiveLabels(accentAmber, 0f)
                        } else if (accentedActivePill) {
                            reusableLensPath.reset()
                            val r = lensRect.height * 0.5f
                            reusableLensPath.addRoundRect(RoundRect(lensRect, CornerRadius(r, r)))
                            clipPath(reusableLensPath) {
                                drawActiveLabels(accentedActiveLabelColor, 0f)
                            }
                        } else {
                            reusableLensPath.reset()
                            val r = lensRect.height * 0.5f
                            reusableLensPath.addRoundRect(RoundRect(lensRect, CornerRadius(r, r)))
                            clipPath(reusableLensPath) {
                                if (e > 0.04f) {
                                    val disp = fallbackDispPx * e
                                    drawActiveLabels(accentAmber.copy(alpha = 0.50f * e), -disp)
                                    drawActiveLabels(Color(0xFF6AD5FF).copy(alpha = 0.32f * e), disp)
                                }
                                drawActiveLabels(accentAmber, 0f)
                            }
                        }
                    }
                }

                // ==========================================
                // LAYER 4: SIGNATURE LIGHT ORANGE GLOW THIN BORDER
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

        // Invisible layout-sizing, testTag & accessibility anchor Row
        Row(
            modifier = (if (compact) Modifier else Modifier.fillMaxWidth())
                .padding(innerPadding),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, (key, label) ->
                val isSelected = activeIndex == index
                Box(
                    modifier = Modifier
                        .then(if (compact) Modifier else Modifier.weight(1f))
                        .onGloballyPositioned { coords ->
                            metrics.updateSlot(
                                index = index,
                                leftPx = coords.positionInParent().x,
                                widthPx = coords.size.width.toFloat(),
                                innerPadPx = innerPaddingPx
                            )
                            if (metrics.isReady && !metricsReady) {
                                metricsReady = true
                            }
                        }
                        .padding(
                            horizontal = horizontalTabPadding,
                            vertical = verticalTabPadding
                        )
                        .semantics {
                            contentDescription = label
                            selected = isSelected
                            role = Role.Tab
                            onClick(label = label) {
                                if (currentActiveIndex == index) {
                                    TactileHaptics.lightTick(view)
                                }
                                lastHapticZoneRef[0] = index
                                lastTargetTabRef[0] = index
                                currentOnSelectTab(key)
                                physics.setTargetSlot(
                                    slot = index.toFloat(),
                                    holdGlassSec = 0.36f,
                                    isTap = true
                                )
                                true
                            }
                        }
                        .testTag(tabTagProvider(key)),
                    contentAlignment = Alignment.Center
                ) {
                    // Invisible text reserves exact identical layout dimensions (labels drawn in Layers 3a/3b)
                    Text(
                        text = label,
                        style = labelStyle,
                        maxLines = 1,
                        modifier = Modifier.alpha(0f)
                    )
                }
            }
        }
    }
}
