package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLimitEntity
import com.example.haptics.TactileHaptics
import com.example.model.HeartState
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository
import com.example.ui.components.AnchoredMenuAction
import com.example.ui.components.AnchoredMenuRequest
import com.example.ui.components.CurtainTransitionConfig
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.LiquidSegmentedTabsSlider
import com.example.ui.components.LocalAnchoredMenuContainer
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.curtainCascadeItem
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SemanticRed
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings
import com.example.viewmodel.LimitUiModel
import com.example.viewmodel.PomodoroViewModel
import com.example.widget.WidgetContract
import com.example.widget.WidgetDeepLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Resolves a limit logo key to an [ImageVector], adding `"hourglass"` and `"gaming"`
 * locally without modifying `GoalCatalog.kt`.
 */
internal fun resolveLimitIconVector(key: String): ImageVector = when (key) {
    "hourglass" -> Icons.Default.HourglassEmpty
    "gaming" -> Icons.Outlined.SportsEsports
    else -> GoalCatalog.vectorForKey(key)
}

/**
 * Formats milliseconds into compact Chrono readout:
 * - `< 60m`: `"42m"`, `"0m"`
 * - `>= 60m`: `"1h 0m"`, `"2h 15m"`
 */
internal fun formatCompactLimitTime(durationMillis: Long): String {
    val totalMinutes = durationMillis.coerceAtLeast(0L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) "${hours}h ${minutes}m" else "${minutes}m"
}

/**
 * Formats minutes into compact Chrono readout (`"45m"`, `"1h 00m"`, `"2h 30m"`).
 */
internal fun formatLimitDurationMinutes(totalMinutes: Int, padMinutesWhenHours: Boolean = true): String {
    val clamped = totalMinutes.coerceAtLeast(0)
    val hours = clamped / 60
    val minutes = clamped % 60
    return if (hours > 0) {
        val mStr = if (padMinutesWhenHours) minutes.toString().padStart(2, '0') else minutes.toString()
        "${hours}h ${mStr}m"
    } else {
        "${minutes}m"
    }
}

private fun formatLimitUnlockTimestamp(targetMillis: Long): String {
    val nowCal = Calendar.getInstance()
    val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }
    val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    val timePart = timeFmt.format(Date(targetMillis))
    val isSameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    return if (isSameDay) {
        "Today, $timePart"
    } else {
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        "${dayFmt.format(Date(targetMillis))}, $timePart"
    }
}

/**
 * Centered row of 5 battery-style filling hearts displaying the independent 15-day
 * recovery cycle for App Limits. Preserved for backwards compatibility.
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
 * Window 2 — Phase 3 (`Limits` tab) dashboard replicating `BlocksTabContent.kt` 1:1
 * in card hierarchy, matte-glass finish, 29-dot Chrono indicator, 3-dot anchored menu,
 * in-place Strict Lock morph, and Undo metaball deletion.
 *
 * Note: The 5-heart row is hosted in `TasksWindow.kt` directly beneath the segmented tabs
 * pill to match `Blocks` positioning and animation identically.
 */
@Composable
fun LimitsTabContent(
    viewModel: PomodoroViewModel?,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false,
    pendingDeepLink: WidgetDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    activeMenuAnchorId: String? = null,
    onOpenMenu: (AnchoredMenuRequest) -> Unit = {},
    onRequestLockMorph: ((LimitUiModel) -> Unit)? = null,
    onEditLimit: ((LimitUiModel) -> Unit)? = null,
    onDeleteLimitGroup: ((LimitUiModel) -> Unit)? = null,
    onDeleteLimit: ((AppLimitEntity) -> Unit)? = null,
    onLockedIntercept: ((LimitUiModel) -> Unit)? = null,
    curtainConfig: CurtainTransitionConfig = CurtainTransitionConfig()
) {
    val context = LocalContext.current
    val blockRepository = remember(context) { BlockRepository.getInstance(context) }

    val limitGroups by (viewModel?.limitGroups?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) })
    val usageMap by (viewModel?.appLimitUsageMap?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyMap()) })
    val limitsHeartState by (viewModel?.limitsHeartState ?: blockRepository.limitsHeartState)
        .collectAsStateWithLifecycle()

    var localLimitToLock by remember { mutableStateOf<LimitUiModel?>(null) }
    var localLimitForEmergencyUnlock by remember { mutableStateOf<LimitUiModel?>(null) }

    LaunchedEffect(pendingDeepLink?.id) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        val pomodoroRepo = PomodoroRepository.getInstance(context)
        when {
            link.editType == WidgetContract.TYPE_LIMIT && !link.editId.isNullOrBlank() -> {
                val matchedGroup = limitGroups.firstOrNull {
                    it.id == link.editId || link.editId in it.apps
                }
                if (matchedGroup != null) {
                    if (matchedGroup.isLockedNow()) {
                        if (onLockedIntercept != null) onLockedIntercept(matchedGroup)
                        else localLimitForEmergencyUnlock = matchedGroup
                    } else {
                        onEditLimit?.invoke(matchedGroup)
                    }
                } else {
                    val entity = pomodoroRepo.getAppLimitByPackage(link.editId)
                    if (entity != null) {
                        val fallback = LimitUiModel(
                            id = entity.packageName,
                            name = entity.appName,
                            apps = listOf(entity.packageName),
                            limitDurationMillis = entity.limitDurationMillis,
                            isActive = entity.isActive,
                            lockExpirationTimestamp = entity.lockExpirationTimestamp,
                            entities = listOf(entity),
                            isGroupMetadata = false
                        )
                        if (fallback.isLockedNow()) {
                            if (onLockedIntercept != null) onLockedIntercept(fallback)
                            else localLimitForEmergencyUnlock = fallback
                        } else {
                            onEditLimit?.invoke(fallback)
                        }
                    }
                }
                onConsumeDeepLink()
            }
            link.unlockType == WidgetContract.TYPE_LIMIT && !link.unlockId.isNullOrBlank() -> {
                val matchedGroup = limitGroups.firstOrNull {
                    it.id == link.unlockId || link.unlockId in it.apps
                }
                if (matchedGroup != null) {
                    if (onLockedIntercept != null) onLockedIntercept(matchedGroup)
                    else localLimitForEmergencyUnlock = matchedGroup
                } else {
                    val entity = pomodoroRepo.getAppLimitByPackage(link.unlockId)
                    if (entity != null) {
                        val fallback = LimitUiModel(
                            id = entity.packageName,
                            name = entity.appName,
                            apps = listOf(entity.packageName),
                            limitDurationMillis = entity.limitDurationMillis,
                            isActive = entity.isActive,
                            lockExpirationTimestamp = entity.lockExpirationTimestamp,
                            entities = listOf(entity),
                            isGroupMetadata = false
                        )
                        if (onLockedIntercept != null) onLockedIntercept(fallback)
                        else localLimitForEmergencyUnlock = fallback
                    }
                }
                onConsumeDeepLink()
            }
        }
    }

    LaunchedEffect(Unit) {
        blockRepository.checkTimeBasedResets()
        viewModel?.clearExpiredAppLimitLocks()
    }

    LaunchedEffect(limitGroups) {
        while (isActive) {
            viewModel?.refreshAppLimitUsage()
            delay(10_000L)
        }
    }

    val handleToggle: (LimitUiModel, Boolean) -> Unit = { group, newActive ->
        if (newActive) {
            if (!hasOverlayPermission(context)) {
                openOverlayPermissionSettings(context)
            } else if (!hasUsageStatsPermission(context)) {
                openUsageAccessSettings(context)
            } else {
                viewModel?.toggleLimitGroupActive(group, true)
            }
        } else {
            viewModel?.toggleLimitGroupActive(group, false)
        }
    }

    val handleDelete: (LimitUiModel) -> Unit = { group ->
        when {
            onDeleteLimitGroup != null -> onDeleteLimitGroup(group)
            group.entities.size == 1 && onDeleteLimit != null -> onDeleteLimit(group.entities.first())
            else -> viewModel?.removeLimitGroup(group)
        }
    }

    val handleLockClick: (LimitUiModel) -> Unit = { group ->
        if (group.isActive) {
            if (onRequestLockMorph != null) {
                onRequestLockMorph(group)
            } else {
                localLimitToLock = group
            }
        }
    }

    val handleIntercept: (LimitUiModel) -> Unit = { group ->
        if (onLockedIntercept != null) {
            onLockedIntercept(group)
        } else {
            localLimitForEmergencyUnlock = group
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (limitGroups.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .curtainCascadeItem(index = 1, config = curtainConfig)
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
                    text = "Tap the + button below to create a daily time limit.",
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
                gridItemsIndexed(
                    items = limitGroups,
                    key = { _, it -> it.id }
                ) { idx, group ->
                    val realUsedMillis = group.usedMillisFrom(usageMap)
                    LimitCard(
                        limit = group,
                        realUsedMillis = realUsedMillis,
                        activeMenuAnchorId = activeMenuAnchorId,
                        onOpenMenu = onOpenMenu,
                        onToggleActive = { checked -> handleToggle(group, checked) },
                        onEditLimit = { onEditLimit?.invoke(group) },
                        onLockClick = { handleLockClick(group) },
                        onDeleteLimit = { handleDelete(group) },
                        onLockedIntercept = { handleIntercept(group) },
                        modifier = Modifier.curtainCascadeItem(index = idx + 1, config = curtainConfig),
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(
                    items = limitGroups,
                    key = { _, it -> it.id }
                ) { idx, group ->
                    val realUsedMillis = group.usedMillisFrom(usageMap)
                    LimitCard(
                        limit = group,
                        realUsedMillis = realUsedMillis,
                        activeMenuAnchorId = activeMenuAnchorId,
                        onOpenMenu = onOpenMenu,
                        onToggleActive = { checked -> handleToggle(group, checked) },
                        onEditLimit = { onEditLimit?.invoke(group) },
                        onLockClick = { handleLockClick(group) },
                        onDeleteLimit = { handleDelete(group) },
                        onLockedIntercept = { handleIntercept(group) },
                        modifier = Modifier.curtainCascadeItem(index = idx + 1, config = curtainConfig)
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(140.dp))
                }
            }
        }

        // Local fallback Strict Lock modal when caller does not host in-place anchored morph
        localLimitToLock?.let { targetLimit ->
            LiquidElasticDialogHost(
                isOpen = true,
                onRequestClose = { localLimitToLock = null },
                onClosed = { localLimitToLock = null }
            ) { dismissSmoothly ->
                LimitStrictLockContent(
                    limitName = targetLimit.name,
                    onDismiss = { dismissSmoothly { localLimitToLock = null } },
                    onConfirmLock = { futureTimestamp ->
                        dismissSmoothly {
                            if (targetLimit.isActive) {
                                viewModel?.lockLimitGroup(targetLimit, futureTimestamp)
                            }
                            localLimitToLock = null
                        }
                    }
                )
            }
        }

        // Local fallback Emergency Unlock dialog when caller does not hoist it
        localLimitForEmergencyUnlock?.let { lockedLimit ->
            val usedMillis = lockedLimit.usedMillisFrom(usageMap)
            LockedLimitGroupDialog(
                limit = lockedLimit,
                usedMillis = usedMillis,
                heartsRemaining = limitsHeartState.heartsRemaining,
                onDismiss = { localLimitForEmergencyUnlock = null },
                onEmergencyUnlock = {
                    if (viewModel != null) {
                        viewModel.emergencyUnlockLimitGroup(lockedLimit)
                    } else {
                        blockRepository.consumeLimitsHeart()
                    }
                    localLimitForEmergencyUnlock = null
                },
                onTemporaryUnlock = {
                    if (viewModel != null) {
                        viewModel.activateTemporaryBypassForGroup(lockedLimit)
                    } else {
                        lockedLimit.apps.forEach { blockRepository.activateTemporaryBypass(it) }
                    }
                    localLimitForEmergencyUnlock = null
                }
            )
        }
    }
}

/**
 * Shared 44.dp rounded-square badge for Limit cards.
 * Supports `"hourglass"` and `"gaming"` keys locally and delegates standard icons,
 * emojis, and single/2×2 app icon clusters to [BlockIconBadge].
 */
@Composable
internal fun LimitIconBadge(
    iconKey: String?,
    isEmoji: Boolean,
    apps: List<String>,
    themeColor: Color,
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    if (!isEmoji && (iconKey == "hourglass" || iconKey == "gaming")) {
        val shape = RoundedCornerShape(cornerRadius)
        Box(
            modifier = modifier
                .size(size)
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(themeColor.copy(alpha = 0.16f), Color.Transparent),
                            center = center,
                            radius = size.toPx() * 0.85f
                        ),
                        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                    )
                }
                .background(themeColor.copy(alpha = 0.14f), shape)
                .border(1.dp, themeColor.copy(alpha = 0.40f), shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = resolveLimitIconVector(iconKey),
                contentDescription = iconKey,
                tint = themeColor,
                modifier = Modifier.size(size * 0.50f)
            )
        }
    } else {
        BlockIconBadge(
            iconKey = iconKey,
            isEmoji = isEmoji,
            restrictedApps = apps,
            themeColor = themeColor,
            size = size,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
    }
}

/**
 * Matte-glass Limit card matching `BlockCard` 1:1:
 * - Vertical dark matte-glass gradient (`#16161A` -> `#111114`), 22dp corners, radial theme glow,
 *   1dp theme-colored hairline border on active/locked limits.
 * - Top Row: 44dp icon badge + title/subtitle + `Ios26LiquidGlassSwitch` + 3-dot `⋮` menu button.
 * - Middle Row: Tiny stopwatch icon + `"Time (42m / 1h 0m)"` in tabular numerals.
 * - Bottom Row: Exact 29-dot tightly spaced progress indicator with white core & theme glow halo.
 */
@Composable
fun LimitCard(
    limit: LimitUiModel,
    realUsedMillis: Long = 0L,
    activeMenuAnchorId: String? = null,
    onOpenMenu: (AnchoredMenuRequest) -> Unit = {},
    onToggleActive: (Boolean) -> Unit = {},
    onEditLimit: () -> Unit = {},
    onLockClick: () -> Unit = {},
    onDeleteLimit: () -> Unit = {},
    onLockedIntercept: () -> Unit = {},
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val anchoredContainer = LocalAnchoredMenuContainer.current

    val now = System.currentTimeMillis()
    val lockExp = limit.lockExpirationTimestamp
    val isLocked = lockExp != null && now < lockExp
    val limitThemeColor = limit.colorHex?.let { Color(it) } ?: AppTheme.accentAmber
    val cardShape = RoundedCornerShape(22.dp)

    val anchorId = "limit_${limit.id}"
    val isMenuAnchorActive = activeMenuAnchorId == anchorId
    var menuButtonCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val cardBgBrush = remember(isLight) {
        if (isLight) {
            Brush.verticalGradient(listOf(Color(0xFFF8F8FB), Color(0xFFF1F1F5)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF16161A), Color(0xFF111114)))
        }
    }
    val glassBorderTop = AppTheme.glassBorderTopColor
    val glassBorderBottom = AppTheme.glassBorderBottomColor
    val cardBorderBrush = if (limit.isActive || isLocked) {
        Brush.verticalGradient(
            listOf(
                limitThemeColor.copy(alpha = 0.34f),
                limitThemeColor.copy(alpha = 0.16f)
            )
        )
    } else {
        Brush.verticalGradient(listOf(glassBorderTop, glassBorderBottom))
    }

    val appCount = limit.apps.size
    val appCountLabel = if (appCount == 1) "1 app" else "$appCount apps"
    val statusLine = when {
        isLocked -> "Locked · $appCountLabel · ${formatLockRemaining(lockExp, now)} left"
        limit.isActive -> "Active · $appCountLabel"
        else -> "Paused · $appCountLabel"
    }

    val usedFormatted = formatCompactLimitTime(realUsedMillis)
    val allowedFormatted = formatCompactLimitTime(limit.limitDurationMillis)
    val rawProgress = if (limit.limitDurationMillis > 0L && (limit.isActive || realUsedMillis > 0L)) {
        (realUsedMillis.toFloat() / limit.limitDurationMillis.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgressState = animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f),
        label = "limit_dot_progress_${limit.id}"
    )

    val cardInteractionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(cardBgBrush, cardShape)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            limitThemeColor.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.12f),
                        radius = size.maxDimension * 0.72f
                    ),
                    cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                )
            }
            .border(1.dp, cardBorderBrush, cardShape)
            .clickable(
                interactionSource = cardInteractionSource,
                indication = null
            ) {
                TactileHaptics.lightTick(view)
                if (isLocked) {
                    onLockedIntercept()
                } else {
                    onEditLimit()
                }
            }
            .padding(
                horizontal = if (compact) 16.dp else 18.dp,
                vertical = 15.dp
            )
            .testTag("limit_card_${limit.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. TOP ROW: Badge + Name/Status + Liquid Switch + 3-dot Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LimitIconBadge(
                    iconKey = limit.iconKey,
                    isEmoji = limit.isEmoji,
                    apps = limit.apps,
                    themeColor = limitThemeColor,
                    size = 44.dp,
                    cornerRadius = 13.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = limit.name,
                        color = AppTheme.primaryText,
                        fontSize = 16.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLocked) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = AppTheme.accentAmber,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = statusLine,
                            color = if (isLocked) AppTheme.accentAmber else AppTheme.secondaryText,
                            fontSize = 12.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Normal,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Ios26LiquidGlassSwitch(
                    checked = limit.isActive,
                    onCheckedChange = { checked ->
                        TactileHaptics.lightTick(view)
                        if (isLocked) {
                            onLockedIntercept()
                        } else {
                            onToggleActive(checked)
                        }
                    },
                    backdropColor = if (isLight) Color(0xFFF4F4F8) else Color(0xFF141418),
                    modifier = Modifier.testTag("limit_switch_${limit.id}")
                )

                // 3-dot Menu Button (48.dp touch target, 32.dp visual)
                val accentAmber = AppTheme.accentAmber
                val menuInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer { alpha = if (isMenuAnchorActive) 0f else 1f }
                        .onGloballyPositioned { coords -> menuButtonCoords = coords }
                        .clickable(
                            enabled = !isMenuAnchorActive,
                            interactionSource = menuInteraction,
                            indication = null
                        ) {
                            TactileHaptics.lightTick(view)
                            val bounds = anchoredContainer?.boundsInContainer(menuButtonCoords) ?: Rect.Zero
                            val lockAction = if (!isLocked) {
                                AnchoredMenuAction(
                                    label = "Lock",
                                    icon = Icons.Default.LockOpen,
                                    testTag = "limit_padlock_${limit.id}",
                                    enabled = limit.isActive,
                                    subtitle = if (limit.isActive) null else "Turn on limit to lock",
                                    accentColor = accentAmber,
                                    morphsInPlace = limit.isActive,
                                    onClick = { onLockClick() }
                                )
                            } else {
                                AnchoredMenuAction(
                                    label = "Unlock",
                                    icon = Icons.Default.Lock,
                                    testTag = "limit_padlock_${limit.id}",
                                    enabled = true,
                                    accentColor = accentAmber,
                                    onClick = { onLockedIntercept() }
                                )
                            }
                            val editAction = AnchoredMenuAction(
                                label = "Edit",
                                icon = Icons.Rounded.Edit,
                                testTag = "limit_menu_edit_${limit.id}",
                                accentColor = limitThemeColor,
                                onClick = {
                                    if (isLocked) onLockedIntercept() else onEditLimit()
                                }
                            )
                            val deleteAction = AnchoredMenuAction(
                                label = "Delete",
                                icon = Icons.Rounded.Delete,
                                testTag = "limit_delete_button_${limit.id}",
                                isDestructive = true,
                                onClick = {
                                    if (isLocked) onLockedIntercept() else onDeleteLimit()
                                }
                            )
                            onOpenMenu(
                                AnchoredMenuRequest(
                                    anchorId = anchorId,
                                    anchorBoundsInContainer = bounds,
                                    actions = listOf(lockAction, editAction, deleteAction),
                                    menuTestTag = "limit_menu_${limit.id}"
                                )
                            )
                        }
                        .testTag("limit_menu_button_${limit.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .liquidPressBloom(
                                interactionSource = menuInteraction,
                                shape = CircleShape,
                                expandAmount = 0.0f,
                                enableStretch = false,
                                consumeDragInsideDetach = false,
                                primaryGlowColor = limitThemeColor
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Limit options",
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // 2. MIDDLE: Compact Chrono Usage Readout
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = "Time used",
                    tint = AppTheme.secondaryBodyText,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Time ($usedFormatted / $allowedFormatted)",
                    color = AppTheme.secondaryBodyText,
                    fontSize = 13.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 3. BOTTOM: Exact 29-Dot Tightly Spaced Chrono Progress Bar
            Spacer(modifier = Modifier.height(10.dp))

            val emptyDotColor = if (isLight) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.38f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val progress = animatedProgressState.value
                val dotCount = 29
                val minRadius = 2.1.dp.toPx()
                val maxRadius = 3.3.dp.toPx()
                val horizontalPad = maxRadius * 1.2f
                val usableW = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
                val cy = size.height * 0.5f

                for (i in 0 until dotCount) {
                    val t = i.toFloat() / (dotCount - 1).toFloat()
                    val cx = horizontalPad + t * usableW
                    val dotCenter = Offset(cx, cy)
                    val dotFill = ((progress * dotCount.toFloat()) - i).coerceIn(0f, 1f)

                    if (dotFill > 0.01f) {
                        val inflatedRadius = lerp(minRadius, maxRadius, dotFill)
                        val haloRadius = inflatedRadius * 2.35f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    limitThemeColor.copy(alpha = 0.65f * dotFill),
                                    limitThemeColor.copy(alpha = 0.22f * dotFill),
                                    Color.Transparent
                                ),
                                center = dotCenter,
                                radius = haloRadius
                            ),
                            radius = haloRadius,
                            center = dotCenter
                        )
                        drawCircle(
                            color = lerp(emptyDotColor, limitThemeColor, dotFill),
                            radius = inflatedRadius,
                            center = dotCenter
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = dotFill),
                            radius = inflatedRadius * 0.68f,
                            center = dotCenter
                        )
                    } else {
                        drawCircle(
                            color = emptyDotColor,
                            radius = minRadius,
                            center = dotCenter
                        )
                    }
                }
            }
        }
    }
}

/**
 * Intercept popup shown when a user interacts with a locked limit group.
 * Mirrors `LockedBlockDialog` pixel-for-pixel with the 5-heart vault preview.
 */
@Composable
fun LockedLimitGroupDialog(
    limit: LimitUiModel,
    usedMillis: Long,
    heartsRemaining: Int,
    onDismiss: () -> Unit,
    onEmergencyUnlock: () -> Unit,
    onTemporaryUnlock: () -> Unit = {}
) {
    val expirationMillis = limit.lockExpirationTimestamp ?: 0L
    val usedFormatted = formatCompactLimitTime(usedMillis)
    val allowedFormatted = formatCompactLimitTime(limit.limitDurationMillis)
    LockedLimitModalContent(
        limitName = limit.name,
        expirationMillis = expirationMillis,
        usageSummary = "${limit.name} · $usedFormatted / $allowedFormatted",
        heartsRemaining = heartsRemaining,
        onDismiss = onDismiss,
        onEmergencyUnlock = onEmergencyUnlock,
        onTemporaryUnlock = onTemporaryUnlock
    )
}

/**
 * Matte-glass Emergency Unlock popup preserving the existing signature used by
 * `AppLimitSelectorScreen.kt` while upgrading its visual craft to match `LockedBlockDialog`.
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
    val expirationMillis = limit.lockExpirationTimestamp ?: 0L
    val usedFormatted = formatCompactLimitTime(usedMillis)
    val allowedFormatted = formatCompactLimitTime(limit.limitDurationMillis)
    LockedLimitModalContent(
        limitName = limit.appName,
        expirationMillis = expirationMillis,
        usageSummary = "${limit.appName} · $usedFormatted / $allowedFormatted",
        heartsRemaining = heartsRemaining,
        onDismiss = onDismiss,
        onEmergencyUnlock = onEmergencyUnlock,
        onTemporaryUnlock = onTemporaryUnlock
    )
}

@Composable
private fun LockedLimitModalContent(
    limitName: String,
    expirationMillis: Long,
    usageSummary: String,
    heartsRemaining: Int,
    onDismiss: () -> Unit,
    onEmergencyUnlock: () -> Unit,
    onTemporaryUnlock: () -> Unit
) {
    val view = LocalView.current
    val formattedDuration = remember(expirationMillis) {
        formatLockRemaining(expirationMillis)
    }
    val formattedClockTime = remember(expirationMillis) {
        formatLimitUnlockTimestamp(expirationMillis)
    }
    val hasHearts = heartsRemaining > 0
    val accentAmber = AppTheme.accentAmber

    LiquidElasticDialogHost(
        isOpen = true,
        onRequestClose = onDismiss,
        onClosed = onDismiss
    ) { dismissSmoothly ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("locked_limit_dialog")
        ) {
            MatteGlassIconButton(
                icon = Icons.Default.Close,
                contentDescription = "Close",
                onClick = { dismissSmoothly(onDismiss) },
                size = 36.dp,
                iconSize = 17.dp,
                tint = AppTheme.secondaryText,
                consumeDragInsideDetach = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(accentAmber.copy(alpha = 0.28f), Color.Transparent),
                                    center = center,
                                    radius = size.maxDimension * 0.95f
                                ),
                                radius = size.maxDimension * 0.95f
                            )
                        }
                        .background(accentAmber.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, accentAmber.copy(alpha = 0.40f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = accentAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Locked",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 21.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "$limitName cannot be edited or bypassed right now",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Recessed Heart Vault Preview Box
                MatteGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = AppTheme.recessedTrackColor.copy(alpha = 0.72f),
                    clipContent = false,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until 5) {
                                val isRemaining = i < heartsRemaining
                                val isNextToConsume = hasHearts && i == heartsRemaining - 1
                                FlatMinimalHeart(
                                    isRemaining = isRemaining,
                                    fillFraction = 0f,
                                    size = 22.dp,
                                    showConsumeDot = isNextToConsume
                                )
                            }
                        }
                        Text(
                            text = if (hasHearts) {
                                "Consumes 1 heart · $heartsRemaining remaining"
                            } else {
                                "No hearts remaining · Recovery in progress"
                            },
                            color = if (hasHearts) AppTheme.secondaryBodyText else SemanticRed,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = accentAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Expires in $formattedDuration ($formattedClockTime)",
                        color = AppTheme.secondaryBodyText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = usageSummary,
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Emergency Unlock Pill
                val emergencyInteraction = remember { MutableInteractionSource() }
                val emergencyPhysics = rememberLiquidJellyPhysics()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .zIndex(if (emergencyPhysics.isElevated) 2f else 0f)
                        .liquidPressBloom(
                            interactionSource = emergencyInteraction,
                            shape = RoundedCornerShape(18.dp),
                            expandAmount = 0.055f,
                            primaryGlowColor = SemanticRed,
                            secondaryGlowColor = AppTheme.accentCoral,
                            enabled = hasHearts,
                            enableStretch = hasHearts,
                            consumeDragInsideDetach = true,
                            shadowCornerRadius = 18.dp,
                            externalPhysics = emergencyPhysics
                        )
                        .background(
                            color = if (hasHearts) SemanticRed.copy(alpha = 0.16f) else AppTheme.iconBadgeBg,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (hasHearts) SemanticRed.copy(alpha = 0.72f) else AppTheme.cardBorder,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable(
                            enabled = hasHearts,
                            interactionSource = emergencyInteraction,
                            indication = null
                        ) {
                            TactileHaptics.confirm(view)
                            dismissSmoothly(onEmergencyUnlock)
                        }
                        .testTag("limits_emergency_unlock_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlatMinimalHeart(
                            isRemaining = hasHearts,
                            fillFraction = 0f,
                            size = 18.dp
                        )
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "Emergency Unlock",
                                color = if (hasHearts) {
                                    if (AppTheme.isLight) Color(0xFFB32D26) else Color(0xFFFFB4AE)
                                } else {
                                    AppTheme.secondaryText
                                },
                                fontFamily = AppTheme.fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                modifier = Modifier.liquidPressContentTint(
                                    interactionSource = emergencyInteraction,
                                    activeColor = SemanticRed,
                                    enabled = hasHearts,
                                    physics = emergencyPhysics
                                )
                            )
                            Text(
                                text = "Consumes 1 heart from vault",
                                color = if (hasHearts) {
                                    AppTheme.secondaryBodyText.copy(alpha = 0.85f)
                                } else {
                                    AppTheme.secondaryText.copy(alpha = 0.65f)
                                },
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Temporary Unlock (5m) Pill
                val tempInteraction = remember { MutableInteractionSource() }
                val tempPhysics = rememberLiquidJellyPhysics()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .zIndex(if (tempPhysics.isElevated) 2f else 0f)
                        .liquidPressBloom(
                            interactionSource = tempInteraction,
                            shape = RoundedCornerShape(16.dp),
                            expandAmount = 0.055f,
                            primaryGlowColor = accentAmber,
                            secondaryGlowColor = AppTheme.accentCoral,
                            enableStretch = true,
                            consumeDragInsideDetach = true,
                            shadowCornerRadius = 16.dp,
                            externalPhysics = tempPhysics
                        )
                        .background(AppTheme.elevatedSurfaceColor, RoundedCornerShape(16.dp))
                        .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = tempInteraction,
                            indication = null
                        ) {
                            TactileHaptics.lightTick(view)
                            dismissSmoothly(onTemporaryUnlock)
                        }
                        .testTag("limits_temporary_unlock_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = accentAmber,
                            modifier = Modifier
                                .size(17.dp)
                                .liquidPressContentTint(
                                    interactionSource = tempInteraction,
                                    activeColor = accentAmber,
                                    physics = tempPhysics
                                )
                        )
                        Text(
                            text = "Temporary Unlock (5m)",
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = tempInteraction,
                                activeColor = accentAmber,
                                physics = tempPhysics
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Emergency unlock consumes 1 heart. Hearts recover 1 per 15 days.",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

/**
 * Upgraded Strict Lock Configuration Dialog preserving the public signature
 * while using the exact elastic matte-glass `LimitStrictLockContent` modal.
 */
@Composable
fun LimitLockConfigDialog(
    limitName: String,
    onDismiss: () -> Unit,
    onConfirmLock: (Long) -> Unit
) {
    LiquidElasticDialogHost(
        isOpen = true,
        onRequestClose = onDismiss,
        onClosed = onDismiss
    ) { dismissSmoothly ->
        LimitStrictLockContent(
            limitName = limitName,
            onDismiss = { dismissSmoothly(onDismiss) },
            onConfirmLock = { targetTs -> dismissSmoothly { onConfirmLock(targetTs) } }
        )
    }
}

/**
 * Strict Lock configuration content hosted either inside the in-place anchored morphing
 * overlay from `TasksWindow` or standalone inside [LimitLockConfigDialog].
 * Mirrors `LockConfigContent` from `BlocksTabContent.kt` 1:1.
 */
@Composable
fun LimitStrictLockContent(
    limitName: String,
    onDismiss: () -> Unit,
    onConfirmLock: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral

    val modeTabs = remember { listOf("hours" to "Hours", "days" to "Days") }
    var activeMode by remember { mutableStateOf("hours") }

    // Default 00 hr : 45 min matching the Limits Strict Lock spec
    var selectedHours by remember { mutableIntStateOf(0) }
    var selectedMinutes by remember { mutableIntStateOf(45) }
    val hourPresets = remember { listOf(1, 3, 5, 8, 12) }
    val hourValues = remember { (0..23).toList() }
    val minuteValues = remember { listOf(0, 5, 10, 15, 20, 30, 45) }

    var selectedDays by remember { mutableIntStateOf(1) }
    var customDaysInput by remember { mutableStateOf("") }
    val dayPresets = remember { listOf(1, 3, 7, 14) }
    val dayValues = remember { (1..30).toList() }

    val durationMillis by remember {
        derivedStateOf {
            if (activeMode == "hours") {
                (selectedHours.toLong() * 60L + selectedMinutes.toLong()) * 60L * 1000L
            } else {
                val typed = customDaysInput.toIntOrNull()
                val effectiveDays = if (typed != null && typed > 0) typed else selectedDays
                effectiveDays.toLong() * 24L * 60L * 60L * 1000L
            }
        }
    }

    val isZeroDuration = activeMode == "hours" && selectedHours == 0 && selectedMinutes == 0
    val isConfirmEnabled = !isZeroDuration && durationMillis > 0L

    val previewEndMillis = System.currentTimeMillis() + durationMillis
    val formattedEndTime = remember(durationMillis) { formatLimitUnlockTimestamp(previewEndMillis) }
    val formattedRemaining = remember(durationMillis) {
        if (durationMillis <= 0L) "0 min"
        else formatLockRemaining(previewEndMillis, previewEndMillis - durationMillis)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .testTag("limit_lock_config_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Centered 52.dp amber padlock medallion with radial glow
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accentAmber.copy(alpha = 0.28f), Color.Transparent),
                                center = center,
                                radius = size.maxDimension * 0.95f
                            ),
                            radius = size.maxDimension * 0.95f
                        )
                    }
                    .background(accentAmber.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, accentAmber.copy(alpha = 0.40f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Strict Lock",
                    tint = accentAmber,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Strict Lock",
                color = AppTheme.primaryText,
                fontSize = 20.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("limit_lock_dialog_title")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "This limit cannot be bypassed or edited until the lock duration expires.",
                color = AppTheme.secondaryText,
                fontSize = 13.sp,
                fontFamily = AppTheme.fontFamily,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            LiquidSegmentedTabsSlider(
                tabs = modeTabs,
                activeTabKey = activeMode,
                onSelectTab = { mode ->
                    if (activeMode != mode) {
                        TactileHaptics.lightTick(view)
                        focusManager.clearFocus()
                        activeMode = mode
                    }
                },
                accentedActivePill = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = activeMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "limit_lock_mode_content"
            ) { mode ->
                if (mode == "hours") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LimitLockWheelColumn(
                                values = hourValues,
                                selectedValue = selectedHours,
                                unitLabel = "hr",
                                accentColor = accentAmber,
                                onValueSelected = { selectedHours = it },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = ":",
                                color = AppTheme.primaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            LimitLockWheelColumn(
                                values = minuteValues,
                                selectedValue = selectedMinutes,
                                unitLabel = "min",
                                accentColor = accentAmber,
                                onValueSelected = { selectedMinutes = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            hourPresets.forEach { hrs ->
                                val selected = selectedHours == hrs && selectedMinutes == 0
                                LimitLockPresetChip(
                                    label = "${hrs}h",
                                    selected = selected,
                                    accentColor = accentAmber,
                                    testTag = "limit_lock_chip_${hrs}hr",
                                    onClick = {
                                        selectedHours = hrs
                                        selectedMinutes = 0
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LimitLockWheelColumn(
                            values = dayValues,
                            selectedValue = selectedDays,
                            unitLabel = if (selectedDays == 1) "day" else "days",
                            accentColor = accentAmber,
                            onValueSelected = {
                                selectedDays = it
                                customDaysInput = ""
                            },
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .align(Alignment.CenterHorizontally)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            dayPresets.forEach { d ->
                                val selected = customDaysInput.isBlank() && selectedDays == d
                                LimitLockPresetChip(
                                    label = "${d}d",
                                    selected = selected,
                                    accentColor = accentAmber,
                                    testTag = "limit_lock_chip_${d}d",
                                    onClick = {
                                        customDaysInput = ""
                                        selectedDays = d
                                        focusManager.clearFocus()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        MatteGlassSurface(
                            shape = RoundedCornerShape(14.dp),
                            backgroundColor = AppTheme.recessedTrackColor.copy(alpha = 0.72f),
                            borderColor = if (customDaysInput.isNotBlank()) accentAmber.copy(alpha = 0.65f) else null,
                            clipContent = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Custom days",
                                    color = AppTheme.secondaryText,
                                    fontSize = 13.sp,
                                    fontFamily = AppTheme.fontFamily
                                )
                                BasicTextField(
                                    value = customDaysInput,
                                    onValueChange = { input ->
                                        if (input.all { it.isDigit() } && input.length <= 3) {
                                            customDaysInput = input
                                            val parsed = input.toIntOrNull()
                                            if (parsed != null && parsed in 1..30) {
                                                selectedDays = parsed
                                            }
                                        }
                                    },
                                    textStyle = TextStyle(
                                        color = AppTheme.primaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.End,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    cursorBrush = SolidColor(accentAmber),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { focusManager.clearFocus() }
                                    ),
                                    decorationBox = { inner ->
                                        Box(
                                            modifier = Modifier.width(88.dp),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            if (customDaysInput.isEmpty()) {
                                                Text(
                                                    text = "e.g. 21",
                                                    color = AppTheme.secondaryText.copy(alpha = 0.65f),
                                                    fontFamily = AppTheme.fontFamily,
                                                    fontSize = 14.sp,
                                                    textAlign = TextAlign.End
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier.testTag("limit_lock_days_input")
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Live unlock receipt pill
            MatteGlassSurface(
                shape = RoundedCornerShape(14.dp),
                backgroundColor = AppTheme.recessedTrackColor.copy(alpha = 0.72f),
                borderColor = if (isConfirmEnabled) accentAmber.copy(alpha = 0.25f) else AppTheme.hairlineDividerColor,
                clipContent = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = if (isConfirmEnabled) accentAmber else AppTheme.secondaryText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isConfirmEnabled) {
                            "Locks until $formattedEndTime ($formattedRemaining)"
                        } else {
                            "Select a duration above 0 min"
                        },
                        color = if (isConfirmEnabled) AppTheme.secondaryBodyText else AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Glowing gradient "Confirm & Lock" CTA with spring-jelly recoil
            val doneInteraction = remember { MutableInteractionSource() }
            val donePhysics = rememberLiquidJellyPhysics()
            val ctaBrush = if (isConfirmEnabled) {
                Brush.horizontalGradient(listOf(accentAmber, accentCoral))
            } else {
                Brush.horizontalGradient(listOf(AppTheme.iconBadgeBg, AppTheme.iconBadgeBg))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .zIndex(if (donePhysics.isElevated) 2f else 0f)
                    .liquidPressBloom(
                        interactionSource = doneInteraction,
                        shape = CircleShape,
                        expandAmount = 0.055f,
                        primaryGlowColor = accentAmber,
                        secondaryGlowColor = accentCoral,
                        enabled = isConfirmEnabled,
                        enableStretch = isConfirmEnabled,
                        consumeDragInsideDetach = true,
                        externalPhysics = donePhysics
                    )
                    .background(ctaBrush, CircleShape)
                    .then(
                        if (!isConfirmEnabled) {
                            Modifier.border(1.dp, AppTheme.hairlineDividerColor, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        enabled = isConfirmEnabled,
                        interactionSource = doneInteraction,
                        indication = null
                    ) {
                        TactileHaptics.doubleTick(view)
                        val targetTs = System.currentTimeMillis() + durationMillis
                        onConfirmLock(targetTs)
                    }
                    .testTag("limit_lock_dialog_done_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Confirm & Lock",
                    color = if (isConfirmEnabled) Color(0xFF101012) else AppTheme.secondaryText,
                    fontSize = 15.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.liquidPressContentTint(
                        interactionSource = doneInteraction,
                        activeColor = Color(0xFF101012),
                        enabled = isConfirmEnabled,
                        physics = donePhysics
                    )
                )
            }
        }

        // Top-right Close button placed AFTER scroll column with high zIndex
        MatteGlassIconButton(
            icon = Icons.Default.Close,
            contentDescription = "Close",
            onClick = { onDismiss() },
            size = 36.dp,
            iconSize = 17.dp,
            tint = AppTheme.secondaryText,
            consumeDragInsideDetach = false,
            testTag = "limit_lock_dialog_close_button",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 10.dp)
                .zIndex(10f)
        )
    }
}

@Composable
private fun LimitLockPresetChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val physics = rememberLiquidJellyPhysics()
    val bg by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.18f) else AppTheme.recessedTrackColor.copy(alpha = 0.65f),
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "limit_lock_chip_bg_$label"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.80f) else AppTheme.hairlineDividerColor,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "limit_lock_chip_border_$label"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) (if (AppTheme.isLight) AppTheme.accentAmberDeep else accentColor) else AppTheme.secondaryBodyText,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "limit_lock_chip_text_$label"
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .zIndex(if (physics.isElevated) 2f else 0f)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                TactileHaptics.lightTick(view)
                onClick()
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .liquidPressBloom(
                    interactionSource = interaction,
                    shape = CircleShape,
                    expandAmount = 0.08f,
                    primaryGlowColor = accentColor,
                    secondaryGlowColor = AppTheme.accentCoral,
                    enableStretch = true,
                    consumeDragInsideDetach = true,
                    externalPhysics = physics
                )
                .background(bg, CircleShape)
                .border(1.dp, border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = textColor,
                fontSize = 13.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.liquidPressContentTint(
                    interactionSource = interaction,
                    activeColor = accentColor,
                    physics = physics
                )
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LimitLockWheelColumn(
    values: List<Int>,
    selectedValue: Int,
    unitLabel: String,
    accentColor: Color,
    onValueSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 38.dp
    val visibleCount = 3
    val centerPad = itemHeight
    val initialIndex = remember(values) { values.indexOf(selectedValue).coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val latestSelectedValue by rememberUpdatedState(selectedValue)
    val latestOnValueSelected by rememberUpdatedState(onValueSelected)
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: initialIndex
        }
    }

    LaunchedEffect(selectedValue, values) {
        val targetIdx = values.indexOf(selectedValue)
        if (targetIdx >= 0 && targetIdx != centerIndex) {
            isProgrammaticScroll = true
            try {
                listState.animateScrollToItem(targetIdx)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    LaunchedEffect(listState, values) {
        var lastTickedIdx = initialIndex
        snapshotFlow { listState.isScrollInProgress to centerIndex }
            .collect { (scrolling, idx) ->
                if (scrolling && !isProgrammaticScroll && idx != lastTickedIdx) {
                    lastTickedIdx = idx
                    TactileHaptics.lightTick(view)
                } else if (!scrolling && !isProgrammaticScroll) {
                    lastTickedIdx = idx
                    val candidate = values.getOrNull(idx)
                    if (candidate != null && candidate != latestSelectedValue) {
                        TactileHaptics.lightTick(view)
                        latestOnValueSelected(candidate)
                    }
                }
            }
    }

    val channelShape = RoundedCornerShape(18.dp)
    val accentCoral = AppTheme.accentCoral

    Box(
        modifier = modifier
            .height(itemHeight * visibleCount)
            .background(AppTheme.recessedTrackColor.copy(alpha = 0.55f), channelShape)
            .border(1.dp, AppTheme.hairlineDividerColor, channelShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .height(itemHeight + 2.dp)
                .background(
                    color = AppTheme.elevatedSurfaceColor.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(14.dp)
                )
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.14f),
                                accentCoral.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.maxDimension * 0.65f
                        ),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    )
                }
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(accentColor.copy(alpha = 0.68f), accentCoral.copy(alpha = 0.68f))
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
        )

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = centerPad),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(values.size) { index ->
                val value = values[index]
                val distance = abs(index - centerIndex)
                val alpha = when (distance) {
                    0 -> 1f
                    1 -> 0.45f
                    else -> 0.22f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            scope.launch {
                                isProgrammaticScroll = true
                                try {
                                    listState.animateScrollToItem(index)
                                    val candidate = values.getOrNull(index)
                                    if (candidate != null && candidate != latestSelectedValue) {
                                        TactileHaptics.lightTick(view)
                                        latestOnValueSelected(candidate)
                                    }
                                } finally {
                                    isProgrammaticScroll = false
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = value.toString().padStart(2, '0'),
                            color = (if (distance == 0) AppTheme.primaryText else AppTheme.secondaryText).copy(alpha = alpha),
                            fontFamily = AppTheme.fontFamily,
                            fontSize = if (distance == 0) 22.sp else 16.sp,
                            fontWeight = if (distance == 0) FontWeight.SemiBold else FontWeight.Normal,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        if (distance == 0) {
                            Text(
                                text = unitLabel,
                                color = accentColor,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
