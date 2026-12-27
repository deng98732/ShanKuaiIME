package com.shankuai.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import com.shankuai.ime.core.TypingWeather
import kotlin.random.Random

/**
 * Lightweight, non-interactive pixel weather backdrop rendered behind the key rows.
 * Pauses frame callbacks automatically when hidden or detached to preserve battery.
 */
class WeatherBackdropView(context: Context) : View(context) {

    private val paint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = false
    }
    private val lampPaint = Paint()

    private var mode: TypingWeather.Mode = TypingWeather.Mode.SNOW
    private var snowColor: Int = 0
    private var flowColor: Int = 0
    private var rainColor: Int = 0
    private var lampColor: Int = 0
    private var particles: List<TypingWeather.Particle> = emptyList()
    private var running = false
    private var active = true
    private var lastFrameMs = 0L

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!running || !active || !isAttachedToWindow) return
            val now = SystemClock.uptimeMillis()
            val dt = if (lastFrameMs == 0L) 0.033f else ((now - lastFrameMs).coerceIn(16L, 64L) / 1000f)
            lastFrameMs = now

            val spawnProb = when (mode) {
                TypingWeather.Mode.FLOW -> 0.28f
                TypingWeather.Mode.CLOUD -> 0.22f
                TypingWeather.Mode.SNOW, TypingWeather.Mode.NIGHT_LAMP -> 0.08f
            }
            val next = if (particles.size < 22 && Random.nextFloat() < spawnProb) {
                particles + TypingWeather.spawnParticle(mode, Random.nextFloat())
            } else {
                particles
            }
            particles = TypingWeather.stepParticles(next, dt, maxParticles = 24)
            invalidate()
            postDelayed(this, 48L) // ~20fps subtle ambient shimmer — zero jank, tiny battery cost
        }
    }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun applyTheme(theme: KeyboardTheme) {
        snowColor = withAlpha(theme.keyHintText, if (theme.isDark) 72 else 46)
        flowColor = withAlpha(theme.bubbleBorder, if (theme.isDark) 130 else 86)
        rainColor = withAlpha(theme.accent, if (theme.isDark) 110 else 68)
        lampColor = withAlpha(theme.bubbleBorder, if (theme.isDark) 84 else 40)
        rebuildLampShader()
        invalidate()
    }

    fun setMode(newMode: TypingWeather.Mode) {
        if (mode != newMode) {
            mode = newMode
            if (newMode == TypingWeather.Mode.FLOW || newMode == TypingWeather.Mode.CLOUD) {
                val burst = List(4) { TypingWeather.spawnParticle(newMode, Random.nextFloat()) }
                particles = TypingWeather.stepParticles(particles + burst, 0f, maxParticles = 24)
            }
            invalidate()
        }
    }

    fun setActive(enabled: Boolean) {
        active = enabled
        if (enabled && isAttachedToWindow && !running) {
            startLoop()
        } else if (!enabled) {
            stopLoop()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active) startLoop()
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
        rebuildLampShader()
    }

    private fun rebuildLampShader() {
        if (width <= 0 || height <= 0) return
        val cx = width - 48f
        val cy = 28f
        val radius = (height * 0.85f).coerceAtLeast(100f)
        lampPaint.shader = RadialGradient(
            cx, cy, radius,
            lampColor, 0x00000000, Shader.TileMode.CLAMP
        )
    }

    private fun startLoop() {
        running = true
        lastFrameMs = 0L
        removeCallbacks(tickRunnable)
        postDelayed(tickRunnable, 48L)
    }

    private fun stopLoop() {
        running = false
        removeCallbacks(tickRunnable)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (mode == TypingWeather.Mode.NIGHT_LAMP) {
            canvas.drawRect(0f, 0f, w, h, lampPaint)
            paint.color = withAlpha(lampColor, 170)
            canvas.drawRect(w - 56f, 20f, w - 40f, 34f, paint)
        } else if (mode == TypingWeather.Mode.CLOUD) {
            paint.color = withAlpha(snowColor, 95)
            canvas.drawRect(18f, 6f, 84f, 20f, paint)
            canvas.drawRect(30f, 0f, 70f, 12f, paint)
        }

        for (p in particles) {
            val px = p.x * w
            val py = p.y * h
            val alphaScale = p.life.coerceIn(0f, 1f)
            when (p.kind) {
                TypingWeather.Mode.FLOW -> {
                    paint.color = scaleAlpha(flowColor, alphaScale)
                    canvas.drawRect(px, py, px + 18f, py + 4f, paint)
                }
                TypingWeather.Mode.CLOUD -> {
                    paint.color = scaleAlpha(rainColor, alphaScale)
                    canvas.drawRect(px, py, px + 3f, py + 11f, paint)
                }
                TypingWeather.Mode.SNOW, TypingWeather.Mode.NIGHT_LAMP -> {
                    paint.color = scaleAlpha(snowColor, alphaScale)
                    canvas.drawRect(px, py, px + 5f, py + 5f, paint)
                }
            }
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

    private fun scaleAlpha(color: Int, factor: Float): Int {
        val baseA = (color ushr 24) and 0xFF
        return withAlpha(color, (baseA * factor).toInt())
    }
}
