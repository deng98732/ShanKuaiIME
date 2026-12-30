package com.shankuai.ime.core

/**
 * Pure Kotlin layout & shortcut policy for Portrait Warm Paper <-> Landscape Geek Code Mode.
 * Supports both G1 (centered compact coding keyboard) and G2 (split ergonomic thumb keyboard
 * with a narrow center symbol column).
 */
object GeekModePolicy {

    enum class Mode(val prefValue: String, val label: String) {
        AUTO("auto", "自动"),
        OFF("off", "关闭"),
        COMPACT("compact", "紧凑"),
        SPLIT("split", "分体");

        companion object {
            fun fromPref(raw: String?): Mode =
                values().firstOrNull { it.prefValue == raw } ?: AUTO
        }
    }

    enum class ActiveLayout {
        PORTRAIT,
        COMPACT_GEEK,
        SPLIT_GEEK
    }

    enum class ShortcutKind { TEXT, CURSOR_LEFT, CURSOR_RIGHT, SWITCH_LAYOUT }

    data class Shortcut(
        val label: String,
        val payload: String = "",
        val kind: ShortcutKind = ShortcutKind.TEXT,
        val accentMint: Boolean = false
    )

    val GEEK_SHORTCUTS: List<Shortcut> = listOf(
        Shortcut("Tab", "\t"),
        Shortcut("←", kind = ShortcutKind.CURSOR_LEFT, accentMint = true),
        Shortcut("→", kind = ShortcutKind.CURSOR_RIGHT, accentMint = true),
        Shortcut("{", "{"),
        Shortcut("}", "}"),
        Shortcut("[", "["),
        Shortcut("]", "]"),
        Shortcut("(", "("),
        Shortcut(")", ")"),
        Shortcut("=>", "=>", accentMint = true),
        Shortcut(";", ";"),
        Shortcut("\"", "\""),
        Shortcut("'", "'"),
        Shortcut("_", "_"),
        Shortcut("//", "//"),
        Shortcut("1⇄2", kind = ShortcutKind.SWITCH_LAYOUT, accentMint = true)
    )

    val SPLIT_CENTER_SYMBOLS: List<Shortcut> = listOf(
        Shortcut("{}", "{}"),
        Shortcut("()", "()"),
        Shortcut("=>", "=>", accentMint = true),
        Shortcut(";", ";"),
        Shortcut("//", "//"),
        Shortcut("1⇄2", kind = ShortcutKind.SWITCH_LAYOUT, accentMint = true)
    )

    /** Resolves which keyboard layout should be rendered for the current device geometry. */
    fun resolveLayout(mode: Mode, isLandscape: Boolean, screenWidthDp: Int): ActiveLayout = when (mode) {
        Mode.OFF -> ActiveLayout.PORTRAIT
        Mode.COMPACT -> ActiveLayout.COMPACT_GEEK
        Mode.SPLIT -> ActiveLayout.SPLIT_GEEK
        Mode.AUTO -> when {
            isLandscape && screenWidthDp >= 720 -> ActiveLayout.SPLIT_GEEK
            isLandscape -> ActiveLayout.COMPACT_GEEK
            else -> ActiveLayout.PORTRAIT
        }
    }

    /** Cycles cleanly between compact G1 and split G2 geek layouts when tapping `1⇄2`. */
    fun nextToggleMode(current: ActiveLayout): Mode = when (current) {
        ActiveLayout.COMPACT_GEEK -> Mode.SPLIT
        ActiveLayout.SPLIT_GEEK -> Mode.COMPACT
        ActiveLayout.PORTRAIT -> Mode.COMPACT
    }
}
