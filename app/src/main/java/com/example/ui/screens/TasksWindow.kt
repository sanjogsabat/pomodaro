package com.example.ui.screens

import android.app.Activity
import android.content.res.Configuration
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.GoalDateUtils
import com.example.data.GoalEntity
import com.example.data.GoalLogEntity
import com.example.haptics.TactileHaptics
import com.example.model.Block
import com.example.receiver.GoalReminderScheduler
import com.example.repository.BlockRepository
import com.example.repository.GoalRepository
import com.example.tasks.GoogleTasksManager
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings
import com.example.ui.components.LiquidSegmentedTabsSlider
import com.example.ui.components.SignatureGlowRange
import com.example.ui.components.drawSignatureDockShadow
import com.example.ui.components.drawSignatureOuterGlow
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CanvasPitchBlack
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SemanticRed
import com.example.viewmodel.PomodoroViewModel
import com.example.widget.WidgetContract
import com.example.widget.WidgetDeepLink
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException

data class TaskModel(
    val id: String,
    val title: String,
    val completed: Boolean
)

/**
 * Window 1: Tasks Window
 * Highly polished pitch-black architecture with "tasks" & "blocks" tabs,
 * checklist UI, completed section, matte-glass FAB, and pop-up modal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksWindow(
    modifier: Modifier = Modifier,
    viewModel: PomodoroViewModel? = null,
    selectedTab: String = "goals",
    onTabSelected: (String) -> Unit = {},
    pendingDeepLink: WidgetDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val tasksManager = remember { GoogleTasksManager(context.applicationContext) }

    val isSignedIn by tasksManager.isSignedIn.collectAsState()
    val userAvatarUrl by tasksManager.userAvatarUrl.collectAsState()
    val allTasks by tasksManager.tasks.collectAsState()
    val isRefreshing by tasksManager.isRefreshing.collectAsState()

    val activeTasks = remember(allTasks) { allTasks.filter { !it.completed } }
    val completedTasks = remember(allTasks) { allTasks.filter { it.completed } }
    val totalCompletedCount = completedTasks.size

    val density = LocalDensity.current

    // Google Sign-In activity result launcher
    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                if (account != null) {
                    tasksManager.onAccountSignedIn(account)
                    Toast.makeText(context, "Signed in as ${account.email}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("TasksWindow", "Google sign-in error", e)
                Toast.makeText(context, "Sign-in cancelled or failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Refresh tasks when window becomes active and user is signed in
    LaunchedEffect(isSignedIn) {
        if (isSignedIn) {
            tasksManager.fetchTasks()
        }
    }

    // Tab state: "goals", "blocks", or "limits" (driven by ViewModel & persisted)
    val activeTab = if (selectedTab == "tasks") "goals" else selectedTab
    val snackbarHostState = remember { SnackbarHostState() }

    // Goals Data Layer (Room + Reminder Scheduler)
    val goalRepository = remember { GoalRepository.getInstance(context) }
    val allGoals by goalRepository.allGoals.collectAsState(initial = emptyList())
    val goalLogsByGoalId by goalRepository.logsByGoalId.collectAsState(initial = emptyMap())
    val customGoalCategories by goalRepository.customCategories.collectAsState(initial = emptyList())

    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }

    val handleDeleteGoal: (GoalEntity) -> Unit = { goal ->
        coroutineScope.launch {
            GoalReminderScheduler.cancelReminder(context, goal.id)
            val logsSnapshot = goalRepository.deleteGoalWithSnapshot(goal)
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Goal deleted",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                TactileHaptics.lightTick(view)
                val restoredId = goalRepository.restoreGoal(goal, logsSnapshot)
                if (goal.reminderEnabled) {
                    GoalReminderScheduler.scheduleReminder(
                        context = context,
                        goal = goal.copy(id = restoredId)
                    )
                }
            }
        }
    }

    val handleToggleGoalStatus: (GoalEntity, String) -> Unit = { goal, status ->
        coroutineScope.launch {
            goalRepository.toggleGoalStatus(
                goalId = goal.id,
                epochDay = GoalDateUtils.todayEpochDay(),
                targetStatus = status
            )
        }
    }

    val handleDeleteTask: (TaskModel) -> Unit = { task ->
        val originalIndex = allTasks.indexOfFirst { it.id == task.id }.coerceAtLeast(0)
        TactileHaptics.heavyClick(view)
        tasksManager.deleteTask(task.id)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Task deleted",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                TactileHaptics.lightTick(view)
                tasksManager.restoreTask(task, originalIndex)
            }
        }
    }

    var showAppLimitSelector by remember { mutableStateOf(false) }
    val onAddLimitClick = { showAppLimitSelector = true }

    var isCompletedExpanded by rememberSaveable { mutableStateOf(false) }

    // Add / Edit Modal State
    var isModalOpen by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskModel?>(null) }
    var modalInputText by remember { mutableStateOf("") }

    var showBlockCreation by remember { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf<Block?>(null) }
    val blockRepository = remember { BlockRepository.getInstance(context) }
    val repoBlocks by blockRepository.blocks.collectAsState()
    val blocks = viewModel?.blocks ?: repoBlocks
    val heartState by blockRepository.heartState.collectAsState()

    // Multi-select state for Blocks
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedBlockIds by remember { mutableStateOf(setOf<String>()) }
    var interceptLockedBlock by remember { mutableStateOf<Block?>(null) }

    LaunchedEffect(pendingDeepLink?.id) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        when {
            link.editType == WidgetContract.TYPE_GOAL && !link.editId.isNullOrBlank() -> {
                val goalId = link.editId.toLongOrNull()
                if (goalId != null) {
                    val goal = allGoals.firstOrNull { it.id == goalId } ?: goalRepository.getGoalById(goalId)
                    if (goal != null) {
                        editingGoal = goal
                        showGoalEditor = true
                    }
                }
                onConsumeDeepLink()
            }
            link.editType == WidgetContract.TYPE_BLOCK && !link.editId.isNullOrBlank() -> {
                val block = blocks.firstOrNull { it.id == link.editId }
                    ?: blockRepository.blocks.value.firstOrNull { it.id == link.editId }
                if (block != null) {
                    editingBlock = block
                    showBlockCreation = true
                }
                onConsumeDeepLink()
            }
            link.unlockType == WidgetContract.TYPE_BLOCK && !link.unlockId.isNullOrBlank() -> {
                val block = blocks.firstOrNull { it.id == link.unlockId }
                    ?: blockRepository.blocks.value.firstOrNull { it.id == link.unlockId }
                if (block != null) {
                    interceptLockedBlock = block
                }
                onConsumeDeepLink()
            }
        }
    }

    BackHandler(enabled = isMultiSelectMode) {
        TactileHaptics.lightTick(view)
        isMultiSelectMode = false
        selectedBlockIds = emptySet()
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .testTag("tasks_window")
    ) {
        if (isLandscape) {
            // ==========================================
            // LANDSCAPE EXECUTION WINDOW LAYOUT
            // Single compact top bar + 2-column grids
            // ==========================================
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isMultiSelectMode && activeTab == "blocks") {
                                    Modifier
                                        .blur(16.dp)
                                        .graphicsLayer { alpha = 0.25f }
                                } else Modifier
                            )
                    ) {
                        // Single Compact Top Bar: Execution (left) | segmented pill (center) | avatar (right)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 6.dp)
                        ) {
                            Text(
                                text = "Execution",
                                color = AppTheme.accentAmberDeep,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .testTag("tasks_window_label")
                            )

                            ExecutionSegmentedTabs(
                                activeTab = activeTab,
                                onSelectTab = { newTab ->
                                    TactileHaptics.lightTick(view)
                                    if (activeTab != newTab) {
                                        onTabSelected(newTab)
                                        if (newTab != "blocks") {
                                            isMultiSelectMode = false
                                            selectedBlockIds = emptySet()
                                        }
                                    }
                                },
                                modifier = Modifier.align(Alignment.Center),
                                compact = true
                            )

                            // Circular Google Account profile picture (right)
                            val landscapeAvatarInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(40.dp)
                                    .liquidPressBloom(
                                        interactionSource = landscapeAvatarInteraction,
                                        shape = CircleShape,
                                        expandAmount = 0.10f,
                                        consumeDragInsideDetach = true
                                    )
                                    .clip(CircleShape)
                                    .background(AppTheme.surfaceColor)
                                    .border(1.dp, AppTheme.cardBorder, CircleShape)
                                    .clickable(
                                        interactionSource = landscapeAvatarInteraction,
                                        indication = null
                                    ) {
                                        if (!isSignedIn) {
                                            try {
                                                val client = tasksManager.getGoogleSignInClient(context)
                                                signInLauncher.launch(client.signInIntent)
                                            } catch (e: Exception) {
                                                Log.e("TasksWindow", "Error launching Google Sign-In", e)
                                                Toast.makeText(context, "Unable to launch Google Sign-In", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            tasksManager.fetchTasks()
                                            Toast.makeText(context, "Syncing tasks...", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .testTag("google_account_profile_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!userAvatarUrl.isNullOrEmpty()) {
                                    AsyncImage(
                                        model = userAvatarUrl,
                                        contentDescription = "Account profile",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Account profile",
                                        tint = AppTheme.primaryText,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .liquidPressContentTint(interactionSource = landscapeAvatarInteraction)
                                    )
                                }
                            }
                        }

                        // Compact 5-heart strip directly under the top bar for blocks
                        AnimatedVisibility(
                            visible = activeTab == "blocks",
                            enter = fadeIn(tween(200, delayMillis = 40, easing = FastOutSlowInEasing)) +
                                expandVertically(tween(220, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                                shrinkVertically(tween(180, easing = FastOutSlowInEasing))
                        ) {
                            Column {
                                BatteryHeartsRow(heartState = heartState, verticalPadding = 6.dp)
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }

                    // Centered multi-select delete button when in multi-select mode
                    if (isMultiSelectMode && activeTab == "blocks") {
                        val landscapeDeleteInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .liquidPressBloom(
                                    interactionSource = landscapeDeleteInteraction,
                                    shape = CircleShape,
                                    expandAmount = 0.08f,
                                    consumeDragInsideDetach = true
                                )
                                .clip(CircleShape)
                                .background(
                                    if (AppTheme.isLight) {
                                        Brush.linearGradient(listOf(Color(0xFFE5E5EA), Color(0xFFF2F2F7)))
                                    } else {
                                        Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.20f),
                                                Color.White.copy(alpha = 0.08f)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (AppTheme.isLight) {
                                        Brush.linearGradient(listOf(Color(0xFFD1D1D6), Color(0xFFE5E5EA)))
                                    } else {
                                        Brush.linearGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.38f),
                                                Color.White.copy(alpha = 0.15f)
                                            )
                                        )
                                    },
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = landscapeDeleteInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.heavyClick(view)
                                    val selectedBlocks = blocks.filter { it.id in selectedBlockIds }
                                    val locked = selectedBlocks.filter { it.lockExpirationTimestamp != null && System.currentTimeMillis() < it.lockExpirationTimestamp }
                                    if (locked.isNotEmpty()) {
                                        interceptLockedBlock = locked.first()
                                    } else {
                                        selectedBlockIds.forEach { blockRepository.removeBlock(it) }
                                        selectedBlockIds = emptySet()
                                        isMultiSelectMode = false
                                    }
                                }
                                .testTag("multi_select_delete_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete Selected Blocks",
                                tint = AppTheme.primaryText,
                                modifier = Modifier
                                    .size(26.dp)
                                    .liquidPressContentTint(interactionSource = landscapeDeleteInteraction)
                            )
                        }
                    }
                }

                // Landscape tab contents with Netflix-style page transition
                ExecutionTabPageContent(
                    activeTab = activeTab,
                    modifier = Modifier.fillMaxSize()
                ) { pageTab ->
                    when (pageTab) {
                        "blocks" -> {
                            BlocksTabContent(
                                blocks = blocks,
                                heartState = heartState,
                                isMultiSelectMode = isMultiSelectMode,
                                selectedBlockIds = selectedBlockIds,
                                onToggleSelectBlock = { id ->
                                    selectedBlockIds = if (selectedBlockIds.contains(id)) {
                                        val remaining = selectedBlockIds - id
                                        if (remaining.isEmpty()) isMultiSelectMode = false
                                        remaining
                                    } else {
                                        selectedBlockIds + id
                                    }
                                },
                                onEnterMultiSelect = { id ->
                                    isMultiSelectMode = true
                                    selectedBlockIds = setOf(id)
                                },
                                onUpdateBlock = { updatedBlock ->
                                    if (viewModel != null) {
                                        viewModel.saveBlock(updatedBlock)
                                    } else {
                                        blockRepository.updateBlock(updatedBlock)
                                    }
                                },
                                onDeleteBlock = { block ->
                                    if (viewModel != null) {
                                        viewModel.removeBlock(block.id)
                                    } else {
                                        blockRepository.removeBlock(block.id)
                                    }
                                },
                                onEditBlock = { block ->
                                    editingBlock = block
                                    showBlockCreation = true
                                },
                                onEmergencyUnlock = { block ->
                                    blockRepository.consumeHeart()
                                    blockRepository.updateBlock(block.copy(lockExpirationTimestamp = null))
                                },
                                onTemporaryUnlock = { block ->
                                    block.restrictedApps.forEach { pkg ->
                                        if (viewModel != null) {
                                            viewModel.activateTemporaryBypass(pkg)
                                        } else {
                                            blockRepository.activateTemporaryBypass(pkg)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                                isLandscape = true
                            )
                        }
                        "limits" -> {
                            LimitsTabContent(
                                viewModel = viewModel,
                                modifier = Modifier.fillMaxSize(),
                                isLandscape = true,
                                pendingDeepLink = pendingDeepLink,
                                onConsumeDeepLink = onConsumeDeepLink
                            )
                        }
                        else -> {
                            GoalsTabContent(
                                goals = allGoals,
                                logsByGoalId = goalLogsByGoalId,
                                onMarkMissed = { goal ->
                                    handleToggleGoalStatus(goal, GoalLogEntity.STATUS_MISSED)
                                },
                                onMarkCompleted = { goal ->
                                    handleToggleGoalStatus(goal, GoalLogEntity.STATUS_COMPLETED)
                                },
                                onEditGoal = { goal ->
                                    editingGoal = goal
                                    showGoalEditor = true
                                },
                                onDeleteGoal = handleDeleteGoal,
                                modifier = Modifier.fillMaxSize(),
                                isLandscape = true
                            )
                        }
                    }
                }
            }
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // ==========================================
            // TOP HEADER & TABS CONTAINER (With multi-select blur overlay)
            // ==========================================
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isMultiSelectMode && activeTab == "blocks") {
                                Modifier
                                    .blur(16.dp)
                                    .graphicsLayer { alpha = 0.25f }
                            } else Modifier
                        )
                ) {
                    // 1. TOP HEADER ROW (Pinned to top — matches Focus and Insights)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Execution",
                            color = AppTheme.accentAmberDeep,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = (-0.5).sp,
                            modifier = Modifier.testTag("tasks_window_label")
                        )

                        // Circular Google Account profile picture
                        val portraitAvatarInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidPressBloom(
                                    interactionSource = portraitAvatarInteraction,
                                    shape = CircleShape,
                                    expandAmount = 0.10f,
                                    consumeDragInsideDetach = true
                                )
                                .clip(CircleShape)
                                .background(AppTheme.surfaceColor)
                                .border(1.dp, AppTheme.cardBorder, CircleShape)
                                .clickable(
                                    interactionSource = portraitAvatarInteraction,
                                    indication = null
                                ) {
                                    if (!isSignedIn) {
                                        try {
                                            val client = tasksManager.getGoogleSignInClient(context)
                                            signInLauncher.launch(client.signInIntent)
                                        } catch (e: Exception) {
                                            Log.e("TasksWindow", "Error launching Google Sign-In", e)
                                            Toast.makeText(context, "Unable to launch Google Sign-In", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        tasksManager.fetchTasks()
                                        Toast.makeText(context, "Syncing tasks...", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .testTag("google_account_profile_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!userAvatarUrl.isNullOrEmpty()) {
                                AsyncImage(
                                    model = userAvatarUrl,
                                    contentDescription = "Account profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Account profile",
                                    tint = AppTheme.primaryText,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .liquidPressContentTint(interactionSource = portraitAvatarInteraction)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 2. UNIFIED SEGMENTED PILL TABS ("Tasks" / "Blocks" / "Limits")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ExecutionSegmentedTabs(
                            activeTab = activeTab,
                            onSelectTab = { newTab ->
                                TactileHaptics.lightTick(view)
                                if (activeTab != newTab) {
                                    onTabSelected(newTab)
                                    if (newTab != "blocks") {
                                        isMultiSelectMode = false
                                        selectedBlockIds = emptySet()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // 3. 5-HEART BATTERY ROW (compact strip directly beneath segmented pill on Blocks)
                    AnimatedVisibility(
                        visible = activeTab == "blocks",
                        enter = fadeIn(tween(200, delayMillis = 40, easing = FastOutSlowInEasing)) +
                            expandVertically(tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                            shrinkVertically(tween(180, easing = FastOutSlowInEasing))
                    ) {
                        BatteryHeartsRow(heartState = heartState, verticalPadding = 8.dp)
                    }
                }

                // CENTERED 56.dp DUSTBIN BUTTON (Overlaid in center when in multi-select mode)
                if (isMultiSelectMode && activeTab == "blocks") {
                    val portraitDeleteInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .liquidPressBloom(
                                interactionSource = portraitDeleteInteraction,
                                shape = CircleShape,
                                expandAmount = 0.08f,
                                consumeDragInsideDetach = true
                            )
                            .clip(CircleShape)
                            .background(
                                if (AppTheme.isLight) {
                                    Brush.linearGradient(listOf(Color(0xFFE5E5EA), Color(0xFFF2F2F7)))
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.20f),
                                            Color.White.copy(alpha = 0.08f)
                                        )
                                    )
                                }
                            )
                            .border(
                                1.dp,
                                if (AppTheme.isLight) {
                                    Brush.linearGradient(listOf(Color(0xFFD1D1D6), Color(0xFFE5E5EA)))
                                } else {
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.38f),
                                            Color.White.copy(alpha = 0.15f)
                                        )
                                    )
                                },
                                CircleShape
                            )
                            .clickable(
                                interactionSource = portraitDeleteInteraction,
                                indication = null
                            ) {
                                TactileHaptics.heavyClick(view)
                                val selectedBlocks = blocks.filter { it.id in selectedBlockIds }
                                val locked = selectedBlocks.filter { it.lockExpirationTimestamp != null && System.currentTimeMillis() < it.lockExpirationTimestamp }
                                if (locked.isNotEmpty()) {
                                    interceptLockedBlock = locked.first()
                                } else {
                                    selectedBlockIds.forEach { blockRepository.removeBlock(it) }
                                    selectedBlockIds = emptySet()
                                    isMultiSelectMode = false
                                }
                            }
                            .testTag("multi_select_delete_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete Selected Blocks",
                            tint = AppTheme.primaryText,
                            modifier = Modifier
                                .size(26.dp)
                                .liquidPressContentTint(interactionSource = portraitDeleteInteraction)
                        )
                    }
                }
            }

            if (activeTab != "limits") {
                Spacer(modifier = Modifier.height(if (activeTab == "goals") 8.dp else 10.dp))
            }

            // ==========================================
            // 3. PAGE CONTENT: "GOALS", "BLOCKS", OR "LIMITS" (Netflix-style transition)
            // ==========================================
            ExecutionTabPageContent(
                activeTab = activeTab,
                modifier = Modifier.fillMaxSize()
            ) { pageTab ->
                if (pageTab == "blocks") {
                    BlocksTabContent(
                        blocks = blocks,
                        heartState = heartState,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedBlockIds = selectedBlockIds,
                        onToggleSelectBlock = { id ->
                            selectedBlockIds = if (selectedBlockIds.contains(id)) {
                                val remaining = selectedBlockIds - id
                                if (remaining.isEmpty()) isMultiSelectMode = false
                                remaining
                            } else {
                                selectedBlockIds + id
                            }
                        },
                        onEnterMultiSelect = { id ->
                            isMultiSelectMode = true
                            selectedBlockIds = setOf(id)
                        },
                        onUpdateBlock = { updatedBlock ->
                            if (viewModel != null) {
                                viewModel.saveBlock(updatedBlock)
                            } else {
                                blockRepository.updateBlock(updatedBlock)
                            }
                        },
                        onDeleteBlock = { block ->
                            if (viewModel != null) {
                                viewModel.removeBlock(block.id)
                            } else {
                                blockRepository.removeBlock(block.id)
                            }
                        },
                        onEditBlock = { block ->
                            editingBlock = block
                            showBlockCreation = true
                        },
                        onEmergencyUnlock = { block ->
                            blockRepository.consumeHeart()
                            blockRepository.updateBlock(block.copy(lockExpirationTimestamp = null))
                        },
                        onTemporaryUnlock = { block ->
                            block.restrictedApps.forEach { pkg ->
                                if (viewModel != null) {
                                    viewModel.activateTemporaryBypass(pkg)
                                } else {
                                    blockRepository.activateTemporaryBypass(pkg)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (pageTab == "limits") {
                    LimitsTabContent(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        pendingDeepLink = pendingDeepLink,
                        onConsumeDeepLink = onConsumeDeepLink
                    )
                } else {
                    GoalsTabContent(
                        goals = allGoals,
                        logsByGoalId = goalLogsByGoalId,
                        onMarkMissed = { goal ->
                            handleToggleGoalStatus(goal, GoalLogEntity.STATUS_MISSED)
                        },
                        onMarkCompleted = { goal ->
                            handleToggleGoalStatus(goal, GoalLogEntity.STATUS_COMPLETED)
                        },
                        onEditGoal = { goal ->
                            editingGoal = goal
                            showGoalEditor = true
                        },
                        onDeleteGoal = handleDeleteGoal,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        }

        // ==========================================
        // 4. MATTE-GLASS FAB (FLOATING ACTION BUTTON)
        // ==========================================
        val fabInteractionSource = remember { MutableInteractionSource() }
        val isFabPressed by fabInteractionSource.collectIsPressedAsState()
        val fabScale by animateFloatAsState(
            targetValue = if (isFabPressed) 1.08f else 1.0f,
            animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
            label = "fab_bounce_scale"
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = if (isLandscape) 20.dp else 24.dp,
                    bottom = if (isLandscape) 16.dp else 18.dp
                )
                .size(56.dp)
                .liquidPressBloom(
                    interactionSource = fabInteractionSource,
                    shape = CircleShape,
                    expandAmount = 0.08f,
                    consumeDragInsideDetach = true
                )
                .clip(CircleShape)
                .background(AppTheme.primaryActionBg)
                .clickable(
                    interactionSource = fabInteractionSource,
                    indication = null
                ) {
                    TactileHaptics.click(view)
                    if (activeTab == "goals") {
                        editingGoal = null
                        showGoalEditor = true
                    } else if (activeTab == "blocks") {
                        editingBlock = null
                        showBlockCreation = true
                    } else {
                        onAddLimitClick()
                    }
                }
                .testTag("tasks_add_fab"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = when (activeTab) {
                    "goals" -> "Add Goal"
                    "blocks" -> "Add Block"
                    else -> "Add Limit"
                },
                tint = AppTheme.primaryActionContent,
                modifier = Modifier
                    .size(24.dp)
                    .liquidPressContentTint(
                        interactionSource = fabInteractionSource,
                        activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral
                    )
            )
        }

        // Snackbar for task deletion Undo
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 20.dp, end = 90.dp, bottom = 18.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = CircleShape,
                containerColor = AppTheme.surfaceColor,
                contentColor = AppTheme.primaryText,
                actionColor = AppTheme.primaryText
            )
        }

        // ==========================================
        // 5. GLASS POP-UP MODAL (ADD / EDIT TASK)
        // ==========================================
        if (isModalOpen) {
            TaskInputModal(
                initialText = modalInputText,
                isEditing = editingTask != null,
                onDismiss = {
                    isModalOpen = false
                    editingTask = null
                },
                onDelete = {
                    editingTask?.let { taskToDelete ->
                        handleDeleteTask(taskToDelete)
                    }
                    editingTask = null
                    isModalOpen = false
                },
                onSave = { text ->
                    if (text.isNotBlank()) {
                        val currentTaskToEdit = editingTask
                        if (currentTaskToEdit != null) {
                            TactileHaptics.click(view)
                            tasksManager.editTask(currentTaskToEdit.id, text)
                        } else {
                            TactileHaptics.doubleTick(view)
                            tasksManager.addTask(text)
                        }
                    }
                    editingTask = null
                    isModalOpen = false
                }
            )
        }

        // ==========================================
        // 6. FULL-SCREEN BLOCK CREATION OVERLAY
        // ==========================================
        if (showBlockCreation) {
            Dialog(
                onDismissRequest = {
                    showBlockCreation = false
                    editingBlock = null
                },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                BlockCreationScreen(
                    blockToEdit = editingBlock,
                    onDismiss = {
                        showBlockCreation = false
                        editingBlock = null
                    },
                    onSaveBlock = { newBlock ->
                        if (newBlock.isActive) {
                            if (!hasOverlayPermission(context)) {
                                openOverlayPermissionSettings(context)
                            } else if (!hasUsageStatsPermission(context)) {
                                openUsageAccessSettings(context)
                            }
                        }
                        if (viewModel != null) {
                            viewModel.saveBlock(newBlock)
                        } else {
                            val index = blocks.indexOfFirst { it.id == newBlock.id }
                            if (index != -1) {
                                blockRepository.updateBlock(newBlock)
                            } else {
                                blockRepository.addBlock(newBlock)
                            }
                        }
                        showBlockCreation = false
                        editingBlock = null
                    },
                    onDeleteBlock = { blockToDelete ->
                        if (viewModel != null) {
                            viewModel.removeBlock(blockToDelete.id)
                        } else {
                            blockRepository.removeBlock(blockToDelete.id)
                        }
                        showBlockCreation = false
                        editingBlock = null
                    }
                )
            }
        }

        // ==========================================
        // 6b. FULL-SCREEN APP LIMIT SELECTOR OVERLAY
        // ==========================================
        if (showAppLimitSelector) {
            Dialog(
                onDismissRequest = { showAppLimitSelector = false },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                AppLimitSelectorScreen(
                    viewModel = viewModel,
                    onDismiss = { showAppLimitSelector = false }
                )
            }
        }

        // ==========================================
        // 6c. FULL-SCREEN 3-STAGE GOAL WIZARD OVERLAY
        // ==========================================
        if (showGoalEditor) {
            Dialog(
                onDismissRequest = {
                    showGoalEditor = false
                    editingGoal = null
                },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                GoalEditorScreen(
                    goalToEdit = editingGoal,
                    customCategories = customGoalCategories,
                    onAddCustomCategory = { newCat ->
                        goalRepository.addCustomCategory(newCat)
                    },
                    onDismiss = {
                        showGoalEditor = false
                        editingGoal = null
                    },
                    onSaveGoal = { savedGoal ->
                        coroutineScope.launch {
                            val finalGoal = if (savedGoal.id == 0L) {
                                val newId = goalRepository.insertGoal(savedGoal)
                                savedGoal.copy(id = newId)
                            } else {
                                goalRepository.updateGoal(savedGoal)
                                savedGoal
                            }
                            if (finalGoal.reminderEnabled) {
                                GoalReminderScheduler.scheduleReminder(context, finalGoal)
                            } else {
                                GoalReminderScheduler.cancelReminder(context, finalGoal.id)
                            }
                        }
                        showGoalEditor = false
                        editingGoal = null
                    }
                )
            }
        }

        // ==========================================
        // 7. LOCKED BLOCK INTERCEPT DIALOG
        // ==========================================
        interceptLockedBlock?.let { lockedBlock ->
            LockedBlockDialog(
                block = lockedBlock,
                heartsRemaining = heartState.heartsRemaining,
                onDismiss = { interceptLockedBlock = null },
                onEmergencyUnlock = {
                    blockRepository.consumeHeart()
                    blockRepository.updateBlock(lockedBlock.copy(lockExpirationTimestamp = null))
                    interceptLockedBlock = null
                },
                onTemporaryUnlock = {
                    lockedBlock.restrictedApps.forEach { pkg ->
                        if (viewModel != null) {
                            viewModel.activateTemporaryBypass(pkg)
                        } else {
                            blockRepository.activateTemporaryBypass(pkg)
                        }
                    }
                    interceptLockedBlock = null
                }
            )
        }
    }
}

private fun executionTabIndex(tab: String): Int = when (tab) {
    "goals" -> 0
    "blocks" -> 1
    "limits" -> 2
    else -> 0
}

/**
 * Netflix-style tab page transition for Window 2 (Execution page):
 * Clear, silky two-beat cinema crossfade with `using null` SizeTransform so heavy
 * LazyVerticalGrid tabs never trigger costly per-frame layout/clip passes.
 */
@Composable
private fun ExecutionTabPageContent(
    activeTab: String,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit
) {
    val exitEase = remember { CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f) }
    val enterEase = remember { CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f) }

    AnimatedContent(
        targetState = activeTab,
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
        transitionSpec = {
            val forward = executionTabIndex(targetState) >= executionTabIndex(initialState)
            val enterShift = { fullWidth: Int ->
                val offset = (fullWidth * 0.09f).toInt()
                if (forward) offset else -offset
            }
            val exitShift = { fullWidth: Int ->
                val offset = (fullWidth * 0.07f).toInt()
                if (forward) -offset else offset
            }

            ((fadeIn(animationSpec = tween(durationMillis = 270, delayMillis = 45, easing = enterEase)) +
                scaleIn(
                    initialScale = 0.93f,
                    animationSpec = tween(durationMillis = 310, delayMillis = 35, easing = enterEase)
                ) +
                slideInHorizontally(
                    initialOffsetX = enterShift,
                    animationSpec = tween(durationMillis = 310, delayMillis = 35, easing = enterEase)
                )) togetherWith
                (fadeOut(animationSpec = tween(durationMillis = 170, easing = exitEase)) +
                    scaleOut(
                        targetScale = 0.93f,
                        animationSpec = tween(durationMillis = 195, easing = exitEase)
                    ) +
                    slideOutHorizontally(
                        targetOffsetX = exitShift,
                        animationSpec = tween(durationMillis = 195, easing = exitEase)
                    ))) using null
        },
        label = "execution_netflix_page_transition"
    ) { pageTab ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { /* promotes page subtree to GPU layer during transitions */ }
        ) {
            content(pageTab)
        }
    }
}

/**
 * Unified interactive segmented pill slider for Execution tabs ("Goals", "Blocks", "Limits").
 */
@Composable
private fun ExecutionSegmentedTabs(
    activeTab: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val tabs = remember {
        listOf(
            "goals" to "Goals",
            "blocks" to "Blocks",
            "limits" to "Limits"
        )
    }
    LiquidSegmentedTabsSlider(
        tabs = tabs,
        activeTabKey = activeTab,
        onSelectTab = onSelectTab,
        modifier = modifier,
        compact = compact,
        tabTagProvider = { key -> "tab_$key" }
    )
}

/**
 * Single task checklist row with circular checkbox, task label, and swipe-to-delete (end-to-start).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskChecklistRow(
    task: TaskModel,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SemanticRed.copy(alpha = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) 0.24f else 0.12f))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete task",
                    tint = SemanticRed,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppTheme.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onEdit
                )
                .padding(vertical = 10.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggle
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (task.completed) Color(0xFF34C759) else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (task.completed) Color(0xFF34C759) else AppTheme.secondaryText,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.completed) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Checked",
                            tint = Color.Black,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Text(
                text = task.title,
                color = if (task.completed) AppTheme.secondaryText else AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Completed task row (checked off, strikethrough, faded opacity, and swipe-to-delete).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompletedTaskRow(
    task: TaskModel,
    onToggle: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SemanticRed.copy(alpha = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) 0.24f else 0.12f))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete task",
                    tint = SemanticRed,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppTheme.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onEdit
                )
                .padding(vertical = 8.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggle
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(AppTheme.iconBadgeBg)
                        .border(1.dp, AppTheme.cardBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completed",
                        tint = AppTheme.secondaryText,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Text(
                text = task.title,
                color = AppTheme.secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                textDecoration = TextDecoration.LineThrough,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Floating pop-up modal dialog for adding / editing (and deleting) tasks.
 */
@Composable
private fun TaskInputModal(
    initialText: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit = {},
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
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
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (AppTheme.isLight) 0.35f else 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .clip(RoundedCornerShape(24.dp))
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                    .padding(24.dp)
                    .testTag("task_input_modal")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEditing) "Edit Task" else "New Task",
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )

                        if (isEditing) {
                            val deleteTaskInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .liquidPressBloom(
                                        interactionSource = deleteTaskInteraction,
                                        shape = CircleShape,
                                        expandAmount = 0.08f,
                                        consumeDragInsideDetach = true
                                    )
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = deleteTaskInteraction,
                                        indication = null
                                    ) {
                                        onDelete()
                                    }
                                    .testTag("modal_delete_task_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete task",
                                    tint = SemanticRed,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .liquidPressContentTint(interactionSource = deleteTaskInteraction)
                                )
                            }
                        }
                    }

                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("task_text_input"),
                        textStyle = TextStyle(
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(AppTheme.primaryText),
                        decorationBox = { innerTextField ->
                            Box {
                                if (text.isEmpty()) {
                                    Text(
                                        text = "What do you need to get done?",
                                        color = AppTheme.secondaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Normal
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cancelInteraction = remember { MutableInteractionSource() }
                        Text(
                            text = "Cancel",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .liquidPressBloom(
                                    interactionSource = cancelInteraction,
                                    shape = CircleShape,
                                    expandAmount = 0.06f,
                                    consumeDragInsideDetach = true
                                )
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = cancelInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.lightTick(view)
                                    onDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .liquidPressContentTint(interactionSource = cancelInteraction)
                                .testTag("modal_cancel_button")
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val saveInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .liquidPressBloom(
                                    interactionSource = saveInteraction,
                                    shape = CircleShape,
                                    expandAmount = 0.06f,
                                    consumeDragInsideDetach = true
                                )
                                .clip(CircleShape)
                                .background(AppTheme.primaryActionBg)
                                .clickable(
                                    interactionSource = saveInteraction,
                                    indication = null
                                ) { onSave(text) }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                                .testTag("modal_save_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Done",
                                color = AppTheme.primaryActionContent,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.liquidPressContentTint(
                                    interactionSource = saveInteraction,
                                    activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom Pull-to-Refresh indicator with various small white dots spinning radially,
 * matching the pitch-black OLED minimal aesthetic.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoxScope.SpinningDotsPullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val distanceFraction = state.distanceFraction
    if (distanceFraction <= 0f && !isRefreshing) return

    val infiniteTransition = rememberInfiniteTransition(label = "dots_spinner_transition")
    val spinRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_rotation"
    )

    // Pull translation: smoothly slides down into view as user drags, rests comfortably at 16.dp while refreshing
    val pullOffsetDp = if (isRefreshing) {
        12.dp
    } else {
        (-38).dp + (distanceFraction.coerceIn(0f, 1.2f) * 50).dp
    }

    Box(
        modifier = modifier
            .align(Alignment.TopCenter)
            .offset(y = pullOffsetDp)
            .shadow(elevation = 6.dp, shape = CircleShape, spotColor = Color(0x66000000))
            .size(38.dp)
            .clip(CircleShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, if (AppTheme.isLight) Color(0xFFE5E5EA) else Color.White.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val rotationAngle = if (isRefreshing) spinRotation else (distanceFraction * 360f)
        val numDots = 8
        val dotBaseColor = AppTheme.primaryText
        Canvas(
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { rotationZ = rotationAngle }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 2.5.dp.toPx()
            for (i in 0 until numDots) {
                val angleRad = Math.toRadians((i * (360.0 / numDots)))
                val x = center.x + radius * Math.cos(angleRad).toFloat()
                val y = center.y + radius * Math.sin(angleRad).toFloat()
                // Gradient opacity across the 8 dots (from 0.18f to 1.0f)
                val alpha = 0.18f + 0.82f * ((i + 1f) / numDots)
                drawCircle(
                    color = dotBaseColor.copy(alpha = alpha),
                    radius = 1.8.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}

