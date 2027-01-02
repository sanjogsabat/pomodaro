package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.data.GoalDateUtils
import com.example.haptics.TactileHaptics
import com.example.insights.PersonalInsightsSnapshot
import com.example.repository.AppCategory
import com.example.repository.BucketImpulsePoint
import com.example.repository.DailyInsightPoint
import com.example.repository.SegregatedAppUsage
import com.example.repository.TodayInsightsSnapshot
import com.example.repository.WeekInsightsSnapshot
import com.example.ui.components.BalanceTodayHeroCard
import com.example.ui.components.CurtainTransitionConfig
import com.example.ui.components.DisciplineHighlightsCard
import com.example.ui.components.ImpulseWindowCard
import com.example.ui.components.LiquidSegmentedTabsSlider
import com.example.ui.components.PersonalPatternsSection
import com.example.ui.components.TabCurtainController
import com.example.ui.components.TodaySquareMetricsRow
import com.example.ui.components.TopAppsBreakdownCard
import com.example.ui.components.WeekSquareMetricsRow
import com.example.ui.components.curtainCascadeItem
import com.example.ui.components.formatInsightDuration
import com.example.ui.components.insightsRubberLightTile
import com.example.ui.theme.AppTheme
import com.example.ui.theme.screenTimeUsageColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Legacy-compatible data models retained for any callers inspecting screen-time entries.
 */
data class AppUsageItem(
    val name: String,
    val packageName: String,
    val minutes: Int,
    val iconBitmap: ImageBitmap? = null
)

data class UsageResult(
    val apps: List<AppUsageItem>,
    val totalMinutes: Int
)

/**
 * Window 3: Insights Dashboard (`Today` & `Week`).
 * Calm, refined matte-glass & precision-chrono design system wired directly to
 * [TodayInsightsSnapshot] and [WeekInsightsSnapshot] from `PomodoroViewModel`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsWindow(
    modifier: Modifier = Modifier,
    selectedTab: String? = null,
    onTabSelected: ((String) -> Unit)? = null,
    todayInsights: TodayInsightsSnapshot? = null,
    weekInsights: WeekInsightsSnapshot? = null,
    personalInsights: PersonalInsightsSnapshot = PersonalInsightsSnapshot.empty(),
    onRefreshInsights: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = remember(headerHeightPx) {
        if (headerHeightPx > 0) with(density) { headerHeightPx.toDp() } else 108.dp
    }

    var localIsWeekSelected by rememberSaveable { mutableStateOf(false) }
    val isWeekSelected = if (selectedTab != null) selectedTab == "Week" else localIsWeekSelected
    val currentTabIndex = if (isWeekSelected) 1 else 0

    // Exact Window 2 directional curtain cascade controller:
    // generation == 0 renders immediately at rest; switching Today -> Week sweeps Right -> Left (+1),
    // switching Week -> Today mirrors Left -> Right (-1).
    val curtainController = remember { TabCurtainController(currentTabIndex) }
    remember(currentTabIndex) {
        curtainController.updateForTab(currentTabIndex)
        true
    }
    val curtainConfig: CurtainTransitionConfig = curtainController.configForTab(currentTabIndex)

    val selectInsightsTab: (Boolean) -> Unit = { selectWeek ->
        localIsWeekSelected = selectWeek
        onTabSelected?.invoke(if (selectWeek) "Week" else "Today")
    }

    var hasPermission by remember { mutableStateOf(hasUsageStatsPermission(context)) }
    var showAllAppsToday by rememberSaveable { mutableStateOf(false) }
    var showAllAppsWeek by rememberSaveable { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()

    // Initial composition refresh
    LaunchedEffect(Unit) {
        hasPermission = hasUsageStatsPermission(context)
        onRefreshInsights()
    }

    // Periodic auto-refresh every 30 seconds while visible
    LaunchedEffect(lifecycleOwner) {
        while (true) {
            delay(30_000L)
            hasPermission = hasUsageStatsPermission(context)
            onRefreshInsights()
        }
    }

    // Re-check usage permission & refresh insights on ON_RESUME
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = hasUsageStatsPermission(context)
                onRefreshInsights()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val effectiveToday = remember(todayInsights, hasPermission) {
        resolveTodaySnapshot(todayInsights, hasPermission)
    }
    val effectiveWeek = remember(weekInsights, hasPermission) {
        resolveWeekSnapshot(weekInsights, hasPermission)
    }

    val triggerPullRefresh: () -> Unit = {
        coroutineScope.launch {
            isRefreshing = true
            try {
                val startTime = System.currentTimeMillis()
                hasPermission = hasUsageStatsPermission(context)
                onRefreshInsights()
                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed < 600L) {
                    delay(600L - elapsed)
                }
            } finally {
                isRefreshing = false
            }
        }
    }

    val pullFraction = pullToRefreshState.distanceFraction
    var hasThresholdHapticFired by remember { mutableStateOf(false) }
    LaunchedEffect(pullFraction) {
        if (pullFraction >= 1.0f && !hasThresholdHapticFired && !isRefreshing) {
            TactileHaptics.lightTick(view)
            hasThresholdHapticFired = true
        } else if (pullFraction < 0.2f) {
            hasThresholdHapticFired = false
        }
    }

    var wasRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (wasRefreshing && !isRefreshing) {
            TactileHaptics.confirm(view)
        }
        wasRefreshing = isRefreshing
    }

    val targetStretchY = if (isRefreshing) 12.dp else (pullFraction.coerceIn(0f, 1f) * 14).dp
    val animatedStretchY by animateDpAsState(
        targetValue = targetStretchY,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "analytics_stretch_y"
    )

    val insightsTabs = remember { listOf("today" to "Today", "week" to "Week") }
    val indexOffset = if (!hasPermission) 1 else 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .testTag("analytics_window")
    ) {
        if (isLandscape) {
            // ==========================================
            // LANDSCAPE LAYOUT (2-column split panes)
            // ==========================================
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Insights",
                        color = AppTheme.accentAmberDeep,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.testTag("insights_title")
                    )

                    LiquidSegmentedTabsSlider(
                        tabs = insightsTabs,
                        activeTabKey = if (isWeekSelected) "week" else "today",
                        onSelectTab = { key ->
                            val wantWeek = key == "week"
                            if (wantWeek != isWeekSelected) {
                                TactileHaptics.lightTick(view)
                                selectInsightsTab(wantWeek)
                            }
                        },
                        compact = true,
                        horizontalTabPadding = 14.dp,
                        verticalTabPadding = 6.dp,
                        tabTagProvider = { key -> "toggle_$key" }
                    )
                }

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = triggerPullRefresh,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("analytics_pull_to_refresh"),
                    state = pullToRefreshState,
                    indicator = {
                        SpinningDotsPullToRefreshIndicator(
                            state = pullToRefreshState,
                            isRefreshing = isRefreshing
                        )
                    }
                ) {
                    key(isWeekSelected) {
                        if (!isWeekSelected) {
                            // Today Landscape: Left 0.46f (Hero + 2 Squares + Impulse) | Right 0.54f (Top Apps)
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { translationY = animatedStretchY.toPx() }
                                    .padding(start = 16.dp, end = 20.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(0.46f)
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (!hasPermission) {
                                        UsageAccessBanner(
                                            context = context,
                                            modifier = Modifier.curtainCascadeItem(index = 0, config = curtainConfig)
                                        )
                                    }
                                    BalanceTodayHeroCard(
                                        snapshot = effectiveToday,
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset, config = curtainConfig)
                                    )
                                    TodaySquareMetricsRow(
                                        snapshot = effectiveToday,
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 1, config = curtainConfig)
                                    )
                                    ImpulseWindowCard(
                                        buckets = effectiveToday.impulseByBucket,
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 2, config = curtainConfig)
                                    )
                                    PersonalPatternsSection(
                                        snapshot = personalInsights,
                                        tilePrefix = "today_land_personal",
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 3, config = curtainConfig)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(0.54f)
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    TopAppsBreakdownCard(
                                        title = "Top Apps",
                                        apps = effectiveToday.appBreakdown,
                                        showAllApps = showAllAppsToday,
                                        onToggleShowAll = { showAllAppsToday = !showAllAppsToday },
                                        tileId = "today_top_apps",
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 3, config = curtainConfig)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        } else {
                            // Week Landscape: Left 0.48f (Pulse + 2 Squares + Discipline) | Right 0.52f (Top Apps This Week)
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { translationY = animatedStretchY.toPx() }
                                    .padding(start = 16.dp, end = 20.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(0.48f)
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (!hasPermission) {
                                        UsageAccessBanner(
                                            context = context,
                                            modifier = Modifier.curtainCascadeItem(index = 0, config = curtainConfig)
                                        )
                                    }
                                    WeeklyScreenTimeGraphCard(
                                        weekInsights = effectiveWeek,
                                        isCompact = true,
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset, config = curtainConfig)
                                    )
                                    WeekSquareMetricsRow(
                                        snapshot = effectiveWeek,
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 1, config = curtainConfig)
                                    )
                                    DisciplineHighlightsCard(
                                        snapshot = effectiveWeek,
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 2, config = curtainConfig)
                                    )
                                    PersonalPatternsSection(
                                        snapshot = personalInsights,
                                        tilePrefix = "week_land_personal",
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 3, config = curtainConfig)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(0.52f)
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    TopAppsBreakdownCard(
                                        title = "Top Apps This Week",
                                        apps = effectiveWeek.appBreakdown,
                                        showAllApps = showAllAppsWeek,
                                        onToggleShowAll = { showAllAppsWeek = !showAllAppsWeek },
                                        tileId = "week_top_apps",
                                        modifier = Modifier.curtainCascadeItem(index = indexOffset + 3, config = curtainConfig)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // ==========================================
            // PORTRAIT LAYOUT (with Fixed Top Header & Mask)
            // ==========================================
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = triggerPullRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("analytics_pull_to_refresh"),
                state = pullToRefreshState,
                indicator = {
                    SpinningDotsPullToRefreshIndicator(
                        state = pullToRefreshState,
                        isRefreshing = isRefreshing
                    )
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = animatedStretchY.toPx() }
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = headerHeightDp + 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    key(isWeekSelected) {
                        if (!hasPermission) {
                            UsageAccessBanner(
                                context = context,
                                modifier = Modifier.curtainCascadeItem(index = 0, config = curtainConfig)
                            )
                        }

                        if (!isWeekSelected) {
                            BalanceTodayHeroCard(
                                snapshot = effectiveToday,
                                modifier = Modifier.curtainCascadeItem(index = indexOffset, config = curtainConfig)
                            )
                            TodaySquareMetricsRow(
                                snapshot = effectiveToday,
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 1, config = curtainConfig)
                            )
                            ImpulseWindowCard(
                                buckets = effectiveToday.impulseByBucket,
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 2, config = curtainConfig)
                            )
                            PersonalPatternsSection(
                                snapshot = personalInsights,
                                tilePrefix = "today_personal",
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 3, config = curtainConfig)
                            )
                            TopAppsBreakdownCard(
                                title = "Top Apps",
                                apps = effectiveToday.appBreakdown,
                                showAllApps = showAllAppsToday,
                                onToggleShowAll = { showAllAppsToday = !showAllAppsToday },
                                tileId = "today_top_apps",
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 4, config = curtainConfig)
                            )
                        } else {
                            WeeklyScreenTimeGraphCard(
                                weekInsights = effectiveWeek,
                                isCompact = false,
                                modifier = Modifier.curtainCascadeItem(index = indexOffset, config = curtainConfig)
                            )
                            WeekSquareMetricsRow(
                                snapshot = effectiveWeek,
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 1, config = curtainConfig)
                            )
                            DisciplineHighlightsCard(
                                snapshot = effectiveWeek,
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 2, config = curtainConfig)
                            )
                            PersonalPatternsSection(
                                snapshot = personalInsights,
                                tilePrefix = "week_personal",
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 3, config = curtainConfig)
                            )
                            TopAppsBreakdownCard(
                                title = "Top Apps This Week",
                                apps = effectiveWeek.appBreakdown,
                                showAllApps = showAllAppsWeek,
                                onToggleShowAll = { showAllAppsWeek = !showAllAppsWeek },
                                tileId = "week_top_apps",
                                modifier = Modifier.curtainCascadeItem(index = indexOffset + 4, config = curtainConfig)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(110.dp))
                }
            }

            // Middle masking layer: solid canvas backdrop + 16.dp smooth fade gradient
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeightDp)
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

            // Fixed top header: "Insights" (left) | "Today / Week" slider (right)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .align(Alignment.TopCenter)
                    .onGloballyPositioned { coordinates ->
                        val rootY = coordinates.positionInRoot().y
                        headerHeightPx = coordinates.size.height + rootY.toInt()
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 10.dp, start = 20.dp, end = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Insights",
                        color = AppTheme.accentAmberDeep,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.testTag("insights_title")
                    )

                    LiquidSegmentedTabsSlider(
                        tabs = insightsTabs,
                        activeTabKey = if (isWeekSelected) "week" else "today",
                        onSelectTab = { key ->
                            val wantWeek = key == "week"
                            if (wantWeek != isWeekSelected) {
                                TactileHaptics.lightTick(view)
                                selectInsightsTab(wantWeek)
                            }
                        },
                        compact = true,
                        horizontalTabPadding = 16.dp,
                        verticalTabPadding = 7.dp,
                        tabTagProvider = { key -> "toggle_$key" }
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageAccessBanner(
    context: Context,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .insightsRubberLightTile(
                tileId = "usage_access_banner",
                cornerRadius = 18.dp,
                expandAmount = 0.03f,
                onClick = {
                    TactileHaptics.lightTick(view)
                    try {
                        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                    }
                }
            )
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("grant_usage_access_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.LockOpen,
            contentDescription = "Grant Access",
            tint = AppTheme.accentAmber,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Grant Usage Access to view real screen time.",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

/**
 * Merges real Room Focus/Blocked/Goals/Limits stats with clean fallback usage data
 * ONLY when Usage Access permission is not granted, so the screen never looks empty.
 */
private fun resolveTodaySnapshot(
    snapshot: TodayInsightsSnapshot?,
    hasPermission: Boolean
): TodayInsightsSnapshot {
    if (hasPermission) {
        return snapshot ?: TodayInsightsSnapshot(
            deepFocusMinutes = 0,
            longestFocusStretchMinutes = 0,
            completedSessions = 0,
            totalSessions = 0,
            totalScreenTimeMinutes = 0,
            restrictedMinutes = 0,
            productiveMinutes = 0,
            otherMinutes = 0,
            screenTimeDeltaPercentVs7dAvg = null,
            focusDeltaMinutesVsYesterday = 0,
            blockedAttemptsCount = 0,
            topTriggerAppName = null,
            topTriggerAttempts = 0,
            phonePickups = 0,
            impulseByBucket = defaultEmptyBuckets(),
            goalsCompletedToday = 0,
            goalsTotalToday = 0,
            limitsUnderToday = 0,
            limitsTotalActive = 0,
            tempUnlocksToday = 0,
            heartsUsedToday = 0,
            appBreakdown = emptyList()
        )
    }

    val fallbackApps = fallbackSegregatedApps(multiplier = 1)
    val fallbackProductive = fallbackApps.filter { it.category == AppCategory.PRODUCTIVE }.sumOf { it.minutes }
    val fallbackRestricted = fallbackApps.filter { it.category == AppCategory.RESTRICTED }.sumOf { it.minutes }
    val fallbackOther = fallbackApps.filter { it.category == AppCategory.OTHER }.sumOf { it.minutes }
    val fallbackTotal = fallbackProductive + fallbackRestricted + fallbackOther
    val fallbackBuckets = listOf(
        BucketImpulsePoint(0, "Morning", restrictedMinutes = 6, blockedAttempts = snapshot?.impulseByBucket?.getOrNull(0)?.blockedAttempts ?: 0),
        BucketImpulsePoint(1, "Afternoon", restrictedMinutes = 14, blockedAttempts = snapshot?.impulseByBucket?.getOrNull(1)?.blockedAttempts ?: 0),
        BucketImpulsePoint(2, "Evening", restrictedMinutes = 26, blockedAttempts = snapshot?.impulseByBucket?.getOrNull(2)?.blockedAttempts ?: 0),
        BucketImpulsePoint(3, "Late Night", restrictedMinutes = 10, blockedAttempts = snapshot?.impulseByBucket?.getOrNull(3)?.blockedAttempts ?: 0)
    )

    return TodayInsightsSnapshot(
        deepFocusMinutes = snapshot?.deepFocusMinutes ?: 0,
        longestFocusStretchMinutes = snapshot?.longestFocusStretchMinutes ?: 0,
        completedSessions = snapshot?.completedSessions ?: 0,
        totalSessions = snapshot?.totalSessions ?: 0,
        totalScreenTimeMinutes = fallbackTotal,
        restrictedMinutes = fallbackRestricted,
        productiveMinutes = fallbackProductive,
        otherMinutes = fallbackOther,
        screenTimeDeltaPercentVs7dAvg = -8,
        focusDeltaMinutesVsYesterday = snapshot?.focusDeltaMinutesVsYesterday ?: 0,
        blockedAttemptsCount = snapshot?.blockedAttemptsCount ?: 0,
        topTriggerAppName = snapshot?.topTriggerAppName,
        topTriggerAttempts = snapshot?.topTriggerAttempts ?: 0,
        phonePickups = 18,
        impulseByBucket = fallbackBuckets,
        goalsCompletedToday = snapshot?.goalsCompletedToday ?: 0,
        goalsTotalToday = snapshot?.goalsTotalToday ?: 0,
        limitsUnderToday = snapshot?.limitsUnderToday ?: 0,
        limitsTotalActive = snapshot?.limitsTotalActive ?: 0,
        tempUnlocksToday = snapshot?.tempUnlocksToday ?: 0,
        heartsUsedToday = snapshot?.heartsUsedToday ?: 0,
        appBreakdown = fallbackApps
    )
}

private fun resolveWeekSnapshot(
    snapshot: WeekInsightsSnapshot?,
    hasPermission: Boolean
): WeekInsightsSnapshot {
    val today = GoalDateUtils.todayEpochDay()
    if (hasPermission) {
        return snapshot ?: WeekInsightsSnapshot(
            dailyAvgFocusMinutes = 0,
            dailyAvgScreenTimeMinutes = 0,
            dailyAvgRestrictedMinutes = 0,
            totalFocusMinutes = 0,
            sessionCompletionPercent = 0,
            completedSessions = 0,
            totalSessions = 0,
            totalBlockedAttempts = 0,
            topTriggerAppName = null,
            avgDailyPickups = 0,
            tempUnlocksWeek = 0,
            heartsUsedWeek = 0,
            goalsCompletionRate = 0,
            dailyPoints = (today - 6L..today).map { DailyInsightPoint(it, 0, 0, 0, 0) },
            impulseByBucket = defaultEmptyBuckets(),
            appBreakdown = emptyList()
        )
    }

    val fallbackScreenMins = listOf(142, 118, 156, 134, 168, 122, 110)
    val fallbackRestrictedMins = listOf(42, 34, 51, 38, 60, 44, 29)
    val realByDay = snapshot?.dailyPoints?.associateBy { it.epochDay }.orEmpty()
    val dailyPoints = (0..6).map { offset ->
        val day = today - (6L - offset)
        val real = realByDay[day]
        DailyInsightPoint(
            epochDay = day,
            screenTimeMinutes = fallbackScreenMins[offset],
            restrictedTimeMinutes = fallbackRestrictedMins[offset],
            focusTimeMinutes = real?.focusTimeMinutes ?: 0,
            blockedAttempts = real?.blockedAttempts ?: 0
        )
    }

    return WeekInsightsSnapshot(
        dailyAvgFocusMinutes = snapshot?.dailyAvgFocusMinutes ?: 0,
        dailyAvgScreenTimeMinutes = fallbackScreenMins.sum() / 7,
        dailyAvgRestrictedMinutes = fallbackRestrictedMins.sum() / 7,
        totalFocusMinutes = snapshot?.totalFocusMinutes ?: 0,
        sessionCompletionPercent = snapshot?.sessionCompletionPercent ?: 0,
        completedSessions = snapshot?.completedSessions ?: 0,
        totalSessions = snapshot?.totalSessions ?: 0,
        totalBlockedAttempts = snapshot?.totalBlockedAttempts ?: 0,
        topTriggerAppName = snapshot?.topTriggerAppName,
        avgDailyPickups = 24,
        tempUnlocksWeek = snapshot?.tempUnlocksWeek ?: 0,
        heartsUsedWeek = snapshot?.heartsUsedWeek ?: 0,
        goalsCompletionRate = snapshot?.goalsCompletionRate ?: 0,
        dailyPoints = dailyPoints,
        impulseByBucket = snapshot?.impulseByBucket ?: defaultEmptyBuckets(),
        appBreakdown = fallbackSegregatedApps(multiplier = 6)
    )
}

private fun defaultEmptyBuckets(): List<BucketImpulsePoint> = listOf(
    BucketImpulsePoint(0, "Morning", 0, 0),
    BucketImpulsePoint(1, "Afternoon", 0, 0),
    BucketImpulsePoint(2, "Evening", 0, 0),
    BucketImpulsePoint(3, "Late Night", 0, 0)
)

private fun fallbackSegregatedApps(multiplier: Int): List<SegregatedAppUsage> {
    return listOf(
        SegregatedAppUsage("YouTube", "com.google.android.youtube", 38 * multiplier, 6 * multiplier, AppCategory.RESTRICTED, true),
        SegregatedAppUsage("Docs & Notes", "com.google.android.apps.docs", 31 * multiplier, 4 * multiplier, AppCategory.PRODUCTIVE, false),
        SegregatedAppUsage("Chrome", "com.android.chrome", 22 * multiplier, 7 * multiplier, AppCategory.OTHER, false),
        SegregatedAppUsage("Instagram", "com.instagram.android", 18 * multiplier, 9 * multiplier, AppCategory.RESTRICTED, true),
        SegregatedAppUsage("Calendar", "com.google.android.calendar", 9 * multiplier, 3 * multiplier, AppCategory.PRODUCTIVE, false),
        SegregatedAppUsage("Settings", "com.android.settings", 4 * multiplier, 2 * multiplier, AppCategory.OTHER, false)
    )
}

/**
 * Smooth usage color interpolation retained for compatibility.
 */
fun getUsageColor(minutes: Int, isLight: Boolean = false): Color =
    screenTimeUsageColor(minutes, isLight = isLight, forText = true)

/**
 * Format total screen time or app usage into clean "45m" or "2h 14m" string.
 */
fun formatScreenTime(minutes: Int): String = formatInsightDuration(minutes)

/**
 * Check if the application has been granted PACKAGE_USAGE_STATS permission.
 */
fun hasUsageStatsPermission(context: Context): Boolean = com.example.util.hasUsageStatsPermission(context)

/**
 * Custom Pull-to-Refresh indicator with radially spinning dots matching Window 2.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoxScope.SpinningDotsPullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val distanceFraction = state.distanceFraction
    val isVisible = isRefreshing || distanceFraction > 0.05f

    val animatedAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "analytics_indicator_alpha"
    )

    if (animatedAlpha <= 0f && !isVisible) return

    val infiniteTransition = rememberInfiniteTransition(label = "analytics_dots_spinner_transition")
    val spinRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "analytics_spin_rotation"
    )

    val targetOffsetDp = if (isRefreshing) {
        12.dp
    } else {
        (-42).dp + (distanceFraction.coerceIn(0f, 1.2f) * 54).dp
    }

    val animatedOffsetDp by animateDpAsState(
        targetValue = targetOffsetDp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "analytics_indicator_offset"
    )

    Box(
        modifier = modifier
            .align(Alignment.TopCenter)
            .offset(y = animatedOffsetDp)
            .graphicsLayer { alpha = animatedAlpha }
            .shadow(elevation = 6.dp, shape = CircleShape, spotColor = Color(0x66000000))
            .size(38.dp)
            .clip(CircleShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, CircleShape),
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
