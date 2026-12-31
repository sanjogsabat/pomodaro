package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.example.data.GoalDateUtils
import com.example.data.GoalEntity
import com.example.data.GoalLogEntity
import com.example.haptics.TactileHaptics
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SemanticRed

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
    isLandscape: Boolean = false
) {
    val view = LocalView.current
    val todayEpochDay = remember { GoalDateUtils.todayEpochDay() }

    val usedCategories = remember(goals) {
        goals.map { it.category.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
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
                selectedCategory = selectedCategory,
                onSelectCategory = { cat ->
                    TactileHaptics.lightTick(view)
                    selectedCategory = cat
                },
                modifier = Modifier.padding(
                    start = if (isLandscape) 16.dp else 20.dp,
                    end = if (isLandscape) 16.dp else 20.dp,
                    bottom = if (isLandscape) 6.dp else 8.dp
                )
            )
        }

        if (goals.isEmpty()) {
            GoalsEmptyState(
                modifier = Modifier
                    .fillMaxSize()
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
                gridItems(
                    items = filteredGoals,
                    key = { it.id }
                ) { goal ->
                    GoalHeatmapCard(
                        goal = goal,
                        logsByDay = logsByGoalId[goal.id].orEmpty(),
                        todayEpochDay = todayEpochDay,
                        onMarkMissed = { onMarkMissed(goal) },
                        onMarkCompleted = { onMarkCompleted(goal) },
                        onEdit = { onEditGoal(goal) },
                        onDelete = { onDeleteGoal(goal) }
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
                items(
                    items = filteredGoals,
                    key = { it.id }
                ) { goal ->
                    GoalHeatmapCard(
                        goal = goal,
                        logsByDay = logsByGoalId[goal.id].orEmpty(),
                        todayEpochDay = todayEpochDay,
                        onMarkMissed = { onMarkMissed(goal) },
                        onMarkCompleted = { onMarkCompleted(goal) },
                        onEdit = { onEditGoal(goal) },
                        onDelete = { onDeleteGoal(goal) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalCategoryFilterStrip(
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("goal_category_filter_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryFilterChip(
            label = "All",
            showIcon = false,
            isSelected = selectedCategory == "All",
            onClick = { onSelectCategory("All") }
        )
        categories.forEach { category ->
            CategoryFilterChip(
                label = category,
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
    showIcon: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) {
        if (AppTheme.isLight) Color(0xFF111111) else Color.White.copy(alpha = 0.14f)
    } else {
        AppTheme.surfaceColor
    }
    val borderColor = if (isSelected) {
        if (AppTheme.isLight) Color(0xFF111111) else Color.White.copy(alpha = 0.35f)
    } else {
        AppTheme.cardBorder
    }
    val contentColor = if (isSelected) {
        if (AppTheme.isLight) Color.White else AppTheme.primaryText
    } else {
        AppTheme.secondaryText
    }

    val chipInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(48.dp)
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
                .liquidPressBloom(
                    interactionSource = chipInteraction,
                    shape = RoundedCornerShape(12.dp),
                    expandAmount = 0.06f,
                    shadowCornerRadius = 12.dp,
                    consumeDragInsideDetach = false
                )
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showIcon) {
                Icon(
                    imageVector = GoalCatalog.categoryIcon(label),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .size(14.dp)
                        .liquidPressContentTint(
                            interactionSource = chipInteraction,
                            activeColor = if (isSelected && !AppTheme.isLight) AppTheme.accentCoral else if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
                        )
                )
            }
            Text(
                text = label,
                color = contentColor,
                fontFamily = AppTheme.fontFamily,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier.liquidPressContentTint(
                    interactionSource = chipInteraction,
                    activeColor = if (isSelected && !AppTheme.isLight) AppTheme.accentCoral else if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
                )
            )
        }
    }
}

@Composable
private fun GoalsEmptyState(modifier: Modifier = Modifier) {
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
                    .clip(CircleShape)
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.TrackChanges,
                    contentDescription = null,
                    tint = AppTheme.secondaryText,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "No goals yet",
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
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

@Composable
fun GoalHeatmapCard(
    goal: GoalEntity,
    logsByDay: Map<Long, String>,
    todayEpochDay: Long,
    onMarkMissed: () -> Unit,
    onMarkCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val goalColor = remember(goal.colorHex) { Color(goal.colorHex) }
    val createdEpochDay = remember(goal.createdAt) {
        GoalDateUtils.epochDayFromTimestamp(goal.createdAt)
    }
    val todayStatus = logsByDay[todayEpochDay]
    val isMissedToday = todayStatus == GoalLogEntity.STATUS_MISSED
    val isCompletedToday = todayStatus == GoalLogEntity.STATUS_COMPLETED
    val streak = remember(createdEpochDay, todayEpochDay, logsByDay) {
        GoalDateUtils.calculateStreak(createdEpochDay, todayEpochDay, logsByDay)
    }

    var menuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AppTheme.surfaceColor)
            .border(
                width = 1.dp,
                color = goalColor.copy(alpha = 0.35f),
                shape = RoundedCornerShape(24.dp)
            )
            .testTag("goal_card_${goal.id}")
    ) {
        val isCompactCard = maxWidth < 316.dp
        val menuMaxWidth = 196.dp.coerceAtMost((maxWidth - 24.dp).coerceAtLeast(156.dp))

        val statusButtons: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Missed (X) button — 38.dp visual inside 48.dp touch target
                val missedInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                    val missedBg = when {
                        isMissedToday -> goalColor.copy(alpha = 0.22f)
                        AppTheme.isLight -> Color.Black.copy(alpha = 0.06f)
                        else -> Color.White.copy(alpha = 0.07f)
                    }
                    val missedBorder = when {
                        isMissedToday -> goalColor.copy(alpha = 0.65f)
                        AppTheme.isLight -> Color.Black.copy(alpha = 0.08f)
                        else -> Color.White.copy(alpha = 0.12f)
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidPressBloom(
                                interactionSource = missedInteraction,
                                shape = RoundedCornerShape(12.dp),
                                expandAmount = 0.09f,
                                shadowCornerRadius = 12.dp,
                                consumeDragInsideDetach = false
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(missedBg)
                            .border(1.dp, missedBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (isMissedToday) "Clear missed status" else "Mark missed today",
                            tint = if (isMissedToday) goalColor else AppTheme.secondaryText,
                            modifier = Modifier
                                .size(18.dp)
                                .liquidPressContentTint(interactionSource = missedInteraction)
                        )
                    }
                }

                // Completed (Shield) button — 42.dp visual inside 48.dp touch target
                val completeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                    val shieldBg = when {
                        isCompletedToday -> goalColor
                        AppTheme.isLight -> Color.Black.copy(alpha = 0.06f)
                        else -> Color.White.copy(alpha = 0.07f)
                    }
                    val shieldBorder = when {
                        isCompletedToday -> goalColor
                        AppTheme.isLight -> Color.Black.copy(alpha = 0.08f)
                        else -> Color.White.copy(alpha = 0.12f)
                    }
                    val shieldTint = when {
                        isCompletedToday -> GoalCatalog.contrastingContentColor(goalColor)
                        else -> AppTheme.secondaryText
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .liquidPressBloom(
                                interactionSource = completeInteraction,
                                shape = RoundedCornerShape(12.dp),
                                expandAmount = 0.09f,
                                shadowCornerRadius = 12.dp,
                                consumeDragInsideDetach = false
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(shieldBg)
                            .border(1.dp, shieldBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = if (isCompletedToday) "Clear completed status" else "Mark completed today",
                            tint = shieldTint,
                            modifier = Modifier
                                .size(20.dp)
                                .liquidPressContentTint(
                                    interactionSource = completeInteraction,
                                    activeColor = if (isCompletedToday) AppTheme.accentCoral else if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
                                )
                        )
                    }
                }
            }
        }

        val optionsMenuButton: @Composable () -> Unit = {
            // 3-dot Menu button (Edit & Delete ONLY)
            Box {
                val menuBtnInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        menuExpanded = true
                    },
                    interactionSource = menuBtnInteraction,
                    modifier = Modifier
                        .liquidPressBloom(
                            interactionSource = menuBtnInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            consumeDragInsideDetach = false
                        )
                        .testTag("goal_menu_button_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Goal options",
                        tint = AppTheme.secondaryText,
                        modifier = Modifier
                            .size(20.dp)
                            .liquidPressContentTint(interactionSource = menuBtnInteraction)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    offset = DpOffset(x = (-8).dp, y = 4.dp),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = if (AppTheme.isLight) Color.White else Color(0xFF1A1A1E),
                    border = BorderStroke(1.dp, AppTheme.cardBorder),
                    modifier = Modifier
                        .width(menuMaxWidth)
                        .testTag("goal_options_menu_${goal.id}")
                ) {
                    // Option 1: Edit
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                TactileHaptics.lightTick(view)
                                menuExpanded = false
                                onEdit()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("goal_menu_edit_${goal.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppTheme.iconBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = AppTheme.primaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Edit",
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    HorizontalDivider(
                        color = AppTheme.cardBorder,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )

                    // Option 2: Delete
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                TactileHaptics.heavyClick(view)
                                menuExpanded = false
                                onDelete()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("goal_menu_delete_${goal.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SemanticRed.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = SemanticRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Delete",
                            color = SemanticRed,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isCompactCard) 12.dp else 16.dp,
                    end = if (isCompactCard) 4.dp else 6.dp,
                    top = 12.dp,
                    bottom = 16.dp
                )
        ) {
            // Top Row: Badge | Title + Streak | (X, Shield on wide cards) | 3-dot Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GoalBadgeIcon(
                    iconKey = goal.iconKey,
                    isEmoji = goal.isEmoji,
                    goalColor = goalColor,
                    containerSize = if (isCompactCard) 40.dp else 44.dp,
                    iconSize = if (isCompactCard) 20.dp else 22.dp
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
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (streak > 0) goalColor else AppTheme.secondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Streak: $streak",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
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

            Spacer(modifier = Modifier.height(if (isCompactCard) 4.dp else 10.dp))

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
    val monthLayout = remember(todayEpochDay) {
        GoalDateUtils.computeHeatmapMonthLayout(
            todayEpochDay = todayEpochDay,
            weeks = HEATMAP_WEEKS
        )
    }
    val firstWeekMonday = monthLayout.firstWeekMonday

    val isLight = AppTheme.isLight
    val todayOutlineColor = AppTheme.primaryText
    val missedBgColor = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.05f)
    val inactiveBgColor = goalColor.copy(alpha = 0.12f)
    val secondaryLabelColor = AppTheme.secondaryText
    val monthDividerColor = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
    val labelTextStyle = TextStyle(
        color = secondaryLabelColor.copy(alpha = 0.8f),
        fontFamily = AppTheme.fontFamily,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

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

                Canvas(
                    modifier = Modifier
                        .size(
                            width = actualGridWidthDp,
                            height = totalGridHeight
                        )
                ) {
                    val cellPx = cellSize.toPx()
                    val gapPx = cellGap.toPx()
                    val monthGapPx = monthGap.toPx()
                    val rowStepPx = cellPx + gapPx
                    val cornerPx = 3.dp.toPx()
                    val strokePx = 1.5.dp.toPx()
                    val xStrokePx = 1.3.dp.toPx()
                    val dividerStrokePx = 1.dp.toPx()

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
                                if (status == GoalLogEntity.STATUS_MISSED) {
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
                                } else if (isToday && status != GoalLogEntity.STATUS_COMPLETED) {
                                    // Today unmarked: keep uncoloured until the day ends (or Shield is tapped)
                                    drawRoundRect(
                                        color = goalColor.copy(alpha = 0.06f),
                                        topLeft = Offset(x, y),
                                        size = Size(cellPx, cellPx),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                                    )
                                } else {
                                    // Past active days (auto-met after day ends) or explicitly COMPLETED today
                                    drawRoundRect(
                                        color = goalColor,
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
                            }
                        }
                    }
                }
            }
        }
    }
}
