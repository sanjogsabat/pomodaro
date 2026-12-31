package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.GoalEntity
import com.example.haptics.TactileHaptics
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.monochromeSwitchColors
import com.example.ui.theme.AppTheme

@Composable
fun GoalEditorScreen(
    goalToEdit: GoalEntity?,
    customCategories: List<String>,
    onAddCustomCategory: (String) -> Unit,
    onDismiss: () -> Unit,
    onSaveGoal: (GoalEntity) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isEditing = goalToEdit != null

    var stage by remember { mutableIntStateOf(0) } // 0 = Name/Icon/Color, 1 = Category, 2 = Reminder
    var name by remember { mutableStateOf(goalToEdit?.name ?: "") }
    var iconKey by remember { mutableStateOf(goalToEdit?.iconKey ?: "block") }
    var isEmoji by remember { mutableStateOf(goalToEdit?.isEmoji ?: false) }
    var colorHex by remember { mutableLongStateOf(goalToEdit?.colorHex ?: GoalCatalog.colorSwatches.first().argb) }
    var category by remember { mutableStateOf(goalToEdit?.category ?: "Fitness") }
    var reminderEnabled by remember { mutableStateOf(goalToEdit?.reminderEnabled ?: false) }

    val initialHour24 = goalToEdit?.reminderHour ?: 9
    var isAm by remember { mutableStateOf(initialHour24 < 12) }
    var hour12 by remember {
        val h = initialHour24 % 12
        mutableIntStateOf(if (h == 0) 12 else h)
    }
    var minute by remember { mutableIntStateOf(goalToEdit?.reminderMinute ?: 0) }

    var showIconSheet by remember { mutableStateOf(false) }
    var showCustomCategoryDialog by remember { mutableStateOf(false) }
    var localCustomCategories by remember(customCategories) { mutableStateOf(customCategories) }

    val selectedColor = remember(colorHex) { Color(colorHex) }

    val buildGoalAndSave = {
        val hour24 = when {
            isAm && hour12 == 12 -> 0
            isAm -> hour12
            !isAm && hour12 == 12 -> 12
            else -> hour12 + 12
        }
        val saved = GoalEntity(
            id = goalToEdit?.id ?: 0L,
            name = name.trim(),
            iconKey = iconKey,
            isEmoji = isEmoji,
            colorHex = colorHex,
            category = category.trim().ifEmpty { "Other" },
            reminderEnabled = reminderEnabled,
            reminderHour = hour24,
            reminderMinute = minute,
            createdAt = goalToEdit?.createdAt ?: System.currentTimeMillis()
        )
        onSaveGoal(saved)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        buildGoalAndSave()
    }

    BackHandler {
        TactileHaptics.lightTick(view)
        if (stage > 0) {
            stage--
        } else {
            onDismiss()
        }
    }

    val bgColor = AppTheme.background
    val isLight = AppTheme.isLight
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val configuration = LocalConfiguration.current

    // Ensure hosting Dialog window fills the full screen edge-to-edge without floating offsets
    SideEffect {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        dialogWindow?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            window.setBackgroundDrawable(ColorDrawable(bgColor.toArgb()))
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val attrs = window.attributes
                attrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = attrs
            }
            @Suppress("DEPRECATION")
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = isLight
            controller.isAppearanceLightNavigationBars = isLight
        }
    }

    // Read insets from both the Dialog window and the host Activity root window so
    // navigation bar padding never collapses to 0 inside Compose Dialogs.
    val activitySystemInsets = remember(context, configuration) {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) break
            ctx = ctx.baseContext
        }
        (ctx as? Activity)?.window?.decorView?.let { decor ->
            ViewCompat.getRootWindowInsets(decor)?.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
        }
    }

    val composeStatusInsets = WindowInsets.statusBars.asPaddingValues()
    val composeNavInsets = WindowInsets.navigationBars.asPaddingValues()
    val composeCutoutInsets = WindowInsets.displayCutout.asPaddingValues()
    val composeImeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    val safeTopDp = with(density) {
        maxOf(
            composeStatusInsets.calculateTopPadding(),
            composeCutoutInsets.calculateTopPadding(),
            (activitySystemInsets?.top ?: 0).toDp()
        )
    }
    val safeNavBottomDp = with(density) {
        maxOf(
            composeNavInsets.calculateBottomPadding(),
            composeCutoutInsets.calculateBottomPadding(),
            (activitySystemInsets?.bottom ?: 0).toDp()
        )
    }
    val safeStartDp = with(density) {
        maxOf(
            composeNavInsets.calculateStartPadding(layoutDirection),
            composeCutoutInsets.calculateStartPadding(layoutDirection),
            (activitySystemInsets?.left ?: 0).toDp()
        )
    }
    val safeEndDp = with(density) {
        maxOf(
            composeNavInsets.calculateEndPadding(layoutDirection),
            composeCutoutInsets.calculateEndPadding(layoutDirection),
            (activitySystemInsets?.right ?: 0).toDp()
        )
    }
    val effectiveBottomDp = maxOf(safeNavBottomDp, composeImeBottom)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(
                top = safeTopDp,
                bottom = effectiveBottomDp,
                start = safeStartDp,
                end = safeEndDp
            )
            .testTag("goal_editor_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
        ) {
            // Shared Top Bar: X (stage 0) or Back arrow (stages 1, 2) + Title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val navBtnInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        if (stage > 0) stage-- else onDismiss()
                    },
                    interactionSource = navBtnInteraction,
                    modifier = Modifier
                        .liquidPressBloom(
                            interactionSource = navBtnInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            consumeDragInsideDetach = true
                        )
                        .testTag("goal_editor_nav_button")
                ) {
                    Icon(
                        imageVector = if (stage == 0) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (stage == 0) "Close" else "Back",
                        tint = AppTheme.primaryText,
                        modifier = Modifier
                            .size(24.dp)
                            .liquidPressContentTint(interactionSource = navBtnInteraction)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Text(
                    text = if (isEditing) "Edit Goal" else "New Goal",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // 3-Segment Progress Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val unfilledTrack = if (AppTheme.isLight) {
                    Color.Black.copy(alpha = 0.12f)
                } else {
                    Color.White.copy(alpha = 0.16f)
                }
                for (i in 0 until 3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(if (i <= stage) selectedColor else unfilledTrack)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Animated Stage Content
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "goal_wizard_stage",
                modifier = Modifier.weight(1f)
            ) { currentStage ->
                when (currentStage) {
                    0 -> StageOneNameIconColor(
                        name = name,
                        onNameChange = { if (it.length <= 40) name = it },
                        iconKey = iconKey,
                        isEmoji = isEmoji,
                        selectedColor = selectedColor,
                        selectedColorHex = colorHex,
                        onSelectIcon = { key, emoji ->
                            iconKey = key
                            isEmoji = emoji
                        },
                        onSeeAllIcons = { showIconSheet = true },
                        onSelectColor = { colorHex = it }
                    )
                    1 -> StageTwoCategory(
                        selectedCategory = category,
                        selectedColor = selectedColor,
                        customCategories = localCustomCategories,
                        onSelectCategory = { category = it },
                        onOpenCustomDialog = { showCustomCategoryDialog = true }
                    )
                    else -> StageThreeReminder(
                        reminderEnabled = reminderEnabled,
                        hour12 = hour12,
                        minute = minute,
                        isAm = isAm,
                        selectedColor = selectedColor,
                        onToggleReminder = { reminderEnabled = it },
                        onHourChanged = { hour12 = it },
                        onMinuteChanged = { minute = it },
                        onAmPmChanged = { isAm = it }
                    )
                }
            }

            // Bottom full-width pill action button (54.dp, CircleShape)
            val isActionEnabled = if (stage == 0) name.isNotBlank() else true
            val buttonLabel = if (stage < 2) "Continue" else "Save Goal"
            val buttonBg = if (isActionEnabled) {
                selectedColor
            } else {
                if (AppTheme.isLight) Color.Black.copy(alpha = 0.12f)
                else Color.White.copy(alpha = 0.12f)
            }
            val buttonTextColor = if (isActionEnabled) {
                GoalCatalog.contrastingContentColor(selectedColor)
            } else {
                AppTheme.secondaryText
            }

            val primaryBtnInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)
                    .height(54.dp)
                    .liquidPressBloom(
                        interactionSource = primaryBtnInteraction,
                        shape = CircleShape,
                        expandAmount = 0.06f,
                        enabled = isActionEnabled,
                        consumeDragInsideDetach = true
                    )
                    .clip(CircleShape)
                    .background(buttonBg)
                    .clickable(
                        enabled = isActionEnabled,
                        interactionSource = primaryBtnInteraction,
                        indication = null
                    ) {
                        if (stage < 2) {
                            TactileHaptics.click(view)
                            stage++
                        } else {
                            TactileHaptics.confirm(view)
                            if (reminderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    buildGoalAndSave()
                                }
                            } else {
                                buildGoalAndSave()
                            }
                        }
                    }
                    .testTag("goal_editor_primary_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = buttonLabel,
                    color = buttonTextColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.liquidPressContentTint(
                        interactionSource = primaryBtnInteraction,
                        activeColor = if (AppTheme.isLight) AppTheme.accentAmberDeep else AppTheme.accentCoral,
                        enabled = isActionEnabled
                    )
                )
            }
        }
    }

    if (showIconSheet) {
        GoalIconPickerSheet(
            selectedIconKey = iconKey,
            selectedIsEmoji = isEmoji,
            selectedColor = selectedColor,
            onSelect = { key, emoji ->
                iconKey = key
                isEmoji = emoji
            },
            onDismiss = { showIconSheet = false }
        )
    }

    if (showCustomCategoryDialog) {
        CustomCategoryDialog(
            selectedColor = selectedColor,
            onDismiss = { showCustomCategoryDialog = false },
            onConfirm = { newCat ->
                if (GoalCatalog.builtInCategories.none { it.equals(newCat, ignoreCase = true) } &&
                    localCustomCategories.none { it.equals(newCat, ignoreCase = true) }
                ) {
                    localCustomCategories = localCustomCategories + newCat
                }
                onAddCustomCategory(newCat)
                category = newCat
                showCustomCategoryDialog = false
            }
        )
    }
}

@Composable
private fun StageOneNameIconColor(
    name: String,
    onNameChange: (String) -> Unit,
    iconKey: String,
    isEmoji: Boolean,
    selectedColor: Color,
    selectedColorHex: Long,
    onSelectIcon: (String, Boolean) -> Unit,
    onSeeAllIcons: () -> Unit,
    onSelectColor: (Long) -> Unit
) {
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Name Your Goal",
            color = AppTheme.primaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Live 84.dp glowing circular preview
        GoalBadgeIcon(
            iconKey = iconKey,
            isEmoji = isEmoji,
            goalColor = selectedColor,
            containerSize = 84.dp,
            iconSize = 38.dp
        )

        Spacer(modifier = Modifier.height(26.dp))

        // Centered underlined text input
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicTextField(
                value = name,
                onValueChange = onNameChange,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_name_input"),
                textStyle = TextStyle(
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(selectedColor),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Enter goal name",
                                color = AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Normal,
                                textAlign = TextAlign.Center
                            )
                        }
                        innerTextField()
                    }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                color = if (name.isNotBlank()) selectedColor.copy(alpha = 0.55f) else AppTheme.cardBorder,
                thickness = 1.dp
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Select Icon Card
        Text(
            text = "Select Icon",
            color = AppTheme.primaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(AppTheme.surfaceColor)
                .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            // Row 1: 6 monochrome vector icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GoalCatalog.quickVectorIcons.forEach { option ->
                    val isSelected = !isEmoji && iconKey == option.key
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) selectedColor.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) selectedColor else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                TactileHaptics.lightTick(view)
                                onSelectIcon(option.key, false)
                            }
                            .testTag("goal_icon_${option.key}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = option.vector,
                            contentDescription = option.label,
                            tint = if (isSelected) selectedColor else AppTheme.secondaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = AppTheme.cardBorder,
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
            )

            // Row 2: 6 common emojis
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GoalCatalog.quickEmojis.forEach { emoji ->
                    val isSelected = isEmoji && iconKey == emoji
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) selectedColor.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) selectedColor else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                TactileHaptics.lightTick(view)
                                onSelectIcon(emoji, true)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = emoji, fontSize = 21.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Centered "See All" button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        TactileHaptics.lightTick(view)
                        onSeeAllIcons()
                    }
                    .testTag("goal_see_all_icons_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "See All",
                    color = selectedColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Select Color Card
        Text(
            text = "Select Color",
            color = AppTheme.primaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(AppTheme.surfaceColor)
                .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GoalCatalog.colorSwatches.forEach { swatch ->
                val isSelected = swatch.argb == selectedColorHex
                val ringColor = if (AppTheme.isLight) Color(0xFF111111) else Color.White
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            TactileHaptics.lightTick(view)
                            onSelectColor(swatch.argb)
                        }
                        .testTag("goal_color_${swatch.name.lowercase().replace(' ', '_')}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 36.dp else 30.dp)
                            .clip(CircleShape)
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.5.dp, ringColor, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(if (isSelected) 3.dp else 0.dp)
                            .clip(CircleShape)
                            .background(swatch.color)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StageTwoCategory(
    selectedCategory: String,
    selectedColor: Color,
    customCategories: List<String>,
    onSelectCategory: (String) -> Unit,
    onOpenCustomDialog: () -> Unit
) {
    val view = LocalView.current
    val allCategories = remember(customCategories) {
        (GoalCatalog.builtInCategories + customCategories)
            .distinctBy { it.lowercase() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = "Give it a category",
            color = AppTheme.primaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Group it with related goals so it's easy to find and filter.",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            allCategories.forEach { cat ->
                val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                val borderColor = if (isSelected) selectedColor else AppTheme.cardBorder
                val bgColor = if (isSelected) selectedColor.copy(alpha = 0.16f) else AppTheme.surfaceColor
                val contentColor = if (isSelected) {
                    if (AppTheme.isLight) AppTheme.primaryText else selectedColor
                } else {
                    AppTheme.primaryText
                }

                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(bgColor)
                        .border(1.dp, borderColor, CircleShape)
                        .clickable {
                            TactileHaptics.lightTick(view)
                            onSelectCategory(cat)
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("goal_category_chip_${cat.lowercase().replace(' ', '_')}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = GoalCatalog.categoryIcon(cat),
                        contentDescription = null,
                        tint = if (isSelected) contentColor else AppTheme.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = cat,
                        color = contentColor,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }

            // + Custom chip
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color.Transparent)
                    .border(1.dp, selectedColor.copy(alpha = 0.55f), CircleShape)
                    .clickable {
                        TactileHaptics.lightTick(view)
                        onOpenCustomDialog()
                    }
                    .padding(horizontal = 16.dp)
                    .testTag("goal_category_custom_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = if (AppTheme.isLight) AppTheme.primaryText else selectedColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Custom",
                    color = if (AppTheme.isLight) AppTheme.primaryText else selectedColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun StageThreeReminder(
    reminderEnabled: Boolean,
    hour12: Int,
    minute: Int,
    isAm: Boolean,
    selectedColor: Color,
    onToggleReminder: (Boolean) -> Unit,
    onHourChanged: (Int) -> Unit,
    onMinuteChanged: (Int) -> Unit,
    onAmPmChanged: (Boolean) -> Unit
) {
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Set a Daily Reminder",
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Ios26LiquidGlassSwitch(
                checked = reminderEnabled,
                onCheckedChange = {
                    TactileHaptics.lightTick(view)
                    onToggleReminder(it)
                },
                backdropColor = AppTheme.background,
                modifier = Modifier.testTag("goal_reminder_toggle")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "People who set reminders are 3× more likely to stick with their goals.",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 14.sp,
            fontStyle = FontStyle.Italic,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(42.dp))

        GoalWheelTimePickerCard(
            hour12 = hour12,
            minute = minute,
            isAm = isAm,
            enabled = reminderEnabled,
            accentColor = selectedColor,
            onHourChanged = onHourChanged,
            onMinuteChanged = onMinuteChanged,
            onAmPmChanged = onAmPmChanged
        )

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Reminders can be updated anytime from the goal settings.",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}
