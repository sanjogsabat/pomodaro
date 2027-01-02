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
import com.example.insights.PersonalInsightsRecorder
import com.example.insights.PersonalInsightsRepository
import com.example.insights.PersonalInsightsSnapshot
import com.example.repository.BlockRepository
import com.example.repository.InsightsRepository
import com.example.repository.PomodoroRepository
import com.example.repository.TodayInsightsSnapshot
import com.example.repository.WeekInsightsSnapshot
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

data class LimitGroupMetadata(
    val id: String,
    val name: String,
    val iconKey: String? = null,
    val isEmoji: Boolean = false,
    val colorHex: Long? = null,
    val apps: List<String> = emptyList()
)

data class LimitUiModel(
    val id: String,
    val name: String,
    val iconKey: String? = null,
    val isEmoji: Boolean = false,
    val colorHex: Long? = null,
    val apps: List<String> = emptyList(),
    val limitDurationMillis: Long,
    val isActive: Boolean = true,
    val lockExpirationTimestamp: Long? = null,
    val entities: List<AppLimitEntity> = emptyList(),
    val isGroupMetadata: Boolean = false
) {
    val primaryPackage: String get() = apps.firstOrNull() ?: id

    fun isLockedNow(now: Long = System.currentTimeMillis()): Boolean {
        return lockExpirationTimestamp != null && now < lockExpirationTimestamp
    }

    fun usedMillisFrom(usageMap: Map<String, Long>): Long {
        return apps.sumOf { usageMap[it] ?: 0L }
    }
}

class PomodoroViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PomodoroRepository.getInstance(application)
    private val blockRepository = BlockRepository.getInstance(application)
    private val insightsRepository = InsightsRepository.getInstance(application)
    private val personalInsightsRecorder = PersonalInsightsRecorder.getInstance(application)
    private val personalInsightsRepository = PersonalInsightsRepository.getInstance(application)

    private val _todayInsights = MutableStateFlow<TodayInsightsSnapshot?>(null)
    val todayInsights: StateFlow<TodayInsightsSnapshot?> = _todayInsights.asStateFlow()

    private val _weekInsights = MutableStateFlow<WeekInsightsSnapshot?>(null)
    val weekInsights: StateFlow<WeekInsightsSnapshot?> = _weekInsights.asStateFlow()

    val personalInsights: StateFlow<PersonalInsightsSnapshot> = personalInsightsRepository
        .observeSnapshot()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PersonalInsightsSnapshot.empty()
        )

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

    private val limitGroupsPrefs = application.getSharedPreferences("limit_groups_prefs", Context.MODE_PRIVATE)
    private val _limitGroupMetaList = MutableStateFlow<List<LimitGroupMetadata>>(loadLimitGroupMetadata())

    val limitGroups: StateFlow<List<LimitUiModel>> = combine(appLimits, _limitGroupMetaList) { entities, metaList ->
        val entitiesByPkg = entities.associateBy { it.packageName }
        val claimedPackages = mutableSetOf<String>()
        val result = mutableListOf<LimitUiModel>()

        for (meta in metaList) {
            val matchedEntities = meta.apps.mapNotNull { pkg -> entitiesByPkg[pkg] }
            if (matchedEntities.isNotEmpty()) {
                val activeApps = matchedEntities.map { it.packageName }
                claimedPackages.addAll(activeApps)
                val first = matchedEntities.first()
                val activeLock = matchedEntities
                    .mapNotNull { it.lockExpirationTimestamp }
                    .maxOrNull()
                result.add(
                    LimitUiModel(
                        id = meta.id,
                        name = meta.name.ifBlank { first.appName },
                        iconKey = meta.iconKey,
                        isEmoji = meta.isEmoji,
                        colorHex = meta.colorHex,
                        apps = activeApps,
                        limitDurationMillis = first.limitDurationMillis,
                        isActive = matchedEntities.any { it.isActive },
                        lockExpirationTimestamp = activeLock,
                        entities = matchedEntities,
                        isGroupMetadata = true
                    )
                )
            }
        }

        // Include standalone/legacy single-app AppLimitEntity records
        for (entity in entities) {
            if (entity.packageName !in claimedPackages) {
                result.add(
                    LimitUiModel(
                        id = entity.packageName,
                        name = entity.appName,
                        iconKey = null,
                        isEmoji = false,
                        colorHex = null,
                        apps = listOf(entity.packageName),
                        limitDurationMillis = entity.limitDurationMillis,
                        isActive = entity.isActive,
                        lockExpirationTimestamp = entity.lockExpirationTimestamp,
                        entities = listOf(entity),
                        isGroupMetadata = false
                    )
                )
            }
        }

        result
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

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
                if (rawSteps < 0) return
                latestRawSensorSteps = rawSteps
                currentSensorSteps = event.values[0]
                Log.d("Pedometer", "Step sensor event received: rawSteps=$rawSteps")
                checkAndInitBaseline(event.values[0])
                blockRepository.onStepSensorReading(rawSteps)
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

        // Focus goals are credited live minute-by-minute inside PomodoroRepository.startTicker()
        repository.onFocusSessionCompleted = null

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

        // Lazy 180-day pruning for isolated Personal Insights tables on Dispatchers.IO
        personalInsightsRecorder.pruneIfNeededAsync()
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

    private fun flushStepSensor() {
        registerStepSensor()
        if (isSensorRegistered) {
            try {
                sensorManager?.flush(stepSensorListener)
            } catch (_: Exception) {}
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
     * Queries App Usage (UsageStatsManager) and updates active AppTime goals monotonically.
     * Steps are exclusively driven by BlockRepository.onStepSensorReading(), and Focus minutes
     * are exclusively driven live minute-by-minute by PomodoroRepository.startTicker().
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

        // App Usage Tracking (Digital Wellbeing-aligned via getExactUsageMap)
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

        val updatesByBlockId = mutableMapOf<String, Pair<List<Goal>, Int?>>()
        for (block in currentBlocks) {
            if (!block.isActive) continue
            var blockChanged = false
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
                        } else if (hasUsagePerm && goal.appTimePackageName.isNotBlank()) {
                            val liveUsage = usageMap[goal.appTimePackageName] ?: 0L
                            val blockUsageMillis = (liveUsage - goal.baselineAppTimeMillis).coerceAtLeast(0L)
                            val calculatedMinutes = (blockUsageMillis / 60_000L).toInt()
                            val newMinutes = maxOf(goal.currentMinutes, calculatedMinutes)
                                .coerceAtMost(goal.targetMinutes)
                            if (newMinutes != goal.currentMinutes) {
                                blockChanged = true
                                goal.copy(currentMinutes = newMinutes)
                            } else {
                                goal
                            }
                        } else {
                            goal
                        }
                    }
                    is Goal.Steps -> {
                        // Managed solely by BlockRepository.onStepSensorReading()
                        if (goal.currentSteps > goal.targetSteps) {
                            blockChanged = true
                            goal.copy(currentSteps = goal.targetSteps)
                        } else {
                            goal
                        }
                    }
                    is Goal.Focus -> {
                        // Managed live minute-by-minute by PomodoroRepository.startTicker()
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
                updatesByBlockId[block.id] = updatedGoals to block.stepBaseline
            }
        }

        if (updatesByBlockId.isNotEmpty()) {
            blockRepository.mergeProgressUpdates(updatesByBlockId)
        }
    }

    fun refreshInsights() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val today = insightsRepository.getTodayInsights()
                val week = insightsRepository.getWeekInsights()
                _todayInsights.value = today
                _weekInsights.value = week
            } catch (_: Exception) {
                // Defensive against transient system service / DB errors
            }
        }
    }

    fun saveBlock(newBlock: Block) {
        val existingBlock = blockRepository.blocks.value.firstOrNull { it.id == newBlock.id }
        val isNewBlock = existingBlock == null
        val existingAppTime = existingBlock?.goals?.filterIsInstance<Goal.AppTime>()?.firstOrNull()
        val incomingAppTime = newBlock.goals.filterIsInstance<Goal.AppTime>().firstOrNull()
        val existingSteps = existingBlock?.goals?.filterIsInstance<Goal.Steps>()?.firstOrNull()
        val hasStepsGoal = newBlock.goals.any { it is Goal.Steps }

        val needsAppTimeBaseline = incomingAppTime != null &&
            incomingAppTime.appTimePackageName.isNotBlank() &&
            (isNewBlock || existingAppTime?.packageName != incomingAppTime.packageName)

        // Ensure new blocks NEVER default stepBaseline to 0 and start strictly at 0 steps
        val freshStepBaseline = blockRepository.getFreshSensorSteps(maxAgeMillis = 5_000L)
        val normalizedStepBaseline = when {
            !hasStepsGoal -> null
            isNewBlock || existingSteps == null -> freshStepBaseline
            else -> newBlock.stepBaseline?.takeIf { it > 0 } ?: existingBlock.stepBaseline
        }

        val normalizedGoals = newBlock.goals.map { goal ->
            when (goal) {
                is Goal.Steps -> {
                    if (isNewBlock || existingSteps == null) {
                        goal.copy(currentSteps = 0)
                    } else {
                        goal
                    }
                }
                is Goal.AppTime -> {
                    if (needsAppTimeBaseline) goal.copy(currentMinutes = 0) else goal
                }
                is Goal.Focus -> goal
            }
        }

        val baseBlock = newBlock.copy(
            goals = normalizedGoals,
            stepBaseline = normalizedStepBaseline
        )

        if (needsAppTimeBaseline) {
            val context = getApplication<Application>()
            viewModelScope.launch(Dispatchers.IO) {
                val todayMidnight = getTodayMidnightMillis()
                val now = System.currentTimeMillis()
                val baselineMillis = if (hasUsageStatsPermission(context)) {
                    try {
                        getExactUsageMap(context, todayMidnight, now)[incomingAppTime!!.appTimePackageName] ?: 0L
                    } catch (_: Exception) {
                        0L
                    }
                } else {
                    0L
                }
                val finalGoals = baseBlock.goals.map { g ->
                    if (g is Goal.AppTime && g.packageName == incomingAppTime!!.packageName) {
                        g.copy(currentMinutes = 0, baselineAppTimeMillis = baselineMillis)
                    } else {
                        g
                    }
                }
                val finalBlock = baseBlock.copy(goals = finalGoals)
                persistBlockAndSync(finalBlock, isNewBlock, hasStepsGoal)
            }
        } else {
            persistBlockAndSync(baseBlock, isNewBlock, hasStepsGoal)
        }
    }

    private fun persistBlockAndSync(blockToPersist: Block, isNewBlock: Boolean, hasStepsGoal: Boolean) {
        if (isNewBlock) {
            blockRepository.addBlock(blockToPersist)
        } else {
            blockRepository.updateBlock(blockToPersist)
        }
        viewModelScope.launch(Dispatchers.Main) {
            val index = blocks.indexOfFirst { it.id == blockToPersist.id }
            val latestFromRepo = blockRepository.blocks.value.firstOrNull { it.id == blockToPersist.id } ?: blockToPersist
            if (index != -1) {
                blocks[index] = latestFromRepo
            } else {
                blocks.add(latestFromRepo)
            }
            syncEnforcerService()
            if (hasStepsGoal && latestFromRepo.isActive) {
                flushStepSensor()
                try {
                    EnforcerForegroundService.flushStepSensor(getApplication())
                } catch (_: Exception) {}
            }
        }
    }

    // ==========================================
    // PERSISTENT ENFORCER SERVICE SYNCHRONIZATION
    // ==========================================
    fun syncEnforcerService(currentLimits: List<AppLimitEntity> = appLimits.value) {
        val context = getApplication<Application>()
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
        val hasAppLimits = currentLimits.any { it.isActive }
        val shouldRun = (hasActiveBlocks || hasAppLimits) &&
            (hasUsageStatsPermission(context) || hasActiveStepBlocks)
        if (shouldRun) {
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

    fun restoreBlocks(restoredBlocks: List<Block>) {
        if (restoredBlocks.isEmpty()) return
        val existingIds = blockRepository.blocks.value.map { it.id }.toSet()
        restoredBlocks.forEach { block ->
            if (block.id !in existingIds) {
                if (blocks.none { it.id == block.id }) {
                    blocks.add(block)
                }
                blockRepository.addBlock(block)
            }
        }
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

    fun restoreAppLimit(entity: AppLimitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveAppLimit(entity)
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

    fun activateTemporaryBypassForGroup(group: LimitUiModel) {
        group.apps.forEach { pkg ->
            blockRepository.activateTemporaryBypass(pkg)
        }
    }

    fun saveLimitGroup(
        existingGroup: LimitUiModel?,
        name: String,
        iconKey: String?,
        isEmoji: Boolean,
        colorHex: Long?,
        apps: List<String>,
        limitDurationMillis: Long
    ) {
        val cleanApps = apps.distinct().filter { it.isNotBlank() }
        if (cleanApps.isEmpty() || limitDurationMillis <= 0L) return

        val groupId = existingGroup?.takeIf { it.isGroupMetadata }?.id
            ?: existingGroup?.id?.takeIf { cleanApps.size == 1 && cleanApps.first() == it }
            ?: UUID.randomUUID().toString()
        val displayName = name.trim().ifBlank { existingGroup?.name ?: "Limit" }
        val preserveActive = existingGroup?.isActive ?: true
        val preserveLock = existingGroup?.lockExpirationTimestamp

        val newMeta = LimitGroupMetadata(
            id = groupId,
            name = displayName,
            iconKey = iconKey,
            isEmoji = isEmoji,
            colorHex = colorHex,
            apps = cleanApps
        )

        val currentMeta = _limitGroupMetaList.value.toMutableList()
        // Remove any previous metadata entry with this id OR overlapping packages
        currentMeta.removeAll { old ->
            old.id == existingGroup?.id || old.id == groupId
        }
        val cleanedOtherMeta = currentMeta.mapNotNull { other ->
            val filteredApps = other.apps.filterNot { it in cleanApps }
            if (filteredApps.isEmpty()) null else other.copy(apps = filteredApps)
        }.toMutableList()
        cleanedOtherMeta.add(newMeta)
        persistLimitGroupMetadata(cleanedOtherMeta)
        _limitGroupMetaList.value = cleanedOtherMeta

        viewModelScope.launch(Dispatchers.IO) {
            // Delete orphaned entities removed from the existing group
            val removedPkgs = existingGroup?.apps.orEmpty().filterNot { it in cleanApps }
            removedPkgs.forEach { pkg ->
                repository.getAppLimitByPackage(pkg)?.let { oldEntity ->
                    repository.deleteAppLimit(oldEntity)
                }
            }
            // Insert/update backing Room row for each selected app
            cleanApps.forEach { pkg ->
                val existingEntity = repository.getAppLimitByPackage(pkg)
                repository.saveAppLimit(
                    AppLimitEntity(
                        packageName = pkg,
                        appName = displayName,
                        limitDurationMillis = limitDurationMillis,
                        lockExpirationTimestamp = preserveLock ?: existingEntity?.lockExpirationTimestamp,
                        isActive = if (existingGroup != null) preserveActive else (existingEntity?.isActive ?: true)
                    )
                )
            }
        }
    }

    fun toggleLimitGroupActive(group: LimitUiModel, isActive: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            group.apps.forEach { pkg ->
                repository.updateAppLimitActive(pkg, isActive)
            }
        }
    }

    fun lockLimitGroup(group: LimitUiModel, lockExpirationTimestamp: Long) {
        if (!group.isActive) return
        viewModelScope.launch(Dispatchers.IO) {
            group.apps.forEach { pkg ->
                repository.updateAppLimitLock(pkg, lockExpirationTimestamp)
            }
        }
    }

    fun emergencyUnlockLimitGroup(group: LimitUiModel) {
        if (blockRepository.consumeLimitsHeart()) {
            viewModelScope.launch(Dispatchers.IO) {
                group.apps.forEach { pkg ->
                    repository.updateAppLimitLock(pkg, null)
                }
            }
        }
    }

    fun removeLimitGroup(group: LimitUiModel) {
        if (group.isGroupMetadata) {
            val updatedMeta = _limitGroupMetaList.value.filterNot { it.id == group.id }
            persistLimitGroupMetadata(updatedMeta)
            _limitGroupMetaList.value = updatedMeta
        }
        viewModelScope.launch(Dispatchers.IO) {
            group.entities.forEach { entity ->
                repository.deleteAppLimit(entity)
            }
        }
    }

    fun restoreLimitGroup(group: LimitUiModel) {
        if (group.isGroupMetadata) {
            val current = _limitGroupMetaList.value.filterNot { it.id == group.id }.toMutableList()
            current.add(
                LimitGroupMetadata(
                    id = group.id,
                    name = group.name,
                    iconKey = group.iconKey,
                    isEmoji = group.isEmoji,
                    colorHex = group.colorHex,
                    apps = group.apps
                )
            )
            persistLimitGroupMetadata(current)
            _limitGroupMetaList.value = current
        }
        viewModelScope.launch(Dispatchers.IO) {
            group.entities.forEach { entity ->
                repository.saveAppLimit(entity)
            }
        }
    }

    private fun loadLimitGroupMetadata(): List<LimitGroupMetadata> {
        val raw = limitGroupsPrefs.getString(KEY_LIMIT_GROUPS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<LimitGroupMetadata>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name", "")
                val iconKey = if (obj.isNull("iconKey")) null else obj.optString("iconKey").takeIf { it.isNotBlank() }
                val isEmoji = obj.optBoolean("isEmoji", false)
                val colorHex = if (obj.isNull("colorHex")) null else obj.optLong("colorHex")
                val appsArr = obj.optJSONArray("apps")
                val apps = mutableListOf<String>()
                if (appsArr != null) {
                    for (j in 0 until appsArr.length()) {
                        val pkg = appsArr.optString(j, "")
                        if (pkg.isNotBlank()) apps.add(pkg)
                    }
                }
                if (apps.isNotEmpty()) {
                    list.add(LimitGroupMetadata(id, name, iconKey, isEmoji, colorHex, apps))
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistLimitGroupMetadata(groups: List<LimitGroupMetadata>) {
        val arr = JSONArray()
        groups.forEach { g ->
            val obj = JSONObject().apply {
                put("id", g.id)
                put("name", g.name)
                if (g.iconKey != null) put("iconKey", g.iconKey) else put("iconKey", JSONObject.NULL)
                put("isEmoji", g.isEmoji)
                if (g.colorHex != null) put("colorHex", g.colorHex) else put("colorHex", JSONObject.NULL)
                val appsArr = JSONArray()
                g.apps.forEach { appsArr.put(it) }
                put("apps", appsArr)
            }
            arr.put(obj)
        }
        limitGroupsPrefs.edit().putString(KEY_LIMIT_GROUPS_JSON, arr.toString()).apply()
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
        if (blocks.any { it.isActive && it.goals.any { g -> g is Goal.Steps } }) {
            flushStepSensor()
        }
        syncEnforcerService()
        viewModelScope.launch(Dispatchers.IO) {
            UninstalledAppCleaner.pruneUninstalledApps(getApplication())
            repository.clearExpiredAppLimitLocks()
            updateActiveBlocksLiveProgress()
            updateAppLimitsLiveUsage()
        }
        refreshInsights()
        personalInsightsRecorder.pruneIfNeededAsync()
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
        private const val KEY_LIMIT_GROUPS_JSON = "groups_json"
    }
}
