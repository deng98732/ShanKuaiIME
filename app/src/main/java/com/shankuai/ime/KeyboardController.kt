package com.shankuai.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.shankuai.ime.core.Candidate
import com.shankuai.ime.core.ClipboardHistory
import com.shankuai.ime.core.InputStateMachine
import com.shankuai.ime.core.InputTypePolicy
import com.shankuai.ime.core.MascotPet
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
    engine: PinyinEngine,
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
        fun onEditorEditAction(action: InputStateMachine.EditAction) {}
        fun onEnter()
        fun onHideKeyboard()
        fun onSwitchNextIme()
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
        quickPhrasesProvider = { prefs.quickPhrasesRaw }
    )
    private val popup = KeyPopupHelper(context)
    private val renderer = KeyboardViewRenderer(context, this)
    private val clipboardHistory = ClipboardHistory(maxItems = 25)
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
    private lateinit var mascotBubbleText: TextView
    private lateinit var mascotView: MascotView
    private lateinit var bodyContainer: FrameLayout

    private var isToolbarExpanded = false
    private var bubblePhraseIdx = 0
    private val bubblePhrases = listOf("快点我，哼！", "哼，不理我吗", "工具藏我这呢~", "戳一下嘛")
    private val showBubbleRunnable = object : Runnable {
        override fun run() {
            if (!canShowPeriodicBubble()) return
            val msg = bubblePhrases[bubblePhraseIdx % bubblePhrases.size]
            bubblePhraseIdx++
            showMascotBubble(msg, autoHideMs = 2600L)
            scheduleNextBubble()
        }
    }
    private val hideBubbleRunnable = Runnable {
        hideMascotBubble(animated = true)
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
        if (state.isPasswordField) return
        try {
            val clip = clipboardManager?.primaryClip ?: return
            if (clip.itemCount > 0) {
                val txt = clip.getItemAt(0).coerceToText(context)?.toString()
                clipboardHistory.record(txt)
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
        showHintDigits = prefs.showHintDigits
    )

    fun createView(): View {
        theme = KeyboardTheme.resolve(context, prefs.themeMode)
        rootLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setBackgroundColor(theme.bgTray)
            setPadding(0, 0, 0, dp(8))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        topBarDividerTop = View(context).apply {
            setBackgroundColor(theme.barDivider)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        }

        topBarWrapper = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            setBackgroundColor(theme.barBg)
            setPadding(dp(6), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        mascotView = MascotView(context).apply {
            evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            setBackdropColor(theme.barBg)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(40)).apply {
                marginEnd = dp(4)
                gravity = android.view.Gravity.BOTTOM
            }
            contentDescription = "点击展开或收起功能栏"
            setOnClickListener {
                onMascotTapped()
            }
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
            setTextColor(android.graphics.Color.parseColor("#9A3412"))
            includeFontPadding = false
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(android.graphics.Color.parseColor("#FFFDF9"))
                setStroke(dp(1), android.graphics.Color.parseColor("#D97757"))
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
            // Tiny pointer triangle dot beside the bubble
            addView(View(context).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(android.graphics.Color.parseColor("#D97757"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(5), dp(5)).apply {
                    marginEnd = dp(3)
                }
            })
            addView(mascotBubbleText)
        }

        rightSlot.addView(topBarContentContainer)
        rightSlot.addView(mascotBubble)

        topBarWrapper.addView(mascotView)
        topBarWrapper.addView(rightSlot)

        topBarDividerBottom = View(context).apply {
            setBackgroundColor(theme.barDivider)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        }

        bodyContainer = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        rootLayout.addView(topBarDividerTop)
        rootLayout.addView(topBarWrapper)
        rootLayout.addView(topBarDividerBottom)
        rootLayout.addView(bodyContainer)

        applyRender(InputStateMachine.RenderScope.ALL)
        return rootLayout
    }

    fun refreshAppearance() {
        if (!::rootLayout.isInitialized) return
        theme = KeyboardTheme.resolve(context, prefs.themeMode)
        rootLayout.setBackgroundColor(theme.bgTray)
        topBarWrapper.setBackgroundColor(theme.barBg)
        topBarDividerTop.setBackgroundColor(theme.barDivider)
        topBarDividerBottom.setBackgroundColor(theme.barDivider)
        if (::mascotView.isInitialized) {
            mascotView.setBackdropColor(theme.barBg)
            mascotView.evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
        }
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    fun onStartInput(editorInfo: EditorInfo?) {
        val spec = InputTypePolicy.analyze(
            inputType = editorInfo?.inputType ?: 0,
            imeOptions = editorInfo?.imeOptions ?: 0
        )
        // Always start collapsed for a clean minimal toolbar
        isToolbarExpanded = false
        apply(state.onStartInput(spec, prefs.isEnglishDefault))
        captureCurrentClip()
        if (::rootLayout.isInitialized) {
            refreshAppearance()
            playJellyEntrance()
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val greeting = MascotPet.greetingForHour(hour)
            handler.postDelayed({
                if (canShowPeriodicBubble()) {
                    showMascotBubble(greeting, autoHideMs = 2400L)
                    scheduleNextBubble(initialDelayMs = 6200L)
                }
            }, 360L)
        }
    }

    /** Subtle jelly spring-in when the keyboard pops up (restrained, not exaggerated). */
    private fun playJellyEntrance() {
        if (!::rootLayout.isInitialized) return
        rootLayout.animate().cancel()
        rootLayout.pivotX = rootLayout.width * 0.5f
        rootLayout.pivotY = rootLayout.height.toFloat()
        rootLayout.translationY = dp(16).toFloat()
        rootLayout.scaleY = 0.94f
        rootLayout.alpha = 0.92f
        rootLayout.animate()
            .translationY(0f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(260L)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.05f))
            .start()
    }

    private fun awardMascotXp(points: Int) {
        if (state.isPasswordField || points <= 0) return
        val oldXp = prefs.mascotXp
        val newXp = oldXp + points
        prefs.mascotXp = newXp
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

    fun onWindowHidden() {
        cancelAllTransient()
    }

    fun onDestroy() {
        cancelAllTransient()
        try {
            clipboardManager?.removePrimaryClipChangedListener(clipListener)
        } catch (_: Throwable) {
        }
        popup.release()
    }

    fun onSelectionChanged(candidatesStart: Int, candidatesEnd: Int) {
        apply(state.onSelectionChanged(candidatesStart, candidatesEnd))
    }

    fun onDictionaryReady() {
        handler.post {
            apply(state.onDictionaryReady())
        }
    }

    private fun cancelAllTransient() {
        timers.cancelAll()
        handler.removeCallbacks(showBubbleRunnable)
        handler.removeCallbacks(hideBubbleRunnable)
        hideMascotBubble(animated = false)
        longPressFiredKey = null
        activeBackspaceView = null
        popup.dismiss()
    }

    private fun canShowPeriodicBubble(): Boolean {
        return ::mascotBubble.isInitialized &&
            !isToolbarExpanded &&
            !state.hasComposing &&
            state.nextWordSuggestions.isEmpty() &&
            state.panelMode == InputStateMachine.PanelMode.ALPHA &&
            mascotBubble.isAttachedToWindow
    }

    private fun scheduleNextBubble(initialDelayMs: Long? = null) {
        handler.removeCallbacks(showBubbleRunnable)
        val delay = initialDelayMs ?: (5200L + kotlin.random.Random.nextLong(2600L))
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
                    is InputStateMachine.Effect.CommitText -> listener.onCommitText(effect.text)
                    is InputStateMachine.Effect.SetComposing -> listener.onSetComposing(effect.text)
                    InputStateMachine.Effect.CancelComposing -> listener.onCancelComposing()
                    InputStateMachine.Effect.FinishComposing -> listener.onFinishComposing()
                    InputStateMachine.Effect.DeleteBackward -> listener.onBackspace()
                    InputStateMachine.Effect.DeleteWordBackward -> listener.onDeleteWordBackward()
                    is InputStateMachine.Effect.PerformEditAction -> listener.onEditorEditAction(effect.action)
                    InputStateMachine.Effect.Enter -> listener.onEnter()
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
        if (canShowPeriodicBubble()) {
            scheduleNextBubble()
        }
    }

    // --- KeyboardViewRenderer.Callbacks ---

    override fun onLetterDown(view: View, lower: String, display: String, hint: String) {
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
        feedback()
        if (::mascotView.isInitialized) mascotView.triggerPacmanChomp()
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
        awardMascotXp(cand.text.length.coerceAtLeast(1))
        apply(state.onCommitCandidate(cand))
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

    override fun onClipboardItemClick(text: String) {
        listener.onCommitText(text)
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
        listener.onCommitText(text)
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
        if (prefs.sound) {
            try {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, -1f)
            } catch (_: Throwable) {
            }
        }
    }
}
