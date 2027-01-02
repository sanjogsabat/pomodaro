package com.example.ui.screens

import android.graphics.drawable.ColorDrawable
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import com.example.haptics.TactileHaptics
import com.example.ui.components.MatteGlassIconButton
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.drawSignatureDockShadow
import com.example.ui.components.drawSignatureOuterGlow
import com.example.ui.components.liquidConservedScaleY
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.components.rememberLiquidJellyPhysics
import com.example.ui.theme.AppTheme
import com.example.util.InstalledApp
import com.example.util.InstalledAppsManager
import com.example.viewmodel.LimitUiModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

private data class LimitQuickLogo(
    val key: String,
    val label: String
)

private val QuickLimitLogos = listOf(
    LimitQuickLogo("hourglass", "Social"),
    LimitQuickLogo("study", "Study"),
    LimitQuickLogo("work", "Work"),
    LimitQuickLogo("gaming", "Gaming"),
    LimitQuickLogo("timer", "Focus"),
    LimitQuickLogo("walk", "Steps"),
    LimitQuickLogo("sleep", "Sleep")
)

private const val LimitSliderMinMinutes = 5
private const val LimitSliderMaxMinutes = 360
private const val LimitSliderStepMinutes = 5
private const val LimitMaxCustomMinutes = 23 * 60 + 59
private val LimitQuickPresetMinutes = listOf(15, 30, 45, 60, 120)
private val LimitQuickPresetLabels = listOf("15m", "30m", "45m", "1h", "2h")

/**
 * Window 2 — Phase 3: 2-Step Create / Edit Limit Workflow matching `BlockCreationScreen.kt`
 * in shell, edge-to-edge inset handling, progress stepper, transitions, and selective jelly physics.
 *
 * Stage 0: Name & Icon (title, 2×4 logo grid, 2×7 theme color picker)
 * Stage 1: Restricted Apps & Daily Time Limit (search, chips, 290dp matte app list, precision ruler & custom hr/min)
 */
@Composable
fun LimitCreationScreen(
    limitToEdit: LimitUiModel? = null,
    onDismiss: () -> Unit,
    onSaveLimit: (
        existingGroup: LimitUiModel?,
        name: String,
        iconKey: String?,
        isEmoji: Boolean,
        colorHex: Long?,
        apps: List<String>,
        limitDurationMillis: Long
    ) -> Unit,
    onDeleteLimit: ((LimitUiModel) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current

    // Edge-to-edge Dialog configuration (runs once per view so IME transitions stay fluid)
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
    var isStage1CustomInputFocused by remember { mutableStateOf(false) }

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

    LaunchedEffect(isStage1CustomInputFocused) {
        if (!isStage1CustomInputFocused) return@LaunchedEffect
        repeat(18) {
            sampleWindowImeMetrics()
            delay(70L)
        }
    }

    val imeBottomPx = max(composeImeBottomPx, measuredImeBottomPx)
    val hasRealIme = imeBottomPx > 0
    val imeVisible = hasRealIme || externalImeVisible
    val fallbackImeBottomDp = with(density) { fallbackImePaddingPx.toDp() }

    var useUnreportedImeFallback by remember { mutableStateOf(false) }
    LaunchedEffect(isStage1CustomInputFocused, hasRealIme) {
        if (!isStage1CustomInputFocused || hasRealIme) {
            useUnreportedImeFallback = false
        } else {
            delay(220L)
            if (isStage1CustomInputFocused && !hasRealIme) {
                useUnreportedImeFallback = true
            }
        }
    }
    val effectiveImeActive = imeVisible || useUnreportedImeFallback

    val installedApps = remember { InstalledAppsManager.getInstalledApps(context) }
    val isEditing = limitToEdit != null

    var currentStage by remember(limitToEdit) { mutableIntStateOf(0) }
    LaunchedEffect(currentStage) {
        if (currentStage != 1) {
            isStage1CustomInputFocused = false
        }
    }

    // Stage 0 state
    var limitName by remember(limitToEdit) { mutableStateOf(limitToEdit?.name ?: "") }
    var selectedIconKey by remember(limitToEdit) { mutableStateOf(limitToEdit?.iconKey ?: "hourglass") }
    var selectedIsEmoji by remember(limitToEdit) { mutableStateOf(limitToEdit?.isEmoji ?: false) }
    var selectedColorHex by remember(limitToEdit) { mutableStateOf(limitToEdit?.colorHex) }
    var showIconPickerSheet by remember { mutableStateOf(false) }

    val activeAccentColor = selectedColorHex?.let { Color(it) } ?: AppTheme.accentAmber

    // Stage 1 state
    var selectedApps by remember(limitToEdit) {
        mutableStateOf(limitToEdit?.apps?.take(1) ?: emptyList())
    }
    var searchQuery by remember { mutableStateOf("") }
    var dailyLimitMinutes by remember(limitToEdit) {
        val initialMins = ((limitToEdit?.limitDurationMillis ?: 3_600_000L) / 60_000L)
            .toInt()
            .coerceIn(1, LimitMaxCustomMinutes)
        mutableIntStateOf(if (limitToEdit != null) initialMins else 60)
    }

    BackHandler {
        TactileHaptics.lightTick(view)
        focusManager.clearFocus()
        if (currentStage > 0) {
            currentStage -= 1
        } else {
            onDismiss()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .testTag("limit_creation_screen")
    ) {
        val unreportedImeFallbackHeightDp = (maxHeight * 0.39f).coerceIn(288.dp, 356.dp)
        val animatedFallbackLiftDp by animateDpAsState(
            targetValue = if (useUnreportedImeFallback && !hasRealIme && isStage1CustomInputFocused) {
                unreportedImeFallbackHeightDp
            } else {
                0.dp
            },
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
            label = "limit_stage1_unreported_ime_lift"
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
                .windowInsetsPadding(composeHorizontalInsets)
                .padding(start = extraStartDp, end = extraEndDp)
        ) {
            // ==========================================
            // ZONE 1: PINNED TOP BAR + PROGRESS HEADER
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppTheme.background)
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
                    LimitGlowCircleIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        glowColor = activeAccentColor,
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        testTag = "limit_creation_close_button"
                    )
                } else {
                    MatteGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = {
                            focusManager.clearFocus()
                            currentStage = 0
                        },
                        size = 40.dp,
                        iconSize = 20.dp,
                        tint = AppTheme.primaryText,
                        consumeDragInsideDetach = true,
                        testTag = "limit_creation_back_button"
                    )
                }

                Text(
                    text = if (isEditing) "Edit Limit" else "Create Limit",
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
                    if (isEditing && limitToEdit != null && onDeleteLimit != null) {
                        MatteGlassIconButton(
                            icon = Icons.Rounded.Delete,
                            contentDescription = "Delete Limit",
                            onClick = { onDeleteLimit(limitToEdit) },
                            size = 40.dp,
                            iconSize = 18.dp,
                            tint = AppTheme.secondaryText,
                            consumeDragInsideDetach = true,
                            testTag = "limit_creation_delete_button"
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
                            testTag = "limit_creation_close_button"
                        )
                    } else if (!(isEditing && onDeleteLimit != null)) {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }
            }

            // ==========================================
            // 2-SEGMENT PROGRESS BAR + ROLLING HEADER
            // ==========================================
            WizardProgressAndHeader(
                currentStage = currentStage,
                headers = remember {
                    listOf(
                        WizardStageHeader("Name & Icon", "Title, logo & theme color"),
                        WizardStageHeader("Restricted Apps & Time Limit", "Choose apps and set daily limit duration")
                    )
                },
                accentColor = activeAccentColor,
                canAdvancePastStageZero = limitName.isNotBlank(),
                onSelectStage = { target ->
                    focusManager.clearFocus()
                    currentStage = target
                }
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
                label = "limit_wizard_stage"
            ) { stage ->
                if (stage == 0) {
                    LimitStage0NameAndIconContent(
                        limitName = limitName,
                        onNameChange = { if (it.length <= 40) limitName = it },
                        selectedIconKey = selectedIconKey,
                        selectedIsEmoji = selectedIsEmoji,
                        selectedColorHex = selectedColorHex,
                        activeAccentColor = activeAccentColor,
                        onSelectLogo = { key, isEmoji ->
                            selectedIconKey = key
                            selectedIsEmoji = isEmoji
                        },
                        onSelectColor = { hex ->
                            selectedColorHex = if (selectedColorHex == hex) null else hex
                        },
                        onOpenSeeAllIcons = { showIconPickerSheet = true }
                    )
                } else {
                    LimitStage1AppsAndSliderContent(
                        installedApps = installedApps,
                        selectedPackages = selectedApps,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        accentColor = activeAccentColor,
                        dailyLimitMinutes = dailyLimitMinutes,
                        onDailyLimitMinutesChange = { dailyLimitMinutes = it },
                        imeVisible = effectiveImeActive,
                        realImeVisible = imeVisible,
                        imeBottomPx = imeBottomPx,
                        onCustomInputFocusChanged = { focused ->
                            isStage1CustomInputFocused = focused
                        },
                        onToggleApp = { pkg ->
                            selectedApps = if (selectedApps.contains(pkg)) {
                                emptyList()
                            } else {
                                listOf(pkg)
                            }
                        }
                    )
                }
            }

            // ==========================================
            // ZONE 3: PINNED INSET-SAFE BOTTOM CTA BAR (Always Visible)
            // ==========================================
            val accentAmber = AppTheme.accentAmber
            val accentCoral = AppTheme.accentCoral
            val isContinueStep = currentStage == 0
            val canTriggerCta = if (isContinueStep) {
                limitName.isNotBlank()
            } else {
                limitName.isNotBlank() && selectedApps.isNotEmpty() && dailyLimitMinutes > 0
            }
            val countLabel = if (selectedApps.size == 1) "1 app" else "${selectedApps.size} apps"
            val ctaLabel = when {
                isContinueStep -> "Continue"
                isEditing && selectedApps.isNotEmpty() -> "Save Limit ($countLabel)"
                isEditing -> "Save Limit"
                selectedApps.isNotEmpty() -> "Create Limit ($countLabel)"
                else -> "Create Limit"
            }
            val ctaInteraction = remember(currentStage) { MutableInteractionSource() }
            val ctaPhysics = rememberLiquidJellyPhysics()
            val ctaBrush = Brush.horizontalGradient(listOf(accentAmber, accentCoral))
            val isStretchEnabled = !isContinueStep && canTriggerCta

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .background(AppTheme.background)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = totalExtraBottomDp)
            ) {
                HorizontalDivider(
                    color = footerDividerColor,
                    thickness = 1.dp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
                ) {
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
                                enabled = canTriggerCta,
                                consumeDragInsideDetach = !isContinueStep,
                                primaryGlowColor = accentAmber,
                                secondaryGlowColor = accentCoral,
                                externalPhysics = ctaPhysics
                            )
                            .alpha(if (canTriggerCta) 1f else 0.40f)
                            .then(
                                if (canTriggerCta) {
                                    Modifier.background(ctaBrush, CircleShape)
                                } else {
                                    Modifier
                                        .background(AppTheme.recessedTrackColor, CircleShape)
                                        .border(1.dp, AppTheme.cardBorder, CircleShape)
                                }
                            )
                            .clickable(
                                enabled = canTriggerCta,
                                interactionSource = ctaInteraction,
                                indication = null
                            ) {
                                if (isContinueStep) {
                                    TactileHaptics.lightTick(view)
                                    focusManager.clearFocus()
                                    currentStage = 1
                                } else {
                                    TactileHaptics.doubleTick(view)
                                    onSaveLimit(
                                        limitToEdit,
                                        limitName.trim(),
                                        selectedIconKey,
                                        selectedIsEmoji,
                                        selectedColorHex,
                                        selectedApps,
                                        dailyLimitMinutes.toLong() * 60_000L
                                    )
                                }
                            }
                            .testTag(if (isContinueStep) "limit_continue_button" else "limit_save_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ctaLabel,
                            color = if (canTriggerCta) Color(0xFF101012) else AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = if (isContinueStep) TextStyle.Default else TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.liquidPressContentTint(
                                interactionSource = ctaInteraction,
                                activeColor = if (canTriggerCta) Color(0xFF101012) else AppTheme.secondaryText,
                                enabled = canTriggerCta,
                                physics = ctaPhysics
                            )
                        )
                    }
                }
            }
        }
    }

    if (showIconPickerSheet) {
        GoalIconPickerSheet(
            selectedIconKey = selectedIconKey,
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

// =====================================================================
// STAGE 0: NAME, LOGO & THEME COLOR
// =====================================================================
@Composable
private fun LimitStage0NameAndIconContent(
    limitName: String,
    onNameChange: (String) -> Unit,
    selectedIconKey: String,
    selectedIsEmoji: Boolean,
    selectedColorHex: Long?,
    activeAccentColor: Color,
    onSelectLogo: (String, Boolean) -> Unit,
    onSelectColor: (Long) -> Unit,
    onOpenSeeAllIcons: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
            UnifiedNameInputPill(
                label = "NAME YOUR LIMIT",
                value = limitName,
                placeholder = "e.g., Social Media",
                accentColor = activeAccentColor,
                testTag = "limit_name_input",
                onValueChange = onNameChange,
                maxLength = 40
            )

            // 2×4 Logo Selector Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SELECT LOGO",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )

                val row1 = remember { QuickLimitLogos.take(4) }
                val row2 = remember { QuickLimitLogos.drop(4).take(3) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row1.forEach { logo ->
                        val isSelected = !selectedIsEmoji && selectedIconKey == logo.key
                        UnifiedIconTile(
                            label = logo.label,
                            icon = resolveLimitIconVector(logo.key),
                            selected = isSelected,
                            accentColor = activeAccentColor,
                            onClick = { onSelectLogo(logo.key, false) },
                            modifier = Modifier.weight(1f),
                            testTag = "limit_logo_${logo.key}"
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
                            icon = resolveLimitIconVector(logo.key),
                            selected = isSelected,
                            accentColor = activeAccentColor,
                            onClick = { onSelectLogo(logo.key, false) },
                            modifier = Modifier.weight(1f),
                            testTag = "limit_logo_${logo.key}"
                        )
                    }
                    UnifiedIconTile(
                        label = "See All",
                        icon = Icons.Outlined.GridView,
                        selected = false,
                        accentColor = activeAccentColor,
                        onClick = onOpenSeeAllIcons,
                        modifier = Modifier.weight(1f),
                        testTag = "limit_logo_see_all"
                    )
                }
            }

            UnifiedColorSwatchGrid(
                selectedColorHex = selectedColorHex,
                onSelectColor = onSelectColor,
                testTagPrefix = "limit_color_swatch_"
            )

    }
}

// =====================================================================
// STAGE 1: RESTRICTED APPS & DAILY TIME LIMIT SLIDER
// =====================================================================
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LimitStage1AppsAndSliderContent(
    installedApps: List<InstalledApp>,
    selectedPackages: List<String>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    accentColor: Color,
    dailyLimitMinutes: Int,
    onDailyLimitMinutesChange: (Int) -> Unit,
    imeVisible: Boolean,
    realImeVisible: Boolean,
    imeBottomPx: Int,
    onCustomInputFocusChanged: (Boolean) -> Unit,
    onToggleApp: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isLight = AppTheme.isLight

    val listState = rememberLazyListState()
    val customValueBringIntoViewRequester = remember { BringIntoViewRequester() }
    var isCustomFocused by remember { mutableStateOf(false) }
    var focusTriggerCount by remember { mutableIntStateOf(0) }
    var sawRealImeForCurrentFocus by remember(isCustomFocused) { mutableStateOf(false) }
    val bottomClearancePx = with(density) { 28.dp.toPx() }
    val requestHeightPx = with(density) { 52.dp.toPx() } + bottomClearancePx
    val dailyLimitItemIndex = if (selectedPackages.isNotEmpty()) 2 else 1

    LaunchedEffect(isCustomFocused) {
        onCustomInputFocusChanged(isCustomFocused)
    }

    LaunchedEffect(realImeVisible) {
        if (realImeVisible && isCustomFocused) {
            sawRealImeForCurrentFocus = true
        } else if (!realImeVisible && sawRealImeForCurrentFocus && isCustomFocused) {
            delay(160L)
            if (!realImeVisible) {
                isCustomFocused = false
            }
        }
    }

    BackHandler(enabled = isCustomFocused) {
        keyboardController?.hide()
        focusManager.clearFocus()
        isCustomFocused = false
    }

    // Multi-pass scroll + bringIntoView safeguard so Custom value hr/min inputs
    // always slide cleanly above the pinned Save CTA & numpad while typing.
    LaunchedEffect(isCustomFocused, focusTriggerCount, imeBottomPx, imeVisible) {
        if (!isCustomFocused) return@LaunchedEffect
        val targetRect = Rect(0f, 0f, 1f, requestHeightPx)
        listState.animateScrollToItem(dailyLimitItemIndex)
        customValueBringIntoViewRequester.bringIntoView(targetRect)
        delay(160L)
        listState.animateScrollToItem(dailyLimitItemIndex)
        customValueBringIntoViewRequester.bringIntoView(targetRect)
        delay(220L)
        customValueBringIntoViewRequester.bringIntoView(targetRect)
    }

    val filteredApps = remember(searchQuery, installedApps) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    // Matte-glass card palette for the virtualized app list (zero nested scroll)
    val listBaseColor = if (isLight) Color(0xFFF6F6FA) else Color(0xFF121216)
    val listTintColor = accentColor.copy(alpha = 0.075f)
    val listBorderColor = accentColor.copy(alpha = 0.28f)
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

    // Single LazyColumn directly inside the weight(1f) middle area (no verticalScroll wrapper).
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 6.dp,
            bottom = if (imeVisible) 56.dp else 24.dp
        )
    ) {
        item(key = "limit_search_bar") {
            LimitMatteSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Search apps...",
                accentColor = accentColor,
                testTag = "limit_app_search_input"
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (selectedPackages.isNotEmpty()) {
            item(key = "limit_selected_chips") {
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
                                    .height(34.dp)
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
                                            .size(18.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = appName,
                                    color = AppTheme.primaryText,
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove $appName",
                                    tint = accentColor.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .size(13.dp)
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
                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        // Daily Limit Card placed above the app list so it is always immediately accessible on small phones
        item(key = "limit_daily_slider_section") {
            DailyLimitSliderSection(
                minutes = dailyLimitMinutes,
                accentColor = accentColor,
                bringIntoViewRequester = customValueBringIntoViewRequester,
                onCustomFocusChanged = { focused ->
                    isCustomFocused = focused
                    if (focused) {
                        focusTriggerCount++
                    }
                },
                onCustomInputTapped = {
                    focusTriggerCount++
                },
                onMinutesChange = onDailyLimitMinutesChange
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (filteredApps.isEmpty()) {
            item(key = "limit_apps_empty") {
                val emptyShape = RoundedCornerShape(22.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(emptyShape)
                        .background(listBaseColor)
                        .background(listTintColor)
                        .border(1.dp, listBorderColor, emptyShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No apps found",
                        color = AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            itemsIndexed(
                items = filteredApps,
                key = { _, app -> app.packageName }
            ) { index, app ->
                val isFirst = index == 0
                val isLast = index == filteredApps.lastIndex
                val rowShape = RoundedCornerShape(
                    topStart = if (isFirst) 22.dp else 0.dp,
                    topEnd = if (isFirst) 22.dp else 0.dp,
                    bottomStart = if (isLast) 22.dp else 0.dp,
                    bottomEnd = if (isLast) 22.dp else 0.dp
                )
                val isSelected = selectedPackages.contains(app.packageName)
                val rowFillAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = tween(150),
                    label = "limit_row_alpha_${app.packageName}"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(listBaseColor)
                        .background(listTintColor)
                        .drawWithContent {
                            drawContent()
                            val strokePx = 1.dp.toPx()
                            val halfStroke = strokePx * 0.5f
                            val radiusPx = 22.dp.toPx()
                            when {
                                isFirst && isLast -> {
                                    drawRoundRect(
                                        color = listBorderColor,
                                        topLeft = Offset(halfStroke, halfStroke),
                                        size = Size(size.width - strokePx, size.height - strokePx),
                                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                                        style = Stroke(width = strokePx)
                                    )
                                }
                                isFirst -> {
                                    clipRect(bottom = size.height) {
                                        drawRoundRect(
                                            color = listBorderColor,
                                            topLeft = Offset(halfStroke, halfStroke),
                                            size = Size(size.width - strokePx, size.height + radiusPx),
                                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                                            style = Stroke(width = strokePx)
                                        )
                                    }
                                }
                                isLast -> {
                                    clipRect(top = 0f) {
                                        drawRoundRect(
                                            color = listBorderColor,
                                            topLeft = Offset(halfStroke, -radiusPx),
                                            size = Size(size.width - strokePx, size.height + radiusPx - halfStroke),
                                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                                            style = Stroke(width = strokePx)
                                        )
                                    }
                                }
                                else -> {
                                    drawLine(
                                        color = listBorderColor,
                                        start = Offset(halfStroke, 0f),
                                        end = Offset(halfStroke, size.height),
                                        strokeWidth = strokePx
                                    )
                                    drawLine(
                                        color = listBorderColor,
                                        start = Offset(size.width - halfStroke, 0f),
                                        end = Offset(size.width - halfStroke, size.height),
                                        strokeWidth = strokePx
                                    )
                                }
                            }
                        }
                ) {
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
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = if (isFirst) 14.dp else 10.dp,
                                bottom = if (isLast) 14.dp else 10.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconBackingColor),
                            contentAlignment = Alignment.Center
                        ) {
                            if (app.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap,
                                    contentDescription = app.name,
                                    modifier = Modifier
                                        .size(30.dp)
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
                            fontSize = 14.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        LimitMatteCheckBadge(
                            checked = isSelected,
                            accentColor = accentColor,
                            uncheckedBorderColor = uncheckedBoxBorder
                        )
                    }

                    if (!isLast) {
                        HorizontalDivider(
                            color = rowDividerColor,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 64.dp, end = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact `Daily Limit` MatteGlassSurface card matching `BlockCreationScreen.kt` Stage 3:
 * 1. Compact header row (`"Daily Limit"` left, live formatted duration readout right).
 * 2. Vertical-needle `PrecisionRulerSlider` track (`5..360` minutes in `5m` steps) with
 *    calibrated cosine-falloff ticks and `selectedColor → AppTheme.accentAmber` active gradient.
 * 3. 5 Quick-preset chips (`15m`, `30m`, `45m`, `1h`, `2h`).
 * 4. Recessed `Custom value` box with inline numeric hours (`0..23`) and minutes (`0..59`) fields
 *    synced two-way without cursor fighting and hooked to `BringIntoViewRequester`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DailyLimitSliderSection(
    minutes: Int,
    accentColor: Color,
    bringIntoViewRequester: BringIntoViewRequester,
    onCustomFocusChanged: (Boolean) -> Unit,
    onCustomInputTapped: () -> Unit,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val readoutColor = if (isLight && accentColor == accentAmber) AppTheme.accentAmberDeep else accentColor

    val hoursFocusRequester = remember { FocusRequester() }
    val minutesFocusRequester = remember { FocusRequester() }
    var isHoursFocused by remember { mutableStateOf(false) }
    var isMinutesFocused by remember { mutableStateOf(false) }
    val isCustomFocused = isHoursFocused || isMinutesFocused

    var hoursText by remember { mutableStateOf((minutes / 60).coerceIn(0, 23).toString()) }
    var minsText by remember { mutableStateOf((minutes % 60).coerceIn(0, 59).toString().padStart(2, '0')) }

    // Sync hr/min fields from external slider or preset changes only when neither field is focused
    LaunchedEffect(minutes, isCustomFocused) {
        if (!isCustomFocused) {
            hoursText = (minutes / 60).coerceIn(0, 23).toString()
            minsText = (minutes % 60).coerceIn(0, 59).toString().padStart(2, '0')
        }
    }

    LaunchedEffect(isCustomFocused) {
        onCustomFocusChanged(isCustomFocused)
    }

    val formattedDuration = remember(minutes) {
        formatLimitDurationMinutes(minutes, padMinutesWhenHours = true)
    }

    // Clamp only the visual slider step to 5..360m (5m steps) while custom input supports 0..23h 59m
    val minStep = LimitSliderMinMinutes / LimitSliderStepMinutes // 1
    val maxStep = LimitSliderMaxMinutes / LimitSliderStepMinutes // 72
    val clampedSliderStep = ((minutes.coerceIn(LimitSliderMinMinutes, LimitSliderMaxMinutes)) / LimitSliderStepMinutes.toFloat())
        .roundToInt()
        .coerceIn(minStep, maxStep)

    MatteGlassSurface(
        shape = RoundedCornerShape(22.dp),
        borderColor = accentColor.copy(alpha = 0.36f),
        clipContent = false,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // 1. Compact Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily Limit",
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formattedDuration,
                    color = readoutColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.testTag("limit_slider_readout")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Vertical-Needle PrecisionRulerSlider Track (5..360m in 5m steps)
            DailyLimitPrecisionRulerTrack(
                stepValue = clampedSliderStep,
                stepRange = minStep..maxStep,
                accentColor = accentColor,
                onStepChange = { step ->
                    focusManager.clearFocus()
                    val newMinutes = (step * LimitSliderStepMinutes)
                        .coerceIn(LimitSliderMinMinutes, LimitSliderMaxMinutes)
                    TactileHaptics.lightTick(view)
                    onMinutesChange(newMinutes)
                },
                testTag = "limit_duration_slider"
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Quick-Preset Chips Row: 15m | 30m | 45m | 1h | 2h
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LimitQuickPresetMinutes.forEachIndexed { idx, presetMins ->
                    val label = LimitQuickPresetLabels[idx]
                    val isSelected = minutes == presetMins
                    val interaction = remember(presetMins) { MutableInteractionSource() }
                    val physics = rememberLiquidJellyPhysics()
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) accentColor.copy(alpha = 0.14f) else AppTheme.recessedTrackColor.copy(alpha = 0.65f),
                        animationSpec = tween(150, easing = FastOutSlowInEasing),
                        label = "limit_preset_bg_$presetMins"
                    )
                    val border by animateColorAsState(
                        targetValue = if (isSelected) accentColor else AppTheme.hairlineDividerColor,
                        animationSpec = tween(150, easing = FastOutSlowInEasing),
                        label = "limit_preset_border_$presetMins"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) readoutColor else AppTheme.secondaryBodyText,
                        animationSpec = tween(150, easing = FastOutSlowInEasing),
                        label = "limit_preset_text_$presetMins"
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
                                onMinutesChange(presetMins)
                            }
                            .testTag("limit_preset_${label}"),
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
                                    primaryGlowColor = accentColor,
                                    secondaryGlowColor = accentAmber,
                                    enableStretch = true,
                                    consumeDragInsideDetach = true,
                                    glowRange = 16.dp,
                                    externalPhysics = physics
                                )
                                .background(bg, CircleShape)
                                .border(1.dp, border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = textColor,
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

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Recessed Custom Value Box (inline Hours & Minutes numeric inputs)
            val inputBorderColor by animateColorAsState(
                targetValue = if (isCustomFocused) accentColor.copy(alpha = 0.65f) else AppTheme.hairlineDividerColor,
                animationSpec = tween(150),
                label = "limit_custom_input_border"
            )
            val unitLabelColor = if (isLight && accentColor == accentAmber) AppTheme.accentAmberDeep else accentColor

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .bringIntoViewRequester(bringIntoViewRequester)
                    .background(AppTheme.recessedTrackColor, RoundedCornerShape(14.dp))
                    .border(1.dp, inputBorderColor, RoundedCornerShape(14.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        hoursFocusRequester.requestFocus()
                        onCustomInputTapped()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("limit_custom_value_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Custom value",
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 13.5.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Hours input (0..23, max 2 digits)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            hoursFocusRequester.requestFocus()
                            onCustomInputTapped()
                        }
                    ) {
                        BasicTextField(
                            value = hoursText,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 2) {
                                    val parsedH = if (input.isEmpty()) 0 else input.toIntOrNull()
                                    if (parsedH != null && parsedH in 0..23) {
                                        hoursText = input
                                        val m = (minsText.toIntOrNull() ?: 0).coerceIn(0, 59)
                                        onMinutesChange((parsedH * 60 + m).coerceAtLeast(0))
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = AppTheme.primaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 15.sp,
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
                                .width(32.dp)
                                .focusRequester(hoursFocusRequester)
                                .onFocusChanged { state ->
                                    isHoursFocused = state.isFocused
                                }
                                .testTag("limit_custom_hours_input")
                        )
                        Text(
                            text = "hr",
                            color = unitLabelColor,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Minutes input (0..59, max 2 digits)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            minutesFocusRequester.requestFocus()
                            onCustomInputTapped()
                        }
                    ) {
                        BasicTextField(
                            value = minsText,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 2) {
                                    val parsedM = if (input.isEmpty()) 0 else input.toIntOrNull()
                                    if (parsedM != null && parsedM in 0..59) {
                                        minsText = input
                                        val h = (hoursText.toIntOrNull() ?: 0).coerceIn(0, 23)
                                        onMinutesChange((h * 60 + parsedM).coerceAtLeast(0))
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = AppTheme.primaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 15.sp,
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
                                .width(32.dp)
                                .focusRequester(minutesFocusRequester)
                                .onFocusChanged { state ->
                                    isMinutesFocused = state.isFocused
                                }
                                .testTag("limit_custom_minutes_input")
                        )
                        Text(
                            text = "min",
                            color = unitLabelColor,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * Exact visual & tactile match for `PrecisionRulerSlider` (`MatteGlassComponents.kt`):
 * thin 6dp matte track, calibrated cosine-falloff vertical tick marks underneath,
 * active `selectedColor → AppTheme.accentAmber` gradient fill, and crisp 4dp × 22dp
 * vertical pill/needle thumb with elastic rebound and amber glow.
 */
@Composable
private fun DailyLimitPrecisionRulerTrack(
    stepValue: Int,
    stepRange: IntRange,
    accentColor: Color,
    onStepChange: (Int) -> Unit,
    tickCount: Int = 28,
    testTag: String = ""
) {
    val minVal = stepRange.first.toFloat()
    val maxVal = stepRange.last.toFloat()
    val span = (maxVal - minVal).coerceAtLeast(1f)
    val targetFraction = ((stepValue - minVal) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var isTouching by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(targetFraction) }
    var previousInt by remember(stepValue) { mutableIntStateOf(stepValue) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val tapGlow = remember { Animatable(0f) }

    val displayFraction by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else targetFraction,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.9f, stiffness = 1200f)
        } else {
            spring(dampingRatio = 0.8f, stiffness = 460f)
        },
        label = "limit_ruler_fraction"
    )
    val isActiveTouch = isDragging || isTouching
    val dragGlow by animateFloatAsState(
        targetValue = if (isActiveTouch) 1f else 0f,
        animationSpec = if (isActiveTouch) {
            tween(durationMillis = 80, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 260, easing = FastOutSlowInEasing)
        },
        label = "limit_ruler_drag_glow"
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = if (isActiveTouch) 1.14f else 1.0f,
        animationSpec = if (isActiveTouch) {
            spring(dampingRatio = 0.65f, stiffness = 500f)
        } else {
            spring(dampingRatio = 0.52f, stiffness = 420f)
        },
        label = "limit_ruler_thumb_scale_y"
    )
    val thumbScaleX = liquidConservedScaleY(thumbScaleY, strength = 0.85f)

    val density = LocalDensity.current
    val radiusPx = with(density) { 36.dp.toPx() }
    val thumbHalfWPx = with(density) { 2.dp.toPx() }

    val isLight = AppTheme.isLight
    val trackInactive = AppTheme.recessedTrackColor
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val fillEndColor = if (accentColor == accentAmber) accentCoral else accentAmber
    val tickMuted = AppTheme.mutedTickColor
    val tickBright = AppTheme.primaryText
    val thumbColor = AppTheme.primaryText
    val activeGlowBrush = remember(isLight, accentColor, accentAmber) {
        Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isLight) 0.30f else 0.44f),
                accentAmber.copy(alpha = if (isLight) 0.15f else 0.22f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }

    fun updateFromX(xPx: Float) {
        val usableW = (trackWidthPx - thumbHalfWPx * 2f).coerceAtLeast(1f)
        val fraction = ((xPx - thumbHalfWPx) / usableW).coerceIn(0f, 1f)
        dragFraction = fraction
        val newInt = (minVal + fraction * span).roundToInt().coerceIn(stepRange.first, stepRange.last)
        if (newInt != previousInt) {
            previousInt = newInt
            onStepChange(newInt)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .pointerInput(stepRange) {
                detectTapGestures(
                    onPress = {
                        isTouching = true
                        tryAwaitRelease()
                        isTouching = false
                    },
                    onTap = { offset ->
                        updateFromX(offset.x)
                        scope.launch {
                            tapGlow.snapTo(1f)
                            tapGlow.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
                        }
                    }
                )
            }
            .pointerInput(stepRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        updateFromX(offset.x)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    }
                )
            }
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val trackH = 6.dp.toPx()
            val trackY = 8.dp.toPx()
            val trackCorner = CornerRadius(trackH / 2f, trackH / 2f)
            val usableW = (size.width - thumbHalfWPx * 2f).coerceAtLeast(1f)
            val thumbCenterX = thumbHalfWPx + displayFraction * usableW

            // Recessed capsule track
            drawRoundRect(
                color = trackInactive,
                topLeft = Offset(0f, trackY),
                size = Size(size.width, trackH),
                cornerRadius = trackCorner
            )

            // Active selectedColor -> AppTheme.accentAmber gradient fill
            if (thumbCenterX > 2f) {
                val activeBrush = Brush.horizontalGradient(
                    colors = listOf(accentColor, fillEndColor),
                    startX = 0f,
                    endX = thumbCenterX
                )
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(0f, trackY),
                    size = Size(thumbCenterX.coerceAtLeast(trackH), trackH),
                    cornerRadius = trackCorner
                )
            }

            // Precision ruler ticks beneath track with cosine-falloff magnification
            val tickBaselineY = trackY + trackH + 14.dp.toPx()
            val safeCount = tickCount.coerceAtLeast(8)
            for (i in 0 until safeCount) {
                val t = i.toFloat() / (safeCount - 1).toFloat()
                val tickX = thumbHalfWPx + t * usableW
                val isMajor = i % 5 == 0
                val baseLen = if (isMajor) 9.dp.toPx() else 5.5.dp.toPx()

                val dist = abs(tickX - thumbCenterX)
                val proximity = if (dist < radiusPx) {
                    ((1f + cos((dist / radiusPx) * PI.toFloat())) / 2f).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val len = baseLen * (1f + 0.55f * proximity)
                val isPast = tickX <= thumbCenterX
                val baseTickColor = when {
                    isPast -> lerp(tickMuted, accentAmber, 0.45f + 0.55f * proximity)
                    else -> lerp(tickMuted, tickBright, proximity * 0.5f)
                }
                val alpha = when {
                    proximity > 0f -> (0.55f + 0.45f * proximity).coerceIn(0f, 1f)
                    isPast -> 0.80f
                    isMajor -> 0.72f
                    else -> 0.48f
                }

                drawLine(
                    color = baseTickColor.copy(alpha = alpha),
                    start = Offset(tickX, tickBaselineY - len),
                    end = Offset(tickX, tickBaselineY),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Vertical capsule thumb (4dp x 22dp) with volume-conserving elastic rebound
            val thumbW = 4.dp.toPx() * thumbScaleX
            val thumbH = 22.dp.toPx() * thumbScaleY
            val thumbCenterY = trackY + trackH / 2f
            val thumbTop = thumbCenterY - (thumbH / 2f)
            val thumbLeft = thumbCenterX - thumbW / 2f
            val activeGlow = maxOf(dragGlow, tapGlow.value).coerceIn(0f, 1f)

            if (activeGlow > 0.01f) {
                drawSignatureOuterGlow(
                    centerX = thumbCenterX,
                    centerY = thumbCenterY,
                    halfWidth = thumbW * 0.5f,
                    halfHeight = thumbH * 0.5f,
                    brush = activeGlowBrush,
                    intensity = activeGlow,
                    isLight = isLight,
                    glowRange = 18.dp
                )
                drawSignatureDockShadow(
                    left = thumbLeft,
                    top = thumbTop,
                    width = thumbW,
                    height = thumbH,
                    cornerRadius = thumbW * 0.5f,
                    intensity = activeGlow,
                    isLight = isLight
                )
            }

            val glowPad = 2.dp.toPx()
            drawRoundRect(
                color = accentAmber.copy(alpha = 0.30f + 0.25f * activeGlow),
                topLeft = Offset(thumbLeft - glowPad, thumbTop - glowPad),
                size = Size(thumbW + glowPad * 2f, thumbH + glowPad * 2f),
                cornerRadius = CornerRadius((thumbW + glowPad * 2f) / 2f, (thumbW + glowPad * 2f) / 2f)
            )

            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
            )
        }
    }
}

// =====================================================================
// LOCAL MATTE-GLASS HELPERS (matching BlockCreationScreen private helpers)
// =====================================================================
@Composable
private fun LimitGlowCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    glowColor: Color,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val physics = rememberLiquidJellyPhysics()
    Box(
        modifier = Modifier
            .size(48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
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
                .background(AppTheme.surfaceColor, CircleShape)
                .border(1.dp, AppTheme.cardBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = AppTheme.secondaryText,
                modifier = Modifier
                    .size(18.dp)
                    .liquidPressContentTint(
                        interactionSource = interaction,
                        activeColor = glowColor,
                        physics = physics
                    )
            )
        }
    }
}

@Composable
private fun LimitMatteSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    testTag: String
) {
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) accentColor.copy(alpha = 0.80f) else accentColor.copy(alpha = 0.24f),
        animationSpec = tween(160),
        label = "limit_search_border"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(
                color = if (AppTheme.isLight) Color(0xFFF3F3F7) else Color(0xFF15151A),
                shape = CircleShape
            )
            .border(if (isFocused) 1.5.dp else 1.dp, borderColor, CircleShape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (isFocused) accentColor else AppTheme.secondaryText,
                modifier = Modifier.size(18.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = AppTheme.secondaryText.copy(alpha = 0.72f),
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
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag(testTag)
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = AppTheme.secondaryText,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun LimitMatteCheckBadge(
    checked: Boolean,
    accentColor: Color,
    uncheckedBorderColor: Color
) {
    val bg by animateColorAsState(
        targetValue = if (checked) accentColor else Color.Transparent,
        animationSpec = tween(140),
        label = "limit_check_bg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) accentColor else uncheckedBorderColor,
        animationSpec = tween(140),
        label = "limit_check_border"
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
                tint = Color(0xFF101012),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
