package com.shankuai.ime

import android.content.Context
import android.content.res.Configuration
import com.shankuai.ime.core.ThemePalette

/**
 * Android theme resolver backed by pure Kotlin [ThemePalette] as the single source of truth.
 */
data class KeyboardTheme(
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
) {
    companion object {
        fun resolve(context: Context, mode: String): KeyboardTheme {
            val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val spec = when (mode) {
                Prefs.THEME_DARK -> ThemePalette.DARK
                Prefs.THEME_LIGHT -> ThemePalette.LIGHT
                Prefs.THEME_PAPER -> ThemePalette.PAPER
                Prefs.THEME_SAGE -> ThemePalette.SAGE
                Prefs.THEME_AMBIENT -> ThemePalette.ambientForHour(
                    java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                )
                else -> if (systemDark) ThemePalette.DARK else ThemePalette.LIGHT
            }
            return fromSpec(spec)
        }

        private fun fromSpec(s: ThemePalette.Spec) = KeyboardTheme(
            isDark = s.isDark,
            bgTray = s.bgTray,
            barBg = s.barBg,
            barDivider = s.barDivider,
            keyBg = s.keyBg,
            keyBgPressed = s.keyBgPressed,
            keyLip = s.keyLip,
            keyFuncBg = s.keyFuncBg,
            keyFuncPressed = s.keyFuncPressed,
            keyFuncLip = s.keyFuncLip,
            keyText = s.keyText,
            keyHintText = s.keyHintText,
            accent = s.accent,
            accentPressed = s.accentPressed,
            accentLip = s.accentLip,
            accentText = s.accentText,
            accentSoftBg = s.accentSoftBg,
            candidateText = s.candidateText,
            mutedText = s.mutedText,
            popupBg = s.popupBg,
            popupBorder = s.popupBorder,
            bubbleBg = s.bubbleBg,
            bubbleText = s.bubbleText,
            bubbleBorder = s.bubbleBorder
        )
    }
}
