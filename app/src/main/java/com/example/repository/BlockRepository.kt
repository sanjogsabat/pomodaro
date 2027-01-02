package com.example.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.DisciplineEventEntity
import com.example.model.Block
import com.example.model.Goal
import com.example.model.HeartState
import com.example.widget.WidgetUpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Repository responsible for managing Block restrictions and the anti-procrastination
 * Heart inventory, including persistence, midnight progress resets, and 15-day batch recovery.
 */
class BlockRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("block_management_prefs", Context.MODE_PRIVATE)

    private val _blocks = MutableStateFlow<List<Block>>(emptyList())
    val blocks: StateFlow<List<Block>> = _blocks.asStateFlow()

    private val _heartState = MutableStateFlow(HeartState())
    val heartState: StateFlow<HeartState> = _heartState.asStateFlow()

    private val _limitsHeartState = MutableStateFlow(HeartState())
    val limitsHeartState: StateFlow<HeartState> = _limitsHeartState.asStateFlow()

    private val temporaryBypasses = MutableStateFlow<Map<String, Long>>(emptyMap())

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var latestRawSensorTotalSteps: Int? = null
    @Volatile
    private var latestRawSensorTimestampMillis: Long = 0L

    private var lastTrackedMidnightTimestamp: Long = 0L

    init {
        loadFromPrefs()
    }

    /**
     * Loads saved Blocks, HeartState, and tracking timestamps from SharedPreferences.
     */
    private fun loadFromPrefs() {
        val savedHearts = prefs.getInt(KEY_HEARTS_REMAINING, 5)
        val savedBurn = prefs.getLong(KEY_LAST_BURN_TIMESTAMP, -1L)
        _heartState.value = HeartState(
            heartsRemaining = savedHearts,
            lastBurnTimestamp = if (savedBurn > 0L) savedBurn else null
        )

        val savedLimitsHearts = prefs.getInt(KEY_LIMITS_HEARTS_REMAINING, 5)
        val savedLimitsBurn = prefs.getLong(KEY_LIMITS_LAST_BURN_TIMESTAMP, -1L)
        _limitsHeartState.value = HeartState(
            heartsRemaining = savedLimitsHearts,
            lastBurnTimestamp = if (savedLimitsBurn > 0L) savedLimitsBurn else null
        )

        lastTrackedMidnightTimestamp = prefs.getLong(
            KEY_LAST_MIDNIGHT_TRACKED,
            System.currentTimeMillis()
        )

        if (prefs.contains(KEY_LATEST_RAW_SENSOR_TOTAL_STEPS)) {
            val savedRaw = prefs.getInt(KEY_LATEST_RAW_SENSOR_TOTAL_STEPS, -1)
            if (savedRaw >= 0) {
                latestRawSensorTotalSteps = savedRaw
            }
        }
        latestRawSensorTimestampMillis = prefs.getLong(KEY_LATEST_RAW_SENSOR_TIMESTAMP, 0L)

        val blocksJson = prefs.getString(KEY_SAVED_BLOCKS, null)
        if (!blocksJson.isNullOrBlank()) {
            _blocks.value = deserializeBlocks(blocksJson)
        }
    }

    /**
     * Adds a new Block to the collection and persists the updated list.
     */
    fun addBlock(block: Block) {
        _blocks.update { current ->
            current + block
        }
        saveBlocks()
    }

    /**
     * Consumes one heart from the inventory.
     * Decrements heartsRemaining by 1 (if > 0) and sets lastBurnTimestamp to currentTimeMillis
     * if it is not already set for an active burn cycle.
     */
    fun consumeHeart(currentTimeMillis: Long = System.currentTimeMillis()) {
        val current = _heartState.value
        if (current.heartsRemaining > 0) {
            val newRemaining = current.heartsRemaining - 1
            val burnTimestamp = current.lastBurnTimestamp ?: currentTimeMillis
            _heartState.value = current.copy(
                heartsRemaining = newRemaining,
                lastBurnTimestamp = burnTimestamp
            )
            saveHeartState()
            logDisciplineEventAsync(
                eventType = DisciplineEventEntity.TYPE_HEART_UNLOCK_BLOCK,
                packageName = "",
                sourceName = "Focus Block",
                timestampMillis = currentTimeMillis
            )
            recordPersonalImpulseSafe(
                eventType = com.example.insights.InsightImpulseEventEntity.TYPE_HEART_SPENT,
                packageName = "focus_block",
                timestampMs = currentTimeMillis
            )
        }
    }

    /**
     * Consumes one heart from the independent Limits Heart inventory.
     * Decrements heartsRemaining by 1 (if > 0) and sets lastBurnTimestamp to currentTimeMillis
     * if it is not already set for an active burn cycle.
     */
    fun consumeLimitsHeart(currentTimeMillis: Long = System.currentTimeMillis()): Boolean {
        val current = _limitsHeartState.value
        if (current.heartsRemaining > 0) {
            val newRemaining = current.heartsRemaining - 1
            val burnTimestamp = current.lastBurnTimestamp ?: currentTimeMillis
            _limitsHeartState.value = current.copy(
                heartsRemaining = newRemaining,
                lastBurnTimestamp = burnTimestamp
            )
            saveLimitsHeartState()
            logDisciplineEventAsync(
                eventType = DisciplineEventEntity.TYPE_HEART_UNLOCK_LIMIT,
                packageName = "",
                sourceName = "App Limit",
                timestampMillis = currentTimeMillis
            )
            recordPersonalImpulseSafe(
                eventType = com.example.insights.InsightImpulseEventEntity.TYPE_HEART_SPENT,
                packageName = "app_limit",
                timestampMs = currentTimeMillis
            )
            return true
        }
        return false
    }

    /**
     * Queries the current fill progress (0.0f to 1.0f) for each of the 5 Limits Hearts.
     */
    fun getLimitsHeartFillProgress(
        heartIndex: Int,
        currentTimeMillis: Long = System.currentTimeMillis()
    ): Float {
        if (heartIndex !in 0 until 5) return 0f
        val state = _limitsHeartState.value
        if (heartIndex < state.heartsRemaining) return 1.0f
        val burnTime = state.lastBurnTimestamp ?: return 0f
        val fifteenDaysFloat = 15f * 24f * 60f * 60f * 1000f
        return ((currentTimeMillis - burnTime) / fifteenDaysFloat).coerceIn(0f, 1f)
    }

    /**
     * Returns the current fill progress (0.0f to 1.0f) for all 5 Limits Hearts.
     */
    fun getLimitsHeartFillProgresses(
        currentTimeMillis: Long = System.currentTimeMillis()
    ): List<Float> {
        return (0 until 5).map { index ->
            getLimitsHeartFillProgress(index, currentTimeMillis)
        }
    }

    /**
     * Evaluates time-based resets:
     * 1. Daily Midnight Reset: Resets progress of all Goals inside saved Blocks to 0 if 00:00 AM has passed.
     * 2. 15-Day Heart Recovery: Restores hearts to 5 and clears burn timestamp if 15 days have elapsed since first burn.
     */
    fun checkTimeBasedResets(currentTimeMillis: Long = System.currentTimeMillis()) {
        // 1. Daily Midnight Reset
        val todayMidnightCal = Calendar.getInstance().apply {
            timeInMillis = currentTimeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayMidnight = todayMidnightCal.timeInMillis

        if (lastTrackedMidnightTimestamp < todayMidnight) {
            _blocks.update { currentBlocks ->
                currentBlocks.map { block ->
                    prefs.edit().remove("app_time_elapsed_${block.id}").apply()
                    val resetGoals = block.goals.map { goal ->
                        when (goal) {
                            is Goal.AppTime -> goal.copy(currentMinutes = 0, baselineAppTimeMillis = 0L)
                            is Goal.Focus -> goal.copy(currentMinutes = 0)
                            is Goal.Steps -> goal.copy(currentSteps = 0)
                        }
                    }
                    block.copy(goals = resetGoals, stepBaseline = null)
                }
            }
            lastTrackedMidnightTimestamp = currentTimeMillis
            prefs.edit().putLong(KEY_LAST_MIDNIGHT_TRACKED, lastTrackedMidnightTimestamp).apply()
            saveBlocks()
            notifyGoalWidgetsSafe()
            notifyLimitWidgetsSafe()
        }

        // 2. 15-Day Heart Recovery
        val currentHearts = _heartState.value
        val burnTime = currentHearts.lastBurnTimestamp
        val fifteenDaysMillis = 15L * 24L * 60L * 60L * 1000L

        if (currentHearts.heartsRemaining < 5 && burnTime != null && currentTimeMillis > burnTime + fifteenDaysMillis) {
            _heartState.value = HeartState(
                heartsRemaining = 5,
                lastBurnTimestamp = null
            )
            saveHeartState()
        }

        // 2b. Independent 15-Day Limits Heart Recovery
        val currentLimitsHearts = _limitsHeartState.value
        val limitsBurnTime = currentLimitsHearts.lastBurnTimestamp
        if (currentLimitsHearts.heartsRemaining < 5 && limitsBurnTime != null && currentTimeMillis > limitsBurnTime + fifteenDaysMillis) {
            _limitsHeartState.value = HeartState(
                heartsRemaining = 5,
                lastBurnTimestamp = null
            )
            saveLimitsHeartState()
        }

        // 3. Auto-clear expired block lock timestamps
        val now = currentTimeMillis
        var hasExpiredLocks = false
        val clearedBlocks = _blocks.value.map { block ->
            if (block.lockExpirationTimestamp != null && now >= block.lockExpirationTimestamp) {
                hasExpiredLocks = true
                block.copy(lockExpirationTimestamp = null)
            } else {
                block
            }
        }
        if (hasExpiredLocks) {
            updateAllBlocks(clearedBlocks)
        }
    }

    /**
     * Updates an existing block, preserving existing progress if incoming goals have 0 progress.
     */
    fun updateBlock(block: Block) {
        _blocks.update { list ->
            list.map { existing ->
                if (existing.id == block.id) {
                    val existingAppTime = existing.goals.filterIsInstance<Goal.AppTime>().firstOrNull()
                    val existingFocus = existing.goals.filterIsInstance<Goal.Focus>().firstOrNull()
                    val existingSteps = existing.goals.filterIsInstance<Goal.Steps>().firstOrNull()

                    val mergedGoals = block.goals.map { newGoal ->
                        when (newGoal) {
                            is Goal.AppTime -> {
                                // Preserve baseline & progress ONLY when the target package is unchanged
                                if (existingAppTime != null && existingAppTime.packageName == newGoal.packageName) {
                                    val preservedMinutes = maxOf(existingAppTime.currentMinutes, newGoal.currentMinutes)
                                        .coerceAtMost(newGoal.targetMinutes)
                                    newGoal.copy(
                                        currentMinutes = preservedMinutes,
                                        baselineAppTimeMillis = existingAppTime.baselineAppTimeMillis
                                    )
                                } else {
                                    newGoal.copy(
                                        currentMinutes = 0,
                                        baselineAppTimeMillis = newGoal.baselineAppTimeMillis
                                    )
                                }
                            }
                            is Goal.Focus -> {
                                if (existingFocus != null && newGoal.currentMinutes == 0) {
                                    newGoal.copy(
                                        currentMinutes = existingFocus.currentMinutes.coerceAtMost(newGoal.targetMinutes)
                                    )
                                } else {
                                    newGoal.copy(
                                        currentMinutes = newGoal.currentMinutes.coerceAtMost(newGoal.targetMinutes)
                                    )
                                }
                            }
                            is Goal.Steps -> {
                                if (existingSteps != null) {
                                    val preservedSteps = maxOf(existingSteps.currentSteps, newGoal.currentSteps)
                                        .coerceAtMost(newGoal.targetSteps)
                                    newGoal.copy(currentSteps = preservedSteps)
                                } else {
                                    newGoal.copy(currentSteps = 0)
                                }
                            }
                        }
                    }

                    val hasNewStepsGoal = block.goals.any { it is Goal.Steps }
                    val updatedStepBaseline = when {
                        !hasNewStepsGoal -> null
                        existingSteps == null -> block.stepBaseline // freshly added Steps goal
                        else -> block.stepBaseline ?: existing.stepBaseline
                    }
                    val updatedCreatedAt = existing.createdAt
                    block.copy(
                        goals = mergedGoals,
                        stepBaseline = updatedStepBaseline,
                        createdAt = updatedCreatedAt
                    )
                } else existing
            }
        }
        saveBlocks()
    }

    /**
     * Replaces the entire list of blocks and persists them.
     */
    fun updateAllBlocks(newBlocks: List<Block>) {
        _blocks.value = newBlocks
        saveBlocks()
    }

    /**
     * Removes a block by its ID.
     */
    fun removeBlock(blockId: String) {
        _blocks.update { list ->
            list.filterNot { it.id == blockId }
        }
        saveBlocks()
    }

    /**
     * Removes a single uninstalled package name from all blocks' restrictedApps lists
     * and clears any temporary bypass for it. Returns true if any block was modified.
     */
    fun removePackageFromBlocks(packageName: String, persistSync: Boolean = false): Boolean {
        return removePackagesFromBlocks(setOf(packageName), persistSync = persistSync)
    }

    /**
     * Removes all specified uninstalled package names from every block's restrictedApps list
     * and clears any temporary bypasses for them. If removing those apps leaves a block with
     * no restricted apps remaining, the block itself is deleted. Preserves all other block
     * fields (including lock state and remaining restricted apps). Returns true if any block
     * was modified or deleted.
     */
    fun removePackagesFromBlocks(
        packageNames: Set<String>,
        persistSync: Boolean = false
    ): Boolean {
        if (packageNames.isEmpty()) return false
        var changed = false
        _blocks.update { list ->
            list.mapNotNull { block ->
                val filteredApps = block.restrictedApps.filterNot { it in packageNames }
                if (filteredApps.size != block.restrictedApps.size) {
                    changed = true
                    if (filteredApps.isEmpty()) {
                        null
                    } else {
                        block.copy(restrictedApps = filteredApps)
                    }
                } else {
                    block
                }
            }
        }
        temporaryBypasses.update { current ->
            if (packageNames.any { it in current }) current - packageNames else current
        }
        if (changed) {
            saveBlocks(synchronous = persistSync)
        }
        return changed
    }

    /**
     * Atomically merges live goal/baseline updates into existing blocks without overwriting
     * concurrent changes to restrictedApps (such as automatic removal of uninstalled apps).
     */
    fun mergeProgressUpdates(updatesByBlockId: Map<String, Pair<List<Goal>, Int?>>) {
        if (updatesByBlockId.isEmpty()) return
        var changed = false
        _blocks.update { list ->
            list.map { block ->
                val update = updatesByBlockId[block.id] ?: return@map block
                val (updatedGoals, updatedBaseline) = update
                if (updatedGoals != block.goals || updatedBaseline != block.stepBaseline) {
                    changed = true
                    block.copy(goals = updatedGoals, stepBaseline = updatedBaseline)
                } else {
                    block
                }
            }
        }
        if (changed) {
            saveBlocks()
        }
    }

    private fun saveHeartState() {
        val state = _heartState.value
        prefs.edit()
            .putInt(KEY_HEARTS_REMAINING, state.heartsRemaining)
            .putLong(KEY_LAST_BURN_TIMESTAMP, state.lastBurnTimestamp ?: -1L)
            .apply()
    }

    private fun saveLimitsHeartState() {
        val state = _limitsHeartState.value
        prefs.edit()
            .putInt(KEY_LIMITS_HEARTS_REMAINING, state.heartsRemaining)
            .putLong(KEY_LIMITS_LAST_BURN_TIMESTAMP, state.lastBurnTimestamp ?: -1L)
            .apply()
    }

    private fun saveBlocks(synchronous: Boolean = false) {
        val jsonArray = serializeBlocks(_blocks.value)
        val editor = prefs.edit().putString(KEY_SAVED_BLOCKS, jsonArray.toString())
        if (synchronous) {
            editor.commit()
        } else {
            editor.apply()
        }
        notifyBlockWidgetsSafe()
    }

    private fun notifyBlockWidgetsSafe() {
        try {
            WidgetUpdateManager.updateAllBlockWidgets(context)
        } catch (_: Exception) {}
    }

    private fun notifyLimitWidgetsSafe() {
        try {
            WidgetUpdateManager.updateAllLimitWidgets(context)
        } catch (_: Exception) {}
    }

    private fun notifyGoalWidgetsSafe() {
        try {
            WidgetUpdateManager.updateAllGoalWidgets(context)
        } catch (_: Exception) {}
    }

    private fun serializeBlocks(blocks: List<Block>): JSONArray {
        val array = JSONArray()
        for (block in blocks) {
            val obj = JSONObject()
            obj.put("id", block.id)
            obj.put("name", block.name)
            obj.put("isActive", block.isActive)
            if (block.lockExpirationTimestamp != null) {
                obj.put("lockExpirationTimestamp", block.lockExpirationTimestamp)
            } else {
                obj.put("lockExpirationTimestamp", JSONObject.NULL)
            }
            if (block.stepBaseline != null) {
                obj.put("stepBaseline", block.stepBaseline)
            } else {
                obj.put("stepBaseline", JSONObject.NULL)
            }
            obj.put("createdAt", block.createdAt)
            if (block.iconKey != null) {
                obj.put("iconKey", block.iconKey)
            } else {
                obj.put("iconKey", JSONObject.NULL)
            }
            obj.put("isEmoji", block.isEmoji)
            if (block.colorHex != null) {
                obj.put("colorHex", block.colorHex)
            } else {
                obj.put("colorHex", JSONObject.NULL)
            }

            val appsArray = JSONArray()
            for (app in block.restrictedApps) {
                appsArray.put(app)
            }
            obj.put("restrictedApps", appsArray)

            val goalsArray = JSONArray()
            for (goal in block.goals) {
                val goalObj = JSONObject()
                when (goal) {
                    is Goal.AppTime -> {
                        goalObj.put("type", "AppTime")
                        goalObj.put("packageName", goal.packageName)
                        goalObj.put("targetMinutes", goal.targetMinutes)
                        goalObj.put("currentMinutes", goal.currentMinutes)
                        goalObj.put("baselineAppTimeMillis", goal.baselineAppTimeMillis)
                    }
                    is Goal.Focus -> {
                        goalObj.put("type", "Focus")
                        goalObj.put("targetMinutes", goal.targetMinutes)
                        goalObj.put("currentMinutes", goal.currentMinutes)
                    }
                    is Goal.Steps -> {
                        goalObj.put("type", "Steps")
                        goalObj.put("targetSteps", goal.targetSteps)
                        goalObj.put("currentSteps", goal.currentSteps)
                    }
                }
                goalsArray.put(goalObj)
            }
            obj.put("goals", goalsArray)
            array.put(obj)
        }
        return array
    }

    private fun deserializeBlocks(jsonString: String): List<Block> {
        val result = mutableListOf<Block>()
        try {
            val array = JSONArray(jsonString)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "")
                val name = obj.optString("name", "")
                val isActive = obj.optBoolean("isActive", true)
                val lockExp = if (obj.has("lockExpirationTimestamp") && !obj.isNull("lockExpirationTimestamp")) {
                    obj.getLong("lockExpirationTimestamp")
                } else null
                val stepBaseline = if (obj.has("stepBaseline") && !obj.isNull("stepBaseline")) {
                    obj.getInt("stepBaseline")
                } else null
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val iconKey = if (obj.has("iconKey") && !obj.isNull("iconKey")) {
                    obj.optString("iconKey", "").takeIf { it.isNotBlank() }
                } else null
                val isEmoji = obj.optBoolean("isEmoji", false)
                val colorHex = if (obj.has("colorHex") && !obj.isNull("colorHex")) {
                    obj.getLong("colorHex")
                } else null

                val appsList = mutableListOf<String>()
                val appsArray = obj.optJSONArray("restrictedApps")
                if (appsArray != null) {
                    for (j in 0 until appsArray.length()) {
                        val appPkg = appsArray.getString(j)
                        if (appPkg != "android" && appPkg != "com.android.systemui") {
                            appsList.add(appPkg)
                        }
                    }
                }

                val goalsList = mutableListOf<Goal>()
                val goalsArray = obj.optJSONArray("goals")
                if (goalsArray != null) {
                    for (k in 0 until goalsArray.length()) {
                        val gObj = goalsArray.getJSONObject(k)
                        val type = gObj.optString("type")
                        when (type) {
                            "AppTime" -> goalsList.add(
                                Goal.AppTime(
                                    packageName = gObj.optString("packageName"),
                                    targetMinutes = gObj.optInt("targetMinutes"),
                                    currentMinutes = gObj.optInt("currentMinutes", 0),
                                    baselineAppTimeMillis = gObj.optLong("baselineAppTimeMillis", 0L)
                                )
                            )
                            "Focus" -> goalsList.add(
                                Goal.Focus(
                                    targetMinutes = gObj.optInt("targetMinutes"),
                                    currentMinutes = gObj.optInt("currentMinutes", 0)
                                )
                            )
                            "Steps" -> goalsList.add(
                                Goal.Steps(
                                    targetSteps = gObj.optInt("targetSteps"),
                                    currentSteps = gObj.optInt("currentSteps", 0)
                                )
                            )
                        }
                    }
                }

                result.add(
                    Block(
                        id = id,
                        name = name,
                        goals = goalsList,
                        restrictedApps = appsList,
                        isActive = isActive,
                        lockExpirationTimestamp = lockExp,
                        stepBaseline = stepBaseline,
                        createdAt = createdAt,
                        iconKey = iconKey,
                        isEmoji = isEmoji,
                        colorHex = colorHex
                    )
                )
            }
        } catch (_: Exception) {}
        return result
    }

    fun getAppTimeElapsedMillis(blockId: String): Long {
        return prefs.getLong("app_time_elapsed_$blockId", 0L)
    }

    fun incrementAppTimeElapsedMillis(blockId: String, deltaMs: Long): Long {
        val newTotal = getAppTimeElapsedMillis(blockId) + deltaMs
        prefs.edit().putLong("app_time_elapsed_$blockId", newTotal).apply()
        return newTotal
    }

    fun setAppTimeElapsedMillis(blockId: String, elapsedMs: Long) {
        prefs.edit().putLong("app_time_elapsed_$blockId", elapsedMs).apply()
    }

    fun getBypassTimestamp(blockId: String): Long {
        return prefs.getLong("bypass_until_$blockId", 0L)
    }

    fun setBypassTimestamp(blockId: String, timestamp: Long) {
        prefs.edit().putLong("bypass_until_$blockId", timestamp).apply()
    }

    fun activateTemporaryBypass(
        packageName: String,
        currentTimeMillis: Long = System.currentTimeMillis()
    ) {
        val expiryTime = currentTimeMillis + (5L * 60L * 1000L)
        temporaryBypasses.update { it + (packageName to expiryTime) }
        val sourceName = resolveAppLabelFallback(packageName)
        logDisciplineEventAsync(
            eventType = DisciplineEventEntity.TYPE_TEMP_UNLOCK_5M,
            packageName = packageName,
            sourceName = sourceName,
            timestampMillis = currentTimeMillis
        )
        recordPersonalImpulseSafe(
            eventType = com.example.insights.InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M,
            packageName = packageName,
            timestampMs = currentTimeMillis
        )
    }

    fun hasActiveTemporaryBypass(
        packageName: String,
        currentTimeMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val expiryTime = temporaryBypasses.value[packageName] ?: return false
        return if (currentTimeMillis < expiryTime) {
            true
        } else {
            temporaryBypasses.update { it - packageName }
            false
        }
    }

    fun getTemporaryBypassExpiry(packageName: String): Long? {
        return temporaryBypasses.value[packageName]
    }

    fun updateAppTimeGoalProgress(blockId: String, currentMinutes: Int) {
        var changed = false
        _blocks.update { list ->
            changed = false
            list.map { block ->
                if (block.id == blockId) {
                    var blockChanged = false
                    val updatedGoals = block.goals.map { goal ->
                        if (goal is Goal.AppTime) {
                            val clampedMinutes = if (goal.currentMinutes >= goal.targetMinutes) {
                                goal.targetMinutes
                            } else {
                                maxOf(goal.currentMinutes, currentMinutes).coerceAtMost(goal.targetMinutes)
                            }
                            if (clampedMinutes != goal.currentMinutes) {
                                blockChanged = true
                                goal.copy(currentMinutes = clampedMinutes)
                            } else {
                                goal
                            }
                        } else goal
                    }
                    if (blockChanged) {
                        changed = true
                        block.copy(goals = updatedGoals)
                    } else {
                        block
                    }
                } else block
            }
        }
        if (changed) {
            saveBlocks()
        }
    }

    /**
     * Returns the most recent hardware step counter reading ONLY if received within [maxAgeMillis]
     * and greater than zero; otherwise returns null so new blocks anchor lazily on the next reading.
     */
    fun getFreshSensorSteps(maxAgeMillis: Long = 5_000L): Int? {
        val raw = latestRawSensorTotalSteps ?: return null
        if (raw <= 0) return null
        val age = System.currentTimeMillis() - latestRawSensorTimestampMillis
        return if (age in 0L..maxAgeMillis) raw else null
    }

    /**
     * Single source of truth for hardware TYPE_STEP_COUNTER readings.
     * Strictly baseline-anchored from block creation, reboot-safe, and monotonically increasing
     * until targetSteps is reached (then frozen until midnight reset).
     */
    fun onStepSensorReading(rawTotalSteps: Int) {
        if (rawTotalSteps < 0) return
        val now = System.currentTimeMillis()
        latestRawSensorTotalSteps = rawTotalSteps
        latestRawSensorTimestampMillis = now
        prefs.edit()
            .putInt(KEY_LATEST_RAW_SENSOR_TOTAL_STEPS, rawTotalSteps)
            .putLong(KEY_LATEST_RAW_SENSOR_TIMESTAMP, now)
            .apply()

        var changed = false
        _blocks.update { list ->
            changed = false
            list.map { block ->
                if (!block.isActive) return@map block
                val hasIncompleteStepGoal = block.goals.any { it is Goal.Steps && it.currentSteps < it.targetSteps }
                if (!hasIncompleteStepGoal) return@map block

                var newBaseline = block.stepBaseline
                var blockChanged = false

                val updatedGoals = block.goals.map { goal ->
                    if (goal is Goal.Steps && goal.currentSteps < goal.targetSteps) {
                        val baseline = newBaseline
                        when {
                            baseline == null || (baseline <= 0 && rawTotalSteps > 0) -> {
                                // First valid reading after creation/midnight: anchor right now with 0 credited.
                                if (newBaseline != rawTotalSteps) {
                                    newBaseline = rawTotalSteps
                                    blockChanged = true
                                }
                                if (goal.currentSteps != 0) {
                                    blockChanged = true
                                    goal.copy(currentSteps = 0)
                                } else {
                                    goal
                                }
                            }
                            rawTotalSteps < baseline -> {
                                // Device rebooted and hardware step counter reset to 0: preserve earned steps.
                                val adjustedBaseline = (rawTotalSteps - goal.currentSteps).coerceAtLeast(0)
                                if (newBaseline != adjustedBaseline) {
                                    newBaseline = adjustedBaseline
                                    blockChanged = true
                                }
                                val earnedSteps = (rawTotalSteps - adjustedBaseline).coerceAtLeast(0)
                                val nextSteps = maxOf(goal.currentSteps, earnedSteps).coerceAtMost(goal.targetSteps)
                                if (nextSteps != goal.currentSteps) {
                                    blockChanged = true
                                    goal.copy(currentSteps = nextSteps)
                                } else {
                                    goal
                                }
                            }
                            else -> {
                                val earnedSteps = (rawTotalSteps - baseline).coerceAtLeast(0)
                                val nextSteps = maxOf(goal.currentSteps, earnedSteps).coerceAtMost(goal.targetSteps)
                                if (nextSteps != goal.currentSteps) {
                                    blockChanged = true
                                    goal.copy(currentSteps = nextSteps)
                                } else {
                                    goal
                                }
                            }
                        }
                    } else {
                        goal
                    }
                }

                if (blockChanged) {
                    changed = true
                    block.copy(goals = updatedGoals, stepBaseline = newBaseline)
                } else {
                    block
                }
            }
        }
        if (changed) {
            saveBlocks()
        }
    }

    /**
     * Increments Goal.Focus.currentMinutes by [deltaMinutes] for every active Block whose
     * Focus goal is not yet complete, clamping strictly to targetMinutes.
     */
    fun incrementActiveFocusGoals(deltaMinutes: Int) {
        if (deltaMinutes <= 0) return
        var changed = false
        _blocks.update { list ->
            changed = false
            list.map { block ->
                if (!block.isActive) return@map block
                var blockChanged = false
                val updatedGoals = block.goals.map { goal ->
                    if (goal is Goal.Focus && goal.currentMinutes < goal.targetMinutes) {
                        val nextMinutes = (goal.currentMinutes + deltaMinutes).coerceAtMost(goal.targetMinutes)
                        if (nextMinutes != goal.currentMinutes) {
                            blockChanged = true
                            goal.copy(currentMinutes = nextMinutes)
                        } else {
                            goal
                        }
                    } else {
                        goal
                    }
                }
                if (blockChanged) {
                    changed = true
                    block.copy(goals = updatedGoals)
                } else {
                    block
                }
            }
        }
        if (changed) {
            saveBlocks()
        }
    }

    private fun resolveAppLabelFallback(packageName: String): String {
        if (packageName.isBlank()) return ""
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }

    private fun logDisciplineEventAsync(
        eventType: String,
        packageName: String,
        sourceName: String,
        timestampMillis: Long
    ) {
        ioScope.launch {
            try {
                InsightsRepository.getInstance(context).logDisciplineEvent(
                    eventType = eventType,
                    packageName = packageName,
                    sourceName = sourceName,
                    timestampMillis = timestampMillis
                )
            } catch (_: Exception) {}
        }
    }

    private fun recordPersonalImpulseSafe(
        eventType: String,
        packageName: String,
        timestampMs: Long
    ) {
        try {
            com.example.insights.PersonalInsightsRecorder.getInstance(context).recordImpulseEvent(
                eventType = eventType,
                packageName = packageName,
                timestampMs = timestampMs
            )
        } catch (_: Exception) {}
    }

    companion object {
        private const val KEY_SAVED_BLOCKS = "saved_blocks_json"
        private const val KEY_HEARTS_REMAINING = "hearts_remaining"
        private const val KEY_LAST_BURN_TIMESTAMP = "last_burn_timestamp"
        private const val KEY_LIMITS_HEARTS_REMAINING = "limits_hearts_remaining"
        private const val KEY_LIMITS_LAST_BURN_TIMESTAMP = "limits_last_burn_timestamp"
        private const val KEY_LAST_MIDNIGHT_TRACKED = "last_midnight_tracked"
        private const val KEY_LATEST_RAW_SENSOR_TOTAL_STEPS = "latest_raw_sensor_total_steps"
        private const val KEY_LATEST_RAW_SENSOR_TIMESTAMP = "latest_raw_sensor_timestamp"

        @Volatile
        private var instance: BlockRepository? = null

        fun getInstance(context: Context): BlockRepository {
            return instance ?: synchronized(this) {
                instance ?: BlockRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
