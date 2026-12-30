package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.PomodoroPhase
import com.example.repository.PomodoroRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class TimerNotificationService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private var observeJob: Job? = null
    private lateinit var repository: PomodoroRepository

    override fun onCreate() {
        super.onCreate()
        repository = PomodoroRepository.getInstance(this)
        createNotificationChannel()
        startObservingTimer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> {
                repository.togglePlayPause()
            }
            ACTION_STOP -> {
                repository.end()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                // Keep running
            }
        }
        return START_STICKY
    }

    private fun startObservingTimer() {
        observeJob?.cancel()
        observeJob = serviceScope.launch {
            repository.timerState.collectLatest { state ->
                val settings = repository.settings.value
                if (!settings.notificationEnabled) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collectLatest
                }

                // If not running and not started, remove notification
                if (!state.isRunning && !state.hasStarted) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collectLatest
                }

                // If phase reaches 0, trigger completion notification alert
                if (state.remainingSeconds == 0 && state.hasStarted) {
                    postCompletionNotification(state.phase)
                }

                val notification = buildTimerNotification(state.phase, state.remainingSeconds, state.isRunning)
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun postCompletionNotification(phase: PomodoroPhase) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val title = when (phase) {
            PomodoroPhase.FOCUS -> "Focus Session Complete"
            PomodoroPhase.SHORT_BREAK -> "Short Break Complete"
            PomodoroPhase.LONG_BREAK -> "Long Break Complete"
        }
        val text = when (phase) {
            PomodoroPhase.FOCUS -> "Great work! Time for a well-deserved break."
            else -> "Break ended. Ready for the next focus round?"
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            99,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alertNotif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.pomodoro_icon_1793586130074)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 800, 200, 800, 200, 800))
            .build()

        manager.notify(COMPLETION_NOTIFICATION_ID, alertNotif)
    }

    private fun buildTimerNotification(
        phase: PomodoroPhase,
        remainingSeconds: Int,
        isRunning: Boolean
    ): Notification {
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        val timeString = String.format("%02d:%02d", minutes, seconds)

        val phaseLabel = when (phase) {
            PomodoroPhase.FOCUS -> "Focus Mode"
            PomodoroPhase.SHORT_BREAK -> "Short Break"
            PomodoroPhase.LONG_BREAK -> "Long Break"
        }
        val statusString = if (isRunning) "$phaseLabel • Running" else "$phaseLabel • Paused"

        // Open app intent
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Play/Pause intent
        val playPauseIntent = Intent(this, TimerNotificationService::class.java).apply {
            action = ACTION_PLAY_PAUSE
        }
        val playPausePendingIntent = PendingIntent.getService(
            this,
            1,
            playPauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Stop intent
        val stopIntent = Intent(this, TimerNotificationService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseTitle = if (isRunning) "Pause" else "Resume"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.pomodoro_icon_1793586130074)
            .setContentTitle(timeString)
            .setContentText(statusString)
            .setSubText("Matte Pomodoro")
            .setOngoing(isRunning)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(android.R.drawable.ic_media_play, playPauseTitle, playPausePendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Matte Pomodoro Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live persistent countdown notifications for Pomodoro sessions"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        observeJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "matte_pomodoro_live_channel"
        const val NOTIFICATION_ID = 1001
        const val COMPLETION_NOTIFICATION_ID = 1002

        const val ACTION_START = "com.example.pomodoro.START"
        const val ACTION_PLAY_PAUSE = "com.example.pomodoro.PLAY_PAUSE"
        const val ACTION_STOP = "com.example.pomodoro.STOP"

        fun startService(context: Context) {
            val intent = Intent(context, TimerNotificationService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, TimerNotificationService::class.java)
            context.stopService(intent)
        }
    }
}
