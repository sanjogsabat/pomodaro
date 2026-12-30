package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Independent Scalable Focus Timer Home Screen Widget strictly supporting 2x2, 3x2, and 4x2 layouts.
 * Completely isolated from Window 0 Pomodoro logic.
 */
class TimerWidgetProvider : AppWidgetProvider() {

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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in HANDLED_ACTIONS) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch {
            try {
                when (action) {
                    WidgetContract.ACTION_TIMER_TOGGLE -> {
                        IndependentTimerStore.toggleStartPause(appContext)
                        WidgetUpdateManager.updateAllTimerWidgets(appContext)
                    }
                    WidgetContract.ACTION_TIMER_RESET -> {
                        IndependentTimerStore.reset(appContext)
                        WidgetUpdateManager.updateAllTimerWidgets(appContext)
                    }
                    WidgetContract.ACTION_TIMER_ADJUST -> {
                        val delta = intent.getIntExtra(WidgetContract.EXTRA_TIMER_DELTA_MINUTES, 5)
                        IndependentTimerStore.adjustMinutes(appContext, delta)
                        WidgetUpdateManager.updateAllTimerWidgets(appContext)
                    }
                    WidgetContract.ACTION_TIMER_SET_PRESET -> {
                        val preset = intent.getIntExtra(WidgetContract.EXTRA_TIMER_PRESET_MINUTES, 25)
                        IndependentTimerStore.setPresetMinutes(appContext, preset)
                        WidgetUpdateManager.updateAllTimerWidgets(appContext)
                    }
                    WidgetContract.ACTION_TIMER_COMPLETE -> {
                        IndependentTimerStore.markCompletedAndNotify(appContext)
                        WidgetUpdateManager.updateAllTimerWidgets(appContext)
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "onReceive failed for action=$action", t)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    companion object {
        private const val TAG = "TimerWidgetProvider"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val HANDLED_ACTIONS = setOf(
            WidgetContract.ACTION_TIMER_TOGGLE,
            WidgetContract.ACTION_TIMER_RESET,
            WidgetContract.ACTION_TIMER_ADJUST,
            WidgetContract.ACTION_TIMER_SET_PRESET,
            WidgetContract.ACTION_TIMER_COMPLETE
        )

        private fun requestCode(appWidgetId: Int, actionIndex: Int): Int {
            return 40000 + (appWidgetId and 0x0FFF) * 16 + (actionIndex and 0xF)
        }

        private fun pushFallbackViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            for (appWidgetId in appWidgetIds) {
                try {
                    val fallback = RemoteViews(context.packageName, R.layout.widget_timer_3x2).apply {
                        setTextViewText(R.id.widget_timer_label, "TIMER • READY")
                        setTextColor(R.id.widget_timer_label, Color.parseColor("#8A8A92"))
                        setViewVisibility(R.id.widget_timer_chronometer, View.GONE)
                        setViewVisibility(R.id.widget_timer_display_paused, View.VISIBLE)
                        setTextViewText(R.id.widget_timer_display_paused, "25:00")
                        setTextColor(R.id.widget_timer_display_paused, Color.WHITE)
                        val openAppIntent = PendingIntent.getActivity(
                            context,
                            requestCode(appWidgetId, 0),
                            Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        setOnClickPendingIntent(R.id.widget_timer_root, openAppIntent)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, fallback)
                } catch (t: Throwable) {
                    Log.e(TAG, "pushFallbackViews failed for id=$appWidgetId", t)
                }
            }
        }

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            overrideOptionsById: Map<Int, Bundle> = emptyMap()
        ) {
            val state = IndependentTimerStore.readState(context)
            val ringBitmap2x2 = WidgetBitmapRenderer.renderTimerRing(
                context = context,
                remainingProgress = state.remainingFraction,
                isComplete = state.isComplete,
                sizeDp = 82f
            )

            for (appWidgetId in appWidgetIds) {
                val bounds = WidgetSizeHelper.measure(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetId = appWidgetId,
                    fallbackWidthDp = 140f,
                    fallbackHeightDp = 140f,
                    overrideOptions = overrideOptionsById[appWidgetId]
                )

                val responsiveViews = WidgetSizeHelper.buildResponsiveRemoteViews(
                    currentBucket = bounds.bucket,
                    build2x2 = {
                        buildViewsForBucket(
                            context = context,
                            appWidgetId = appWidgetId,
                            state = state,
                            bucket = WidgetSizeBucket.SIZE_2X2,
                            ringBitmap = ringBitmap2x2
                        )
                    },
                    build3x2 = {
                        buildViewsForBucket(
                            context = context,
                            appWidgetId = appWidgetId,
                            state = state,
                            bucket = WidgetSizeBucket.SIZE_3X2,
                            ringBitmap = null
                        )
                    },
                    build4x2 = {
                        buildViewsForBucket(
                            context = context,
                            appWidgetId = appWidgetId,
                            state = state,
                            bucket = WidgetSizeBucket.SIZE_4X2,
                            ringBitmap = null
                        )
                    }
                )

                try {
                    appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
                } catch (t: Throwable) {
                    Log.e(TAG, "updateAppWidget failed for id=$appWidgetId", t)
                    pushFallbackViews(context, appWidgetManager, intArrayOf(appWidgetId))
                }
            }
        }

        private fun buildViewsForBucket(
            context: Context,
            appWidgetId: Int,
            state: IndependentTimerStore.Snapshot,
            bucket: WidgetSizeBucket,
            ringBitmap: Bitmap?
        ): RemoteViews {
            val layoutRes = when (bucket) {
                WidgetSizeBucket.SIZE_2X2 -> R.layout.widget_timer_2x2
                WidgetSizeBucket.SIZE_3X2 -> R.layout.widget_timer_3x2
                WidgetSizeBucket.SIZE_4X2 -> R.layout.widget_timer_4x2
            }
            val views = RemoteViews(context.packageName, layoutRes)

            val is2x2 = bucket == WidgetSizeBucket.SIZE_2X2
            val statusLabel = when {
                state.isComplete -> if (is2x2) "DONE" else "TIMER • DONE"
                state.isRunning -> if (is2x2) "FOCUS" else "TIMER • RUNNING"
                state.remainingMs < state.totalMs -> if (is2x2) "PAUSED" else "TIMER • PAUSED"
                else -> if (is2x2) "READY" else "TIMER • READY"
            }
            views.setTextViewText(R.id.widget_timer_label, statusLabel)
            views.setTextColor(
                R.id.widget_timer_label,
                when {
                    state.isComplete -> Color.parseColor("#34C759")
                    state.isRunning -> Color.WHITE
                    else -> Color.parseColor("#8A8A92")
                }
            )

            // Running -> live Chronometer VISIBLE, static TextView GONE
            // Ready/Paused/Complete -> static TextView VISIBLE, Chronometer GONE
            if (state.isRunning) {
                val safeBase = if (state.endElapsedRealtimeMs > 0L) {
                    state.endElapsedRealtimeMs
                } else {
                    SystemClock.elapsedRealtime() + state.remainingMs.coerceAtLeast(0L)
                }
                views.setViewVisibility(R.id.widget_timer_display_paused, View.GONE)
                views.setViewVisibility(R.id.widget_timer_chronometer, View.VISIBLE)
                views.setChronometerCountDown(R.id.widget_timer_chronometer, true)
                views.setChronometer(R.id.widget_timer_chronometer, safeBase, null, true)
                views.setImageViewResource(R.id.widget_timer_btn_toggle_icon, R.drawable.ic_widget_pause)
            } else {
                val formatted = IndependentTimerStore.formatDuration(
                    if (state.isComplete) 0L else state.remainingMs.coerceAtLeast(0L)
                )
                views.setViewVisibility(R.id.widget_timer_chronometer, View.GONE)
                views.setChronometer(
                    R.id.widget_timer_chronometer,
                    SystemClock.elapsedRealtime() + state.remainingMs.coerceAtLeast(0L),
                    null,
                    false
                )
                views.setViewVisibility(R.id.widget_timer_display_paused, View.VISIBLE)
                views.setTextViewText(R.id.widget_timer_display_paused, formatted)
                views.setTextColor(
                    R.id.widget_timer_display_paused,
                    if (state.isComplete) Color.parseColor("#34C759") else Color.WHITE
                )
                views.setImageViewResource(R.id.widget_timer_btn_toggle_icon, R.drawable.ic_widget_play)
            }

            if (is2x2 && ringBitmap != null) {
                views.setImageViewBitmap(R.id.widget_timer_ring, ringBitmap)
            }

            if (!is2x2) {
                val barColor = when {
                    state.isComplete -> Color.parseColor("#34C759")
                    state.isRunning -> Color.WHITE
                    else -> Color.argb(217, 255, 255, 255)
                }
                val barWidthDp = if (bucket == WidgetSizeBucket.SIZE_4X2) 256f else 184f
                views.setImageViewBitmap(
                    R.id.widget_timer_progress_bar,
                    WidgetBitmapRenderer.renderHorizontalProgressBar(
                        context = context,
                        progress = state.remainingFraction,
                        fillColorInt = barColor,
                        widthDp = barWidthDp,
                        heightDp = 3.5f
                    )
                )

                views.setOnClickPendingIntent(
                    R.id.widget_timer_btn_minus5,
                    adjustBroadcast(context, requestCode(appWidgetId, 4), -5)
                )
            }

            // Preset pills exist strictly on 4x2 (omitted on 3x2 to prevent overlap/crowding)
            if (bucket == WidgetSizeBucket.SIZE_4X2) {
                val selectedMins = (state.totalMs / 60_000L).toInt()
                bindPresetChip(context, views, appWidgetId, 5, R.id.widget_timer_preset_15, 15, selectedMins == 15)
                bindPresetChip(context, views, appWidgetId, 6, R.id.widget_timer_preset_25, 25, selectedMins == 25)
                bindPresetChip(context, views, appWidgetId, 7, R.id.widget_timer_preset_45, 45, selectedMins == 45)
                bindPresetChip(context, views, appWidgetId, 8, R.id.widget_timer_preset_60, 60, selectedMins == 60)
            }

            views.setOnClickPendingIntent(
                R.id.widget_timer_btn_toggle,
                simpleBroadcast(context, requestCode(appWidgetId, 1), WidgetContract.ACTION_TIMER_TOGGLE)
            )
            views.setOnClickPendingIntent(
                R.id.widget_timer_btn_reset,
                simpleBroadcast(context, requestCode(appWidgetId, 2), WidgetContract.ACTION_TIMER_RESET)
            )
            views.setOnClickPendingIntent(
                R.id.widget_timer_btn_plus5,
                adjustBroadcast(context, requestCode(appWidgetId, 3), 5)
            )

            // Tap Time digits -> Opens QuickTimerEditActivity overlay
            val quickEditIntent = PendingIntent.getActivity(
                context,
                requestCode(appWidgetId, 9),
                Intent(context, QuickTimerEditActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_timer_time_tap, quickEditIntent)
            views.setOnClickPendingIntent(R.id.widget_timer_display_paused, quickEditIntent)
            views.setOnClickPendingIntent(R.id.widget_timer_chronometer, quickEditIntent)

            // Tap root background -> Opens app cleanly without touching Window 0 timer
            val openAppIntent = PendingIntent.getActivity(
                context,
                requestCode(appWidgetId, 0),
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_timer_root, openAppIntent)

            return views
        }

        private fun bindPresetChip(
            context: Context,
            views: RemoteViews,
            appWidgetId: Int,
            actionIndex: Int,
            viewId: Int,
            minutes: Int,
            isSelected: Boolean
        ) {
            views.setInt(
                viewId,
                "setBackgroundResource",
                if (isSelected) R.drawable.bg_widget_preset_active else R.drawable.bg_widget_preset_inactive
            )
            views.setTextColor(
                viewId,
                if (isSelected) Color.WHITE else Color.parseColor("#8A8A92")
            )
            val intent = Intent(context, TimerWidgetProvider::class.java).apply {
                action = WidgetContract.ACTION_TIMER_SET_PRESET
                putExtra(WidgetContract.EXTRA_TIMER_PRESET_MINUTES, minutes)
            }
            views.setOnClickPendingIntent(
                viewId,
                PendingIntent.getBroadcast(
                    context,
                    requestCode(appWidgetId, actionIndex),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }

        private fun simpleBroadcast(context: Context, requestCode: Int, action: String): PendingIntent {
            val intent = Intent(context, TimerWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun adjustBroadcast(context: Context, requestCode: Int, deltaMinutes: Int): PendingIntent {
            val intent = Intent(context, TimerWidgetProvider::class.java).apply {
                action = WidgetContract.ACTION_TIMER_ADJUST
                putExtra(WidgetContract.EXTRA_TIMER_DELTA_MINUTES, deltaMinutes)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
