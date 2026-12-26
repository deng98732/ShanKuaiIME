package com.shankuai.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import com.shankuai.ime.core.SummitGame
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Celeste-inspired Chapter 1 ("暖灯山脚") pixel platformer renderer.
 * Runs at display refresh rate while attached, and cleanly pauses when detached.
 */
class SummitGameView(
    context: Context,
    private val game: SummitGame = SummitGame()
) : View(context) {

    interface Listener {
        fun onHudUpdate(strawberries: Int, total: Int, meters: Int, reachedSummit: Boolean)
        fun onStrawberryCollected(count: Int)
        fun onCrystalShattered(count: Int)
        fun onExpectedKeyChanged(activePinyin: String?, typedCount: Int, nextChar: Char?)
        fun onSummitReached(strawberries: Int, deaths: Int)
    }

    var listener: Listener? = null
    var evolutionLevel: Int = 1

    private data class Snow(var x: Float, var y: Float, val speed: Float, val size: Float)
    private data class Spark(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Int)

    private val paint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = false
    }
    private val skyPaint = Paint()
    private val textPaint = Paint().apply {
        color = Color.parseColor("#FFFDF9")
        textSize = 26f
        isAntiAlias = true
        isFakeBoldText = true
    }
    private val spikePath = Path()

    private val stars = List(26) {
        Triple(Random.nextFloat(), Random.nextFloat() * 0.52f, Random.nextFloat() * 6f)
    }
    private val snow = List(22) {
        Snow(Random.nextFloat() * 440f, Random.nextFloat() * 280f, 18f + Random.nextFloat() * 26f, 2f + Random.nextFloat() * 2f)
    }
    private val sparks = mutableListOf<Spark>()

    private var lastFrameMs = 0L
    private var running = false
    private var lastHudMeters = -1
    private var lastHudStraw = -1
    private var lastHudSummit = false
    private var lastCrystalKey: String = ""
    private var shakeTimer = 0f
    private var legPhase = 0f

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running || !isAttachedToWindow) return
            val now = SystemClock.uptimeMillis()
            val dt = if (lastFrameMs == 0L) 0.016f else ((now - lastFrameMs).coerceIn(1L, 40L) / 1000f)
            lastFrameMs = now

            val worldViewW = 420f
            val ev = game.step(dt, viewportWidth = worldViewW)
            legPhase += dt * 16f
            if (shakeTimer > 0f) shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)

            when (ev) {
                SummitGame.Event.STRAWBERRY -> {
                    spawnSparks(game.playerX + 14f, game.playerY + 10f, Color.parseColor("#F59E0B"), 12)
                    spawnSparks(game.playerX + 14f, game.playerY + 10f, Color.parseColor("#F43F5E"), 8)
                    listener?.onStrawberryCollected(game.strawberriesCollected)
                }
                SummitGame.Event.SPRING -> {
                    spawnSparks(game.playerX + 14f, game.playerY + 24f, Color.parseColor("#93C5FD"), 8)
                }
                SummitGame.Event.DASH -> {
                    spawnSparks(game.playerX, game.playerY + 12f, Color.parseColor("#D97757"), 7)
                }
                SummitGame.Event.CRYSTAL_SHATTER -> {
                    shakeTimer = 0.14f
                    spawnSparks(game.playerX + 42f, game.playerY + 6f, Color.parseColor("#C084FC"), 14)
                    spawnSparks(game.playerX + 42f, game.playerY + 6f, Color.parseColor("#FDE68A"), 10)
                    listener?.onCrystalShattered(game.crystalsShattered)
                }
                SummitGame.Event.HURT -> {
                    shakeTimer = 0.22f
                    spawnSparks(game.playerX + 14f, game.playerY + 12f, Color.parseColor("#EF4444"), 10)
                }
                SummitGame.Event.SUMMIT -> {
                    spawnSparks(game.playerX + 14f, game.playerY - 12f, Color.parseColor("#FDE68A"), 20)
                    spawnSparks(game.playerX + 14f, game.playerY - 12f, Color.parseColor("#D97757"), 14)
                    listener?.onSummitReached(game.strawberriesCollected, game.deathCount)
                }
                else -> Unit
            }

            // Update snow & sparks
            for (s in snow) {
                s.y += s.speed * dt
                s.x -= 8f * dt
                if (s.y > 280f) { s.y = -4f; s.x = Random.nextFloat() * 440f }
                if (s.x < -8f) s.x = 440f
            }
            val it = sparks.iterator()
            while (it.hasNext()) {
                val sp = it.next()
                sp.life += dt
                sp.x += sp.vx * dt
                sp.y += sp.vy * dt + 140f * sp.life * dt
                if (sp.life > 0.5f) it.remove()
            }

            val ac = game.activeCrystal
            val crystalSig = if (ac == null) "" else "${ac.id}:${ac.typedCount}"
            if (crystalSig != lastCrystalKey) {
                lastCrystalKey = crystalSig
                listener?.onExpectedKeyChanged(ac?.pinyin, ac?.typedCount ?: 0, ac?.nextChar)
            }

            if (game.distanceMeters != lastHudMeters ||
                game.strawberriesCollected != lastHudStraw ||
                game.reachedSummit != lastHudSummit
            ) {
                lastHudMeters = game.distanceMeters
                lastHudStraw = game.strawberriesCollected
                lastHudSummit = game.reachedSummit
                listener?.onHudUpdate(game.strawberriesCollected, game.totalStrawberries, game.distanceMeters, game.reachedSummit)
            }

            invalidate()
            postOnAnimation(this)
        }
    }

    fun jump() = game.queueJump()

    fun dash() = game.triggerDash()

    fun typeKey(ch: Char) {
        val target = game.activeCrystal
        val ev = game.onKeyTyped(ch)
        if (ev == SummitGame.Event.CRYSTAL_HIT && target != null) {
            spawnSparks(target.x, target.y, Color.parseColor("#FDE68A"), 6)
        } else if (ev == SummitGame.Event.CRYSTAL_SHATTER && target != null) {
            shakeTimer = 0.14f
            spawnSparks(target.x, target.y, Color.parseColor("#C084FC"), 16)
            spawnSparks(target.x, target.y, Color.parseColor("#FDE68A"), 10)
            listener?.onCrystalShattered(game.crystalsShattered)
        }
        val ac = game.activeCrystal
        lastCrystalKey = if (ac == null) "" else "${ac.id}:${ac.typedCount}"
        listener?.onExpectedKeyChanged(ac?.pinyin, ac?.typedCount ?: 0, ac?.nextChar)
        invalidate()
    }

    fun restart() {
        game.reset()
        sparks.clear()
        lastHudMeters = -1
        lastHudStraw = -1
        lastHudSummit = false
        lastCrystalKey = ""
        listener?.onHudUpdate(0, game.totalStrawberries, 0, false)
        val ac = game.activeCrystal
        listener?.onExpectedKeyChanged(ac?.pinyin, ac?.typedCount ?: 0, ac?.nextChar)
        invalidate()
    }

    fun switchChapter(chapter: SummitGame.Chapter) {
        game.switchChapter(chapter)
        sparks.clear()
        lastHudMeters = -1
        lastHudStraw = -1
        lastHudSummit = false
        lastCrystalKey = ""
        updateSkyShader()
        listener?.onHudUpdate(0, game.totalStrawberries, 0, false)
        val ac = game.activeCrystal
        listener?.onExpectedKeyChanged(ac?.pinyin, ac?.typedCount ?: 0, ac?.nextChar)
        invalidate()
    }

    fun currentChapter(): SummitGame.Chapter = game.chapter

    private fun updateSkyShader() {
        val h = height.toFloat().coerceAtLeast(1f)
        val (topCol, botCol) = when (game.chapter) {
            SummitGame.Chapter.NIGHT_CABIN -> Color.parseColor("#14172E") to Color.parseColor("#2B3157")
            SummitGame.Chapter.PINK_CLIFFS -> Color.parseColor("#818CF8") to Color.parseColor("#F9A8D4")
            SummitGame.Chapter.GOLDEN_SUMMIT -> Color.parseColor("#4C1D95") to Color.parseColor("#FDBA74")
        }
        skyPaint.shader = LinearGradient(0f, 0f, 0f, h, topCol, botCol, Shader.TileMode.CLAMP)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        lastFrameMs = 0L
        postOnAnimation(frameRunnable)
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(frameRunnable)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateSkyShader()
    }

    private fun spawnSparks(x: Float, y: Float, color: Int, count: Int) {
        repeat(count) { i ->
            val ang = (Math.PI * 2.0 * i / count) + Random.nextFloat() * 0.4f
            val spd = 45f + Random.nextFloat() * 75f
            sparks.add(Spark(x, y, (cos(ang) * spd).toFloat(), (sin(ang) * spd - 30f).toFloat(), 0f, color))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Sky gradient
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        // Uniform scale mapping virtual 420x280 world cleanly to view
        val sx = w / 420f
        val sy = h / 280f
        val time = SystemClock.uptimeMillis() / 1000f

        canvas.save()
        if (shakeTimer > 0f) {
            val mag = (shakeTimer / 0.22f) * 5f
            canvas.translate((Random.nextFloat() - 0.5f) * mag, (Random.nextFloat() - 0.5f) * mag)
        }
        canvas.scale(sx, sy)

        // Twinkling stars (night & summit) or rising golden sun glow (summit)
        when (game.chapter) {
            SummitGame.Chapter.NIGHT_CABIN -> {
                for ((rx, ry, phase) in stars) {
                    val alpha = (140 + 115 * sin(time * 2.2f + phase)).toInt().coerceIn(80, 255)
                    paint.color = Color.argb(alpha, 254, 243, 199)
                    canvas.drawRect(rx * 420f, ry * 280f, rx * 420f + 2.6f, ry * 280f + 2.6f, paint)
                }
            }
            SummitGame.Chapter.PINK_CLIFFS -> {
                // Soft pink pixel drifting clouds
                paint.color = Color.argb(145, 252, 231, 243)
                val cOff = (time * 10f) % 180f
                var cx = -cOff
                while (cx < 460f) {
                    canvas.drawRect(cx, 38f, cx + 68f, 52f, paint)
                    canvas.drawRect(cx + 14f, 28f, cx + 52f, 40f, paint)
                    cx += 180f
                }
            }
            SummitGame.Chapter.GOLDEN_SUMMIT -> {
                paint.color = Color.argb(95, 254, 240, 138)
                canvas.drawCircle(310f, 92f, 54f, paint)
                paint.color = Color.parseColor("#FEF08A")
                canvas.drawCircle(310f, 92f, 28f, paint)
            }
        }

        // Far parallax mountain range tuned to each chapter palette
        val cam = game.cameraX
        paint.color = when (game.chapter) {
            SummitGame.Chapter.NIGHT_CABIN -> Color.parseColor("#212645")
            SummitGame.Chapter.PINK_CLIFFS -> Color.parseColor("#6D5B8C")
            SummitGame.Chapter.GOLDEN_SUMMIT -> Color.parseColor("#9A3412")
        }
        val farOff = (cam * 0.18f) % 160f
        var mx = -farOff - 40f
        while (mx < 460f) {
            canvas.drawRect(mx, 155f, mx + 110f, 280f, paint)
            canvas.drawRect(mx + 22f, 125f, mx + 68f, 155f, paint)
            canvas.drawRect(mx + 34f, 108f, mx + 48f, 125f, paint)
            mx += 160f
        }

        // Mid silhouettes
        paint.color = when (game.chapter) {
            SummitGame.Chapter.NIGHT_CABIN -> Color.parseColor("#1D3338")
            SummitGame.Chapter.PINK_CLIFFS -> Color.parseColor("#4C3D63")
            SummitGame.Chapter.GOLDEN_SUMMIT -> Color.parseColor("#7C2D12")
        }
        val midOff = (cam * 0.36f) % 120f
        var tx = -midOff - 20f
        while (tx < 460f) {
            canvas.drawRect(tx + 12f, 190f, tx + 24f, 280f, paint)
            canvas.drawRect(tx + 4f, 206f, tx + 32f, 224f, paint)
            canvas.drawRect(tx + 8f, 186f, tx + 28f, 206f, paint)
            canvas.drawRect(tx + 13f, 170f, tx + 23f, 186f, paint)
            tx += 120f
        }

        // World space elements
        canvas.save()
        canvas.translate(-cam, 0f)

        // Start cabin & warm glowing streetlamp (Chapter 1 signature landmark)
        if (game.chapter == SummitGame.Chapter.NIGHT_CABIN && cam < 360f) {
            drawCozyCabin(canvas, 34f, 240f)
            drawStreetLamp(canvas, 172f, 240f)
        }

        // Platforms (snow-capped dark slate cliff tiles)
        for (p in game.platforms) {
            if (p.x + p.w < cam - 30f || p.x > cam + 450f) continue
            if (p.hasSpring) {
                // Blue bouncy spring cloud!
                paint.color = Color.parseColor("#93C5FD")
                canvas.drawRect(p.x, p.y - 4f, p.x + p.w, p.y + 6f, paint)
                paint.color = Color.parseColor("#E0F2FE")
                canvas.drawRect(p.x + 6f, p.y - 9f, p.x + p.w - 6f, p.y - 2f, paint)
                paint.color = Color.parseColor("#475569")
                canvas.drawRect(p.x + 14f, p.y + 6f, p.x + p.w - 14f, p.y + 11f, paint)
            } else {
                val (rockMain, rockHi, capCol, capShade) = when (game.chapter) {
                    SummitGame.Chapter.NIGHT_CABIN -> arrayOf("#2E2633", "#453B4C", "#E2E8F0", "#CBD5E1")
                    SummitGame.Chapter.PINK_CLIFFS -> arrayOf("#3B2B45", "#583E63", "#F5D0FE", "#E879F9")
                    SummitGame.Chapter.GOLDEN_SUMMIT -> arrayOf("#451A03", "#78350F", "#FEF08A", "#F59E0B")
                }
                paint.color = Color.parseColor(rockMain)
                canvas.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, paint)
                paint.color = Color.parseColor(rockHi)
                canvas.drawRect(p.x + 4f, p.y + 12f, p.x + p.w - 4f, p.y + 22f, paint)
                paint.color = Color.parseColor(capCol)
                canvas.drawRect(p.x, p.y, p.x + p.w, p.y + 8f, paint)
                paint.color = Color.parseColor(capShade)
                canvas.drawRect(p.x + 6f, p.y + 8f, p.x + p.w - 10f, p.y + 12f, paint)
            }
        }

        // Spikes (high contrast crimson-tipped triangles)
        for (sp in game.spikes) {
            if (sp.x + sp.w < cam - 20f || sp.x > cam + 440f) continue
            val count = (sp.w / 12f).toInt().coerceAtLeast(2)
            val step = sp.w / count
            for (i in 0 until count) {
                val bx = sp.x + i * step
                spikePath.reset()
                spikePath.moveTo(bx, sp.y)
                spikePath.lineTo(bx + step * 0.5f, sp.y - 14f)
                spikePath.lineTo(bx + step, sp.y)
                spikePath.close()
                paint.color = Color.parseColor("#F1F5F9")
                canvas.drawPath(spikePath, paint)
                paint.color = Color.parseColor("#E11D48")
                canvas.drawRect(bx + step * 0.35f, sp.y - 14f, bx + step * 0.65f, sp.y - 9f, paint)
            }
        }

        // Floating glowing pixel strawberries!
        for (s in game.strawberries) {
            if (s.collected || s.x < cam - 30f || s.x > cam + 450f) continue
            val bob = sin(time * 4f + s.id) * 4f
            drawStrawberry(canvas, s.x, s.y + bob)
        }

        // Floating purple pinyin crystals (type to shatter & refresh dash!)
        for (c in game.crystals) {
            if (c.shattered || c.x < cam - 40f || c.x > cam + 460f) continue
            val bob = sin(time * 3.5f + c.id * 1.4f) * 3.5f
            drawCrystal(canvas, c.x, c.y + bob, c)
        }

        // Summit flag at the finish ridge
        drawSummitFlag(canvas, game.summitX, 206f, time)

        // Dash translucent coral afterimages
        for (a in game.afterimages) {
            paint.color = Color.argb((a.alpha * 150).toInt().coerceIn(0, 180), 217, 119, 87)
            canvas.drawRect(a.x + 2f, a.y + 2f, a.x + 26f, a.y + 20f, paint)
        }

        // Player mascot (uniform flat terracotta coral #D97757 + scarf + evolution gear)
        drawMascotSprite(canvas, game.playerX, game.playerY, time)

        // Sparks
        for (sp in sparks) {
            val alpha = ((1f - sp.life / 0.5f) * 255f).toInt().coerceIn(0, 255)
            paint.color = sp.color
            paint.alpha = alpha
            canvas.drawRect(sp.x, sp.y, sp.x + 4f, sp.y + 4f, paint)
        }
        paint.alpha = 255

        canvas.restore() // end world space

        // Chapter weather particles: snow / diagonal twilight rain / rising golden embers
        when (game.chapter) {
            SummitGame.Chapter.NIGHT_CABIN -> {
                for (s in snow) {
                    paint.color = Color.argb(190, 241, 245, 249)
                    canvas.drawRect(s.x, s.y, s.x + s.size, s.y + s.size, paint)
                }
            }
            SummitGame.Chapter.PINK_CLIFFS -> {
                paint.color = Color.argb(150, 248, 250, 252)
                for (s in snow) {
                    canvas.drawLine(s.x, s.y, s.x - 5f, s.y + 12f, paint)
                }
            }
            SummitGame.Chapter.GOLDEN_SUMMIT -> {
                for (s in snow) {
                    paint.color = Color.argb(180, 254, 240, 138)
                    val ry = (280f - s.y)
                    canvas.drawRect(s.x, ry, s.x + s.size, ry + s.size, paint)
                }
            }
        }

        // Classic Celeste-style dialogue banner on reaching the summit
        if (game.reachedSummit) {
            paint.color = Color.parseColor("#211A2E")
            canvas.drawRect(44f, 64f, 376f, 146f, paint)
            paint.color = Color.parseColor("#F59E0B")
            canvas.drawRect(44f, 64f, 376f, 68f, paint)
            canvas.drawRect(44f, 142f, 376f, 146f, paint)
            canvas.drawRect(44f, 64f, 48f, 146f, paint)
            canvas.drawRect(372f, 64f, 376f, 146f, paint)
            // Portrait frame
            paint.color = Color.parseColor("#3A2E4D")
            canvas.drawRect(58f, 78f, 108f, 128f, paint)
            drawMascotSprite(canvas, 68f, 92f, time)
            textPaint.textSize = 15f
            textPaint.color = Color.parseColor("#FDE68A")
            val bannerTitle = if (game.chapter == SummitGame.Chapter.GOLDEN_SUMMIT) {
                "🎉 三章全部登顶！"
            } else {
                "登顶啦！${game.chapter.shortName}通关"
            }
            canvas.drawText(bannerTitle, 122f, 98f, textPaint)
            textPaint.textSize = 13f
            textPaint.color = Color.parseColor("#FFFDF9")
            canvas.drawText("收集草莓 ${game.strawberriesCollected}/${game.totalStrawberries}  ·  重摔 ${game.deathCount} 次", 122f, 124f, textPaint)
        }

        canvas.restore()
    }

    private fun drawCozyCabin(canvas: Canvas, x: Float, floorY: Float) {
        // Cabin walls
        paint.color = Color.parseColor("#6B4226")
        canvas.drawRect(x, floorY - 46f, x + 76f, floorY, paint)
        // Warm glowing windows
        paint.color = Color.parseColor("#FDE68A")
        canvas.drawRect(x + 12f, floorY - 28f, x + 28f, floorY - 14f, paint)
        canvas.drawRect(x + 48f, floorY - 28f, x + 64f, floorY - 14f, paint)
        // Door
        paint.color = Color.parseColor("#452715")
        canvas.drawRect(x + 32f, floorY - 26f, x + 44f, floorY, paint)
        // Snow roof
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawRect(x - 6f, floorY - 56f, x + 82f, floorY - 44f, paint)
        // Chimney
        paint.color = Color.parseColor("#475569")
        canvas.drawRect(x + 54f, floorY - 72f, x + 68f, floorY - 56f, paint)
    }

    private fun drawStreetLamp(canvas: Canvas, x: Float, floorY: Float) {
        paint.color = Color.argb(65, 253, 230, 138)
        canvas.drawCircle(x + 3f, floorY - 56f, 22f, paint)
        paint.color = Color.parseColor("#334155")
        canvas.drawRect(x, floorY - 54f, x + 5f, floorY, paint)
        paint.color = Color.parseColor("#FDE68A")
        canvas.drawRect(x - 3f, floorY - 62f, x + 8f, floorY - 52f, paint)
    }

    private fun drawStrawberry(canvas: Canvas, cx: Float, cy: Float) {
        paint.color = Color.argb(75, 244, 63, 94)
        canvas.drawCircle(cx, cy, 14f, paint)
        paint.color = Color.parseColor("#E11D48")
        canvas.drawRect(cx - 7f, cy - 5f, cx + 7f, cy + 7f, paint)
        canvas.drawRect(cx - 4f, cy + 7f, cx + 4f, cy + 10f, paint)
        paint.color = Color.parseColor("#FDE68A")
        canvas.drawRect(cx - 3f, cy - 1f, cx - 1f, cy + 1f, paint)
        canvas.drawRect(cx + 2f, cy + 2f, cx + 4f, cy + 4f, paint)
        paint.color = Color.parseColor("#4ADE80")
        canvas.drawRect(cx - 6f, cy - 9f, cx + 6f, cy - 5f, paint)
    }

    private fun drawCrystal(canvas: Canvas, cx: Float, cy: Float, c: SummitGame.Crystal) {
        // Outer purple glow
        paint.color = Color.argb(72, 168, 85, 247)
        canvas.drawCircle(cx, cy, 19f, paint)
        // Diamond pixel crystal body
        spikePath.reset()
        spikePath.moveTo(cx, cy - 16f)
        spikePath.lineTo(cx + 12f, cy)
        spikePath.lineTo(cx, cy + 16f)
        spikePath.lineTo(cx - 12f, cy)
        spikePath.close()
        paint.color = Color.parseColor("#9333EA")
        canvas.drawPath(spikePath, paint)
        // Inner highlight facet
        paint.color = Color.parseColor("#E9D5FF")
        canvas.drawRect(cx - 4f, cy - 8f, cx, cy - 1f, paint)
        paint.color = Color.parseColor("#C084FC")
        canvas.drawRect(cx, cy - 6f, cx + 4f, cy + 4f, paint)

        // Floating dark-plum typing tag above crystal
        val tagW = (c.pinyin.length * 10f + 16f).coerceAtLeast(38f)
        val left = cx - tagW * 0.5f
        val top = cy - 40f
        paint.color = Color.parseColor("#211A2E")
        canvas.drawRect(left, top, left + tagW, top + 19f, paint)
        paint.color = Color.parseColor("#D97757")
        canvas.drawRect(left, top, left + tagW, top + 2f, paint)
        canvas.drawRect(left, top + 17f, left + tagW, top + 19f, paint)
        canvas.drawRect(left, top, left + 2f, top + 19f, paint)
        canvas.drawRect(left + tagW - 2f, top, left + tagW, top + 19f, paint)

        textPaint.textSize = 13f
        val typed = c.pinyin.substring(0, c.typedCount.coerceAtMost(c.pinyin.length))
        val remain = c.pinyin.substring(c.typedCount.coerceAtMost(c.pinyin.length))
        val typedW = textPaint.measureText(typed)
        val startX = cx - textPaint.measureText(c.pinyin) * 0.5f
        if (typed.isNotEmpty()) {
            textPaint.color = Color.parseColor("#FDE68A")
            canvas.drawText(typed, startX, top + 14f, textPaint)
        }
        textPaint.color = Color.parseColor("#FFFDF9")
        canvas.drawText(remain, startX + typedW, top + 14f, textPaint)
    }

    private fun drawSummitFlag(canvas: Canvas, x: Float, floorY: Float, time: Float) {
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawRect(x, floorY - 66f, x + 5f, floorY, paint)
        val wave = sin(time * 5f) * 3f
        paint.color = Color.parseColor("#D97757")
        canvas.drawRect(x + 5f, floorY - 64f, x + 36f, floorY - 46f + wave * 0.4f, paint)
        paint.color = Color.parseColor("#FDE68A")
        canvas.drawRect(x + 12f, floorY - 58f, x + 20f, floorY - 52f, paint)
    }

    private fun drawMascotSprite(canvas: Canvas, x: Float, y: Float, time: Float) {
        val u = 2.4f
        // Flowing sage scarf trail (Alto / Celeste vibe)
        val wave = sin(time * 12f) * 3f
        paint.color = Color.parseColor("#2F6F5E")
        canvas.drawRect(x - 10f, y + 10f + wave, x + 4f, y + 14f + wave, paint)
        canvas.drawRect(x - 18f, y + 12f - wave * 0.6f, x - 9f, y + 16f - wave * 0.6f, paint)

        // Core terracotta body
        paint.color = Color.parseColor(MascotView.COLOR_BODY)
        canvas.drawRect(x + 2 * u, y + 1 * u, x + 12 * u, y + 7 * u, paint)
        // Stubby side arms
        canvas.drawRect(x, y + 4 * u, x + 2 * u, y + 5.7f * u, paint)
        canvas.drawRect(x + 12 * u, y + 4 * u, x + 14 * u, y + 5.7f * u, paint)
        // Four running legs
        val lift = if (game.onGround) sin(legPhase) * 2.5f else 0f
        canvas.drawRect(x + 3 * u, y + 7 * u + lift, x + 4.2f * u, y + 9 * u + lift, paint)
        canvas.drawRect(x + 5 * u, y + 7 * u - lift, x + 6.2f * u, y + 9 * u - lift, paint)
        canvas.drawRect(x + 8 * u, y + 7 * u + lift, x + 9.2f * u, y + 9 * u + lift, paint)
        canvas.drawRect(x + 10 * u, y + 7 * u - lift, x + 11.2f * u, y + 9 * u - lift, paint)

        // Evolution crown if Lv.3+
        if (evolutionLevel >= 3) {
            paint.color = Color.parseColor("#F59E0B")
            canvas.drawRect(x + 4 * u, y - 0.5f * u, x + 10 * u, y + 0.8f * u, paint)
            canvas.drawRect(x + 4 * u, y - 1.7f * u, x + 5.2f * u, y - 0.5f * u, paint)
            canvas.drawRect(x + 6.4f * u, y - 2.2f * u, x + 7.6f * u, y - 0.5f * u, paint)
            canvas.drawRect(x + 8.8f * u, y - 1.7f * u, x + 10 * u, y - 0.5f * u, paint)
        }

        // Dark eyes
        paint.color = Color.parseColor(MascotView.COLOR_EYE)
        canvas.drawRect(x + 4 * u, y + 2.3f * u, x + 5.1f * u, y + 4.3f * u, paint)
        canvas.drawRect(x + 9 * u, y + 2.3f * u, x + 10.1f * u, y + 4.3f * u, paint)
    }
}
