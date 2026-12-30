package com.example.model

enum class PomodoroPhase(val label: String) {
    FOCUS("Focus"),
    SHORT_BREAK("Short Break"),
    LONG_BREAK("Long Break")
}

enum class SoundMode(val label: String) {
    VOLUME("Sound On"),
    VIBRATE("Vibrate"),
    SILENCE("Silence")
}

enum class ClockTheme(val title: String, val subtitle: String) {
    MINIMAL("Minimal Digital", "Tall, ultra-thin geometric numerals"),
    RETRO_SPLIT_FLAP("Retro Split-Flap", "Matte glass cards with center crease"),
    SEVEN_SEGMENT("Digital LED", "Classic 7-segment quartz calculator"),
    LD_MONO("Tabular Mono", "Technical boxy monospace with slashed zero"),
    CONDENSED_TALL("Condensed Editorial", "Slender architectural Didone numerals"),
    WOODWARD_GOTHIC("Woodward Gothic", "Bold condensed all-caps gothic numerals"),
    WIDE_TECHNO("Wide Techno", "Extended geometric square-rounded numerals")
}

enum class AmbientSound(val label: String) {
    OFF("Off"),
    RAIN("Rain"),
    CAFE("Cafe"),
    WHITE_NOISE("White Noise")
}

data class SessionRecord(
    val phase: PomodoroPhase,
    val sessionNumber: Int,
    val completedCount: Int,
    val durationSeconds: Int
)

data class TimerSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val longBreakInterval: Int = 4,
    val popUpTimerEnabled: Boolean = false,
    val keepScreenOn: Boolean = true,
    val powerSaveEnabled: Boolean = false,
    val notificationEnabled: Boolean = true,
    val lightModeEnabled: Boolean = false,
    val ambientSound: AmbientSound = AmbientSound.OFF,
    val ambientVolume: Float = 0.5f
)

data class TimerState(
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val hasStarted: Boolean = false,
    val currentSession: Int = 1,
    val completedPomodoros: Int = 0,
    val autoAdvance: Boolean = true,
    val soundMode: SoundMode = SoundMode.VOLUME,
    val clockTheme: ClockTheme = ClockTheme.MINIMAL,
    val isImmersiveDimmed: Boolean = false
) {
    val progress: Float
        get() = if (totalSeconds > 0) {
            1f - (remainingSeconds.toFloat() / totalSeconds.toFloat())
        } else 0f
}
