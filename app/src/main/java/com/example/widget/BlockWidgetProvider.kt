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
import com.example.model.Block
import com.example.model.Goal
import com.example.repository.BlockRepository
import com.example.ui.screens.formatLockRemaining
import com.example.util.hasOverlayPermission
import com.example.util.hasUsageStatsPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Crash-proof Focus Block Home Screen Widget strictly supporting 2x2, 3x2, and 4x2 layouts.
 * Uses flat ultra-matte surface, bitmap toggle pills, zero RemoteViews tint calls, and safe fallbacks.
 */
class BlockWidgetProvider : AppWidgetProvider() {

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
            WidgetPrefs.removeBlockBinding(context, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetContract.ACTION_BLOCK_TOGGLE_ACTIVE) {
            val blockId = intent.getStringExtra(WidgetContract.EXTRA_ITEM_ID) ?: return
            val appContext = context.applicationContext
            val pendingResult = goAsync()
            scope.launch {
                try {
                    val repo = BlockRepository.getInstance(appContext)
                    val block = repo.blocks.value.firstOrNull { it.id == blockId } ?: return@launch
                    val isLocked = block.lockExpirationTimestamp != null &&
                        System.currentTimeMillis() < block.lockExpirationTimestamp
                    if (isLocked) {
                        openMainActivity(
                            appContext = appContext,
                            targetTab = WidgetContract.TAB_BLOCKS,
                            unlockType = WidgetContract.TYPE_BLOCK,
                            unlockId = block.id
                        )
                        return@launch
                    }

                    val targetActive = !block.isActive
                    if (targetActive && (!hasOverlayPermission(appContext) || !hasUsageStatsPermission(appContext))) {
                        openMainActivity(
                            appContext = appContext,
                            targetTab = WidgetContract.TAB_BLOCKS,
                            editType = WidgetContract.TYPE_BLOCK,
                            editId = block.id
                        )
                        return@launch
                    }

                    repo.updateBlock(block.copy(isActive = targetActive))
                    val manager = AppWidgetManager.getInstance(appContext)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(appContext, BlockWidgetProvider::class.java)
                    )
                    if (ids.isNotEmpty()) {
                        updateWidgets(appContext, manager, ids)
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "ACTION_BLOCK_TOGGLE_ACTIVE failed", t)
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }

    companion object {
        private const val TAG = "BlockWidgetProvider"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val BLOCK_GRADIENT_COLORS = intArrayOf(
            Color.parseColor("#E5534B"), // Red
            Color.parseColor("#F5A623"), // Amber
            Color.parseColor("#34C759")  // Green
        )

        private fun requestCode(appWidgetId: Int, actionIndex: Int): Int {
            return 20000 + (appWidgetId and 0x0FFF) * 8 + (actionIndex and 0x7)
        }

        private fun pushFallbackViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            for (appWidgetId in appWidgetIds) {
                try {
                    val fallback = RemoteViews(context.packageName, R.layout.widget_block_4x2).apply {
                        setViewVisibility(R.id.widget_block_content, View.GONE)
                        setViewVisibility(R.id.widget_block_empty, View.VISIBLE)
                        val configIntent = WidgetContract.createConfigurePendingIntent(
                            context = context,
                            requestCode = requestCode(appWidgetId, 0),
                            configActivityClass = BlockWidgetConfigActivity::class.java,
                            appWidgetId = appWidgetId
                        )
                        setOnClickPendingIntent(R.id.widget_block_root, configIntent)
                        setOnClickPendingIntent(R.id.widget_block_empty, configIntent)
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
            val blocks = try {
                BlockRepository.getInstance(context).blocks.value
            } catch (t: Throwable) {
                Log.e(TAG, "Failed loading blocks", t)
                emptyList()
            }
            val now = System.currentTimeMillis()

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

                    val blockId = WidgetPrefs.getBlockId(context, appWidgetId)
                    val block = blockId?.let { id -> blocks.firstOrNull { it.id == id } }

                    val cubeBitmap = block?.let {
                        WidgetBitmapRenderer.renderBlockAppCube(
                            context = context,
                            packageNames = it.restrictedApps,
                            sizeDp = 36f
                        )
                    }

                    val responsiveViews = WidgetSizeHelper.buildResponsiveRemoteViews(
                        currentBucket = bounds.bucket,
                        build2x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                block = block,
                                bucket = WidgetSizeBucket.SIZE_2X2,
                                now = now,
                                cubeBitmap = cubeBitmap
                            )
                        },
                        build3x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                block = block,
                                bucket = WidgetSizeBucket.SIZE_3X2,
                                now = now,
                                cubeBitmap = cubeBitmap
                            )
                        },
                        build4x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                block = block,
                                bucket = WidgetSizeBucket.SIZE_4X2,
                                now = now,
                                cubeBitmap = cubeBitmap
                            )
                        }
                    )

                    appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed updating block widget id=$appWidgetId", t)
                    pushFallbackViews(context, appWidgetManager, intArrayOf(appWidgetId))
                }
            }
        }

        private fun buildViewsForBucket(
            context: Context,
            appWidgetId: Int,
            block: Block?,
            bucket: WidgetSizeBucket,
            now: Long,
            cubeBitmap: Bitmap?
        ): RemoteViews {
            val layoutRes = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> R.layout.widget_block_2x2
                WidgetSizeBucket.SIZE_3X2 -> R.layout.widget_block_3x2
                WidgetSizeBucket.SIZE_4X2 -> R.layout.widget_block_4x2
            }
            val views = RemoteViews(context.packageName, layoutRes)

            if (block == null) {
                views.setViewVisibility(R.id.widget_block_content, View.GONE)
                views.setViewVisibility(R.id.widget_block_empty, View.VISIBLE)
                val configIntent = WidgetContract.createConfigurePendingIntent(
                    context = context,
                    requestCode = requestCode(appWidgetId, 0),
                    configActivityClass = BlockWidgetConfigActivity::class.java,
                    appWidgetId = appWidgetId
                )
                views.setOnClickPendingIntent(R.id.widget_block_root, configIntent)
                views.setOnClickPendingIntent(R.id.widget_block_empty, configIntent)
                return views
            }

            views.setViewVisibility(R.id.widget_block_content, View.VISIBLE)
            views.setViewVisibility(R.id.widget_block_empty, View.GONE)

            val isLocked = block.lockExpirationTimestamp != null && now < block.lockExpirationTimestamp
            val progress = computeBlockProgress(block)
            val percent = (progress * 100f).toInt().coerceIn(0, 100)
            val quotaText = formatBlockQuota(block)
            val appsCount = block.restrictedApps.size
            val appsLabel = "$appsCount ${if (appsCount == 1) "app" else "apps"}"

            if (cubeBitmap != null) {
                views.setImageViewBitmap(R.id.widget_block_cube, cubeBitmap)
            }
            views.setTextViewText(R.id.widget_block_title, block.name.ifBlank { "Focus Block" })
            views.setTextViewText(R.id.widget_block_quota, quotaText)

            if (bucket != WidgetSizeBucket.SIZE_2X2) {
                val subtitle = when {
                    isLocked -> "Locked • ${formatLockRemaining(block.lockExpirationTimestamp ?: now, now)}"
                    bucket == WidgetSizeBucket.SIZE_3X2 -> appsLabel
                    block.isActive -> "Active • $appsLabel"
                    else -> "Paused • $appsLabel"
                }
                views.setTextViewText(R.id.widget_block_subtitle, subtitle)
                views.setTextColor(
                    R.id.widget_block_subtitle,
                    if (isLocked) Color.parseColor("#E5534B") else Color.parseColor("#8A8A92")
                )
            }

            // Crisp monochrome ON/OFF/LOCK toggle pill rendered strictly as Bitmap (<= 140x70 px)
            val pillState = when {
                isLocked -> WidgetBitmapRenderer.TogglePillState.LOCKED
                block.isActive -> WidgetBitmapRenderer.TogglePillState.ON
                else -> WidgetBitmapRenderer.TogglePillState.OFF
            }
            val (pillW, pillH) = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> 46f to 22f
                WidgetSizeBucket.SIZE_3X2 -> 52f to 26f
                WidgetSizeBucket.SIZE_4X2 -> 56f to 28f
            }
            views.setImageViewBitmap(
                R.id.widget_block_toggle_pill,
                WidgetBitmapRenderer.renderTogglePillBitmap(context, pillState, pillW, pillH)
            )

            // Tinted Lock/Unlock icon rendered strictly via Canvas Bitmap (zero RemoteViews tint calls)
            if (bucket != WidgetSizeBucket.SIZE_2X2) {
                val lockIconBitmap = WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                    context = context,
                    drawableResId = if (isLocked) R.drawable.ic_widget_lock else R.drawable.ic_widget_unlock,
                    tintColorInt = if (isLocked) Color.parseColor("#E5534B") else Color.parseColor("#8A8A92"),
                    sizePx = 42
                )
                if (lockIconBitmap != null) {
                    views.setImageViewBitmap(R.id.widget_block_lock_btn_icon, lockIconBitmap)
                }
            }

            if (bucket == WidgetSizeBucket.SIZE_4X2) {
                views.setTextViewText(R.id.widget_block_percent_text, "$percent%")
                views.setTextColor(
                    R.id.widget_block_percent_text,
                    if (percent >= 100) Color.parseColor("#34C759") else Color.parseColor("#F5F5F7")
                )
            }

            // Slim 4dp Red -> Amber -> Green gradient progress bar (zero stop dot, <= 560x12 px)
            val barWidthDp = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> 116f
                WidgetSizeBucket.SIZE_3X2 -> 184f
                WidgetSizeBucket.SIZE_4X2 -> 252f
            }
            views.setImageViewBitmap(
                R.id.widget_block_progress_bar,
                WidgetBitmapRenderer.renderHorizontalGradientBar(
                    context = context,
                    progress = progress,
                    gradientColors = BLOCK_GRADIENT_COLORS,
                    widthDp = barWidthDp,
                    heightDp = 4f
                )
            )

            val tabIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 1),
                targetTab = WidgetContract.TAB_BLOCKS
            )
            val editIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 2),
                targetTab = WidgetContract.TAB_BLOCKS,
                editType = WidgetContract.TYPE_BLOCK,
                editId = block.id
            )
            val unlockIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 3),
                targetTab = WidgetContract.TAB_BLOCKS,
                unlockType = WidgetContract.TYPE_BLOCK,
                unlockId = block.id
            )
            val bodyIntent = if (isLocked) unlockIntent else editIntent

            views.setOnClickPendingIntent(R.id.widget_block_root, bodyIntent)
            views.setOnClickPendingIntent(R.id.widget_block_header_tap, if (isLocked) unlockIntent else tabIntent)
            if (bucket != WidgetSizeBucket.SIZE_2X2) {
                views.setOnClickPendingIntent(R.id.widget_block_lock_btn, bodyIntent)
            }

            if (isLocked) {
                views.setOnClickPendingIntent(R.id.widget_block_toggle_pill, unlockIntent)
            } else {
                val toggleIntent = Intent(context, BlockWidgetProvider::class.java).apply {
                    action = WidgetContract.ACTION_BLOCK_TOGGLE_ACTIVE
                    putExtra(WidgetContract.EXTRA_APP_WIDGET_ID, appWidgetId)
                    putExtra(WidgetContract.EXTRA_ITEM_ID, block.id)
                }
                views.setOnClickPendingIntent(
                    R.id.widget_block_toggle_pill,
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

        private fun computeBlockProgress(block: Block): Float {
            if (block.goals.isEmpty()) return 0f
            val fractions = block.goals.map { goal ->
                when (goal) {
                    is Goal.Steps -> if (goal.targetSteps > 0) goal.currentSteps.toFloat() / goal.targetSteps else 1f
                    is Goal.Focus -> if (goal.targetMinutes > 0) goal.currentMinutes.toFloat() / goal.targetMinutes else 1f
                    is Goal.AppTime -> if (goal.targetMinutes > 0) goal.currentMinutes.toFloat() / goal.targetMinutes else 1f
                }.coerceIn(0f, 1f)
            }
            return fractions.average().toFloat().coerceIn(0f, 1f)
        }

        private fun formatBlockQuota(block: Block): String {
            val first = block.goals.firstOrNull() ?: return if (block.isActive) "Active" else "Paused"
            return when (first) {
                is Goal.Steps -> "${first.currentSteps} / ${first.targetSteps}"
                is Goal.Focus -> "${first.currentMinutes} / ${first.targetMinutes}m"
                is Goal.AppTime -> "${first.currentMinutes} / ${first.targetMinutes}m"
            }
        }
    }
}
