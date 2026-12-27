package com.shankuai.ime.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure Kotlin single source of truth for all ShanKuaiIME theme palettes.
 * Zero Android dependencies so WCAG contrast and dark-mode glare invariants
 * are enforced directly by JVM unit tests ([ThemePaletteTest]).
 */
object ThemePalette {

    data class Spec(
        val name: String,
        val isDark: Boolean,
        val bgTray: Int,
        val barBg: Int,
        val barDivider: Int,
        val keyBg: Int,
        val keyBgPressed: Int,
        val keyLip: Int,
        val keyFuncBg: Int,
        val keyFuncPressed: Int,
        val keyFuncLip: Int,
        val keyText: Int,
        val keyHintText: Int,
        val accent: Int,
        val accentPressed: Int,
        val accentLip: Int,
        val accentText: Int,
        val accentSoftBg: Int,
        val candidateText: Int,
        val mutedText: Int,
        val popupBg: Int,
        val popupBorder: Int,
        val bubbleBg: Int,
        val bubbleText: Int,
        val bubbleBorder: Int
    )

    val PAPER = Spec(
        name = "paper",
        isDark = false,
        bgTray = 0xFFEFE7D8.toInt(),
        barBg = 0xFFF8F3EA.toInt(),
        barDivider = 0xFFDFD4C1.toInt(),
        keyBg = 0xFFFFFDF9.toInt(),
        keyBgPressed = 0xFFF3E1D3.toInt(),
        keyLip = 0xFFCFC0A8.toInt(),
        keyFuncBg = 0xFFE5DAC7.toInt(),
        keyFuncPressed = 0xFFD6C7AF.toInt(),
        keyFuncLip = 0xFFBCAE93.toInt(),
        keyText = 0xFF2C241E.toInt(),
        keyHintText = 0xFF726153.toInt(),
        accent = 0xFFB93B0A.toInt(),
        accentPressed = 0xFF942F08.toInt(),
        accentLip = 0xFF7A2708.toInt(),
        accentText = 0xFFFFFDF9.toInt(),
        accentSoftBg = 0xFFFBE6D8.toInt(),
        candidateText = 0xFF3B3028.toInt(),
        mutedText = 0xFF6B5C4F.toInt(),
        popupBg = 0xFFFFFDF9.toInt(),
        popupBorder = 0xFFB93B0A.toInt(),
        bubbleBg = 0xFFFFF8F0.toInt(),
        bubbleText = 0xFF8A2E0B.toInt(),
        bubbleBorder = 0xFFD97757.toInt()
    )

    val SAGE = Spec(
        name = "sage",
        isDark = false,
        bgTray = 0xFFE1EAE3.toInt(),
        barBg = 0xFFEEF4EF.toInt(),
        barDivider = 0xFFCBD8CE.toInt(),
        keyBg = 0xFFF8FBF9.toInt(),
        keyBgPressed = 0xFFD4E7DD.toInt(),
        keyLip = 0xFFB3C6BA.toInt(),
        keyFuncBg = 0xFFD4E0D8.toInt(),
        keyFuncPressed = 0xFFC1D2C7.toInt(),
        keyFuncLip = 0xFF9EB4A6.toInt(),
        keyText = 0xFF1D2B24.toInt(),
        keyHintText = 0xFF556B5F.toInt(),
        accent = 0xFF2B6757.toInt(),
        accentPressed = 0xFF215144.toInt(),
        accentLip = 0xFF193F35.toInt(),
        accentText = 0xFFFFFFFF.toInt(),
        accentSoftBg = 0xFFD7EAE2.toInt(),
        candidateText = 0xFF273930.toInt(),
        mutedText = 0xFF50665A.toInt(),
        popupBg = 0xFFF8FBF9.toInt(),
        popupBorder = 0xFF2B6757.toInt(),
        bubbleBg = 0xFFF4FAF6.toInt(),
        bubbleText = 0xFF1F4D40.toInt(),
        bubbleBorder = 0xFF2B6757.toInt()
    )

    val LIGHT = Spec(
        name = "light",
        isDark = false,
        bgTray = 0xFFECEFF5.toInt(),
        barBg = 0xFFF8FAFC.toInt(),
        barDivider = 0xFFDDE3EE.toInt(),
        keyBg = 0xFFFFFFFF.toInt(),
        keyBgPressed = 0xFFE0ECFE.toInt(),
        keyLip = 0xFFBFC9DB.toInt(),
        keyFuncBg = 0xFFDCE2EE.toInt(),
        keyFuncPressed = 0xFFC9D2E3.toInt(),
        keyFuncLip = 0xFFACB8CE.toInt(),
        keyText = 0xFF18181B.toInt(),
        keyHintText = 0xFF5E6B82.toInt(),
        accent = 0xFF1D4ED8.toInt(),
        accentPressed = 0xFF1E40AF.toInt(),
        accentLip = 0xFF1E3A8A.toInt(),
        accentText = 0xFFFFFFFF.toInt(),
        accentSoftBg = 0xFFE3EEFF.toInt(),
        candidateText = 0xFF27272A.toInt(),
        mutedText = 0xFF526074.toInt(),
        popupBg = 0xFFFFFFFF.toInt(),
        popupBorder = 0xFF1D4ED8.toInt(),
        bubbleBg = 0xFFFFFFFF.toInt(),
        bubbleText = 0xFF1E3A8A.toInt(),
        bubbleBorder = 0xFF3B82F6.toInt()
    )

    val DARK = Spec(
        name = "dark",
        isDark = true,
        bgTray = 0xFF12151D.toInt(),
        barBg = 0xFF1A1E29.toInt(),
        barDivider = 0xFF2A3142.toInt(),
        keyBg = 0xFF2D3445.toInt(),
        keyBgPressed = 0xFF38496B.toInt(),
        keyLip = 0xFF141822.toInt(),
        keyFuncBg = 0xFF222736.toInt(),
        keyFuncPressed = 0xFF31384D.toInt(),
        keyFuncLip = 0xFF0F121A.toInt(),
        keyText = 0xFFF4F6FA.toInt(),
        keyHintText = 0xFFA0ABC2.toInt(),
        accent = 0xFF60A5FA.toInt(),
        accentPressed = 0xFF3B82F6.toInt(),
        accentLip = 0xFF1D4ED8.toInt(),
        accentText = 0xFF0B1220.toInt(),
        accentSoftBg = 0xFF1E325C.toInt(),
        candidateText = 0xFFE8ECF4.toInt(),
        mutedText = 0xFF9CA9C0.toInt(),
        popupBg = 0xFF252B3B.toInt(),
        popupBorder = 0xFF60A5FA.toInt(),
        bubbleBg = 0xFF252B3B.toInt(),
        bubbleText = 0xFFFDE6C4.toInt(),
        bubbleBorder = 0xFFD97757.toInt()
    )

    val ALL: List<Spec> = listOf(PAPER, SAGE, LIGHT, DARK)

    fun relativeLuminance(argb: Int): Double {
        fun channel(byte: Int): Double {
            val c = (byte and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val r = channel(argb ushr 16)
        val g = channel(argb ushr 8)
        val b = channel(argb)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    /** Returns every contrast or bubble-glare failure found for [spec]. */
    fun audit(spec: Spec): List<String> {
        val failures = mutableListOf<String>()
        val textPairs = listOf(
            "keyText/keyBg" to (spec.keyText to spec.keyBg),
            "keyHintText/keyBg" to (spec.keyHintText to spec.keyBg),
            "mutedText/keyBg" to (spec.mutedText to spec.keyBg),
            "mutedText/barBg" to (spec.mutedText to spec.barBg),
            "accent/barBg" to (spec.accent to spec.barBg),
            "accentText/accent" to (spec.accentText to spec.accent),
            "candidateText/barBg" to (spec.candidateText to spec.barBg),
            "keyText/keyFuncBg" to (spec.keyText to spec.keyFuncBg),
            "accent/accentSoftBg" to (spec.accent to spec.accentSoftBg),
            "bubbleText/bubbleBg" to (spec.bubbleText to spec.bubbleBg)
        )
        for ((label, pair) in textPairs) {
            val ratio = contrastRatio(pair.first, pair.second)
            if (ratio < 4.5) {
                failures += "${spec.name}: $label contrast ${"%.2f".format(ratio)}:1 < 4.5:1"
            }
        }
        val glare = contrastRatio(spec.bubbleBg, spec.barBg)
        if (glare > 2.5) {
            failures += "${spec.name}: bubbleBg/barBg glare ${"%.2f".format(glare)}:1 > 2.5:1"
        }
        return failures
    }
}
