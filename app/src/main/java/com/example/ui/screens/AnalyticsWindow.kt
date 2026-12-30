package com.example.ui.screens

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.util.getExactUsageMap

import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PhoneAndroid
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CanvasPitchBlack
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.screenTimeUsageColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Data model for an application's screen-on time entry.
 */
data class AppUsageItem(
    val name: String,
    val packageName: String,
    val minutes: Int,
    val iconBitmap: ImageBitmap? = null
)

/**
 * Container for usage calculation results.
 */
data class UsageResult(
    val apps: List<AppUsageItem>,
    val totalMinutes: Int
)

/**
 * Window 2: Screen Time Dashboard
 * Styled in pure pitch-black (#000000) and dark matte-glass aesthetic.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsWindow(
    modifier: Modifier = Modifier,
    selectedTab: String? = null,
    onTabSelected: ((String) -> Unit)? = null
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
    val selectInsightsTab: (Boolean) -> Unit = { selectWeek ->
        localIsWeekSelected = selectWeek
        onTabSelected?.invoke(if (selectWeek) "Week" else "Today")
    }
    var hasPermission by remember { mutableStateOf(hasUsageStatsPermission(context)) }
    var allAppsList by remember { mutableStateOf<List<AppUsageItem>>(emptyList()) }
    var showAllApps by rememberSaveable { mutableStateOf(false) }
    var totalScreenTimeMinutes by remember { mutableIntStateOf(0) }
    var weeklyGraphState by remember { mutableStateOf<WeeklyScreenTimeState?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()

    // Periodic auto-refresh every 15s to keep live usage 100% in sync with Digital Wellbeing
    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            while (true) {
                delay(15000L)
                reloadTrigger++
            }
        }
    }

    // Fetch real usage stats or preview fallback
    LaunchedEffect(isWeekSelected, hasPermission, reloadTrigger) {
        if (hasPermission) {
            val result = withContext(Dispatchers.IO) {
                fetchRealUsageStats(context, isWeekSelected)
            }
            allAppsList = result.apps
            totalScreenTimeMinutes = result.totalMinutes
            if (isWeekSelected) {
                weeklyGraphState = withContext(Dispatchers.IO) {
                    fetchWeeklyScreenTimeStats(context)
                }
            }
        } else {
            val fallback = getFallbackApps(isWeekSelected)
            allAppsList = fallback
            totalScreenTimeMinutes = fallback.sumOf { it.minutes }
            if (isWeekSelected) {
                weeklyGraphState = getFallbackWeeklyScreenTimeState()
            }
        }
    }

    // Lifecycle observer to re-check permission & reload on resume from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = hasUsageStatsPermission(context)
                hasPermission = granted
                reloadTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val topAppMinutes = remember(allAppsList) {
        allAppsList.firstOrNull()?.minutes ?: 1
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .testTag("analytics_window")
    ) {
        // ==========================================
        // 1. BOTTOM LAYER: Scrollable Content with Pull-to-Refresh
        // ==========================================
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

        val targetStretchY = if (isRefreshing) {
            12.dp
        } else {
            (pullFraction.coerceIn(0f, 1f) * 14).dp
        }

        val animatedStretchY by animateDpAsState(
            targetValue = targetStretchY,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "analytics_stretch_y"
        )

        if (isLandscape) {
            // ==========================================
            // LANDSCAPE INSIGHTS WINDOW LAYOUT
            // Single compact top bar + 2-column split panes
            // ==========================================
            val onRefreshAnalytics: () -> Unit = {
                coroutineScope.launch {
                    isRefreshing = true
                    try {
                        val startTime = System.currentTimeMillis()
                        val granted = hasUsageStatsPermission(context)
                        hasPermission = granted
                        if (granted) {
                            val result = withContext(Dispatchers.IO) {
                                fetchRealUsageStats(context, isWeekSelected)
                            }
                            allAppsList = result.apps
                            totalScreenTimeMinutes = result.totalMinutes
                            if (isWeekSelected) {
                                weeklyGraphState = withContext(Dispatchers.IO) {
                                    fetchWeeklyScreenTimeStats(context)
                                }
                            }
                        } else {
                            val fallback = getFallbackApps(isWeekSelected)
                            allAppsList = fallback
                            totalScreenTimeMinutes = fallback.sumOf { it.minutes }
                            if (isWeekSelected) {
                                weeklyGraphState = getFallbackWeeklyScreenTimeState()
                            }
                        }
                        val elapsed = System.currentTimeMillis() - startTime
                        if (elapsed < 600L) {
                            delay(600L - elapsed)
                        }
                    } catch (_: Exception) {
                        // ignore
                    } finally {
                        isRefreshing = false
                    }
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Single Compact Top Bar: Insights (left) | Today / Week pill (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Insights",
                        color = AppTheme.primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.testTag("insights_title")
                    )

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AppTheme.surfaceColor)
                            .border(1.dp, AppTheme.cardBorder, CircleShape)
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val todayInteractionSource = remember { MutableInteractionSource() }
                        val isTodayPressed by todayInteractionSource.collectIsPressedAsState()
                        val todayTabScale by animateFloatAsState(
                            targetValue = if (isTodayPressed) 1.06f else 1.0f,
                            animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                            label = "landscape_today_tab_scale"
                        )

                        Box(
                            modifier = Modifier
                                .scale(todayTabScale)
                                .clip(CircleShape)
                                .background(if (!isWeekSelected) AppTheme.selectedPillBg else Color.Transparent)
                                .clickable(
                                    interactionSource = todayInteractionSource,
                                    indication = null
                                ) {
                                    if (isWeekSelected) {
                                        TactileHaptics.lightTick(view)
                                        selectInsightsTab(false)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("toggle_today"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Today",
                                color = if (!isWeekSelected) AppTheme.primaryText else AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 14.sp,
                                fontWeight = if (!isWeekSelected) FontWeight.Medium else FontWeight.Normal
                            )
                        }

                        val weekInteractionSource = remember { MutableInteractionSource() }
                        val isWeekPressed by weekInteractionSource.collectIsPressedAsState()
                        val weekTabScale by animateFloatAsState(
                            targetValue = if (isWeekPressed) 1.06f else 1.0f,
                            animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                            label = "landscape_week_tab_scale"
                        )

                        Box(
                            modifier = Modifier
                                .scale(weekTabScale)
                                .clip(CircleShape)
                                .background(if (isWeekSelected) AppTheme.selectedPillBg else Color.Transparent)
                                .clickable(
                                    interactionSource = weekInteractionSource,
                                    indication = null
                                ) {
                                    if (!isWeekSelected) {
                                        TactileHaptics.lightTick(view)
                                        selectInsightsTab(true)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("toggle_week"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Week",
                                color = if (isWeekSelected) AppTheme.primaryText else AppTheme.secondaryText,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 14.sp,
                                fontWeight = if (isWeekSelected) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefreshAnalytics,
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
                    if (!isWeekSelected) {
                        // TODAY TAB: 2-Column Split (~38% Left Summary | ~62% Right Scrollable Apps)
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = animatedStretchY.toPx()
                                }
                                .padding(start = 16.dp, end = 20.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Left Column (~38%): Big summary stat card (single "Screen time" label inside)
                            Column(
                                modifier = Modifier
                                    .weight(0.38f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (!hasPermission) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(AppTheme.surfaceColor)
                                            .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(16.dp))
                                            .clickable {
                                                try {
                                                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                    }
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("grant_usage_access_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LockOpen,
                                            contentDescription = "Grant Access",
                                            tint = AppTheme.usageYellow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Grant Usage Access for real screen time",
                                            color = AppTheme.secondaryText,
                                            fontFamily = AppTheme.fontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Normal
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(AppTheme.surfaceColor)
                                        .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                                        .padding(vertical = 36.dp, horizontal = 16.dp)
                                        .testTag("total_screen_time_card"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = formatScreenTime(totalScreenTimeMinutes),
                                            color = getUsageColor(totalScreenTimeMinutes, isLight = AppTheme.isLight),
                                            fontFamily = AppTheme.fontFamily,
                                            fontSize = 42.sp,
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = (-0.5).sp,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            maxLines = 1,
                                            modifier = Modifier.testTag("total_screen_time_value")
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PhoneAndroid,
                                                contentDescription = "Screen time",
                                                tint = AppTheme.secondaryText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Screen time",
                                                color = AppTheme.secondaryText,
                                                fontFamily = AppTheme.fontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }

                            // Right Column (~62%): Independently scrollable app usage breakdown card
                            Column(
                                modifier = Modifier
                                    .weight(0.62f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(AppTheme.surfaceColor)
                                    .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                                    .testTag("top_apps_card")
                            ) {
                                if (allAppsList.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No app usage recorded yet for this period.",
                                            color = AppTheme.secondaryText,
                                            fontFamily = AppTheme.fontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Normal
                                        )
                                    }
                                } else {
                                    val displayedApps = if (showAllApps) allAppsList else allAppsList.take(5)
                                    displayedApps.forEachIndexed { index, app ->
                                        AppUsageRow(
                                            app = app,
                                            topAppMinutes = topAppMinutes,
                                            index = index
                                        )
                                        if (index < displayedApps.lastIndex) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(1.dp)
                                                    .background(AppTheme.dividerColor)
                                            )
                                        }
                                    }

                                    if (allAppsList.size > 5) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(AppTheme.iconBadgeBg)
                                                    .border(1.dp, AppTheme.cardBorder, CircleShape)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        TactileHaptics.lightTick(view)
                                                        showAllApps = !showAllApps
                                                    }
                                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                                                    .testTag("show_all_apps_button"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (showAllApps) "Show less" else "Show all",
                                                    color = AppTheme.secondaryText,
                                                    fontFamily = AppTheme.fontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Icon(
                                                    imageVector = if (showAllApps) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                    contentDescription = if (showAllApps) "Show less" else "Show all",
                                                    tint = AppTheme.secondaryText,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // WEEK TAB: 2-Column Split, Independently Scrollable (~46% Left | ~54% Right)
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = animatedStretchY.toPx()
                                }
                                .padding(start = 16.dp, end = 20.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Left Column (~46%): Weekly total card + interactive bar-graph card + legend pill
                            Column(
                                modifier = Modifier
                                    .weight(0.46f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!hasPermission) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(AppTheme.surfaceColor)
                                            .clickable {
                                                try {
                                                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                    }
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("grant_usage_access_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LockOpen,
                                            contentDescription = "Grant Access",
                                            tint = AppTheme.usageYellow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Grant Usage Access for real screen time",
                                            color = AppTheme.secondaryText,
                                            fontFamily = AppTheme.fontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = AppTheme.adaptiveWeight(FontWeight.Medium)
                                        )
                                    }
                                }

                                // Weekly total summary card
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(AppTheme.surfaceColor)
                                        .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                                        .padding(vertical = 20.dp, horizontal = 16.dp)
                                        .testTag("total_screen_time_card"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formatScreenTime(totalScreenTimeMinutes),
                                            color = getUsageColor(totalScreenTimeMinutes, isLight = AppTheme.isLight),
                                            fontFamily = AppTheme.fontFamily,
                                            fontSize = 38.sp,
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = (-0.5).sp,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            maxLines = 1,
                                            modifier = Modifier.testTag("total_screen_time_value")
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PhoneAndroid,
                                                contentDescription = "Screen time",
                                                tint = AppTheme.secondaryText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Screen time",
                                                color = AppTheme.secondaryText,
                                                fontFamily = AppTheme.fontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Normal
                                            )
                                        }
                                    }
                                }

                                // Interactive bar-graph card adapted cleanly for left column width
                                weeklyGraphState?.let { graphState ->
                                    WeeklyScreenTimeGraphCard(
                                        state = graphState,
                                        isCompact = true
                                    )
                                }

                                // Bottom usage legend pill
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(CircleShape)
                                        .background(AppTheme.surfaceColor)
                                        .border(1.dp, AppTheme.cardBorder, CircleShape)
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("legend_card")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LegendItem(color = AppTheme.usageGreen, label = "Light")
                                        LegendItem(color = AppTheme.usageYellow, label = "15m+")
                                        LegendItem(color = AppTheme.usageOrange, label = "45m+")
                                        LegendItem(color = AppTheme.usageRed, label = "90m+")
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // Right Column (~54%): Vertically scrollable app usage breakdown card with Show all toggle
                            Column(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(AppTheme.surfaceColor)
                                        .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                                        .padding(horizontal = 20.dp, vertical = 14.dp)
                                        .testTag("top_apps_card")
                                ) {
                                    if (allAppsList.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 20.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "No app usage recorded yet for this period.",
                                                color = AppTheme.secondaryText,
                                                fontFamily = AppTheme.fontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Normal
                                            )
                                        }
                                    } else {
                                        val displayedApps = if (showAllApps) allAppsList else allAppsList.take(5)
                                        displayedApps.forEachIndexed { index, app ->
                                            AppUsageRow(
                                                app = app,
                                                topAppMinutes = topAppMinutes,
                                                index = index
                                            )
                                            if (index < displayedApps.lastIndex) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(1.dp)
                                                        .background(AppTheme.dividerColor)
                                                )
                                            }
                                        }

                                        if (allAppsList.size > 5) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Box(
                                                modifier = Modifier.fillMaxWidth(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(AppTheme.iconBadgeBg)
                                                        .border(1.dp, AppTheme.cardBorder, CircleShape)
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) {
                                                            TactileHaptics.lightTick(view)
                                                            showAllApps = !showAllApps
                                                        }
                                                        .padding(horizontal = 18.dp, vertical = 8.dp)
                                                        .testTag("show_all_apps_button"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (showAllApps) "Show less" else "Show all",
                                                        color = AppTheme.secondaryText,
                                                        fontFamily = AppTheme.fontFamily,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Icon(
                                                        imageVector = if (showAllApps) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                        contentDescription = if (showAllApps) "Show less" else "Show all",
                                                        tint = AppTheme.secondaryText,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        } else {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                coroutineScope.launch {
                    isRefreshing = true
                    try {
                        val startTime = System.currentTimeMillis()
                        val granted = hasUsageStatsPermission(context)
                        hasPermission = granted
                        if (granted) {
                            val result = withContext(Dispatchers.IO) {
                                fetchRealUsageStats(context, isWeekSelected)
                            }
                            allAppsList = result.apps
                            totalScreenTimeMinutes = result.totalMinutes
                            if (isWeekSelected) {
                                weeklyGraphState = withContext(Dispatchers.IO) {
                                    fetchWeeklyScreenTimeStats(context)
                                }
                            }
                        } else {
                            val fallback = getFallbackApps(isWeekSelected)
                            allAppsList = fallback
                            totalScreenTimeMinutes = fallback.sumOf { it.minutes }
                            if (isWeekSelected) {
                                weeklyGraphState = getFallbackWeeklyScreenTimeState()
                            }
                        }
                        val elapsed = System.currentTimeMillis() - startTime
                        if (elapsed < 600L) {
                            delay(600L - elapsed)
                        }
                    } catch (e: Exception) {
                        // ignore
                    } finally {
                        isRefreshing = false
                    }
                }
            },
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
                    .graphicsLayer {
                        translationY = animatedStretchY.toPx()
                    }
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = headerHeightDp + 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

            // Subtle permission banner if usage access is not yet enabled
            if (!hasPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AppTheme.surfaceColor)
                        .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(18.dp))
                        .clickable {
                            try {
                                val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                // Ignore
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("grant_usage_access_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "Grant Access",
                        tint = AppTheme.usageYellow,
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
                Spacer(modifier = Modifier.height(14.dp))
            }

            // ==========================================
            // 3. TOP CARD: TOTAL SCREEN ON TIME (single "Screen time" label inside)
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                    .padding(vertical = 28.dp, horizontal = 20.dp)
                    .testTag("total_screen_time_card"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatScreenTime(totalScreenTimeMinutes),
                        color = getUsageColor(totalScreenTimeMinutes, isLight = AppTheme.isLight),
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.testTag("total_screen_time_value")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = "Screen time",
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Screen time",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ==========================================
            // 4. MIDDLE CARD: TOP 5 MOST USED APPS
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("top_apps_card")
            ) {
                if (allAppsList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No app usage recorded yet for this period.",
                            color = AppTheme.secondaryText,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                } else {
                    val displayedApps = if (showAllApps) allAppsList else allAppsList.take(5)
                    displayedApps.forEachIndexed { index, app ->
                        AppUsageRow(
                            app = app,
                            topAppMinutes = topAppMinutes,
                            index = index
                        )
                        if (index < displayedApps.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(AppTheme.dividerColor)
                            )
                        }
                    }

                    // Centered pill button below 5th app to reveal the rest of the apps
                    if (allAppsList.size > 5) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AppTheme.iconBadgeBg)
                                    .border(1.dp, AppTheme.cardBorder, CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        TactileHaptics.lightTick(view)
                                        showAllApps = !showAllApps
                                    }
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                                    .testTag("show_all_apps_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (showAllApps) "Show less" else "Show all",
                                    color = AppTheme.secondaryText,
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Icon(
                                    imageVector = if (showAllApps) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (showAllApps) "Show less" else "Show all",
                                    tint = AppTheme.secondaryText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ==========================================
            // 4b. WEEKLY GRAPH CARD (Week tab ONLY)
            // ==========================================
            if (isWeekSelected) {
                weeklyGraphState?.let { graphState ->
                    WeeklyScreenTimeGraphCard(state = graphState)
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // ==========================================
            // 5. LEGEND CARD: 4 COLOR THRESHOLDS
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, CircleShape)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("legend_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendItem(color = AppTheme.usageGreen, label = "Light")
                    LegendItem(color = AppTheme.usageYellow, label = "15m+")
                    LegendItem(color = AppTheme.usageOrange, label = "45m+")
                    LegendItem(color = AppTheme.usageRed, label = "90m+")
                }
            }

            Spacer(modifier = Modifier.height(110.dp))
        }
    }

    // ==========================================
    // 2. MIDDLE MASKING LAYER (Fixed Top)
    // ==========================================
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

    // ==========================================
    // 3. TOP LAYER (Fixed Top): "Insights" + "Today / Week"
    // ==========================================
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
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.testTag("insights_title")
            )

            // Today / Week segmented pill toggle
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AppTheme.surfaceColor)
                    .border(1.dp, AppTheme.cardBorder, CircleShape)
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Today segment
                val todayInteractionSource = remember { MutableInteractionSource() }
                val isTodayPressed by todayInteractionSource.collectIsPressedAsState()
                val todayTabScale by animateFloatAsState(
                    targetValue = if (isTodayPressed) 1.06f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                    label = "today_tab_scale"
                )

                Box(
                    modifier = Modifier
                        .scale(todayTabScale)
                        .clip(CircleShape)
                        .background(if (!isWeekSelected) AppTheme.selectedPillBg else Color.Transparent)
                        .clickable(
                            interactionSource = todayInteractionSource,
                            indication = null
                        ) {
                            if (isWeekSelected) {
                                TactileHaptics.lightTick(view)
                                selectInsightsTab(false)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                        .testTag("toggle_today"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Today",
                        color = if (!isWeekSelected) AppTheme.primaryText else AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (!isWeekSelected) FontWeight.Medium else FontWeight.Normal
                    )
                }

                // Week segment
                val weekInteractionSource = remember { MutableInteractionSource() }
                val isWeekPressed by weekInteractionSource.collectIsPressedAsState()
                val weekTabScale by animateFloatAsState(
                    targetValue = if (isWeekPressed) 1.06f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                    label = "week_tab_scale"
                )

                Box(
                    modifier = Modifier
                        .scale(weekTabScale)
                        .clip(CircleShape)
                        .background(if (isWeekSelected) AppTheme.selectedPillBg else Color.Transparent)
                        .clickable(
                            interactionSource = weekInteractionSource,
                            indication = null
                        ) {
                            if (!isWeekSelected) {
                                TactileHaptics.lightTick(view)
                                selectInsightsTab(true)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                        .testTag("toggle_week"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Week",
                        color = if (isWeekSelected) AppTheme.primaryText else AppTheme.secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (isWeekSelected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }
    }
        }
}
}

/**
 * App usage row with squircle icon, name, formatted time, and proportional colored progress bar.
 */
@Composable
private fun AppUsageRow(
    app: AppUsageItem,
    topAppMinutes: Int,
    index: Int
) {
    val barColor = screenTimeUsageColor(app.minutes, isLight = AppTheme.isLight, forText = false)
    val textColor = screenTimeUsageColor(app.minutes, isLight = AppTheme.isLight, forText = true)
    val progressFraction = (app.minutes.toFloat() / maxOf(topAppMinutes.toFloat(), 1f)).coerceIn(0.05f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = tween(durationMillis = 600),
        label = "app_progress_$index"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag("app_row_$index"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // App Icon (40dp x 40dp monochrome container with 12.dp radius)
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppTheme.iconBadgeBg)
                .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (app.iconBitmap != null) {
                Image(
                    bitmap = app.iconBitmap,
                    contentDescription = app.name,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                FallbackAppIcon(appName = app.name)
            }
        }

        // Details column: Name & Duration, then slim 4.dp Progress Bar
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = app.name,
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = formatScreenTime(app.minutes),
                    color = textColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            // Slim 4.dp horizontal progress bar track with smooth semantic fill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(AppTheme.progressBarTrack)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
    }
}

/**
 * High-fidelity fallback app icons matching the aesthetics in the reference screenshot.
 */
@Composable
private fun FallbackAppIcon(appName: String) {
    when (appName.lowercase()) {
        "photo editor" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFE11D48), Color(0xFF9333EA))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val radius = size.minDimension / 4f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(Color.White, radius = radius, center = center)
                    for (i in 0 until 6) {
                        val angle = (i * 60) * (Math.PI / 180.0)
                        val offset = Offset(
                            center.x + (radius * 1.3f * Math.cos(angle)).toFloat(),
                            center.y + (radius * 1.3f * Math.sin(angle)).toFloat()
                        )
                        drawCircle(Color.White.copy(alpha = 0.85f), radius = radius * 0.7f, center = offset)
                    }
                }
            }
        }
        "insight timer" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1C1917)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(24.dp)) {
                    drawArc(
                        color = Color(0xFFD97706),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = true,
                        size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.8f),
                        topLeft = Offset(0f, size.height * 0.2f)
                    )
                }
            }
        }
        "youtube" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF0000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        "gallery" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val colors = listOf(
                        Color(0xFFF43F5E), Color(0xFFEAB308),
                        Color(0xFF10B981), Color(0xFF06B6D4),
                        Color(0xFF8B5CF6)
                    )
                    val radius = size.minDimension / 3.8f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    colors.forEachIndexed { i, col ->
                        val angle = (i * 72) * (Math.PI / 180.0)
                        val offset = Offset(
                            center.x + (radius * 1.1f * Math.cos(angle)).toFloat(),
                            center.y + (radius * 1.1f * Math.sin(angle)).toFloat()
                        )
                        drawCircle(col, radius = radius * 0.75f, center = offset)
                    }
                }
            }
        }
        "creative studio" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0284C7), Color(0xFF4F46E5))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(size.width * 0.15f, size.height * 0.15f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.7f, size.height * 0.55f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                    )
                    drawLine(
                        color = Color(0xFF38BDF8),
                        start = Offset(size.width * 0.25f, size.height * 0.45f),
                        end = Offset(size.width * 0.65f, size.height * 0.35f),
                        strokeWidth = 3f
                    )
                }
            }
        }
        "chrome" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(24.dp)) {
                    drawCircle(Color(0xFFEA4335), radius = size.minDimension / 2.2f)
                    drawCircle(Color(0xFFFBBC05), radius = size.minDimension / 3.0f)
                    drawCircle(Color(0xFF34A853), radius = size.minDimension / 4.0f)
                    drawCircle(Color(0xFF4285F4), radius = size.minDimension / 5.2f)
                }
            }
        }
        "spotify" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1DB954)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    drawCircle(Color.Black, radius = size.minDimension / 2.2f)
                    drawCircle(Color(0xFF1DB954), radius = size.minDimension / 3.2f)
                }
            }
        }
        "settings" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF374151)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        "clock" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F172A)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF262626)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appName.take(1).uppercase(),
                    color = Color.White,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Single dot + label entry in the legend pill card.
 */
@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

/**
 * Smooth usage color interpolation aligned with Light (<15m), 15m+, 45m+, 90m+.
 */
fun getUsageColor(minutes: Int, isLight: Boolean = false): Color =
    screenTimeUsageColor(minutes, isLight = isLight, forText = true)

/**
 * Format total screen time or app usage into clean "45m" or "2h 14m" string.
 */
fun formatScreenTime(minutes: Int): String {
    return if (minutes >= 60) {
        val h = minutes / 60
        val m = minutes % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    } else {
        "${minutes}m"
    }
}

/**
 * Check if the application has been granted PACKAGE_USAGE_STATS permission.
 */
fun hasUsageStatsPermission(context: Context): Boolean = com.example.util.hasUsageStatsPermission(context)

/**
 * Query 100% real foreground usage statistics from UsageStatsManager using UsageEvents.
 * Time boundaries:
 * - Today: 00:00:00.000 local midnight to System.currentTimeMillis()
 * - Week: 6 days ago at 00:00:00.000 local midnight to System.currentTimeMillis()
 */
fun fetchRealUsageStats(context: Context, isWeek: Boolean): UsageResult {
    return try {
        val startOfDay = Calendar.getInstance().apply {
            if (isWeek) {
                add(Calendar.DAY_OF_YEAR, -6)
            }
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val endTime = System.currentTimeMillis()
        val appUsageMillis = getExactUsageMap(context, startOfDay, endTime)

        val pm = context.packageManager

        // 1. Build launchablePackages set using ACTION_MAIN with CATEGORY_LAUNCHER and CATEGORY_INFO
        val launchablePackages = mutableSetOf<String>()
        try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val launcherActivities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
            for (res in launcherActivities) {
                res.activityInfo?.packageName?.let { launchablePackages.add(it) }
            }

            val infoIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_INFO)
            val infoActivities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(infoIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(infoIntent, 0)
            }
            for (res in infoActivities) {
                res.activityInfo?.packageName?.let { launchablePackages.add(it) }
            }
        } catch (_: Exception) {}

        // 2. Exclude non-app system packages from both the app list and total screen time
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val defaultLauncherPkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )?.activityInfo?.packageName
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }

        val excludedPackages = setOfNotNull(
            defaultLauncherPkg,
            "com.sec.android.app.launcher",
            "com.android.systemui",
            "android",
            "com.google.android.permissioncontroller",
            "com.samsung.android.permissioncontroller",
            "com.samsung.android.honeyboard",
            "com.samsung.android.app.aodservice",
            "com.samsung.android.app.cocktailbarservice"
        )

        // 3. Filter appUsageMillis to only include packages present in launchablePackages (and not in excludedPackages)
        val validUserApps = appUsageMillis.filter { (pkg, millis) ->
            millis > 0L && pkg in launchablePackages && pkg !in excludedPackages
        }

        // 4. Compute each app's displayed minutes via (millis / 60_000L).toInt() (for apps with millis >= 60_000L)
        val filteredApps = validUserApps
            .filter { (_, millis) -> millis >= 60_000L }
            .mapNotNull { (pkg, millis) ->
                try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    val label = pm.getApplicationLabel(appInfo).toString()
                    val iconDrawable = pm.getApplicationIcon(pkg)
                    val bitmap = drawableToBitmap(iconDrawable)
                    val minutes = (millis / 60_000L).toInt()
                    AppUsageItem(
                        name = label,
                        packageName = pkg,
                        minutes = minutes,
                        iconBitmap = bitmap?.asImageBitmap()
                    )
                } catch (_: Exception) {
                    null
                }
            }
            .sortedByDescending { it.minutes }

        // 5. Compute totalMinutes from the sum of appUsageMillis across those exact same valid launchable user apps
        val totalUserAppMillis = validUserApps.values.sum()
        val totalMinutes = (totalUserAppMillis / 60_000L).toInt()

        UsageResult(filteredApps, totalMinutes)
    } catch (e: Exception) {
        UsageResult(emptyList(), 0)
    }
}

/**
 * Convert Android Drawable into Bitmap safely.
 */
private fun drawableToBitmap(drawable: Drawable, sizePx: Int = 120): Bitmap? {
    return try {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap
    } catch (e: Exception) {
        null
    }
}

/**
 * Sample fallback data matching reference screenshot (only used when permission is NOT granted).
 */
private fun getFallbackApps(isWeek: Boolean): List<AppUsageItem> {
    val factor = if (isWeek) 6 else 1
    return listOf(
        AppUsageItem(name = "Photo Editor", packageName = "com.photo.editor", minutes = 17 * factor),
        AppUsageItem(name = "Insight Timer", packageName = "com.insight.timer", minutes = 14 * factor),
        AppUsageItem(name = "YouTube", packageName = "com.google.android.youtube", minutes = 6 * factor),
        AppUsageItem(name = "Gallery", packageName = "com.sec.android.gallery3d", minutes = 2 * factor),
        AppUsageItem(name = "Creative Studio", packageName = "com.creative.studio", minutes = 1 * factor),
        AppUsageItem(name = "Chrome", packageName = "com.android.chrome", minutes = 1 * factor),
        AppUsageItem(name = "Spotify", packageName = "com.spotify.music", minutes = 1 * factor),
        AppUsageItem(name = "Settings", packageName = "com.android.settings", minutes = 1 * factor),
        AppUsageItem(name = "Clock", packageName = "com.google.android.deskclock", minutes = 1 * factor)
    )
}

/**
 * Custom Pull-to-Refresh indicator with various small white dots spinning radially,
 * matching the pitch-black OLED minimal aesthetic and identical to Window 2.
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


