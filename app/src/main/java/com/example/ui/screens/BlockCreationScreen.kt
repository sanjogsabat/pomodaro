package com.example.ui.screens

import android.graphics.drawable.ColorDrawable
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import com.example.haptics.TactileHaptics
import com.example.model.AppTimeGoal
import com.example.model.Block
import com.example.model.Goal
import com.example.ui.components.Ios26LiquidGlassSwitch
import com.example.ui.components.LiquidMotionSpecs
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.PrecisionRulerSlider
import com.example.ui.components.anchoredMenuBackdropBlur
import com.example.ui.components.liquidMotionEnergy
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.components.safeLiquidBlur
import com.example.ui.theme.AppTheme
import com.example.util.InstalledAppsManager
import com.example.util.getExactUsageMap
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import com.example.util.openOverlayPermissionSettings
import com.example.util.openUsageAccessSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private data class BlockQuickLogo(
    val key: String,
    val label: String
)

private data class BlockQuickPreset(
    val label: String,
    val iconKey: String,
    val colorArgb: Long? = null
)

private val QuickBlockLogos = listOf(
    BlockQuickLogo("meditation", "Meditation"),
    BlockQuickLogo("study", "Study"),
    BlockQuickLogo("work", "Work"),
    BlockQuickLogo("phone_off", "Social"),
    BlockQuickLogo("timer", "Focus"),
    BlockQuickLogo("walk", "Steps"),
    BlockQuickLogo("sleep", "Sleep")
)

private val QuickBlockPresets = listOf(
    BlockQuickPreset("Meditation", "meditation", 0xFF9D8DF1L),
    BlockQuickPreset("Study Mode", "study", 0xFF6CA8FFL),
    BlockQuickPreset("Deep Work", "work", 0xFFF79D65L),
    BlockQuickPreset("Social Break", "phone_off", 0xFFF07178L),
    BlockQuickPreset("Night Detox", "sleep", 0xFFC78BFFL),
    BlockQuickPreset("Workout", "fitness", 0xFF6EE7A0L)
)

/**
 * Redesigned 3-stage Block Creation & Editing Wizard matching GoalEditorScreen's shell,
 * inset handling, stepper, and selective liquid-glass physics.
 *
 * Stage 0: Name & Icon (strictly glow-only, zero stretch)
 * Stage 1: Restricted Apps (search + selected chips + matte installed apps list)
 * Stage 2: Unlock Conditions (3 switchable matte cards with PrecisionRulerSlider + presets)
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
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current

    // Edge-to-edge Dialog configuration (runs ONCE per view so recompositions never disrupt IME animations)
    LaunchedEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        window.setDimAmount(0f)
        window.setWindowAnimations(0)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        ViewCompat.requestApplyInsets(view)
    }

    val layoutDirection = LocalLayoutDirection.current
    val hostActivity = remember(context) { context.findHostActivity() }
    val rootInsets = remember(hostActivity, view) {
        val target = hostActivity?.window?.decorView ?: view
        ViewCompat.getRootWindowInsets(target)
    }
    val composeTopPad = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
    val composeNavBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val composeCutoutBottomPad = WindowInsets.displayCutout.asPaddingValues().calculateBottomPadding()
    val composeHorizontalInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val composeStartPad = composeHorizontalInsets.asPaddingValues().calculateStartPadding(layoutDirection)
    val composeEndPad = composeHorizontalInsets.asPaddingValues().calculateEndPadding(layoutDirection)

    val rootTopPad = with(density) {
        (rootInsets?.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout())?.top ?: 0).toDp()
    }
    val rootBottomPad = with(density) {
        (rootInsets?.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout())?.bottom ?: 0).toDp()
    }
    val rootStartPad = with(density) {
        (rootInsets?.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout())?.left ?: 0).toDp()
    }
    val rootEndPad = with(density) {
        (rootInsets?.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout())?.right ?: 0).toDp()
    }

    val topSafePadding = max(composeTopPad.value, rootTopPad.value).dp
    val bottomSafePadding = max(max(composeNavBottomPad.value, composeCutoutBottomPad.value), rootBottomPad.value).dp
    val extraTopDp = (rootTopPad - composeTopPad).coerceAtLeast(0.dp)
    val extraStartDp = (rootStartPad - composeStartPad).coerceAtLeast(0.dp)
    val extraEndDp = (rootEndPad - composeEndPad).coerceAtLeast(0.dp)

    val composeImeBottomPx = WindowInsets.ime.getBottom(density)
    val composeNavBottomPx = with(density) { max(composeNavBottomPad.value, composeCutoutBottomPad.value).dp.roundToPx() }
    val rootNavBottomPx = with(density) { rootBottomPad.roundToPx() }
    val navBottomPx = max(composeNavBottomPx, rootNavBottomPx)
    val keyboardThresholdPx = with(density) { 64.dp.toPx() }.roundToInt()

    var fallbackImePaddingPx by remember { mutableIntStateOf(0) }
    var externalImeVisible by remember { mutableStateOf(false) }
    var measuredImeBottomPx by remember { mutableIntStateOf(0) }
    var animatedCallbackImePx by remember { mutableIntStateOf(0) }
    var isStage2CustomInputFocused by remember { mutableStateOf(false) }

    fun sampleWindowImeMetrics(overrideAnimatedPx: Int? = null) {
        val targetDecorView = hostActivity?.window?.decorView ?: view.rootView
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val dialogRootView = dialogWindow?.decorView ?: view.rootView
        val visibleRect = android.graphics.Rect()
        val viewLoc = IntArray(2)

        val dialogRootInsets = ViewCompat.getRootWindowInsets(dialogRootView)
        val viewRootInsets = ViewCompat.getRootWindowInsets(view)
        val hostRootInsets = ViewCompat.getRootWindowInsets(targetDecorView)

        val isImeFlagVisible =
            dialogRootInsets?.isVisible(WindowInsetsCompat.Type.ime()) == true ||
                viewRootInsets?.isVisible(WindowInsetsCompat.Type.ime()) == true ||
                hostRootInsets?.isVisible(WindowInsetsCompat.Type.ime()) == true

        // If the OS already shrunk the Dialog window for SOFT_INPUT_ADJUST_RESIZE,
        // never add extra IME height on top (avoids a black gap above the keyboard).
        val isDialogAlreadyResizedByOs = targetDecorView.height > 0 &&
            dialogRootView.height > 0 &&
            (targetDecorView.height - dialogRootView.height) > (navBottomPx + keyboardThresholdPx)

        if (isDialogAlreadyResizedByOs) {
            externalImeVisible = isImeFlagVisible || composeImeBottomPx > 0
            measuredImeBottomPx = 0
            fallbackImePaddingPx = (rootNavBottomPx - max(composeNavBottomPx, composeImeBottomPx)).coerceAtLeast(0)
            return
        }

        val dialogImeInset = dialogRootInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
        val viewImeInset = viewRootInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
        val hostImeInset = hostRootInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0

        // Measure Dialog's own visible display frame first (handles non-resized Dialogs accurately)
        dialogRootView.getWindowVisibleDisplayFrame(visibleRect)
        dialogRootView.getLocationOnScreen(viewLoc)
        val dialogBottomOnScreen = viewLoc[1] + dialogRootView.height
        val rawDialogOverlap = (dialogBottomOnScreen - visibleRect.bottom).coerceAtLeast(0)
        val dialogFrameOverlapPx = if (rawDialogOverlap > navBottomPx + keyboardThresholdPx) rawDialogOverlap else 0

        // Also check host Activity visible display frame as secondary signal
        targetDecorView.getWindowVisibleDisplayFrame(visibleRect)
        val rawHostOverlap = (targetDecorView.height - visibleRect.bottom).coerceAtLeast(0)
        val hostFrameOverlapPx = if (rawHostOverlap > navBottomPx + keyboardThresholdPx) rawHostOverlap else 0

        val liveAnimPx = overrideAnimatedPx ?: animatedCallbackImePx
        val bestImePx = maxOf(
            composeImeBottomPx,
            liveAnimPx,
            dialogImeInset,
            viewImeInset,
            hostImeInset,
            dialogFrameOverlapPx,
            hostFrameOverlapPx
        )

        val composeBottomAppliedPx = max(composeNavBottomPx, composeImeBottomPx)
        val desiredBottomPx = maxOf(composeBottomAppliedPx, rootNavBottomPx, bestImePx)
        externalImeVisible = isImeFlagVisible || bestImePx > 0
        measuredImeBottomPx = bestImePx
        fallbackImePaddingPx = (desiredBottomPx - composeBottomAppliedPx).coerceAtLeast(0)
    }

    DisposableEffect(view, hostActivity, composeImeBottomPx, navBottomPx) {
        val targetDecorView = hostActivity?.window?.decorView ?: view.rootView
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val dialogRootView = dialogWindow?.decorView ?: view.rootView

        sampleWindowImeMetrics()

        val animationCallback = object : WindowInsetsAnimationCompat.Callback(
            DISPATCH_MODE_CONTINUE_ON_SUBTREE
        ) {
            override fun onProgress(
                insets: WindowInsetsCompat,
                runningAnimations: MutableList<WindowInsetsAnimationCompat>
            ): WindowInsetsCompat {
                val imePx = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                animatedCallbackImePx = imePx
                sampleWindowImeMetrics(overrideAnimatedPx = imePx)
                return insets
            }

            override fun onEnd(animation: WindowInsetsAnimationCompat) {
                if (animation.typeMask and WindowInsetsCompat.Type.ime() != 0) {
                    val settledImePx = ViewCompat.getRootWindowInsets(dialogRootView)
                        ?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
                    animatedCallbackImePx = settledImePx
                    sampleWindowImeMetrics(overrideAnimatedPx = settledImePx)
                }
            }
        }
        ViewCompat.setWindowInsetsAnimationCallback(dialogRootView, animationCallback)

        val layoutListener = ViewTreeObserver.OnGlobalLayoutListener { sampleWindowImeMetrics() }
        dialogRootView.viewTreeObserver.addOnGlobalLayoutListener(layoutListener)
        if (targetDecorView !== dialogRootView) {
            targetDecorView.viewTreeObserver.addOnGlobalLayoutListener(layoutListener)
        }
        onDispose {
            ViewCompat.setWindowInsetsAnimationCallback(dialogRootView, null)
            if (dialogRootView.viewTreeObserver.isAlive) {
                dialogRootView.viewTreeObserver.removeOnGlobalLayoutListener(layoutListener)
            }
            if (targetDecorView !== dialogRootView && targetDecorView.viewTreeObserver.isAlive) {
                targetDecorView.viewTreeObserver.removeOnGlobalLayoutListener(layoutListener)
            }
        }
    }

    // Short bounded poll right after tapping a custom numeric field catches IME heights on
    // Android 15/16 edge-to-edge Dialogs even if no layout/callback pass fired on open.
    LaunchedEffect(isStage2CustomInputFocused) {
        if (!isStage2CustomInputFocused) return@LaunchedEffect
        repeat(18) {
            sampleWindowImeMetrics()
            delay(70L)
        }
    }

    val imeBottomPx = max(composeImeBottomPx, measuredImeBottomPx)
    val hasRealIme = imeBottomPx > 0
    val imeVisible = hasRealIme || externalImeVisible
    val fallbackImeBottomDp = with(density) { fallbackImePaddingPx.toDp() }

    // Safety lift ONLY if an edge-to-edge Dialog still reports 0px IME after focus settles;
    // drops immediately to 0.dp the instant a real OS IME inset arrives (zero double-padding).
    var useUnreportedImeFallback by remember { mutableStateOf(false) }
    LaunchedEffect(isStage2CustomInputFocused, hasRealIme) {
        if (!isStage2CustomInputFocused || hasRealIme) {
            useUnreportedImeFallback = false
        } else {
            delay(220L)
            if (isStage2CustomInputFocused && !hasRealIme) {
                useUnreportedImeFallback = true
            }
        }
    }
    val effectiveImeActive = imeVisible || useUnreportedImeFallback

    val installedApps = remember { InstalledAppsManager.getInstalledApps(context) }
    val isEditing = blockToEdit != null

    // Existing goal extraction for edit mode
    val existingAppTime = remember(blockToEdit) { blockToEdit?.goals?.filterIsInstance<Goal.AppTime>()?.firstOrNull() }
    val existingFocus = remember(blockToEdit) { blockToEdit?.goals?.filterIsInstance<Goal.Focus>()?.firstOrNull() }
    val existingSteps = remember(blockToEdit) { blockToEdit?.goals?.filterIsInstance<Goal.Steps>()?.firstOrNull() }

    // Wizard navigation
    var currentStage by remember(blockToEdit) { mutableIntStateOf(0) }
    LaunchedEffect(currentStage) {
        if (currentStage != 2) {
            isStage2CustomInputFocused = false
        }
    }

    // Stage 0: Name, Logo, Color
    var blockName by remember(blockToEdit) { mutableStateOf(blockToEdit?.name ?: "") }
    var selectedIconKey by remember(blockToEdit) { mutableStateOf(blockToEdit?.iconKey) }
    var selectedIsEmoji by remember(blockToEdit) { mutableStateOf(blockToEdit?.isEmoji ?: false) }
    var selectedColorHex by remember(blockToEdit) { mutableStateOf(blockToEdit?.colorHex) }
    var showIconPickerSheet by remember { mutableStateOf(false) }

    val activeAccentColor = selectedColorHex?.let { Color(it) } ?: AppTheme.accentAmber

    // Stage 1: Restricted Apps
    var selectedRestrictedApps by remember(blockToEdit) {
        mutableStateOf(blockToEdit?.restrictedApps ?: emptyList())
    }
    var restrictedSearchQuery by remember { mutableStateOf("") }

    // Stage 2: Unlock Conditions
    var isAppTimeEnabled by remember(blockToEdit) { mutableStateOf(existingAppTime != null) }
    var appTimeMinutesInput by remember(blockToEdit) {
        mutableStateOf(existingAppTime?.targetMinutes?.toString() ?: "15")
    }
    var selectedAppTimePackage by remember(blockToEdit) {
        mutableStateOf(existingAppTime?.packageName ?: "")
    }

    var isFocusEnabled by remember(blockToEdit) { mutableStateOf(existingFocus != null) }
    var focusMinutesInput by remember(blockToEdit) {
        mutableStateOf(existingFocus?.targetMinutes?.toString() ?: "25")
    }

    var isStepsEnabled by remember(blockToEdit) { mutableStateOf(existingSteps != null) }
    var stepsTargetInput by remember(blockToEdit) {
        mutableStateOf(existingSteps?.targetSteps?.toString() ?: "5000")
    }

    var showTargetAppPicker by remember { mutableStateOf(false) }
    var targetAppAnchorBounds by remember { mutableStateOf(Rect.Zero) }
    var rootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val targetMorphOverlay = remember { Animatable(0f) }
    val targetMorphX = remember { Animatable(0f) }
    val targetMorphY = remember { Animatable(0f) }
    val editorScope = rememberCoroutineScope()
    var isTargetMorphClosing by remember { mutableStateOf(false) }

    val openTargetAppMorph: (Rect) -> Unit = { bounds ->
        targetAppAnchorBounds = bounds
        isTargetMorphClosing = false
        showTargetAppPicker = true
        editorScope.launch {
            launch { targetMorphOverlay.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
            launch { targetMorphX.animateTo(1f, LiquidMotionSpecs.CardOpenX) }
            launch { targetMorphY.animateTo(1f, LiquidMotionSpecs.CardOpenY) }
        }
    }

    val closeTargetAppMorph: (() -> Unit) -> Unit = { onClosed ->
        if (!isTargetMorphClosing && showTargetAppPicker) {
            isTargetMorphClosing = true
            editorScope.launch {
                val jobX = launch { targetMorphX.animateTo(0f, LiquidMotionSpecs.CardCloseX) }
                val jobY = launch { targetMorphY.animateTo(0f, LiquidMotionSpecs.CardCloseY) }
                val jobOv = launch { targetMorphOverlay.animateTo(0f, tween(220, easing = FastOutSlowInEasing)) }
                jobX.join()
                jobY.join()
                jobOv.join()
                showTargetAppPicker = false
                isTargetMorphClosing = false
                onClosed()
            }
        }
    }

    BackHandler {
        TactileHaptics.lightTick(view)
        focusManager.clearFocus()
        when {
            showTargetAppPicker -> closeTargetAppMorph {}
            currentStage > 0 -> currentStage -= 1
            else -> onDismiss()
        }
    }

    // Check whether at least one valid unlock condition is active
    val appTimeValid = isAppTimeEnabled &&
        (appTimeMinutesInput.toIntOrNull() ?: 0) > 0 &&
        selectedAppTimePackage.isNotBlank()
    val focusValid = isFocusEnabled && (focusMinutesInput.toIntOrNull() ?: 0) > 0
    val stepsValid = isStepsEnabled && (stepsTargetInput.toIntOrNull() ?: 0) > 0
    val canSave = blockName.isNotBlank() &&
        selectedRestrictedApps.isNotEmpty() &&
        (appTimeValid || focusValid || stepsValid)

    fun performSave() {
        if (!canSave) return
        TactileHaptics.doubleTick(view)

        val goalsList = mutableListOf<Goal>()
        val appTimeMins = appTimeMinutesInput.toIntOrNull()
        if (isAppTimeEnabled && appTimeMins != null && appTimeMins > 0 && selectedAppTimePackage.isNotBlank()) {
            val targetPkg = selectedAppTimePackage
            val isSameExistingApp = existingAppTime != null && existingAppTime.packageName == targetPkg
            val baselineToUse = if (isSameExistingApp) {
                existingAppTime!!.baselineAppTimeMillis
            } else {
                val startOfDay = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                try {
                    val exactUsage = getExactUsageMap(context, startOfDay, System.currentTimeMillis())
                    exactUsage[targetPkg] ?: 0L
                } catch (_: Exception) {
                    0L
                }
            }
            val currentMins = if (isSameExistingApp) existingAppTime!!.currentMinutes else 0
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
        if (isFocusEnabled && focusMins != null && focusMins > 0) {
            val currentMins = existingFocus?.currentMinutes ?: 0
            goalsList.add(
                Goal.Focus(
                    targetMinutes = focusMins,
                    currentMinutes = currentMins.coerceAtMost(focusMins)
                )
            )
        }
        val stepsTarget = stepsTargetInput.toIntOrNull()
        val hasStepsGoal = isStepsEnabled && stepsTarget != null && stepsTarget > 0
        if (hasStepsGoal) {
            val currentSteps = if (blockToEdit != null && existingSteps != null) {
                existingSteps.currentSteps.coerceAtMost(stepsTarget!!)
            } else {
                0
            }
            goalsList.add(
                Goal.Steps(
                    targetSteps = stepsTarget!!,
                    currentSteps = currentSteps
                )
            )
        }

        val freshStepBaseline = com.example.repository.BlockRepository.getInstance(context)
            .getFreshSensorSteps(maxAgeMillis = 5_000L)

        val resultBlock = blockToEdit?.copy(
            name = blockName.trim(),
            goals = goalsList,
            restrictedApps = selectedRestrictedApps,
            stepBaseline = when {
                !hasStepsGoal -> null
                existingSteps == null -> freshStepBaseline
                else -> blockToEdit.stepBaseline
            },
            iconKey = selectedIconKey,
            isEmoji = selectedIsEmoji,
            colorHex = selectedColorHex
        ) ?: Block(
            name = blockName.trim(),
            goals = goalsList,
            restrictedApps = selectedRestrictedApps,
            stepBaseline = if (hasStepsGoal) freshStepBaseline else null,
            iconKey = selectedIconKey,
            isEmoji = selectedIsEmoji,
            colorHex = selectedColorHex
        )

        if (resultBlock.isActive) {
            if (!hasOverlayPermission(context)) {
                openOverlayPermissionSettings(context)
            } else if (!hasUsageStatsPermission(context)) {
                openUsageAccessSettings(context)
            }
        }
        onSaveBlock(resultBlock)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.canvasColor)
            .onGloballyPositioned { rootCoordinates = it }
            .testTag("block_creation_screen")
    ) {
        val unreportedImeFallbackHeightDp = (maxHeight * 0.39f).coerceIn(288.dp, 356.dp)
        val animatedFallbackLiftDp by animateDpAsState(
            targetValue = if (useUnreportedImeFallback && !hasRealIme && isStage2CustomInputFocused) {
                unreportedImeFallbackHeightDp
            } else {
                0.dp
            },
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
            label = "stage2_unreported_ime_lift"
        )
        val composeBottomFallbackNavDp = (rootBottomPad - max(composeNavBottomPad.value, composeCutoutBottomPad.value).dp)
            .coerceAtLeast(0.dp)
        val totalExtraBottomDp = when {
            hasRealIme -> fallbackImeBottomDp
            animatedFallbackLiftDp > 0.dp -> animatedFallbackLiftDp
            else -> composeBottomFallbackNavDp
        }
        val footerDividerColor = if (AppTheme.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .anchoredMenuBackdropBlur(targetMorphOverlay.asState(), maxBlurDp = 7f)
                .windowInsetsPadding(composeHorizontalInsets)
                .padding(start = extraStartDp, end = extraEndDp)
        ) {
            // ==========================================
            // ZONE 1: PINNED TOP BAR + STEP PROGRESS
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppTheme.canvasColor)
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                    .padding(top = extraTopDp)
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (currentStage == 0) {
                    // Glow-only × on Stage 0
                    GlowOnlyCircleIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        glowColor = activeAccentColor,
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        testTag = "block_creation_close_button"
                    )
                } else {
                    MatteGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = {
                            focusManager.clearFocus()
                            currentStage -= 1
                        },
                        size = 40.dp,
                        iconSize = 20.dp,
                        tint = AppTheme.primaryText,
                        consumeDragInsideDetach = true
                    )
                }

                Text(
                    text = if (isEditing) "Edit Block" else "New Block",
                    color = AppTheme.accentAmberDeep,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isEditing && blockToEdit != null && onDeleteBlock != null) {
                        MatteGlassIconButton(
                            icon = Icons.Rounded.Delete,
                            contentDescription = "Delete Block",
                            onClick = { onDeleteBlock(blockToEdit) },
                            size = 40.dp,
                            iconSize = 18.dp,
                            tint = AppTheme.secondaryText,
                            consumeDragInsideDetach = true,
                            testTag = "block_delete_button"
                        )
                    }
                    if (currentStage > 0) {
                        MatteGlassIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Close",
                            onClick = onDismiss,
                            size = 40.dp,
                            iconSize = 18.dp,
                            tint = AppTheme.secondaryText,
                            consumeDragInsideDetach = true,
                            testTag = "block_creation_close_button"
                        )
                    } else if (!(isEditing && onDeleteBlock != null)) {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }
            }

            // ==========================================
            // UNIFIED 3-SEGMENT BAR + FIXED TOP-LEFT HEADER
            // ==========================================
            WizardProgressAndHeader(
                currentStage = currentStage,
                headers = remember {
                    listOf(
                        WizardStageHeader("Name & Icon", "Title, logo & theme color"),
                        WizardStageHeader("Restricted Apps", "Choose apps to lock"),
                        WizardStageHeader("Unlock Conditions", "Set tasks required to unlock")
                    )
                },
                accentColor = activeAccentColor
            )
            }

            // ==========================================
            // ZONE 2: FLEXIBLE MIDDLE CONTENT AREA (clipped)
            // ==========================================
            AnimatedContent(
                targetState = currentStage,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { w -> if (forward) w / 4 else -w / 4 } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { w -> if (forward) -w / 4 else w / 4 } +
                            fadeOut(tween(150)))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                label = "block_wizard_stage"
            ) { stage ->
                when (stage) {
                    0 -> Stage0NameAndIconContent(
                        blockName = blockName,
                        onNameChange = { if (it.length <= 40) blockName = it },
                        selectedIconKey = selectedIconKey,
                        selectedIsEmoji = selectedIsEmoji,
                        selectedColorHex = selectedColorHex,
                        activeAccentColor = activeAccentColor,
                        onSelectLogo = { key, emoji ->
                            selectedIconKey = key
                            selectedIsEmoji = emoji
                        },
                        onSelectColor = { hex ->
                            selectedColorHex = if (selectedColorHex == hex) null else hex
                        },
                        onApplyPreset = { preset ->
                            blockName = preset.label
                            selectedIconKey = preset.iconKey
                            selectedIsEmoji = false
                            preset.colorArgb?.let { selectedColorHex = it }
                        },
                        onOpenSeeAllIcons = { showIconPickerSheet = true }
                    )

                    1 -> Stage1RestrictedAppsContent(
                        installedApps = installedApps,
                        selectedPackages = selectedRestrictedApps,
                        searchQuery = restrictedSearchQuery,
                        onSearchQueryChange = { restrictedSearchQuery = it },
                        accentColor = activeAccentColor,
                        onToggleApp = { pkg ->
                            selectedRestrictedApps = if (selectedRestrictedApps.contains(pkg)) {
                                selectedRestrictedApps - pkg
                            } else {
                                selectedRestrictedApps + pkg
                            }
                        }
                    )

                    else -> Stage2UnlockConditionsContent(
                        activeAccentColor = activeAccentColor,
                        isAppTimeEnabled = isAppTimeEnabled,
                        onToggleAppTime = { enabled ->
                            isAppTimeEnabled = enabled
                            if (enabled && (appTimeMinutesInput.toIntOrNull() ?: 0) <= 0) {
                                appTimeMinutesInput = "15"
                            }
                        },
                        appTimeMinutesInput = appTimeMinutesInput,
                        onAppTimeMinutesChange = { appTimeMinutesInput = it },
                        selectedAppTimePackage = selectedAppTimePackage,
                        rootCoordinates = rootCoordinates,
                        isTargetPickerOpen = showTargetAppPicker,
                        onOpenTargetAppPicker = { bounds ->
                            focusManager.clearFocus()
                            openTargetAppMorph(bounds)
                        },
                        isFocusEnabled = isFocusEnabled,
                        onToggleFocus = { enabled ->
                            isFocusEnabled = enabled
                            if (enabled && (focusMinutesInput.toIntOrNull() ?: 0) <= 0) {
                                focusMinutesInput = "25"
                            }
                        },
                        focusMinutesInput = focusMinutesInput,
                        onFocusMinutesChange = { focusMinutesInput = it },
                        isStepsEnabled = isStepsEnabled,
                        onToggleSteps = { enabled ->
                            isStepsEnabled = enabled
                            if (enabled && (stepsTargetInput.toIntOrNull() ?: 0) <= 0) {
                                stepsTargetInput = "5000"
                            }
                        },
                        stepsTargetInput = stepsTargetInput,
                        onStepsTargetChange = { stepsTargetInput = it },
                        imeVisible = effectiveImeActive,
                        realImeVisible = imeVisible,
                        imeBottomPx = imeBottomPx,
                        onCustomInputFocusChanged = { focused ->
                            isStage2CustomInputFocused = focused
                        }
                    )
                }
            }

            // ==========================================
            // ZONE 3: PINNED INSET-SAFE BOTTOM CTA BAR (Always Visible)
            // ==========================================
            val accentAmber = AppTheme.accentAmber
            val stage0Enabled = blockName.isNotBlank()
            val stage1Enabled = selectedRestrictedApps.isNotEmpty()
            val isCtaEnabled = when (currentStage) {
                0 -> stage0Enabled
                1 -> stage1Enabled
                else -> canSave
            }
            val isStretchEnabled = currentStage > 0 && isCtaEnabled
            val ctaLabel = when (currentStage) {
                0 -> "Continue"
                1 -> {
                    val countLabel = if (selectedRestrictedApps.size == 1) "1 app" else "${selectedRestrictedApps.size} apps"
                    "Continue ($countLabel selected)"
                }
                else -> "Done"
            }
            val ctaInteraction = remember(currentStage) { MutableInteractionSource() }
            val ctaPhysics = rememberLiquidJellyPhysics()
            val ctaBrush = Brush.horizontalGradient(listOf(activeAccentColor, accentAmber))
            val ctaTextColor = if (isCtaEnabled) GoalCatalog.contrastingContentColor(activeAccentColor) else AppTheme.secondaryText
            val restrictedNames = remember(selectedRestrictedApps) {
                selectedRestrictedApps.map { InstalledAppsManager.getAppName(context, it) }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .background(AppTheme.canvasColor)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = totalExtraBottomDp)
            ) {
                HorizontalDivider(
                    color = footerDividerColor,
                    thickness = 1.dp
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentStage == 2 && !effectiveImeActive && !isStage2CustomInputFocused) {
                        Text(
                            text = "Blocks: ${restrictedNames.joinToString(", ").ifBlank { "None" }} · ${selectedRestrictedApps.size} ${if (selectedRestrictedApps.size == 1) "app" else "apps"}",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .zIndex(if (ctaPhysics.isElevated) 2f else 0f)
                            .liquidPressBloom(
                                interactionSource = ctaInteraction,
                                shape = CircleShape,
                                expandAmount = if (isStretchEnabled) 0.055f else 0f,
                                enableStretch = isStretchEnabled,
                                enabled = isCtaEnabled,
                                consumeDragInsideDetach = currentStage > 0,
                                primaryGlowColor = activeAccentColor,
                                secondaryGlowColor = accentAmber,
                                externalPhysics = ctaPhysics
                            )
                            .alpha(if (isCtaEnabled) 1f else 0.40f)
                            .then(
                                if (isCtaEnabled) {
                                    Modifier.background(ctaBrush, CircleShape)
                                } else {
                                    Modifier
                                        .background(AppTheme.recessedTrackColor, CircleShape)
                                        .border(1.dp, AppTheme.cardBorder, CircleShape)
                                }
                            )
                            .clickable(
                                enabled = isCtaEnabled,
                                interactionSource = ctaInteraction,
                                indication = null
                            ) {
                                when (currentStage) {
                                    0 -> {
                                        TactileHaptics.lightTick(view)
                                        focusManager.clearFocus()
                                        currentStage = 1
                                    }
                                    1 -> {
                                        TactileHaptics.lightTick(view)
                                        focusManager.clearFocus()
                                        currentStage = 2
                                    }
                                    else -> performSave()
                                }
                            }
                            .then(if (currentStage == 2) Modifier.testTag("block_done_button") else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ctaLabel,
                            color = ctaTextColor,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = if (currentStage == 1) TextStyle(fontFeatureSettings = "tnum") else TextStyle.Default,
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = ctaInteraction,
                                activeColor = ctaTextColor,
                                enabled = isCtaEnabled,
                                physics = ctaPhysics
                            )
                        )
                    }
                }
            }
        }

        // WWDC25-2 in-place Target App Morph Overlay (same frosted texture as 3-dot Edit/Delete popup)
        if (showTargetAppPicker) {
            TargetAppMorphOverlay(
                anchorBounds = targetAppAnchorBounds,
                installedApps = installedApps,
                selectedPackage = selectedAppTimePackage,
                accentColor = activeAccentColor,
                overlayProgress = targetMorphOverlay.asState(),
                xProgress = targetMorphX.asState(),
                yProgress = targetMorphY.asState(),
                topSafePadding = topSafePadding,
                bottomSafePadding = bottomSafePadding,
                onSelectPackage = { pkg ->
                    selectedAppTimePackage = pkg
                    closeTargetAppMorph {}
                },
                onDismiss = { closeTargetAppMorph {} }
            )
        }
    }

    if (showIconPickerSheet) {
        GoalIconPickerSheet(
            selectedIconKey = selectedIconKey ?: "meditation",
            selectedIsEmoji = selectedIsEmoji,
            selectedColor = activeAccentColor,
            onSelect = { key, isEmoji ->
                selectedIconKey = key
                selectedIsEmoji = isEmoji
            },
            onDismiss = { showIconPickerSheet = false }
        )
    }
}

@Composable
private fun GlowOnlyCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    glowColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val interaction = remember { MutableInteractionSource() }
    val physics = rememberLiquidJellyPhysics()
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidPressBloom(
                    interactionSource = interaction,
                    shape = CircleShape,
                    expandAmount = 0f,
                    enableStretch = false,
                    consumeDragInsideDetach = false,
                    primaryGlowColor = glowColor,
                    externalPhysics = physics
                )
                .background(AppTheme.topBarButtonBg, CircleShape)
                .border(1.dp, AppTheme.topBarButtonBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = AppTheme.secondaryText,
                modifier = Modifier
                    .size(19.dp)
                    .liquidPressContentTint(
                        interactionSource = interaction,
                        activeColor = glowColor,
                        physics = physics
                    )
            )
        }
    }
}

// =====================================================================
// STAGE 0: NAME & ICON (STRICTLY GLOW-ONLY — enableStretch = false)
// =====================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Stage0NameAndIconContent(
    blockName: String,
    onNameChange: (String) -> Unit,
    selectedIconKey: String?,
    selectedIsEmoji: Boolean,
    selectedColorHex: Long?,
    activeAccentColor: Color,
    onSelectLogo: (iconKey: String?, isEmoji: Boolean) -> Unit,
    onSelectColor: (Long) -> Unit,
    onApplyPreset: (BlockQuickPreset) -> Unit,
    onOpenSeeAllIcons: () -> Unit
) {
    val view = LocalView.current
    val accentAmber = AppTheme.accentAmber

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
            // NAME YOUR BLOCK input pill (identical to GoalEditorScreen)
            UnifiedNameInputPill(
                label = "NAME YOUR BLOCK",
                value = blockName,
                placeholder = "e.g. Deep Work, Social Break...",
                accentColor = activeAccentColor,
                testTag = "block_name_text_field",
                onValueChange = onNameChange
            )

            // SELECT LOGO (2x4 grid: 7 real icons + See All; re-tap selected logo to clear)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SELECT LOGO",
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Tap a selected logo again to show app icons",
                        color = AppTheme.secondaryText.copy(alpha = 0.78f),
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 12.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val row1 = QuickBlockLogos.take(4)
                    val row2 = QuickBlockLogos.drop(4)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row1.forEach { logo ->
                            val isSelected = !selectedIsEmoji && selectedIconKey == logo.key
                            UnifiedIconTile(
                                label = logo.label,
                                icon = GoalCatalog.vectorForKey(logo.key),
                                selected = isSelected,
                                accentColor = activeAccentColor,
                                onClick = {
                                    onSelectLogo(if (isSelected) null else logo.key, false)
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "block_logo_${logo.key}"
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row2.forEach { logo ->
                            val isSelected = !selectedIsEmoji && selectedIconKey == logo.key
                            UnifiedIconTile(
                                label = logo.label,
                                icon = GoalCatalog.vectorForKey(logo.key),
                                selected = isSelected,
                                accentColor = activeAccentColor,
                                onClick = {
                                    onSelectLogo(if (isSelected) null else logo.key, false)
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "block_logo_${logo.key}"
                            )
                        }
                        UnifiedIconTile(
                            label = "See All",
                            icon = Icons.Outlined.GridView,
                            selected = false,
                            accentColor = activeAccentColor,
                            onClick = onOpenSeeAllIcons,
                            modifier = Modifier.weight(1f),
                            testTag = "block_see_all_icons_button"
                        )
                    }
                }
            }

            // SELECT COLOR (14 swatches in balanced 2x7 grid matching GoalEditorScreen)
            UnifiedColorSwatchGrid(
                selectedColorHex = selectedColorHex,
                onSelectColor = onSelectColor,
                testTagPrefix = "block_color_"
            )

            // QUICK PRESETS
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "QUICK PRESETS",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickBlockPresets.forEach { preset ->
                        val isMatch = blockName.equals(preset.label, ignoreCase = true)
                        val chipInteraction = remember(preset.label) { MutableInteractionSource() }
                        val chipPhysics = rememberLiquidJellyPhysics()
                        val chipColor = preset.colorArgb?.let { Color(it) } ?: accentAmber
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.lightTick(view)
                                    onApplyPreset(preset)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(38.dp)
                                    .liquidPressBloom(
                                        interactionSource = chipInteraction,
                                        shape = CircleShape,
                                        expandAmount = 0f,
                                        enableStretch = false,
                                        consumeDragInsideDetach = false,
                                        primaryGlowColor = chipColor,
                                        glowRange = 18.dp,
                                        externalPhysics = chipPhysics
                                    )
                                    .background(
                                        color = if (isMatch) chipColor.copy(alpha = 0.16f) else AppTheme.surfaceColor,
                                        shape = CircleShape
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isMatch) chipColor.copy(alpha = 0.65f) else AppTheme.cardBorder,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = GoalCatalog.vectorForKey(preset.iconKey),
                                    contentDescription = null,
                                    tint = if (isMatch) chipColor else AppTheme.secondaryText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = preset.label,
                                    color = if (isMatch) AppTheme.primaryText else AppTheme.secondaryBodyText,
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.liquidPressContentTint(
                                        interactionSource = chipInteraction,
                                        activeColor = chipColor,
                                        physics = chipPhysics
                                    )
                                )
                            }
                        }
                    }
                }
            }

    }
}

// =====================================================================
// STAGE 1: RESTRICTED APPS
// =====================================================================
@Composable
private fun Stage1RestrictedAppsContent(
    installedApps: List<com.example.util.InstalledApp>,
    selectedPackages: List<String>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    accentColor: Color,
    onToggleApp: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    val filteredApps = remember(searchQuery, installedApps) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
            // Recessed search bar infused with restrained selectedColor tint
            MatteSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Search apps...",
                accentColor = accentColor,
                tintedStyle = true,
                testTag = "app_search_input"
            )

            // Compact horizontal selected-app chips strip (shown only when >= 1 selected)
            if (selectedPackages.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedPackages.forEach { pkg ->
                        val appName = remember(pkg) { InstalledAppsManager.getAppName(context, pkg) }
                        val appIcon = remember(pkg) { InstalledAppsManager.getAppIcon(context, pkg) }
                        val chipInteraction = remember(pkg) { MutableInteractionSource() }
                        val chipPhysics = rememberLiquidJellyPhysics()
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .zIndex(if (chipPhysics.isElevated) 2f else 0f)
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = null
                                ) {
                                    TactileHaptics.lightTick(view)
                                    onToggleApp(pkg)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(36.dp)
                                    .liquidPressBloom(
                                        interactionSource = chipInteraction,
                                        shape = CircleShape,
                                        expandAmount = 0.06f,
                                        enableStretch = true,
                                        consumeDragInsideDetach = false,
                                        primaryGlowColor = accentColor,
                                        glowRange = 18.dp,
                                        externalPhysics = chipPhysics
                                    )
                                    .background(accentColor.copy(alpha = 0.14f), CircleShape)
                                    .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                                    .padding(start = 8.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (appIcon != null) {
                                    Image(
                                        bitmap = appIcon,
                                        contentDescription = appName,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = appName,
                                    color = AppTheme.primaryText,
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove $appName",
                                    tint = accentColor.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .size(14.dp)
                                        .liquidPressContentTint(
                                            interactionSource = chipInteraction,
                                            activeColor = accentColor,
                                            physics = chipPhysics
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Matte-glass app list card container infused with restrained vertical theme tint
            // (NO liquidPressBloom on rows so scrolling never flashes orange)
            val isLight = AppTheme.isLight
            val listShape = RoundedCornerShape(22.dp)
            val listBaseColor = if (isLight) Color(0xFFF6F6FA) else Color(0xFF121216)
            val listTintBrush = remember(accentColor) {
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.11f),
                        accentColor.copy(alpha = 0.04f)
                    )
                )
            }
            val listBorderBrush = remember(accentColor) {
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.36f),
                        accentColor.copy(alpha = 0.14f)
                    )
                )
            }
            val rowSelectedBrush = remember(accentColor) {
                Brush.horizontalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.18f),
                        accentColor.copy(alpha = 0.09f)
                    )
                )
            }
            val rowDividerColor = accentColor.copy(alpha = 0.14f)
            val uncheckedBoxBorder = accentColor.copy(alpha = 0.32f)
            val iconBackingColor = accentColor.copy(alpha = 0.08f)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(listShape)
                    .background(listBaseColor)
                    .background(listTintBrush)
                    .border(1.dp, listBorderBrush, listShape)
            ) {
                if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No apps found",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                    ) {
                        itemsIndexed(
                            items = filteredApps,
                            key = { _, app -> app.packageName }
                        ) { index, app ->
                            val isSelected = selectedPackages.contains(app.packageName)
                            val rowFillAlpha by animateFloatAsState(
                                targetValue = if (isSelected) 1f else 0f,
                                animationSpec = tween(150),
                                label = "restricted_row_alpha_${app.packageName}"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        if (rowFillAlpha > 0.01f) {
                                            drawRect(
                                                brush = rowSelectedBrush,
                                                alpha = rowFillAlpha
                                            )
                                        }
                                    }
                                    .clickable(
                                        interactionSource = remember(app.packageName) { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        TactileHaptics.lightTick(view)
                                        onToggleApp(app.packageName)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(iconBackingColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (app.iconBitmap != null) {
                                        Image(
                                            bitmap = app.iconBitmap,
                                            contentDescription = app.name,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Apps,
                                            contentDescription = app.name,
                                            tint = accentColor.copy(alpha = 0.72f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = app.name,
                                    color = AppTheme.primaryText,
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                // Custom 22.dp rounded-square matte check badge
                                MatteCheckBadge(
                                    checked = isSelected,
                                    accentColor = accentColor,
                                    uncheckedBorderColor = uncheckedBoxBorder
                                )
                            }

                            if (index < filteredApps.lastIndex) {
                                HorizontalDivider(
                                    color = rowDividerColor,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
    }
}

// =====================================================================
// STAGE 2: UNLOCK CONDITIONS
// =====================================================================
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Stage2UnlockConditionsContent(
    activeAccentColor: Color,
    isAppTimeEnabled: Boolean,
    onToggleAppTime: (Boolean) -> Unit,
    appTimeMinutesInput: String,
    onAppTimeMinutesChange: (String) -> Unit,
    selectedAppTimePackage: String,
    rootCoordinates: LayoutCoordinates?,
    isTargetPickerOpen: Boolean,
    onOpenTargetAppPicker: (Rect) -> Unit,
    isFocusEnabled: Boolean,
    onToggleFocus: (Boolean) -> Unit,
    focusMinutesInput: String,
    onFocusMinutesChange: (String) -> Unit,
    isStepsEnabled: Boolean,
    onToggleSteps: (Boolean) -> Unit,
    stepsTargetInput: String,
    onStepsTargetChange: (String) -> Unit,
    imeVisible: Boolean,
    realImeVisible: Boolean,
    imeBottomPx: Int,
    onCustomInputFocusChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val accentAmber = AppTheme.accentAmber
    val isLight = AppTheme.isLight
    val stage2ScrollState = rememberScrollState()
    val stage2Scope = rememberCoroutineScope()
    var targetTileCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    var focusedGoalKey by remember { mutableStateOf<String?>(null) }
    var focusTriggerCount by remember { mutableIntStateOf(0) }
    var sawRealImeForCurrentFocus by remember(focusedGoalKey) { mutableStateOf(false) }
    val appTimeBringIntoViewRequester = remember { BringIntoViewRequester() }
    val focusBringIntoViewRequester = remember { BringIntoViewRequester() }
    val stepsBringIntoViewRequester = remember { BringIntoViewRequester() }
    val bottomClearancePx = with(density) { 28.dp.toPx() }
    val requestHeightPx = with(density) { 52.dp.toPx() } + bottomClearancePx

    LaunchedEffect(focusedGoalKey) {
        onCustomInputFocusChanged(focusedGoalKey != null)
    }

    LaunchedEffect(realImeVisible) {
        if (realImeVisible && focusedGoalKey != null) {
            sawRealImeForCurrentFocus = true
        } else if (!realImeVisible && sawRealImeForCurrentFocus && focusedGoalKey != null) {
            // Only clear automatically after the keyboard was genuinely observed open and then closed
            delay(160L)
            if (!realImeVisible) {
                focusedGoalKey = null
            }
        }
    }

    BackHandler(enabled = focusedGoalKey != null) {
        keyboardController?.hide()
        focusManager.clearFocus()
        focusedGoalKey = null
    }

    // Multi-pass bringIntoView + bottom scroll safeguard so App Time, Focus, and Steps custom inputs
    // always float cleanly above the numpad & floating live value bar.
    LaunchedEffect(focusedGoalKey, focusTriggerCount, imeBottomPx, imeVisible) {
        val activeKey = focusedGoalKey ?: return@LaunchedEffect
        val requester = when (activeKey) {
            "app_time_input" -> appTimeBringIntoViewRequester
            "focus_target_input" -> focusBringIntoViewRequester
            "steps_target_input" -> stepsBringIntoViewRequester
            else -> null
        } ?: return@LaunchedEffect

        val targetRect = Rect(0f, 0f, 1f, requestHeightPx)
        requester.bringIntoView(targetRect)
        delay(160L)
        requester.bringIntoView(targetRect)
        if (activeKey == "steps_target_input") {
            stage2ScrollState.animateScrollTo(stage2ScrollState.maxValue)
        }
        delay(220L)
        requester.bringIntoView(targetRect)
        if (activeKey == "steps_target_input") {
            stage2ScrollState.animateScrollTo(stage2ScrollState.maxValue)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(stage2ScrollState)
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = if (imeVisible) 56.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
            // CARD 1: App Time
            UnlockConditionCard(
                title = "App Time",
                subtitle = "Use a chosen app",
                icon = Icons.Default.HourglassEmpty,
                enabled = isAppTimeEnabled,
                onToggle = onToggleAppTime,
                accentColor = activeAccentColor,
                cardTestTag = "pill_app_time",
                backdropColor = if (isLight) Color(0xFFF4F4F6) else Color(0xFF121214)
            ) {
                val hasTargetApp = selectedAppTimePackage.isNotBlank()
                val targetName = remember(selectedAppTimePackage) {
                    if (hasTargetApp) InstalledAppsManager.getAppName(context, selectedAppTimePackage)
                    else "Select Target App"
                }
                val targetIcon = remember(selectedAppTimePackage) {
                    if (hasTargetApp) InstalledAppsManager.getAppIcon(context, selectedAppTimePackage)
                    else null
                }

                // Target App selector pill (captures root bounds & smoothly scrolls up before WWDC25-2 morph)
                val targetInteraction = remember { MutableInteractionSource() }
                val targetPhysics = rememberLiquidJellyPhysics()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isTargetPickerOpen) 0f else 1f)
                        .onGloballyPositioned { targetTileCoordinates = it }
                        .zIndex(if (targetPhysics.isElevated) 2f else 0f)
                        .liquidPressBloom(
                            interactionSource = targetInteraction,
                            shape = RoundedCornerShape(14.dp),
                            expandAmount = 0.045f,
                            enableStretch = true,
                            consumeDragInsideDetach = true,
                            primaryGlowColor = activeAccentColor,
                            shadowCornerRadius = 14.dp,
                            externalPhysics = targetPhysics
                        )
                        .background(AppTheme.recessedTrackColor.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            if (hasTargetApp) activeAccentColor.copy(alpha = 0.40f) else AppTheme.cardBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(
                            interactionSource = targetInteraction,
                            indication = null
                        ) {
                            TactileHaptics.lightTick(view)
                            stage2Scope.launch {
                                val root = rootCoordinates
                                val tile = targetTileCoordinates
                                if (root != null && tile != null && root.isAttached && tile.isAttached) {
                                    val initialBounds = root.localBoundingBoxOf(tile, clipBounds = false)
                                    val rootHeight = root.size.height.toFloat()
                                    if (rootHeight > 0f && initialBounds.bottom > rootHeight * 0.72f) {
                                        val scrollDelta = initialBounds.bottom - rootHeight * 0.56f
                                        stage2ScrollState.animateScrollBy(
                                            value = scrollDelta,
                                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                                        )
                                    }
                                    val freshRoot = rootCoordinates
                                    val freshTile = targetTileCoordinates
                                    val finalBounds = if (freshRoot != null && freshTile != null && freshRoot.isAttached && freshTile.isAttached) {
                                        freshRoot.localBoundingBoxOf(freshTile, clipBounds = false)
                                    } else {
                                        initialBounds
                                    }
                                    onOpenTargetAppPicker(finalBounds)
                                } else {
                                    onOpenTargetAppPicker(Rect.Zero)
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("target_app_selector_tile"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppTheme.iconBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (targetIcon != null) {
                                Image(
                                    bitmap = targetIcon,
                                    contentDescription = targetName,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = null,
                                    tint = activeAccentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = targetName,
                                color = if (hasTargetApp) AppTheme.primaryText else AppTheme.secondaryBodyText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.liquidPressContentTint(
                                    interactionSource = targetInteraction,
                                    activeColor = activeAccentColor,
                                    physics = targetPhysics
                                )
                            )
                            Text(
                                text = if (hasTargetApp) "Tap to change app" else "Required for App Time",
                                color = AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = AppTheme.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val appTimeInt = (appTimeMinutesInput.toIntOrNull() ?: 15).coerceIn(1, 120)
                PrecisionRulerSlider(
                    title = "Daily Quota",
                    value = appTimeInt,
                    unit = "min",
                    valueRange = 1..120,
                    accentActiveTip = true,
                    onValueChange = { onAppTimeMinutesChange(it.toString()) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                ConditionPresetAndInputRow(
                    presets = listOf(5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "60m"),
                    currentValue = appTimeMinutesInput,
                    unitSuffix = "min",
                    accentColor = activeAccentColor,
                    inputTestTag = "app_time_input",
                    bringIntoViewRequester = appTimeBringIntoViewRequester,
                    onFocusChanged = { focused ->
                        if (focused) {
                            focusedGoalKey = "app_time_input"
                            focusTriggerCount++
                        } else if (focusedGoalKey == "app_time_input") {
                            focusedGoalKey = null
                        }
                    },
                    onInputTapped = { focusTriggerCount++ },
                    onValueChange = onAppTimeMinutesChange
                )
            }

            // CARD 2: Focus
            UnlockConditionCard(
                title = "Focus",
                subtitle = "Complete Pomodoro focus",
                icon = Icons.Default.Schedule,
                enabled = isFocusEnabled,
                onToggle = onToggleFocus,
                accentColor = activeAccentColor,
                cardTestTag = "pill_focus",
                backdropColor = if (isLight) Color(0xFFF4F4F6) else Color(0xFF121214)
            ) {
                val focusInt = (focusMinutesInput.toIntOrNull() ?: 25).coerceIn(5, 180)
                PrecisionRulerSlider(
                    title = "Focus Target",
                    value = focusInt,
                    unit = "min",
                    valueRange = 5..180,
                    accentActiveTip = true,
                    onValueChange = { onFocusMinutesChange(it.toString()) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                ConditionPresetAndInputRow(
                    presets = listOf(15 to "15m", 25 to "25m", 45 to "45m", 60 to "60m", 90 to "90m"),
                    currentValue = focusMinutesInput,
                    unitSuffix = "min",
                    accentColor = activeAccentColor,
                    inputTestTag = "focus_target_input",
                    bringIntoViewRequester = focusBringIntoViewRequester,
                    onFocusChanged = { focused ->
                        if (focused) {
                            focusedGoalKey = "focus_target_input"
                            focusTriggerCount++
                        } else if (focusedGoalKey == "focus_target_input") {
                            focusedGoalKey = null
                        }
                    },
                    onInputTapped = { focusTriggerCount++ },
                    onValueChange = onFocusMinutesChange
                )
            }

            // CARD 3: Steps
            UnlockConditionCard(
                title = "Steps",
                subtitle = "Hit daily step target",
                icon = Icons.Default.DirectionsWalk,
                enabled = isStepsEnabled,
                onToggle = onToggleSteps,
                accentColor = activeAccentColor,
                cardTestTag = "pill_steps",
                backdropColor = if (isLight) Color(0xFFF4F4F6) else Color(0xFF121214)
            ) {
                val rawSteps = (stepsTargetInput.toIntOrNull() ?: 5000).coerceAtLeast(1000)
                val sliderStepsK = (rawSteps / 1000f).roundToInt().coerceIn(1, 20)
                PrecisionRulerSlider(
                    title = "Step Goal",
                    value = sliderStepsK,
                    unit = "k steps",
                    valueRange = 1..20,
                    tickCount = 20,
                    accentActiveTip = true,
                    onValueChange = { k -> onStepsTargetChange((k * 1000).toString()) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                ConditionPresetAndInputRow(
                    presets = listOf(2000 to "2k", 5000 to "5k", 8000 to "8k", 10000 to "10k"),
                    currentValue = stepsTargetInput,
                    unitSuffix = "steps",
                    accentColor = activeAccentColor,
                    inputTestTag = "steps_target_input",
                    bringIntoViewRequester = stepsBringIntoViewRequester,
                    onFocusChanged = { focused ->
                        if (focused) {
                            focusedGoalKey = "steps_target_input"
                            focusTriggerCount++
                        } else if (focusedGoalKey == "steps_target_input") {
                            focusedGoalKey = null
                        }
                    },
                    onInputTapped = { focusTriggerCount++ },
                    onValueChange = onStepsTargetChange
                )
            }

    }
}

@Composable
private fun UnlockConditionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    accentColor: Color,
    cardTestTag: String,
    backdropColor: Color,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    MatteGlassSurface(
        shape = RoundedCornerShape(22.dp),
        borderColor = if (enabled) accentColor.copy(alpha = 0.36f) else null,
        clipContent = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        TactileHaptics.lightTick(view)
                        onToggle(!enabled)
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = if (enabled) accentColor.copy(alpha = 0.16f) else AppTheme.iconBadgeBg,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (enabled) accentColor.copy(alpha = 0.40f) else AppTheme.cardBorder,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (enabled) accentColor else AppTheme.secondaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = title,
                            color = AppTheme.primaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = subtitle,
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Ios26LiquidGlassSwitch(
                    checked = enabled,
                    onCheckedChange = { checked ->
                        TactileHaptics.lightTick(view)
                        onToggle(checked)
                    },
                    backdropColor = backdropColor
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    HorizontalDivider(
                        color = AppTheme.hairlineDividerColor,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConditionPresetAndInputRow(
    presets: List<Pair<Int, String>>,
    currentValue: String,
    unitSuffix: String,
    accentColor: Color,
    inputTestTag: String,
    bringIntoViewRequester: BringIntoViewRequester,
    onFocusChanged: (Boolean) -> Unit,
    onInputTapped: () -> Unit = {},
    onValueChange: (String) -> Unit
) {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputFocusRequester = remember(inputTestTag) { FocusRequester() }
    val parsed = currentValue.toIntOrNull()
    var isInputFocused by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Preset pills (full resistant jelly physics)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (presetVal, label) ->
                val isSelected = parsed == presetVal
                val interaction = remember(label, inputTestTag) { MutableInteractionSource() }
                val physics = rememberLiquidJellyPhysics()
                val bg by animateColorAsState(
                    targetValue = if (isSelected) accentColor.copy(alpha = 0.18f) else AppTheme.recessedTrackColor.copy(alpha = 0.65f),
                    animationSpec = tween(150),
                    label = "cond_preset_bg_$label"
                )
                val border by animateColorAsState(
                    targetValue = if (isSelected) accentColor.copy(alpha = 0.78f) else AppTheme.hairlineDividerColor,
                    animationSpec = tween(150),
                    label = "cond_preset_border_$label"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .zIndex(if (physics.isElevated) 2f else 0f)
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) {
                            TactileHaptics.lightTick(view)
                            focusManager.clearFocus()
                            onValueChange(presetVal.toString())
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .liquidPressBloom(
                                interactionSource = interaction,
                                shape = CircleShape,
                                expandAmount = 0.08f,
                                enableStretch = true,
                                consumeDragInsideDetach = true,
                                primaryGlowColor = accentColor,
                                glowRange = 16.dp,
                                externalPhysics = physics
                            )
                            .background(bg, CircleShape)
                            .border(1.dp, border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) accentColor else AppTheme.secondaryBodyText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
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
        }

        // Exact numeric input pill (auto-slides above numpad on focus & every IME height update)
        val inputBorderColor by animateColorAsState(
            targetValue = if (isInputFocused) accentColor.copy(alpha = 0.65f) else AppTheme.hairlineDividerColor,
            animationSpec = tween(150),
            label = "cond_input_border_$inputTestTag"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .bringIntoViewRequester(bringIntoViewRequester)
                .background(AppTheme.recessedTrackColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .border(1.dp, inputBorderColor, RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = remember(inputTestTag) { MutableInteractionSource() },
                    indication = null
                ) {
                    inputFocusRequester.requestFocus()
                    onInputTapped()
                }
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Custom value",
                color = AppTheme.secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 12.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BasicTextField(
                    value = currentValue,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 6) {
                            onValueChange(input)
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        fontFeatureSettings = "tnum"
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        }
                    ),
                    modifier = Modifier
                        .width(72.dp)
                        .focusRequester(inputFocusRequester)
                        .onFocusChanged { state ->
                            isInputFocused = state.isFocused
                            onFocusChanged(state.isFocused)
                        }
                        .testTag(inputTestTag)
                )
                Text(
                    text = unitSuffix,
                    color = accentColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * WWDC25-2 Liquid Glass in-place morph overlay for Stage 2's Target App selector.
 * Expands from the exact Target App tile bounds via CardOpenX/Y into a centered frosted
 * matte-glass popup with the same texture as the 3-dot Edit/Delete popup.
 */
@Composable
private fun TargetAppMorphOverlay(
    anchorBounds: Rect,
    installedApps: List<com.example.util.InstalledApp>,
    selectedPackage: String,
    accentColor: Color,
    overlayProgress: androidx.compose.runtime.State<Float>,
    xProgress: androidx.compose.runtime.State<Float>,
    yProgress: androidx.compose.runtime.State<Float>,
    topSafePadding: androidx.compose.ui.unit.Dp,
    bottomSafePadding: androidx.compose.ui.unit.Dp,
    onSelectPackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val isLight = AppTheme.isLight

    var searchQuery by remember { mutableStateOf("") }
    val filteredApps = remember(searchQuery, installedApps) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    val hasTargetApp = selectedPackage.isNotBlank()
    val oldTileLabel = remember(selectedPackage) {
        if (hasTargetApp) InstalledAppsManager.getAppName(context, selectedPackage)
        else "Select Target App"
    }
    val oldTileIcon = remember(selectedPackage) {
        if (hasTargetApp) InstalledAppsManager.getAppIcon(context, selectedPackage)
        else null
    }

    val scrimMaxAlpha = if (isLight) 0.32f else 0.62f
    val cardBgColor = if (isLight) Color(0xF5FFFFFF) else Color(0xF218181D)
    val glassTop = AppTheme.glassBorderTopColor
    val glassBottom = AppTheme.glassBorderBottomColor
    val peakRim = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.34f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(30f)
    ) {
        val fullWidthPx = constraints.maxWidth.toFloat()
        val fullHeightPx = constraints.maxHeight.toFloat()
        val topSafePx = with(density) { topSafePadding.toPx() + 16.dp.toPx() }
        val bottomSafePx = with(density) { bottomSafePadding.toPx() + 16.dp.toPx() }

        // Dim scrim behind the morphing popup
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = overlayProgress.value.coerceIn(0f, 1f)
                    if (p > 0.004f) {
                        drawRect(color = Color.Black.copy(alpha = scrimMaxAlpha * p))
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    TactileHaptics.lightTick(view)
                    onDismiss()
                }
        )

        val expandedWidthPx = minOf(fullWidthPx * 0.90f, with(density) { 390.dp.toPx() })
        val maxExpandedHeightPx = (fullHeightPx - topSafePx - bottomSafePx).coerceAtLeast(with(density) { 260.dp.toPx() })
        val expandedHeightPx = minOf(with(density) { 460.dp.toPx() }, maxExpandedHeightPx)
        val expandedLeftPx = (fullWidthPx - expandedWidthPx) * 0.5f
        val expandedTopPx = (topSafePx + (fullHeightPx - topSafePx - bottomSafePx - expandedHeightPx) * 0.5f)
            .coerceIn(topSafePx, (fullHeightPx - bottomSafePx - expandedHeightPx).coerceAtLeast(topSafePx))

        val hasValidAnchor = anchorBounds.width > 10f && anchorBounds.height > 10f
        val startLeftPx = if (hasValidAnchor) anchorBounds.left else expandedLeftPx
        val startTopPx = if (hasValidAnchor) anchorBounds.top else expandedTopPx + with(density) { 24.dp.toPx() }
        val startWidthPx = if (hasValidAnchor) anchorBounds.width else expandedWidthPx * 0.9f
        val startHeightPx = if (hasValidAnchor) anchorBounds.height else with(density) { 56.dp.toPx() }

        val exRaw = xProgress.value
        val eyRaw = yProgress.value
        val exClamped = exRaw.coerceIn(0f, 1f)
        val eyClamped = eyRaw.coerceIn(0f, 1f)
        val rawMorphT = ((exClamped + eyClamped) * 0.5f).coerceIn(0f, 1f)

        val curLeftPx = lerp(startLeftPx, expandedLeftPx, exRaw)
        val curTopPx = lerp(startTopPx, expandedTopPx, eyRaw)
        val curWidthPx = lerp(startWidthPx, expandedWidthPx, exRaw).coerceAtLeast(with(density) { 48.dp.toPx() })
        val curHeightPx = lerp(startHeightPx, expandedHeightPx, eyRaw).coerceAtLeast(with(density) { 48.dp.toPx() })
        val curCornerDp = lerp(14f, 26f, rawMorphT).dp
        val curShape = RoundedCornerShape(curCornerDp)

        // Phase timings matching WWDC25-2 morph spec
        val oldExitT = (rawMorphT / 0.40f).coerceIn(0f, 1f)
        val newRevealT = ((rawMorphT - 0.35f) / 0.65f).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .offset { IntOffset(curLeftPx.roundToInt(), curTopPx.roundToInt()) }
                .size(
                    width = with(density) { curWidthPx.toDp() },
                    height = with(density) { curHeightPx.toDp() }
                )
                .background(
                    color = lerp(AppTheme.recessedTrackColor, cardBgColor, rawMorphT),
                    shape = curShape
                )
                .drawWithContent {
                    drawContent()
                    val energy = maxOf(
                        liquidMotionEnergy(exClamped),
                        liquidMotionEnergy(eyClamped),
                        (abs(exClamped - eyClamped) * 1.9f).coerceIn(0f, 1f)
                    ).coerceIn(0f, 1f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                lerp(glassTop, peakRim, energy),
                                lerp(glassBottom, peakRim.copy(alpha = 0.14f), energy)
                            )
                        ),
                        cornerRadius = CornerRadius(curCornerDp.toPx(), curCornerDp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                .clip(curShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* consume taps inside popup */ }
                )
                .testTag("target_app_morph_popup")
        ) {
            // Layer A: Old Target App tile label fading & blurring out in 0% -> 40%
            if (oldExitT < 0.995f) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeLiquidBlur((6f * oldExitT).dp)
                        .graphicsLayer {
                            alpha = 1f - oldExitT
                            val s = lerp(1f, 0.92f, oldExitT)
                            scaleX = s
                            scaleY = s
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppTheme.iconBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (oldTileIcon != null) {
                                Image(
                                    bitmap = oldTileIcon,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = oldTileLabel,
                                color = if (hasTargetApp) AppTheme.primaryText else AppTheme.secondaryBodyText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasTargetApp) "Tap to change app" else "Required for App Time",
                                color = AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = AppTheme.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Layer B: Searchable Select Target App popup emerging in 35% -> 100%
            if (newRevealT > 0.005f) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeLiquidBlur((6f * (1f - newRevealT)).dp)
                        .graphicsLayer {
                            alpha = newRevealT
                            val s = lerp(0.94f, 1f, newRevealT)
                            scaleX = s
                            scaleY = s
                        }
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Select Target App",
                            color = AppTheme.primaryText,
                            fontSize = 18.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                        MatteGlassIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Close target app picker",
                            onClick = onDismiss,
                            size = 36.dp,
                            iconSize = 17.dp,
                            tint = AppTheme.secondaryText,
                            consumeDragInsideDetach = false,
                            testTag = "target_app_picker_close_button"
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    MatteSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search apps...",
                        accentColor = accentColor,
                        testTag = "target_app_search_input"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filteredApps.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No apps found",
                                color = AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            itemsIndexed(
                                items = filteredApps,
                                key = { _, app -> app.packageName }
                            ) { idx, app ->
                                val isSelected = app.packageName == selectedPackage
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) accentColor.copy(alpha = 0.08f) else Color.Transparent)
                                        .clickable(
                                            interactionSource = remember(app.packageName) { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            TactileHaptics.lightTick(view)
                                            onSelectPackage(app.packageName)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(AppTheme.iconBadgeBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (app.iconBitmap != null) {
                                            Image(
                                                bitmap = app.iconBitmap,
                                                contentDescription = app.name,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Apps,
                                                contentDescription = app.name,
                                                tint = AppTheme.secondaryText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = app.name,
                                        color = AppTheme.primaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        MatteCheckBadge(checked = true, accentColor = accentColor)
                                    }
                                }
                                if (idx < filteredApps.lastIndex) {
                                    HorizontalDivider(
                                        color = AppTheme.hairlineDividerColor,
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 56.dp, end = 10.dp)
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

// =====================================================================
// SHARED MATTE HELPERS
// =====================================================================
internal data class WizardStageHeader(
    val title: String,
    val description: String
)

/**
 * Shared bar-only 3-segment progress indicator + fixed top-left rolling heading
 * and sequentially fading-down description used identically in BlockCreationScreen
 * and GoalEditorScreen.
 */
@Composable
internal fun WizardProgressAndHeader(
    currentStage: Int,
    headers: List<WizardStageHeader>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    canAdvancePastStageZero: Boolean = true,
    onSelectStage: ((Int) -> Unit)? = null
) {
    val activeBarFill = accentColor
    val completedBarFill = accentColor.copy(alpha = 0.62f)

    // Start at -1 so initial mount (Stage 0) performs the exact same vertical roll-in
    var displayStage by remember { mutableIntStateOf(-1) }
    LaunchedEffect(currentStage) {
        displayStage = currentStage
    }

    // Phase B: Description waits for heading roll (~250ms), then slowly fades down beneath it
    var showDescription by remember { mutableStateOf(false) }
    LaunchedEffect(currentStage) {
        showDescription = false
        delay(250L)
        showDescription = true
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 3 slim horizontal progress bars ONLY (zero labels beneath individual segments)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            headers.forEachIndexed { idx, _ ->
                val isActive = idx == currentStage
                val isCompleted = idx < currentStage
                val canTap = onSelectStage != null && (idx == 0 || canAdvancePastStageZero)
                val fillProgress by animateFloatAsState(
                    targetValue = if (idx <= currentStage) 1f else 0f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    label = "wizard_bar_fill_$idx"
                )
                val glowAlpha by animateFloatAsState(
                    targetValue = if (isActive) 1f else 0f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    label = "wizard_bar_glow_$idx"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (canTap) {
                                Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (idx != currentStage) onSelectStage?.invoke(idx)
                                    }
                                    .padding(vertical = 8.dp)
                            } else {
                                Modifier.padding(vertical = 4.dp)
                            }
                        )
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
                                        color = accentColor.copy(alpha = 0.24f * glowAlpha),
                                        topLeft = Offset(-padX, -padY),
                                        size = Size(size.width + padX * 2f, size.height + padY * 2f),
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = accentColor.copy(alpha = 0.40f * glowAlpha),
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
                }
            }
        }

        // Fixed Top-Left Header Slot (exact same coordinates on every sub-page)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp)
                .height(46.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Top
        ) {
            // Phase A: Heading — clipped vertical rolling slot transition
            Box(
                modifier = Modifier.clipToBounds(),
                contentAlignment = Alignment.CenterStart
            ) {
                AnimatedContent(
                    targetState = displayStage,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val enterOffset: (Int) -> Int = { if (forward) it else -it }
                        val exitOffset: (Int) -> Int = { if (forward) -it else it }
                        (slideInVertically(tween(240, easing = FastOutSlowInEasing), enterOffset) +
                            fadeIn(tween(200))) togetherWith
                            (slideOutVertically(tween(220, easing = FastOutSlowInEasing), exitOffset) +
                                fadeOut(tween(150))) using SizeTransform(clip = false)
                    },
                    label = "wizard_header_title_roll"
                ) { targetIdx ->
                    val title = headers.getOrNull(targetIdx)?.title.orEmpty()
                    Text(
                        text = title,
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Phase B: Description — waits for heading roll, then slowly fades down beneath it
            AnimatedVisibility(
                visible = showDescription,
                enter = fadeIn(tween(320, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(320, easing = FastOutSlowInEasing)) { -it / 2 },
                exit = fadeOut(tween(100))
            ) {
                val description = headers.getOrNull(currentStage)?.description.orEmpty()
                Text(
                    text = description,
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MatteSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    testTag: String,
    tintedStyle: Boolean = false
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    var isFocused by remember { mutableStateOf(false) }

    val baseBg = if (tintedStyle) {
        if (isLight) Color(0xFFF6F6FA) else Color(0xFF121216)
    } else {
        AppTheme.recessedTrackColor.copy(alpha = 0.78f)
    }
    val borderColor by animateColorAsState(
        targetValue = if (tintedStyle) {
            accentColor.copy(alpha = if (isFocused) 0.60f else 0.28f)
        } else {
            if (isFocused) accentColor.copy(alpha = 0.48f) else AppTheme.hairlineDividerColor
        },
        animationSpec = tween(160),
        label = "matte_search_border"
    )
    val searchIconTint = if (tintedStyle) accentColor.copy(alpha = 0.80f) else AppTheme.secondaryText
    val clearIconTint = if (tintedStyle) accentColor.copy(alpha = 0.72f) else AppTheme.secondaryText
    val searchShape = RoundedCornerShape(15.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(searchShape)
            .background(baseBg)
            .then(
                if (tintedStyle) {
                    Modifier.background(accentColor.copy(alpha = 0.08f))
                } else {
                    Modifier
                }
            )
            .border(1.dp, borderColor, searchShape)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = searchIconTint,
            modifier = Modifier.size(18.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = AppTheme.secondaryText.copy(alpha = 0.7f),
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.sp
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.sp
                ),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
                    .testTag(testTag)
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        TactileHaptics.lightTick(view)
                        onQueryChange("")
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = clearIconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MatteCheckBadge(
    checked: Boolean,
    accentColor: Color,
    uncheckedBorderColor: Color = AppTheme.secondaryText.copy(alpha = 0.48f)
) {
    val bg by animateColorAsState(
        targetValue = if (checked) accentColor else Color.Transparent,
        animationSpec = tween(150),
        label = "check_badge_bg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) accentColor else uncheckedBorderColor,
        animationSpec = tween(150),
        label = "check_badge_border"
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .background(bg, RoundedCornerShape(7.dp))
            .border(1.5.dp, border, RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = GoalCatalog.contrastingContentColor(accentColor),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Upgraded matte-glass app picker dialog with dim + blur backdrop, elastic CardOpenX/Y morph,
 * matte search bar, custom check badges (NO Material Checkbox), and glow-only scrollable rows.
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
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral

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
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    LiquidElasticDialogHost(
        isOpen = true,
        onRequestClose = onDismiss,
        onClosed = onDismiss
    ) { dismissSmoothly ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .testTag("app_selection_dialog")
        ) {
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
                    fontWeight = FontWeight.SemiBold
                )
                MatteGlassIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = { dismissSmoothly(onDismiss) },
                    size = 36.dp,
                    iconSize = 17.dp,
                    tint = AppTheme.secondaryText,
                    consumeDragInsideDetach = true
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            MatteSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search installed apps...",
                accentColor = accentAmber,
                testTag = "app_search_input"
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(
                    items = filteredApps,
                    key = { _, app -> app.packageName }
                ) { idx, app ->
                    val isSelected = selectedPackages.contains(app.packageName)
                    val rowInteraction = remember(app.packageName) { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidPressBloom(
                                interactionSource = rowInteraction,
                                shape = RoundedCornerShape(14.dp),
                                expandAmount = 0f,
                                enableStretch = false,
                                consumeDragInsideDetach = false,
                                primaryGlowColor = accentAmber,
                                glowRange = 16.dp
                            )
                            .background(
                                color = if (isSelected) accentAmber.copy(alpha = 0.12f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null
                            ) {
                                TactileHaptics.lightTick(view)
                                if (isMultiSelect) {
                                    selectedPackages = if (isSelected) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                } else {
                                    val picked = listOf(app.packageName)
                                    dismissSmoothly { onConfirm(picked) }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(AppTheme.iconBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                if (app.iconBitmap != null) {
                                    Image(
                                        bitmap = app.iconBitmap,
                                        contentDescription = app.name,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = app.name,
                                        tint = AppTheme.secondaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = app.name,
                                color = AppTheme.primaryText,
                                fontSize = 15.sp,
                                fontFamily = AppTheme.fontFamily,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isMultiSelect || isSelected) {
                            MatteCheckBadge(checked = isSelected, accentColor = accentAmber)
                        }
                    }

                    if (idx < filteredApps.lastIndex) {
                        HorizontalDivider(
                            color = AppTheme.hairlineDividerColor,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 56.dp, end = 10.dp)
                        )
                    }
                }
            }

            if (isMultiSelect) {
                Spacer(modifier = Modifier.height(16.dp))
                val doneInteraction = remember { MutableInteractionSource() }
                val donePhysics = rememberLiquidJellyPhysics()
                val ctaBrush = Brush.horizontalGradient(listOf(accentAmber, accentCoral))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .zIndex(if (donePhysics.isElevated) 2f else 0f)
                        .liquidPressBloom(
                            interactionSource = doneInteraction,
                            shape = CircleShape,
                            expandAmount = 0.055f,
                            enableStretch = true,
                            consumeDragInsideDetach = true,
                            primaryGlowColor = accentAmber,
                            secondaryGlowColor = accentCoral,
                            externalPhysics = donePhysics
                        )
                        .background(ctaBrush, CircleShape)
                        .clickable(
                            interactionSource = doneInteraction,
                            indication = null
                        ) {
                            TactileHaptics.doubleTick(view)
                            val confirmed = selectedPackages.toList()
                            dismissSmoothly { onConfirm(confirmed) }
                        }
                        .testTag("app_picker_done_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Done (${selectedPackages.size})",
                        color = Color(0xFF101012),
                        fontSize = 15.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.liquidPressContentTint(
                            interactionSource = doneInteraction,
                            activeColor = Color(0xFF101012),
                            physics = donePhysics
                        )
                    )
                }
            }
        }
    }
}
