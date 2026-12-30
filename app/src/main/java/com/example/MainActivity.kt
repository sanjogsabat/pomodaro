package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import com.example.haptics.TactileHaptics
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.components.LandscapeVerticalDockRail
import com.example.ui.components.MagnifierGlassBottomDock
import com.example.ui.screens.AnalyticsWindow
import com.example.ui.screens.MainClockScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksWindow
import com.example.ui.screens.ThemeSelectorModal
import com.example.receiver.PackageChangeReceiver
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CanvasPitchBlack
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.PomodoroViewModel
import com.example.widget.WidgetContract
import com.example.widget.WidgetDeepLink
import com.example.widget.WidgetUpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: PomodoroViewModel by viewModels()
    private val packageChangeReceiver = PackageChangeReceiver()
    private val pendingDeepLink = MutableStateFlow<WidgetDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(
            this,
            packageChangeReceiver,
            PackageChangeReceiver.createIntentFilter(),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && Build.VERSION.SDK_INT < 35) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        com.example.util.DisplayRefreshRateManager.enforce120Hz(window)
        WidgetUpdateManager.scheduleMidnightRefresh(this)
        handleWidgetIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val deepLink by pendingDeepLink.collectAsState()
            MyApplicationTheme(isLightMode = settings.lightModeEnabled) {
                PomodoroApp(
                    viewModel = viewModel,
                    pendingDeepLink = deepLink,
                    onConsumeDeepLink = { pendingDeepLink.value = null },
                    onKeepScreenOnUpdated = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val parsed = WidgetDeepLink.fromIntent(intent) ?: return
        pendingDeepLink.value = parsed
        intent?.removeExtra(WidgetContract.EXTRA_TARGET_TAB)
        intent?.removeExtra(WidgetContract.EXTRA_EDIT_TYPE)
        intent?.removeExtra(WidgetContract.EXTRA_EDIT_ID)
        intent?.removeExtra(WidgetContract.EXTRA_UNLOCK_TYPE)
        intent?.removeExtra(WidgetContract.EXTRA_UNLOCK_ID)
    }

    override fun onResume() {
        super.onResume()
        com.example.util.DisplayRefreshRateManager.enforce120Hz(window)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        com.example.util.DisplayRefreshRateManager.enforce120Hz(window)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(packageChangeReceiver)
        } catch (_: Exception) {}
        super.onDestroy()
    }
}

@Composable
fun PomodoroApp(
    viewModel: PomodoroViewModel,
    pendingDeepLink: WidgetDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    onKeepScreenOnUpdated: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val timerState by viewModel.timerState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val heartState by viewModel.heartState.collectAsState()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsState()
    val isThemeModalOpen by viewModel.isThemeModalOpen.collectAsState()

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // Immersive Mode System UI (Hide status & navigation bars)
    val isImmersive = timerState.isImmersiveDimmed
    val activity = context as? ComponentActivity
    val insetsController: WindowInsetsControllerCompat? = remember(activity) {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    LaunchedEffect(isImmersive, insetsController, settings.lightModeEnabled) {
        insetsController?.let { controller ->
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isImmersive) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            controller.isAppearanceLightStatusBars = settings.lightModeEnabled && !isImmersive
            controller.isAppearanceLightNavigationBars = settings.lightModeEnabled && !isImmersive
        }
    }

    DisposableEffect(insetsController) {
        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Screen Keep-On effect
    LaunchedEffect(settings.keepScreenOn) {
        onKeepScreenOnUpdated(settings.keepScreenOn)
    }

    // Permission launcher for Android 13+ notifications
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    // Permission launcher for Android 10+ Activity Recognition (Pedometer Step Counter)
    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.registerStepSensor()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasActivityPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasActivityPerm) {
                activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            } else {
                viewModel.registerStepSensor()
            }
        } else {
            viewModel.registerStepSensor()
        }
    }

    LaunchedEffect(settings.notificationEnabled) {
        if (settings.notificationEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!permissionGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Lifecycle observer for overlay and foreground transitions
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackgrounded()
            } else if (event == Lifecycle.Event.ON_START) {
                viewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val easeInOutCubic = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
    ) {
        var currentWindow by rememberSaveable { mutableIntStateOf(0) }
        val dockProgressAnimatable = remember { Animatable(currentWindow.toFloat()) }
        var isDraggingDock by remember { mutableStateOf(false) }
        val coroutineScope = rememberCoroutineScope()
        val snapEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        val isImmersiveClockMode = currentWindow == 0 && timerState.isImmersiveDimmed

        // Keep horizontal portrait dock track aligned with currentWindow after rotating back from landscape
        LaunchedEffect(isLandscape) {
            dockProgressAnimatable.snapTo(currentWindow.toFloat())
        }

        LaunchedEffect(isImmersiveClockMode) {
            if (isImmersiveClockMode) {
                isDraggingDock = false
                if (dockProgressAnimatable.value != 0f) {
                    dockProgressAnimatable.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 320,
                            easing = snapEasing
                        )
                    )
                }
            }
        }

        fun selectWindow(targetTab: Int) {
            if (isImmersiveClockMode && targetTab != currentWindow) {
                return
            }
            if (targetTab != currentWindow) {
                TactileHaptics.lightTick(view) // Fire haptic immediately with ZERO delay
            }
            currentWindow = targetTab
            coroutineScope.launch {
                dockProgressAnimatable.animateTo(
                    targetValue = targetTab.toFloat(),
                    animationSpec = tween(
                        durationMillis = 320,
                        easing = snapEasing
                    )
                )
            }
        }

        // Hardware back button returns to Window 0 (Timer) when in Tasks or Analytics
        BackHandler(enabled = currentWindow != 0) {
            selectWindow(0)
        }

        LaunchedEffect(pendingDeepLink?.id) {
            val link = pendingDeepLink ?: return@LaunchedEffect
            val targetTab = link.resolvedTab()
            viewModel.setWindowOneTab(targetTab)
            currentWindow = 1
            dockProgressAnimatable.snapTo(1f)
            if (link.editType == null && link.unlockType == null) {
                onConsumeDeepLink()
            }
        }

        val currentWindowState by rememberUpdatedState(currentWindow)
        val dockProgress = dockProgressAnimatable.value

        @Composable
        fun SwipeableWindowsTrack(
            modifier: Modifier = Modifier,
            bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp
        ) {
            BoxWithConstraints(
                modifier = modifier.clipToBounds()
            ) {
                val screenWidthPx = constraints.maxWidth.toFloat()
                var totalDragDistance by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(screenWidthPx, isImmersiveClockMode) {
                            if (isImmersiveClockMode) return@pointerInput
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    isDraggingDock = true
                                    totalDragDistance = 0f
                                },
                                onDragEnd = {
                                    isDraggingDock = false
                                    val swipeThreshold = screenWidthPx * 0.18f // Natural ~70dp flick threshold
                                    val activeWindow = currentWindowState
                                    val targetTab = when {
                                        totalDragDistance < -swipeThreshold -> (activeWindow + 1).coerceAtMost(2) // Swiped left -> Next
                                        totalDragDistance > swipeThreshold -> (activeWindow - 1).coerceAtLeast(0)  // Swiped right -> Previous
                                        else -> kotlin.math.round(dockProgressAnimatable.value).toInt().coerceIn(0, 2)
                                    }
                                    selectWindow(targetTab)
                                },
                                onDragCancel = {
                                    isDraggingDock = false
                                    selectWindow(currentWindowState)
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    totalDragDistance += dragAmount
                                    val deltaProgress = -dragAmount / screenWidthPx
                                    val newProgress = (dockProgressAnimatable.value + deltaProgress).coerceIn(0f, 2f)
                                    coroutineScope.launch {
                                        dockProgressAnimatable.snapTo(newProgress)
                                    }
                                }
                            )
                        }
                ) {
                    // Window 0: Focus
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = (0f - dockProgress) * screenWidthPx
                            }
                    ) {
                        MainClockScreen(
                            timerState = timerState,
                            settings = settings,
                            onUserTap = { viewModel.onUserTap() },
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onBack = { viewModel.back() },
                            onSkip = { viewModel.skip() },
                            onEnd = { viewModel.end() },
                            onCycleSoundMode = { viewModel.cycleSoundMode() },
                            onToggleAutoAdvance = { viewModel.toggleAutoAdvance() },
                            onOpenThemeSelector = { viewModel.openThemeModal() },
                            onOpenSettings = { viewModel.openSettings() }
                        )
                    }

                    // Window 1: Execution
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = (1f - dockProgress) * screenWidthPx
                            }
                    ) {
                        TasksWindow(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (bottomContentPadding > 0.dp) {
                                        Modifier
                                            .navigationBarsPadding()
                                            .padding(bottom = bottomContentPadding)
                                    } else {
                                        Modifier
                                    }
                                ),
                            viewModel = viewModel,
                            selectedTab = viewModel.windowOneTab.value,
                            onTabSelected = { viewModel.setWindowOneTab(it) },
                            pendingDeepLink = pendingDeepLink,
                            onConsumeDeepLink = onConsumeDeepLink
                        )
                    }

                    // Window 2: Insights
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = (2f - dockProgress) * screenWidthPx
                            }
                    ) {
                        AnalyticsWindow(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (bottomContentPadding > 0.dp) {
                                        Modifier
                                            .navigationBarsPadding()
                                            .padding(bottom = bottomContentPadding)
                                    } else {
                                        Modifier
                                    }
                                ),
                            selectedTab = viewModel.insightsTab.value,
                            onTabSelected = { viewModel.setInsightsTab(it) }
                        )
                    }
                }
            }
        }

        if (isLandscape) {
            // Shared Landscape Shell for ALL 3 windows (Focus, Execution, Insights):
            // Left floating vertical pill rail + swipeable horizontal 3-window track
            val railAlpha by animateFloatAsState(
                targetValue = if (isImmersiveClockMode) 0f else 1f,
                animationSpec = tween(600, easing = easeInOutCubic),
                label = "landscape_rail_alpha"
            )
            val railSlotWidth by animateDpAsState(
                targetValue = if (isImmersiveClockMode) 0.dp else 72.dp,
                animationSpec = tween(600, easing = easeInOutCubic),
                label = "landscape_rail_width"
            )

            val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
            val targetCutoutStart = if (isImmersiveClockMode) 0.dp else cutoutPadding.calculateLeftPadding(LayoutDirection.Ltr)
            val targetCutoutEnd = if (isImmersiveClockMode) 0.dp else cutoutPadding.calculateRightPadding(LayoutDirection.Ltr)
            val animatedCutoutStart by animateDpAsState(
                targetValue = targetCutoutStart,
                animationSpec = tween(600, easing = easeInOutCubic),
                label = "landscape_cutout_start"
            )
            val animatedCutoutEnd by animateDpAsState(
                targetValue = targetCutoutEnd,
                animationSpec = tween(600, easing = easeInOutCubic),
                label = "landscape_cutout_end"
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = animatedCutoutStart, end = animatedCutoutEnd)
            ) {
                Box(
                    modifier = Modifier
                        .width(railSlotWidth)
                        .fillMaxHeight()
                        .clipToBounds()
                        .graphicsLayer { alpha = railAlpha },
                    contentAlignment = Alignment.Center
                ) {
                    if (railSlotWidth > 16.dp) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(start = 12.dp, end = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LandscapeVerticalDockRail(
                                selectedTab = currentWindow,
                                enabled = !isImmersiveClockMode,
                                onSelectTab = { target -> selectWindow(target) },
                                onHapticFeedback = { TactileHaptics.lightTick(view) }
                            )
                        }
                    }
                }

                SwipeableWindowsTrack(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    bottomContentPadding = 0.dp
                )
            }
        } else {
            // Portrait Mode: Side-by-Side 3-Window Horizontal Track with Pinned Bottom Dock
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.background)
            ) {
                SwipeableWindowsTrack(
                    modifier = Modifier.fillMaxSize(),
                    bottomContentPadding = 96.dp
                )

                // Pinned Bottom Dock: In Window 0 during Immersive Mode, smoothly fades & slides down
                val isAtWindow0 = dockProgress < 0.5f
                val dockAlpha by animateFloatAsState(
                    targetValue = if (isAtWindow0 && timerState.isImmersiveDimmed) 0f else 1f,
                    animationSpec = tween(600, easing = easeInOutCubic),
                    label = "dock_alpha"
                )
                val dockOffsetY by animateDpAsState(
                    targetValue = if (isAtWindow0 && timerState.isImmersiveDimmed) 24.dp else 0.dp,
                    animationSpec = tween(600, easing = easeInOutCubic),
                    label = "dock_offset_y"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                        .graphicsLayer {
                            alpha = dockAlpha
                            translationY = dockOffsetY.toPx()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    MagnifierGlassBottomDock(
                        selectedTab = currentWindow,
                        dockProgress = dockProgress,
                        enabled = !isImmersiveClockMode,
                        onSelectTab = { target -> selectWindow(target) },
                        onDragProgress = { progress ->
                            if (!isImmersiveClockMode) {
                                coroutineScope.launch {
                                    dockProgressAnimatable.snapTo(progress)
                                }
                            }
                        },
                        onDragStateChanged = { dragging ->
                            isDraggingDock = if (isImmersiveClockMode) false else dragging
                        },
                        onHapticFeedback = { TactileHaptics.lightTick(view) }
                    )
                }
            }
        }

        // Theme Selector Modal with 250ms spring/cubic-bezier transition
        AnimatedVisibility(
            visible = isThemeModalOpen,
            enter = fadeIn(animationSpec = tween(250, easing = easeInOutCubic)) +
                    scaleIn(initialScale = 0.98f, animationSpec = tween(250, easing = easeInOutCubic)) +
                    slideInVertically(initialOffsetY = { 24 }, animationSpec = tween(250, easing = easeInOutCubic)),
            exit = fadeOut(animationSpec = tween(200, easing = easeInOutCubic)) +
                    scaleOut(targetScale = 0.98f, animationSpec = tween(200, easing = easeInOutCubic)) +
                    slideOutVertically(targetOffsetY = { 24 }, animationSpec = tween(200, easing = easeInOutCubic))
        ) {
            ThemeSelectorModal(
                selectedTheme = timerState.clockTheme,
                onSelectTheme = { viewModel.selectTheme(it) },
                onDismiss = { viewModel.closeThemeModal() }
            )
        }

        // Settings Screen with smooth full-screen modal transition
        AnimatedVisibility(
            visible = isSettingsOpen,
            enter = fadeIn(animationSpec = tween(250, easing = easeInOutCubic)) +
                    slideInVertically(initialOffsetY = { 40 }, animationSpec = tween(250, easing = easeInOutCubic)),
            exit = fadeOut(animationSpec = tween(200, easing = easeInOutCubic)) +
                    slideOutVertically(targetOffsetY = { 40 }, animationSpec = tween(200, easing = easeInOutCubic))
        ) {
            SettingsScreen(
                currentSettings = settings,
                isLandscape = isLandscape,
                onSaveSettings = { viewModel.saveSettings(it) },
                onDismiss = { viewModel.closeSettings() },
                onHapticStep = { TactileHaptics.lightTick(view) },
                onToggleLightMode = { viewModel.setLightMode(it) }
            )
        }
    }
}
