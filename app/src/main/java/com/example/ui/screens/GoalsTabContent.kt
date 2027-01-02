package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.GoalDateUtils
import com.example.data.GoalEntity
import com.example.data.GoalLogEntity
import com.example.haptics.TactileHaptics
import com.example.ui.components.AnchoredMenuAction
import com.example.ui.components.AnchoredMenuRequest
import com.example.ui.components.CurtainTransitionConfig
import com.example.ui.components.LocalAnchoredMenuContainer
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.RollingOdometerText
import com.example.ui.components.curtainCascadeItem
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SemanticRed
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val HEATMAP_WEEKS = 21

@Composable
fun GoalsTabContent(
    goals: List<GoalEntity>,
    logsByGoalId: Map<Long, Map<Long, String>>,
    onMarkMissed: (GoalEntity) -> Unit,
    onMarkCompleted: (GoalEntity) -> Unit,
    onEditGoal: (GoalEntity) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false,
    activeMenuAnchorId: String? = null,
    onOpenMenu: (AnchoredMenuRequest) -> Unit = {},
    curtainConfig: CurtainTransitionConfig = CurtainTransitionConfig()
) {
    val view = LocalView.current
    val todayEpochDay = remember { GoalDateUtils.todayEpochDay() }

    val usedCategories = remember(goals) {
        goals.map { it.category.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    val categoryCounts = remember(goals) {
        val counts = mutableMapOf<String, Int>()
        goals.forEach { goal ->
            val key = goal.category.trim().lowercase()
            if (key.isNotEmpty()) {
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        counts
    }

    var selectedCategory by remember { mutableStateOf("All") }

    // Reset filter to "All" if the selected category no longer has any goals
    LaunchedEffect(usedCategories) {
        if (selectedCategory != "All" &&
            usedCategories.none { it.equals(selectedCategory, ignoreCase = true) }
        ) {
            selectedCategory = "All"
        }
    }

    val filteredGoals = remember(goals, selectedCategory) {
        if (selectedCategory == "All") {
            goals
        } else {
            goals.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("goals_tab_content")
    ) {
        // Category filter strip (only shown when at least one goal exists)
        if (goals.isNotEmpty()) {
            GoalCategoryFilterStrip(
                categories = usedCategories,
                totalCount = goals.size,
                categoryCounts = categoryCounts,
                selectedCategory = selectedCategory,
                onSelectCategory = { cat ->
                    TactileHaptics.lightTick(view)
                    selectedCategory = cat
                },
                modifier = Modifier
                    .curtainCascadeItem(index = 0, config = curtainConfig)
                    .padding(
                        start = if (isLandscape) 16.dp else 20.dp,
                        end = if (isLandscape) 16.dp else 20.dp,
                        top = 2.dp,
                        bottom = if (isLandscape) 4.dp else 6.dp
                    )
            )
        }

        if (goals.isEmpty()) {
            GoalsEmptyState(
                modifier = Modifier
                    .fillMaxSize()
                    .curtainCascadeItem(index = 0, config = curtainConfig)
                    .padding(bottom = if (isLandscape) 40.dp else 110.dp)
            )
        } else if (isLandscape) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("goals_grid_landscape"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 20.dp,
                    top = 4.dp,
                    bottom = 96.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                gridItemsIndexed(
                    items = filteredGoals,
                    key = { _, it -> it.id }
                ) { idx, goal ->
                    GoalHeatmapCard(
                        goal = goal,
                        logsByDay = logsByGoalId[goal.id].orEmpty(),
                        todayEpochDay = todayEpochDay,
                        onMarkMissed = { onMarkMissed(goal) },
                        onMarkCompleted = { onMarkCompleted(goal) },
                        onEdit = { onEditGoal(goal) },
                        onDelete = { onDeleteGoal(goal) },
                        activeMenuAnchorId = activeMenuAnchorId,
                        onOpenMenu = onOpenMenu,
                        modifier = Modifier
                            .animateItem()
                            .curtainCascadeItem(index = idx + 1, config = curtainConfig)
                    )
                }
                item(span = { GridItemSpan(2) }) {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("goals_list_portrait"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 140.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(
                    items = filteredGoals,
                    key = { _, it -> it.id }
                ) { idx, goal ->
                    GoalHeatmapCard(
                        goal = goal,
                        logsByDay = logsByGoalId[goal.id].orEmpty(),
                        todayEpochDay = todayEpochDay,
                        onMarkMissed = { onMarkMissed(goal) },
                        onMarkCompleted = { onMarkCompleted(goal) },
                        onEdit = { onEditGoal(goal) },
                        onDelete = { onDeleteGoal(goal) },
                        activeMenuAnchorId = activeMenuAnchorId,
                        onOpenMenu = onOpenMenu,
                        modifier = Modifier
                            .animateItem()
                            .curtainCascadeItem(index = idx + 1, config = curtainConfig)
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalCategoryFilterStrip(
    categories: List<String>,
    totalCount: Int,
    categoryCounts: Map<String, Int>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp)
            .testTag("goal_category_filter_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryFilterChip(
            label = "All",
            count = totalCount,
            showIcon = false,
            isSelected = selectedCategory == "All",
            onClick = { onSelectCategory("All") }
        )
        categories.forEach { category ->
            val count = categoryCounts[category.trim().lowercase()] ?: 0
            CategoryFilterChip(
                label = category,
                count = count,
                showIcon = true,
                isSelected = selectedCategory.equals(category, ignoreCase = true),
                onClick = { onSelectCategory(category) }
            )
        }
    }
}

@Composable
private fun CategoryFilterChip(
    label: String,
    count: Int,
    showIcon: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val targetBg = if (isSelected) {
        AppTheme.accentAmber.copy(alpha = if (AppTheme.isLight) 0.14f else 0.12f)
    } else {
        AppTheme.surfaceColor
    }
    val targetBorder = if (isSelected) {
        AppTheme.accentAmber.copy(alpha = 0.65f)
    } else {
        AppTheme.cardBorder
    }
    val targetText = if (isSelected) AppTheme.primaryText else AppTheme.secondaryText
    val targetIcon = if (isSelected) AppTheme.accentAmber else AppTheme.secondaryText

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "chip_border"
    )
    val textColor by animateColorAsState(
        targetValue = targetText,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "chip_text"
    )
    val iconColor by animateColorAsState(
        targetValue = targetIcon,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "chip_icon"
    )

    val chipInteraction = remember { MutableInteractionSource() }
    val chipPhysics = rememberLiquidJellyPhysics()
    val pressActiveColor = if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber

    Box(
        modifier = Modifier
            .height(48.dp)
            .zIndex(if (chipPhysics.isElevated) 2f else 0f)
            .clickable(
                interactionSource = chipInteraction,
                indication = null,
                onClick = onClick
            )
            .testTag("goal_filter_chip_${label.lowercase().replace(' ', '_')}"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(34.dp)
                .liquidPressBloom(
                    interactionSource = chipInteraction,
                    shape = CircleShape,
                    expandAmount = 0.07f,
                    enableStretch = true,
                    consumeDragInsideDetach = false,
                    externalPhysics = chipPhysics
                )
                .background(bgColor, CircleShape)
                .border(1.dp, borderColor, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showIcon) {
                Icon(
                    imageVector = GoalCatalog.categoryIcon(label),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .size(14.dp)
                        .liquidPressContentTint(
                            interactionSource = chipInteraction,
                            activeColor = pressActiveColor,
                            physics = chipPhysics
                        )
                )
            }
            Text(
                text = label,
                color = textColor,
                fontFamily = AppTheme.fontFamily,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier.liquidPressContentTint(
                    interactionSource = chipInteraction,
                    activeColor = pressActiveColor,
                    physics = chipPhysics
                )
            )
            Text(
                text = "·",
                color = textColor.copy(alpha = 0.55f),
                fontFamily = AppTheme.fontFamily,
                fontSize = 13.sp,
                maxLines = 1,
                modifier = Modifier.liquidPressContentTint(
                    interactionSource = chipInteraction,
                    activeColor = pressActiveColor,
                    physics = chipPhysics
                )
            )
            Text(
                text = count.toString(),
                color = textColor.copy(alpha = 0.72f),
                fontFamily = AppTheme.fontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.liquidPressContentTint(
                    interactionSource = chipInteraction,
                    activeColor = pressActiveColor,
                    physics = chipPhysics
                )
            )
        }
    }
}

@Composable
private fun GoalsEmptyState(modifier: Modifier = Modifier) {
    val accentAmber = AppTheme.accentAmber
    Box(
        modifier = modifier.testTag("goals_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .drawBehind {
                        val haloR = size.minDimension * 1.15f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentAmber.copy(alpha = 0.22f),
                                    accentAmber.copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = haloR
                            ),
                            radius = haloR,
                            center = center
                        )
                    }
                    .background(AppTheme.surfaceColor, CircleShape)
                    .border(
                        width = 1.dp,
                        color = accentAmber.copy(alpha = 0.35f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.TrackChanges,
                    contentDescription = null,
                    tint = accentAmber,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "No goals yet",
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Tap the + button below to create your first goal",
                color = AppTheme.secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center
            )
        }
    }
}

private data class GoalTelemetry(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalCheckIns: Int,
    val consistencyPercent: Int
)

private fun calculateGoalTelemetry(
    createdEpochDay: Long,
    todayEpochDay: Long,
    logsByDay: Map<Long, String>
): GoalTelemetry {
    val currentStreak = GoalDateUtils.calculateStreak(
        createdEpochDay = createdEpochDay,
        todayEpochDay = todayEpochDay,
        logsByDay = logsByDay
    )
    var totalEvaluated = 0
    var totalCheckIns = 0
    var longestStreak = 0
    var runningStreak = 0
    var day = createdEpochDay
    while (day <= todayEpochDay) {
        val status = logsByDay[day]
        if (day == todayEpochDay) {
            when (status) {
                GoalLogEntity.STATUS_COMPLETED -> {
                    totalEvaluated++
                    totalCheckIns++
                    runningStreak++
                    if (runningStreak > longestStreak) longestStreak = runningStreak
                }
                GoalLogEntity.STATUS_MISSED -> {
                    totalEvaluated++
                    runningStreak = 0
                }
            }
        } else {
            totalEvaluated++
            if (status != GoalLogEntity.STATUS_MISSED) {
                totalCheckIns++
                runningStreak++
                if (runningStreak > longestStreak) longestStreak = runningStreak
            } else {
                runningStreak = 0
            }
        }
        day++
    }
    val consistencyPercent = if (totalEvaluated == 0) {
        0
    } else {
        ((totalCheckIns * 100f) / totalEvaluated).roundToInt().coerceIn(0, 100)
    }
    return GoalTelemetry(
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        totalCheckIns = totalCheckIns,
        consistencyPercent = consistencyPercent
    )
}

private fun formatReminderTime12Hour(hour24: Int, minute: Int): String {
    val isAm = hour24 < 12
    val h12 = (hour24 % 12).let { if (it == 0) 12 else it }
    val minStr = minute.toString().padStart(2, '0')
    val suffix = if (isAm) "AM" else "PM"
    return "$h12:$minStr $suffix"
}

@Composable
fun GoalHeatmapCard(
    goal: GoalEntity,
    logsByDay: Map<Long, String>,
    todayEpochDay: Long,
    onMarkMissed: () -> Unit,
    onMarkCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    activeMenuAnchorId: String? = null,
    onOpenMenu: (AnchoredMenuRequest) -> Unit = {}
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val menuContainer = LocalAnchoredMenuContainer.current
    val goalColor = remember(goal.colorHex) { Color(goal.colorHex) }
    val createdEpochDay = remember(goal.createdAt) {
        GoalDateUtils.epochDayFromTimestamp(goal.createdAt)
    }
    val todayStatus = logsByDay[todayEpochDay]
    val isMissedToday = todayStatus == GoalLogEntity.STATUS_MISSED
    val isCompletedToday = todayStatus == GoalLogEntity.STATUS_COMPLETED
    val telemetry = remember(createdEpochDay, todayEpochDay, logsByDay) {
        calculateGoalTelemetry(createdEpochDay, todayEpochDay, logsByDay)
    }
    val streak = telemetry.currentStreak
    val consistencyPercent = telemetry.consistencyPercent
    val formattedReminder = remember(goal.reminderEnabled, goal.reminderHour, goal.reminderMinute) {
        if (goal.reminderEnabled) formatReminderTime12Hour(goal.reminderHour, goal.reminderMinute) else null
    }

    val anchorId = "goal_${goal.id}"
    val isMenuAnchorActive = activeMenuAnchorId == anchorId
    var menuButtonCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val missedPhysics = rememberLiquidJellyPhysics()
    val completePhysics = rememberLiquidJellyPhysics()
    val menuPhysics = rememberLiquidJellyPhysics()
    val isCardElevated = missedPhysics.isElevated || completePhysics.isElevated || menuPhysics.isElevated || isMenuAnchorActive

    val cardShape = RoundedCornerShape(22.dp)
    val cardTopColor = if (isLight) Color(0xFFF8F8FB) else Color(0xFF16161A)
    val cardBottomColor = if (isLight) Color(0xFFF1F1F5) else Color(0xFF111114)
    val glassBorderBottom = AppTheme.glassBorderBottomColor

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isCardElevated) 2f else 0f)
            .drawBehind {
                val cornerPx = 22.dp.toPx()
                val cr = CornerRadius(cornerPx, cornerPx)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(cardTopColor, cardBottomColor)
                    ),
                    cornerRadius = cr
                )
                // Whisper-soft top-left corner radial tint anchored behind the goal icon badge
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            goalColor.copy(alpha = if (isLight) 0.10f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(36.dp.toPx(), 34.dp.toPx()),
                        radius = 110.dp.toPx()
                    ),
                    cornerRadius = cr
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        goalColor.copy(alpha = 0.30f),
                        glassBorderBottom
                    )
                ),
                shape = cardShape
            )
            .testTag("goal_card_${goal.id}")
    ) {
        val isCompactCard = maxWidth < 316.dp
        val badgeSize = if (isCompactCard) 38.dp else 42.dp
        val badgeIconSize = if (isCompactCard) 18.dp else 20.dp

        val statusButtons: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Missed (X) button — 32.dp rounded-square visual inside 44.dp touch target (GLOW-ONLY, zero stretch)
                val missedInteraction = remember { MutableInteractionSource() }
                val targetMissedBg = if (isMissedToday) {
                    SemanticRed.copy(alpha = 0.18f)
                } else {
                    AppTheme.recessedTrackColor.copy(alpha = 0.7f)
                }
                val targetMissedBorder = if (isMissedToday) {
                    SemanticRed.copy(alpha = 0.72f)
                } else {
                    AppTheme.cardBorder
                }
                val targetMissedTint = if (isMissedToday) SemanticRed else AppTheme.secondaryText

                val missedBg by animateColorAsState(
                    targetValue = targetMissedBg,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "missed_bg_${goal.id}"
                )
                val missedBorder by animateColorAsState(
                    targetValue = targetMissedBorder,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "missed_border_${goal.id}"
                )
                val missedTint by animateColorAsState(
                    targetValue = targetMissedTint,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "missed_tint_${goal.id}"
                )

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .zIndex(if (missedPhysics.isElevated) 2f else 0f)
                        .clickable(
                            interactionSource = missedInteraction,
                            indication = null
                        ) {
                            TactileHaptics.click(view)
                            onMarkMissed()
                        }
                        .testTag("goal_missed_button_${goal.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .liquidPressBloom(
                                interactionSource = missedInteraction,
                                shape = RoundedCornerShape(10.dp),
                                expandAmount = 0f,
                                enableStretch = false,
                                glowRange = 22.dp,
                                whiteAlpha = 0.18f,
                                amberAlpha = 0.10f,
                                primaryGlowColor = SemanticRed,
                                secondaryGlowColor = AppTheme.accentCoral,
                                shadowCornerRadius = 10.dp,
                                consumeDragInsideDetach = false,
                                externalPhysics = missedPhysics
                            )
                            .background(missedBg, RoundedCornerShape(10.dp))
                            .border(1.dp, missedBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (isMissedToday) "Clear missed status" else "Mark missed today",
                            tint = missedTint,
                            modifier = Modifier
                                .size(15.dp)
                                .liquidPressContentTint(
                                    interactionSource = missedInteraction,
                                    activeColor = SemanticRed,
                                    physics = missedPhysics
                                )
                        )
                    }
                }

                // Completed (Shield) button — 32.dp rounded-square visual inside 44.dp touch target (GLOW-ONLY, zero stretch)
                val completeInteraction = remember { MutableInteractionSource() }
                val shieldPop = remember { Animatable(1f) }
                var wasCompleted by remember { mutableStateOf(isCompletedToday) }
                LaunchedEffect(isCompletedToday) {
                    if (isCompletedToday && !wasCompleted) {
                        shieldPop.snapTo(1.12f)
                        shieldPop.animateTo(
                            targetValue = 1.0f,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f)
                        )
                    }
                    wasCompleted = isCompletedToday
                }

                val targetShieldBg = if (isCompletedToday) {
                    goalColor.copy(alpha = 0.22f)
                } else {
                    AppTheme.recessedTrackColor.copy(alpha = 0.7f)
                }
                val targetShieldBorder = if (isCompletedToday) {
                    goalColor.copy(alpha = 0.80f)
                } else {
                    AppTheme.cardBorder
                }
                val targetShieldTint = if (isCompletedToday) goalColor else AppTheme.secondaryText

                val shieldBg by animateColorAsState(
                    targetValue = targetShieldBg,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "shield_bg_${goal.id}"
                )
                val shieldBorder by animateColorAsState(
                    targetValue = targetShieldBorder,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "shield_border_${goal.id}"
                )
                val shieldTint by animateColorAsState(
                    targetValue = targetShieldTint,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "shield_tint_${goal.id}"
                )

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .zIndex(if (completePhysics.isElevated) 2f else 0f)
                        .clickable(
                            interactionSource = completeInteraction,
                            indication = null
                        ) {
                            TactileHaptics.confirm(view)
                            onMarkCompleted()
                        }
                        .testTag("goal_complete_button_${goal.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .liquidPressBloom(
                                interactionSource = completeInteraction,
                                shape = RoundedCornerShape(10.dp),
                                expandAmount = 0f,
                                enableStretch = false,
                                glowRange = 24.dp,
                                whiteAlpha = 0.18f,
                                amberAlpha = 0.10f,
                                primaryGlowColor = goalColor,
                                secondaryGlowColor = AppTheme.accentAmber,
                                shadowCornerRadius = 10.dp,
                                consumeDragInsideDetach = false,
                                externalPhysics = completePhysics
                            )
                            .background(shieldBg, RoundedCornerShape(10.dp))
                            .border(1.dp, shieldBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCompletedToday) Icons.Rounded.Shield else Icons.Outlined.Shield,
                            contentDescription = if (isCompletedToday) "Clear completed status" else "Mark completed today",
                            tint = shieldTint,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer {
                                    scaleX = shieldPop.value
                                    scaleY = shieldPop.value
                                }
                                .liquidPressContentTint(
                                    interactionSource = completeInteraction,
                                    activeColor = if (isCompletedToday) goalColor else AppTheme.accentAmber,
                                    physics = completePhysics
                                )
                        )
                    }
                }
            }
        }

        val accentAmber = AppTheme.accentAmber
        val optionsMenuButton: @Composable () -> Unit = {
            // 3-dot Menu button (Edit & Delete ONLY) — opens root LiquidAnchoredMenuOverlay
            val menuBtnInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .zIndex(if (menuPhysics.isElevated) 2f else 0f)
                    .onGloballyPositioned { coords ->
                        menuButtonCoords = coords
                    }
                    .graphicsLayer {
                        alpha = if (isMenuAnchorActive) 0f else 1f
                    }
                    .clickable(
                        interactionSource = menuBtnInteraction,
                        indication = null
                    ) {
                        TactileHaptics.lightTick(view)
                        val bounds = menuContainer?.boundsInContainer(menuButtonCoords)
                            ?: androidx.compose.ui.geometry.Rect.Zero
                        onOpenMenu(
                            AnchoredMenuRequest(
                                anchorId = anchorId,
                                anchorBoundsInContainer = bounds,
                                menuTestTag = "goal_options_menu_${goal.id}",
                                actions = listOf(
                                    AnchoredMenuAction(
                                        label = "Edit",
                                        icon = Icons.Rounded.Edit,
                                        testTag = "goal_menu_edit_${goal.id}",
                                        accentColor = accentAmber,
                                        onClick = onEdit
                                    ),
                                    AnchoredMenuAction(
                                        label = "Delete",
                                        icon = Icons.Rounded.Delete,
                                        testTag = "goal_menu_delete_${goal.id}",
                                        isDestructive = true,
                                        onClick = onDelete
                                    )
                                )
                            )
                        )
                    }
                    .testTag("goal_menu_button_${goal.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .liquidPressBloom(
                            interactionSource = menuBtnInteraction,
                            shape = RoundedCornerShape(10.dp),
                            expandAmount = 0.08f,
                            enableStretch = true,
                            shadowCornerRadius = 10.dp,
                            consumeDragInsideDetach = false,
                            externalPhysics = menuPhysics
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Goal options",
                        tint = AppTheme.secondaryText,
                        modifier = Modifier
                            .size(18.dp)
                            .liquidPressContentTint(
                                interactionSource = menuBtnInteraction,
                                physics = menuPhysics
                            )
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isCompactCard) 12.dp else 16.dp,
                    end = if (isCompactCard) 4.dp else 6.dp,
                    top = 14.dp,
                    bottom = 14.dp
                )
        ) {
            // Top Row: Squircle Badge | Title + Telemetry | (X, Shield on wide cards) | 3-dot Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GoalBadgeIcon(
                    iconKey = goal.iconKey,
                    isEmoji = goal.isEmoji,
                    goalColor = goalColor,
                    containerSize = badgeSize,
                    iconSize = badgeIconSize,
                    borderWidth = 1.dp,
                    borderColor = goalColor.copy(alpha = 0.44f),
                    shape = RoundedCornerShape(13.dp),
                    showRim = true,
                    backgroundAlpha = 0.16f,
                    auraAlpha = 0.22f
                )

                Spacer(modifier = Modifier.width(if (isCompactCard) 10.dp else 12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = goal.name,
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (streak > 0) AppTheme.accentCoral else AppTheme.secondaryText,
                            modifier = Modifier.size(13.dp)
                        )
                        RollingOdometerText(
                            text = "${streak}d streak",
                            color = AppTheme.secondaryBodyText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppTheme.fontFamily
                        )
                        Text(
                            text = "·",
                            color = AppTheme.secondaryText.copy(alpha = 0.6f),
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "$consistencyPercent%",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        if (formattedReminder != null && !isCompactCard) {
                            Text(
                                text = "·",
                                color = AppTheme.secondaryText.copy(alpha = 0.6f),
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 12.sp
                            )
                            Icon(
                                imageVector = Icons.Outlined.Alarm,
                                contentDescription = null,
                                tint = AppTheme.secondaryText.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = formattedReminder,
                                color = AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                    if (formattedReminder != null && isCompactCard) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Alarm,
                                contentDescription = null,
                                tint = AppTheme.secondaryText.copy(alpha = 0.85f),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = formattedReminder,
                                color = AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp,
                                maxLines = 1,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }

                if (!isCompactCard) {
                    statusButtons()
                }
                optionsMenuButton()
            }

            if (isCompactCard) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    statusButtons()
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactCard) 6.dp else 12.dp))

            // Contribution Heatmap Matrix (21 weeks ~5 months ending on today's column)
            GoalContributionHeatmap(
                goalColor = goalColor,
                logsByDay = logsByDay,
                createdEpochDay = createdEpochDay,
                todayEpochDay = todayEpochDay,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
            )

            // Editorial Telemetry Footer (100% live data computed from GoalEntity & logs)
            HorizontalDivider(
                color = AppTheme.hairlineDividerColor,
                thickness = 0.5.dp,
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 10.dp, end = 10.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Longest: ${telemetry.longestStreak}d  ·  ${telemetry.totalCheckIns} check-ins",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.weight(1f, fill = false)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .background(AppTheme.iconBadgeBg, CircleShape)
                        .border(1.dp, AppTheme.hairlineDividerColor, CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = goal.category,
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalContributionHeatmap(
    goalColor: Color,
    logsByDay: Map<Long, String>,
    createdEpochDay: Long,
    todayEpochDay: Long,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val monthLayout = remember(todayEpochDay) {
        GoalDateUtils.computeHeatmapMonthLayout(
            todayEpochDay = todayEpochDay,
            weeks = HEATMAP_WEEKS
        )
    }
    val firstWeekMonday = monthLayout.firstWeekMonday

    val isLight = AppTheme.isLight
    val todayOutlineColor = AppTheme.primaryText
    val accentAmber = AppTheme.accentAmber
    val missedBgColor = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.055f)
    val inactiveBgColor = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.055f)
    val secondaryLabelColor = AppTheme.secondaryText
    val monthDividerColor = AppTheme.hairlineDividerColor
    val labelTextStyle = TextStyle(
        color = secondaryLabelColor.copy(alpha = 0.84f),
        fontFamily = AppTheme.fontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val todayStatus = logsByDay[todayEpochDay]
    val targetTodayFill = when (todayStatus) {
        GoalLogEntity.STATUS_COMPLETED -> goalColor
        GoalLogEntity.STATUS_MISSED -> missedBgColor
        else -> goalColor.copy(alpha = 0.06f)
    }
    val animatedTodayFill by animateColorAsState(
        targetValue = targetTodayFill,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "heatmap_today_fill"
    )
    val todayHaloAlpha by animateFloatAsState(
        targetValue = if (todayStatus == GoalLogEntity.STATUS_COMPLETED) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "heatmap_today_halo"
    )

    var inspectedEpochDay by remember { mutableStateOf<Long?>(null) }
    var inspectTapToken by remember { mutableLongStateOf(0L) }

    LaunchedEffect(inspectTapToken) {
        if (inspectedEpochDay != null) {
            delay(2200L)
            inspectedEpochDay = null
        }
    }

    val tooltipText = remember(inspectedEpochDay, createdEpochDay, todayEpochDay, logsByDay) {
        val epoch = inspectedEpochDay ?: return@remember null
        val civil = GoalDateUtils.civilFromDays(epoch)
        val monthShort = GoalDateUtils.shortMonth(epoch)
        val dateStr = "$monthShort ${civil.day}"
        val statusStr = when {
            epoch < createdEpochDay -> "Before goal start"
            logsByDay[epoch] == GoalLogEntity.STATUS_MISSED -> "Missed"
            logsByDay[epoch] == GoalLogEntity.STATUS_COMPLETED -> "Completed"
            epoch == todayEpochDay -> "Pending"
            else -> "Completed"
        }
        "$dateStr • $statusStr"
    }

    BoxWithConstraints(modifier = modifier) {
        val dayLabelWidth = 14.dp
        val labelGap = 4.dp
        val gridWidth = (maxWidth - dayLabelWidth - labelGap).coerceAtLeast(100.dp)
        val cellGap = 2.5.dp
        val monthGap = 6.5.dp
        val boundaryCount = monthLayout.boundaryCols.size
        val totalGapWidth = cellGap * (HEATMAP_WEEKS - 1 - boundaryCount) + monthGap * boundaryCount
        val cellSize = ((gridWidth - totalGapWidth) / HEATMAP_WEEKS)
            .coerceAtMost(16.dp)
            .coerceAtLeast(3.dp)
        val totalGridHeight = cellSize * 7 + cellGap * 6
        val rowStep = cellSize + cellGap

        val colXPositionsPx = remember(density, cellSize, cellGap, monthGap, monthLayout.boundaryCols) {
            with(density) {
                val cellPx = cellSize.toPx()
                val gapPx = cellGap.toPx()
                val monthGapPx = monthGap.toPx()
                val positions = FloatArray(HEATMAP_WEEKS)
                var cursor = 0f
                for (col in 0 until HEATMAP_WEEKS) {
                    if (col > 0) {
                        cursor += if (col in monthLayout.boundaryCols) monthGapPx else gapPx
                    }
                    positions[col] = cursor
                    cursor += cellPx
                }
                positions
            }
        }
        val actualGridWidthPx = remember(density, cellSize, colXPositionsPx) {
            with(density) { colXPositionsPx.last() + cellSize.toPx() }
        }
        val actualGridWidthDp = with(density) { actualGridWidthPx.toDp() }
        val minLabelSpacingPx = with(density) { 4.dp.toPx() }
        val placedLabels = remember(
            monthLayout.markers,
            colXPositionsPx,
            actualGridWidthPx,
            minLabelSpacingPx,
            labelTextStyle,
            textMeasurer
        ) {
            GoalDateUtils.resolveHeatmapLabelPlacements(
                markers = monthLayout.markers,
                colXPositions = colXPositionsPx,
                gridWidthPx = actualGridWidthPx,
                minSpacingPx = minLabelSpacingPx,
                useFullLabel = true,
                measureWidth = { text ->
                    textMeasurer.measure(
                        text = text,
                        style = labelTextStyle,
                        maxLines = 1,
                        softWrap = false
                    ).size.width.toFloat()
                }
            )
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top axis: Month labels aligned to separated month sections
                Box(
                    modifier = Modifier
                        .padding(start = dayLabelWidth + labelGap)
                        .width(actualGridWidthDp)
                        .height(16.dp)
                ) {
                    placedLabels.forEach { placed ->
                        Text(
                            text = placed.text,
                            style = labelTextStyle,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.offset { IntOffset(placed.xPx.roundToInt(), 0) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Matrix row: Left day axis + 21x7 Canvas with month boundary separators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left axis: M, W, F, S aligned cleanly to Mon (0), Wed (2), Fri (4), Sun (6)
                    Box(
                        modifier = Modifier
                            .width(dayLabelWidth)
                            .height(totalGridHeight)
                    ) {
                        val dayLabels = listOf(0 to "M", 2 to "W", 4 to "F", 6 to "S")
                        dayLabels.forEach { (rowIdx, letter) ->
                            val topOffset = rowStep * rowIdx
                            Box(
                                modifier = Modifier
                                    .padding(top = topOffset)
                                    .size(width = dayLabelWidth, height = cellSize),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = letter,
                                    color = secondaryLabelColor.copy(alpha = 0.72f),
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Normal,
                                    lineHeight = 9.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(labelGap))

                    val cellPx = with(density) { cellSize.toPx() }
                    val gapPx = with(density) { cellGap.toPx() }
                    val rowStepPx = cellPx + gapPx

                    Canvas(
                        modifier = Modifier
                            .size(
                                width = actualGridWidthDp,
                                height = totalGridHeight
                            )
                            .pointerInput(firstWeekMonday, todayEpochDay, colXPositionsPx, cellPx, rowStepPx) {
                                detectTapGestures { offset ->
                                    var matchedCol = -1
                                    for (col in 0 until HEATMAP_WEEKS) {
                                        val colLeft = colXPositionsPx[col] - gapPx * 0.5f
                                        val colRight = colXPositionsPx[col] + cellPx + gapPx * 0.5f
                                        if (offset.x in colLeft..colRight) {
                                            matchedCol = col
                                            break
                                        }
                                    }
                                    val matchedRow = (offset.y / rowStepPx).toInt()
                                    if (matchedCol in 0 until HEATMAP_WEEKS && matchedRow in 0..6) {
                                        val epochDay = firstWeekMonday + matchedCol * 7L + matchedRow
                                        if (epochDay <= todayEpochDay) {
                                            TactileHaptics.lightTick(view)
                                            inspectedEpochDay = epochDay
                                            inspectTapToken++
                                        }
                                    }
                                }
                            }
                    ) {
                        val monthGapPx = monthGap.toPx()
                        val cornerPx = 3.5.dp.toPx()
                        val strokePx = 1.5.dp.toPx()
                        val xStrokePx = 1.3.dp.toPx()
                        val dividerStrokePx = 0.75.dp.toPx()

                        // Subtle vertical hairline dividers centered inside each month gap
                        for (col in monthLayout.boundaryCols) {
                            val dividerX = colXPositionsPx[col] - monthGapPx / 2f
                            drawLine(
                                color = monthDividerColor,
                                start = Offset(dividerX, 0f),
                                end = Offset(dividerX, size.height),
                                strokeWidth = dividerStrokePx
                            )
                        }

                        for (col in 0 until HEATMAP_WEEKS) {
                            val weekStart = firstWeekMonday + col * 7L
                            val x = colXPositionsPx[col]
                            for (row in 0 until 7) {
                                val epochDay = weekStart + row
                                // Future days after today: hidden / transparent
                                if (epochDay > todayEpochDay) continue

                                val y = row * rowStepPx
                                val isToday = epochDay == todayEpochDay
                                val isInspected = inspectedEpochDay == epochDay

                                if (isToday && todayHaloAlpha > 0.02f) {
                                    val haloRadius = cellPx * 1.45f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                goalColor.copy(alpha = 0.45f * todayHaloAlpha),
                                                Color.Transparent
                                            ),
                                            center = Offset(x + cellPx * 0.5f, y + cellPx * 0.5f),
                                            radius = haloRadius
                                        ),
                                        radius = haloRadius,
                                        center = Offset(x + cellPx * 0.5f, y + cellPx * 0.5f)
                                    )
                                }

                                if (epochDay < createdEpochDay) {
                                    // Before creation: inactive/dimmed cell
                                    drawRoundRect(
                                        color = inactiveBgColor,
                                        topLeft = Offset(x, y),
                                        size = Size(cellPx, cellPx),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                                    )
                                } else {
                                    // Active range (createdEpochDay..todayEpochDay)
                                    val status = logsByDay[epochDay]
                                    if (isToday) {
                                        drawRoundRect(
                                            color = animatedTodayFill,
                                            topLeft = Offset(x, y),
                                            size = Size(cellPx, cellPx),
                                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                                        )
                                        if (status == GoalLogEntity.STATUS_MISSED) {
                                            val inset = cellPx * 0.27f
                                            drawLine(
                                                color = SemanticRed,
                                                start = Offset(x + inset, y + inset),
                                                end = Offset(x + cellPx - inset, y + cellPx - inset),
                                                strokeWidth = xStrokePx,
                                                cap = StrokeCap.Round
                                            )
                                            drawLine(
                                                color = SemanticRed,
                                                start = Offset(x + cellPx - inset, y + inset),
                                                end = Offset(x + inset, y + cellPx - inset),
                                                strokeWidth = xStrokePx,
                                                cap = StrokeCap.Round
                                            )
                                        }
                                    } else if (status == GoalLogEntity.STATUS_MISSED) {
                                        drawRoundRect(
                                            color = missedBgColor,
                                            topLeft = Offset(x, y),
                                            size = Size(cellPx, cellPx),
                                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                                        )
                                        val inset = cellPx * 0.27f
                                        drawLine(
                                            color = goalColor,
                                            start = Offset(x + inset, y + inset),
                                            end = Offset(x + cellPx - inset, y + cellPx - inset),
                                            strokeWidth = xStrokePx,
                                            cap = StrokeCap.Round
                                        )
                                        drawLine(
                                            color = goalColor,
                                            start = Offset(x + cellPx - inset, y + inset),
                                            end = Offset(x + inset, y + cellPx - inset),
                                            strokeWidth = xStrokePx,
                                            cap = StrokeCap.Round
                                        )
                                    } else {
                                        // Past active days (auto-met after day ends) or explicitly COMPLETED
                                        val topSheen = lerp(goalColor, Color.White, if (isLight) 0.14f else 0.18f)
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(topSheen, goalColor),
                                                startY = y,
                                                endY = y + cellPx
                                            ),
                                            topLeft = Offset(x, y),
                                            size = Size(cellPx, cellPx),
                                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                                        )
                                    }
                                }

                                if (isToday) {
                                    drawRoundRect(
                                        color = todayOutlineColor,
                                        topLeft = Offset(x + strokePx / 2f, y + strokePx / 2f),
                                        size = Size(cellPx - strokePx, cellPx - strokePx),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                                        style = Stroke(width = strokePx)
                                    )
                                } else if (isInspected) {
                                    drawRoundRect(
                                        color = accentAmber,
                                        topLeft = Offset(x + strokePx / 2f, y + strokePx / 2f),
                                        size = Size(cellPx - strokePx, cellPx - strokePx),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                                        style = Stroke(width = strokePx)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tap-to-inspect floating matte-glass tooltip
            AnimatedVisibility(
                visible = tooltipText != null,
                enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(180, easing = FastOutSlowInEasing)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = (-8).dp)
                    .zIndex(4f)
            ) {
                MatteGlassSurface(
                    shape = CircleShape,
                    elevated = true,
                    clipContent = false,
                    borderColor = goalColor.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = tooltipText.orEmpty(),
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
