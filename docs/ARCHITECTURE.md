# Architecture

```mermaid
flowchart TD
    IME["ShanKuaiInputMethodService"] --> CTRL["KeyboardController"]
    CTRL --> REND["KeyboardViewRenderer"]
    CTRL --> CORE["com.shankuai.ime.core"]
    UI["MainActivity"] --> UPD["com.shankuai.ime.updater"]
    UPD --> CORE
```

- `com.shankuai.ime.core`: pure Kotlin logic, JVM-testable with zero Android dependencies.
- `com.shankuai.ime.updater`: `MainActivity`-only GitHub update checker/downloader; never called from the IME service.
- `app/src/main/java/com/shankuai/ime/`: Android IME service, views, `Prefs`, and `MainActivity`.
- Behavioral invariants (no apostrophes in editor `SetComposing`, internal `composingCursor` on space drag, `TOP_BAR`-only rerender on last-char backspace, atomic partial commit) are enforced by `app/src/test/java/com/shankuai/ime/core/InputStateMachineTest.kt`.
- Release tag/versionCode uniqueness is enforced by `scripts/release.ps1`.
- Secret and APK exclusion is enforced by `.gitignore`.
