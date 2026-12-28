package com.shankuai.ime.core

/**
 * Pure Kotlin state machine for keyboard input logic.
 * Emits explicit [Effect] commands and [RenderScope] hints so the UI layer
 * stays dumb and only re-renders what actually changed.
 */
class InputStateMachine(
    private val engine: PinyinEngine,
    private val freqStore: WordFreqStore,
    initialEnglish: Boolean = false,
    private val quickPhrasesProvider: () -> String = { "" }
) {
    enum class PanelMode { ALPHA, NUMPAD, SYMBOLS, EMOJI, CLIPBOARD, PHRASES, EDIT, RPG, BOMB, DRAFT, MAGIC, RECEIPT, MAILBOX, EXCERPT, STUDY, HUG }
    enum class StudyTab { DICT, IDIOM, POEM }
    enum class EmojiTab { EMOJI, KAOMOJI }
    enum class RpgTab { BOX, BAR, MOOD }
    enum class EditAction { SELECT_ALL, COPY, CUT, PASTE, LINE_START, LINE_END }

    enum class RenderScope {
        NONE,
        TOP_BAR,
        BODY,
        ALL
    }

    sealed class Effect {
        data class CommitText(val text: String) : Effect()
        data class SetComposing(val text: String) : Effect()
        object CancelComposing : Effect()
        object FinishComposing : Effect()
        object DeleteBackward : Effect()
        object DeleteWordBackward : Effect()
        data class PerformEditAction(val action: EditAction) : Effect()
        object Enter : Effect()
        object HideKeyboard : Effect()
        object SwitchNextIme : Effect()
        object CancelTimers : Effect()
    }

    data class Output(
        val effects: List<Effect> = emptyList(),
        val render: RenderScope = RenderScope.NONE
    )

    var panelMode: PanelMode = PanelMode.ALPHA
        private set
    var emojiTab: EmojiTab = EmojiTab.EMOJI
        private set
    var rpgTab: RpgTab = RpgTab.BOX
        private set
    var rpgBarPercent: Int = 80
        private set
    var studyTab: StudyTab = StudyTab.DICT
        private set
    var symbolsPage: Int = 0
        private set
    var isEnglish: Boolean = initialEnglish
        private set
    var shiftState: Int = 0 // 0=lower, 1=shift, 2=caps lock
        private set
    var isCandidatesExpanded: Boolean = false
        private set
    var isPasswordField: Boolean = false
        private set
    var enterLabel: String = "换行"
        private set
    var preedit: String = ""
        private set
    var composingCursor: Int = 0
        private set
    var currentCandidates: List<Candidate> = emptyList()
        private set
    var nextWordSuggestions: List<String> = emptyList()
        private set

    private val rawPinyin = StringBuilder()
    private var lastShiftTapMs: Long = 0L
    // Guards against stale onUpdateSelection(-1, -1) fired asynchronously by commitText()
    // right before the editor processes the follow-up setComposingText() during partial commit.
    private var awaitingComposingAck: Boolean = false

    val rawPinyinString: String
        get() = rawPinyin.toString()

    val hasComposing: Boolean
        get() = rawPinyin.isNotEmpty()

    /**
     * Segmented preedit shown in the top bar.
     * When [composingCursor] is inside [rawPinyin] (moved by dragging Space),
     * inserts a crisp `│` marker so the user can see and edit the exact wrong letter.
     */
    val displayPreedit: String
        get() {
            if (preedit.isEmpty()) return ""
            val cur = composingCursor.coerceIn(0, rawPinyin.length)
            if (cur >= rawPinyin.length) return preedit
            var lettersSeen = 0
            val sb = StringBuilder(preedit.length + 1)
            var inserted = false
            for (ch in preedit) {
                if (!inserted && lettersSeen == cur) {
                    sb.append('│')
                    inserted = true
                }
                sb.append(ch)
                if (ch != '\'') {
                    lettersSeen++
                }
            }
            if (!inserted) sb.append('│')
            return sb.toString()
        }

    fun onStartInput(spec: InputTypePolicy.Spec, defaultEnglish: Boolean): Output {
        val effects = mutableListOf<Effect>(Effect.CancelTimers)
        if (rawPinyin.isNotEmpty()) {
            // Cancel composing instead of finishComposingText() so formatted preedit
            // like "yao'bao'men" is NEVER dumped as literal text into the editor.
            effects += Effect.CancelComposing
        }
        clearState()
        isPasswordField = spec.isPassword
        enterLabel = spec.enterLabel
        isEnglish = if (spec.preferEnglish) true else defaultEnglish
        panelMode = if (spec.preferSymbols) PanelMode.NUMPAD else PanelMode.ALPHA
        symbolsPage = 0
        shiftState = 0
        return Output(effects, RenderScope.ALL)
    }

    fun onFinishInput(): Output {
        val effects = mutableListOf<Effect>(Effect.CancelTimers)
        if (rawPinyin.isNotEmpty()) {
            effects += Effect.CancelComposing
        }
        clearState()
        return Output(effects, RenderScope.NONE)
    }

    /** Called when editor cursor moves outside composing range. */
    fun onSelectionChanged(newCandidatesStart: Int, newCandidatesEnd: Int): Output {
        if (rawPinyin.isEmpty()) {
            awaitingComposingAck = false
            return Output()
        }
        if (newCandidatesStart >= 0 && newCandidatesEnd >= 0) {
            // Editor acknowledged our active composing range.
            awaitingComposingAck = false
            return Output()
        }
        if (awaitingComposingAck) {
            // Ignore the transient (-1, -1) caused by our own commitText()/setComposingText()
            // during partial candidate commit so rawPinyin stays intact.
            awaitingComposingAck = false
            return Output()
        }
        clearState()
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onDictionaryReady(): Output {
        if (rawPinyin.isEmpty()) return Output()
        val raw = rawPinyin.toString()
        val qr = engine.query(raw, limit = 48)
        preedit = qr.preedit
        currentCandidates = qr.candidates
        val scope = if (isCandidatesExpanded) RenderScope.ALL else RenderScope.TOP_BAR
        return Output(listOf(Effect.SetComposing(editorComposingText(raw))), scope)
    }

    fun onLetterTyped(lower: String): Output {
        if (isEnglish || isPasswordField) {
            val out = if (shiftState > 0) lower.uppercase() else lower
            val effects = listOf<Effect>(Effect.CommitText(out))
            return if (shiftState == 1) {
                shiftState = 0
                Output(effects, RenderScope.BODY)
            } else {
                Output(effects, RenderScope.NONE)
            }
        }
        if (shiftState > 0 && rawPinyin.isEmpty()) {
            val effects = listOf<Effect>(Effect.CommitText(lower.uppercase()))
            return if (shiftState == 1) {
                shiftState = 0
                Output(effects, RenderScope.BODY)
            } else {
                Output(effects, RenderScope.NONE)
            }
        }
        nextWordSuggestions = emptyList()
        val insertPos = composingCursor.coerceIn(0, rawPinyin.length)
        rawPinyin.insert(insertPos, lower)
        composingCursor = insertPos + lower.length
        val raw = rawPinyin.toString()
        if (CommandEngine.isCommandPrefix(raw)) {
            preedit = raw
            currentCandidates = CommandEngine.evaluateCommand(raw)
        } else {
            val qr = engine.query(raw, limit = 48)
            preedit = qr.preedit
            val phraseHits = QuickPhrases.matchByCode(quickPhrasesProvider(), raw)
                .mapIndexed { idx, txt -> Candidate(txt, raw.length, 980.0 - idx) }
            val bonus = CommandEngine.bonusCandidatesForPinyin(raw) + phraseHits
            currentCandidates = RpgTextArt.injectMoodExtra(
                if (bonus.isEmpty()) {
                    qr.candidates
                } else {
                    (qr.candidates + bonus).sortedByDescending { it.score }.distinctBy { it.text }.take(48)
                }
            )
        }
        awaitingComposingAck = true
        val scope = if (isCandidatesExpanded) RenderScope.ALL else RenderScope.TOP_BAR
        return Output(listOf(Effect.SetComposing(editorComposingText(raw))), scope)
    }

    fun onLongPressHint(hint: String): Output {
        val effects = mutableListOf<Effect>()
        var render = RenderScope.NONE
        if (rawPinyin.isNotEmpty()) {
            effects += Effect.CommitText(rawPinyin.toString())
            clearState()
            render = RenderScope.TOP_BAR
        }
        effects += Effect.CommitText(hint)
        return Output(effects, render)
    }

    fun onBackspaceStep(): Output {
        if (rawPinyin.isNotEmpty()) {
            val cur = composingCursor.coerceIn(0, rawPinyin.length)
            if (cur == 0) {
                // Already at the start of composing pinyin — never delete confirmed text behind it!
                return Output()
            }
            rawPinyin.deleteCharAt(cur - 1)
            composingCursor = (cur - 1).coerceIn(0, rawPinyin.length)
            if (rawPinyin.isEmpty()) {
                val wasExpanded = isCandidatesExpanded
                isCandidatesExpanded = false
                preedit = ""
                currentCandidates = emptyList()
                // Important: only update TOP_BAR when not expanded so we NEVER destroy
                // the Backspace View mid-gesture while a finger is still holding it!
                return Output(
                    effects = listOf(Effect.CancelComposing),
                    render = if (wasExpanded) RenderScope.ALL else RenderScope.TOP_BAR
                )
            } else {
                val raw = rawPinyin.toString()
                if (CommandEngine.isCommandPrefix(raw)) {
                    preedit = raw
                    currentCandidates = CommandEngine.evaluateCommand(raw)
                } else {
                    val qr = engine.query(raw, limit = 48)
                    preedit = qr.preedit
                    val bonus = CommandEngine.bonusCandidatesForPinyin(raw)
                    currentCandidates = if (bonus.isEmpty()) {
                        qr.candidates
                    } else {
                        (qr.candidates + bonus).sortedByDescending { it.score }.distinctBy { it.text }.take(48)
                    }
                }
                awaitingComposingAck = true
                val scope = if (isCandidatesExpanded) RenderScope.ALL else RenderScope.TOP_BAR
                return Output(listOf(Effect.SetComposing(editorComposingText(raw))), scope)
            }
        } else {
            val hadNext = nextWordSuggestions.isNotEmpty()
            nextWordSuggestions = emptyList()
            return Output(
                effects = listOf(Effect.DeleteBackward),
                render = if (hadNext) RenderScope.TOP_BAR else RenderScope.NONE
            )
        }
    }

    fun onBackspaceSwipeLeft(): Output {
        if (rawPinyin.isNotEmpty()) {
            val wasExpanded = isCandidatesExpanded
            clearState()
            return Output(
                effects = listOf(Effect.CancelTimers, Effect.CancelComposing),
                render = if (wasExpanded) RenderScope.ALL else RenderScope.TOP_BAR
            )
        }
        val hadNext = nextWordSuggestions.isNotEmpty()
        nextWordSuggestions = emptyList()
        return Output(
            effects = listOf(Effect.CancelTimers, Effect.DeleteWordBackward),
            render = if (hadNext) RenderScope.TOP_BAR else RenderScope.NONE
        )
    }

    /**
     * Moves the internal cursor inside `rawPinyin` when composing is active (Scenario B),
     * letting the user fix a mistyped letter and immediately refresh Chinese candidates
     * without ever committing raw English letters or deleting the segment.
     */
    fun onMoveComposingCursor(steps: Int): Output {
        if (rawPinyin.isEmpty() || steps == 0) return Output()
        val next = (composingCursor + steps).coerceIn(0, rawPinyin.length)
        if (next == composingCursor) return Output()
        composingCursor = next
        return Output(effects = emptyList(), render = RenderScope.TOP_BAR)
    }

    fun onTogglePhrasesPanel(): Output {
        panelMode = if (panelMode == PanelMode.PHRASES) PanelMode.ALPHA else PanelMode.PHRASES
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleEditPanel(): Output {
        panelMode = if (panelMode == PanelMode.EDIT) PanelMode.ALPHA else PanelMode.EDIT
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleRpgPanel(): Output {
        panelMode = if (panelMode == PanelMode.RPG) PanelMode.ALPHA else PanelMode.RPG
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleBombPanel(): Output {
        panelMode = if (panelMode == PanelMode.BOMB) PanelMode.ALPHA else PanelMode.BOMB
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleDraftPanel(): Output {
        panelMode = if (panelMode == PanelMode.DRAFT) PanelMode.ALPHA else PanelMode.DRAFT
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleMagicPanel(): Output {
        panelMode = if (panelMode == PanelMode.MAGIC) PanelMode.ALPHA else PanelMode.MAGIC
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleReceiptPanel(): Output {
        panelMode = if (panelMode == PanelMode.RECEIPT) PanelMode.ALPHA else PanelMode.RECEIPT
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleMailboxPanel(): Output {
        panelMode = if (panelMode == PanelMode.MAILBOX) PanelMode.ALPHA else PanelMode.MAILBOX
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleExcerptPanel(): Output {
        panelMode = if (panelMode == PanelMode.EXCERPT) PanelMode.ALPHA else PanelMode.EXCERPT
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleStudyPanel(): Output {
        panelMode = if (panelMode == PanelMode.STUDY) PanelMode.ALPHA else PanelMode.STUDY
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleHugPanel(): Output {
        panelMode = if (panelMode == PanelMode.HUG) PanelMode.ALPHA else PanelMode.HUG
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onSetStudyTab(tab: StudyTab): Output {
        if (studyTab == tab) return Output()
        studyTab = tab
        return Output(render = RenderScope.BODY)
    }

    fun onSetRpgTab(tab: RpgTab): Output {
        if (rpgTab == tab) return Output()
        rpgTab = tab
        return Output(render = RenderScope.BODY)
    }

    fun onSetRpgBarPercent(percent: Int): Output {
        val clamped = percent.coerceIn(0, 100)
        if (rpgBarPercent == clamped) return Output()
        rpgBarPercent = clamped
        return Output(render = RenderScope.BODY)
    }

    fun onEditAction(action: EditAction): Output {
        return Output(listOf(Effect.PerformEditAction(action)), RenderScope.NONE)
    }

    fun onSpace(): Output {
        return if (rawPinyin.isNotEmpty()) {
            commitTopCandidate()
        } else {
            Output(listOf(Effect.CommitText(" ")), RenderScope.NONE)
        }
    }

    fun onSymbolTyped(symbol: String): Output {
        // Live calculator & slash command mode:
        // - Start composing on "=" or "/" when idle (unless password field)
        // - Keep appending digits/operators when already composing a command
        if (!isPasswordField) {
            if (rawPinyin.isEmpty() && (symbol == "=" || symbol == "/")) {
                nextWordSuggestions = emptyList()
                rawPinyin.append(symbol)
                val raw = rawPinyin.toString()
                preedit = raw
                currentCandidates = CommandEngine.evaluateCommand(raw)
                awaitingComposingAck = true
                return Output(listOf(Effect.SetComposing(raw)), RenderScope.TOP_BAR)
            }
            if (CommandEngine.isCommandPrefix(rawPinyin.toString())) {
                rawPinyin.append(symbol)
                val raw = rawPinyin.toString()
                preedit = raw
                currentCandidates = CommandEngine.evaluateCommand(raw)
                awaitingComposingAck = true
                return Output(listOf(Effect.SetComposing(raw)), RenderScope.TOP_BAR)
            }
        }
        val effects = mutableListOf<Effect>()
        var render = RenderScope.NONE
        if (rawPinyin.isNotEmpty()) {
            val top = commitTopCandidate()
            effects += top.effects
            render = top.render
        }
        effects += Effect.CommitText(symbol)
        return Output(effects, render)
    }

    fun onEnter(): Output {
        return if (rawPinyin.isNotEmpty()) {
            val raw = rawPinyin.toString()
            clearState()
            Output(listOf(Effect.CommitText(raw)), RenderScope.ALL)
        } else {
            Output(listOf(Effect.Enter), RenderScope.NONE)
        }
    }

    fun onCommitCandidate(cand: Candidate): Output {
        if (!isPasswordField) {
            freqStore.boostWord(cand.text)
        }
        // Consume matched prefix letters from rawPinyin (skipping apostrophes)
        var need = cand.consumedLen
        var idx = 0
        while (idx < rawPinyin.length && need > 0) {
            if (rawPinyin[idx] != '\'') need--
            idx++
        }
        while (idx < rawPinyin.length && rawPinyin[idx] == '\'') idx++
        rawPinyin.delete(0, idx)
        composingCursor = rawPinyin.length

        val effects = mutableListOf<Effect>(Effect.CommitText(cand.text))
        return if (rawPinyin.isEmpty()) {
            val wasExpanded = isCandidatesExpanded
            isCandidatesExpanded = false
            preedit = ""
            currentCandidates = emptyList()
            nextWordSuggestions = if (isPasswordField) emptyList() else engine.getNextWordSuggestions(cand.text)
            Output(effects, if (wasExpanded) RenderScope.ALL else RenderScope.TOP_BAR)
        } else {
            val raw = rawPinyin.toString()
            val qr = engine.query(raw, limit = 48)
            preedit = qr.preedit
            currentCandidates = qr.candidates
            awaitingComposingAck = true
            effects += Effect.SetComposing(editorComposingText(raw))
            Output(effects, if (isCandidatesExpanded) RenderScope.ALL else RenderScope.TOP_BAR)
        }
    }

    fun onCommitNextWord(word: String): Output {
        if (!isPasswordField) {
            freqStore.boostWord(word)
        }
        nextWordSuggestions = if (isPasswordField) emptyList() else engine.getNextWordSuggestions(word)
        return Output(listOf(Effect.CommitText(word)), RenderScope.TOP_BAR)
    }

    fun onClearComposing(): Output {
        if (rawPinyin.isEmpty()) return Output()
        val wasExpanded = isCandidatesExpanded
        clearState()
        return Output(
            effects = listOf(Effect.CancelComposing),
            render = if (wasExpanded) RenderScope.ALL else RenderScope.TOP_BAR
        )
    }

    fun onToggleExpandCandidates(): Output {
        if (rawPinyin.isEmpty()) return Output()
        isCandidatesExpanded = !isCandidatesExpanded
        val raw = rawPinyin.toString()
        if (!CommandEngine.isCommandPrefix(raw)) {
            val limit = if (isCandidatesExpanded) 160 else 48
            val qr = engine.query(raw, limit = limit)
            preedit = qr.preedit
            val bonus = CommandEngine.bonusCandidatesForPinyin(raw)
            currentCandidates = if (bonus.isEmpty()) {
                qr.candidates
            } else {
                (qr.candidates + bonus).sortedByDescending { it.score }.distinctBy { it.text }.take(limit)
            }
        }
        return Output(render = RenderScope.ALL)
    }

    /** Removes a candidate word from personal frequency history and refreshes current results. */
    fun onForgetCandidate(word: String): Output {
        if (word.isEmpty()) return Output()
        freqStore.removeWord(word)
        if (rawPinyin.isNotEmpty()) {
            val raw = rawPinyin.toString()
            if (!CommandEngine.isCommandPrefix(raw)) {
                val limit = if (isCandidatesExpanded) 160 else 48
                val qr = engine.query(raw, limit = limit)
                preedit = qr.preedit
                val bonus = CommandEngine.bonusCandidatesForPinyin(raw)
                currentCandidates = if (bonus.isEmpty()) {
                    qr.candidates
                } else {
                    (qr.candidates + bonus).sortedByDescending { it.score }.distinctBy { it.text }.take(limit)
                }
            }
        }
        return Output(render = if (isCandidatesExpanded) RenderScope.ALL else RenderScope.TOP_BAR)
    }

    fun onShiftTap(nowMs: Long): Output {
        shiftState = if (shiftState == 1 && nowMs - lastShiftTapMs < 360L) {
            2
        } else if (shiftState > 0) {
            0
        } else {
            1
        }
        lastShiftTapMs = nowMs
        return Output(render = RenderScope.BODY)
    }

    fun onToggleLanguage(): Output {
        val effects = mutableListOf<Effect>()
        if (rawPinyin.isNotEmpty()) {
            effects += Effect.CommitText(rawPinyin.toString())
            clearState()
        }
        isEnglish = !isEnglish
        shiftState = 0
        return Output(effects, RenderScope.ALL)
    }

    fun onToggleSymbolsLanguage(): Output {
        isEnglish = !isEnglish
        symbolsPage = 0
        return Output(render = RenderScope.BODY)
    }

    fun onNextSymbolsPage(totalPages: Int): Output {
        symbolsPage = if (totalPages <= 1) 0 else (symbolsPage + 1) % totalPages
        return Output(render = RenderScope.BODY)
    }

    fun onSetPanelMode(mode: PanelMode): Output {
        if (panelMode == mode && !isCandidatesExpanded) return Output()
        panelMode = mode
        isCandidatesExpanded = false
        symbolsPage = 0
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleEmojiPanel(): Output {
        panelMode = if (panelMode == PanelMode.EMOJI) PanelMode.ALPHA else PanelMode.EMOJI
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onToggleClipboardPanel(): Output {
        panelMode = if (panelMode == PanelMode.CLIPBOARD) PanelMode.ALPHA else PanelMode.CLIPBOARD
        isCandidatesExpanded = false
        return Output(listOf(Effect.CancelTimers), RenderScope.ALL)
    }

    fun onSetEmojiTab(tab: EmojiTab): Output {
        if (emojiTab == tab) return Output()
        emojiTab = tab
        return Output(render = RenderScope.BODY)
    }

    fun onCommitEmojiOrKaomoji(text: String): Output {
        return Output(listOf(Effect.CommitText(text)), RenderScope.NONE)
    }

    private fun commitTopCandidate(): Output {
        val top = currentCandidates.firstOrNull()
        return if (top != null) {
            onCommitCandidate(top)
        } else if (rawPinyin.isNotEmpty()) {
            val raw = rawPinyin.toString()
            clearState()
            Output(listOf(Effect.CommitText(raw)), RenderScope.ALL)
        } else {
            Output()
        }
    }

    /**
     * Text written into the target editor's composing span.
     * Keeps the top bar `preedit` readable with apostrophes ("yao'bao'men"),
     * while the editor always receives clean text ("yaobaomen") so even if an app
     * forcefully commits composing text it never contains stray apostrophes.
     */
    private fun editorComposingText(raw: String): String = raw.replace("'", "")

    private fun clearState() {
        rawPinyin.setLength(0)
        composingCursor = 0
        preedit = ""
        currentCandidates = emptyList()
        nextWordSuggestions = emptyList()
        isCandidatesExpanded = false
        awaitingComposingAck = false
    }
}
