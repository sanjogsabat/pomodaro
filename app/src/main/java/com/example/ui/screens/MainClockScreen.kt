package com.example.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.haptics.TactileHaptics
import com.example.model.AmbientSound
import com.example.model.ClockTheme
import com.example.model.PomodoroPhase
import com.example.model.SoundMode
import com.example.model.TimerSettings
import com.example.model.TimerState
import com.example.ui.components.ActiveTickTransition
import com.example.ui.components.ImmersivePerimeterProgress
import com.example.ui.components.ImmersiveTransitionSpec
import com.example.ui.components.LiquidMotionSpecs
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.MinimalDigitalClock
import com.example.ui.components.RetroSplitFlapClock
import com.example.ui.components.RollingOdometerText
import com.example.ui.components.SignatureGlowRange
import com.example.ui.components.drawPrecisionRulerBar
import com.example.ui.components.drawSignatureDockShadow
import com.example.ui.components.immersiveSineInOut
import com.example.ui.components.liquidJellyPressBloom
import com.example.ui.components.liquidMotionEnergy
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberActiveTickTransition
import com.example.ui.components.rememberClockContentAspectRatio
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.components.rulerTargetActiveIndex
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MainClockScreen(
    timerState: TimerState,
    settings: TimerSettings,
    onUserTap: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onEnd: () -> Unit,
    onCycleSoundMode: () -> Unit,
    onToggleAutoAdvance: () -> Unit,
    onOpenThemeSelector: () -> Unit,
    onOpenSettings: () -> Unit,
    selectedTab: Int = 0,
    onSelectTab: (Int) -> Unit = {},
    onHapticFeedback: () -> Unit = {},
    immersiveProgressProvider: (() -> Float)? = null,
    onThemeButtonBoundsChanged: (Rect) -> Unit = {},
    hideThemeButtonForOverlay: Boolean = false
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current
    val isDimmed = timerState.isImmersiveDimmed

    // Local linear clock fallback when MainClockScreen is rendered standalone without a parent driver
    val fallbackAnimatable = remember { Animatable(if (isDimmed) 1f else 0f) }
    LaunchedEffect(isDimmed, immersiveProgressProvider == null) {
        if (immersiveProgressProvider == null) {
            val target = if (isDimmed) 1f else 0f
            val remaining = abs(target - fallbackAnimatable.value)
            val durationMs = (remaining * ImmersiveTransitionSpec.DURATION_MS).toInt().coerceAtLeast(1)
            fallbackAnimatable.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
        }
    }

    val readImmersiveProgress by rememberUpdatedState(
        immersiveProgressProvider ?: { fallbackAnimatable.value }
    )
    val stableProgressProvider = remember { { readImmersiveProgress().coerceIn(0f, 1f) } }

    // Visibility gates computed via derivedStateOf so they flip only once per transition (zero per-frame recomposition)
    val showChrome by remember(isDimmed) {
        derivedStateOf {
            !isDimmed || (1f - immersiveSineInOut(0f, ImmersiveTransitionSpec.CHROME_END, stableProgressProvider())) > 0.01f
        }
    }
    // Single hoisted progress & active-bar transition shared by resting ruler bar and Stage 1 morph
    val animatedBarProgress by animateFloatAsState(
        targetValue = timerState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "session_tick_progress"
    )
    val rulerActiveTransition = rememberActiveTickTransition(
        targetIndex = rulerTargetActiveIndex(timerState.progress)
    )

    // Measure actual rendered heights of top bar and bottom controls (including insets & dock clearance)
    var measuredTopChromePx by remember(isLandscape) { mutableIntStateOf(0) }
    var measuredBottomChromePx by remember(isLandscape) { mutableIntStateOf(0) }

    // Capture exact local coordinates of the normal-mode tick strip using parent-relative localPositionOf
    // so coordinates are always accurate regardless of layout callback ordering or landscape rail animation.
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var sourceBarLeftPx by remember(isLandscape) { mutableFloatStateOf(0f) }
    var sourceBarRightPx by remember(isLandscape) { mutableFloatStateOf(0f) }
    var sourceBarCenterYPx by remember(isLandscape) { mutableFloatStateOf(0f) }

    val clockAspect = rememberClockContentAspectRatio(
        clockTheme = timerState.clockTheme,
        isLandscape = isLandscape
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .onGloballyPositioned { coords ->
                rootCoords = coords
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onUserTap
            )
            .testTag("main_clock_screen")
    ) {
        val screenW = maxWidth
        val screenH = maxHeight
        val isCompactWidth = screenW < 360.dp
        val isCompactHeight = if (isLandscape) screenH < 390.dp else screenH < 700.dp
        val isVeryCompact = minOf(screenW, screenH) < 360.dp

        // ------------------------------------------
        // 1. EXACT CHROME & FALLBACK BAR GEOMETRY (unchanged placement in portrait & landscape)
        // ------------------------------------------
        val fallbackTopDp = if (isLandscape) {
            if (isCompactHeight) 56.dp else 60.dp
        } else {
            if (isCompactHeight) 80.dp else 96.dp
        }
        val fallbackBottomDp = if (isLandscape) {
            if (isCompactHeight) 136.dp else 156.dp
        } else {
            if (isCompactHeight) 198.dp else 224.dp
        }

        val topChromeDp = if (measuredTopChromePx > 0) {
            with(density) { measuredTopChromePx.toDp() }
        } else {
            fallbackTopDp
        }
        val bottomChromeDp = if (measuredBottomChromePx > 0) {
            with(density) { measuredBottomChromePx.toDp() }
        } else {
            fallbackBottomDp
        }

        // Exact layout-derived fallback if the device rotated while already in immersive mode
        val hasMeasuredBar = sourceBarRightPx > sourceBarLeftPx && sourceBarCenterYPx > 0f
        val barContainerW = ((screenW - 32.dp) * (if (isLandscape) 0.52f else 0.78f)).coerceAtMost(320.dp)
        val effectiveBarLeftPx = if (hasMeasuredBar) sourceBarLeftPx else with(density) { ((screenW - barContainerW) / 2f).toPx() }
        val effectiveBarRightPx = if (hasMeasuredBar) sourceBarRightPx else with(density) { ((screenW + barContainerW) / 2f).toPx() }
        val effectiveBarCenterYPx = if (hasMeasuredBar) sourceBarCenterYPx else with(density) { (screenH - bottomChromeDp + 4.dp + 7.dp).toPx() }

        // ------------------------------------------
        // 2. IMMERSIVE PERIMETER PROGRESS BORDER & TWO-STAGE MORPH
        // Forward: normal bar glides straight down to bottom border -> expands outward along borders.
        // Reverse: perimeter shrinks back to bottom edge below clock -> floats straight up to normal slot.
        // ------------------------------------------
        ImmersivePerimeterProgress(
            isImmersive = isDimmed,
            progress = timerState.progress,
            barProgress = animatedBarProgress,
            rulerActiveTransition = rulerActiveTransition,
            phase = timerState.phase,
            insetPadding = if (isVeryCompact) 6.dp else 8.dp,
            stripeLength = if (isVeryCompact) 7.dp else 9.dp,
            stripeThickness = if (isVeryCompact) 2.dp else 2.5.dp,
            morphProgressProvider = stableProgressProvider,
            sourceBarLeftPx = effectiveBarLeftPx,
            sourceBarRightPx = effectiveBarRightPx,
            sourceBarCenterYPx = effectiveBarCenterYPx,
            drawRestingBar = hasMeasuredBar
        )

        // ------------------------------------------
        // 3. CLOCK GEOMETRY: EXACT REMAINING SPACE <-> 85% WHOLE SCREEN
        // ------------------------------------------
        val verticalGap = if (isCompactHeight) 10.dp else 16.dp
        val horizontalSidePad = when {
            isLandscape && isCompactHeight -> 18.dp
            isLandscape -> 28.dp
            isCompactWidth -> 14.dp
            else -> 20.dp
        }

        // Exact remaining rectangle in Normal mode (guaranteed zero overlap with any element)
        val remainingTop: Dp
        val remainingBottom: Dp
        val remainingH: Dp
        if (isLandscape) {
            val barTopFromChrome = screenH - bottomChromeDp + 4.dp
            val barTopDp = if (hasMeasuredBar) {
                minOf(barTopFromChrome, with(density) { sourceBarCenterYPx.toDp() } - 7.dp)
            } else {
                barTopFromChrome
            }
            val rawFreeH = (barTopDp - topChromeDp).coerceAtLeast(0.dp)
            val safeGap = if (rawFreeH >= verticalGap * 2 + 40.dp) {
                verticalGap
            } else {
                (rawFreeH * 0.14f).coerceIn(2.dp, verticalGap)
            }
            val bottomLimitDp = if (rawFreeH >= verticalGap * 2 + 40.dp) {
                minOf(screenH - bottomChromeDp, barTopDp)
            } else {
                barTopDp
            }
            val safeTop = topChromeDp + safeGap
            val safeBottom = (bottomLimitDp - safeGap).coerceAtLeast(safeTop)
            remainingTop = safeTop
            remainingBottom = safeBottom
            remainingH = (safeBottom - safeTop).coerceAtLeast(16.dp)
        } else {
            remainingTop = topChromeDp + verticalGap
            remainingBottom = (screenH - bottomChromeDp - verticalGap).coerceAtLeast(remainingTop + 60.dp)
            remainingH = (remainingBottom - remainingTop).coerceAtLeast(60.dp)
        }
        val remainingW = (screenW - horizontalSidePad * 2).coerceAtLeast(100.dp)
        val normalCenterY = (remainingTop + remainingBottom) / 2f

        val normalFillFactor = when {
            isLandscape && isCompactHeight -> 0.86f
            isLandscape -> 0.84f
            isCompactHeight -> 0.84f
            else -> 0.86f
        }
        val normalBoxW = remainingW * normalFillFactor
        val normalBoxH = remainingH * normalFillFactor

        val immersiveBoxW = screenW * 0.85f
        val immersiveBoxH = screenH * 0.85f
        val fullCenterY = screenH / 2f

        val safeAspect = clockAspect.coerceAtLeast(0.18f)
        val normalFitH = minOf(normalBoxH, normalBoxW / safeAspect)
        val immersiveFitH = minOf(immersiveBoxH, immersiveBoxW / safeAspect)
        val renderH = maxOf(normalFitH, immersiveFitH).coerceAtLeast(48.dp)
        val renderW = renderH * safeAspect

        val minNormalScale = if (isLandscape) 0.02f else 0.1f
        val normalScale = (normalFitH / renderH).coerceIn(minNormalScale, 1.0f)
        val immersiveScale = (immersiveFitH / renderH).coerceIn(0.1f, 1.0f)
        val normalOffsetYPx = with(density) { (normalCenterY - fullCenterY).toPx() }

        // Persistent Clock Layer (UNTOUCHED clock faces & exact resting placements, animated on GPU layer)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .requiredSize(width = renderW, height = renderH)
                .graphicsLayer {
                    val clockT = immersiveSineInOut(0f, ImmersiveTransitionSpec.CLOCK_END, stableProgressProvider())
                    val s = lerp(normalScale, immersiveScale, clockT)
                    scaleX = s
                    scaleY = s
                    translationY = lerp(normalOffsetYPx, 0f, clockT)
                },
            contentAlignment = Alignment.Center
        ) {
            ClockFaceContent(
                clockTheme = timerState.clockTheme,
                remainingSeconds = timerState.remainingSeconds,
                isLandscape = isLandscape,
                isDimmed = isDimmed,
                powerSaveEnabled = settings.powerSaveEnabled
            )
        }

        // ------------------------------------------
        // 3. TOP BAR OVERLAY (measured live, slides smoothly out in Immersive mode)
        // ------------------------------------------
        val headerButtonSize = when {
            isLandscape && isCompactHeight -> 36.dp
            isCompactWidth -> 36.dp
            else -> 40.dp
        }
        val headerStartPadding = if (isCompactWidth) 16.dp else 20.dp
        val headerEndPadding = if (isCompactWidth) 6.dp else 12.dp
        val headerTopPadding = when {
            isLandscape && isCompactHeight -> 4.dp
            isLandscape -> 8.dp
            isCompactHeight -> 8.dp
            else -> 14.dp
        }
        val focusTitleSize = if (isCompactWidth || (isLandscape && isCompactHeight)) 22.sp else 26.sp

        val chromeSlidePx = with(density) { 28.dp.toPx() }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged {
                    if (isLandscape) {
                        val minTopPx = with(density) { 40.dp.roundToPx() }
                        if (showChrome && it.height >= minTopPx) measuredTopChromePx = it.height
                    } else if (!isDimmed && stableProgressProvider() < 0.01f && it.height > 0) {
                        measuredTopChromePx = it.height
                    }
                }
                .statusBarsPadding()
                .padding(
                    top = headerTopPadding,
                    start = headerStartPadding,
                    end = headerEndPadding,
                    bottom = 4.dp
                )
                .graphicsLayer {
                    val chromeT = immersiveSineInOut(0f, ImmersiveTransitionSpec.CHROME_END, stableProgressProvider())
                    alpha = (1f - chromeT).coerceIn(0f, 1f)
                    translationY = -chromeSlidePx * chromeT
                }
        ) {
            if (showChrome) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Focus",
                        color = AppTheme.accentAmberDeep,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = focusTitleSize,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.testTag("focus_window_label")
                    )

                    Row(
                        // 48dp touch target around 40dp visual circle yields exact 8dp visual gap with zero overlap
                        horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 2.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TopBarButtons(
                            soundMode = timerState.soundMode,
                            ambientSound = settings.ambientSound,
                            autoAdvance = timerState.autoAdvance,
                            onCycleSoundMode = onCycleSoundMode,
                            onOpenThemeSelector = onOpenThemeSelector,
                            onOpenSettings = onOpenSettings,
                            onToggleAutoAdvance = onToggleAutoAdvance,
                            buttonSize = headerButtonSize,
                            touchTargetSize = 48.dp,
                            iconSize = if (isCompactWidth || (isLandscape && isCompactHeight)) 17.dp else 18.dp,
                            onThemeButtonBoundsChanged = onThemeButtonBoundsChanged,
                            hideThemeButtonForOverlay = hideThemeButtonForOverlay
                        )
                    }
                }
            }
        }

        // ------------------------------------------
        // 4. BOTTOM CONTROLS OVERLAY (measured live including precision tick bar & dock clearance)
        // Slides smoothly out in Immersive mode so clock centers on the WHOLE screen.
        // ------------------------------------------
        val bottomDockClearance = when {
            isLandscape && isCompactHeight -> 10.dp
            isLandscape -> 14.dp
            isCompactHeight -> 88.dp
            else -> 98.dp
        }
        val playButtonSize = if (isCompactHeight) 62.dp else 68.dp
        val statusToControlsGap = when {
            isLandscape && isCompactHeight -> 8.dp
            isLandscape -> 10.dp
            !timerState.hasStarted -> 12.dp
            else -> 14.dp
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged {
                    if (isLandscape) {
                        val minBottomPx = with(density) { 80.dp.roundToPx() }
                        if (showChrome && it.height >= minBottomPx) measuredBottomChromePx = it.height
                    } else if (!isDimmed && stableProgressProvider() < 0.01f && it.height > 0) {
                        measuredBottomChromePx = it.height
                    }
                }
                .navigationBarsPadding()
                .padding(
                    top = 4.dp,
                    bottom = bottomDockClearance,
                    start = 16.dp,
                    end = 16.dp
                )
                .graphicsLayer {
                    val chromeT = immersiveSineInOut(0f, ImmersiveTransitionSpec.CHROME_END, stableProgressProvider())
                    alpha = (1f - chromeT).coerceIn(0f, 1f)
                    translationY = chromeSlidePx * chromeT
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showChrome) {
                // Preserves exact 14.dp slot height and captures exact resting coordinates for the
                // single unified bar drawn inside ImmersivePerimeterProgress.
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (isLandscape) 0.52f else 0.78f)
                        .widthIn(max = 320.dp)
                        .height(14.dp)
                        .testTag("precision_tick_strip")
                        .onGloballyPositioned { coords ->
                            val parent = rootCoords
                            if (!isDimmed &&
                                stableProgressProvider() <= 0.001f &&
                                coords.size.width > 0 &&
                                parent != null &&
                                parent.isAttached &&
                                coords.isAttached
                            ) {
                                val localPos = parent.localPositionOf(coords, Offset.Zero)
                                sourceBarLeftPx = localPos.x
                                sourceBarRightPx = localPos.x + coords.size.width.toFloat()
                                sourceBarCenterYPx = localPos.y + coords.size.height.toFloat() / 2f
                            }
                        }
                ) {
                    // First-frame fallback strictly before resting coordinates are measured (e.g. initial open / rotation)
                    if (!hasMeasuredBar && !isDimmed) {
                        PrecisionSessionTickStrip(
                            progress = animatedBarProgress,
                            phase = timerState.phase,
                            activeTransition = rulerActiveTransition,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                TrackingStatusRow(
                    phase = timerState.phase,
                    currentSession = timerState.currentSession,
                    targetCompleted = timerState.completedPomodoros,
                    targetTotal = settings.longBreakInterval,
                    isRunning = timerState.isRunning,
                    isCompact = isCompactWidth || (isLandscape && isCompactHeight)
                )

                Spacer(modifier = Modifier.height(statusToControlsGap))

                BottomControlButtons(
                    hasStarted = timerState.hasStarted,
                    isRunning = timerState.isRunning,
                    isLandscape = isLandscape,
                    playButtonSize = playButtonSize,
                    onTogglePlayPause = onTogglePlayPause,
                    onBack = onBack,
                    onSkip = onSkip,
                    onEnd = onEnd
                )
            }
        }
    }
}

@Composable
private fun TopBarButtons(
    soundMode: SoundMode,
    ambientSound: AmbientSound,
    autoAdvance: Boolean,
    onCycleSoundMode: () -> Unit,
    onOpenThemeSelector: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleAutoAdvance: () -> Unit,
    buttonSize: Dp = 40.dp,
    touchTargetSize: Dp = 48.dp,
    iconSize: Dp = 18.dp,
    onThemeButtonBoundsChanged: (Rect) -> Unit = {},
    hideThemeButtonForOverlay: Boolean = false
) {
    val density = LocalDensity.current
    val touchInsetPx = with(density) { ((touchTargetSize - buttonSize) / 2f).coerceAtLeast(0.dp).toPx() }

    val soundIcon = when (soundMode) {
        SoundMode.VOLUME -> Icons.AutoMirrored.Filled.VolumeUp
        SoundMode.VIBRATE -> Icons.Default.Vibration
        SoundMode.SILENCE -> Icons.AutoMirrored.Filled.VolumeOff
    }
    val isSoundActive = ambientSound != AmbientSound.OFF || soundMode == SoundMode.VOLUME
    val soundTint by animateColorAsState(
        targetValue = if (isSoundActive) AppTheme.accentAmber else AppTheme.secondaryText,
        animationSpec = tween(200),
        label = "top_sound_tint"
    )
    val soundBorder by animateColorAsState(
        targetValue = if (isSoundActive) AppTheme.accentAmber.copy(alpha = 0.65f) else AppTheme.cardBorder,
        animationSpec = tween(200),
        label = "top_sound_border"
    )

    MatteGlassIconButton(
        icon = soundIcon,
        contentDescription = "Sound Mode: ${soundMode.label}",
        onClick = onCycleSoundMode,
        tint = soundTint,
        borderColor = soundBorder,
        backgroundColor = AppTheme.topBarButtonBg,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
        triggerHaptic = false,
        showActiveDot = isSoundActive,
        activeDotColor = AppTheme.accentAmber,
        pressedScale = 0.90f,
        pressExpandAmount = 0.10f,
        pressBloomPrimaryAlpha = 0.26f,
        pressBloomSecondaryAlpha = 0.15f,
        testTag = "sound_mode_button"
    )

    MatteGlassIconButton(
        icon = Icons.Default.Schedule,
        contentDescription = "Clock Theme",
        onClick = onOpenThemeSelector,
        tint = AppTheme.secondaryText,
        borderColor = AppTheme.cardBorder,
        backgroundColor = AppTheme.topBarButtonBg,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
        pressedScale = 0.90f,
        useLiquidTriggerPress = true,
        pressExpandAmount = 0.10f,
        pressBloomPrimaryColor = AppTheme.accentAmber,
        pressBloomSecondaryColor = AppTheme.accentCoral,
        pressBloomPrimaryAlpha = 0.26f,
        pressBloomSecondaryAlpha = 0.15f,
        testTag = "theme_button",
        modifier = Modifier
            .onGloballyPositioned { coords ->
                val raw = coords.boundsInRoot()
                if (raw.width > 0f && raw.height > 0f) {
                    val visualRect = Rect(
                        left = raw.left + touchInsetPx,
                        top = raw.top + touchInsetPx,
                        right = raw.right - touchInsetPx,
                        bottom = raw.bottom - touchInsetPx
                    )
                    onThemeButtonBoundsChanged(visualRect)
                }
            }
            .graphicsLayer {
                alpha = if (hideThemeButtonForOverlay) 0f else 1f
            }
    )

    MatteGlassIconButton(
        icon = Icons.Default.Settings,
        contentDescription = "Settings",
        onClick = onOpenSettings,
        tint = AppTheme.secondaryText,
        borderColor = AppTheme.cardBorder,
        backgroundColor = AppTheme.topBarButtonBg,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
        pressedScale = 0.90f,
        pressExpandAmount = 0.10f,
        pressBloomPrimaryAlpha = 0.26f,
        pressBloomSecondaryAlpha = 0.15f,
        testTag = "settings_button"
    )

    val autoAdvTint by animateColorAsState(
        targetValue = if (autoAdvance) AppTheme.accentAmber else AppTheme.secondaryText,
        animationSpec = tween(200),
        label = "top_auto_adv_tint"
    )
    val autoAdvBorder by animateColorAsState(
        targetValue = if (autoAdvance) AppTheme.accentAmber.copy(alpha = 0.65f) else AppTheme.cardBorder,
        animationSpec = tween(200),
        label = "top_auto_adv_border"
    )
    val autoAdvIcon = if (autoAdvance) Icons.Default.Repeat else Icons.Default.PanTool

    MatteGlassIconButton(
        icon = autoAdvIcon,
        contentDescription = if (autoAdvance) "Auto-Advance On" else "Auto-Advance Off",
        onClick = onToggleAutoAdvance,
        tint = autoAdvTint,
        borderColor = autoAdvBorder,
        backgroundColor = AppTheme.topBarButtonBg,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
        showActiveDot = autoAdvance,
        activeDotColor = AppTheme.accentAmber,
        pressedScale = 0.90f,
        pressExpandAmount = 0.10f,
        pressBloomPrimaryAlpha = 0.26f,
        pressBloomSecondaryAlpha = 0.15f,
        testTag = "auto_advance_button"
    )
}

@Composable
private fun ClockFaceContent(
    clockTheme: ClockTheme,
    remainingSeconds: Int,
    isLandscape: Boolean,
    isDimmed: Boolean,
    powerSaveEnabled: Boolean
) {
    AnimatedContent(
        targetState = clockTheme,
        contentAlignment = Alignment.Center,
        transitionSpec = {
            fadeIn(animationSpec = tween(280)) togetherWith fadeOut(animationSpec = tween(220))
        },
        label = "clock_face_crossfade"
    ) { theme ->
        if (theme == ClockTheme.RETRO_SPLIT_FLAP) {
            RetroSplitFlapClock(
                remainingSeconds = remainingSeconds,
                isLandscape = isLandscape,
                isDimmed = isDimmed,
                powerSaveEnabled = powerSaveEnabled
            )
        } else {
            MinimalDigitalClock(
                remainingSeconds = remainingSeconds,
                isLandscape = isLandscape,
                isDimmed = isDimmed,
                powerSaveEnabled = powerSaveEnabled,
                clockTheme = theme
            )
        }
    }
}

/**
 * Subtle horizontal Swiss-chrono tick strip representing real session elapsedFraction.
 * Visible only in normal (non-immersive) mode and fades smoothly with the rest of the HUD.
 */
@Composable
private fun PrecisionSessionTickStrip(
    progress: Float,
    phase: PomodoroPhase,
    modifier: Modifier = Modifier,
    tickCount: Int = ImmersiveTransitionSpec.RULER_TICK_COUNT,
    activeTransition: ActiveTickTransition? = null
) {
    val amber = AppTheme.accentAmber
    val coral = AppTheme.accentCoral
    val mutedTick = AppTheme.mutedTickColor
    val breakElapsedColor = AppTheme.primaryText

    Canvas(modifier = modifier) {
        drawPrecisionRulerBar(
            barLeft = 0f,
            barWidth = size.width,
            centerY = size.height / 2f,
            progress = progress,
            phase = phase,
            amber = amber,
            coral = coral,
            mutedTick = mutedTick,
            breakElapsedColor = breakElapsedColor,
            tickCount = tickCount,
            activeTransition = activeTransition
        )
    }
}

@Composable
private fun TrackingStatusRow(
    phase: PomodoroPhase,
    currentSession: Int,
    targetCompleted: Int,
    targetTotal: Int,
    isRunning: Boolean,
    isCompact: Boolean
) {
    val dotColor = if (phase == PomodoroPhase.FOCUS) AppTheme.accentCoral else AppTheme.primaryText
    val amber = AppTheme.accentAmber

    val pulseProgress = if (isRunning) {
        val infiniteTransition = rememberInfiniteTransition(label = "status_dot_pulse")
        val value by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_progress"
        )
        value
    } else {
        0f
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MatteGlassSurface(
            shape = CircleShape,
            modifier = Modifier.testTag("status_tracking_line")
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (isCompact) 12.dp else 14.dp,
                    vertical = if (isCompact) 6.dp else 8.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRunning) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .graphicsLayer {
                                    val s = 1f + pulseProgress * 1.1f
                                    scaleX = s
                                    scaleY = s
                                    this.alpha = (1f - pulseProgress) * 0.45f
                                }
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }

                RollingOdometerText(
                    text = "${phase.label} • Session #$currentSession • $targetCompleted/$targetTotal",
                    color = AppTheme.secondaryBodyText,
                    fontSize = if (isCompact) 11.sp else 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Detached LIVE micro-pill when timer is actively running
        AnimatedVisibility(
            visible = isRunning,
            enter = fadeIn(tween(180)) +
                expandHorizontally(spring(dampingRatio = 0.68f, stiffness = 380f)) +
                slideInHorizontally(spring(dampingRatio = 0.68f, stiffness = 380f)) { -it / 2 },
            exit = fadeOut(tween(140)) +
                shrinkHorizontally(tween(180, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 2 }
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AppTheme.cardBackground)
                    .border(1.dp, amber.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 6.dp)
                    .testTag("live_status_badge"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "LIVE",
                    color = amber,
                    style = TextStyle(
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun BottomControlButtons(
    hasStarted: Boolean,
    isRunning: Boolean,
    isLandscape: Boolean,
    playButtonSize: Dp,
    onTogglePlayPause: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onEnd: () -> Unit
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val easeOutExpo = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }
    val isExpanded = hasStarted

    // ------------------------------------------
    // 100% IDENTICAL SPRINGS & TIMING TO ThemeSelectorModal:
    // - Open: X leads (0.60f, 195f), Y lags (0.64f, 148f), ContentReveal (0.80f, 180f)
    // - Close: decisive X/Y suction (0.78f, 240f / 0.74f, 205f), 190ms clean content fade
    // - Zero recomposition per frame (State<Float> read strictly inside graphicsLayer / draw*)
    // ------------------------------------------
    val xState = animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = if (isExpanded) LiquidMotionSpecs.CardOpenX else LiquidMotionSpecs.CardCloseX,
        label = "controls_modal_x_progress"
    )
    val yState = animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = if (isExpanded) LiquidMotionSpecs.CardOpenY else LiquidMotionSpecs.CardCloseY,
        label = "controls_modal_y_progress"
    )
    val contentState = animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = if (isExpanded) {
            LiquidMotionSpecs.ContentReveal
        } else {
            tween(durationMillis = 190, easing = easeOutExpo)
        },
        label = "controls_modal_content_progress"
    )

    // Exact same luminous frosted orb swell & outer halo as ThemeSelectorModal (on BOTH Play and End!)
    val orbFlash = remember { Animatable(0f) }
    val orbScaleBounce = remember { Animatable(1f) }
    var firstRender by remember { mutableStateOf(true) }

    LaunchedEffect(isExpanded) {
        if (firstRender) {
            firstRender = false
        } else {
            launch {
                orbFlash.snapTo(if (isExpanded) 0.92f else 0.85f)
                orbFlash.animateTo(0f, tween(durationMillis = 440, easing = FastOutSlowInEasing))
            }
            launch {
                orbScaleBounce.snapTo(if (isExpanded) 1.30f else 1.24f)
                orbScaleBounce.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = 210f))
            }
        }
    }

    // Play/Pause icon cross-morph inside Slot 0 (read strictly inside graphicsLayer)
    val showPauseIcon = hasStarted && isRunning
    val iconCrossState = animateFloatAsState(
        targetValue = if (showPauseIcon) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 240f),
        label = "controls_play_pause_cross"
    )

    val pillModifier = if (isLandscape) {
        Modifier
            .fillMaxWidth(0.76f)
            .widthIn(max = 540.dp)
    } else {
        Modifier.fillMaxWidth(0.92f)
    }
    val pillGap = 10.dp
    val pillHeight = if (isLandscape) 48.dp else 52.dp
    val containerHeight = maxOf(playButtonSize, pillHeight)

    val amberAccent = AppTheme.accentAmber
    val coralAccent = AppTheme.accentCoral
    val glassTop = AppTheme.glassBorderTopColor
    val glassBottom = AppTheme.glassBorderBottomColor
    val peakRim = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.34f)
    val pillBgColor = AppTheme.controlPillBg
    val playBaseBg = AppTheme.topBarButtonBg

    Box(
        modifier = pillModifier.height(containerHeight),
        contentAlignment = Alignment.Center
    ) {
        // ------------------------------------------
        // 1. EXPANDED 4-PILL TRANSPORT BAR
        // Fixed final size measured ONCE -> 100% GPU graphicsLayer morph from center
        // with EXACT ThemeSelectorModal CardOpenX/Y & CardCloseX/Y springs!
        // ------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(pillHeight)
                .graphicsLayer {
                    val xRaw = xState.value
                    val yRaw = yState.value
                    val xClamped = xRaw.coerceIn(0f, 1f)
                    val yClamped = yRaw.coerceIn(0f, 1f)

                    // Identical asymmetric elastic stretch & decisive suction back into the center Play orb
                    scaleX = lerp(0.14f, 1.0f, xRaw).coerceAtLeast(0.05f)
                    scaleY = lerp(0.08f, 1.0f, yRaw).coerceAtLeast(0.05f)
                    alpha = (minOf(xClamped, yClamped) / 0.20f).coerceIn(0f, 1f)
                }
                .then(if (hasStarted) Modifier.testTag("active_controls_row") else Modifier),
            horizontalArrangement = Arrangement.spacedBy(pillGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val transportSpecs = listOf(
                0 to ("control_play_pause" to onTogglePlayPause),
                1 to ("control_back" to onBack),
                2 to ("control_skip" to onSkip),
                3 to ("control_end" to onEnd)
            )

            transportSpecs.forEach { (idx, action) ->
                val (tag, callback) = action
                val isPrimary = idx == 0
                val staggerStart = (idx * 0.042f).coerceAtMost(0.28f)
                val pillInteraction = remember { MutableInteractionSource() }
                val pillPhysics = rememberLiquidJellyPhysics()

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeight)
                        .graphicsLayer {
                            // Identical staggered reveal curve to ThemePreviewOption in ThemeSelectorModal
                            val c = contentState.value.coerceIn(0f, 1.08f)
                            val local = ((c - staggerStart) / (1f - staggerStart)).coerceIn(0f, 1.08f)
                            val localClamped = local.coerceIn(0f, 1f)
                            val tileScale = lerp(0.90f, 1.0f, local)
                            scaleX = tileScale
                            scaleY = tileScale
                            translationY = -8.dp.toPx() * (1f - local)
                            alpha = ((localClamped - 0.05f) / 0.65f).coerceIn(0f, 1f)
                        }
                        .liquidPressBloom(
                            interactionSource = pillInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            consumeDragInsideDetach = true,
                            externalPhysics = pillPhysics
                        )
                        .clip(CircleShape)
                        .background(pillBgColor)
                        .drawWithContent {
                            drawContent()
                            // Dynamic specular hairline rim catching light while morphing (identical to modal card)
                            val xClamped = xState.value.coerceIn(0f, 1f)
                            val yClamped = yState.value.coerceIn(0f, 1f)
                            val energy = maxOf(
                                liquidMotionEnergy(xClamped),
                                liquidMotionEnergy(yClamped),
                                (abs(xClamped - yClamped) * 1.9f).coerceIn(0f, 1f)
                            ).coerceIn(0f, 1f)
                            val corner = CornerRadius(size.height / 2f, size.height / 2f)
                            val restingTopRim = if (isPrimary) amberAccent.copy(alpha = 0.45f) else glassTop
                            val restingBottomRim = if (isPrimary) amberAccent.copy(alpha = 0.45f) else glassBottom
                            val activeTopRim = if (isPrimary) {
                                if (isLight) coralAccent.copy(alpha = 0.68f) else amberAccent.copy(alpha = 0.85f)
                            } else {
                                peakRim
                            }
                            val activeBottomRim = if (isPrimary) {
                                if (isLight) coralAccent.copy(alpha = 0.52f) else amberAccent.copy(alpha = 0.64f)
                            } else {
                                peakRim.copy(alpha = 0.14f)
                            }
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lerp(restingTopRim, activeTopRim, energy),
                                        lerp(restingBottomRim, activeBottomRim, energy)
                                    )
                                ),
                                cornerRadius = corner,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                        .testTag(tag)
                        .clickable(
                            enabled = hasStarted,
                            interactionSource = pillInteraction,
                            indication = null,
                            onClick = {
                                TactileHaptics.lightTick(view)
                                callback()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPrimary) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Resume",
                            tint = AppTheme.primaryText,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val t = iconCrossState.value.coerceIn(0f, 1f)
                                    val s = lerp(1f, 0.55f, t)
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = t * 45f
                                    alpha = (1f - t * 1.6f).coerceIn(0f, 1f)
                                }
                                .liquidPressContentTint(
                                    interactionSource = pillInteraction,
                                    physics = pillPhysics
                                )
                        )
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = "Pause",
                            tint = AppTheme.primaryText,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val t = iconCrossState.value.coerceIn(0f, 1f)
                                    val s = lerp(0.55f, 1f, t)
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = (1f - t) * -45f
                                    alpha = ((t - 0.30f) / 0.70f).coerceIn(0f, 1f)
                                }
                                .liquidPressContentTint(
                                    interactionSource = pillInteraction,
                                    physics = pillPhysics
                                )
                        )
                    } else {
                        val icon = when (idx) {
                            1 -> Icons.Default.SkipPrevious
                            2 -> Icons.Default.SkipNext
                            else -> Icons.Default.Stop
                        }
                        val label = when (idx) {
                            1 -> "Back"
                            2 -> "Skip"
                            else -> "End"
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = AppTheme.iconTint,
                            modifier = Modifier
                                .size(22.dp)
                                .liquidPressContentTint(
                                    interactionSource = pillInteraction,
                                    physics = pillPhysics
                                )
                        )
                    }
                }
            }
        }

        // ------------------------------------------
        // 2. CENTERED LUMINOUS PLAY ORB (Identical to ThemeSelectorModal's anchored + / × orb!)
        // Swells with bright frosted halo on BOTH Play launch and End return,
        // and fades cleanly as the 4-pill bar unfurls over it.
        // ------------------------------------------
        val playInteraction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .size(playButtonSize)
                .graphicsLayer {
                    val m = minOf(xState.value.coerceIn(0f, 1f), yState.value.coerceIn(0f, 1f))
                    val orbAlpha = (1f - (m / 0.25f)).coerceIn(0f, 1f)
                    alpha = orbAlpha
                },
            contentAlignment = Alignment.Center
        ) {
            // Physical circular matte-glass Play orb with unified jelly drag-pull physics,
            // dynamic stretched outer halo glow, and 3-layer 3D cast shadow
            Box(
                modifier = Modifier
                    .size(playButtonSize)
                    .liquidJellyPressBloom(
                        interactionSource = playInteraction,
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
                    .background(playBaseBg)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(amberAccent.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
                    .drawWithContent {
                        drawContent()
                        val baseBorder = amberAccent.copy(alpha = 0.45f)
                        val rimColor = lerp(
                            baseBorder,
                            if (isLight) coralAccent.copy(alpha = 0.68f) else amberAccent.copy(alpha = 0.85f),
                            orbFlash.value.coerceIn(0f, 1f) * 0.85f
                        )
                        drawCircle(
                            color = rimColor,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                    .testTag("initial_play_button")
                    .clickable(
                        enabled = !hasStarted,
                        interactionSource = playInteraction,
                        indication = null,
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onTogglePlayPause()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Start Timer",
                    tint = amberAccent,
                    modifier = Modifier.size(if (playButtonSize < 64.dp) 26.dp else 28.dp)
                )
            }
        }
    }
}
