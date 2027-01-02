package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.AppTheme

/**
 * Window 3 (`Insights`) tile press/hold modifier reusing the exact same
 * [LiquidJellyButtonPhysics] spring physics, instant 0ms touch-down glow,
 * warm-amber-to-coral radial fill tint, and 260ms release decay as the
 * Settings `Background audio` selector pills.
 *
 * Strictly contained to the pressed tile (`clip(shape)`) with zero cross-card
 * light bleeding, zero 2-second hold delay, and non-consuming scroll-safe
 * press tracking so vertical scrolling stays smooth.
 */
fun Modifier.insightsRubberLightTile(
    tileId: String,
    cornerRadius: Dp = 22.dp,
    expandAmount: Float = 0.03f,
    shape: Shape = RoundedCornerShape(cornerRadius),
    enabled: Boolean = true,
    consumeDown: Boolean = false,
    useCenterAnchor: Boolean = true,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val physics = rememberLiquidJellyPhysics()
    val interactionSource = remember(tileId) { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val density = LocalDensity.current

    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral

    // Exact Settings Background audio (`liquidPressBloom`) inner radial tint alphas
    val resolvedPrimaryAlpha = if (isLight) 0.24f * 1.25f else 0.24f
    val resolvedSecondaryAlpha = if (isLight) 0.14f * 1.1f else 0.14f

    val detachMarginPx = with(density) { 52.dp.toPx() }
    val minShiftPx = with(density) { 7.dp.toPx() }
    val maxShiftCapPx = with(density) { 15.dp.toPx() }
    val cornerRadiusPx = with(density) { cornerRadius.toPx() }
    val borderStrokePx = with(density) { 1.dp.toPx() }

    // Keep TalkBack / keyboard / click interactionSource presses in sync when pointer loop is idle
    LaunchedEffect(isPressed, enabled) {
        if (enabled) {
            physics.setExternalPressed(isPressed)
        } else {
            physics.setExternalPressed(false)
            physics.onPointerUp()
        }
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
    } else {
        Modifier
    }

    val innerContentModifier = Modifier
        .clip(shape)
        .drawWithContent {
            drawContent()
            val glowNow = physics.glow.coerceIn(0f, 1f)
            if (glowNow > 0.01f) {
                val w = size.width
                val h = size.height
                // Exact Settings Background audio inner radial amber-to-coral surface wash
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentAmber.copy(alpha = resolvedPrimaryAlpha * glowNow),
                            accentCoral.copy(alpha = resolvedSecondaryAlpha * glowNow),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = (maxOf(w, h) * 0.72f).coerceAtLeast(1f)
                    )
                )
                // Contained warm-amber hairline border glow strictly inside clip(shape)
                val safeCornerPx = cornerRadiusPx.coerceAtMost(minOf(w, h) * 0.5f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentAmber.copy(alpha = (if (isLight) 0.50f else 0.45f) * glowNow),
                            accentCoral.copy(alpha = (if (isLight) 0.28f else 0.24f) * glowNow)
                        )
                    ),
                    topLeft = Offset(borderStrokePx * 0.5f, borderStrokePx * 0.5f),
                    size = Size(
                        (w - borderStrokePx).coerceAtLeast(1f),
                        (h - borderStrokePx).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(
                        (safeCornerPx - borderStrokePx * 0.5f).coerceAtLeast(0f),
                        (safeCornerPx - borderStrokePx * 0.5f).coerceAtLeast(0f)
                    ),
                    style = Stroke(width = borderStrokePx)
                )
            }
        }

    this
        .zIndex(if (physics.isElevated) 1f else 0f)
        .pointerInput(tileId, enabled, consumeDown, useCenterAnchor, detachMarginPx) {
            if (!enabled) return@pointerInput
            val touchSlop = viewConfiguration.touchSlop

            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Main
                )
                if (down.isConsumed) return@awaitEachGesture
                if (consumeDown) {
                    down.consume()
                }

                val compSize = Size(size.width.toFloat(), size.height.toFloat())
                val maxShiftPx = (minOf(compSize.width, compSize.height) * 0.26f)
                    .coerceIn(minShiftPx, maxShiftCapPx)
                val anchorPos = if (useCenterAnchor) {
                    Offset(compSize.width * 0.5f, compSize.height * 0.5f)
                } else {
                    down.position
                }

                // Instant 0ms response matching Settings Background audio pills
                physics.onPointerDown(anchorPos, compSize, maxShiftPx, detachMarginPx)

                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            physics.onPointerUp()
                            break
                        }

                        val movedDist = (change.position - down.position).getDistance()
                        if (movedDist > touchSlop || (change.isConsumed && !consumeDown)) {
                            physics.onPointerUp()
                            break
                        }
                    }
                } catch (_: Throwable) {
                    physics.onPointerUp()
                }
            }
        }
        .then(clickableModifier)
        .drawWithContent {
            val glowNow = physics.glow.coerceIn(0f, 1f)
            val safeCornerPx = cornerRadiusPx.coerceAtMost(minOf(size.width, size.height) * 0.5f)

            with(physics) {
                withJellyTransform(expandAmount = expandAmount) {
                    if (glowNow > 0.02f) {
                        drawSignatureDockShadow(
                            left = 0f,
                            top = 0f,
                            width = size.width,
                            height = size.height,
                            cornerRadius = safeCornerPx,
                            intensity = glowNow,
                            isLight = isLight
                        )
                    }
                    this@drawWithContent.drawContent()
                }
            }
        }
        .then(innerContentModifier)
}
