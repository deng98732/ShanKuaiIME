package com.shankuai.ime.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure Kotlin state & physics for the living floor-to-ceiling glass weather window
 * behind the frosted keys.
 *
 * Models three distinct depth layers:
 * 1. Outside atmosphere (sky wash, bokeh lights, rain streaks, seasonal snow/petals/leaves, wind ribbons)
 * 2. Glass surface medium (clinging beads, gravity stick-slip sliding drops, merging, wet meandering trails, fog clear marks)
 * 3. Indoor warmth (subtle lamp reflection & breathing glow handled in renderer)
 *
 * Zero Android dependencies, strictly bounded entity counts, deterministic-friendly RNG.
 */
object TypingWeather {

    enum class Mode {
        SNOW,
        FLOW,
        CLOUD,
        NIGHT_LAMP
    }

    enum class Season(val label: String) {
        SPRING("春"),
        SUMMER("夏"),
        AUTUMN("秋"),
        WINTER("冬");

        companion object {
            /** Maps calendar month (1..12) to offline season. */
            fun fromMonth(month1To12: Int): Season = when (month1To12) {
                3, 4, 5 -> SPRING
                6, 7, 8 -> SUMMER
                9, 10, 11 -> AUTUMN
                else -> WINTER
            }
        }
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
        val depth: Float = 1f, // 0.45 (far) .. 1.45 (near)
        val phase: Float = 0f,
        val rotation: Float = 0f,
        val spin: Float = 0f
    )

    data class GlassDroplet(
        val id: Int,
        val x: Float, // normalized 0..1
        val y: Float, // normalized 0..1
        val radiusDp: Float, // logical dp radius (~0.9 .. 5.6)
        val vx: Float = 0f, // normalized units/sec
        val vy: Float = 0f, // normalized units/sec
        val moving: Boolean = false,
        val wobblePhase: Float = 0f,
        val stickTimer: Float = 2f,
        val lastTrailX: Float = x,
        val lastTrailY: Float = y,
        val isDew: Boolean = false
    ) {
        val mass: Float get() = radiusDp * radiusDp
    }

    data class TrailSegment(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val widthDp: Float,
        val life: Float // 0..1
    )

    data class ClearMark(
        val x: Float, // normalized 0..1
        val y: Float, // normalized 0..1
        val radiusDp: Float
    )

    data class BokehLight(
        val x: Float, // normalized 0..1
        val y: Float, // normalized 0..1
        val radiusDp: Float,
        val phase: Float,
        val hue: Int, // 0 = warm amber, 1 = soft orange, 2 = cool blue-white
        val alpha: Float
    )

    data class BuildingWindow(
        val x: Float, // normalized 0..1
        val y: Float, // normalized 0..1
        val wNorm: Float,
        val hNorm: Float,
        val warm: Boolean,
        val phase: Float,
        val alpha: Float
    )

    data class BuildingSilhouette(
        val x: Float, // normalized 0..1
        val wNorm: Float,
        val topNorm: Float, // 0 = top, 1 = bottom
        val farLayer: Boolean,
        val windows: List<BuildingWindow>
    )

    data class WindRibbon(
        val x: Float, // normalized -0.35 .. 1.35
        val y: Float, // normalized 0.06 .. 0.94
        val lengthNorm: Float,
        val ampDp: Float,
        val speed: Float,
        val phase: Float,
        val depth: Float,
        val alpha: Float
    )

    data class GlassStepOutput(
        val droplets: List<GlassDroplet>,
        val trails: List<TrailSegment>,
        val clearMarks: List<ClearMark>,
        val windGust: Float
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

    /**
     * Stateful glass droplet & trail simulator for the window pane surface.
     * Enforces strict upper bounds so battery & GC churn stay minimal.
     */
    class GlassSimulation(private val rng: Random = Random.Default) {
        private var nextId = 1
        private val droplets = ArrayList<GlassDroplet>(72)
        private val trails = ArrayList<TrailSegment>(280)
        private val clearMarks = ArrayList<ClearMark>(32)
        private var elapsedSec = 0f
        var windGust: Float = 0f
            private set

        fun currentDroplets(): List<GlassDroplet> = droplets
        fun currentTrails(): List<TrailSegment> = trails

        fun pulseGust(amount: Float) {
            if (!amount.isFinite() || amount <= 0f) return
            windGust = (windGust + amount).coerceAtMost(1.5f)
        }

        fun clear() {
            droplets.clear()
            trails.clear()
            clearMarks.clear()
            windGust = 0f
        }

        fun seed(mode: Mode, season: Season, intensity: Intensity) {
            droplets.clear()
            trails.clear()
            clearMarks.clear()
            if (intensity == Intensity.OFF) return

            val vivid = intensity == Intensity.VIVID
            when (mode) {
                Mode.CLOUD -> {
                    // SOFT = 极简微雨, VIVID = 轻柔自然
                    val staticCount = if (vivid) 22 else 12
                    val movingCount = if (vivid) 3 else 2
                    repeat(staticCount) {
                        droplets.add(spawnDroplet(rand(0.03f, 0.97f), rand(0.04f, 0.95f), heavy = false, vivid = vivid))
                    }
                    repeat(movingCount) {
                        droplets.add(spawnDroplet(rand(0.06f, 0.94f), rand(0.04f, 0.65f), heavy = true, vivid = vivid))
                    }
                }
                Mode.NIGHT_LAMP -> {
                    val count = if (vivid) 12 else 7
                    repeat(count) {
                        droplets.add(
                            spawnDroplet(
                                x = rand(0.04f, 0.96f),
                                y = rand(0.60f, 0.95f),
                                heavy = false,
                                radiusDp = rand(0.8f, 1.6f),
                                isDew = true,
                                vivid = vivid
                            )
                        )
                    }
                }
                Mode.FLOW -> {
                    val count = if (vivid) 12 else 7
                    repeat(count) {
                        droplets.add(
                            spawnDroplet(
                                x = rand(0.04f, 0.96f),
                                y = rand(0.10f, 0.92f),
                                heavy = false,
                                radiusDp = rand(0.85f, 1.7f),
                                isDew = true,
                                vivid = vivid
                            )
                        )
                    }
                }
                Mode.SNOW -> {
                    when (season) {
                        Season.WINTER -> {
                            val count = if (vivid) 10 else 6
                            repeat(count) {
                                droplets.add(
                                    spawnDroplet(
                                        rand(0.04f, 0.96f),
                                        rand(0.24f, 0.94f),
                                        heavy = false,
                                        radiusDp = rand(0.8f, 1.5f),
                                        isDew = true,
                                        vivid = vivid
                                    )
                                )
                            }
                        }
                        Season.SPRING -> {
                            val count = if (vivid) 9 else 5
                            repeat(count) {
                                droplets.add(
                                    spawnDroplet(
                                        rand(0.05f, 0.95f),
                                        rand(0.60f, 0.94f),
                                        heavy = false,
                                        radiusDp = rand(0.8f, 1.5f),
                                        isDew = true,
                                        vivid = vivid
                                    )
                                )
                            }
                        }
                        Season.SUMMER -> {
                            val count = if (vivid) 7 else 4
                            repeat(count) {
                                droplets.add(
                                    spawnDroplet(
                                        rand(0.06f, 0.94f),
                                        rand(0.12f, 0.90f),
                                        heavy = false,
                                        radiusDp = rand(1.0f, 1.9f),
                                        isDew = true,
                                        vivid = vivid
                                    )
                                )
                            }
                        }
                        Season.AUTUMN -> {
                            val count = if (vivid) 5 else 3
                            repeat(count) {
                                droplets.add(
                                    spawnDroplet(
                                        rand(0.06f, 0.94f),
                                        rand(0.64f, 0.94f),
                                        heavy = false,
                                        radiusDp = rand(0.8f, 1.4f),
                                        isDew = true,
                                        vivid = vivid
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        fun step(
            mode: Mode,
            season: Season,
            intensity: Intensity,
            dtSec: Float,
            allowFogMarks: Boolean = true
        ): GlassStepOutput {
            val dt = dtSec.coerceIn(0f, 0.08f)
            elapsedSec += dt
            windGust = max(0f, windGust - dt * 1.1f)
            clearMarks.clear()

            if (intensity == Intensity.OFF) {
                droplets.clear()
                trails.clear()
                return GlassStepOutput(droplets, trails, clearMarks, windGust)
            }

            val vivid = intensity == Intensity.VIVID
            val maxDrops = if (mode == Mode.CLOUD) (if (vivid) 30 else 16) else 14
            val maxTrails = if (vivid) 160 else 90
            val speedScale = if (vivid) 0.48f else 0.32f
            val maxMergeR = if (vivid) 3.45f else 2.75f
            val trailDecay = if (vivid) 0.19f else 0.28f

            // Periodically land delicate fresh rain drops on glass during rainy mode
            if (mode == Mode.CLOUD && droplets.size < maxDrops) {
                val spawnRate = if (vivid) 1.05f else 0.45f
                if (rng.nextFloat() < dt * spawnRate) {
                    droplets.add(
                        spawnDroplet(
                            x = rand(0.03f, 0.97f),
                            y = rand(0.03f, 0.86f),
                            heavy = rng.nextFloat() < 0.15f,
                            vivid = vivid
                        )
                    )
                }
            }

            // Update droplets
            var i = droplets.size - 1
            while (i >= 0) {
                val d = droplets[i]
                var nx = d.x
                var ny = d.y
                var nvx = d.vx
                var nvy = d.vy
                var nr = d.radiusDp
                var nMoving = d.moving
                var nStick = d.stickTimer
                var nLastX = d.lastTrailX
                var nLastY = d.lastTrailY

                when (mode) {
                    Mode.CLOUD -> {
                        val releaseThreshold = if (vivid) 2.0f else 1.62f
                        if (!nMoving) {
                            nStick -= dt
                            if (nStick <= 0f && nr >= releaseThreshold) {
                                nMoving = true
                                nvy = rand(0.024f, 0.052f) * speedScale
                            } else if (nStick <= 0f) {
                                nStick = rand(5.0f, 11.5f)
                            }
                        }

                        if (nMoving) {
                            // Calm stick-slip hesitation + gentle gravity glide
                            val slip = 0.42f + 0.58f * max(0f, sin(elapsedSec * 2.4f + d.wobblePhase))
                            val massFactor = ((nr - 1.1f) / 2.2f).coerceIn(0.35f, 1.85f)
                            val targetVy = (0.055f + massFactor * 0.16f) * speedScale * slip
                            nvy += (targetVy - nvy) * min(1f, dt * 3.2f)
                            nvx = sin(ny * 12f + d.wobblePhase) * 0.015f - windGust * 0.042f
                            val prevX = nx
                            val prevY = ny
                            nx = (nx + nvx * dt).coerceIn(0.02f, 0.98f)
                            ny += nvy * dt

                            if (allowFogMarks) {
                                clearMarks.add(ClearMark(nx, ny, nr * 1.9f))
                            }

                            val dist = hypot(nx - nLastX, ny - nLastY)
                            if (dist >= 0.014f) {
                                trails.add(
                                    TrailSegment(
                                        x1 = nLastX,
                                        y1 = nLastY,
                                        x2 = nx,
                                        y2 = ny,
                                        widthDp = max(if (vivid) 0.60f else 0.50f, nr * if (vivid) 0.50f else 0.42f),
                                        life = 1f
                                    )
                                )
                                nLastX = nx
                                nLastY = ny
                                if (droplets.size < maxDrops + 4 && nr > 2.2f && rng.nextFloat() < 0.12f) {
                                    droplets.add(
                                        spawnDroplet(
                                            x = prevX,
                                            y = prevY,
                                            heavy = false,
                                            radiusDp = rand(0.75f, 1.15f),
                                            vivid = vivid
                                        )
                                    )
                                    nr = max(1.65f, nr - 0.03f)
                                }
                            }
                        }

                        if (ny > 1.07f) {
                            droplets.removeAt(i)
                            i--
                            continue
                        }
                    }

                    Mode.FLOW -> {
                        // Strong typing gusts subtly tremble & push glass beads laterally
                        val gustPush = 0.018f + windGust * 0.14f
                        nx += gustPush * dt * (0.28f + 0.18f * sin(elapsedSec * 4.2f + d.wobblePhase))
                        ny += sin(elapsedSec * 8.5f + d.wobblePhase) * 0.012f * dt
                        if (nx > 1.03f) nx = -0.02f
                        nLastX = nx
                        nLastY = ny
                    }

                    Mode.NIGHT_LAMP, Mode.SNOW -> {
                        val humidMode = mode == Mode.NIGHT_LAMP || season == Season.WINTER
                        if (humidMode) {
                            if (!nMoving && d.isDew && rng.nextFloat() < dt * 0.035f) {
                                nMoving = true
                                nvy = rand(0.028f, 0.062f)
                            }
                            if (nMoving) {
                                ny += nvy * dt
                                nx = (nx + sin(ny * 14f + d.wobblePhase) * 0.008f * dt).coerceIn(0.02f, 0.98f)
                                if (allowFogMarks) {
                                    clearMarks.add(ClearMark(nx, ny, nr * 1.9f))
                                }
                                if (hypot(nx - nLastX, ny - nLastY) >= 0.014f) {
                                    trails.add(
                                        TrailSegment(
                                            x1 = nLastX,
                                            y1 = nLastY,
                                            x2 = nx,
                                            y2 = ny,
                                            widthDp = max(0.7f, nr * 0.52f),
                                            life = 0.85f
                                        )
                                    )
                                    nLastX = nx
                                    nLastY = ny
                                }
                                if (ny > 1.06f) {
                                    ny = rand(0.50f, 0.72f)
                                    nx = rand(0.05f, 0.95f)
                                    nMoving = false
                                    nvy = 0f
                                    nLastX = nx
                                    nLastY = ny
                                }
                            }
                        }
                    }
                }

                droplets[i] = d.copy(
                    x = nx,
                    y = ny,
                    vx = nvx,
                    vy = nvy,
                    radiusDp = nr,
                    moving = nMoving,
                    stickTimer = nStick,
                    lastTrailX = nLastX,
                    lastTrailY = nLastY
                )
                i--
            }

            // Coalescence pass in rainy mode: sliding drops absorb nearby smaller drops
            if (mode == Mode.CLOUD && droplets.size > 1) {
                var a = droplets.size - 1
                while (a >= 0) {
                    if (a >= droplets.size) { a--; continue }
                    val da = droplets[a]
                    if (!da.moving) { a--; continue }
                    var cur = da
                    var b = droplets.size - 1
                    while (b >= 0) {
                        if (b == a || b >= droplets.size) { b--; continue }
                        val db = droplets[b]
                        // Approximate normalized hit radius from logical dp assuming ~360x260 phone panel
                        val hitDist = ((cur.radiusDp + db.radiusDp) / 280f) * 1.15f
                        if (hypot(cur.x - db.x, cur.y - db.y) < hitDist) {
                            val totalMass = cur.mass + db.mass
                            val mergedR = min(maxMergeR, sqrt(cur.radiusDp * cur.radiusDp + db.radiusDp * db.radiusDp * 0.80f))
                            cur = cur.copy(
                                x = (cur.x * cur.mass + db.x * db.mass) / totalMass,
                                y = (cur.y * cur.mass + db.y * db.mass) / totalMass,
                                radiusDp = mergedR,
                                vy = min(0.28f * speedScale, cur.vy + 0.025f * speedScale)
                            )
                            droplets.removeAt(b)
                            if (b < a) a--
                        }
                        b--
                    }
                    if (a in droplets.indices) droplets[a] = cur
                    a--
                }
            }

            // Decay & cap wet trails
            var t = trails.size - 1
            while (t >= 0) {
                val seg = trails[t]
                val nextLife = seg.life - dt * trailDecay
                if (nextLife <= 0f) {
                    trails.removeAt(t)
                } else {
                    trails[t] = seg.copy(life = nextLife)
                }
                t--
            }
            if (trails.size > maxTrails) {
                trails.subList(0, trails.size - maxTrails).clear()
            }

            return GlassStepOutput(droplets, trails, clearMarks, windGust)
        }

        fun addManualDrop(xNorm: Float, yNorm: Float, radiusDp: Float = 3.2f, moving: Boolean = true) {
            if (droplets.size >= 80) droplets.removeAt(0)
            droplets.add(
                spawnDroplet(
                    x = xNorm.coerceIn(0.02f, 0.98f),
                    y = yNorm.coerceIn(0.02f, 0.96f),
                    heavy = moving,
                    radiusDp = radiusDp.coerceIn(0.9f, 5.4f)
                )
            )
        }

        private fun spawnDroplet(
            x: Float,
            y: Float,
            heavy: Boolean,
            vivid: Boolean = true,
            radiusDp: Float = if (heavy) {
                if (vivid) rand(2.05f, 2.95f) else rand(1.65f, 2.35f)
            } else {
                if (vivid) rand(0.85f, 1.70f) else rand(0.70f, 1.35f)
            },
            isDew: Boolean = false
        ): GlassDroplet = GlassDroplet(
            id = nextId++,
            x = x,
            y = y,
            radiusDp = radiusDp,
            vy = if (heavy) rand(0.022f, 0.048f) * (if (vivid) 0.48f else 0.32f) else 0f,
            moving = heavy,
            wobblePhase = rand(0f, (2.0 * PI).toFloat()),
            stickTimer = if (heavy) rand(0.4f, 1.5f) else rand(3.8f, 11.0f),
            lastTrailX = x,
            lastTrailY = y,
            isDew = isDew
        )

        private fun rand(minV: Float, maxV: Float): Float =
            minV + rng.nextFloat() * (maxV - minV)
    }

    fun generateBokehLights(count: Int = 12, seed: Int = 42): List<BokehLight> {
        val rng = Random(seed)
        return List(count.coerceIn(0, 24)) { i ->
            BokehLight(
                x = 0.04f + rng.nextFloat() * 0.92f,
                y = 0.16f + rng.nextFloat() * 0.76f,
                radiusDp = 11f + rng.nextFloat() * 24f,
                phase = rng.nextFloat() * (2.0 * PI).toFloat(),
                hue = i % 3,
                alpha = 0.09f + rng.nextFloat() * 0.18f
            )
        }
    }

    fun generateWindRibbons(count: Int = 10, seed: Int = 7): List<WindRibbon> {
        val rng = Random(seed)
        return List(count.coerceIn(0, 18)) {
            val depth = 0.55f + rng.nextFloat() * 0.75f
            WindRibbon(
                x = -0.25f + rng.nextFloat() * 1.4f,
                y = 0.08f + rng.nextFloat() * 0.84f,
                lengthNorm = (0.16f + rng.nextFloat() * 0.22f) * depth,
                ampDp = (3.5f + rng.nextFloat() * 7.5f) * depth,
                speed = (0.28f + rng.nextFloat() * 0.34f) * depth,
                phase = rng.nextFloat() * (2.0 * PI).toFloat(),
                depth = depth,
                alpha = 0.08f + rng.nextFloat() * 0.16f
            )
        }
    }

    fun generateCitySkyline(seed: Int = 2026): List<BuildingSilhouette> {
        val rng = Random(seed)
        val out = ArrayList<BuildingSilhouette>(12)
        // Far muted skyline layer
        var fx = -0.02f
        while (fx < 1.02f) {
            val bw = 0.085f + rng.nextFloat() * 0.095f
            val top = 0.24f + rng.nextFloat() * 0.30f
            val wins = ArrayList<BuildingWindow>()
            var wy = top + 0.055f
            while (wy < 0.88f) {
                var wx = fx + 0.015f
                while (wx + 0.014f < fx + bw - 0.012f) {
                    if (rng.nextFloat() < 0.32f) {
                        wins.add(
                            BuildingWindow(
                                x = wx,
                                y = wy,
                                wNorm = 0.013f,
                                hNorm = 0.032f,
                                warm = rng.nextFloat() < 0.78f,
                                phase = rng.nextFloat() * (2.0 * PI).toFloat(),
                                alpha = 0.22f + rng.nextFloat() * 0.30f
                            )
                        )
                    }
                    wx += 0.024f
                }
                wy += 0.075f
            }
            out.add(BuildingSilhouette(fx, bw, top, farLayer = true, windows = wins))
            fx += bw - 0.008f + rng.nextFloat() * 0.022f
        }
        // Closer cozy apartment clusters along left & right edges (keeps center airy for reading keys)
        val nearRanges = listOf(-0.02f to 0.26f, 0.74f to 1.04f)
        for ((startX, endX) in nearRanges) {
            var nx = startX
            while (nx < endX) {
                val bw = 0.09f + rng.nextFloat() * 0.08f
                val top = 0.32f + rng.nextFloat() * 0.22f
                val wins = ArrayList<BuildingWindow>()
                var wy = top + 0.06f
                while (wy < 0.90f) {
                    var wx = nx + 0.016f
                    while (wx + 0.020f < nx + bw - 0.014f) {
                        if (rng.nextFloat() < 0.46f) {
                            wins.add(
                                BuildingWindow(
                                    x = wx,
                                    y = wy,
                                    wNorm = 0.018f,
                                    hNorm = 0.044f,
                                    warm = rng.nextFloat() < 0.86f,
                                    phase = rng.nextFloat() * (2.0 * PI).toFloat(),
                                    alpha = 0.36f + rng.nextFloat() * 0.38f
                                )
                            )
                        }
                        wx += 0.032f
                    }
                    wy += 0.095f
                }
                out.add(BuildingSilhouette(nx, bw, top, farLayer = false, windows = wins))
                nx += bw + 0.006f
            }
        }
        return out
    }

    /**
     * Returns the frosted keycap face alpha (0..255).
     * SOFT = 极简微雨 (calm matte frosted), VIVID = 轻柔自然 (gentle translucent glass).
     */
    fun keyAlphaForIntensity(intensity: Intensity): Int = when (intensity) {
        Intensity.OFF -> 255
        Intensity.SOFT -> 214 // ~84% calm matte frosted
        Intensity.VIVID -> 182 // ~71% soft translucent glass
    }

    /** Returns the top candidate bar background alpha (0..255) so the glass window spans edge-to-edge. */
    fun barAlphaForIntensity(intensity: Intensity): Int = when (intensity) {
        Intensity.OFF -> 255
        Intensity.SOFT -> 168 // ~66% quiet frosted bar
        Intensity.VIVID -> 132 // ~52% soft translucent bar
    }

    /** Returns keycap lip alpha (0..255) softened proportionally when glass mode is on. */
    fun lipAlphaForIntensity(intensity: Intensity): Int = when (intensity) {
        Intensity.OFF -> 255
        Intensity.SOFT -> 196
        Intensity.VIVID -> 158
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
            val nextLife = p.life - dt * (if (p.kind == Mode.CLOUD) 0.55f else 0.26f)
            val nx = p.x + p.vx * dt
            val ny = p.y + p.vy * dt
            val nextRot = p.rotation + p.spin * dt
            if (nextLife > 0f && nx in -0.14f..1.14f && ny in -0.14f..1.14f) {
                out.add(p.copy(x = nx, y = ny, life = nextLife, rotation = nextRot))
                if (out.size >= maxParticles) break
            }
        }
        return out
    }

    fun spawnParticle(mode: Mode, seed: Float): Particle {
        val r = seed.coerceIn(0f, 1f)
        val depth = 0.5f + ((r * 7.31f) % 1f) * 0.9f
        val phase = r * (2.0 * PI).toFloat()
        return when (mode) {
            Mode.FLOW -> Particle(
                x = -0.05f,
                y = 0.06f + r * 0.86f,
                vx = (0.48f + r * 0.30f) * depth,
                vy = 0.06f + (r - 0.5f) * 0.05f,
                life = 1f,
                kind = Mode.FLOW,
                depth = depth,
                phase = phase,
                rotation = phase,
                spin = (r - 0.5f) * 4.2f
            )
            // Full-width gentle diagonal rain outside the glass
            Mode.CLOUD -> Particle(
                x = r,
                y = -0.06f,
                vx = -0.11f * depth,
                vy = (0.82f + (r % 0.28f)) * depth,
                life = 1f,
                kind = Mode.CLOUD,
                depth = depth,
                phase = phase
            )
            Mode.NIGHT_LAMP -> Particle(
                x = (r * 0.92f + 0.04f).coerceIn(0.04f, 0.96f),
                y = 0.06f + ((r * 3.17f) % 1f) * 0.82f,
                vx = (r - 0.5f) * 0.015f,
                vy = -0.008f + (r % 0.02f),
                life = 1f,
                kind = Mode.NIGHT_LAMP,
                depth = depth,
                phase = phase
            )
            Mode.SNOW -> Particle(
                x = r,
                y = -0.05f,
                vx = (r - 0.5f) * 0.07f * depth,
                vy = (0.14f + (r % 0.13f)) * depth,
                life = 1f,
                kind = Mode.SNOW,
                depth = depth,
                phase = phase,
                rotation = phase,
                spin = (r - 0.5f) * 2.8f
            )
        }
    }
}
