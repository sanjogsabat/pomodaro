package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.example.R
import com.example.model.AmbientSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.sin

class AmbientSoundEngine(private val context: Context? = null) {

    private val sampleRate = 44100
    private var ambientTrack: AudioTrack? = null
    private var ambientJob: Job? = null
    private var rainPlayer: MediaPlayer? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    @Volatile
    private var currentSound: AmbientSound = AmbientSound.OFF

    @Volatile
    private var currentVolume: Float = 0.5f

    fun setSound(sound: AmbientSound, volume: Float) {
        currentSound = sound
        currentVolume = volume.coerceIn(0f, 1f)
        if (sound == AmbientSound.OFF) {
            stopAmbient()
        } else {
            startOrUpdateAmbient()
        }
    }

    fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        ambientTrack?.setVolume(currentVolume)
        try {
            rainPlayer?.setVolume(currentVolume, currentVolume)
        } catch (_: Exception) {}
    }

    private fun stopAmbient() {
        stopAmbientTrackOnly()
        stopRainPlayer()
    }

    private fun stopRainPlayer() {
        try {
            rainPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        } catch (_: Exception) {}
        rainPlayer = null
    }

    private fun stopAmbientTrackOnly() {
        ambientJob?.cancel()
        ambientJob = null
        try {
            ambientTrack?.pause()
            ambientTrack?.flush()
            ambientTrack?.release()
        } catch (_: Exception) {}
        ambientTrack = null
    }

    private fun startOrUpdateAmbient() {
        val sound = currentSound
        if (sound == AmbientSound.RAIN && context != null) {
            // Stop synth track if running
            stopAmbientTrackOnly()

            // Maintain or start MediaPlayer for rain sound
            if (rainPlayer != null && rainPlayer?.isPlaying == true) {
                rainPlayer?.setVolume(currentVolume, currentVolume)
                return
            }

            stopRainPlayer()
            try {
                val player = MediaPlayer.create(context, R.raw.rain_thunder)
                if (player != null) {
                    player.isLooping = true
                    player.setVolume(currentVolume, currentVolume)
                    player.start()
                    rainPlayer = player
                    return
                }
            } catch (e: Exception) {
                Log.e("AmbientSoundEngine", "Failed to start rain MediaPlayer; falling back to synth", e)
            }
        } else {
            // Stop rain player if switching to other sounds or OFF
            stopRainPlayer()
        }

        stopAmbientTrackOnly()
        val bufferSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        try {
            ambientTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            ambientTrack?.setVolume(currentVolume)
            ambientTrack?.play()
        } catch (_: Exception) {
            return
        }

        ambientJob = scope.launch {
            val random = Random()
            val chunk = ShortArray(2048)
            var lastSample = 0.0
            var phase = 0.0
            var rainEnvelope = 0.0
            var rainDecay = 0.9992

            while (isActive && currentSound != AmbientSound.OFF) {
                val current = currentSound
                val masterVol = currentVolume

                for (i in chunk.indices) {
                    val rawSample: Double = when (current) {
                        AmbientSound.WHITE_NOISE -> {
                            val noise = (random.nextDouble() * 2.0 - 1.0) * 0.22
                            lastSample = lastSample * 0.15 + noise * 0.85
                            lastSample
                        }
                        AmbientSound.RAIN -> {
                            // Fallback synth
                            if (random.nextDouble() < 0.0004) {
                                rainEnvelope = 0.5 + random.nextDouble() * 0.5
                            }
                            rainEnvelope *= rainDecay
                            val noise = (random.nextDouble() * 2.0 - 1.0)
                            lastSample = lastSample * 0.82 + noise * 0.18
                            (lastSample * 0.35) + (noise * rainEnvelope * 0.25)
                        }
                        AmbientSound.CAFE -> {
                            phase += 0.015
                            val lfo1 = sin(phase * 0.3) * 0.5 + 0.5
                            val lfo2 = sin(phase * 0.7 + 1.2) * 0.5 + 0.5
                            val noise = (random.nextDouble() * 2.0 - 1.0) * 0.12
                            lastSample = lastSample * 0.92 + noise * 0.08
                            (lastSample * 0.4 * lfo1) + (sin(phase * 1.8) * 0.03 * lfo2)
                        }
                        AmbientSound.OFF -> 0.0
                    }

                    val clamped = (rawSample * masterVol * 32767.0).coerceIn(-32767.0, 32767.0)
                    chunk[i] = clamped.toInt().toShort()
                }

                ambientTrack?.write(chunk, 0, chunk.size)
            }
        }
    }

    /**
     * Plays 1 uplifting chime on work completion (Focus -> Break)
     * Plays 2 uplifting chimes on break completion (Break -> Focus)
     */
    fun playChime(isBreakCompletion: Boolean) {
        scope.launch {
            try {
                if (isBreakCompletion) {
                    playSingleTone(523.25, 350) // C5
                    kotlinx.coroutines.delay(120)
                    playSingleTone(659.25, 450) // E5
                } else {
                    playChord(listOf(523.25, 659.25, 783.99), 600) // C-E-G major chord
                }
            } catch (_: Exception) {}
        }
    }

    private fun playSingleTone(freqHz: Double, durationMs: Long) {
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
            val sample = sin(2.0 * Math.PI * freqHz * t) * envelope * 0.7
            buffer[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        playRawPcm(buffer)
    }

    private fun playChord(freqs: List<Double>, durationMs: Long) {
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)
        val weight = 0.7 / freqs.size
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * Math.PI * f * t) * weight
            }
            val sample = sum * envelope
            buffer[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        playRawPcm(buffer)
    }

    private fun playRawPcm(buffer: ShortArray) {
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(buffer, 0, buffer.size)
            track.play()
            scope.launch {
                kotlinx.coroutines.delay(1200)
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    fun release() {
        stopAmbient()
    }
}
