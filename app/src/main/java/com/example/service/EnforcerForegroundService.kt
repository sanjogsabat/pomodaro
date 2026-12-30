package com.example.service

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ActivityOptions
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
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AppLimitEntity
import com.example.model.Block
import com.example.model.Goal
import com.example.receiver.PackageChangeReceiver
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository
import com.example.ui.screens.AppBlockerActivity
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

    private lateinit var windowManager: WindowManager
    private lateinit var blockRepository: BlockRepository
    private lateinit var pomodoroRepository: PomodoroRepository
    private var usageStatsManager: UsageStatsManager? = null

    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private var trackingJob: Job? = null
    private val appLimitsFlow = MutableStateFlow<List<AppLimitEntity>?>(null)

    private var overlayRootView: EnforcerOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var isOverlayShowing = false

    private var lastKnownForegroundPackage: String? = null
    private var cachedLauncherPackage: String? = null
    private var lastBlockerLaunchTime: Long = 0L
    private var lastBlockerPackage: String? = null
    private var packageChangeReceiver: PackageChangeReceiver? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        blockRepository = BlockRepository.getInstance(this)
        pomodoroRepository = PomodoroRepository.getInstance(this)
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

        initNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        resolveLauncherPackage()
        initOverlayParams()
        registerPackageChangeReceiver()
        observeAppLimits()
        startTrackingLoop()
    }

    private fun registerPackageChangeReceiver() {
        val receiver = PackageChangeReceiver { removedPkg ->
            if (lastKnownForegroundPackage == removedPkg) {
                lastKnownForegroundPackage = null
            }
            if (lastBlockerPackage == removedPkg) {
                lastBlockerPackage = null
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
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)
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

    private fun resolveLauncherPackage() {
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfo = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            cachedLauncherPackage = resolveInfo?.activityInfo?.packageName
        } catch (_: Exception) {
            cachedLauncherPackage = null
        }
    }

    private fun initOverlayParams() {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        @Suppress("DEPRECATION")
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        com.example.util.DisplayRefreshRateManager.applyToLayoutParams(params, this)

        overlayParams = params
    }

    private fun startTrackingLoop() {
        trackingJob?.cancel()
        trackingJob = serviceScope.launch(Dispatchers.IO) {
            try {
                UninstalledAppCleaner.pruneUninstalledApps(this@EnforcerForegroundService)
            } catch (_: Exception) {}
            val initialLimits = appLimitsFlow.filterNotNull().first()
            while (isActive) {
                try {
                    val blocks = blockRepository.blocks.value
                    val limits = appLimitsFlow.value ?: initialLimits
                    val hasActiveBlocks = blocks.any {
                        it.isActive && (it.restrictedApps.isNotEmpty() || it.goals.any { g -> g is Goal.AppTime && g.appTimePackageName.isNotBlank() })
                    }
                    val hasLimits = limits.any { it.isActive }

                    if (!hasActiveBlocks && !hasLimits) {
                        withContext(Dispatchers.Main) {
                            hideOverlay()
                            stopSelf()
                        }
                        break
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

        // Check if user is in our app, home screen, or system ui
        val isIgnoredApp = fgPkg == null ||
                fgPkg == packageName ||
                fgPkg == "android" ||
                fgPkg == "com.android.systemui" ||
                fgPkg == cachedLauncherPackage

        if (isIgnoredApp) {
            withContext(Dispatchers.Main) {
                hideOverlay()
            }
            return
        }

        // App Time Tracking for active blocks (Baseline Subtraction)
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
                        appTimeGoal.currentMinutes = appTimeGoal.targetMinutes
                        blockRepository.updateAppTimeGoalProgress(block.id, appTimeGoal.targetMinutes)
                    }
                    continue
                }

                val targetPkg = appTimeGoal.appTimePackageName
                val liveStats = cachedLiveStats ?: try {
                    getExactUsageMap(this@EnforcerForegroundService, startOfDay, System.currentTimeMillis()).also {
                        cachedLiveStats = it
                    }
                } catch (_: Exception) {
                    emptyMap()
                }

                val liveUsage = liveStats[targetPkg] ?: 0L

                // Subtract the baseline to get strictly post-creation usage
                val blockUsageMillis = (liveUsage - appTimeGoal.baselineAppTimeMillis).coerceAtLeast(0L)
                val newMinutes = (blockUsageMillis / 60000L).toInt().coerceAtMost(appTimeGoal.targetMinutes)

                if (newMinutes != appTimeGoal.currentMinutes) {
                    appTimeGoal.currentMinutes = newMinutes
                    blockRepository.updateAppTimeGoalProgress(block.id, newMinutes)
                }
            }
        }

        // 0. Check 5-minute temporary bypass for the current foreground package
        if (fgPkg != null && blockRepository.hasActiveTemporaryBypass(fgPkg, now)) {
            withContext(Dispatchers.Main) {
                hideOverlay()
            }
            return
        }

        // 1. Check daily App Limits first for the newly opened / active foreground app
        val matchingLimit = limits.firstOrNull { it.packageName == fgPkg && it.isActive }
        if (matchingLimit != null) {
            val liveStats = cachedLiveStats ?: try {
                getExactUsageMap(this@EnforcerForegroundService, startOfDay, now).also {
                    cachedLiveStats = it
                }
            } catch (_: Exception) {
                emptyMap()
            }
            val todayUsage = liveStats[matchingLimit.packageName] ?: 0L
            if (todayUsage >= matchingLimit.limitDurationMillis) {
                withContext(Dispatchers.Main) {
                    triggerLimitBlocker(matchingLimit)
                }
                return
            }
        }

        // 2. If foreground app is the Task App, DO NOT BLOCK IT. Just let it track usage.
        val isTaskApp = blocks.any { block ->
            block.isActive && block.goals.any { goal ->
                goal is Goal.AppTime && goal.appTimePackageName == fgPkg
            }
        }
        if (isTaskApp) {
            // DO NOT trigger overlay. Allow user to use this app freely to complete the goal.
            withContext(Dispatchers.Main) {
                hideOverlay()
            }
            return
        }

        // 3. Only trigger the black overlay if the app is explicitly inside restrictedApps
        val matchingBlock = blocks.firstOrNull { block ->
            if (!block.isActive) return@firstOrNull false

            val isRestrictedApp = block.restrictedApps.contains(fgPkg)
            val isComplete = isBlockComplete(block)
            val isBypassed = isBypassed(block.id, now)

            isRestrictedApp && !isComplete && !isBypassed
        }

        withContext(Dispatchers.Main) {
            if (matchingBlock != null && fgPkg != null) {
                triggerFocusBlockBlocker(fgPkg, matchingBlock)
            } else {
                hideOverlay()
            }
        }
    }

    private fun isBlockComplete(block: Block): Boolean {
        if (block.goals.isEmpty()) return false
        return block.goals.all { goal ->
            when (goal) {
                is Goal.Steps -> goal.currentSteps >= goal.targetSteps
                is Goal.Focus -> goal.currentMinutes >= goal.targetMinutes
                is Goal.AppTime -> goal.currentMinutes >= goal.targetMinutes
            }
        }
    }

    private fun isBypassed(blockId: String, now: Long = System.currentTimeMillis()): Boolean {
        return now <= blockRepository.getBypassTimestamp(blockId)
    }

    private fun triggerLimitBlocker(limit: AppLimitEntity) {
        launchBlockerWithMaxKill(
            restrictedPackageName = limit.packageName,
            appName = limit.appName,
            quoteText = AppBlockerActivity.DEFAULT_LIMIT_QUOTE,
            subtitleText = "${limit.appName} • Daily limit reached",
            fallbackBlockName = limit.appName,
            fallbackQuoteText = AppBlockerActivity.DEFAULT_LIMIT_QUOTE
        )
    }

    private fun triggerFocusBlockBlocker(restrictedPackageName: String, block: Block) {
        launchBlockerWithMaxKill(
            restrictedPackageName = restrictedPackageName,
            appName = block.name,
            quoteText = DEFAULT_QUOTE_TEXT,
            subtitleText = block.name,
            fallbackBlockName = block.name,
            fallbackQuoteText = DEFAULT_QUOTE_TEXT
        )
    }

    private fun launchBlockerWithMaxKill(
        restrictedPackageName: String,
        appName: String,
        quoteText: String,
        subtitleText: String,
        fallbackBlockName: String,
        fallbackQuoteText: String
    ) {
        val now = System.currentTimeMillis()
        if (now - lastBlockerLaunchTime < 1500L && lastBlockerPackage == restrictedPackageName) {
            return
        }
        hideOverlay()

        // Step 1: Fire Home screen intent to push the restricted app to the background
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(homeIntent)
        } catch (_: Exception) {}

        // Step 2: Kill its background processes to clear it from active RAM
        try {
            val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            activityManager.killBackgroundProcesses(restrictedPackageName)
        } catch (_: Exception) {}

        // Step 3: Launch Blocker Activity with slide-up animation
        val blockerIntent = Intent(this, AppBlockerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra(AppBlockerActivity.EXTRA_APP_NAME, appName)
            putExtra(AppBlockerActivity.EXTRA_PACKAGE_NAME, restrictedPackageName)
            putExtra(AppBlockerActivity.EXTRA_QUOTE_TEXT, quoteText)
            putExtra(AppBlockerActivity.EXTRA_SUBTITLE_TEXT, subtitleText)
        }
        val options = ActivityOptions.makeCustomAnimation(
            this,
            R.anim.slide_in_bottom,
            android.R.anim.fade_out
        )
        try {
            startActivity(blockerIntent, options.toBundle())
            lastBlockerLaunchTime = now
            lastBlockerPackage = restrictedPackageName
        } catch (_: Exception) {
            showOverlay(fallbackBlockName, fallbackQuoteText)
        }
    }

    private fun showOverlay(blockName: String, quoteText: String = DEFAULT_QUOTE_TEXT) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            return
        }

        if (overlayRootView == null) {
            overlayRootView = EnforcerOverlayView(this) {
                dismissToHomeScreen()
            }
        }

        overlayRootView?.setQuoteText(quoteText)
        overlayRootView?.setBlockName(blockName)

        val overlayView = overlayRootView
        if (overlayView != null) {
            @Suppress("DEPRECATION")
            overlayView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
        }

        val isAttached = Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && overlayRootView?.isAttachedToWindow == true
        if (!isOverlayShowing && !isAttached) {
            try {
                if (overlayParams == null) {
                    initOverlayParams()
                }
                val view = overlayRootView
                windowManager.addView(view, overlayParams)
                isOverlayShowing = true
                view?.post {
                    val slideOffset = view.height.takeIf { it > 0 }?.toFloat()
                        ?: resources.displayMetrics.heightPixels.toFloat()
                    view.translationY = slideOffset
                    view.animate()
                        .translationY(0f)
                        .setDuration(350L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
            } catch (_: Exception) {}
        }
    }

    private fun hideOverlay() {
        val view = overlayRootView
        if (view != null) {
            try {
                view.animate().cancel()
                view.translationY = 0f
                if (isOverlayShowing || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && view.isAttachedToWindow)) {
                    windowManager.removeView(view)
                }
            } catch (_: Exception) {}
            isOverlayShowing = false
        }
    }

    private fun dismissToHomeScreen() {
        hideOverlay()
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(homeIntent)
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        packageChangeReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {}
        }
        packageChangeReceiver = null
        trackingJob?.cancel()
        serviceScope.cancel()
        hideOverlay()
        overlayRootView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "enforcer_foreground_channel"
        private const val NOTIFICATION_ID = 2002
        private const val DEFAULT_QUOTE_TEXT = "\"Finish what you started!\""

        fun start(context: Context) {
            val intent = Intent(context, EnforcerForegroundService::class.java)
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

/**
 * Pure pitch black system overlay view featuring:
 * 1. The Quote: "\"Finish what you started!\"" in serif italic, white (#FFFFFF), 28sp, centered, vertically elongated.
 * 2. The Task Head (Block Name): 16dp below the quote in subtle grey (#8E8E93), 14sp, clean sans-serif.
 * Dismisses immediately to Android Home on click, tap, or back key.
 */
@SuppressLint("ViewConstructor")
private class EnforcerOverlayView(
    context: Context,
    private val onDismissToHome: () -> Unit
) : FrameLayout(context) {

    private val quoteTextView: TextView
    private val taskHeadTextView: TextView

    init {
        setBackgroundColor(Color.BLACK)
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true

        @Suppress("DEPRECATION")
        systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )

        val density = context.resources.displayMetrics.density

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                val horizontalPadding = (32 * density).toInt()
                setPadding(horizontalPadding, 0, horizontalPadding, 0)
            }
        }

        // 1. The Hero Quote
        quoteTextView = TextView(context).apply {
            text = "\"Finish what you started!\""
            setTextColor(Color.WHITE)
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            gravity = Gravity.CENTER
            scaleX = 0.95f
            scaleY = 1.18f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }

        // 2. The Task Head (Block Name) - 16.dp below quote
        taskHeadTextView = TextView(context).apply {
            setTextColor(Color.parseColor("#8E8E93"))
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = (16 * density).toInt()
            }
        }

        container.addView(quoteTextView)
        container.addView(taskHeadTextView)
        addView(container)

        setOnClickListener {
            onDismissToHome()
        }
        container.setOnClickListener {
            onDismissToHome()
        }
        quoteTextView.setOnClickListener {
            onDismissToHome()
        }
        taskHeadTextView.setOnClickListener {
            onDismissToHome()
        }
    }

    fun setQuoteText(quote: String) {
        quoteTextView.text = quote
    }

    fun setBlockName(name: String) {
        taskHeadTextView.text = name
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            onDismissToHome()
            return true
        }
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) {
            @Suppress("DEPRECATION")
            systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            onDismissToHome()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
