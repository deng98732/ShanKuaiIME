package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.random.Random

class InputStateMachineTest {
    private lateinit var store: InMemoryWordFreqStore
    private lateinit var engine: PinyinEngine
    private lateinit var sm: InputStateMachine

    private fun openAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Cannot locate asset $name")
    }

    @Before
    fun setUp() {
        store = InMemoryWordFreqStore()
        engine = PinyinEngine(store)
        openAsset("syllables.txt").inputStream().use { syl ->
            openAsset("pinyin_dict.tsv").inputStream().use { dict ->
                engine.loadFromStreams(syl, dict)
            }
        }
        sm = InputStateMachine(engine, store, initialEnglish = false)
    }

    @Test
    fun backspaceLastPinyinChar_onlyRendersTopBar_neverDestroysKeyboardBody() {
        sm.onLetterTyped("n")
        assertTrue(sm.hasComposing)

        val out = sm.onBackspaceStep()
        assertFalse(sm.hasComposing)
        assertEquals(InputStateMachine.RenderScope.TOP_BAR, out.render)
        assertTrue(out.effects.contains(InputStateMachine.Effect.CancelComposing))
    }

    @Test
    fun clearComposingButton_emitsCancelComposing_notFinishComposing() {
        sm.onLetterTyped("n")
        sm.onLetterTyped("i")
        val out = sm.onClearComposing()
        assertFalse(sm.hasComposing)
        assertTrue(out.effects.contains(InputStateMachine.Effect.CancelComposing))
        assertFalse(out.effects.contains(InputStateMachine.Effect.FinishComposing))
    }

    @Test
    fun chineseTypingAndCommit_recordsUserFreqAndOffersNextWords() {
        "nihao".forEach { sm.onLetterTyped(it.toString()) }
        val top = sm.currentCandidates.first()
        assertEquals("你好", top.text)

        val out = sm.onCommitCandidate(top)
        assertFalse(sm.hasComposing)
        assertTrue(out.effects.contains(InputStateMachine.Effect.CommitText("你好")))
        assertEquals(1, store.getUserBoost("你好"))
        assertTrue(sm.nextWordSuggestions.isNotEmpty())
    }

    @Test
    fun passwordField_disablesComposingAndUserFreqBoost() {
        val pwdSpec = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_TEXT or InputTypePolicy.TYPE_TEXT_VARIATION_PASSWORD,
            InputTypePolicy.IME_ACTION_DONE
        )
        sm.onStartInput(pwdSpec, defaultEnglish = false)
        assertTrue(sm.isPasswordField)
        assertTrue(sm.isEnglish)

        val out = sm.onLetterTyped("a")
        assertFalse(sm.hasComposing)
        assertTrue(out.effects.contains(InputStateMachine.Effect.CommitText("a")))
        assertEquals(0, store.userWordCount())
    }

    @Test
    fun symbolsToggleAndPaging_updatesStateCleanly() {
        val open = sm.onSetPanelMode(InputStateMachine.PanelMode.SYMBOLS)
        assertEquals(InputStateMachine.PanelMode.SYMBOLS, sm.panelMode)
        assertEquals(0, sm.symbolsPage)
        assertEquals(InputStateMachine.RenderScope.ALL, open.render)

        val p2 = sm.onNextSymbolsPage(2)
        assertEquals(1, sm.symbolsPage)
        assertEquals(InputStateMachine.RenderScope.BODY, p2.render)

        val toggleLang = sm.onToggleSymbolsLanguage()
        assertTrue(sm.isEnglish)
        assertEquals(0, sm.symbolsPage)
        assertEquals(InputStateMachine.RenderScope.BODY, toggleLang.render)
    }

    @Test
    fun shiftTap_supportsShiftAndCapsLockDoubleTap() {
        sm.onShiftTap(1000L)
        assertEquals(1, sm.shiftState)

        // Double tap within 360ms -> caps lock
        sm.onShiftTap(1200L)
        assertEquals(2, sm.shiftState)

        // Typing a letter in caps lock keeps caps lock active
        val out = sm.onLetterTyped("a")
        assertTrue(out.effects.contains(InputStateMachine.Effect.CommitText("A")))
        assertEquals(2, sm.shiftState)

        // Tap again turns off caps lock
        sm.onShiftTap(2000L)
        assertEquals(0, sm.shiftState)
    }

    @Test
    fun clipboardPanel_togglesOpenAndClosed() {
        val open = sm.onToggleClipboardPanel()
        assertEquals(InputStateMachine.PanelMode.CLIPBOARD, sm.panelMode)
        assertEquals(InputStateMachine.RenderScope.ALL, open.render)
        assertTrue(open.effects.contains(InputStateMachine.Effect.CancelTimers))

        val close = sm.onToggleClipboardPanel()
        assertEquals(InputStateMachine.PanelMode.ALPHA, sm.panelMode)
        assertEquals(InputStateMachine.RenderScope.ALL, close.render)
    }

    @Test
    fun customPhraseTriggerCode_appearsInCandidatesAndEditPanelToggles() {
        val customSm = InputStateMachine(
            engine = engine,
            freqStore = store,
            initialEnglish = false,
            quickPhrasesProvider = { "yx=hello@example.com" }
        )
        customSm.onLetterTyped("y")
        customSm.onLetterTyped("x")
        assertTrue(customSm.currentCandidates.any { it.text == "hello@example.com" })

        val open = customSm.onToggleEditPanel()
        assertEquals(InputStateMachine.PanelMode.EDIT, customSm.panelMode)
        assertEquals(InputStateMachine.RenderScope.ALL, open.render)

        val act = customSm.onEditAction(InputStateMachine.EditAction.SELECT_ALL)
        assertTrue(act.effects.contains(InputStateMachine.Effect.PerformEditAction(InputStateMachine.EditAction.SELECT_ALL)))
    }

    @Test
    fun composingCursor_movesInsidePinyinAndEditsTypoToProduceCorrectChinese() {
        // Type "naohao" (typo for "nihao")
        "naohao".forEach { sm.onLetterTyped(it.toString()) }
        assertEquals(6, sm.composingCursor)
        assertEquals("nao'hao", sm.displayPreedit)

        // Drag space left 3 steps -> cursor sits after "nao" (index 3)
        val moveOut = sm.onMoveComposingCursor(-3)
        assertEquals(3, sm.composingCursor)
        assertTrue(moveOut.effects.isEmpty()) // never commits raw English or deletes!
        assertEquals(InputStateMachine.RenderScope.TOP_BAR, moveOut.render)
        assertEquals("nao│'hao", sm.displayPreedit)

        // Backspace deletes 'o' then 'a', leaving "nhao" with cursor at 1
        sm.onBackspaceStep()
        assertEquals("nahao", sm.rawPinyinString)
        assertEquals(2, sm.composingCursor)
        sm.onBackspaceStep()
        assertEquals("nhao", sm.rawPinyinString)
        assertEquals(1, sm.composingCursor)

        // Type 'i' -> inserts at cursor 1 -> becomes "nihao", top candidate is "你好"!
        sm.onLetterTyped("i")
        assertEquals("nihao", sm.rawPinyinString)
        assertEquals(2, sm.composingCursor)
        assertEquals("你好", sm.currentCandidates.first().text)
    }

    @Test
    fun setComposing_neverLeaksApostrophesIntoEditor() {
        "yaobaomen".forEach { ch ->
            val out = sm.onLetterTyped(ch.toString())
            out.effects.filterIsInstance<InputStateMachine.Effect.SetComposing>().forEach { eff ->
                assertFalse("Editor composing text must not contain apostrophe: ${eff.text}", eff.text.contains("'"))
            }
        }
        assertTrue("Top bar preedit should still show readable separators", sm.preedit.contains("'"))

        val moveOut = sm.onMoveComposingCursor(-3)
        assertTrue("Moving composing cursor must emit zero editor effects", moveOut.effects.isEmpty())
    }

    @Test
    fun composingCursor_clampsToBoundsAndNeverDeletesConfirmedTextAtStart() {
        "ni".forEach { sm.onLetterTyped(it.toString()) }
        sm.onMoveComposingCursor(-10)
        assertEquals(0, sm.composingCursor)

        val out = sm.onBackspaceStep()
        assertEquals("ni", sm.rawPinyinString)
        assertFalse(out.effects.contains(InputStateMachine.Effect.DeleteBackward))
        assertTrue(out.effects.isEmpty())
    }

    @Test
    fun calculatorMode_evaluatesInlineViaSymbolsAndCommitsResult() {
        sm.onSymbolTyped("=")
        assertEquals("=", sm.rawPinyinString)
        sm.onSymbolTyped("1")
        sm.onSymbolTyped("2")
        sm.onSymbolTyped("*")
        sm.onSymbolTyped("5")
        assertEquals("60", sm.currentCandidates.first().text)

        val out = sm.onSpace()
        assertTrue(out.effects.contains(InputStateMachine.Effect.CommitText("60")))
        assertFalse(sm.hasComposing)
    }

    @Test
    fun backspaceSwipeLeft_clearsComposingOrDeletesWordWhenIdle() {
        "nihao".forEach { sm.onLetterTyped(it.toString()) }
        val clearOut = sm.onBackspaceSwipeLeft()
        assertFalse(sm.hasComposing)
        assertTrue(clearOut.effects.contains(InputStateMachine.Effect.CancelComposing))
        assertFalse(clearOut.effects.contains(InputStateMachine.Effect.DeleteWordBackward))

        val wordOut = sm.onBackspaceSwipeLeft()
        assertTrue(wordOut.effects.contains(InputStateMachine.Effect.DeleteWordBackward))
    }

    @Test
    fun phrasesPanelAndNumpad_toggleCleanly() {
        val phrasesOpen = sm.onTogglePhrasesPanel()
        assertEquals(InputStateMachine.PanelMode.PHRASES, sm.panelMode)
        assertEquals(InputStateMachine.RenderScope.ALL, phrasesOpen.render)

        val numSpec = InputTypePolicy.analyze(InputTypePolicy.TYPE_CLASS_NUMBER, 0)
        val numOut = sm.onStartInput(numSpec, defaultEnglish = false)
        assertEquals(InputStateMachine.PanelMode.NUMPAD, sm.panelMode)
        assertEquals(InputStateMachine.RenderScope.ALL, numOut.render)
    }

    @Test
    fun partialCommit_ignoresStaleEmptySelection_andBackspaceOnlyDeletesRemainingPinyin() {
        "nihao".forEach { sm.onLetterTyped(it.toString()) }
        val singleChar = sm.currentCandidates.first { it.text == "你" }
        val commitOut = sm.onCommitCandidate(singleChar)
        assertTrue(commitOut.effects.contains(InputStateMachine.Effect.CommitText("你")))
        assertTrue(commitOut.effects.any { it is InputStateMachine.Effect.SetComposing })
        assertEquals("hao", sm.rawPinyinString)

        // Simulate stale asynchronous onUpdateSelection(-1, -1) from commitText("你", 1)
        sm.onSelectionChanged(-1, -1)
        assertEquals("hao", sm.rawPinyinString)
        assertTrue(sm.hasComposing)

        // Deleting remaining pinyin "hao" must NEVER emit DeleteBackward on confirmed "你"
        val b1 = sm.onBackspaceStep()
        assertEquals("ha", sm.rawPinyinString)
        assertFalse(b1.effects.contains(InputStateMachine.Effect.DeleteBackward))

        val b2 = sm.onBackspaceStep()
        assertEquals("h", sm.rawPinyinString)
        assertFalse(b2.effects.contains(InputStateMachine.Effect.DeleteBackward))

        val b3 = sm.onBackspaceStep()
        assertFalse(sm.hasComposing)
        assertTrue(b3.effects.contains(InputStateMachine.Effect.CancelComposing))
        assertFalse(b3.effects.contains(InputStateMachine.Effect.DeleteBackward))
    }

    @Test
    fun selectionChangedOutsideComposing_clearsStalePinyinAndCancelsTimers() {
        sm.onLetterTyped("n")
        sm.onLetterTyped("i")
        assertTrue(sm.hasComposing)

        // Editor first confirms composing range (0, 2)
        sm.onSelectionChanged(0, 2)
        assertTrue(sm.hasComposing)

        // User then taps elsewhere in the editor -> (-1, -1) must now clear composing
        val out = sm.onSelectionChanged(-1, -1)
        assertFalse(sm.hasComposing)
        assertTrue(out.effects.contains(InputStateMachine.Effect.CancelTimers))
        assertEquals(InputStateMachine.RenderScope.ALL, out.render)
    }

    @Test
    fun stressTest_randomTypingDeletingAndSwitchingNeverCorruptsState() {
        val rng = Random(42)
        val letters = ('a'..'z').map { it.toString() }
        repeat(1500) { step ->
            when (rng.nextInt(10)) {
                in 0..4 -> sm.onLetterTyped(letters[rng.nextInt(letters.size)])
                5 -> sm.onBackspaceStep()
                6 -> sm.onSpace()
                7 -> sm.onEnter()
                8 -> sm.onClearComposing()
                9 -> {
                    val out = sm.onFinishInput()
                    assertTrue(out.effects.contains(InputStateMachine.Effect.CancelTimers))
                    assertFalse(sm.hasComposing)
                }
            }
            if (step % 150 == 0) {
                sm.onToggleLanguage()
            }
        }
    }

    @Test
    fun toggleExpandCandidates_loadsFullSingleSyllableSet() {
        "yi".forEach { sm.onLetterTyped(it.toString()) }
        val out = sm.onToggleExpandCandidates()
        assertTrue(sm.isCandidatesExpanded)
        assertEquals(InputStateMachine.RenderScope.ALL, out.render)
        assertTrue("Expanded 'yi' should expose > 48 candidates", sm.currentCandidates.size > 48)
        assertTrue("Expanded 'yi' should include 译", sm.currentCandidates.any { it.text == "译" })
    }

    @Test
    fun onForgetCandidate_removesWordBoostAndRefreshesTopBar() {
        "shi".forEach { sm.onLetterTyped(it.toString()) }
        val origTop = sm.currentCandidates.first().text
        val alt = sm.currentCandidates.first { it.text != origTop && it.consumedLen == 3 }.text
        repeat(30) { store.boostWord(alt) }

        // Re-type so candidates reflect boost
        sm.onClearComposing()
        "shi".forEach { sm.onLetterTyped(it.toString()) }
        assertEquals(alt, sm.currentCandidates.first().text)

        val out = sm.onForgetCandidate(alt)
        assertEquals(InputStateMachine.RenderScope.TOP_BAR, out.render)
        assertEquals(0, store.getUserBoost(alt))
        assertEquals(origTop, sm.currentCandidates.first().text)
    }

    @Test
    fun lastCommittedWord_clearsAfterCursorMoveOrEditSoToneStickerNeverDeletesWrongText() {
        "shoudao".forEach { sm.onLetterTyped(it.toString()) }
        val word = sm.currentCandidates.first { it.text == "收到" }
        sm.onCommitCandidate(word)
        assertEquals("收到", sm.lastCommittedWord)

        // First async selection ack from our own commit keeps lastCommittedWord alive
        sm.onSelectionChanged(-1, -1)
        assertEquals("收到", sm.lastCommittedWord)

        // Second selection change means user tapped elsewhere -> must clear immediately
        val moveOut = sm.onSelectionChanged(-1, -1)
        assertEquals("", sm.lastCommittedWord)
        assertEquals(InputStateMachine.RenderScope.TOP_BAR, moveOut.render)

        // Also cleared by idle backspace, space, symbol, and enter
        "shoudao".forEach { sm.onLetterTyped(it.toString()) }
        sm.onCommitCandidate(sm.currentCandidates.first { it.text == "收到" })
        sm.onBackspaceStep()
        assertEquals("", sm.lastCommittedWord)

        "shoudao".forEach { sm.onLetterTyped(it.toString()) }
        sm.onCommitCandidate(sm.currentCandidates.first { it.text == "收到" })
        sm.onSpace()
        assertEquals("", sm.lastCommittedWord)
    }
}
