package com.shankuai.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import com.shankuai.ime.core.TypingWeather
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-width, dp-scaled atmospheric weather stage rendered behind frosted translucent keys.
 * Uses depth-layered particles, soft drifting clouds, diagonal sunbeams, and warm lamp glow.
 * Pauses frame callbacks automatically when hidden or detached to preserve battery.
 */
class WeatherBackdropView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.2f)
    }
    private val lampPaint = Paint()
    private val skyWashPaint = Paint()

    private var mode: TypingWeather.Mode = TypingWeather.Mode.SNOW
    private var intensity: TypingWeather.Intensity = TypingWeather.Intensity.SOFT
    private var isDarkTheme: Boolean = false
    private var snowColor: Int = 0
    private var flowColor: Int = 0
    private var rainColor: Int = 0
    private var cloudColor: Int = 0
    private var sunColor: Int = 0
    private var starColor: Int = 0
    private var lampColor: Int = 0
    private var particles: List<TypingWeather.Particle> = emptyList()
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

            val maxCount = when (intensity) {
                TypingWeather.Intensity.OFF -> 0
                TypingWeather.Intensity.SOFT -> 32
                TypingWeather.Intensity.VIVID -> 42
            }
            val spawnProb = when (mode) {
                TypingWeather.Mode.FLOW -> 0.45f
                TypingWeather.Mode.CLOUD -> 0.65f
                TypingWeather.Mode.SNOW -> 0.28f
                TypingWeather.Mode.NIGHT_LAMP -> 0.16f
            }
            val next = if (particles.size < maxCount && Random.nextFloat() < spawnProb) {
                particles + TypingWeather.spawnParticle(mode, Random.nextFloat())
            } else {
                particles
            }
            particles = TypingWeather.stepParticles(next, dt, maxParticles = maxCount.coerceAtLeast(1))
            invalidate()
            val intervalMs = if (lowPower) 120L else 40L
            postDelayed(this, intervalMs) // 25fps active ambience, ~8fps low-power on secondary panels
        }
    }

    fun setLowPowerMode(enabled: Boolean) {
        lowPower = enabled
    }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun applyTheme(theme: KeyboardTheme) {
        isDarkTheme = theme.isDark
        snowColor = withAlpha(if (theme.isDark) 0xFFF5EDE6.toInt() else 0xFFFFFFFF.toInt(), if (theme.isDark) 175 else 215)
        flowColor = withAlpha(theme.bubbleBorder, if (theme.isDark) 175 else 135)
        rainColor = withAlpha(if (theme.isDark) 0xFF93C5FD.toInt() else theme.accent, if (theme.isDark) 150 else 108)
        cloudColor = withAlpha(if (theme.isDark) 0xFFCBD5E1.toInt() else 0xFFFFFFFF.toInt(), if (theme.isDark) 58 else 140)
        sunColor = withAlpha(0xFFFBBF24.toInt(), if (theme.isDark) 74 else 118)
        starColor = withAlpha(0xFFFDE68A.toInt(), 210)
        lampColor = withAlpha(theme.bubbleBorder, if (theme.isDark) 148 else 92)
        rebuildShaders()
        invalidate()
    }

    fun setIntensity(next: TypingWeather.Intensity) {
        if (intensity == next) return
        intensity = next
        if (intensity == TypingWeather.Intensity.OFF) {
            particles = emptyList()
            stopLoop()
        } else {
            seedInitialParticles()
            if (active && isAttachedToWindow && !running) startLoop()
        }
        invalidate()
    }

    fun setMode(newMode: TypingWeather.Mode) {
        if (mode != newMode) {
            mode = newMode
            seedInitialParticles()
            rebuildShaders()
            invalidate()
        }
    }

    private fun seedInitialParticles() {
        val count = when (intensity) {
            TypingWeather.Intensity.OFF -> 0
            TypingWeather.Intensity.SOFT -> 14
            TypingWeather.Intensity.VIVID -> 22
        }
        particles = List(count) { i ->
            val p = TypingWeather.spawnParticle(mode, Random.nextFloat())
            p.copy(y = (i.toFloat() / count.coerceAtLeast(1)))
        }
    }

    fun setActive(enabled: Boolean) {
        active = enabled && intensity != TypingWeather.Intensity.OFF
        if (active && isAttachedToWindow && !running) {
            if (particles.isEmpty()) seedInitialParticles()
            startLoop()
        } else if (!active) {
            stopLoop()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active && intensity != TypingWeather.Intensity.OFF) {
            if (particles.isEmpty()) seedInitialParticles()
            startLoop()
        }
    }

    override fun onDetachedFromWindow() {
        stopLoop()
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
        rebuildShaders()
    }

    private fun rebuildShaders() {
        if (width <= 0 || height <= 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val radius = (maxOf(w, h) * 0.72f).coerceAtLeast(dp(140f))
        lampPaint.shader = RadialGradient(
            w * 0.88f, h * 0.14f, radius,
            lampColor, 0x00000000, Shader.TileMode.CLAMP
        )
        val washStart = when (mode) {
            TypingWeather.Mode.CLOUD -> withAlpha(if (isDarkTheme) 0xFF334155.toInt() else 0xFF94A3B8.toInt(), if (isDarkTheme) 72 else 58)
            TypingWeather.Mode.FLOW -> withAlpha(0xFFFB923C.toInt(), if (isDarkTheme) 56 else 74)
            TypingWeather.Mode.SNOW -> withAlpha(if (isDarkTheme) 0xFF475569.toInt() else 0xFFFDE68A.toInt(), if (isDarkTheme) 56 else 92)
            TypingWeather.Mode.NIGHT_LAMP -> 0x00000000
        }
        skyWashPaint.shader = LinearGradient(
            0f, 0f, w * 0.85f, h,
            washStart, 0x00000000, Shader.TileMode.CLAMP
        )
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

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || intensity == TypingWeather.Intensity.OFF) return
        val eff = TypingWeather.effectScaleForIntensity(intensity)

        // 1. Unified atmospheric sky wash or warm night lamp cone
        if (mode == TypingWeather.Mode.NIGHT_LAMP) {
            lampPaint.alpha = (255 * eff.coerceAtMost(1f)).toInt()
            canvas.drawRect(0f, 0f, w, h, lampPaint)
            // Soft tiny glowing lamp bulb indicator near top-right corner
            paint.color = scaleAlpha(starColor, 0.72f * eff)
            canvas.drawCircle(w * 0.88f, dp(14f), dp(5.5f), paint)
        } else {
            skyWashPaint.alpha = (255 * eff.coerceAtMost(1f)).toInt()
            canvas.drawRect(0f, 0f, w, h, skyWashPaint)
        }

        // 2. Full-width drifting rounded clouds during overcast rain
        if (mode == TypingWeather.Mode.CLOUD) {
            val drift = (elapsedSec * dp(12f)) % (w + dp(140f))
            paint.color = scaleAlpha(cloudColor, eff)
            for (i in 0 until 4) {
                val cx = ((drift + i * w * 0.34f) % (w + dp(140f))) - dp(70f)
                val cy = dp(4f + (i % 2) * 8f)
                canvas.drawRoundRect(cx, cy, cx + dp(84f), cy + dp(20f), dp(10f), dp(10f), paint)
                canvas.drawRoundRect(cx + dp(16f), cy - dp(7f), cx + dp(62f), cy + dp(12f), dp(9f), dp(9f), paint)
            }
            // Faint bottom-edge rain ripples
            ripplePaint.color = scaleAlpha(rainColor, 0.45f * eff)
            val rp = (elapsedSec * 0.9f) % 1f
            val rx1 = w * 0.28f
            val rx2 = w * 0.71f
            canvas.drawOval(rx1 - dp(12f * rp), h - dp(8f), rx1 + dp(12f * rp), h - dp(2f), ripplePaint)
            canvas.drawOval(rx2 - dp(10f * (1f - rp)), h - dp(10f), rx2 + dp(10f * (1f - rp)), h - dp(4f), ripplePaint)
        }

        // 3. Depth-layered dp-scaled particles spanning the entire keyboard
        for (p in particles) {
            val px = p.x * w
            val py = p.y * h
            val lifeAlpha = p.life.coerceIn(0f, 1f) * eff
            when (p.kind) {
                TypingWeather.Mode.FLOW -> {
                    paint.color = scaleAlpha(flowColor, lifeAlpha)
                    val len = dp(20f * p.depth)
                    val th = dp(2.8f * p.depth)
                    canvas.drawRoundRect(px, py, px + len, py + th, th * 0.5f, th * 0.5f, paint)
                }
                TypingWeather.Mode.CLOUD -> {
                    linePaint.color = scaleAlpha(rainColor, lifeAlpha)
                    linePaint.strokeWidth = dp(1.5f * p.depth)
                    val dx = -dp(4.5f * p.depth)
                    val dy = dp(15f * p.depth)
                    canvas.drawLine(px, py, px + dx, py + dy, linePaint)
                }
                TypingWeather.Mode.NIGHT_LAMP -> {
                    val twinkle = (0.4f + 0.6f * sin(elapsedSec * 2.4f + p.phase)).coerceIn(0f, 1f)
                    paint.color = scaleAlpha(starColor, twinkle * lifeAlpha)
                    val s = dp(2.4f * p.depth)
                    canvas.drawCircle(px, py, s, paint)
                }
                TypingWeather.Mode.SNOW -> {
                    val sway = sin(elapsedSec * 1.9f + p.phase) * dp(5f * p.depth)
                    paint.color = scaleAlpha(snowColor, lifeAlpha)
                    val r = dp(2.5f * p.depth)
                    canvas.drawCircle(px + sway, py, r, paint)
                    // Subtle warm floating sunbeam dust highlight in daytime snow
                    if (!isDarkTheme && p.depth > 1.05f) {
                        paint.color = scaleAlpha(sunColor, 0.35f * lifeAlpha)
                        canvas.drawCircle(px + sway, py, r * 1.7f, paint)
                    }
                }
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
