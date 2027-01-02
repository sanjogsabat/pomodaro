package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import com.example.widget.BlockWidgetProvider
import com.example.widget.GoalHeatmapWidgetProvider
import com.example.widget.LimitWidgetProvider
import com.example.widget.TimerWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private val WarmAmber = Color(0xFFF2A365)
private val HeaderSurface = Color(0xFF0A0A0C)
private val HeaderDivider = Color(0x14FFFFFF)
private val SubtitleMuted = Color(0xFF8E8E93)

private data class WidgetGallerySectionData(
    val id: String,
    val title: String,
    val subtitle: String,
    val testTag: String,
    val providerClass: Class<out AppWidgetProvider>,
    val preview2x2: @Composable () -> Unit,
    val preview2x3: @Composable () -> Unit,
    val preview2x4: @Composable () -> Unit
)

@Composable
fun WidgetGalleryScreen(
    isLandscape: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current

    BackHandler {
        TactileHaptics.lightTick(view)
        onDismiss()
    }

    val sections = remember {
        listOf(
            WidgetGallerySectionData(
                id = "goal",
                title = "GOAL WIDGET (HABIT TRACKING)",
                subtitle = "Track consistency and streaks",
                testTag = "add_widget_goal",
                providerClass = GoalHeatmapWidgetProvider::class.java,
                preview2x2 = { GoalPreview2x2() },
                preview2x3 = { GoalPreview2x3() },
                preview2x4 = { GoalPreview2x4() }
            ),
            WidgetGallerySectionData(
                id = "block",
                title = "BLOCK WIDGET (APP RESTRICTIONS)",
                subtitle = "Enforce study, focus, and restrictions",
                testTag = "add_widget_block",
                providerClass = BlockWidgetProvider::class.java,
                preview2x2 = { BlockPreview2x2() },
                preview2x3 = { BlockPreview2x3() },
                preview2x4 = { BlockPreview2x4() }
            ),
            WidgetGallerySectionData(
                id = "limit",
                title = "LIMIT WIDGET (APP TIME LIMITS)",
                subtitle = "Stay on top of screen time caps",
                testTag = "add_widget_limit",
                providerClass = LimitWidgetProvider::class.java,
                preview2x2 = { LimitPreview2x2() },
                preview2x3 = { LimitPreview2x3() },
                preview2x4 = { LimitPreview2x4() }
            ),
            WidgetGallerySectionData(
                id = "timer",
                title = "TIMER WIDGET (FOCUS TIMER)",
                subtitle = "Independent Pomodoro & focus timer",
                testTag = "add_widget_timer",
                providerClass = TimerWidgetProvider::class.java,
                preview2x2 = { TimerPreview2x2() },
                preview2x3 = { TimerPreview2x3() },
                preview2x4 = { TimerPreview2x4() }
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("widget_gallery_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean minimal top header (ZERO category filter chips)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderSurface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("close_widget_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.widget_gallery_close),
                            tint = WarmAmber,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Widget",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = "Tap to select and add to your home screen",
                            color = SubtitleMuted,
                            fontSize = 12.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = HeaderDivider)
            }

            // Vertically scrollable showcase of the 4 widget sections
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(top = 22.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    items(sections, key = { it.id }) { section ->
                        WidgetGalleryCarouselSection(
                            section = section,
                            onAddClick = {
                                TactileHaptics.lightTick(view)
                                pinAppWidget(context, section.providerClass)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetGalleryCarouselSection(
    section: WidgetGallerySectionData,
    onAddClick: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    // Trigger tactile light tick when user settles on a new size (skipping initial composition)
    var lastSettledPage by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != lastSettledPage) {
            lastSettledPage = pagerState.settledPage
            TactileHaptics.lightTick(view)
        }
    }

    val currentSizeLabel = when (pagerState.currentPage) {
        0 -> WidgetPreviewSize.SMALL_2X2.label
        1 -> WidgetPreviewSize.MEDIUM_2X3.label
        else -> WidgetPreviewSize.LARGE_2X4.label
    }

    var showAddedFeedback by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Section header with single dynamic amber size badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = section.title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = section.subtitle,
                    color = SubtitleMuted,
                    fontSize = 11.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Single dynamic size pill (replaces 3 static chips)
            val badgeShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(WarmAmber.copy(alpha = 0.10f))
                    .border(1.dp, WarmAmber.copy(alpha = 0.50f), badgeShape)
                    .padding(horizontal = 10.dp, vertical = 4.5.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = currentSizeLabel,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInVertically(tween(180)) { if (forward) it / 2 else -it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(180)) { if (forward) -it / 2 else it / 2 } + fadeOut(tween(150)))
                    },
                    label = "dynamic_size_badge_${section.id}"
                ) { sizeLabel ->
                    Text(
                        text = sizeLabel,
                        color = WarmAmber,
                        fontSize = 11.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Reusable floating-center + dim side-glimpse horizontal carousel
        WidgetSizePreviewCarousel(
            pagerState = pagerState,
            preview2x2 = section.preview2x2,
            preview2x3 = section.preview2x3,
            preview2x4 = section.preview2x4,
            onSidePreviewClick = { targetPage ->
                scope.launch {
                    pagerState.animateScrollToPage(targetPage)
                }
            }
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Centered warm-amber matte pill action button ("Add Widget")
        val addBorder by animateColorAsState(
            targetValue = if (showAddedFeedback) WarmAmber else WarmAmber.copy(alpha = 0.40f),
            animationSpec = tween(160),
            label = "add_btn_border_${section.id}"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onAddClick()
                        scope.launch {
                            showAddedFeedback = true
                            delay(750L)
                            showAddedFeedback = false
                        }
                    }
                    .testTag(section.testTag),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(WarmAmber.copy(alpha = 0.15f))
                        .border(1.dp, addBorder, CircleShape)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    AnimatedContent(
                        targetState = showAddedFeedback,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "add_btn_label_${section.id}"
                    ) { added ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (added) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = WarmAmber,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = if (added) "Added" else "Add Widget",
                                color = WarmAmber,
                                fontSize = 12.sp,
                                fontFamily = AppTheme.fontFamily,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetSizePreviewCarousel(
    pagerState: androidx.compose.foundation.pager.PagerState,
    preview2x2: @Composable () -> Unit,
    preview2x3: @Composable () -> Unit,
    preview2x4: @Composable () -> Unit,
    onSidePreviewClick: (Int) -> Unit
) {
    val cardH = 156.dp
    val sideScale = 0.86f
    val visualPeekGap = 16.dp
    val horizontalPad = 32.dp
    val pageSpacing = 14.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardH + 38.dp),
        contentAlignment = Alignment.Center
    ) {
        val maxW = maxWidth
        val width2x2 = 156.dp
        val width2x3 = (maxW * 0.66f).coerceIn(216.dp, 248.dp)
        val width2x4 = (maxW * 0.82f).coerceIn(272.dp, 316.dp)
        val widths = listOf(width2x2, width2x3, width2x4)

        val slotW = (maxW - horizontalPad * 2).coerceAtLeast(180.dp)
        val slotStep = slotW + pageSpacing

        fun pullBetween(centerPage: Int, sidePage: Int): Dp {
            val centerW = widths[centerPage]
            val sideVisualW = widths[sidePage] * sideScale
            val desiredDist = centerW / 2 + visualPeekGap + sideVisualW / 2
            return (slotStep - desiredDist).coerceAtLeast(0.dp)
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            contentPadding = PaddingValues(horizontal = horizontalPad),
            pageSpacing = pageSpacing,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { clip = false }
        ) { page ->
            val signedOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val absOffset = signedOffset.absoluteValue.coerceIn(0f, 1f)

            val scale = lerp(1.0f, sideScale, absOffset)
            val liftYDp = lerpDp((-6).dp, 10.dp, absOffset)
            val alphaValue = lerp(1.0f, 0.36f, absOffset)
            val shadowElevation = lerpDp(22.dp, 0.dp, absOffset)
            val borderAlpha = lerp(0.20f, 0.08f, absOffset)

            // Dynamically pull adjacent dim glimpses toward the focused center so 2x3 peeks cleanly next to 2x2
            val pullDp = when {
                signedOffset < 0f && page > 0 -> pullBetween(page - 1, page)
                signedOffset > 0f && page < 2 -> pullBetween(page + 1, page)
                else -> 0.dp
            }
            val cardWidth = widths[page]

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f - absOffset)
                    .graphicsLayer {
                        clip = false
                        translationX = signedOffset.coerceIn(-1.5f, 1.5f) * pullDp.toPx()
                        translationY = liftYDp.toPx()
                        scaleX = scale
                        scaleY = scale
                        alpha = alphaValue
                    },
                contentAlignment = Alignment.Center
            ) {
                WidgetPreviewCardSurface(
                    width = cardWidth,
                    height = cardH,
                    shadowElevation = shadowElevation,
                    borderAlpha = borderAlpha,
                    modifier = if (absOffset > 0.2f) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onSidePreviewClick(page)
                        }
                    } else {
                        Modifier
                    }
                ) {
                    when (page) {
                        0 -> preview2x2()
                        1 -> preview2x3()
                        else -> preview2x4()
                    }
                }
            }
        }
    }
}

private fun pinAppWidget(
    context: Context,
    providerClass: Class<out AppWidgetProvider>
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = AppWidgetManager.getInstance(context)
        if (manager.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(context, providerClass)
            val requested = manager.requestPinAppWidget(provider, null, null)
            if (requested) return
        }
    }
    Toast.makeText(
        context,
        context.getString(R.string.widget_gallery_pin_fallback),
        Toast.LENGTH_LONG
    ).show()
}
