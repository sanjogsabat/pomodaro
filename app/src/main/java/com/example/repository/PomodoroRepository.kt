package com.example.repository

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import com.example.audio.AmbientSoundEngine
import com.example.data.AppDatabase
import com.example.data.AppLimitDao
import com.example.data.AppLimitEntity
import com.example.haptics.HapticEngine
import com.example.model.AmbientSound
import com.example.model.ClockTheme
import com.example.model.PomodoroPhase
import com.example.model.SessionRecord
import com.example.model.SoundMode
import com.example.model.TimerSettings
import com.example.model.TimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PomodoroRepository(
    private val context: Context,
    private val appLimitDao: AppLimitDao = AppDatabase.getDatabase(context).appLimitDao()
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("matte_pomodoro_prefs", Context.MODE_PRIVATE)

    val hapticEngine = HapticEngine(context)
    val soundEngine = AmbientSoundEngine(context.applicationContext)

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    private val _settings = MutableStateFlow(TimerSettings())
    val settings: StateFlow<TimerSettings> = _settings.asStateFlow()

    val allAppLimits: Flow<List<AppLimitEntity>> = appLimitDao.getAllLimits()

    private val sessionHistory = mutableListOf<SessionRecord>()
    private val scope = CoroutineScope(Dispatchers.Main)
    private var tickerJob: Job? = null
    private var autoDimJob: Job? = null
    @Volatile
    private var lastUserInteractionTime = System.currentTimeMillis()
    @Volatile
    private var isPointerDown = false
    @Volatile
    private var isImmersiveEligible = true

    // Wall-clock tracking & live Focus goal crediting
    private var tickStartElapsedRealtimeMs: Long = 0L
    private var phaseRemainingAtTickStart: Int = 0
    private var focusElapsedAtTickStart: Int = 0
    private var focusElapsedSecondsInCurrentSession: Int = 0
    private var lastCreditedWholeMinute: Int = 0
    private var focusSessionStartWallMillis: Long = 0L
    private var focusSessionPlannedMinutes: Int = 0

    var onFocusSessionCompleted: ((Int) -> Unit)? = null

    init {
        loadSettingsFromPrefs()
        resetTimerToPhase(PomodoroPhase.FOCUS, initial = true)
    }

    private fun loadSettingsFromPrefs() {
        val focusM = prefs.getInt("focus_mins", 25)
        val shortBreakM = prefs.getInt("short_break_mins", 5)
        val longBreakM = prefs.getInt("long_break_mins", 15)
        val longInterval = prefs.getInt("long_interval", 4)
        val popUp = prefs.getBoolean("popup_timer", false)
        val keepScreen = prefs.getBoolean("keep_screen_on", true)
        val powerSave = prefs.getBoolean("power_save", false)
        val notif = prefs.getBoolean("notifications", true)
        val lightMode = prefs.getBoolean("light_mode", false)
        val soundIndex = prefs.getInt("ambient_sound", 0)
        val volume = prefs.getFloat("ambient_vol", 0.5f)

        val ambient = AmbientSound.entries.getOrElse(soundIndex) { AmbientSound.OFF }
        val loadedSettings = TimerSettings(
            focusMinutes = focusM,
            shortBreakMinutes = shortBreakM,
            longBreakMinutes = longBreakM,
            longBreakInterval = longInterval,
            popUpTimerEnabled = popUp,
            keepScreenOn = keepScreen,
            powerSaveEnabled = powerSave,
            notificationEnabled = notif,
            lightModeEnabled = lightMode,
            ambientSound = ambient,
            ambientVolume = volume
        )
        _settings.value = loadedSettings

        val themeIndex = prefs.getInt("clock_theme", 0)
        val theme = ClockTheme.entries.getOrElse(themeIndex) { ClockTheme.MINIMAL }
        val soundModeIndex = prefs.getInt("sound_mode", 0)
        val soundMode = SoundMode.entries.getOrElse(soundModeIndex) { SoundMode.VOLUME }
        val autoAdv = prefs.getBoolean("auto_advance", true)

        _timerState.update {
            it.copy(
                clockTheme = theme,
                soundMode = soundMode,
                autoAdvance = autoAdv
            )
        }
    }

    fun updateSettings(newSettings: TimerSettings) {
        _settings.value = newSettings
        prefs.edit()
            .putInt("focus_mins", newSettings.focusMinutes)
            .putInt("short_break_mins", newSettings.shortBreakMinutes)
            .putInt("long_break_mins", newSettings.longBreakMinutes)
            .putInt("long_interval", newSettings.longBreakInterval)
            .putBoolean("popup_timer", newSettings.popUpTimerEnabled)
            .putBoolean("keep_screen_on", newSettings.keepScreenOn)
            .putBoolean("power_save", newSettings.powerSaveEnabled)
            .putBoolean("notifications", newSettings.notificationEnabled)
            .putBoolean("light_mode", newSettings.lightModeEnabled)
            .putInt("ambient_sound", newSettings.ambientSound.ordinal)
            .putFloat("ambient_vol", newSettings.ambientVolume)
            .apply()

        // Sync ambient sound if running
        if (_timerState.value.isRunning) {
            soundEngine.setSound(newSettings.ambientSound, newSettings.ambientVolume)
        } else {
            soundEngine.setSound(AmbientSound.OFF, newSettings.ambientVolume)
        }

        // If not running, adjust total/remaining seconds of the current phase
        if (!_timerState.value.isRunning && !_timerState.value.hasStarted) {
            resetTimerToPhase(_timerState.value.phase, initial = false)
        }
    }

    fun setLightMode(enabled: Boolean) {
        updateSettings(_settings.value.copy(lightModeEnabled = enabled))
    }

    fun setClockTheme(theme: ClockTheme) {
        _timerState.update { it.copy(clockTheme = theme) }
        prefs.edit().putInt("clock_theme", theme.ordinal).apply()
        hapticEngine.lightImpact()
    }

    fun cycleSoundMode() {
        val next = when (_timerState.value.soundMode) {
            SoundMode.VOLUME -> SoundMode.VIBRATE
            SoundMode.VIBRATE -> SoundMode.SILENCE
            SoundMode.SILENCE -> SoundMode.VOLUME
        }
        _timerState.update { it.copy(soundMode = next) }
        prefs.edit().putInt("sound_mode", next.ordinal).apply()
        playModeFeedback(next)
    }

    private fun playModeFeedback(mode: SoundMode) {
        when (mode) {
            SoundMode.VOLUME -> {
                // SOUND MODE (SoundMode.VOLUME):
                // - Haptic: Trigger KEYBOARD_TAP
                // - Audio: Play standard beep
                try {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
                    scope.launch(Dispatchers.IO) {
                        delay(120)
                        try {
                            tg.release()
                        } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
                hapticEngine.lightImpact()
            }
            SoundMode.VIBRATE -> {
                // VIBRATE MODE (SoundMode.VIBRATE):
                // - Haptic: Trigger strong buzz ONLY (120ms at max amplitude)
                // - Audio: NONE (No beep)
                hapticEngine.vibrateBuzz(120L, 255)
            }
            SoundMode.SILENCE -> {
                // SILENT MODE (SoundMode.SILENCE):
                // - Haptic: NONE (No vibration)
                // - Audio: Play a very short, tight beep ONLY (TONE_PROP_BEEP2, 35)
                try {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 35)
                    scope.launch(Dispatchers.IO) {
                        delay(60)
                        try {
                            tg.release()
                        } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
            }
        }
    }

    fun toggleAutoAdvance() {
        val next = !_timerState.value.autoAdvance
        _timerState.update { it.copy(autoAdvance = next) }
        prefs.edit().putBoolean("auto_advance", next).apply()
        hapticEngine.doubleTick()
    }

    fun setImmersiveEligible(eligible: Boolean) {
        if (isImmersiveEligible == eligible) return
        isImmersiveEligible = eligible
        if (!eligible) {
            autoDimJob?.cancel()
            if (_timerState.value.isImmersiveDimmed) {
                _timerState.update { it.copy(isImmersiveDimmed = false) }
            }
        } else {
            lastUserInteractionTime = System.currentTimeMillis()
            restartAutoDimMonitor()
        }
    }

    fun onPointerDown() {
        isPointerDown = true
        lastUserInteractionTime = System.currentTimeMillis()
        autoDimJob?.cancel()
        if (_timerState.value.isImmersiveDimmed) {
            _timerState.update { it.copy(isImmersiveDimmed = false) }
            hapticEngine.lightImpact()
        }
    }

    fun onPointerUp() {
        isPointerDown = false
        lastUserInteractionTime = System.currentTimeMillis()
        restartAutoDimMonitor()
    }

    fun userTappedScreen() {
        lastUserInteractionTime = System.currentTimeMillis()
        if (_timerState.value.isImmersiveDimmed) {
            _timerState.update { it.copy(isImmersiveDimmed = false) }
            hapticEngine.lightImpact()
        }
        if (!isPointerDown) {
            restartAutoDimMonitor()
        }
    }

    private fun restartAutoDimMonitor() {
        autoDimJob?.cancel()
        if (!_timerState.value.isRunning || !isImmersiveEligible) {
            if (_timerState.value.isImmersiveDimmed) {
                _timerState.update { it.copy(isImmersiveDimmed = false) }
            }
            return
        }
        if (isPointerDown) {
            return
        }
        val scheduledAt = lastUserInteractionTime
        autoDimJob = scope.launch {
            delay(IMMERSIVE_IDLE_TIMEOUT_MS)
            val elapsed = System.currentTimeMillis() - lastUserInteractionTime
            if (
                scheduledAt == lastUserInteractionTime &&
                !isPointerDown &&
                isImmersiveEligible &&
                _timerState.value.isRunning &&
                elapsed >= IMMERSIVE_IDLE_TIMEOUT_MS &&
                !_timerState.value.isImmersiveDimmed
            ) {
                _timerState.update { it.copy(isImmersiveDimmed = true) }
            }
        }
    }

    fun startOrResume() {
        userTappedScreen()
        _timerState.update {
            it.copy(isRunning = true, hasStarted = true, isImmersiveDimmed = false)
        }
        soundEngine.setSound(_settings.value.ambientSound, _settings.value.ambientVolume)
        startTicker()
        restartAutoDimMonitor()
    }

    fun pause() {
        userTappedScreen()
        syncWallClockFocusProgress()
        tickStartElapsedRealtimeMs = 0L
        _timerState.update { it.copy(isRunning = false, isImmersiveDimmed = false) }
        soundEngine.setSound(AmbientSound.OFF, _settings.value.ambientVolume)
        tickerJob?.cancel()
        autoDimJob?.cancel()
    }

    fun togglePlayPause() {
        if (_timerState.value.isRunning) pause() else startOrResume()
    }

    fun skip() {
        userTappedScreen()
        val curr = _timerState.value
        if (curr.phase == PomodoroPhase.FOCUS) {
            syncWallClockFocusProgress()
            logAndResetCurrentFocusSession(isCompleted = false)
        }
        recordCurrentSession()
        advanceToNextPhase(auto = false)
    }

    fun back() {
        userTappedScreen()
        resetFocusSessionTrackers()
        if (sessionHistory.isNotEmpty()) {
            val prev = sessionHistory.removeAt(sessionHistory.lastIndex)
            _timerState.update {
                val duration = getPhaseDurationSeconds(prev.phase)
                it.copy(
                    phase = prev.phase,
                    remainingSeconds = duration,
                    totalSeconds = duration,
                    currentSession = prev.sessionNumber,
                    completedPomodoros = prev.completedCount
                )
            }
        } else {
            // Restart Session #1
            resetTimerToPhase(PomodoroPhase.FOCUS, initial = false)
            _timerState.update {
                it.copy(currentSession = 1, completedPomodoros = 0)
            }
        }
    }

    fun end() {
        userTappedScreen()
        val curr = _timerState.value
        if (curr.phase == PomodoroPhase.FOCUS) {
            syncWallClockFocusProgress()
            logAndResetCurrentFocusSession(isCompleted = false)
        } else {
            resetFocusSessionTrackers()
        }
        tickerJob?.cancel()
        autoDimJob?.cancel()
        soundEngine.setSound(AmbientSound.OFF, _settings.value.ambientVolume)
        sessionHistory.clear()
        resetTimerToPhase(PomodoroPhase.FOCUS, initial = true)
    }

    private fun recordCurrentSession() {
        val current = _timerState.value
        sessionHistory.add(
            SessionRecord(
                phase = current.phase,
                sessionNumber = current.currentSession,
                completedCount = current.completedPomodoros,
                durationSeconds = current.totalSeconds
            )
        )
    }

    private fun getPhaseDurationSeconds(phase: PomodoroPhase): Int {
        val s = _settings.value
        return when (phase) {
            PomodoroPhase.FOCUS -> s.focusMinutes * 60
            PomodoroPhase.SHORT_BREAK -> s.shortBreakMinutes * 60
            PomodoroPhase.LONG_BREAK -> s.longBreakMinutes * 60
        }
    }

    private fun resetTimerToPhase(phase: PomodoroPhase, initial: Boolean) {
        val duration = getPhaseDurationSeconds(phase)
        _timerState.update {
            it.copy(
                phase = phase,
                remainingSeconds = duration,
                totalSeconds = duration,
                isRunning = false,
                hasStarted = if (initial) false else it.hasStarted,
                isImmersiveDimmed = false
            )
        }
    }

    private fun advanceToNextPhase(auto: Boolean) {
        val current = _timerState.value
        val settings = _settings.value

        var newCompleted = current.completedPomodoros
        var newSession = current.currentSession
        val nextPhase: PomodoroPhase

        if (current.phase == PomodoroPhase.FOCUS) {
            newCompleted += 1
            nextPhase = if (newCompleted % settings.longBreakInterval == 0) {
                PomodoroPhase.LONG_BREAK
            } else {
                PomodoroPhase.SHORT_BREAK
            }
        } else {
            newSession += 1
            nextPhase = PomodoroPhase.FOCUS
        }

        val nextDuration = getPhaseDurationSeconds(nextPhase)
        val shouldKeepRunning = if (auto) current.autoAdvance else current.isRunning

        _timerState.update {
            it.copy(
                phase = nextPhase,
                remainingSeconds = nextDuration,
                totalSeconds = nextDuration,
                isRunning = shouldKeepRunning,
                currentSession = newSession,
                completedPomodoros = newCompleted,
                isImmersiveDimmed = false
            )
        }

        if (shouldKeepRunning) {
            startTicker()
            restartAutoDimMonitor()
            soundEngine.setSound(settings.ambientSound, settings.ambientVolume)
        } else {
            tickerJob?.cancel()
            autoDimJob?.cancel()
            soundEngine.setSound(AmbientSound.OFF, settings.ambientVolume)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        val initialState = _timerState.value
        tickStartElapsedRealtimeMs = SystemClock.elapsedRealtime()
        phaseRemainingAtTickStart = initialState.remainingSeconds

        if (initialState.phase == PomodoroPhase.FOCUS) {
            if (focusSessionStartWallMillis == 0L) {
                focusSessionStartWallMillis = System.currentTimeMillis()
                focusSessionPlannedMinutes = (initialState.totalSeconds / 60).coerceAtLeast(1)
            }
            focusElapsedAtTickStart = focusElapsedSecondsInCurrentSession
        }

        tickerJob = scope.launch {
            while (isActive && _timerState.value.isRunning) {
                delay(500)
                val curr = _timerState.value
                if (!curr.isRunning) break

                val elapsedSinceStartSec = ((SystemClock.elapsedRealtime() - tickStartElapsedRealtimeMs) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                val newRemaining = (phaseRemainingAtTickStart - elapsedSinceStartSec).coerceAtLeast(0)

                if (curr.phase == PomodoroPhase.FOCUS) {
                    focusElapsedSecondsInCurrentSession = focusElapsedAtTickStart + elapsedSinceStartSec
                    creditElapsedWholeFocusMinutes()
                }

                if (newRemaining <= 0) {
                    _timerState.update { it.copy(remainingSeconds = 0) }
                    handlePhaseCompleted()
                    break
                } else if (newRemaining != curr.remainingSeconds) {
                    _timerState.update { it.copy(remainingSeconds = newRemaining) }
                }
            }
        }
    }

    private fun syncWallClockFocusProgress() {
        val curr = _timerState.value
        if (curr.phase != PomodoroPhase.FOCUS || !curr.isRunning || tickStartElapsedRealtimeMs <= 0L) {
            return
        }
        val elapsedSinceStartSec = ((SystemClock.elapsedRealtime() - tickStartElapsedRealtimeMs) / 1000L)
            .toInt()
            .coerceAtLeast(0)
        focusElapsedSecondsInCurrentSession = focusElapsedAtTickStart + elapsedSinceStartSec
        creditElapsedWholeFocusMinutes()
    }

    private fun creditElapsedWholeFocusMinutes() {
        val wholeMinutes = focusElapsedSecondsInCurrentSession / 60
        if (wholeMinutes > lastCreditedWholeMinute) {
            val deltaMinutes = wholeMinutes - lastCreditedWholeMinute
            lastCreditedWholeMinute = wholeMinutes
            BlockRepository.getInstance(context).incrementActiveFocusGoals(deltaMinutes)
        }
    }

    private fun logAndResetCurrentFocusSession(isCompleted: Boolean) {
        val elapsedSeconds = focusElapsedSecondsInCurrentSession
        val startWall = focusSessionStartWallMillis
        val plannedMins = if (focusSessionPlannedMinutes > 0) {
            focusSessionPlannedMinutes
        } else {
            _settings.value.focusMinutes
        }
        val endWall = System.currentTimeMillis()
        resetFocusSessionTrackers()

        if (elapsedSeconds >= 60) {
            val safeStart = if (startWall > 0L) startWall else (endWall - elapsedSeconds * 1000L)
            com.example.insights.PersonalInsightsRecorder.getInstance(context).recordFocusSession(
                startTimestampMs = safeStart,
                endTimestampMs = endWall,
                plannedDurationMin = plannedMins,
                actualFocusedMin = elapsedSeconds / 60,
                completedNaturally = isCompleted
            )
            scope.launch(Dispatchers.IO) {
                try {
                    InsightsRepository.getInstance(context).logFocusSession(
                        startTimeMillis = safeStart,
                        endTimeMillis = endWall,
                        plannedMinutes = plannedMins,
                        actualSeconds = elapsedSeconds,
                        isCompleted = isCompleted
                    )
                } catch (_: Exception) {}
            }
        }
    }

    private fun resetFocusSessionTrackers() {
        tickStartElapsedRealtimeMs = 0L
        phaseRemainingAtTickStart = 0
        focusElapsedAtTickStart = 0
        focusElapsedSecondsInCurrentSession = 0
        lastCreditedWholeMinute = 0
        focusSessionStartWallMillis = 0L
        focusSessionPlannedMinutes = 0
    }

    private fun handlePhaseCompleted() {
        val curr = _timerState.value
        val oldPhase = curr.phase
        val mode = curr.soundMode
        val focusDuration = _settings.value.focusMinutes
        recordCurrentSession()

        // Credit any final minute & log completed focus session
        if (oldPhase == PomodoroPhase.FOCUS) {
            focusElapsedSecondsInCurrentSession = maxOf(focusElapsedSecondsInCurrentSession, curr.totalSeconds)
            creditElapsedWholeFocusMinutes()
            logAndResetCurrentFocusSession(isCompleted = true)
            onFocusSessionCompleted?.invoke(focusDuration)
        } else {
            resetFocusSessionTrackers()
        }

        when (mode) {
            SoundMode.VOLUME -> {
                soundEngine.playChime(isBreakCompletion = (oldPhase != PomodoroPhase.FOCUS))
                hapticEngine.phaseTransitionAlert()
            }
            SoundMode.VIBRATE -> {
                hapticEngine.phaseTransitionAlert()
            }
            SoundMode.SILENCE -> {
                // Completely silent, no alert haptics
            }
        }

        advanceToNextPhase(auto = true)
    }

    suspend fun getAppLimitByPackage(packageName: String): AppLimitEntity? {
        return appLimitDao.getLimitByPackage(packageName)
    }

    suspend fun saveAppLimit(entity: AppLimitEntity) {
        appLimitDao.insertLimit(entity)
        notifyLimitWidgetsSafe()
    }

    suspend fun updateAppLimitLock(packageName: String, lockExpirationTimestamp: Long?) {
        appLimitDao.updateLockExpiration(packageName, lockExpirationTimestamp)
        notifyLimitWidgetsSafe()
    }

    suspend fun clearExpiredAppLimitLocks(now: Long = System.currentTimeMillis()) {
        appLimitDao.clearExpiredLocks(now)
        notifyLimitWidgetsSafe()
    }

    suspend fun updateAppLimitActive(packageName: String, isActive: Boolean) {
        appLimitDao.updateActive(packageName, isActive)
        notifyLimitWidgetsSafe()
    }

    suspend fun getAllAppLimitsSnapshot(): List<AppLimitEntity> {
        return appLimitDao.getAllLimitsSnapshot()
    }

    suspend fun deleteAppLimit(entity: AppLimitEntity) {
        appLimitDao.deleteLimit(entity)
        notifyLimitWidgetsSafe()
    }

    suspend fun deleteAppLimitByPackage(packageName: String): Int {
        val count = appLimitDao.deleteLimitByPackage(packageName)
        if (count > 0) notifyLimitWidgetsSafe()
        return count
    }

    suspend fun deleteAppLimitsByPackages(packageNames: Collection<String>): Int {
        if (packageNames.isEmpty()) return 0
        val count = appLimitDao.deleteLimitsByPackages(packageNames.toList())
        if (count > 0) notifyLimitWidgetsSafe()
        return count
    }

    private fun notifyLimitWidgetsSafe() {
        try {
            com.example.widget.WidgetUpdateManager.updateAllLimitWidgets(context)
        } catch (_: Exception) {}
    }

    companion object {
        private const val IMMERSIVE_IDLE_TIMEOUT_MS = 7_000L

        @Volatile
        private var instance: PomodoroRepository? = null

        fun getInstance(context: Context): PomodoroRepository {
            return instance ?: synchronized(this) {
                instance ?: PomodoroRepository(
                    context = context.applicationContext,
                    appLimitDao = AppDatabase.getDatabase(context.applicationContext).appLimitDao()
                ).also { instance = it }
            }
        }
    }
}
