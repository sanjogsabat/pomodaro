package com.example.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.model.ClockTheme
import com.example.model.PomodoroPhase
import com.example.model.SoundMode
import com.example.model.TimerSettings
import com.example.model.TimerState
import com.example.ui.components.ImmersivePerimeterProgress
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassPillButton
import com.example.ui.components.MinimalDigitalClock
import com.example.ui.components.RetroSplitFlapClock
import com.example.ui.components.rememberClockContentAspectRatio
import com.example.ui.theme.AppTheme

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
    onHapticFeedback: () -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current

    // Synchronized 600ms smooth cubic-bezier easing across chrome and clock transition
    val smoothEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val isDimmed = timerState.isImmersiveDimmed

    // Single synchronized driver: 0f = normal mode (centered in remaining space), 1f = immersive mode (centered on whole screen at 90%)
    val immersiveProgress by animateFloatAsState(
        targetValue = if (isDimmed) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = smoothEasing),
        label = "immersive_progress"
    )

    val chromeAlpha = (1f - immersiveProgress).coerceIn(0f, 1f)
    val topBarOffsetY by animateDpAsState(
        targetValue = if (isDimmed) (-28).dp else 0.dp,
        animationSpec = tween(durationMillis = 600, easing = smoothEasing),
        label = "top_bar_offset_y"
    )
    val controlsOffsetY by animateDpAsState(
        targetValue = if (isDimmed) 28.dp else 0.dp,
        animationSpec = tween(durationMillis = 600, easing = smoothEasing),
        label = "controls_offset_y"
    )

    // Measure actual rendered heights of top bar and bottom controls (including insets & dock clearance)
    var measuredTopChromePx by remember(isLandscape) { mutableIntStateOf(0) }
    var measuredBottomChromePx by remember(isLandscape) { mutableIntStateOf(0) }

    val clockAspect = rememberClockContentAspectRatio(
        clockTheme = timerState.clockTheme,
        isLandscape = isLandscape
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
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
        // 1. IMMERSIVE PERIMETER PROGRESS BORDER
        // Scales margins tightly on small phones so the 90% clock never overlaps stripes
        // ------------------------------------------
        ImmersivePerimeterProgress(
            isImmersive = isDimmed,
            progress = timerState.progress,
            phase = timerState.phase,
            insetPadding = if (isVeryCompact) 6.dp else 8.dp,
            stripeLength = if (isVeryCompact) 7.dp else 9.dp,
            stripeThickness = if (isVeryCompact) 2.dp else 2.5.dp
        )

        // ------------------------------------------
        // 2. CLOCK GEOMETRY: EXACT REMAINING SPACE <-> 90% WHOLE SCREEN
        // Normal mode: dead-center of the exact vertical gap between Top Bar & Bottom Controls.
        // Immersive mode: dead-center of the entire screen, covering 90% along constraining axis.
        // Rendered at crisp 90% resolution and GPU-scaled down smoothly in Normal mode (zero blur/jank).
        // ------------------------------------------
        val fallbackTopDp = if (isLandscape) {
            if (isCompactHeight) 48.dp else 56.dp
        } else {
            if (isCompactHeight) 80.dp else 96.dp
        }
        val fallbackBottomDp = if (isLandscape) {
            if (isCompactHeight) 84.dp else 96.dp
        } else {
            if (isCompactHeight) 184.dp else 208.dp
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

        val verticalGap = if (isCompactHeight) 10.dp else 16.dp
        val horizontalSidePad = when {
            isLandscape && isCompactHeight -> 18.dp
            isLandscape -> 28.dp
            isCompactWidth -> 14.dp
            else -> 20.dp
        }

        // Exact remaining rectangle in Normal mode (guaranteed zero overlap with any element)
        val remainingTop = topChromeDp + verticalGap
        val remainingBottom = (screenH - bottomChromeDp - verticalGap).coerceAtLeast(remainingTop + 60.dp)
        val remainingH = (remainingBottom - remainingTop).coerceAtLeast(60.dp)
        val remainingW = (screenW - horizontalSidePad * 2).coerceAtLeast(100.dp)
        val normalCenterY = (remainingTop + remainingBottom) / 2f

        // Fill factor leaves subtle, refined breathing room on both tiny and large phones
        val normalFillFactor = when {
            isLandscape && isCompactHeight -> 0.86f
            isLandscape -> 0.84f
            isCompactHeight -> 0.84f
            else -> 0.86f
        }
        val normalBoxW = remainingW * normalFillFactor
        val normalBoxH = remainingH * normalFillFactor

        // Whole-screen 85% target rectangle in Immersive mode
        val immersiveBoxW = screenW * 0.85f
        val immersiveBoxH = screenH * 0.85f
        val fullCenterY = screenH / 2f

        // Exact fitted content heights for Normal vs Immersive while strictly preserving glyph aspect ratio
        val safeAspect = clockAspect.coerceAtLeast(0.18f)
        val normalFitH = minOf(normalBoxH, normalBoxW / safeAspect)
        val immersiveFitH = minOf(immersiveBoxH, immersiveBoxW / safeAspect)
        val renderH = maxOf(normalFitH, immersiveFitH).coerceAtLeast(48.dp)
        val renderW = renderH * safeAspect

        val normalScale = (normalFitH / renderH).coerceIn(0.1f, 1.0f)
        val immersiveScale = (immersiveFitH / renderH).coerceIn(0.1f, 1.0f)
        val animatedScale = lerp(normalScale, immersiveScale, immersiveProgress)

        val normalOffsetY = normalCenterY - fullCenterY
        val animatedOffsetY = with(density) {
            lerp(normalOffsetY.toPx(), 0f, immersiveProgress)
        }

        // Persistent Clock Layer (never snaps or shifts container hierarchy)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .requiredSize(width = renderW, height = renderH)
                .graphicsLayer {
                    scaleX = animatedScale
                    scaleY = animatedScale
                    translationY = animatedOffsetY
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
            isLandscape && isCompactHeight -> 38.dp
            isCompactWidth -> 38.dp
            else -> 42.dp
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

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { if (!isDimmed && it.height > 0) measuredTopChromePx = it.height }
                .statusBarsPadding()
                .padding(
                    top = headerTopPadding,
                    start = headerStartPadding,
                    end = headerEndPadding,
                    bottom = 4.dp
                )
                .graphicsLayer {
                    alpha = chromeAlpha
                    translationY = topBarOffsetY.toPx()
                }
        ) {
            if (!isDimmed || chromeAlpha > 0.02f) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Focus",
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = focusTitleSize,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.testTag("focus_window_label")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 2.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TopBarButtons(
                            soundMode = timerState.soundMode,
                            autoAdvance = timerState.autoAdvance,
                            onCycleSoundMode = onCycleSoundMode,
                            onOpenThemeSelector = onOpenThemeSelector,
                            onOpenSettings = onOpenSettings,
                            onToggleAutoAdvance = onToggleAutoAdvance,
                            buttonSize = headerButtonSize,
                            touchTargetSize = 48.dp,
                            iconSize = if (isCompactWidth || (isLandscape && isCompactHeight)) 17.dp else 19.dp
                        )
                    }
                }
            }
        }

        // ------------------------------------------
        // 4. BOTTOM CONTROLS OVERLAY (measured live including dock clearance)
        // Slides smoothly out in Immersive mode so clock centers on the WHOLE screen.
        // ------------------------------------------
        val bottomDockClearance = when {
            isLandscape && isCompactHeight -> 10.dp
            isLandscape -> 14.dp
            isCompactHeight -> 88.dp
            else -> 96.dp
        }
        val playButtonSize = if (isCompactHeight) 60.dp else 68.dp
        val statusToControlsGap = when {
            isLandscape && isCompactHeight -> 6.dp
            isLandscape -> 8.dp
            !timerState.hasStarted -> 8.dp
            else -> 12.dp
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { if (!isDimmed && it.height > 0) measuredBottomChromePx = it.height }
                .navigationBarsPadding()
                .padding(
                    top = 4.dp,
                    bottom = bottomDockClearance,
                    start = 16.dp,
                    end = 16.dp
                )
                .graphicsLayer {
                    alpha = chromeAlpha
                    translationY = controlsOffsetY.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isDimmed || chromeAlpha > 0.02f) {
                TrackingStatusLine(
                    phase = timerState.phase,
                    currentSession = timerState.currentSession,
                    targetCompleted = timerState.completedPomodoros,
                    targetTotal = settings.longBreakInterval,
                    isCompact = isCompactWidth || (isLandscape && isCompactHeight),
                    alpha = chromeAlpha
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
    autoAdvance: Boolean,
    onCycleSoundMode: () -> Unit,
    onOpenThemeSelector: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleAutoAdvance: () -> Unit,
    buttonSize: Dp = 42.dp,
    touchTargetSize: Dp = 48.dp,
    iconSize: Dp = 19.dp
) {
    val soundIcon = when (soundMode) {
        SoundMode.VOLUME -> Icons.Default.VolumeUp
        SoundMode.VIBRATE -> Icons.Default.Vibration
        SoundMode.SILENCE -> Icons.Default.VolumeOff
    }
    MatteGlassIconButton(
        icon = soundIcon,
        contentDescription = "Sound Mode: ${soundMode.label}",
        onClick = onCycleSoundMode,
        tint = AppTheme.secondaryText,
        borderColor = AppTheme.cardBorder,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
        triggerHaptic = false,
        testTag = "sound_mode_button"
    )

    MatteGlassIconButton(
        icon = Icons.Default.Schedule,
        contentDescription = "Clock Theme",
        onClick = onOpenThemeSelector,
        tint = AppTheme.secondaryText,
        borderColor = AppTheme.cardBorder,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
        testTag = "theme_button"
    )

    MatteGlassIconButton(
        icon = Icons.Default.Settings,
        contentDescription = "Settings",
        onClick = onOpenSettings,
        tint = AppTheme.secondaryText,
        borderColor = AppTheme.cardBorder,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
        testTag = "settings_button"
    )

    val autoAdvTint = if (autoAdvance) AppTheme.primaryText else AppTheme.secondaryText
    val autoAdvBorder = if (autoAdvance) {
        if (AppTheme.isLight) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.22f)
    } else {
        AppTheme.cardBorder
    }
    val autoAdvIcon = if (autoAdvance) Icons.Default.Repeat else Icons.Default.PanTool

    MatteGlassIconButton(
        icon = autoAdvIcon,
        contentDescription = if (autoAdvance) "Auto-Advance On" else "Auto-Advance Off",
        onClick = onToggleAutoAdvance,
        tint = autoAdvTint,
        borderColor = autoAdvBorder,
        size = buttonSize,
        touchTargetSize = touchTargetSize,
        iconSize = iconSize,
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

@Composable
private fun TrackingStatusLine(
    phase: PomodoroPhase,
    currentSession: Int,
    targetCompleted: Int,
    targetTotal: Int,
    isCompact: Boolean,
    alpha: Float
) {
    val phaseColor = when (phase) {
        PomodoroPhase.FOCUS -> AppTheme.focusAccent
        PomodoroPhase.SHORT_BREAK -> AppTheme.shortBreakAccent
        PomodoroPhase.LONG_BREAK -> AppTheme.longBreakAccent
    }

    Box(
        modifier = Modifier
            .alpha(alpha)
            .clip(CircleShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, CircleShape)
            .padding(
                horizontal = if (isCompact) 11.dp else 14.dp,
                vertical = if (isCompact) 5.dp else 7.dp
            )
            .testTag("status_tracking_line"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(phaseColor)
            )
            Text(
                text = "${phase.label} • Session #$currentSession • $targetCompleted/$targetTotal",
                color = AppTheme.secondaryText,
                style = TextStyle(
                    fontFamily = AppTheme.fontFamily,
                    fontSize = if (isCompact) 11.sp else 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                softWrap = false
            )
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
    AnimatedContent(
        targetState = hasStarted,
        transitionSpec = {
            fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
        },
        label = "bottom_controls_morph"
    ) { started ->
        if (!started) {
            MatteGlassIconButton(
                icon = Icons.Default.PlayArrow,
                contentDescription = "Start Timer",
                onClick = onTogglePlayPause,
                size = playButtonSize,
                iconSize = if (playButtonSize < 64.dp) 26.dp else 28.dp,
                backgroundColor = AppTheme.primaryActionBg,
                tint = AppTheme.primaryActionContent,
                testTag = "initial_play_button"
            )
        } else {
            val pillModifier = if (isLandscape) {
                Modifier
                    .fillMaxWidth(0.75f)
                    .widthIn(max = 540.dp)
            } else {
                Modifier.fillMaxWidth(0.92f)
            }
            val pillGap = if (isLandscape) 12.dp else 9.dp
            val pillHeight = if (isLandscape) 48.dp else 50.dp

            Row(
                modifier = pillModifier.testTag("active_controls_row"),
                horizontalArrangement = Arrangement.spacedBy(pillGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val playPauseIcon = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow
                val playPauseLabel = if (isRunning) "Pause" else "Resume"
                MatteGlassPillButton(
                    icon = playPauseIcon,
                    contentDescription = playPauseLabel,
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeight),
                    testTag = "control_play_pause"
                )

                MatteGlassPillButton(
                    icon = Icons.Default.SkipPrevious,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeight),
                    testTag = "control_back"
                )

                MatteGlassPillButton(
                    icon = Icons.Default.SkipNext,
                    contentDescription = "Skip",
                    onClick = onSkip,
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeight),
                    testTag = "control_skip"
                )

                MatteGlassPillButton(
                    icon = Icons.Default.Stop,
                    contentDescription = "End",
                    onClick = onEnd,
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeight),
                    testTag = "control_end"
                )
            }
        }
    }
}
