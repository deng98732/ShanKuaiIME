package com.shankuai.ime.core

/**
 * Pure Kotlin state & particle physics for the living pixel weather window behind the keys.
 * Reacts subtly to typing pace, repeated backspaces, and late-night hours without obscuring keys.
 */
object TypingWeather {

    enum class Mode {
        SNOW,
        FLOW,
        CLOUD,
        NIGHT_LAMP
    }

    data class Particle(
        val x: Float, // normalized 0..1
        val y: Float, // normalized 0..1
        val vx: Float,
        val vy: Float,
        val life: Float, // 0..1
        val kind: Mode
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

    fun stepParticles(
        particles: List<Particle>,
        dtSec: Float,
        maxParticles: Int = 24
    ): List<Particle> {
        val dt = dtSec.coerceIn(0f, 0.1f)
        val out = ArrayList<Particle>(particles.size.coerceAtMost(maxParticles))
        for (p in particles) {
            val nextLife = p.life - dt * 0.42f
            val nx = p.x + p.vx * dt
            val ny = p.y + p.vy * dt
            if (nextLife > 0f && nx in -0.1f..1.1f && ny in -0.1f..1.1f) {
                out.add(p.copy(x = nx, y = ny, life = nextLife))
                if (out.size >= maxParticles) break
            }
        }
        return out
    }

    fun spawnParticle(mode: Mode, seed: Float): Particle {
        val r = seed.coerceIn(0f, 1f)
        return when (mode) {
            Mode.FLOW -> Particle(
                x = -0.02f,
                y = 0.08f + r * 0.78f,
                vx = 0.68f + r * 0.35f,
                vy = 0.12f,
                life = 1f,
                kind = Mode.FLOW
            )
            Mode.CLOUD -> Particle(
                x = 0.04f + r * 0.22f,
                y = 0.08f,
                vx = 0.02f,
                vy = 0.52f + r * 0.18f,
                life = 0.9f,
                kind = Mode.CLOUD
            )
            Mode.NIGHT_LAMP, Mode.SNOW -> Particle(
                x = r,
                y = -0.02f,
                vx = (r - 0.5f) * 0.06f,
                vy = 0.18f + r * 0.08f,
                life = 1f,
                kind = Mode.SNOW
            )
        }
    }
}
