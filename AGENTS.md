# ShanKuaiIME

- When an interaction bug report has two plausible meanings (e.g., commit Chinese vs edit composing pinyin), restate and confirm the intended behavior before editing code.
- Put pure logic in `com.shankuai.ime.core` with JUnit tests in `app/src/test/java/com/shankuai/ime/core/` before wiring Android UI.
- Release ordering: run `scripts/release.ps1`, upload the APK to GitHub Releases first, then update `version.json` on `main` (so clients never see a version before its APK URL is live).
- Keep `com.shankuai.ime.updater` isolated to `MainActivity`; `ShanKuaiInputMethodService` must never make network calls.
