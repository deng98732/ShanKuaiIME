package com.shankuai.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.shankuai.ime.core.BouncePolicy
import com.shankuai.ime.core.Candidate
import com.shankuai.ime.core.ClipboardHistory
import com.shankuai.ime.core.ClipboardPrivacyPolicy
import com.shankuai.ime.core.InputStateMachine
import com.shankuai.ime.core.InputTypePolicy
import com.shankuai.ime.core.MascotPet
import com.shankuai.ime.core.MascotQuotes
import com.shankuai.ime.core.PinyinEngine
import com.shankuai.ime.core.RepeatTimerController
import com.shankuai.ime.core.Scheduler

/**
 * Thin coordinator wiring:
 * - [InputStateMachine] (pure input logic)
 * - [RepeatTimerController] (generation-guarded timers)
 * - [KeyboardViewRenderer] (pure view construction)
 * - [KeyPopupHelper] (crash-safe popup)
 * - [Listener] (InputConnection adapter)
 */
class KeyboardController(
    private val context: Context,
    private val prefs: Prefs,
    private val engine: PinyinEngine,
    private val listener: Listener
) : KeyboardViewRenderer.Callbacks {

    interface Listener {
        fun onBeginBatchEdit() {}
        fun onEndBatchEdit() {}
        fun onCommitText(text: String)
        fun onSetComposing(text: String)
        fun onCancelComposing()
        fun onFinishComposing()
        fun onBackspace()
        fun onDeleteWordBackward() {}
        fun onMoveCursor(steps: Int) {}
        fun onMoveCursorVertical(steps: Int) {}
        fun onGetTextAroundCursor(beforeMax: Int, afterMax: Int): Pair<String, String> = "" to ""
        fun onEditorEditAction(action: InputStateMachine.EditAction) {}
        fun onEnter()
        fun onHideKeyboard()
        fun onSwitchNextIme()
        fun onBackgroundColorChanged(color: Int) {}
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scheduler = object : Scheduler {
        override fun postDelayed(delayMs: Long, task: Runnable) {
            handler.postDelayed(task, delayMs)
        }

        override fun removeCallbacks(task: Runnable) {
            handler.removeCallbacks(task)
        }
    }

    private val timers = RepeatTimerController(scheduler)
    private val state = InputStateMachine(
        engine = engine,
        freqStore = prefs,
        initialEnglish = prefs.isEnglishDefault,
        quickPhrasesProvider = { prefs.quickPhrasesRaw },
        fuzzyEnabledProvider = { prefs.fuzzyPinyinEnabled },
        fuzzyGroupsProvider = {
            com.shankuai.ime.core.FuzzyPinyinPolicy.GroupConfig(
                retroflex = prefs.fuzzyRetroflex,
                nasalL = prefs.fuzzyNasalL,
                backNasal = prefs.fuzzyBackNasal
            )
        }
    )
    private val popup = KeyPopupHelper(context)
    private val calmSound = CalmKeySound(context)
    private val renderer = KeyboardViewRenderer(context, this)
    private val clipboardHistory = ClipboardHistory(maxItems = 25)
    private val bombSession = com.shankuai.ime.core.WordTileBomb.Session()
    private val draftSession = com.shankuai.ime.core.DraftPad.Session(prefs.draftPadRaw)
    private val weatherController = com.shankuai.ime.core.TypingWeather.Controller()
    private val receiptTracker = com.shankuai.ime.core.TypingReceipt.Tracker(prefs.typingReceiptRaw, todayDayKey())

    private fun todayDayKey(): String {
        val c = java.util.Calendar.getInstance()
        return "%04d-%02d-%02d".format(
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH) + 1,
            c.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }
    private val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClip()
    }

    private var theme = KeyboardTheme.resolve(context, prefs.themeMode)
    private var longPressFiredKey: String? = null
    private var activeBackspaceView: View? = null

    private lateinit var rootLayout: LinearLayout
    private lateinit var topBarWrapper: LinearLayout
    private lateinit var topBarDividerTop: View
    private lateinit var topBarDividerBottom: View
    private lateinit var topBarContentContainer: FrameLayout
    private lateinit var mascotBubble: LinearLayout
    private lateinit var mascotBubbleDot: View
    private lateinit var mascotBubbleText: TextView
    private lateinit var mascotView: MascotView
    private lateinit var weatherView: WeatherBackdropView
    private lateinit var bodyContainer: FrameLayout
    private lateinit var sendGlowBar: View
    private var sendGlowAnim: android.animation.ValueAnimator? = null
    private var lastTeaOfferedMs: Long = 0L
    private var lastSeasonalShownKey: String = ""

    private data class AppearanceKey(
        val themeMode: String,
        val ambientSlot: com.shankuai.ime.core.ThemePalette.AmbientSlot,
        val isDark: Boolean,
        val isBold: Boolean,
        val heightMode: String,
        val showHintDigits: Boolean,
        val showExtraTools: Boolean,
        val sunnySeniorMode: Boolean,
        val oneHandMode: String,
        val weatherIntensity: String,
        val geekLayout: com.shankuai.ime.core.GeekModePolicy.ActiveLayout,
        val mascotLevel: Int
    )
    private var lastAppearanceKey: AppearanceKey? = null
    private var consecutiveBackspaces: Int = 0
    private var lastBackspaceMs: Long = 0L
    private var lastInputFieldSignature: String? = null
    private var lastClipText: String? = null
    private var lastClipCapturedMs: Long = 0L
    private var dismissedClipText: String? = null
    private var fortuneOffset: Int = 0
    private var excerptActiveTag: String = com.shankuai.ime.core.ExcerptPocket.TAG_ALL
    private var excerptReviewSeed: Int = 0
    private var studyOffset: Int = 0
    private var activeSessionStartMs: Long = 0L
    private var lastSessionActiveMs: Long = 0L
    private var idleGreetingRunnable: Runnable? = null
    private var deferredClipCheckRunnable: Runnable? = null
    private var jellyAnimator: android.animation.ValueAnimator? = null

    private var isToolbarExpanded = false
    private var bubblePhraseIdx = 0
    private var physicsRunning = false
    private var mascotVx = 0f
    private var mascotVy = 0f
    private var lastPhysicsMs = 0L
    private val physicsStepRunnable = object : Runnable {
        override fun run() {
            if (!physicsRunning || !::mascotView.isInitialized || !::topBarWrapper.isInitialized) return
            val now = android.os.SystemClock.uptimeMillis()
            val dt = ((now - lastPhysicsMs).coerceIn(8L, 32L)) / 1000f
            lastPhysicsMs = now

            val maxTx = (topBarWrapper.width - mascotView.width - dp(12)).coerceAtLeast(0).toFloat()
            val minTx = 0f
            var tx = mascotView.translationX + mascotVx * dt
            var ty = mascotView.translationY + mascotVy * dt
            val gravity = dp(900).toFloat()
            mascotVy += gravity * dt

            // Bounce off left/right edges of toolbar
            if (tx < minTx) {
                tx = minTx
                if (kotlin.math.abs(mascotVx) > dp(120)) {
                    onMascotWallHit(MascotView.Mood.ANGRY)
                }
                mascotVx = -mascotVx * 0.56f
            } else if (tx > maxTx) {
                tx = maxTx
                if (kotlin.math.abs(mascotVx) > dp(120)) {
                    onMascotWallHit(MascotView.Mood.DIZZY)
                }
                mascotVx = -mascotVx * 0.56f
            }

            // Soft ceiling
            val minTy = -dp(26).toFloat()
            if (ty < minTy) {
                ty = minTy
                mascotVy = -mascotVy * 0.35f
            }

            // Ground landing with Q-bounce squash
            if (ty >= 0f) {
                ty = 0f
                if (mascotVy > dp(150)) {
                    mascotVy = -mascotVy * 0.45f
                    mascotView.triggerSquash()
                } else {
                    mascotVy = 0f
                }
                mascotVx *= 0.90f
            }

            mascotView.translationX = tx
            mascotView.translationY = ty

            val moving = kotlin.math.abs(mascotVx) > 6f || kotlin.math.abs(mascotVy) > 6f || ty < -0.5f
            if (moving) {
                handler.postDelayed(this, 16L)
            } else {
                physicsRunning = false
                mascotVx = 0f
                mascotVy = 0f
                // Gently keep resting pose at floor
                mascotView.translationY = 0f
            }
        }
    }

    private val showBubbleRunnable = object : Runnable {
        override fun run() {
            if (!canShowPeriodicBubble()) return
            val cfg = prefs.getMascotQuotesConfig()
            if (cfg.intervalSeconds <= 0 || !cfg.enableIdleGreeting) return
            val msg = MascotQuotes.pick(cfg, MascotQuotes.Mood.FUN, bubblePhraseIdx++)
            showMascotBubble(msg, autoHideMs = 2600L)
            scheduleNextBubble()
        }
    }
    private val hideBubbleRunnable = Runnable {
        hideMascotBubble(animated = true)
    }

    private fun onMascotWallHit(eyeMood: MascotView.Mood) {
        val cfg = prefs.getMascotQuotesConfig()
        if (!cfg.enableDragQuotes) return
        mascotView.setExpression(eyeMood, resetAfterMs = 1100L)
        showMascotBubble(MascotQuotes.pick(cfg, MascotQuotes.Mood.ANGRY, bubblePhraseIdx++), autoHideMs = 1800L)
    }

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density).toInt()

    init {
        try {
            clipboardManager?.addPrimaryClipChangedListener(clipListener)
        } catch (_: Throwable) {
        }
        captureCurrentClip()
    }

    private fun captureCurrentClip() {
        try {
            val clip = clipboardManager?.primaryClip ?: return
            if (clip.itemCount <= 0) return
            val isSensitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                clip.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            } else {
                clip.description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
            }
            val txt = clip.getItemAt(0).coerceToText(context)?.toString()
            if (!ClipboardPrivacyPolicy.shouldRecord(state.isPasswordField, isSensitive, txt)) return
            val cleaned = txt?.trim().orEmpty()
            if (cleaned.isNotEmpty() && cleaned != lastClipText) {
                lastClipText = cleaned
                lastClipCapturedMs = android.os.SystemClock.uptimeMillis()
                dismissedClipText = null
            }
            clipboardHistory.record(txt)
            if (::rootLayout.isInitialized && !isToolbarExpanded && !state.hasComposing) {
                if (getSmartClipSuggestion() != null) {
                    hideMascotBubble(animated = false)
                }
                applyRender(InputStateMachine.RenderScope.TOP_BAR)
            }
        } catch (_: Throwable) {
        }
    }

    private fun renderConfig() = KeyboardViewRenderer.RenderConfig(
        theme = theme,
        typeface = FontManager.current(context, prefs.isBold),
        boldTypeface = FontManager.bold(context),
        isBold = prefs.isBold,
        heightMode = prefs.heightMode,
        showHintDigits = prefs.showHintDigits,
        showExtraTools = prefs.extraToolsEnabled,
        sunnySeniorMode = prefs.sunnySeniorMode,
        oneHandMode = prefs.oneHandMode,
        weatherIntensity = com.shankuai.ime.core.TypingWeather.Intensity.fromPref(prefs.weatherIntensity),
        geekLayout = resolveGeekLayout()
    )

    private fun resolveGeekLayout(): com.shankuai.ime.core.GeekModePolicy.ActiveLayout {
        val cfg = context.resources.configuration
        val isLand = cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val widthDp = cfg.screenWidthDp
        return com.shankuai.ime.core.GeekModePolicy.resolveLayout(
            mode = com.shankuai.ime.core.GeekModePolicy.Mode.fromPref(prefs.geekMode),
            isLandscape = isLand,
            screenWidthDp = widthDp
        )
    }

    fun onConfigurationChanged() {
        if (!::rootLayout.isInitialized) return
        val newKey = currentAppearanceKey()
        if (lastAppearanceKey != newKey) {
            refreshAppearance()
            // Smooth 220ms fade-lift transition when rotating Portrait <-> Landscape Geek Mode
            bodyContainer.animate().cancel()
            bodyContainer.alpha = 0.72f
            bodyContainer.translationY = dp(8).toFloat()
            bodyContainer.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220L)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()
        }
    }

    private fun floatingTopDrawable(color: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            val r = dp(12).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setColor(color)
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    fun createView(): View {
        theme = KeyboardTheme.resolve(context, prefs.themeMode)
        rootLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            background = floatingTopDrawable(theme.bgTray, theme.barDivider)
            setPadding(0, 0, 0, dp(8))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnApplyWindowInsetsListener { v, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val safe = insets.getInsets(
                        WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout()
                    )
                    v.setPadding(
                        safe.left,
                        0,
                        safe.right,
                        maxOf(dp(8), safe.bottom)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    v.setPadding(
                        insets.systemWindowInsetLeft,
                        0,
                        insets.systemWindowInsetRight,
                        maxOf(dp(8), insets.systemWindowInsetBottom)
                    )
                }
                insets
            }
        }

        val wIntensity = com.shankuai.ime.core.TypingWeather.Intensity.fromPref(prefs.weatherIntensity)
        val barBgColor = applyBarAlpha(theme.barBg, wIntensity)
        val dividerColor = applyDividerAlpha(theme.barDivider, wIntensity)

        topBarDividerTop = View(context).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        }

        topBarWrapper = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = floatingTopDrawable(barBgColor)
            clipChildren = false
            clipToPadding = false
            setPadding(dp(6), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        mascotView = MascotView(context).apply {
            evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            setBackdropColor(theme.barBg)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(42)).apply {
                marginEnd = dp(4)
                gravity = android.view.Gravity.BOTTOM
            }
            contentDescription = "点击展开或收起功能栏，按住可拖动甩动"
            attachMascotDragAndTap(this)
        }

        val rightSlot = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        topBarContentContainer = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        mascotBubbleText = android.widget.TextView(context).apply {
            text = "快点我，哼！"
            typeface = FontManager.current(context, prefs.isBold)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
            includeFontPadding = false
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }

        mascotBubbleDot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(5), dp(5)).apply {
                marginEnd = dp(3)
            }
        }

        mascotBubble = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.START
            ).apply {
                marginStart = dp(2)
            }
            addView(mascotBubbleDot)
            addView(mascotBubbleText)
        }
        applyBubbleTheme()

        rightSlot.addView(topBarContentContainer)
        rightSlot.addView(mascotBubble)

        topBarWrapper.addView(mascotView)
        topBarWrapper.addView(rightSlot)

        topBarDividerBottom = View(context).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        }

        bodyContainer = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val windowContent = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(topBarDividerTop)
            addView(topBarWrapper)
            addView(topBarDividerBottom)
            addView(bodyContainer)
        }

        val windowHost = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        weatherView = WeatherBackdropView(context).apply {
            applyTheme(theme)
            setIntensity(wIntensity)
            setActive(prefs.weatherEnabled)
            // Clip glass window neatly to the rounded floating top corners of the keyboard card
            val cornerPx = dp(14).toFloat()
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height + cornerPx.toInt(), cornerPx)
                }
            }
            clipToOutline = true
            // Height starts at 0 and mirrors windowContent's measured height strictly
            // so the weather layer can NEVER expand the IME window.
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0
            )
        }
        windowContent.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val h = (bottom - top).coerceAtLeast(0)
            if (::weatherView.isInitialized && weatherView.layoutParams.height != h) {
                // Defer layoutParams mutation out of the active layout pass
                weatherView.post {
                    if (::weatherView.isInitialized && weatherView.layoutParams.height != h) {
                        weatherView.layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            h
                        )
                    }
                }
            }
        }
        windowHost.addView(weatherView)
        windowHost.addView(windowContent)

        rootLayout.addView(windowHost)
        sendGlowBar = View(context).apply {
            alpha = 0f
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(2).toFloat()
                setColor(theme.accent)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(3)
            ).apply {
                setMargins(dp(18), dp(2), dp(18), 0)
            }
        }
        rootLayout.addView(sendGlowBar)

        lastAppearanceKey = currentAppearanceKey()
        listener.onBackgroundColorChanged(theme.bgTray)
        applyRender(InputStateMachine.RenderScope.ALL)
        return rootLayout
    }

    private fun currentAppearanceKey(): AppearanceKey {
        val resolved = KeyboardTheme.resolve(context, prefs.themeMode)
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return AppearanceKey(
            themeMode = prefs.themeMode,
            ambientSlot = com.shankuai.ime.core.ThemePalette.ambientSlotForHour(hour),
            isDark = resolved.isDark,
            isBold = prefs.isBold,
            heightMode = prefs.heightMode,
            showHintDigits = prefs.showHintDigits,
            showExtraTools = prefs.extraToolsEnabled,
            sunnySeniorMode = prefs.sunnySeniorMode,
            oneHandMode = prefs.oneHandMode,
            weatherIntensity = prefs.weatherIntensity,
            geekLayout = resolveGeekLayout(),
            mascotLevel = MascotPet.stageForXp(prefs.mascotXp).level
        )
    }

    private fun applyBubbleTheme() {
        if (!::mascotBubbleText.isInitialized || !::mascotBubbleDot.isInitialized) return
        mascotBubbleText.setTextColor(theme.bubbleText)
        mascotBubbleText.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(theme.bubbleBg)
            setStroke(dp(1), theme.bubbleBorder)
        }
        mascotBubbleDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(theme.bubbleBorder)
        }
    }

    fun refreshAppearance() {
        if (!::rootLayout.isInitialized) return
        theme = KeyboardTheme.resolve(context, prefs.themeMode)
        val wIntensity = com.shankuai.ime.core.TypingWeather.Intensity.fromPref(prefs.weatherIntensity)
        val barBgColor = applyBarAlpha(theme.barBg, wIntensity)
        val dividerColor = applyDividerAlpha(theme.barDivider, wIntensity)
        rootLayout.background = floatingTopDrawable(theme.bgTray, theme.barDivider)
        listener.onBackgroundColorChanged(theme.bgTray)
        topBarWrapper.background = floatingTopDrawable(barBgColor)
        topBarDividerTop.setBackgroundColor(dividerColor)
        topBarDividerBottom.setBackgroundColor(dividerColor)
        applyBubbleTheme()
        if (::sendGlowBar.isInitialized) {
            sendGlowBar.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(2).toFloat()
                setColor(theme.accent)
            }
        }
        if (::weatherView.isInitialized) {
            weatherView.applyTheme(theme)
            weatherView.setIntensity(com.shankuai.ime.core.TypingWeather.Intensity.fromPref(prefs.weatherIntensity))
            weatherView.setActive(prefs.weatherEnabled)
        }
        if (::mascotView.isInitialized) {
            mascotView.setBackdropColor(theme.barBg)
            mascotView.evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            mascotView.geekGlasses = resolveGeekLayout() != com.shankuai.ime.core.GeekModePolicy.ActiveLayout.PORTRAIT
        }
        lastAppearanceKey = currentAppearanceKey()
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    fun onStartInput(editorInfo: EditorInfo?) {
        val spec = InputTypePolicy.analyze(
            inputType = editorInfo?.inputType ?: 0,
            imeOptions = editorInfo?.imeOptions ?: 0
        )
        // Always start collapsed for a clean minimal toolbar
        isToolbarExpanded = false
        val startOut = state.onStartInput(spec, prefs.isEnglishDefault)
        val fieldSig = "${editorInfo?.packageName.orEmpty()}:${editorInfo?.fieldId ?: 0}"
        if (draftSession.isCapturing && (spec.isPassword || (lastInputFieldSignature != null && lastInputFieldSignature != fieldSig))) {
            // Pause capturing on password fields or when switching to a different input field
            // so typing is never silently swallowed into a hidden draft (saved text stays intact).
            draftSession.setCapturing(false)
        }
        lastInputFieldSignature = fieldSig
        apply(startOut)
        captureCurrentClip()
        // Android 10+ may deny getPrimaryClip() until the IME window gains focus;
        // re-check once after window show so freshly copied OTPs/phones/calcs appear reliably.
        deferredClipCheckRunnable?.let { handler.removeCallbacks(it) }
        val clipRetry = Runnable {
            deferredClipCheckRunnable = null
            captureCurrentClip()
        }
        deferredClipCheckRunnable = clipRetry
        handler.postDelayed(clipRetry, 260L)
        if (::rootLayout.isInitialized) {
            val newKey = currentAppearanceKey()
            if (lastAppearanceKey != newKey) {
                refreshAppearance()
            } else {
                applyBubbleTheme()
                if (::mascotView.isInitialized) {
                    mascotView.evolutionLevel = newKey.mascotLevel
                }
            }
            playJellyEntrance()
            val nowUptime = android.os.SystemClock.uptimeMillis()
            if (activeSessionStartMs == 0L || (lastSessionActiveMs > 0L && nowUptime - lastSessionActiveMs > 15 * 60_000L)) {
                activeSessionStartMs = nowUptime
            }
            lastSessionActiveMs = nowUptime
            updateWeatherMode()
            if (::weatherView.isInitialized) weatherView.setActive(prefs.weatherEnabled)
            val cal = java.util.Calendar.getInstance()
            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
            if (::mascotView.isInitialized) {
                // Quiet micro-expression barometer: nightcap at late night, wave in early morning
                val quietAmbient = if (hour >= 22 || hour < 6) {
                    MascotView.Mood.SLEEP
                } else {
                    MascotView.Mood.IDLE
                }
                mascotView.setAmbientMood(quietAmbient)
                if (hour in 6..9) {
                    mascotView.triggerQuietMood(MascotView.Mood.WAVE, 1500L)
                }
            }
            val greeting = pickIdleGreetingOrCareReminder(cal, hour)
            idleGreetingRunnable?.let { handler.removeCallbacks(it) }
            val r = Runnable {
                idleGreetingRunnable = null
                if (canShowPeriodicBubble()) {
                    showMascotBubble(greeting, autoHideMs = 2400L)
                    scheduleNextBubble(initialDelayMs = 6200L)
                }
            }
            idleGreetingRunnable = r
            handler.postDelayed(r, 360L)
        }
    }

    /**
     * Locked-backdrop top-only jelly entrance driven by [BouncePolicy.sampleLayered].
     * The outer [rootLayout] and bottom row stay 100% stationary (ty=0, scale=1, alpha=1)
     * so the IME window never flashes white lines on any edge.
     */
    private fun playJellyEntrance() {
        if (!::rootLayout.isInitialized) return
        stopJellyEntrance()
        // Hard lock outer backdrop
        rootLayout.translationY = 0f
        rootLayout.scaleX = 1f
        rootLayout.scaleY = 1f
        rootLayout.alpha = 1f
        listener.onBackgroundColorChanged(theme.bgTray)

        val amp = prefs.bounceAmplitudePercent
        val dur = prefs.bounceDurationMs.toLong()
        if (amp <= 0) return

        rootLayout.post {
            if (!::rootLayout.isInitialized || !rootLayout.isAttachedToWindow) return@post
            stopJellyEntrance()
            val anim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = dur
                addUpdateListener { va ->
                    val frame = BouncePolicy.sampleLayered(va.animatedValue as Float, amp)
                    applyLayeredJellyFrame(frame)
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        resetJellyTransforms()
                    }
                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        resetJellyTransforms()
                    }
                })
            }
            jellyAnimator = anim
            anim.start()
        }
    }

    private fun stopJellyEntrance() {
        jellyAnimator?.cancel()
        jellyAnimator = null
        resetJellyTransforms()
    }

    private fun currentKeyRows(): List<View> {
        if (!::bodyContainer.isInitialized || bodyContainer.childCount == 0) return emptyList()
        val wrap = bodyContainer.getChildAt(0) as? ViewGroup ?: return emptyList()
        return (0 until wrap.childCount).map { wrap.getChildAt(it) }
    }

    private fun applyLayeredJellyFrame(frame: BouncePolicy.LayeredFrame) {
        if (::rootLayout.isInitialized) {
            rootLayout.translationY = 0f
            rootLayout.scaleX = 1f
            rootLayout.scaleY = 1f
            rootLayout.alpha = 1f
        }
        if (::topBarWrapper.isInitialized) {
            topBarWrapper.pivotX = topBarWrapper.width * 0.5f
            topBarWrapper.pivotY = topBarWrapper.height.toFloat()
            topBarWrapper.translationY = frame.topBar.translationYDp * density
            topBarWrapper.scaleX = frame.topBar.scaleX
            topBarWrapper.scaleY = frame.topBar.scaleY
        }
        if (::mascotView.isInitialized && !physicsRunning) {
            mascotView.translationY = frame.mascot.translationYDp * density
            mascotView.scaleX = frame.mascot.scaleX
            mascotView.scaleY = frame.mascot.scaleY
        }
        val rows = currentKeyRows()
        val lastIdx = rows.lastIndex
        rows.forEachIndexed { idx, row ->
            if (idx == lastIdx) {
                // Bottom row MUST always stay nailed to the screen edge
                row.translationY = 0f
                row.scaleX = 1f
                row.scaleY = 1f
            } else {
                val layer = frame.rows.getOrElse(idx) { BouncePolicy.REST_LAYER }
                row.pivotX = row.width * 0.5f
                row.pivotY = row.height.toFloat()
                row.translationY = layer.translationYDp * density
                row.scaleX = layer.scaleX
                row.scaleY = layer.scaleY
            }
        }
    }

    private fun resetJellyTransforms() {
        if (::topBarWrapper.isInitialized) {
            topBarWrapper.translationY = 0f
            topBarWrapper.scaleX = 1f
            topBarWrapper.scaleY = 1f
        }
        if (::mascotView.isInitialized && !physicsRunning) {
            mascotView.translationY = 0f
            mascotView.scaleX = 1f
            mascotView.scaleY = 1f
        }
        currentKeyRows().forEach { row ->
            row.translationY = 0f
            row.scaleX = 1f
            row.scaleY = 1f
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun attachMascotDragAndTap(view: MascotView) {
        val touchSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var startTx = 0f
        var startTy = 0f
        var lastRawX = 0f
        var lastRawY = 0f
        var lastMs = 0L
        var isDragging = false

        view.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    physicsRunning = false
                    handler.removeCallbacks(physicsStepRunnable)
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    lastRawX = ev.rawX
                    lastRawY = ev.rawY
                    startTx = v.translationX
                    startTy = v.translationY
                    lastMs = android.os.SystemClock.uptimeMillis()
                    mascotVx = 0f
                    mascotVy = 0f
                    isDragging = false
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val totalDx = ev.rawX - downRawX
                    val totalDy = ev.rawY - downRawY
                    if (!isDragging && kotlin.math.hypot(totalDx, totalDy) > touchSlop) {
                        isDragging = true
                        view.setExpression(MascotView.Mood.DIZZY, resetAfterMs = 0L)
                        val cfg = prefs.getMascotQuotesConfig()
                        if (cfg.enableDragQuotes) {
                            showMascotBubble("哇，被拎起来了！", autoHideMs = 1500L)
                        }
                    }
                    if (isDragging) {
                        val now = android.os.SystemClock.uptimeMillis()
                        val dt = ((now - lastMs).coerceAtLeast(8L)) / 1000f
                        val maxTx = (topBarWrapper.width - v.width - dp(12)).coerceAtLeast(0).toFloat()
                        v.translationX = (startTx + totalDx).coerceIn(0f, maxTx)
                        v.translationY = (startTy + totalDy).coerceIn(-dp(28).toFloat(), dp(2).toFloat())
                        mascotVx = ((ev.rawX - lastRawX) / dt) * 0.72f
                        mascotVy = ((ev.rawY - lastRawY) / dt) * 0.72f
                        lastRawX = ev.rawX
                        lastRawY = ev.rawY
                        lastMs = now
                    }
                    true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    if (!isDragging) {
                        onMascotTapped()
                    } else {
                        val speed = kotlin.math.hypot(mascotVx, mascotVy)
                        val cfg = prefs.getMascotQuotesConfig()
                        if (speed > dp(160) && cfg.enableDragQuotes) {
                            view.setExpression(MascotView.Mood.HAPPY, resetAfterMs = 900L)
                            showMascotBubble(MascotQuotes.pick(cfg, MascotQuotes.Mood.FUN, bubblePhraseIdx++), autoHideMs = 1800L)
                        } else {
                            view.setExpression(MascotView.Mood.IDLE, resetAfterMs = 0L)
                        }
                        physicsRunning = true
                        lastPhysicsMs = android.os.SystemClock.uptimeMillis()
                        handler.post(physicsStepRunnable)
                    }
                    isDragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun awardMascotXp(points: Int) {
        if (state.isPasswordField || points <= 0) return
        weatherController.recordType(android.os.SystemClock.uptimeMillis(), points)
        updateWeatherMode()
        if (::weatherView.isInitialized && prefs.weatherEnabled) {
            weatherView.pulseGust((0.08f * points).coerceAtMost(0.26f))
        }
        val oldXp = prefs.mascotXp
        val newXp = oldXp + points
        prefs.mascotXp = newXp
        // Daily typing automatically drips Ink Drops (10 chars = +1 墨滴) for the Summit camp
        val totalChars = prefs.summitTypingCharBucket + points
        if (totalChars >= 10) {
            prefs.summitInkDrops += totalChars / 10
            prefs.summitTypingCharBucket = totalChars % 10
        } else {
            prefs.summitTypingCharBucket = totalChars
        }
        val newStage = MascotPet.stageForXp(newXp)
        if (::mascotView.isInitialized) {
            mascotView.evolutionLevel = newStage.level
            if (MascotPet.didLevelUp(oldXp, newXp)) {
                mascotView.triggerHappy(withFirework = true, bigFirework = true)
                showMascotBubble(MascotPet.levelUpMessage(newStage.level), autoHideMs = 3000L)
                scheduleNextBubble(initialDelayMs = 7000L)
            } else {
                mascotView.triggerHappy(withFirework = true, bigFirework = false)
            }
        }
    }

    fun onFinishInput() {
        cancelAllTransient()
        apply(state.onFinishInput())
    }

    fun onWindowShown() {
        captureCurrentClip()
    }

    fun onWindowHidden() {
        cancelAllTransient()
    }

    fun onDestroy() {
        cancelAllTransient()
        try {
            clipboardManager?.removePrimaryClipChangedListener(clipListener)
        } catch (_: Throwable) {
        }
        calmSound.release()
        popup.release()
    }

    fun onSelectionChanged(candidatesStart: Int, candidatesEnd: Int) {
        apply(state.onSelectionChanged(candidatesStart, candidatesEnd))
        refreshCursorMirror()
    }

    fun onDictionaryReady() {
        handler.post {
            apply(state.onDictionaryReady())
        }
    }

    private fun playSendWarmGlow() {
        if (!::sendGlowBar.isInitialized) return
        sendGlowAnim?.cancel()
        sendGlowAnim = android.animation.ValueAnimator.ofFloat(0f, 0.58f, 0f).apply {
            duration = 420L
            addUpdateListener { anim ->
                sendGlowBar.alpha = anim.animatedValue as Float
            }
            start()
        }
    }

    private fun pickIdleGreetingOrCareReminder(cal: java.util.Calendar, hour: Int): String {
        val month = cal.get(java.util.Calendar.MONTH) + 1
        val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val seasonal = com.shankuai.ime.core.SeasonalMoment.momentFor(month, day, prefs.careBirthdayMmDd)
        if (seasonal != null) {
            val shownKey = "${todayDayKey()}:${seasonal.key}"
            if (lastSeasonalShownKey != shownKey) {
                lastSeasonalShownKey = shownKey
                return seasonal.greeting
            }
        }
        if (prefs.careRemindersEnabled) {
            val today = todayDayKey()
            val activeMin = if (activeSessionStartMs > 0L) {
                ((android.os.SystemClock.uptimeMillis() - activeSessionStartMs) / 60_000L).toInt().coerceAtLeast(0)
            } else 0
            val savedRaw = prefs.careShownKeysRaw
            val shown = savedRaw.split(',').filter { it.contains(today) }.toMutableSet()
            val rem = com.shankuai.ime.core.CareReminder.pick(
                dayKey = today,
                hourOfDay = hour,
                month = month,
                day = day,
                activeTypingMinutes = activeMin,
                birthdayMmDd = prefs.careBirthdayMmDd,
                shownKeys = shown
            )
            if (rem != null) {
                shown.add(rem.key)
                prefs.careShownKeysRaw = shown.joinToString(",")
                return rem.text
            }
        }
        return MascotPet.greetingForHour(hour)
    }

    private fun cancelAllTransient() {
        timers.cancelAll()
        stopJellyEntrance()
        sendGlowAnim?.cancel()
        sendGlowAnim = null
        if (::sendGlowBar.isInitialized) sendGlowBar.alpha = 0f
        if (::bodyContainer.isInitialized) {
            bodyContainer.animate().cancel()
            bodyContainer.alpha = 1f
            bodyContainer.translationY = 0f
        }
        if (::rootLayout.isInitialized) rootLayout.alpha = 1f
        physicsRunning = false
        handler.removeCallbacks(physicsStepRunnable)
        handler.removeCallbacks(showBubbleRunnable)
        handler.removeCallbacks(hideBubbleRunnable)
        idleGreetingRunnable?.let { handler.removeCallbacks(it) }
        idleGreetingRunnable = null
        deferredClipCheckRunnable?.let { handler.removeCallbacks(it) }
        deferredClipCheckRunnable = null
        hideMascotBubble(animated = false)
        if (::weatherView.isInitialized) weatherView.setActive(false)
        if (activeSessionStartMs > 0L) lastSessionActiveMs = android.os.SystemClock.uptimeMillis()
        longPressFiredKey = null
        activeBackspaceView = null
        renderer.dismissPopups()
        popup.dismiss()
    }

    private fun canShowPeriodicBubble(): Boolean {
        val cfg = prefs.getMascotQuotesConfig()
        return ::mascotBubble.isInitialized &&
            cfg.intervalSeconds > 0 &&
            cfg.enableIdleGreeting &&
            !isToolbarExpanded &&
            !state.hasComposing &&
            state.nextWordSuggestions.isEmpty() &&
            state.panelMode == InputStateMachine.PanelMode.ALPHA &&
            getSmartClipSuggestion() == null &&
            getDueMailCount() == 0 &&
            mascotBubble.isAttachedToWindow
    }

    private fun scheduleNextBubble(initialDelayMs: Long? = null) {
        handler.removeCallbacks(showBubbleRunnable)
        val intervalMs = prefs.getMascotQuotesConfig().intervalSeconds * 1000L
        if (intervalMs <= 0L) return
        val delay = initialDelayMs ?: intervalMs
        handler.postDelayed(showBubbleRunnable, delay)
    }

    private fun showMascotBubble(message: String, autoHideMs: Long) {
        if (!::mascotBubble.isInitialized || !::mascotBubbleText.isInitialized) return
        handler.removeCallbacks(hideBubbleRunnable)
        mascotBubbleText.text = message
        mascotBubbleText.typeface = FontManager.current(context, prefs.isBold)
        mascotBubble.animate().cancel()
        mascotBubble.visibility = View.VISIBLE
        mascotBubble.alpha = 0f
        mascotBubble.scaleX = 0.72f
        mascotBubble.scaleY = 0.72f
        mascotBubble.pivotX = 0f
        mascotBubble.pivotY = dp(14).toFloat()
        mascotBubble.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(240L)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.35f))
            .start()
        if (autoHideMs > 0L) {
            handler.postDelayed(hideBubbleRunnable, autoHideMs)
        }
    }

    private fun hideMascotBubble(animated: Boolean) {
        if (!::mascotBubble.isInitialized) return
        handler.removeCallbacks(hideBubbleRunnable)
        mascotBubble.animate().cancel()
        if (!animated || mascotBubble.visibility != View.VISIBLE) {
            mascotBubble.visibility = View.GONE
            return
        }
        mascotBubble.animate()
            .alpha(0f)
            .scaleX(0.8f)
            .scaleY(0.8f)
            .setDuration(160L)
            .withEndAction {
                mascotBubble.visibility = View.GONE
            }
            .start()
    }

    private fun onMascotTapped() {
        feedback()
        if (state.hasComposing || state.nextWordSuggestions.isNotEmpty()) {
            mascotView.triggerHappy()
            return
        }
        isToolbarExpanded = !isToolbarExpanded
        if (isToolbarExpanded) {
            handler.removeCallbacks(showBubbleRunnable)
            hideMascotBubble(animated = false)
            mascotView.triggerHappy()
            renderer.renderTopBarContent(
                topBarContentContainer,
                state,
                renderConfig(),
                isToolbarExpanded = true,
                animateExpand = true
            )
        } else {
            mascotView.triggerBounce(celebrate = false)
            renderer.renderTopBarContent(
                topBarContentContainer,
                state,
                renderConfig(),
                isToolbarExpanded = false,
                animateExpand = false
            )
            showMascotBubble("藏好啦！", autoHideMs = 1100L)
            scheduleNextBubble(initialDelayMs = 5600L)
        }
    }

    private fun apply(output: InputStateMachine.Output) {
        val useBatch = output.effects.count {
            it is InputStateMachine.Effect.CommitText ||
                it is InputStateMachine.Effect.SetComposing ||
                it is InputStateMachine.Effect.CancelComposing ||
                it is InputStateMachine.Effect.FinishComposing ||
                it is InputStateMachine.Effect.DeleteBackward ||
                it is InputStateMachine.Effect.DeleteWordBackward
        } > 1
        if (useBatch) listener.onBeginBatchEdit()
        try {
            for (effect in output.effects) {
                when (effect) {
                    is InputStateMachine.Effect.CommitText -> commitOrDraft(effect.text)
                    is InputStateMachine.Effect.SetComposing -> listener.onSetComposing(effect.text)
                    InputStateMachine.Effect.CancelComposing -> listener.onCancelComposing()
                    InputStateMachine.Effect.FinishComposing -> listener.onFinishComposing()
                    InputStateMachine.Effect.DeleteBackward -> {
                        if (draftSession.isCapturing && !state.isPasswordField) {
                            draftSession.backspace()
                            prefs.draftPadRaw = draftSession.serialize()
                        } else {
                            listener.onBackspace()
                        }
                    }
                    InputStateMachine.Effect.DeleteWordBackward -> {
                        if (draftSession.isCapturing && !state.isPasswordField) {
                            draftSession.deleteWordBackward()
                            prefs.draftPadRaw = draftSession.serialize()
                        } else {
                            listener.onDeleteWordBackward()
                        }
                    }
                    is InputStateMachine.Effect.PerformEditAction -> listener.onEditorEditAction(effect.action)
                    InputStateMachine.Effect.Enter -> {
                        calmSound.playTail(prefs.keySoundStyle)
                        playSendWarmGlow()
                        if (draftSession.isCapturing && !state.isPasswordField) {
                            draftSession.newline()
                            prefs.draftPadRaw = draftSession.serialize()
                        } else {
                            listener.onEnter()
                        }
                    }
                    InputStateMachine.Effect.HideKeyboard -> listener.onHideKeyboard()
                    InputStateMachine.Effect.SwitchNextIme -> listener.onSwitchNextIme()
                    InputStateMachine.Effect.CancelTimers -> cancelAllTransient()
                }
            }
        } finally {
            if (useBatch) listener.onEndBatchEdit()
        }
        applyRender(output.render)
    }

    private fun applyRender(scope: InputStateMachine.RenderScope) {
        if (!::rootLayout.isInitialized || scope == InputStateMachine.RenderScope.NONE) return
        val cfg = renderConfig()
        if (state.hasComposing || state.nextWordSuggestions.isNotEmpty()) {
            hideMascotBubble(animated = false)
        }
        when (scope) {
            InputStateMachine.RenderScope.TOP_BAR -> {
                renderer.renderTopBarContent(
                    topBarContentContainer,
                    state,
                    cfg,
                    isToolbarExpanded = isToolbarExpanded,
                    animateExpand = false
                )
            }
            InputStateMachine.RenderScope.BODY -> {
                // Rebuilding body replaces key views; cancel pending long-press and popup safely
                timers.cancelLongPress()
                longPressFiredKey = null
                popup.dismiss()
                renderer.renderBody(bodyContainer, state, cfg)
            }
            InputStateMachine.RenderScope.ALL -> {
                cancelAllTransient()
                renderer.renderTopBarContent(
                    topBarContentContainer,
                    state,
                    cfg,
                    isToolbarExpanded = isToolbarExpanded,
                    animateExpand = false
                )
                renderer.renderBody(bodyContainer, state, cfg)
            }
            InputStateMachine.RenderScope.NONE -> Unit
        }
        if (::weatherView.isInitialized) {
            weatherView.setLowPowerMode(state.panelMode != InputStateMachine.PanelMode.ALPHA)
        }
        if (canShowPeriodicBubble()) {
            scheduleNextBubble()
        }
        refreshCursorMirror()
    }

    private fun refreshCursorMirror() {
        if (!::rootLayout.isInitialized) return
        if (resolveGeekLayout() != com.shankuai.ime.core.GeekModePolicy.ActiveLayout.PORTRAIT) {
            renderer.updateCursorMirror(getCursorMirror())
        }
    }

    // --- KeyboardViewRenderer.Callbacks ---

    override fun onLetterDown(view: View, lower: String, display: String, hint: String) {
        consecutiveBackspaces = 0
        longPressFiredKey = null
        feedback()
        if (::mascotView.isInitialized) mascotView.triggerSquash()
        val cfg = renderConfig()
        popup.show(view, display, cfg.typeface, cfg.theme)
        timers.startLongPress(lower) {
            if (!view.isAttachedToWindow) return@startLongPress
            longPressFiredKey = lower
            feedback()
            if (::mascotView.isInitialized) mascotView.triggerBounce(celebrate = false)
            popup.show(view, hint, cfg.typeface, cfg.theme)
            apply(state.onLongPressHint(hint))
        }
    }

    override fun onLetterUp(view: View, lower: String) {
        timers.cancelLongPress(lower)
        popup.dismiss(view)
        if (longPressFiredKey == lower) {
            longPressFiredKey = null
            return
        }
        if (::mascotView.isInitialized) mascotView.triggerBounce(celebrate = false)
        apply(state.onLetterTyped(lower))
    }

    override fun onLetterCancel(view: View, lower: String) {
        timers.cancelLongPress(lower)
        if (longPressFiredKey == lower) longPressFiredKey = null
        if (::mascotView.isInitialized) mascotView.settleToRest()
        popup.dismiss(view)
    }

    override fun onLetterDetached(view: View, lower: String) {
        timers.cancelLongPress(lower)
        if (longPressFiredKey == lower) longPressFiredKey = null
        popup.dismiss(view)
    }

    override fun onBackspaceDown(view: View) {
        activeBackspaceView = view
        val startedWithComposing = state.hasComposing
        val nowMs = android.os.SystemClock.uptimeMillis()
        consecutiveBackspaces = if (nowMs - lastBackspaceMs <= 1200L) consecutiveBackspaces + 1 else 1
        lastBackspaceMs = nowMs
        weatherController.recordBackspace(nowMs)
        receiptTracker.recordBackspace(todayDayKey(), state.isPasswordField)
        prefs.typingReceiptRaw = receiptTracker.serialize()
        updateWeatherMode()
        if (::weatherView.isInitialized && prefs.weatherEnabled && consecutiveBackspaces >= 2) {
            weatherView.pulseGust(0.16f)
        }
        feedback()
        if (::mascotView.isInitialized) {
            if (consecutiveBackspaces >= 3) {
                mascotView.triggerQuietMood(MascotView.Mood.SWEAT, 1100L)
            } else {
                mascotView.triggerPacmanChomp()
            }
        }
        val hourNow = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (com.shankuai.ime.core.WarmMomentPolicy.shouldOfferTeaForBackspaces(
                hourOfDay = hourNow,
                consecutiveBackspaces = consecutiveBackspaces,
                nowMs = nowMs,
                lastOfferedAtMs = lastTeaOfferedMs,
                isPasswordField = state.isPasswordField
            )
        ) {
            lastTeaOfferedMs = nowMs
            showMascotBubble(com.shankuai.ime.core.WarmMomentPolicy.teaMessage(isLateNight = true), autoHideMs = 2600L)
        }
        apply(state.onBackspaceStep())
        if (startedWithComposing && !state.hasComposing) {
            // Stop after clearing the last pinyin char so holding doesn't erase confirmed text
            return
        }
        timers.startRepeatDelete {
            if (activeBackspaceView !== view || !view.isAttachedToWindow || !view.isShown) {
                timers.stopRepeatDelete()
                activeBackspaceView = null
                return@startRepeatDelete
            }
            val wasComposing = state.hasComposing
            if (::mascotView.isInitialized) mascotView.triggerPacmanChomp()
            apply(state.onBackspaceStep())
            if (wasComposing && !state.hasComposing) {
                // Finished clearing remaining pinyin — pause repeat-delete before hitting committed text
                timers.stopRepeatDelete()
                activeBackspaceView = null
            }
        }
    }

    override fun onBackspaceUp(view: View) {
        if (activeBackspaceView === view) {
            activeBackspaceView = null
        }
        timers.stopRepeatDelete()
    }

    override fun onBackspaceSwipeLeft(view: View) {
        if (activeBackspaceView === view) {
            activeBackspaceView = null
        }
        timers.stopRepeatDelete()
        feedback()
        if (::mascotView.isInitialized) mascotView.triggerBounce(celebrate = false)
        apply(state.onBackspaceSwipeLeft())
    }

    override fun onBackspaceDetached(view: View) {
        if (activeBackspaceView === view) {
            activeBackspaceView = null
            timers.stopRepeatDelete()
        }
    }

    override fun onSymbolTap(sym: String) {
        if (::mascotView.isInitialized) mascotView.triggerBounce(celebrate = false)
        apply(state.onSymbolTyped(sym))
    }

    override fun onSpaceTap() {
        if (::mascotView.isInitialized) mascotView.triggerBounce(celebrate = state.hasComposing)
        apply(state.onSpace())
    }

    override fun onSpaceLongPress() {
        listener.onSwitchNextIme()
    }

    override fun onSpaceCursorMove(steps: Int) {
        if (state.hasComposing) {
            // Scenario B: move internal cursor inside rawPinyin so user can fix a typo
            // and regenerate Chinese candidates without committing raw English or deleting!
            apply(state.onMoveComposingCursor(steps))
        } else {
            listener.onMoveCursor(steps)
        }
    }

    override fun onEnterTap() {
        apply(state.onEnter())
    }

    override fun onShiftTap() {
        apply(state.onShiftTap(System.currentTimeMillis()))
    }

    override fun onToggleLanguage() {
        val output = state.onToggleLanguage()
        prefs.isEnglishDefault = state.isEnglish
        apply(output)
    }

    override fun onToggleSymbolsLanguage() {
        apply(state.onToggleSymbolsLanguage())
    }

    override fun onNextSymbolsPage(totalPages: Int) {
        apply(state.onNextSymbolsPage(totalPages))
    }

    override fun onSetPanelMode(mode: InputStateMachine.PanelMode) {
        apply(state.onSetPanelMode(mode))
    }

    override fun onToggleEmojiPanel() {
        apply(state.onToggleEmojiPanel())
    }

    override fun onSetEmojiTab(tab: InputStateMachine.EmojiTab) {
        apply(state.onSetEmojiTab(tab))
    }

    override fun onCommitCandidate(cand: Candidate) {
        val nowMs = android.os.SystemClock.uptimeMillis()
        awardMascotXp(cand.text.length.coerceAtLeast(1))
        receiptTracker.recordCommit(cand.text, nowMs, todayDayKey(), state.isPasswordField)
        prefs.typingReceiptRaw = receiptTracker.serialize()
        apply(state.onCommitCandidate(cand))
        if (com.shankuai.ime.core.WarmMomentPolicy.shouldOfferTeaForPhrase(
                phrase = cand.text,
                nowMs = nowMs,
                lastOfferedAtMs = lastTeaOfferedMs,
                isPasswordField = state.isPasswordField
            )
        ) {
            lastTeaOfferedMs = nowMs
            val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            showMascotBubble(
                com.shankuai.ime.core.WarmMomentPolicy.teaMessage(isLateNight = h >= 23 || h < 5),
                autoHideMs = 2600L
            )
        }
    }

    override fun onPinCandidate(word: String) {
        apply(state.onPinCandidate(word))
        try {
            Toast.makeText(context, "已置顶「$word」", Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
        }
    }

    override fun onCommitSplitChar(ch: String) {
        commitOrDraft(ch)
        awardMascotXp(1)
        apply(state.onClearComposing())
    }

    override fun getToneSticker(): com.shankuai.ime.core.ToneSticker.Suggestion? {
        if (!prefs.toneStickerEnabled || state.hasComposing || state.isPasswordField) return null
        if (resolveGeekLayout() != com.shankuai.ime.core.GeekModePolicy.ActiveLayout.PORTRAIT) return null
        return com.shankuai.ime.core.ToneSticker.suggestFor(state.lastCommittedWord, state.isPasswordField)
    }

    override fun onApplyToneSticker(sticker: com.shankuai.ime.core.ToneSticker.Suggestion) {
        val codePoints = sticker.trigger.codePointCount(0, sticker.trigger.length)
        if (draftSession.isCapturing && !state.isPasswordField) {
            repeat(codePoints) { draftSession.backspace() }
            commitOrDraft(sticker.warmText)
        } else {
            listener.onBeginBatchEdit()
            try {
                repeat(codePoints) { listener.onBackspace() }
                commitOrDraft(sticker.warmText)
            } finally {
                listener.onEndBatchEdit()
            }
        }
        awardMascotXp(1)
        if (::mascotView.isInitialized) {
            mascotView.triggerQuietMood(MascotView.Mood.HAPPY, 900L)
        }
        apply(state.clearLastCommittedWord())
    }

    override fun onForgetCandidate(word: String) {
        if (prefs.getUserBoost(word) <= 0) return
        apply(state.onForgetCandidate(word))
        try {
            Toast.makeText(context, "已从词频中移除「$word」", Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
        }
    }

    override fun onCommitNextWord(word: String) {
        awardMascotXp(word.length.coerceAtLeast(1))
        apply(state.onCommitNextWord(word))
    }

    override fun onCommitEmoji(text: String) {
        awardMascotXp(1)
        apply(state.onCommitEmojiOrKaomoji(text))
    }

    override fun onToggleExpandCandidates() {
        apply(state.onToggleExpandCandidates())
    }

    override fun onClearComposing() {
        apply(state.onClearComposing())
    }

    override fun onToggleBold() {
        prefs.isBold = !prefs.isBold
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    override fun onPasteClick() {
        captureCurrentClip()
        apply(state.onToggleClipboardPanel())
    }

    private fun commitOrDraft(text: String) {
        if (draftSession.isCapturing && !state.isPasswordField) {
            draftSession.append(text)
            prefs.draftPadRaw = draftSession.serialize()
            val st = draftSession.stats()
            showMascotBubble("草稿 ${st.charCount}字 · ${st.readSeconds}秒", autoHideMs = 1500L)
        } else {
            listener.onCommitText(text)
        }
    }

    override fun onClipboardItemClick(text: String) {
        commitOrDraft(text)
        awardMascotXp(1)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onTogglePinClipboardItem(text: String) {
        clipboardHistory.togglePin(text)
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onDeleteClipboardItem(text: String) {
        clipboardHistory.remove(text)
        if (::mascotView.isInitialized) mascotView.triggerPacmanChomp()
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    override fun isClipboardItemPinned(text: String): Boolean = clipboardHistory.isPinned(text)

    override fun onClearClipboardHistory() {
        clipboardHistory.clear(keepPinned = true)
        if (::mascotView.isInitialized) mascotView.triggerPacmanChomp()
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    override fun getClipboardItems(): List<String> = clipboardHistory.items()

    override fun onPhrasesClick() {
        apply(state.onTogglePhrasesPanel())
    }

    override fun onPhraseItemClick(text: String) {
        commitOrDraft(text)
        awardMascotXp(1)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun getQuickPhrases(): List<String> = prefs.getQuickPhrases()

    override fun getQuickPhraseEntries() = com.shankuai.ime.core.QuickPhrases.parseEntries(prefs.quickPhrasesRaw)

    override fun onEditPanelClick() {
        apply(state.onToggleEditPanel())
    }

    override fun onEditAction(action: InputStateMachine.EditAction) {
        apply(state.onEditAction(action))
    }

    override fun onToggleRpgPanel() {
        apply(state.onToggleRpgPanel())
    }

    override fun onSetRpgTab(tab: InputStateMachine.RpgTab) {
        apply(state.onSetRpgTab(tab))
    }

    override fun onSetRpgBarPercent(percent: Int) {
        apply(state.onSetRpgBarPercent(percent))
    }

    override fun onCommitRpgText(text: String) {
        commitOrDraft(text)
        awardMascotXp(2)
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun getRpgSourceText(): String {
        val clip = clipboardHistory.items().firstOrNull()?.replace('\n', ' ')?.trim()
        return if (!clip.isNullOrEmpty() && clip.length <= 24) clip else com.shankuai.ime.core.RpgTextArt.DEFAULT_BOX_SAMPLE
    }

    override fun onToggleBombPanel() {
        val src = clipboardHistory.items().firstOrNull().orEmpty()
        if (state.panelMode != InputStateMachine.PanelMode.BOMB) {
            bombSession.load(src)
        }
        apply(state.onToggleBombPanel())
    }

    override fun getBombSession(): com.shankuai.ime.core.WordTileBomb.Session = bombSession

    override fun onBombToggleTile(index: Int) {
        bombSession.togglePick(index)
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onBombSwapTileLeft(index: Int) {
        if (index > 0) {
            bombSession.moveTile(index, index - 1)
            applyRender(InputStateMachine.RenderScope.BODY)
        }
    }

    override fun onBombClearPicked() {
        bombSession.clearPicked()
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onBombCommit(text: String) {
        commitOrDraft(text)
        awardMascotXp(2)
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onToggleDraftPanel() {
        apply(state.onToggleDraftPanel())
    }

    override fun getDraftSession(): com.shankuai.ime.core.DraftPad.Session = draftSession

    override fun onDraftSelectSlot(slot: Int) {
        draftSession.selectSlot(slot)
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onDraftToggleCapture() {
        draftSession.setCapturing(!draftSession.isCapturing)
        if (draftSession.isCapturing) {
            showMascotBubble("草稿模式开启，放心打字！", autoHideMs = 1800L)
            apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
        } else {
            applyRender(InputStateMachine.RenderScope.BODY)
        }
    }

    override fun onDraftPasteClip() {
        val clip = clipboardHistory.items().firstOrNull() ?: return
        draftSession.append(clip)
        prefs.draftPadRaw = draftSession.serialize()
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onDraftClearSlot() {
        draftSession.clearActive()
        prefs.draftPadRaw = draftSession.serialize()
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    private fun updateWeatherMode() {
        if (!::weatherView.isInitialized || !prefs.weatherEnabled) return
        val cal = java.util.Calendar.getInstance()
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val month = cal.get(java.util.Calendar.MONTH) + 1
        weatherView.setSeason(com.shankuai.ime.core.TypingWeather.Season.fromMonth(month))
        weatherView.setMode(weatherController.resolveMode(android.os.SystemClock.uptimeMillis(), hour))
    }

    override fun onToggleWeather() {
        val cur = com.shankuai.ime.core.TypingWeather.Intensity.fromPref(prefs.weatherIntensity)
        val next = when (cur) {
            com.shankuai.ime.core.TypingWeather.Intensity.OFF -> com.shankuai.ime.core.TypingWeather.Intensity.SOFT
            com.shankuai.ime.core.TypingWeather.Intensity.SOFT -> com.shankuai.ime.core.TypingWeather.Intensity.VIVID
            com.shankuai.ime.core.TypingWeather.Intensity.VIVID -> com.shankuai.ime.core.TypingWeather.Intensity.OFF
        }
        prefs.weatherIntensity = next.prefValue
        if (::weatherView.isInitialized) {
            weatherView.setIntensity(next)
            weatherView.setActive(next != com.shankuai.ime.core.TypingWeather.Intensity.OFF)
            if (next != com.shankuai.ime.core.TypingWeather.Intensity.OFF) updateWeatherMode()
        }
        if (::topBarWrapper.isInitialized) {
            topBarWrapper.background = floatingTopDrawable(applyBarAlpha(theme.barBg, next))
        }
        if (::topBarDividerTop.isInitialized) topBarDividerTop.setBackgroundColor(applyDividerAlpha(theme.barDivider, next))
        if (::topBarDividerBottom.isInitialized) topBarDividerBottom.setBackgroundColor(applyDividerAlpha(theme.barDivider, next))
        showMascotBubble("天气窗：${next.label}", autoHideMs = 1200L)
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    private fun applyBarAlpha(color: Int, intensity: com.shankuai.ime.core.TypingWeather.Intensity): Int {
        val alpha = com.shankuai.ime.core.TypingWeather.barAlphaForIntensity(intensity)
        return if (alpha >= 255) color else (color and 0x00FFFFFF) or (alpha shl 24)
    }

    private fun applyDividerAlpha(color: Int, intensity: com.shankuai.ime.core.TypingWeather.Intensity): Int {
        val alpha = when (intensity) {
            com.shankuai.ime.core.TypingWeather.Intensity.OFF -> (color ushr 24) and 0xFF
            com.shankuai.ime.core.TypingWeather.Intensity.SOFT -> 96
            com.shankuai.ime.core.TypingWeather.Intensity.VIVID -> 52
        }
        return (color and 0x00FFFFFF) or (alpha shl 24)
    }

    override fun getSmartClipSuggestion(): com.shankuai.ime.core.SmartClipSuggester.Suggestion? {
        return com.shankuai.ime.core.SmartClipSuggester.suggest(
            rawText = lastClipText,
            capturedAtMs = lastClipCapturedMs,
            nowMs = android.os.SystemClock.uptimeMillis(),
            isPasswordField = state.isPasswordField,
            isSensitiveClip = false,
            dismissedText = dismissedClipText
        )
    }

    override fun onSmartClipApply(suggestion: com.shankuai.ime.core.SmartClipSuggester.Suggestion) {
        dismissedClipText = suggestion.sourceText
        if (suggestion.kind == com.shankuai.ime.core.SmartClipSuggester.Kind.WORD_BOMB) {
            bombSession.load(suggestion.payload)
            apply(state.onToggleBombPanel())
            return
        }
        commitOrDraft(suggestion.payload)
        awardMascotXp(1)
        if (::mascotView.isInitialized) {
            mascotView.triggerQuietMood(MascotView.Mood.STAR, 1200L)
        }
        applyRender(InputStateMachine.RenderScope.TOP_BAR)
    }

    override fun onSmartClipDismiss(sourceText: String) {
        dismissedClipText = sourceText
        applyRender(InputStateMachine.RenderScope.TOP_BAR)
    }

    override fun isWeatherEnabled(): Boolean = prefs.weatherEnabled

    override fun onToggleMagicPanel() {
        apply(state.onToggleMagicPanel())
    }

    override fun getMagicSourceText(): String {
        val clip = clipboardHistory.items().firstOrNull()?.replace('\n', ' ')?.trim()
        return if (!clip.isNullOrEmpty()) clip else com.shankuai.ime.core.TextMagicWand.DEFAULT_SAMPLE
    }

    override fun lookupCharPinyin(ch: String): String? = engine.lookupPinyinForChar(ch)

    override fun onMagicCommit(text: String) {
        commitOrDraft(text)
        awardMascotXp(2)
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onToggleReceiptPanel() {
        apply(state.onToggleReceiptPanel())
    }

    override fun getReceiptSnapshot(): com.shankuai.ime.core.TypingReceipt.Snapshot =
        receiptTracker.snapshot(todayDayKey())

    override fun getReceiptStamp(): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return com.shankuai.ime.core.TypingReceipt.assignStamp(getReceiptSnapshot(), hour)
    }

    override fun onSendReceipt(text: String) {
        listener.onCommitText(text) // invariant-exempt: receipt launch always sends to host chat (expires: never)
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = true)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onToggleMailboxPanel() {
        apply(state.onToggleMailboxPanel())
    }

    override fun getDueMailCount(): Int {
        val letters = com.shankuai.ime.core.TimeMailbox.parse(prefs.timeMailboxRaw)
        return com.shankuai.ime.core.TimeMailbox.dueLetters(letters, System.currentTimeMillis()).size
    }

    override fun getDueLetters(): List<com.shankuai.ime.core.TimeMailbox.Letter> {
        val letters = com.shankuai.ime.core.TimeMailbox.parse(prefs.timeMailboxRaw)
        return com.shankuai.ime.core.TimeMailbox.dueLetters(letters, System.currentTimeMillis())
    }

    override fun getPendingMailCount(): Int {
        val letters = com.shankuai.ime.core.TimeMailbox.parse(prefs.timeMailboxRaw)
        return com.shankuai.ime.core.TimeMailbox.pendingCount(letters, System.currentTimeMillis())
    }

    override fun getMailSourceText(): String {
        val draft = draftSession.textOf().trim()
        if (draft.isNotEmpty()) return draft
        return clipboardHistory.items().firstOrNull()?.trim().orEmpty()
    }

    override fun getCurrentFortune(): com.shankuai.ime.core.TimeMailbox.Fortune =
        com.shankuai.ime.core.TimeMailbox.drawDailyFortune(todayDayKey(), fortuneOffset)

    override fun onSendTimeLetter(delayDays: Int) {
        val src = getMailSourceText().ifEmpty { "愿未来的你一切顺利，记得少熬夜！" }
        val now = System.currentTimeMillis()
        val letter = com.shankuai.ime.core.TimeMailbox.createLetter("m$now", src, now, delayDays) ?: return
        val existing = com.shankuai.ime.core.TimeMailbox.parse(prefs.timeMailboxRaw)
        prefs.timeMailboxRaw = com.shankuai.ime.core.TimeMailbox.serialize(
            com.shankuai.ime.core.TimeMailbox.addLetter(existing, letter)
        )
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        val msg = if (delayDays == 0) "信已寄达，快拆开看看~" else "已投递！${delayDays} 天后提醒你拆信"
        showMascotBubble(msg, autoHideMs = 1800L)
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    override fun onOpenMailLetter(id: String) {
        val existing = com.shankuai.ime.core.TimeMailbox.parse(prefs.timeMailboxRaw)
        prefs.timeMailboxRaw = com.shankuai.ime.core.TimeMailbox.serialize(
            com.shankuai.ime.core.TimeMailbox.markOpened(existing, id)
        )
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    override fun onDrawNextFortune() {
        fortuneOffset++
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onCommitFortune(text: String) {
        commitOrDraft(text)
        awardMascotXp(1)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    private fun loadExcerptItems(): List<com.shankuai.ime.core.ExcerptPocket.Item> {
        val parsed = com.shankuai.ime.core.ExcerptPocket.parse(prefs.excerptPocketRaw)
        return if (parsed.isEmpty()) com.shankuai.ime.core.ExcerptPocket.DEFAULT_SAMPLES else parsed
    }

    override fun onToggleExcerptPanel() {
        apply(state.onToggleExcerptPanel())
    }

    override fun getExcerptItems(): List<com.shankuai.ime.core.ExcerptPocket.Item> = loadExcerptItems()

    override fun getExcerptActiveTag(): String = excerptActiveTag

    override fun getExcerptSaveSource(): String {
        val draft = draftSession.textOf().trim()
        if (draft.isNotEmpty()) return draft
        return clipboardHistory.items().firstOrNull()?.trim().orEmpty()
    }

    override fun getExcerptReviewItem(): com.shankuai.ime.core.ExcerptPocket.Item? =
        com.shankuai.ime.core.ExcerptPocket.pickReview(
            com.shankuai.ime.core.ExcerptPocket.filterByTag(loadExcerptItems(), excerptActiveTag),
            excerptReviewSeed
        )

    override fun onExcerptSelectTag(tag: String) {
        excerptActiveTag = tag
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onExcerptSaveFromSource() {
        val src = getExcerptSaveSource()
        if (src.isEmpty()) {
            showMascotBubble("先复制一句话或写草稿再来收藏~", autoHideMs = 1800L)
            return
        }
        val tag = if (excerptActiveTag == com.shankuai.ime.core.ExcerptPocket.TAG_ALL) "好句" else excerptActiveTag
        val current = com.shankuai.ime.core.ExcerptPocket.parse(prefs.excerptPocketRaw)
        val next = com.shankuai.ime.core.ExcerptPocket.add(current, src, tag, System.currentTimeMillis())
        prefs.excerptPocketRaw = com.shankuai.ime.core.ExcerptPocket.serialize(next)
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        showMascotBubble("已收进「$tag」摘抄本！", autoHideMs = 1500L)
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onExcerptNextReview() {
        excerptReviewSeed++
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onExcerptInsertItem(text: String) {
        commitOrDraft(text)
        awardMascotXp(1)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onExcerptDeleteItem(id: String) {
        val current = com.shankuai.ime.core.ExcerptPocket.parse(prefs.excerptPocketRaw)
        val next = com.shankuai.ime.core.ExcerptPocket.remove(current, id)
        prefs.excerptPocketRaw = com.shankuai.ime.core.ExcerptPocket.serialize(next)
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onToggleStudyPanel() {
        apply(state.onToggleStudyPanel())
    }

    override fun onSetStudyTab(tab: InputStateMachine.StudyTab) {
        apply(state.onSetStudyTab(tab))
    }

    override fun getStudyOffset(): Int = studyOffset

    override fun getStudyClipQuery(): String =
        clipboardHistory.items().firstOrNull()?.trim().orEmpty()

    override fun onStudyRotate() {
        studyOffset += 3
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onStudyInsert(text: String) {
        commitOrDraft(text)
        awardMascotXp(1)
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onToggleHugPanel() {
        apply(state.onToggleHugPanel())
    }

    override fun onHugComplete() {
        if (state.panelMode != InputStateMachine.PanelMode.HUG) return
        if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        showMascotBubble("抱抱完成，一切都会慢慢变好的 🤍", autoHideMs = 2400L)
    }

    override fun onDraftLaunch(wrapInBox: Boolean) {
        val payload = draftSession.consumeForLaunch(wrapInBox)
        prefs.draftPadRaw = draftSession.serialize()
        if (payload.isNotEmpty()) {
            listener.onCommitText(payload)
            awardMascotXp(3)
            if (::mascotView.isInitialized) mascotView.triggerHappy(withFirework = true, bigFirework = false)
        }
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onSetOneHandMode(mode: String) {
        prefs.oneHandMode = mode
        refreshAppearance()
    }

    override fun onCycleGeekMode() {
        val next = com.shankuai.ime.core.GeekModePolicy.nextToggleMode(resolveGeekLayout())
        prefs.geekMode = next.prefValue
        refreshAppearance()
        showMascotBubble(
            if (next == com.shankuai.ime.core.GeekModePolicy.Mode.SPLIT) "分体极客布局 ⌨️" else "紧凑极客布局 ⌨️",
            autoHideMs = 1200L
        )
    }

    override fun onGeekCursorMove(steps: Int) {
        listener.onMoveCursor(steps)
        refreshCursorMirror()
    }

    override fun onGeekCursorVertical(steps: Int) {
        listener.onMoveCursorVertical(steps)
        refreshCursorMirror()
    }

    override fun onGeekPairCommit(pair: String) {
        if (draftSession.isCapturing && !state.isPasswordField) {
            commitOrDraft(pair)
            return
        }
        listener.onBeginBatchEdit()
        try {
            commitOrDraft(pair)
            listener.onMoveCursor(-1)
        } finally {
            listener.onEndBatchEdit()
        }
        refreshCursorMirror()
    }

    override fun onGeekSymbolCommit(text: String) {
        commitOrDraft(text)
        refreshCursorMirror()
    }

    override fun onPeekGhost(active: Boolean) {
        if (::rootLayout.isInitialized) {
            rootLayout.alpha = if (active) 0.24f else 1f
        }
    }

    override fun getCursorMirror(): com.shankuai.ime.core.CursorMirrorFormatter.Snapshot? {
        if (state.isPasswordField) return null
        val (before, after) = listener.onGetTextAroundCursor(32, 16)
        return com.shankuai.ime.core.CursorMirrorFormatter.format(before, after, state.isPasswordField)
    }

    override fun onOpenSettings() {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    override fun onHideKeyboard() {
        cancelAllTransient()
        listener.onHideKeyboard()
    }

    override fun feedback() {
        if (prefs.vibrate) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(
                        VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    v?.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            } catch (_: Throwable) {
            }
        }
        val soundStyle = prefs.keySoundStyle
        if (soundStyle != Prefs.SOUND_QUIET) {
            calmSound.playKey(soundStyle)
        } else if (prefs.sound) {
            try {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, -1f)
            } catch (_: Throwable) {
            }
        }
    }
}
