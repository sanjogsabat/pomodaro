package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.channels.Channel
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Zero-recomposition, frame-locked physics driver for segmented pill sliders
 * ("Goals | Blocks | Limits" in Window 2 and "Today | Week" in Window 3).
 * Reads live state strictly inside `graphicsLayer {}` / `Canvas {}` draw phases.
 */
@Stable
class LiquidSegmentedSliderPhysics(initialIndex: Float) {
    var progress by mutableFloatStateOf(initialIndex)
    var press by mutableFloatStateOf(0f)
    var sheen by mutableFloatStateOf(0f)

    private var progressVel = 0f
    private var pressVel = 0f

    var targetProgress = initialIndex
    var targetPress = 0f
    var isDragging = false

    val wakeSignal = Channel<Unit>(Channel.CONFLATED)

    fun wake() {
        wakeSignal.trySend(Unit)
    }

    fun step(rawDtSec: Float): Boolean {
        val dtTotal = rawDtSec.coerceIn(0.001f, 0.032f)
        val subSteps = 2
        val dt = dtTotal / subSteps

        val progStiff = if (isDragging) 950f else 340f
        val progDamp = if (isDragging) 0.92f else 0.86f
        val pressStiff = 460f
        val pressDamp = 0.82f

        for (i in 0 until subSteps) {
            val c1 = 2f * progDamp * sqrt(progStiff)
            val a1 = (targetProgress - progress) * progStiff - progressVel * c1
            progressVel += a1 * dt
            progress += progressVel * dt

            val c2 = 2f * pressDamp * sqrt(pressStiff)
            val a2 = (targetPress - press) * pressStiff - pressVel * c2
            pressVel += a2 * dt
            press += pressVel * dt
        }

        if (!isDragging && targetPress == 0f && sheen > 0f) {
            sheen = (sheen - dtTotal * 3.0f).coerceAtLeast(0f)
        }

        val moving = isDragging || targetPress > 0f || sheen > 0.002f ||
            abs(progress - targetProgress) > 0.0006f || abs(progressVel) > 0.002f ||
            abs(press - targetPress) > 0.001f || abs(pressVel) > 0.002f

        if (!moving) {
            progress = targetProgress
            press = targetPress
            sheen = 0f
            progressVel = 0f
            pressVel = 0f
        }
        return moving
    }
}

/**
 * Shared interactive segmented pill slider with draggable physics, rubber-band over-drag,
 * velocity projection, haptic ticks, midpoint hysteresis deadband, signature amber-to-coral
 * outer glow & 3-layer 3D cast shadow, and orange active-label illumination on press/slide.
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
    tabTagProvider: (String) -> String = { key -> "tab_$key" }
) {
    if (tabs.isEmpty()) return
    val maxIndex = (tabs.size - 1).coerceAtLeast(0)
    val density = LocalDensity.current
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val currentActiveTab by rememberUpdatedState(activeTabKey)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)

    val slotOffsetsPx = remember { mutableStateMapOf<String, Float>() }
    val slotWidthsPx = remember { mutableStateMapOf<String, Float>() }
    val slotHeightsPx = remember { mutableStateMapOf<String, Float>() }

    val activeIndex = tabs.indexOfFirst { it.first == activeTabKey }.coerceAtLeast(0)
    val physics = remember { LiquidSegmentedSliderPhysics(activeIndex.toFloat()) }
    val lastZoneRef = remember { intArrayOf(activeIndex) }

    // Single parked frame-locked physics loop (0% idle CPU, zero coroutine churn!)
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

    LaunchedEffect(activeTabKey, tabs) {
        if (!physics.isDragging) {
            val targetIdx = tabs.indexOfFirst { it.first == activeTabKey }.coerceAtLeast(0)
            lastZoneRef[0] = targetIdx
            physics.targetProgress = targetIdx.toFloat()
            physics.wake()
        }
    }

    val trackPaddingPx = with(density) { 4.dp.toPx() }
    val trackHeightPx = slotHeightsPx[activeTabKey] ?: slotHeightsPx[tabs.first().first] ?: 0f
    val hasMetrics = tabs.all { (key, _) -> (slotWidthsPx[key] ?: 0f) > 0f } && trackHeightPx > 0f
    val firstSlotWidthPx = slotWidthsPx[tabs.first().first] ?: 0f

    val trackBg = if (isLight) {
        Color(0xFFEBEBF0).copy(alpha = 0.92f)
    } else {
        Color(0xFF17171B).copy(alpha = 0.88f)
    }
    val trackBorderBrush = remember(isLight) {
        Brush.verticalGradient(
            if (isLight) {
                listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.05f))
            } else {
                listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.07f))
            }
        )
    }
    val pillBg = if (isLight) Color.White else Color(0xFF32323A)
    val pillBorderBrush = remember(isLight) {
        Brush.verticalGradient(
            if (isLight) {
                listOf(Color.Black.copy(alpha = 0.09f), Color.Black.copy(alpha = 0.04f))
            } else {
                listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.11f))
            }
        )
    }

    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val activeOrangeTint = if (isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
    val outerHaloBrush = remember(isLight, accentAmber, accentCoral) {
        Brush.radialGradient(
            colors = listOf(
                accentAmber.copy(alpha = if (isLight) 0.30f else 0.44f),
                accentCoral.copy(alpha = if (isLight) 0.15f else 0.22f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }

    val primaryTextColor = AppTheme.primaryText

    fun interpolatePillMetrics(progress: Float): Pair<Float, Float> {
        val maxF = maxIndex.toFloat()
        val cp = progress.coerceIn(0f, maxF)
        val low = cp.toInt().coerceIn(0, (maxIndex - 1).coerceAtLeast(0))
        val high = (low + 1).coerceAtMost(maxIndex)
        val f = cp - low
        val lowKey = tabs[low].first
        val highKey = tabs[high].first
        val xLow = slotOffsetsPx[lowKey] ?: 0f
        val xHigh = slotOffsetsPx[highKey] ?: xLow
        val wLow = slotWidthsPx[lowKey] ?: firstSlotWidthPx
        val wHigh = slotWidthsPx[highKey] ?: wLow
        val firstW = slotWidthsPx[tabs.first().first] ?: wLow
        val lastW = slotWidthsPx[tabs.last().first] ?: wHigh

        val tx = xLow + (xHigh - xLow) * f
        val curW = wLow + (wHigh - wLow) * f
        val overShift = when {
            progress < 0f -> progress * firstW * 0.28f
            progress > maxF -> (progress - maxF) * lastW * 0.28f
            else -> 0f
        }
        return (tx + overShift) to curW
    }

    Box(
        modifier = modifier
            .zIndex(if (physics.press > 0.01f || physics.sheen > 0.01f) 1f else 0f)
            .background(trackBg, CircleShape)
            .border(1.dp, trackBorderBrush, CircleShape)
            .pointerInput(tabs) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()

                    val totalInnerWidth = (size.width - trackPaddingPx * 2f).coerceAtLeast(1f)
                    val slotW = totalInnerWidth / tabs.size.toFloat()
                    val maxF = maxIndex.toFloat()

                    fun xToRawProgress(x: Float): Float =
                        ((x - trackPaddingPx) / slotW - 0.5f)

                    fun rawToRubber(raw: Float): Float = when {
                        raw < 0f -> -(abs(raw) * 0.18f) / (abs(raw) + 0.45f)
                        raw > maxF -> maxF + ((raw - maxF) * 0.18f) / ((raw - maxF) + 0.45f)
                        else -> raw
                    }

                    var dragged = false
                    var lastX = down.position.x
                    var lastTimeMs = down.uptimeMillis
                    var smoothedVel = 0f

                    physics.targetPress = 1f
                    physics.sheen = 1f
                    physics.wake()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            change.consume()
                            val finalZone = if (dragged) {
                                val raw = xToRawProgress(lastX).coerceIn(0f, maxF)
                                val projected = raw + (smoothedVel * 0.045f).coerceIn(-0.42f, 0.42f)
                                projected.roundToInt().coerceIn(0, maxIndex)
                            } else {
                                ((down.position.x - trackPaddingPx) / slotW)
                                    .toInt()
                                    .coerceIn(0, maxIndex)
                            }

                            val finalKey = tabs[finalZone].first
                            if (finalKey != currentActiveTab) {
                                currentOnSelectTab(finalKey)
                            } else if (!dragged) {
                                TactileHaptics.lightTick(view)
                            }
                            lastZoneRef[0] = finalZone
                            physics.isDragging = false
                            physics.targetProgress = finalZone.toFloat()
                            physics.targetPress = 0f
                            physics.wake()
                            break
                        } else {
                            change.consume()
                            val dxFromStart = abs(change.position.x - down.position.x)
                            if (!dragged && dxFromStart > viewConfiguration.touchSlop * 0.55f) {
                                dragged = true
                                physics.isDragging = true
                            }

                            if (dragged) {
                                val nowMs = change.uptimeMillis
                                val dtSec = ((nowMs - lastTimeMs).coerceAtLeast(1L)) / 1000f
                                val dx = change.position.x - lastX
                                lastX = change.position.x
                                lastTimeMs = nowMs

                                val rawVel = (dx / slotW) / dtSec
                                smoothedVel = smoothedVel * 0.55f + rawVel * 0.45f

                                val rawProg = xToRawProgress(change.position.x)
                                physics.targetProgress = rawToRubber(rawProg)
                                physics.wake()

                                // Hysteresis deadband prevents rapid back-and-forth jitter on midpoints
                                val clamped = rawProg.coerceIn(0f, maxF)
                                val currentZ = lastZoneRef[0]
                                val nextZone = when {
                                    clamped > currentZ + 0.64f -> (currentZ + 1).coerceAtMost(maxIndex)
                                    clamped < currentZ - 0.64f -> (currentZ - 1).coerceAtLeast(0)
                                    else -> currentZ
                                }
                                if (nextZone != currentZ) {
                                    lastZoneRef[0] = nextZone
                                    TactileHaptics.lightTick(view)
                                    currentOnSelectTab(tabs[nextZone].first)
                                }
                            }
                        }
                    }
                }
            }
            .padding(4.dp)
    ) {
        if (hasMetrics) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val (tx, curW) = interpolatePillMetrics(physics.progress)
                val pressScale = physics.press.coerceIn(0f, 1f)
                val scaledW = curW * (1f + 0.03f * pressScale)
                val scaledH = trackHeightPx * (1f + 0.06f * pressScale)
                val cx = tx + curW * 0.5f
                val cy = size.height * 0.5f
                val glow = maxOf(physics.press, physics.sheen).coerceIn(0f, 1f)
                if (glow > 0.01f) {
                    drawSignatureOuterGlow(
                        centerX = cx,
                        centerY = cy,
                        halfWidth = scaledW * 0.5f,
                        halfHeight = scaledH * 0.5f,
                        brush = outerHaloBrush,
                        intensity = glow,
                        isLight = isLight,
                        glowRange = SignatureGlowRange
                    )
                    drawSignatureDockShadow(
                        left = cx - scaledW * 0.5f,
                        top = cy - scaledH * 0.5f,
                        width = scaledW,
                        height = scaledH,
                        cornerRadius = scaledH * 0.5f,
                        intensity = glow,
                        isLight = isLight
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(with(density) { firstSlotWidthPx.toDp() })
                    .height(with(density) { trackHeightPx.toDp() })
                    .graphicsLayer {
                        val (tx, curW) = interpolatePillMetrics(physics.progress)
                        val widthScale = if (firstSlotWidthPx > 0f) curW / firstSlotWidthPx else 1f
                        val pressScale = physics.press.coerceIn(0f, 1f)
                        val targetCx = tx + curW * 0.5f
                        translationX = targetCx - size.width * 0.5f
                        scaleX = widthScale * (1f + 0.03f * pressScale)
                        scaleY = 1f + 0.06f * pressScale
                    }
                    .clip(CircleShape)
                    .background(pillBg)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val glow = maxOf(physics.press, physics.sheen).coerceIn(0f, 1f)
                    if (glow > 0.01f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentAmber.copy(alpha = (if (isLight) 0.28f else 0.24f) * glow),
                                    accentCoral.copy(alpha = (if (isLight) 0.14f else 0.14f) * glow),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = (maxOf(size.width, size.height) * 0.72f).coerceAtLeast(1f)
                            )
                        )
                    }
                    val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    if (glow > 0.01f) {
                        val peakBorder = if (isLight) accentCoral.copy(alpha = 0.68f) else accentAmber.copy(alpha = 0.85f)
                        drawRoundRect(
                            color = peakBorder.copy(alpha = peakBorder.alpha * glow),
                            cornerRadius = corner,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    } else {
                        drawRoundRect(
                            brush = pillBorderBrush,
                            cornerRadius = corner,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            }
        }

        Row(
            modifier = if (compact) Modifier else Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, (key, label) ->
                val isSelected = activeIndex == index
                Box(
                    modifier = Modifier
                        .then(if (compact) Modifier else Modifier.weight(1f))
                        .onGloballyPositioned { coords ->
                            val newX = coords.positionInParent().x
                            val newW = coords.size.width.toFloat()
                            val newH = coords.size.height.toFloat()
                            if (slotOffsetsPx[key] != newX) slotOffsetsPx[key] = newX
                            if (slotWidthsPx[key] != newW) slotWidthsPx[key] = newW
                            if (slotHeightsPx[key] != newH) slotHeightsPx[key] = newH
                        }
                        .padding(
                            horizontal = horizontalTabPadding,
                            vertical = verticalTabPadding
                        )
                        .testTag(tabTagProvider(key)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = primaryTextColor,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        modifier = Modifier
                            .graphicsLayer {
                                val cp = physics.progress.coerceIn(0f, maxIndex.toFloat())
                                val prox = (1f - abs(cp - index)).coerceIn(0f, 1f)
                                val pr = physics.press.coerceIn(0f, 1f)
                                val sc = 0.93f + 0.07f * prox + 0.045f * prox * pr
                                scaleX = sc
                                scaleY = sc
                                alpha = 0.50f + 0.50f * prox
                            }
                            .liquidGlowContentTint(
                                activeColor = activeOrangeTint,
                                glowProvider = {
                                    val cp = physics.progress.coerceIn(0f, maxIndex.toFloat())
                                    val prox = (1f - abs(cp - index)).coerceIn(0f, 1f)
                                    maxOf(physics.press, physics.sheen).coerceIn(0f, 1f) * prox
                                }
                            )
                    )
                }
            }
        }
    }
}
