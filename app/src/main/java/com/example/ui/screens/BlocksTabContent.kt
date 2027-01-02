package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import com.example.haptics.TactileHaptics
import com.example.model.Block
import com.example.model.Goal
import com.example.model.HeartState
import com.example.ui.components.AnchoredMenuAction
import com.example.ui.components.AnchoredMenuRequest
import com.example.ui.components.CurtainTransitionConfig
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.LiquidMotionSpecs
import com.example.ui.components.LiquidSegmentedTabsSlider
import com.example.ui.components.LocalAnchoredMenuContainer
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.curtainCascadeItem
import com.example.ui.components.drawSignatureDockShadow
import com.example.ui.components.liquidMotionEnergy
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SemanticRed
import com.example.util.InstalledAppsManager
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

private val FlatHeartCoral = Color(0xFFD95B4F)
private const val FIFTEEN_DAYS_MS = 15L * 24L * 60L * 60L * 1000L

/**
 * Formats remaining duration until lock expiration cleanly:
 * - "< 60 mins": e.g., "30 min"
 * - Exact hours or hours + minutes: e.g., "1 hr", "1 hr 30 min"
 * - Days: e.g., "1 day 6 hrs 10 min"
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

private fun formatUnlockTimestamp(targetMillis: Long): String {
    val fmt = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
    return fmt.format(Date(targetMillis))
}

/**
 * Builds a clean, flat, symmetrical minimalist heart Path inside [width] x [height].
 */
private fun buildMinimalHeartPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.50f, h * 0.86f)
    cubicTo(w * 0.14f, h * 0.61f, w * 0.05f, h * 0.40f, w * 0.05f, h * 0.25f)
    cubicTo(w * 0.05f, h * 0.09f, w * 0.30f, h * 0.05f, w * 0.50f, h * 0.24f)
    cubicTo(w * 0.70f, h * 0.05f, w * 0.95f, h * 0.09f, w * 0.95f, h * 0.25f)
    cubicTo(w * 0.95f, h * 0.40f, w * 0.86f, h * 0.61f, w * 0.50f, h * 0.86f)
    close()
}

/**
 * Battery-Style Filling Heart custom Canvas renderer (24.dp size).
 * Preserved intact for LimitsTabContent.kt compatibility.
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
            drawPath(path = heartPath, color = baseFillColor, style = Fill)
            val fillHeight = h * fillFraction
            val clipTop = h - fillHeight
            clipRect(left = 0f, top = clipTop, right = w, bottom = h) {
                drawPath(path = heartPath, color = heartColor, style = Fill)
            }
            drawPath(path = heartPath, color = heartColor, style = Stroke(width = strokeWidthPx))
        }
    }
}

/**
 * Minimalist flat vector heart (zero 3D bevels, gloss, or cartoon facets).
 * - Remaining: flat muted warm coral-red.
 * - Recovering: dark recessed interior + smooth bottom-up liquid fill + crisp 1.5.dp outline.
 */
@Composable
fun FlatMinimalHeart(
    isRemaining: Boolean,
    fillFraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    showConsumeDot: Boolean = false
) {
    val animatedFill by animateFloatAsState(
        targetValue = if (isRemaining) 1f else fillFraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "flat_heart_fill"
    )
    val recessedFill = if (AppTheme.isLight) Color(0xFFE6E6EC) else Color(0xFF19191E)
    val outlineColor = AppTheme.secondaryText.copy(alpha = 0.45f)
    val consumeAccent = AppTheme.accentAmber
    val dotCutoutColor = if (AppTheme.isLight) Color(0xFFF4F4F6) else Color(0xFF141418)
    val strokePx = with(LocalDensity.current) { 1.5.dp.toPx() }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = buildMinimalHeartPath(w, h)

        if (isRemaining) {
            drawPath(path = path, color = FlatHeartCoral, style = Fill)
        } else {
            drawPath(path = path, color = recessedFill, style = Fill)
            if (animatedFill > 0.005f) {
                val clipTop = h * (1f - animatedFill.coerceIn(0f, 1f))
                clipRect(left = 0f, top = clipTop, right = w, bottom = h) {
                    drawPath(path = path, color = FlatHeartCoral.copy(alpha = 0.85f), style = Fill)
                }
            }
            drawPath(
                path = path,
                color = outlineColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        if (showConsumeDot) {
            val dotR = 3.2.dp.toPx()
            val dotCenter = Offset(w * 0.84f, h * 0.16f)
            drawCircle(color = dotCutoutColor, radius = dotR + 1.4.dp.toPx(), center = dotCenter)
            drawCircle(color = consumeAccent, radius = dotR, center = dotCenter)
        }
    }
}

/**
 * Minimalist centered row of 5 flat vector hearts directly on the canvas.
 */
@Composable
fun BatteryHeartsRow(
    heartState: HeartState,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 10.dp
) {
    val now = System.currentTimeMillis()
    val fillFraction = remember(heartState.lastBurnTimestamp, heartState.heartsRemaining) {
        val burnTs = heartState.lastBurnTimestamp
        if (heartState.heartsRemaining < 5 && burnTs != null) {
            ((now - burnTs).toFloat() / FIFTEEN_DAYS_MS.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = verticalPadding)
            .testTag("blocks_heart_counter"),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until 5) {
            val isRemaining = i < heartState.heartsRemaining
            FlatMinimalHeart(
                isRemaining = isRemaining,
                fillFraction = if (i == heartState.heartsRemaining) fillFraction else 0f,
                size = 22.dp
            )
        }
    }
}

/**
 * Scrollable list of user-created blocks displayed inside the "blocks" tab.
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
    isLandscape: Boolean = false,
    activeMenuAnchorId: String? = null,
    onOpenMenu: (AnchoredMenuRequest) -> Unit = {},
    onRequestLockMorph: ((Block) -> Unit)? = null,
    curtainConfig: CurtainTransitionConfig = CurtainTransitionConfig()
) {
    val context = LocalContext.current
    var blockToLock by remember { mutableStateOf<Block?>(null) }
    var lockedBlockForIntercept by remember { mutableStateOf<Block?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        if (blocks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .curtainCascadeItem(index = 1, config = curtainConfig)
                    .then(
                        if (isLandscape) {
                            Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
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
                        .background(AppTheme.accentAmber.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .border(1.dp, AppTheme.accentAmber.copy(alpha = 0.34f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "No blocks",
                        tint = AppTheme.accentAmber,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "No blocks yet",
                    color = AppTheme.primaryText,
                    fontSize = 17.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Tap + below to create a restriction block.",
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
                    .testTag("blocks_scroll_container"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 92.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(
                    items = blocks,
                    key = { _, it -> it.id }
                ) { idx, block ->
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
                                if (onRequestLockMorph != null) {
                                    onRequestLockMorph(block)
                                } else {
                                    blockToLock = block
                                }
                            }
                        },
                        onDeleteBlock = { onDeleteBlock(block) },
                        onEditBlock = { onEditBlock(block) },
                        onLockedIntercept = { lockedBlockForIntercept = block },
                        modifier = Modifier.curtainCascadeItem(index = idx + 1, config = curtainConfig),
                        activeMenuAnchorId = activeMenuAnchorId,
                        onOpenMenu = onOpenMenu,
                        compact = true
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .testTag("blocks_scroll_container"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                blocks.forEachIndexed { idx, block ->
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
                                if (onRequestLockMorph != null) {
                                    onRequestLockMorph(block)
                                } else {
                                    blockToLock = block
                                }
                            }
                        },
                        onDeleteBlock = { onDeleteBlock(block) },
                        onEditBlock = { onEditBlock(block) },
                        onLockedIntercept = { lockedBlockForIntercept = block },
                        modifier = Modifier.curtainCascadeItem(index = idx + 1, config = curtainConfig),
                        activeMenuAnchorId = activeMenuAnchorId,
                        onOpenMenu = onOpenMenu
                    )
                }

                Spacer(modifier = Modifier.height(140.dp))
            }
        }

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
 * Airy minimalist matte-glass Block Card with:
 * - Optional theme color & custom icon/emoji badge (falling back to 2×2 restricted app icons)
 * - Quiet status line (including live lock countdown) + liquid glass toggle + anchored 3-dot popup menu
 * - Compact metrics FlowRow directly above a 29-dot white-core glowing progress bar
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
    compact: Boolean = false,
    activeMenuAnchorId: String? = null,
    onOpenMenu: (AnchoredMenuRequest) -> Unit = {}
) {
    val view = LocalView.current
    val context = LocalContext.current
    val isLight = AppTheme.isLight
    val anchoredContainer = LocalAnchoredMenuContainer.current

    val now = System.currentTimeMillis()
    val lockExp = block.lockExpirationTimestamp
    val isLocked = lockExp != null && now < lockExp
    val blockThemeColor = block.colorHex?.let { Color(it) } ?: AppTheme.accentAmber
    val cardShape = RoundedCornerShape(22.dp)

    val anchorId = "block_${block.id}"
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
    val cardBorderBrush = if (block.isActive || isLocked) {
        Brush.verticalGradient(
            listOf(
                blockThemeColor.copy(alpha = 0.34f),
                blockThemeColor.copy(alpha = 0.16f)
            )
        )
    } else {
        Brush.verticalGradient(listOf(glassBorderTop, glassBorderBottom))
    }

    val appCount = block.restrictedApps.size
    val appCountLabel = if (appCount == 1) "1 app" else "$appCount apps"
    val statusLine = when {
        isLocked -> "Locked · $appCountLabel · ${formatLockRemaining(lockExp, now)} left"
        block.isActive -> "Active · $appCountLabel"
        else -> "Paused · $appCountLabel"
    }

    val averageProgress = remember(block.goals) {
        if (block.goals.isEmpty()) {
            0f
        } else {
            val fractions = block.goals.map { goal ->
                when (goal) {
                    is Goal.Focus -> if (goal.targetMinutes > 0) (goal.currentMinutes.toFloat() / goal.targetMinutes.toFloat()).coerceIn(0f, 1f) else 0f
                    is Goal.Steps -> if (goal.targetSteps > 0) (goal.currentSteps.toFloat() / goal.targetSteps.toFloat()).coerceIn(0f, 1f) else 0f
                    is Goal.AppTime -> if (goal.targetMinutes > 0) (goal.currentMinutes.toFloat() / goal.targetMinutes.toFloat()).coerceIn(0f, 1f) else 0f
                }
            }
            fractions.average().toFloat().coerceIn(0f, 1f)
        }
    }
    val animatedProgressState = animateFloatAsState(
        targetValue = averageProgress,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f),
        label = "block_dot_progress_${block.id}"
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
                            blockThemeColor.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.12f),
                        radius = size.maxDimension * 0.72f
                    ),
                    cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                )
            }
            .border(1.dp, cardBorderBrush, cardShape)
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
                vertical = 15.dp
            )
            .testTag("block_card_${block.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. TOP ROW: Badge + Name/Status + Switch + 3-dot Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isMultiSelectMode) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                TactileHaptics.lightTick(view)
                                onToggleSelect(block.id)
                            }
                            .testTag("block_select_checkbox_${block.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(
                                    color = if (isSelected) blockThemeColor else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) blockThemeColor else AppTheme.secondaryText.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(7.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = GoalCatalog.contrastingContentColor(blockThemeColor),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                // 44.dp Squircle Badge: Custom icon/emoji or 2×2 restricted app icons cluster
                BlockIconBadge(
                    iconKey = block.iconKey,
                    isEmoji = block.isEmoji,
                    restrictedApps = block.restrictedApps,
                    themeColor = blockThemeColor,
                    size = 44.dp,
                    cornerRadius = 13.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = block.name,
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
                    checked = block.isActive,
                    onCheckedChange = { checked ->
                        TactileHaptics.lightTick(view)
                        if (isLocked) {
                            onLockedIntercept()
                        } else {
                            onToggleActive(checked)
                        }
                    },
                    backdropColor = if (isLight) Color(0xFFF4F4F8) else Color(0xFF141418),
                    modifier = Modifier.testTag("block_switch_${block.id}")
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
                                    testTag = "block_padlock_${block.id}",
                                    enabled = block.isActive,
                                    subtitle = if (block.isActive) null else "Turn on block to lock",
                                    accentColor = accentAmber,
                                    morphsInPlace = block.isActive,
                                    onClick = { onLockClick() }
                                )
                            } else {
                                AnchoredMenuAction(
                                    label = "Unlock",
                                    icon = Icons.Default.Lock,
                                    testTag = "block_padlock_${block.id}",
                                    enabled = true,
                                    accentColor = accentAmber,
                                    onClick = { onLockedIntercept() }
                                )
                            }
                            val editAction = AnchoredMenuAction(
                                label = "Edit",
                                icon = Icons.Rounded.Edit,
                                testTag = "block_menu_edit_${block.id}",
                                accentColor = blockThemeColor,
                                onClick = {
                                    if (isLocked) onLockedIntercept() else onEditBlock()
                                }
                            )
                            val deleteAction = AnchoredMenuAction(
                                label = "Delete",
                                icon = Icons.Rounded.Delete,
                                testTag = "block_delete_button_${block.id}",
                                isDestructive = true,
                                onClick = {
                                    if (isLocked) onLockedIntercept() else onDeleteBlock()
                                }
                            )
                            onOpenMenu(
                                AnchoredMenuRequest(
                                    anchorId = anchorId,
                                    anchorBoundsInContainer = bounds,
                                    actions = listOf(lockAction, editAction, deleteAction),
                                    menuTestTag = "block_menu_${block.id}"
                                )
                            )
                        }
                        .testTag("block_menu_button_${block.id}"),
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
                                primaryGlowColor = blockThemeColor
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Block options",
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // 2. MIDDLE: Compact Block Goal Metrics FlowRow (above the dotted progress bar)
            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (block.goals.isEmpty()) {
                    Text(
                        text = if (appCount > 0) "$appCountLabel restricted" else "No unlock conditions",
                        color = AppTheme.secondaryBodyText,
                        fontSize = 13.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    block.goals.forEach { goal ->
                        when (goal) {
                            is Goal.AppTime -> {
                                val appIcon = remember(goal.packageName) {
                                    InstalledAppsManager.getAppIcon(context, goal.packageName)
                                }
                                val appName = remember(goal.packageName) {
                                    InstalledAppsManager.getAppName(context, goal.packageName)
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (appIcon != null) {
                                        Image(
                                            bitmap = appIcon,
                                            contentDescription = appName,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.HourglassEmpty,
                                            contentDescription = null,
                                            tint = AppTheme.secondaryBodyText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = "$appName (${goal.currentMinutes} / ${goal.targetMinutes}m)",
                                        color = AppTheme.secondaryBodyText,
                                        fontSize = 13.sp,
                                        fontFamily = AppTheme.fontFamily,
                                        fontWeight = FontWeight.Medium,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            is Goal.Focus -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = "Focus",
                                        tint = AppTheme.secondaryBodyText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Focus (${goal.currentMinutes} / ${goal.targetMinutes}m)",
                                        color = AppTheme.secondaryBodyText,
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
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsWalk,
                                        contentDescription = "Steps",
                                        tint = AppTheme.secondaryBodyText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Steps (${goal.currentSteps} / ${goal.targetSteps})",
                                        color = AppTheme.secondaryBodyText,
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

            // 3. BOTTOM: 29-Dot Tightly Spaced Progress Bar with White-Core Theme Glow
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
                                    blockThemeColor.copy(alpha = 0.65f * dotFill),
                                    blockThemeColor.copy(alpha = 0.22f * dotFill),
                                    Color.Transparent
                                ),
                                center = dotCenter,
                                radius = haloRadius
                            ),
                            radius = haloRadius,
                            center = dotCenter
                        )
                        drawCircle(
                            color = lerp(emptyDotColor, blockThemeColor, dotFill),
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
 * Shared 44.dp / 42.dp squircle block badge rendering either a custom icon/emoji via [GoalBadgeIcon]
 * or the default 2×2 restricted app icons cluster tinted with [themeColor].
 */
@Composable
internal fun BlockIconBadge(
    iconKey: String?,
    isEmoji: Boolean,
    restrictedApps: List<String>,
    themeColor: Color,
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)

    if (!iconKey.isNullOrBlank()) {
        GoalBadgeIcon(
            iconKey = iconKey,
            isEmoji = isEmoji,
            goalColor = themeColor,
            containerSize = size,
            iconSize = size * 0.50f,
            borderWidth = 1.dp,
            borderColor = themeColor.copy(alpha = 0.40f),
            shape = shape,
            showRim = true,
            backgroundAlpha = 0.14f,
            auraAlpha = 0.16f,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .background(themeColor.copy(alpha = 0.14f), shape)
                .border(1.dp, themeColor.copy(alpha = 0.40f), shape),
            contentAlignment = Alignment.Center
        ) {
            val preview = restrictedApps.take(4)
            if (preview.isEmpty()) {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = "Apps",
                    tint = themeColor,
                    modifier = Modifier.size(size * 0.48f)
                )
            } else if (preview.size == 1) {
                val appIcon = remember(preview[0]) {
                    InstalledAppsManager.getAppIcon(context, preview[0])
                }
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = preview[0],
                        modifier = Modifier
                            .size(size * 0.62f)
                            .clip(RoundedCornerShape(6.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = preview[0],
                        tint = themeColor,
                        modifier = Modifier.size(size * 0.46f)
                    )
                }
            } else {
                val row1 = preview.take(2)
                val row2 = preview.drop(2).take(2)
                val iconTileSize = (size - 12.dp) / 2f
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        row1.forEach { pkg ->
                            val icon = remember(pkg) { InstalledAppsManager.getAppIcon(context, pkg) }
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = pkg,
                                    modifier = Modifier
                                        .size(iconTileSize)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = pkg,
                                    tint = themeColor,
                                    modifier = Modifier.size(iconTileSize)
                                )
                            }
                        }
                    }
                    if (row2.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            row2.forEach { pkg ->
                                val icon = remember(pkg) { InstalledAppsManager.getAppIcon(context, pkg) }
                                if (icon != null) {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = pkg,
                                        modifier = Modifier
                                            .size(iconTileSize)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = pkg,
                                        tint = themeColor,
                                        modifier = Modifier.size(iconTileSize)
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
 * Configures an edge-to-edge transparent Dialog window with optional API 31+ backdrop blur.
 */
@Composable
internal fun ConfigureLiquidDialogWindow(blurProgress: Float) {
    val view = LocalView.current
    val density = LocalDensity.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            val maxBlurPx = with(density) { 12.dp.toPx() }
            window.attributes = window.attributes.apply {
                blurBehindRadius = (maxBlurPx * blurProgress.coerceIn(0f, 1f)).toInt()
            }
        }
    }
}

/**
 * Finds the host [Activity] safely from any [Context].
 */
internal tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * Shared elastic matte-glass dialog shell with dimmed + blurred backdrop and CardOpenX/Y morph.
 */
@Composable
internal fun LiquidElasticDialogHost(
    isOpen: Boolean,
    onRequestClose: () -> Unit,
    onClosed: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (dismissSmoothly: (afterClose: () -> Unit) -> Unit) -> Unit
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val overlayAnim = remember { Animatable(0f) }
    val xAnim = remember { Animatable(0f) }
    val yAnim = remember { Animatable(0f) }
    var pendingAfterClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    var internalOpen by remember { mutableStateOf(true) }
    val effectiveOpen = isOpen && internalOpen

    LaunchedEffect(effectiveOpen) {
        if (effectiveOpen) {
            coroutineScope {
                launch { overlayAnim.animateTo(1f, LiquidMotionSpecs.ContentReveal) }
                launch { xAnim.animateTo(1f, LiquidMotionSpecs.CardOpenX) }
                launch { yAnim.animateTo(1f, LiquidMotionSpecs.CardOpenY) }
            }
        } else {
            coroutineScope {
                launch { overlayAnim.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
                launch { xAnim.animateTo(0f, LiquidMotionSpecs.CardCloseX) }
                launch { yAnim.animateTo(0f, LiquidMotionSpecs.CardCloseY) }
            }
            val cb = pendingAfterClose
            pendingAfterClose = null
            if (cb != null) cb() else onClosed()
        }
    }

    val dismissSmoothly: (() -> Unit) -> Unit = { after ->
        pendingAfterClose = after
        internalOpen = false
    }

    Dialog(
        onDismissRequest = {
            if (effectiveOpen) {
                TactileHaptics.lightTick(view)
                dismissSmoothly { onRequestClose() }
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        ConfigureLiquidDialogWindow(blurProgress = overlayAnim.value)
        BackHandler(enabled = effectiveOpen) {
            TactileHaptics.lightTick(view)
            dismissSmoothly { onRequestClose() }
        }

        val scrimMax = if (isLight) 0.34f else 0.68f
        val barPad = WindowInsets.systemBars.asPaddingValues()

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .drawBehind {
                    val p = overlayAnim.value.coerceIn(0f, 1f)
                    if (p > 0.004f) {
                        drawRect(color = Color.Black.copy(alpha = scrimMax * p))
                    }
                }
                .imePadding()
                .padding(barPad)
                .clickable(
                    enabled = effectiveOpen,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    TactileHaptics.lightTick(view)
                    dismissSmoothly { onRequestClose() }
                },
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = (maxHeight * 0.86f).coerceAtLeast(260.dp)
            val energy = maxOf(
                liquidMotionEnergy(xAnim.value),
                liquidMotionEnergy(yAnim.value),
                (abs(xAnim.value - yAnim.value) * 1.8f).coerceIn(0f, 1f)
            ).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 400.dp)
                    .wrapContentHeight()
                    .heightIn(max = maxDialogHeight)
                    .graphicsLayer {
                        scaleX = lerp(0.82f, 1f, xAnim.value).coerceAtLeast(0.5f)
                        scaleY = lerp(0.76f, 1f, yAnim.value).coerceAtLeast(0.5f)
                        alpha = (overlayAnim.value / 0.28f).coerceIn(0f, 1f)
                        translationY = 18.dp.toPx() * (1f - yAnim.value.coerceIn(0f, 1f))
                    }
                    .drawBehind {
                        val intensity = (0.72f * overlayAnim.value).coerceIn(0f, 1f)
                        if (intensity > 0.01f) {
                            drawSignatureDockShadow(
                                left = 0f,
                                top = 0f,
                                width = size.width,
                                height = size.height,
                                cornerRadius = 26.dp.toPx(),
                                intensity = intensity,
                                isLight = isLight
                            )
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* prevent click-through */ }
                    )
            ) {
                MatteGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    motionEnergy = energy,
                    clipContent = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                ) {
                    content(dismissSmoothly)
                }
            }
        }
    }
}

/**
 * Intercept popup shown when a user interacts with a locked block.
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
    val formattedClockTime = remember(expirationMillis) {
        formatUnlockTimestamp(expirationMillis)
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
                .testTag("locked_block_dialog")
        ) {
            // Top-right Close orb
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
                // Centered 52.dp amber lock medallion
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
                    text = "This block cannot be accessed right now",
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

                // Live expiry readout
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = AppTheme.accentAmber,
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

                Spacer(modifier = Modifier.height(22.dp))

                // Pill 1: Emergency Unlock (smoked crimson-coral glass, NO stark solid white)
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
                            color = if (hasHearts) {
                                SemanticRed.copy(alpha = 0.16f)
                            } else {
                                AppTheme.iconBadgeBg
                            },
                            shape = RoundedCornerShape(18.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (hasHearts) {
                                SemanticRed.copy(alpha = 0.72f)
                            } else {
                                AppTheme.cardBorder
                            },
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
                        .testTag("emergency_unlock_button"),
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

                // Pill 2: Temporary Unlock (5m)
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
                        .testTag("temporary_unlock_button"),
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
 * Redesigned Strict Lock configuration dialog with Hours/Days segmented slider,
 * matte-glass snap wheels, quick duration pills, live unlock receipt, and elastic morph.
 */
@Composable
fun LockConfigDialog(
    blockName: String,
    onDismiss: () -> Unit,
    onConfirmLock: (Long) -> Unit
) {
    LiquidElasticDialogHost(
        isOpen = true,
        onRequestClose = onDismiss,
        onClosed = onDismiss
    ) { dismissSmoothly ->
        LockConfigContent(
            blockName = blockName,
            onDismiss = { dismissSmoothly(onDismiss) },
            onConfirmLock = { targetTs -> dismissSmoothly { onConfirmLock(targetTs) } }
        )
    }
}

/**
 * Reusable Strict Lock configuration content hosted either inside the in-place
 * WWDC25-2 morphing popup overlay or standalone [LockConfigDialog].
 */
@Composable
fun LockConfigContent(
    blockName: String,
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

    // Hours mode state (single source of truth; 0..23 enables minutes-only locks)
    var selectedHours by remember { mutableIntStateOf(1) }
    var selectedMinutes by remember { mutableIntStateOf(0) }
    val hourPresets = remember { listOf(1, 3, 5, 8, 12) }
    val hourValues = remember { (0..23).toList() }
    val minuteValues = remember { listOf(0, 5, 10, 15, 20, 30, 45) }

    // Days mode state (single source of truth)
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
    val formattedEndTime = remember(durationMillis) { formatUnlockTimestamp(previewEndMillis) }
    val formattedRemaining = remember(durationMillis) {
        if (durationMillis <= 0L) "0 min"
        else formatLockRemaining(previewEndMillis, previewEndMillis - durationMillis)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .testTag("lock_config_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Centered 52.dp amber lock medallion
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
                modifier = Modifier.testTag("lock_dialog_title")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "This block cannot be bypassed until the lock duration expires.",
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
                label = "lock_mode_content"
            ) { mode ->
                if (mode == "hours") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Dual Snap Wheel: Hours (00..23) + Minutes (00, 05, 10, 15, 20, 30, 45)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LockWheelColumn(
                                values = hourValues,
                                selectedValue = selectedHours,
                                unitLabel = if (selectedHours == 1) "hr" else "hr",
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
                            LockWheelColumn(
                                values = minuteValues,
                                selectedValue = selectedMinutes,
                                unitLabel = "min",
                                accentColor = accentAmber,
                                onValueSelected = { selectedMinutes = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Quick hour pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            hourPresets.forEach { hrs ->
                                val selected = selectedHours == hrs && selectedMinutes == 0
                                LockPresetChip(
                                    label = "${hrs}h",
                                    selected = selected,
                                    accentColor = accentAmber,
                                    testTag = "lock_chip_${hrs}hr",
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
                        // Centered single snap wheel for 1..30 days
                        LockWheelColumn(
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

                        // Quick day pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            dayPresets.forEach { d ->
                                val selected = customDaysInput.isBlank() && selectedDays == d
                                LockPresetChip(
                                    label = "${d}d",
                                    selected = selected,
                                    accentColor = accentAmber,
                                    testTag = "lock_chip_${d}d",
                                    onClick = {
                                        customDaysInput = ""
                                        selectedDays = d
                                        focusManager.clearFocus()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Tap-to-type custom days recessed input pill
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
                                    modifier = Modifier.testTag("lock_days_input")
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Live recessed unlock receipt pill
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

            // Warm amber-coral pill CTA: "Confirm & Lock"
            val doneInteraction = remember { MutableInteractionSource() }
            val donePhysics = rememberLiquidJellyPhysics()
            val ctaBrush = if (isConfirmEnabled) {
                Brush.horizontalGradient(listOf(accentAmber, accentCoral))
            } else {
                Brush.horizontalGradient(
                    listOf(
                        AppTheme.iconBadgeBg,
                        AppTheme.iconBadgeBg
                    )
                )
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
                    .testTag("lock_dialog_done_button"),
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

        // Top-right Close button placed AFTER scrollable Column with high zIndex so taps are never swallowed
        MatteGlassIconButton(
            icon = Icons.Default.Close,
            contentDescription = "Close",
            onClick = { onDismiss() },
            size = 36.dp,
            iconSize = 17.dp,
            tint = AppTheme.secondaryText,
            consumeDragInsideDetach = false,
            testTag = "lock_dialog_close_button",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 10.dp)
                .zIndex(10f)
        )
    }
}

@Composable
private fun LockPresetChip(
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
        label = "lock_chip_bg_$label"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.80f) else AppTheme.hairlineDividerColor,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "lock_chip_border_$label"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) (if (AppTheme.isLight) AppTheme.accentAmberDeep else accentColor) else AppTheme.secondaryBodyText,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "lock_chip_text_$label"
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
private fun LockWheelColumn(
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

    // Programmatic scroll when external state (preset pill / custom days input) changes selectedValue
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

    // Commit wheel -> state ONLY after user scrolling settles (never during programmatic scroll)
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
        // Frosted center selection lens pill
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
