package com.shankuai.ime

import android.content.Context
import android.content.SharedPreferences
import com.shankuai.ime.core.WordFreqStore

class Prefs(context: Context) : WordFreqStore {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("shankuai_ime_prefs", Context.MODE_PRIVATE)
    private val userFreqSp: SharedPreferences =
        context.applicationContext.getSharedPreferences("shankuai_user_freq", Context.MODE_PRIVATE)

    var isBold: Boolean
        get() = sp.getBoolean(KEY_BOLD, false)
        set(value) = sp.edit().putBoolean(KEY_BOLD, value).apply()

    var themeMode: String
        get() = sp.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM
        set(value) = sp.edit().putString(KEY_THEME, value).apply()

    var heightMode: String
        get() = sp.getString(KEY_HEIGHT, HEIGHT_NORMAL) ?: HEIGHT_NORMAL
        set(value) = sp.edit().putString(KEY_HEIGHT, value).apply()

    var vibrate: Boolean
        get() = sp.getBoolean(KEY_VIBRATE, true)
        set(value) = sp.edit().putBoolean(KEY_VIBRATE, value).apply()

    var sound: Boolean
        get() = sp.getBoolean(KEY_SOUND, false)
        set(value) = sp.edit().putBoolean(KEY_SOUND, value).apply()

    var showHintDigits: Boolean
        get() = sp.getBoolean(KEY_HINTS, true)
        set(value) = sp.edit().putBoolean(KEY_HINTS, value).apply()

    var weatherEnabled: Boolean
        get() = sp.getBoolean(KEY_WEATHER, true)
        set(value) = sp.edit().putBoolean(KEY_WEATHER, value).apply()

    var geekMode: String
        get() = sp.getString(KEY_GEEK_MODE, com.shankuai.ime.core.GeekModePolicy.Mode.AUTO.prefValue)
            ?: com.shankuai.ime.core.GeekModePolicy.Mode.AUTO.prefValue
        set(value) = sp.edit().putString(KEY_GEEK_MODE, value).apply()

    var weatherIntensity: String
        get() = sp.getString(
            KEY_WEATHER_INTENSITY,
            if (weatherEnabled) com.shankuai.ime.core.TypingWeather.Intensity.SOFT.prefValue
            else com.shankuai.ime.core.TypingWeather.Intensity.OFF.prefValue
        ) ?: com.shankuai.ime.core.TypingWeather.Intensity.SOFT.prefValue
        set(value) {
            sp.edit()
                .putString(KEY_WEATHER_INTENSITY, value)
                .putBoolean(KEY_WEATHER, value != com.shankuai.ime.core.TypingWeather.Intensity.OFF.prefValue)
                .apply()
        }

    var typingReceiptRaw: String
        get() = sp.getString(KEY_TYPING_RECEIPT, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TYPING_RECEIPT, value).apply()

    var timeMailboxRaw: String
        get() = sp.getString(KEY_TIME_MAILBOX, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TIME_MAILBOX, value).apply()

    var excerptPocketRaw: String
        get() = sp.getString(KEY_EXCERPT_POCKET, "").orEmpty()
        set(value) = sp.edit().putString(KEY_EXCERPT_POCKET, value).apply()

    var careRemindersEnabled: Boolean
        get() = sp.getBoolean(KEY_CARE_ENABLED, false)
        set(value) = sp.edit().putBoolean(KEY_CARE_ENABLED, value).apply()

    var extraToolsEnabled: Boolean
        get() = sp.getBoolean(KEY_EXTRA_TOOLS, false)
        set(value) = sp.edit().putBoolean(KEY_EXTRA_TOOLS, value).apply()

    var sunnySeniorMode: Boolean
        get() = sp.getBoolean(KEY_SUNNY_SENIOR, false)
        set(value) = sp.edit().putBoolean(KEY_SUNNY_SENIOR, value).apply()

    var oneHandMode: String
        get() = sp.getString(KEY_ONE_HAND, ONE_HAND_OFF) ?: ONE_HAND_OFF
        set(value) = sp.edit().putString(KEY_ONE_HAND, value).apply()

    var fuzzyPinyinEnabled: Boolean
        get() = sp.getBoolean(KEY_FUZZY_PINYIN, true)
        set(value) = sp.edit().putBoolean(KEY_FUZZY_PINYIN, value).apply()

    var fuzzyRetroflex: Boolean
        get() = sp.getBoolean(KEY_FUZZY_RETROFLEX, true)
        set(value) = sp.edit().putBoolean(KEY_FUZZY_RETROFLEX, value).apply()

    var fuzzyNasalL: Boolean
        get() = sp.getBoolean(KEY_FUZZY_NASAL_L, true)
        set(value) = sp.edit().putBoolean(KEY_FUZZY_NASAL_L, value).apply()

    var fuzzyBackNasal: Boolean
        get() = sp.getBoolean(KEY_FUZZY_BACK_NASAL, true)
        set(value) = sp.edit().putBoolean(KEY_FUZZY_BACK_NASAL, value).apply()

    var toneStickerEnabled: Boolean
        get() = sp.getBoolean(KEY_TONE_STICKER, true)
        set(value) = sp.edit().putBoolean(KEY_TONE_STICKER, value).apply()

    var keySoundStyle: String
        get() = sp.getString(KEY_SOUND_STYLE, if (sound) SOUND_WOOD else SOUND_QUIET) ?: SOUND_QUIET
        set(value) = sp.edit().putString(KEY_SOUND_STYLE, value).apply()

    var careBirthdayMmDd: String
        get() = sp.getString(KEY_CARE_BIRTHDAY, "").orEmpty()
        set(value) = sp.edit().putString(
            KEY_CARE_BIRTHDAY,
            com.shankuai.ime.core.CareReminder.normalizeBirthday(value)
        ).apply()

    var careShownKeysRaw: String
        get() = sp.getString(KEY_CARE_SHOWN_KEYS, "").orEmpty()
        set(value) = sp.edit().putString(KEY_CARE_SHOWN_KEYS, value).apply()

    var isEnglishDefault: Boolean
        get() = sp.getBoolean(KEY_EN_DEFAULT, false)
        set(value) = sp.edit().putBoolean(KEY_EN_DEFAULT, value).apply()

    var draftPadRaw: String
        get() = sp.getString(KEY_DRAFT_PAD, "").orEmpty()
        set(value) = sp.edit().putString(KEY_DRAFT_PAD, value).apply()

    var quickPhrasesRaw: String
        get() = sp.getString(KEY_QUICK_PHRASES, null) ?: com.shankuai.ime.core.QuickPhrases.serialize(
            com.shankuai.ime.core.QuickPhrases.DEFAULTS
        )
        set(value) = sp.edit().putString(KEY_QUICK_PHRASES, value).apply()

    var dictEntryCount: Int
        get() = sp.getInt(KEY_DICT_COUNT, DEFAULT_DICT_COUNT)
        set(value) = sp.edit().putInt(KEY_DICT_COUNT, value).apply()

    var mascotXp: Int
        get() = sp.getInt(KEY_MASCOT_XP, 0)
        set(value) = sp.edit().putInt(KEY_MASCOT_XP, value.coerceAtLeast(0)).apply()

    var summitInkDrops: Int
        get() = sp.getInt(KEY_INK_DROPS, 0)
        set(value) = sp.edit().putInt(KEY_INK_DROPS, value.coerceAtLeast(0)).apply()

    var summitBestStrawberries: Int
        get() = sp.getInt(KEY_BEST_STRAWBERRIES, 0)
        set(value) = sp.edit().putInt(KEY_BEST_STRAWBERRIES, value.coerceIn(0, 12)).apply()

    fun getChapterBestStrawberries(chapterId: Int): Int {
        return if (chapterId == 1) summitBestStrawberries
        else sp.getInt("${KEY_BEST_STRAWBERRIES}_ch$chapterId", 0).coerceIn(0, 12)
    }

    fun recordChapterBestStrawberries(chapterId: Int, count: Int) {
        val safe = count.coerceIn(0, 12)
        if (safe > getChapterBestStrawberries(chapterId)) {
            if (chapterId == 1) summitBestStrawberries = safe
            else sp.edit().putInt("${KEY_BEST_STRAWBERRIES}_ch$chapterId", safe).apply()
        }
    }

    fun totalCollectedStrawberries(): Int =
        (1..3).sumOf { getChapterBestStrawberries(it) }

    var campUnlockedCsv: String
        get() = sp.getString(KEY_CAMP_UNLOCKED, "").orEmpty()
        set(value) = sp.edit().putString(KEY_CAMP_UNLOCKED, value).apply()

    fun unlockedCampItems(): Set<String> =
        com.shankuai.ime.core.CampDecor.parseUnlocked(campUnlockedCsv)

    fun saveUnlockedCampItems(ids: Set<String>) {
        campUnlockedCsv = com.shankuai.ime.core.CampDecor.serializeUnlocked(ids)
    }

    var summitSoundEnabled: Boolean
        get() = sp.getBoolean(KEY_SUMMIT_SOUND, true)
        set(value) = sp.edit().putBoolean(KEY_SUMMIT_SOUND, value).apply()

    var summitClears: Int
        get() = sp.getInt(KEY_SUMMIT_CLEARS, 0)
        set(value) = sp.edit().putInt(KEY_SUMMIT_CLEARS, value.coerceAtLeast(0)).apply()

    var summitTypingCharBucket: Int
        get() = sp.getInt(KEY_INK_CHAR_BUCKET, 0)
        set(value) = sp.edit().putInt(KEY_INK_CHAR_BUCKET, value.coerceAtLeast(0)).apply()

    var mascotQuoteIntervalSec: Int
        get() = com.shankuai.ime.core.MascotQuotes.normalizeInterval(
            sp.getInt(KEY_QUOTE_INTERVAL, com.shankuai.ime.core.MascotQuotes.DEFAULT_INTERVAL_SECONDS)
        )
        set(value) = sp.edit().putInt(
            KEY_QUOTE_INTERVAL,
            com.shankuai.ime.core.MascotQuotes.normalizeInterval(value)
        ).apply()

    var mascotIdleGreeting: Boolean
        get() = sp.getBoolean(KEY_IDLE_GREETING, true)
        set(value) = sp.edit().putBoolean(KEY_IDLE_GREETING, value).apply()

    var mascotDragQuotes: Boolean
        get() = sp.getBoolean(KEY_DRAG_QUOTES, true)
        set(value) = sp.edit().putBoolean(KEY_DRAG_QUOTES, value).apply()

    var bounceAmplitudePercent: Int
        get() = com.shankuai.ime.core.BouncePolicy.clampAmplitude(
            sp.getInt(KEY_BOUNCE_AMP, com.shankuai.ime.core.BouncePolicy.DEFAULT_AMPLITUDE_PERCENT)
        )
        set(value) = sp.edit().putInt(
            KEY_BOUNCE_AMP,
            com.shankuai.ime.core.BouncePolicy.clampAmplitude(value)
        ).apply()

    var bounceDurationMs: Int
        get() = com.shankuai.ime.core.BouncePolicy.clampDurationMs(
            sp.getInt(KEY_BOUNCE_DUR, com.shankuai.ime.core.BouncePolicy.DEFAULT_DURATION_MS)
        )
        set(value) = sp.edit().putInt(
            KEY_BOUNCE_DUR,
            com.shankuai.ime.core.BouncePolicy.clampDurationMs(value)
        ).apply()

    var mascotQuotesJoyRaw: String
        get() = sp.getString(KEY_QUOTES_JOY, null)
            ?: com.shankuai.ime.core.MascotQuotes.serializeLines(com.shankuai.ime.core.MascotQuotes.DEFAULT_JOY)
        set(value) = sp.edit().putString(KEY_QUOTES_JOY, value).apply()

    var mascotQuotesAngryRaw: String
        get() = sp.getString(KEY_QUOTES_ANGRY, null)
            ?: com.shankuai.ime.core.MascotQuotes.serializeLines(com.shankuai.ime.core.MascotQuotes.DEFAULT_ANGRY)
        set(value) = sp.edit().putString(KEY_QUOTES_ANGRY, value).apply()

    var mascotQuotesSadRaw: String
        get() = sp.getString(KEY_QUOTES_SAD, null)
            ?: com.shankuai.ime.core.MascotQuotes.serializeLines(com.shankuai.ime.core.MascotQuotes.DEFAULT_SAD)
        set(value) = sp.edit().putString(KEY_QUOTES_SAD, value).apply()

    var mascotQuotesFunRaw: String
        get() = sp.getString(KEY_QUOTES_FUN, null)
            ?: com.shankuai.ime.core.MascotQuotes.serializeLines(com.shankuai.ime.core.MascotQuotes.DEFAULT_FUN)
        set(value) = sp.edit().putString(KEY_QUOTES_FUN, value).apply()

    fun getMascotQuotesConfig(): com.shankuai.ime.core.MascotQuotes.Config =
        com.shankuai.ime.core.MascotQuotes.Config(
            joy = com.shankuai.ime.core.MascotQuotes.parseLines(
                mascotQuotesJoyRaw,
                com.shankuai.ime.core.MascotQuotes.DEFAULT_JOY
            ),
            angry = com.shankuai.ime.core.MascotQuotes.parseLines(
                mascotQuotesAngryRaw,
                com.shankuai.ime.core.MascotQuotes.DEFAULT_ANGRY
            ),
            sad = com.shankuai.ime.core.MascotQuotes.parseLines(
                mascotQuotesSadRaw,
                com.shankuai.ime.core.MascotQuotes.DEFAULT_SAD
            ),
            funLines = com.shankuai.ime.core.MascotQuotes.parseLines(
                mascotQuotesFunRaw,
                com.shankuai.ime.core.MascotQuotes.DEFAULT_FUN
            ),
            intervalSeconds = mascotQuoteIntervalSec,
            enableIdleGreeting = mascotIdleGreeting,
            enableDragQuotes = mascotDragQuotes
        )

    fun getQuickPhrases(): List<String> = com.shankuai.ime.core.QuickPhrases.parse(quickPhrasesRaw)

    override fun boostWord(word: String) {
        if (word.isEmpty() || word.length > 8) return
        val cur = userFreqSp.getInt(word, 0)
        userFreqSp.edit().putInt(word, (cur + 1).coerceAtMost(500)).apply()
    }

    override fun getUserBoost(word: String): Int = userFreqSp.getInt(word, 0)

    override fun removeWord(word: String) {
        if (word.isEmpty()) return
        userFreqSp.edit().remove(word).apply()
    }

    override fun clearUserFreq() {
        userFreqSp.edit().clear().apply()
    }

    override fun userWordCount(): Int = userFreqSp.all.size

    companion object {
        const val KEY_BOLD = "font_bold"
        const val KEY_THEME = "theme_mode"
        const val KEY_HEIGHT = "height_mode"
        const val KEY_VIBRATE = "vibrate"
        const val KEY_SOUND = "sound"
        const val KEY_HINTS = "show_hints"
        const val KEY_WEATHER = "weather_enabled"
        const val KEY_WEATHER_INTENSITY = "weather_intensity"
        const val KEY_GEEK_MODE = "geek_mode"
        const val KEY_TYPING_RECEIPT = "typing_receipt_today"
        const val KEY_TIME_MAILBOX = "time_mailbox_letters"
        const val KEY_EXCERPT_POCKET = "excerpt_pocket_items"
        const val KEY_CARE_ENABLED = "care_reminders_enabled"
        const val KEY_EXTRA_TOOLS = "extra_tools_enabled"
        const val KEY_SUNNY_SENIOR = "sunny_senior_mode"
        const val KEY_ONE_HAND = "one_hand_mode"
        const val KEY_FUZZY_PINYIN = "fuzzy_pinyin_enabled"
        const val KEY_FUZZY_RETROFLEX = "fuzzy_retroflex"
        const val KEY_FUZZY_NASAL_L = "fuzzy_nasal_l"
        const val KEY_FUZZY_BACK_NASAL = "fuzzy_back_nasal"
        const val KEY_TONE_STICKER = "tone_sticker_enabled"
        const val KEY_SOUND_STYLE = "key_sound_style"
        const val KEY_CARE_BIRTHDAY = "care_birthday_mmdd"
        const val KEY_CARE_SHOWN_KEYS = "care_shown_keys_today"
        const val KEY_EN_DEFAULT = "en_default"
        const val KEY_DRAFT_PAD = "draft_pad_slots"
        const val KEY_QUICK_PHRASES = "quick_phrases"
        const val KEY_DICT_COUNT = "dict_entry_count"
        const val KEY_MASCOT_XP = "mascot_xp"
        const val KEY_INK_DROPS = "summit_ink_drops"
        const val KEY_BEST_STRAWBERRIES = "summit_best_strawberries"
        const val KEY_SUMMIT_CLEARS = "summit_clears"
        const val KEY_INK_CHAR_BUCKET = "summit_ink_char_bucket"
        const val KEY_CAMP_UNLOCKED = "summit_camp_unlocked"
        const val KEY_SUMMIT_SOUND = "summit_sound_enabled"
        const val KEY_QUOTE_INTERVAL = "mascot_quote_interval"
        const val KEY_IDLE_GREETING = "mascot_idle_greeting"
        const val KEY_DRAG_QUOTES = "mascot_drag_quotes"
        const val KEY_BOUNCE_AMP = "bounce_amplitude_pct"
        const val KEY_BOUNCE_DUR = "bounce_duration_ms"
        const val KEY_QUOTES_JOY = "mascot_quotes_joy"
        const val KEY_QUOTES_ANGRY = "mascot_quotes_angry"
        const val KEY_QUOTES_SAD = "mascot_quotes_sad"
        const val KEY_QUOTES_FUN = "mascot_quotes_fun"
        const val DEFAULT_DICT_COUNT = 200_000

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        const val THEME_PAPER = "paper"
        const val THEME_SAGE = "sage"
        const val THEME_AMBIENT = "ambient"

        const val ONE_HAND_OFF = "off"
        const val ONE_HAND_LEFT = "left"
        const val ONE_HAND_RIGHT = "right"

        const val SOUND_QUIET = "quiet"
        const val SOUND_PAPER = "paper"
        const val SOUND_WOOD = "wood"
        const val SOUND_SWITCH = "switch"

        const val HEIGHT_COMPACT = "compact"
        const val HEIGHT_NORMAL = "normal"
        const val HEIGHT_TALL = "tall"
    }
}
