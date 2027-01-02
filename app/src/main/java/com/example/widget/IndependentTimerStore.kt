package com.example.widget

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Self-contained state engine for the Independent Scalable Timer Widget (2x2 & 4x2).
 * Completely isolated from Window 0 Pomodoro timer logic.
 */
object IndependentTimerStore {
    private const val PREFS_NAME = "independent_timer_prefs"
    private const val KEY_TOTAL_MS = "total_ms"
    private const val KEY_REMAINING_MS = "remaining_ms"
    private const val KEY_END_ELAPSED_MS = "end_elapsed_ms"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_IS_COMPLETE = "is_complete"

    private const val DEFAULT_DURATION_MS = 25L * 60L * 1000L
    private const val MIN_DURATION_MS = 1L * 60L * 1000L
    private const val MAX_DURATION_MS = 60L * 60L * 1000L
    private const val ALARM_REQUEST_CODE = 94001
    private const val VISUAL_TICK_REQUEST_CODE = 94003
    private const val VISUAL_TICK_INTERVAL_MS = 60_000L
    private const val CHANNEL_ID = "independent_widget_timer_channel"
    private const val NOTIF_ID = 94002

    data class Snapshot(
        val totalMs: Long,
        val remainingMs: Long,
        val endElapsedRealtimeMs: Long,
        val isRunning: Boolean,
        val isComplete: Boolean
    ) {
        val elapsedFraction: Float
            get() {
                if (isComplete) return 1f
                if (totalMs <= 0L) return 0f
                return ((totalMs - remainingMs).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            }

        val remainingFraction: Float
            get() {
                if (isComplete) return 1f
                if (totalMs <= 0L) return 1f
                return (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readState(context: Context): Snapshot {
        val p = prefs(context)
        val total = p.getLong(KEY_TOTAL_MS, DEFAULT_DURATION_MS).coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
        val savedRunning = p.getBoolean(KEY_IS_RUNNING, false)
        val endElapsed = p.getLong(KEY_END_ELAPSED_MS, 0L)
        val savedRemaining = p.getLong(KEY_REMAINING_MS, total).coerceIn(0L, total)
        val savedComplete = p.getBoolean(KEY_IS_COMPLETE, false)

        return if (savedRunning) {
            val left = (endElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            if (left <= 0L) {
                cancelVisualTickAlarm(context)
                p.edit()
                    .putBoolean(KEY_IS_RUNNING, false)
                    .putBoolean(KEY_IS_COMPLETE, true)
                    .putLong(KEY_REMAINING_MS, 0L)
                    .putLong(KEY_END_ELAPSED_MS, 0L)
                    .apply()
                Snapshot(total, 0L, 0L, isRunning = false, isComplete = true)
            } else {
                Snapshot(total, left, endElapsed, isRunning = true, isComplete = false)
            }
        } else {
            Snapshot(total, savedRemaining, 0L, isRunning = false, isComplete = savedComplete)
        }
    }

    fun toggleStartPause(context: Context): Snapshot {
        val current = readState(context)
        val p = prefs(context)
        return if (current.isRunning) {
            cancelCompletionAlarm(context)
            cancelVisualTickAlarm(context)
            p.edit()
                .putBoolean(KEY_IS_RUNNING, false)
                .putLong(KEY_REMAINING_MS, current.remainingMs)
                .putLong(KEY_END_ELAPSED_MS, 0L)
                .apply()
            Snapshot(current.totalMs, current.remainingMs, 0L, isRunning = false, isComplete = false)
        } else {
            val startRemaining = if (current.isComplete || current.remainingMs <= 0L) {
                current.totalMs
            } else {
                current.remainingMs
            }
            val endElapsed = SystemClock.elapsedRealtime() + startRemaining
            p.edit()
                .putBoolean(KEY_IS_RUNNING, true)
                .putBoolean(KEY_IS_COMPLETE, false)
                .putLong(KEY_REMAINING_MS, startRemaining)
                .putLong(KEY_END_ELAPSED_MS, endElapsed)
                .apply()
            scheduleCompletionAlarm(context, endElapsed)
            scheduleVisualTickAlarm(context, startRemaining)
            Snapshot(current.totalMs, startRemaining, endElapsed, isRunning = true, isComplete = false)
        }
    }

    fun reset(context: Context): Snapshot {
        cancelCompletionAlarm(context)
        cancelVisualTickAlarm(context)
        val current = readState(context)
        prefs(context).edit()
            .putBoolean(KEY_IS_RUNNING, false)
            .putBoolean(KEY_IS_COMPLETE, false)
            .putLong(KEY_REMAINING_MS, current.totalMs)
            .putLong(KEY_END_ELAPSED_MS, 0L)
            .apply()
        return Snapshot(current.totalMs, current.totalMs, 0L, isRunning = false, isComplete = false)
    }

    fun adjustMinutes(context: Context, deltaMinutes: Int): Snapshot {
        val current = readState(context)
        val deltaMs = deltaMinutes * 60L * 1000L
        val p = prefs(context)
        return if (current.isRunning) {
            val newRemaining = (current.remainingMs + deltaMs).coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
            val newTotal = maxOf(current.totalMs, newRemaining).coerceAtMost(MAX_DURATION_MS)
            val newEnd = SystemClock.elapsedRealtime() + newRemaining
            p.edit()
                .putLong(KEY_TOTAL_MS, newTotal)
                .putLong(KEY_REMAINING_MS, newRemaining)
                .putLong(KEY_END_ELAPSED_MS, newEnd)
                .putBoolean(KEY_IS_COMPLETE, false)
                .apply()
            scheduleCompletionAlarm(context, newEnd)
            scheduleVisualTickAlarm(context, newRemaining)
            Snapshot(newTotal, newRemaining, newEnd, isRunning = true, isComplete = false)
        } else {
            val base = if (current.isComplete) current.totalMs else current.remainingMs
            val newMs = (base + deltaMs).coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
            p.edit()
                .putLong(KEY_TOTAL_MS, newMs)
                .putLong(KEY_REMAINING_MS, newMs)
                .putBoolean(KEY_IS_COMPLETE, false)
                .putBoolean(KEY_IS_RUNNING, false)
                .putLong(KEY_END_ELAPSED_MS, 0L)
                .apply()
            Snapshot(newMs, newMs, 0L, isRunning = false, isComplete = false)
        }
    }

    fun setPresetMinutes(context: Context, minutes: Int): Snapshot {
        return setDurationMinutes(context, minutes)
    }

    fun setDurationMinutes(context: Context, minutes: Int): Snapshot {
        cancelCompletionAlarm(context)
        cancelVisualTickAlarm(context)
        val newMs = (minutes * 60L * 1000L).coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
        prefs(context).edit()
            .putLong(KEY_TOTAL_MS, newMs)
            .putLong(KEY_REMAINING_MS, newMs)
            .putBoolean(KEY_IS_RUNNING, false)
            .putBoolean(KEY_IS_COMPLETE, false)
            .putLong(KEY_END_ELAPSED_MS, 0L)
            .apply()
        return Snapshot(newMs, newMs, 0L, isRunning = false, isComplete = false)
    }

    fun markCompletedAndNotify(context: Context) {
        cancelVisualTickAlarm(context)
        val current = readState(context)
        prefs(context).edit()
            .putBoolean(KEY_IS_RUNNING, false)
            .putBoolean(KEY_IS_COMPLETE, true)
            .putLong(KEY_REMAINING_MS, 0L)
            .putLong(KEY_END_ELAPSED_MS, 0L)
            .apply()
        showCompletionNotification(context, (current.totalMs / 60_000L).toInt())
    }

    fun scheduleVisualTickAlarm(context: Context, remainingMs: Long) {
        if (remainingMs <= VISUAL_TICK_INTERVAL_MS) {
            cancelVisualTickAlarm(context)
            return
        }
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, TimerWidgetProvider::class.java).apply {
            action = TimerWidgetProvider.ACTION_TIMER_VISUAL_TICK
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            VISUAL_TICK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = SystemClock.elapsedRealtime() + VISUAL_TICK_INTERVAL_MS
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            } else {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        } catch (_: Exception) {
        }
    }

    fun cancelVisualTickAlarm(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, TimerWidgetProvider::class.java).apply {
            action = TimerWidgetProvider.ACTION_TIMER_VISUAL_TICK
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            VISUAL_TICK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleCompletionAlarm(context: Context, triggerElapsedRealtimeMs: Long) {
        val alarmManager = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context.applicationContext, TimerWidgetProvider::class.java).apply {
            action = WidgetContract.ACTION_TIMER_COMPLETE
        }
        val pi = PendingIntent.getBroadcast(
            context.applicationContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerElapsedRealtimeMs,
                    pi
                )
            } else {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerElapsedRealtimeMs, pi)
            }
        } catch (_: Exception) {
        }
    }

    private fun cancelCompletionAlarm(context: Context) {
        val alarmManager = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context.applicationContext, TimerWidgetProvider::class.java).apply {
            action = WidgetContract.ACTION_TIMER_COMPLETE
        }
        val pi = PendingIntent.getBroadcast(
            context.applicationContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun showCompletionNotification(context: Context, durationMinutes: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val soundUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val audioAttributes = android.media.AudioAttributes.Builder()
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Widget Timer Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when the home screen widget timer finishes"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 220, 120, 220)
                    setSound(soundUri, audioAttributes)
                }
                manager.createNotificationChannel(channel)
            }
        }
        val openAppIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Timer complete")
            .setContentText("$durationMinutes min home screen timer finished.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 220, 120, 220))
            .setContentIntent(openAppIntent)
            .build()
        try {
            manager.notify(NOTIF_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    fun formatDuration(ms: Long): String {
        val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }
}
