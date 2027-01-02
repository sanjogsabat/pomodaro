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
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Crash-proof Focus Block Home Screen Widget strictly supporting 2x2, 3x2, and 4x2 layouts.
 * Dark matte-glass surface, themed badge (custom icon/emoji or 2x2 app cluster), glowing
 * circular goal progress rings, glowing white-core dot progress bar, and zero RemoteViews tint calls.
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
        private const val DEFAULT_THEME_COLOR_HEX = 0xFFF2A365L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

                    // Generate themed badge bitmap once per widget update and reuse across all 3 buckets
                    val badgeBitmap = block?.let {
                        val themeColor = ((it.colorHex ?: DEFAULT_THEME_COLOR_HEX).toInt()) or 0xFF000000.toInt()
                        WidgetBitmapRenderer.renderBlockBadgeBitmap(
                            context = context,
                            iconKey = it.iconKey,
                            isEmoji = it.isEmoji,
                            restrictedApps = it.restrictedApps,
                            themeColorInt = themeColor,
                            sizeDp = 34f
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
                                cardWidthDp = if (bounds.bucket == WidgetSizeBucket.SIZE_2X2) bounds.widthDp else 140f,
                                cardHeightDp = bounds.heightDp,
                                now = now,
                                badgeBitmap = badgeBitmap
                            )
                        },
                        build3x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                block = block,
                                bucket = WidgetSizeBucket.SIZE_3X2,
                                cardWidthDp = if (bounds.bucket == WidgetSizeBucket.SIZE_3X2) bounds.widthDp else 212f,
                                cardHeightDp = bounds.heightDp,
                                now = now,
                                badgeBitmap = badgeBitmap
                            )
                        },
                        build4x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                block = block,
                                bucket = WidgetSizeBucket.SIZE_4X2,
                                cardWidthDp = if (bounds.bucket == WidgetSizeBucket.SIZE_4X2) bounds.widthDp else 284f,
                                cardHeightDp = bounds.heightDp,
                                now = now,
                                badgeBitmap = badgeBitmap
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
            cardWidthDp: Float,
            cardHeightDp: Float,
            now: Long,
            badgeBitmap: Bitmap?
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

            val themeColorInt = ((block.colorHex ?: DEFAULT_THEME_COLOR_HEX).toInt()) or 0xFF000000.toInt()
            val isLocked = block.lockExpirationTimestamp != null && now < block.lockExpirationTimestamp
            val progress = computeBlockProgress(block)
            val percent = (progress * 100f).roundToInt().coerceIn(0, 100)
            val goalSpecs = buildGoalRingSpecs(block)
            val appsCount = block.restrictedApps.size
            val appsLabel = "$appsCount ${if (appsCount == 1) "app" else "apps"}"

            if (badgeBitmap != null) {
                views.setImageViewBitmap(R.id.widget_block_cube, badgeBitmap)
            }
            views.setTextViewText(R.id.widget_block_title, block.name.ifBlank { "Focus Block" })

            val pillState = when {
                isLocked -> WidgetBitmapRenderer.TogglePillState.LOCKED
                block.isActive -> WidgetBitmapRenderer.TogglePillState.ON
                else -> WidgetBitmapRenderer.TogglePillState.OFF
            }
            val (pillW, pillH) = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> 46f to 22f
                WidgetSizeBucket.SIZE_3X2 -> 48f to 24f
                WidgetSizeBucket.SIZE_4X2 -> 52f to 26f
            }
            views.setImageViewBitmap(
                R.id.widget_block_toggle_pill,
                WidgetBitmapRenderer.renderTogglePillBitmap(context, pillState, pillW, pillH)
            )

            when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> {
                    val compactStatus = when {
                        isLocked -> "Locked · ${formatLockRemaining(block.lockExpirationTimestamp ?: now, now)}"
                        block.goals.isNotEmpty() -> "$percent% · $appsLabel"
                        block.isActive -> "Active · $appsLabel"
                        else -> "Paused · $appsLabel"
                    }
                    views.setTextViewText(R.id.widget_block_quota, compactStatus)
                    views.setTextColor(
                        R.id.widget_block_quota,
                        if (isLocked) Color.parseColor("#E5534B") else Color.parseColor("#8A8A92")
                    )

                    val ringsW = (cardWidthDp - 24f).coerceIn(96f, 150f)
                    val ringsH = (cardHeightDp - 82f).coerceIn(36f, 64f)
                    views.setImageViewBitmap(
                        R.id.widget_block_rings_image,
                        WidgetBitmapRenderer.renderBlockGoalRingsBitmap(
                            context = context,
                            goals = goalSpecs,
                            themeColorInt = themeColorInt,
                            widthDp = ringsW,
                            heightDp = ringsH,
                            showLabels = false,
                            maxPixelsBudget = 14_000,
                            maxWidthPx = 210,
                            maxHeightPx = 88
                        )
                    )

                    views.setImageViewBitmap(
                        R.id.widget_block_progress_bar,
                        WidgetBitmapRenderer.renderBlockGlowingDotBarBitmap(
                            context = context,
                            progress = progress,
                            themeColorInt = themeColorInt,
                            widthDp = (cardWidthDp - 24f).coerceIn(96f, 150f),
                            heightDp = 12f,
                            dotCount = 13
                        )
                    )
                }

                WidgetSizeBucket.SIZE_3X2 -> {
                    val subtitle = when {
                        isLocked -> "Locked · ${formatLockRemaining(block.lockExpirationTimestamp ?: now, now)}"
                        block.isActive -> "Active · $appsLabel"
                        else -> "Paused · $appsLabel"
                    }
                    views.setTextViewText(R.id.widget_block_subtitle, subtitle)
                    views.setTextColor(
                        R.id.widget_block_subtitle,
                        if (isLocked) Color.parseColor("#E5534B") else Color.parseColor("#8A8A92")
                    )

                    views.setImageViewBitmap(
                        R.id.widget_block_percent_pill,
                        WidgetBitmapRenderer.renderBlockPercentPillBitmap(
                            context = context,
                            percent = percent,
                            themeColorInt = themeColorInt,
                            isLocked = isLocked,
                            isActive = block.isActive,
                            widthDp = 44f,
                            heightDp = 20f
                        )
                    )

                    WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                        context = context,
                        drawableResId = if (isLocked) R.drawable.ic_widget_lock else R.drawable.ic_widget_unlock,
                        tintColorInt = if (isLocked) Color.parseColor("#E5534B") else Color.parseColor("#8A8A92"),
                        sizePx = 38
                    )?.let { views.setImageViewBitmap(R.id.widget_block_lock_btn_icon, it) }

                    val ringsW = ((cardWidthDp - 24f) * 0.52f - 8f).coerceIn(82f, 122f)
                    val ringsH = (cardHeightDp - 42f).coerceIn(72f, 112f)
                    views.setImageViewBitmap(
                        R.id.widget_block_rings_image,
                        WidgetBitmapRenderer.renderBlockGoalRingsBitmap(
                            context = context,
                            goals = goalSpecs,
                            themeColorInt = themeColorInt,
                            widthDp = ringsW,
                            heightDp = ringsH,
                            showLabels = true,
                            maxPixelsBudget = 16_000,
                            maxWidthPx = 190,
                            maxHeightPx = 152
                        )
                    )

                    views.setImageViewBitmap(
                        R.id.widget_block_progress_bar,
                        WidgetBitmapRenderer.renderBlockGlowingDotBarBitmap(
                            context = context,
                            progress = progress,
                            themeColorInt = themeColorInt,
                            widthDp = (cardWidthDp - 24f).coerceIn(140f, 224f),
                            heightDp = 12f,
                            dotCount = 21
                        )
                    )
                }

                WidgetSizeBucket.SIZE_4X2 -> {
                    val subtitle = when {
                        isLocked -> "Locked · ${formatLockRemaining(block.lockExpirationTimestamp ?: now, now)} · $appsLabel"
                        block.isActive -> "Active · $appsLabel"
                        else -> "Paused · $appsLabel"
                    }
                    views.setTextViewText(R.id.widget_block_subtitle, subtitle)
                    views.setTextColor(
                        R.id.widget_block_subtitle,
                        if (isLocked) Color.parseColor("#E5534B") else Color.parseColor("#8A8A92")
                    )

                    views.setImageViewBitmap(
                        R.id.widget_block_percent_pill,
                        WidgetBitmapRenderer.renderBlockPercentPillBitmap(
                            context = context,
                            percent = percent,
                            themeColorInt = themeColorInt,
                            isLocked = isLocked,
                            isActive = block.isActive,
                            widthDp = 46f,
                            heightDp = 22f
                        )
                    )

                    WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                        context = context,
                        drawableResId = if (isLocked) R.drawable.ic_widget_lock else R.drawable.ic_widget_unlock,
                        tintColorInt = if (isLocked) Color.parseColor("#E5534B") else Color.parseColor("#8A8A92"),
                        sizePx = 40
                    )?.let { views.setImageViewBitmap(R.id.widget_block_lock_btn_icon, it) }

                    val ringsW = (cardWidthDp - 26f).coerceIn(180f, 290f)
                    val ringsH = (cardHeightDp - 82f).coerceIn(46f, 68f)
                    views.setImageViewBitmap(
                        R.id.widget_block_rings_image,
                        WidgetBitmapRenderer.renderBlockGoalRingsBitmap(
                            context = context,
                            goals = goalSpecs,
                            themeColorInt = themeColorInt,
                            widthDp = ringsW,
                            heightDp = ringsH,
                            showLabels = true,
                            maxPixelsBudget = 18_000,
                            maxWidthPx = 280,
                            maxHeightPx = 92
                        )
                    )

                    views.setImageViewBitmap(
                        R.id.widget_block_progress_bar,
                        WidgetBitmapRenderer.renderBlockGlowingDotBarBitmap(
                            context = context,
                            progress = progress,
                            themeColorInt = themeColorInt,
                            widthDp = (cardWidthDp - 26f).coerceIn(180f, 290f),
                            heightDp = 12f,
                            dotCount = 29
                        )
                    )
                }
            }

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
            views.setOnClickPendingIntent(R.id.widget_block_rings_image, bodyIntent)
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

        private fun buildGoalRingSpecs(block: Block): List<WidgetBitmapRenderer.BlockGoalRingSpec> {
            return block.goals.take(3).map { goal ->
                when (goal) {
                    is Goal.Steps -> {
                        val frac = if (goal.targetSteps > 0) {
                            (goal.currentSteps.toFloat() / goal.targetSteps).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        WidgetBitmapRenderer.BlockGoalRingSpec(
                            kind = WidgetBitmapRenderer.BlockGoalKind.STEPS,
                            progress = frac,
                            compactText = "${formatCompactCount(goal.currentSteps)} / ${formatCompactCount(goal.targetSteps)}"
                        )
                    }
                    is Goal.Focus -> {
                        val frac = if (goal.targetMinutes > 0) {
                            (goal.currentMinutes.toFloat() / goal.targetMinutes).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        WidgetBitmapRenderer.BlockGoalRingSpec(
                            kind = WidgetBitmapRenderer.BlockGoalKind.FOCUS,
                            progress = frac,
                            compactText = "${goal.currentMinutes}m / ${goal.targetMinutes}m"
                        )
                    }
                    is Goal.AppTime -> {
                        val frac = if (goal.targetMinutes > 0) {
                            (goal.currentMinutes.toFloat() / goal.targetMinutes).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        WidgetBitmapRenderer.BlockGoalRingSpec(
                            kind = WidgetBitmapRenderer.BlockGoalKind.APP_TIME,
                            progress = frac,
                            compactText = "${goal.currentMinutes}m / ${goal.targetMinutes}m"
                        )
                    }
                }
            }
        }

        private fun formatCompactCount(value: Int): String {
            return when {
                value >= 1000 && value % 1000 == 0 -> "${value / 1000}k"
                value >= 1000 -> String.format(Locale.US, "%.1fk", value / 1000f)
                else -> value.toString()
            }
        }
    }
}
