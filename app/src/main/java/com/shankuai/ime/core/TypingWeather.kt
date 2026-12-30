package com.shankuai.ime.core

/**
 * Pure Kotlin state & particle physics for the living pixel weather window behind the keys.
 * Reacts to typing pace, repeated backspaces, and late-night hours with full-width
 * depth-layered particles and frosted-keycap transparency helpers.
 */
object TypingWeather {

    enum class Mode {
        SNOW,
        FLOW,
        CLOUD,
        NIGHT_LAMP
    }

    enum class Intensity(val prefValue: String, val label: String) {
        OFF("off", "关闭"),
        SOFT("soft", "柔和"),
        VIVID("vivid", "明显");

        companion object {
            fun fromPref(raw: String?): Intensity =
                values().firstOrNull { it.prefValue == raw } ?: SOFT
        }
    }

    data class Particle(
        val x: Float, // normalized 0..1
        val y: Float, // normalized 0..1
        val vx: Float,
        val vy: Float,
        val life: Float, // 0..1
        val kind: Mode,
        val depth: Float = 1f, // 0.55 (far) .. 1.35 (near)
        val phase: Float = 0f
    )

    class Controller {
        private val typeTimestamps = ArrayDeque<Long>()
        private val bkspTimestamps = ArrayDeque<Long>()

        fun recordType(nowMs: Long, chars: Int = 1) {
            val n = chars.coerceIn(1, 6)
            repeat(n) { typeTimestamps.addLast(nowMs) }
            prune(nowMs)
        }

        fun recordBackspace(nowMs: Long) {
            bkspTimestamps.addLast(nowMs)
            prune(nowMs)
        }

        fun resolveMode(nowMs: Long, hourOfDay: Int): Mode {
            prune(nowMs)
            return when {
                bkspTimestamps.size >= 3 -> Mode.CLOUD
                typeTimestamps.size >= 10 -> Mode.FLOW
                hourOfDay in 0..5 -> Mode.NIGHT_LAMP
                else -> Mode.SNOW
            }
        }

        fun recentTypes(nowMs: Long): Int {
            prune(nowMs)
            return typeTimestamps.size
        }

        fun reset() {
            typeTimestamps.clear()
            bkspTimestamps.clear()
        }

        private fun prune(nowMs: Long) {
            while (typeTimestamps.isNotEmpty() && nowMs - typeTimestamps.first() > 8_000L) {
                typeTimestamps.removeFirst()
            }
            while (bkspTimestamps.isNotEmpty() && nowMs - bkspTimestamps.first() > 2_500L) {
                bkspTimestamps.removeFirst()
            }
        }
    }

    /** Returns the frosted keycap face alpha (0..255) so weather shines gently through keys. */
    fun keyAlphaForIntensity(intensity: Intensity): Int = when (intensity) {
        Intensity.OFF -> 255
        Intensity.SOFT -> 218 // ~85% frosted paper
        Intensity.VIVID -> 196 // ~77% clear glass paper
    }

    /** Returns the visual opacity multiplier for weather layers & particles. */
    fun effectScaleForIntensity(intensity: Intensity): Float = when (intensity) {
        Intensity.OFF -> 0f
        Intensity.SOFT -> 0.85f
        Intensity.VIVID -> 1.15f
    }

    fun stepParticles(
        particles: List<Particle>,
        dtSec: Float,
        maxParticles: Int = 36
    ): List<Particle> {
        val dt = dtSec.coerceIn(0f, 0.1f)
        val out = ArrayList<Particle>(particles.size.coerceAtMost(maxParticles))
        for (p in particles) {
            val nextLife = p.life - dt * (if (p.kind == Mode.CLOUD) 0.55f else 0.30f)
            val nx = p.x + p.vx * dt
            val ny = p.y + p.vy * dt
            if (nextLife > 0f && nx in -0.12f..1.12f && ny in -0.12f..1.12f) {
                out.add(p.copy(x = nx, y = ny, life = nextLife))
                if (out.size >= maxParticles) break
            }
        }
        return out
    }

    fun spawnParticle(mode: Mode, seed: Float): Particle {
        val r = seed.coerceIn(0f, 1f)
        val depth = 0.6f + ((r * 7.31f) % 1f) * 0.75f
        val phase = r * 6.283185f
        return when (mode) {
            Mode.FLOW -> Particle(
                x = -0.04f,
                y = 0.06f + r * 0.86f,
                vx = (0.58f + r * 0.30f) * depth,
                vy = 0.08f,
                life = 1f,
                kind = Mode.FLOW,
                depth = depth,
                phase = phase
            )
            // Full-width gentle diagonal rain (previously trapped in left 0.04..0.26 strip)
            Mode.CLOUD -> Particle(
                x = r,
                y = -0.06f,
                vx = -0.10f * depth,
                vy = (0.72f + (r % 0.25f)) * depth,
                life = 1f,
                kind = Mode.CLOUD,
                depth = depth,
                phase = phase
            )
            Mode.NIGHT_LAMP -> Particle(
                x = (r * 0.72f).coerceIn(0.02f, 0.74f),
                y = 0.06f + ((r * 3.17f) % 1f) * 0.80f,
                vx = 0f,
                vy = 0.015f * depth,
                life = 1f,
                kind = Mode.NIGHT_LAMP,
                depth = depth,
                phase = phase
            )
            Mode.SNOW -> Particle(
                x = r,
                y = -0.05f,
                vx = (r - 0.5f) * 0.08f * depth,
                vy = (0.16f + (r % 0.14f)) * depth,
                life = 1f,
                kind = Mode.SNOW,
                depth = depth,
                phase = phase
            )
        }
    }
}
