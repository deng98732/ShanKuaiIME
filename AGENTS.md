# Agent Rules — ShanKuaiIME

Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) before modifying `core/`, `updater/`, or `ShanKuaiInputMethodService.kt`.

## Rules & Enforcement

| Rule | Enforced by |
|---|---|
| Never release a `versionName` that already exists on GitHub Releases, and always keep `versionCode` strictly above both local and remote `version.json`. | `scripts/release.ps1` (queries `gh release view` and remote `version.json` before bumping or building) |
| Never send apostrophe-formatted `preedit` (`yao'bao'men`) to the target editor; `SetComposing` must always use `editorComposingText(raw)`. | `InputStateMachine.editorComposingText()` + `InputStateMachineTest.setComposing_neverLeaksApostrophesIntoEditor` |
| Spacebar drag while composing moves the internal `composingCursor` only — never commits raw pinyin, cancels composing, or moves the editor cursor. | `KeyboardController.onSpaceCursorMove()` + `InputStateMachine.onMoveComposingCursor()` (dead `onSpaceCursorMoveStarted()` removed) + `InputStateMachineTest` |
| Deleting the last composing pinyin char (when not expanded) must only re-render `TOP_BAR`, never recreate the Backspace view. | `InputStateMachine.onBackspaceStep()` + `InputStateMachineTest` |
| Partial candidate commit must wrap `CommitText` + `SetComposing` in `beginBatchEdit`/`endBatchEdit` and tolerate one stale `onUpdateSelection(-1, -1)`. | `KeyboardController.apply()` + `InputStateMachine.awaitingComposingAck` + `InputStateMachineTest` |
| Keep all secrets (`keystore/`, `*.jks`, `keystore.properties`, `local.properties`) and APKs out of Git. | `.gitignore` |
| Put pure logic in `com.shankuai.ime.core` with JUnit tests before wiring Android UI. | `docs/ARCHITECTURE.md` + `app/src/test/java/com/shankuai/ime/core/` |
| When a user bug report about interaction behavior has two plausible meanings (e.g. commit Chinese vs edit pinyin), restate and confirm the intended behavior before changing code. | Review judgment call (no automated check) |
