package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.haptics.TactileHaptics
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalIconPickerSheet(
    selectedIconKey: String,
    selectedIsEmoji: Boolean,
    selectedColor: Color,
    onSelect: (iconKey: String, isEmoji: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEmojis by remember { mutableStateOf(selectedIsEmoji) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (AppTheme.isLight) Color.White else Color(0xFF141417),
        contentColor = AppTheme.primaryText,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Choose Icon",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                val closeSheetInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onDismiss,
                    interactionSource = closeSheetInteraction,
                    modifier = Modifier.liquidPressBloom(
                        interactionSource = closeSheetInteraction,
                        shape = CircleShape,
                        expandAmount = 0.08f,
                        consumeDragInsideDetach = true
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close icon picker",
                        tint = AppTheme.secondaryText,
                        modifier = Modifier.liquidPressContentTint(interactionSource = closeSheetInteraction)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Toggle between Icons and Emojis
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "Icons", true to "Emojis").forEach { (isEmojiTab, label) ->
                    val active = showEmojis == isEmojiTab
                    val tabInteraction = remember(isEmojiTab) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .liquidPressBloom(
                                interactionSource = tabInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                consumeDragInsideDetach = true
                            )
                            .clip(CircleShape)
                            .background(if (active) AppTheme.selectedPillBg else Color.Transparent)
                            .clickable(
                                interactionSource = tabInteraction,
                                indication = null
                            ) {
                                TactileHaptics.lightTick(view)
                                showEmojis = isEmojiTab
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) AppTheme.primaryText else AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier.liquidPressContentTint(interactionSource = tabInteraction)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!showEmojis) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItems(GoalCatalog.allVectorIcons, key = { it.key }) { option ->
                        val isSelected = !selectedIsEmoji && selectedIconKey == option.key
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) selectedColor.copy(alpha = 0.16f)
                                    else AppTheme.surfaceColor
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) selectedColor else AppTheme.cardBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    TactileHaptics.lightTick(view)
                                    onSelect(option.key, false)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = option.vector,
                                contentDescription = option.label,
                                tint = if (isSelected) selectedColor else AppTheme.primaryText,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItems(GoalCatalog.allEmojis, key = { it }) { emoji ->
                        val isSelected = selectedIsEmoji && selectedIconKey == emoji
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) selectedColor.copy(alpha = 0.16f)
                                    else AppTheme.surfaceColor
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) selectedColor else AppTheme.cardBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    TactileHaptics.lightTick(view)
                                    onSelect(emoji, true)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 24.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomCategoryDialog(
    selectedColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(AppTheme.surfaceColor)
                .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                .padding(24.dp)
                .testTag("custom_category_dialog")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(
                    text = "New Category",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicTextField(
                        value = input,
                        onValueChange = { if (it.length <= 24) input = it },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("custom_category_input"),
                        textStyle = TextStyle(
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(selectedColor),
                        decorationBox = { inner ->
                            Box {
                                if (input.isEmpty()) {
                                    Text(
                                        text = "e.g. Reading, Recovery",
                                        color = AppTheme.secondaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 16.sp
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    HorizontalDivider(color = selectedColor.copy(alpha = 0.6f), thickness = 1.dp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cancelCatInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .liquidPressBloom(
                                interactionSource = cancelCatInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                consumeDragInsideDetach = true
                            )
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = cancelCatInteraction,
                                indication = null
                            ) {
                                TactileHaptics.lightTick(view)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.liquidPressContentTint(interactionSource = cancelCatInteraction)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val enabled = input.trim().isNotEmpty()
                    val saveCatInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .liquidPressBloom(
                                interactionSource = saveCatInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                enabled = enabled,
                                consumeDragInsideDetach = true
                            )
                            .clip(CircleShape)
                            .background(if (enabled) selectedColor else AppTheme.cardBorder)
                            .clickable(
                                enabled = enabled,
                                interactionSource = saveCatInteraction,
                                indication = null
                            ) {
                                TactileHaptics.confirm(view)
                                onConfirm(input.trim())
                            }
                            .padding(horizontal = 22.dp)
                            .testTag("custom_category_save_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Add",
                            color = if (enabled) GoalCatalog.contrastingContentColor(selectedColor)
                            else AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = saveCatInteraction,
                                activeColor = if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentCoral,
                                enabled = enabled
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Scrollable snap-wheel time picker card matching Stage 3 of the Goal Wizard.
 * Shows 01..12 hour wheel, ":" divider, 00..59 minute wheel, and stacked AM/PM buttons.
 */
@Composable
fun GoalWheelTimePickerCard(
    hour12: Int, // 1..12
    minute: Int, // 0..59
    isAm: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onHourChanged: (Int) -> Unit,
    onMinuteChanged: (Int) -> Unit,
    onAmPmChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val hours = remember { (1..12).toList() }
    val minutes = remember { (0..59).toList() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(20.dp))
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .testTag("goal_time_picker_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            WheelNumberColumn(
                values = hours,
                selectedValue = hour12,
                enabled = enabled,
                accentColor = accentColor,
                onValueSelected = onHourChanged,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = ":",
                color = if (enabled) AppTheme.primaryText else AppTheme.secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            WheelNumberColumn(
                values = minutes,
                selectedValue = minute,
                enabled = enabled,
                accentColor = accentColor,
                onValueSelected = onMinuteChanged,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AmPmTogglePill(
                    label = "AM",
                    selected = isAm,
                    enabled = enabled,
                    accentColor = accentColor,
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onAmPmChanged(true)
                    }
                )
                AmPmTogglePill(
                    label = "PM",
                    selected = !isAm,
                    enabled = enabled,
                    accentColor = accentColor,
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onAmPmChanged(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun AmPmTogglePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val bgColor = if (selected) {
        accentColor.copy(alpha = if (AppTheme.isLight) 0.25f else 0.24f)
    } else {
        Color.Transparent
    }
    val borderColor = if (selected) {
        accentColor.copy(alpha = 0.7f)
    } else {
        AppTheme.cardBorder
    }
    val textColor = if (selected) {
        if (AppTheme.isLight) AppTheme.primaryText else accentColor
    } else {
        AppTheme.secondaryText
    }

    val pillInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 44.dp)
            .liquidPressBloom(
                interactionSource = pillInteraction,
                shape = RoundedCornerShape(12.dp),
                expandAmount = 0.08f,
                enabled = enabled,
                shadowCornerRadius = 12.dp,
                consumeDragInsideDetach = true
            )
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(
                enabled = enabled,
                interactionSource = pillInteraction,
                indication = null,
                onClick = onClick
            )
            .testTag("goal_ampm_${label.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = AppTheme.fontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.liquidPressContentTint(interactionSource = pillInteraction, enabled = enabled)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelNumberColumn(
    values: List<Int>,
    selectedValue: Int,
    enabled: Boolean,
    accentColor: Color,
    onValueSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 42.dp
    val visibleCount = 5
    val centerPad = itemHeight * 2
    val initialIndex = remember { values.indexOf(selectedValue).coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: initialIndex
        }
    }

    LaunchedEffect(centerIndex) {
        val candidate = values.getOrNull(centerIndex)
        if (candidate != null && candidate != selectedValue && enabled) {
            TactileHaptics.lightTick(view)
            onValueSelected(candidate)
        }
    }

    val pillBg = if (AppTheme.isLight) {
        accentColor.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.08f)
    }

    Box(
        modifier = modifier.height(itemHeight * visibleCount),
        contentAlignment = Alignment.Center
    ) {
        // Highlighted center pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight + 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pillBg)
                .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
        )

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            userScrollEnabled = enabled,
            contentPadding = PaddingValues(vertical = centerPad),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(values.size) { index ->
                val value = values[index]
                val distance = abs(index - centerIndex)
                val alpha = when (distance) {
                    0 -> 1f
                    1 -> 0.50f
                    else -> 0.24f
                }
                val textColor = if (distance == 0) {
                    if (AppTheme.isLight) AppTheme.primaryText else accentColor
                } else {
                    AppTheme.secondaryText
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            coroutineScope.launch {
                                listState.animateScrollToItem(index)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = value.toString().padStart(2, '0'),
                        color = textColor.copy(alpha = alpha),
                        fontFamily = AppTheme.fontFamily,
                        fontSize = if (distance == 0) 24.sp else 18.sp,
                        fontWeight = if (distance == 0) FontWeight.Medium else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}
