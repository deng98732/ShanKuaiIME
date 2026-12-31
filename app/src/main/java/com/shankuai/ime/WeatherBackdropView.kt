package com.shankuai.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import com.shankuai.ime.core.TypingWeather
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Full-width, dp-scaled floor-to-ceiling glass weather window rendered behind frosted keys.
 *
 * Three-layer atmospheric composition:
 * 1. Outside atmosphere: sky gradient, soft distant bokeh lights, sunbeams/dappled shade,
 *    diagonal far rain streaks, seasonal snow/petals/leaves/dust, wind ribbons & fireflies.
 * 2. Glass surface medium: low-res offscreen condensation fog bitmap carved clear by sliding
 *    raindrops (DST_OUT), winter corner frost feathers, meandering wet trails, and 3D-shaded
 *    gravity droplets with top shadow rim, lens refraction & specular highlight.
 * 3. Indoor warmth: breathing corner desk-lamp reflection, diagonal glass sheen & thin sill rim.
 *
 * Zero network, zero touch interception, automatic pause & bitmap cleanup on detach,
 * and low-power throttling on secondary panels.
 */
class WeatherBackdropView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fogDrawPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fogClearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    private val fogMistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val grainPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val skyPaint = Paint()
    private val lampPaint = Paint()
    private val sheenPaint = Paint()
    private val sillPaint = Paint()
    private val dropRect = RectF()
    private val pathBuf = Path()

    private var mode: TypingWeather.Mode = TypingWeather.Mode.SNOW
    private var season: TypingWeather.Season = TypingWeather.Season.WINTER
    private var intensity: TypingWeather.Intensity = TypingWeather.Intensity.SOFT
    private var isDarkTheme: Boolean = false
    private var themeBubbleBorder: Int = 0xFFE6C8A8.toInt()

    private val glassSim = TypingWeather.GlassSimulation()
    private var particles: List<TypingWeather.Particle> = emptyList()
    private var droplets: List<TypingWeather.GlassDroplet> = emptyList()
    private var trails: List<TypingWeather.TrailSegment> = emptyList()
    private var bokehLights: List<TypingWeather.BokehLight> = TypingWeather.generateBokehLights(12, seed = 42)
    private var citySkyline: List<TypingWeather.BuildingSilhouette> = TypingWeather.generateCitySkyline(seed = 2026)
    private var windRibbons: List<TypingWeather.WindRibbon> = TypingWeather.generateWindRibbons(10, seed = 7)

    private var fogBitmap: Bitmap? = null
    private var fogCanvas: Canvas? = null
    private var fogNoiseTile: Bitmap? = null
    private var fogNeedsRebuild = true
    private var fogTickAccum = 0f

    private var running = false
    private var active = true
    private var lowPower = false
    private var lastFrameMs = 0L
    private var elapsedSec = 0f

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!running || !active || !isAttachedToWindow) return
            val now = SystemClock.uptimeMillis()
            val dt = if (lastFrameMs == 0L) 0.033f else ((now - lastFrameMs).coerceIn(16L, 64L) / 1000f)
            lastFrameMs = now
            elapsedSec += dt

            stepScene(dt)
            invalidate()
            val intervalMs = if (lowPower) 120L else 40L
            postDelayed(this, intervalMs) // 25fps active ambience, ~8fps low-power on secondary panels
        }
    }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setLowPowerMode(enabled: Boolean) {
        lowPower = enabled
    }

    fun applyTheme(theme: KeyboardTheme) {
        val darkChanged = isDarkTheme != theme.isDark
        isDarkTheme = theme.isDark
        themeBubbleBorder = theme.bubbleBorder
        if (darkChanged) fogNeedsRebuild = true
        rebuildShaders()
        invalidate()
    }

    fun setIntensity(next: TypingWeather.Intensity) {
        if (intensity == next) return
        intensity = next
        if (intensity == TypingWeather.Intensity.OFF) {
            particles = emptyList()
            glassSim.clear()
            droplets = emptyList()
            trails = emptyList()
            releaseFogBitmap()
            stopLoop()
        } else {
            seedInitialState()
            if (active && isAttachedToWindow && !running) startLoop()
        }
        invalidate()
    }

    fun setMode(newMode: TypingWeather.Mode) {
        if (mode != newMode) {
            mode = newMode
            seedInitialState()
            rebuildShaders()
            invalidate()
        }
    }

    fun setSeason(newSeason: TypingWeather.Season) {
        if (season != newSeason) {
            season = newSeason
            seedInitialState()
            rebuildShaders()
            invalidate()
        }
    }

    /** Subtle ambient wind nudge from fast typing or repeated backspaces (no touch interception). */
    fun pulseGust(amount: Float = 0.22f) {
        if (!active || intensity == TypingWeather.Intensity.OFF) return
        glassSim.pulseGust(amount)
    }

    private fun seedInitialState() {
        val count = when (intensity) {
            TypingWeather.Intensity.OFF -> 0
            TypingWeather.Intensity.SOFT -> when (mode) {
                TypingWeather.Mode.CLOUD -> 12
                TypingWeather.Mode.SNOW -> 22
                TypingWeather.Mode.FLOW -> 14
                TypingWeather.Mode.NIGHT_LAMP -> 14
            }
            TypingWeather.Intensity.VIVID -> when (mode) {
                TypingWeather.Mode.CLOUD -> 20
                TypingWeather.Mode.SNOW -> 32
                TypingWeather.Mode.FLOW -> 22
                TypingWeather.Mode.NIGHT_LAMP -> 20
            }
        }
        particles = List(count) { i ->
            val p = TypingWeather.spawnParticle(mode, Random.nextFloat())
            p.copy(y = (i.toFloat() / count.coerceAtLeast(1)))
        }
        glassSim.seed(mode, season, intensity)
        droplets = glassSim.currentDroplets()
        trails = glassSim.currentTrails()
        fogNeedsRebuild = true
    }

    fun setActive(enabled: Boolean) {
        active = enabled && intensity != TypingWeather.Intensity.OFF
        if (active && isAttachedToWindow && !running) {
            if (particles.isEmpty() && droplets.isEmpty()) seedInitialState()
            startLoop()
        } else if (!active) {
            stopLoop()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active && intensity != TypingWeather.Intensity.OFF) {
            if (particles.isEmpty() && droplets.isEmpty()) seedInitialState()
            startLoop()
        }
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        releaseFogBitmap()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            MeasureSpec.getSize(heightMeasureSpec)
        } else {
            0
        }
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fogNeedsRebuild = true
        rebuildShaders()
    }

    private fun startLoop() {
        running = true
        lastFrameMs = 0L
        removeCallbacks(tickRunnable)
        postDelayed(tickRunnable, 40L)
    }

    private fun stopLoop() {
        running = false
        removeCallbacks(tickRunnable)
    }

    private fun stepScene(dt: Float) {
        // 1. Ambient outside particles
        val maxCount = when (intensity) {
            TypingWeather.Intensity.OFF -> 0
            TypingWeather.Intensity.SOFT -> if (mode == TypingWeather.Mode.CLOUD) 12 else 22
            TypingWeather.Intensity.VIVID -> if (mode == TypingWeather.Mode.CLOUD) 20 else 32
        }
        val spawnProb = when (mode) {
            TypingWeather.Mode.FLOW -> 0.34f
            TypingWeather.Mode.CLOUD -> if (intensity == TypingWeather.Intensity.VIVID) 0.42f else 0.24f
            TypingWeather.Mode.SNOW -> 0.22f
            TypingWeather.Mode.NIGHT_LAMP -> 0.12f
        }
        val nextParticles = if (particles.size < maxCount && Random.nextFloat() < spawnProb) {
            particles + TypingWeather.spawnParticle(mode, Random.nextFloat())
        } else {
            particles
        }
        particles = TypingWeather.stepParticles(nextParticles, dt, maxParticles = maxCount.coerceAtLeast(1))

        // 2. Wind ribbons drift continuously in FLOW
        if (mode == TypingWeather.Mode.FLOW) {
            val boost = 1f + glassSim.windGust * 1.9f
            windRibbons = windRibbons.map { r ->
                val nx = r.x + r.speed * boost * dt
                if (nx > 1.25f) r.copy(x = -0.32f, y = 0.08f + Random.nextFloat() * 0.84f)
                else r.copy(x = nx)
            }
        }

        // 3. Glass surface droplets & trails
        val glassOut = glassSim.step(
            mode = mode,
            season = season,
            intensity = intensity,
            dtSec = dt,
            allowFogMarks = !lowPower
        )
        droplets = glassOut.droplets
        trails = glassOut.trails

        // 4. Carve clear wet channels through condensation bitmap when drops slide
        if (!lowPower && needsFogLayer()) {
            ensureFogBitmap()
            val fc = fogCanvas
            val fb = fogBitmap
            if (fc != null && fb != null && !fb.isRecycled) {
                for (mark in glassOut.clearMarks) {
                    val fx = mark.x * fb.width
                    val fy = mark.y * fb.height
                    val fr = (mark.radiusDp * density * (fb.width.toFloat() / width.coerceAtLeast(1))).coerceAtLeast(1.8f)
                    fogClearPaint.alpha = 215
                    fc.drawCircle(fx, fy, fr, fogClearPaint)
                }
                // Very gentle condensation replenishment so cleared trails softly fog again over time
                fogTickAccum += dt
                if (fogTickAccum >= 0.45f) {
                    fogTickAccum = 0f
                    val mistAlpha = if (mode == TypingWeather.Mode.CLOUD) 4 else 3
                    fogMistPaint.color = withAlpha(0xFFDCE8F4.toInt(), mistAlpha)
                    fc.drawRect(0f, fb.height * 0.34f, fb.width.toFloat(), fb.height.toFloat(), fogMistPaint)
                }
            }
        }
    }

    private fun needsFogLayer(): Boolean =
        intensity != TypingWeather.Intensity.OFF &&
            (mode == TypingWeather.Mode.CLOUD ||
                mode == TypingWeather.Mode.NIGHT_LAMP ||
                (mode == TypingWeather.Mode.SNOW && season == TypingWeather.Season.WINTER))

    private fun ensureFogBitmap() {
        if (width <= 0 || height <= 0) return
        val targetW = (width * 0.42f).toInt().coerceIn(96, 360)
        val targetH = max(64, (height * (targetW.toFloat() / width)).toInt())
        val cur = fogBitmap
        if (cur == null || cur.isRecycled || cur.width != targetW || cur.height != targetH) {
            releaseFogBitmap()
            fogBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            fogCanvas = Canvas(fogBitmap!!)
            fogNeedsRebuild = true
        }
        if (fogNeedsRebuild) rebuildFogBitmap()
    }

    private fun rebuildFogBitmap() {
        val fb = fogBitmap ?: return
        val fc = fogCanvas ?: return
        if (fb.isRecycled) return
        fb.eraseColor(0)
        if (!needsFogLayer()) {
            fogNeedsRebuild = false
            return
        }
        val fw = fb.width.toFloat()
        val fh = fb.height.toFloat()
        val eff = TypingWeather.effectScaleForIntensity(intensity).coerceAtMost(1.15f)
        val baseAlpha = when (mode) {
            TypingWeather.Mode.CLOUD -> (if (isDarkTheme) 36 else 26) * eff
            TypingWeather.Mode.NIGHT_LAMP -> (if (isDarkTheme) 34 else 24) * eff
            else -> (if (isDarkTheme) 28 else 22) * eff // winter snow sill frost mist
        }.toInt().coerceIn(0, 62)

        // Bottom condensation gradient
        fogMistPaint.shader = LinearGradient(
            0f, fh * 0.36f, 0f, fh,
            0x00DCE8F4, withAlpha(0xFFDCE8F4.toInt(), baseAlpha),
            Shader.TileMode.CLAMP
        )
        fc.drawRect(0f, fh * 0.36f, fw, fh, fogMistPaint)

        // Left & right cool edge mist
        val sideAlpha = (baseAlpha * 0.65f).toInt()
        fogMistPaint.shader = LinearGradient(
            0f, 0f, fw * 0.22f, 0f,
            withAlpha(0xFFDCE8F4.toInt(), sideAlpha), 0x00DCE8F4,
            Shader.TileMode.CLAMP
        )
        fc.drawRect(0f, 0f, fw * 0.22f, fh, fogMistPaint)

        fogMistPaint.shader = LinearGradient(
            fw, 0f, fw * 0.78f, 0f,
            withAlpha(0xFFDCE8F4.toInt(), sideAlpha), 0x00DCE8F4,
            Shader.TileMode.CLAMP
        )
        fc.drawRect(fw * 0.78f, 0f, fw, fh, fogMistPaint)
        fogMistPaint.shader = null

        // Subtle organic condensation clouds
        val rng = Random(17 + mode.ordinal * 31 + season.ordinal * 7)
        val cloudAlpha = (baseAlpha * 0.24f).toInt().coerceAtLeast(4)
        fogMistPaint.color = withAlpha(0xFFE8F0F8.toInt(), cloudAlpha)
        repeat(10) {
            val cx = rng.nextFloat() * fw
            val cy = fh * (0.28f + rng.nextFloat() * 0.72f)
            val r = fw * (0.09f + rng.nextFloat() * 0.14f)
            fc.drawCircle(cx, cy, r, fogMistPaint)
        }

        // Procedural micro-condensation grain texture (generated once in memory, zero APK bytes)
        ensureFogNoiseTile()
        fogNoiseTile?.let { tile ->
            if (!tile.isRecycled) {
                grainPaint.shader = android.graphics.BitmapShader(
                    tile,
                    Shader.TileMode.REPEAT,
                    Shader.TileMode.REPEAT
                )
                grainPaint.alpha = (baseAlpha * 1.1f).toInt().coerceIn(16, 62)
                fc.drawRect(0f, 0f, fw, fh, grainPaint)
            }
        }
        fogNeedsRebuild = false
    }

    private fun ensureFogNoiseTile() {
        val existing = fogNoiseTile
        if (existing != null && !existing.isRecycled) return
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(9187)
        repeat(680) {
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            val r = 0.45f + rng.nextFloat() * 1.25f
            val bright = rng.nextBoolean()
            val a = 24 + rng.nextInt(58)
            p.color = withAlpha(if (bright) 0xFFF4F9FF.toInt() else 0xFF94A3B8.toInt(), a)
            c.drawCircle(x, y, r, p)
        }
        fogNoiseTile = bmp
    }

    private fun releaseFogBitmap() {
        fogCanvas = null
        fogBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }
        fogBitmap = null
        grainPaint.shader = null
        fogNoiseTile?.let {
            if (!it.isRecycled) it.recycle()
        }
        fogNoiseTile = null
        fogNeedsRebuild = true
    }

    private fun rebuildShaders() {
        if (width <= 0 || height <= 0) return
        val w = width.toFloat()
        val h = height.toFloat()

        val (skyTop, skyBottom) = skyPaletteFor(mode, season, isDarkTheme)
        skyPaint.shader = LinearGradient(0f, 0f, 0f, h, skyTop, skyBottom, Shader.TileMode.CLAMP)

        val lampRadius = (max(w, h) * (if (mode == TypingWeather.Mode.NIGHT_LAMP) 0.72f else 0.48f)).coerceAtLeast(dp(120f))
        val lampBase = when (mode) {
            TypingWeather.Mode.NIGHT_LAMP -> if (isDarkTheme) withAlpha(0xFFFFC680.toInt(), 118) else withAlpha(themeBubbleBorder, 82)
            TypingWeather.Mode.CLOUD -> if (isDarkTheme) withAlpha(0xFFFFC680.toInt(), 64) else withAlpha(themeBubbleBorder, 32)
            TypingWeather.Mode.SNOW -> if (isDarkTheme) withAlpha(0xFFFFC680.toInt(), 68) else withAlpha(0xFFFDE68A.toInt(), 42)
            TypingWeather.Mode.FLOW -> if (isDarkTheme) withAlpha(0xFFFFC680.toInt(), 52) else withAlpha(0xFFFDE68A.toInt(), 36)
        }
        lampPaint.shader = RadialGradient(
            w * 0.87f, h * 0.14f, lampRadius,
            lampBase, 0x00000000, Shader.TileMode.CLAMP
        )

        val sheenAlpha = if (isDarkTheme) 12 else 26
        sheenPaint.shader = LinearGradient(
            0f, 0f, w * 0.56f, h * 0.88f,
            intArrayOf(0x00FFFFFF, withAlpha(0xFFFFFFFF.toInt(), sheenAlpha), 0x00FFFFFF),
            floatArrayOf(0.32f, 0.49f, 0.58f),
            Shader.TileMode.CLAMP
        )

        val sillH = dp(8.5f)
        val sillTop = if (isDarkTheme) 0xFF6B4E37.toInt() else 0xFFD9BC9B.toInt()
        val sillMid = if (isDarkTheme) 0xFF4B3524.toInt() else 0xFFC29E79.toInt()
        val sillBot = if (isDarkTheme) 0xFF2D1F15.toInt() else 0xFFA27E5B.toInt()
        sillPaint.shader = LinearGradient(
            0f, h - sillH, 0f, h,
            intArrayOf(sillTop, sillMid, sillBot),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun skyPaletteFor(
        m: TypingWeather.Mode,
        s: TypingWeather.Season,
        dark: Boolean
    ): Pair<Int, Int> {
        return when (m) {
            TypingWeather.Mode.CLOUD -> if (dark) {
                withAlpha(0xFF0F172A.toInt(), 112) to withAlpha(0xFF263242.toInt(), 92)
            } else {
                withAlpha(0xFF64748B.toInt(), 56) to withAlpha(0xFFCBD5E1.toInt(), 40)
            }
            TypingWeather.Mode.NIGHT_LAMP -> if (dark) {
                withAlpha(0xFF0B1021.toInt(), 118) to withAlpha(0xFF282330.toInt(), 96)
            } else {
                withAlpha(0xFF1E2942.toInt(), 64) to withAlpha(0xFF41394A.toInt(), 42)
            }
            TypingWeather.Mode.FLOW -> when (s) {
                TypingWeather.Season.SPRING -> if (dark) {
                    withAlpha(0xFF1E293B.toInt(), 84) to withAlpha(0xFF3F2E3A.toInt(), 70)
                } else {
                    withAlpha(0xFFDBEAFE.toInt(), 72) to withAlpha(0xFFFCE7F3.toInt(), 56)
                }
                TypingWeather.Season.SUMMER -> if (dark) {
                    withAlpha(0xFF122638.toInt(), 84) to withAlpha(0xFF1F3A4A.toInt(), 68)
                } else {
                    withAlpha(0xFFBAE6FD.toInt(), 66) to withAlpha(0xFFEAF7D8.toInt(), 48)
                }
                TypingWeather.Season.AUTUMN -> if (dark) {
                    withAlpha(0xFF2B1E16.toInt(), 88) to withAlpha(0xFF452C1E.toInt(), 68)
                } else {
                    withAlpha(0xFFFED7AA.toInt(), 72) to withAlpha(0xFFFEF3C7.toInt(), 52)
                }
                TypingWeather.Season.WINTER -> if (dark) {
                    withAlpha(0xFF172536.toInt(), 90) to withAlpha(0xFF2C3E52.toInt(), 70)
                } else {
                    withAlpha(0xFFCBD5E1.toInt(), 62) to withAlpha(0xFFF1F5F9.toInt(), 44)
                }
            }
            TypingWeather.Mode.SNOW -> when (s) {
                TypingWeather.Season.WINTER -> if (dark) {
                    withAlpha(0xFF131D2E.toInt(), 102) to withAlpha(0xFF2E3A48.toInt(), 80)
                } else {
                    withAlpha(0xFFCBD5E1.toInt(), 58) to withAlpha(0xFFF8FAFC.toInt(), 36)
                }
                TypingWeather.Season.SPRING -> if (dark) {
                    withAlpha(0xFF252136.toInt(), 88) to withAlpha(0xFF45353A.toInt(), 68)
                } else {
                    withAlpha(0xFFE0F2FE.toInt(), 68) to withAlpha(0xFFFCE7F3.toInt(), 52)
                }
                TypingWeather.Season.SUMMER -> if (dark) {
                    withAlpha(0xFF122436.toInt(), 86) to withAlpha(0xFF26423D.toInt(), 68)
                } else {
                    withAlpha(0xFF7DD3FC.toInt(), 58) to withAlpha(0xFFFEF9C3.toInt(), 44)
                }
                TypingWeather.Season.AUTUMN -> if (dark) {
                    withAlpha(0xFF2A1D19.toInt(), 92) to withAlpha(0xFF2C221D.toInt(), 68)
                } else {
                    withAlpha(0xFFFED7AA.toInt(), 68) to withAlpha(0xFFFFF7ED.toInt(), 46)
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || intensity == TypingWeather.Intensity.OFF) return
        val eff = TypingWeather.effectScaleForIntensity(intensity)

        // ===== Layer 1: Outside Atmosphere =====
        skyPaint.alpha = (255 * eff.coerceAtMost(1.05f)).toInt()
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        // Soft distant blurred apartment skyline + glowing window grids + bokeh orbs
        if (isDarkTheme || mode == TypingWeather.Mode.CLOUD || mode == TypingWeather.Mode.NIGHT_LAMP) {
            drawCitySkyline(canvas, w, h, eff)
            drawBokehLights(canvas, w, h, eff)
        }

        // Seasonal sunbeams (Spring/Autumn) or canopy dappled sunlight (Summer)
        if (mode == TypingWeather.Mode.SNOW) {
            when (season) {
                TypingWeather.Season.SPRING, TypingWeather.Season.AUTUMN -> drawSunbeams(canvas, w, h, eff)
                TypingWeather.Season.SUMMER -> drawCanopyDapple(canvas, w, h, eff)
                TypingWeather.Season.WINTER -> Unit
            }
        }

        // Silky wind ribbons outside the glass during fast typing flow
        if (mode == TypingWeather.Mode.FLOW) {
            drawWindRibbons(canvas, w, h, eff)
        }

        // Outside ambient particles (rain streaks / snowflakes / petals / leaves / dust / stars / fireflies)
        drawOutsideParticles(canvas, w, h, eff)

        // ===== Layer 2: Glass Surface Medium =====
        if (needsFogLayer()) {
            ensureFogBitmap()
            val fb = fogBitmap
            if (fb != null && !fb.isRecycled) {
                fogDrawPaint.alpha = 255
                canvas.drawBitmap(fb, null, dropRect.apply { set(0f, 0f, w, h) }, fogDrawPaint)
            }
        }

        if (mode == TypingWeather.Mode.SNOW && season == TypingWeather.Season.WINTER) {
            drawFrostCorners(canvas, w, h, eff)
        }

        drawWetTrails(canvas, w, h, eff)
        drawGlassDroplets(canvas, w, h, eff)

        // ===== Layer 3: Indoor Home Warmth & Pane Reflection =====
        val breath = 0.90f + 0.10f * sin(elapsedSec * 1.15f)
        lampPaint.alpha = (255 * eff.coerceAtMost(1f) * breath).toInt()
        canvas.drawRect(0f, 0f, w, h, lampPaint)

        // Soft indoor desk-lamp lampshade reflection silhouette (top-right inside glass)
        if (mode == TypingWeather.Mode.NIGHT_LAMP || mode == TypingWeather.Mode.CLOUD || isDarkTheme) {
            drawLampShadeReflection(canvas, w, h, eff, breath)
        }

        // Subtle diagonal glass pane sheen
        sheenPaint.alpha = (255 * eff.coerceAtMost(1f)).toInt()
        canvas.drawRect(0f, 0f, w, h, sheenPaint)

        // Restrained warm wooden windowsill band along bottom edge
        drawWindowsill(canvas, w, h, eff)
    }

    private fun drawCitySkyline(canvas: Canvas, w: Float, h: Float, eff: Float) {
        val farTowerColor = if (isDarkTheme) 0xFF0A111F.toInt() else 0xFF64748B.toInt()
        val nearTowerColor = if (isDarkTheme) 0xFF0E1522.toInt() else 0xFF475569.toInt()
        val farAlpha = (if (isDarkTheme) 92 else 34) * eff
        val nearAlpha = (if (isDarkTheme) 128 else 46) * eff

        for (pass in 0..1) {
            val isFar = pass == 0
            val towerColor = withAlpha(if (isFar) farTowerColor else nearTowerColor, (if (isFar) farAlpha else nearAlpha).toInt())
            for (b in citySkyline) {
                if (b.farLayer != isFar) continue
                val left = b.x * w
                val right = (b.x + b.wNorm) * w
                val top = b.topNorm * h
                fillPaint.color = towerColor
                canvas.drawRect(left, top, right, h, fillPaint)

                // Softly blurred glowing rectangular apartment windows
                for (win in b.windows) {
                    val flicker = 0.88f + 0.12f * sin(elapsedSec * 0.55f + win.phase)
                    val wx = win.x * w
                    val wy = win.y * h
                    val ww = win.wNorm * w
                    val wh = win.hNorm * h
                    val winRgb = if (win.warm) 0xFFFFCF86.toInt() else 0xFFCBD5E1.toInt()
                    val baseA = win.alpha * flicker * eff * (if (isDarkTheme) 1.0f else 0.52f)
                    // Outer soft blur halo
                    val pad = dp(if (isFar) 2.5f else 3.8f)
                    dropRect.set(wx - pad, wy - pad, wx + ww + pad, wy + wh + pad)
                    fillPaint.color = withAlpha(winRgb, (baseA * 68f).toInt())
                    canvas.drawRoundRect(dropRect, dp(2.5f), dp(2.5f), fillPaint)
                    // Inner lit pane
                    dropRect.set(wx, wy, wx + ww, wy + wh)
                    fillPaint.color = withAlpha(winRgb, (baseA * 175f).toInt())
                    canvas.drawRoundRect(dropRect, dp(1.2f), dp(1.2f), fillPaint)
                }
            }
        }
    }

    private fun drawLampShadeReflection(canvas: Canvas, w: Float, h: Float, eff: Float, breath: Float) {
        val strength = when (mode) {
            TypingWeather.Mode.NIGHT_LAMP -> if (isDarkTheme) 0.92f else 0.58f
            TypingWeather.Mode.CLOUD -> if (isDarkTheme) 0.62f else 0.30f
            else -> if (isDarkTheme) 0.42f else 0.16f
        } * eff * breath

        val cx = w * 0.82f
        val topY = h * 0.04f
        val shadeH = dp(24f)
        val topHalfW = dp(11f)
        val botHalfW = dp(26f)

        // Feathered outer glow behind shade reflection
        dropRect.set(cx - botHalfW - dp(8f), topY - dp(4f), cx + botHalfW + dp(8f), topY + shadeH + dp(12f))
        fillPaint.color = withAlpha(0xFFFFCA80.toInt(), (48f * strength).toInt())
        canvas.drawOval(dropRect, fillPaint)

        // Soft angled trapezoid lampshade silhouette
        canvas.save()
        canvas.rotate(-10f, cx, topY + shadeH * 0.5f)
        pathBuf.reset()
        pathBuf.moveTo(cx - topHalfW, topY)
        pathBuf.lineTo(cx + topHalfW, topY)
        pathBuf.lineTo(cx + botHalfW, topY + shadeH)
        pathBuf.lineTo(cx - botHalfW, topY + shadeH)
        pathBuf.close()
        fillPaint.color = withAlpha(0xFFFFE0B2.toInt(), (86f * strength).toInt())
        canvas.drawPath(pathBuf, fillPaint)

        // Bright warm bulb lip under lampshade
        dropRect.set(cx - botHalfW * 0.72f, topY + shadeH - dp(4f), cx + botHalfW * 0.72f, topY + shadeH + dp(5f))
        fillPaint.color = withAlpha(0xFFFFF4D6.toInt(), (112f * strength).toInt())
        canvas.drawOval(dropRect, fillPaint)
        canvas.restore()
    }

    private fun drawWindowsill(canvas: Canvas, w: Float, h: Float, eff: Float) {
        val sillH = dp(8.5f)
        sillPaint.alpha = (255 * eff.coerceAtMost(1f) * (if (isDarkTheme) 0.90f else 0.72f)).toInt()
        canvas.drawRect(0f, h - sillH, w, h, sillPaint)

        // Subtle horizontal wood grain streaks
        strokePaint.strokeWidth = dp(0.75f)
        strokePaint.color = withAlpha(if (isDarkTheme) 0xFF21160E.toInt() else 0xFF8B6847.toInt(), (42 * eff).toInt())
        canvas.drawLine(0f, h - sillH * 0.52f, w, h - sillH * 0.52f, strokePaint)
        canvas.drawLine(w * 0.12f, h - sillH * 0.25f, w * 0.88f, h - sillH * 0.25f, strokePaint)

        // Crisp top sill lip specular edge catching indoor light
        strokePaint.strokeWidth = dp(1.0f)
        strokePaint.color = withAlpha(if (isDarkTheme) 0xFFFFE0B2.toInt() else 0xFFFFFFFF.toInt(), ((if (isDarkTheme) 98 else 148) * eff).toInt())
        canvas.drawLine(0f, h - sillH + dp(0.5f), w, h - sillH + dp(0.5f), strokePaint)
    }

    private fun drawBokehLights(canvas: Canvas, w: Float, h: Float, eff: Float) {
        for (b in bokehLights) {
            val pulse = 0.80f + 0.20f * sin(elapsedSec * 0.85f + b.phase)
            val cx = b.x * w
            val cy = b.y * h
            val r = dp(b.radiusDp)
            val rgb = when (b.hue) {
                0 -> 0xFFFFCC80.toInt() // warm amber
                1 -> 0xFFFB923C.toInt() // soft orange
                else -> 0xFFBAE6FD.toInt() // cool blue-white
            }
            val a = b.alpha * pulse * eff * (if (isDarkTheme) 1.05f else 0.55f)
            // Three concentric feathered circles give silky bokeh with zero per-frame Shader allocs
            fillPaint.color = withAlpha(rgb, (a * 60f).toInt())
            canvas.drawCircle(cx, cy, r, fillPaint)
            fillPaint.color = withAlpha(rgb, (a * 95f).toInt())
            canvas.drawCircle(cx, cy, r * 0.62f, fillPaint)
            fillPaint.color = withAlpha(rgb, (a * 145f).toInt())
            canvas.drawCircle(cx, cy, r * 0.30f, fillPaint)
        }
    }

    private fun drawSunbeams(canvas: Canvas, w: Float, h: Float, eff: Float) {
        val rgb = if (season == TypingWeather.Season.SPRING) 0xFFFFF4D6.toInt() else 0xFFFBBF24.toInt()
        val alpha = (if (isDarkTheme) 20 else 44) * eff
        fillPaint.color = withAlpha(rgb, alpha.toInt())
        for (i in 0 until 3) {
            val sway = sin(elapsedSec * 0.42f + i * 1.1f) * dp(12f)
            val x0 = w * (0.06f + i * 0.26f) + sway
            pathBuf.reset()
            pathBuf.moveTo(x0, 0f)
            pathBuf.lineTo(x0 + w * 0.13f, 0f)
            pathBuf.lineTo(x0 + w * 0.38f, h)
            pathBuf.lineTo(x0 + w * 0.19f, h)
            pathBuf.close()
            canvas.drawPath(pathBuf, fillPaint)
        }
    }

    private fun drawCanopyDapple(canvas: Canvas, w: Float, h: Float, eff: Float) {
        val rgb = if (isDarkTheme) 0xFFFDE047.toInt() else 0xFFFFFFEB.toInt()
        val baseA = (if (isDarkTheme) 16 else 48) * eff
        for (i in 0 until 7) {
            val ox = w * (0.08f + i * 0.14f) + sin(elapsedSec * 0.85f + i * 1.3f) * dp(10f)
            val oy = h * ((i % 3) * 0.28f + 0.16f) + cos(elapsedSec * 0.65f + i) * dp(6f)
            val r = dp(24f + (i % 3) * 11f)
            fillPaint.color = withAlpha(rgb, (baseA * 0.5f).toInt())
            canvas.drawCircle(ox, oy, r, fillPaint)
            fillPaint.color = withAlpha(rgb, (baseA * 0.85f).toInt())
            canvas.drawCircle(ox, oy, r * 0.58f, fillPaint)
        }
    }

    private fun drawWindRibbons(canvas: Canvas, w: Float, h: Float, eff: Float) {
        val rgb = if (isDarkTheme) 0xFFF5DEC3.toInt() else 0xFFFFFFFF.toInt()
        for (r in windRibbons) {
            val startX = r.x * w
            val startY = r.y * h
            val lenPx = r.lengthNorm * w
            val ampPx = dp(r.ampDp)
            pathBuf.reset()
            val steps = 8
            for (s in 0..steps) {
                val t = s.toFloat() / steps
                val rx = startX + t * lenPx
                val ry = startY + sin(t * 6.28318f + elapsedSec * 3.0f + r.phase) * ampPx
                if (s == 0) pathBuf.moveTo(rx, ry) else pathBuf.lineTo(rx, ry)
            }
            strokePaint.strokeWidth = dp(1.3f * r.depth)
            strokePaint.color = withAlpha(rgb, (r.alpha * eff * (if (isDarkTheme) 220f else 255f)).toInt())
            canvas.drawPath(pathBuf, strokePaint)
        }
    }

    private fun drawOutsideParticles(canvas: Canvas, w: Float, h: Float, eff: Float) {
        val gust = glassSim.windGust
        for (p in particles) {
            val px = p.x * w
            val py = p.y * h
            val lifeA = p.life.coerceIn(0f, 1f) * eff
            when (p.kind) {
                TypingWeather.Mode.CLOUD -> {
                    val rgb = if (isDarkTheme) 0xFFBFDBFE.toInt() else 0xFFFFFFFF.toInt()
                    val rainTone = if (intensity == TypingWeather.Intensity.VIVID) 0.17f else 0.10f
                    strokePaint.strokeWidth = dp(0.55f + 0.40f * p.depth)
                    strokePaint.color = withAlpha(rgb, (rainTone * p.depth * lifeA * 255f).toInt())
                    val dx = -dp((3.0f + gust * 4.5f) * p.depth)
                    val dy = dp(12f * p.depth)
                    canvas.drawLine(px, py, px + dx, py + dy, strokePaint)
                }

                TypingWeather.Mode.NIGHT_LAMP -> {
                    val isFirefly = season == TypingWeather.Season.SUMMER && p.depth > 1.0f
                    if (isFirefly) {
                        val pulse = (0.25f + 0.75f * (0.5f + 0.5f * sin(elapsedSec * 2.6f + p.phase)).pow(2))
                        val r = dp(2.2f * p.depth)
                        fillPaint.color = withAlpha(0xFFFEF08A.toInt(), (pulse * lifeA * 70f).toInt())
                        canvas.drawCircle(px, py, r * 3.4f, fillPaint)
                        fillPaint.color = withAlpha(0xFFFEF08A.toInt(), (pulse * lifeA * 220f).toInt())
                        canvas.drawCircle(px, py, r, fillPaint)
                    } else {
                        val twinkle = (0.35f + 0.65f * sin(elapsedSec * 2.1f + p.phase)).coerceIn(0f, 1f)
                        fillPaint.color = withAlpha(0xFFFEF3C7.toInt(), (twinkle * lifeA * 200f).toInt())
                        canvas.drawCircle(px, py, dp(1.6f * p.depth), fillPaint)
                    }
                }

                TypingWeather.Mode.FLOW -> {
                    when (season) {
                        TypingWeather.Season.SPRING -> drawPetal(canvas, px, py, dp(3.6f * p.depth), p.rotation, lifeA)
                        TypingWeather.Season.AUTUMN -> drawLeaf(canvas, px, py, dp(4.8f * p.depth), p.rotation, p.phase, lifeA)
                        TypingWeather.Season.WINTER -> drawSnowflake(canvas, px, py, dp(2.2f * p.depth), p.depth, lifeA)
                        TypingWeather.Season.SUMMER -> {
                            fillPaint.color = withAlpha(0xFFFFF5D6.toInt(), (lifeA * 145f).toInt())
                            canvas.drawCircle(px, py, dp(1.9f * p.depth), fillPaint)
                        }
                    }
                }

                TypingWeather.Mode.SNOW -> {
                    val sway = sin(elapsedSec * 1.75f + p.phase) * dp(5.5f * p.depth)
                    when (season) {
                        TypingWeather.Season.WINTER -> drawSnowflake(canvas, px + sway, py, dp(2.4f * p.depth), p.depth, lifeA)
                        TypingWeather.Season.SPRING -> drawPetal(canvas, px + sway, py, dp(3.8f * p.depth), p.rotation, lifeA)
                        TypingWeather.Season.AUTUMN -> drawLeaf(canvas, px + sway, py, dp(5.2f * p.depth), p.rotation, p.phase, lifeA)
                        TypingWeather.Season.SUMMER -> {
                            val tw = 0.55f + 0.45f * sin(elapsedSec * 2.2f + p.phase)
                            fillPaint.color = withAlpha(0xFFFFF5D6.toInt(), (tw * lifeA * 140f).toInt())
                            canvas.drawCircle(px + sway * 0.6f, py, dp(2.0f * p.depth), fillPaint)
                        }
                    }
                }
            }
        }
    }

    private fun drawSnowflake(canvas: Canvas, x: Float, y: Float, r: Float, depth: Float, lifeA: Float) {
        val rgb = if (isDarkTheme) 0xFFF5EDE6.toInt() else 0xFFFFFFFF.toInt()
        val alpha = (if (depth > 1.15f) 0.42f else 0.78f) * lifeA
        fillPaint.color = withAlpha(rgb, (alpha * 110f).toInt())
        canvas.drawCircle(x, y, r * 1.75f, fillPaint)
        fillPaint.color = withAlpha(rgb, (alpha * 220f).toInt())
        canvas.drawCircle(x, y, r * 0.85f, fillPaint)
    }

    private fun drawPetal(canvas: Canvas, x: Float, y: Float, r: Float, rot: Float, lifeA: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(Math.toDegrees(rot.toDouble()).toFloat())
        fillPaint.color = withAlpha(0xFFFBCFE8.toInt(), (lifeA * 200f).toInt())
        dropRect.set(-r, -r * 0.56f, r, r * 0.56f)
        canvas.drawOval(dropRect, fillPaint)
        canvas.restore()
    }

    private fun drawLeaf(canvas: Canvas, x: Float, y: Float, r: Float, rot: Float, phase: Float, lifeA: Float) {
        val rgb = when ((phase * 3f).toInt() % 3) {
            0 -> 0xFFD97706.toInt()
            1 -> 0xFFEA580C.toInt()
            else -> 0xFFEAB308.toInt()
        }
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(Math.toDegrees(rot.toDouble()).toFloat())
        pathBuf.reset()
        pathBuf.moveTo(-r, 0f)
        pathBuf.quadTo(0f, -r * 0.68f, r, 0f)
        pathBuf.quadTo(0f, r * 0.68f, -r, 0f)
        pathBuf.close()
        fillPaint.color = withAlpha(rgb, (lifeA * 205f).toInt())
        canvas.drawPath(pathBuf, fillPaint)
        canvas.restore()
    }

    private fun drawFrostCorners(canvas: Canvas, w: Float, h: Float, eff: Float) {
        val rgb = if (isDarkTheme) 0xFFE2EEFC.toInt() else 0xFFFFFFFF.toInt()
        val alpha = ((if (isDarkTheme) 72 else 138) * eff).toInt()
        strokePaint.color = withAlpha(rgb, alpha)
        drawFrostBranch(canvas, 0f, h, -0.58f, dp(28f), 4)
        drawFrostBranch(canvas, 0f, h, -1.10f, dp(22f), 3)
        drawFrostBranch(canvas, w, h, -Math.PI.toFloat() + 0.58f, dp(28f), 4)
        drawFrostBranch(canvas, w, h, -Math.PI.toFloat() + 1.10f, dp(22f), 3)
        drawFrostBranch(canvas, 0f, 0f, 0.52f, dp(20f), 3)
        drawFrostBranch(canvas, w, 0f, Math.PI.toFloat() - 0.52f, dp(20f), 3)
    }

    private fun drawFrostBranch(canvas: Canvas, x: Float, y: Float, angle: Float, len: Float, depth: Int) {
        if (depth <= 0 || len < dp(3.5f)) return
        val nx = x + cos(angle) * len
        val ny = y + sin(angle) * len
        strokePaint.strokeWidth = dp(depth * 0.42f)
        canvas.drawLine(x, y, nx, ny, strokePaint)
        drawFrostBranch(canvas, nx, ny, angle - 0.50f, len * 0.66f, depth - 1)
        drawFrostBranch(canvas, nx, ny, angle + 0.46f, len * 0.68f, depth - 1)
    }

    private fun drawWetTrails(canvas: Canvas, w: Float, h: Float, eff: Float) {
        if (trails.isEmpty()) return
        val tier = if (intensity == TypingWeather.Intensity.VIVID) 0.46f else 0.28f
        val darkShadowA = (if (isDarkTheme) 48f else 22f) * tier
        val coreGlowA = (if (isDarkTheme) 84f else 112f) * tier
        for (t in trails) {
            val x1 = t.x1 * w
            val y1 = t.y1 * h
            val x2 = t.x2 * w
            val y2 = t.y2 * h
            val widthPx = dp(t.widthDp)
            val life = t.life.coerceIn(0f, 1f) * eff
            strokePaint.strokeWidth = widthPx + dp(0.6f)
            strokePaint.color = withAlpha(0xFF0F172A.toInt(), (life * darkShadowA).toInt())
            canvas.drawLine(x1, y1, x2, y2, strokePaint)

            strokePaint.strokeWidth = max(dp(0.50f), widthPx * 0.56f)
            strokePaint.color = withAlpha(0xFFF1F8FF.toInt(), (life * coreGlowA).toInt())
            canvas.drawLine(x1 + dp(0.25f), y1, x2 + dp(0.25f), y2, strokePaint)
        }
    }

    private fun drawGlassDroplets(canvas: Canvas, w: Float, h: Float, eff: Float) {
        if (droplets.isEmpty()) return
        // SOFT = 极简微雨 (whisper quiet), VIVID = 轻柔自然 (gentle & understated)
        val tier = if (intensity == TypingWeather.Intensity.VIVID) 0.54f else 0.36f
        for (d in droplets) {
            val r = dp(d.radiusDp)
            val stretch = if (d.moving) (1f + d.vy * 1.15f).coerceIn(1f, 1.30f) else 1f
            val rx = r / sqrt(stretch)
            val ry = r * stretch
            val cx = d.x * w
            val cy = d.y * h

            // 1. Soft inner shadow cast by bead
            dropRect.set(cx - rx * 1.02f + dp(0.45f), cy - ry * 1.02f + dp(0.7f), cx + rx * 1.02f + dp(0.45f), cy + ry * 1.02f + dp(0.7f))
            fillPaint.color = withAlpha(0xFF0A0F1C.toInt(), ((if (isDarkTheme) 62 else 28) * eff * tier).toInt())
            canvas.drawOval(dropRect, fillPaint)

            // 2. Translucent body + delicate darker top rim
            dropRect.set(cx - rx, cy - ry, cx + rx, cy + ry)
            fillPaint.color = if (isDarkTheme) {
                withAlpha(0xFF334155.toInt(), (88 * eff * tier).toInt())
            } else {
                withAlpha(0xFF64748B.toInt(), (48 * eff * tier).toInt())
            }
            canvas.drawOval(dropRect, fillPaint)

            // Gentle inverted lens lower half
            dropRect.set(cx - rx * 0.84f, cy - ry * 0.06f, cx + rx * 0.84f, cy + ry * 0.88f)
            fillPaint.color = withAlpha(0xFFF0F9FF.toInt(), ((if (isDarkTheme) 115 else 142) * eff * tier).toInt())
            canvas.drawOval(dropRect, fillPaint)

            // 3. Understated upper-left indoor specular glint
            val hx = cx - rx * 0.28f
            val hy = cy - ry * 0.30f
            val hr = max(dp(0.38f), rx * 0.22f)
            fillPaint.color = withAlpha(0xFFFFFFFF.toInt(), ((if (isDarkTheme) 168 else 198) * eff * tier).toInt())
            canvas.drawCircle(hx, hy, hr, fillPaint)

            // 4. Faint lower caustic crescent rim (skip on tiny micro-beads to keep glass serene)
            if (d.radiusDp >= 1.6f) {
                strokePaint.strokeWidth = max(dp(0.38f), r * 0.13f)
                strokePaint.color = withAlpha(0xFFFFFFFF.toInt(), ((if (isDarkTheme) 88 else 124) * eff * tier).toInt())
                dropRect.set(cx - rx * 0.64f, cy - ry * 0.30f, cx + rx * 0.64f, cy + ry * 0.80f)
                canvas.drawArc(dropRect, 30f, 120f, false, strokePaint)
            }
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

    private fun scaleAlpha(color: Int, factor: Float): Int {
        val baseA = (color ushr 24) and 0xFF
        return withAlpha(color, (baseA * factor.coerceIn(0f, 1.3f)).toInt())
    }
}
