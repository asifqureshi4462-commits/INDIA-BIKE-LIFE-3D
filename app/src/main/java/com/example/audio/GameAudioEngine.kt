package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.GameSettings
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight procedural audio synthesizer for motorcycle/car engine RPM rumble,
 * Indian dual-tone horn, collision thuds, coin/checkpoint chimes, and UI clicks.
 * Runs cleanly on a background thread with zero missing raw files.
 */
class GameAudioEngine {
    private val sampleRate = 22050
    @Volatile private var running = false
    @Volatile private var soundEnabled = true
    @Volatile private var masterVol = 0.85f
    @Volatile private var engineVol = 0.70f
    @Volatile private var sfxVol = 0.85f

    @Volatile private var inVehicle = false
    @Volatile private var throttleActive = false
    @Volatile private var speedRatio = 0f
    @Volatile private var engineBaseFreq = 110f
    @Volatile private var hornActive = false
    @Volatile private var windRatio = 0f

    // One-shot SFX queue
    @Volatile private var crashTimer = 0f
    @Volatile private var chimeTimer = 0f
    @Volatile private var chimePitch = 660f
    @Volatile private var uiClickTimer = 0f
    @Volatile private var fanfareTimer = 0f
    @Volatile private var jumpTimer = 0f

    private var thread: Thread? = null
    private var track: AudioTrack? = null

    fun applySettings(settings: GameSettings) {
        soundEnabled = settings.soundEnabled
        masterVol = settings.masterVolume
        engineVol = settings.engineVolume
        sfxVol = settings.sfxVolume
    }

    fun updateVehicleState(
        inVehicle: Boolean,
        speedKmh: Float,
        topSpeedKmh: Float,
        throttle: Boolean,
        basePitch: Float
    ) {
        this.inVehicle = inVehicle
        this.speedRatio = (speedKmh / topSpeedKmh.coerceAtLeast(1f)).coerceIn(0f, 1.3f)
        this.windRatio = (speedKmh / 180f).coerceIn(0f, 1f)
        this.throttleActive = throttle
        this.engineBaseFreq = basePitch
    }

    fun setHorn(active: Boolean) {
        hornActive = active
    }

    fun playCrash(intensity: Float = 0.8f) {
        if (!soundEnabled) return
        crashTimer = (0.28f * intensity.coerceIn(0.3f, 1.2f))
    }

    fun playCheckpoint() {
        if (!soundEnabled) return
        chimePitch = 698f
        chimeTimer = 0.28f
    }

    fun playCoin() {
        if (!soundEnabled) return
        chimePitch = 988f
        chimeTimer = 0.16f
    }

    fun playMissionComplete() {
        if (!soundEnabled) return
        fanfareTimer = 0.72f
    }

    fun playUiClick() {
        if (!soundEnabled) return
        uiClickTimer = 0.055f
    }

    fun playJump() {
        if (!soundEnabled) return
        jumpTimer = 0.14f
    }

    fun start() {
        if (running) return
        running = true
        thread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val audioTrack = runCatching {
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: run {
                running = false
                return@Thread
            }

            track = audioTrack
            runCatching { audioTrack.play() }

            val chunkSize = 512
            val buffer = ShortArray(chunkSize)
            var phaseEng = 0.0
            var phaseEng2 = 0.0
            var phaseHorn1 = 0.0
            var phaseHorn2 = 0.0
            var phaseChime = 0.0
            var noiseSeed = 1337
            var smoothFreq = 90f
            val invSr = 1.0f / sampleRate

            while (running) {
                if (!soundEnabled || masterVol <= 0.01f) {
                    buffer.fill(0)
                    runCatching { audioTrack.write(buffer, 0, chunkSize) }
                    try { Thread.sleep(25) } catch (_: InterruptedException) { break }
                    continue
                }

                val targetFreq = if (inVehicle) {
                    engineBaseFreq * (0.62f + speedRatio * 1.95f + if (throttleActive) 0.18f else 0f)
                } else {
                    60f
                }

                for (i in 0 until chunkSize) {
                    smoothFreq += (targetFreq - smoothFreq) * 0.0045f
                    var sample = 0f

                    // Engine harmonics
                    if (inVehicle && engineVol > 0.01f) {
                        phaseEng += (2.0 * PI * smoothFreq * invSr)
                        phaseEng2 += (2.0 * PI * smoothFreq * 2.01 * invSr)
                        if (phaseEng > 2.0 * PI) phaseEng -= 2.0 * PI
                        if (phaseEng2 > 2.0 * PI) phaseEng2 -= 2.0 * PI

                        val sawLike = sin(phaseEng).toFloat() * 0.6f +
                            sin(phaseEng2).toFloat() * 0.35f +
                            sin(phaseEng * 0.5).toFloat() * 0.25f
                        val grit = if (throttleActive) 0.18f else 0.07f
                        noiseSeed = noiseSeed * 1664525 + 1013904223
                        val n = ((noiseSeed ushr 16) and 0xFFFF) / 32768f - 1f
                        val amp = (0.14f + speedRatio * 0.16f + if (throttleActive) 0.10f else 0f) * engineVol
                        sample += (sawLike * 0.78f + n * grit) * amp

                        // Subtle wind rush at high speed
                        if (windRatio > 0.15f) {
                            sample += n * (windRatio - 0.15f) * 0.08f * engineVol
                        }
                    }

                    // Dual-tone Indian vehicle horn
                    if (hornActive && sfxVol > 0.01f) {
                        phaseHorn1 += 2.0 * PI * 412.0 * invSr
                        phaseHorn2 += 2.0 * PI * 518.0 * invSr
                        if (phaseHorn1 > 2.0 * PI) phaseHorn1 -= 2.0 * PI
                        if (phaseHorn2 > 2.0 * PI) phaseHorn2 -= 2.0 * PI
                        val h1 = if (sin(phaseHorn1) > 0) 0.35f else -0.35f
                        val h2 = if (sin(phaseHorn2) > 0) 0.35f else -0.35f
                        sample += (h1 * 0.6f + h2 * 0.4f) * 0.45f * sfxVol
                    }

                    // Crash thud
                    if (crashTimer > 0f) {
                        crashTimer -= invSr
                        noiseSeed = noiseSeed * 1664525 + 1013904223
                        val n = ((noiseSeed ushr 16) and 0xFFFF) / 32768f - 1f
                        sample += n * crashTimer.coerceIn(0f, 0.3f) * 1.9f * sfxVol
                    }

                    // Checkpoint / coin chime
                    if (chimeTimer > 0f) {
                        chimeTimer -= invSr
                        phaseChime += 2.0 * PI * chimePitch * invSr
                        sample += sin(phaseChime).toFloat() * (chimeTimer * 2.2f).coerceIn(0f, 0.55f) * sfxVol
                    }

                    // Mission complete arpeggio fanfare
                    if (fanfareTimer > 0f) {
                        fanfareTimer -= invSr
                        val f = when {
                            fanfareTimer > 0.54f -> 523.25f
                            fanfareTimer > 0.36f -> 659.25f
                            fanfareTimer > 0.18f -> 783.99f
                            else -> 1046.50f
                        }
                        phaseChime += 2.0 * PI * f * invSr
                        sample += sin(phaseChime).toFloat() * 0.42f * sfxVol
                    }

                    // Jump whoosh
                    if (jumpTimer > 0f) {
                        jumpTimer -= invSr
                        val jf = 180f + (0.14f - jumpTimer) * 1400f
                        phaseChime += 2.0 * PI * jf * invSr
                        sample += sin(phaseChime).toFloat() * jumpTimer * 1.4f * sfxVol
                    }

                    // Crisp UI click
                    if (uiClickTimer > 0f) {
                        uiClickTimer -= invSr
                        phaseChime += 2.0 * PI * 860.0 * invSr
                        sample += sin(phaseChime).toFloat() * uiClickTimer * 4.5f * sfxVol
                    }

                    val finalS = (sample * masterVol).coerceIn(-0.98f, 0.98f)
                    buffer[i] = (finalS * 32767f).toInt().toShort()
                }

                runCatching { audioTrack.write(buffer, 0, chunkSize) }
            }

            runCatching {
                audioTrack.stop()
                audioTrack.release()
            }
            track = null
        }, "IBL3D-Audio").apply {
            isDaemon = true
            start()
        }
    }

    fun release() {
        running = false
        thread?.interrupt()
        thread = null
    }
}
