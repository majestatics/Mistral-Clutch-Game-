package com.majestatics.clutchgame.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Random
import kotlin.math.sin

/**
 * Procedural engine sound synthesizer — no external audio assets.
 *
 * A writer thread streams 16-bit PCM into an [AudioTrack]. The engine note is built
 * from a firing-frequency fundamental, harmonics, a low rumble and exhaust noise;
 * pitch follows rpm and the note gets rougher under clutch load. One-shot effects:
 * stall cough, starter crank and UI click.
 *
 * [stop] halts audio and releases the track (call when the app is backgrounded or
 * the screen is locked); [start] recreates everything. Safe to call repeatedly.
 */
class EngineAudio {

    companion object {
        private const val SAMPLE_RATE = 22050
        private const val BUFFER_SAMPLES = 1024
        private const val TWO_PI = 2.0 * Math.PI
    }

    @Volatile private var rpm = 900f
    @Volatile private var throttle = 0f
    @Volatile private var stalled = false
    @Volatile private var load = 0f
    @Volatile private var muted = false
    @Volatile private var stallTimer = 0f
    @Volatile private var starterTimer = 0f
    @Volatile private var clickTimer = 0f
    @Volatile private var running = false

    private val random = Random()
    private var audioTrack: AudioTrack? = null
    private var writer: Thread? = null

    fun start() {
        if (running) return
        val minBuffer = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer, SAMPLE_RATE * 2))
            .build()
        running = true
        audioTrack?.play()
        writer = Thread({ writeLoop() }, "engine-audio").also { it.start() }
    }

    /** Called every frame with the latest simulation telemetry. */
    fun update(rpm: Float, throttle: Float, stalled: Boolean, load: Float = 0f) {
        this.rpm = rpm
        this.throttle = throttle
        this.stalled = stalled
        this.load = load.coerceIn(0f, 1f)
    }

    fun playStall() {
        stallTimer = 0.9f
    }

    fun playStarter() {
        starterTimer = 0.7f
    }

    fun playClick() {
        clickTimer = 0.12f
    }

    fun setMuted(value: Boolean) {
        muted = value
    }

    /** Stops playback and releases the audio track (screen lock / background). */
    fun stop() {
        running = false
        try {
            writer?.join(500)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        writer = null
        audioTrack?.let {
            it.stop()
            it.release()
        }
        audioTrack = null
    }

    fun release() = stop()

    private fun writeLoop() {
        val track = audioTrack ?: return
        val pcm = ShortArray(BUFFER_SAMPLES)
        val bufferSeconds = BUFFER_SAMPLES.toFloat() / SAMPLE_RATE
        var phase = 0.0
        var sampleIndex = 0L
        while (running) {
            stallTimer = (stallTimer - bufferSeconds).coerceAtLeast(0f)
            starterTimer = (starterTimer - bufferSeconds).coerceAtLeast(0f)
            clickTimer = (clickTimer - bufferSeconds).coerceAtLeast(0f)
            for (i in 0 until BUFFER_SAMPLES) {
                val t = sampleIndex.toDouble() / SAMPLE_RATE
                // 4-cylinder firing frequency, with a little rpm jitter for realism.
                val firingFreq = ((rpm / 60f) * 2f).coerceIn(20f, 300f).toDouble()
                val jitter = 1.0 + (random.nextDouble() - 0.5) * 0.015
                phase += TWO_PI * firingFreq * jitter / SAMPLE_RATE

                // Fundamental + harmonics + low rumble + exhaust noise.
                var sample = sin(phase) * 0.50 +
                    sin(phase * 2.0) * 0.28 +
                    sin(phase * 3.0) * 0.16 +
                    sin(phase * 4.0) * 0.07 +
                    sin(phase * 0.5) * 0.20 +
                    sin(phase * 0.25) * 0.12
                sample += (random.nextDouble() * 2.0 - 1.0) * 0.05

                val amplitude = if (stalled) 0.04 else 0.14 + throttle * 0.30
                // Clutch load drags the note down and makes it rougher.
                val loadFactor = 1.0 - load * 0.30
                sample *= amplitude * loadFactor

                if (stalled) {
                    sample *= if (sin(t * 2.0 * Math.PI * 11.0) > 0.0) 1.0 else 0.15
                }
                if (stallTimer > 0f) {
                    val envelope = stallTimer / 0.9f
                    val cough = if (sin(t * 2.0 * Math.PI * 13.0) > 0.2) 1.0 else 0.2
                    sample += (random.nextDouble() * 2.0 - 1.0) * 0.5 * cough * envelope
                }
                if (starterTimer > 0f) {
                    val envelope = starterTimer / 0.7f
                    val crank = if (sin(t * 2.0 * Math.PI * 9.0) > 0.0) 1.0 else 0.1
                    sample += sin(t * 2.0 * Math.PI * 48.0) * 0.35 * crank * envelope
                }
                if (clickTimer > 0f) {
                    sample += sin(t * 2.0 * Math.PI * 2000.0) * 0.4 * (clickTimer / 0.12f)
                }
                if (muted) sample = 0.0
                pcm[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                sampleIndex++
            }
            track.write(pcm, 0, BUFFER_SAMPLES)
        }
    }
}
