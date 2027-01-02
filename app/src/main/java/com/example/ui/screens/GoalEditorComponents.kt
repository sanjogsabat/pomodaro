package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.haptics.TactileHaptics
import com.example.ui.components.LiquidSegmentedTabsSlider
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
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
    val pickerTabs = remember {
        listOf(
            "icons" to "Icons",
            "emojis" to "Emojis"
        )
    }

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
                    fontWeight = FontWeight.SemiBold
                )
                MatteGlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close icon picker",
                    onClick = onDismiss,
                    size = 38.dp,
                    iconSize = 20.dp,
                    tint = AppTheme.secondaryText,
                    consumeDragInsideDetach = true
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Draggable jelly segmented pill slider ("Icons | Emojis")
            LiquidSegmentedTabsSlider(
                tabs = pickerTabs,
                activeTabKey = if (showEmojis) "emojis" else "icons",
                onSelectTab = { key ->
                    val nextShowEmojis = key == "emojis"
                    if (showEmojis != nextShowEmojis) {
                        TactileHaptics.lightTick(view)
                        showEmojis = nextShowEmojis
                    }
                },
                accentedActivePill = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (!showEmojis) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    contentPadding = PaddingValues(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItems(GoalCatalog.allVectorIcons, key = { it.key }) { option ->
                        val isSelected = !selectedIsEmoji && selectedIconKey == option.key
                        val tileInteraction = remember(option.key) { MutableInteractionSource() }
                        val tilePhysics = rememberLiquidJellyPhysics()
                        val tileBg by animateColorAsState(
                            targetValue = if (isSelected) selectedColor.copy(alpha = 0.16f) else AppTheme.surfaceColor,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                            label = "sheet_icon_bg_${option.key}"
                        )
                        val tileBorder by animateColorAsState(
                            targetValue = if (isSelected) selectedColor else AppTheme.cardBorder,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                            label = "sheet_icon_border_${option.key}"
                        )
                        val tileTint by animateColorAsState(
                            targetValue = if (isSelected) selectedColor else AppTheme.primaryText,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                            label = "sheet_icon_tint_${option.key}"
                        )

                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .zIndex(if (tilePhysics.isElevated) 2f else 0f)
                                .liquidPressBloom(
                                    interactionSource = tileInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    expandAmount = 0f,
                                    whiteAlpha = 0.16f,
                                    amberAlpha = 0.08f,
                                    primaryGlowColor = selectedColor,
                                    glowRange = 18.dp,
                                    shadowCornerRadius = 14.dp,
                                    enableStretch = false,
                                    consumeDragInsideDetach = false,
                                    externalPhysics = tilePhysics
                                )
                                .background(tileBg, RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = tileBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(
                                    interactionSource = tileInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.lightTick(view)
                                    onSelect(option.key, false)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = option.vector,
                                contentDescription = option.label,
                                tint = tileTint,
                                modifier = Modifier
                                    .size(24.dp)
                                    .liquidPressContentTint(
                                        interactionSource = tileInteraction,
                                        activeColor = selectedColor,
                                        physics = tilePhysics
                                    )
                            )
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    contentPadding = PaddingValues(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItems(GoalCatalog.allEmojis, key = { it }) { emoji ->
                        val isSelected = selectedIsEmoji && selectedIconKey == emoji
                        val emojiInteraction = remember(emoji) { MutableInteractionSource() }
                        val emojiPhysics = rememberLiquidJellyPhysics()
                        val tileBg by animateColorAsState(
                            targetValue = if (isSelected) selectedColor.copy(alpha = 0.16f) else AppTheme.surfaceColor,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                            label = "sheet_emoji_bg_$emoji"
                        )
                        val tileBorder by animateColorAsState(
                            targetValue = if (isSelected) selectedColor else AppTheme.cardBorder,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                            label = "sheet_emoji_border_$emoji"
                        )

                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .zIndex(if (emojiPhysics.isElevated) 2f else 0f)
                                .liquidPressBloom(
                                    interactionSource = emojiInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    expandAmount = 0f,
                                    whiteAlpha = 0.16f,
                                    amberAlpha = 0.08f,
                                    primaryGlowColor = selectedColor,
                                    glowRange = 18.dp,
                                    shadowCornerRadius = 14.dp,
                                    enableStretch = false,
                                    consumeDragInsideDetach = false,
                                    externalPhysics = emojiPhysics
                                )
                                .background(tileBg, RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = tileBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(
                                    interactionSource = emojiInteraction,
                                    indication = null
                                ) {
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
        MatteGlassSurface(
            shape = RoundedCornerShape(24.dp),
            elevated = true,
            clipContent = false,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .testTag("custom_category_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "New Category",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                MatteGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    backgroundColor = AppTheme.recessedTrackColor,
                    borderColor = selectedColor.copy(alpha = 0.6f),
                    clipContent = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    BasicTextField(
                        value = input,
                        onValueChange = { if (it.length <= 24) input = it },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(focusRequester)
                            .padding(horizontal = 16.dp)
                            .testTag("custom_category_input"),
                        textStyle = TextStyle(
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(selectedColor),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (input.isEmpty()) {
                                    Text(
                                        text = "e.g. Reading, Recovery",
                                        color = AppTheme.secondaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 15.sp
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cancelCatInteraction = remember { MutableInteractionSource() }
                    val cancelCatPhysics = rememberLiquidJellyPhysics()
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .zIndex(if (cancelCatPhysics.isElevated) 1f else 0f)
                            .liquidPressBloom(
                                interactionSource = cancelCatInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                enableStretch = true,
                                consumeDragInsideDetach = true,
                                externalPhysics = cancelCatPhysics
                            )
                            .background(Color.Transparent, CircleShape)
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
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = cancelCatInteraction,
                                physics = cancelCatPhysics
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val enabled = input.trim().isNotEmpty()
                    val saveCatInteraction = remember { MutableInteractionSource() }
                    val saveCatPhysics = rememberLiquidJellyPhysics()
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .zIndex(if (saveCatPhysics.isElevated) 1f else 0f)
                            .liquidPressBloom(
                                interactionSource = saveCatInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                primaryGlowColor = selectedColor,
                                secondaryGlowColor = AppTheme.accentAmber,
                                enabled = enabled,
                                enableStretch = true,
                                consumeDragInsideDetach = true,
                                externalPhysics = saveCatPhysics
                            )
                            .background(
                                color = if (enabled) selectedColor else AppTheme.recessedTrackColor,
                                shape = CircleShape
                            )
                            .then(
                                if (!enabled) {
                                    Modifier.border(1.dp, AppTheme.cardBorder, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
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
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = saveCatInteraction,
                                activeColor = if (enabled) GoalCatalog.contrastingContentColor(selectedColor)
                                else AppTheme.secondaryText,
                                enabled = enabled,
                                physics = saveCatPhysics
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Scrollable matte-glass snap-wheel time picker for Stage 3 of the Goal Wizard.
 * Shows 01..12 hour wheel, ":" divider, 00..59 minute wheel, and stacked CircleShape AM/PM pills.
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
    val contentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.38f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "goal_wheel_enabled_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .alpha(contentAlpha)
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
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            WheelNumberColumn(
                values = minutes,
                selectedValue = minute,
                enabled = enabled,
                accentColor = accentColor,
                onValueSelected = onMinuteChanged,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
    val accentAmber = AppTheme.accentAmber
    val targetBg = if (selected) {
        accentColor.copy(alpha = if (AppTheme.isLight) 0.20f else 0.22f)
    } else {
        AppTheme.recessedTrackColor.copy(alpha = 0.65f)
    }
    val targetText = if (selected) {
        if (AppTheme.isLight) AppTheme.primaryText else accentColor
    } else {
        AppTheme.secondaryText
    }
    val borderBrush = if (selected) {
        Brush.horizontalGradient(
            colors = listOf(accentColor, accentAmber)
        )
    } else {
        SolidColor(AppTheme.hairlineDividerColor)
    }

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "ampm_bg_$label"
    )
    val textColor by animateColorAsState(
        targetValue = targetText,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "ampm_text_$label"
    )

    val pillInteraction = remember { MutableInteractionSource() }
    val pillPhysics = rememberLiquidJellyPhysics()
    Box(
        modifier = Modifier
            .size(width = 66.dp, height = 44.dp)
            .zIndex(if (pillPhysics.isElevated) 2f else 0f)
            .liquidPressBloom(
                interactionSource = pillInteraction,
                shape = CircleShape,
                expandAmount = 0.08f,
                primaryGlowColor = accentColor,
                secondaryGlowColor = accentAmber,
                enabled = enabled,
                enableStretch = true,
                consumeDragInsideDetach = true,
                externalPhysics = pillPhysics
            )
            .background(bgColor, CircleShape)
            .border(1.dp, borderBrush, CircleShape)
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
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.liquidPressContentTint(
                interactionSource = pillInteraction,
                activeColor = accentColor,
                enabled = enabled,
                physics = pillPhysics
            )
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

    val channelBg = AppTheme.recessedTrackColor.copy(alpha = 0.55f)
    val channelShape = RoundedCornerShape(18.dp)
    val accentAmber = AppTheme.accentAmber
    val fadeBgColor = if (AppTheme.isLight) AppTheme.surfaceColor else Color(0xFF141418)

    Box(
        modifier = modifier
            .height(itemHeight * visibleCount)
            .background(channelBg, channelShape)
            .border(1.dp, AppTheme.hairlineDividerColor, channelShape),
        contentAlignment = Alignment.Center
    ) {
        // Frosted selection lens pill with glowing horizontal gradient border & soft inner warm sheen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .height(itemHeight + 4.dp)
                .background(
                    color = AppTheme.elevatedSurfaceColor.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(16.dp)
                )
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.14f),
                                accentAmber.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.maxDimension * 0.65f
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx(), 16.dp.toPx())
                    )
                }
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.72f),
                            accentAmber.copy(alpha = 0.72f)
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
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
                    1 -> 0.52f
                    else -> 0.24f
                }
                val textColor = if (distance == 0) {
                    AppTheme.primaryText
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
                        fontSize = if (distance == 0) 26.sp else 18.sp,
                        fontWeight = if (distance == 0) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }

        // Top & bottom vertical fade overlays so scrolling numbers dissolve organically
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(42.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            fadeBgColor.copy(alpha = 0.88f),
                            Color.Transparent
                        )
                    ),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(42.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            fadeBgColor.copy(alpha = 0.88f)
                        )
                    ),
                    shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                )
        )
    }
}

/**
 * Shared 3-segment stepper used identically in both BlockCreationScreen and GoalEditorScreen.
 * - Active bar glows softly with [accentColor].copy(alpha = 0.35f)
 * - Completed bars stay calm solid matte [accentColor].copy(alpha = 0.72f)
 * - Only the active step label is displayed directly beneath its bar with AnimatedVisibility
 */
@Composable
fun UnifiedWizardStepper(
    currentStage: Int,
    labels: List<String>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    canAdvancePastStageZero: Boolean = true,
    onSelectStage: ((Int) -> Unit)? = null
) {
    val activeBarFill = accentColor
    val completedBarFill = accentColor.copy(alpha = 0.72f)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        labels.forEachIndexed { idx, label ->
            val isActive = idx == currentStage
            val isCompleted = idx < currentStage
            val canTap = onSelectStage != null && (idx == 0 || canAdvancePastStageZero)
            val fillTarget = if (idx <= currentStage) 1f else 0f
            val fillProgress by animateFloatAsState(
                targetValue = fillTarget,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "unified_stepper_fill_$idx"
            )
            val glowAlpha by animateFloatAsState(
                targetValue = if (isActive) 1f else 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "unified_stepper_glow_$idx"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (canTap) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (idx != currentStage) onSelectStage?.invoke(idx)
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .drawBehind {
                            if (glowAlpha > 0.01f) {
                                val padY = 4.dp.toPx()
                                val padX = 2.dp.toPx()
                                drawRoundRect(
                                    color = accentColor.copy(alpha = 0.22f * glowAlpha),
                                    topLeft = Offset(-padX, -padY),
                                    size = Size(size.width + padX * 2f, size.height + padY * 2f),
                                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                )
                                drawRoundRect(
                                    color = accentColor.copy(alpha = 0.35f * glowAlpha),
                                    topLeft = Offset(0f, -1.5.dp.toPx()),
                                    size = Size(size.width, size.height + 3.dp.toPx()),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )
                            }
                        }
                        .background(AppTheme.recessedTrackColor, CircleShape)
                ) {
                    if (fillProgress > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillProgress)
                                .fillMaxHeight()
                                .background(
                                    color = if (isCompleted) completedBarFill else activeBarFill,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 20.dp)
                        .padding(top = 6.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isActive,
                        enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { -it / 2 },
                        exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 2 }
                    ) {
                        Text(
                            text = label,
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Unified 52.dp recessed matte-glass name input pill with left-aligned text and inline
 * right-aligned character counter (`length/40`) inside the pill.
 */
@Composable
fun UnifiedNameInputPill(
    label: String,
    value: String,
    placeholder: String,
    accentColor: Color,
    testTag: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxLength: Int = 40
) {
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) accentColor.copy(alpha = 0.85f) else AppTheme.cardBorder,
        animationSpec = tween(160),
        label = "unified_name_border"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(AppTheme.recessedTrackColor.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                .border(if (isFocused) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = AppTheme.secondaryText.copy(alpha = 0.65f),
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = { if (it.length <= maxLength) onValueChange(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(accentColor),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag(testTag)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${value.length}/$maxLength",
                    color = AppTheme.secondaryText.copy(alpha = 0.75f),
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

/**
 * Unified rounded-square matte tile (`RoundedCornerShape(14.dp)`) for Stage 1 icon/logo grids.
 * Strictly glow-only (`enableStretch = false`, zero finger-following stretch).
 */
@Composable
fun UnifiedIconTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val physics = rememberLiquidJellyPhysics()
    val tileShape = RoundedCornerShape(14.dp)

    val bg by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.16f) else AppTheme.surfaceColor,
        animationSpec = tween(160),
        label = "unified_tile_bg_$label"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.78f) else AppTheme.cardBorder,
        animationSpec = tween(160),
        label = "unified_tile_border_$label"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) accentColor else AppTheme.secondaryBodyText,
        animationSpec = tween(160),
        label = "unified_tile_tint_$label"
    )

    Column(
        modifier = modifier
            .heightIn(min = 66.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .liquidPressBloom(
                interactionSource = interaction,
                shape = tileShape,
                expandAmount = 0f,
                enableStretch = false,
                consumeDragInsideDetach = false,
                primaryGlowColor = accentColor,
                glowRange = 18.dp,
                shadowCornerRadius = 14.dp,
                externalPhysics = physics
            )
            .background(bg, tileShape)
            .border(if (selected) 1.5.dp else 1.dp, border, tileShape)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                TactileHaptics.lightTick(view)
                onClick()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier
                .size(21.dp)
                .liquidPressContentTint(
                    interactionSource = interaction,
                    activeColor = accentColor,
                    physics = physics
                )
        )
        Text(
            text = label,
            color = if (selected) AppTheme.primaryText else AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Balanced 2-row x 7-column color swatch grid showing all 14 curated matte-friendly colors
 * at a glance inside a clean matte-glass container. Strictly glow-only (`enableStretch = false`).
 */
@Composable
fun UnifiedColorSwatchGrid(
    selectedColorHex: Long?,
    onSelectColor: (Long) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "color_swatch_"
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val ringBaseColor = if (isLight) Color(0xFF111111) else Color.White
    val rows = remember { GoalCatalog.colorSwatches.chunked(7) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "SELECT COLOR",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        MatteGlassSurface(
            shape = RoundedCornerShape(20.dp),
            clipContent = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                rows.forEach { rowSwatches ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowSwatches.forEach { swatch ->
                            val isSelected = selectedColorHex == swatch.argb
                            val swatchInteraction = remember(swatch.argb) { MutableInteractionSource() }
                            val swatchPhysics = rememberLiquidJellyPhysics()
                            val ringColor by animateColorAsState(
                                targetValue = if (isSelected) ringBaseColor else Color.Transparent,
                                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                                label = "swatch_ring_${swatch.name}"
                            )
                            val swatchSize by animateFloatAsState(
                                targetValue = if (isSelected) 34f else 28f,
                                animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
                                label = "swatch_size_${swatch.name}"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .zIndex(if (swatchPhysics.isElevated) 2f else 0f)
                                    .clickable(
                                        interactionSource = swatchInteraction,
                                        indication = null
                                    ) {
                                        TactileHaptics.lightTick(view)
                                        onSelectColor(swatch.argb)
                                    }
                                    .testTag("${testTagPrefix}${swatch.name.lowercase().replace(' ', '_')}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(swatchSize.dp)
                                        .liquidPressBloom(
                                            interactionSource = swatchInteraction,
                                            shape = CircleShape,
                                            expandAmount = 0f,
                                            whiteAlpha = 0.16f,
                                            amberAlpha = 0.08f,
                                            primaryGlowColor = swatch.color,
                                            glowRange = 20.dp,
                                            restingShadowIntensity = if (isSelected) 0.24f else 0f,
                                            enableStretch = false,
                                            consumeDragInsideDetach = false,
                                            externalPhysics = swatchPhysics
                                        )
                                        .then(
                                            if (ringColor.alpha > 0.01f) {
                                                Modifier.border(2.dp, ringColor, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(if (isSelected) 2.5.dp else 0.dp)
                                        .background(swatch.color, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = swatch.name,
                                            tint = GoalCatalog.contrastingContentColor(swatch.color),
                                            modifier = Modifier.size(14.dp)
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
}

