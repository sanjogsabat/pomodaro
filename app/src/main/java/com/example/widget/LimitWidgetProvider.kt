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
 * Dark matte-glass thick-capsule progress design: 1 limit on 2x2, up to 2 vertical bars on 3x2,
 * up to 3 vertical bars on 4x2. Zero axis numbers, zero summary footers, zero RemoteViews tints.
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

        private val COLOR_ALERT = Color.parseColor("#FF7A72")
        private val COLOR_PAUSED = Color.parseColor("#8A8A92")
        private val COLOR_SUB_ACTIVE = Color.parseColor("#C4C4CC")

        // Deterministic solid single theme colors per slot (AppLimitEntity has no custom color field)
        private val SLOT_COLORS = intArrayOf(
            Color.parseColor("#22C55E"),
            Color.parseColor("#F26538"),
            Color.parseColor("#00D4FF")
        )

        internal fun slotColor(slotIndex: Int): Int {
            return SLOT_COLORS[slotIndex.coerceIn(0, SLOT_COLORS.lastIndex)]
        }

        internal fun formatCompactRemaining(millis: Long): String {
            val totalMins = millis.coerceAtLeast(0L) / 60_000L
            val h = totalMins / 60L
            val m = totalMins % 60L
            return when {
                h > 0L && m > 0L -> "${h}h ${m}m"
                h > 0L -> "${h}h"
                else -> "${m}m"
            }
        }

        internal fun formatCleanCap(millis: Long): String {
            val totalMins = millis.coerceAtLeast(0L) / 60_000L
            val h = totalMins / 60L
            val m = totalMins % 60L
            return when {
                h > 0L && m > 0L -> "${h}h ${m}m"
                h > 0L -> "${h}h"
                else -> "${m}m"
            }
        }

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

        private data class ResolvedLimitEntry(
            val entity: AppLimitEntity,
            val usedMillis: Long,
            val progress: Float,
            val percent: Int,
            val isReached: Boolean,
            val isLocked: Boolean,
            val remainingMillis: Long,
            val themeColor: Int,
            val badge: Bitmap
        )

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

                    val boundPkgs = WidgetPrefs.getLimitPackages(context, appWidgetId)
                    val boundLimits = boundPkgs
                        .mapNotNull { pkg -> limits.firstOrNull { it.packageName == pkg } }
                        .take(3)

                    // Pre-generate app badges once per bound limit to minimize bitmap work & Binder size
                    val entries = boundLimits.mapIndexed { idx, entity ->
                        val usedMillis = usageMap[entity.packageName] ?: 0L
                        val allowedMillis = entity.limitDurationMillis.coerceAtLeast(1L)
                        val progress = (usedMillis.toFloat() / allowedMillis.toFloat()).coerceIn(0f, 1f)
                        val percent = (progress * 100f).toInt().coerceIn(0, 100)
                        val isReached = usedMillis >= entity.limitDurationMillis
                        val isLocked = entity.isLockedNow(now)
                        val remainingMillis = (entity.limitDurationMillis - usedMillis).coerceAtLeast(0L)
                        val themeColor = slotColor(idx)
                        val badge = WidgetBitmapRenderer.renderAppIconBadge(
                            context = context,
                            packageName = entity.packageName,
                            sizeDp = 30f
                        )
                        ResolvedLimitEntry(
                            entity = entity,
                            usedMillis = usedMillis,
                            progress = progress,
                            percent = percent,
                            isReached = isReached,
                            isLocked = isLocked,
                            remainingMillis = remainingMillis,
                            themeColor = themeColor,
                            badge = badge
                        )
                    }

                    val responsiveViews = WidgetSizeHelper.buildResponsiveRemoteViews(
                        currentBucket = bounds.bucket,
                        build2x2 = {
                            build2x2Views(context, appWidgetId, entries, bounds, now)
                        },
                        build3x2 = {
                            buildMultiLimitViews(
                                context = context,
                                appWidgetId = appWidgetId,
                                entries = entries.take(2),
                                bucket = WidgetSizeBucket.SIZE_3X2,
                                bounds = bounds,
                                now = now
                            )
                        },
                        build4x2 = {
                            buildMultiLimitViews(
                                context = context,
                                appWidgetId = appWidgetId,
                                entries = entries.take(3),
                                bucket = WidgetSizeBucket.SIZE_4X2,
                                bounds = bounds,
                                now = now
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

        private fun bindEmptyState(
            context: Context,
            appWidgetId: Int,
            views: RemoteViews
        ): RemoteViews {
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

        private fun line2TextAndColor(entry: ResolvedLimitEntry, now: Long): Pair<String, Int> {
            return when {
                entry.isLocked -> {
                    "Locked · ${formatLockRemaining(entry.entity.lockExpirationTimestamp ?: now, now)}" to COLOR_ALERT
                }
                !entry.entity.isActive -> {
                    "Paused · ${entry.percent}%" to COLOR_PAUSED
                }
                entry.isReached -> {
                    "100% · Limit hit" to COLOR_ALERT
                }
                else -> {
                    "${entry.percent}% · ${formatCompactRemaining(entry.remainingMillis)} left" to COLOR_SUB_ACTIVE
                }
            }
        }

        private fun build2x2Views(
            context: Context,
            appWidgetId: Int,
            entries: List<ResolvedLimitEntry>,
            bounds: WidgetBounds,
            now: Long
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_limit_2x2)
            val entry = entries.firstOrNull() ?: return bindEmptyState(context, appWidgetId, views)

            views.setViewVisibility(R.id.widget_limit_content, View.VISIBLE)
            views.setViewVisibility(R.id.widget_limit_empty, View.GONE)

            views.setImageViewBitmap(R.id.widget_limit_icon, entry.badge)
            views.setTextViewText(R.id.widget_limit_title, entry.entity.appName)

            val (subText, subColor) = line2TextAndColor(entry, now)
            views.setTextViewText(R.id.widget_limit_subtitle, subText)
            views.setTextColor(R.id.widget_limit_subtitle, subColor)
            views.setTextViewText(
                R.id.widget_limit_quota,
                "Limit: ${formatCleanCap(entry.entity.limitDurationMillis)}"
            )

            val pillLabel = when {
                entry.isLocked -> "Locked"
                !entry.entity.isActive -> "Paused"
                entry.isReached -> "Limit hit"
                else -> "${entry.percent}% used"
            }
            val pillBitmap = WidgetBitmapRenderer.renderLimitUsedPillBitmap(
                context = context,
                labelText = pillLabel,
                accentColorInt = entry.themeColor,
                isAlert = entry.isLocked || entry.isReached,
                isPaused = !entry.entity.isActive && !entry.isLocked,
                widthDp = 68f,
                heightDp = 22f
            )
            views.setImageViewBitmap(R.id.widget_limit_status_pill, pillBitmap)

            val cardW = if (bounds.bucket == WidgetSizeBucket.SIZE_2X2) bounds.widthDp else WidgetSizeHelper.SIZE_F_2X2.width
            val barWidthDp = (cardW - 24f).coerceIn(96f, 150f)
            val barBitmap = WidgetBitmapRenderer.renderLimitThickHorizontalBarBitmap(
                context = context,
                progress = entry.progress,
                themeColorInt = entry.themeColor,
                isActive = entry.entity.isActive,
                widthDp = barWidthDp,
                heightDp = 42f
            )
            views.setImageViewBitmap(R.id.widget_limit_progress_bar, barBitmap)

            val tabIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 1),
                targetTab = WidgetContract.TAB_LIMITS
            )
            val editOrUnlockIntent = createLimitTapIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 2),
                entry = entry
            )

            views.setOnClickPendingIntent(R.id.widget_limit_root, editOrUnlockIntent)
            views.setOnClickPendingIntent(R.id.widget_limit_header_tap, tabIntent)

            if (entry.isLocked) {
                views.setOnClickPendingIntent(R.id.widget_limit_status_pill, editOrUnlockIntent)
            } else {
                val toggleIntent = Intent(context, LimitWidgetProvider::class.java).apply {
                    action = WidgetContract.ACTION_LIMIT_TOGGLE_ACTIVE
                    putExtra(WidgetContract.EXTRA_APP_WIDGET_ID, appWidgetId)
                    putExtra(WidgetContract.EXTRA_ITEM_ID, entry.entity.packageName)
                }
                views.setOnClickPendingIntent(
                    R.id.widget_limit_status_pill,
                    PendingIntent.getBroadcast(
                        context,
                        requestCode(appWidgetId, 6),
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }

            return views
        }

        private fun buildMultiLimitViews(
            context: Context,
            appWidgetId: Int,
            entries: List<ResolvedLimitEntry>,
            bucket: WidgetSizeBucket,
            bounds: WidgetBounds,
            now: Long
        ): RemoteViews {
            val layoutRes = if (bucket == WidgetSizeBucket.SIZE_3X2) {
                R.layout.widget_limit_3x2
            } else {
                R.layout.widget_limit_4x2
            }
            val views = RemoteViews(context.packageName, layoutRes)
            if (entries.isEmpty()) return bindEmptyState(context, appWidgetId, views)

            views.setViewVisibility(R.id.widget_limit_content, View.VISIBLE)
            views.setViewVisibility(R.id.widget_limit_empty, View.GONE)

            val rowIds = if (bucket == WidgetSizeBucket.SIZE_3X2) {
                listOf(
                    RowViewIds(R.id.widget_limit_row_1, R.id.widget_limit_icon_1, R.id.widget_limit_title_1, R.id.widget_limit_sub_1, R.id.widget_limit_cap_1),
                    RowViewIds(R.id.widget_limit_row_2, R.id.widget_limit_icon_2, R.id.widget_limit_title_2, R.id.widget_limit_sub_2, R.id.widget_limit_cap_2)
                )
            } else {
                listOf(
                    RowViewIds(R.id.widget_limit_row_1, R.id.widget_limit_icon_1, R.id.widget_limit_title_1, R.id.widget_limit_sub_1, R.id.widget_limit_cap_1),
                    RowViewIds(R.id.widget_limit_row_2, R.id.widget_limit_icon_2, R.id.widget_limit_title_2, R.id.widget_limit_sub_2, R.id.widget_limit_cap_2),
                    RowViewIds(R.id.widget_limit_row_3, R.id.widget_limit_icon_3, R.id.widget_limit_title_3, R.id.widget_limit_sub_3, R.id.widget_limit_cap_3)
                )
            }

            rowIds.forEachIndexed { idx, ids ->
                val entry = entries.getOrNull(idx)
                if (entry == null) {
                    views.setViewVisibility(ids.rowId, View.GONE)
                } else {
                    views.setViewVisibility(ids.rowId, View.VISIBLE)
                    views.setImageViewBitmap(ids.iconId, entry.badge)
                    views.setTextViewText(ids.titleId, entry.entity.appName)

                    val (subText, subColor) = line2TextAndColor(entry, now)
                    views.setTextViewText(ids.subId, subText)
                    views.setTextColor(ids.subId, subColor)
                    views.setTextViewText(
                        ids.capId,
                        "Limit: ${formatCleanCap(entry.entity.limitDurationMillis)}"
                    )

                    val rowIntent = createLimitTapIntent(
                        context = context,
                        requestCode = requestCode(appWidgetId, 2 + (idx + 1)),
                        entry = entry
                    )
                    views.setOnClickPendingIntent(ids.rowId, rowIntent)
                }
            }

            // Compute right-hand vertical bar panel dimensions from real card bounds
            val (cardW, cardH) = if (bounds.bucket == bucket) {
                bounds.widthDp to bounds.heightDp
            } else if (bucket == WidgetSizeBucket.SIZE_3X2) {
                WidgetSizeHelper.SIZE_F_3X2.width to WidgetSizeHelper.SIZE_F_3X2.height
            } else {
                WidgetSizeHelper.SIZE_F_4X2.width to WidgetSizeHelper.SIZE_F_4X2.height
            }
            val panelW: Float
            val panelH: Float
            if (bucket == WidgetSizeBucket.SIZE_3X2) {
                val innerW = (cardW - 26f).coerceAtLeast(120f)
                panelW = (innerW * 0.46f - 8f).coerceAtLeast(64f)
                panelH = (cardH - 20f).coerceAtLeast(90f)
            } else {
                val innerW = (cardW - 28f).coerceAtLeast(160f)
                panelW = (innerW * 0.48f - 10f).coerceAtLeast(84f)
                panelH = (cardH - 18f).coerceAtLeast(90f)
            }

            val barSpecs = entries.map { entry ->
                WidgetBitmapRenderer.LimitBarSpec(
                    packageName = entry.entity.packageName,
                    progress = entry.progress,
                    themeColorInt = entry.themeColor,
                    isActive = entry.entity.isActive
                )
            }
            val panelBitmap = WidgetBitmapRenderer.renderLimitVerticalBarsBitmap(
                context = context,
                bars = barSpecs,
                panelWidthDp = panelW,
                panelHeightDp = panelH
            )
            views.setImageViewBitmap(R.id.widget_limit_bars_panel, panelBitmap)

            val tabIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 1),
                targetTab = WidgetContract.TAB_LIMITS
            )
            views.setOnClickPendingIntent(R.id.widget_limit_root, tabIntent)
            views.setOnClickPendingIntent(R.id.widget_limit_bars_panel, tabIntent)

            return views
        }

        private fun createLimitTapIntent(
            context: Context,
            requestCode: Int,
            entry: ResolvedLimitEntry
        ): PendingIntent {
            return if (entry.isLocked) {
                WidgetContract.createDeepLinkPendingIntent(
                    context = context,
                    requestCode = requestCode,
                    targetTab = WidgetContract.TAB_LIMITS,
                    unlockType = WidgetContract.TYPE_LIMIT,
                    unlockId = entry.entity.packageName
                )
            } else {
                WidgetContract.createDeepLinkPendingIntent(
                    context = context,
                    requestCode = requestCode,
                    targetTab = WidgetContract.TAB_LIMITS,
                    editType = WidgetContract.TYPE_LIMIT,
                    editId = entry.entity.packageName
                )
            }
        }

        private data class RowViewIds(
            val rowId: Int,
            val iconId: Int,
            val titleId: Int,
            val subId: Int,
            val capId: Int
        )
    }
}
