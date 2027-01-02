package com.example.ui.screens

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.haptics.TactileHaptics
import com.example.model.ClockTheme
import com.example.ui.components.EditorialDidoneRow
import com.example.ui.components.LdMonoRow
import com.example.ui.components.LiquidMotionSpecs
import com.example.ui.components.SevenSegmentRow
import com.example.ui.components.SignatureGlowRange
import com.example.ui.components.TtfClockRow
import com.example.ui.components.drawSignatureDockShadow
import com.example.ui.components.drawSignatureOuterGlow
import com.example.ui.components.liquidJellyPressBloom
import com.example.ui.components.liquidMotionEnergy
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.components.rememberWideTechnoMetrics
import com.example.ui.components.rememberWoodwardMetrics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SplitFlapBottomHalf
import com.example.ui.theme.SplitFlapCrease
import com.example.ui.theme.SplitFlapTopBorder
import com.example.ui.theme.SplitFlapTopHalf
import com.example.ui.theme.TextPrimaryWhite
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * iOS Liquid Glass–inspired Theme Selector overlay:
 * - Zero per-frame recomposition and zero relayout (all springs read inside graphicsLayer / drawBehind).
 * - The circular Theme button stays EXACTLY pinned at [anchorBounds] and illuminates into a luminous
 *   frosted-glass orb while cross-rotating Clock <-> ×.
 * - The floating dark-glass card unfolds smoothly downward out from the anchor orb with asymmetric
 *   elastic X/Y springs and subtle specular rim light, then sucks cleanly right back into it on close.
 */
@Composable
fun ThemeSelectorModal(
    selectedTheme: ClockTheme,
    onSelectTheme: (ClockTheme) -> Unit,
    onDismiss: () -> Unit,
    isOpen: Boolean = true,
    anchorBounds: Rect? = null,
    xProgressState: State<Float>? = null,
    yProgressState: State<Float>? = null,
    contentProgressState: State<Float>? = null
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isLight = AppTheme.isLight

    BackHandler(enabled = isOpen) {
        TactileHaptics.lightTick(view)
        onDismiss()
    }

    // Standalone fallback states if ever rendered outside PomodoroApp
    val fallbackOne = remember { mutableStateOf(1f) }
    val xState = xProgressState ?: fallbackOne
    val yState = yProgressState ?: fallbackOne
    val contentState = contentProgressState ?: fallbackOne

    // Anchored orb luminous swell on open AND close (matches the bright frosted + / × orb in reference)
    val orbFlash = remember { Animatable(0f) }
    val orbScaleBounce = remember { Animatable(1f) }
    val orbIconAnim = remember { Animatable(if (xProgressState == null) 1f else 0f) }
    val closeInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(isOpen) {
        launch {
            orbIconAnim.animateTo(
                targetValue = if (isOpen) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 240f)
            )
        }
        launch {
            orbFlash.snapTo(if (isOpen) 0.92f else 0.85f)
            orbFlash.animateTo(0f, tween(durationMillis = 440, easing = FastOutSlowInEasing))
        }
        launch {
            orbScaleBounce.snapTo(if (isOpen) 1.30f else 1.24f)
            orbScaleBounce.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = 210f))
        }
    }

    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }

    val statusTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val navBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
    val cutoutLeftPx = with(density) { cutoutPadding.calculateLeftPadding(LayoutDirection.Ltr).toPx() }
    val cutoutRightPx = with(density) { cutoutPadding.calculateRightPadding(LayoutDirection.Ltr).toPx() }

    val scrimMaxAlpha = if (isLight) 0.36f else 0.62f
    val cardBgColor = if (isLight) {
        AppTheme.elevatedSurfaceColor.copy(alpha = 0.97f)
    } else {
        Color(0xFF131316).copy(alpha = 0.96f)
    }
    val glassTop = AppTheme.glassBorderTopColor
    val glassBottom = AppTheme.glassBorderBottomColor
    val peakRim = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.34f)
    val orbBaseBg = AppTheme.topBarButtonBg
    val orbBaseBorder = AppTheme.cardBorder
    val amberAccent = AppTheme.accentAmber
    val coralAccent = AppTheme.accentCoral

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayOrigin = coords.positionInRoot()
            }
    ) {
        val fullWidthPx = constraints.maxWidth.toFloat()
        val fullHeightPx = constraints.maxHeight.toFloat()

        // 1. Silky GPU Scrim (zero recomposition per frame)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val c = contentState.value.coerceIn(0f, 1f)
                    if (c > 0.004f) {
                        drawRect(color = Color.Black.copy(alpha = scrimMaxAlpha * c))
                    }
                }
                .clickable(
                    enabled = isOpen,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onDismiss()
                    }
                )
        )

        // Exact anchor rect matching the resting top-right circular Theme button
        val fallbackSizePx = with(density) { (if (isLandscape && maxHeight < 390.dp) 36.dp else 40.dp).toPx() }
        val fallbackRightPx = fullWidthPx - cutoutRightPx - with(density) { 64.dp.toPx() }
        val fallbackTopPx = statusTopPx + with(density) { (if (isLandscape) 12.dp else 18.dp).toPx() }
        val resolvedAnchor = remember(anchorBounds, overlayOrigin, fallbackRightPx, fallbackTopPx, fallbackSizePx) {
            if (anchorBounds != null && anchorBounds.width > 1f && anchorBounds.height > 1f) {
                anchorBounds.translate(-overlayOrigin)
            } else {
                Rect(
                    left = fallbackRightPx - fallbackSizePx,
                    top = fallbackTopPx,
                    right = fallbackRightPx,
                    bottom = fallbackTopPx + fallbackSizePx
                )
            }
        }

        // Fixed target card bounds (measured ONCE -> ZERO layout passes during animation!)
        val sideMarginPx = with(density) { (if (isLandscape) 28.dp else 16.dp).toPx() }
        val safeLeft = cutoutLeftPx + sideMarginPx
        val safeRight = fullWidthPx - cutoutRightPx - sideMarginPx
        val availableW = (safeRight - safeLeft).coerceAtLeast(with(density) { 260.dp.toPx() })

        val targetWidthPx = if (isLandscape) {
            minOf(availableW * 0.84f, with(density) { 620.dp.toPx() })
        } else {
            minOf(availableW, with(density) { 416.dp.toPx() })
        }

        val minTopPx = resolvedAnchor.bottom + with(density) { (if (isLandscape) 10.dp else 14.dp).toPx() }
        val maxBottomPx = fullHeightPx - navBottomPx - with(density) { (if (isLandscape) 14.dp else 28.dp).toPx() }
        val availableH = (maxBottomPx - minTopPx).coerceAtLeast(with(density) { 220.dp.toPx() })

        val desiredHeightPx = if (isLandscape) {
            with(density) { 336.dp.toPx() }
        } else {
            with(density) { 528.dp.toPx() }
        }
        val targetHeightPx = minOf(availableH, desiredHeightPx)

        val targetLeftPx = (safeLeft + safeRight - targetWidthPx) / 2f
        val targetTopPx = minTopPx.coerceAtMost(maxBottomPx - targetHeightPx)

        val targetWidthDp = with(density) { targetWidthPx.toDp() }
        val targetHeightDp = with(density) { targetHeightPx.toDp() }

        // TransformOrigin points directly into the horizontal center of the anchor orb & card top edge
        // so the floating glass card literally unfurls from and sucks back into the glowing orb!
        val pivotFractionX = ((resolvedAnchor.center.x - targetLeftPx) / targetWidthPx).coerceIn(0.08f, 0.94f)
        val slideOffsetPx = with(density) { 26.dp.toPx() }
        val cardShape = RoundedCornerShape(28.dp)

        // 2. Floating Matte-Glass Theme Selector Card (100% GPU graphicsLayer morph!)
        Box(
            modifier = Modifier
                .offset { IntOffset(targetLeftPx.roundToInt(), targetTopPx.roundToInt()) }
                .size(width = targetWidthDp, height = targetHeightDp)
                .graphicsLayer {
                    val xRaw = xState.value
                    val yRaw = yState.value
                    val xClamped = xRaw.coerceIn(0f, 1f)
                    val yClamped = yRaw.coerceIn(0f, 1f)

                    transformOrigin = TransformOrigin(pivotFractionX, 0f)
                    // Asymmetric elastic stretch: X leads on open, Y follows like thick liquid glass
                    scaleX = lerp(0.14f, 1.0f, xRaw).coerceAtLeast(0.05f)
                    scaleY = lerp(0.08f, 1.0f, yRaw).coerceAtLeast(0.05f)
                    translationY = -slideOffsetPx * (1f - yRaw)
                    alpha = (minOf(xClamped, yClamped) / 0.20f).coerceIn(0f, 1f)
                }
                .background(cardBgColor, cardShape)
                .drawWithContent {
                    drawContent()
                    // Dynamic specular hairline rim catching light as the glass stretches
                    val xClamped = xState.value.coerceIn(0f, 1f)
                    val yClamped = yState.value.coerceIn(0f, 1f)
                    val energy = maxOf(
                        liquidMotionEnergy(xClamped),
                        liquidMotionEnergy(yClamped),
                        (abs(xClamped - yClamped) * 1.9f).coerceIn(0f, 1f)
                    ).coerceIn(0f, 1f)
                    val corner = CornerRadius(28.dp.toPx(), 28.dp.toPx())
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
                .testTag("theme_selector_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 18.dp)
            ) {
                // Header with subtle GPU glide
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp)
                        .graphicsLayer {
                            val c = contentState.value.coerceIn(0f, 1.05f)
                            val reveal = ((c - 0.08f) / 0.65f).coerceIn(0f, 1f)
                            alpha = reveal
                            translationY = -10.dp.toPx() * (1f - c)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Clock Face Theme",
                        color = AppTheme.accentAmberDeep,
                        fontSize = 18.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ClockTheme.entries.size} styles",
                        color = AppTheme.secondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Scrollable Theme Preview List (Portrait) or 2-Column Grid (Landscape)
                // Horizontal padding placed after verticalScroll so pressed card halos never clip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isLandscape) {
                        val pairs = ClockTheme.entries.chunked(2)
                        pairs.forEachIndexed { rowIdx, rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEachIndexed { colIdx, theme ->
                                    val idx = rowIdx * 2 + colIdx
                                    ThemePreviewOption(
                                        theme = theme,
                                        isSelected = selectedTheme == theme,
                                        isCompact = true,
                                        itemIndex = idx,
                                        contentState = contentState,
                                        onClick = {
                                            TactileHaptics.click(view)
                                            onSelectTheme(theme)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        ClockTheme.entries.forEachIndexed { idx, theme ->
                            ThemePreviewOption(
                                theme = theme,
                                isSelected = selectedTheme == theme,
                                isCompact = false,
                                itemIndex = idx,
                                contentState = contentState,
                                onClick = {
                                    TactileHaptics.click(view)
                                    onSelectTheme(theme)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. Anchored Luminous Frosted Glass Orb (Clock <-> ×)
        // Stays pixel-locked to the exact top-right Theme button position, matching the reference video!
        val orbSizeDp = with(density) { minOf(resolvedAnchor.width, resolvedAnchor.height).toDp() }
            .coerceAtLeast(36.dp)
        val orbTouchSizeDp = maxOf(orbSizeDp, 48.dp)
        val orbTouchInsetPx = with(density) { ((orbTouchSizeDp - orbSizeDp) / 2f).toPx() }
        val orbLeftPx = resolvedAnchor.left - orbTouchInsetPx
        val orbTopPx = resolvedAnchor.top - orbTouchInsetPx

        Box(
            modifier = Modifier
                .offset { IntOffset(orbLeftPx.roundToInt(), orbTopPx.roundToInt()) }
                .size(orbTouchSizeDp)
                .testTag("close_theme_modal")
                .clickable(
                    enabled = isOpen,
                    interactionSource = closeInteraction,
                    indication = null,
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onDismiss()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Physical circular glass orb with unified jelly drag-pull physics,
            // dynamic stretched outer halo glow, and 3-layer 3D cast shadow
            Box(
                modifier = Modifier
                    .size(orbSizeDp)
                    .liquidJellyPressBloom(
                        interactionSource = closeInteraction,
                        shape = CircleShape,
                        expandAmount = 0.14f,
                        primaryGlowColor = amberAccent,
                        secondaryGlowColor = coralAccent,
                        whiteAlpha = if (isLight) 0.34f else 0.48f,
                        amberAlpha = if (isLight) 0.16f else 0.24f,
                        consumeDragInsideDetach = true,
                        extraGlowProvider = { orbFlash.value },
                        extraScaleProvider = { orbScaleBounce.value }
                    )
                    .clip(CircleShape)
                    .background(orbBaseBg)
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
                    imageVector = Icons.Default.Schedule,
                    contentDescription = "Clock Theme",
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
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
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
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewOption(
    theme: ClockTheme,
    isSelected: Boolean,
    isCompact: Boolean,
    itemIndex: Int,
    contentState: State<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) AppTheme.accentAmberDeep else AppTheme.cardBorder
    val borderWidth = if (isSelected) 1.5.dp else 1.dp
    val shape = RoundedCornerShape(18.dp)

    val interactionSource = remember { MutableInteractionSource() }
    val cardPhysics = rememberLiquidJellyPhysics()
    val isLight = AppTheme.isLight
    val staggerStart = (itemIndex * 0.042f).coerceAtMost(0.28f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val c = contentState.value.coerceIn(0f, 1.08f)
                val local = ((c - staggerStart) / (1f - staggerStart)).coerceIn(0f, 1.08f)
                val localClamped = local.coerceIn(0f, 1f)
                val tileScale = lerp(0.90f, 1.0f, local)
                scaleX = tileScale
                scaleY = tileScale
                translationY = -12.dp.toPx() * (1f - local)
                alpha = ((localClamped - 0.05f) / 0.65f).coerceIn(0f, 1f)
            }
            .liquidPressBloom(
                interactionSource = interactionSource,
                shape = shape,
                expandAmount = 0.035f,
                shadowCornerRadius = 18.dp,
                consumeDragInsideDetach = false,
                enableStretch = true,
                externalPhysics = cardPhysics
            )
            .clip(shape)
            .background(
                if (isSelected) {
                    lerp(
                        if (isLight) AppTheme.background else Color(0xFF1A1A1F),
                        AppTheme.accentAmber,
                        if (isLight) 0.12f else 0.10f
                    )
                } else {
                    if (isLight) AppTheme.background else Color(0xFF1A1A1F)
                }
            )
            .border(borderWidth, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(if (isCompact) 12.dp else 13.dp)
            .testTag("theme_option_${theme.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val density = LocalDensity.current
            fun fixedSp(dpSize: Float) = with(density) { dpSize.dp.toSp() }
            val noFontPadStyle = remember {
                PlatformTextStyle(includeFontPadding = false)
            }

            Box(
                modifier = Modifier
                    .size(width = if (isCompact) 66.dp else 76.dp, height = if (isCompact) 46.dp else 52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .border(1.dp, Color(0xFF262626), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                when (theme) {
                    ClockTheme.MINIMAL -> {
                        Text(
                            text = "25:00",
                            color = TextPrimaryWhite,
                            fontSize = fixedSp(if (isCompact) 22f else 26f),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.W100,
                            letterSpacing = fixedSp(-1.0f),
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(platformStyle = noFontPadStyle),
                            modifier = Modifier.graphicsLayer { scaleY = 1.16f }
                        )
                    }
                    ClockTheme.RETRO_SPLIT_FLAP -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniFlap(char = '2')
                            MiniFlap(char = '5')
                        }
                    }
                    ClockTheme.SEVEN_SEGMENT -> {
                        SevenSegmentRow(
                            digits = "25:00",
                            heightDp = if (isCompact) 18f else 21f,
                            textColor = TextPrimaryWhite,
                            showColon = true
                        )
                    }
                    ClockTheme.LD_MONO -> {
                        LdMonoRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = if (isCompact) 18.dp else 21.dp,
                            spacingDp = 1.6.dp,
                            colonSpacing = 0.5.dp
                        )
                    }
                    ClockTheme.CONDENSED_TALL -> {
                        EditorialDidoneRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = if (isCompact) 22.dp else 25.dp,
                            spacingDp = 1.4.dp,
                            isThin = true,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 1.10f
                                scaleY = 0.90f
                            }
                        )
                    }
                    ClockTheme.WOODWARD_GOTHIC -> {
                        val metrics = rememberWoodwardMetrics()
                        val maxW = if (isCompact) 54f else 64f
                        val fitH = minOf(if (isCompact) 22f else 26f, maxW / metrics.rowAspectRatio("25:00"))
                        TtfClockRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = fitH.dp,
                            metrics = metrics
                        )
                    }
                    ClockTheme.WIDE_TECHNO -> {
                        val metrics = rememberWideTechnoMetrics()
                        val maxW = if (isCompact) 56f else 66f
                        val fitH = minOf(if (isCompact) 19f else 22f, maxW / metrics.rowAspectRatio("25:00"))
                        TtfClockRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = fitH.dp,
                            metrics = metrics,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 0.90f
                                scaleY = 1.44f
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(if (isCompact) 10.dp else 14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = theme.title,
                    color = AppTheme.primaryText,
                    fontSize = if (isCompact) 14.sp else 15.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.liquidPressContentTint(
                        interactionSource = interactionSource,
                        physics = cardPhysics
                    )
                )
                Text(
                    text = theme.subtitle,
                    color = AppTheme.secondaryText,
                    fontSize = if (isCompact) 11.sp else 12.sp,
                    lineHeight = 16.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 22.dp else 24.dp)
                        .clip(CircleShape)
                        .background(AppTheme.accentAmberDeep),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = AppTheme.primaryActionContent,
                        modifier = Modifier.size(if (isCompact) 13.dp else 15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniFlap(char: Char) {
    val density = LocalDensity.current
    val digitFontSize = with(density) { (29.33f * 0.74f).dp.toSp() }
    val digitLetterSpacing = with(density) { (-0.44f).dp.toSp() }
    val cornerShape = RoundedCornerShape(4.dp)

    Box(
        modifier = Modifier
            .width(20.dp)
            .aspectRatio(3f / 4.4f)
            .clip(cornerShape)
            .border(0.75.dp, SplitFlapTopBorder, cornerShape),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(SplitFlapTopHalf)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x0DFFFFFF),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SplitFlapCrease)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(SplitFlapBottomHalf)
            )
        }
        Text(
            text = char.toString(),
            color = TextPrimaryWhite,
            fontSize = digitFontSize,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.ExtraLight,
            textAlign = TextAlign.Center,
            letterSpacing = digitLetterSpacing,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            modifier = Modifier.graphicsLayer {
                scaleY = 1.12f
            }
        )
    }
}
