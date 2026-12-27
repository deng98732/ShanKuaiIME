package com.shankuai.ime.core

/**
 * Pure Kotlin 2D platformer engine for "山快登顶" (Phase 1: 暖灯山脚).
 *
 * Includes Celeste-inspired feel mechanics:
 * - Coyote time (0.11s grace window after leaving a ledge)
 * - Jump buffering (0.12s early press window before landing)
 * - Double jump + horizontal Dash with afterimage trail (refreshed by landing or spring cloud)
 * - High-risk upper bonus ledges with glowing floating strawberries (12 per chapter)
 * - Instant zero-friction respawn at the nearest safe checkpoint
 */
class SummitGame(initialChapter: Chapter = Chapter.NIGHT_CABIN) {

    enum class Chapter(val id: Int, val shortName: String, val title: String, val runSpeed: Float) {
        NIGHT_CABIN(1, "暖灯山脚", "第一章 · 暖灯山脚", 165f),
        PINK_CLIFFS(2, "绯云峭壁", "第二章 · 绯云峭壁", 184f),
        GOLDEN_SUMMIT(3, "星辉山顶", "第三章 · 星辉山顶", 198f)
    }

    data class Platform(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val hasSpring: Boolean = false,
        val breakable: Boolean = false,
        var crumbleTimer: Float = -1f,
        var broken: Boolean = false
    )

    data class Spike(val x: Float, val y: Float, val w: Float)

    data class Strawberry(val id: Int, val x: Float, val y: Float, var collected: Boolean = false)

    data class Afterimage(val x: Float, val y: Float, var alpha: Float)

    data class Crystal(
        val id: Int,
        val x: Float,
        val y: Float,
        val pinyin: String,
        var typedCount: Int = 0,
        var shattered: Boolean = false
    ) {
        val nextChar: Char?
            get() = if (!shattered && typedCount < pinyin.length) pinyin[typedCount] else null
    }

    enum class Event {
        NONE,
        JUMP,
        LAND,
        DASH,
        SPRING,
        STRAWBERRY,
        CRYSTAL_HIT,
        CRYSTAL_SHATTER,
        CRUMBLE,
        HURT,
        SUMMIT
    }

    val worldWidth: Float = 4200f
    val summitX: Float = 4020f
    val totalStrawberries: Int = 12

    // World coordinates: Y grows DOWNWARD; floor baseline is y = 260f
    val playerW: Float = 28f
    val playerH: Float = 24f

    var playerX: Float = 88f
        private set
    var playerY: Float = 200f
        private set
    var vx: Float = 0f
        private set
    var vy: Float = 0f
        private set
    var onGround: Boolean = false
        private set
    var coyoteTimer: Float = 0f
        private set
    var jumpBufferTimer: Float = 0f
        private set
    var jumpsLeft: Int = 2
        private set
    var dashAvailable: Boolean = true
        private set
    var dashTimer: Float = 0f
        private set
    var distanceMeters: Int = 0
        private set
    var strawberriesCollected: Int = 0
        private set
    var crystalsShattered: Int = 0
        private set
    var reachedSummit: Boolean = false
        private set
    var deathCount: Int = 0
        private set
    var runTimeSec: Float = 0f
        private set
    var cameraX: Float = 0f
        private set
    var lastEvent: Event = Event.NONE
        private set
    var hitstopTimer: Float = 0f
        private set

    var chapter: Chapter = initialChapter
        private set
    private var checkpointX: Float = 88f
    private var checkpointY: Float = 200f
    private var afterimageSpawnTimer: Float = 0f

    var platforms: List<Platform> = buildPlatforms(initialChapter)
        private set
    var spikes: List<Spike> = buildSpikes(initialChapter)
        private set
    var strawberries: List<Strawberry> = buildStrawberries(initialChapter)
        private set
    var crystals: List<Crystal> = buildCrystals(initialChapter)
        private set
    val afterimages: MutableList<Afterimage> = mutableListOf()

    /** Returns the nearest intact crystal ahead within typing range. */
    val activeCrystal: Crystal?
        get() = crystals.firstOrNull { !it.shattered && it.x >= playerX - 24f && it.x <= playerX + 380f }

    /** Next letter the player should type to crack [activeCrystal]. */
    val expectedLetter: Char?
        get() = activeCrystal?.nextChar

    init {
        reset()
    }

    fun switchChapter(target: Chapter) {
        chapter = target
        platforms = buildPlatforms(target)
        spikes = buildSpikes(target)
        strawberries = buildStrawberries(target)
        crystals = buildCrystals(target)
        reset()
    }

    fun reset() {
        playerX = 88f
        playerY = 204f
        vx = chapter.runSpeed
        vy = 0f
        onGround = false
        coyoteTimer = 0f
        jumpBufferTimer = 0f
        jumpsLeft = 2
        dashAvailable = true
        dashTimer = 0f
        distanceMeters = 0
        strawberriesCollected = 0
        crystalsShattered = 0
        reachedSummit = false
        deathCount = 0
        runTimeSec = 0f
        cameraX = 0f
        checkpointX = 88f
        checkpointY = 204f
        lastEvent = Event.NONE
        afterimageSpawnTimer = 0f
        hitstopTimer = 0f
        afterimages.clear()
        platforms.forEach {
            it.crumbleTimer = -1f
            it.broken = false
        }
        strawberries.forEach { it.collected = false }
        crystals.forEach {
            it.shattered = false
            it.typedCount = 0
        }
    }

    /** Processes a typed letter against the nearest intact crystal ahead. */
    fun onKeyTyped(rawLetter: Char): Event {
        if (reachedSummit) return Event.NONE
        val c = activeCrystal ?: return Event.NONE
        val ch = rawLetter.lowercaseChar()
        val expected = c.nextChar ?: return Event.NONE
        if (ch != expected) return Event.NONE
        c.typedCount++
        return if (c.typedCount >= c.pinyin.length) {
            c.shattered = true
            crystalsShattered++
            dashAvailable = true
            jumpsLeft = jumpsLeft.coerceAtLeast(1)
            vy = vy.coerceAtMost(-90f)
            hitstopTimer = HITSTOP_CRYSTAL_SEC
            lastEvent = Event.CRYSTAL_SHATTER
            Event.CRYSTAL_SHATTER
        } else {
            lastEvent = Event.CRYSTAL_HIT
            Event.CRYSTAL_HIT
        }
    }

    fun queueJump() {
        if (reachedSummit) return
        jumpBufferTimer = JUMP_BUFFER_SEC
    }

    fun triggerDash(): Boolean {
        if (reachedSummit || !dashAvailable || dashTimer > 0f) return false
        dashAvailable = false
        dashTimer = DASH_DURATION_SEC
        vy = -45f // Slight buoyant dash arc like Celeste!
        vx = DASH_SPEED
        lastEvent = Event.DASH
        afterimages.add(Afterimage(playerX, playerY, 0.8f))
        return true
    }

    fun step(rawDt: Float, viewportWidth: Float = 420f): Event {
        val dt = rawDt.coerceIn(0f, 0.04f)
        lastEvent = Event.NONE
        if (reachedSummit || dt <= 0f) return lastEvent

        // Micro hitstop freeze frame for juicy crystal shatters & strawberry grabs!
        if (hitstopTimer > 0f) {
            hitstopTimer = (hitstopTimer - dt).coerceAtLeast(0f)
            return Event.NONE
        }

        // Advance crumbling platforms
        for (p in platforms) {
            if (p.breakable && !p.broken && p.crumbleTimer >= 0f) {
                p.crumbleTimer -= dt
                if (p.crumbleTimer <= 0f) {
                    p.broken = true
                    lastEvent = Event.CRUMBLE
                }
            }
        }

        runTimeSec += dt
        if (coyoteTimer > 0f) coyoteTimer -= dt
        if (jumpBufferTimer > 0f) jumpBufferTimer -= dt

        // Horizontal speed & dash decay
        if (dashTimer > 0f) {
            dashTimer -= dt
            vx = DASH_SPEED
            afterimageSpawnTimer -= dt
            if (afterimageSpawnTimer <= 0f) {
                afterimageSpawnTimer = 0.032f
                afterimages.add(Afterimage(playerX, playerY, 0.72f))
            }
        } else {
            vx += (chapter.runSpeed - vx) * (dt * 9f).coerceAtMost(1f)
        }

        // Fade afterimages
        val iter = afterimages.iterator()
        while (iter.hasNext()) {
            val a = iter.next()
            a.alpha -= dt * 3.8f
            if (a.alpha <= 0f) iter.remove()
        }

        // Process buffered jump (ground / coyote / double jump)
        if (jumpBufferTimer > 0f) {
            if (onGround || coyoteTimer > 0f) {
                vy = JUMP_VELOCITY
                onGround = false
                coyoteTimer = 0f
                jumpBufferTimer = 0f
                jumpsLeft = 1
                lastEvent = Event.JUMP
            } else if (jumpsLeft > 0) {
                vy = DOUBLE_JUMP_VELOCITY
                jumpBufferTimer = 0f
                jumpsLeft = 0
                lastEvent = Event.JUMP
            }
        }

        // Gravity (lighter while dashing)
        val grav = if (dashTimer > 0f) GRAVITY * 0.25f else GRAVITY
        vy = (vy + grav * dt).coerceAtMost(MAX_FALL_SPEED)

        val prevBottom = playerY + playerH
        playerX += vx * dt
        playerY += vy * dt

        // Platform landing & spring cloud bounce
        var landed = false
        for (p in platforms) {
            if (p.broken) continue
            val horizOverlap = playerX + playerW > p.x + 3f && playerX < p.x + p.w - 3f
            if (horizOverlap && vy >= 0f && prevBottom <= p.y + 10f && playerY + playerH >= p.y) {
                playerY = p.y - playerH
                if (p.hasSpring) {
                    vy = SPRING_VELOCITY
                    onGround = false
                    jumpsLeft = 1
                    dashAvailable = true
                    lastEvent = Event.SPRING
                } else {
                    if (p.breakable && p.crumbleTimer < 0f) {
                        p.crumbleTimer = CRUMBLE_DELAY_SEC
                    }
                    vy = 0f
                    landed = true
                }
                break
            }
        }

        if (landed) {
            if (!onGround && lastEvent == Event.NONE) {
                lastEvent = Event.LAND
            }
            onGround = true
            coyoteTimer = COYOTE_TIME_SEC
            jumpsLeft = 2
            dashAvailable = true
            // Update safe checkpoint periodically on solid non-breakable wide platforms
            val onSolid = platforms.any {
                !it.breakable && !it.broken && playerX + playerW > it.x && playerX < it.x + it.w && playerY + playerH == it.y
            }
            if (onSolid && playerX > checkpointX + 360f) {
                checkpointX = (playerX - 24f).coerceAtLeast(88f)
                checkpointY = playerY
            }
        } else {
            onGround = false
        }

        // Check strawberries
        val pCx = playerX + playerW * 0.5f
        val pCy = playerY + playerH * 0.5f
        for (s in strawberries) {
            if (!s.collected) {
                val dx = pCx - s.x
                val dy = pCy - s.y
                if (dx * dx + dy * dy <= 28f * 28f) {
                    s.collected = true
                    strawberriesCollected++
                    dashAvailable = true // Reward daring grabs with a dash refresh!
                    hitstopTimer = HITSTOP_STRAWBERRY_SEC
                    lastEvent = Event.STRAWBERRY
                }
            }
        }

        // Check crystals (dash smashes through; walking into intact crystal bounces back/hurts)
        for (c in crystals) {
            if (c.shattered) continue
            val dx = pCx - c.x
            val dy = pCy - c.y
            if (dx * dx + dy * dy <= 24f * 24f) {
                c.shattered = true
                crystalsShattered++
                dashAvailable = true
                jumpsLeft = jumpsLeft.coerceAtLeast(1)
                if (dashTimer > 0f) {
                    lastEvent = Event.CRYSTAL_SHATTER
                } else {
                    vy = -210f
                    lastEvent = Event.CRYSTAL_SHATTER
                }
            }
        }

        // Spike collision or pit fall -> crisp instant respawn at checkpoint
        var hurt = playerY > 360f
        if (!hurt && dashTimer <= 0f) {
            for (sp in spikes) {
                if (playerX + playerW - 6f > sp.x &&
                    playerX + 6f < sp.x + sp.w &&
                    playerY + playerH > sp.y - 12f &&
                    playerY < sp.y
                ) {
                    hurt = true
                    break
                }
            }
        }
        if (hurt) {
            deathCount++
            playerX = checkpointX
            playerY = checkpointY - 8f
            vx = chapter.runSpeed * 0.7f
            vy = -120f
            dashTimer = 0f
            dashAvailable = true
            jumpsLeft = 2
            // Restore breakable platforms on retry so the player is never soft-locked!
            platforms.forEach {
                it.crumbleTimer = -1f
                it.broken = false
            }
            lastEvent = Event.HURT
        }

        // Update progress & camera
        distanceMeters = ((playerX - 88f) / 10f).toInt().coerceIn(0, 400)
        cameraX = (playerX - viewportWidth * 0.28f).coerceIn(0f, (worldWidth - viewportWidth).coerceAtLeast(0f))

        // Check summit flag
        if (playerX >= summitX) {
            reachedSummit = true
            lastEvent = Event.SUMMIT
        }

        return lastEvent
    }

    companion object {
        const val BASE_RUN_SPEED = 165f
        const val DASH_SPEED = 390f
        const val DASH_DURATION_SEC = 0.17f
        const val GRAVITY = 1040f
        const val MAX_FALL_SPEED = 580f
        const val JUMP_VELOCITY = -375f
        const val DOUBLE_JUMP_VELOCITY = -340f
        const val SPRING_VELOCITY = -490f
        const val COYOTE_TIME_SEC = 0.11f
        const val JUMP_BUFFER_SEC = 0.12f
        const val CRUMBLE_DELAY_SEC = 0.48f
        const val HITSTOP_CRYSTAL_SEC = 0.036f
        const val HITSTOP_STRAWBERRY_SEC = 0.028f

        private fun buildPlatforms(ch: Chapter): List<Platform> = when (ch) {
            Chapter.NIGHT_CABIN -> buildChapter1Platforms()
            Chapter.PINK_CLIFFS -> listOf(
                Platform(0f, 236f, 380f, 124f),
                Platform(460f, 212f, 180f, 148f),
                Platform(520f, 142f, 110f, 18f),
                Platform(720f, 236f, 160f, 124f),
                Platform(805f, 228f, 48f, 12f, hasSpring = true),
                Platform(920f, 128f, 230f, 20f),
                Platform(1230f, 220f, 290f, 140f),
                Platform(1330f, 146f, 100f, 18f),
                Platform(1610f, 232f, 200f, 128f),
                Platform(1735f, 224f, 46f, 12f, hasSpring = true),
                Platform(1880f, 122f, 190f, 20f),
                Platform(2140f, 228f, 240f, 132f),
                Platform(2460f, 208f, 260f, 152f),
                Platform(2560f, 126f, 120f, 18f),
                Platform(2800f, 236f, 190f, 124f),
                Platform(2920f, 228f, 48f, 12f, hasSpring = true),
                Platform(3050f, 136f, 230f, 20f),
                Platform(3360f, 220f, 260f, 140f),
                Platform(3680f, 226f, 90f, 134f),
                Platform(3820f, 202f, 380f, 158f)
            )
            Chapter.GOLDEN_SUMMIT -> listOf(
                Platform(0f, 234f, 340f, 126f),
                Platform(420f, 222f, 160f, 138f),
                Platform(500f, 214f, 46f, 12f, hasSpring = true),
                Platform(630f, 120f, 180f, 18f),
                Platform(890f, 228f, 210f, 132f),
                Platform(1170f, 200f, 220f, 160f),
                Platform(1260f, 124f, 110f, 18f),
                Platform(1480f, 236f, 170f, 124f),
                Platform(1580f, 228f, 46f, 12f, hasSpring = true),
                Platform(1720f, 118f, 210f, 18f),
                Platform(2010f, 224f, 220f, 136f),
                Platform(2310f, 210f, 170f, 150f),
                Platform(2400f, 202f, 46f, 12f, hasSpring = true),
                Platform(2560f, 112f, 180f, 18f),
                Platform(2820f, 228f, 220f, 132f),
                Platform(3120f, 212f, 200f, 148f),
                Platform(3400f, 226f, 170f, 134f),
                Platform(3510f, 218f, 46f, 12f, hasSpring = true),
                Platform(3650f, 126f, 130f, 18f),
                Platform(3820f, 198f, 380f, 162f)
            )
        }

        private fun buildSpikes(ch: Chapter): List<Spike> = when (ch) {
            Chapter.NIGHT_CABIN -> buildChapter1Spikes()
            Chapter.PINK_CLIFFS -> listOf(
                Spike(545f, 212f, 40f),
                Spike(1300f, 220f, 46f),
                Spike(1420f, 220f, 42f),
                Spike(2210f, 228f, 48f),
                Spike(2540f, 208f, 46f),
                Spike(3440f, 220f, 48f),
                Spike(3710f, 226f, 36f)
            )
            Chapter.GOLDEN_SUMMIT -> listOf(
                Spike(960f, 228f, 48f),
                Spike(1220f, 200f, 42f),
                Spike(1310f, 200f, 40f),
                Spike(2080f, 224f, 48f),
                Spike(2890f, 228f, 48f),
                Spike(3190f, 212f, 46f),
                Spike(3430f, 226f, 40f)
            )
        }

        private fun buildStrawberries(ch: Chapter): List<Strawberry> = when (ch) {
            Chapter.NIGHT_CABIN -> buildChapter1Strawberries()
            Chapter.PINK_CLIFFS -> listOf(
                Strawberry(1, 310f, 174f),
                Strawberry(2, 575f, 106f),
                Strawberry(3, 830f, 126f),
                Strawberry(4, 1030f, 92f),
                Strawberry(5, 1380f, 110f),
                Strawberry(6, 1755f, 112f),
                Strawberry(7, 1970f, 88f),
                Strawberry(8, 2300f, 168f),
                Strawberry(9, 2620f, 90f),
                Strawberry(10, 2945f, 122f),
                Strawberry(11, 3180f, 100f),
                Strawberry(12, 3720f, 130f)
            )
            Chapter.GOLDEN_SUMMIT -> listOf(
                Strawberry(1, 290f, 168f),
                Strawberry(2, 520f, 118f),
                Strawberry(3, 720f, 86f),
                Strawberry(4, 1040f, 172f),
                Strawberry(5, 1315f, 88f),
                Strawberry(6, 1605f, 116f),
                Strawberry(7, 1825f, 84f),
                Strawberry(8, 2140f, 162f),
                Strawberry(9, 2425f, 102f),
                Strawberry(10, 2650f, 76f),
                Strawberry(11, 3260f, 156f),
                Strawberry(12, 3715f, 90f)
            )
        }

        private fun buildCrystals(ch: Chapter): List<Crystal> = when (ch) {
            Chapter.NIGHT_CABIN -> buildChapter1Crystals()
            Chapter.PINK_CLIFFS -> listOf(
                Crystal(1, 260f, 196f, "fe"),
                Crystal(2, 610f, 178f, "yun"),
                Crystal(3, 1265f, 184f, "yu"),
                Crystal(4, 1680f, 192f, "chong"),
                Crystal(5, 2290f, 184f, "xia"),
                Crystal(6, 2850f, 196f, "sheng"),
                Crystal(7, 3530f, 184f, "kuai")
            )
            Chapter.GOLDEN_SUMMIT -> listOf(
                Crystal(1, 250f, 192f, "ding"),
                Crystal(2, 920f, 184f, "guang"),
                Crystal(3, 1490f, 196f, "cheng"),
                Crystal(4, 2040f, 180f, "shankuai"),
                Crystal(5, 2850f, 186f, "ying"),
                Crystal(6, 3360f, 178f, "wang"),
                Crystal(7, 3790f, 156f, "win")
            )
        }

        private fun buildChapter1Platforms(): List<Platform> = listOf(
            // Start cabin ridge
            Platform(0f, 240f, 430f, 120f),
            // First gap + bonus upper ledge
            Platform(500f, 224f, 260f, 136f),
            Platform(610f, 148f, 120f, 20f),
            // Spring launch ledge
            Platform(830f, 240f, 210f, 120f),
            Platform(960f, 232f, 48f, 12f, hasSpring = true),
            // Upper scenic snow bridge
            Platform(1070f, 132f, 250f, 22f),
            Platform(1100f, 244f, 340f, 116f),
            // Spike run segment
            Platform(1510f, 228f, 360f, 132f),
            Platform(1610f, 152f, 110f, 18f),
            // Double cliff leap with spring
            Platform(1950f, 242f, 210f, 118f),
            Platform(2100f, 234f, 46f, 12f, hasSpring = true),
            Platform(2220f, 138f, 190f, 22f),
            Platform(2460f, 212f, 330f, 148f),
            // High reward ledge + safe bottom (crumbling bridge teaches momentum!)
            Platform(2560f, 124f, 150f, 18f, breakable = true),
            Platform(2860f, 234f, 290f, 126f),
            Platform(3220f, 216f, 240f, 144f),
            Platform(3340f, 132f, 140f, 20f, breakable = true),
            Platform(3520f, 234f, 250f, 126f),
            Platform(3680f, 226f, 46f, 12f, hasSpring = true),
            // Final summit ridge
            Platform(3820f, 206f, 380f, 154f)
        )

        private fun buildChapter1Spikes(): List<Spike> = listOf(
            Spike(655f, 224f, 36f),
            Spike(1220f, 244f, 42f),
            Spike(1640f, 228f, 46f),
            Spike(1770f, 228f, 36f),
            Spike(2620f, 212f, 44f),
            Spike(2980f, 234f, 46f),
            Spike(3350f, 216f, 40f),
            Spike(3590f, 234f, 38f)
        )

        private fun buildChapter1Strawberries(): List<Strawberry> = listOf(
            Strawberry(1, 340f, 178f),
            Strawberry(2, 670f, 114f),
            Strawberry(3, 985f, 140f),
            Strawberry(4, 1190f, 96f),
            Strawberry(5, 1400f, 198f),
            Strawberry(6, 1665f, 116f),
            Strawberry(7, 2120f, 128f),
            Strawberry(8, 2320f, 102f),
            Strawberry(9, 2635f, 88f),
            Strawberry(10, 3020f, 168f),
            Strawberry(11, 3410f, 94f),
            Strawberry(12, 3790f, 118f)
        )

        private fun buildChapter1Crystals(): List<Crystal> = listOf(
            Crystal(1, 270f, 200f, "hi"),
            Crystal(2, 570f, 190f, "shan"),
            Crystal(3, 1320f, 204f, "kuai"),
            Crystal(4, 1820f, 190f, "yue"),
            Crystal(5, 2500f, 178f, "feng"),
            Crystal(6, 3090f, 196f, "xing"),
            Crystal(7, 3620f, 192f, "yun")
        )
    }
}
