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
    val popupBorder: Int,
    val bubbleBg: Int,
    val bubbleText: Int,
    val bubbleBorder: Int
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
            keyLip = Color.parseColor("#CFC0A8"),
            keyFuncBg = Color.parseColor("#E5DAC7"),
            keyFuncPressed = Color.parseColor("#D6C7AF"),
            keyFuncLip = Color.parseColor("#BCAE93"),
            keyText = Color.parseColor("#2C241E"),
            keyHintText = Color.parseColor("#726153"),
            accent = Color.parseColor("#B93B0A"),
            accentPressed = Color.parseColor("#942F08"),
            accentLip = Color.parseColor("#7A2708"),
            accentText = Color.parseColor("#FFFDF9"),
            accentSoftBg = Color.parseColor("#FBE6D8"),
            candidateText = Color.parseColor("#3B3028"),
            mutedText = Color.parseColor("#6B5C4F"),
            popupBg = Color.parseColor("#FFFDF9"),
            popupBorder = Color.parseColor("#B93B0A"),
            bubbleBg = Color.parseColor("#FFF8F0"),
            bubbleText = Color.parseColor("#8A2E0B"),
            bubbleBorder = Color.parseColor("#D97757")
        )

        private fun sage() = KeyboardTheme(
            isDark = false,
            bgTray = Color.parseColor("#E1EAE3"),
            barBg = Color.parseColor("#EEF4EF"),
            barDivider = Color.parseColor("#CBD8CE"),
            keyBg = Color.parseColor("#F8FBF9"),
            keyBgPressed = Color.parseColor("#D4E7DD"),
            keyLip = Color.parseColor("#B3C6BA"),
            keyFuncBg = Color.parseColor("#D4E0D8"),
            keyFuncPressed = Color.parseColor("#C1D2C7"),
            keyFuncLip = Color.parseColor("#9EB4A6"),
            keyText = Color.parseColor("#1D2B24"),
            keyHintText = Color.parseColor("#556B5F"),
            accent = Color.parseColor("#2B6757"),
            accentPressed = Color.parseColor("#215144"),
            accentLip = Color.parseColor("#193F35"),
            accentText = Color.parseColor("#FFFFFF"),
            accentSoftBg = Color.parseColor("#D7EAE2"),
            candidateText = Color.parseColor("#273930"),
            mutedText = Color.parseColor("#50665A"),
            popupBg = Color.parseColor("#F8FBF9"),
            popupBorder = Color.parseColor("#2B6757"),
            bubbleBg = Color.parseColor("#F4FAF6"),
            bubbleText = Color.parseColor("#1F4D40"),
            bubbleBorder = Color.parseColor("#2B6757")
        )

        private fun light() = KeyboardTheme(
            isDark = false,
            bgTray = Color.parseColor("#ECEFF5"),
            barBg = Color.parseColor("#F8FAFC"),
            barDivider = Color.parseColor("#DDE3EE"),
            keyBg = Color.parseColor("#FFFFFF"),
            keyBgPressed = Color.parseColor("#E0ECFE"),
            keyLip = Color.parseColor("#BFC9DB"),
            keyFuncBg = Color.parseColor("#DCE2EE"),
            keyFuncPressed = Color.parseColor("#C9D2E3"),
            keyFuncLip = Color.parseColor("#ACB8CE"),
            keyText = Color.parseColor("#18181B"),
            keyHintText = Color.parseColor("#5E6B82"),
            accent = Color.parseColor("#1D4ED8"),
            accentPressed = Color.parseColor("#1E40AF"),
            accentLip = Color.parseColor("#1E3A8A"),
            accentText = Color.parseColor("#FFFFFF"),
            accentSoftBg = Color.parseColor("#E3EEFF"),
            candidateText = Color.parseColor("#27272A"),
            mutedText = Color.parseColor("#526074"),
            popupBg = Color.parseColor("#FFFFFF"),
            popupBorder = Color.parseColor("#1D4ED8"),
            bubbleBg = Color.parseColor("#FFFFFF"),
            bubbleText = Color.parseColor("#1E3A8A"),
            bubbleBorder = Color.parseColor("#3B82F6")
        )

        private fun dark() = KeyboardTheme(
            isDark = true,
            bgTray = Color.parseColor("#12151D"),
            barBg = Color.parseColor("#1A1E29"),
            barDivider = Color.parseColor("#2A3142"),
            keyBg = Color.parseColor("#2D3445"),
            keyBgPressed = Color.parseColor("#38496B"),
            keyLip = Color.parseColor("#141822"),
            keyFuncBg = Color.parseColor("#222736"),
            keyFuncPressed = Color.parseColor("#31384D"),
            keyFuncLip = Color.parseColor("#0F121A"),
            keyText = Color.parseColor("#F4F6FA"),
            keyHintText = Color.parseColor("#A0ABC2"),
            accent = Color.parseColor("#60A5FA"),
            accentPressed = Color.parseColor("#3B82F6"),
            accentLip = Color.parseColor("#1D4ED8"),
            accentText = Color.parseColor("#0B1220"),
            accentSoftBg = Color.parseColor("#1E325C"),
            candidateText = Color.parseColor("#E8ECF4"),
            mutedText = Color.parseColor("#9CA9C0"),
            popupBg = Color.parseColor("#252B3B"),
            popupBorder = Color.parseColor("#60A5FA"),
            bubbleBg = Color.parseColor("#252B3B"),
            bubbleText = Color.parseColor("#FDE6C4"),
            bubbleBorder = Color.parseColor("#D97757")
        )
    }
}
