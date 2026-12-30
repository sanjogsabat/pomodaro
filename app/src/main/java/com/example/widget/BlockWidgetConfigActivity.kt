package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.repository.BlockRepository
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.util.InstalledAppsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Configuration Activity for the Focus Block Home Screen Widget (2x2–4x2).
 * Pushes initial RemoteViews BEFORE returning RESULT_OK to prevent launcher binding failures.
 */
class BlockWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val repo = BlockRepository.getInstance(applicationContext)

        setContent {
            MyApplicationTheme(isLightMode = false) {
                val blocks by repo.blocks.collectAsState()
                var isBinding by remember { mutableStateOf(false) }

                WidgetPickerScaffold(
                    title = "Block Widget",
                    subtitle = "Choose a restriction block to monitor & control",
                    emptyTitle = "No Blocks created yet",
                    emptySubtitle = "Create a block in Execution → Blocks first.",
                    isEmpty = blocks.isEmpty(),
                    onCancel = { finish() },
                    onOpenApp = {
                        startActivity(
                            Intent(this@BlockWidgetConfigActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(WidgetContract.EXTRA_TARGET_TAB, WidgetContract.TAB_BLOCKS)
                            }
                        )
                        finish()
                    }
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(blocks, key = { it.id }) { block ->
                            val firstIcon = remember(block.restrictedApps) {
                                block.restrictedApps.firstOrNull()?.let { pkg ->
                                    InstalledAppsManager.getAppIcon(this@BlockWidgetConfigActivity, pkg)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Color(0xFF121214))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                                    .clickable(enabled = !isBinding) {
                                        isBinding = true
                                        val appContext = applicationContext
                                        lifecycleScope.launch {
                                            withContext(Dispatchers.IO) {
                                                WidgetPrefs.setBlockId(appContext, appWidgetId, block.id)
                                                try {
                                                    val manager = AppWidgetManager.getInstance(appContext)
                                                    BlockWidgetProvider.updateWidgets(
                                                        context = appContext,
                                                        appWidgetManager = manager,
                                                        appWidgetIds = intArrayOf(appWidgetId)
                                                    )
                                                } catch (t: Throwable) {
                                                    android.util.Log.e("BlockWidgetConfig", "Initial update failed", t)
                                                }
                                            }
                                            setResult(
                                                Activity.RESULT_OK,
                                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                            )
                                            finish()
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("widget_pick_block_${block.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (firstIcon != null) {
                                        Image(
                                            bitmap = firstIcon,
                                            contentDescription = block.name,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Apps,
                                            contentDescription = null,
                                            tint = AppTheme.secondaryText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = block.name.ifBlank { "Focus Block" },
                                        color = AppTheme.primaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val count = block.restrictedApps.size
                                    Text(
                                        text = "${if (block.isActive) "Active" else "Paused"} • $count ${if (count == 1) "app" else "apps"}",
                                        color = AppTheme.secondaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = AppTheme.secondaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
