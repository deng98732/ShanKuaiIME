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

    val AMBIENT_MORNING = Spec(
        name = "ambient_morning",
        isDark = false,
        bgTray = 0xFFF2E5D5.toInt(),
        barBg = 0xFFFBF2E6.toInt(),
        barDivider = 0xFFE3D3BF.toInt(),
        keyBg = 0xFFFFFDF9.toInt(),
        keyBgPressed = 0xFFF6E0CE.toInt(),
        keyLip = 0xFFD4C1AA.toInt(),
        keyFuncBg = 0xFFE8D8C5.toInt(),
        keyFuncPressed = 0xFFD9C6B0.toInt(),
        keyFuncLip = 0xFFC0AB93.toInt(),
        keyText = 0xFF2D221B.toInt(),
        keyHintText = 0xFF705D4E.toInt(),
        accent = 0xFFB8430D.toInt(),
        accentPressed = 0xFF943409.toInt(),
        accentLip = 0xFF7A2B07.toInt(),
        accentText = 0xFFFFFDF9.toInt(),
        accentSoftBg = 0xFFFDE7D5.toInt(),
        candidateText = 0xFF3A2D24.toInt(),
        mutedText = 0xFF6A584A.toInt(),
        popupBg = 0xFFFFFDF9.toInt(),
        popupBorder = 0xFFB8430D.toInt(),
        bubbleBg = 0xFFFFF8EF.toInt(),
        bubbleText = 0xFF8A2E0B.toInt(),
        bubbleBorder = 0xFFD97757.toInt()
    )

    val AMBIENT_NOON = Spec(
        name = "ambient_noon",
        isDark = false,
        bgTray = 0xFFEDEAE3.toInt(),
        barBg = 0xFFFAF8F4.toInt(),
        barDivider = 0xFFDCD6CC.toInt(),
        keyBg = 0xFFFFFFFF.toInt(),
        keyBgPressed = 0xFFF0E4D8.toInt(),
        keyLip = 0xFFC9C1B4.toInt(),
        keyFuncBg = 0xFFE2DDD3.toInt(),
        keyFuncPressed = 0xFFD2CBC0.toInt(),
        keyFuncLip = 0xFFB7AFA2.toInt(),
        keyText = 0xFF26221F.toInt(),
        keyHintText = 0xFF686058.toInt(),
        accent = 0xFFB93B0A.toInt(),
        accentPressed = 0xFF942F08.toInt(),
        accentLip = 0xFF7A2708.toInt(),
        accentText = 0xFFFFFDF9.toInt(),
        accentSoftBg = 0xFFFBE9DB.toInt(),
        candidateText = 0xFF352F2B.toInt(),
        mutedText = 0xFF615951.toInt(),
        popupBg = 0xFFFFFFFF.toInt(),
        popupBorder = 0xFFB93B0A.toInt(),
        bubbleBg = 0xFFFFFBF6.toInt(),
        bubbleText = 0xFF8A2E0B.toInt(),
        bubbleBorder = 0xFFD97757.toInt()
    )

    val AMBIENT_DUSK = Spec(
        name = "ambient_dusk",
        isDark = false,
        bgTray = 0xFFF0DACE.toInt(),
        barBg = 0xFFFCEEE5.toInt(),
        barDivider = 0xFFE2C9BA.toInt(),
        keyBg = 0xFFFFFBF7.toInt(),
        keyBgPressed = 0xFFF6D9C7.toInt(),
        keyLip = 0xFFD1B3A1.toInt(),
        keyFuncBg = 0xFFE5CEBF.toInt(),
        keyFuncPressed = 0xFFD6BCA9.toInt(),
        keyFuncLip = 0xFFBC9E8B.toInt(),
        keyText = 0xFF2E2019.toInt(),
        keyHintText = 0xFF6E5749.toInt(),
        accent = 0xFFA9370B.toInt(),
        accentPressed = 0xFF872A08.toInt(),
        accentLip = 0xFF6E2206.toInt(),
        accentText = 0xFFFFFBF7.toInt(),
        accentSoftBg = 0xFFFBE0CE.toInt(),
        candidateText = 0xFF3A2920.toInt(),
        mutedText = 0xFF665144.toInt(),
        popupBg = 0xFFFFFBF7.toInt(),
        popupBorder = 0xFFA9370B.toInt(),
        bubbleBg = 0xFFFFF5EC.toInt(),
        bubbleText = 0xFF7D2707.toInt(),
        bubbleBorder = 0xFFD97757.toInt()
    )

    val AMBIENT_NIGHT = Spec(
        name = "ambient_night",
        isDark = true,
        bgTray = 0xFF1A1614.toInt(),
        barBg = 0xFF241E1B.toInt(),
        barDivider = 0xFF362E29.toInt(),
        keyBg = 0xFF332B27.toInt(),
        keyBgPressed = 0xFF473931.toInt(),
        keyLip = 0xFF161210.toInt(),
        keyFuncBg = 0xFF29221E.toInt(),
        keyFuncPressed = 0xFF39302B.toInt(),
        keyFuncLip = 0xFF120F0D.toInt(),
        keyText = 0xFFF5EDE6.toInt(),
        keyHintText = 0xFFB8A99D.toInt(),
        accent = 0xFFF2A679.toInt(),
        accentPressed = 0xFFE58C59.toInt(),
        accentLip = 0xFFB85E33.toInt(),
        accentText = 0xFF1F1611.toInt(),
        accentSoftBg = 0xFF3E2A20.toInt(),
        candidateText = 0xFFECE2D9.toInt(),
        mutedText = 0xFFB5A69A.toInt(),
        popupBg = 0xFF2E2622.toInt(),
        popupBorder = 0xFFF2A679.toInt(),
        bubbleBg = 0xFF2E2622.toInt(),
        bubbleText = 0xFFFDE6C4.toInt(),
        bubbleBorder = 0xFFD97757.toInt()
    )

    enum class AmbientSlot { MORNING, NOON, DUSK, NIGHT }

    fun ambientSlotForHour(hour: Int): AmbientSlot {
        val h = ((hour % 24) + 24) % 24
        return when (h) {
            in 6..10 -> AmbientSlot.MORNING
            in 11..16 -> AmbientSlot.NOON
            in 17..20 -> AmbientSlot.DUSK
            else -> AmbientSlot.NIGHT
        }
    }

    fun ambientForHour(hour: Int): Spec = when (ambientSlotForHour(hour)) {
        AmbientSlot.MORNING -> AMBIENT_MORNING
        AmbientSlot.NOON -> AMBIENT_NOON
        AmbientSlot.DUSK -> AMBIENT_DUSK
        AmbientSlot.NIGHT -> AMBIENT_NIGHT
    }

    val ALL: List<Spec> = listOf(
        PAPER, SAGE, LIGHT, DARK,
        AMBIENT_MORNING, AMBIENT_NOON, AMBIENT_DUSK, AMBIENT_NIGHT
    )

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
