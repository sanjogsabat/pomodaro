package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import android.os.Build
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared iOS Liquid Glass–inspired spring specs tuned for unhurried, syrupy,
 * genuinely rubbery 120Hz morphs with clean start/end settling.
 */
object LiquidMotionSpecs {
    /** Primary rubbery morph spring (~0.68s settle with soft, organic overshoot). */
    val PrimaryMorph = spring<Float>(dampingRatio = 0.62f, stiffness = 160f)

    /** Faster leading-axis spring so elastic X/Y stretch lags naturally like thick liquid. */
    val FastAxisLead = spring<Float>(dampingRatio = 0.58f, stiffness = 210f)

    /** Juicy trigger inflate/rebound spring for press swell and luminous orb settle. */
    val TriggerSettle = spring<Float>(dampingRatio = 0.48f, stiffness = 240f)

    /** Popup card opening X/Y springs (width leads slightly for organic unfurl). */
    val CardOpenX = spring<Float>(dampingRatio = 0.60f, stiffness = 195f)
    val CardOpenY = spring<Float>(dampingRatio = 0.64f, stiffness = 148f)

    /** Popup card closing X/Y springs (clean, decisive suction back into the anchor orb). */
    val CardCloseX = spring<Float>(dampingRatio = 0.78f, stiffness = 240f)
    val CardCloseY = spring<Float>(dampingRatio = 0.74f, stiffness = 205f)

    /** Inner content reveal spring that glides smoothly without jerky overshoot. */
    val ContentReveal = spring<Float>(dampingRatio = 0.80f, stiffness = 180f)
}

/**
 * Smooth energy bell curve peaking at 1f mid-morph (progress = 0.5f) and resting at 0f at both ends.
 */
fun liquidMotionEnergy(progress: Float): Float =
    sin(progress.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)

/**
 * Volume-conserving rubbery cross-axis squash for a given horizontal stretch factor.
 */
fun liquidConservedScaleY(scaleX: Float, strength: Float = 0.72f): Float {
    val safeX = scaleX.coerceAtLeast(0.5f)
    val delta = safeX - 1f
    return (1f / (1f + delta * strength)).coerceIn(0.72f, 1.32f)
}

/**
 * GPU-friendly unbounded blur on Android 12+ (API 31+).
 * Skips applying the RenderEffect when radius <= 0.5.dp to avoid extra passes at rest.
 * Safely no-ops on API < 31.
 */
fun Modifier.safeLiquidBlur(radius: Dp): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5.dp) {
        this.blur(radius = radius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        this
    }

/**
 * Rubbery Liquid Glass trigger press feedback:
 * - While pressed: swells smoothly (volume-conserving elastic inflate) and illuminates
 *   with a soft luminous frosted radial wash (matching the iOS Liquid Glass + / x orb).
 * - On release: rebounds cleanly through a rubbery overshoot via [LiquidMotionSpecs.TriggerSettle].
 */
fun Modifier.liquidTriggerPress(
    isPressed: Boolean,
    flashBoost: Float = 0f,
    pressedScaleX: Float = 1.24f,
    pressedScaleY: Float = 1.20f,
    flashAlpha: Float = 0.42f,
    shape: Shape = CircleShape
): Modifier = composed {
    val scaleXState = animateFloatAsState(
        targetValue = if (isPressed) pressedScaleX else 1.0f,
        animationSpec = if (isPressed) {
            spring(dampingRatio = 0.68f, stiffness = 340f)
        } else {
            LiquidMotionSpecs.TriggerSettle
        },
        label = "liquid_trigger_scale_x"
    )
    val scaleYState = animateFloatAsState(
        targetValue = if (isPressed) pressedScaleY else 1.0f,
        animationSpec = if (isPressed) {
            spring(dampingRatio = 0.68f, stiffness = 340f)
        } else {
            LiquidMotionSpecs.TriggerSettle
        },
        label = "liquid_trigger_scale_y"
    )
    val pressFlashState = animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (isPressed) {
            tween(durationMillis = 110, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 380, easing = FastOutSlowInEasing)
        },
        label = "liquid_trigger_flash"
    )

    this
        .graphicsLayer {
            scaleX = scaleXState.value
            scaleY = scaleYState.value
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            val resolvedFlash = maxOf(pressFlashState.value, flashBoost).coerceIn(0f, 1f)
            if (resolvedFlash > 0.01f) {
                val maxRadius = maxOf(size.width, size.height) * 0.78f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = flashAlpha * resolvedFlash),
                            Color.White.copy(alpha = flashAlpha * 0.58f * resolvedFlash),
                            Color.White.copy(alpha = flashAlpha * 0.14f * resolvedFlash)
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = maxRadius.coerceAtLeast(1f)
                    )
                )
            }
        }
}

/**
 * Consistent physical range (~5.7 mm at 160 dpi, +100% from 18.dp) for the signature light orange
 * interaction glow spilling outward around every button, pill, slider, and toggle.
 */
val SignatureGlowRange: Dp = 36.dp

/**
 * Exact 3-layer 3D cast shadow matching the bottom dock's sliding glass slab
 * ([MagnifierGlassBottomDock.kt] `drawLiquidDropletBackdrop`).
 * Casts layered downward depth beneath lifted/pressed buttons, toggles, and sliders.
 */
fun DrawScope.drawSignatureDockShadow(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cornerRadius: Float,
    intensity: Float,
    isLight: Boolean,
    offsetX: Float = 0f,
    offsetY: Float = 0f
) {
    val e = intensity.coerceIn(0f, 1f)
    if (e <= 0.02f) return
    val layers = 3
    for (i in layers downTo 1) {
        val frac = i / layers.toFloat()
        val spread = (1.6f + e * 4.2f) * frac.dp.toPx()
        val yOff = (1.6f + e * 3.8f) * frac.dp.toPx()
        val a = ((if (isLight) 0.08f else 0.30f) * e / frac).coerceIn(0.02f, 0.30f)
        drawRoundRect(
            color = Color.Black.copy(alpha = a),
            topLeft = Offset(left - spread + offsetX, top - spread * 0.25f + yOff + offsetY),
            size = Size(width + spread * 2f, height + spread * 1.35f),
            cornerRadius = CornerRadius(cornerRadius + spread, cornerRadius + spread)
        )
    }
}

/**
 * Shared unclipped outer signature amber-to-coral radial glow halo (+50% luminance, +100% range).
 */
fun DrawScope.drawSignatureOuterGlow(
    centerX: Float,
    centerY: Float,
    halfWidth: Float,
    halfHeight: Float,
    brush: Brush,
    intensity: Float,
    isLight: Boolean,
    glowRange: Dp = SignatureGlowRange,
    alphaMultiplier: Float = 1f
) {
    val glow = intensity.coerceIn(0f, 1f)
    if (glow <= 0.01f) return
    val rangePx = glowRange.toPx()
    val rx = (halfWidth + rangePx).coerceAtLeast(1f)
    val ry = (halfHeight + rangePx).coerceAtLeast(1f)
    val resolvedAlpha = (glow * (if (isLight) 0.69f else 0.84f) * alphaMultiplier).coerceIn(0f, 1f)
    withTransform({
        translate(left = centerX, top = centerY)
        scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
    }) {
        drawCircle(
            brush = brush,
            radius = 1f,
            center = Offset.Zero,
            alpha = resolvedAlpha
        )
    }
}

/**
 * Shared interaction-only jelly drag-pull press animation matching the bottom dock slider:
 * - On press: inflates with unclipped [SignatureGlowRange] (36.dp) amber-to-coral halo glow
 *   and layered 3-layer 3D cast shadow.
 * - On drag: stretches elastically toward the finger while glow & shadow dynamically deform
 *   with the exact shape of the button.
 * - On dragging far enough away or lifting: recoils cleanly with rubbery jelly overshoot.
 * - Guarantees a clean 320ms bloom decay even on lightning-fast taps.
 * - Runs on a frame-locked `withFrameNanos` loop with zero per-frame recomposition.
 */
fun Modifier.liquidPressBloom(
    interactionSource: MutableInteractionSource,
    shape: Shape = CircleShape,
    expandAmount: Float = 0.06f,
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
    clipBeforeTransform: Boolean = true,
    enabled: Boolean = true,
    enableStretch: Boolean = true,
    externalPhysics: LiquidJellyButtonPhysics? = null
): Modifier = this.liquidJellyPressBloom(
    interactionSource = interactionSource,
    shape = shape,
    expandAmount = expandAmount,
    whiteAlpha = whiteAlpha,
    amberAlpha = amberAlpha,
    primaryGlowColor = primaryGlowColor,
    secondaryGlowColor = secondaryGlowColor,
    glowRange = glowRange,
    shadowCornerRadius = shadowCornerRadius,
    restingShadowIntensity = restingShadowIntensity,
    shadowOffsetX = shadowOffsetX,
    shadowOffsetY = shadowOffsetY,
    detachMargin = detachMargin,
    consumeDragInsideDetach = consumeDragInsideDetach,
    clipBeforeTransform = clipBeforeTransform,
    enabled = enabled,
    enableStretch = enableStretch,
    externalPhysics = externalPhysics
)

/**
 * Dynamic specular hairline border brush that catches light during motion.
 * Brightens from resting matte 10-14% white alpha up to ~28% at peak motionEnergy,
 * adapting cleanly for Light Mode.
 */
@Composable
fun liquidSpecularBorderBrush(
    motionEnergy: Float,
    baseBorderColor: Color? = null
): Brush {
    val isLight = AppTheme.isLight
    val energy = motionEnergy.coerceIn(0f, 1f)
    return if (baseBorderColor != null) {
        val peakRim = if (isLight) Color(0xFF111111).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.28f)
        val top = lerp(baseBorderColor, lerp(baseBorderColor, peakRim, 0.7f), energy)
        val bottom = lerp(baseBorderColor, baseBorderColor.copy(alpha = (baseBorderColor.alpha + 0.10f).coerceAtMost(0.42f)), energy)
        Brush.verticalGradient(listOf(top, bottom))
    } else {
        val peakTop = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.28f)
        val peakBottom = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.16f)
        val top = lerp(AppTheme.glassBorderTopColor, peakTop, energy)
        val bottom = lerp(AppTheme.glassBorderBottomColor, peakBottom, energy)
        Brush.verticalGradient(listOf(top, bottom))
    }
}

/**
 * Refined monochrome switch palette shared across Settings, Blocks, and Limits.
 * Kept for full backward compatibility with Windows 2 & 3.
 */
@Composable
fun monochromeSwitchColors(): SwitchColors {
    val isLight = AppTheme.isLight
    return SwitchDefaults.colors(
        checkedThumbColor = if (isLight) Color(0xFFFFFFFF) else Color(0xFF121214),
        checkedTrackColor = if (isLight) Color(0xFF111111) else Color(0xFFFFFFFF),
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = if (isLight) Color(0xFFFFFFFF) else Color(0xFF8E8E93),
        uncheckedTrackColor = if (isLight) Color(0xFFE0E0E5) else Color(0xFF1E1E22),
        uncheckedBorderColor = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f)
    )
}

/**
 * Reusable matte dark-glass container with:
 * - #121214 base fill (#18181B when elevated; adapts cleanly in Light Mode)
 * - 1.dp hairline vertical-gradient border (14% -> 6% white) unless an explicit borderColor is passed
 */
@Composable
fun MatteGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    elevated: Boolean = false,
    motionEnergy: Float = 0f,
    clipContent: Boolean = true,
    content: @Composable () -> Unit
) {
    val resolvedBg = backgroundColor
        ?: if (elevated) AppTheme.elevatedSurfaceColor else AppTheme.cardBackground
    val borderBrush = liquidSpecularBorderBrush(
        motionEnergy = motionEnergy,
        baseBorderColor = borderColor
    )

    Box(
        modifier = modifier
            .then(
                if (clipContent) {
                    Modifier
                        .clip(shape)
                        .background(resolvedBg)
                } else {
                    Modifier.background(resolvedBg, shape)
                }
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
    ) {
        content()
    }
}

/**
 * Tactile spring press scale modifier. Does NOT add or override haptics.
 */
fun Modifier.tactilePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.93f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1.0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "tactile_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Convenience overload for standalone pressable surfaces that do not share an external interactionSource.
 */
fun Modifier.tactilePressScale(
    pressedScale: Float = 0.93f
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1.0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "tactile_press_scale_auto"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Circular Matte Button for Top-Bar icons and primary circular play action.
 * Reserves a minimum 48.dp touch target while sizing the visual circle cleanly.
 */
@Composable
fun MatteGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = AppTheme.iconTint,
    borderColor: Color = AppTheme.topBarButtonBorder,
    backgroundColor: Color = AppTheme.topBarButtonBg,
    size: Dp = 40.dp,
    touchTargetSize: Dp = size.coerceAtLeast(48.dp),
    iconSize: Dp = 19.dp,
    triggerHaptic: Boolean = true,
    showActiveDot: Boolean = false,
    activeDotColor: Color = AppTheme.accentAmber,
    pressedScale: Float = 0.90f,
    radialGlowColor: Color = Color.Transparent,
    useLiquidTriggerPress: Boolean = false,
    motionEnergy: Float = 0f,
    pressBloomPrimaryColor: Color? = null,
    pressBloomSecondaryColor: Color? = null,
    pressBloomPrimaryAlpha: Float = 0.24f,
    pressBloomSecondaryAlpha: Float = 0.14f,
    pressExpandAmount: Float? = null,
    consumeDragInsideDetach: Boolean = true,
    testTag: String = ""
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val buttonPhysics = rememberLiquidJellyPhysics()
    val isPressed by interactionSource.collectIsPressedAsState()
    val resolvedBorderBrush = liquidSpecularBorderBrush(
        motionEnergy = motionEnergy,
        baseBorderColor = borderColor
    )

    Box(
        modifier = modifier
            .zIndex(if (isPressed) 1f else 0f)
            .size(touchTargetSize)
            .testTag(if (testTag.isNotEmpty()) testTag else contentDescription)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (triggerHaptic) {
                        TactileHaptics.lightTick(view)
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .liquidPressBloom(
                    interactionSource = interactionSource,
                    shape = CircleShape,
                    expandAmount = pressExpandAmount ?: if (useLiquidTriggerPress) 0.12f else 0.10f,
                    whiteAlpha = pressBloomPrimaryAlpha,
                    amberAlpha = pressBloomSecondaryAlpha,
                    primaryGlowColor = pressBloomPrimaryColor,
                    secondaryGlowColor = pressBloomSecondaryColor,
                    consumeDragInsideDetach = consumeDragInsideDetach,
                    externalPhysics = buttonPhysics
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(backgroundColor)
                    .then(
                        if (radialGlowColor.alpha > 0f) {
                            Modifier.background(
                                Brush.radialGradient(
                                    colors = listOf(radialGlowColor, Color.Transparent)
                                )
                            )
                        } else {
                            Modifier
                        }
                    )
                    .border(1.dp, resolvedBorderBrush, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier
                        .size(iconSize)
                        .liquidPressContentTint(
                            interactionSource = interactionSource,
                            physics = buttonPhysics
                        )
                )
            }

            if (showActiveDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 0.dp, y = 1.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(AppTheme.background)
                        .padding(1.dp)
                        .clip(CircleShape)
                        .background(activeDotColor)
                )
            }
        }
    }
}

@Composable
fun MatteGlassPillButton(
    icon: ImageVector,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = AppTheme.iconTint,
    textColor: Color = AppTheme.textPrimary,
    borderColor: Color = AppTheme.controlPillBorder,
    backgroundColor: Color = AppTheme.controlPillBg,
    innerWashColor: Color = Color.Transparent,
    contentDescription: String? = null,
    triggerHaptic: Boolean = true,
    animateIconChange: Boolean = false,
    pressedScale: Float = 0.92f,
    consumeDragInsideDetach: Boolean = true,
    testTag: String = ""
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pillPhysics = rememberLiquidJellyPhysics()

    Box(
        modifier = modifier
            .liquidPressBloom(
                interactionSource = interactionSource,
                shape = CircleShape,
                expandAmount = 0.06f,
                consumeDragInsideDetach = consumeDragInsideDetach,
                externalPhysics = pillPhysics
            )
            .testTag(if (testTag.isNotEmpty()) testTag else (label ?: contentDescription ?: ""))
            .clip(CircleShape)
            .background(backgroundColor)
            .then(
                if (innerWashColor.alpha > 0f) {
                    Modifier.background(
                        Brush.radialGradient(
                            colors = listOf(innerWashColor, Color.Transparent)
                        )
                    )
                } else {
                    Modifier
                }
            )
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (triggerHaptic) {
                        TactileHaptics.lightTick(view)
                    }
                    onClick()
                }
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val contentTintMod = Modifier.liquidPressContentTint(
            interactionSource = interactionSource,
            physics = pillPhysics
        )
        if (!label.isNullOrEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = contentTintMod
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription ?: label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 14.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium
                )
            }
        } else if (animateIconChange) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (fadeIn(tween(160)) + androidx.compose.animation.scaleIn(initialScale = 0.75f, animationSpec = tween(160))) togetherWith
                        (fadeOut(tween(120)) + androidx.compose.animation.scaleOut(targetScale = 0.75f, animationSpec = tween(120)))
                },
                label = "pill_icon_crossfade",
                modifier = contentTintMod
            ) { targetIcon ->
                Icon(
                    imageVector = targetIcon,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier
                    .size(22.dp)
                    .then(contentTintMod)
            )
        }
    }
}

/**
 * Renders numeric strings ("20 min", "Session #1 • 0/8") with per-digit vertical rolling transitions.
 * Slide direction automatically flips based on whether the parsed numeric value increased or decreased.
 */
@Composable
fun RollingOdometerText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Medium,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified
) {
    val resolvedFont = fontFamily ?: AppTheme.fontFamily
    val numberValue = remember(text) {
        Regex("\\d+").findAll(text).joinToString("") { it.value }.toLongOrNull() ?: 0L
    }
    var previousValue by remember { mutableStateOf(numberValue) }
    val movingUp = numberValue >= previousValue

    LaunchedEffect(numberValue) {
        previousValue = numberValue
    }

    val charStyle = remember(resolvedFont, fontSize, fontWeight, color, letterSpacing) {
        TextStyle(
            fontFamily = resolvedFont,
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            letterSpacing = letterSpacing,
            fontFeatureSettings = "tnum"
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { idx, ch ->
            if (ch.isDigit()) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val enterOffset: (Int) -> Int = { h ->
                            val delta = (h * 0.6f).roundToInt()
                            if (movingUp) delta else -delta
                        }
                        val exitOffset: (Int) -> Int = { h ->
                            val delta = (h * 0.6f).roundToInt()
                            if (movingUp) -delta else delta
                        }
                        val slideSpec = spring<androidx.compose.ui.unit.IntOffset>(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                        (slideInVertically(animationSpec = slideSpec, initialOffsetY = enterOffset) + fadeIn(tween(140))) togetherWith
                            (slideOutVertically(animationSpec = slideSpec, targetOffsetY = exitOffset) + fadeOut(tween(110)))
                    },
                    label = "odometer_digit_$idx"
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        style = charStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Text(
                    text = ch.toString(),
                    style = charStyle,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Custom Canvas precision ruler slider with cosine-falloff dynamic tick physics
 * and a vertical capsule thumb. Replaces standard Material sliders in Settings.
 */
@Composable
fun PrecisionRulerSlider(
    title: String,
    value: Int,
    unit: String,
    valueRange: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: () -> Unit = {},
    accentActiveTip: Boolean = false,
    tickCount: Int = 28,
    sweetSpotValue: Int? = null,
    testTag: String = ""
) {
    val view = LocalView.current
    val minVal = valueRange.first.toFloat()
    val maxVal = valueRange.last.toFloat()
    val span = (maxVal - minVal).coerceAtLeast(1f)
    val targetFraction = ((value - minVal) / span).coerceIn(0f, 1f)
    val targetSweetSpot = sweetSpotValue?.takeIf { it in valueRange }
    val isAtSweetSpot = targetSweetSpot != null && value == targetSweetSpot

    var isDragging by remember { mutableStateOf(false) }
    var isTouching by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(targetFraction) }
    var previousInt by remember(value) { mutableIntStateOf(value) }
    var lastObservedValue by remember { mutableIntStateOf(value) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val tapGlow = remember { Animatable(0f) }

    LaunchedEffect(value, targetSweetSpot) {
        if (targetSweetSpot != null && value == targetSweetSpot && lastObservedValue != targetSweetSpot) {
            TactileHaptics.confirm(view)
        }
        lastObservedValue = value
    }

    val sweetSpotLabelAlpha by animateFloatAsState(
        targetValue = if (isAtSweetSpot) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "ruler_sweet_spot_alpha"
    )

    val displayFraction by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else targetFraction,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.9f, stiffness = 1200f)
        } else {
            spring(dampingRatio = 0.8f, stiffness = 460f)
        },
        label = "ruler_fraction"
    )
    val isActiveTouch = isDragging || isTouching
    val dragGlow by animateFloatAsState(
        targetValue = if (isActiveTouch) 1f else 0f,
        animationSpec = if (isActiveTouch) {
            tween(durationMillis = 80, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 260, easing = FastOutSlowInEasing)
        },
        label = "ruler_drag_glow"
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = if (isActiveTouch) 1.14f else 1.0f,
        animationSpec = if (isActiveTouch) {
            spring(dampingRatio = 0.65f, stiffness = 500f)
        } else {
            spring(dampingRatio = 0.52f, stiffness = 420f)
        },
        label = "ruler_thumb_scale_y"
    )
    val thumbScaleX = liquidConservedScaleY(thumbScaleY, strength = 0.85f)

    val density = LocalDensity.current
    val radiusPx = with(density) { 36.dp.toPx() }
    val thumbHalfWPx = with(density) { 2.dp.toPx() }

    val isLight = AppTheme.isLight
    val trackInactive = AppTheme.recessedTrackColor
    val trackFillBase = AppTheme.primaryText
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val tickMuted = AppTheme.mutedTickColor
    val tickBright = AppTheme.primaryText
    val thumbColor = AppTheme.primaryText
    val activeGlowBrush = remember(isLight, accentAmber, accentCoral) {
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

    fun updateFromX(xPx: Float) {
        val usableW = (trackWidthPx - thumbHalfWPx * 2f).coerceAtLeast(1f)
        val fraction = ((xPx - thumbHalfWPx) / usableW).coerceIn(0f, 1f)
        dragFraction = fraction
        val newInt = (minVal + fraction * span).roundToInt().coerceIn(valueRange.first, valueRange.last)
        if (newInt != previousInt) {
            previousInt = newInt
            onValueChange(newInt)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = AppTheme.primaryText,
                fontSize = 15.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium
            )
            RollingOdometerText(
                text = "$value $unit",
                color = if (accentActiveTip) accentAmber else AppTheme.secondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (targetSweetSpot != null) {
            val sweetEmerald = Color(0xFF34C759)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .graphicsLayer { alpha = sweetSpotLabelAlpha },
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(sweetEmerald)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Sweet spot",
                    color = sweetEmerald,
                    fontSize = 11.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("sweet_spot_label")
                )
            }
        }

        Spacer(modifier = Modifier.height(if (targetSweetSpot != null) 4.dp else 8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
                .pointerInput(valueRange) {
                    detectTapGestures(
                        onPress = {
                            isTouching = true
                            tryAwaitRelease()
                            isTouching = false
                        },
                        onTap = { offset ->
                            updateFromX(offset.x)
                            scope.launch {
                                tapGlow.snapTo(1f)
                                tapGlow.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
                            }
                            onValueChangeFinished()
                        }
                    )
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            updateFromX(offset.x)
                        },
                        onDragEnd = {
                            isDragging = false
                            onValueChangeFinished()
                        },
                        onDragCancel = {
                            isDragging = false
                            onValueChangeFinished()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            updateFromX(change.position.x)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val trackH = 6.dp.toPx()
                val trackY = 8.dp.toPx()
                val trackCorner = CornerRadius(trackH / 2f, trackH / 2f)
                val usableW = (size.width - thumbHalfWPx * 2f).coerceAtLeast(1f)
                val thumbCenterX = thumbHalfWPx + displayFraction * usableW

                // Recessed capsule track
                drawRoundRect(
                    color = trackInactive,
                    topLeft = Offset(0f, trackY),
                    size = Size(size.width, trackH),
                    cornerRadius = trackCorner
                )

                // Active fill (white, or white -> amber tip for Focus slider)
                if (thumbCenterX > 2f) {
                    val activeBrush = if (accentActiveTip) {
                        Brush.horizontalGradient(
                            colors = listOf(trackFillBase, accentAmber, accentCoral),
                            startX = 0f,
                            endX = thumbCenterX
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(trackFillBase.copy(alpha = 0.78f), trackFillBase),
                            startX = 0f,
                            endX = thumbCenterX
                        )
                    }
                    drawRoundRect(
                        brush = activeBrush,
                        topLeft = Offset(0f, trackY),
                        size = Size(thumbCenterX.coerceAtLeast(trackH), trackH),
                        cornerRadius = trackCorner
                    )
                }

                // Precision ruler ticks beneath track with cosine-falloff magnification
                val tickBaselineY = trackY + trackH + 14.dp.toPx()
                val safeCount = tickCount.coerceAtLeast(8)
                for (i in 0 until safeCount) {
                    val t = i.toFloat() / (safeCount - 1).toFloat()
                    val tickX = thumbHalfWPx + t * usableW
                    val isMajor = i % 5 == 0
                    val baseLen = if (isMajor) 9.dp.toPx() else 5.5.dp.toPx()

                    val dist = abs(tickX - thumbCenterX)
                    val proximity = if (dist < radiusPx) {
                        ((1f + cos((dist / radiusPx) * PI.toFloat())) / 2f).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val len = baseLen * (1f + 0.55f * proximity)
                    val isPast = tickX <= thumbCenterX
                    val baseTickColor = when {
                        isPast && accentActiveTip -> lerp(tickMuted, accentAmber, 0.45f + 0.55f * proximity)
                        isPast -> lerp(tickMuted, tickBright, 0.42f + 0.58f * proximity)
                        else -> lerp(tickMuted, tickBright, proximity * 0.5f)
                    }
                    val alpha = when {
                        proximity > 0f -> (0.55f + 0.45f * proximity).coerceIn(0f, 1f)
                        isPast -> 0.80f
                        isMajor -> 0.72f
                        else -> 0.48f
                    }

                    drawLine(
                        color = baseTickColor.copy(alpha = alpha),
                        start = Offset(tickX, tickBaselineY - len),
                        end = Offset(tickX, tickBaselineY),
                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Matte emerald Sweet Spot marker tick (focus slider only)
                if (targetSweetSpot != null) {
                    val sweetFraction = ((targetSweetSpot - minVal) / span).coerceIn(0f, 1f)
                    val sweetX = thumbHalfWPx + sweetFraction * usableW
                    val sweetLen = 11.dp.toPx()
                    val sweetEmerald = Color(0xFF34C759)
                    drawLine(
                        color = sweetEmerald.copy(alpha = 0.24f),
                        start = Offset(sweetX, tickBaselineY - sweetLen - 1.dp.toPx()),
                        end = Offset(sweetX, tickBaselineY + 1.dp.toPx()),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = sweetEmerald,
                        start = Offset(sweetX, tickBaselineY - sweetLen),
                        end = Offset(sweetX, tickBaselineY),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Vertical capsule thumb (4dp x 22dp) with volume-conserving elastic rebound
                val thumbW = 4.dp.toPx() * thumbScaleX
                val thumbH = 22.dp.toPx() * thumbScaleY
                val thumbCenterY = trackY + trackH / 2f
                val thumbTop = thumbCenterY - (thumbH / 2f)
                val thumbLeft = thumbCenterX - thumbW / 2f
                val activeGlow = maxOf(dragGlow, tapGlow.value).coerceIn(0f, 1f)

                if (activeGlow > 0.01f) {
                    drawSignatureOuterGlow(
                        centerX = thumbCenterX,
                        centerY = thumbCenterY,
                        halfWidth = thumbW * 0.5f,
                        halfHeight = thumbH * 0.5f,
                        brush = activeGlowBrush,
                        intensity = activeGlow,
                        isLight = isLight,
                        glowRange = 18.dp
                    )
                    drawSignatureDockShadow(
                        left = thumbLeft,
                        top = thumbTop,
                        width = thumbW,
                        height = thumbH,
                        cornerRadius = thumbW * 0.5f,
                        intensity = activeGlow,
                        isLight = isLight
                    )
                }

                if (accentActiveTip) {
                    val glowPad = 2.dp.toPx()
                    drawRoundRect(
                        color = accentAmber.copy(alpha = 0.30f + 0.25f * activeGlow),
                        topLeft = Offset(thumbLeft - glowPad, thumbTop - glowPad),
                        size = Size(thumbW + glowPad * 2f, thumbH + glowPad * 2f),
                        cornerRadius = CornerRadius((thumbW + glowPad * 2f) / 2f, (thumbW + glowPad * 2f) / 2f)
                    )
                }

                drawRoundRect(
                    color = thumbColor,
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH),
                    cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
                )
            }
        }
    }
}

/**
 * Custom 52dp x 30dp pill switch with spring translation and horizontal squash-and-stretch.
 */
@Composable
fun SquashMatteSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val trackW = 52.dp
    val trackH = 30.dp
    val thumbBase = 24.dp
    val thumbPad = 3.dp
    val maxOffset = trackW - thumbBase - thumbPad * 2 // 22.dp

    val trackColor by animateColorAsState(
        targetValue = if (checked) AppTheme.primaryText else AppTheme.switchTrackOffColor,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "squash_switch_track"
    )
    val trackBorderColor by animateColorAsState(
        targetValue = if (checked) Color.Transparent else AppTheme.glassBorderTopColor,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "squash_switch_border"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) AppTheme.switchThumbOnColor else AppTheme.switchThumbOffColor,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "squash_switch_thumb_color"
    )

    val thumbStretch = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(checked) {
        if (!initialized) {
            initialized = true
        } else {
            thumbStretch.snapTo(0f)
            thumbStretch.animateTo(5f, tween(80, easing = FastOutSlowInEasing))
            thumbStretch.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 480f))
        }
    }

    val thumbWidth = thumbBase + thumbStretch.value.dp
    val targetOffsetX = if (checked) (maxOffset - thumbStretch.value.dp).coerceAtLeast(0.dp) else 0.dp
    val animatedOffsetX by animateDpAsState(
        targetValue = targetOffsetX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "squash_switch_offset"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .height(48.dp)
            .width(trackW)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = trackW, height = trackH)
                .clip(CircleShape)
                .background(trackColor)
                .border(1.dp, trackBorderColor, CircleShape)
                .padding(horizontal = thumbPad),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = animatedOffsetX)
                    .size(width = thumbWidth, height = thumbBase)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * Compact 18dp x 14dp 4-bar animated equalizer drawn in warm amber when ambient sound is playing.
 * Collapses smoothly when not playing so no infinite animation runs while idle.
 */
@Composable
fun LiveAudioEqualizerGlyph(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = AppTheme.accentAmber
) {
    AnimatedVisibility(
        visible = isPlaying,
        modifier = modifier,
        enter = fadeIn(tween(180)) + expandHorizontally(tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(150)) + shrinkHorizontally(tween(180, easing = FastOutSlowInEasing))
    ) {
        val transition = rememberInfiniteTransition(label = "ambient_eq")
        val bar0 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(tween(370, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eq_0"
        )
        val bar1 by transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.30f,
            animationSpec = infiniteRepeatable(tween(430, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eq_1"
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.38f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eq_2"
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 0.22f,
            animationSpec = infiniteRepeatable(tween(350, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eq_3"
        )

        Canvas(modifier = Modifier.size(width = 18.dp, height = 14.dp)) {
            val heights = listOf(bar0, bar1, bar2, bar3)
            val barW = 2.6.dp.toPx()
            val gap = (size.width - barW * 4f) / 3f
            val corner = CornerRadius(barW / 2f, barW / 2f)
            heights.forEachIndexed { idx, fraction ->
                val h = (size.height * fraction).coerceAtLeast(barW)
                val x = idx * (barW + gap)
                val y = size.height - h
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barW, h),
                    cornerRadius = corner
                )
            }
        }
    }
}
