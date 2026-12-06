package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var musicJob: Job? = null
    private var lastFootstepMs = 0L

    @Volatile
    var musicVolume: Float = 0.65f

    @Volatile
    var sfxVolume: Float = 0.85f

    fun startAmbientMusic() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            val sampleRate = 22050
            val chunkSamples = sampleRate / 2
            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 2)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
            } catch (_: Throwable) {
                return@launch
            }

            try {
                track.play()
                var phase = 0L
                val pcm = ShortArray(chunkSamples)
                while (isActive) {
                    val vol = musicVolume.coerceIn(0f, 1f)
                    if (vol <= 0.01f) {
                        delay(250)
                        continue
                    }
                    for (i in 0 until chunkSamples) {
                        val t = (phase + i).toDouble() / sampleRate
                        // Soft deep-space sci-fi drone chord (A1 + E2 + slowly breathing C3 shimmer)
                        val lfo = 0.5 + 0.5 * sin(2.0 * PI * 0.14 * t)
                        val wave = 0.45 * sin(2.0 * PI * 55.0 * t) +
                            0.30 * sin(2.0 * PI * 82.41 * t) +
                            0.25 * lfo * sin(2.0 * PI * 130.81 * t)
                        pcm[i] = (wave * vol * 2800.0).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    phase += chunkSamples
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopAmbientMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    fun playFootstep() {
        val now = System.currentTimeMillis()
        if (now - lastFootstepMs < 240L) return
        lastFootstepMs = now
        playSynthBurst(freqStart = 140.0, freqEnd = 90.0, durationMs = 45, gain = 0.25f)
    }

    fun playTaskComplete() {
        scope.launch {
            playSynthBurst(523.25, 659.25, 110, 0.5f)
            delay(95)
            playSynthBurst(659.25, 783.99, 130, 0.55f)
            delay(110)
            playSynthBurst(1046.5, 1046.5, 210, 0.6f)
        }
    }

    fun playEmergencyMeeting() {
        scope.launch {
            playSynthBurst(440.0, 880.0, 220, 0.8f)
            delay(180)
            playSynthBurst(880.0, 440.0, 280, 0.8f)
        }
    }

    fun playSabotageAlarm() {
        scope.launch {
            playSynthBurst(660.0, 520.0, 180, 0.65f)
            delay(150)
            playSynthBurst(660.0, 520.0, 180, 0.65f)
        }
    }

    fun playElimination() {
        playSynthBurst(320.0, 75.0, 260, 0.85f)
    }

    fun playVictory() {
        scope.launch {
            listOf(523.25, 659.25, 783.99, 1046.5).forEach { freq ->
                playSynthBurst(freq, freq * 1.01, 150, 0.6f)
                delay(120)
            }
        }
    }

    fun playDefeat() {
        scope.launch {
            playSynthBurst(220.0, 146.83, 240, 0.7f)
            delay(210)
            playSynthBurst(146.83, 98.0, 380, 0.75f)
        }
    }

    private fun playSynthBurst(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        gain: Float
    ) {
        val vol = (sfxVolume * gain).coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        scope.launch {
            val sampleRate = 22050
            val count = (sampleRate * durationMs) / 1000
            if (count <= 0) return@launch
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                val freq = freqStart + (freqEnd - freqStart) * progress
                val envelope = exp(-3.5 * progress) * (1.0 - exp(-25.0 * progress))
                phase += 2.0 * PI * freq / sampleRate
                pcm[i] = (sin(phase) * envelope * vol * 18000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            } catch (_: Throwable) {
                return@launch
            }
            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(durationMs.toLong() + 60L)
            } catch (_: Throwable) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
