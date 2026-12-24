package com.shankuai.ime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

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
    val popupBorder: Int
) {
    companion object {
        fun resolve(context: Context, mode: String): KeyboardTheme {
            val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            return when (mode) {
                Prefs.THEME_DARK -> dark()
                Prefs.THEME_LIGHT -> light()
                Prefs.THEME_PAPER -> paper()
                Prefs.THEME_SAGE -> sage()
                else -> if (systemDark) dark() else light()
            }
        }

        private fun paper() = KeyboardTheme(
            isDark = false,
            bgTray = Color.parseColor("#EFE7D8"),
            barBg = Color.parseColor("#F8F3EA"),
            barDivider = Color.parseColor("#DFD4C1"),
            keyBg = Color.parseColor("#FFFDF9"),
            keyBgPressed = Color.parseColor("#F3E1D3"),
            keyLip = Color.parseColor("#D5C7B2"),
            keyFuncBg = Color.parseColor("#E5DAC7"),
            keyFuncPressed = Color.parseColor("#D6C7AF"),
            keyFuncLip = Color.parseColor("#C2B196"),
            keyText = Color.parseColor("#2C241E"),
            keyHintText = Color.parseColor("#8C7A6B"),
            accent = Color.parseColor("#C2410C"),
            accentPressed = Color.parseColor("#9A3412"),
            accentLip = Color.parseColor("#7C2D12"),
            accentText = Color.parseColor("#FFFDF9"),
            accentSoftBg = Color.parseColor("#FBE4D5"),
            candidateText = Color.parseColor("#3B3028"),
            mutedText = Color.parseColor("#7D6E61"),
            popupBg = Color.parseColor("#FFFDF9"),
            popupBorder = Color.parseColor("#C2410C")
        )

        private fun sage() = KeyboardTheme(
            isDark = false,
            bgTray = Color.parseColor("#E1EAE3"),
            barBg = Color.parseColor("#EEF4EF"),
            barDivider = Color.parseColor("#CBD8CE"),
            keyBg = Color.parseColor("#F8FBF9"),
            keyBgPressed = Color.parseColor("#D4E7DD"),
            keyLip = Color.parseColor("#BACBC0"),
            keyFuncBg = Color.parseColor("#D4E0D8"),
            keyFuncPressed = Color.parseColor("#C1D2C7"),
            keyFuncLip = Color.parseColor("#A8BCB0"),
            keyText = Color.parseColor("#1D2B24"),
            keyHintText = Color.parseColor("#677D71"),
            accent = Color.parseColor("#2F6F5E"),
            accentPressed = Color.parseColor("#255A4C"),
            accentLip = Color.parseColor("#1B4338"),
            accentText = Color.parseColor("#FFFFFF"),
            accentSoftBg = Color.parseColor("#D7EAE2"),
            candidateText = Color.parseColor("#273930"),
            mutedText = Color.parseColor("#5F7569"),
            popupBg = Color.parseColor("#F8FBF9"),
            popupBorder = Color.parseColor("#2F6F5E")
        )

        private fun light() = KeyboardTheme(
            isDark = false,
            bgTray = Color.parseColor("#ECEFF5"),
            barBg = Color.parseColor("#F8FAFC"),
            barDivider = Color.parseColor("#DDE3EE"),
            keyBg = Color.parseColor("#FFFFFF"),
            keyBgPressed = Color.parseColor("#E0ECFE"),
            keyLip = Color.parseColor("#C7D0E0"),
            keyFuncBg = Color.parseColor("#DCE2EE"),
            keyFuncPressed = Color.parseColor("#C9D2E3"),
            keyFuncLip = Color.parseColor("#B4BFD4"),
            keyText = Color.parseColor("#18181B"),
            keyHintText = Color.parseColor("#7C889E"),
            accent = Color.parseColor("#2563EB"),
            accentPressed = Color.parseColor("#1D4ED8"),
            accentLip = Color.parseColor("#1E40AF"),
            accentText = Color.parseColor("#FFFFFF"),
            accentSoftBg = Color.parseColor("#DBEAFE"),
            candidateText = Color.parseColor("#27272A"),
            mutedText = Color.parseColor("#64748B"),
            popupBg = Color.parseColor("#FFFFFF"),
            popupBorder = Color.parseColor("#2563EB")
        )

        private fun dark() = KeyboardTheme(
            isDark = true,
            bgTray = Color.parseColor("#151821"),
            barBg = Color.parseColor("#1C202B"),
            barDivider = Color.parseColor("#2A3040"),
            keyBg = Color.parseColor("#2B3140"),
            keyBgPressed = Color.parseColor("#1E3A8A"),
            keyLip = Color.parseColor("#1A1F2B"),
            keyFuncBg = Color.parseColor("#222736"),
            keyFuncPressed = Color.parseColor("#32394D"),
            keyFuncLip = Color.parseColor("#131720"),
            keyText = Color.parseColor("#F4F6FA"),
            keyHintText = Color.parseColor("#8C96AC"),
            accent = Color.parseColor("#3B82F6"),
            accentPressed = Color.parseColor("#2563EB"),
            accentLip = Color.parseColor("#1D4ED8"),
            accentText = Color.parseColor("#FFFFFF"),
            accentSoftBg = Color.parseColor("#1E3A8A"),
            candidateText = Color.parseColor("#E2E8F0"),
            mutedText = Color.parseColor("#94A3B8"),
            popupBg = Color.parseColor("#252B3B"),
            popupBorder = Color.parseColor("#3B82F6")
        )
    }
}
