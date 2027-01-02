package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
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
 * Dark matte-glass card aesthetic with glowing white-core dots, Binder-safe Canvas Bitmaps,
 * and zero RemoteViews tint calls.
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

                    // Render the goal badge once per widget update and reuse across all 3 buckets
                    val badgeBitmap = goal?.let {
                        val opaqueColor = it.colorHex.toInt() or 0xFF000000.toInt()
                        WidgetBitmapRenderer.renderGoalBadgeBitmap(
                            context = context,
                            iconKey = it.iconKey,
                            isEmoji = it.isEmoji,
                            goalColorInt = opaqueColor,
                            sizeDp = 32f
                        )
                    }

                    val responsiveViews = WidgetSizeHelper.buildResponsiveRemoteViews(
                        currentBucket = bounds.bucket,
                        build2x2 = {
                            buildViewsForBucket(
                                context = context,
                                appWidgetId = appWidgetId,
                                goal = goal,
                                badgeBitmap = badgeBitmap,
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
                                badgeBitmap = badgeBitmap,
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
                                badgeBitmap = badgeBitmap,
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
            badgeBitmap: Bitmap?,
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
            val isCompletedToday = logsByDay[todayEpochDay] == GoalLogEntity.STATUS_COMPLETED
            val opaqueGoalColor = goal.colorHex.toInt() or 0xFF000000.toInt()

            val windowStart = maxOf(createdEpochDay, todayEpochDay - 27L)
            val eligibleDays = (todayEpochDay - windowStart + 1L).toInt().coerceAtLeast(1)
            var completedDays = 0
            if (windowStart <= todayEpochDay) {
                for (day in windowStart..todayEpochDay) {
                    val status = logsByDay[day]
                    val counted = if (day < todayEpochDay) {
                        status != GoalLogEntity.STATUS_MISSED
                    } else {
                        status == GoalLogEntity.STATUS_COMPLETED
                    }
                    if (counted) completedDays++
                }
            }
            val consistencyPct = ((completedDays * 100f) / eligibleDays).roundToInt().coerceIn(0, 100)

            views.setViewVisibility(R.id.widget_goal_content, View.VISIBLE)
            views.setViewVisibility(R.id.widget_goal_empty, View.GONE)

            if (badgeBitmap != null) {
                views.setImageViewBitmap(R.id.widget_goal_badge_icon, badgeBitmap)
            }
            views.setTextViewText(R.id.widget_goal_title, goal.name)

            when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> {
                    views.setTextViewText(R.id.widget_goal_streak, "${streak}d streak")
                    val weeklyDots = WidgetBitmapRenderer.renderGoalWeeklyDotsBitmap(
                        context = context,
                        goalColorInt = opaqueGoalColor,
                        logsByDay = logsByDay,
                        createdEpochDay = createdEpochDay,
                        todayEpochDay = todayEpochDay,
                        widthDp = (cardWidthDp - 24f).coerceIn(108f, 152f),
                        heightDp = 36f
                    )
                    views.setImageViewBitmap(R.id.widget_goal_heatmap_image, weeklyDots)

                    val actionPill = WidgetBitmapRenderer.renderGoalActionPillBitmap(
                        context = context,
                        isCompleted = isCompletedToday,
                        goalColorInt = opaqueGoalColor,
                        widthDp = 122f,
                        heightDp = 28f
                    )
                    views.setImageViewBitmap(R.id.widget_goal_btn_complete, actionPill)
                }

                WidgetSizeBucket.SIZE_3X2 -> {
                    views.setTextViewText(R.id.widget_goal_streak, "${streak}d streak")
                    views.setTextViewText(R.id.widget_goal_meta, "$consistencyPct% · ${goal.category}")

                    val gridW = ((cardWidthDp - 24f) * 0.57f - 10f).coerceIn(96f, 132f)
                    val gridH = (cardHeightDp - 24f).coerceIn(88f, 120f)
                    val fiveWeekGrid = WidgetBitmapRenderer.renderGoal5WeekGridBitmap(
                        context = context,
                        goalColorInt = opaqueGoalColor,
                        logsByDay = logsByDay,
                        createdEpochDay = createdEpochDay,
                        todayEpochDay = todayEpochDay,
                        widthDp = gridW,
                        heightDp = gridH
                    )
                    views.setImageViewBitmap(R.id.widget_goal_heatmap_image, fiveWeekGrid)

                    val actionPill = WidgetBitmapRenderer.renderGoalActionPillBitmap(
                        context = context,
                        isCompleted = isCompletedToday,
                        goalColorInt = opaqueGoalColor,
                        widthDp = 88f,
                        heightDp = 28f
                    )
                    views.setImageViewBitmap(R.id.widget_goal_btn_complete, actionPill)
                }

                WidgetSizeBucket.SIZE_4X2 -> {
                    views.setTextViewText(
                        R.id.widget_goal_streak,
                        "${streak}d streak · $consistencyPct% consistency"
                    )
                    views.setTextViewText(
                        R.id.widget_goal_footer,
                        "$completedDays of $eligibleDays days completed · ${goal.category}"
                    )

                    val innerW = (cardWidthDp - 26f).coerceAtLeast(120f)
                    val innerH = (cardHeightDp - 26f - 64f).coerceAtLeast(46f)
                    val heatmap = WidgetBitmapRenderer.renderGoalHeatmapEdgeToEdge(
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
                        minWeeks = 14,
                        maxWeeks = 20,
                        maxPixelsBudget = 36_000
                    )
                    views.setImageViewBitmap(R.id.widget_goal_heatmap_image, heatmap)

                    val actionPill = WidgetBitmapRenderer.renderGoalActionPillBitmap(
                        context = context,
                        isCompleted = isCompletedToday,
                        goalColorInt = opaqueGoalColor,
                        widthDp = 82f,
                        heightDp = 28f
                    )
                    views.setImageViewBitmap(R.id.widget_goal_btn_complete, actionPill)
                }
            }

            views.setContentDescription(
                R.id.widget_goal_btn_complete,
                if (isCompletedToday) "Done today" else "Check in"
            )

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
    }
}
