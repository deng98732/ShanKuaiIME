# Architecture

ShanKuaiIME is an offline-first Android Pinyin IME built with pure Android Views (zero runtime third-party dependencies).

```mermaid
flowchart TD
    IME["ShanKuaiInputMethodService"] --> CTRL["KeyboardController"]
    CTRL --> REND["KeyboardViewRenderer"]
    REND --> CREATIVE["CreativePanelsRenderer"]
    CTRL --> VIEWS["MascotView / WeatherBackdropView / KeyPopupHelper"]
    CTRL --> PREFS["Prefs (SharedPreferences + WordFreqStore)"]
    CTRL --> CORE["com.shankuai.ime.core (pure Kotlin)"]
    UI["MainActivity"] --> GAME["SummitGameView / CampView"]
    UI --> UPD["com.shankuai.ime.updater"]
    UPD --> CORE
```

## Layers & Invariants

All structural guards live in `scripts/check_invariants.py`:

- **`core/`**: Pure Kotlin domain logic with zero `android.*` / `androidx.*` imports (JVM-tested).
- **`ShanKuaiInputMethodService`**: Thin `InputMethodService` / `InputConnection` adapter; keeps `decorView` transparent.
- **`KeyboardController`**: IME coordinator, lifecycle, gestures, clipboard privacy gate (`ClipboardPrivacyPolicy`), window insets, mascot physics, and creative-panel sessions. All text commits route through `commitOrDraft`.
- **`KeyboardViewRenderer` + `CreativePanelsRenderer`**: Stateless Android View builders reading colors exclusively from `KeyboardTheme` (`ThemePalette`) and using `statefulKeycapDrawable` for clickable keycaps.
- **`updater/`**: HTTPS-only GitHub release check + SHA-256 verification + read-only `ApkFileProvider`. Restricted strictly to `MainActivity`.
- **Typing runtime isolation**: Zero network calls and zero `AudioTrack` / thread-per-tap audio calls in IME chrome.
