#!/usr/bin/env python3
"""Repository invariant checker for ShanKuaiIME.

Runs identically on Windows PowerShell, Linux, and GitHub Actions CI with zero
third-party dependencies. Each failure names the offending file and the fix.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

FORBIDDEN_NET_PATTERNS = [
    r"\bimport\s+java\.net\.",
    r"\bHttpURLConnection\b",
    r"\bURL\s*\(",
    r"\bokhttp\b",
    r"\bcom\.shankuai\.ime\.updater\b",
]

FORBIDDEN_AUDIO_PATTERNS = [
    r"\bChipAudio\b",
    r"\bAudioTrack\b",
]

IME_CHROME_FILES = [
    "app/src/main/java/com/shankuai/ime/ShanKuaiInputMethodService.kt",
    "app/src/main/java/com/shankuai/ime/KeyboardController.kt",
    "app/src/main/java/com/shankuai/ime/KeyboardViewRenderer.kt",
    "app/src/main/java/com/shankuai/ime/CreativePanelsRenderer.kt",
    "app/src/main/java/com/shankuai/ime/WeatherBackdropView.kt",
]

TYPING_RUNTIME_FILES = IME_CHROME_FILES + [
    "app/src/main/java/com/shankuai/ime/MascotView.kt",
    "app/src/main/java/com/shankuai/ime/KeyPopupHelper.kt",
]

COLOR_GUARDED_FILES = [
    "app/src/main/java/com/shankuai/ime/KeyboardController.kt",
    "app/src/main/java/com/shankuai/ime/KeyboardViewRenderer.kt",
    "app/src/main/java/com/shankuai/ime/CreativePanelsRenderer.kt",
    "app/src/main/java/com/shankuai/ime/WeatherBackdropView.kt",
]


def read_text(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def check_network_isolation(root: Path, errors: list[str]) -> None:
    targets = [root / rel for rel in TYPING_RUNTIME_FILES]
    core_dir = root / "app/src/main/java/com/shankuai/ime/core"
    if core_dir.is_dir():
        for f in sorted(core_dir.glob("*.kt")):
            if f.name != "UpdateChecker.kt":
                targets.append(f)

    for path in targets:
        if not path.is_file():
            continue
        text = read_text(path)
        for pat in FORBIDDEN_NET_PATTERNS:
            if re.search(pat, text):
                rel = path.relative_to(root).as_posix()
                errors.append(
                    f"[network] {rel}: matches forbidden pattern `{pat}`. "
                    "Move network calls to com.shankuai.ime.updater (MainActivity only)."
                )


def check_audio_in_typing_path(root: Path, errors: list[str]) -> None:
    for rel in IME_CHROME_FILES:
        path = root / rel
        if not path.is_file():
            continue
        text = read_text(path)
        for pat in FORBIDDEN_AUDIO_PATTERNS:
            if re.search(pat, text):
                errors.append(
                    f"[audio] {rel}: matches `{pat}`. "
                    "ChipAudio/AudioTrack spawns a thread per call; use SoundPool pre-rendered samples for key taps."
                )


def check_no_hardcoded_chrome_colors(root: Path, errors: list[str]) -> None:
    for rel in COLOR_GUARDED_FILES:
        path = root / rel
        if not path.is_file():
            continue
        for idx, line in enumerate(read_text(path).splitlines(), start=1):
            if "Color.parseColor(" in line and "invariant-exempt" not in line:
                errors.append(
                    f"[theme] {rel}:{idx}: hardcoded Color.parseColor(...). "
                    "Add a token to com.shankuai.ime.core.ThemePalette and read it via KeyboardTheme."
                )


def check_keycap_pressed_states(root: Path, errors: list[str]) -> None:
    path = root / "app/src/main/java/com/shankuai/ime/KeyboardViewRenderer.kt"
    if not path.is_file():
        return
    # Functions allowed to call bare keycapDrawable() directly because they manage
    # MotionEvent press/sink states manually or define the drawable helpers.
    allowed_fns = {
        "makeLetterKey",
        "makeSpaceKey",
        "makeBackspaceKey",
        "keycapDrawable",
        "statefulKeycapDrawable",
    }
    current_fn = ""
    # Match class-level methods (4-space indent) so nested callbacks like
    # onViewDetachedFromWindow or local helpers do not shadow the owning method.
    fn_re = re.compile(r"^    (?:private\s+|internal\s+|override\s+)?fun\s+([A-Za-z0-9_]+)\s*\(")
    for idx, line in enumerate(read_text(path).splitlines(), start=1):
        m = fn_re.search(line)
        if m:
            current_fn = m.group(1)
        if "keycapDrawable(" in line and "statefulKeycapDrawable(" not in line:
            if current_fn not in allowed_fns:
                errors.append(
                    f"[keycap] app/src/main/java/com/shankuai/ime/KeyboardViewRenderer.kt:{idx} "
                    f"(in `{current_fn}`): bare keycapDrawable() lacks pressed-sink feedback. "
                    "Replace with statefulKeycapDrawable(normalFace, pressedFace, lipColor, radiusDp)."
                )


def check_privacy_and_insets(root: Path, errors: list[str]) -> None:
    ctrl = root / "app/src/main/java/com/shankuai/ime/KeyboardController.kt"
    if not ctrl.is_file():
        return
    text = read_text(ctrl)
    if "EXTRA_IS_SENSITIVE" not in text or "ClipboardPrivacyPolicy.shouldRecord" not in text:
        errors.append(
            "[privacy] KeyboardController.kt: missing EXTRA_IS_SENSITIVE / ClipboardPrivacyPolicy.shouldRecord check. "
            "Route clipboard capture through ClipboardPrivacyPolicy.shouldRecord before recording."
        )
    if "setOnApplyWindowInsetsListener" not in text:
        errors.append(
            "[insets] KeyboardController.kt: missing setOnApplyWindowInsetsListener on rootLayout. "
            "Apply navigationBars() | displayCutout() safe padding with an 8dp bottom floor."
        )


def check_core_purity(root: Path, errors: list[str]) -> None:
    core_dir = root / "app/src/main/java/com/shankuai/ime/core"
    if core_dir.is_dir():
        for path in sorted(core_dir.glob("*.kt")):
            text = read_text(path)
            if re.search(r"^\s*import\s+(?:android|androidx)\.", text, re.MULTILINE):
                rel = path.relative_to(root).as_posix()
                errors.append(
                    f"[core-purity] {rel}: Android import inside pure core package. "
                    "Keep Android framework types outside com.shankuai.ime.core so JVM tests stay runnable."
                )

    ime_dir = root / "app/src/main/java/com/shankuai/ime"
    if ime_dir.is_dir():
        for path in sorted(ime_dir.glob("*.kt")):
            if path.name == "MainActivity.kt":
                continue
            if re.search(r"\bcom\.shankuai\.ime\.updater\b", read_text(path)):
                rel = path.relative_to(root).as_posix()
                errors.append(
                    f"[updater-boundary] {rel}: imports com.shankuai.ime.updater outside MainActivity. "
                    "Only MainActivity may use updater APIs."
                )


def check_ime_window_safety(root: Path, errors: list[str]) -> None:
    svc = root / "app/src/main/java/com/shankuai/ime/ShanKuaiInputMethodService.kt"
    if svc.is_file():
        for idx, line in enumerate(read_text(svc).splitlines(), start=1):
            if "decorView" in line and "setBackgroundColor(" in line and "TRANSPARENT" not in line:
                errors.append(
                    f"[ime-window] ShanKuaiInputMethodService.kt:{idx}: painting IME decorView opaque covers the host app! "
                    "Keep decorView transparent (Color.TRANSPARENT) and color rootLayout instead."
                )

    ctrl = root / "app/src/main/java/com/shankuai/ime/KeyboardController.kt"
    if ctrl.is_file():
        text = read_text(ctrl)
        if re.search(r"weatherView\s*=\s*WeatherBackdropView[\s\S]{0,400}MATCH_PARENT,\s*ViewGroup\.LayoutParams\.MATCH_PARENT", text):
            errors.append(
                "[ime-window] KeyboardController.kt: weatherView must not use MATCH_PARENT height inside WRAP_CONTENT bodyHost. "
                "Mirror bodyContainer height via OnLayoutChangeListener instead."
            )
        # Disallow direct listener.onCommitText() bypassing commitOrDraft() (draft-mode leak)
        allowed_commit_fns = {"commitOrDraft", "onDraftLaunch"}
        fn_re = re.compile(r"^    (?:private\s+|internal\s+|override\s+)?fun\s+([A-Za-z0-9_]+)\s*\(")
        current_fn = ""
        for idx, line in enumerate(text.splitlines(), start=1):
            m = fn_re.search(line)
            if m:
                current_fn = m.group(1)
            if "listener.onCommitText(" in line and "invariant-exempt" not in line and current_fn not in allowed_commit_fns:
                errors.append(
                    f"[draft-boundary] KeyboardController.kt:{idx} (in `{current_fn}`): direct listener.onCommitText() bypasses Draft Mode. "
                    "Call commitOrDraft(text) instead."
                )
        # Disallow synchronous layoutParams mutation inside addOnLayoutChangeListener
        layout_block = re.search(r"addOnLayoutChangeListener\s*\{([\s\S]{0,450}?)\n        \}", text)
        if layout_block and "layoutParams =" in layout_block.group(1) and ".post" not in layout_block.group(1):
            errors.append(
                "[layout] KeyboardController.kt: mutating layoutParams synchronously inside addOnLayoutChangeListener. "
                "Wrap the update inside view.post { ... }."
            )


def check_version_sync(root: Path, errors: list[str]) -> None:
    gradle_path = root / "app/build.gradle.kts"
    version_path = root / "version.json"
    if not gradle_path.is_file() or not version_path.is_file():
        return
    gradle_text = read_text(gradle_path)
    code_m = re.search(r"versionCode\s*=\s*(\d+)", gradle_text)
    name_m = re.search(r'versionName\s*=\s*"([^"]+)"', gradle_text)
    if not code_m or not name_m:
        errors.append("[version] app/build.gradle.kts: could not parse versionCode/versionName.")
        return
    g_code = int(code_m.group(1))
    g_name = name_m.group(1)

    vdata = json.loads(read_text(version_path))
    v_code = int(vdata.get("versionCode", -1))
    v_name = str(vdata.get("versionName", ""))
    if (g_code, g_name) != (v_code, v_name):
        errors.append(
            f"[version] mismatch between app/build.gradle.kts (v{g_name}, code {g_code}) "
            f"and version.json (v{v_name}, code {v_code}). "
            "Run scripts/release.ps1 to keep both files synchronized."
        )


def check_ambient_and_appearance_sync(root: Path, errors: list[str]) -> None:
    palette = root / "app/src/main/java/com/shankuai/ime/core/ThemePalette.kt"
    if palette.is_file():
        ptext = read_text(palette)
        all_block = re.search(r"val ALL: List<Spec> = listOf\(([\s\S]*?)\)", ptext)
        if all_block:
            for required in ("AMBIENT_MORNING", "AMBIENT_NOON", "AMBIENT_DUSK", "AMBIENT_NIGHT"):
                if required not in all_block.group(1):
                    errors.append(
                        f"[ambient-palette] ThemePalette.kt: `{required}` missing from ThemePalette.ALL. "
                        "Include every palette in ALL so ThemePaletteTest audits WCAG contrast and glare."
                    )

    ctrl = root / "app/src/main/java/com/shankuai/ime/KeyboardController.kt"
    if ctrl.is_file():
        ctext = read_text(ctrl)
        key_block = re.search(r"private data class AppearanceKey\(([\s\S]*?)\)", ctext)
        if key_block:
            ktext = key_block.group(1)
            for field in ("ambientSlot", "sunnySeniorMode", "oneHandMode", "showExtraTools", "weatherIntensity", "geekLayout"):
                if field not in ktext:
                    errors.append(
                        f"[appearance-sync] KeyboardController.kt: AppearanceKey missing `{field}`. "
                        "Track every RenderConfig appearance field in AppearanceKey so settings refresh on reopen."
                    )
        if "calmSound" in ctext and "calmSound.release()" not in ctext:
            errors.append(
                "[soundpool-lifecycle] KeyboardController.kt: CalmKeySound must call calmSound.release() in onDestroy()."
            )
        if "sendGlowAnim" in ctext and "sendGlowAnim?.cancel()" not in ctext:
            errors.append(
                "[warm-glow-lifecycle] KeyboardController.kt: sendGlowAnim must be cancelled in cancelAllTransient()."
            )
        if "renderer.dismissPopups()" not in ctext:
            errors.append(
                "[popup-lifecycle] KeyboardController.kt: must call renderer.dismissPopups() in cancelAllTransient() "
                "so candidate quick-menu PopupWindows never leak past IME hide/destroy."
            )
        if "onPeekGhost" in ctext and "rootLayout.alpha = 1f" not in ctext:
            errors.append(
                "[peek-alpha-restore] KeyboardController.kt: must restore rootLayout.alpha = 1f inside cancelAllTransient() "
                "so ghost-peek mode never leaves the keyboard stuck translucent."
            )

    rend = root / "app/src/main/java/com/shankuai/ime/KeyboardViewRenderer.kt"
    if rend.is_file():
        rtext = read_text(rend)
        if "PopupWindow(" in rtext and "fun dismissPopups()" not in rtext:
            errors.append(
                "[popup-lifecycle] KeyboardViewRenderer.kt: PopupWindow usage requires a dismissPopups() method."
            )
        if "buildOneHandNapPanel" in rtext and re.search(
            r"napParams\s*=\s*LinearLayout\.LayoutParams\([^)]*MATCH_PARENT", rtext
        ):
            errors.append(
                "[one-hand-layout] KeyboardViewRenderer.kt: napParams must use explicit height instead of MATCH_PARENT "
                "inside a WRAP_CONTENT horizontal dock row."
            )
        if "buildGeekSplitKeyboard" in rtext and re.search(
            r"centerParams\s*=\s*LinearLayout\.LayoutParams\([^)]*MATCH_PARENT", rtext
        ):
            errors.append(
                "[geek-split-layout] KeyboardViewRenderer.kt: centerParams must use explicit height instead of MATCH_PARENT "
                "inside a WRAP_CONTENT split horizontal row."
            )

    sound = root / "app/src/main/java/com/shankuai/ime/CalmKeySound.kt"
    if sound.is_file():
        stext = read_text(sound)
        if "setOnLoadCompleteListener" not in stext or "ConcurrentHashMap" not in stext:
            errors.append(
                "[soundpool-threadsafe] CalmKeySound.kt: must use ConcurrentHashMap and setOnLoadCompleteListener "
                "so async SoundPool loads never race with main-thread taps."
            )

    weather = root / "app/src/main/java/com/shankuai/ime/WeatherBackdropView.kt"
    if weather.is_file():
        wtext = read_text(weather)
        if "fun dp(" not in wtext or "stopLoop()" not in wtext:
            errors.append(
                "[weather-dp-scale] WeatherBackdropView.kt: particle sizes must scale with dp() and call stopLoop() on detach."
            )
        if "fun setLowPowerMode(" not in wtext:
            errors.append(
                "[weather-low-power] WeatherBackdropView.kt: must expose setLowPowerMode() so secondary panels throttle frame rate."
            )
        if "drawWindowsill" in wtext:
            errors.append(
                "[no-windowsill-bar] WeatherBackdropView.kt: must not draw a horizontal wooden windowsill bar under the bottom key row."
            )

    engine = root / "app/src/main/java/com/shankuai/ime/core/PinyinEngine.kt"
    if engine.is_file():
        etext = read_text(engine)
        if "fuzzyEnabled: Boolean = false" not in etext:
            errors.append(
                "[fuzzy-safety] PinyinEngine.kt: query() must keep fuzzyEnabled defaulting to false so exact core tests stay deterministic."
            )

    fuzzy = root / "app/src/main/java/com/shankuai/ime/core/FuzzyPinyinPolicy.kt"
    if fuzzy.is_file():
        ftext = read_text(fuzzy)
        if '"ngg"' in ftext or '"nng"' in ftext:
            errors.append(
                "[fuzzy-safety] FuzzyPinyinPolicy.kt: must not reject `ngg`/`nng` across valid Chinese syllable boundaries (e.g. zhongguo)."
            )


def check_readme_test_counts(root: Path, errors: list[str]) -> None:
    readme = root / "README.md"
    test_dir = root / "app/src/test/java/com/shankuai/ime/core"
    if not readme.is_file() or not test_dir.is_dir():
        return
    text = read_text(readme)
    kt_files = sorted(test_dir.glob("*Test.kt"))
    if not kt_files:
        return
    actual_suites = len(kt_files)
    actual_tests = sum(len(re.findall(r"@Test\b", read_text(f))) for f in kt_files)

    badge_m = re.search(r"unit%20tests-(\d+)%20passed", text)
    if badge_m and int(badge_m.group(1)) != actual_tests:
        errors.append(
            f"[docs] README.md badge says {badge_m.group(1)} passed tests, "
            f"but actual count is {actual_tests}. Update README.md badge to `{actual_tests}%20passed`."
        )

    tree_m = re.search(r"(\d+)\s*个独立单元测试类（(\d+)\s*用例）", text)
    if tree_m:
        s_doc, t_doc = int(tree_m.group(1)), int(tree_m.group(2))
        if s_doc != actual_suites or t_doc != actual_tests:
            errors.append(
                f"[docs] README.md directory comment says {s_doc} suites / {t_doc} tests, "
                f"but actual count is {actual_suites} suites / {actual_tests} tests. "
                "Update README.md to match the real test suite."
            )


def main() -> int:
    parser = argparse.ArgumentParser(description="Check ShanKuaiIME repository invariants.")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    args = parser.parse_args()
    root = args.root.resolve()

    errors: list[str] = []
    check_network_isolation(root, errors)
    check_audio_in_typing_path(root, errors)
    check_no_hardcoded_chrome_colors(root, errors)
    check_keycap_pressed_states(root, errors)
    check_privacy_and_insets(root, errors)
    check_core_purity(root, errors)
    check_ime_window_safety(root, errors)
    check_ambient_and_appearance_sync(root, errors)
    check_version_sync(root, errors)
    check_readme_test_counts(root, errors)

    if errors:
        print(f"INVARIANT CHECK FAILED ({len(errors)} issue(s)):", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    print("ALL INVARIANT CHECKS PASSED.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
