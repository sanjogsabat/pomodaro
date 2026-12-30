package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Central synchronization helper for all Home Screen Widgets.
 * Call after any Goal/GoalLog, Block, AppLimit, or midnight state change.
 */
object WidgetUpdateManager {
    private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val MIDNIGHT_REQUEST_CODE = 92001

    @Volatile
    private var lastServiceRefreshMillis: Long = 0L

    fun updateAllGoalWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, GoalHeatmapWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        updateScope.launch {
            GoalHeatmapWidgetProvider.updateWidgets(appContext, manager, ids)
        }
    }

    fun updateGoalWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        updateScope.launch {
            GoalHeatmapWidgetProvider.updateWidgets(appContext, manager, intArrayOf(appWidgetId))
        }
    }

    fun updateAllBlockWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, BlockWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        updateScope.launch {
            BlockWidgetProvider.updateWidgets(appContext, manager, ids)
        }
    }

    fun updateBlockWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        updateScope.launch {
            BlockWidgetProvider.updateWidgets(appContext, manager, intArrayOf(appWidgetId))
        }
    }

    fun updateAllLimitWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, LimitWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        updateScope.launch {
            LimitWidgetProvider.updateWidgets(appContext, manager, ids)
        }
    }

    fun updateLimitWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        updateScope.launch {
            LimitWidgetProvider.updateWidgets(appContext, manager, intArrayOf(appWidgetId))
        }
    }

    fun updateAllTimerWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, TimerWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        TimerWidgetProvider.updateWidgets(appContext, manager, ids)
    }

    fun updateAllWidgets(context: Context) {
        updateAllGoalWidgets(context)
        updateAllBlockWidgets(context)
        updateAllLimitWidgets(context)
        updateAllTimerWidgets(context)
    }

    /**
     * Throttled widget sync for the 1-second foreground usage/quota service loop.
     */
    fun notifyUsageServiceTick(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastServiceRefreshMillis < 30_000L) return
        lastServiceRefreshMillis = now
        updateAllBlockWidgets(context)
        updateAllLimitWidgets(context)
    }

    /**
     * Schedules a daily local midnight alarm to refresh streaks, heatmaps, and daily quotas.
     */
    fun scheduleMidnightRefresh(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val nextMidnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val intent = Intent(appContext, WidgetMidnightRefreshReceiver::class.java).apply {
            action = WidgetContract.ACTION_MIDNIGHT_REFRESH
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextMidnight,
                    pendingIntent
                )
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, nextMidnight, pendingIntent)
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }
}
