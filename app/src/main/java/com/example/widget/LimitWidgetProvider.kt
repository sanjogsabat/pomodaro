package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.AppLimitEntity
import com.example.repository.PomodoroRepository
import com.example.ui.screens.formatLockRemaining
import com.example.util.getExactUsageMap
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Crash-proof App Limit Home Screen Widget strictly supporting 2x2, 3x2, and 4x2 layouts.
 * Uses flat ultra-matte surface, bitmap toggle pills, zero RemoteViews tint calls, and safe fallbacks.
 */
class LimitWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                updateWidgets(appContext, appWidgetManager, appWidgetIds)
            } catch (t: Throwable) {
                Log.e(TAG, "onUpdate failed", t)
                pushFallbackViews(appContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                updateWidgets(
                    context = appContext,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = intArrayOf(appWidgetId),
                    overrideOptionsById = mapOf(appWidgetId to newOptions)
                )
            } catch (t: Throwable) {
                Log.e(TAG, "onAppWidgetOptionsChanged failed for id=$appWidgetId", t)
                pushFallbackViews(appContext, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            WidgetPrefs.removeLimitBinding(context, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetContract.ACTION_LIMIT_TOGGLE_ACTIVE) {
            val packageName = intent.getStringExtra(WidgetContract.EXTRA_ITEM_ID) ?: return
            val appContext = context.applicationContext
            val pendingResult = goAsync()
            scope.launch {
                try {
                    val repo = PomodoroRepository.getInstance(appContext)
                    val limit = repo.getAppLimitByPackage(packageName) ?: return@launch
                    if (limit.isLockedNow()) {
                        openMainActivity(
                            appContext = appContext,
                            targetTab = WidgetContract.TAB_LIMITS,
                            unlockType = WidgetContract.TYPE_LIMIT,
                            unlockId = limit.packageName
                        )
                        return@launch
                    }

                    val targetActive = !limit.isActive
                    if (targetActive && (!hasOverlayPermission(appContext) || !hasUsageStatsPermission(appContext))) {
                        openMainActivity(
                            appContext = appContext,
                            targetTab = WidgetContract.TAB_LIMITS,
                            editType = WidgetContract.TYPE_LIMIT,
                            editId = limit.packageName
                        )
                        return@launch
                    }

                    repo.updateAppLimitActive(limit.packageName, targetActive)
                    val manager = AppWidgetManager.getInstance(appContext)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(appContext, LimitWidgetProvider::class.java)
                    )
                    if (ids.isNotEmpty()) {
                        updateWidgets(appContext, manager, ids)
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "ACTION_LIMIT_TOGGLE_ACTIVE failed", t)
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }

    companion object {
        private const val TAG = "LimitWidgetProvider"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val COLOR_GREEN = Color.parseColor("#34C759")
        private val COLOR_AMBER = Color.parseColor("#F5A623")
        private val COLOR_RED = Color.parseColor("#E5534B")

        private val LIMIT_GRADIENT_COLORS = intArrayOf(
            COLOR_GREEN,
            COLOR_AMBER,
            COLOR_RED
        )

        private fun requestCode(appWidgetId: Int, actionIndex: Int): Int {
            return 30000 + (appWidgetId and 0x0FFF) * 8 + (actionIndex and 0x7)
        }

        private fun pushFallbackViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            for (appWidgetId in appWidgetIds) {
                try {
                    val fallback = RemoteViews(context.packageName, R.layout.widget_limit_4x2).apply {
                        setViewVisibility(R.id.widget_limit_content, View.GONE)
                        setViewVisibility(R.id.widget_limit_empty, View.VISIBLE)
                        val configIntent = WidgetContract.createConfigurePendingIntent(
                            context = context,
                            requestCode = requestCode(appWidgetId, 0),
                            configActivityClass = LimitWidgetConfigActivity::class.java,
                            appWidgetId = appWidgetId
                        )
                        setOnClickPendingIntent(R.id.widget_limit_root, configIntent)
                        setOnClickPendingIntent(R.id.widget_limit_empty, configIntent)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, fallback)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed pushing fallback view for id=$appWidgetId", t)
                }
            }
        }

        private fun openMainActivity(
            appContext: Context,
            targetTab: String,
            editType: String? = null,
            editId: String? = null,
            unlockType: String? = null,
            unlockId: String? = null
        ) {
            try {
                val openIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(WidgetContract.EXTRA_TARGET_TAB, targetTab)
                    editType?.let { putExtra(WidgetContract.EXTRA_EDIT_TYPE, it) }
                    editId?.let { putExtra(WidgetContract.EXTRA_EDIT_ID, it) }
                    unlockType?.let { putExtra(WidgetContract.EXTRA_UNLOCK_TYPE, it) }
                    unlockId?.let { putExtra(WidgetContract.EXTRA_UNLOCK_ID, it) }
                }
                appContext.startActivity(openIntent)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed opening MainActivity", t)
            }
        }

        suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            overrideOptionsById: Map<Int, Bundle> = emptyMap()
        ) {
            val limits = try {
                PomodoroRepository.getInstance(context).getAllAppLimitsSnapshot()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed loading app limits", t)
                emptyList()
            }
            val now = System.currentTimeMillis()
            val startOfDay = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val usageMap = if (hasUsageStatsPermission(context)) {
                try {
                    getExactUsageMap(context, startOfDay, now)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed loading usage stats", t)
                    emptyMap()
                }
            } else {
                emptyMap()
            }

            for (appWidgetId in appWidgetIds) {
                try {
                    val bounds = WidgetSizeHelper.measure(
                        context = context,
                        appWidgetManager = appWidgetManager,
                        appWidgetId = appWidgetId,
                        fallbackWidthDp = 284f,
                        fallbackHeightDp = 140f,
                        overrideOptions = overrideOptionsById[appWidgetId]
                    )

                    val pkg = WidgetPrefs.getLimitPackage(context, appWidgetId)
                    val limit = pkg?.let { p -> limits.firstOrNull { it.packageName == p } }

                    val iconBitmap = limit?.let {
                        WidgetBitmapRenderer.renderAppIconBadge(
                            context = context,
                            packageName = it.packageName,
                            sizeDp = 36f
                        )
                    }

                    val responsiveViews = WidgetSizeHelper.buildResponsiveRemoteViews(
                        currentBucket = bounds.bucket,
                        build2x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                limit = limit,
                                usedMillis = limit?.let { usageMap[it.packageName] } ?: 0L,
                                bucket = WidgetSizeBucket.SIZE_2X2,
                                now = now,
                                iconBitmap = iconBitmap
                            )
                        },
                        build3x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                limit = limit,
                                usedMillis = limit?.let { usageMap[it.packageName] } ?: 0L,
                                bucket = WidgetSizeBucket.SIZE_3X2,
                                now = now,
                                iconBitmap = iconBitmap
                            )
                        },
                        build4x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                limit = limit,
                                usedMillis = limit?.let { usageMap[it.packageName] } ?: 0L,
                                bucket = WidgetSizeBucket.SIZE_4X2,
                                now = now,
                                iconBitmap = iconBitmap
                            )
                        }
                    )

                    appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed updating limit widget id=$appWidgetId", t)
                    pushFallbackViews(context, appWidgetManager, intArrayOf(appWidgetId))
                }
            }
        }

        private fun buildViewsForBucket(
            context: Context,
            appWidgetId: Int,
            limit: AppLimitEntity?,
            usedMillis: Long,
            bucket: WidgetSizeBucket,
            now: Long,
            iconBitmap: Bitmap?
        ): RemoteViews {
            val layoutRes = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> R.layout.widget_limit_2x2
                WidgetSizeBucket.SIZE_3X2 -> R.layout.widget_limit_3x2
                WidgetSizeBucket.SIZE_4X2 -> R.layout.widget_limit_4x2
            }
            val views = RemoteViews(context.packageName, layoutRes)

            if (limit == null) {
                views.setViewVisibility(R.id.widget_limit_content, View.GONE)
                views.setViewVisibility(R.id.widget_limit_empty, View.VISIBLE)
                val configIntent = WidgetContract.createConfigurePendingIntent(
                    context = context,
                    requestCode = requestCode(appWidgetId, 0),
                    configActivityClass = LimitWidgetConfigActivity::class.java,
                    appWidgetId = appWidgetId
                )
                views.setOnClickPendingIntent(R.id.widget_limit_root, configIntent)
                views.setOnClickPendingIntent(R.id.widget_limit_empty, configIntent)
                return views
            }

            views.setViewVisibility(R.id.widget_limit_content, View.VISIBLE)
            views.setViewVisibility(R.id.widget_limit_empty, View.GONE)

            val allowedMillis = limit.limitDurationMillis.coerceAtLeast(1L)
            val progress = (usedMillis.toFloat() / allowedMillis.toFloat()).coerceIn(0f, 1f)
            val percent = (progress * 100f).toInt().coerceIn(0, 100)
            val isReached = usedMillis >= limit.limitDurationMillis
            val isLocked = limit.isLockedNow(now)
            val remainingMillis = (limit.limitDurationMillis - usedMillis).coerceAtLeast(0L)

            if (iconBitmap != null) {
                views.setImageViewBitmap(R.id.widget_limit_icon, iconBitmap)
            }
            views.setTextViewText(R.id.widget_limit_title, limit.appName)

            val subtitleText = when {
                isLocked -> "Locked • ${formatLockRemaining(limit.lockExpirationTimestamp ?: now, now)}"
                !limit.isActive -> "Paused"
                isReached -> if (bucket == WidgetSizeBucket.SIZE_2X2) "Limit hit" else "Limit reached"
                else -> "${formatCompactRemaining(remainingMillis)} left"
            }
            views.setTextViewText(R.id.widget_limit_subtitle, subtitleText)
            views.setTextColor(
                R.id.widget_limit_subtitle,
                when {
                    isLocked || isReached -> COLOR_RED
                    else -> Color.parseColor("#8A8A92")
                }
            )

            // Crisp monochrome ON/OFF/LOCK toggle pill rendered strictly as Bitmap (<= 140x70 px)
            val pillState = when {
                isLocked -> WidgetBitmapRenderer.TogglePillState.LOCKED
                limit.isActive -> WidgetBitmapRenderer.TogglePillState.ON
                else -> WidgetBitmapRenderer.TogglePillState.OFF
            }
            val (pillW, pillH) = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> 46f to 22f
                WidgetSizeBucket.SIZE_3X2 -> 52f to 26f
                WidgetSizeBucket.SIZE_4X2 -> 56f to 28f
            }
            views.setImageViewBitmap(
                R.id.widget_limit_toggle_pill,
                WidgetBitmapRenderer.renderTogglePillBitmap(context, pillState, pillW, pillH)
            )

            if (bucket != WidgetSizeBucket.SIZE_2X2) {
                views.setTextViewText(
                    R.id.widget_limit_usage_text,
                    "${formatHoursMins(usedMillis)} / ${formatHoursMins(limit.limitDurationMillis)}"
                )
                val lockIconBitmap = WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                    context = context,
                    drawableResId = if (isLocked) R.drawable.ic_widget_lock else R.drawable.ic_widget_unlock,
                    tintColorInt = if (isLocked) COLOR_RED else Color.parseColor("#8A8A92"),
                    sizePx = 42
                )
                if (lockIconBitmap != null) {
                    views.setImageViewBitmap(R.id.widget_limit_lock_btn_icon, lockIconBitmap)
                }
            }

            if (bucket == WidgetSizeBucket.SIZE_4X2) {
                views.setTextViewText(R.id.widget_limit_percent_text, "$percent%")
                views.setTextColor(
                    R.id.widget_limit_percent_text,
                    if (isReached) COLOR_RED else Color.parseColor("#F5F5F7")
                )
            }

            // Slim 4dp Green -> Amber -> Red gradient progress bar (zero stop dot, <= 560x12 px)
            val barWidthDp = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> 116f
                WidgetSizeBucket.SIZE_3X2 -> 184f
                WidgetSizeBucket.SIZE_4X2 -> 252f
            }
            views.setImageViewBitmap(
                R.id.widget_limit_progress_bar,
                WidgetBitmapRenderer.renderHorizontalGradientBar(
                    context = context,
                    progress = progress,
                    gradientColors = LIMIT_GRADIENT_COLORS,
                    widthDp = barWidthDp,
                    heightDp = 4f
                )
            )

            val tabIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 1),
                targetTab = WidgetContract.TAB_LIMITS
            )
            val editIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 2),
                targetTab = WidgetContract.TAB_LIMITS,
                editType = WidgetContract.TYPE_LIMIT,
                editId = limit.packageName
            )
            val unlockIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 3),
                targetTab = WidgetContract.TAB_LIMITS,
                unlockType = WidgetContract.TYPE_LIMIT,
                unlockId = limit.packageName
            )
            val bodyIntent = if (isLocked) unlockIntent else editIntent

            views.setOnClickPendingIntent(R.id.widget_limit_root, bodyIntent)
            views.setOnClickPendingIntent(R.id.widget_limit_header_tap, if (isLocked) unlockIntent else tabIntent)
            if (bucket != WidgetSizeBucket.SIZE_2X2) {
                views.setOnClickPendingIntent(R.id.widget_limit_lock_btn, bodyIntent)
            }

            if (isLocked) {
                views.setOnClickPendingIntent(R.id.widget_limit_toggle_pill, unlockIntent)
            } else {
                val toggleIntent = Intent(context, LimitWidgetProvider::class.java).apply {
                    action = WidgetContract.ACTION_LIMIT_TOGGLE_ACTIVE
                    putExtra(WidgetContract.EXTRA_APP_WIDGET_ID, appWidgetId)
                    putExtra(WidgetContract.EXTRA_ITEM_ID, limit.packageName)
                }
                views.setOnClickPendingIntent(
                    R.id.widget_limit_toggle_pill,
                    PendingIntent.getBroadcast(
                        context,
                        requestCode(appWidgetId, 4),
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }

            return views
        }

        private fun formatHoursMins(millis: Long): String {
            val totalMins = millis.coerceAtLeast(0L) / 60_000L
            val h = totalMins / 60L
            val m = totalMins % 60L
            return "${h}h ${m}m"
        }

        private fun formatCompactRemaining(millis: Long): String {
            val totalMins = millis.coerceAtLeast(0L) / 60_000L
            val h = totalMins / 60L
            val m = totalMins % 60L
            return if (h > 0L) "${h}h ${m}m" else "${m}m"
        }
    }
}
