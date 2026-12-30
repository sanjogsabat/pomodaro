package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.data.AppDatabase
import com.example.data.GoalDateUtils
import com.example.data.GoalEntity
import com.example.data.GoalLogEntity
import com.example.repository.GoalRepository
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Crash-proof Goal Heatmap Home Screen Widget strictly supporting 2x2, 3x2, and 4x2 layouts.
 * Flat ultra-matte surface (no glow/shine), edge-to-edge heatmap fill, zero RemoteViews tint calls.
 */
class GoalHeatmapWidgetProvider : AppWidgetProvider() {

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
            WidgetPrefs.removeGoalBinding(context, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetContract.ACTION_GOAL_TOGGLE_STATUS) {
            val goalId = intent.getStringExtra(WidgetContract.EXTRA_ITEM_ID)?.toLongOrNull() ?: return
            val targetStatus = intent.getStringExtra(WidgetContract.EXTRA_GOAL_STATUS) ?: return
            val appContext = context.applicationContext
            val pendingResult = goAsync()
            scope.launch {
                try {
                    val repo = GoalRepository.getInstance(appContext)
                    repo.toggleGoalStatus(goalId, GoalDateUtils.todayEpochDay(), targetStatus)
                    val manager = AppWidgetManager.getInstance(appContext)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(appContext, GoalHeatmapWidgetProvider::class.java)
                    )
                    if (ids.isNotEmpty()) {
                        updateWidgets(appContext, manager, ids)
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "ACTION_GOAL_TOGGLE_STATUS failed", t)
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }

    companion object {
        private const val TAG = "GoalHeatmapWidget"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun requestCode(appWidgetId: Int, actionIndex: Int): Int {
            return 10000 + (appWidgetId and 0x0FFF) * 8 + (actionIndex and 0x7)
        }

        private fun pushFallbackViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            for (appWidgetId in appWidgetIds) {
                try {
                    val fallback = RemoteViews(context.packageName, R.layout.widget_goal_4x2).apply {
                        setViewVisibility(R.id.widget_goal_content, View.GONE)
                        setViewVisibility(R.id.widget_goal_empty, View.VISIBLE)
                        val configIntent = WidgetContract.createConfigurePendingIntent(
                            context = context,
                            requestCode = requestCode(appWidgetId, 0),
                            configActivityClass = GoalWidgetConfigActivity::class.java,
                            appWidgetId = appWidgetId
                        )
                        setOnClickPendingIntent(R.id.widget_goal_root, configIntent)
                        setOnClickPendingIntent(R.id.widget_goal_empty, configIntent)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, fallback)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed pushing fallback view for id=$appWidgetId", t)
                }
            }
        }

        suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            overrideOptionsById: Map<Int, Bundle> = emptyMap()
        ) {
            val dao = try {
                AppDatabase.getDatabase(context).goalDao()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed opening GoalDao", t)
                null
            }
            val todayEpochDay = GoalDateUtils.todayEpochDay()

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

                    val goalId = WidgetPrefs.getGoalId(context, appWidgetId)
                    val goal = try {
                        if (dao != null && goalId != null) dao.getGoalById(goalId) else null
                    } catch (t: Throwable) {
                        Log.e(TAG, "Failed loading goal id=$goalId", t)
                        null
                    }
                    val logsByDay = try {
                        if (dao != null && goal != null) {
                            dao.getLogsForGoalSnapshot(goal.id).associate { it.epochDay to it.status }
                        } else {
                            emptyMap()
                        }
                    } catch (t: Throwable) {
                        Log.e(TAG, "Failed loading logs for goal id=${goal?.id}", t)
                        emptyMap()
                    }

                    val responsiveViews = WidgetSizeHelper.buildResponsiveRemoteViews(
                        currentBucket = bounds.bucket,
                        build2x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                goal = goal,
                                logsByDay = logsByDay,
                                todayEpochDay = todayEpochDay,
                                bucket = WidgetSizeBucket.SIZE_2X2,
                                cardWidthDp = if (bounds.bucket == WidgetSizeBucket.SIZE_2X2) bounds.widthDp else 140f,
                                cardHeightDp = bounds.heightDp
                            )
                        },
                        build3x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                goal = goal,
                                logsByDay = logsByDay,
                                todayEpochDay = todayEpochDay,
                                bucket = WidgetSizeBucket.SIZE_3X2,
                                cardWidthDp = if (bounds.bucket == WidgetSizeBucket.SIZE_3X2) bounds.widthDp else 212f,
                                cardHeightDp = bounds.heightDp
                            )
                        },
                        build4x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                goal = goal,
                                logsByDay = logsByDay,
                                todayEpochDay = todayEpochDay,
                                bucket = WidgetSizeBucket.SIZE_4X2,
                                cardWidthDp = if (bounds.bucket == WidgetSizeBucket.SIZE_4X2) bounds.widthDp else 284f,
                                cardHeightDp = bounds.heightDp
                            )
                        }
                    )

                    appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed updating goal widget id=$appWidgetId", t)
                    pushFallbackViews(context, appWidgetManager, intArrayOf(appWidgetId))
                }
            }
        }

        private fun buildViewsForBucket(
            context: Context,
            appWidgetId: Int,
            goal: GoalEntity?,
            logsByDay: Map<Long, String>,
            todayEpochDay: Long,
            bucket: WidgetSizeBucket,
            cardWidthDp: Float,
            cardHeightDp: Float
        ): RemoteViews {
            val layoutRes = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> R.layout.widget_goal_2x2
                WidgetSizeBucket.SIZE_3X2 -> R.layout.widget_goal_3x2
                WidgetSizeBucket.SIZE_4X2 -> R.layout.widget_goal_4x2
            }
            val views = RemoteViews(context.packageName, layoutRes)

            if (goal == null) {
                views.setViewVisibility(R.id.widget_goal_content, View.GONE)
                views.setViewVisibility(R.id.widget_goal_empty, View.VISIBLE)
                val configPendingIntent = WidgetContract.createConfigurePendingIntent(
                    context = context,
                    requestCode = requestCode(appWidgetId, 0),
                    configActivityClass = GoalWidgetConfigActivity::class.java,
                    appWidgetId = appWidgetId
                )
                views.setOnClickPendingIntent(R.id.widget_goal_root, configPendingIntent)
                views.setOnClickPendingIntent(R.id.widget_goal_empty, configPendingIntent)
                return views
            }

            val createdEpochDay = GoalDateUtils.epochDayFromTimestamp(goal.createdAt)
            val streak = GoalDateUtils.calculateStreak(createdEpochDay, todayEpochDay, logsByDay)
            val todayStatus = logsByDay[todayEpochDay]
            val isMissed = todayStatus == GoalLogEntity.STATUS_MISSED
            val isCompleted = todayStatus == GoalLogEntity.STATUS_COMPLETED
            val opaqueGoalColor = goal.colorHex.toInt() or 0xFF000000.toInt()

            views.setViewVisibility(R.id.widget_goal_content, View.VISIBLE)
            views.setViewVisibility(R.id.widget_goal_empty, View.GONE)

            views.setTextViewText(R.id.widget_goal_title, goal.name)
            val streakText = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> "${streak}d"
                WidgetSizeBucket.SIZE_3X2 -> "Streak: ${streak}d"
                WidgetSizeBucket.SIZE_4X2 -> "Streak: $streak ${if (streak == 1) "day" else "days"}"
            }
            views.setTextViewText(R.id.widget_goal_streak, streakText)

            val flameColor = if (streak > 0) opaqueGoalColor else Color.parseColor("#8A8A92")
            WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                context = context,
                drawableResId = R.drawable.ic_widget_flame,
                tintColorInt = flameColor,
                sizePx = 36
            )?.let { views.setImageViewBitmap(R.id.widget_goal_streak_icon, it) }

            // Matching flat dark squircle buttons (10dp radius on 3x2/4x2; 28dp on 2x2)
            val btnSizeDp = if (bucket == WidgetSizeBucket.SIZE_2X2) 28f else 34f
            val cornerDp = if (bucket == WidgetSizeBucket.SIZE_2X2) 8f else 10f
            val inactiveFill = Color.argb(0x18, 255, 255, 255)
            val inactiveBorder = Color.argb(0x1A, 255, 255, 255)
            val activeFill = ColorUtils.setAlphaComponent(opaqueGoalColor, (0.24f * 255f).roundToInt())
            val activeBorder = ColorUtils.setAlphaComponent(opaqueGoalColor, (0.58f * 255f).roundToInt())
            val inactiveIconTint = Color.parseColor("#B0B0B8")

            views.setImageViewBitmap(
                R.id.widget_goal_btn_missed_bg,
                renderSquircleButtonBg(
                    fillColor = if (isMissed) activeFill else inactiveFill,
                    borderColor = if (isMissed) activeBorder else inactiveBorder,
                    cornerRatio = cornerDp / btnSizeDp
                )
            )
            WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                context = context,
                drawableResId = R.drawable.ic_widget_close,
                tintColorInt = if (isMissed) opaqueGoalColor else inactiveIconTint,
                sizePx = 40
            )?.let { views.setImageViewBitmap(R.id.widget_goal_btn_missed_icon, it) }

            views.setImageViewBitmap(
                R.id.widget_goal_btn_complete_bg,
                renderSquircleButtonBg(
                    fillColor = if (isCompleted) activeFill else inactiveFill,
                    borderColor = if (isCompleted) activeBorder else inactiveBorder,
                    cornerRatio = cornerDp / btnSizeDp
                )
            )
            WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                context = context,
                drawableResId = R.drawable.ic_widget_shield,
                tintColorInt = if (isCompleted) opaqueGoalColor else inactiveIconTint,
                sizePx = 44
            )?.let { views.setImageViewBitmap(R.id.widget_goal_btn_complete_icon, it) }

            // Edge-to-edge inner dimensions matching exact card width/height minus padding & header
            val padDp = if (bucket == WidgetSizeBucket.SIZE_2X2) 12f else 14f
            val headerPlusGapDp = 44f
            val innerW = (cardWidthDp - padDp * 2f).coerceAtLeast(80f)
            val innerH = (cardHeightDp - padDp * 2f - headerPlusGapDp).coerceAtLeast(50f)

            val heatmap = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> WidgetBitmapRenderer.renderGoalHeatmapEdgeToEdge(
                    context = context,
                    goalColorInt = opaqueGoalColor,
                    logsByDay = logsByDay,
                    createdEpochDay = createdEpochDay,
                    todayEpochDay = todayEpochDay,
                    innerWidthDp = innerW,
                    innerHeightDp = innerH,
                    gapDp = 2.6f,
                    showMonthDividers = false,
                    showMonthLabels = false,
                    minWeeks = 7,
                    maxWeeks = 10,
                    maxPixelsBudget = 24_000
                )
                WidgetSizeBucket.SIZE_3X2 -> WidgetBitmapRenderer.renderGoalHeatmapEdgeToEdge(
                    context = context,
                    goalColorInt = opaqueGoalColor,
                    logsByDay = logsByDay,
                    createdEpochDay = createdEpochDay,
                    todayEpochDay = todayEpochDay,
                    innerWidthDp = innerW,
                    innerHeightDp = innerH,
                    gapDp = 2.4f,
                    showMonthDividers = true,
                    showMonthLabels = false,
                    minWeeks = 12,
                    maxWeeks = 17,
                    maxPixelsBudget = 36_000
                )
                WidgetSizeBucket.SIZE_4X2 -> WidgetBitmapRenderer.renderGoalHeatmapEdgeToEdge(
                    context = context,
                    goalColorInt = opaqueGoalColor,
                    logsByDay = logsByDay,
                    createdEpochDay = createdEpochDay,
                    todayEpochDay = todayEpochDay,
                    innerWidthDp = innerW,
                    innerHeightDp = innerH,
                    gapDp = 2.2f,
                    showMonthDividers = true,
                    showMonthLabels = true,
                    minWeeks = 17,
                    maxWeeks = 24,
                    maxPixelsBudget = 50_000
                )
            }
            views.setImageViewBitmap(R.id.widget_goal_heatmap_image, heatmap)

            val tabIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 1),
                targetTab = WidgetContract.TAB_GOALS
            )
            val editIntent = WidgetContract.createDeepLinkPendingIntent(
                context = context,
                requestCode = requestCode(appWidgetId, 2),
                targetTab = WidgetContract.TAB_GOALS,
                editType = WidgetContract.TYPE_GOAL,
                editId = goal.id.toString()
            )
            views.setOnClickPendingIntent(R.id.widget_goal_header_tap, tabIntent)
            views.setOnClickPendingIntent(R.id.widget_goal_root, editIntent)
            views.setOnClickPendingIntent(R.id.widget_goal_heatmap_image, editIntent)

            val missedIntent = Intent(context, GoalHeatmapWidgetProvider::class.java).apply {
                action = WidgetContract.ACTION_GOAL_TOGGLE_STATUS
                putExtra(WidgetContract.EXTRA_APP_WIDGET_ID, appWidgetId)
                putExtra(WidgetContract.EXTRA_ITEM_ID, goal.id.toString())
                putExtra(WidgetContract.EXTRA_GOAL_STATUS, GoalLogEntity.STATUS_MISSED)
            }
            views.setOnClickPendingIntent(
                R.id.widget_goal_btn_missed,
                PendingIntent.getBroadcast(
                    context,
                    requestCode(appWidgetId, 3),
                    missedIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            val completeIntent = Intent(context, GoalHeatmapWidgetProvider::class.java).apply {
                action = WidgetContract.ACTION_GOAL_TOGGLE_STATUS
                putExtra(WidgetContract.EXTRA_APP_WIDGET_ID, appWidgetId)
                putExtra(WidgetContract.EXTRA_ITEM_ID, goal.id.toString())
                putExtra(WidgetContract.EXTRA_GOAL_STATUS, GoalLogEntity.STATUS_COMPLETED)
            }
            views.setOnClickPendingIntent(
                R.id.widget_goal_btn_complete,
                PendingIntent.getBroadcast(
                    context,
                    requestCode(appWidgetId, 4),
                    completeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            return views
        }

        private fun renderSquircleButtonBg(
            fillColor: Int,
            borderColor: Int,
            cornerRatio: Float
        ): Bitmap {
            val size = 64
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val r = (size * cornerRatio).coerceIn(8f, size * 0.42f)
            val stroke = 2f
            val half = stroke / 2f
            val rect = RectF(half, half, size - half, size - half)
            canvas.drawRoundRect(
                rect, r, r,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
            )
            canvas.drawRoundRect(
                rect, r, r,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                }
            )
            return bitmap
        }
    }
}
