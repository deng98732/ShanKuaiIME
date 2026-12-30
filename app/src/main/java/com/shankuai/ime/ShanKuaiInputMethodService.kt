package com.shankuai.ime

import android.content.res.Configuration
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputMethodManager
import com.shankuai.ime.core.BackspaceSwipePolicy
import com.shankuai.ime.core.CursorMovePolicy
import com.shankuai.ime.core.InputStateMachine
import com.shankuai.ime.core.InputTypePolicy
import com.shankuai.ime.core.PinyinEngine

class ShanKuaiInputMethodService : InputMethodService(), KeyboardController.Listener {

    private lateinit var prefs: Prefs
    private lateinit var engine: PinyinEngine
    private lateinit var controller: KeyboardController

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        engine = PinyinEngine(prefs)
        controller = KeyboardController(this, prefs, engine, this)
        loadDictionaryAsync()
    }

    private fun loadDictionaryAsync() {
        val appAssets = applicationContext.assets
        engine.loadAsync(
            openSyllables = { appAssets.open("syllables.txt") },
            openDict = { appAssets.open("pinyin_dict.tsv") },
            onReady = {
                prefs.dictEntryCount = engine.entryCount
                controller.onDictionaryReady()
            }
        )
    }

    override fun onCreateInputView(): View {
        return controller.createView()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!engine.isReady) {
            loadDictionaryAsync()
        }
        controller.onStartInput(info)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        controller.onFinishInput()
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowShown() {
        super.onWindowShown()
        if (::controller.isInitialized) {
            controller.onWindowShown()
        }
    }

    override fun onWindowHidden() {
        controller.onWindowHidden()
        super.onWindowHidden()
    }

    override fun onDestroy() {
        if (::controller.isInitialized) {
            controller.onDestroy()
        }
        super.onDestroy()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd
        )
        if (::controller.isInitialized) {
            controller.onSelectionChanged(candidatesStart, candidatesEnd)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::controller.isInitialized) {
            controller.onConfigurationChanged()
        }
    }

    override fun onBeginBatchEdit() {
        currentInputConnection?.beginBatchEdit()
    }

    override fun onEndBatchEdit() {
        currentInputConnection?.endBatchEdit()
    }

    override fun onCommitText(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    override fun onSetComposing(text: String) {
        val ic = currentInputConnection ?: return
        if (text.isEmpty()) {
            ic.setComposingText("", 1)
            ic.finishComposingText()
        } else {
            ic.setComposingText(text, 1)
        }
    }

    override fun onCancelComposing() {
        val ic = currentInputConnection ?: return
        // Replace composing region with empty text instead of committing raw pinyin
        ic.setComposingText("", 1)
        ic.finishComposingText()
    }

    override fun onFinishComposing() {
        currentInputConnection?.finishComposingText()
    }

    override fun onBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            // Code-point safe deletion so emojis / surrogate pairs are deleted cleanly
            ic.deleteSurroundingTextInCodePoints(1, 0)
        }
    }

    override fun onDeleteWordBackward() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(24, 0)
        val count = BackspaceSwipePolicy.computeDeleteCodePoints(before)
        ic.deleteSurroundingTextInCodePoints(count, 0)
    }

    override fun onMoveCursor(steps: Int) {
        if (steps == 0) return
        val ic = currentInputConnection ?: return
        try {
            val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
            val text = extracted?.text
            if (extracted != null && text != null) {
                val cur = if (extracted.selectionEnd >= 0) extracted.selectionEnd else text.length
                val target = CursorMovePolicy.moveByCodePoints(text, cur, steps)
                // Composing is already cancelled by KeyboardController before onMoveCursor()
                // so never call finishComposingText() here (which would commit "yao'bao'men").
                ic.setSelection(target, target)
                return
            }
        } catch (_: Throwable) {
        }
        // Fallback for terminals / editors that don't expose ExtractedText
        val keyCode = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        val count = kotlin.math.abs(steps).coerceAtMost(20)
        repeat(count) {
            sendDownUpKeyEvents(keyCode)
        }
    }

    override fun onMoveCursorVertical(steps: Int) {
        val keyCode = if (steps < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
        val count = kotlin.math.abs(steps).coerceAtMost(8)
        repeat(count) {
            sendDownUpKeyEvents(keyCode)
        }
    }

    override fun onGetTextAroundCursor(beforeMax: Int, afterMax: Int): Pair<String, String> {
        val ic = currentInputConnection ?: return "" to ""
        return try {
            val before = ic.getTextBeforeCursor(beforeMax, 0)?.toString().orEmpty()
            val after = ic.getTextAfterCursor(afterMax, 0)?.toString().orEmpty()
            before to after
        } catch (_: Throwable) {
            "" to ""
        }
    }

    override fun onEditorEditAction(action: InputStateMachine.EditAction) {
        val ic = currentInputConnection ?: return
        when (action) {
            InputStateMachine.EditAction.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
            InputStateMachine.EditAction.COPY -> ic.performContextMenuAction(android.R.id.copy)
            InputStateMachine.EditAction.CUT -> ic.performContextMenuAction(android.R.id.cut)
            InputStateMachine.EditAction.PASTE -> ic.performContextMenuAction(android.R.id.paste)
            InputStateMachine.EditAction.LINE_START -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME)
            InputStateMachine.EditAction.LINE_END -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END)
        }
    }

    override fun onEnter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val spec = InputTypePolicy.analyze(
            inputType = info?.inputType ?: 0,
            imeOptions = info?.imeOptions ?: 0
        )
        if (spec.hasEnterAction) {
            ic.performEditorAction(spec.imeAction)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    override fun onHideKeyboard() {
        requestHideSelf(0)
    }

    override fun onBackgroundColorChanged(color: Int) {
        // Never paint the full-screen IME decorView opaque (it covers the host app!).
        // Keep decorView transparent so only rootLayout renders the keyboard tray color.
        try {
            window?.window?.decorView?.setBackgroundColor(Color.TRANSPARENT)
        } catch (_: Throwable) {
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onSwitchNextIme() {
        try {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        } catch (_: Throwable) {
        }
    }
}
