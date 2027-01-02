package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.haptics.TactileHaptics
import com.example.insights.InsightResult
import com.example.insights.PersonalInsightsSnapshot
import com.example.model.AmbientSound
import com.example.model.TimerSettings
import com.example.service.AppBlockerAccessibilityService
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.LiveAudioEqualizerGlyph
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.PrecisionRulerSlider
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.theme.AppTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    currentSettings: TimerSettings,
    isLandscape: Boolean,
    onSaveSettings: (TimerSettings) -> Unit,
    onDismiss: () -> Unit,
    onHapticStep: () -> Unit,
    onToggleLightMode: ((Boolean) -> Unit)? = null,
    personalInsights: PersonalInsightsSnapshot = PersonalInsightsSnapshot.empty()
) {
    val sweetSpotMinutes = (personalInsights.sweetSpot as? InsightResult.Ready)?.data?.recommendedMinutes
    val context = LocalContext.current
    val view = LocalView.current

    // Local mutable states for instant responsive feedback with auto-save
    var focusMins by remember { mutableIntStateOf(currentSettings.focusMinutes) }
    var shortBreakMins by remember { mutableIntStateOf(currentSettings.shortBreakMinutes) }
    var longBreakMins by remember { mutableIntStateOf(currentSettings.longBreakMinutes) }
    var longInterval by remember { mutableIntStateOf(currentSettings.longBreakInterval) }

    var popUpTimer by remember { mutableStateOf(currentSettings.popUpTimerEnabled) }
    var keepScreenOn by remember { mutableStateOf(currentSettings.keepScreenOn) }
    var powerSave by remember { mutableStateOf(currentSettings.powerSaveEnabled) }
    var notificationEnabled by remember { mutableStateOf(currentSettings.notificationEnabled) }
    var lightMode by remember { mutableStateOf(currentSettings.lightModeEnabled) }

    var ambientSound by remember { mutableStateOf(currentSettings.ambientSound) }
    var ambientVolume by remember { mutableFloatStateOf(currentSettings.ambientVolume) }

    var showWidgetGallery by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var accessibilityEnabled by remember {
        mutableStateOf(AppBlockerAccessibilityService.isEnabled(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = AppBlockerAccessibilityService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val handleOpenAccessibilitySettings: () -> Unit = {
        TactileHaptics.lightTick(view)
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    // Smooth entry settle (paired with MainActivity's AnimatedVisibility)
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "settings_entry_alpha"
    )
    val contentShift by animateFloatAsState(
        targetValue = if (entered) 0f else 1f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "settings_entry_shift"
    )

    fun buildCurrentSettings(): TimerSettings {
        return TimerSettings(
            focusMinutes = focusMins,
            shortBreakMinutes = shortBreakMins,
            longBreakMinutes = longBreakMins,
            longBreakInterval = longInterval,
            popUpTimerEnabled = popUpTimer,
            keepScreenOn = keepScreenOn,
            powerSaveEnabled = powerSave,
            notificationEnabled = notificationEnabled,
            lightModeEnabled = lightMode,
            ambientSound = ambientSound,
            ambientVolume = ambientVolume
        )
    }

    fun persistSettings() {
        onSaveSettings(buildCurrentSettings())
    }

    BackHandler {
        TactileHaptics.lightTick(view)
        persistSettings()
        onDismiss()
    }

    val handlePopUpChange: (Boolean) -> Unit = { enabled ->
        popUpTimer = enabled
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            context.startActivity(intent)
        }
        persistSettings()
        onHapticStep()
    }

    val handleLightModeChange: (Boolean) -> Unit = { enabled ->
        lightMode = enabled
        onToggleLightMode?.invoke(enabled)
        persistSettings()
        onHapticStep()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("settings_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = contentAlpha
                    translationY = contentShift * (size.height / 14f)
                }
        ) {
            // Minimal Header: Title left, 38dp matte-glass circular close button right (48dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    color = AppTheme.accentAmberDeep,
                    fontSize = 26.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )

                MatteGlassIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close Settings",
                    onClick = {
                        persistSettings()
                        onDismiss()
                    },
                    tint = AppTheme.primaryText,
                    borderColor = AppTheme.cardBorder,
                    backgroundColor = AppTheme.topBarButtonBg,
                    size = 38.dp,
                    touchTargetSize = 48.dp,
                    iconSize = 18.dp,
                    triggerHaptic = true,
                    pressExpandAmount = 0.10f,
                    pressBloomPrimaryAlpha = 0.26f,
                    pressBloomSecondaryAlpha = 0.15f,
                    consumeDragInsideDetach = true,
                    testTag = "close_settings_button"
                )
            }

            // Scrollable Grouped Content (auto-saves on every change)
            val scrollState = rememberScrollState()
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        TimersGroupCard(
                            focusMins = focusMins,
                            shortBreakMins = shortBreakMins,
                            longBreakMins = longBreakMins,
                            longInterval = longInterval,
                            sweetSpotFocusMinutes = sweetSpotMinutes,
                            onFocusChange = { focusMins = it; persistSettings(); onHapticStep() },
                            onShortBreakChange = { shortBreakMins = it; persistSettings(); onHapticStep() },
                            onLongBreakChange = { longBreakMins = it; persistSettings(); onHapticStep() },
                            onIntervalChange = { longInterval = it; persistSettings(); onHapticStep() }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        PreferencesGroupCard(
                            popUpTimer = popUpTimer,
                            keepScreenOn = keepScreenOn,
                            powerSave = powerSave,
                            notificationEnabled = notificationEnabled,
                            lightMode = lightMode,
                            onPopUpChange = handlePopUpChange,
                            onKeepScreenOnChange = { keepScreenOn = it; persistSettings(); onHapticStep() },
                            onPowerSaveChange = { powerSave = it; persistSettings(); onHapticStep() },
                            onNotificationChange = { notificationEnabled = it; persistSettings(); onHapticStep() },
                            onLightModeChange = handleLightModeChange
                        )

                        AmbientSoundSection(
                            ambientSound = ambientSound,
                            ambientVolume = ambientVolume,
                            isLandscape = true,
                            onSoundSelect = { ambientSound = it; persistSettings(); onHapticStep() },
                            onVolumeChange = { ambientVolume = it; persistSettings() }
                        )

                        WidgetsSectionCard(
                            onOpenWidgets = {
                                TactileHaptics.lightTick(view)
                                showWidgetGallery = true
                            }
                        )

                        AccessibilityProtectionCard(
                            isEnabled = accessibilityEnabled,
                            onClick = handleOpenAccessibilitySettings
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    TimersGroupCard(
                        focusMins = focusMins,
                        shortBreakMins = shortBreakMins,
                        longBreakMins = longBreakMins,
                        longInterval = longInterval,
                        sweetSpotFocusMinutes = sweetSpotMinutes,
                        onFocusChange = { focusMins = it; persistSettings(); onHapticStep() },
                        onShortBreakChange = { shortBreakMins = it; persistSettings(); onHapticStep() },
                        onLongBreakChange = { longBreakMins = it; persistSettings(); onHapticStep() },
                        onIntervalChange = { longInterval = it; persistSettings(); onHapticStep() }
                    )

                    PreferencesGroupCard(
                        popUpTimer = popUpTimer,
                        keepScreenOn = keepScreenOn,
                        powerSave = powerSave,
                        notificationEnabled = notificationEnabled,
                        lightMode = lightMode,
                        onPopUpChange = handlePopUpChange,
                        onKeepScreenOnChange = { keepScreenOn = it; persistSettings(); onHapticStep() },
                        onPowerSaveChange = { powerSave = it; persistSettings(); onHapticStep() },
                        onNotificationChange = { notificationEnabled = it; persistSettings(); onHapticStep() },
                        onLightModeChange = handleLightModeChange
                    )

                    AmbientSoundSection(
                        ambientSound = ambientSound,
                        ambientVolume = ambientVolume,
                        isLandscape = false,
                        onSoundSelect = { ambientSound = it; persistSettings(); onHapticStep() },
                        onVolumeChange = { ambientVolume = it; persistSettings() }
                    )

                    WidgetsSectionCard(
                        onOpenWidgets = {
                            TactileHaptics.lightTick(view)
                            showWidgetGallery = true
                        }
                    )

                    AccessibilityProtectionCard(
                        isEnabled = accessibilityEnabled,
                        onClick = handleOpenAccessibilitySettings
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = showWidgetGallery,
            enter = fadeIn(tween(200)) + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 4 },
            exit = fadeOut(tween(180)) + slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 4 }
        ) {
            WidgetGalleryScreen(
                isLandscape = isLandscape,
                onDismiss = { showWidgetGallery = false }
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        color = AppTheme.secondaryText,
        fontSize = 11.sp,
        fontFamily = AppTheme.fontFamily,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.4.sp,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun InternalDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(0.5.dp)
            .background(AppTheme.hairlineDividerColor)
    )
}

@Composable
private fun TimersGroupCard(
    focusMins: Int,
    shortBreakMins: Int,
    longBreakMins: Int,
    longInterval: Int,
    sweetSpotFocusMinutes: Int? = null,
    onFocusChange: (Int) -> Unit,
    onShortBreakChange: (Int) -> Unit,
    onLongBreakChange: (Int) -> Unit,
    onIntervalChange: (Int) -> Unit
) {
    Column {
        SettingsSectionHeader(title = "TIMERS")
        MatteGlassSurface(
            shape = RoundedCornerShape(22.dp),
            clipContent = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                PrecisionRulerSlider(
                    title = "Focus",
                    value = focusMins,
                    unit = "min",
                    valueRange = 1..120,
                    onValueChange = onFocusChange,
                    accentActiveTip = true,
                    sweetSpotValue = sweetSpotFocusMinutes,
                    testTag = "slider_focus"
                )
                PrecisionRulerSlider(
                    title = "Short Break",
                    value = shortBreakMins,
                    unit = "min",
                    valueRange = 1..60,
                    onValueChange = onShortBreakChange,
                    testTag = "slider_short_break"
                )
                PrecisionRulerSlider(
                    title = "Long Break",
                    value = longBreakMins,
                    unit = "min",
                    valueRange = 1..60,
                    onValueChange = onLongBreakChange,
                    testTag = "slider_long_break"
                )
                PrecisionRulerSlider(
                    title = "Long Break Interval",
                    value = longInterval,
                    unit = if (longInterval == 1) "round" else "rounds",
                    valueRange = 1..12,
                    onValueChange = onIntervalChange,
                    testTag = "slider_interval"
                )
            }
        }
    }
}

@Composable
private fun PreferencesGroupCard(
    popUpTimer: Boolean,
    keepScreenOn: Boolean,
    powerSave: Boolean,
    notificationEnabled: Boolean,
    lightMode: Boolean,
    onPopUpChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onPowerSaveChange: (Boolean) -> Unit,
    onNotificationChange: (Boolean) -> Unit,
    onLightModeChange: (Boolean) -> Unit
) {
    Column {
        SettingsSectionHeader(title = "PREFERENCES")
        MatteGlassSurface(
            shape = RoundedCornerShape(22.dp),
            clipContent = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PreferenceToggleRow(
                    title = "Pop-up Timer",
                    subtitle = "Floating mini clock over other apps",
                    checked = popUpTimer,
                    onCheckedChange = onPopUpChange,
                    showActiveAccentDot = true,
                    testTag = "toggle_popup_timer"
                )
                InternalDivider()
                PreferenceToggleRow(
                    title = "Keep Screen On",
                    subtitle = "Prevents screen from sleeping",
                    checked = keepScreenOn,
                    onCheckedChange = onKeepScreenOnChange,
                    testTag = "toggle_keep_screen_on"
                )
                InternalDivider()
                PreferenceToggleRow(
                    title = "Power Save",
                    subtitle = "0.5 Hz refresh rate in immersive mode",
                    checked = powerSave,
                    onCheckedChange = onPowerSaveChange,
                    showActiveAccentDot = true,
                    testTag = "toggle_power_save"
                )
                InternalDivider()
                PreferenceToggleRow(
                    title = "Timer Notification",
                    subtitle = "Phone notification center alerts",
                    checked = notificationEnabled,
                    onCheckedChange = onNotificationChange,
                    testTag = "toggle_notification"
                )
                InternalDivider()
                PreferenceToggleRow(
                    title = "Light Mode",
                    subtitle = "Clean light theme appearance",
                    checked = lightMode,
                    onCheckedChange = onLightModeChange,
                    testTag = "toggle_light_mode"
                )
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showActiveAccentDot: Boolean = false,
    testTag: String
) {
    val rowInteraction = remember { MutableInteractionSource() }
    val rowPhysics = rememberLiquidJellyPhysics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = rowInteraction,
                indication = null
            ) {
                onCheckedChange(!checked)
            }
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .liquidPressBloom(
                interactionSource = rowInteraction,
                shape = RoundedCornerShape(16.dp),
                expandAmount = 0.02f,
                whiteAlpha = 0.14f,
                amberAlpha = 0.08f,
                shadowCornerRadius = 16.dp,
                consumeDragInsideDetach = false,
                clipBeforeTransform = false,
                enableStretch = true,
                externalPhysics = rowPhysics
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = title,
                    color = AppTheme.primaryText,
                    fontSize = 15.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.liquidPressContentTint(
                        interactionSource = rowInteraction,
                        physics = rowPhysics
                    )
                )
                if (showActiveAccentDot) {
                    AnimatedVisibility(
                        visible = checked,
                        enter = fadeIn(tween(150)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = 460f)),
                        exit = fadeOut(tween(120)) + scaleOut(tween(120))
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(AppTheme.accentAmber)
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                color = AppTheme.secondaryText,
                fontSize = 12.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Normal
            )
        }

        Ios26LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            backdropColor = AppTheme.cardBackground
        )
    }
}

@Composable
private fun AmbientSoundSection(
    ambientSound: AmbientSound,
    ambientVolume: Float,
    isLandscape: Boolean,
    onSoundSelect: (AmbientSound) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    val isPlaying = ambientSound != AmbientSound.OFF
    var pressedSound by remember { mutableStateOf<AmbientSound?>(null) }

    Column(
        modifier = Modifier.zIndex(if (pressedSound != null) 2f else 0f)
    ) {
        SettingsSectionHeader(title = "AMBIENT SOUND")
        MatteGlassSurface(
            shape = RoundedCornerShape(22.dp),
            clipContent = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .testTag("ambient_sound_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Background audio",
                            color = AppTheme.primaryText,
                            fontSize = 15.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Immersive soundscapes for deep focus",
                            color = AppTheme.secondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Normal
                        )
                    }

                    LiveAudioEqualizerGlyph(isPlaying = isPlaying)
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (pressedSound != null) 1f else 0f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AmbientSound.entries.forEachIndexed { idx, sound ->
                            val pressedIdx = pressedSound?.let { AmbientSound.entries.indexOf(it) }
                            val shadowDirX = when {
                                pressedIdx == null || pressedIdx == idx -> 0.dp
                                idx < pressedIdx -> (-3).dp
                                else -> 3.dp
                            }
                            AmbientSoundPill(
                                sound = sound,
                                isSelected = ambientSound == sound,
                                isNeighborPressed = pressedSound != null && pressedSound != sound,
                                shadowOffsetX = shadowDirX,
                                shadowOffsetY = if (pressedSound != null && pressedSound != sound) 2.dp else 0.dp,
                                onPressedChange = { pressed ->
                                    if (pressed) pressedSound = sound
                                    else if (pressedSound == sound) pressedSound = null
                                },
                                onClick = { onSoundSelect(sound) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    val topRow = AmbientSound.entries.take(2)
                    val bottomRow = AmbientSound.entries.drop(2).take(2)
                    val topHasPressed = pressedSound != null && pressedSound in topRow
                    val bottomHasPressed = pressedSound != null && pressedSound in bottomRow
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(0.dp) // inner 48dp target adds 5dp top/bottom -> 10dp visual gap
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (topHasPressed) 1f else 0f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            topRow.forEachIndexed { col, sound ->
                                val pressed = pressedSound
                                val neighbor = pressed != null && pressed != sound
                                val pCol = pressed?.let { if (it in topRow) topRow.indexOf(it) else bottomRow.indexOf(it) }
                                val shiftX = when {
                                    !neighbor || pCol == null || pCol == col -> 0.dp
                                    col < pCol -> (-3).dp
                                    else -> 3.dp
                                }
                                val shiftY = when {
                                    !neighbor -> 0.dp
                                    bottomHasPressed -> (-2.5).dp
                                    else -> 1.5.dp
                                }
                                AmbientSoundPill(
                                    sound = sound,
                                    isSelected = ambientSound == sound,
                                    isNeighborPressed = neighbor,
                                    shadowOffsetX = shiftX,
                                    shadowOffsetY = shiftY,
                                    onPressedChange = { isP ->
                                        if (isP) pressedSound = sound
                                        else if (pressedSound == sound) pressedSound = null
                                    },
                                    onClick = { onSoundSelect(sound) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (bottomHasPressed) 1f else 0f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            bottomRow.forEachIndexed { col, sound ->
                                val pressed = pressedSound
                                val neighbor = pressed != null && pressed != sound
                                val pCol = pressed?.let { if (it in topRow) topRow.indexOf(it) else bottomRow.indexOf(it) }
                                val shiftX = when {
                                    !neighbor || pCol == null || pCol == col -> 0.dp
                                    col < pCol -> (-3).dp
                                    else -> 3.dp
                                }
                                val shiftY = when {
                                    !neighbor -> 0.dp
                                    topHasPressed -> 3.dp
                                    else -> 1.5.dp
                                }
                                AmbientSoundPill(
                                    sound = sound,
                                    isSelected = ambientSound == sound,
                                    isNeighborPressed = neighbor,
                                    shadowOffsetX = shiftX,
                                    shadowOffsetY = shiftY,
                                    onPressedChange = { isP ->
                                        if (isP) pressedSound = sound
                                        else if (pressedSound == sound) pressedSound = null
                                    },
                                    onClick = { onSoundSelect(sound) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Precision volume ruler when an active soundscape is playing
                AnimatedVisibility(visible = isPlaying) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        PrecisionRulerSlider(
                            title = "Volume",
                            value = (ambientVolume * 100f).roundToInt().coerceIn(0, 100),
                            unit = "%",
                            valueRange = 0..100,
                            onValueChange = { pct -> onVolumeChange(pct / 100f) },
                            accentActiveTip = true,
                            tickCount = 24,
                            testTag = "ambient_volume_slider"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientSoundPill(
    sound: AmbientSound,
    isSelected: Boolean,
    isNeighborPressed: Boolean,
    shadowOffsetX: Dp,
    shadowOffsetY: Dp,
    onPressedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOff = sound == AmbientSound.OFF
    val isLight = AppTheme.isLight

    val targetBg = when {
        isSelected && isOff -> AppTheme.selectedPillBg
        isSelected -> AppTheme.accentAmber
        else -> if (isLight) Color(0xFFEAEAEF) else Color(0xFF1A1A1E)
    }
    val targetBorder = when {
        isSelected && isOff -> AppTheme.glassBorderTopColor
        isSelected -> AppTheme.accentAmber
        else -> if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
    }
    val targetText = when {
        isSelected && isOff -> AppTheme.primaryText
        isSelected -> AppTheme.primaryActionContent
        else -> AppTheme.secondaryText
    }

    val btnBg by animateColorAsState(targetBg, tween(180), label = "sound_pill_bg")
    val btnBorder by animateColorAsState(targetBorder, tween(180), label = "sound_pill_border")
    val textColor by animateColorAsState(targetText, tween(180), label = "sound_pill_text")

    val interactionSource = remember { MutableInteractionSource() }
    val pillPhysics = rememberLiquidJellyPhysics()
    val isPressed by interactionSource.collectIsPressedAsState()

    LaunchedEffect(isPressed) {
        onPressedChange(isPressed)
    }

    val neighborDepth by animateFloatAsState(
        targetValue = if (isNeighborPressed) 0.54f else 0.24f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "sound_pill_depth_shadow"
    )

    Box(
        modifier = modifier
            .zIndex(if (isPressed) 2f else 0f)
            .height(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("ambient_btn_${sound.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .liquidPressBloom(
                    interactionSource = interactionSource,
                    shape = CircleShape,
                    expandAmount = 0.06f,
                    restingShadowIntensity = neighborDepth,
                    shadowOffsetX = if (isPressed) 0.dp else shadowOffsetX,
                    shadowOffsetY = if (isPressed) 0.dp else shadowOffsetY,
                    consumeDragInsideDetach = false,
                    enableStretch = true,
                    externalPhysics = pillPhysics
                )
                .clip(CircleShape)
                .background(btnBg)
                .border(1.dp, btnBorder, CircleShape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isSelected && !isOff) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(AppTheme.primaryActionContent)
                )
                Spacer(modifier = Modifier.size(6.dp))
            }
            Text(
                text = sound.label,
                color = textColor,
                fontSize = 13.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = if (!isSelected || isOff) {
                    Modifier.liquidPressContentTint(
                        interactionSource = interactionSource,
                        physics = pillPhysics
                    )
                } else {
                    Modifier
                }
            )
        }
    }
}

@Composable
private fun WidgetsSectionCard(
    onOpenWidgets: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardPhysics = rememberLiquidJellyPhysics()

    Column {
        SettingsSectionHeader(title = stringResource(R.string.settings_widgets_section))
        MatteGlassSurface(
            shape = RoundedCornerShape(22.dp),
            clipContent = false,
            modifier = Modifier
                .fillMaxWidth()
                .liquidPressBloom(
                    interactionSource = interactionSource,
                    shape = RoundedCornerShape(22.dp),
                    expandAmount = 0.03f,
                    shadowCornerRadius = 22.dp,
                    consumeDragInsideDetach = false,
                    enableStretch = true,
                    externalPhysics = cardPhysics
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onOpenWidgets
                )
                .testTag("settings_add_widgets_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppTheme.recessedTrackColor)
                        .border(1.dp, AppTheme.accentAmber, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = AppTheme.accentAmber,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_add_widgets_title),
                        color = AppTheme.primaryText,
                        fontSize = 15.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.liquidPressContentTint(
                            interactionSource = interactionSource,
                            physics = cardPhysics
                        )
                    )
                    Text(
                        text = stringResource(R.string.settings_add_widgets_subtitle),
                        color = AppTheme.secondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = AppTheme.secondaryText,
                    modifier = Modifier
                        .size(20.dp)
                        .liquidPressContentTint(
                            interactionSource = interactionSource,
                            physics = cardPhysics
                        )
                )
            }
        }
    }
}

@Composable
private fun AccessibilityProtectionCard(
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardPhysics = rememberLiquidJellyPhysics()
    val statusColor = if (isEnabled) AppTheme.accentAmber else AppTheme.secondaryText
    val statusBg = if (isEnabled) {
        AppTheme.accentAmber.copy(alpha = 0.14f)
    } else {
        AppTheme.recessedTrackColor
    }
    val statusBorder = if (isEnabled) {
        AppTheme.accentAmber.copy(alpha = 0.45f)
    } else {
        AppTheme.cardBorder
    }

    Column {
        SettingsSectionHeader(title = "APP BLOCKER PROTECTION")
        MatteGlassSurface(
            shape = RoundedCornerShape(22.dp),
            clipContent = false,
            modifier = Modifier
                .fillMaxWidth()
                .liquidPressBloom(
                    interactionSource = interactionSource,
                    shape = RoundedCornerShape(22.dp),
                    expandAmount = 0.03f,
                    shadowCornerRadius = 22.dp,
                    consumeDragInsideDetach = false,
                    enableStretch = true,
                    externalPhysics = cardPhysics
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .testTag("accessibility_protection_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppTheme.recessedTrackColor)
                        .border(1.dp, statusBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Split-Screen & Pop-Up Protection",
                        color = AppTheme.primaryText,
                        fontSize = 15.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.liquidPressContentTint(
                            interactionSource = interactionSource,
                            physics = cardPhysics
                        )
                    )
                    Text(
                        text = "Instant blocking across all window modes",
                        color = AppTheme.secondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusBg)
                        .border(1.dp, statusBorder, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isEnabled) "Enabled" else "Needed",
                        color = statusColor,
                        fontSize = 11.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
