package com.shankuai.ime

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset pure Kotlin 8-bit chiptune foley synthesizer using Android [AudioTrack].
 * Every sound is short (40ms-420ms) and generated asynchronously off the UI thread.
 */
object ChipAudio {

    private const val SAMPLE_RATE = 22050
    private val PENTATONIC = floatArrayOf(523.25f, 587.33f, 659.25f, 783.99f, 880.00f, 1046.50f)

    @Volatile
    var enabled: Boolean = true

    fun playJump() = playAsync(buildSweep(260f, 560f, 0.085f, wave = Wave.SQUARE, vol = 0.20f))

    fun playDash() = playAsync(buildNoiseSwoosh(0.11f, vol = 0.22f))

    fun playSpring() = playAsync(buildSweep(220f, 760f, 0.14f, wave = Wave.TRIANGLE, vol = 0.28f))

    fun playStrawberry(streakCount: Int) {
        val baseFreq = PENTATONIC[(streakCount - 1).coerceAtLeast(0) % PENTATONIC.size]
        val a = buildTone(baseFreq, 0.065f, wave = Wave.SQUARE, vol = 0.22f)
        val b = buildTone(baseFreq * 1.25f, 0.11f, wave = Wave.SQUARE, vol = 0.22f)
        playAsync(a + b)
    }

    fun playCrystalHit() = playAsync(buildTone(987.77f, 0.045f, wave = Wave.TRIANGLE, vol = 0.24f))

    fun playCrystalShatter() {
        val a = buildTone(783.99f, 0.05f, wave = Wave.SQUARE, vol = 0.20f)
        val b = buildTone(1046.50f, 0.06f, wave = Wave.SQUARE, vol = 0.20f)
        val c = buildNoiseSwoosh(0.08f, vol = 0.16f)
        playAsync(a + b + c)
    }

    fun playHurt() = playAsync(buildSweep(320f, 110f, 0.16f, wave = Wave.SQUARE, vol = 0.22f))

    fun playCrumble() = playAsync(buildNoiseSwoosh(0.09f, vol = 0.18f))

    fun playSummitFanfare() {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
        val out = ArrayList<Short>()
        notes.forEachIndexed { idx, freq ->
            val dur = if (idx == notes.lastIndex) 0.24f else 0.09f
            buildTone(freq, dur, wave = Wave.SQUARE, vol = 0.22f).forEach { out.add(it) }
        }
        playAsync(out.toShortArray())
    }

    private enum class Wave { SQUARE, TRIANGLE, SINE }

    private fun buildTone(freq: Float, durSec: Float, wave: Wave, vol: Float): ShortArray {
        val n = (SAMPLE_RATE * durSec).toInt().coerceAtLeast(1)
        val buf = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 9f).coerceIn(0f, 1f)
            val phase = (freq * t) % 1f
            val raw = when (wave) {
                Wave.SQUARE -> if (phase < 0.5f) 1f else -1f
                Wave.TRIANGLE -> 1f - 4f * kotlin.math.abs(phase - 0.5f)
                Wave.SINE -> sin(2.0 * PI * phase).toFloat()
            }
            buf[i] = (raw * env * vol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return buf
    }

    private fun buildSweep(fStart: Float, fEnd: Float, durSec: Float, wave: Wave, vol: Float): ShortArray {
        val n = (SAMPLE_RATE * durSec).toInt().coerceAtLeast(1)
        val buf = ShortArray(n)
        var phase = 0f
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * u
            phase = (phase + freq / SAMPLE_RATE) % 1f
            val env = (1f - u).coerceIn(0f, 1f)
            val raw = when (wave) {
                Wave.SQUARE -> if (phase < 0.5f) 1f else -1f
                Wave.TRIANGLE -> 1f - 4f * kotlin.math.abs(phase - 0.5f)
                Wave.SINE -> sin(2.0 * PI * phase).toFloat()
            }
            buf[i] = (raw * env * vol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return buf
    }

    private fun buildNoiseSwoosh(durSec: Float, vol: Float): ShortArray {
        val n = (SAMPLE_RATE * durSec).toInt().coerceAtLeast(1)
        val buf = ShortArray(n)
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val env = (1f - u) * (1f - u)
            val raw = Random.nextFloat() * 2f - 1f
            buf[i] = (raw * env * vol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return buf
    }

    private fun playAsync(samples: ShortArray) {
        if (!enabled || samples.isEmpty()) return
        Thread {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((samples.size * 1000L / SAMPLE_RATE) + 40L)
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }.start()
    }
}
