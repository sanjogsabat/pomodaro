package com.example.receiver

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class GoalReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val goalId = intent.getLongExtra(GoalReminderScheduler.EXTRA_GOAL_ID, -1L)
        if (goalId <= 0L) return

        val goalName = intent.getStringExtra(GoalReminderScheduler.EXTRA_GOAL_NAME)
            ?.takeIf { it.isNotBlank() } ?: "Your goal"
        val hour = intent.getIntExtra(GoalReminderScheduler.EXTRA_REMINDER_HOUR, 9)
        val minute = intent.getIntExtra(GoalReminderScheduler.EXTRA_REMINDER_MINUTE, 0)

        GoalReminderScheduler.ensureNotificationChannel(context)

        val canPost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (canPost) {
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                (goalId and 0x7FFF).toInt() + 51000,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, GoalReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(goalName)
                .setContentText("Time to check in on your goal today.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            try {
                NotificationManagerCompat.from(context)
                    .notify((goalId and 0x7FFF).toInt() + 61000, notification)
            } catch (e: SecurityException) {
                Log.w("GoalReminderReceiver", "POST_NOTIFICATIONS denied for goal $goalId", e)
            }
        }

        // Schedule next day's reminder cleanly
        GoalReminderScheduler.scheduleReminder(context, goalId, goalName, hour, minute)
    }
}
