package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.haptics.TactileHaptics
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.liquidPressBloom
import com.example.ui.components.liquidPressContentTint
import com.example.ui.theme.AppTheme
import com.example.widget.BlockWidgetProvider
import com.example.widget.GoalHeatmapWidgetProvider
import com.example.widget.LimitWidgetProvider
import com.example.widget.TimerWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class WidgetGalleryEntry(
    val id: String,
    val titleRes: Int,
    val descRes: Int,
    val sizeBadge: String,
    val testTag: String,
    val providerClass: Class<out AppWidgetProvider>,
    val preview: @Composable () -> Unit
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

    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        revealed = true
    }

    val entries = remember {
        listOf(
            WidgetGalleryEntry(
                id = "goal_heatmap",
                titleRes = R.string.widget_goal_heatmap_title,
                descRes = R.string.widget_goal_heatmap_desc,
                sizeBadge = "4×2",
                testTag = "add_widget_goal",
                providerClass = GoalHeatmapWidgetProvider::class.java,
                preview = { GoalHeatmapWidgetPreview() }
            ),
            WidgetGalleryEntry(
                id = "focus_block",
                titleRes = R.string.widget_block_title,
                descRes = R.string.widget_block_desc,
                sizeBadge = "4×2",
                testTag = "add_widget_block",
                providerClass = BlockWidgetProvider::class.java,
                preview = { BlockWidgetPreview() }
            ),
            WidgetGalleryEntry(
                id = "app_limit",
                titleRes = R.string.widget_limit_title,
                descRes = R.string.widget_limit_desc,
                sizeBadge = "4×2",
                testTag = "add_widget_limit",
                providerClass = LimitWidgetProvider::class.java,
                preview = { LimitWidgetPreview() }
            ),
            WidgetGalleryEntry(
                id = "timer_4x2",
                titleRes = R.string.widget_timer_title,
                descRes = R.string.widget_timer_desc,
                sizeBadge = "4×2",
                testTag = "add_widget_timer_4x2",
                providerClass = TimerWidgetProvider::class.java,
                preview = { TimerWidget4x2Preview() }
            ),
            WidgetGalleryEntry(
                id = "timer_2x2",
                titleRes = R.string.widget_timer_title,
                descRes = R.string.widget_timer_desc,
                sizeBadge = "2×2",
                testTag = "add_widget_timer_2x2",
                providerClass = TimerWidgetProvider::class.java,
                preview = { TimerWidget2x2Preview() }
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("widget_gallery_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal Header: Title + subtitle left, 38dp matte-glass close circle right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.widget_gallery_title),
                        color = AppTheme.primaryText,
                        fontSize = 26.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = stringResource(R.string.widget_gallery_subtitle),
                        color = AppTheme.secondaryText,
                        fontSize = 13.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null
                        ) {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        }
                        .testTag("close_widget_gallery_button"),
                    contentAlignment = Alignment.Center
                ) {
                    MatteGlassSurface(
                        shape = CircleShape,
                        backgroundColor = AppTheme.topBarButtonBg,
                        modifier = Modifier
                            .size(38.dp)
                            .liquidPressBloom(
                                interactionSource = closeInteraction,
                                shape = CircleShape,
                                expandAmount = 0.10f,
                                consumeDragInsideDetach = true
                            )
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.widget_gallery_close),
                                tint = AppTheme.primaryText,
                                modifier = Modifier
                                    .size(18.dp)
                                    .liquidPressContentTint(interactionSource = closeInteraction)
                            )
                        }
                    }
                }
            }

            if (isLandscape) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(entries, key = { _, item -> item.id }) { index, entry ->
                        StaggeredWidgetCard(
                            visible = revealed,
                            index = index
                        ) {
                            WidgetGalleryItemCard(
                                entry = entry,
                                onAddClick = {
                                    TactileHaptics.lightTick(view)
                                    pinAppWidget(context, entry.providerClass)
                                }
                            )
                        }
                    }
                    item(span = { GridItemSpan(2) }) {
                        TimerResizeHintPill()
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(entries, key = { _, item -> item.id }) { index, entry ->
                            StaggeredWidgetCard(
                                visible = revealed,
                                index = index
                            ) {
                                WidgetGalleryItemCard(
                                    entry = entry,
                                    onAddClick = {
                                        TactileHaptics.lightTick(view)
                                        pinAppWidget(context, entry.providerClass)
                                    }
                                )
                            }
                        }
                        item {
                            TimerResizeHintPill()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaggeredWidgetCard(
    visible: Boolean,
    index: Int,
    content: @Composable () -> Unit
) {
    var itemVisible by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible && !itemVisible) {
            delay(35L * index)
            itemVisible = true
        }
    }

    AnimatedVisibility(
        visible = itemVisible,
        enter = fadeIn(tween(220)) +
            slideInVertically(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f),
                initialOffsetY = { it / 10 }
            )
    ) {
        content()
    }
}

@Composable
private fun WidgetGalleryItemCard(
    entry: WidgetGalleryEntry,
    onAddClick: () -> Unit
) {
    val previewTrayShape = RoundedCornerShape(18.dp)
    var showAddedFeedback by remember { mutableStateOf(false) }
    val previewPulse = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    val addPillBg by animateColorAsState(
        targetValue = if (showAddedFeedback) AppTheme.elevatedSurfaceColor else AppTheme.primaryActionBg,
        animationSpec = tween(180),
        label = "widget_add_bg"
    )
    val addPillBorder by animateColorAsState(
        targetValue = if (showAddedFeedback) AppTheme.accentAmber else Color.Transparent,
        animationSpec = tween(180),
        label = "widget_add_border"
    )
    val addPillContent by animateColorAsState(
        targetValue = if (showAddedFeedback) AppTheme.accentAmber else AppTheme.primaryActionContent,
        animationSpec = tween(180),
        label = "widget_add_content"
    )

    val addInteraction = remember { MutableInteractionSource() }

    MatteGlassSurface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Metadata + Add action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(entry.titleRes),
                            color = AppTheme.primaryText,
                            fontSize = 16.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(AppTheme.recessedTrackColor)
                                .border(1.dp, AppTheme.cardBorder, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = entry.sizeBadge,
                                color = if (AppTheme.isLight) AppTheme.secondaryText else Color(0xFFA1A1AA),
                                fontSize = 11.sp,
                                fontFamily = AppTheme.fontFamily,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(entry.descRes),
                        color = AppTheme.secondaryText,
                        fontSize = 12.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 48dp minimum interactive touch target wrapping the compact + Add / ✓ Added pill
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = addInteraction,
                            indication = null
                        ) {
                            onAddClick()
                            scope.launch {
                                showAddedFeedback = true
                                launch {
                                    previewPulse.snapTo(1f)
                                    previewPulse.animateTo(1.02f, spring(dampingRatio = 0.65f, stiffness = 500f))
                                    previewPulse.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 360f))
                                }
                                delay(750L)
                                showAddedFeedback = false
                            }
                        }
                        .testTag(entry.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .liquidPressBloom(
                                interactionSource = addInteraction,
                                shape = CircleShape,
                                expandAmount = 0.09f,
                                consumeDragInsideDetach = true
                            )
                            .clip(CircleShape)
                            .background(addPillBg)
                            .border(1.dp, addPillBorder, CircleShape)
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        AnimatedContent(
                            targetState = showAddedFeedback,
                            transitionSpec = {
                                (fadeIn(tween(150)) + scaleIn(initialScale = 0.85f, animationSpec = tween(150))) togetherWith
                                    (fadeOut(tween(110)) + scaleOut(targetScale = 0.85f, animationSpec = tween(110)))
                            },
                            label = "widget_add_state"
                        ) { added ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.liquidPressContentTint(
                                    interactionSource = addInteraction,
                                    activeColor = if (AppTheme.isLight) AppTheme.accentAmber else AppTheme.accentCoral
                                )
                            ) {
                                Icon(
                                    imageVector = if (added) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = addPillContent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (added) "Added" else stringResource(R.string.widget_gallery_add),
                                    color = addPillContent,
                                    fontSize = 13.sp,
                                    fontFamily = AppTheme.fontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Inset frosted showcase frame pulsing subtly on pin tap
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = previewPulse.value
                        scaleY = previewPulse.value
                    }
                    .clip(previewTrayShape)
                    .background(AppTheme.widgetTrayBgColor)
                    .border(1.dp, AppTheme.widgetTrayBorderColor, previewTrayShape)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                entry.preview()
            }
        }
    }
}

@Composable
private fun TimerResizeHintPill() {
    MatteGlassSurface(
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = AppTheme.accentAmber,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.widget_gallery_timer_resize_hint),
                color = AppTheme.secondaryText,
                fontSize = 12.sp,
                fontFamily = AppTheme.fontFamily,
                fontWeight = FontWeight.Normal
            )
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
