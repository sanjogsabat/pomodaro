package com.example.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.PomodoroPhase

class HapticEngine(private val context: Context) {

    val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    /**
     * Phase completion alert: Vibrates for 2 to 3 seconds continuously
     * Pattern: [800ms on, 200ms off, 800ms on, 200ms off, 800ms on] (~2.8s total)
     */
    fun phaseTransitionAlert() {
        if (vibrator?.hasVibrator() != true) return
        playPattern(
            longArrayOf(0, 800, 200, 800, 200, 800),
            intArrayOf(0, 255, 0, 255, 0, 255)
        )
    }

    /**
     * Mode transition haptics for manual switches (Skip / Back)
     */
    fun vibrateModeTransition(from: PomodoroPhase, to: PomodoroPhase, isManual: Boolean) {
        if (vibrator?.hasVibrator() != true) return
        // Crisp double pulse on manual mode switch
        playPattern(longArrayOf(0, 20, 40, 25), intArrayOf(0, 220, 0, 255))
    }

    /**
     * Crisp light impact: EFFECT_CLICK if API >= 29, or fallback to createOneShot(20, 230)
     */
    fun lightImpact() {
        if (vibrator?.hasVibrator() != true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(20, 230))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(20)
            }
        } catch (_: Exception) {}
    }

    /**
     * Solid medium impact (35ms, 255) for Play, Pause/Resume
     */
    fun mediumImpact() {
        playOneShot(35, 255)
    }

    /**
     * Slider / drag ticks: EFFECT_TICK if API >= 29, or createOneShot(14, 200)
     */
    fun sliderTick() {
        if (vibrator?.hasVibrator() != true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(14, 200))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(14)
            }
        } catch (_: Exception) {}
    }

    fun tick() {
        sliderTick()
    }

    /**
     * Distinct tactile buzz vibration: vibrator.vibrate(VibrationEffect.createOneShot(120, 255)) ("bzzzz")
     */
    fun vibrateBuzz(durationMs: Long = 120L, amplitude: Int = 255) {
        if (vibrator?.hasVibrator() != true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {}
    }

    /**
     * Double-tick: Sound mode cycle, Auto-advance toggle
     */
    fun doubleTick() {
        playPattern(longArrayOf(0, 16, 40, 20), intArrayOf(0, 200, 0, 240))
    }

    /**
     * Heavy impact (45ms, 255): End / Reset timer
     */
    fun heavyImpact() {
        playOneShot(45, 255)
    }

    private fun playOneShot(durationMs: Long, amplitude: Int) {
        if (vibrator?.hasVibrator() != true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val clampedAmp = amplitude.coerceIn(1, 255)
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, clampedAmp))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {}
    }

    private fun playPattern(timings: LongArray, amplitudes: IntArray) {
        if (vibrator?.hasVibrator() != true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(timings, -1)
            }
        } catch (_: Exception) {}
    }
}
