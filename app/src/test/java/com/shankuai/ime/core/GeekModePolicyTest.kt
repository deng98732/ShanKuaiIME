package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeekModePolicyTest {

    @Test
    fun autoModeResolvesPortraitCompactAndSplitByOrientationAndWidth() {
        assertEquals(
            GeekModePolicy.ActiveLayout.PORTRAIT,
            GeekModePolicy.resolveLayout(GeekModePolicy.Mode.AUTO, isLandscape = false, screenWidthDp = 412)
        )
        assertEquals(
            GeekModePolicy.ActiveLayout.COMPACT_GEEK,
            GeekModePolicy.resolveLayout(GeekModePolicy.Mode.AUTO, isLandscape = true, screenWidthDp = 640)
        )
        assertEquals(
            GeekModePolicy.ActiveLayout.SPLIT_GEEK,
            GeekModePolicy.resolveLayout(GeekModePolicy.Mode.AUTO, isLandscape = true, screenWidthDp = 840)
        )
    }

    @Test
    fun explicitModesAndToggleCycleWorkPredictably() {
        assertEquals(
            GeekModePolicy.ActiveLayout.PORTRAIT,
            GeekModePolicy.resolveLayout(GeekModePolicy.Mode.OFF, isLandscape = true, screenWidthDp = 900)
        )
        assertEquals(
            GeekModePolicy.ActiveLayout.SPLIT_GEEK,
            GeekModePolicy.resolveLayout(GeekModePolicy.Mode.SPLIT, isLandscape = false, screenWidthDp = 412)
        )
        assertEquals(
            GeekModePolicy.Mode.SPLIT,
            GeekModePolicy.nextToggleMode(GeekModePolicy.ActiveLayout.COMPACT_GEEK)
        )
        assertEquals(
            GeekModePolicy.Mode.COMPACT,
            GeekModePolicy.nextToggleMode(GeekModePolicy.ActiveLayout.SPLIT_GEEK)
        )
        assertTrue(GeekModePolicy.GEEK_SHORTCUTS.any { it.label == "=>" })
        assertTrue(GeekModePolicy.GEEK_SHORTCUTS.any { it.kind == GeekModePolicy.ShortcutKind.CURSOR_UP })
        assertTrue(GeekModePolicy.GEEK_SHORTCUTS.any { it.kind == GeekModePolicy.ShortcutKind.CURSOR_DOWN })
        assertTrue(GeekModePolicy.GEEK_SHORTCUTS.any { it.label == "{}" && it.kind == GeekModePolicy.ShortcutKind.PAIR })
        assertTrue(GeekModePolicy.SPLIT_CENTER_SYMBOLS.any { it.label == "{}" && it.kind == GeekModePolicy.ShortcutKind.PAIR })
    }
}
