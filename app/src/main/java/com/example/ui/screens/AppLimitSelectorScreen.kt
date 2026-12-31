package com.example.ui.screens

import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.haptics.TactileHaptics
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.theme.AppTheme
import com.example.util.InstalledApp
import com.example.util.InstalledAppsManager
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings
import com.example.viewmodel.PomodoroViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen overlay for selecting an installed app and configuring its daily time limit.
 */
@Composable
fun AppLimitSelectorScreen(
    viewModel: PomodoroViewModel?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current

    val existingLimits by (viewModel?.appLimits?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) })
    val existingLimitsByPkg = remember(existingLimits) {
        existingLimits.associateBy { it.packageName }
    }

    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedAppForLimit by remember { mutableStateOf<InstalledApp?>(null) }

    var lockedLimitForIntercept by remember { mutableStateOf<com.example.data.AppLimitEntity?>(null) }

    LaunchedEffect(Unit) {
        val loadedApps = withContext(Dispatchers.IO) {
            val allApps = InstalledAppsManager.getInstalledApps(context)
            val pm = context.packageManager
            val userFiltered = allApps.filter { app ->
                try {
                    val appInfo = pm.getApplicationInfo(app.packageName, 0)
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    !isSystem || isUpdatedSystem
                } catch (_: Exception) {
                    true
                }
            }
            userFiltered.ifEmpty { allApps }
        }
        apps = loadedApps
        isLoading = false
    }

    BackHandler {
        TactileHaptics.lightTick(view)
        if (lockedLimitForIntercept != null) {
            lockedLimitForIntercept = null
        } else if (selectedAppForLimit != null) {
            selectedAppForLimit = null
        } else {
            onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.canvasColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_limit_selector_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Back arrow + "select app"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val backBtnInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onDismiss()
                    },
                    interactionSource = backBtnInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidPressBloom(
                            interactionSource = backBtnInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            consumeDragInsideDetach = true
                        )
                        .testTag("app_limit_selector_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = AppTheme.primaryText,
                        modifier = Modifier
                            .size(22.dp)
                            .liquidPressContentTint(interactionSource = backBtnInteraction)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "Select App",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.testTag("app_limit_selector_title")
                )
            }

            // Body: LazyColumn of user-installed apps
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = AppTheme.primaryText,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("app_limit_selector_list"),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = apps,
                        key = { it.packageName }
                    ) { app ->
                        val existingLimit = existingLimitsByPkg[app.packageName]
                        AppLimitSelectorRow(
                            app = app,
                            existingLimitMillis = existingLimit?.limitDurationMillis,
                            onLockClick = {
                                TactileHaptics.lightTick(view)
                                if (existingLimit != null && existingLimit.isLockedNow()) {
                                    lockedLimitForIntercept = existingLimit
                                } else {
                                    selectedAppForLimit = app
                                }
                            }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    selectedAppForLimit?.let { app ->
        SetLimitTimeDialog(
            app = app,
            initialDurationMillis = existingLimitsByPkg[app.packageName]?.limitDurationMillis,
            onDismiss = { selectedAppForLimit = null },
            onConfirm = { durationMillis ->
                if (!hasOverlayPermission(context)) {
                    openOverlayPermissionSettings(context)
                } else if (!hasUsageStatsPermission(context)) {
                    openUsageAccessSettings(context)
                }
                viewModel?.saveAppLimit(app.packageName, app.name, durationMillis)
                selectedAppForLimit = null
                onDismiss()
            }
        )
    }

    lockedLimitForIntercept?.let { lockedLimit ->
        val limitsHeartState by (viewModel?.limitsHeartState?.collectAsStateWithLifecycle()
            ?: remember { mutableStateOf(com.example.model.HeartState()) })
        val usageMap by (viewModel?.appLimitUsageMap?.collectAsStateWithLifecycle()
            ?: remember { mutableStateOf(emptyMap()) })
        EmergencyUnlockLimitDialog(
            limit = lockedLimit,
            usedMillis = usageMap[lockedLimit.packageName] ?: 0L,
            heartsRemaining = limitsHeartState.heartsRemaining,
            onDismiss = { lockedLimitForIntercept = null },
            onEmergencyUnlock = {
                viewModel?.emergencyUnlockAppLimit(lockedLimit)
                lockedLimitForIntercept = null
            },
            onTemporaryUnlock = {
                if (viewModel != null) {
                    viewModel.activateTemporaryBypass(lockedLimit.packageName)
                } else {
                    com.example.repository.BlockRepository.getInstance(context).activateTemporaryBypass(lockedLimit.packageName)
                }
                lockedLimitForIntercept = null
            }
        )
    }
}

@Composable
private fun AppLimitSelectorRow(
    app: InstalledApp,
    existingLimitMillis: Long?,
    onLockClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(AppTheme.surfaceColor)
            .border(
                width = 1.dp,
                color = AppTheme.cardBorder,
                shape = rowShape
            )
            .clickable(onClick = onLockClick)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
            .testTag("app_limit_row_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: App Icon
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppTheme.iconBadgeBg)
                .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (app.iconBitmap != null) {
                Image(
                    bitmap = app.iconBitmap,
                    contentDescription = app.name,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = app.name,
                    tint = AppTheme.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Center: App Name (+ optional active limit indicator)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = app.name,
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (existingLimitMillis != null) {
                Text(
                    text = "Limit: ${formatLimitDurationLabel((existingLimitMillis / 60_000L).toInt())}",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right: Lock Icon (48dp touch target)
        val rowLockInteraction = remember { MutableInteractionSource() }
        IconButton(
            onClick = onLockClick,
            interactionSource = rowLockInteraction,
            modifier = Modifier
                .size(48.dp)
                .liquidPressBloom(
                    interactionSource = rowLockInteraction,
                    shape = CircleShape,
                    expandAmount = 0.08f,
                    consumeDragInsideDetach = false
                )
                .testTag("app_limit_lock_${app.packageName}")
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Set daily limit for ${app.name}",
                tint = if (existingLimitMillis != null) AppTheme.primaryText else AppTheme.secondaryText,
                modifier = Modifier
                    .size(20.dp)
                    .liquidPressContentTint(interactionSource = rowLockInteraction)
            )
        }
    }
}

/**
 * Dialog modal for choosing a daily time limit via presets ("30min", "1h", "2h", "3h")
 * or manual "hrs" / "mins" input capped at 24 hours (1440 mins).
 */
@Composable
fun SetLimitTimeDialog(
    app: InstalledApp,
    initialDurationMillis: Long? = null,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current

    val presets = remember {
        listOf(
            30 to "30min",
            60 to "1h",
            120 to "2h",
            180 to "3h"
        )
    }

    val initialMinutes = remember(initialDurationMillis) {
        initialDurationMillis?.let { (it / 60_000L).toInt().coerceIn(1, 1440) }
    }
    val initialPreset = remember(initialMinutes) {
        when {
            initialMinutes == null -> 60
            presets.any { it.first == initialMinutes } -> initialMinutes
            else -> null
        }
    }

    var selectedPresetMinutes by remember(initialDurationMillis) { mutableStateOf<Int?>(initialPreset) }
    var hoursInput by remember(initialDurationMillis) {
        mutableStateOf(
            if (initialMinutes != null) (initialMinutes / 60).toString() else ""
        )
    }
    var minutesInput by remember(initialDurationMillis) {
        mutableStateOf(
            if (initialMinutes != null) (initialMinutes % 60).toString() else ""
        )
    }

    val isManualActive = hoursInput.isNotEmpty() || minutesInput.isNotEmpty()
    val effectiveTotalMinutes = remember(selectedPresetMinutes, hoursInput, minutesInput, isManualActive) {
        if (isManualActive) {
            val hrs = hoursInput.toIntOrNull() ?: 0
            val mins = minutesInput.toIntOrNull() ?: 0
            ((hrs * 60) + mins).coerceIn(0, 1440)
        } else {
            (selectedPresetMinutes ?: 0).coerceIn(0, 1440)
        }
    }
    val formattedSelectedTime = remember(effectiveTotalMinutes) {
        formatLimitDurationLabel(effectiveTotalMinutes)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            decorFitsSystemWindows = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            val dialogShape = RoundedCornerShape(24.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .widthIn(max = 400.dp)
                    .clip(dialogShape)
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, dialogShape)
                    .verticalScroll(rememberScrollState())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* prevent click-through */ }
                    )
                    .padding(24.dp)
                    .testTag("set_limit_time_dialog")
            ) {
                // Header Row: Title & Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Set Daily Limit",
                        color = AppTheme.primaryText,
                        fontSize = 20.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("set_limit_dialog_title")
                    )

                    val closeDialogInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        interactionSource = closeDialogInteraction,
                        modifier = Modifier
                            .liquidPressBloom(
                                interactionSource = closeDialogInteraction,
                                shape = CircleShape,
                                expandAmount = 0.08f,
                                consumeDragInsideDetach = true
                            )
                            .testTag("set_limit_dialog_close_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(AppTheme.iconBadgeBg)
                                .border(1.dp, AppTheme.cardBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = AppTheme.secondaryText,
                                modifier = Modifier
                                    .size(16.dp)
                                    .liquidPressContentTint(interactionSource = closeDialogInteraction)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = app.name,
                    color = AppTheme.secondaryText,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Presets Row: 4 pill-shaped selectable buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    presets.forEach { (presetMinutes, label) ->
                        val isSelected = selectedPresetMinutes == presetMinutes ||
                            (isManualActive && effectiveTotalMinutes == presetMinutes)
                        val presetInteraction = remember(presetMinutes) { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = presetInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.lightTick(view)
                                    selectedPresetMinutes = presetMinutes
                                    hoursInput = ""
                                    minutesInput = ""
                                    focusManager.clearFocus()
                                }
                                .testTag("limit_preset_$label"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .liquidPressBloom(
                                        interactionSource = presetInteraction,
                                        shape = CircleShape,
                                        expandAmount = 0.06f,
                                        consumeDragInsideDetach = true
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) AppTheme.primaryActionBg else AppTheme.iconBadgeBg
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) AppTheme.primaryActionBg else AppTheme.cardBorder,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) AppTheme.primaryActionContent else AppTheme.primaryText,
                                    fontSize = 13.sp,
                                    fontFamily = AppTheme.fontFamily,
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.liquidPressContentTint(
                                        interactionSource = presetInteraction,
                                        activeColor = if (isSelected) {
                                            if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral
                                        } else {
                                            if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
                                        }
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Manual Entry Row: Two underline text fields for "hrs" and "mins" (capped at 1440 mins)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LimitUnderlineNumberField(
                        value = hoursInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            if (digits.isEmpty()) {
                                hoursInput = ""
                            } else {
                                val clampedHours = (digits.toIntOrNull() ?: 0).coerceAtMost(24)
                                hoursInput = clampedHours.toString()
                                val currentMins = minutesInput.toIntOrNull() ?: 0
                                val maxAllowedMins = (1440 - clampedHours * 60).coerceAtLeast(0)
                                if (currentMins > maxAllowedMins) {
                                    minutesInput = if (maxAllowedMins == 0) "0" else maxAllowedMins.toString()
                                }
                            }
                            selectedPresetMinutes = null
                        },
                        unitLabel = "hrs",
                        tag = "limit_hours_input",
                        modifier = Modifier.weight(1f)
                    )

                    LimitUnderlineNumberField(
                        value = minutesInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            if (digits.isEmpty()) {
                                minutesInput = ""
                            } else {
                                val currentHours = hoursInput.toIntOrNull() ?: 0
                                val maxAllowedMins = (1440 - currentHours * 60).coerceAtLeast(0)
                                val clampedMins = (digits.toIntOrNull() ?: 0).coerceAtMost(maxAllowedMins)
                                minutesInput = clampedMins.toString()
                            }
                            selectedPresetMinutes = null
                        },
                        unitLabel = "mins",
                        tag = "limit_minutes_input",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Subtext
                Text(
                    text = "The lock will activate once daily usage hits $formattedSelectedTime.",
                    color = AppTheme.secondaryText,
                    fontSize = 13.sp,
                    fontFamily = AppTheme.fontFamily,
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("set_limit_subtext")
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Action: Prominent "Done" button
                val canSave = effectiveTotalMinutes > 0
                val doneLimitInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        if (!canSave) return@Button
                        TactileHaptics.doubleTick(view)
                        val durationMillis = effectiveTotalMinutes.toLong() * 60_000L
                        onConfirm(durationMillis)
                    },
                    enabled = canSave,
                    interactionSource = doneLimitInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .liquidPressBloom(
                            interactionSource = doneLimitInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            enabled = canSave,
                            consumeDragInsideDetach = true
                        )
                        .testTag("set_limit_done_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppTheme.primaryActionBg,
                        contentColor = AppTheme.primaryActionContent,
                        disabledContainerColor = AppTheme.iconBadgeBg,
                        disabledContentColor = AppTheme.secondaryText
                    )
                ) {
                    Text(
                        text = "Done",
                        fontSize = 15.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.liquidPressContentTint(
                            interactionSource = doneLimitInteraction,
                            activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral,
                            enabled = canSave
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LimitUnderlineNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    unitLabel: String,
    tag: String,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "0",
                        color = AppTheme.secondaryText.copy(alpha = 0.6f),
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = TextStyle(
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    cursorBrush = SolidColor(AppTheme.primaryText),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(tag)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = unitLabel,
                color = AppTheme.secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(AppTheme.dividerColor)
        )
    }
}

private fun formatLimitDurationLabel(totalMinutes: Int): String {
    val clamped = totalMinutes.coerceIn(0, 1440)
    if (clamped == 0) return "0min"
    val hours = clamped / 60
    val mins = clamped % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}min"
    }
}
