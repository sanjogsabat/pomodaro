package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import com.example.ui.theme.AppTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos

/**
 * 2D BOTTOM DOCK & TRANSLUCENT MAGNIFIER SLIDER
 *
 * Layer 1 (Bottom, z-10): Dark flat 2D capsule (64dp height, 250dp width, #18181C)
 * Layer 2 (Middle, z-20): Clean 2D white translucent slider pill (#FFFFFF @ 15% opacity, enlarged 82dp x 58dp)
 * Layer 3 (Top, z-30): Single row of 2D icons with partial glow reveal:
 *   - The icon renders in dim 2D white (0x99FFFFFF) when outside the slider.
 *   - As the slider contacts and sweeps across the icon, the exact slice inside the slider
 *     renders in bright pure white (0xFFFFFFFF) using single-pass clipRect.
 *   - Zero duplicate composables, zero ghosting, and zero double reflection.
 *   - Icon under the slider smoothly magnifies up to 1.42x with rubber ball spring physics.
 */
@Composable
fun MagnifierGlassBottomDock(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onHapticFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    dockProgress: Float = selectedTab.toFloat(),
    onDragProgress: (Float) -> Unit = {},
    onDragStateChanged: (Boolean) -> Unit = {},
    enabled: Boolean = true
) {
    val density = LocalDensity.current

    // Dock geometry
    val dockWidth = 250.dp
    val dockHeight = 64.dp
    val innerPadding = 5.dp
    val slotCount = 3
    val usableWidth = dockWidth - (innerPadding * 2) // 240.dp
    val slotWidth = usableWidth / slotCount // 80.dp

    // 2D Slider geometry (enlarged per user request)
    val sliderWidth = 82.dp
    val sliderHeight = 58.dp
    val iconSize = 26.dp

    val dockWidthPx = with(density) { dockWidth.toPx() }
    val dockHeightPx = with(density) { dockHeight.toPx() }
    val innerPaddingPx = with(density) { innerPadding.toPx() }
    val slotWidthPx = with(density) { slotWidth.toPx() }
    val baseSliderWidthPx = with(density) { sliderWidth.toPx() }
    val baseSliderHeightPx = with(density) { sliderHeight.toPx() }

    val baseLeftPx = innerPaddingPx + (slotWidthPx - baseSliderWidthPx) / 2f

    // State for interactive sliding & proximity
    var isSliding by remember { mutableStateOf(false) }
    var touchXOffsetPx by remember { mutableFloatStateOf(0f) }
    var lastHapticZone by remember { mutableIntStateOf(selectedTab) }

    // Calculate slot center positions relative to dock left:
    val slotCentersPx = remember(innerPaddingPx, slotWidthPx) {
        FloatArray(3) { index ->
            innerPaddingPx + (index + 0.5f) * slotWidthPx
        }
    }

    // Keep lastHapticZone updated when selectedTab changes externally
    LaunchedEffect(selectedTab) {
        if (!isSliding) {
            lastHapticZone = selectedTab
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled && isSliding) {
            isSliding = false
            onDragStateChanged(false)
        }
    }

    // Dynamic slider bounce expansion
    val sliderScale by animateFloatAsState(
        targetValue = if (isSliding) 1.15f else 1.0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "slider_bounce"
    )

    val dynamicSliderWidthDp = sliderWidth * sliderScale
    val dynamicSliderHeightDp = sliderHeight * sliderScale
    val dynamicSliderWidthPx = baseSliderWidthPx * sliderScale
    val dynamicSliderHeightPx = baseSliderHeightPx * sliderScale

    // Current slider center in pixels, derived from continuous dockProgress (0.0 .. 2.0)
    val currentSliderCenterPx = baseLeftPx + (dockProgress * slotWidthPx) + (baseSliderWidthPx / 2f)

    // Current top-left position of the dynamic slider
    val currentSliderLeftPx = currentSliderCenterPx - (dynamicSliderWidthPx / 2f)
    val currentSliderLeftDp = with(density) { currentSliderLeftPx.toDp() }

    // Calculate proximity-based scale for each icon (increased to 1.42f per user request)
    val iconScales = FloatArray(3) { index ->
        if (isSliding) {
            val dist = abs(currentSliderCenterPx - slotCentersPx[index])
            val radius = slotWidthPx * 1.10f
            if (dist < radius) {
                val proximity = (1f - (dist / radius)).coerceIn(0f, 1f)
                val smoothProximity = ((1f - cos(proximity * Math.PI.toFloat())) / 2f)
                1.0f + (0.42f * smoothProximity)
            } else {
                1.0f
            }
        } else {
            1.0f
        }
    }

    // Bouncy spring animation snapping icon scales back like a rubber ball
    val animScale0 by animateFloatAsState(
        targetValue = iconScales[0],
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "icon_scale_0"
    )
    val animScale1 by animateFloatAsState(
        targetValue = iconScales[1],
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "icon_scale_1"
    )
    val animScale2 by animateFloatAsState(
        targetValue = iconScales[2],
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "icon_scale_2"
    )

    val currentScales = listOf(animScale0, animScale1, animScale2)
    val tabIcons = listOf(
        Icons.Default.Schedule to "Focus Window",
        Icons.Default.TaskAlt to "Execution Window",
        Icons.Default.BarChart to "Insights Window"
    )

    // ==========================================
    // ROOT DOCK CAPSULE
    // ==========================================
    Box(
        modifier = modifier
            .size(width = dockWidth, height = dockHeight)
            // TOUCH & SLIDE GESTURES (Sliding haptics restored)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var isDragging = false
                    touchXOffsetPx = down.position.x
                    val rawDownLeftPx = touchXOffsetPx - (baseSliderWidthPx / 2f)
                    val startProgress = ((rawDownLeftPx - baseLeftPx) / slotWidthPx).coerceIn(0f, 2f)
                    val initialZone = kotlin.math.round(startProgress).toInt().coerceIn(0, 2)
                    lastHapticZone = initialZone

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break

                        if (!change.pressed) {
                            // Touch released / lifted
                            if (isDragging) {
                                val rawLeftPx = touchXOffsetPx - (baseSliderWidthPx / 2f)
                                val clampedProgress = ((rawLeftPx - baseLeftPx) / slotWidthPx).coerceIn(0f, 2f)
                                val finalZone = kotlin.math.round(clampedProgress).toInt().coerceIn(0, 2)
                                onDragStateChanged(false)
                                onSelectTab(finalZone)
                            } else {
                                // Tap event
                                val tapZone = ((down.position.x - innerPaddingPx) / slotWidthPx)
                                    .toInt()
                                    .coerceIn(0, 2)
                                if (tapZone == selectedTab) {
                                    onHapticFeedback()
                                }
                                onSelectTab(tapZone)
                            }
                            isSliding = false
                            break
                        } else {
                            // Pointer is moving
                            val dragDistance = abs(change.position.x - down.position.x)
                            if (!isDragging && dragDistance > viewConfiguration.touchSlop) {
                                isDragging = true
                                isSliding = true
                                onDragStateChanged(true)
                            }

                            if (isDragging) {
                                change.consume()
                                touchXOffsetPx = change.position.x
                                val rawLeftPx = touchXOffsetPx - (baseSliderWidthPx / 2f)
                                val clampedProgress = ((rawLeftPx - baseLeftPx) / slotWidthPx).coerceIn(0f, 2f)
                                onDragProgress(clampedProgress)

                                val currentZone = kotlin.math.round(clampedProgress).toInt().coerceIn(0, 2)
                                if (currentZone != lastHapticZone) {
                                    lastHapticZone = currentZone
                                    onHapticFeedback()
                                }
                            }
                        }
                    }
                }
            }
            .testTag("magnifier_glass_bottom_dock"),
        contentAlignment = Alignment.CenterStart
    ) {
        // ==========================================
        // LAYER 1: 2D BACKGROUND CAPSULE
        // ==========================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(AppTheme.dockCapsuleBg)
                .border(1.dp, AppTheme.cardBorder, CircleShape)
        )

        // ==========================================
        // LAYER 2: 2D FLAT TRANSLUCENT SLIDER PILL (Behind icons, zero glass/gloss)
        // ==========================================
        Box(
            modifier = Modifier
                .offset(x = currentSliderLeftDp, y = 0.dp)
                .size(width = dynamicSliderWidthDp, height = dynamicSliderHeightDp)
                .clip(CircleShape)
                .background(AppTheme.dockSliderBg)
                .testTag("magnifier_glass_slider_pill")
        )

        // ==========================================
        // LAYER 3: 2D WINDOW LOGOS / ICONS
        // Single row of icons with partial real-time glow:
        // - Portions outside the slider are dim 2D color.
        // - Portions inside the slider are pure bright color using single-pass clipRect.
        // ==========================================
        val unselectedTint = AppTheme.dockIconUnselected
        val selectedTint = AppTheme.dockIconSelected

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = innerPadding)
                .testTag("dock_icons_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabIcons.forEachIndexed { index, (icon, desc) ->
                val painter = rememberVectorPainter(icon)
                val scale = currentScales[index]

                Box(
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(iconSize)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .testTag("dock_icon_$index")
                    ) {
                        // 1. Draw full icon in standard dim 2D state
                        with(painter) {
                            draw(
                                size = size,
                                colorFilter = ColorFilter.tint(unselectedTint)
                            )
                        }

                        // 2. Compute the exact horizontal slice of this icon that lies inside the slider
                        val halfIconWidth = size.width / 2f
                        val sliderLeftInIcon = halfIconWidth + (currentSliderLeftPx - slotCentersPx[index])
                        val sliderRightInIcon = halfIconWidth + (currentSliderLeftPx + dynamicSliderWidthPx - slotCentersPx[index])
                        val clipLeft = sliderLeftInIcon.coerceIn(0f, size.width)
                        val clipRight = sliderRightInIcon.coerceIn(0f, size.width)

                        // 3. Draw pure bright white/black icon ONLY for the slice inside the slider pill
                        if (clipRight > clipLeft) {
                            clipRect(left = clipLeft, top = 0f, right = clipRight, bottom = size.height) {
                                with(painter) {
                                    draw(
                                        size = size,
                                        colorFilter = ColorFilter.tint(selectedTint)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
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

    Box(
        modifier = modifier
            .size(width = railWidth, height = railHeight)
            .clip(CircleShape)
            .background(AppTheme.dockCapsuleBg)
            .border(1.dp, AppTheme.cardBorder, CircleShape)
            .testTag("landscape_vertical_dock_rail"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Active circular sliding highlight
        Box(
            modifier = Modifier
                .offset(y = animatedIndicatorY)
                .size(slotSize)
                .clip(CircleShape)
                .background(AppTheme.dockSliderBg)
                .testTag("landscape_dock_active_highlight")
        )

        // Vertical stack of 3 navigation icons (each meets 48.dp minimum touch target)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(slotGap)
        ) {
            tabIcons.forEachIndexed { index, (icon, desc) ->
                val isSelected = safeSelectedTab == index
                val iconTint = if (isSelected) AppTheme.dockIconSelected else AppTheme.dockIconUnselected
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                    label = "vertical_rail_icon_scale_$index"
                )

                Box(
                    modifier = Modifier
                        .size(slotSize)
                        .clip(CircleShape)
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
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
                    )
                }
            }
        }
    }
}

