package com.example.receiver

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.GoalEntity
import java.util.Calendar

object GoalReminderScheduler {
    const val CHANNEL_ID = "goal_daily_reminders"
    const val EXTRA_GOAL_ID = "extra_goal_id"
    const val EXTRA_GOAL_NAME = "extra_goal_name"
    const val EXTRA_REMINDER_HOUR = "extra_reminder_hour"
    const val EXTRA_REMINDER_MINUTE = "extra_reminder_minute"

    private const val TAG = "GoalReminderScheduler"
    private const val REQUEST_CODE_OFFSET = 41000

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Goal Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Daily check-in reminders for your goals"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleReminder(context: Context, goal: GoalEntity) {
        if (!goal.reminderEnabled || goal.id <= 0L) {
            cancelReminder(context, goal.id)
            return
        }
        scheduleReminder(
            context = context,
            goalId = goal.id,
            goalName = goal.name,
            hour = goal.reminderHour,
            minute = goal.reminderMinute
        )
    }

    fun scheduleReminder(
        context: Context,
        goalId: Long,
        goalName: String,
        hour: Int,
        minute: Int
    ) {
        if (goalId <= 0L) return
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = nextTriggerTimeMillis(hour, minute)

        val intent = Intent(appContext, GoalReminderReceiver::class.java).apply {
            putExtra(EXTRA_GOAL_ID, goalId)
            putExtra(EXTRA_GOAL_NAME, goalName)
            putExtra(EXTRA_REMINDER_HOUR, hour.coerceIn(0, 23))
            putExtra(EXTRA_REMINDER_MINUTE, minute.coerceIn(0, 59))
        }

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCodeForGoal(goalId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to schedule reminder alarm for goal $goalId", e)
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected error scheduling reminder for goal $goalId", e)
        }
    }

    fun cancelReminder(context: Context, goalId: Long) {
        if (goalId <= 0L) return
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, GoalReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCodeForGoal(goalId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun nextTriggerTimeMillis(hour: Int, minute: Int): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 1_000L) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    private fun requestCodeForGoal(goalId: Long): Int {
        return REQUEST_CODE_OFFSET + (goalId and 0x7FFF).toInt()
    }
}
