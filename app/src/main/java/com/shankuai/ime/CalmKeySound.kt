package com.shankuai.ime

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency keystroke sound engine backed by Android [SoundPool].
 * Pre-renders tiny mono PCM WAV samples once on a background thread into cacheDir
 * and tracks decode completion via [SoundPool.OnLoadCompleteListener] so key taps
 * stay thread-safe and never allocate threads or use AudioTrack directly.
 */
class CalmKeySound(context: Context) {

    private val appContext = context.applicationContext
    @Volatile
    private var pool: SoundPool? = null
    private val sampleIds = ConcurrentHashMap<String, Int>()
    private val readyIds = ConcurrentHashMap.newKeySet<Int>()
    private val released = AtomicBoolean(false)

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val sp = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        sp.setOnLoadCompleteListener { _, sampleId, status ->
            if (!released.get() && status == 0) {
                readyIds.add(sampleId)
            }
        }
        pool = sp
        Thread {
            if (released.get()) return@Thread
            try {
                val dir = File(appContext.cacheDir, "calm_sounds").apply { mkdirs() }
                val specs = mapOf(
                    Prefs.SOUND_PAPER to writeWav(dir, "paper.wav", genPaper()),
                    Prefs.SOUND_WOOD to writeWav(dir, "wood.wav", genWood()),
                    Prefs.SOUND_SWITCH to writeWav(dir, "switch.wav", genSwitch()),
                    KEY_TAIL to writeWav(dir, "tail.wav", genTail())
                )
                if (released.get()) return@Thread
                specs.forEach { (key, file) ->
                    val id = sp.load(file.absolutePath, 1)
                    if (id > 0) sampleIds[key] = id
                }
            } catch (_: Throwable) {
                readyIds.clear()
            }
        }.apply {
            name = "shankuai-soundpool-init"
            isDaemon = true
            start()
        }
    }

    fun playKey(style: String) {
        if (released.get() || style == Prefs.SOUND_QUIET) return
        val id = sampleIds[style] ?: return
        if (!readyIds.contains(id)) return
        val vol = when (style) {
            Prefs.SOUND_PAPER -> 0.28f
            Prefs.SOUND_WOOD -> 0.34f
            Prefs.SOUND_SWITCH -> 0.24f
            else -> 0.25f
        }
        pool?.play(id, vol, vol, 1, 0, 0.96f + Random.nextFloat() * 0.08f)
    }

    fun playTail(style: String) {
        if (released.get() || style == Prefs.SOUND_QUIET) return
        val id = sampleIds[KEY_TAIL] ?: return
        if (!readyIds.contains(id)) return
        pool?.play(id, 0.26f, 0.26f, 1, 0, 1.0f)
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        readyIds.clear()
        sampleIds.clear()
        pool?.release()
        pool = null
    }

    private fun genPaper(): ShortArray {
        val sr = SAMPLE_RATE
        val n = (sr * 0.022).toInt()
        val out = ShortArray(n)
        var prev = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val env = sin(t * PI) * exp(-t * 4.5)
            val noise = (Random.nextDouble() * 2.0 - 1.0)
            prev = prev * 0.72 + noise * 0.28
            out[i] = (prev * env * 18000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun genWood(): ShortArray {
        val sr = SAMPLE_RATE
        val n = (sr * 0.032).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val env = exp(-t * 145.0)
            val wave = sin(2.0 * PI * 360.0 * t) * 0.7 + sin(2.0 * PI * 540.0 * t) * 0.3
            out[i] = (wave * env * 16500).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun genSwitch(): ShortArray {
        val sr = SAMPLE_RATE
        val n = (sr * 0.016).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val env = exp(-t * 320.0)
            val wave = sin(2.0 * PI * 980.0 * t) * 0.6 + sin(2.0 * PI * 1960.0 * t) * 0.4
            out[i] = (wave * env * 17500).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun genTail(): ShortArray {
        val sr = SAMPLE_RATE
        val n = (sr * 0.075).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val env = exp(-t * 55.0)
            val wave = sin(2.0 * PI * 523.25 * t) * 0.55 + sin(2.0 * PI * 659.25 * t) * 0.45
            out[i] = (wave * env * 12000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun writeWav(dir: File, name: String, pcm: ShortArray): File {
        val file = File(dir, name)
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }
        val body = ByteArrayOutputStream(dataBytes)
        val buf = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) buf.putShort(s)
        body.write(buf.array())
        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(body.toByteArray())
        }
        return file
    }

    companion object {
        private const val SAMPLE_RATE = 22050
        private const val KEY_TAIL = "__tail__"
    }
}
