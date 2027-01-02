package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.data.GoalEntity
import com.example.haptics.TactileHaptics
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.SignatureGlowRange
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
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

    val rawSelectedColor = remember(colorHex) { Color(colorHex) }
    val selectedColor by animateColorAsState(
        targetValue = rawSelectedColor,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "goal_editor_selected_color"
    )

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
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Ensure hosting Dialog window fills the full screen edge-to-edge once per view
    // so recompositions during typing or animations never disrupt IME transitions.
    LaunchedEffect(view) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
        dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        dialogWindow.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialogWindow.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        dialogWindow.setDimAmount(0f)
        dialogWindow.setWindowAnimations(0)
        @Suppress("DEPRECATION")
        dialogWindow.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        dialogWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dialogWindow.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = dialogWindow.attributes
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            dialogWindow.attributes = attrs
        }
        @Suppress("DEPRECATION")
        dialogWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        ViewCompat.requestApplyInsets(view)
    }

    SideEffect {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        dialogWindow?.let { window ->
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = isLight
            controller.isAppearanceLightNavigationBars = isLight
        }
    }

    // Fallback insets from the host Activity root window in case a Compose Dialog
    // reports 0dp system bar insets (zero double-padding when Compose reports them).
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

    val composeStatusTop = WindowInsets.statusBars.union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val composeNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val composeCutoutBottom = WindowInsets.displayCutout.asPaddingValues().calculateBottomPadding()
    val composeImeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val composeHorizontalInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val composeStartPad = composeHorizontalInsets.asPaddingValues().calculateStartPadding(layoutDirection)
    val composeEndPad = composeHorizontalInsets.asPaddingValues().calculateEndPadding(layoutDirection)

    val activityTopDp = with(density) { (activitySystemInsets?.top ?: 0).toDp() }
    val activityBottomDp = with(density) { (activitySystemInsets?.bottom ?: 0).toDp() }
    val activityStartDp = with(density) { (activitySystemInsets?.left ?: 0).toDp() }
    val activityEndDp = with(density) { (activitySystemInsets?.right ?: 0).toDp() }

    val extraTopDp = (activityTopDp - composeStatusTop).coerceAtLeast(0.dp)
    val extraStartDp = (activityStartDp - composeStartPad).coerceAtLeast(0.dp)
    val extraEndDp = (activityEndDp - composeEndPad).coerceAtLeast(0.dp)
    val composeBottomApplied = maxOf(composeNavBottom, composeCutoutBottom, composeImeBottom)
    val extraBottomDp = (activityBottomDp - composeBottomApplied).coerceAtLeast(0.dp)
    val footerDividerColor = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .windowInsetsPadding(composeHorizontalInsets)
            .padding(start = extraStartDp, end = extraEndDp)
            .testTag("goal_editor_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLandscape) 860.dp else 560.dp)
        ) {
            // ZONE 1: Pinned Top Bar (statusBarsPadding + cutout/Dialog fallback)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgColor)
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                    .padding(top = extraTopDp)
            ) {
            // Shared Top Bar: Stage 0 uses local glow-only close button; Stages 1-2 use MatteGlassIconButton
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stage == 0) {
                    val closeInteraction = remember { MutableInteractionSource() }
                    val closePhysics = rememberLiquidJellyPhysics()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .zIndex(if (closePhysics.isElevated) 2f else 0f)
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = null
                            ) {
                                TactileHaptics.lightTick(view)
                                onDismiss()
                            }
                            .testTag("goal_editor_nav_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .liquidPressBloom(
                                    interactionSource = closeInteraction,
                                    shape = CircleShape,
                                    expandAmount = 0f,
                                    whiteAlpha = 0.16f,
                                    amberAlpha = 0.08f,
                                    glowRange = 20.dp,
                                    enableStretch = false,
                                    consumeDragInsideDetach = false,
                                    externalPhysics = closePhysics
                                )
                                .background(AppTheme.topBarButtonBg, CircleShape)
                                .border(1.dp, AppTheme.topBarButtonBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = AppTheme.primaryText,
                                modifier = Modifier
                                    .size(20.dp)
                                    .liquidPressContentTint(
                                        interactionSource = closeInteraction,
                                        physics = closePhysics
                                    )
                            )
                        }
                    }
                } else {
                    MatteGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = { stage-- },
                        size = 38.dp,
                        iconSize = 20.dp,
                        consumeDragInsideDetach = true,
                        testTag = "goal_editor_nav_button"
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = if (isEditing) "Edit Goal" else "New Goal",
                    color = AppTheme.accentAmberDeep,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.weight(1f)
                )

                if (stage > 0) {
                    MatteGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Dismiss goal editor",
                        onClick = onDismiss,
                        size = 38.dp,
                        iconSize = 20.dp,
                        consumeDragInsideDetach = true,
                        testTag = "goal_editor_dismiss_button"
                    )
                }
            }

            HorizontalDivider(
                color = AppTheme.hairlineDividerColor,
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))

            // Unified 3-Segment Progress Bars + Fixed Top-Left Sequential Header
            WizardProgressAndHeader(
                currentStage = stage,
                headers = remember {
                    listOf(
                        WizardStageHeader("Name & Icon", "Title, icon & theme color"),
                        WizardStageHeader("Category", "Group with similar goals"),
                        WizardStageHeader("Reminder", "Daily check-in alert")
                    )
                },
                accentColor = selectedColor,
                canAdvancePastStageZero = name.isNotBlank(),
                onSelectStage = { target ->
                    TactileHaptics.lightTick(view)
                    stage = target
                },
                modifier = Modifier.fillMaxWidth()
            )
            }

            // ZONE 2: Flexible Middle Content Area (clipped so scroll content stays strictly between header & footer)
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    val contentTransform = if (targetState > initialState) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                    contentTransform using SizeTransform(clip = false)
                },
                label = "goal_wizard_stage",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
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
                        onSelectColor = { colorHex = it },
                        isLandscape = isLandscape
                    )
                    1 -> StageTwoCategory(
                        goalName = name,
                        iconKey = iconKey,
                        isEmoji = isEmoji,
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
                        onAmPmChanged = { isAm = it },
                        isLandscape = isLandscape
                    )
                }
            }

            // Bottom full-width pill action button (54.dp, CircleShape)
            val isActionEnabled = if (stage == 0) name.isNotBlank() else true
            val buttonLabel = if (stage < 2) "Continue" else "Save Goal"
            val accentAmber = AppTheme.accentAmber
            val accentCoral = AppTheme.accentCoral
            val elevatedBg = AppTheme.elevatedSurfaceColor
            val startFill = if (stage < 2) {
                lerp(elevatedBg, selectedColor, 0.42f)
            } else {
                lerp(selectedColor, accentAmber, 0.55f)
            }
            val endFill = if (stage < 2) {
                lerp(elevatedBg, accentCoral, 0.48f)
            } else {
                accentCoral
            }
            val buttonBrush = if (isActionEnabled) {
                Brush.horizontalGradient(colors = listOf(startFill, endFill))
            } else {
                SolidColor(AppTheme.recessedTrackColor)
            }
            val buttonTextColor = if (isActionEnabled) {
                GoalCatalog.contrastingContentColor(lerp(startFill, endFill, 0.5f))
            } else {
                AppTheme.secondaryText
            }
            val isStretchEnabled = stage > 0

            // ZONE 3: Pinned Inset-Safe Bottom CTA Bar (Always Visible)
            val primaryBtnInteraction = remember { MutableInteractionSource() }
            val primaryBtnPhysics = rememberLiquidJellyPhysics()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .background(bgColor)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = extraBottomDp)
            ) {
                HorizontalDivider(
                    color = footerDividerColor,
                    thickness = 1.dp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = 12.dp,
                            bottom = 16.dp
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .zIndex(if (primaryBtnPhysics.isElevated) 2f else 0f)
                            .liquidPressBloom(
                                interactionSource = primaryBtnInteraction,
                                shape = CircleShape,
                                expandAmount = if (isStretchEnabled) 0.055f else 0f,
                                whiteAlpha = if (isStretchEnabled) 0.24f else 0.16f,
                                amberAlpha = if (isStretchEnabled) 0.14f else 0.08f,
                                primaryGlowColor = selectedColor,
                                secondaryGlowColor = accentCoral,
                                glowRange = if (isStretchEnabled) SignatureGlowRange else 20.dp,
                                restingShadowIntensity = if (isActionEnabled) 0.28f else 0f,
                                enabled = isActionEnabled,
                                enableStretch = isStretchEnabled,
                                consumeDragInsideDetach = isStretchEnabled,
                                externalPhysics = primaryBtnPhysics
                            )
                            .background(buttonBrush, CircleShape)
                            .then(
                                if (!isActionEnabled) {
                                    Modifier.border(1.dp, AppTheme.cardBorder, CircleShape)
                                } else {
                                    Modifier.border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.30f),
                                                selectedColor.copy(alpha = 0.35f)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                                }
                            )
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
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = primaryBtnInteraction,
                                activeColor = if (isActionEnabled) buttonTextColor else AppTheme.secondaryText,
                                enabled = isActionEnabled,
                                physics = primaryBtnPhysics
                            )
                        )
                    }
                }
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
    onSelectColor: (Long) -> Unit,
    isLandscape: Boolean = false
) {
    // Match BlockCreationScreen Stage 1: 2x4 rounded-square matte tile grid (7 icons + See All)
    val quickGridIcons = remember {
        GoalCatalog.quickVectorIcons + listOf(
            GoalIconOption("sleep", "Sleep", GoalCatalog.vectorForKey("sleep"))
        )
    }

    val nameAndIconBlock: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            UnifiedNameInputPill(
                label = "NAME YOUR GOAL",
                value = name,
                placeholder = "e.g. Read 20 pages, Run 5K...",
                accentColor = selectedColor,
                testTag = "goal_name_input",
                onValueChange = onNameChange
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SELECT ICON",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        quickGridIcons.take(4).forEach { option ->
                            val isSelected = !isEmoji && iconKey == option.key
                            UnifiedIconTile(
                                label = option.label,
                                icon = option.vector,
                                selected = isSelected,
                                accentColor = selectedColor,
                                onClick = { onSelectIcon(option.key, false) },
                                modifier = Modifier.weight(1f),
                                testTag = "goal_icon_${option.key}"
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        quickGridIcons.drop(4).forEach { option ->
                            val isSelected = !isEmoji && iconKey == option.key
                            UnifiedIconTile(
                                label = option.label,
                                icon = option.vector,
                                selected = isSelected,
                                accentColor = selectedColor,
                                onClick = { onSelectIcon(option.key, false) },
                                modifier = Modifier.weight(1f),
                                testTag = "goal_icon_${option.key}"
                            )
                        }
                        UnifiedIconTile(
                            label = "See All",
                            icon = Icons.Outlined.GridView,
                            selected = false,
                            accentColor = selectedColor,
                            onClick = onSeeAllIcons,
                            modifier = Modifier.weight(1f),
                            testTag = "goal_see_all_icons_button"
                        )
                    }
                }
            }
        }
    }

    val colorBlock: @Composable () -> Unit = {
        UnifiedColorSwatchGrid(
            selectedColorHex = selectedColorHex,
            onSelectColor = onSelectColor,
            testTagPrefix = "goal_color_"
        )
    }

    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(0.52f)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                nameAndIconBlock()
                Spacer(modifier = Modifier.height(24.dp))
            }
            Column(
                modifier = Modifier
                    .weight(0.48f)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                colorBlock()
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            nameAndIconBlock()
            colorBlock()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StageTwoCategory(
    goalName: String,
    iconKey: String,
    isEmoji: Boolean,
    selectedCategory: String,
    selectedColor: Color,
    customCategories: List<String>,
    onSelectCategory: (String) -> Unit,
    onOpenCustomDialog: () -> Unit
) {
    val view = LocalView.current
    val accentAmber = AppTheme.accentAmber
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
        Spacer(modifier = Modifier.height(8.dp))

        // Compact live summary strip with squircle badge & current goal name
        MatteGlassSurface(
            shape = RoundedCornerShape(16.dp),
            clipContent = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GoalBadgeIcon(
                    iconKey = iconKey,
                    isEmoji = isEmoji,
                    goalColor = selectedColor,
                    containerSize = 30.dp,
                    iconSize = 15.dp,
                    shape = RoundedCornerShape(9.dp),
                    backgroundAlpha = 0.16f,
                    borderWidth = 1.dp,
                    borderColor = selectedColor.copy(alpha = 0.44f),
                    auraAlpha = 0.18f
                )
                Text(
                    text = goalName.trim().ifEmpty { "Untitled Goal" },
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "CHOOSE A CATEGORY",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )

        Text(
            text = "Group it with related goals so it's easy to find and filter.",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 19.sp,
            modifier = Modifier.padding(start = 4.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        MatteGlassSurface(
            shape = RoundedCornerShape(22.dp),
            clipContent = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                allCategories.forEach { cat ->
                    val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                    val chipInteraction = remember(cat) { MutableInteractionSource() }
                    val chipPhysics = rememberLiquidJellyPhysics()
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) selectedColor.copy(alpha = 0.16f) else AppTheme.recessedTrackColor.copy(alpha = 0.65f),
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        label = "cat_bg_$cat"
                    )
                    val borderBrush = if (isSelected) {
                        Brush.horizontalGradient(
                            colors = listOf(selectedColor, accentAmber)
                        )
                    } else {
                        SolidColor(AppTheme.cardBorder)
                    }
                    val contentColor by animateColorAsState(
                        targetValue = when {
                            isSelected && AppTheme.isLight -> AppTheme.primaryText
                            isSelected -> selectedColor
                            else -> AppTheme.primaryText
                        },
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        label = "cat_content_$cat"
                    )
                    val iconColor by animateColorAsState(
                        targetValue = if (isSelected) contentColor else AppTheme.secondaryText,
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        label = "cat_icon_$cat"
                    )

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .zIndex(if (chipPhysics.isElevated) 2f else 0f)
                            .liquidPressBloom(
                                interactionSource = chipInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                primaryGlowColor = selectedColor,
                                secondaryGlowColor = accentAmber,
                                enableStretch = true,
                                consumeDragInsideDetach = false,
                                externalPhysics = chipPhysics
                            )
                            .background(bgColor, CircleShape)
                            .border(1.dp, borderBrush, CircleShape)
                            .clickable(
                                interactionSource = chipInteraction,
                                indication = null
                            ) {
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
                            tint = iconColor,
                            modifier = Modifier
                                .size(16.dp)
                                .liquidPressContentTint(
                                    interactionSource = chipInteraction,
                                    activeColor = selectedColor,
                                    physics = chipPhysics
                                )
                        )
                        Text(
                            text = cat,
                            color = contentColor,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = chipInteraction,
                                activeColor = selectedColor,
                                physics = chipPhysics
                            )
                        )
                    }
                }

                // + Custom chip
                val customInteraction = remember { MutableInteractionSource() }
                val customPhysics = rememberLiquidJellyPhysics()
                val customTint = if (AppTheme.isLight) AppTheme.primaryText else lerp(selectedColor, accentAmber, 0.35f)

                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .zIndex(if (customPhysics.isElevated) 2f else 0f)
                        .liquidPressBloom(
                            interactionSource = customInteraction,
                            shape = CircleShape,
                            expandAmount = 0.06f,
                            primaryGlowColor = selectedColor,
                            secondaryGlowColor = accentAmber,
                            enableStretch = true,
                            consumeDragInsideDetach = false,
                            externalPhysics = customPhysics
                        )
                        .background(Color.Transparent, CircleShape)
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    selectedColor.copy(alpha = 0.55f),
                                    accentAmber.copy(alpha = 0.55f)
                                )
                            ),
                            shape = CircleShape
                        )
                        .clickable(
                            interactionSource = customInteraction,
                            indication = null
                        ) {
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
                        tint = customTint,
                        modifier = Modifier
                            .size(16.dp)
                            .liquidPressContentTint(
                                interactionSource = customInteraction,
                                activeColor = selectedColor,
                                physics = customPhysics
                            )
                    )
                    Text(
                        text = "Custom",
                        color = customTint,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.liquidPressContentTint(
                            interactionSource = customInteraction,
                            activeColor = selectedColor,
                            physics = customPhysics
                        )
                    )
                }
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
    onAmPmChanged: (Boolean) -> Unit,
    isLandscape: Boolean = false
) {
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(if (isLandscape) 2.dp else 8.dp))

        MatteGlassSurface(
            shape = RoundedCornerShape(24.dp),
            clipContent = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(0.42f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Set a Daily Reminder",
                                color = AppTheme.primaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Ios26LiquidGlassSwitch(
                                checked = reminderEnabled,
                                onCheckedChange = {
                                    TactileHaptics.lightTick(view)
                                    onToggleReminder(it)
                                },
                                backdropColor = AppTheme.surfaceColor,
                                modifier = Modifier.testTag("goal_reminder_toggle")
                            )
                        }
                        Text(
                            text = "People who set reminders are 3× more likely to stick with their goals.",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 13.5.sp,
                            fontStyle = FontStyle.Italic,
                            lineHeight = 19.sp
                        )
                        Text(
                            text = "Reminders can be updated anytime from the goal settings.",
                            color = AppTheme.secondaryText.copy(alpha = 0.8f),
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp
                        )
                    }

                    GoalWheelTimePickerCard(
                        hour12 = hour12,
                        minute = minute,
                        isAm = isAm,
                        enabled = reminderEnabled,
                        accentColor = selectedColor,
                        onHourChanged = onHourChanged,
                        onMinuteChanged = onMinuteChanged,
                        onAmPmChanged = onAmPmChanged,
                        modifier = Modifier.weight(0.58f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Set a Daily Reminder",
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Ios26LiquidGlassSwitch(
                            checked = reminderEnabled,
                            onCheckedChange = {
                                TactileHaptics.lightTick(view)
                                onToggleReminder(it)
                            },
                            backdropColor = AppTheme.surfaceColor,
                            modifier = Modifier.testTag("goal_reminder_toggle")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "People who set reminders are 3× more likely to stick with their goals.",
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(26.dp))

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

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Reminders can be updated anytime from the goal settings.",
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
