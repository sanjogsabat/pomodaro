package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
 * Multi-select Configuration Activity for the App Limit Home Screen Widget (2x2–4x2).
 * Allows choosing 1 to 3 app limits in display order with slot-colored numbered badges.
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
                var selectedPackages by remember {
                    mutableStateOf(WidgetPrefs.getLimitPackages(applicationContext, appWidgetId))
                }
                var showMaxHint by remember { mutableStateOf(false) }
                var isBinding by remember { mutableStateOf(false) }

                val validSelected = remember(selectedPackages, limits) {
                    if (limits.isEmpty()) {
                        selectedPackages
                    } else {
                        val existing = limits.map { it.packageName }.toSet()
                        selectedPackages.filter { it in existing }.take(3)
                    }
                }

                WidgetPickerScaffold(
                    title = "Limit Widget",
                    subtitle = "Select 1 to 3 app limits (2×2 shows 1 · 2×3 shows 2 · 2×4 shows 3)",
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
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(limits, key = { it.packageName }) { limit ->
                                val icon = remember(limit.packageName) {
                                    InstalledAppsManager.getAppIcon(
                                        this@LimitWidgetConfigActivity,
                                        limit.packageName
                                    )
                                }
                                val slotIndex = validSelected.indexOf(limit.packageName)
                                val isSelected = slotIndex >= 0
                                val themeColor = Color(
                                    LimitWidgetProvider.slotColor(if (isSelected) slotIndex else 0)
                                )
                                val rowShape = RoundedCornerShape(24.dp)
                                val borderWidth = if (isSelected) 1.5.dp else 1.dp
                                val borderColor = if (isSelected) {
                                    themeColor.copy(alpha = 0.55f)
                                } else {
                                    Color.White.copy(alpha = 0.08f)
                                }
                                val rowBg = if (isSelected) {
                                    Color(0xFF16171C)
                                } else {
                                    Color(0xFF121214)
                                }
                                val formattedLimit = "${LimitWidgetProvider.formatCleanCap(limit.limitDurationMillis)} / day"

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(rowBg)
                                        .border(borderWidth, borderColor, rowShape)
                                        .clickable(enabled = !isBinding) {
                                            if (isSelected) {
                                                selectedPackages = validSelected.filterNot { it == limit.packageName }
                                                showMaxHint = false
                                            } else if (validSelected.size < 3) {
                                                selectedPackages = validSelected + limit.packageName
                                                showMaxHint = false
                                            } else {
                                                showMaxHint = true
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
                                            .border(
                                                1.dp,
                                                Color.White.copy(alpha = 0.08f),
                                                RoundedCornerShape(12.dp)
                                            ),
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
                                            text = "${if (limit.isActive) "Active" else "Paused"} · $formattedLimit",
                                            color = AppTheme.secondaryText,
                                            fontFamily = AppTheme.fontFamily,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(themeColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = (slotIndex + 1).toString(),
                                                color = Color(0xFF0A0A0C),
                                                fontFamily = AppTheme.fontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .border(
                                                    1.5.dp,
                                                    Color.White.copy(alpha = 0.16f),
                                                    CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        }

                        // Pinned bottom action bar with hairline divider and full-pill save CTA
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF000000))
                                .navigationBarsPadding()
                        ) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = Color.White.copy(alpha = 0.10f)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AnimatedVisibility(visible = showMaxHint) {
                                    Text(
                                        text = "Maximum 3 limits selected",
                                        color = Color(0xFFFF7A72),
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (validSelected.isEmpty() || isBinding) return@Button
                                        isBinding = true
                                        val appContext = applicationContext
                                        val toSave = validSelected.take(3)
                                        lifecycleScope.launch {
                                            withContext(Dispatchers.IO) {
                                                WidgetPrefs.setLimitPackages(appContext, appWidgetId, toSave)
                                                try {
                                                    val manager = AppWidgetManager.getInstance(appContext)
                                                    LimitWidgetProvider.updateWidgets(
                                                        context = appContext,
                                                        appWidgetManager = manager,
                                                        appWidgetIds = intArrayOf(appWidgetId)
                                                    )
                                                } catch (t: Throwable) {
                                                    android.util.Log.e(
                                                        "LimitWidgetConfig",
                                                        "Initial update failed",
                                                        t
                                                    )
                                                }
                                            }
                                            setResult(
                                                Activity.RESULT_OK,
                                                Intent().putExtra(
                                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                    appWidgetId
                                                )
                                            )
                                            finish()
                                        }
                                    },
                                    enabled = validSelected.isNotEmpty() && !isBinding,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF0A0A0C),
                                        disabledContainerColor = Color(0xFF1E1E22),
                                        disabledContentColor = Color(0xFF6E6E76)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("widget_limit_save_button")
                                ) {
                                    Text(
                                        text = "Save Widget (${validSelected.size}/3)",
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
