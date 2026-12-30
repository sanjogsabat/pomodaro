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
import com.example.repository.PomodoroRepository
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.util.InstalledAppsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Configuration Activity for the App Limit Home Screen Widget (2x2–4x2).
 * Pushes initial RemoteViews BEFORE returning RESULT_OK to prevent launcher binding failures.
 */
class LimitWidgetConfigActivity : ComponentActivity() {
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

        val repo = PomodoroRepository.getInstance(applicationContext)

        setContent {
            MyApplicationTheme(isLightMode = false) {
                val limits by repo.allAppLimits.collectAsState(initial = emptyList())
                var isBinding by remember { mutableStateOf(false) }

                WidgetPickerScaffold(
                    title = "Limit Widget",
                    subtitle = "Choose an app limit to track on your home screen",
                    emptyTitle = "No Limits created yet",
                    emptySubtitle = "Add an app limit in Execution → Limits first.",
                    isEmpty = limits.isEmpty(),
                    onCancel = { finish() },
                    onOpenApp = {
                        startActivity(
                            Intent(this@LimitWidgetConfigActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(WidgetContract.EXTRA_TARGET_TAB, WidgetContract.TAB_LIMITS)
                            }
                        )
                        finish()
                    }
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(limits, key = { it.packageName }) { limit ->
                            val icon = remember(limit.packageName) {
                                InstalledAppsManager.getAppIcon(this@LimitWidgetConfigActivity, limit.packageName)
                            }
                            val totalMins = limit.limitDurationMillis / 60_000L
                            val formattedLimit = "${totalMins / 60L}h ${totalMins % 60L}m / day"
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
                                                WidgetPrefs.setLimitPackage(appContext, appWidgetId, limit.packageName)
                                                try {
                                                    val manager = AppWidgetManager.getInstance(appContext)
                                                    LimitWidgetProvider.updateWidgets(
                                                        context = appContext,
                                                        appWidgetManager = manager,
                                                        appWidgetIds = intArrayOf(appWidgetId)
                                                    )
                                                } catch (t: Throwable) {
                                                    android.util.Log.e("LimitWidgetConfig", "Initial update failed", t)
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
                                    .testTag("widget_pick_limit_${limit.packageName}"),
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
                                    if (icon != null) {
                                        Image(
                                            bitmap = icon,
                                            contentDescription = limit.appName,
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(RoundedCornerShape(6.dp))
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
                                        text = limit.appName,
                                        color = AppTheme.primaryText,
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${if (limit.isActive) "Active" else "Paused"} • $formattedLimit",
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
