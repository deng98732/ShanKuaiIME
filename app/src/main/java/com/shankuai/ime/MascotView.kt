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
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Crisp pixel-art mascot view for ShanKuaiIME.
 *
 * Always uses the uniform warm terracotta coral (#D97757) palette across all themes,
 * with:
 * - Grounded bottom-center squash-and-stretch bounce sequence
 * - Lightweight pixel firework particle bursts
 * - Pac-Man chomp animation for backspace deletion
 * - Evolution accessories for Lv.1..Lv.5
 */
class MascotView(context: Context) : View(context) {

    enum class Mood {
        IDLE,
        SQUASH,
        HAPPY,
        BLINK,
        CHOMP,
        ANGRY,
        SAD,
        DIZZY,
        SWEAT,
        STAR,
        SLEEP,
        WAVE
    }

    private data class Particle(
        val vx: Float,
        val vy: Float,
        val size: Float,
        val color: Int
    )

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

    private val sproutPaint = Paint().apply {
        color = Color.parseColor(COLOR_SPROUT)
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val crownPaint = Paint().apply {
        color = Color.parseColor(COLOR_SPARKLE)
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val lightLeafPaint = Paint().apply {
        color = Color.parseColor("#4ADE80")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val blushPaint = Paint().apply {
        color = Color.parseColor("#F4A287")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val capeLightPaint = Paint().apply {
        color = Color.parseColor("#3F8F79")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val wingLightPaint = Paint().apply {
        color = Color.parseColor("#FDE68A")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val wandStickPaint = Paint().apply {
        color = Color.parseColor("#78350F")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val tearPaint = Paint().apply {
        color = Color.parseColor("#60A5FA")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val nightcapPaint = Paint().apply {
        color = Color.parseColor("#64748B")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val nightcapLightPaint = Paint().apply {
        color = Color.parseColor("#94A3B8")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val moonPaint = Paint().apply {
        color = Color.parseColor("#FDE68A")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val particlePaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private val chompCutPath = Path()
    private val chompClearPaint = Paint().apply {
        color = Color.parseColor("#F8F3EA")
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    private var mood: Mood = Mood.IDLE
    private var ambientMood: Mood = Mood.IDLE
    private var showSparkles: Boolean = false
    private var showPuff: Boolean = false
    private var activeAnim: Animator? = null
    private var fireworkAnim: ValueAnimator? = null
    private var chompAnim: ValueAnimator? = null
    private var chompProgress: Float = 0f
    private var fireworkProgress: Float = 0f
    private var particles: List<Particle> = emptyList()

    var evolutionLevel: Int = 1
        set(value) {
            val clamped = value.coerceIn(1, 5)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    var geekGlasses: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    fun setBackdropColor(color: Int) {
        chompClearPaint.color = color
    }

    fun setAmbientMood(next: Mood) {
        if (ambientMood == next) return
        ambientMood = next
        if (activeAnim?.isRunning != true && chompAnim?.isRunning != true) {
            mood = ambientMood
            invalidate()
        }
    }

    /** Shows a quiet micro-expression without interrupting with chatty text bubbles. */
    fun triggerQuietMood(next: Mood, holdMs: Long = 1100L) {
        cancelAnimations()
        chompAnim?.cancel()
        chompAnim = null
        scaleX = 1f
        scaleY = 1f
        translationY = 0f
        mood = next
        showPuff = false
        showSparkles = next == Mood.STAR || next == Mood.WAVE
        invalidate()
        if (holdMs > 0L) {
            handler.postDelayed(resetMoodRunnable, holdMs)
        }
    }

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
            mood = ambientMood
            invalidate()
        }
    }
    private val resetMoodRunnable = Runnable {
        mood = ambientMood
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
        fireworkAnim?.cancel()
        chompAnim?.cancel()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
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

    /** Phase 1: Instant Q-bouncy squash down when a key is pressed (0ms -> 35ms). */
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

    /** Full typing bounce sequence triggered on key up / tap. */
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
                        mood = ambientMood
                        showSparkles = false
                        showPuff = false
                        invalidate()
                    }
                }
            })
            start()
        }
    }

    /** Quick joyful bounce with optional pixel firework burst. */
    fun triggerHappy(withFirework: Boolean = true, bigFirework: Boolean = false) {
        cancelAnimations()
        mood = Mood.SQUASH
        showPuff = true
        showSparkles = false
        invalidate()

        if (withFirework) {
            triggerFirework(big = bigFirework)
        }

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

    /** Lightweight pixel firework burst radiating around the mascot. */
    fun triggerFirework(big: Boolean = false) {
        fireworkAnim?.cancel()
        val count = if (big) 16 else 9
        val palette = intArrayOf(
            Color.parseColor("#F59E0B"),
            Color.parseColor("#D97757"),
            Color.parseColor("#FB923C"),
            Color.parseColor("#2F6F5E"),
            Color.parseColor("#FDE68A")
        )
        particles = List(count) { i ->
            val angle = (i.toFloat() / count) * (Math.PI * 2.0) + Random.nextFloat() * 0.35f
            val speed = (if (big) 22f else 15f) + Random.nextFloat() * (if (big) 12f else 8f)
            Particle(
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed - (if (big) 8f else 5f)).toFloat(),
                size = if (big) dp(2.8f) else dp(2.2f),
                color = palette[i % palette.size]
            )
        }
        fireworkAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (big) 540L else 380L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                fireworkProgress = anim.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    particles = emptyList()
                    fireworkProgress = 0f
                    invalidate()
                }
            })
            start()
        }
    }

    /** Pac-Man chomp animation when pressing backspace to delete text. */
    fun triggerPacmanChomp() {
        cancelAnimations()
        chompAnim?.cancel()
        mood = Mood.CHOMP
        showPuff = false
        showSparkles = false
        chompProgress = 0f
        invalidate()

        chompAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 190L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                chompProgress = anim.animatedValue as Float
                // Subtle forward/back chomp wobble
                val wobble = sin(chompProgress * Math.PI).toFloat()
                scaleX = 1f + wobble * 0.14f
                scaleY = 1f - wobble * 0.08f
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    scaleX = 1f
                    scaleY = 1f
                    chompProgress = 0f
                    mood = ambientMood
                    invalidate()
                }
            })
            start()
        }
    }

    fun setExpression(newMood: Mood, resetAfterMs: Long = 1400L) {
        handler.removeCallbacks(resetMoodRunnable)
        mood = newMood
        invalidate()
        if (resetAfterMs > 0L && newMood != Mood.IDLE) {
            handler.postDelayed(resetMoodRunnable, resetAfterMs)
        }
    }

    /** Gentle snap back to rest if a touch is cancelled. */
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

        // Logical pixel grid with extra space for wings/cape/crown
        val unit = minOf((w - dp(10f)) / 18f, (h - dp(8f)) / 12f).coerceAtLeast(1f)
        val spriteW = unit * 14f
        val spriteH = unit * 9f
        val ox = (w - spriteW) * 0.5f
        val oy = h - dp(4f) - spriteH

        fun px(x: Float, y: Float, pw: Float, ph: Float, paint: Paint) {
            val left = ox + x * unit
            val top = oy + y * unit
            canvas.drawRect(left, top, left + pw * unit, top + ph * unit, paint)
        }

        // Lv.5 golden pixel wings behind body
        if (evolutionLevel >= 5) {
            px(-2.2f, 1.0f, 2.5f, 1.2f, wingLightPaint)
            px(-3.2f, 2.0f, 3.0f, 1.2f, crownPaint)
            px(-2.0f, 3.1f, 2.0f, 1.0f, wingLightPaint)
            px(13.7f, 1.0f, 2.5f, 1.2f, wingLightPaint)
            px(14.2f, 2.0f, 3.0f, 1.2f, crownPaint)
            px(14.0f, 3.1f, 2.0f, 1.0f, wingLightPaint)
        }

        // Lv.3+ sage scarf/cape behind legs
        if (evolutionLevel >= 3) {
            px(1.6f, 5.3f, 10.8f, 1.5f, sproutPaint)
            px(0.2f, 5.8f, 1.6f, 1.5f, sproutPaint)
            px(-0.8f, 6.6f, 1.2f, 1.4f, capeLightPaint)
        }

        // Main blocky body (10 x 6)
        px(2f, 1f, 10f, 6f, bodyPaint)

        // Side stubby arms (raised upward when HAPPY or waving right arm on WAVE)
        when (mood) {
            Mood.HAPPY -> {
                px(0f, 2.6f, 1f, 1.3f, bodyPaint)
                px(1f, 3.4f, 1f, 1.5f, bodyPaint)
                px(12f, 3.4f, 1f, 1.5f, bodyPaint)
                px(13f, 2.6f, 1f, 1.3f, bodyPaint)
            }
            Mood.WAVE -> {
                px(0f, 4f, 2f, 1.7f, bodyPaint)
                px(12f, 3.2f, 1f, 1.6f, bodyPaint)
                px(13f, 2.0f, 1.2f, 1.5f, bodyPaint)
            }
            else -> {
                px(0f, 4f, 2f, 1.7f, bodyPaint)
                px(12f, 4f, 2f, 1.7f, bodyPaint)
            }
        }

        // Four stubby legs in two symmetrical pairs
        px(3f, 7f, 1.15f, 2f, bodyPaint)
        px(5f, 7f, 1.15f, 2f, bodyPaint)
        px(8f, 7f, 1.15f, 2f, bodyPaint)
        px(10f, 7f, 1.15f, 2f, bodyPaint)

        // Distinct evolution accessories for Lv.2..Lv.5
        when {
            evolutionLevel == 2 -> {
                px(6.5f, -0.8f, 1.0f, 1.8f, sproutPaint)
                px(4.6f, -1.7f, 2.0f, 1.1f, lightLeafPaint)
                px(7.4f, -2.1f, 2.0f, 1.1f, sproutPaint)
                px(2.6f, 4.3f, 1.3f, 0.8f, blushPaint)
                px(10.1f, 4.3f, 1.3f, 0.8f, blushPaint)
            }
            evolutionLevel == 3 -> {
                px(2f, 0.9f, 10f, 0.95f, sproutPaint)
                px(6.3f, 0.8f, 1.4f, 1.15f, crownPaint)
            }
            evolutionLevel >= 4 -> {
                // Big gold 3-point crown + magic wand
                px(3.5f, -0.2f, 7.0f, 1.2f, crownPaint)
                px(3.5f, -1.6f, 1.4f, 1.4f, crownPaint)
                px(6.3f, -2.2f, 1.4f, 2.0f, crownPaint)
                px(9.1f, -1.6f, 1.4f, 1.4f, crownPaint)
                px(14.0f, 1.4f, 0.8f, 4.2f, wandStickPaint)
                px(13.4f, 0.2f, 2.0f, 1.6f, crownPaint)
            }
        }
        if (evolutionLevel >= 5) {
            px(6.5f, -3.6f, 1.1f, 1.1f, wingLightPaint)
            px(2.0f, -2.6f, 0.9f, 0.9f, crownPaint)
            px(11.2f, -2.6f, 0.9f, 0.9f, crownPaint)
        }

        // Eyes & mouth by mood
        when (mood) {
            Mood.IDLE -> {
                px(4f, 2.3f, 1.1f, 2f, eyePaint)
                px(9f, 2.3f, 1.1f, 2f, eyePaint)
            }
            Mood.SQUASH -> {
                px(3.9f, 2.7f, 1.3f, 1.25f, eyePaint)
                px(8.8f, 2.7f, 1.3f, 1.25f, eyePaint)
            }
            Mood.BLINK -> {
                px(3.8f, 3.2f, 1.5f, 0.55f, eyePaint)
                px(8.7f, 3.2f, 1.5f, 0.55f, eyePaint)
            }
            Mood.HAPPY -> {
                px(3.8f, 2.8f, 0.55f, 0.55f, eyePaint)
                px(4.3f, 2.3f, 0.65f, 0.55f, eyePaint)
                px(4.9f, 2.8f, 0.55f, 0.55f, eyePaint)

                px(8.6f, 2.8f, 0.55f, 0.55f, eyePaint)
                px(9.1f, 2.3f, 0.65f, 0.55f, eyePaint)
                px(9.7f, 2.8f, 0.55f, 0.55f, eyePaint)
            }
            Mood.ANGRY -> {
                px(3.6f, 2.3f, 1.0f, 0.7f, eyePaint)
                px(4.5f, 2.9f, 1.0f, 1.1f, eyePaint)
                px(9.4f, 2.3f, 1.0f, 0.7f, eyePaint)
                px(8.5f, 2.9f, 1.0f, 1.1f, eyePaint)
            }
            Mood.SAD -> {
                px(3.8f, 3.2f, 1.5f, 0.6f, eyePaint)
                px(8.7f, 3.2f, 1.5f, 0.6f, eyePaint)
                px(4.3f, 4.1f, 0.6f, 1.1f, tearPaint)
                px(9.1f, 4.1f, 0.6f, 1.1f, tearPaint)
            }
            Mood.DIZZY -> {
                px(3.8f, 2.4f, 0.6f, 0.6f, eyePaint)
                px(4.8f, 2.4f, 0.6f, 0.6f, eyePaint)
                px(4.3f, 2.9f, 0.6f, 0.6f, eyePaint)
                px(3.8f, 3.4f, 0.6f, 0.6f, eyePaint)
                px(4.8f, 3.4f, 0.6f, 0.6f, eyePaint)
                px(8.6f, 2.4f, 0.6f, 0.6f, eyePaint)
                px(9.6f, 2.4f, 0.6f, 0.6f, eyePaint)
                px(9.1f, 2.9f, 0.6f, 0.6f, eyePaint)
                px(8.6f, 3.4f, 0.6f, 0.6f, eyePaint)
                px(9.6f, 3.4f, 0.6f, 0.6f, eyePaint)
            }
            Mood.SWEAT -> {
                // Slightly furrowed empathetic eyes + crisp pixel sweat drop on right brow
                px(3.6f, 2.5f, 1.2f, 0.7f, eyePaint)
                px(4.3f, 3.1f, 0.9f, 0.9f, eyePaint)
                px(9.2f, 2.5f, 1.2f, 0.7f, eyePaint)
                px(8.8f, 3.1f, 0.9f, 0.9f, eyePaint)
                px(11.3f, 1.6f, 0.7f, 0.7f, tearPaint)
                px(11.0f, 2.3f, 1.3f, 1.1f, tearPaint)
            }
            Mood.STAR -> {
                // Glowing golden-amber 4-point star eyes on successful copy/action
                px(4.1f, 1.9f, 0.9f, 2.8f, crownPaint)
                px(3.1f, 2.9f, 2.9f, 0.8f, crownPaint)
                px(9.1f, 1.9f, 0.9f, 2.8f, crownPaint)
                px(8.1f, 2.9f, 2.9f, 0.8f, crownPaint)
            }
            Mood.SLEEP -> {
                // Cozy folded pixel nightcap + peaceful closed eyes + tiny crescent dot
                px(2.6f, 0.2f, 7.6f, 1.0f, nightcapLightPaint)
                px(3.5f, -0.9f, 5.2f, 1.1f, nightcapPaint)
                px(5.0f, -1.9f, 3.2f, 1.0f, nightcapPaint)
                px(7.8f, -1.3f, 1.2f, 1.2f, moonPaint)
                px(3.7f, 3.3f, 1.8f, 0.55f, eyePaint)
                px(8.5f, 3.3f, 1.8f, 0.55f, eyePaint)
                px(13.2f, -1.2f, 1.0f, 1.0f, moonPaint)
                px(14.1f, -0.2f, 0.7f, 0.7f, moonPaint)
            }
            Mood.WAVE -> {
                px(4f, 2.3f, 1.1f, 2f, eyePaint)
                px(9f, 2.3f, 1.1f, 2f, eyePaint)
                // Warm sunrise glow dot near waving hand
                px(13.6f, -0.5f, 1.5f, 1.1f, crownPaint)
                px(13.2f, -1.2f, 0.7f, 0.7f, wingLightPaint)
                px(14.8f, -1.2f, 0.7f, 0.7f, wingLightPaint)
            }
            Mood.CHOMP -> {
                // Determined Pac-Man chomp eye + animated wedge mouth on the right side
                px(4.6f, 2.2f, 1.2f, 1.8f, eyePaint)
                val mouthOpen = sin(chompProgress * Math.PI).toFloat().coerceIn(0f, 1f)
                val cx = ox + 7.2f * unit
                val cy = oy + 4.3f * unit
                val spread = (0.3f + 2.1f * mouthOpen) * unit
                chompCutPath.reset()
                chompCutPath.moveTo(cx, cy)
                chompCutPath.lineTo(ox + 14.2f * unit, cy - spread)
                chompCutPath.lineTo(ox + 14.2f * unit, cy + spread)
                chompCutPath.close()
                canvas.drawPath(chompCutPath, chompClearPaint)

                // Little pixel pellet flying into the Pac-Man mouth
                val pelletX = 15.2f - chompProgress * 5.6f
                if (pelletX > 9.4f) {
                    px(pelletX, 3.7f, 1.15f, 1.15f, crownPaint)
                }
            }
        }

        // Cute programmer pixel glasses when Geek Code Mode is active
        if (geekGlasses && mood != Mood.CHOMP && mood != Mood.SLEEP) {
            px(3.2f, 2.0f, 2.8f, 0.45f, eyePaint)
            px(3.2f, 4.15f, 2.8f, 0.45f, eyePaint)
            px(3.0f, 2.0f, 0.45f, 2.6f, eyePaint)
            px(5.8f, 2.0f, 0.45f, 2.6f, eyePaint)
            px(8.0f, 2.0f, 2.8f, 0.45f, eyePaint)
            px(8.0f, 4.15f, 2.8f, 0.45f, eyePaint)
            px(7.8f, 2.0f, 0.45f, 2.6f, eyePaint)
            px(10.6f, 2.0f, 0.45f, 2.6f, eyePaint)
            px(6.1f, 2.75f, 1.9f, 0.45f, eyePaint)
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

        // Lightweight pixel firework particle burst
        if (particles.isNotEmpty() && fireworkProgress > 0f) {
            val centerX = w * 0.5f
            val centerY = oy + 3.2f * unit
            val alpha = ((1f - fireworkProgress) * 255f).toInt().coerceIn(0, 255)
            val gravity = 18f * fireworkProgress * fireworkProgress * density
            for (p in particles) {
                particlePaint.color = p.color
                particlePaint.alpha = alpha
                val pxPos = centerX + p.vx * fireworkProgress * density
                val pyPos = centerY + p.vy * fireworkProgress * density + gravity
                canvas.drawRect(pxPos, pyPos, pxPos + p.size, pyPos + p.size, particlePaint)
            }
        }
    }

    companion object {
        const val COLOR_BODY = "#D97757"
        const val COLOR_EYE = "#1A1614"
        const val COLOR_SPARKLE = "#F59E0B"
        const val COLOR_PUFF = "#DFC9B6"
        const val COLOR_SPROUT = "#2F6F5E"
    }
}
