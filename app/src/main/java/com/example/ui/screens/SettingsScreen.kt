package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.haptics.TactileHaptics
import com.example.model.AmbientSound
import com.example.model.TimerSettings
import com.example.ui.components.monochromeSwitchColors
import com.example.ui.theme.AppTheme

@Composable
fun SettingsScreen(
    currentSettings: TimerSettings,
    isLandscape: Boolean,
    onSaveSettings: (TimerSettings) -> Unit,
    onDismiss: () -> Unit,
    onHapticStep: () -> Unit,
    onToggleLightMode: ((Boolean) -> Unit)? = null
) {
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
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal Header: Title left, circular hairline close button right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    color = AppTheme.primaryText,
                    fontSize = 26.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.5).sp
                )
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        persistSettings()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("close_settings_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AppTheme.surfaceColor)
                            .border(1.dp, AppTheme.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Settings",
                            tint = AppTheme.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Scrollable Grouped Content (auto-saves on every change; no bottom bar)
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

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = showWidgetGallery,
            enter = fadeIn() + slideInHorizontally { it / 4 },
            exit = fadeOut() + slideOutHorizontally { it / 4 }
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
        fontSize = 12.sp,
        fontFamily = AppTheme.fontFamily,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun GroupedSectionCard(
    content: @Composable () -> Unit
) {
    val cardShape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, cardShape)
    ) {
        content()
    }
}

@Composable
private fun InternalDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(1.dp)
            .background(AppTheme.dividerColor)
    )
}

@Composable
private fun TimersGroupCard(
    focusMins: Int,
    shortBreakMins: Int,
    longBreakMins: Int,
    longInterval: Int,
    onFocusChange: (Int) -> Unit,
    onShortBreakChange: (Int) -> Unit,
    onLongBreakChange: (Int) -> Unit,
    onIntervalChange: (Int) -> Unit
) {
    Column {
        SettingsSectionHeader(title = "TIMERS")
        GroupedSectionCard {
            DurationSliderRow(
                title = "Focus",
                value = focusMins,
                unit = "min",
                range = 1f..120f,
                onValueChange = onFocusChange,
                testTag = "slider_focus"
            )
            InternalDivider()
            DurationSliderRow(
                title = "Short Break",
                value = shortBreakMins,
                unit = "min",
                range = 1f..60f,
                onValueChange = onShortBreakChange,
                testTag = "slider_short_break"
            )
            InternalDivider()
            DurationSliderRow(
                title = "Long Break",
                value = longBreakMins,
                unit = "min",
                range = 1f..60f,
                onValueChange = onLongBreakChange,
                testTag = "slider_long_break"
            )
            InternalDivider()
            DurationSliderRow(
                title = "Long Break Interval",
                value = longInterval,
                unit = if (longInterval == 1) "round" else "rounds",
                range = 1f..12f,
                onValueChange = onIntervalChange,
                testTag = "slider_interval"
            )
        }
    }
}

@Composable
private fun DurationSliderRow(
    title: String,
    value: Int,
    unit: String,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Int) -> Unit,
    testTag: String
) {
    var previousInt by remember(value) { mutableIntStateOf(value) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp)
            .testTag(testTag)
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
            Text(
                text = "$value $unit",
                color = AppTheme.secondaryText,
                fontSize = 14.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Slider(
            value = value.toFloat(),
            onValueChange = { floatVal ->
                val newInt = kotlin.math.round(floatVal).toInt()
                if (newInt != previousInt) {
                    previousInt = newInt
                    onValueChange(newInt)
                }
            },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = AppTheme.primaryText,
                activeTrackColor = AppTheme.primaryText,
                inactiveTrackColor = AppTheme.sliderTrackInactive
            ),
            modifier = Modifier.fillMaxWidth()
        )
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
        GroupedSectionCard {
            PreferenceToggleRow(
                title = "Pop-up Timer",
                subtitle = "Floating mini clock over other apps",
                checked = popUpTimer,
                onCheckedChange = onPopUpChange,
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

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onCheckedChange(!checked)
            }
            .padding(horizontal = 18.dp, vertical = 14.dp)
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
            Text(
                text = title,
                color = AppTheme.primaryText,
                fontSize = 15.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = AppTheme.secondaryText,
                fontSize = 12.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Normal
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = monochromeSwitchColors()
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
    Column {
        SettingsSectionHeader(title = "AMBIENT SOUND")
        GroupedSectionCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .testTag("ambient_sound_card")
            ) {
                Text(
                    text = "Background audio",
                    color = AppTheme.primaryText,
                    fontSize = 15.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Immersive soundscapes for deep focus",
                    color = AppTheme.secondaryText,
                    fontSize = 12.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Normal
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Landscape: single horizontal row; Portrait: symmetrical 2x2 grid with 10dp spacing
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AmbientSound.entries.forEach { sound ->
                            AmbientSoundPill(
                                sound = sound,
                                isSelected = ambientSound == sound,
                                onClick = { onSoundSelect(sound) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    val topRow = AmbientSound.entries.take(2)
                    val bottomRow = AmbientSound.entries.drop(2).take(2)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(0.dp) // 5dp + 5dp inner touch margins = 10dp visual gap
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            topRow.forEach { sound ->
                                AmbientSoundPill(
                                    sound = sound,
                                    isSelected = ambientSound == sound,
                                    onClick = { onSoundSelect(sound) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            bottomRow.forEach { sound ->
                                AmbientSoundPill(
                                    sound = sound,
                                    isSelected = ambientSound == sound,
                                    onClick = { onSoundSelect(sound) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Volume Slider when active
                if (ambientSound != AmbientSound.OFF) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Volume",
                            color = AppTheme.secondaryText,
                            fontSize = 13.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Normal
                        )
                        Text(
                            text = "${(ambientVolume * 100).toInt()}%",
                            color = AppTheme.primaryText,
                            fontSize = 13.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Slider(
                        value = ambientVolume,
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = AppTheme.primaryText,
                            activeTrackColor = AppTheme.primaryText,
                            inactiveTrackColor = AppTheme.sliderTrackInactive
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientSoundPill(
    sound: AmbientSound,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val btnBg = if (isSelected) AppTheme.primaryActionBg else AppTheme.iconBadgeBg
    val btnBorder = if (isSelected) AppTheme.primaryActionBg else AppTheme.cardBorder
    val textColor = if (isSelected) AppTheme.primaryActionContent else AppTheme.secondaryText

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("ambient_btn_${sound.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(CircleShape)
                .background(btnBg)
                .border(1.dp, btnBorder, CircleShape)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = sound.label,
                color = textColor,
                fontSize = 13.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WidgetsSectionCard(
    onOpenWidgets: () -> Unit
) {
    Column {
        SettingsSectionHeader(title = stringResource(R.string.settings_widgets_section))
        GroupedSectionCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onOpenWidgets)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("settings_add_widgets_button"),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppTheme.iconBadgeBg)
                        .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = AppTheme.primaryText,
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
                        fontWeight = FontWeight.Medium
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
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
