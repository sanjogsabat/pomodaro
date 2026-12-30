package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.AppTheme
import com.example.widget.BlockWidgetProvider
import com.example.widget.GoalHeatmapWidgetProvider
import com.example.widget.LimitWidgetProvider
import com.example.widget.TimerWidgetProvider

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
            // Minimal Header matching SettingsScreen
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
                        fontWeight = FontWeight.Medium,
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
                IconButton(
                    onClick = {
                        TactileHaptics.lightTick(view)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("close_widget_gallery_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AppTheme.surfaceColor)
                            .border(1.dp, AppTheme.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.widget_gallery_close),
                            tint = AppTheme.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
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
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        WidgetGalleryItemCard(
                            entry = entry,
                            onAddClick = {
                                TactileHaptics.lightTick(view)
                                pinAppWidget(context, entry.providerClass)
                            }
                        )
                    }
                    item(span = { GridItemSpan(2) }) {
                        TimerResizeHintRow()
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
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(entries, key = { it.id }) { entry ->
                            WidgetGalleryItemCard(
                                entry = entry,
                                onAddClick = {
                                    TactileHaptics.lightTick(view)
                                    pinAppWidget(context, entry.providerClass)
                                }
                            )
                        }
                        item {
                            TimerResizeHintRow()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetGalleryItemCard(
    entry: WidgetGalleryEntry,
    onAddClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(24.dp)
    val previewTrayShape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, cardShape)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)
    ) {
        // Metadata + Add action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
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
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AppTheme.iconBadgeBg)
                            .border(1.dp, AppTheme.cardBorder, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = entry.sizeBadge,
                            color = AppTheme.secondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppTheme.fontFamily,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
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

            // 48dp minimum interactive touch target wrapping the compact pill button
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAddClick)
                    .testTag(entry.testTag),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(AppTheme.primaryActionBg)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = AppTheme.primaryActionContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.widget_gallery_add),
                        color = AppTheme.primaryActionContent,
                        fontSize = 13.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Pitch-black recessed showcase tray so matte AMOLED widget previews stand out cleanly
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(previewTrayShape)
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.06f), previewTrayShape)
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            entry.preview()
        }
    }
}

@Composable
private fun TimerResizeHintRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = AppTheme.secondaryText,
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
