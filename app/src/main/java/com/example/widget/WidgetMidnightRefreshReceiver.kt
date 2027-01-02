package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Refreshes Goal heatmaps/streaks, Blocks, and Limits daily at midnight or on date/time change.
 */
class WidgetMidnightRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action != WidgetContract.ACTION_MIDNIGHT_REFRESH &&
            action != Intent.ACTION_DATE_CHANGED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_BOOT_COMPLETED
        ) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                BlockRepository.getInstance(appContext).checkTimeBasedResets()
                PomodoroRepository.getInstance(appContext).clearExpiredAppLimitLocks()
                try {
                    com.example.insights.PersonalInsightsRecorder.getInstance(appContext).runDailyMaintenance()
                } catch (_: Exception) {}
                WidgetUpdateManager.updateAllGoalWidgets(appContext)
                WidgetUpdateManager.updateAllBlockWidgets(appContext)
                WidgetUpdateManager.updateAllLimitWidgets(appContext)
                WidgetUpdateManager.scheduleMidnightRefresh(appContext)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
