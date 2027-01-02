package com.example.service

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.Calendar
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.data.AppLimitEntity
import com.example.model.Block
import com.example.model.Goal
import com.example.receiver.PackageChangeReceiver
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository
import com.example.util.UninstalledAppCleaner
import com.example.util.getExactUsageMap
import com.example.util.hasUsageStatsPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Persistent foreground service responsible for:
 * 1. 1000ms tracking of foreground application usage and quota calculation after block creation.
 * 2. True system overlay enforcement using WindowManager TYPE_APPLICATION_OVERLAY strictly over restricted apps.
 * 3. Minimal pitch black screen featuring the quote and block name, dismissing immediately to home on back press or tap.
 */
class EnforcerForegroundService : Service() {

    private lateinit var blockRepository: BlockRepository
    private lateinit var pomodoroRepository: PomodoroRepository
    private var usageStatsManager: UsageStatsManager? = null

    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private var trackingJob: Job? = null
    private val appLimitsFlow = MutableStateFlow<List<AppLimitEntity>?>(null)

    private var lastKnownForegroundPackage: String? = null
    private var packageChangeReceiver: PackageChangeReceiver? = null
    private var stoppedDueToNoActiveRules = false

    private var sensorManager: SensorManager? = null
    private var stepCounterSensor: Sensor? = null
    private var isStepSensorRegistered = false

    private val stepSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER || event.values.isEmpty()) return
            val currentTotal = event.values[0]
            if (!currentTotal.isFinite() || currentTotal < 0f) return
            blockRepository.onStepSensorReading(currentTotal.toInt())
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun onCreate() {
        super.onCreate()
        blockRepository = BlockRepository.getInstance(this)
        pomodoroRepository = PomodoroRepository.getInstance(this)
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        stepCounterSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

        initNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        registerPackageChangeReceiver()
        registerStepSensor()
        observeAppLimits()
        startTrackingLoop()
    }

    private fun registerStepSensor() {
        if (isStepSensorRegistered) return
        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val sensor = stepCounterSensor ?: return
        if (hasPermission) {
            isStepSensorRegistered = sensorManager?.registerListener(
                stepSensorListener,
                sensor,
                SensorManager.SENSOR_DELAY_NORMAL
            ) ?: false
        }
    }

    private fun flushStepSensor() {
        registerStepSensor()
        if (isStepSensorRegistered) {
            try {
                sensorManager?.flush(stepSensorListener)
            } catch (_: Exception) {}
        }
    }

    private fun unregisterStepSensor() {
        if (isStepSensorRegistered) {
            try {
                sensorManager?.unregisterListener(stepSensorListener)
            } catch (_: Exception) {}
            isStepSensorRegistered = false
        }
    }

    private fun registerPackageChangeReceiver() {
        val receiver = PackageChangeReceiver { removedPkg ->
            if (lastKnownForegroundPackage == removedPkg) {
                lastKnownForegroundPackage = null
            }
        }
        ContextCompat.registerReceiver(
            this,
            receiver,
            PackageChangeReceiver.createIntentFilter(),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        packageChangeReceiver = receiver
    }

    private fun observeAppLimits() {
        serviceScope.launch {
            pomodoroRepository.allAppLimits.collectLatest { limits ->
                appLimitsFlow.value = limits
                BlockerRestrictionEvaluator.updateLimits(limits)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)
        if (intent?.action == ACTION_FLUSH_STEP_SENSOR) {
            flushStepSensor()
        } else {
            registerStepSensor()
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Restart the service if the user clears the app from RAM
        val restartServiceIntent = Intent(applicationContext, EnforcerForegroundService::class.java).apply {
            setPackage(packageName)
        }
        val restartServicePendingIntent = PendingIntent.getService(
            applicationContext, 1, restartServiceIntent, 
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmService = applicationContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmService.set(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + 1000,
            restartServicePendingIntent
        )
    }

    private fun initNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "App Enforcer Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors app restrictions and enforces goals"
                setShowBadge(false)
                setSound(null, null)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("App Enforcer Active")
            .setContentText("Monitoring restriction goals")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun startTrackingLoop() {
        trackingJob?.cancel()
        trackingJob = serviceScope.launch(Dispatchers.IO) {
            try {
                UninstalledAppCleaner.pruneUninstalledApps(this@EnforcerForegroundService)
            } catch (_: Exception) {}
            val initialLimits = appLimitsFlow.filterNotNull().first()
            BlockerRestrictionEvaluator.updateLimits(initialLimits)
            while (isActive) {
                try {
                    blockRepository.checkTimeBasedResets()
                    val blocks = blockRepository.blocks.value
                    val limits = appLimitsFlow.value ?: initialLimits
                    BlockerRestrictionEvaluator.updateLimits(limits)
                    val hasActiveStepBlocks = blocks.any {
                        it.isActive && it.goals.any { g -> g is Goal.Steps }
                    }
                    val hasActiveBlocks = blocks.any {
                        it.isActive && (
                            it.restrictedApps.isNotEmpty() ||
                                it.goals.any { g -> g is Goal.AppTime && g.appTimePackageName.isNotBlank() } ||
                                it.goals.any { g -> g is Goal.Steps }
                            )
                    }
                    val hasLimits = limits.any { it.isActive }

                    if (!hasActiveBlocks && !hasLimits) {
                        stoppedDueToNoActiveRules = true
                        withContext(Dispatchers.Main) {
                            BlockerOverlayController.hideOverlay(force = true)
                            stopSelf()
                        }
                        break
                    }

                    // Re-check ACTIVITY_RECOGNITION permission if granted after service started
                    if (hasActiveStepBlocks && !isStepSensorRegistered) {
                        withContext(Dispatchers.Main) {
                            registerStepSensor()
                        }
                    }

                    if (hasUsageStatsPermission(this@EnforcerForegroundService)) {
                        processCycle(blocks, limits)
                        com.example.widget.WidgetUpdateManager.notifyUsageServiceTick(this@EnforcerForegroundService)
                    }
                } catch (_: Exception) {
                    // Defensive against transient failures
                }
                delay(1000)
            }
        }
    }

    private suspend fun processCycle(blocks: List<Block>, limits: List<AppLimitEntity>) {
        val usm = usageStatsManager ?: return
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 10000, now)

        var lastResumedPkg: String? = null
        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                    lastResumedPkg = event.packageName
                    lastKnownForegroundPackage = event.packageName
                }
            }
        }

        val fgPkg = if (lastResumedPkg != null) {
            lastResumedPkg
        } else {
            try {
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 30000, now)
                val mostRecent = stats?.maxByOrNull { it.lastTimeUsed }
                if (mostRecent != null && (now - mostRecent.lastTimeUsed) < 10000) {
                    mostRecent.packageName
                } else {
                    lastKnownForegroundPackage
                }
            } catch (_: Exception) {
                lastKnownForegroundPackage
            }
        }
        lastKnownForegroundPackage = fgPkg

        // App Time Tracking for active blocks (runs BEFORE isIgnoredApp early return so switching
        // back to Minimal Pomodoro or Home immediately commits final minutes spent in the task app).
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        var cachedLiveStats: Map<String, Long>? = null

        for (block in blocks) {
            if (block.isActive) {
                val appTimeGoal = block.appTimeGoal ?: continue

                // First, check the strict freeze rule:
                if (appTimeGoal.currentMinutes >= appTimeGoal.targetMinutes) {
                    if (appTimeGoal.currentMinutes > appTimeGoal.targetMinutes) {
                        blockRepository.updateAppTimeGoalProgress(block.id, appTimeGoal.targetMinutes)
                    }
                    continue
                }

                val targetPkg = appTimeGoal.appTimePackageName
                if (targetPkg.isBlank()) continue
                val liveStats = cachedLiveStats ?: try {
                    getExactUsageMap(this@EnforcerForegroundService, startOfDay, now).also {
                        cachedLiveStats = it
                    }
                } catch (_: Exception) {
                    emptyMap()
                }

                val liveUsage = liveStats[targetPkg] ?: 0L

                // Subtract the baseline to get strictly post-creation usage (monotonic, never drops on glitch)
                val blockUsageMillis = (liveUsage - appTimeGoal.baselineAppTimeMillis).coerceAtLeast(0L)
                val calculatedMinutes = (blockUsageMillis / 60000L).toInt()
                val newMinutes = maxOf(appTimeGoal.currentMinutes, calculatedMinutes)
                    .coerceAtMost(appTimeGoal.targetMinutes)

                if (newMinutes != appTimeGoal.currentMinutes) {
                    blockRepository.updateAppTimeGoalProgress(block.id, newMinutes)
                }
            }
        }

        // Push fresh 1-second usage snapshot for mid-session limit checks across all window modes
        if (cachedLiveStats == null && limits.any { it.isActive }) {
            cachedLiveStats = try {
                getExactUsageMap(this@EnforcerForegroundService, startOfDay, now)
            } catch (_: Exception) {
                emptyMap()
            }
        }
        cachedLiveStats?.let { snapshot ->
            BlockerRestrictionEvaluator.updateUsageSnapshot(snapshot, now)
        }

        // Combine all visible multi-window packages from AccessibilityService with UsageStats foreground package
        val visiblePackages = LinkedHashSet<String>()
        AppBlockerAccessibilityService.instance?.getVisibleApplicationPackages()?.let {
            visiblePackages.addAll(it)
        }
        if (!fgPkg.isNullOrBlank()) {
            visiblePackages.add(fgPkg)
        }

        val match = BlockerRestrictionEvaluator.evaluateVisiblePackages(
            context = this@EnforcerForegroundService,
            visiblePackages = visiblePackages,
            now = now
        )

        withContext(Dispatchers.Main) {
            if (match != null) {
                BlockerOverlayController.enforceBlock(this@EnforcerForegroundService, match)
            } else if (!BlockerOverlayController.isWaitingForDismiss()) {
                BlockerOverlayController.hideOverlay()
            }
        }
    }

    override fun onDestroy() {
        unregisterStepSensor()
        packageChangeReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {}
        }
        packageChangeReceiver = null
        trackingJob?.cancel()
        serviceScope.cancel()
        if (stoppedDueToNoActiveRules) {
            BlockerOverlayController.hideOverlay(force = true)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "enforcer_foreground_channel"
        private const val NOTIFICATION_ID = 2002
        private const val ACTION_FLUSH_STEP_SENSOR = "com.example.action.FLUSH_STEP_SENSOR"

        fun start(context: Context) {
            val intent = Intent(context, EnforcerForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun flushStepSensor(context: Context) {
            val intent = Intent(context, EnforcerForegroundService::class.java).apply {
                action = ACTION_FLUSH_STEP_SENSOR
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, EnforcerForegroundService::class.java)
            context.stopService(intent)
        }
    }
}
