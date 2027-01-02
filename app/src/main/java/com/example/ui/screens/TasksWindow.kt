package com.example.ui.screens

import android.app.Activity
import android.content.res.Configuration
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.AsyncImage
import com.example.data.AppLimitEntity
import com.example.data.GoalDateUtils
import com.example.data.GoalEntity
import com.example.data.GoalLogEntity
import com.example.haptics.TactileHaptics
import com.example.model.Block
import com.example.receiver.GoalReminderScheduler
import com.example.repository.BlockRepository
import com.example.repository.GoalRepository
import com.example.repository.PomodoroRepository
import com.example.tasks.GoogleTasksManager
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings
import com.example.ui.components.AnchoredMenuContainerRef
import com.example.ui.components.AnchoredMenuRequest
import com.example.ui.components.LiquidAnchoredMenuOverlay
import com.example.ui.components.LiquidMotionSpecs
import com.example.ui.components.LiquidSegmentedTabsSlider
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.MorphingFabUndoBar
import com.example.ui.components.PendingUndoAction
import com.example.ui.components.ProvideAnchoredMenuContainer
import com.example.ui.components.SignatureGlowRange
import com.example.ui.components.TabCurtainController
import com.example.ui.components.anchoredMenuBackdropBlur
import com.example.ui.components.curtainCascadeItem
import com.example.ui.components.drawSignatureDockShadow
import com.example.ui.components.drawSignatureOuterGlow
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CanvasPitchBlack
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SemanticRed
import com.example.viewmodel.LimitUiModel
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
    val currentTabIndex = executionTabIndex(activeTab)
    val curtainController = remember { TabCurtainController(currentTabIndex) }
    remember(currentTabIndex) {
        curtainController.updateForTab(currentTabIndex)
        true
    }
    var pendingUndo by remember { mutableStateOf<PendingUndoAction?>(null) }
    var pendingUndoJob by remember { mutableStateOf<Job?>(null) }
    val emitPendingUndoAfterMenuDismiss: (PendingUndoAction, Long) -> Unit = { action, startedAtMs ->
        pendingUndoJob?.cancel()
        pendingUndoJob = coroutineScope.launch {
            val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
            val remainingDelay = (160L - elapsed).coerceAtLeast(0L)
            if (remainingDelay > 0L) {
                delay(remainingDelay)
            }
            pendingUndo = action
        }
    }

    // Goals Data Layer (Room + Reminder Scheduler)
    val goalRepository = remember { GoalRepository.getInstance(context) }
    val pomodoroRepository = remember { PomodoroRepository.getInstance(context) }
    val allGoals by goalRepository.allGoals.collectAsState(initial = emptyList())
    val goalLogsByGoalId by goalRepository.logsByGoalId.collectAsState(initial = emptyMap())
    val customGoalCategories by goalRepository.customCategories.collectAsState(initial = emptyList())

    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }

    // Shared anchored menu state hoisted early so delete handlers can suppress orphan orb bounce/linger
    var activeMenu by remember { mutableStateOf<AnchoredMenuRequest?>(null) }
    var isMenuOpen by remember { mutableStateOf(false) }
    var isMenuDeleting by remember { mutableStateOf(false) }

    val handleDeleteGoal: (GoalEntity) -> Unit = { goal ->
        val deletedAtMs = System.currentTimeMillis()
        if (activeMenu != null) {
            isMenuDeleting = true
        }
        val cachedLogsSnapshot = goalLogsByGoalId[goal.id].orEmpty().map { (epochDay, status) ->
            GoalLogEntity(goalId = goal.id, epochDay = epochDay, status = status)
        }
        pendingUndoJob?.cancel()
        coroutineScope.launch {
            GoalReminderScheduler.cancelReminder(context, goal.id)
            val logsSnapshot = goalRepository.deleteGoalWithSnapshot(goal)
                .ifEmpty { cachedLogsSnapshot }
            emitPendingUndoAfterMenuDismiss(
                PendingUndoAction(
                    message = "Goal deleted",
                    shortContext = "Goal",
                    onUndo = {
                        coroutineScope.launch {
                            val restoredId = goalRepository.restoreGoal(goal, logsSnapshot)
                            if (goal.reminderEnabled) {
                                GoalReminderScheduler.scheduleReminder(
                                    context = context,
                                    goal = goal.copy(id = restoredId)
                                )
                            }
                        }
                    }
                ),
                deletedAtMs
            )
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
        pendingUndoJob?.cancel()
        pendingUndo = PendingUndoAction(
            message = "Task deleted",
            shortContext = "Task",
            onUndo = {
                tasksManager.restoreTask(task, originalIndex)
            }
        )
    }

    var showAppLimitSelector by remember { mutableStateOf(false) }
    var showLimitCreation by remember { mutableStateOf(false) }
    var editingLimit by remember { mutableStateOf<LimitUiModel?>(null) }
    var interceptLockedLimit by remember { mutableStateOf<LimitUiModel?>(null) }
    val onAddLimitClick = {
        editingLimit = null
        showLimitCreation = true
    }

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
    val limitsHeartState by (viewModel?.limitsHeartState ?: blockRepository.limitsHeartState).collectAsState()
    val appLimitUsageMap by (viewModel?.appLimitUsageMap?.collectAsState() ?: remember { mutableStateOf(emptyMap()) })

    val handleRestoreBlocks: (List<Block>) -> Unit = { deletedSnapshot ->
        if (viewModel != null) {
            viewModel.restoreBlocks(deletedSnapshot)
        } else {
            val existingIds = blockRepository.blocks.value.map { it.id }.toSet()
            deletedSnapshot.forEach { block ->
                if (block.id !in existingIds) {
                    blockRepository.addBlock(block)
                }
            }
        }
    }

    val handleDeleteBlock: (Block) -> Unit = { block ->
        val deletedAtMs = System.currentTimeMillis()
        if (activeMenu != null) {
            isMenuDeleting = true
        }
        val blockSnapshot = block
        if (viewModel != null) {
            viewModel.removeBlock(blockSnapshot.id)
        } else {
            blockRepository.removeBlock(blockSnapshot.id)
        }
        emitPendingUndoAfterMenuDismiss(
            PendingUndoAction(
                message = "Block deleted",
                shortContext = "Block",
                onUndo = { handleRestoreBlocks(listOf(blockSnapshot)) }
            ),
            deletedAtMs
        )
    }

    val handleDeleteBlocksBatch: (List<Block>) -> Unit = { selectedBlocks ->
        val deletedSnapshot = selectedBlocks.toList()
        deletedSnapshot.forEach { block ->
            if (viewModel != null) {
                viewModel.removeBlock(block.id)
            } else {
                blockRepository.removeBlock(block.id)
            }
        }
        pendingUndoJob?.cancel()
        pendingUndo = PendingUndoAction(
            message = if (deletedSnapshot.size == 1) "Block deleted" else "${deletedSnapshot.size} blocks deleted",
            shortContext = if (deletedSnapshot.size == 1) "Block" else "${deletedSnapshot.size} items",
            onUndo = { handleRestoreBlocks(deletedSnapshot) }
        )
    }

    val handleDeleteLimit: (AppLimitEntity) -> Unit = { entity ->
        val deletedAtMs = System.currentTimeMillis()
        if (activeMenu != null) {
            isMenuDeleting = true
        }
        val limitSnapshot = entity
        if (viewModel != null) {
            viewModel.removeAppLimit(limitSnapshot)
        } else {
            coroutineScope.launch {
                pomodoroRepository.deleteAppLimit(limitSnapshot)
            }
        }
        emitPendingUndoAfterMenuDismiss(
            PendingUndoAction(
                message = "Limit deleted",
                shortContext = "Limit",
                onUndo = {
                    if (viewModel != null) {
                        viewModel.restoreAppLimit(limitSnapshot)
                    } else {
                        coroutineScope.launch {
                            pomodoroRepository.saveAppLimit(limitSnapshot)
                        }
                    }
                }
            ),
            deletedAtMs
        )
    }

    val handleDeleteLimitGroup: (LimitUiModel) -> Unit = { group ->
        val deletedAtMs = System.currentTimeMillis()
        if (activeMenu != null) {
            isMenuDeleting = true
        }
        val groupSnapshot = group
        if (viewModel != null) {
            viewModel.removeLimitGroup(groupSnapshot)
        } else {
            coroutineScope.launch {
                groupSnapshot.entities.forEach { pomodoroRepository.deleteAppLimit(it) }
            }
        }
        emitPendingUndoAfterMenuDismiss(
            PendingUndoAction(
                message = "Limit deleted",
                shortContext = "Limit",
                onUndo = {
                    if (viewModel != null) {
                        viewModel.restoreLimitGroup(groupSnapshot)
                    } else {
                        coroutineScope.launch {
                            groupSnapshot.entities.forEach { pomodoroRepository.saveAppLimit(it) }
                        }
                    }
                }
            ),
            deletedAtMs
        )
    }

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

    // Shared anchored liquid-glass popup menu host (used by Goals, Blocks, and future popups)
    val anchoredMenuContainerRef = remember { AnchoredMenuContainerRef() }
    var lockMorphBlock by remember { mutableStateOf<Block?>(null) }
    var lockMorphLimit by remember { mutableStateOf<LimitUiModel?>(null) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    val menuOverlayProgress = remember { Animatable(0f) }
    val menuXProgress = remember { Animatable(0f) }
    val menuYProgress = remember { Animatable(0f) }
    val menuContentProgress = remember { Animatable(0f) }
    val menuExpandXProgress = remember { Animatable(0f) }
    val menuExpandYProgress = remember { Animatable(0f) }

    val openAnchoredMenu: (AnchoredMenuRequest) -> Unit = { request ->
        lockMorphBlock = null
        lockMorphLimit = null
        isMenuExpanded = false
        isMenuDeleting = false
        activeMenu = request
        isMenuOpen = true
    }
    val requestLockMorph: (Block) -> Unit = { block ->
        if (block.isActive) {
            lockMorphLimit = null
            lockMorphBlock = block
            isMenuExpanded = true
        }
    }
    val requestLockMorphLimit: (LimitUiModel) -> Unit = { limit ->
        if (limit.isActive) {
            lockMorphBlock = null
            lockMorphLimit = limit
            isMenuExpanded = true
        }
    }
    val dismissAnchoredMenu: () -> Unit = {
        isMenuExpanded = false
        isMenuOpen = false
    }

    LaunchedEffect(isMenuOpen, isMenuExpanded, activeMenu?.anchorId) {
        if (activeMenu == null) return@LaunchedEffect
        if (isMenuOpen && isMenuExpanded) {
            val jo = launch { menuOverlayProgress.animateTo(1f, LiquidMotionSpecs.ContentReveal) }
            val jx = launch { menuXProgress.animateTo(1f, LiquidMotionSpecs.CardOpenX) }
            val jy = launch { menuYProgress.animateTo(1f, LiquidMotionSpecs.CardOpenY) }
            val jc = launch { menuContentProgress.animateTo(1f, LiquidMotionSpecs.ContentReveal) }
            val jex = launch { menuExpandXProgress.animateTo(1f, LiquidMotionSpecs.CardOpenX) }
            val jey = launch { menuExpandYProgress.animateTo(1f, LiquidMotionSpecs.CardOpenY) }
            jo.join(); jx.join(); jy.join(); jc.join(); jex.join(); jey.join()
        } else if (isMenuOpen) {
            val jo = launch { menuOverlayProgress.animateTo(1f, LiquidMotionSpecs.ContentReveal) }
            val jx = launch { menuXProgress.animateTo(1f, LiquidMotionSpecs.CardOpenX) }
            val jy = launch { menuYProgress.animateTo(1f, LiquidMotionSpecs.CardOpenY) }
            val jc = launch { menuContentProgress.animateTo(1f, LiquidMotionSpecs.ContentReveal) }
            val jex = launch { menuExpandXProgress.animateTo(0f, LiquidMotionSpecs.CardCloseX) }
            val jey = launch { menuExpandYProgress.animateTo(0f, LiquidMotionSpecs.CardCloseY) }
            jo.join(); jx.join(); jy.join(); jc.join(); jex.join(); jey.join()
        } else {
            val wasExpanded = menuExpandXProgress.value > 0.05f || menuExpandYProgress.value > 0.05f
            if (wasExpanded) {
                val jex = launch { menuExpandXProgress.animateTo(0f, LiquidMotionSpecs.CardCloseX) }
                val jey = launch { menuExpandYProgress.animateTo(0f, LiquidMotionSpecs.CardCloseY) }
                val jo = launch { menuOverlayProgress.animateTo(0f, tween(280, easing = FastOutSlowInEasing)) }
                val jc = launch { menuContentProgress.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
                jex.join(); jey.join(); jo.join(); jc.join()
                if (!isMenuOpen && menuOverlayProgress.value <= 0.01f) {
                    menuXProgress.snapTo(0f)
                    menuYProgress.snapTo(0f)
                    activeMenu = null
                    isMenuDeleting = false
                    lockMorphBlock = null
                    lockMorphLimit = null
                }
            } else {
                val closeDur = if (isMenuDeleting) 120 else 200
                val contentDur = if (isMenuDeleting) 100 else 170
                val jo = launch { menuOverlayProgress.animateTo(0f, tween(closeDur, easing = FastOutSlowInEasing)) }
                val jx = launch { menuXProgress.animateTo(0f, LiquidMotionSpecs.CardCloseX) }
                val jy = launch { menuYProgress.animateTo(0f, LiquidMotionSpecs.CardCloseY) }
                val jc = launch { menuContentProgress.animateTo(0f, tween(contentDur, easing = FastOutSlowInEasing)) }
                jo.join(); jx.join(); jy.join(); jc.join()
                if (!isMenuOpen && menuOverlayProgress.value <= 0.01f) {
                    menuExpandXProgress.snapTo(0f)
                    menuExpandYProgress.snapTo(0f)
                    activeMenu = null
                    isMenuDeleting = false
                    lockMorphBlock = null
                    lockMorphLimit = null
                }
            }
        }
    }

    LaunchedEffect(activeTab, isMultiSelectMode) {
        if (isMenuOpen && isMultiSelectMode) {
            isMenuExpanded = false
            isMenuOpen = false
        }
    }

    ProvideAnchoredMenuContainer(anchoredMenuContainerRef) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .onGloballyPositioned { coords ->
                anchoredMenuContainerRef.coordinates = coords
            }
            .testTag("tasks_window")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .anchoredMenuBackdropBlur(menuOverlayProgress.asState(), maxBlurDp = 7f)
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
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.5).sp,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .testTag("tasks_window_label")
                            )

                            ExecutionSegmentedTabs(
                                activeTab = activeTab,
                                onSelectTab = { newTab ->
                                    if (activeTab != newTab) {
                                        TactileHaptics.lightTick(view)
                                        isMenuOpen = false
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

                            GoogleAccountAvatarButton(
                                isSignedIn = isSignedIn,
                                isRefreshing = isRefreshing,
                                userAvatarUrl = userAvatarUrl,
                                onClick = {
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
                                },
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }

                        // Compact 5-heart strip directly under the top bar for blocks & limits
                        AnimatedVisibility(
                            visible = activeTab == "blocks" || activeTab == "limits",
                            enter = fadeIn(tween(200, delayMillis = 40, easing = FastOutSlowInEasing)) +
                                expandVertically(tween(220, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                                shrinkVertically(tween(180, easing = FastOutSlowInEasing))
                        ) {
                            Column {
                                BatteryHeartsRow(
                                    heartState = if (activeTab == "limits") limitsHeartState else heartState,
                                    modifier = Modifier.curtainCascadeItem(
                                        index = 0,
                                        config = curtainController.heartsConfig
                                    ),
                                    verticalPadding = 10.dp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }

                    // Centered multi-select delete button when in multi-select mode
                    if (isMultiSelectMode && activeTab == "blocks") {
                        MultiSelectDeleteButton(
                            onClick = {
                                TactileHaptics.heavyClick(view)
                                val selectedBlocks = blocks.filter { it.id in selectedBlockIds }
                                val locked = selectedBlocks.filter { it.lockExpirationTimestamp != null && System.currentTimeMillis() < it.lockExpirationTimestamp }
                                if (locked.isNotEmpty()) {
                                    interceptLockedBlock = locked.first()
                                } else {
                                    handleDeleteBlocksBatch(selectedBlocks)
                                    selectedBlockIds = emptySet()
                                    isMultiSelectMode = false
                                }
                            }
                        )
                    }
                }

                // Landscape tab contents with directional Curtain Cascade transition
                ExecutionTabPageContent(
                    activeTab = activeTab,
                    direction = curtainController.activeDirection,
                    modifier = Modifier.fillMaxSize()
                ) { pageTab ->
                    val pageCurtainConfig = curtainController.configForTab(executionTabIndex(pageTab))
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
                                onDeleteBlock = handleDeleteBlock,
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
                                isLandscape = true,
                                activeMenuAnchorId = activeMenu?.anchorId,
                                onOpenMenu = openAnchoredMenu,
                                onRequestLockMorph = requestLockMorph,
                                curtainConfig = pageCurtainConfig
                            )
                        }
                        "limits" -> {
                            LimitsTabContent(
                                viewModel = viewModel,
                                modifier = Modifier.fillMaxSize(),
                                isLandscape = true,
                                pendingDeepLink = pendingDeepLink,
                                onConsumeDeepLink = onConsumeDeepLink,
                                activeMenuAnchorId = activeMenu?.anchorId,
                                onOpenMenu = openAnchoredMenu,
                                onRequestLockMorph = requestLockMorphLimit,
                                onEditLimit = { limit ->
                                    editingLimit = limit
                                    showLimitCreation = true
                                },
                                onDeleteLimitGroup = handleDeleteLimitGroup,
                                onDeleteLimit = handleDeleteLimit,
                                onLockedIntercept = { locked ->
                                    interceptLockedLimit = locked
                                },
                                curtainConfig = pageCurtainConfig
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
                                isLandscape = true,
                                activeMenuAnchorId = activeMenu?.anchorId,
                                onOpenMenu = openAnchoredMenu,
                                curtainConfig = pageCurtainConfig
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
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.5).sp,
                            modifier = Modifier.testTag("tasks_window_label")
                        )

                        GoogleAccountAvatarButton(
                            isSignedIn = isSignedIn,
                            isRefreshing = isRefreshing,
                            userAvatarUrl = userAvatarUrl,
                            onClick = {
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
                        )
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
                                if (activeTab != newTab) {
                                    TactileHaptics.lightTick(view)
                                    isMenuOpen = false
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

                    // 3. 5-HEART BATTERY ROW (compact strip directly beneath segmented pill on Blocks & Limits)
                    AnimatedVisibility(
                        visible = activeTab == "blocks" || activeTab == "limits",
                        enter = fadeIn(tween(200, delayMillis = 40, easing = FastOutSlowInEasing)) +
                            expandVertically(tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                            shrinkVertically(tween(180, easing = FastOutSlowInEasing))
                    ) {
                        BatteryHeartsRow(
                            heartState = if (activeTab == "limits") limitsHeartState else heartState,
                            modifier = Modifier.curtainCascadeItem(
                                index = 0,
                                config = curtainController.heartsConfig
                            ),
                            verticalPadding = 10.dp
                        )
                    }
                }

                // CENTERED 56.dp DUSTBIN BUTTON (Overlaid in center when in multi-select mode)
                if (isMultiSelectMode && activeTab == "blocks") {
                    MultiSelectDeleteButton(
                        onClick = {
                            TactileHaptics.heavyClick(view)
                            val selectedBlocks = blocks.filter { it.id in selectedBlockIds }
                            val locked = selectedBlocks.filter { it.lockExpirationTimestamp != null && System.currentTimeMillis() < it.lockExpirationTimestamp }
                            if (locked.isNotEmpty()) {
                                interceptLockedBlock = locked.first()
                            } else {
                                handleDeleteBlocksBatch(selectedBlocks)
                                selectedBlockIds = emptySet()
                                isMultiSelectMode = false
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (activeTab == "goals") 8.dp else 10.dp))

            // ==========================================
            // 3. PAGE CONTENT: "GOALS", "BLOCKS", OR "LIMITS" (Curtain Cascade transition)
            // ==========================================
            ExecutionTabPageContent(
                activeTab = activeTab,
                direction = curtainController.activeDirection,
                modifier = Modifier.fillMaxSize()
            ) { pageTab ->
                val pageCurtainConfig = curtainController.configForTab(executionTabIndex(pageTab))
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
                        onDeleteBlock = handleDeleteBlock,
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
                        activeMenuAnchorId = activeMenu?.anchorId,
                        onOpenMenu = openAnchoredMenu,
                        onRequestLockMorph = requestLockMorph,
                        curtainConfig = pageCurtainConfig
                    )
                } else if (pageTab == "limits") {
                    LimitsTabContent(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        pendingDeepLink = pendingDeepLink,
                        onConsumeDeepLink = onConsumeDeepLink,
                        activeMenuAnchorId = activeMenu?.anchorId,
                        onOpenMenu = openAnchoredMenu,
                        onRequestLockMorph = requestLockMorphLimit,
                        onEditLimit = { limit ->
                            editingLimit = limit
                            showLimitCreation = true
                        },
                        onDeleteLimitGroup = handleDeleteLimitGroup,
                        onDeleteLimit = handleDeleteLimit,
                        onLockedIntercept = { locked ->
                            interceptLockedLimit = locked
                        },
                        curtainConfig = pageCurtainConfig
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
                        modifier = Modifier.fillMaxSize(),
                        activeMenuAnchorId = activeMenu?.anchorId,
                        onOpenMenu = openAnchoredMenu,
                        curtainConfig = pageCurtainConfig
                    )
                }
            }
        }
        }

        // ==========================================
        // 4. UNIFIED MORPHING + FAB -> CENTERED UNDO PILL
        // ==========================================
        MorphingFabUndoBar(
            activeTab = activeTab,
            pendingUndo = pendingUndo,
            onAddClick = {
                if (activeTab == "goals") {
                    editingGoal = null
                    showGoalEditor = true
                } else if (activeTab == "blocks") {
                    editingBlock = null
                    showBlockCreation = true
                } else {
                    onAddLimitClick()
                }
            },
            onClearUndo = { pendingUndo = null },
            modifier = Modifier.align(Alignment.BottomCenter),
            endMargin = 20.dp,
            bottomPadding = if (isLandscape) 16.dp else 18.dp
        )
        } // end anchoredMenuBackdropBlur Box

        // ==========================================
        // 4b. UNBLURRED ANCHORED LIQUID-GLASS POPUP OVERLAY
        // ==========================================
        activeMenu?.let { request ->
            val currentLockBlock = lockMorphBlock
            val currentLockLimit = lockMorphLimit
            val expandedContentLambda: (@Composable (onClose: () -> Unit) -> Unit)? = when {
                currentLockBlock != null -> {
                    { onClose ->
                        LockConfigContent(
                            blockName = currentLockBlock.name,
                            onDismiss = onClose,
                            onConfirmLock = { futureTimestamp ->
                                if (currentLockBlock.isActive) {
                                    val updated = currentLockBlock.copy(lockExpirationTimestamp = futureTimestamp)
                                    if (viewModel != null) {
                                        viewModel.saveBlock(updated)
                                    } else {
                                        blockRepository.updateBlock(updated)
                                    }
                                }
                                onClose()
                            }
                        )
                    }
                }
                currentLockLimit != null -> {
                    { onClose ->
                        LimitStrictLockContent(
                            limitName = currentLockLimit.name,
                            onDismiss = onClose,
                            onConfirmLock = { futureTimestamp ->
                                if (currentLockLimit.isActive) {
                                    viewModel?.lockLimitGroup(currentLockLimit, futureTimestamp)
                                }
                                onClose()
                            }
                        )
                    }
                }
                else -> null
            }
            LiquidAnchoredMenuOverlay(
                request = request,
                isOpen = isMenuOpen,
                overlayProgress = menuOverlayProgress.asState(),
                xProgress = menuXProgress.asState(),
                yProgress = menuYProgress.asState(),
                contentProgress = menuContentProgress.asState(),
                onDismiss = dismissAnchoredMenu,
                isExpanded = isMenuExpanded && expandedContentLambda != null,
                expandXProgress = menuExpandXProgress.asState(),
                expandYProgress = menuExpandYProgress.asState(),
                onDismissExpanded = dismissAnchoredMenu,
                expandedContent = expandedContentLambda,
                isDeletingDismiss = isMenuDeleting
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
            val blockSlideState = remember { MutableTransitionState(false) }
            var isClosingBlockEditor by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { blockSlideState.targetState = true }
            LaunchedEffect(blockSlideState.currentState, blockSlideState.isIdle, isClosingBlockEditor) {
                if (isClosingBlockEditor && blockSlideState.isIdle && !blockSlideState.currentState) {
                    showBlockCreation = false
                    editingBlock = null
                }
            }
            val requestCloseBlockEditor: () -> Unit = {
                if (!isClosingBlockEditor) {
                    isClosingBlockEditor = true
                    blockSlideState.targetState = false
                }
            }

            Dialog(
                onDismissRequest = requestCloseBlockEditor,
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                val dialogView = LocalView.current
                LaunchedEffect(dialogView) {
                    (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
                        WindowCompat.setDecorFitsSystemWindows(window, false)
                        window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
                        window.setLayout(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.MATCH_PARENT
                        )
                        @Suppress("DEPRECATION")
                        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                        ViewCompat.requestApplyInsets(dialogView)
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visibleState = blockSlideState,
                        enter = slideInVertically(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
                            initialOffsetY = { fullHeight -> fullHeight }
                        ),
                        exit = slideOutVertically(
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                            targetOffsetY = { it }
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        BlockCreationScreen(
                            blockToEdit = editingBlock,
                            onDismiss = requestCloseBlockEditor,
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
                                requestCloseBlockEditor()
                            },
                            onDeleteBlock = { blockToDelete ->
                                handleDeleteBlock(blockToDelete)
                                requestCloseBlockEditor()
                            }
                        )
                    }
                }
            }
        }

        // ==========================================
        // 6b. FULL-SCREEN 2-STEP LIMIT CREATION / EDIT OVERLAY
        // ==========================================
        if (showLimitCreation) {
            val limitSlideState = remember { MutableTransitionState(false) }
            var isClosingLimitEditor by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { limitSlideState.targetState = true }
            LaunchedEffect(limitSlideState.currentState, limitSlideState.isIdle, isClosingLimitEditor) {
                if (isClosingLimitEditor && limitSlideState.isIdle && !limitSlideState.currentState) {
                    showLimitCreation = false
                    editingLimit = null
                }
            }
            val requestCloseLimitEditor: () -> Unit = {
                if (!isClosingLimitEditor) {
                    isClosingLimitEditor = true
                    limitSlideState.targetState = false
                }
            }

            Dialog(
                onDismissRequest = requestCloseLimitEditor,
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                val dialogView = LocalView.current
                LaunchedEffect(dialogView) {
                    (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
                        WindowCompat.setDecorFitsSystemWindows(window, false)
                        window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
                        window.setLayout(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.MATCH_PARENT
                        )
                        @Suppress("DEPRECATION")
                        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                        ViewCompat.requestApplyInsets(dialogView)
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visibleState = limitSlideState,
                        enter = slideInVertically(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
                            initialOffsetY = { fullHeight -> fullHeight }
                        ),
                        exit = slideOutVertically(
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                            targetOffsetY = { it }
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LimitCreationScreen(
                            limitToEdit = editingLimit,
                            onDismiss = requestCloseLimitEditor,
                            onSaveLimit = { existingGroup, name, iconKey, isEmoji, colorHex, apps, limitDurationMillis ->
                                if (!hasOverlayPermission(context)) {
                                    openOverlayPermissionSettings(context)
                                } else if (!hasUsageStatsPermission(context)) {
                                    openUsageAccessSettings(context)
                                }
                                viewModel?.saveLimitGroup(
                                    existingGroup = existingGroup,
                                    name = name,
                                    iconKey = iconKey,
                                    isEmoji = isEmoji,
                                    colorHex = colorHex,
                                    apps = apps,
                                    limitDurationMillis = limitDurationMillis
                                )
                                requestCloseLimitEditor()
                            },
                            onDeleteLimit = { limitToDelete ->
                                handleDeleteLimitGroup(limitToDelete)
                                requestCloseLimitEditor()
                            }
                        )
                    }
                }
            }
        }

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
            val goalSlideState = remember { MutableTransitionState(false) }
            var isClosingGoalEditor by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { goalSlideState.targetState = true }
            LaunchedEffect(goalSlideState.currentState, goalSlideState.isIdle, isClosingGoalEditor) {
                if (isClosingGoalEditor && goalSlideState.isIdle && !goalSlideState.currentState) {
                    showGoalEditor = false
                    editingGoal = null
                }
            }
            val requestCloseGoalEditor: () -> Unit = {
                if (!isClosingGoalEditor) {
                    isClosingGoalEditor = true
                    goalSlideState.targetState = false
                }
            }

            Dialog(
                onDismissRequest = requestCloseGoalEditor,
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                val dialogView = LocalView.current
                SideEffect {
                    (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
                        WindowCompat.setDecorFitsSystemWindows(window, false)
                        window.setLayout(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.MATCH_PARENT
                        )
                        @Suppress("DEPRECATION")
                        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                        ViewCompat.requestApplyInsets(dialogView)
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visibleState = goalSlideState,
                        enter = slideInVertically(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
                            initialOffsetY = { fullHeight -> fullHeight }
                        ),
                        exit = slideOutVertically(
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                            targetOffsetY = { it }
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        GoalEditorScreen(
                            goalToEdit = editingGoal,
                            customCategories = customGoalCategories,
                            onAddCustomCategory = { newCat ->
                                goalRepository.addCustomCategory(newCat)
                            },
                            onDismiss = requestCloseGoalEditor,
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
                                requestCloseGoalEditor()
                            }
                        )
                    }
                }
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

        // ==========================================
        // 7b. LOCKED LIMIT INTERCEPT DIALOG
        // ==========================================
        interceptLockedLimit?.let { lockedLimit ->
            val usedMillis = lockedLimit.usedMillisFrom(appLimitUsageMap)
            LockedLimitGroupDialog(
                limit = lockedLimit,
                usedMillis = usedMillis,
                heartsRemaining = limitsHeartState.heartsRemaining,
                onDismiss = { interceptLockedLimit = null },
                onEmergencyUnlock = {
                    if (viewModel != null) {
                        viewModel.emergencyUnlockLimitGroup(lockedLimit)
                    } else {
                        blockRepository.consumeLimitsHeart()
                    }
                    interceptLockedLimit = null
                },
                onTemporaryUnlock = {
                    if (viewModel != null) {
                        viewModel.activateTemporaryBypassForGroup(lockedLimit)
                    } else {
                        lockedLimit.apps.forEach { blockRepository.activateTemporaryBypass(it) }
                    }
                    interceptLockedLimit = null
                }
            )
        }
    }
    } // end ProvideAnchoredMenuContainer
}

private fun executionTabIndex(tab: String): Int = when (tab) {
    "goals" -> 0
    "blocks" -> 1
    "limits" -> 2
    else -> 0
}

/**
 * Directional Curtain Cascade transition for Window 2 (Execution page):
 * Outgoing tab slides cleanly away in the opposite direction while fading out over 150ms.
 * Incoming tab uses `EnterTransition.None` because each item performs its own staggered
 * GPU-layer `translationX` / `alpha` / `scaleX` sweep via [curtainCascadeItem].
 */
@Composable
private fun ExecutionTabPageContent(
    activeTab: String,
    direction: Int,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit
) {
    AnimatedContent(
        targetState = activeTab,
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
        transitionSpec = {
            val forward = executionTabIndex(targetState) > executionTabIndex(initialState)
            val exitSign = if (forward) -1 else if (executionTabIndex(targetState) < executionTabIndex(initialState)) 1 else -direction
            val exitTransition = slideOutHorizontally(
                targetOffsetX = { fullWidth -> exitSign * (fullWidth * 0.12f).toInt() },
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
            ) + fadeOut(
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
            )
            (EnterTransition.None togetherWith exitTransition) using null
        },
        label = "execution_curtain_cascade_transition"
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
        accentedActivePill = true,
        tabTagProvider = { key -> "tab_$key" }
    )
}

@Composable
private fun GoogleAccountAvatarButton(
    isSignedIn: Boolean,
    isRefreshing: Boolean,
    userAvatarUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatarInteraction = remember { MutableInteractionSource() }
    val avatarPhysics = rememberLiquidJellyPhysics()
    val pulseAlpha by if (isRefreshing) {
        val transition = rememberInfiniteTransition(label = "avatar_sync_pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "avatar_dot_alpha"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val borderColor = if (isSignedIn) {
        AppTheme.accentAmber.copy(alpha = 0.42f)
    } else {
        AppTheme.cardBorder
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .zIndex(if (avatarPhysics.isElevated) 2f else 0f)
            .clickable(
                interactionSource = avatarInteraction,
                indication = null,
                onClick = onClick
            )
            .testTag("google_account_profile_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidPressBloom(
                    interactionSource = avatarInteraction,
                    shape = CircleShape,
                    expandAmount = 0.10f,
                    consumeDragInsideDetach = true,
                    externalPhysics = avatarPhysics
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.surfaceColor, CircleShape)
                    .border(1.dp, borderColor, CircleShape),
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
                            .liquidPressContentTint(
                                interactionSource = avatarInteraction,
                                physics = avatarPhysics
                            )
                    )
                }
            }

            if (isSignedIn) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 1.dp, y = 1.dp)
                        .size(9.dp)
                        .background(AppTheme.background, CircleShape)
                        .padding(1.dp)
                        .graphicsLayer { alpha = pulseAlpha }
                        .background(AppTheme.accentAmber, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun MultiSelectDeleteButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deleteInteraction = remember { MutableInteractionSource() }
    val deletePhysics = rememberLiquidJellyPhysics()

    Box(
        modifier = modifier
            .size(56.dp)
            .zIndex(if (deletePhysics.isElevated) 3f else 1f)
            .liquidPressBloom(
                interactionSource = deleteInteraction,
                shape = CircleShape,
                expandAmount = 0.08f,
                primaryGlowColor = SemanticRed,
                secondaryGlowColor = AppTheme.accentCoral,
                restingShadowIntensity = 0.28f,
                consumeDragInsideDetach = true,
                externalPhysics = deletePhysics
            )
            .background(
                color = if (AppTheme.isLight) Color(0xFFFFFFFF) else Color(0xFF18181B),
                shape = CircleShape
            )
            .border(
                width = 1.dp,
                color = SemanticRed.copy(alpha = 0.45f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = deleteInteraction,
                indication = null,
                onClick = onClick
            )
            .testTag("multi_select_delete_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Delete,
            contentDescription = "Delete Selected Blocks",
            tint = SemanticRed,
            modifier = Modifier
                .size(26.dp)
                .liquidPressContentTint(
                    interactionSource = deleteInteraction,
                    activeColor = SemanticRed,
                    physics = deletePhysics
                )
        )
    }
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
                            val deleteTaskPhysics = rememberLiquidJellyPhysics()
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .liquidPressBloom(
                                        interactionSource = deleteTaskInteraction,
                                        shape = CircleShape,
                                        expandAmount = 0.08f,
                                        primaryGlowColor = SemanticRed,
                                        consumeDragInsideDetach = true,
                                        externalPhysics = deleteTaskPhysics
                                    )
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
                                        .liquidPressContentTint(
                                            interactionSource = deleteTaskInteraction,
                                            activeColor = SemanticRed,
                                            physics = deleteTaskPhysics
                                        )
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
                        val cancelPhysics = rememberLiquidJellyPhysics()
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
                                    consumeDragInsideDetach = true,
                                    externalPhysics = cancelPhysics
                                )
                                .clickable(
                                    interactionSource = cancelInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.lightTick(view)
                                    onDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .liquidPressContentTint(
                                    interactionSource = cancelInteraction,
                                    physics = cancelPhysics
                                )
                                .testTag("modal_cancel_button")
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val saveInteraction = remember { MutableInteractionSource() }
                        val savePhysics = rememberLiquidJellyPhysics()
                        Box(
                            modifier = Modifier
                                .liquidPressBloom(
                                    interactionSource = saveInteraction,
                                    shape = CircleShape,
                                    expandAmount = 0.06f,
                                    consumeDragInsideDetach = true,
                                    externalPhysics = savePhysics
                                )
                                .background(AppTheme.primaryActionBg, CircleShape)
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
                                    activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral,
                                    physics = savePhysics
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

