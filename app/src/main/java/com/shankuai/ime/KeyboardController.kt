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
import com.shankuai.ime.core.Candidate
import com.shankuai.ime.core.ClipboardHistory
import com.shankuai.ime.core.InputStateMachine
import com.shankuai.ime.core.InputTypePolicy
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
    private lateinit var mascotView: MascotView
    private lateinit var bodyContainer: FrameLayout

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
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(36)).apply {
                marginEnd = dp(4)
                gravity = android.view.Gravity.BOTTOM
            }
            contentDescription = "山快吉祥物"
            setOnClickListener {
                feedback()
                triggerHappy()
            }
        }

        topBarContentContainer = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        topBarWrapper.addView(mascotView)
        topBarWrapper.addView(topBarContentContainer)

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
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    fun onStartInput(editorInfo: EditorInfo?) {
        val spec = InputTypePolicy.analyze(
            inputType = editorInfo?.inputType ?: 0,
            imeOptions = editorInfo?.imeOptions ?: 0
        )
        apply(state.onStartInput(spec, prefs.isEnglishDefault))
        captureCurrentClip()
        if (::rootLayout.isInitialized) {
            refreshAppearance()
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
        longPressFiredKey = null
        activeBackspaceView = null
        popup.dismiss()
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
        when (scope) {
            InputStateMachine.RenderScope.TOP_BAR -> {
                renderer.renderTopBarContent(topBarContentContainer, state, cfg)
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
                renderer.renderTopBarContent(topBarContentContainer, state, cfg)
                renderer.renderBody(bodyContainer, state, cfg)
            }
            InputStateMachine.RenderScope.NONE -> Unit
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
        if (::mascotView.isInitialized) mascotView.triggerSquash()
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
        if (::mascotView.isInitialized) mascotView.triggerBounce(celebrate = false)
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
        if (::mascotView.isInitialized) mascotView.triggerHappy()
        apply(state.onCommitCandidate(cand))
    }

    override fun onCommitNextWord(word: String) {
        if (::mascotView.isInitialized) mascotView.triggerHappy()
        apply(state.onCommitNextWord(word))
    }

    override fun onCommitEmoji(text: String) {
        if (::mascotView.isInitialized) mascotView.triggerHappy()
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
        if (::mascotView.isInitialized) mascotView.triggerHappy()
        apply(state.onSetPanelMode(InputStateMachine.PanelMode.ALPHA))
    }

    override fun onTogglePinClipboardItem(text: String) {
        clipboardHistory.togglePin(text)
        if (::mascotView.isInitialized) mascotView.triggerHappy()
        applyRender(InputStateMachine.RenderScope.BODY)
    }

    override fun onDeleteClipboardItem(text: String) {
        clipboardHistory.remove(text)
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    override fun isClipboardItemPinned(text: String): Boolean = clipboardHistory.isPinned(text)

    override fun onClearClipboardHistory() {
        clipboardHistory.clear(keepPinned = true)
        applyRender(InputStateMachine.RenderScope.ALL)
    }

    override fun getClipboardItems(): List<String> = clipboardHistory.items()

    override fun onPhrasesClick() {
        apply(state.onTogglePhrasesPanel())
    }

    override fun onPhraseItemClick(text: String) {
        listener.onCommitText(text)
        if (::mascotView.isInitialized) mascotView.triggerHappy()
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
