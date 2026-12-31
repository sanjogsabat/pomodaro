package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.example.data.AppLimitEntity
import com.example.haptics.TactileHaptics
import com.example.model.HeartState
import com.example.repository.BlockRepository
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.monochromeSwitchColors
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SemanticRed
import com.example.ui.theme.screenTimeUsageColor
import com.example.util.InstalledApp
import com.example.util.InstalledAppsManager
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings
import com.example.viewmodel.PomodoroViewModel
import com.example.repository.PomodoroRepository
import com.example.widget.WidgetContract
import com.example.widget.WidgetDeepLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Formats milliseconds into "Xh Ym" representation.
 */
private fun formatLimitHoursMinutes(durationMillis: Long): String {
    val totalMinutes = durationMillis.coerceAtLeast(0L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return "${hours}h ${minutes}m"
}

/**
 * Centered row of 5 battery-style filling hearts displaying the independent 15-day
 * recovery cycle for App Limits.
 */
@Composable
fun LimitsBatteryHeartsRow(
    heartState: HeartState,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 14.dp
) {
    val rawFillFraction = remember(heartState.lastBurnTimestamp) {
        if (heartState.lastBurnTimestamp != null) {
            ((System.currentTimeMillis() - heartState.lastBurnTimestamp) / (15f * 24f * 60f * 60f * 1000f)).coerceIn(0f, 1f)
        } else 0f
    }
    val animatedFillFraction by animateFloatAsState(
        targetValue = rawFillFraction,
        label = "limits_heart_fill"
    )

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = verticalPadding)
            .testTag("limits_heart_counter")
    ) {
        for (i in 0 until 5) {
            val isRemaining = i < heartState.heartsRemaining
            BatteryHeart(
                isRemaining = isRemaining,
                fillFraction = animatedFillFraction,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

/**
 * Scrollable list of per-app time limits displayed inside the "limits" tab of Window 1.
 */
@Composable
fun LimitsTabContent(
    viewModel: PomodoroViewModel?,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false,
    pendingDeepLink: WidgetDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val blockRepository = remember(context) { BlockRepository.getInstance(context) }

    val appLimits by (viewModel?.appLimits?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) })
    val usageMap by (viewModel?.appLimitUsageMap?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyMap()) })
    val limitsHeartState by (viewModel?.limitsHeartState ?: blockRepository.limitsHeartState)
        .collectAsStateWithLifecycle()

    var selectedLimitToEdit by remember { mutableStateOf<AppLimitEntity?>(null) }
    var limitToLock by remember { mutableStateOf<AppLimitEntity?>(null) }
    var limitForEmergencyUnlock by remember { mutableStateOf<AppLimitEntity?>(null) }

    LaunchedEffect(pendingDeepLink?.id) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        val pomodoroRepo = PomodoroRepository.getInstance(context)
        when {
            link.editType == WidgetContract.TYPE_LIMIT && !link.editId.isNullOrBlank() -> {
                val limit = appLimits.firstOrNull { it.packageName == link.editId }
                    ?: pomodoroRepo.getAppLimitByPackage(link.editId)
                if (limit != null) {
                    selectedLimitToEdit = limit
                }
                onConsumeDeepLink()
            }
            link.unlockType == WidgetContract.TYPE_LIMIT && !link.unlockId.isNullOrBlank() -> {
                val limit = appLimits.firstOrNull { it.packageName == link.unlockId }
                    ?: pomodoroRepo.getAppLimitByPackage(link.unlockId)
                if (limit != null) {
                    limitForEmergencyUnlock = limit
                }
                onConsumeDeepLink()
            }
        }
    }

    LaunchedEffect(Unit) {
        blockRepository.checkTimeBasedResets()
        viewModel?.clearExpiredAppLimitLocks()
    }

    LaunchedEffect(appLimits) {
        while (isActive) {
            viewModel?.refreshAppLimitUsage()
            delay(10_000L)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top 5-heart battery-fill indicator row matching Blocks tab placement & styling
        LimitsBatteryHeartsRow(
            heartState = limitsHeartState,
            verticalPadding = if (isLandscape) 6.dp else 8.dp
        )

        Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 10.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (appLimits.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isLandscape) {
                                Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                            } else {
                                Modifier.padding(top = 60.dp, start = 24.dp, end = 24.dp)
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(AppTheme.surfaceColor)
                            .border(1.dp, AppTheme.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassEmpty,
                            contentDescription = "No app limits",
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "No app limits yet",
                        color = AppTheme.primaryText,
                        fontSize = 16.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Tap the + button below to set an app time limit.",
                        color = AppTheme.secondaryText,
                        fontSize = 13.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (isLandscape) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("limits_scroll_container"),
                    contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 4.dp, bottom = 84.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    gridItems(
                        items = appLimits,
                        key = { it.packageName }
                    ) { entity ->
                        val realUsedMillis = usageMap[entity.packageName] ?: 0L
                        LimitCard(
                            entity = entity,
                            realUsedMillis = realUsedMillis,
                            onToggleActive = { newActive ->
                                if (newActive) {
                                    if (!hasOverlayPermission(context)) {
                                        openOverlayPermissionSettings(context)
                                        return@LimitCard
                                    }
                                    if (!hasUsageStatsPermission(context)) {
                                        openUsageAccessSettings(context)
                                        return@LimitCard
                                    }
                                    viewModel?.toggleAppLimitActive(entity, true)
                                } else {
                                    viewModel?.toggleAppLimitActive(entity, false)
                                }
                            },
                            onClick = {
                                selectedLimitToEdit = entity
                            },
                            onLockClick = {
                                if (entity.isActive) {
                                    limitToLock = entity
                                }
                            },
                            onDelete = {
                                viewModel?.removeAppLimit(entity)
                            },
                            onLockedIntercept = {
                                limitForEmergencyUnlock = entity
                            },
                            compact = true
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("limits_scroll_container"),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = appLimits,
                        key = { it.packageName }
                    ) { entity ->
                        val realUsedMillis = usageMap[entity.packageName] ?: 0L
                        LimitCard(
                            entity = entity,
                            realUsedMillis = realUsedMillis,
                            onToggleActive = { newActive ->
                                if (newActive) {
                                    if (!hasOverlayPermission(context)) {
                                        openOverlayPermissionSettings(context)
                                        return@LimitCard
                                    }
                                    if (!hasUsageStatsPermission(context)) {
                                        openUsageAccessSettings(context)
                                        return@LimitCard
                                    }
                                    viewModel?.toggleAppLimitActive(entity, true)
                                } else {
                                    viewModel?.toggleAppLimitActive(entity, false)
                                }
                            },
                            onClick = {
                                selectedLimitToEdit = entity
                            },
                            onLockClick = {
                                if (entity.isActive) {
                                    limitToLock = entity
                                }
                            },
                            onDelete = {
                                viewModel?.removeAppLimit(entity)
                            },
                            onLockedIntercept = {
                                limitForEmergencyUnlock = entity
                            }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(140.dp))
                    }
                }
            }

            selectedLimitToEdit?.let { limit ->
                val appForDialog = remember(limit.packageName, limit.appName) {
                    InstalledApp(
                        name = limit.appName,
                        packageName = limit.packageName,
                        iconBitmap = InstalledAppsManager.getAppIcon(context, limit.packageName)
                    )
                }
                SetLimitTimeDialog(
                    app = appForDialog,
                    initialDurationMillis = limit.limitDurationMillis,
                    onDismiss = { selectedLimitToEdit = null },
                    onConfirm = { newDurationMillis ->
                        viewModel?.saveAppLimit(limit.packageName, limit.appName, newDurationMillis)
                        selectedLimitToEdit = null
                    }
                )
            }

            limitToLock?.let { currentLimit ->
                LimitLockConfigDialog(
                    limitName = currentLimit.appName,
                    onDismiss = { limitToLock = null },
                    onConfirmLock = { futureTimestamp ->
                        if (currentLimit.isActive) {
                            viewModel?.lockAppLimit(currentLimit, futureTimestamp)
                        }
                        limitToLock = null
                    }
                )
            }

            limitForEmergencyUnlock?.let { lockedLimit ->
                val usedMillis = usageMap[lockedLimit.packageName] ?: 0L
                EmergencyUnlockLimitDialog(
                    limit = lockedLimit,
                    usedMillis = usedMillis,
                    heartsRemaining = limitsHeartState.heartsRemaining,
                    onDismiss = { limitForEmergencyUnlock = null },
                    onEmergencyUnlock = {
                        if (viewModel != null) {
                            viewModel.emergencyUnlockAppLimit(lockedLimit)
                        } else {
                            blockRepository.consumeLimitsHeart()
                        }
                        limitForEmergencyUnlock = null
                    },
                    onTemporaryUnlock = {
                        if (viewModel != null) {
                            viewModel.activateTemporaryBypass(lockedLimit.packageName)
                        } else {
                            blockRepository.activateTemporaryBypass(lockedLimit.packageName)
                        }
                        limitForEmergencyUnlock = null
                    }
                )
            }
        }
    }
}

/**
 * Matte Glass Limit Card matching BlockCard styling:
 * 1. Top Row: App Icon + App Name + grey Switch on the right.
 * 2. Middle Row: "Xh Ym used / Ah Bm allowed" on left, Lock button and Delete button on right.
 * 3. Bottom Row: Dark matte green LinearProgressIndicator.
 */
@Composable
fun LimitCard(
    entity: AppLimitEntity,
    realUsedMillis: Long = 0L,
    onToggleActive: (Boolean) -> Unit = {},
    onClick: () -> Unit = {},
    onLockClick: () -> Unit = {},
    onDelete: () -> Unit = {},
    onLockedIntercept: () -> Unit = {},
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isLocked = entity.isLockedNow()
    val cardShape = RoundedCornerShape(24.dp)

    val appIconBitmap = remember(entity.packageName) {
        try {
            val drawable = context.packageManager.getApplicationIcon(entity.packageName)
            InstalledAppsManager.drawableToImageBitmap(drawable)
        } catch (_: Exception) {
            null
        }
    }

    val usedFormatted = formatLimitHoursMinutes(realUsedMillis)
    val allowedFormatted = formatLimitHoursMinutes(entity.limitDurationMillis)
    val progress = if (entity.limitDurationMillis > 0L) {
        (realUsedMillis.toFloat() / entity.limitDurationMillis.toFloat()).coerceIn(0f, 1f)
    } else {
        0.0f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, cardShape)
            .clickable {
                TactileHaptics.lightTick(view)
                if (isLocked) {
                    onLockedIntercept()
                } else {
                    onClick()
                }
            }
            .padding(
                horizontal = if (compact) 16.dp else 18.dp,
                vertical = if (compact) 14.dp else 16.dp
            )
            .testTag("limit_card_${entity.packageName}")
    ) {
        // 1. TOP ROW: App Icon + App Name + Toggle Switch on the right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppTheme.iconBadgeBg)
                    .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (appIconBitmap != null) {
                    Image(
                        bitmap = appIconBitmap,
                        contentDescription = entity.appName,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = entity.appName,
                        tint = AppTheme.secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = entity.appName,
                color = AppTheme.primaryText,
                fontSize = if (compact) 15.sp else 16.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(if (compact) 8.dp else 12.dp))

            Ios26LiquidGlassSwitch(
                checked = entity.isActive,
                onCheckedChange = { checked ->
                    TactileHaptics.lightTick(view)
                    if (isLocked) {
                        onLockedIntercept()
                    } else {
                        onToggleActive(checked)
                    }
                },
                backdropColor = AppTheme.surfaceColor,
                modifier = Modifier.testTag("limit_switch_${entity.packageName}")
            )
        }

        // 2. MIDDLE ROW: Used / Allowed text on left + Lock & Delete buttons on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (compact) 10.dp else 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$usedFormatted / $allowedFormatted",
                color = AppTheme.secondaryText,
                fontSize = 13.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = if (compact) 8.dp else 0.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                val canInteractWithLock = isLocked || entity.isActive
                val padlockInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        if (isLocked) {
                            onLockedIntercept()
                        } else if (entity.isActive) {
                            onLockClick()
                        }
                    },
                    enabled = canInteractWithLock,
                    interactionSource = padlockInteraction,
                    modifier = Modifier
                        .liquidPressBloom(
                            interactionSource = padlockInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            enabled = canInteractWithLock,
                            consumeDragInsideDetach = false
                        )
                        .testTag("limit_padlock_${entity.packageName}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .alpha(if (canInteractWithLock) 1f else 0.4f)
                            .clip(CircleShape)
                            .background(AppTheme.iconBadgeBg)
                            .border(1.dp, AppTheme.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = when {
                                isLocked -> "Locked"
                                !entity.isActive -> "Turn on limit to lock"
                                else -> "Lock limit"
                            },
                            tint = if (isLocked) AppTheme.primaryText else AppTheme.secondaryText,
                            modifier = Modifier
                                .size(15.dp)
                                .liquidPressContentTint(interactionSource = padlockInteraction, enabled = canInteractWithLock)
                        )
                    }
                }

                val deleteInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        if (isLocked) {
                            onLockedIntercept()
                        } else {
                            onDelete()
                        }
                    },
                    interactionSource = deleteInteraction,
                    modifier = Modifier
                        .liquidPressBloom(
                            interactionSource = deleteInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            consumeDragInsideDetach = false
                        )
                        .testTag("limit_delete_button_${entity.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete app limit",
                        tint = AppTheme.secondaryText.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(18.dp)
                            .liquidPressContentTint(interactionSource = deleteInteraction)
                    )
                }
            }
        }

        // 3. BOTTOM ROW: Slim semantic usage progress bar (no stop-indicator dot)
        val clampedProgress = progress.coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (compact) 10.dp else 12.dp, bottom = 2.dp)
                .height(5.dp)
                .clip(CircleShape)
                .background(AppTheme.progressBarTrack)
        ) {
            if (clampedProgress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(clampedProgress)
                        .clip(CircleShape)
                        .background(screenTimeUsageColor((clampedProgress * 105f).toInt()))
                )
            }
        }
    }
}

/**
 * Matte-glass Emergency Unlock popup matching LockedBlockDialog from the blocks tab.
 * Displays the locked duration and limit status, and an "Emergency Unlock" pill button that
 * consumes 1 Limits Heart and removes the lock without deleting the app limit.
 */
@Composable
fun EmergencyUnlockLimitDialog(
    limit: AppLimitEntity,
    usedMillis: Long,
    heartsRemaining: Int,
    onDismiss: () -> Unit,
    onEmergencyUnlock: () -> Unit,
    onTemporaryUnlock: () -> Unit = {}
) {
    val view = LocalView.current
    val expirationMillis = limit.lockExpirationTimestamp ?: 0L
    val formattedDuration = remember(expirationMillis) {
        formatLockRemaining(expirationMillis)
    }
    val usedFormatted = formatLimitHoursMinutes(usedMillis)
    val allowedFormatted = formatLimitHoursMinutes(limit.limitDurationMillis)

    val dialogShape = RoundedCornerShape(24.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (AppTheme.isLight) 0.35f else 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 380.dp)
                    .clip(dialogShape)
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, dialogShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* prevent dismiss */ }
                    )
                    .padding(24.dp)
                    .testTag("locked_limit_dialog"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header with Lock Icon & Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(AppTheme.iconBadgeBg)
                                .border(1.dp, AppTheme.cardBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked",
                                tint = AppTheme.primaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Locked",
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 20.sp
                        )
                    }

                    val closeLimitInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        interactionSource = closeLimitInteraction,
                        modifier = Modifier.liquidPressBloom(
                            interactionSource = closeLimitInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            consumeDragInsideDetach = true
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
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
                                    .liquidPressContentTint(interactionSource = closeLimitInteraction)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "This limit is locked for $formattedDuration.",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${limit.appName} • $usedFormatted used / $allowedFormatted allowed",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 13.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Emergency Unlock Pill Button
                val hasHearts = heartsRemaining > 0
                val emergencyLimitInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        TactileHaptics.confirm(view)
                        onEmergencyUnlock()
                    },
                    enabled = hasHearts,
                    interactionSource = emergencyLimitInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .liquidPressBloom(
                            interactionSource = emergencyLimitInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            enabled = hasHearts,
                            consumeDragInsideDetach = true
                        )
                        .testTag("limits_emergency_unlock_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppTheme.primaryActionBg,
                        contentColor = AppTheme.primaryActionContent,
                        disabledContainerColor = AppTheme.iconBadgeBg,
                        disabledContentColor = AppTheme.secondaryText
                    )
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.liquidPressContentTint(
                            interactionSource = emergencyLimitInteraction,
                            activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral,
                            enabled = hasHearts
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Heart",
                            tint = if (hasHearts) SemanticRed else AppTheme.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Emergency Unlock",
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (hasHearts) {
                        "Consumes 1 heart ($heartsRemaining remaining)"
                    } else {
                        "No hearts remaining. Recovery in progress."
                    },
                    color = if (hasHearts) AppTheme.secondaryText else SemanticRed,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                val tempLimitInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onTemporaryUnlock()
                    },
                    interactionSource = tempLimitInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .liquidPressBloom(
                            interactionSource = tempLimitInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            consumeDragInsideDetach = true
                        )
                        .border(1.dp, AppTheme.cardBorder, CircleShape)
                        .testTag("limits_temporary_unlock_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppTheme.iconBadgeBg,
                        contentColor = AppTheme.primaryText
                    )
                ) {
                    Text(
                        text = "Temporary Unlock (5m)",
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        modifier = Modifier.liquidPressContentTint(interactionSource = tempLimitInteraction)
                    )
                }
            }
        }
    }
}

/**
 * Frosted Glass Lock Configuration Dialog mirroring LockConfigDialog from BlocksTabContent,
 * allowing users to select preset hours or custom days to lock an app limit.
 */
@Composable
fun LimitLockConfigDialog(
    limitName: String,
    onDismiss: () -> Unit,
    onConfirmLock: (Long) -> Unit
) {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val presets = listOf(1, 3, 5, 8, 12) // hours
    var selectedPresetHours by remember { mutableStateOf<Int?>(1) } // default 1hr
    var customDaysInput by remember { mutableStateOf("") }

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
                    .testTag("limit_lock_config_dialog")
            ) {
                // Header Row: Title & Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lock this limit?",
                        color = AppTheme.primaryText,
                        fontSize = 20.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("limit_lock_dialog_title")
                    )

                    val closeLockConfigInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        interactionSource = closeLockConfigInteraction,
                        modifier = Modifier
                            .liquidPressBloom(
                                interactionSource = closeLockConfigInteraction,
                                shape = CircleShape,
                                expandAmount = 0.08f,
                                consumeDragInsideDetach = true
                            )
                            .testTag("limit_lock_dialog_close_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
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
                                    .liquidPressContentTint(interactionSource = closeLockConfigInteraction)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Enforce \"$limitName\" strictly. Limit cannot be edited or deleted until the lock expires.",
                    color = AppTheme.secondaryText,
                    fontSize = 13.sp,
                    fontFamily = AppTheme.fontFamily
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Time Presets
                Text(
                    text = "Time Presets",
                    color = AppTheme.primaryText,
                    fontSize = 14.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    presets.forEach { hours ->
                        val isSelected = selectedPresetHours == hours && customDaysInput.isBlank()
                        val chipInteraction = remember(hours) { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .liquidPressBloom(
                                    interactionSource = chipInteraction,
                                    shape = CircleShape,
                                    expandAmount = 0.06f,
                                    consumeDragInsideDetach = true
                                )
                                .clip(CircleShape)
                                .background(if (isSelected) AppTheme.primaryActionBg else AppTheme.iconBadgeBg)
                                .border(
                                    1.dp,
                                    if (isSelected) AppTheme.primaryActionBg else AppTheme.cardBorder,
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.lightTick(view)
                                    selectedPresetHours = hours
                                    customDaysInput = ""
                                    focusManager.clearFocus()
                                }
                                .testTag("limit_lock_chip_${hours}hr"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${hours}h",
                                color = if (isSelected) AppTheme.primaryActionContent else AppTheme.primaryText,
                                fontSize = 13.sp,
                                fontFamily = AppTheme.fontFamily,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.liquidPressContentTint(
                                    interactionSource = chipInteraction,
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

                Spacer(modifier = Modifier.height(20.dp))

                // Custom Days Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Number of days",
                        color = AppTheme.primaryText,
                        fontSize = 15.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal
                    )

                    Box(modifier = Modifier.width(90.dp)) {
                        LimitLockUnderlineDaysTextField(
                            value = customDaysInput,
                            onValueChange = { input ->
                                customDaysInput = input
                                if (input.isNotBlank()) {
                                    selectedPresetHours = null
                                }
                            },
                            placeholder = "Days",
                            tag = "limit_lock_days_input"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                val doneLockLimitInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        TactileHaptics.doubleTick(view)
                        val days = customDaysInput.toIntOrNull()
                        val durationMillis = when {
                            days != null && days > 0 -> days.toLong() * 24L * 60L * 60L * 1000L
                            selectedPresetHours != null -> selectedPresetHours!!.toLong() * 60L * 60L * 1000L
                            else -> 1L * 60L * 60L * 1000L
                        }
                        val futureTimestamp = System.currentTimeMillis() + durationMillis
                        onConfirmLock(futureTimestamp)
                    },
                    interactionSource = doneLockLimitInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .liquidPressBloom(
                            interactionSource = doneLockLimitInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            consumeDragInsideDetach = true
                        )
                        .testTag("limit_lock_dialog_done_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppTheme.primaryActionBg,
                        contentColor = AppTheme.primaryActionContent
                    )
                ) {
                    Text(
                        text = "Done",
                        fontSize = 15.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.liquidPressContentTint(
                            interactionSource = doneLockLimitInteraction,
                            activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LimitLockUnderlineDaysTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tag: String
) {
    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = AppTheme.secondaryText,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            BasicTextField(
                value = value,
                onValueChange = { input ->
                    if (input.all { it.isDigit() } && input.length <= 3) {
                        onValueChange(input)
                    }
                },
                textStyle = TextStyle(
                    color = AppTheme.primaryText,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End
                ),
                cursorBrush = SolidColor(AppTheme.primaryText),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(tag)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(if (AppTheme.isLight) Color(0xFFD1D1D6) else Color.White.copy(alpha = 0.2f))
        )
    }
}
