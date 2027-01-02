package com.example.ui.components

import android.os.Build
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SemanticRed
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Single action row inside [LiquidAnchoredMenuOverlay].
 */
data class AnchoredMenuAction(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val isDestructive: Boolean = false,
    val enabled: Boolean = true,
    val subtitle: String? = null,
    val accentColor: Color? = null,
    val morphsInPlace: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Request payload hoisted to the screen root so the unblurred orb and popup card
 * render above the dimmed + blurred page content at the exact trigger pixel coordinates.
 */
data class AnchoredMenuRequest(
    val anchorId: String,
    val anchorBoundsInContainer: Rect,
    val actions: List<AnchoredMenuAction>,
    val menuTestTag: String
)

/**
 * Mutable reference holder for the root container's [LayoutCoordinates] so deeply nested
 * cards can compute pixel-exact anchor rects without forcing extra recompositions.
 */
@Stable
class AnchoredMenuContainerRef {
    var coordinates: LayoutCoordinates? = null

    fun boundsInContainer(child: LayoutCoordinates?): Rect {
        val root = coordinates
        if (root == null || child == null || !root.isAttached || !child.isAttached) {
            return Rect.Zero
        }
        return root.localBoundingBoxOf(child, clipBounds = false)
    }
}

val LocalAnchoredMenuContainer = compositionLocalOf<AnchoredMenuContainerRef?> { null }

/**
 * Provides the root [AnchoredMenuContainerRef] to descendants.
 */
@Composable
fun ProvideAnchoredMenuContainer(
    ref: AnchoredMenuContainerRef,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalAnchoredMenuContainer provides ref, content = content)
}

/**
 * Zero-recomposition GPU blur + dark scrim modifier applied to the underlying page content
 * whenever an anchored liquid-glass popup menu is open or animating closed.
 */
fun Modifier.anchoredMenuBackdropBlur(
    progressState: State<Float>,
    maxBlurDp: Float = 7f
): Modifier = this.graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val p = progressState.value.coerceIn(0f, 1f)
        val radiusPx = maxBlurDp.dp.toPx() * p
        renderEffect = if (radiusPx > 0.5f) {
            RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.DECAL)
                .asComposeRenderEffect()
        } else {
            null
        }
    }
}

/**
 * Reusable iOS 26–inspired Anchored Liquid-Glass Jelly Popup Overlay.
 *
 * - Runs all morphs strictly in GPU `graphicsLayer {}` / `drawBehind {}` / `drawWithContent {}`.
 * - Renders a smooth dimmed scrim over the blurred background.
 * - Pins an unblurred matte-glass circular orb at the exact anchor button coordinates,
 *   cross-morphing `MoreVert` (⋮) ↔ `Close` (×) with a luminous frosted flash & rubbery bounce.
 * - Expands a floating matte-glass menu card (`216.dp`, `RoundedCornerShape(22.dp)`) with
 *   asymmetric X/Y jelly stretch, translating smoothly from inside the orb into its separated
 *   slot just below (or flipped above when near the bottom edge).
 * - Every enabled menu row and the morphed `×` orb carry full resistant jelly physics.
 */
@Composable
fun LiquidAnchoredMenuOverlay(
    request: AnchoredMenuRequest,
    isOpen: Boolean,
    overlayProgress: State<Float>,
    xProgress: State<Float>,
    yProgress: State<Float>,
    contentProgress: State<Float>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isExpanded: Boolean = false,
    expandXProgress: State<Float>? = null,
    expandYProgress: State<Float>? = null,
    onDismissExpanded: () -> Unit = onDismiss,
    expandedContent: (@Composable (onClose: () -> Unit) -> Unit)? = null,
    isDeletingDismiss: Boolean = false
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val isLight = AppTheme.isLight
    val fallbackZero = remember { mutableFloatStateOf(0f) }
    val exState = expandXProgress ?: fallbackZero
    val eyState = expandYProgress ?: fallbackZero

    BackHandler(enabled = isOpen || isExpanded) {
        TactileHaptics.lightTick(view)
        if (isExpanded) {
            onDismissExpanded()
        } else {
            onDismiss()
        }
    }

    // Anchored orb luminous swell on open AND close (suppressed on destructive delete so orphan orb fades cleanly)
    val orbFlash = remember(request.anchorId) { Animatable(0f) }
    val orbScaleBounce = remember(request.anchorId) { Animatable(1f) }
    val orbIconAnim = remember(request.anchorId) { Animatable(0f) }
    val orbDeleteFade = remember(request.anchorId) { Animatable(1f) }
    val orbInteraction = remember(request.anchorId) { MutableInteractionSource() }
    val orbPhysics = rememberLiquidJellyPhysics()

    LaunchedEffect(isDeletingDismiss, request.anchorId) {
        if (isDeletingDismiss) {
            orbDeleteFade.animateTo(0f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
        } else if (isOpen) {
            orbDeleteFade.snapTo(1f)
        }
    }

    LaunchedEffect(isOpen, request.anchorId) {
        if (isDeletingDismiss && !isOpen) {
            orbFlash.snapTo(0f)
            return@LaunchedEffect
        }
        launch {
            orbIconAnim.animateTo(
                targetValue = if (isOpen) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 260f)
            )
        }
        launch {
            orbFlash.snapTo(if (isOpen) 0.92f else 0.82f)
            orbFlash.animateTo(0f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
        launch {
            orbScaleBounce.snapTo(if (isOpen) 1.28f else 1.20f)
            orbScaleBounce.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = 220f))
        }
    }

    val scrimMaxAlpha = if (isLight) 0.32f else 0.62f
    val cardBgColor = if (isLight) Color(0xF5FFFFFF) else Color(0xF218181D)
    val glassTop = AppTheme.glassBorderTopColor
    val glassBottom = AppTheme.glassBorderBottomColor
    val peakRim = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.34f)
    val orbBaseBg = AppTheme.elevatedSurfaceColor
    val orbBaseBorder = AppTheme.glassBorderTopColor
    val amberAccent = AppTheme.accentAmber
    val coralAccent = AppTheme.accentCoral

    val menuWidthDp = 216.dp
    val sideMarginPx = with(density) { 16.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val bottomSafePx = with(density) {
        val navPx = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx()
        val imePx = WindowInsets.ime.getBottom(density).toFloat()
        maxOf(navPx, imePx) + 18.dp.toPx()
    }
    val topSafePx = with(density) { 16.dp.toPx() }
    val orbVisualSizeDp = 40.dp
    val orbVisualSizePx = with(density) { orbVisualSizeDp.toPx() }
    val orbTouchSizeDp = 48.dp
    val orbTouchSizePx = with(density) { orbTouchSizeDp.toPx() }

    val estimatedRowHeightPx = with(density) { 54.dp.toPx() }
    val estimatedMenuHeightPx = with(density) { 16.dp.toPx() } + request.actions.size * estimatedRowHeightPx
    var measuredMenuHeightPx by remember(request.anchorId, request.actions.size) {
        mutableIntStateOf(estimatedMenuHeightPx.roundToInt())
    }
    val hasExpandedContent = expandedContent != null
    val estimatedExpandedHeightPx = with(density) { 560.dp.toPx() }
    var measuredExpandedHeightPx by remember(request.anchorId, hasExpandedContent) {
        mutableIntStateOf(estimatedExpandedHeightPx.roundToInt())
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        val fullWidthPx = constraints.maxWidth.toFloat()
        val fullHeightPx = constraints.maxHeight.toFloat()
        val menuWidthPx = with(density) { menuWidthDp.toPx() }
            .coerceAtMost((fullWidthPx - sideMarginPx * 2f).coerceAtLeast(with(density) { 168.dp.toPx() }))
        val resolvedMenuWidthDp = with(density) { menuWidthPx.toDp() }

        val expandedWidthPx = minOf(fullWidthPx * 0.92f, with(density) { 400.dp.toPx() })
            .coerceAtLeast(menuWidthPx)
        val expandedWidthDp = with(density) { expandedWidthPx.toDp() }
        val maxExpandedHeightPx = minOf(
            fullHeightPx * 0.86f,
            (fullHeightPx - topSafePx - bottomSafePx).coerceAtLeast(with(density) { 260.dp.toPx() })
        ).coerceAtLeast(with(density) { 260.dp.toPx() })
        val maxExpandedHeightDp = with(density) { maxExpandedHeightPx.toDp() }

        // 1. Silky GPU dim scrim directly behind the unblurred overlay layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = overlayProgress.value.coerceIn(0f, 1f)
                    if (p > 0.004f) {
                        drawRect(color = Color.Black.copy(alpha = scrimMaxAlpha * p))
                    }
                }
                .clickable(
                    enabled = isOpen,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        TactileHaptics.lightTick(view)
                        if (isExpanded) onDismissExpanded() else onDismiss()
                    }
                )
        )

        val anchor = request.anchorBoundsInContainer
        val anchorCenterX = if (anchor.width > 0f) anchor.center.x else (fullWidthPx - sideMarginPx - orbVisualSizePx * 0.5f)
        val anchorCenterY = if (anchor.height > 0f) anchor.center.y else (topSafePx + orbVisualSizePx * 0.5f)
        val anchorRight = if (anchor.width > 0f) anchor.right else (anchorCenterX + orbVisualSizePx * 0.5f)
        val anchorTop = if (anchor.height > 0f) anchor.top else (anchorCenterY - orbVisualSizePx * 0.5f)
        val anchorBottom = if (anchor.height > 0f) anchor.bottom else (anchorCenterY + orbVisualSizePx * 0.5f)

        val menuH = measuredMenuHeightPx.toFloat().coerceAtLeast(estimatedMenuHeightPx * 0.6f)
        val spaceBelow = fullHeightPx - bottomSafePx - (anchorBottom + gapPx)
        val spaceAbove = (anchorTop - gapPx) - topSafePx
        val placeAbove = spaceBelow < menuH && spaceAbove > spaceBelow

        val targetLeftPx = (anchorRight - menuWidthPx)
            .coerceIn(sideMarginPx, (fullWidthPx - sideMarginPx - menuWidthPx).coerceAtLeast(sideMarginPx))
        val targetTopPx = if (placeAbove) {
            (anchorTop - menuH - gapPx).coerceAtLeast(topSafePx)
        } else {
            (anchorBottom + gapPx).coerceAtMost((fullHeightPx - bottomSafePx - menuH).coerceAtLeast(topSafePx))
        }

        // Expanded centered popup target rect
        val expandedH = measuredExpandedHeightPx.toFloat().coerceIn(menuH, maxExpandedHeightPx)
        val expandedLeftPx = (fullWidthPx - expandedWidthPx) * 0.5f
        val expandedTopPx = ((fullHeightPx - bottomSafePx + topSafePx - expandedH) * 0.5f)
            .coerceIn(topSafePx, (fullHeightPx - bottomSafePx - expandedH).coerceAtLeast(topSafePx))

        // Live morph interpolation values (CardOpenX / CardOpenY springs allow soft liquid overshoot)
        val exRaw = exState.value
        val eyRaw = eyState.value
        val exClamped = exRaw.coerceIn(0f, 1f)
        val eyClamped = eyRaw.coerceIn(0f, 1f)
        val rawMorphT = ((exClamped + eyClamped) * 0.5f).coerceIn(0f, 1f)
        val isMorphActive = expandedContent != null && (isExpanded || exRaw > 0.004f || eyRaw > 0.004f)
        val isExpandedSettled = isExpanded && exRaw >= 0.992f && eyRaw >= 0.992f

        val curLeftPx = lerp(targetLeftPx, expandedLeftPx, exRaw)
        val curTopPx = lerp(targetTopPx, expandedTopPx, eyRaw)
        val curWidthPx = lerp(menuWidthPx, expandedWidthPx, exRaw)
            .coerceAtLeast(with(density) { 48.dp.toPx() })
        val curHeightPx = lerp(menuH, expandedH, eyRaw)
            .coerceAtLeast(with(density) { 48.dp.toPx() })
        val curWidthDp = with(density) { curWidthPx.toDp() }
        val curHeightDp = with(density) { curHeightPx.toDp() }
        val curCornerDp = lerp(22f, 26f, rawMorphT).dp
        val curShape = RoundedCornerShape(curCornerDp)

        // Translation delta from the final separated card slot back toward the orb center
        val originOffsetX = anchorCenterX - (targetLeftPx + menuWidthPx)
        val originOffsetY = if (placeAbove) {
            anchorCenterY - (targetTopPx + menuH)
        } else {
            anchorCenterY - targetTopPx
        }

        // Cross-fade & blur phases matching WWDC25-2 Liquid Glass spec:
        // - Old menu rows: blur (6.dp * t), alpha 1->0, scale 1->0.92 over first 40%
        // - New Strict Lock content: unblur, alpha 0->1, scale 0.94->1 from 35%->100%
        val menuExitT = (rawMorphT / 0.40f).coerceIn(0f, 1f)
        val expandRevealT = ((rawMorphT - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val orbFade = (1f - (rawMorphT / 0.30f).coerceIn(0f, 1f)) * orbDeleteFade.value

        // 2. Morphing Matte-Glass Popup Container (unclipped outer shadow/rim + clipped inner cross-fade)
        Box(
            modifier = Modifier
                .offset { IntOffset(curLeftPx.roundToInt(), curTopPx.roundToInt()) }
                .then(
                    when {
                        isExpandedSettled -> Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 400.dp)
                            .wrapContentHeight()
                            .heightIn(max = maxExpandedHeightDp)
                        isMorphActive -> Modifier.size(width = curWidthDp, height = curHeightDp)
                        else -> Modifier.width(resolvedMenuWidthDp)
                    }
                )
                .graphicsLayer {
                    val xRaw = xProgress.value
                    val yRaw = yProgress.value
                    val xClamped = xRaw.coerceIn(0f, 1f)
                    val yClamped = yRaw.coerceIn(0f, 1f)
                    val ovClamped = overlayProgress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(
                        pivotFractionX = lerp(1f, 0.5f, rawMorphT),
                        pivotFractionY = lerp(if (placeAbove) 1f else 0f, 0.5f, rawMorphT)
                    )
                    scaleX = lerp(0.16f, 1.0f, xRaw).coerceAtLeast(0.05f)
                    scaleY = lerp(0.12f, 1.0f, yRaw).coerceAtLeast(0.05f)
                    translationX = originOffsetX * (1f - xRaw) * (1f - rawMorphT)
                    translationY = originOffsetY * (1f - yRaw) * (1f - rawMorphT)
                    alpha = minOf(
                        (minOf(xClamped, yClamped) / 0.18f).coerceIn(0f, 1f),
                        (ovClamped / 0.28f).coerceIn(0f, 1f)
                    )
                }
                .drawBehind {
                    val intensity = (0.72f * maxOf(xProgress.value, yProgress.value) * overlayProgress.value.coerceIn(0f, 1f))
                        .coerceIn(0f, 1f)
                    if (intensity > 0.01f) {
                        drawSignatureDockShadow(
                            left = 0f,
                            top = 0f,
                            width = size.width,
                            height = size.height,
                            cornerRadius = curCornerDp.toPx(),
                            intensity = intensity,
                            isLight = isLight
                        )
                    }
                }
                .background(cardBgColor, curShape)
                .drawWithContent {
                    drawContent()
                    val xClamped = xProgress.value.coerceIn(0f, 1f)
                    val yClamped = yProgress.value.coerceIn(0f, 1f)
                    val energy = maxOf(
                        liquidMotionEnergy(xClamped),
                        liquidMotionEnergy(yClamped),
                        liquidMotionEnergy(exClamped),
                        liquidMotionEnergy(eyClamped),
                        (abs(xClamped - yClamped) * 1.9f).coerceIn(0f, 1f),
                        (abs(exClamped - eyClamped) * 1.9f).coerceIn(0f, 1f)
                    ).coerceIn(0f, 1f)
                    val corner = CornerRadius(curCornerDp.toPx(), curCornerDp.toPx())
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                lerp(glassTop, peakRim, energy),
                                lerp(glassBottom, peakRim.copy(alpha = 0.14f), energy)
                            )
                        ),
                        cornerRadius = corner,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                .clickable(
                    enabled = isOpen,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* consume taps inside card */ }
                )
                .testTag(request.menuTestTag)
        ) {
            Box(
                modifier = when {
                    isExpandedSettled -> Modifier.fillMaxWidth().wrapContentHeight().clip(curShape)
                    isMorphActive -> Modifier.fillMaxSize().clip(curShape)
                    else -> Modifier.fillMaxWidth()
                }
            ) {
                // Layer A: Old Lock / Edit / Delete rows (blur + fade + subtle shrink during 0% -> 40%)
                if (menuExitT < 0.995f) {
                    Column(
                        modifier = Modifier
                            .then(
                                if (isMorphActive) {
                                    Modifier
                                        .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                                        .requiredWidth(resolvedMenuWidthDp)
                                        .align(Alignment.TopCenter)
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { sz ->
                                            if (sz.height > 0) {
                                                measuredMenuHeightPx = sz.height
                                            }
                                        }
                                }
                            )
                            .graphicsLayer {
                                alpha = 1f - menuExitT
                                val sc = lerp(1f, 0.92f, menuExitT)
                                scaleX = sc
                                scaleY = sc
                            }
                            .safeLiquidBlur(6.dp * menuExitT)
                            .padding(vertical = 6.dp)
                    ) {
                        request.actions.forEachIndexed { idx, action ->
                            AnchoredMenuOptionRow(
                                action = action,
                                index = idx,
                                placeAbove = placeAbove,
                                contentProgress = contentProgress,
                                isOpen = isOpen && !isExpanded && menuExitT < 0.05f,
                                onInvoke = {
                                    if (action.morphsInPlace) {
                                        action.onClick()
                                    } else {
                                        onDismiss()
                                        action.onClick()
                                    }
                                }
                            )
                            if (idx < request.actions.lastIndex) {
                                HorizontalDivider(
                                    color = AppTheme.hairlineDividerColor,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Layer B: Expanded Strict Lock content (unblur + fade + scale from 35% -> 100%)
                // Measured with unbounded height first so the 3-dot menu's short height NEVER clamps Strict Lock.
                if (expandedContent != null) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (isExpandedSettled) {
                                    Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight()
                                        .heightIn(max = maxExpandedHeightDp)
                                } else {
                                    Modifier
                                        .wrapContentHeight(align = Alignment.CenterVertically, unbounded = true)
                                        .requiredWidth(expandedWidthDp)
                                        .heightIn(max = maxExpandedHeightDp)
                                        .align(Alignment.Center)
                                }
                            )
                            .onSizeChanged { sz ->
                                if (sz.height > 0) {
                                    measuredExpandedHeightPx = sz.height
                                }
                            }
                            .graphicsLayer {
                                alpha = expandRevealT
                                val sc = lerp(0.94f, 1f, expandRevealT)
                                scaleX = sc
                                scaleY = sc
                            }
                            .safeLiquidBlur(6.dp * (1f - expandRevealT))
                    ) {
                        expandedContent(onDismissExpanded)
                    }
                }
            }
        }

        // 3. Anchored Luminous Frosted Glass Orb (⋮ <-> ×) pinned at exact anchor center
        val orbLeftPx = anchorCenterX - orbTouchSizePx * 0.5f
        val orbTopPx = anchorCenterY - orbTouchSizePx * 0.5f

        if (orbFade > 0.01f) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(orbLeftPx.roundToInt(), orbTopPx.roundToInt()) }
                    .size(orbTouchSizeDp)
                    .zIndex(if (orbPhysics.isElevated) 3f else 2f)
                    .graphicsLayer {
                        alpha = orbFade
                        val sc = lerp(0.72f, 1f, orbFade)
                        scaleX = sc
                        scaleY = sc
                    }
                    .clickable(
                        enabled = isOpen && !isExpanded,
                        interactionSource = orbInteraction,
                        indication = null,
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        }
                    )
                    .testTag("${request.menuTestTag}_close_orb"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(orbVisualSizeDp)
                        .liquidJellyPressBloom(
                            interactionSource = orbInteraction,
                            shape = CircleShape,
                            expandAmount = 0.14f,
                            primaryGlowColor = amberAccent,
                            secondaryGlowColor = coralAccent,
                            whiteAlpha = if (isLight) 0.34f else 0.48f,
                            amberAlpha = if (isLight) 0.16f else 0.24f,
                            consumeDragInsideDetach = true,
                            enableStretch = true,
                            extraGlowProvider = { orbFlash.value },
                            extraScaleProvider = { orbScaleBounce.value },
                            externalPhysics = orbPhysics
                        )
                        .background(orbBaseBg, CircleShape)
                        .drawWithContent {
                            drawContent()
                            val openFactor = orbIconAnim.value.coerceIn(0f, 1f)
                            val activeBorder = lerp(orbBaseBorder, amberAccent.copy(alpha = 0.65f), openFactor)
                            val rimColor = lerp(
                                activeBorder,
                                if (isLight) coralAccent.copy(alpha = 0.68f) else amberAccent.copy(alpha = 0.85f),
                                orbFlash.value.coerceIn(0f, 1f) * 0.85f
                            )
                            drawCircle(
                                color = rimColor,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options",
                        tint = AppTheme.secondaryText,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                val t = orbIconAnim.value.coerceIn(0f, 1f)
                                rotationZ = t * 90f
                                val s = lerp(1f, 0.55f, t)
                                scaleX = s
                                scaleY = s
                                alpha = (1f - t * 1.6f).coerceIn(0f, 1f)
                            }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close menu",
                        tint = amberAccent,
                        modifier = Modifier
                            .size(19.dp)
                            .graphicsLayer {
                                val t = orbIconAnim.value.coerceIn(0f, 1f)
                                rotationZ = (1f - t) * -90f
                                val s = lerp(0.55f, 1f, t)
                                scaleX = s
                                scaleY = s
                                alpha = ((t - 0.30f) / 0.70f).coerceIn(0f, 1f)
                            }
                            .liquidPressContentTint(
                                interactionSource = orbInteraction,
                                activeColor = if (isLight) coralAccent else Color.White,
                                physics = orbPhysics
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun AnchoredMenuOptionRow(
    action: AnchoredMenuAction,
    index: Int,
    placeAbove: Boolean,
    contentProgress: State<Float>,
    isOpen: Boolean,
    onInvoke: () -> Unit
) {
    val view = LocalView.current
    val rowInteraction = remember(action.testTag) { MutableInteractionSource() }
    val rowPhysics = rememberLiquidJellyPhysics()
    val stagger = (index * 0.045f).coerceAtMost(0.22f)

    val resolvedPrimaryGlow = when {
        action.isDestructive -> SemanticRed
        action.accentColor != null -> action.accentColor
        else -> AppTheme.accentAmber
    }
    val resolvedSecondaryGlow = when {
        action.isDestructive -> AppTheme.accentCoral
        else -> AppTheme.accentCoral
    }
    val resolvedIconTint = when {
        !action.enabled -> AppTheme.secondaryText.copy(alpha = 0.5f)
        action.isDestructive -> SemanticRed
        action.accentColor != null -> action.accentColor
        else -> AppTheme.primaryText
    }
    val resolvedBadgeBg = when {
        !action.enabled -> AppTheme.iconBadgeBg.copy(alpha = 0.5f)
        action.isDestructive -> SemanticRed.copy(alpha = 0.16f)
        action.accentColor != null -> action.accentColor.copy(alpha = 0.14f)
        else -> AppTheme.iconBadgeBg
    }
    val resolvedLabelColor = when {
        !action.enabled -> AppTheme.secondaryText.copy(alpha = 0.5f)
        action.isDestructive -> SemanticRed
        else -> AppTheme.primaryText
    }
    val activeTint = if (action.isDestructive) SemanticRed else (action.accentColor ?: AppTheme.accentAmber)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .zIndex(if (rowPhysics.isElevated) 2f else 0f)
            .graphicsLayer {
                val reveal = ((contentProgress.value - stagger) / (1f - stagger).coerceAtLeast(0.2f))
                    .coerceIn(0f, 1f)
                alpha = reveal * (if (action.enabled) 1f else 0.55f)
                val sc = 0.92f + 0.08f * reveal
                scaleX = sc
                scaleY = sc
                val shift = 6.dp.toPx() * (1f - reveal)
                translationY = if (placeAbove) shift else -shift
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidPressBloom(
                    interactionSource = rowInteraction,
                    shape = RoundedCornerShape(14.dp),
                    expandAmount = 0.055f,
                    enableStretch = action.enabled,
                    enabled = action.enabled,
                    primaryGlowColor = resolvedPrimaryGlow,
                    secondaryGlowColor = resolvedSecondaryGlow,
                    shadowCornerRadius = 14.dp,
                    consumeDragInsideDetach = action.enabled,
                    externalPhysics = rowPhysics
                )
                .clickable(
                    enabled = isOpen && action.enabled,
                    interactionSource = rowInteraction,
                    indication = null
                ) {
                    if (action.isDestructive) {
                        TactileHaptics.heavyClick(view)
                    } else {
                        TactileHaptics.lightTick(view)
                    }
                    onInvoke()
                }
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag(action.testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(resolvedBadgeBg, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    tint = resolvedIconTint,
                    modifier = Modifier
                        .size(16.dp)
                        .liquidPressContentTint(
                            interactionSource = rowInteraction,
                            activeColor = activeTint,
                            enabled = action.enabled,
                            physics = rowPhysics
                        )
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = action.label,
                    color = resolvedLabelColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.liquidPressContentTint(
                        interactionSource = rowInteraction,
                        activeColor = activeTint,
                        enabled = action.enabled,
                        physics = rowPhysics
                    )
                )
                if (!action.subtitle.isNullOrBlank()) {
                    Text(
                        text = action.subtitle,
                        color = AppTheme.secondaryText.copy(alpha = if (action.enabled) 0.9f else 0.5f),
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (action.enabled) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = AppTheme.secondaryText,
                    modifier = Modifier
                        .size(18.dp)
                        .liquidPressContentTint(
                            interactionSource = rowInteraction,
                            activeColor = activeTint,
                            enabled = action.enabled,
                            physics = rowPhysics
                        )
                )
            }
        }
    }
}
