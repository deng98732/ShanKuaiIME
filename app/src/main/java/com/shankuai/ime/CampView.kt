package com.shankuai.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import com.shankuai.ime.core.CampDecor
import kotlin.math.sin
import kotlin.random.Random

/**
 * Cozy Celeste-inspired starry night mountain cabin camp ("暖夜山屋营地").
 * Dynamically renders unlocked Ink-Drop decorations and a pixel portrait dialogue box.
 */
class CampView(context: Context) : View(context) {

    var unlockedIds: Set<String> = emptySet()
        set(value) {
            field = value
            invalidate()
        }

    var evolutionLevel: Int = 1
        set(value) {
            field = value.coerceIn(1, 5)
            invalidate()
        }

    var dialogueText: String = "再翻过前面那座绯云崖，我们就到山顶啦！"
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = false
    }
    private val skyPaint = Paint()
    private val textPaint = Paint().apply {
        color = Color.parseColor("#FFFDF9")
        textSize = 14f
        isAntiAlias = true
        isFakeBoldText = true
    }

    private val stars = List(20) {
        Triple(Random.nextFloat(), Random.nextFloat() * 0.45f, Random.nextFloat() * 6f)
    }

    private var running = false
    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!running || !isAttachedToWindow) return
            invalidate()
            postOnAnimation(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        postOnAnimation(tickRunnable)
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(tickRunnable)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.parseColor("#111328"),
            Color.parseColor("#252B4F"),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, skyPaint)
        val t = SystemClock.uptimeMillis() / 1000f

        canvas.save()
        canvas.scale(w / 420f, h / 220f)

        // Twinkling stars + crescent moon
        for ((rx, ry, ph) in stars) {
            val a = (130 + 120 * sin(t * 2f + ph)).toInt().coerceIn(70, 255)
            paint.color = Color.argb(a, 254, 243, 199)
            canvas.drawRect(rx * 420f, ry * 220f + 72f, rx * 420f + 2.4f, ry * 220f + 74.4f, paint)
        }
        paint.color = Color.parseColor("#FEF08A")
        canvas.drawCircle(358f, 108f, 12f, paint)
        paint.color = Color.parseColor("#1B1F3B")
        canvas.drawCircle(363f, 105f, 10f, paint)

        // Distant mountain silhouette
        paint.color = Color.parseColor("#1F2544")
        canvas.drawRect(0f, 148f, 180f, 220f, paint)
        canvas.drawRect(40f, 124f, 120f, 148f, paint)
        canvas.drawRect(220f, 140f, 420f, 220f, paint)
        canvas.drawRect(270f, 118f, 360f, 140f, paint)

        // Snowy ridge ground
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawRect(0f, 186f, 420f, 220f, paint)
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawRect(0f, 184f, 420f, 196f, paint)

        // Pine trees flanking cabin
        drawPine(canvas, 30f, 186f)
        drawPine(canvas, 364f, 186f)

        // Cozy wooden cabin
        val cx = 132f
        val fy = 186f
        paint.color = Color.parseColor("#6B4226")
        canvas.drawRect(cx, fy - 48f, cx + 92f, fy, paint)
        // Warm windows
        paint.color = Color.parseColor("#FDE68A")
        canvas.drawRect(cx + 14f, fy - 30f, cx + 32f, fy - 14f, paint)
        canvas.drawRect(cx + 60f, fy - 30f, cx + 78f, fy - 14f, paint)
        // Door
        paint.color = Color.parseColor("#452715")
        canvas.drawRect(cx + 39f, fy - 28f, cx + 53f, fy, paint)
        // Snow roof
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawRect(cx - 8f, fy - 58f, cx + 100f, fy - 46f, paint)
        // Chimney + rising smoke puffs
        paint.color = Color.parseColor("#475569")
        canvas.drawRect(cx + 64f, fy - 74f, cx + 78f, fy - 58f, paint)
        for (i in 0..2) {
            val lift = ((t * 14f + i * 11f) % 30f)
            val a = ((1f - lift / 30f) * 140f).toInt().coerceIn(0, 140)
            paint.color = Color.argb(a, 226, 232, 240)
            canvas.drawRect(cx + 67f + sin(t + i) * 3f, fy - 80f - lift, cx + 75f + sin(t + i) * 3f, fy - 73f - lift, paint)
        }

        // Unlockable Decor 1: Roof fairy lights
        if (CampDecor.Item.LIGHTS.id in unlockedIds) {
            val cols = arrayOf("#FDE68A", "#FB923C", "#F9A8D4", "#4ADE80")
            for (i in 0..7) {
                val lx = cx - 2f + i * 13f
                val ly = fy - 45f + (if (i % 2 == 0) 2f else 5f)
                paint.color = Color.parseColor(cols[(i + (t * 2).toInt()) % cols.size])
                canvas.drawRect(lx, ly, lx + 5f, ly + 5f, paint)
            }
        }

        // Unlockable Decor 2: Warm streetlamp
        if (CampDecor.Item.LANTERN.id in unlockedIds) {
            val lx = 86f
            paint.color = Color.argb(75, 253, 230, 138)
            canvas.drawCircle(lx + 3f, fy - 54f, 24f + sin(t * 2f) * 2f, paint)
            paint.color = Color.parseColor("#334155")
            canvas.drawRect(lx, fy - 54f, lx + 5f, fy, paint)
            paint.color = Color.parseColor("#FEF08A")
            canvas.drawRect(lx - 4f, fy - 62f, lx + 9f, fy - 52f, paint)
        }

        // Unlockable Decor 3: Red pixel mailbox
        if (CampDecor.Item.MAILBOX.id in unlockedIds) {
            val mx = 240f
            paint.color = Color.parseColor("#475569")
            canvas.drawRect(mx + 6f, fy - 18f, mx + 10f, fy, paint)
            paint.color = Color.parseColor("#DC2626")
            canvas.drawRect(mx, fy - 28f, mx + 16f, fy - 16f, paint)
            paint.color = Color.parseColor("#FDE68A")
            canvas.drawRect(mx + 12f, fy - 33f, mx + 15f, fy - 26f, paint)
        }

        // Unlockable Decor 4: Animated crackling campfire
        if (CampDecor.Item.CAMPFIRE.id in unlockedIds) {
            val fx = 282f
            paint.color = Color.argb(80, 251, 146, 60)
            canvas.drawCircle(fx + 10f, fy - 10f, 22f + sin(t * 7f) * 3f, paint)
            paint.color = Color.parseColor("#78350F")
            canvas.drawRect(fx, fy - 4f, fx + 20f, fy, paint)
            val flicker = sin(t * 14f) * 3f
            paint.color = Color.parseColor("#EA580C")
            canvas.drawRect(fx + 3f, fy - 18f - flicker, fx + 17f, fy - 4f, paint)
            paint.color = Color.parseColor("#FDE68A")
            canvas.drawRect(fx + 7f, fy - 13f - flicker * 0.6f, fx + 13f, fy - 4f, paint)
            // Floating ember
            val ey = fy - 22f - ((t * 18f) % 24f)
            paint.color = Color.parseColor("#FDE68A")
            canvas.drawRect(fx + 9f + sin(t * 4f) * 4f, ey, fx + 12f + sin(t * 4f) * 4f, ey + 3f, paint)
        }

        // Our resting terracotta mascot beside the camp!
        val bob = sin(t * 3f) * 1.4f
        drawMiniMascot(canvas, 314f, fy - 24f + bob, 2.3f)

        // Top classic Celeste-style dark-plum gold-cornered dialogue box
        paint.color = Color.parseColor("#211A2E")
        canvas.drawRect(14f, 12f, 406f, 70f, paint)
        paint.color = Color.parseColor("#F59E0B")
        canvas.drawRect(14f, 12f, 406f, 15f, paint)
        canvas.drawRect(14f, 67f, 406f, 70f, paint)
        canvas.drawRect(14f, 12f, 17f, 70f, paint)
        canvas.drawRect(403f, 12f, 406f, 70f, paint)
        // Portrait frame on left
        paint.color = Color.parseColor("#3A2E4D")
        canvas.drawRect(24f, 20f, 66f, 62f, paint)
        drawMiniMascot(canvas, 31f, 31f, 2.2f)

        textPaint.color = Color.parseColor("#FFFDF9")
        textPaint.textSize = 13.5f
        val line = if (dialogueText.length > 19) dialogueText.substring(0, 19) else dialogueText
        val line2 = if (dialogueText.length > 19) dialogueText.substring(19).take(19) else ""
        if (line2.isEmpty()) {
            canvas.drawText(line, 78f, 46f, textPaint)
        } else {
            canvas.drawText(line, 78f, 37f, textPaint)
            canvas.drawText(line2, 78f, 55f, textPaint)
        }
        // Bouncing gold continue dot
        paint.color = Color.parseColor("#FDE68A")
        canvas.drawRect(386f, 54f + sin(t * 6f) * 2f, 394f, 59f + sin(t * 6f) * 2f, paint)

        canvas.restore()
    }

    private fun drawPine(canvas: Canvas, x: Float, floorY: Float) {
        paint.color = Color.parseColor("#1D3338")
        canvas.drawRect(x + 12f, floorY - 40f, x + 22f, floorY, paint)
        canvas.drawRect(x, floorY - 22f, x + 34f, floorY - 10f, paint)
        canvas.drawRect(x + 5f, floorY - 38f, x + 29f, floorY - 22f, paint)
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawRect(x + 5f, floorY - 40f, x + 29f, floorY - 35f, paint)
    }

    private fun drawMiniMascot(canvas: Canvas, x: Float, y: Float, u: Float) {
        if (evolutionLevel >= 3) {
            paint.color = Color.parseColor("#2F6F5E")
            canvas.drawRect(x - 4f, y + 5.3f * u, x + 12f * u, y + 6.8f * u, paint)
        }
        paint.color = Color.parseColor(MascotView.COLOR_BODY)
        canvas.drawRect(x + 2 * u, y + 1 * u, x + 12 * u, y + 7 * u, paint)
        canvas.drawRect(x, y + 4 * u, x + 2 * u, y + 5.7f * u, paint)
        canvas.drawRect(x + 12 * u, y + 4 * u, x + 14 * u, y + 5.7f * u, paint)
        canvas.drawRect(x + 3 * u, y + 7 * u, x + 4.2f * u, y + 9 * u, paint)
        canvas.drawRect(x + 5 * u, y + 7 * u, x + 6.2f * u, y + 9 * u, paint)
        canvas.drawRect(x + 8 * u, y + 7 * u, x + 9.2f * u, y + 9 * u, paint)
        canvas.drawRect(x + 10 * u, y + 7 * u, x + 11.2f * u, y + 9 * u, paint)
        if (evolutionLevel >= 3) {
            paint.color = Color.parseColor("#F59E0B")
            canvas.drawRect(x + 4 * u, y - 0.5f * u, x + 10 * u, y + 0.8f * u, paint)
            canvas.drawRect(x + 6.4f * u, y - 2.0f * u, x + 7.6f * u, y - 0.5f * u, paint)
        }
        paint.color = Color.parseColor(MascotView.COLOR_EYE)
        canvas.drawRect(x + 4 * u, y + 2.3f * u, x + 5.1f * u, y + 4.3f * u, paint)
        canvas.drawRect(x + 9 * u, y + 2.3f * u, x + 10.1f * u, y + 4.3f * u, paint)
    }
}
