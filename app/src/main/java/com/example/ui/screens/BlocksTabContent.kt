package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.example.haptics.TactileHaptics
import com.example.model.Block
import com.example.model.Goal
import com.example.model.HeartState
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.monochromeSwitchColors
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SemanticRed
import com.example.ui.theme.goalProgressColor
import com.example.util.InstalledAppsManager
import com.example.util.hasUsageStatsPermission
import com.example.util.hasOverlayPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings

/**
 * Formats remaining duration until lock expiration cleanly:
 * - "< 60 mins": e.g., "30min"
 * - Exact hours or hours + minutes: e.g., "1hr", "1hr 30min"
 * - Days: e.g., "1day 6hrs 10min"
 */
fun formatLockRemaining(expirationMillis: Long, currentMillis: Long = System.currentTimeMillis()): String {
    val diff = (expirationMillis - currentMillis).coerceAtLeast(0L)
    val totalMinutes = (diff + 59999L) / (60 * 1000L)
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val minutes = totalMinutes % 60

    val parts = mutableListOf<String>()
    if (days > 0) parts.add("$days ${if (days == 1L) "day" else "days"}")
    if (hours > 0) parts.add("$hours ${if (hours == 1L) "hr" else "hrs"}")
    if (minutes > 0 || parts.isEmpty()) parts.add("$minutes min")

    return parts.joinToString(" ")
}

/**
 * Battery-Style Filling Heart custom Canvas renderer (24.dp size).
 * - Remaining hearts: solid grey Color(0xFF8E8E93).
 * - Consumed hearts: Pure black base with rising clipRect liquid fill based on fillFraction
 *   and a 1.6.dp outline stroke in Color(0xFF8E8E93).
 */
@Composable
fun BatteryHeart(
    isRemaining: Boolean,
    fillFraction: Float,
    modifier: Modifier = Modifier
) {
    val heartColor = Color(0xFF8E8E93)
    val baseFillColor = if (AppTheme.isLight) Color(0xFFE5E5EA) else Color.Black
    val strokeWidthPx = with(LocalDensity.current) { 1.6.dp.toPx() }

    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height

        val heartPath = Path().apply {
            moveTo(w * 0.5f, h * 0.82f)
            cubicTo(w * 0.12f, h * 0.58f, 0f, h * 0.36f, 0f, h * 0.22f)
            cubicTo(0f, h * 0.04f, w * 0.34f, 0f, w * 0.5f, h * 0.24f)
            cubicTo(w * 0.66f, 0f, w, h * 0.04f, w, h * 0.22f)
            cubicTo(w, h * 0.36f, w * 0.88f, h * 0.58f, w * 0.5f, h * 0.82f)
            close()
        }

        if (isRemaining) {
            drawPath(path = heartPath, color = heartColor, style = Fill)
        } else {
            // Consumed heart: Base fill
            drawPath(path = heartPath, color = baseFillColor, style = Fill)

            // Rising liquid/battery charge using clipRect from bottom up
            val fillHeight = h * fillFraction
            val clipTop = h - fillHeight
            clipRect(left = 0f, top = clipTop, right = w, bottom = h) {
                drawPath(path = heartPath, color = heartColor, style = Fill)
            }

            // Minimal 1.6dp outline stroke in Color(0xFF8E8E93)
            drawPath(path = heartPath, color = heartColor, style = Stroke(width = strokeWidthPx))
        }
    }
}

/**
 * Centered row of 5 battery-style filling hearts displaying the 15-day recovery cycle.
 */
@Composable
fun BatteryHeartsRow(
    heartState: HeartState,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 14.dp
) {
    val fillFraction = remember(heartState.lastBurnTimestamp) {
        if (heartState.lastBurnTimestamp != null) {
            ((System.currentTimeMillis() - heartState.lastBurnTimestamp) / (15f * 24f * 60f * 60f * 1000f)).coerceIn(0f, 1f)
        } else 0f
    }

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = verticalPadding)
            .testTag("blocks_heart_counter")
    ) {
        for (i in 0 until 5) {
            val isRemaining = i < heartState.heartsRemaining
            BatteryHeart(
                isRemaining = isRemaining,
                fillFraction = fillFraction,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

/**
 * Scrollable list of user-created blocks displayed inside the "blocks" tab of Window 1.
 */
@Composable
fun BlocksTabContent(
    blocks: List<Block>,
    heartState: HeartState,
    isMultiSelectMode: Boolean,
    selectedBlockIds: Set<String>,
    onToggleSelectBlock: (String) -> Unit,
    onEnterMultiSelect: (String) -> Unit,
    onUpdateBlock: (Block) -> Unit,
    onDeleteBlock: (Block) -> Unit,
    onEditBlock: (Block) -> Unit,
    onEmergencyUnlock: (Block) -> Unit,
    onTemporaryUnlock: (Block) -> Unit = {},
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false
) {
    val context = LocalContext.current
    var blockToLock by remember { mutableStateOf<Block?>(null) }
    var lockedBlockForIntercept by remember { mutableStateOf<Block?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        if (blocks.isEmpty()) {
            // Elegant empty state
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
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "No blocks",
                        tint = AppTheme.secondaryText,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "No blocks yet",
                    color = AppTheme.primaryText,
                    fontSize = 16.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Tap the + button below to create a restriction block.",
                    color = AppTheme.secondaryText,
                    fontSize = 13.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        } else if (isLandscape) {
            // Landscape Mode: 2-column grid of matte glass block cards
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("blocks_scroll_container"),
                contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 4.dp, bottom = 84.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(
                    items = blocks,
                    key = { it.id }
                ) { block ->
                    val isSelected = selectedBlockIds.contains(block.id)
                    BlockCard(
                        block = block,
                        isMultiSelectMode = isMultiSelectMode,
                        isSelected = isSelected,
                        onToggleSelect = onToggleSelectBlock,
                        onEnterMultiSelect = onEnterMultiSelect,
                        onToggleActive = { newActive ->
                            if (newActive) {
                                if (!hasOverlayPermission(context)) {
                                    openOverlayPermissionSettings(context)
                                    return@BlockCard
                                }
                                if (!hasUsageStatsPermission(context)) {
                                    openUsageAccessSettings(context)
                                    return@BlockCard
                                }
                                onUpdateBlock(block.copy(isActive = true))
                            } else {
                                onUpdateBlock(block.copy(isActive = false))
                            }
                        },
                        onLockClick = {
                            if (block.isActive) {
                                blockToLock = block
                            }
                        },
                        onDeleteBlock = {
                            onDeleteBlock(block)
                        },
                        onEditBlock = {
                            onEditBlock(block)
                        },
                        onLockedIntercept = {
                            lockedBlockForIntercept = block
                        },
                        compact = true
                    )
                }
            }
        } else {
            // Scrollable list of matte glass block cards (Portrait Mode)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("blocks_scroll_container"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                blocks.forEach { block ->
                    val isSelected = selectedBlockIds.contains(block.id)
                    BlockCard(
                        block = block,
                        isMultiSelectMode = isMultiSelectMode,
                        isSelected = isSelected,
                        onToggleSelect = onToggleSelectBlock,
                        onEnterMultiSelect = onEnterMultiSelect,
                        onToggleActive = { newActive ->
                            if (newActive) {
                                if (!hasOverlayPermission(context)) {
                                    openOverlayPermissionSettings(context)
                                    return@BlockCard
                                }
                                if (!hasUsageStatsPermission(context)) {
                                    openUsageAccessSettings(context)
                                    return@BlockCard
                                }
                                onUpdateBlock(block.copy(isActive = true))
                            } else {
                                onUpdateBlock(block.copy(isActive = false))
                            }
                        },
                        onLockClick = {
                            if (block.isActive) {
                                blockToLock = block
                            }
                        },
                        onDeleteBlock = {
                            onDeleteBlock(block)
                        },
                        onEditBlock = {
                            onEditBlock(block)
                        },
                        onLockedIntercept = {
                            lockedBlockForIntercept = block
                        }
                    )
                }

                // Generous bottom clearance above dock
                Spacer(modifier = Modifier.height(140.dp))
            }
        }

        // Lock Configuration Dialog
        blockToLock?.let { currentBlock ->
            LockConfigDialog(
                blockName = currentBlock.name,
                onDismiss = { blockToLock = null },
                onConfirmLock = { futureTimestamp ->
                    if (currentBlock.isActive) {
                        onUpdateBlock(currentBlock.copy(lockExpirationTimestamp = futureTimestamp))
                    }
                    blockToLock = null
                }
            )
        }

        // Locked Block Intercept Popup
        lockedBlockForIntercept?.let { lockedBlock ->
            LockedBlockDialog(
                block = lockedBlock,
                heartsRemaining = heartState.heartsRemaining,
                onDismiss = { lockedBlockForIntercept = null },
                onEmergencyUnlock = {
                    onEmergencyUnlock(lockedBlock)
                    lockedBlockForIntercept = null
                },
                onTemporaryUnlock = {
                    onTemporaryUnlock(lockedBlock)
                    lockedBlockForIntercept = null
                }
            )
        }
    }
}

/**
 * Frosted Matte Glass Block Card displaying:
 * 1. Top Row: Miniature App Cube (2x2 grid of up to 4 apps), block name, grey Switch, and Padlock.
 * 2. Middle Row: Goals metrics on left, Dustbin delete button on right.
 * 3. Bottom Row: Dark matte green LinearProgressIndicator.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun BlockCard(
    block: Block,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: (String) -> Unit,
    onEnterMultiSelect: (String) -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onLockClick: () -> Unit,
    onDeleteBlock: () -> Unit,
    onEditBlock: () -> Unit,
    onLockedIntercept: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val view = LocalView.current
    val context = LocalContext.current
    val isLocked = block.lockExpirationTimestamp != null && System.currentTimeMillis() < block.lockExpirationTimestamp
    val cardShape = RoundedCornerShape(24.dp)

    val cardInteractionSource = remember { MutableInteractionSource() }
    val isCardPressed by cardInteractionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isCardPressed) 1.02f else 1.0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "block_card_scale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .scale(cardScale)
            .clip(cardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, cardShape)
            .combinedClickable(
                interactionSource = cardInteractionSource,
                indication = null,
                onClick = {
                    TactileHaptics.lightTick(view)
                    if (isMultiSelectMode) {
                        onToggleSelect(block.id)
                    } else if (isLocked) {
                        onLockedIntercept()
                    } else {
                        onEditBlock()
                    }
                },
                onLongClick = {
                    TactileHaptics.heavyClick(view)
                    onEnterMultiSelect(block.id)
                }
            )
            .padding(
                horizontal = if (compact) 16.dp else 18.dp,
                vertical = if (compact) 14.dp else 16.dp
            )
            .testTag("block_card_${block.id}")
    ) {
        // ==========================================
        // 1. TOP ROW (Aligned Center Vertically)
        // ==========================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Multi-Select Checkbox
            if (isMultiSelectMode) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSelected) AppTheme.primaryActionBg else (if (AppTheme.isLight) Color(0xFFE5E5EA) else Color.White.copy(alpha = 0.08f)))
                        .border(
                            1.dp,
                            if (isSelected) AppTheme.primaryActionBg else AppTheme.secondaryText,
                            RoundedCornerShape(4.dp)
                        )
                        .clickable {
                            TactileHaptics.lightTick(view)
                            onToggleSelect(block.id)
                        }
                        .testTag("block_select_checkbox_${block.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = AppTheme.primaryActionContent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
            }

            // Left (App Cube): 40.dp box, 12.dp rounded corners, 2x2 grid of up to 4 app icons
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppTheme.iconBadgeBg)
                    .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                val restricted = block.restrictedApps.take(4)
                if (restricted.isEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = "Apps",
                        tint = AppTheme.secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                } else if (restricted.size == 1) {
                    val appIcon = remember(restricted[0]) {
                        InstalledAppsManager.getAppIcon(context, restricted[0])
                    }
                    if (appIcon != null) {
                        Image(
                            bitmap = appIcon,
                            contentDescription = restricted[0],
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = restricted[0],
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val row1 = restricted.take(2)
                        val row2 = restricted.drop(2).take(2)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row1.forEach { pkg ->
                                val appIcon = remember(pkg) {
                                    InstalledAppsManager.getAppIcon(context, pkg)
                                }
                                if (appIcon != null) {
                                    Image(
                                        bitmap = appIcon,
                                        contentDescription = pkg,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = pkg,
                                        tint = AppTheme.secondaryText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        if (row2.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row2.forEach { pkg ->
                                    val appIcon = remember(pkg) {
                                        InstalledAppsManager.getAppIcon(context, pkg)
                                    }
                                    if (appIcon != null) {
                                        Image(
                                            bitmap = appIcon,
                                            contentDescription = pkg,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Apps,
                                            contentDescription = pkg,
                                            tint = AppTheme.secondaryText,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Left-Middle (Name): 12.dp spacer, then block name
            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = block.name,
                color = AppTheme.primaryText,
                fontSize = if (compact) 15.sp else 16.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(if (compact) 8.dp else 12.dp))

            // Right (Toggle): Unified iOS 26 liquid-glass switch with elastic spring rebound
            Ios26LiquidGlassSwitch(
                checked = block.isActive,
                onCheckedChange = { checked ->
                    TactileHaptics.lightTick(view)
                    if (isLocked) {
                        onLockedIntercept()
                    } else {
                        onToggleActive(checked)
                    }
                },
                backdropColor = AppTheme.surfaceColor,
                modifier = Modifier.testTag("block_switch_${block.id}")
            )
        }

        // ==========================================
        // 2. MIDDLE ROW (Aligned Center Vertically)
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (compact) 12.dp else 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT SIDE: Metrics (Wrap cleanly in FlowRow when compact so goals never cramp against buttons)
            val metricsContent: @Composable () -> Unit = {
                if (block.goals.isEmpty()) {
                    Text(
                        text = if (block.restrictedApps.isNotEmpty()) "${block.restrictedApps.size} apps restricted" else "No goals set",
                        color = AppTheme.secondaryText,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = AppTheme.adaptiveWeight(FontWeight.Normal, bumpNormal = true),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    block.goals.forEach { goal ->
                        when (goal) {
                            is Goal.Focus -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = "Focus",
                                        tint = AppTheme.secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${goal.currentMinutes} / ${goal.targetMinutes}m",
                                        color = AppTheme.secondaryText,
                                        fontSize = 13.sp,
                                        fontFamily = AppTheme.fontFamily,
                                        fontWeight = FontWeight.Medium,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            is Goal.Steps -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsWalk,
                                        contentDescription = "Steps",
                                        tint = AppTheme.secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${goal.currentSteps} / ${goal.targetSteps}",
                                        color = AppTheme.secondaryText,
                                        fontSize = 13.sp,
                                        fontFamily = AppTheme.fontFamily,
                                        fontWeight = FontWeight.Medium,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            is Goal.AppTime -> {
                                val appIcon = remember(goal.packageName) {
                                    InstalledAppsManager.getAppIcon(context, goal.packageName)
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (appIcon != null) {
                                        Image(
                                            bitmap = appIcon,
                                            contentDescription = goal.packageName,
                                            modifier = Modifier
                                                .size(17.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.PhoneAndroid,
                                            contentDescription = "App time",
                                            tint = AppTheme.secondaryText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = "${goal.currentMinutes} / ${goal.targetMinutes}m",
                                        color = AppTheme.secondaryText,
                                        fontSize = 13.sp,
                                        fontFamily = AppTheme.fontFamily,
                                        fontWeight = FontWeight.Medium,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (compact) {
                FlowRow(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    metricsContent()
                }
            } else {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    metricsContent()
                }
            }

            // RIGHT SIDE: Subtle monochrome lock button and quiet delete icon (48.dp touch targets)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                val canInteractWithLock = isLocked || block.isActive
                val padlockInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        if (isLocked) {
                            onLockedIntercept()
                        } else if (block.isActive) {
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
                        .testTag("block_padlock_${block.id}")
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
                                !block.isActive -> "Turn on block to lock"
                                else -> "Lock block"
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
                            onDeleteBlock()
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
                        .testTag("block_delete_button_${block.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete block",
                        tint = AppTheme.secondaryText.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(18.dp)
                            .liquidPressContentTint(interactionSource = deleteInteraction)
                    )
                }
            }
        }

        // ==========================================
        // 3. BOTTOM ROW: Dark Matte Green Progress Bar
        // ==========================================
        val averageProgress = remember(block.goals) {
            if (block.goals.isEmpty()) {
                0f
            } else {
                val fractions = block.goals.map { goal ->
                    when (goal) {
                        is Goal.Focus -> {
                            if (goal.targetMinutes > 0) (goal.currentMinutes.toFloat() / goal.targetMinutes.toFloat()).coerceIn(0f, 1f) else 0f
                        }
                        is Goal.Steps -> {
                            if (goal.targetSteps > 0) (goal.currentSteps.toFloat() / goal.targetSteps.toFloat()).coerceIn(0f, 1f) else 0f
                        }
                        is Goal.AppTime -> {
                            if (goal.targetMinutes > 0) (goal.currentMinutes.toFloat() / goal.targetMinutes.toFloat()).coerceIn(0f, 1f) else 0f
                        }
                    }
                }
                fractions.average().toFloat().coerceIn(0f, 1f)
            }
        }

        val clampedProgress = averageProgress.coerceIn(0f, 1f)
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
                        .background(goalProgressColor(clampedProgress))
                )
            }
        }
    }
}

/**
 * Intercept popup shown when a user interacts with a locked block.
 * Displays the dynamic formatted lock remaining duration and an "Emergency Unlock!" button
 * that consumes 1 heart.
 */
@Composable
fun LockedBlockDialog(
    block: Block,
    heartsRemaining: Int,
    onDismiss: () -> Unit,
    onEmergencyUnlock: () -> Unit,
    onTemporaryUnlock: () -> Unit = {}
) {
    val view = LocalView.current
    val expirationMillis = block.lockExpirationTimestamp ?: 0L
    val formattedDuration = remember(expirationMillis) {
        formatLockRemaining(expirationMillis)
    }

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
                    .testTag("locked_block_dialog"),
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

                    val closeInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        interactionSource = closeInteraction,
                        modifier = Modifier.liquidPressBloom(
                            interactionSource = closeInteraction,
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
                                    .liquidPressContentTint(interactionSource = closeInteraction)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Subtitle with formatted duration
                Text(
                    text = "This block is locked for $formattedDuration.",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Emergency Unlock Button
                val hasHearts = heartsRemaining > 0
                val emergencyUnlockInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        TactileHaptics.confirm(view)
                        onEmergencyUnlock()
                    },
                    enabled = hasHearts,
                    interactionSource = emergencyUnlockInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .liquidPressBloom(
                            interactionSource = emergencyUnlockInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            enabled = hasHearts,
                            consumeDragInsideDetach = true
                        )
                        .testTag("emergency_unlock_button"),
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
                            interactionSource = emergencyUnlockInteraction,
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

                // Subtext explaining heart consumption or recovery status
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

                // Secondary Temporary Unlock (5m) Pill Button
                val tempUnlockInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onTemporaryUnlock()
                    },
                    interactionSource = tempUnlockInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .liquidPressBloom(
                            interactionSource = tempUnlockInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            consumeDragInsideDetach = true
                        )
                        .border(1.dp, AppTheme.cardBorder, CircleShape)
                        .testTag("temporary_unlock_button"),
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
                        modifier = Modifier.liquidPressContentTint(interactionSource = tempUnlockInteraction)
                    )
                }
            }
        }
    }
}

/**
 * Frosted Glass Lock Configuration Dialog allowing users to select preset hours or custom days
 * before locking a block.
 */
@Composable
fun LockConfigDialog(
    blockName: String,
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
                    .testTag("lock_config_dialog")
            ) {
                // Header Row: Title & Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lock this block?",
                        color = AppTheme.primaryText,
                        fontSize = 20.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("lock_dialog_title")
                    )

                    val closeLockInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        interactionSource = closeLockInteraction,
                        modifier = Modifier
                            .liquidPressBloom(
                                interactionSource = closeLockInteraction,
                                shape = CircleShape,
                                expandAmount = 0.08f,
                                consumeDragInsideDetach = true
                            )
                            .testTag("lock_dialog_close_button")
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
                                    .liquidPressContentTint(interactionSource = closeLockInteraction)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Enforce \"$blockName\" strictly. Settings cannot be toggled off until the lock expires.",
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

                // Wrapping/horizontal chips for 1 hr, 3 hr, 5 hr, 8 hr, 12 hr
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
                                .testTag("lock_chip_${hours}hr"),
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
                        UnderlineDaysTextField(
                            value = customDaysInput,
                            onValueChange = { input ->
                                customDaysInput = input
                                if (input.isNotBlank()) {
                                    selectedPresetHours = null
                                }
                            },
                            placeholder = "Days",
                            tag = "lock_days_input"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Action: Done button
                val doneLockInteraction = remember { MutableInteractionSource() }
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
                    interactionSource = doneLockInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .liquidPressBloom(
                            interactionSource = doneLockInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            consumeDragInsideDetach = true
                        )
                        .testTag("lock_dialog_done_button"),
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
                            interactionSource = doneLockInteraction,
                            activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral
                        )
                    )
                }
            }
        }
    }
}

/**
 * Numeric underline text field with clearFocus on Done to prevent ghost cursors.
 */
@Composable
private fun UnderlineDaysTextField(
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
