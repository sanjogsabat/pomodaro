package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.data.AppLimitEntity
import com.example.model.Block
import com.example.model.ClockTheme
import com.example.model.Goal
import com.example.model.HeartState
import com.example.model.TimerSettings
import com.example.model.TimerState
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository
import com.example.service.EnforcerForegroundService
import com.example.service.OverlayService
import com.example.service.TimerNotificationService
import com.example.util.UninstalledAppCleaner
import com.example.util.getExactUsageMap
import com.example.util.hasUsageStatsPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

class PomodoroViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PomodoroRepository.getInstance(application)
    private val blockRepository = BlockRepository.getInstance(application)

    val timerState: StateFlow<TimerState> = repository.timerState
    val settings: StateFlow<TimerSettings> = repository.settings
    val blocks: SnapshotStateList<Block> = mutableStateListOf<Block>()
    val heartState: StateFlow<HeartState> = blockRepository.heartState
    val limitsHeartState: StateFlow<HeartState> = blockRepository.limitsHeartState
    val appLimits: StateFlow<List<AppLimitEntity>> = repository.allAppLimits
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    private val _appLimitUsageMap = MutableStateFlow<Map<String, Long>>(emptyMap())
    val appLimitUsageMap: StateFlow<Map<String, Long>> = _appLimitUsageMap.asStateFlow()

    // ==========================================
    // PART 5: APP ENFORCER & INTERCEPT OVERLAY STATE
    // ==========================================
    var activeInterceptBlock by mutableStateOf<Block?>(null)
    val bypassUntilMap = mutableStateMapOf<String, Long>()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isThemeModalOpen = MutableStateFlow(false)
    val isThemeModalOpen: StateFlow<Boolean> = _isThemeModalOpen.asStateFlow()

    // ==========================================
    // WINDOW 1 PERSISTED TAB STATE ("goals" vs "blocks" vs "limits")
    // ==========================================
    private val tabPrefs = application.getSharedPreferences("window_one_tab_prefs", Context.MODE_PRIVATE)
    var windowOneTab = mutableStateOf(
        when (val saved = tabPrefs.getString("selected_tab", "goals")) {
            "tasks", null, "" -> "goals"
            else -> saved
        }
    )
        private set

    fun setWindowOneTab(tab: String) {
        val normalized = if (tab == "tasks") "goals" else tab
        windowOneTab.value = normalized
        tabPrefs.edit().putString("selected_tab", normalized).apply()
    }

    // ==========================================
    // WINDOW 2 PERSISTED TAB STATE ("Today" vs "Week")
    // ==========================================
    var insightsTab = mutableStateOf("Today")
        private set

    fun setInsightsTab(tab: String) {
        insightsTab.value = tab
    }

    // ==========================================
    // SENSOR & LIVE TRACKING ENGINE
    // ==========================================
    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    private val stepPrefs = application.getSharedPreferences("pedometer_tracking_prefs", Context.MODE_PRIVATE)
    private var baselineSteps: Float? = null
    private var currentSensorSteps: Float? = null
    var latestRawSensorSteps: Int? = null
        private set
    private var isSensorRegistered: Boolean = false

    private val stepSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER && event.values.isNotEmpty()) {
                val rawSteps = event.values[0].toInt()
                latestRawSensorSteps = rawSteps
                currentSensorSteps = event.values[0]
                Log.d("Pedometer", "Step sensor event received: rawSteps=$rawSteps")
                checkAndInitBaseline(event.values[0])
                lockBaselineForNullBlocks(rawSteps)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    init {
        // Load persistent baseline steps for today if already recorded
        val todayMidnight = getTodayMidnightMillis()
        val savedDate = stepPrefs.getLong(KEY_BASELINE_DATE, -1L)
        val savedBaseline = stepPrefs.getFloat(KEY_BASELINE_STEPS, -1f)
        if (savedDate == todayMidnight && savedBaseline >= 0f) {
            baselineSteps = savedBaseline
        }

        // Register step sensor if permission is granted
        registerStepSensor()

        // Load persistent blocks into SnapshotStateList
        blocks.clear()
        blocks.addAll(blockRepository.blocks.value)

        // Keep blocks SnapshotStateList synchronized with repository updates
        viewModelScope.launch {
            blockRepository.blocks.collectLatest { repoList ->
                if (blocks.toList() != repoList) {
                    blocks.clear()
                    blocks.addAll(repoList)
                }
                syncEnforcerService()
            }
        }

        // Link Pomodoro Focus Completion (Window 0 -> Blocks)
        repository.onFocusSessionCompleted = { completedFocusMinutes ->
            onFocusSessionFinished(completedFocusMinutes)
        }

        // Observe timer running status to manage foreground notification service
        viewModelScope.launch {
            repository.timerState.collectLatest { state ->
                val currentSettings = repository.settings.value
                if (currentSettings.notificationEnabled && (state.isRunning || state.hasStarted)) {
                    TimerNotificationService.startService(getApplication())
                }
            }
        }

        // Keep EnforcerForegroundService & live usage synchronized with saved App Limits
        viewModelScope.launch {
            appLimits.collectLatest { limits ->
                syncEnforcerService(limits)
                if (limits.isNotEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        updateAppLimitsLiveUsage()
                    }
                }
            }
        }

        // Launch 10-second live tracking loop
        startLiveTrackingLoop()

        // Sync persistent enforcer foreground service
        syncEnforcerService()
    }

    /**
     * Registers the step counter sensor with SENSOR_DELAY_NORMAL after verifying runtime permission.
     */
    fun registerStepSensor() {
        if (isSensorRegistered) return

        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (hasPermission && stepSensor != null && !isSensorRegistered) {
            val registered = sensorManager?.registerListener(
                stepSensorListener,
                stepSensor,
                SensorManager.SENSOR_DELAY_NORMAL
            ) ?: false
            if (registered) {
                isSensorRegistered = true
                Log.d("Pedometer", "Step counter registered with SENSOR_DELAY_NORMAL. Hardware batches events (10-15 steps before update).")
            }
        }
    }

    private fun getTodayMidnightMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun checkAndInitBaseline(rawSteps: Float) {
        val todayMidnight = getTodayMidnightMillis()
        val savedDate = stepPrefs.getLong(KEY_BASELINE_DATE, -1L)
        val savedBaseline = stepPrefs.getFloat(KEY_BASELINE_STEPS, -1f)

        if (savedDate == todayMidnight && savedBaseline >= 0f) {
            baselineSteps = savedBaseline
        } else {
            // First reading today or calendar day changed
            baselineSteps = rawSteps
            stepPrefs.edit()
                .putFloat(KEY_BASELINE_STEPS, rawSteps)
                .putLong(KEY_BASELINE_DATE, todayMidnight)
                .apply()
        }
    }

    /**
     * Coroutine that loops every 10 seconds to update live progress of all active blocks.
     */
    private fun startLiveTrackingLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    updateActiveBlocksLiveProgress()
                    updateAppLimitsLiveUsage()
                } catch (_: Exception) {
                    // Defensive against transient system service errors
                }
                delay(10000)
            }
        }
    }

    fun refreshAppLimitUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearExpiredAppLimitLocks()
            updateAppLimitsLiveUsage()
        }
    }

    private fun updateAppLimitsLiveUsage() {
        val context = getApplication<Application>()
        if (!hasUsageStatsPermission(context)) {
            if (_appLimitUsageMap.value.isNotEmpty()) {
                _appLimitUsageMap.value = emptyMap()
            }
            return
        }
        val todayMidnight = getTodayMidnightMillis()
        val now = System.currentTimeMillis()
        val usageMap = try {
            getExactUsageMap(context, todayMidnight, now)
        } catch (_: Exception) {
            emptyMap()
        }
        _appLimitUsageMap.value = usageMap
    }

    /**
     * Executes queries for App Usage (UsageStatsManager) and Pedometer (SensorManager)
     * and updates active blocks with their current progress.
     */
    fun updateActiveBlocksLiveProgress() {
        val context = getApplication<Application>()
        // 1. Check time-based resets (midnight and 15-day heart recovery)
        blockRepository.checkTimeBasedResets()

        val currentBlocks = blockRepository.blocks.value
        val hasActiveBlocks = currentBlocks.any { it.isActive }
        if (!hasActiveBlocks) return

        val todayMidnight = getTodayMidnightMillis()
        val now = System.currentTimeMillis()

        // A. App Usage Tracking (Digital Wellbeing-aligned via getExactUsageMap)
        val hasUsagePerm = hasUsageStatsPermission(context)
        val usageMap: Map<String, Long> = if (hasUsagePerm) {
            try {
                getExactUsageMap(context, todayMidnight, now)
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }

        // B. Step Counting (Calibrated: divide raw delta by 2 to match OS pedometer stride logic)
        val currentStepsToday = if (currentSensorSteps != null && baselineSteps != null) {
            val rawDelta = (currentSensorSteps!!.toInt() - baselineSteps!!.toInt()).coerceAtLeast(0)
            rawDelta / 2
        } else null

        // Apply progress updates to active blocks
        var hasChanges = false
        val updatedBlocks = currentBlocks.map { block ->
            if (block.isActive) {
                var blockChanged = false
                val currentBlockBaseline = block.stepBaseline ?: latestRawSensorSteps
                if (block.stepBaseline == null && latestRawSensorSteps != null) {
                    blockChanged = true
                }

                val updatedGoals = block.goals.map { goal ->
                    when (goal) {
                        is Goal.AppTime -> {
                            if (goal.currentMinutes >= goal.targetMinutes) {
                                if (goal.currentMinutes > goal.targetMinutes) {
                                    blockChanged = true
                                    goal.copy(currentMinutes = goal.targetMinutes)
                                } else {
                                    goal
                                }
                            } else {
                                val targetPkg = goal.appTimePackageName
                                val liveUsage = if (hasUsagePerm) {
                                    usageMap[targetPkg] ?: 0L
                                } else 0L
                                val blockUsageMillis = (liveUsage - goal.baselineAppTimeMillis).coerceAtLeast(0L)
                                val calculatedMinutes = (blockUsageMillis / 60_000L).toInt()
                                val newMinutes = calculatedMinutes.coerceAtMost(goal.targetMinutes)
                                if (newMinutes != goal.currentMinutes) {
                                    blockChanged = true
                                    goal.copy(currentMinutes = newMinutes)
                                } else {
                                    goal
                                }
                            }
                        }
                        is Goal.Steps -> {
                            if (goal.currentSteps >= goal.targetSteps) {
                                if (goal.currentSteps > goal.targetSteps) {
                                    blockChanged = true
                                    goal.copy(currentSteps = goal.targetSteps)
                                } else {
                                    goal
                                }
                            } else {
                                val delta = if (latestRawSensorSteps != null && currentBlockBaseline != null) {
                                    (latestRawSensorSteps!! - currentBlockBaseline).coerceAtLeast(0)
                                } else {
                                    0
                                }
                                val calculatedSteps = delta / 2
                                val currentStepsForBlock = calculatedSteps.coerceAtMost(goal.targetSteps)
                                if (currentStepsForBlock != goal.currentSteps) {
                                    blockChanged = true
                                    goal.copy(currentSteps = currentStepsForBlock)
                                } else {
                                    goal
                                }
                            }
                        }
                        is Goal.Focus -> {
                            // Focus goals are incrementally credited upon Pomodoro session completion
                            if (goal.currentMinutes > goal.targetMinutes) {
                                blockChanged = true
                                goal.copy(currentMinutes = goal.targetMinutes)
                            } else {
                                goal
                            }
                        }
                    }
                }
                if (blockChanged) {
                    hasChanges = true
                    block.copy(goals = updatedGoals, stepBaseline = currentBlockBaseline)
                } else {
                    block
                }
            } else {
                block
            }
        }

        if (hasChanges) {
            val updatesByBlockId = updatedBlocks.associate { it.id to (it.goals to it.stepBaseline) }
            blockRepository.mergeProgressUpdates(updatesByBlockId)
        }
    }

    /**
     * Focus (Pomodoro) Linkage:
     * When a Pomodoro session successfully finishes (timer reaches 0), iterates through all
     * active Blocks. If a block has a Focus goal, adds the session's duration to currentMinutes,
     * capped at targetMinutes.
     */
    fun onFocusSessionFinished(durationMinutes: Int) {
        val currentBlocks = blockRepository.blocks.value
        val updatesByBlockId = mutableMapOf<String, Pair<List<Goal>, Int?>>()
        for (block in currentBlocks) {
            if (block.isActive) {
                var blockChanged = false
                val updatedGoals = block.goals.map { goal ->
                    if (goal is Goal.Focus) {
                        if (goal.currentMinutes >= goal.targetMinutes) {
                            if (goal.currentMinutes > goal.targetMinutes) {
                                blockChanged = true
                                goal.copy(currentMinutes = goal.targetMinutes)
                            } else {
                                goal
                            }
                        } else {
                            val newMinutes = (goal.currentMinutes + durationMinutes).coerceAtMost(goal.targetMinutes)
                            if (newMinutes != goal.currentMinutes) {
                                blockChanged = true
                                goal.copy(currentMinutes = newMinutes)
                            } else {
                                goal
                            }
                        }
                    } else {
                        goal
                    }
                }
                if (blockChanged) {
                    updatesByBlockId[block.id] = updatedGoals to block.stepBaseline
                }
            }
        }
        if (updatesByBlockId.isNotEmpty()) {
            blockRepository.mergeProgressUpdates(updatesByBlockId)
        }
    }

    private fun lockBaselineForNullBlocks(rawSteps: Int) {
        val updatesByBlockId = mutableMapOf<String, Pair<List<Goal>, Int?>>()
        for (block in blockRepository.blocks.value) {
            if (block.stepBaseline == null) {
                updatesByBlockId[block.id] = block.goals to rawSteps
            }
        }
        if (updatesByBlockId.isNotEmpty()) {
            blockRepository.mergeProgressUpdates(updatesByBlockId)
        }
    }

    fun saveBlock(newBlock: Block) {
        val blockWithBaseline = if (newBlock.stepBaseline == null && latestRawSensorSteps != null) {
            newBlock.copy(stepBaseline = latestRawSensorSteps)
        } else {
            newBlock
        }
        val index = blocks.indexOfFirst { it.id == blockWithBaseline.id }
        if (index != -1) {
            blocks[index] = blockWithBaseline // Update existing
        } else {
            blocks.add(blockWithBaseline) // Add completely new
        }
        val existingInRepo = blockRepository.blocks.value.any { it.id == blockWithBaseline.id }
        if (existingInRepo) {
            blockRepository.updateBlock(blockWithBaseline)
        } else {
            blockRepository.addBlock(blockWithBaseline)
        }
        syncEnforcerService()
    }

    // ==========================================
    // PERSISTENT ENFORCER SERVICE SYNCHRONIZATION
    // ==========================================
    fun syncEnforcerService(currentLimits: List<AppLimitEntity> = appLimits.value) {
        val context = getApplication<Application>()
        val hasActiveBlocks = blocks.any {
            it.isActive && (it.restrictedApps.isNotEmpty() || it.goals.any { g -> g is Goal.AppTime && g.appTimePackageName.isNotBlank() })
        }
        val hasAppLimits = currentLimits.any { it.isActive }
        if ((hasActiveBlocks || hasAppLimits) && hasUsageStatsPermission(context)) {
            EnforcerForegroundService.start(context)
        } else if (!hasActiveBlocks && !hasAppLimits) {
            EnforcerForegroundService.stop(context)
        }
    }

    fun emergencyBypassBlock(blockId: String) {
        consumeHeart()
        val bypassUntil = System.currentTimeMillis() + (15 * 60 * 1000L)
        bypassUntilMap[blockId] = bypassUntil
        blockRepository.setBypassTimestamp(blockId, bypassUntil)
        activeInterceptBlock = null
    }

    fun dismissIntercept() {
        activeInterceptBlock = null
    }

    fun addBlock(block: Block) {
        saveBlock(block)
    }

    fun updateBlock(block: Block) {
        saveBlock(block)
    }

    fun removeBlock(blockId: String) {
        val index = blocks.indexOfFirst { it.id == blockId }
        if (index != -1) {
            blocks.removeAt(index)
        }
        blockRepository.removeBlock(blockId)
        syncEnforcerService()
    }

    fun saveAppLimit(packageName: String, appName: String, durationMillis: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getAppLimitByPackage(packageName)
            repository.saveAppLimit(
                AppLimitEntity(
                    packageName = packageName,
                    appName = appName,
                    limitDurationMillis = durationMillis,
                    lockExpirationTimestamp = existing?.lockExpirationTimestamp,
                    isActive = existing?.isActive ?: true
                )
            )
        }
    }

    fun toggleAppLimitActive(entity: AppLimitEntity, isActive: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAppLimitActive(entity.packageName, isActive)
        }
    }

    fun lockAppLimit(entity: AppLimitEntity, lockExpirationTimestamp: Long) {
        if (!entity.isActive) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAppLimitLock(entity.packageName, lockExpirationTimestamp)
        }
    }

    fun clearExpiredAppLimitLocks() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearExpiredAppLimitLocks()
        }
    }

    fun removeAppLimit(entity: AppLimitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAppLimit(entity)
        }
    }

    fun emergencyUnlockAppLimit(entity: AppLimitEntity) {
        if (blockRepository.consumeLimitsHeart()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.updateAppLimitLock(entity.packageName, null)
            }
        }
    }

    fun activateTemporaryBypass(packageName: String) {
        blockRepository.activateTemporaryBypass(packageName)
    }

    fun consumeHeart() {
        blockRepository.consumeHeart()
    }

    fun consumeLimitsHeart(): Boolean {
        return blockRepository.consumeLimitsHeart()
    }

    fun getLimitsHeartFillProgress(heartIndex: Int): Float {
        return blockRepository.getLimitsHeartFillProgress(heartIndex)
    }

    fun checkTimeBasedResets() {
        blockRepository.checkTimeBasedResets()
        clearExpiredAppLimitLocks()
    }

    fun onPointerDown() {
        repository.onPointerDown()
    }

    fun onPointerUp() {
        repository.onPointerUp()
    }

    fun setImmersiveEligible(eligible: Boolean) {
        repository.setImmersiveEligible(eligible)
    }

    fun onUserTap() {
        repository.userTappedScreen()
    }

    fun togglePlayPause() {
        repository.togglePlayPause()
    }

    fun back() {
        repository.back()
    }

    fun skip() {
        repository.skip()
    }

    fun end() {
        repository.end()
    }

    fun cycleSoundMode() {
        repository.cycleSoundMode()
    }

    fun toggleAutoAdvance() {
        repository.toggleAutoAdvance()
    }

    fun openThemeModal() {
        repository.userTappedScreen()
        repository.hapticEngine.lightImpact()
        _isThemeModalOpen.value = true
    }

    fun closeThemeModal() {
        repository.hapticEngine.lightImpact()
        _isThemeModalOpen.value = false
    }

    fun selectTheme(theme: ClockTheme) {
        repository.setClockTheme(theme)
        closeThemeModal()
    }

    fun openSettings() {
        repository.userTappedScreen()
        repository.hapticEngine.lightImpact()
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        repository.hapticEngine.lightImpact()
        _isSettingsOpen.value = false
    }

    fun saveSettings(newSettings: TimerSettings) {
        repository.updateSettings(newSettings)
    }

    fun setLightMode(enabled: Boolean) {
        repository.setLightMode(enabled)
    }

    fun onHapticSliderStep() {
        repository.hapticEngine.sliderTick()
    }

    fun onAppBackgrounded() {
        val s = settings.value
        val t = timerState.value
        // Only launch overlay if Pop-up Timer is enabled AND actively running
        if (s.popUpTimerEnabled && t.isRunning) {
            OverlayService.start(getApplication())
        }
        syncEnforcerService()
    }

    fun onAppForegrounded() {
        OverlayService.stop(getApplication())
        blockRepository.checkTimeBasedResets()
        registerStepSensor()
        syncEnforcerService()
        viewModelScope.launch(Dispatchers.IO) {
            UninstalledAppCleaner.pruneUninstalledApps(getApplication())
            repository.clearExpiredAppLimitLocks()
            updateActiveBlocksLiveProgress()
            updateAppLimitsLiveUsage()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (isSensorRegistered) {
            sensorManager?.unregisterListener(stepSensorListener)
            isSensorRegistered = false
        }
        repository.soundEngine.release()
    }

    companion object {
        private const val KEY_BASELINE_STEPS = "baseline_steps"
        private const val KEY_BASELINE_DATE = "baseline_date"
    }
}
