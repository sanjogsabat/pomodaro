package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.haptics.TactileHaptics
import com.example.repository.AppCategory
import com.example.repository.BucketImpulsePoint
import com.example.repository.DailyInsightPoint
import com.example.repository.SegregatedAppUsage
import com.example.repository.TodayInsightsSnapshot
import com.example.repository.WeekInsightsSnapshot
import com.example.ui.theme.AppTheme
import com.example.util.InstalledAppsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val InsightsCardShape = RoundedCornerShape(22.dp)
private val InsightsRatioEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val BucketRanges = listOf("05–11h", "11–17h", "17–22h", "22–05h")
private val BucketDisplayNames = listOf("Morning", "Afternoon", "Evening", "Night")
private val BucketFullRanges = listOf("5–11 AM", "11 AM–5 PM", "5–10 PM", "10 PM–5 AM")

fun formatInsightDuration(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    return if (safe >= 60) {
        val h = safe / 60
        val m = safe % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    } else {
        "${safe}m"
    }
}

private fun formatTodayDateLabel(): String {
    return try {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
    } catch (_: Exception) {
        "Today"
    }
}

/**
 * Shared soft radial glow dot matching our precision-chrono signature style.
 * Always draw in an unclipped Canvas so the halo never clips.
 */
@Composable
private fun rememberGlowColor(): Pair<Color, Color> {
    return AppTheme.accentAmber to AppTheme.accentCoral
}

/**
 * Card 1 (Today): YOUR BALANCE TODAY — Full-width Hero Card.
 * Combines Deep Focus (with mini 180° focus arc), Screen Time (with delta vs 7d avg),
 * and an animated 3-segment Productive / Restricted / Other ratio bar.
 */
@Composable
fun BalanceTodayHeroCard(
    snapshot: TodayInsightsSnapshot,
    modifier: Modifier = Modifier
) {
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val primaryText = AppTheme.primaryText
    val secondaryText = AppTheme.secondaryText
    val dividerColor = AppTheme.dividerColor
    val trackColor = AppTheme.progressBarTrack
    val dateLabel = remember { formatTodayDateLabel() }

    val summaryLine = if (snapshot.longestFocusStretchMinutes > 0) {
        "$dateLabel · Longest focus ${formatInsightDuration(snapshot.longestFocusStretchMinutes)}"
    } else {
        "$dateLabel · Calm start to the day"
    }

    val focusTargetMinutes = maxOf(60f, snapshot.deepFocusMinutes.toFloat())
    val targetFocusSweep = if (snapshot.deepFocusMinutes > 0) {
        (snapshot.deepFocusMinutes.toFloat() / focusTargetMinutes).coerceIn(0.06f, 1f)
    } else {
        0f
    }
    var arcEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { arcEntered = true }
    val animatedFocusSweep by animateFloatAsState(
        targetValue = if (arcEntered) targetFocusSweep else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 220f),
        label = "balance_focus_arc"
    )

    val focusDeltaText = when {
        snapshot.focusDeltaMinutesVsYesterday > 0 ->
            "+${snapshot.focusDeltaMinutesVsYesterday}m vs yesterday"
        snapshot.completedSessions > 0 ->
            "${snapshot.completedSessions} ${if (snapshot.completedSessions == 1) "session" else "sessions"} done"
        else -> "0 sessions done"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .insightsRubberLightTile(
                tileId = "today_balance",
                cornerRadius = 22.dp,
                expandAmount = 0.03f
            )
            .clip(InsightsCardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, InsightsCardShape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentAmber.copy(alpha = if (isLight) 0.06f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(0f, 0f),
                        radius = size.minDimension * 0.95f
                    ),
                    center = Offset(0f, 0f),
                    radius = size.minDimension * 0.95f
                )
            }
            .padding(18.dp)
            .testTag("total_screen_time_card")
    ) {
        // Top label block
        Text(
            text = "YOUR BALANCE TODAY",
            color = secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = summaryLine,
            color = secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Middle split row: Deep Focus | Screen Time
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left half: Deep Focus + Mini Semi-Circular Arc
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Deep Focus",
                        color = if (isLight) AppTheme.accentAmberDeep else accentAmber,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatInsightDuration(snapshot.deepFocusMinutes),
                        color = primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = focusDeltaText,
                        color = secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Unclipped mini 180° focus arc gauge
                Canvas(modifier = Modifier.size(width = 46.dp, height = 28.dp)) {
                    val strokePx = 5.dp.toPx()
                    val diameter = size.width - strokePx
                    val topLeft = Offset(strokePx / 2f, size.height - (diameter / 2f) - strokePx / 2f)
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = trackColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    if (animatedFocusSweep > 0.005f) {
                        val sweepDeg = 180f * animatedFocusSweep
                        drawArc(
                            brush = Brush.horizontalGradient(listOf(accentAmber, accentCoral)),
                            startAngle = 180f,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        val tipAngleRad = Math.toRadians((180f + sweepDeg).toDouble())
                        val r = diameter / 2f
                        val cx = topLeft.x + r
                        val cy = topLeft.y + r
                        val tipX = cx + r * cos(tipAngleRad).toFloat()
                        val tipY = cy + r * sin(tipAngleRad).toFloat()
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentAmber.copy(alpha = if (isLight) 0.45f else 0.70f),
                                    Color.Transparent
                                ),
                                center = Offset(tipX, tipY),
                                radius = 7.dp.toPx()
                            ),
                            radius = 7.dp.toPx(),
                            center = Offset(tipX, tipY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 2.25.dp.toPx(),
                            center = Offset(tipX, tipY)
                        )
                    }
                }
            }

            // Subtle vertical hairline divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(46.dp)
                    .background(dividerColor)
            )

            // Right half: Screen Time + phone icon
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Screen Time",
                        color = secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatInsightDuration(snapshot.totalScreenTimeMinutes),
                        color = primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("total_screen_time_value")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val deltaPct = snapshot.screenTimeDeltaPercentVs7dAvg
                    val deltaText = when {
                        deltaPct == null -> "7d avg pending"
                        deltaPct <= 0 -> "↓ ${abs(deltaPct)}% vs 7d avg"
                        else -> "↑ $deltaPct% vs 7d avg"
                    }
                    val deltaColor = when {
                        deltaPct == null -> secondaryText
                        deltaPct <= 0 -> if (isLight) AppTheme.accentAmberDeep else accentAmber
                        else -> accentCoral
                    }
                    Text(
                        text = deltaText,
                        color = deltaColor,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Outlined.PhoneAndroid,
                    contentDescription = "Screen Time",
                    tint = secondaryText.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Bottom 3-Segment Ratio Bar
        ThreeSegmentRatioBar(
            productiveMinutes = snapshot.productiveMinutes,
            restrictedMinutes = snapshot.restrictedMinutes,
            otherMinutes = snapshot.otherMinutes,
            totalMinutes = snapshot.totalScreenTimeMinutes
        )
    }
}

@Composable
private fun ThreeSegmentRatioBar(
    productiveMinutes: Int,
    restrictedMinutes: Int,
    otherMinutes: Int,
    totalMinutes: Int
) {
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val otherColor = if (isLight) Color(0xFFD4D4D8) else Color(0xFF2C2C2E)
    val otherLabelColor = AppTheme.primaryText.copy(alpha = 0.85f)
    val secondaryText = AppTheme.secondaryText

    val sumParts = productiveMinutes + restrictedMinutes + otherMinutes
    val denominator = maxOf(totalMinutes, sumParts)

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val targetProd = if (denominator > 0) productiveMinutes.toFloat() / denominator else 0f
    val targetRest = if (denominator > 0) restrictedMinutes.toFloat() / denominator else 0f
    val targetOther = if (denominator > 0) otherMinutes.toFloat() / denominator else 0f

    val animProd by animateFloatAsState(
        targetValue = if (entered) targetProd else 0f,
        animationSpec = tween(durationMillis = 600, easing = InsightsRatioEasing),
        label = "ratio_prod"
    )
    val animRest by animateFloatAsState(
        targetValue = if (entered) targetRest else 0f,
        animationSpec = tween(durationMillis = 600, easing = InsightsRatioEasing),
        label = "ratio_rest"
    )
    val animOther by animateFloatAsState(
        targetValue = if (entered) targetOther else 0f,
        animationSpec = tween(durationMillis = 600, easing = InsightsRatioEasing),
        label = "ratio_other"
    )

    if (denominator <= 0) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(AppTheme.progressBarTrack),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No usage recorded yet",
                color = secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal
            )
        }
    } else {
        val activeSegments = buildList {
            if (productiveMinutes > 0 && animProd > 0.005f) {
                add(RatioSegment("prod", animProd, targetProd, accentAmber, Color(0xFF121214), FontWeight.SemiBold))
            }
            if (restrictedMinutes > 0 && animRest > 0.005f) {
                add(RatioSegment("rest", animRest, targetRest, accentCoral, Color.White, FontWeight.SemiBold))
            }
            if (otherMinutes > 0 && animOther > 0.005f) {
                add(RatioSegment("other", animOther, targetOther, otherColor, otherLabelColor, FontWeight.Medium))
            }
        }

        if (activeSegments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppTheme.progressBarTrack)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp)),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                activeSegments.forEach { seg ->
                    val pct = (seg.exactFraction * 100f).roundToInt()
                    Box(
                        modifier = Modifier
                            .weight(seg.animatedWeight.coerceAtLeast(0.01f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(seg.color),
                        contentAlignment = Alignment.Center
                    ) {
                        if (seg.exactFraction >= 0.18f) {
                            Text(
                                text = "$pct%",
                                color = seg.labelColor,
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp,
                                fontWeight = seg.labelWeight,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        RatioLegendDot(
            color = accentAmber,
            label = "Productive (${formatInsightDuration(productiveMinutes)})",
            modifier = Modifier.weight(1f, fill = false)
        )
        RatioLegendDot(
            color = accentCoral,
            label = "Restricted (${formatInsightDuration(restrictedMinutes)})",
            modifier = Modifier.weight(1f, fill = false)
        )
        RatioLegendDot(
            color = otherColor,
            label = "Other (${formatInsightDuration(otherMinutes)})",
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

private data class RatioSegment(
    val key: String,
    val animatedWeight: Float,
    val exactFraction: Float,
    val color: Color,
    val labelColor: Color,
    val labelWeight: FontWeight
)

@Composable
private fun RatioLegendDot(
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Card 2 (Today): 2-Column Side-by-Side Square Metric Row
 * Left: Blocked Temptations | Right: Pickups & Pace
 */
@Composable
fun TodaySquareMetricsRow(
    snapshot: TodayInsightsSnapshot,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val bypassTotal = snapshot.tempUnlocksToday + snapshot.heartsUsedToday
    val blockedFooter = if (snapshot.blockedAttemptsCount > 0 && snapshot.topTriggerAppName != null) {
        "Top: ${snapshot.topTriggerAppName} (${snapshot.topTriggerAttempts}) · $bypassTotal bypass"
    } else {
        "$bypassTotal bypasses · Staying steady"
    }
    val paceFooter = "Goals ${snapshot.goalsCompletedToday}/${snapshot.goalsTotalToday} · Limits ${snapshot.limitsUnderToday}/${snapshot.limitsTotalActive}"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SquareStatCard(
            tileId = "today_blocked",
            icon = Icons.Outlined.Shield,
            iconTint = AppTheme.accentCoral,
            label = "Blocked",
            bigValue = "${snapshot.blockedAttemptsCount}",
            subLabel = "attempts prevented",
            footer = blockedFooter,
            onClick = { TactileHaptics.lightTick(view) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("blocked_metric_card")
        )

        SquareStatCard(
            tileId = "today_pickups",
            icon = Icons.Outlined.PhoneAndroid,
            iconTint = AppTheme.accentAmber,
            label = "Pickups & Pace",
            bigValue = "${snapshot.phonePickups}",
            subLabel = "pickups today",
            footer = paceFooter,
            onClick = { TactileHaptics.lightTick(view) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("pickups_metric_card")
        )
    }
}

@Composable
private fun SquareStatCard(
    tileId: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    bigValue: String,
    subLabel: String,
    footer: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .insightsRubberLightTile(
                tileId = tileId,
                cornerRadius = 22.dp,
                expandAmount = 0.045f,
                onClick = onClick
            )
            .clip(InsightsCardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, InsightsCardShape)
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = AppTheme.secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = bigValue,
            color = AppTheme.primaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.5).sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
        Text(
            text = subLabel,
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(AppTheme.dividerColor)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = footer,
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Card 3 (Today): When Distractions Peak — Interactive 4-Bucket Impulse Window Card.
 */
@Composable
fun ImpulseWindowCard(
    buckets: List<BucketImpulsePoint>,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val cardBorder = AppTheme.cardBorder
    val primaryText = AppTheme.primaryText
    val secondaryText = AppTheme.secondaryText

    val normalizedBuckets = remember(buckets) {
        (0..3).map { idx ->
            buckets.firstOrNull { it.bucketIndex == idx }
                ?: BucketImpulsePoint(
                    bucketIndex = idx,
                    label = BucketDisplayNames[idx],
                    restrictedMinutes = 0,
                    blockedAttempts = 0
                )
        }
    }

    val scores = remember(normalizedBuckets) {
        normalizedBuckets.map { it.restrictedMinutes + (it.blockedAttempts * 6) }
    }
    val maxScore = remember(scores) { scores.maxOrNull() ?: 0 }
    val defaultBucketIndex = remember(scores, maxScore) {
        if (maxScore > 0) scores.indexOf(maxScore).coerceIn(0, 3) else 2
    }

    var selectedBucketIndex by rememberSaveable(defaultBucketIndex) {
        mutableIntStateOf(defaultBucketIndex)
    }
    val safeSelected = selectedBucketIndex.coerceIn(0, 3)
    val selectedBucket = normalizedBuckets[safeSelected]

    val inactiveTop = if (isLight) Color(0xFFE4E4E7) else Color(0xFF28282E)
    val inactiveBottom = if (isLight) Color(0xFFD4D4D8) else Color(0xFF1A1A1F)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .insightsRubberLightTile(
                tileId = "today_impulse",
                cornerRadius = 22.dp,
                expandAmount = 0.03f
            )
            .clip(InsightsCardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, cardBorder, InsightsCardShape)
            .padding(18.dp)
            .testTag("impulse_window_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = "When Distractions Peak",
                tint = accentAmber,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "When Distractions Peak",
                color = primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            normalizedBuckets.forEachIndexed { idx, bucket ->
                val score = scores[idx]
                val isSelected = idx == safeSelected
                val targetHeightDp = if (maxScore > 0 && score > 0) {
                    (14f + (score.toFloat() / maxScore.toFloat()) * 60f).dp
                } else {
                    14.dp
                }
                val animatedBarHeight by animateDpAsState(
                    targetValue = targetHeightDp,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f),
                    label = "impulse_bar_$idx"
                )
                val showLit = isSelected && score > 0

                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (selectedBucketIndex != idx) {
                                TactileHaptics.lightTick(view)
                                selectedBucketIndex = idx
                            }
                        }
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    // Unclipped bar slot allowing ambient bloom + top white glowing dot
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(84.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(
                            modifier = Modifier
                                .width(38.dp)
                                .height(animatedBarHeight)
                        ) {
                            val cornerPx = 10.dp.toPx()
                            if (showLit) {
                                // Ambient outer radial halo (unclipped)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            accentAmber.copy(alpha = if (isLight) 0.28f else 0.42f),
                                            accentCoral.copy(alpha = if (isLight) 0.12f else 0.18f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width / 2f, size.height * 0.28f),
                                        radius = size.width * 1.15f
                                    ),
                                    radius = size.width * 1.15f,
                                    center = Offset(size.width / 2f, size.height * 0.28f)
                                )
                                drawRoundRect(
                                    brush = Brush.verticalGradient(listOf(accentAmber, accentCoral)),
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                                )
                                // Pure-white glowing dot centered right at the top rim
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            accentAmber.copy(alpha = if (isLight) 0.55f else 0.80f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width / 2f, 0f),
                                        radius = 10.dp.toPx()
                                    ),
                                    radius = 10.dp.toPx(),
                                    center = Offset(size.width / 2f, 0f)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 3.5.dp.toPx(),
                                    center = Offset(size.width / 2f, 0f)
                                )
                            } else {
                                drawRoundRect(
                                    brush = Brush.verticalGradient(listOf(inactiveTop, inactiveBottom)),
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                                )
                                drawRoundRect(
                                    color = cardBorder,
                                    topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                                    size = Size(
                                        (size.width - 1.dp.toPx()).coerceAtLeast(1f),
                                        (size.height - 1.dp.toPx()).coerceAtLeast(1f)
                                    ),
                                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = BucketDisplayNames[idx],
                        color = if (isSelected) primaryText else secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1
                    )
                    Text(
                        text = BucketRanges[idx],
                        color = secondaryText.copy(alpha = 0.75f),
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Normal,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(AppTheme.dividerColor)
        )
        Spacer(modifier = Modifier.height(10.dp))

        val footerText = if (maxScore <= 0) {
            "No distraction spikes recorded yet today"
        } else {
            val prefix = if (safeSelected == defaultBucketIndex) "Peak distraction window" else "Selected window"
            "$prefix: ${BucketDisplayNames[safeSelected]} (${BucketFullRanges[safeSelected]}) · " +
                "${formatInsightDuration(selectedBucket.restrictedMinutes)} restricted · " +
                "${selectedBucket.blockedAttempts} ${if (selectedBucket.blockedAttempts == 1) "block" else "blocks"}"
        }
        Text(
            text = footerText,
            color = secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Card 2 (Week): 2-Column Side-by-Side Square Metric Row
 * Left: Focus Adherence (Circular Ring Gauge) | Right: Weekly Focus (Curved 7-Day Sparkline)
 */
@Composable
fun WeekSquareMetricsRow(
    snapshot: WeekInsightsSnapshot,
    modifier: Modifier = Modifier
) {
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val primaryText = AppTheme.primaryText
    val secondaryText = AppTheme.secondaryText
    val trackColor = AppTheme.progressBarTrack
    val dividerColor = AppTheme.dividerColor

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val targetRing = (snapshot.sessionCompletionPercent.coerceIn(0, 100)) / 100f
    val animRing by animateFloatAsState(
        targetValue = if (entered) targetRing else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 220f),
        label = "adherence_ring"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left: Focus Adherence
        val view = LocalView.current
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .insightsRubberLightTile(
                    tileId = "week_adherence",
                    cornerRadius = 22.dp,
                    expandAmount = 0.045f,
                    onClick = { TactileHaptics.lightTick(view) }
                )
                .clip(InsightsCardShape)
                .background(AppTheme.surfaceColor)
                .border(1.dp, AppTheme.cardBorder, InsightsCardShape)
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Focus Adherence",
                    tint = accentAmber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Focus Adherence",
                    color = secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Unclipped circular ring gauge
                Canvas(modifier = Modifier.size(56.dp)) {
                    val strokePx = 6.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    if (animRing > 0.005f) {
                        val sweep = 360f * animRing
                        drawArc(
                            brush = Brush.sweepGradient(
                                0f to accentAmber,
                                0.5f to accentCoral,
                                1f to accentAmber
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )

                        val tipRad = Math.toRadians((-90f + sweep).toDouble())
                        val r = arcSize.width / 2f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val tx = cx + r * cos(tipRad).toFloat()
                        val ty = cy + r * sin(tipRad).toFloat()

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentAmber.copy(alpha = if (isLight) 0.50f else 0.78f),
                                    Color.Transparent
                                ),
                                center = Offset(tx, ty),
                                radius = 7.dp.toPx()
                            ),
                            radius = 7.dp.toPx(),
                            center = Offset(tx, ty)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 2.5.dp.toPx(),
                            center = Offset(tx, ty)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${snapshot.sessionCompletionPercent}%",
                        color = primaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                    Text(
                        text = "${snapshot.completedSessions} of ${snapshot.totalSessions} sessions",
                        color = secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(dividerColor)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Daily avg: ${formatInsightDuration(snapshot.dailyAvgFocusMinutes)}",
                color = secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right: Weekly Focus + Mini Curved Sparkline
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .insightsRubberLightTile(
                    tileId = "week_focus",
                    cornerRadius = 22.dp,
                    expandAmount = 0.045f,
                    onClick = { TactileHaptics.lightTick(view) }
                )
                .clip(InsightsCardShape)
                .background(AppTheme.surfaceColor)
                .border(1.dp, AppTheme.cardBorder, InsightsCardShape)
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocalFireDepartment,
                    contentDescription = "Weekly Focus",
                    tint = accentAmber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Weekly Focus",
                    color = secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = formatInsightDuration(snapshot.totalFocusMinutes),
                color = primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
            Text(
                text = "${formatInsightDuration(snapshot.dailyAvgFocusMinutes)} daily avg",
                color = secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Normal,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            MiniFocusSparkline(
                dailyPoints = snapshot.dailyPoints,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            )

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(dividerColor)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Restricted: ${formatInsightDuration(snapshot.dailyAvgRestrictedMinutes)}/day",
                color = secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniFocusSparkline(
    dailyPoints: List<DailyInsightPoint>,
    modifier: Modifier = Modifier
) {
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentCoral = AppTheme.accentCoral
    val trackColor = AppTheme.progressBarTrack

    val values = remember(dailyPoints) {
        if (dailyPoints.isEmpty()) List(7) { 0f }
        else dailyPoints.takeLast(7).map { it.focusTimeMinutes.toFloat() }
    }
    val maxVal = remember(values) { values.maxOrNull()?.coerceAtLeast(1f) ?: 1f }
    val hasAny = remember(values) { values.any { it > 0f } }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padTop = 5.dp.toPx()
        val padBottom = 3.dp.toPx()
        val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

        if (!hasAny || values.size < 2) {
            drawLine(
                color = trackColor,
                start = Offset(0f, h - padBottom),
                end = Offset(w, h - padBottom),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }

        val stepX = w / (values.size - 1).coerceAtLeast(1)
        val pts = values.mapIndexed { i, v ->
            val norm = (v / maxVal).coerceIn(0f, 1f)
            Offset(i * stepX, padTop + usableH * (1f - norm))
        }

        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 0 until pts.lastIndex) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val cx = (p0.x + p1.x) * 0.5f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(pts.last().x, h)
            lineTo(pts.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accentAmber.copy(alpha = if (isLight) 0.22f else 0.28f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = h
            )
        )

        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(listOf(accentAmber, accentCoral)),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        val dotPt = pts.last()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentAmber.copy(alpha = if (isLight) 0.50f else 0.78f),
                    Color.Transparent
                ),
                center = dotPt,
                radius = 6.5.dp.toPx()
            ),
            radius = 6.5.dp.toPx(),
            center = dotPt
        )
        drawCircle(
            color = Color.White,
            radius = 2.25.dp.toPx(),
            center = dotPt
        )
    }
}

/**
 * Card 3 (Week): Discipline Highlights — Full-width 3-column strip.
 */
@Composable
fun DisciplineHighlightsCard(
    snapshot: WeekInsightsSnapshot,
    modifier: Modifier = Modifier
) {
    val bypassTotal = snapshot.tempUnlocksWeek + snapshot.heartsUsedWeek
    Column(
        modifier = modifier
            .fillMaxWidth()
            .insightsRubberLightTile(
                tileId = "week_discipline",
                cornerRadius = 22.dp,
                expandAmount = 0.03f
            )
            .clip(InsightsCardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, InsightsCardShape)
            .padding(18.dp)
            .testTag("discipline_highlights_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = "Discipline Highlights",
                tint = AppTheme.accentCoral,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Discipline Highlights",
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DisciplineColumn(
                value = "${snapshot.totalBlockedAttempts}",
                unit = null,
                title = "Blocked",
                subtitle = "prevented",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .height(42.dp)
                    .background(AppTheme.dividerColor)
            )
            DisciplineColumn(
                value = "${snapshot.avgDailyPickups}",
                unit = " /d",
                title = "Pickups",
                subtitle = "daily avg",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .height(42.dp)
                    .background(AppTheme.dividerColor)
            )
            DisciplineColumn(
                value = "$bypassTotal",
                unit = null,
                title = "Bypasses",
                subtitle = "5m & hearts",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(AppTheme.dividerColor)
        )
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Top trigger: ${snapshot.topTriggerAppName ?: "None"} · Goals hit ${snapshot.goalsCompletionRate}%",
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DisciplineColumn(
    value: String,
    unit: String?,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
            if (unit != null) {
                Text(
                    text = unit,
                    color = AppTheme.secondaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            color = AppTheme.primaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Text(
            text = subtitle,
            color = AppTheme.secondaryText,
            fontFamily = AppTheme.fontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1
        )
    }
}

/**
 * Card 4 (Today & Week): Calm Segregated App Breakdown Card.
 */
@Composable
fun TopAppsBreakdownCard(
    title: String,
    apps: List<SegregatedAppUsage>,
    showAllApps: Boolean,
    onToggleShowAll: () -> Unit,
    modifier: Modifier = Modifier,
    tileId: String = "top_apps"
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val accentAmber = if (isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber
    val topAppMinutes = remember(apps) { (apps.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .insightsRubberLightTile(
                tileId = tileId,
                cornerRadius = 22.dp,
                expandAmount = 0.03f
            )
            .clip(InsightsCardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, InsightsCardShape)
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f)
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag("top_apps_card")
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$title · ${apps.size} Total",
                color = AppTheme.primaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (apps.size > 5) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .insightsRubberLightTile(
                            tileId = "${tileId}_show_all",
                            cornerRadius = 999.dp,
                            expandAmount = 0.06f,
                            shape = CircleShape,
                            consumeDown = true,
                            useCenterAnchor = false,
                            onClick = {
                                TactileHaptics.lightTick(view)
                                onToggleShowAll()
                            }
                        )
                        .clip(CircleShape)
                        .background(AppTheme.accentAmber.copy(alpha = if (isLight) 0.10f else 0.12f))
                        .border(
                            1.dp,
                            AppTheme.accentAmber.copy(alpha = if (isLight) 0.50f else 0.40f),
                            CircleShape
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("show_all_apps_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (showAllApps) "Show less" else "Show all",
                            color = accentAmber,
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = if (showAllApps) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showAllApps) "Show less" else "Show all",
                            tint = accentAmber,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (apps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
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
            val displayed = if (showAllApps) apps else apps.take(5)
            displayed.forEachIndexed { index, app ->
                SegregatedAppRow(
                    app = app,
                    topAppMinutes = topAppMinutes,
                    index = index
                )
                if (index < displayed.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(AppTheme.dividerColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun SegregatedAppRow(
    app: SegregatedAppUsage,
    topAppMinutes: Int,
    index: Int
) {
    val context = LocalContext.current
    val isLight = AppTheme.isLight
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            InstalledAppsManager.getAppIcon(context, app.packageName)
        }
    }

    val (catLabel, catTextColor, barColor) = when (app.category) {
        AppCategory.RESTRICTED -> Triple(
            "Restricted",
            AppTheme.accentCoral,
            AppTheme.accentCoral
        )
        AppCategory.PRODUCTIVE -> Triple(
            "Productive",
            if (isLight) AppTheme.accentAmberDeep else AppTheme.accentAmber,
            AppTheme.accentAmber
        )
        AppCategory.OTHER -> Triple(
            "Other",
            AppTheme.secondaryText,
            AppTheme.secondaryText.copy(alpha = 0.55f)
        )
    }

    val targetFraction = (app.minutes.toFloat() / maxOf(topAppMinutes.toFloat(), 1f)).coerceIn(0.05f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "seg_app_progress_$index"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp)
            .testTag("app_row_$index"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppTheme.iconBadgeBg)
                .border(1.dp, AppTheme.cardBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!,
                    contentDescription = app.name,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                InsightsFallbackAppIcon(appName = app.name)
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = app.name,
                    color = AppTheme.primaryText,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = catLabel,
                    color = catTextColor,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "${formatInsightDuration(app.minutes)} · ${app.opens} ${if (app.opens == 1) "open" else "opens"}",
                color = AppTheme.secondaryText,
                fontFamily = AppTheme.fontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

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

@Composable
private fun InsightsFallbackAppIcon(appName: String) {
    when (appName.lowercase()) {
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
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        "chrome" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    drawCircle(Color(0xFFEA4335), radius = size.minDimension / 2.2f)
                    drawCircle(Color(0xFFFBBC05), radius = size.minDimension / 3.0f)
                    drawCircle(Color(0xFF34A853), radius = size.minDimension / 4.0f)
                    drawCircle(Color(0xFF4285F4), radius = size.minDimension / 5.2f)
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
                    modifier = Modifier.size(20.dp)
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
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (AppTheme.isLight) Color(0xFFD4D4D8) else Color(0xFF262626)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appName.take(1).uppercase().ifEmpty { "•" },
                    color = if (AppTheme.isLight) Color(0xFF18181B) else Color.White,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
