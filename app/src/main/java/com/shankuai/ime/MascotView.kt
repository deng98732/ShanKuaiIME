package com.shankuai.ime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.random.Random

/**
 * Crisp pixel-art mascot view for ShanKuaiIME.
 *
 * Always uses the uniform warm terracotta coral (#D97757) palette across all themes,
 * with a grounded bottom-center squash-and-stretch bounce sequence:
 *   0ms Rest -> 35ms Squash -> 90ms Stretch -> 160ms Peak -> 260ms Settle.
 */
class MascotView(context: Context) : View(context) {

    enum class Mood {
        IDLE,
        SQUASH,
        HAPPY,
        BLINK
    }

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private val bodyPaint = Paint().apply {
        color = Color.parseColor(COLOR_BODY)
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val eyePaint = Paint().apply {
        color = Color.parseColor(COLOR_EYE)
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val sparklePaint = Paint().apply {
        color = Color.parseColor(COLOR_SPARKLE)
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val puffPaint = Paint().apply {
        color = Color.parseColor(COLOR_PUFF)
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private var mood: Mood = Mood.IDLE
    private var showSparkles: Boolean = false
    private var showPuff: Boolean = false
    private var activeAnim: Animator? = null

    private val handler = Handler(Looper.getMainLooper())
    private val blinkRunnable = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            if (mood == Mood.IDLE && activeAnim?.isRunning != true) {
                mood = Mood.BLINK
                invalidate()
                handler.postDelayed(unblinkRunnable, 140L)
            }
            scheduleNextBlink()
        }
    }
    private val unblinkRunnable = Runnable {
        if (mood == Mood.BLINK) {
            mood = Mood.IDLE
            invalidate()
        }
    }
    private val resetMoodRunnable = Runnable {
        mood = Mood.IDLE
        showSparkles = false
        showPuff = false
        invalidate()
    }

    init {
        isClickable = true
        isFocusable = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scheduleNextBlink()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelAnimations()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Anchor squash-and-stretch at the bottom center so feet stay grounded on the baseline.
        pivotX = w * 0.5f
        pivotY = h - dp(4f)
    }

    private fun scheduleNextBlink() {
        handler.removeCallbacks(blinkRunnable)
        val delay = 3800L + Random.nextLong(2400L)
        handler.postDelayed(blinkRunnable, delay)
    }

    private fun cancelAnimations() {
        activeAnim?.cancel()
        activeAnim = null
        handler.removeCallbacks(resetMoodRunnable)
        handler.removeCallbacks(unblinkRunnable)
    }

    /**
     * Phase 1: Instant Q-bouncy squash down when a key is pressed (0ms -> 35ms).
     */
    fun triggerSquash() {
        cancelAnimations()
        mood = Mood.SQUASH
        showPuff = true
        showSparkles = false
        invalidate()

        val sx = ObjectAnimator.ofFloat(this, SCALE_X, scaleX, 1.30f)
        val sy = ObjectAnimator.ofFloat(this, SCALE_Y, scaleY, 0.68f)
        val ty = ObjectAnimator.ofFloat(this, TRANSLATION_Y, translationY, 0f)
        activeAnim = AnimatorSet().apply {
            duration = 35L
            interpolator = DecelerateInterpolator()
            playTogether(sx, sy, ty)
            start()
        }
    }

    /**
     * Full typing bounce sequence triggered on key up / tap:
     * 35ms Squash -> 90ms Stretch -> 160ms Peak -> 260ms Settle.
     */
    fun triggerBounce(celebrate: Boolean = false) {
        cancelAnimations()
        showPuff = false
        showSparkles = celebrate
        mood = if (celebrate) Mood.HAPPY else Mood.IDLE
        invalidate()

        val stretch = AnimatorSet().apply {
            duration = 60L
            interpolator = DecelerateInterpolator()
            playTogether(
                ObjectAnimator.ofFloat(this@MascotView, SCALE_X, scaleX, 0.82f),
                ObjectAnimator.ofFloat(this@MascotView, SCALE_Y, scaleY, 1.22f),
                ObjectAnimator.ofFloat(this@MascotView, TRANSLATION_Y, translationY, -dp(5.5f))
            )
        }

        val peak = AnimatorSet().apply {
            duration = 70L
            interpolator = DecelerateInterpolator()
            playTogether(
                ObjectAnimator.ofFloat(this@MascotView, SCALE_X, 0.82f, 1.04f),
                ObjectAnimator.ofFloat(this@MascotView, SCALE_Y, 1.22f, 0.98f),
                ObjectAnimator.ofFloat(
                    this@MascotView,
                    TRANSLATION_Y,
                    -dp(5.5f),
                    if (celebrate) -dp(9f) else -dp(7.5f)
                )
            )
        }

        val landSquash = AnimatorSet().apply {
            duration = 95L
            interpolator = DecelerateInterpolator()
            playTogether(
                ObjectAnimator.ofFloat(this@MascotView, SCALE_X, 1.04f, 1.08f),
                ObjectAnimator.ofFloat(this@MascotView, SCALE_Y, 0.98f, 0.92f),
                ObjectAnimator.ofFloat(
                    this@MascotView,
                    TRANSLATION_Y,
                    if (celebrate) -dp(9f) else -dp(7.5f),
                    0f
                )
            )
        }

        val settle = AnimatorSet().apply {
            duration = 85L
            interpolator = OvershootInterpolator(1.2f)
            playTogether(
                ObjectAnimator.ofFloat(this@MascotView, SCALE_X, 1.08f, 1.0f),
                ObjectAnimator.ofFloat(this@MascotView, SCALE_Y, 0.92f, 1.0f),
                ObjectAnimator.ofFloat(this@MascotView, TRANSLATION_Y, 0f, 0f)
            )
        }

        activeAnim = AnimatorSet().apply {
            playSequentially(stretch, peak, landSquash, settle)
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled && celebrate) {
                        handler.postDelayed(resetMoodRunnable, 240L)
                    } else if (!cancelled) {
                        mood = Mood.IDLE
                        showSparkles = false
                        showPuff = false
                        invalidate()
                    }
                }
            })
            start()
        }
    }

    /**
     * Quick joyful bounce for word commit, clipboard paste, or mascot tap.
     */
    fun triggerHappy() {
        cancelAnimations()
        mood = Mood.SQUASH
        showPuff = true
        showSparkles = false
        invalidate()

        val squash = AnimatorSet().apply {
            duration = 40L
            interpolator = DecelerateInterpolator()
            playTogether(
                ObjectAnimator.ofFloat(this@MascotView, SCALE_X, scaleX, 1.26f),
                ObjectAnimator.ofFloat(this@MascotView, SCALE_Y, scaleY, 0.72f),
                ObjectAnimator.ofFloat(this@MascotView, TRANSLATION_Y, translationY, 0f)
            )
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (activeAnim != null) {
                        triggerBounce(celebrate = true)
                    }
                }
            })
        }
        activeAnim = squash
        squash.start()
    }

    /**
     * Gentle snap back to rest if a touch is cancelled.
     */
    fun settleToRest() {
        cancelAnimations()
        mood = Mood.IDLE
        showPuff = false
        showSparkles = false
        invalidate()

        activeAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 100L
            val startSx = scaleX
            val startSy = scaleY
            val startTy = translationY
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                scaleX = startSx + (1f - startSx) * t
                scaleY = startSy + (1f - startSy) * t
                translationY = startTy * (1f - t)
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Logical pixel grid: 14 wide x 9 tall (plus side margin for puffs/sparkles)
        val unit = minOf((w - dp(10f)) / 14f, (h - dp(8f)) / 9f).coerceAtLeast(1f)
        val spriteW = unit * 14f
        val spriteH = unit * 9f
        val ox = (w - spriteW) * 0.5f
        val oy = h - dp(4f) - spriteH

        fun px(x: Float, y: Float, pw: Float, ph: Float, paint: Paint) {
            val left = ox + x * unit
            val top = oy + y * unit
            canvas.drawRect(left, top, left + pw * unit, top + ph * unit, paint)
        }

        // Main blocky body (10 x 6)
        px(2f, 1f, 10f, 6f, bodyPaint)

        // Side stubby arms (raised upward when HAPPY!)
        if (mood == Mood.HAPPY) {
            px(0f, 2.6f, 1f, 1.3f, bodyPaint)
            px(1f, 3.4f, 1f, 1.5f, bodyPaint)
            px(12f, 3.4f, 1f, 1.5f, bodyPaint)
            px(13f, 2.6f, 1f, 1.3f, bodyPaint)
        } else {
            px(0f, 4f, 2f, 1.7f, bodyPaint)
            px(12f, 4f, 2f, 1.7f, bodyPaint)
        }

        // Four stubby legs in two symmetrical pairs
        px(3f, 7f, 1.15f, 2f, bodyPaint)
        px(5f, 7f, 1.15f, 2f, bodyPaint)
        px(8f, 7f, 1.15f, 2f, bodyPaint)
        px(10f, 7f, 1.15f, 2f, bodyPaint)

        // Eyes by mood
        when (mood) {
            Mood.IDLE -> {
                px(4f, 2.3f, 1.1f, 2f, eyePaint)
                px(9f, 2.3f, 1.1f, 2f, eyePaint)
            }
            Mood.SQUASH -> {
                // Slightly wider cute squished eyes
                px(3.9f, 2.7f, 1.3f, 1.25f, eyePaint)
                px(8.8f, 2.7f, 1.3f, 1.25f, eyePaint)
            }
            Mood.BLINK -> {
                px(3.8f, 3.2f, 1.5f, 0.55f, eyePaint)
                px(8.7f, 3.2f, 1.5f, 0.55f, eyePaint)
            }
            Mood.HAPPY -> {
                // Cute pixel ^ ^ eyes
                px(3.8f, 2.8f, 0.55f, 0.55f, eyePaint)
                px(4.3f, 2.3f, 0.65f, 0.55f, eyePaint)
                px(4.9f, 2.8f, 0.55f, 0.55f, eyePaint)

                px(8.6f, 2.8f, 0.55f, 0.55f, eyePaint)
                px(9.1f, 2.3f, 0.65f, 0.55f, eyePaint)
                px(9.7f, 2.8f, 0.55f, 0.55f, eyePaint)
            }
        }

        // Tiny side puff pixels when squashed down
        if (showPuff) {
            px(-1.4f, 6.2f, 0.85f, 0.85f, puffPaint)
            px(-0.6f, 7.2f, 0.65f, 0.65f, puffPaint)
            px(14.55f, 6.2f, 0.85f, 0.85f, puffPaint)
            px(13.95f, 7.2f, 0.65f, 0.65f, puffPaint)
        }

        // Tiny amber sparkles when celebrating
        if (showSparkles) {
            px(0.2f, 0.2f, 0.8f, 0.8f, sparklePaint)
            px(-1.0f, 1.3f, 0.65f, 0.65f, sparklePaint)
            px(13.0f, 0.0f, 0.85f, 0.85f, sparklePaint)
            px(14.2f, 1.1f, 0.6f, 0.6f, sparklePaint)
        }
    }

    companion object {
        const val COLOR_BODY = "#D97757"
        const val COLOR_EYE = "#1A1614"
        const val COLOR_SPARKLE = "#F59E0B"
        const val COLOR_PUFF = "#DFC9B6"
    }
}
