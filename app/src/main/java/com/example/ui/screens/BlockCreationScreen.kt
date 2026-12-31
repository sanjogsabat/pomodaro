package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.haptics.TactileHaptics
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.model.Block
import com.example.model.Goal
import com.example.ui.theme.AppTheme
import com.example.util.InstalledApp
import com.example.util.InstalledAppsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.Calendar
import com.example.model.AppTimeGoal
import com.example.util.getExactUsageMap
import com.example.util.hasUsageStatsPermission
import com.example.util.hasOverlayPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings

data class DummyAppItem(
    val name: String,
    val packageName: String,
    val iconVector: ImageVector = Icons.Default.Apps
)

val DummyAppCatalog = listOf(
    DummyAppItem("Instagram", "com.instagram.android"),
    DummyAppItem("YouTube", "com.google.android.youtube"),
    DummyAppItem("WhatsApp", "com.whatsapp"),
    DummyAppItem("Chrome", "com.android.chrome"),
    DummyAppItem("TikTok", "com.zhiliaoapp.musically"),
    DummyAppItem("Twitter / X", "com.twitter.android"),
    DummyAppItem("Reddit", "com.reddit.frontpage"),
    DummyAppItem("Snapchat", "com.snapchat.android"),
    DummyAppItem("Netflix", "com.netflix.mediaclient")
)

/**
 * Full-screen Block Creation and Editing Screen featuring:
 * - Edit mode pre-population & trash delete button
 * - Compose Scaffold architecture with elevated Done button
 * - Single unified input-to-header transition
 * - Wired-up AppSelectionDialogs for single and multi app picking
 */
@Composable
fun BlockCreationScreen(
    blockToEdit: Block? = null,
    onDismiss: () -> Unit,
    onSaveBlock: (Block) -> Unit,
    onDeleteBlock: ((Block) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val installedApps = remember { InstalledAppsManager.getInstalledApps(context) }

    val isEditing = blockToEdit != null
    var blockName by remember(blockToEdit) { mutableStateOf(blockToEdit?.name ?: "") }
    var isNameConfirmed by remember(blockToEdit) { mutableStateOf(isEditing) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(blockToEdit, isNameConfirmed) {
        if (!isNameConfirmed && !isEditing) {
            delay(150)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {}
        }
    }

    // Expanded states for pills - ALWAYS start collapsed (false)
    var isAppTimeExpanded by remember(blockToEdit) { mutableStateOf(false) }
    var isFocusExpanded by remember(blockToEdit) { mutableStateOf(false) }
    var isStepsExpanded by remember(blockToEdit) { mutableStateOf(false) }
    var isAppsExpanded by remember(blockToEdit) { mutableStateOf(false) }

    fun collapseAllPills() {
        isAppTimeExpanded = false
        isFocusExpanded = false
        isStepsExpanded = false
        isAppsExpanded = false
    }

    BackHandler {
        TactileHaptics.lightTick(view)
        collapseAllPills()
        if (isNameConfirmed && !isEditing) {
            isNameConfirmed = false
        } else {
            onDismiss()
        }
    }

    // Goal extraction for editing
    val existingAppTime = remember(blockToEdit) { blockToEdit?.goals?.filterIsInstance<Goal.AppTime>()?.firstOrNull() }
    val existingFocus = remember(blockToEdit) { blockToEdit?.goals?.filterIsInstance<Goal.Focus>()?.firstOrNull() }
    val existingSteps = remember(blockToEdit) { blockToEdit?.goals?.filterIsInstance<Goal.Steps>()?.firstOrNull() }

    // Goal input states
    var appTimeMinutesInput by remember(blockToEdit) { mutableStateOf(existingAppTime?.targetMinutes?.toString() ?: "") }
    var selectedAppTimePackage by remember(blockToEdit) { mutableStateOf(existingAppTime?.packageName ?: "") }
    var focusMinutesInput by remember(blockToEdit) { mutableStateOf(existingFocus?.targetMinutes?.toString() ?: "") }
    var stepsTargetInput by remember(blockToEdit) { mutableStateOf(existingSteps?.targetSteps?.toString() ?: "") }

    // Restricted apps selection
    var selectedRestrictedApps by remember(blockToEdit) {
        mutableStateOf(
            blockToEdit?.restrictedApps ?: emptyList()
        )
    }

    // App Picker Dialog state
    var showAppPickerDialog by remember(blockToEdit) { mutableStateOf(false) }
    var isMultiSelectAppPicker by remember(blockToEdit) { mutableStateOf(false) }

    // ==========================================
    // SINGLE UNIFIED TRANSITION ENGINE
    // ==========================================
    val transition = updateTransition(targetState = isNameConfirmed, label = "HeaderTransition")

    val verticalBias by transition.animateFloat(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "verticalBias"
    ) { confirmed -> if (confirmed) -1f else 0f }

    val glassAlpha by transition.animateFloat(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "glassAlpha"
    ) { confirmed -> if (confirmed) 0f else 1f }

    val contentAlpha by transition.animateFloat(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "contentAlpha"
    ) { confirmed -> if (confirmed) 1f else 0f }

    val textScale by transition.animateFloat(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "textScale"
    ) { confirmed -> if (confirmed) 1.35f else 1f }

    val endPadding by transition.animateDp(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "endPadding"
    ) { confirmed -> if (confirmed) (if (isEditing) 118.dp else 72.dp) else 24.dp }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topPadding by transition.animateDp(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "topPadding"
    ) { confirmed -> if (confirmed) statusBarTop + 24.dp else 0.dp }

    val innerHorizontalPadding by transition.animateDp(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "innerHPad"
    ) { confirmed -> if (confirmed) 0.dp else 22.dp }

    val innerVerticalPadding by transition.animateDp(
        transitionSpec = { tween(480, easing = FastOutSlowInEasing) },
        label = "innerVPad"
    ) { confirmed -> if (confirmed) 0.dp else 18.dp }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .background(AppTheme.canvasColor),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
            if (isNameConfirmed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(
                            top = 12.dp,
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 64.dp
                        )
                ) {
                    val configuredGoals = remember(
                        appTimeMinutesInput,
                        selectedAppTimePackage,
                        focusMinutesInput,
                        stepsTargetInput,
                        existingAppTime,
                        existingFocus,
                        existingSteps
                    ) {
                        val list = mutableListOf<Goal>()
                        val appTimeMins = appTimeMinutesInput.toIntOrNull()
                        if (appTimeMins != null && appTimeMins > 0 && selectedAppTimePackage.isNotBlank()) {
                            list.add(
                                AppTimeGoal(
                                    packageName = selectedAppTimePackage,
                                    targetMinutes = appTimeMins,
                                    currentMinutes = existingAppTime?.currentMinutes ?: 0,
                                    baselineAppTimeMillis = existingAppTime?.baselineAppTimeMillis ?: 0L
                                )
                            )
                        }
                        val focusMins = focusMinutesInput.toIntOrNull()
                        if (focusMins != null && focusMins > 0) {
                            list.add(
                                Goal.Focus(
                                    targetMinutes = focusMins,
                                    currentMinutes = existingFocus?.currentMinutes ?: 0
                                )
                            )
                        }
                        val stepsTarget = stepsTargetInput.toIntOrNull()
                        if (stepsTarget != null && stepsTarget > 0) {
                            list.add(
                                Goal.Steps(
                                    targetSteps = stepsTarget,
                                    currentSteps = existingSteps?.currentSteps ?: 0
                                )
                            )
                        }
                        list
                    }

                    val canSave = blockName.isNotBlank() && configuredGoals.isNotEmpty() && selectedRestrictedApps.isNotEmpty()

                    val doneBlockInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            if (!canSave) return@Button
                            TactileHaptics.doubleTick(view)

                            val goalsList = mutableListOf<Goal>()
                            val appTimeMins = appTimeMinutesInput.toIntOrNull()
                            if (appTimeMins != null && appTimeMins > 0 && selectedAppTimePackage.isNotBlank()) {
                                val targetPkg = selectedAppTimePackage
                                val startOfDay = Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                }.timeInMillis

                                val startingUsage = try {
                                    val exactUsage = getExactUsageMap(context, startOfDay, System.currentTimeMillis())
                                    exactUsage[targetPkg] ?: 0L
                                } catch (_: Exception) {
                                    0L
                                }

                                val baselineToUse = existingAppTime?.baselineAppTimeMillis ?: startingUsage
                                val currentMins = existingAppTime?.currentMinutes ?: 0
                                goalsList.add(
                                    AppTimeGoal(
                                        packageName = targetPkg,
                                        targetMinutes = appTimeMins,
                                        currentMinutes = currentMins.coerceAtMost(appTimeMins),
                                        baselineAppTimeMillis = baselineToUse
                                    )
                                )
                            }
                            val focusMins = focusMinutesInput.toIntOrNull()
                            if (focusMins != null && focusMins > 0) {
                                val currentMins = existingFocus?.currentMinutes ?: 0
                                goalsList.add(
                                    Goal.Focus(
                                        targetMinutes = focusMins,
                                        currentMinutes = currentMins.coerceAtMost(focusMins)
                                    )
                                )
                            }
                            val stepsTarget = stepsTargetInput.toIntOrNull()
                            if (stepsTarget != null && stepsTarget > 0) {
                                val currentSteps = existingSteps?.currentSteps ?: 0
                                goalsList.add(
                                    Goal.Steps(
                                        targetSteps = stepsTarget,
                                        currentSteps = currentSteps.coerceAtMost(stepsTarget)
                                    )
                                )
                            }

                            val resultBlock = blockToEdit?.copy(
                                name = blockName.trim(),
                                goals = goalsList,
                                restrictedApps = selectedRestrictedApps
                            ) ?: Block(
                                name = blockName.trim(),
                                goals = goalsList,
                                restrictedApps = selectedRestrictedApps
                            )
                            collapseAllPills()
                            if (resultBlock.isActive) {
                                if (!hasOverlayPermission(context)) {
                                    openOverlayPermissionSettings(context)
                                } else if (!hasUsageStatsPermission(context)) {
                                    openUsageAccessSettings(context)
                                }
                            }
                            onSaveBlock(resultBlock)
                        },
                        enabled = canSave,
                        interactionSource = doneBlockInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .liquidPressBloom(
                                interactionSource = doneBlockInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                enabled = canSave,
                                consumeDragInsideDetach = true
                            )
                            .graphicsLayer { alpha = if (canSave) 1f else 0.35f }
                            .testTag("block_done_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppTheme.primaryActionBg,
                            contentColor = AppTheme.primaryActionContent,
                            disabledContainerColor = AppTheme.iconBadgeBg,
                            disabledContentColor = AppTheme.secondaryText
                        )
                    ) {
                        Text(
                            text = "Done",
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = doneBlockInteraction,
                                activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral,
                                enabled = canSave
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("block_creation_screen")
        ) {
            // ==========================================
            // 1. REVEALED PAGE (SCROLLABLE PILLS)
            // ==========================================
            if (contentAlpha > 0f) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = contentAlpha }
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                ) {
                    // Top Header Spacer: leaves room for the settled top-left header and clears the fade mask
                    Spacer(modifier = Modifier.height(90.dp))

                    // SECTION 1: "The Task"
                    Text(
                        text = "The Task",
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 18.sp,
                        letterSpacing = (-0.2).sp,
                        modifier = Modifier.testTag("the_task_section_header")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Pill 1: App time
                    ExpandablePill(
                        title = "App time",
                        icon = Icons.Default.HourglassEmpty,
                        isExpanded = isAppTimeExpanded,
                        onToggleExpand = {
                            TactileHaptics.lightTick(view)
                            isAppTimeExpanded = !isAppTimeExpanded
                        },
                        tag = "pill_app_time"
                    ) {
                        val hasSelectedApp = selectedAppTimePackage.isNotBlank()
                        val selectedAppName = remember(selectedAppTimePackage, installedApps) {
                            if (hasSelectedApp) {
                                InstalledAppsManager.getAppName(context, selectedAppTimePackage)
                            } else {
                                "Select app"
                            }
                        }
                        val selectedAppIcon = remember(selectedAppTimePackage, installedApps) {
                            if (hasSelectedApp) {
                                InstalledAppsManager.getAppIcon(context, selectedAppTimePackage)
                            } else {
                                null
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    TactileHaptics.lightTick(view)
                                    isMultiSelectAppPicker = false
                                    showAppPickerDialog = true
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = selectedAppName,
                                    color = AppTheme.primaryText,
                                    fontFamily = AppTheme.fontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (hasSelectedApp) "Tap to change app" else "Tap to select app",
                                    color = AppTheme.secondaryText,
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 12.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AppTheme.iconBadgeBg)
                                    .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectedAppIcon != null) {
                                    Image(
                                        bitmap = selectedAppIcon,
                                        contentDescription = selectedAppName,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = "App icon",
                                        tint = AppTheme.primaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        UnderlineNumberTextField(
                            value = appTimeMinutesInput,
                            onValueChange = { appTimeMinutesInput = it },
                            placeholder = "Minute quota (e.g. 30)",
                            tag = "app_time_input"
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Pill 2: Focus
                    ExpandablePill(
                        title = "Focus",
                        icon = Icons.Default.Schedule,
                        isExpanded = isFocusExpanded,
                        onToggleExpand = {
                            TactileHaptics.lightTick(view)
                            isFocusExpanded = !isFocusExpanded
                        },
                        tag = "pill_focus"
                    ) {
                        UnderlineNumberTextField(
                            value = focusMinutesInput,
                            onValueChange = { focusMinutesInput = it },
                            placeholder = "Pomodoro target minutes (e.g. 25)",
                            tag = "focus_target_input"
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Pill 3: Steps
                    ExpandablePill(
                        title = "Steps",
                        icon = Icons.Default.DirectionsWalk,
                        isExpanded = isStepsExpanded,
                        onToggleExpand = {
                            TactileHaptics.lightTick(view)
                            isStepsExpanded = !isStepsExpanded
                        },
                        tag = "pill_steps"
                    ) {
                        UnderlineNumberTextField(
                            value = stepsTargetInput,
                            onValueChange = { stepsTargetInput = it },
                            placeholder = "Step target (e.g. 5000)",
                            tag = "steps_target_input"
                        )
                    }

                    // 32dp top spacing above "The Block"
                    Spacer(modifier = Modifier.height(32.dp))

                    // SECTION 2: "The Block"
                    Text(
                        text = "The Block",
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 18.sp,
                        letterSpacing = (-0.2).sp,
                        modifier = Modifier.testTag("the_block_section_header")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Pill 4: The Apps
                    ExpandablePill(
                        title = "The Apps",
                        icon = Icons.Default.Apps,
                        isExpanded = isAppsExpanded,
                        onToggleExpand = {
                            TactileHaptics.lightTick(view)
                            isAppsExpanded = !isAppsExpanded
                        },
                        tag = "pill_the_apps"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    TactileHaptics.lightTick(view)
                                    isMultiSelectAppPicker = true
                                    showAppPickerDialog = true
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val names = remember(selectedRestrictedApps, installedApps) {
                                selectedRestrictedApps.map { pkg -> InstalledAppsManager.getAppName(context, pkg) }
                            }
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (selectedRestrictedApps.isEmpty()) "Tap to select apps" else names.joinToString(", "),
                                    color = if (selectedRestrictedApps.isEmpty()) AppTheme.secondaryText else AppTheme.primaryText,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = if (selectedRestrictedApps.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selectedRestrictedApps.isNotEmpty()) {
                                    Text(
                                        text = "${selectedRestrictedApps.size} restricted • Tap to edit",
                                        color = AppTheme.secondaryText,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val displayApps = selectedRestrictedApps.take(3)
                                displayApps.forEach { pkg ->
                                    val icon = remember(pkg, installedApps) {
                                        InstalledAppsManager.getAppIcon(context, pkg)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (AppTheme.isLight) Color(0xFFE5E5EA) else Color.White.copy(alpha = 0.08f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (icon != null) {
                                            Image(
                                                bitmap = icon,
                                                contentDescription = "App",
                                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp))
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Apps,
                                                contentDescription = "App",
                                                tint = AppTheme.primaryText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                if (selectedRestrictedApps.size > 3) {
                                    Text(
                                        text = "+${selectedRestrictedApps.size - 3}",
                                        color = AppTheme.secondaryText,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // ==========================================
            // 2. LAYER 2: MIDDLE MASKING LAYER (SMOOTH FADE TO BLACK)
            // ==========================================
            if (isNameConfirmed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .background(AppTheme.canvasColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(AppTheme.canvasColor, Color.Transparent)
                                )
                            )
                    )
                }
            }

            // ==========================================
            // 3. LAYER 3: UNIFIED ANIMATED HEADER TEXT & 'X' CLOSE BUTTON
            // ==========================================
            Box(
                modifier = Modifier
                    .align(BiasAlignment(horizontalBias = -1f, verticalBias = verticalBias))
                    .padding(start = 24.dp, end = endPadding, top = topPadding)
                    .fillMaxWidth()
                    .then(
                        if (glassAlpha > 0.01f) {
                            Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(AppTheme.surfaceColor.copy(alpha = glassAlpha))
                                .border(1.dp, AppTheme.cardBorder.copy(alpha = glassAlpha), RoundedCornerShape(24.dp))
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = innerHorizontalPadding, vertical = innerVerticalPadding)
                    .clickable(
                        enabled = isNameConfirmed,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        TactileHaptics.lightTick(view)
                        isNameConfirmed = false
                    }
            ) {
                if (isNameConfirmed) {
                    Text(
                        text = blockName,
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 20.sp,
                        lineHeight = 40.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth(1f / 1.35f)
                            .padding(vertical = 4.dp)
                            .graphicsLayer {
                                scaleX = textScale
                                scaleY = textScale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .testTag("block_name_text_field")
                    )
                } else {
                    BasicTextField(
                        value = blockName,
                        onValueChange = { if (!isNameConfirmed) blockName = it },
                        enabled = !isNameConfirmed,
                        textStyle = TextStyle(
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(if (!isNameConfirmed) AppTheme.primaryText else Color.Transparent),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (blockName.isNotBlank()) {
                                    TactileHaptics.lightTick(view)
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    isNameConfirmed = true
                                }
                            }
                        ),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (blockName.isEmpty()) {
                                    Text(
                                        text = "Name your block...",
                                        color = AppTheme.secondaryText.copy(alpha = (1f - contentAlpha).coerceIn(0f, 1f)),
                                        fontFamily = AppTheme.fontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 20.sp
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("block_name_text_field")
                    )
                }
            }

            // ==========================================
            // 3. TOP-RIGHT ACTIONS (DELETE + CLOSE BUTTONS)
            // ==========================================
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = statusBarTop + 24.dp, end = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Delete button (visible when editing an existing block)
                if (isEditing) {
                    val deleteBlockInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidPressBloom(
                                interactionSource = deleteBlockInteraction,
                                shape = CircleShape,
                                expandAmount = 0.08f,
                                consumeDragInsideDetach = true
                            )
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = deleteBlockInteraction,
                                indication = null
                            ) {
                                TactileHaptics.lightTick(view)
                                collapseAllPills()
                                onDeleteBlock?.invoke(blockToEdit!!)
                            }
                            .testTag("block_delete_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(AppTheme.surfaceColor)
                                .border(1.dp, AppTheme.cardBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete Block",
                                tint = AppTheme.secondaryText,
                                modifier = Modifier
                                    .size(18.dp)
                                    .liquidPressContentTint(interactionSource = deleteBlockInteraction)
                            )
                        }
                    }
                }

                // Close X button
                val closeBlockInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidPressBloom(
                            interactionSource = closeBlockInteraction,
                            shape = CircleShape,
                            expandAmount = 0.08f,
                            consumeDragInsideDetach = true
                        )
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = closeBlockInteraction,
                            indication = null
                        ) {
                            TactileHaptics.lightTick(view)
                            collapseAllPills()
                            onDismiss()
                        }
                        .testTag("block_creation_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(AppTheme.surfaceColor)
                            .border(1.dp, AppTheme.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = AppTheme.secondaryText,
                            modifier = Modifier
                                .size(18.dp)
                                .liquidPressContentTint(interactionSource = closeBlockInteraction)
                        )
                    }
                }
            }
        }
    }

    // App Picker Dialog
    if (showAppPickerDialog) {
        AppSelectionDialog(
            isMultiSelect = isMultiSelectAppPicker,
            initialSelected = if (isMultiSelectAppPicker) {
                selectedRestrictedApps
            } else {
                if (selectedAppTimePackage.isNotBlank()) listOf(selectedAppTimePackage) else emptyList()
            },
            onConfirm = { selected ->
                if (isMultiSelectAppPicker) {
                    selectedRestrictedApps = selected
                } else {
                    selected.firstOrNull()?.let { selectedAppTimePackage = it }
                }
                showAppPickerDialog = false
            },
            onDismiss = { showAppPickerDialog = false }
        )
    }
}

/**
 * Frosted glass app picker dialog supporting real installed apps, search filtering,
 * miniature icons, and single/multi-app selection.
 */
@Composable
fun AppSelectionDialog(
    isMultiSelect: Boolean,
    initialSelected: List<String>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var selectedPackages by remember {
        mutableStateOf(
            initialSelected.filter { it != "android" && it != "com.android.systemui" }.toSet()
        )
    }
    val installedApps = remember { InstalledAppsManager.getInstalledApps(context) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(searchQuery, installedApps) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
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
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* prevent click-through */ }
                    )
                    .padding(24.dp)
                    .testTag("app_selection_dialog")
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isMultiSelect) "Select Restricted Apps" else "Select Target App",
                        color = AppTheme.primaryText,
                        fontSize = 18.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                TactileHaptics.lightTick(view)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(AppTheme.iconBadgeBg)
                                .border(1.dp, AppTheme.cardBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = AppTheme.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Search Filter Input
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (AppTheme.isLight) Color(0xFFE5E5EA) else Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search installed apps...",
                            color = AppTheme.secondaryText,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.SansSerif
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        textStyle = TextStyle(
                            color = AppTheme.primaryText,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.SansSerif
                        ),
                        cursorBrush = SolidColor(AppTheme.primaryText),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("app_search_input")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Real Apps list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val isSelected = selectedPackages.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) (if (AppTheme.isLight) Color(0xFFE5E5EA) else Color.White.copy(alpha = 0.08f)) else Color.Transparent)
                                .clickable {
                                    TactileHaptics.lightTick(view)
                                    if (isMultiSelect) {
                                        selectedPackages = if (isSelected) {
                                            selectedPackages - app.packageName
                                        } else {
                                            selectedPackages + app.packageName
                                        }
                                    } else {
                                        onConfirm(listOf(app.packageName))
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (AppTheme.isLight) Color(0xFFD1D1D6) else Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (app.iconBitmap != null) {
                                        Image(
                                            bitmap = app.iconBitmap,
                                            contentDescription = app.name,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Apps,
                                            contentDescription = app.name,
                                            tint = AppTheme.primaryText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = app.name,
                                    color = AppTheme.primaryText,
                                    fontSize = 15.sp,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isMultiSelect) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        TactileHaptics.lightTick(view)
                                        selectedPackages = if (checked) {
                                            selectedPackages + app.packageName
                                        } else {
                                            selectedPackages - app.packageName
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = AppTheme.primaryActionBg,
                                        checkmarkColor = AppTheme.primaryActionContent,
                                        uncheckedColor = AppTheme.secondaryText
                                    )
                                )
                            }
                        }
                    }
                }

                if (isMultiSelect) {
                    Spacer(modifier = Modifier.height(18.dp))
                    val appPickerDoneInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            TactileHaptics.doubleTick(view)
                            onConfirm(selectedPackages.toList())
                        },
                        interactionSource = appPickerDoneInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .liquidPressBloom(
                                interactionSource = appPickerDoneInteraction,
                                shape = CircleShape,
                                expandAmount = 0.06f,
                                consumeDragInsideDetach = true
                            )
                            .testTag("app_picker_done_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppTheme.primaryActionBg,
                            contentColor = AppTheme.primaryActionContent
                        )
                    ) {
                        Text(
                            text = "Done (${selectedPackages.size})",
                            fontSize = 15.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = appPickerDoneInteraction,
                                activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Matte-glass expandable pill with a specular gradient border and smooth drop-down content.
 */
@Composable
private fun ExpandablePill(
    title: String,
    icon: ImageVector? = null,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val rotationAngle by animateFloatAsState(
        targetValue = if (isExpanded) 45f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pill_rotate_icon"
    )

    val pillShape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(pillShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, pillShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleExpand
            )
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .testTag(tag)
    ) {
        // Pill Header Row: Icon + Title on the left, circular '+' on far right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AppTheme.primaryText.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Inner '+' circular monochrome button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(AppTheme.iconBadgeBg)
                    .border(1.dp, AppTheme.cardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = AppTheme.primaryText,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(rotationAngle)
                )
            }
        }

        // Expanded content using AnimatedVisibility for smooth downward expansion
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
            ) {
                content()
            }
        }
    }
}

/**
 * Clean underline numeric textfield with placeholder, clear focus on done, and no ghost cursor.
 */
@Composable
private fun UnderlineNumberTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tag: String
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.sp
                )
            }

            BasicTextField(
                value = value,
                onValueChange = { input ->
                    if (input.all { it.isDigit() }) {
                        onValueChange(input)
                    }
                },
                textStyle = TextStyle(
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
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

        // Underline stroke
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(AppTheme.dividerColor)
        )
    }
}
