package com.shankuai.ime

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.shankuai.ime.core.BouncePolicy
import com.shankuai.ime.core.CampDecor
import com.shankuai.ime.core.CareReminder
import com.shankuai.ime.core.MascotPet
import com.shankuai.ime.core.MascotQuotes
import com.shankuai.ime.core.QuickPhrases
import com.shankuai.ime.core.SummitGame
import com.shankuai.ime.core.UpdateCheckResult
import com.shankuai.ime.core.UpdateInfo
import com.shankuai.ime.updater.AppUpdater
import java.io.File

class MainActivity : Activity() {

    private enum class Tab(val label: String) {
        HOME("概览"),
        STYLE("外观"),
        SUMMIT("登顶"),
        PHRASES("短语"),
        QUOTES("语录"),
        DICT("词库"),
        UPDATE("更新")
    }

    private lateinit var prefs: Prefs
    private lateinit var updater: AppUpdater
    private var soundPreview: CalmKeySound? = null
    private lateinit var rootScroll: ScrollView
    private lateinit var trialInput: EditText
    private lateinit var userCountText: TextView
    private lateinit var heroMascot: MascotView
    private var statusEnableBadge: TextView? = null
    private var statusSelectBadge: TextView? = null
    private var pendingInstallApk: File? = null
    private var currentTab: Tab = Tab.HOME
    private var activeChapter: SummitGame.Chapter = SummitGame.Chapter.NIGHT_CABIN

    // Warm editorial paper + dark espresso header + uniform terracotta mascot palette
    private val headerBg = Color.parseColor("#2C241E")
    private val headerMascotBg = Color.parseColor("#3D322A")
    private val headerSub = Color.parseColor("#C7B8A6")
    private val navBg = Color.parseColor("#EFE7D8")
    private val bgPage = Color.parseColor("#F8F3EA")
    private val cardBg = Color.parseColor("#FFFDF9")
    private val borderCol = Color.parseColor("#DFD4C1")
    private val ink = Color.parseColor("#2C241E")
    private val muted = Color.parseColor("#7D6E61")
    private val accent = Color.parseColor("#C2410C")
    private val mascotCoral = Color.parseColor("#D97757")
    private val softPeach = Color.parseColor("#FBE4D5")
    private val softPeachInk = Color.parseColor("#9A3412")
    private val greenBg = Color.parseColor("#DCFCE7")
    private val greenInk = Color.parseColor("#166534")

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun tf(): Typeface = FontManager.current(this, prefs.isBold)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        updater = AppUpdater(this)
        soundPreview = CalmKeySound(this)
        window.statusBarColor = headerBg
        buildUi()
    }

    override fun onDestroy() {
        soundPreview?.release()
        soundPreview = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        updateImeStatus()
        pendingInstallApk?.let { apk ->
            if (apk.exists() && updater.launchInstaller(this, apk)) {
                pendingInstallApk = null
            }
        }
    }

    private fun isImeEnabled(): Boolean {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun isImeSelected(): Boolean {
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        return defaultIme.startsWith("$packageName/")
    }

    private fun switchTab(tab: Tab) {
        if (currentTab == tab) return
        currentTab = tab
        buildUi()
    }

    private fun buildUi() {
        val prevTrialText = if (::trialInput.isInitialized) trialInput.text?.toString().orEmpty() else ""
        val prevSelStart = if (::trialInput.isInitialized) trialInput.selectionStart.coerceAtLeast(0) else 0
        val prevSelEnd = if (::trialInput.isInitialized) trialInput.selectionEnd.coerceAtLeast(0) else 0
        val ver = updater.getInstalledVersion()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgPage)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Dark Espresso Python.org-inspired sticky brand header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(headerBg)
            setPadding(dp(16), dp(16), dp(16), dp(14))
        }

        val mascotFrame = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(11).toFloat()
                setColor(headerMascotBg)
            }
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(38)).apply {
                marginEnd = dp(12)
            }
        }
        heroMascot = MascotView(this).apply {
            evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            setBackdropColor(headerMascotBg)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(34))
            contentDescription = "点击吉祥物"
            setOnClickListener { triggerHappy(withFirework = true, bigFirework = false) }
        }
        mascotFrame.addView(heroMascot)
        header.addView(mascotFrame)

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "山快输入法"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTextColor(cardBg)
        })
        titleCol.addView(TextView(this).apply {
            text = "v${ver.versionName} · 离线手写体"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(headerSub)
        })
        header.addView(titleCol)

        header.addView(TextView(this).apply {
            text = "检查更新"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(cardBg)
            setPadding(dp(13), dp(7), dp(13), dp(7))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(mascotCoral)
            }
            setOnClickListener {
                heroMascot.triggerHappy()
                onCheckUpdateClicked()
            }
        })
        root.addView(header)

        // 2. Sticky horizontal top navigation bar (Python.org-style quick tabs)
        val navScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(navBg)
        }
        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        Tab.values()
            .filter { prefs.extraToolsEnabled || it != Tab.SUMMIT }
            .forEach { tab ->
            val selected = tab == currentTab
            navRow.addView(TextView(this).apply {
                text = tab.label
                typeface = if (selected) FontManager.bold(this@MainActivity) else tf()
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(if (selected) cardBg else ink)
                gravity = Gravity.CENTER
                setPadding(dp(15), dp(7), dp(15), dp(7))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(if (selected) accent else Color.TRANSPARENT)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener { switchTab(tab) }
            })
        }
        navScroll.addView(navRow)
        root.addView(navScroll)

        root.addView(View(this).apply {
            setBackgroundColor(borderCol)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        // 3. Scrollable body for active tab (compact & focused — no endless hunting!)
        rootScroll = ScrollView(this).apply {
            setBackgroundColor(bgPage)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(28))
        }

        statusEnableBadge = null
        statusSelectBadge = null

        when (currentTab) {
            Tab.HOME -> buildHomeTab(content, ver.versionName, prevTrialText, prevSelStart, prevSelEnd)
            Tab.STYLE -> buildStyleTab(content)
            Tab.SUMMIT -> buildSummitTab(content)
            Tab.PHRASES -> buildPhrasesTab(content)
            Tab.QUOTES -> buildQuotesTab(content)
            Tab.DICT -> buildDictTab(content)
            Tab.UPDATE -> buildUpdateTab(content, ver)
        }

        rootScroll.addView(content)
        root.addView(rootScroll)
        setContentView(root)
        updateImeStatus()
    }

    private fun buildHomeTab(
        content: LinearLayout,
        versionName: String,
        prevTrialText: String,
        prevSelStart: Int,
        prevSelEnd: Int
    ) {
        val enabled = isImeEnabled()
        val selected = isImeSelected()
        val dictCount = if (prefs.dictEntryCount > 0) "${prefs.dictEntryCount / 10000}w 词库" else "20w 词库"
        val pet = MascotPet.progressForXp(prefs.mascotXp)
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = MascotPet.greetingForHour(hour)

        // Hero welcome card with mascot evolution & XP bar
        val heroCard = makeCard()
        val heroRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heroCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        heroCol.addView(TextView(this).apply {
            text = if (enabled && selected) "$greeting 今天也写得顺手" else "再点一步，就可以让我陪你打字啦"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(ink)
        })
        heroCol.addView(TextView(this).apply {
            text = "Lv.${pet.level} ${pet.title} · 已累计 ${pet.xp} 经验"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(softPeachInk)
            setPadding(0, dp(3), 0, dp(7))
        })
        val xpTrack = LinearLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(navBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(6)
            ).apply {
                marginEnd = dp(10)
                bottomMargin = dp(9)
            }
        }
        xpTrack.addView(View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(mascotCoral)
            }
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                pet.fraction.coerceIn(0.04f, 1f)
            )
        })
        xpTrack.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                (1f - pet.fraction.coerceIn(0.04f, 1f)).coerceAtLeast(0f)
            )
        })
        heroCol.addView(xpTrack)
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val s1 = makeStatusPill(if (enabled) "已启用 ✓" else "去启用", enabled) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        val s2 = makeStatusPill(if (selected) "使用中 ✓" else "去切换", selected) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
        statusEnableBadge = s1
        statusSelectBadge = s2
        statusRow.addView(s1)
        statusRow.addView(s2)
        heroCol.addView(statusRow)
        heroRow.addView(heroCol)

        heroRow.addView(TextView(this).apply {
            text = dictCount
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(softPeachInk)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(softPeach)
            }
        })
        heroCard.addView(heroRow)
        content.addView(heroCard)

        // Trial typing box right on home screen
        val testCard = makeCard()
        testCard.addView(sectionTitle("试打体验区（点击吉祥物可展开功能栏）"))
        trialInput = EditText(this).apply {
            hint = "点这里试试输入：nihao 山快 hello!"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(ink)
            setHintTextColor(muted)
            setPadding(dp(13), dp(11), dp(13), dp(11))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(bgPage)
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        if (prevTrialText.isNotEmpty()) {
            trialInput.setText(prevTrialText)
            val maxLen = prevTrialText.length
            trialInput.setSelection(prevSelStart.coerceAtMost(maxLen), prevSelEnd.coerceAtMost(maxLen))
        }
        testCard.addView(trialInput)
        content.addView(testCard)

        // Quick 2x2 shortcut grid
        val grid = GridLayout(this).apply {
            columnCount = 2
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        grid.addView(makeQuickTile("外观主题", "${themeLabel(prefs.themeMode)} · ${if (prefs.isBold) "粗体" else "常规"}", false) {
            switchTab(Tab.STYLE)
        })
        grid.addView(makeQuickTile("常用短语", "支持 yx= 等触发码", false) {
            switchTab(Tab.PHRASES)
        })
        grid.addView(makeQuickTile("反馈与词库", "震动 · 音效 · 离线词频", false) {
            switchTab(Tab.DICT)
        })
        grid.addView(makeQuickTile("检查更新", "当前 v$versionName", true) {
            switchTab(Tab.UPDATE)
        })
        content.addView(grid)

        // Warm editorial privacy commitment card ("隐私即尊严")
        val privacyCard = makeCard()
        privacyCard.addView(TextView(this).apply {
            text = "你打的每个字，都只留在你的手机里"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTextColor(ink)
        })
        privacyCard.addView(TextView(this).apply {
            text = "打字过程 100% 离线，密码框不学词、不存剪贴板；只有在你亲手点「检查更新」时才会访问 GitHub。"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(muted)
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(5), 0, dp(8))
        })
        val badgeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        listOf("离线拼音", "零上报", "密码保护").forEach { label ->
            badgeRow.addView(TextView(this).apply {
                text = label
                typeface = FontManager.bold(this@MainActivity)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(greenInk)
                setPadding(dp(9), dp(3), dp(9), dp(3))
                background = GradientDrawable().apply {
                    cornerRadius = dp(99).toFloat()
                    setColor(greenBg)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
            })
        }
        privacyCard.addView(badgeRow)
        content.addView(privacyCard)
    }

    private fun buildStyleTab(content: LinearLayout) {
        // Card 1: Visual appearance & layout ergonomics
        val styleCard = makeCard()
        styleCard.addView(sectionTitle("外观与布局"))
        styleCard.addView(makeSwitchRow("默认粗体（B）", "切换到真·矢量外扩加粗版", prefs.isBold) { checked ->
            prefs.isBold = checked
            buildUi()
        })
        styleCard.addView(divider())
        styleCard.addView(
            makeOptionGroup(
                "键盘主题",
                listOf(
                    Prefs.THEME_AMBIENT to "晨昏光线",
                    Prefs.THEME_PAPER to "晨间米纸",
                    Prefs.THEME_LIGHT to "浅色白板",
                    Prefs.THEME_DARK to "深色黑板",
                    Prefs.THEME_SAGE to "护眼松烟",
                    Prefs.THEME_SYSTEM to "跟随系统"
                ),
                prefs.themeMode
            ) { mode ->
                prefs.themeMode = mode
                buildUi()
            }
        )
        styleCard.addView(divider())
        styleCard.addView(
            makeOptionGroup(
                "键盘高度",
                listOf(
                    Prefs.HEIGHT_COMPACT to "紧凑",
                    Prefs.HEIGHT_NORMAL to "标准",
                    Prefs.HEIGHT_TALL to "加高"
                ),
                prefs.heightMode
            ) { mode ->
                prefs.heightMode = mode
                buildUi()
            }
        )
        styleCard.addView(divider())
        styleCard.addView(makeSwitchRow("按键数字角标", "字母键右上角显示 1-0 / 符号提示", prefs.showHintDigits) { checked ->
            prefs.showHintDigits = checked
        })
        styleCard.addView(divider())
        styleCard.addView(makeSwitchRow("大字阳光模式", "放大键帽与候选字号、隐藏小角标、加粗高对比，爸妈和护眼都好用", prefs.sunnySeniorMode) { checked ->
            prefs.sunnySeniorMode = checked
        })
        styleCard.addView(divider())
        styleCard.addView(
            makeOptionGroup(
                "单手模式（靠边 + 打盹休息角）",
                listOf(
                    Prefs.ONE_HAND_OFF to "关闭",
                    Prefs.ONE_HAND_LEFT to "靠左",
                    Prefs.ONE_HAND_RIGHT to "靠右"
                ),
                prefs.oneHandMode
            ) { mode ->
                prefs.oneHandMode = mode
                buildUi()
            }
        )
        styleCard.addView(divider())
        styleCard.addView(
            makeOptionGroup(
                "横屏极客敲代码模式（紧凑 / 分体）",
                listOf(
                    com.shankuai.ime.core.GeekModePolicy.Mode.AUTO.prefValue to "自动",
                    com.shankuai.ime.core.GeekModePolicy.Mode.OFF.prefValue to "关闭",
                    com.shankuai.ime.core.GeekModePolicy.Mode.COMPACT.prefValue to "紧凑",
                    com.shankuai.ime.core.GeekModePolicy.Mode.SPLIT.prefValue to "分体"
                ),
                prefs.geekMode
            ) { mode ->
                prefs.geekMode = mode
                buildUi()
            }
        )
        content.addView(styleCard)

        // Card 2: Ambient weather & calm sound
        val ambienceCard = makeCard()
        ambienceCard.addView(sectionTitle("天气与声音"))
        ambienceCard.addView(
            makeOptionGroup(
                "天气透光天窗强度（磨砂透光键帽）",
                listOf(
                    com.shankuai.ime.core.TypingWeather.Intensity.OFF.prefValue to "关闭",
                    com.shankuai.ime.core.TypingWeather.Intensity.SOFT.prefValue to "柔和",
                    com.shankuai.ime.core.TypingWeather.Intensity.VIVID.prefValue to "明显"
                ),
                prefs.weatherIntensity
            ) { level ->
                prefs.weatherIntensity = level
                buildUi()
            }
        )
        ambienceCard.addView(divider())
        ambienceCard.addView(
            makeOptionGroup(
                "按键音色（点击即试听，零延迟）",
                listOf(
                    Prefs.SOUND_QUIET to "安静",
                    Prefs.SOUND_PAPER to "翻纸",
                    Prefs.SOUND_WOOD to "暖木",
                    Prefs.SOUND_SWITCH to "短轴"
                ),
                prefs.keySoundStyle
            ) { style ->
                prefs.keySoundStyle = style
                if (style != Prefs.SOUND_QUIET) {
                    soundPreview?.playKey(style)
                }
                buildUi()
            }
        )
        content.addView(ambienceCard)

        // Card 3: Typing feel & grouped fuzzy pinyin
        val assistCard = makeCard()
        assistCard.addView(sectionTitle("输入与辅助"))
        assistCard.addView(makeSwitchRow("模糊拼音与手滑容错", "照顾南北口音与快速盲打邻键按歪", prefs.fuzzyPinyinEnabled) { checked ->
            prefs.fuzzyPinyinEnabled = checked
            buildUi()
        })
        if (prefs.fuzzyPinyinEnabled) {
            assistCard.addView(makeSwitchRow("  · 平翘舌", "z/zh · c/ch · s/sh", prefs.fuzzyRetroflex) { checked ->
                prefs.fuzzyRetroflex = checked
            })
            assistCard.addView(makeSwitchRow("  · 鼻边音", "n/l", prefs.fuzzyNasalL) { checked ->
                prefs.fuzzyNasalL = checked
            })
            assistCard.addView(makeSwitchRow("  · 前后鼻音", "in/ing · en/eng · an/ang", prefs.fuzzyBackNasal) { checked ->
                prefs.fuzzyBackNasal = checked
            })
        }
        assistCard.addView(divider())
        assistCard.addView(makeSwitchRow("语气小贴纸", "发出「收到」「好的」等短词时悄悄提供温柔替换贴纸", prefs.toneStickerEnabled) { checked ->
            prefs.toneStickerEnabled = checked
        })
        content.addView(assistCard)

        // Vertical-only entrance bounce tuning card
        val bounceCard = makeCard()
        bounceCard.addView(sectionTitle("弹出纵向弹跳参数（锁定满宽，无两侧白条）"))

        val previewBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(navBg)
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        previewBar.addView(MascotView(this).apply {
            evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            setBackdropColor(navBg)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(28)).apply { marginEnd = dp(8) }
        })
        previewBar.addView(TextView(this).apply {
            text = "纵向弹跳预览条"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(ink)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        fun playPreview() {
            val amp = prefs.bounceAmplitudePercent
            val dur = prefs.bounceDurationMs.toLong()
            if (amp <= 0) {
                previewBar.translationY = 0f
                previewBar.scaleY = 1f
                return
            }
            val d = resources.displayMetrics.density
            android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = dur
                addUpdateListener { va ->
                    val f = BouncePolicy.sampleLayered(va.animatedValue as Float, amp).topBar
                    previewBar.pivotX = previewBar.width * 0.5f
                    previewBar.pivotY = previewBar.height.toFloat()
                    previewBar.translationY = f.translationYDp * d
                    previewBar.scaleX = f.scaleX
                    previewBar.scaleY = f.scaleY
                    previewBar.alpha = 1f
                }
                start()
            }
        }

        previewBar.addView(TextView(this).apply {
            text = "试弹一下"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(cardBg)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(accent)
            }
            setOnClickListener { playPreview() }
        })
        bounceCard.addView(previewBar)

        val ampLabel = TextView(this).apply {
            text = "弹跳幅度：${if (prefs.bounceAmplitudePercent == 0) "关闭" else "${prefs.bounceAmplitudePercent}%"}"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(ink)
        }
        bounceCard.addView(ampLabel)
        bounceCard.addView(SeekBar(this).apply {
            max = 100
            progress = prefs.bounceAmplitudePercent
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = BouncePolicy.clampAmplitude(progress)
                    prefs.bounceAmplitudePercent = v
                    ampLabel.text = "弹跳幅度：${if (v == 0) "关闭" else "$v%"}"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    playPreview()
                }
            })
        })

        val durLabel = TextView(this).apply {
            text = "弹跳时长：${prefs.bounceDurationMs}ms"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(ink)
            setPadding(0, dp(8), 0, 0)
        }
        bounceCard.addView(durLabel)
        bounceCard.addView(SeekBar(this).apply {
            max = BouncePolicy.MAX_DURATION_MS - BouncePolicy.MIN_DURATION_MS
            progress = prefs.bounceDurationMs - BouncePolicy.MIN_DURATION_MS
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = BouncePolicy.clampDurationMs(BouncePolicy.MIN_DURATION_MS + progress)
                    prefs.bounceDurationMs = v
                    durLabel.text = "弹跳时长：${v}ms"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    playPreview()
                }
            })
        })
        content.addView(bounceCard)

        val leanCard = makeCard()
        leanCard.addView(sectionTitle("精简模式"))
        leanCard.addView(
            makeSwitchRow(
                "显示拓展工具箱",
                "默认隐藏框/条、魔棒、小票、信箱、摘抄、锦囊、抱抱及登顶小游戏，先体验纯净输入法；随时可重新开启。",
                prefs.extraToolsEnabled
            ) { checked ->
                prefs.extraToolsEnabled = checked
                if (!checked && currentTab == Tab.SUMMIT) {
                    currentTab = Tab.HOME
                }
                buildUi()
            }
        )
        content.addView(leanCard)
    }

    private fun buildSummitTab(content: LinearLayout) {
        val headerCard = makeCard()
        // 3-chapter biome selector pills
        val chRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        SummitGame.Chapter.values().forEach { ch ->
            val selected = ch == activeChapter
            val best = prefs.getChapterBestStrawberries(ch.id)
            chRow.addView(TextView(this).apply {
                text = "${ch.shortName}\n🍓 $best/12"
                typeface = if (selected) FontManager.bold(this@MainActivity) else tf()
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(if (selected) cardBg else ink)
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(6), dp(4), dp(6))
                background = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat()
                    setColor(if (selected) accent else navBg)
                }
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = if (ch != SummitGame.Chapter.GOLDEN_SUMMIT) dp(5) else 0
                }
                setOnClickListener {
                    if (activeChapter != ch) {
                        activeChapter = ch
                        buildUi()
                    }
                }
            })
        }
        headerCard.addView(chRow)

        val hudText = TextView(this).apply {
            text = "🍓 0/12  ·  🏁 0/400m  ·  💧 ${prefs.summitInkDrops} 墨滴"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        headerCard.addView(hudText)

        val gameView = SummitGameView(this, SummitGame(activeChapter)).apply {
            evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(235)
            )
        }
        headerCard.addView(gameView)

        // Compact twilight typing bar linked to upcoming crystal letters
        val keyButtons = mutableMapOf<Char, TextView>()
        val crystalPrompt = TextView(this).apply {
            text = "前方暂无水晶 · 准备起跳！"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#E9D5FF"))
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#211A2E"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(6)
            }
        }
        headerCard.addView(crystalPrompt)

        val miniKeysWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1D192B"))
            }
        }
        val keyRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        keyRows.forEachIndexed { rIdx, letters ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(32)
                ).apply {
                    if (rIdx > 0) topMargin = dp(4)
                    if (rIdx == 1) setMargins(dp(10), dp(4), dp(10), 0)
                    if (rIdx == 2) setMargins(dp(24), dp(4), dp(24), 0)
                }
            }
            for (ch in letters) {
                val tv = TextView(this).apply {
                    text = ch.uppercaseChar().toString()
                    typeface = FontManager.bold(this@MainActivity)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(Color.parseColor("#F1F5F9"))
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(6).toFloat()
                        setColor(Color.parseColor("#322D45"))
                    }
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginStart = dp(2)
                        marginEnd = dp(2)
                    }
                    setOnClickListener { gameView.typeKey(ch) }
                }
                keyButtons[ch] = tv
                r.addView(tv)
            }
            miniKeysWrap.addView(r)
        }
        headerCard.addView(miniKeysWrap)

        fun highlightKey(nextChar: Char?) {
            for ((ch, tv) in keyButtons) {
                val hot = nextChar != null && ch == nextChar.lowercaseChar()
                tv.setTextColor(if (hot) Color.parseColor("#FFFDF9") else Color.parseColor("#F1F5F9"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(if (hot) mascotCoral else Color.parseColor("#322D45"))
                }
            }
        }

        gameView.listener = object : SummitGameView.Listener {
            override fun onHudUpdate(strawberries: Int, total: Int, meters: Int, reachedSummit: Boolean) {
                hudText.text = "🍓 $strawberries/$total  ·  🏁 $meters/400m  ·  💧 ${prefs.summitInkDrops} 墨滴"
            }

            override fun onStrawberryCollected(count: Int) {
                prefs.summitInkDrops += 5
                prefs.recordChapterBestStrawberries(activeChapter.id, count)
            }

            override fun onCrystalShattered(count: Int) {
                prefs.summitInkDrops += 3
            }

            override fun onExpectedKeyChanged(activePinyin: String?, typedCount: Int, nextChar: Char?) {
                if (activePinyin == null) {
                    crystalPrompt.text = "前方暂无水晶 · 准备跳跃！"
                } else {
                    crystalPrompt.text = "敲击破障：$activePinyin（下一个：${nextChar?.uppercaseChar() ?: '✓'}）"
                }
                highlightKey(nextChar)
            }

            override fun onSummitReached(strawberries: Int, deaths: Int) {
                prefs.summitClears += 1
                prefs.summitInkDrops += 30
                prefs.recordChapterBestStrawberries(activeChapter.id, strawberries)
                Toast.makeText(
                    this@MainActivity,
                    "${activeChapter.shortName}通关！奖励 +30 墨滴（$strawberries/12 🍓）",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        ctrlRow.addView(TextView(this).apply {
            text = "跳跃 (二段跳)"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(navBg)
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { gameView.jump() }
        })
        ctrlRow.addView(TextView(this).apply {
            text = "冲刺 💨"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(cardBg)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(accent)
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { gameView.dash() }
        })
        ctrlRow.addView(TextView(this).apply {
            text = "↺"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(softPeachInk)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(softPeach)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { gameView.restart() }
        })
        headerCard.addView(ctrlRow)
        content.addView(headerCard)

        val totalStraw = prefs.totalCollectedStrawberries()
        val albumCard = makeCard()
        albumCard.addView(sectionTitle("🍓 草莓图鉴（$totalStraw / 36）· 登顶 ${prefs.summitClears} 次"))
        val albumBar = LinearLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(navBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(8)
            ).apply { bottomMargin = dp(8) }
        }
        val pct = (totalStraw / 36f).coerceIn(0.03f, 1f)
        albumBar.addView(View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(Color.parseColor("#E11D48"))
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, pct)
        })
        albumBar.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, (1f - pct).coerceAtLeast(0f))
        })
        albumCard.addView(albumBar)
        albumCard.addView(TextView(this).apply {
            text = "暖灯山脚 ${prefs.getChapterBestStrawberries(1)}/12  ·  绯云峭壁 ${prefs.getChapterBestStrawberries(2)}/12  ·  星辉山顶 ${prefs.getChapterBestStrawberries(3)}/12"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(muted)
        })
        content.addView(albumCard)

        // Phase 4: Cozy Mountain Cabin Camp + Ink Drop unlocks + Pixel Dialogue
        val campCard = makeCard()
        val campTitle = sectionTitle("🏕 暖夜山屋营地（💧 ${prefs.summitInkDrops} 墨滴 · 点画面换语录）")
        campCard.addView(campTitle)

        val quoteCfg = prefs.getMascotQuotesConfig()
        val allCampQuotes = buildList {
            add("再翻过前面那座绯云崖，我们就到山顶啦！")
            addAll(MascotQuotes.linesForMood(quoteCfg, MascotQuotes.Mood.JOY))
            addAll(MascotQuotes.linesForMood(quoteCfg, MascotQuotes.Mood.FUN))
            addAll(MascotQuotes.linesForMood(quoteCfg, MascotQuotes.Mood.SAD))
        }
        var quoteIdx = 0
        val campView = CampView(this).apply {
            unlockedIds = prefs.unlockedCampItems()
            evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            dialogueText = allCampQuotes[0]
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(175)
            ).apply { bottomMargin = dp(10) }
            setOnClickListener {
                quoteIdx = (quoteIdx + 1) % allCampQuotes.size
                dialogueText = allCampQuotes[quoteIdx]
            }
        }
        campCard.addView(campView)

        val decorGrid = GridLayout(this).apply {
            columnCount = 2
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        CampDecor.Item.values().forEach { item ->
            val owned = item.id in prefs.unlockedCampItems()
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(9), dp(11), dp(9))
                background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(if (owned) greenBg else navBg)
                    setStroke(dp(1), if (owned) greenInk else borderCol)
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                addView(TextView(this@MainActivity).apply {
                    text = if (owned) "${item.label} ✓" else "${item.label} · 💧${item.costInk}"
                    typeface = FontManager.bold(this@MainActivity)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(if (owned) greenInk else ink)
                })
                addView(TextView(this@MainActivity).apply {
                    text = item.desc
                    typeface = tf()
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(if (owned) greenInk else muted)
                })
                setOnClickListener {
                    val res = CampDecor.tryUnlock(item, prefs.summitInkDrops, prefs.unlockedCampItems())
                    if (res.success) {
                        prefs.summitInkDrops = res.remainingInk
                        prefs.saveUnlockedCampItems(res.unlocked)
                        Toast.makeText(this@MainActivity, "已点亮「${item.label}」！", Toast.LENGTH_SHORT).show()
                        buildUi()
                    } else if (item.id !in prefs.unlockedCampItems()) {
                        Toast.makeText(this@MainActivity, "墨滴不足哦，多打字或摘草莓攒一攒~", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            decorGrid.addView(tile)
        }
        campCard.addView(decorGrid)
        content.addView(campCard)
    }

    private fun buildPhrasesTab(content: LinearLayout) {
        val phraseCard = makeCard()
        phraseCard.addView(sectionTitle("常用短语（支持触发码：yx=邮箱）"))
        val phrasesInput = EditText(this).apply {
            setText(QuickPhrases.serializeEntries(QuickPhrases.parseEntries(prefs.quickPhrasesRaw)))
            hint = "每行一条，支持触发码：\nyx=hello@example.com\ndz=北京市朝阳区xx路"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(ink)
            setHintTextColor(muted)
            minLines = 6
            maxLines = 12
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(bgPage)
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        phraseCard.addView(phrasesInput)

        val phraseBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        phraseBtnRow.addView(TextView(this).apply {
            text = "恢复默认"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(muted)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(navBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            setOnClickListener {
                val def = QuickPhrases.serialize(QuickPhrases.DEFAULTS)
                phrasesInput.setText(def)
                prefs.quickPhrasesRaw = def
                Toast.makeText(this@MainActivity, "已恢复默认常用短语", Toast.LENGTH_SHORT).show()
            }
        })
        phraseBtnRow.addView(TextView(this).apply {
            text = "保存短语"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(cardBg)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(accent)
            }
            setOnClickListener {
                val entries = QuickPhrases.parseEntries(phrasesInput.text?.toString())
                val serialized = QuickPhrases.serializeEntries(entries)
                prefs.quickPhrasesRaw = serialized
                phrasesInput.setText(serialized)
                Toast.makeText(this@MainActivity, "已保存 ${entries.size} 条常用短语", Toast.LENGTH_SHORT).show()
            }
        })
        phraseCard.addView(phraseBtnRow)
        content.addView(phraseCard)
    }

    private fun buildQuotesTab(content: LinearLayout) {
        val timingCard = makeCard()
        timingCard.addView(sectionTitle("气泡时机与触发开关"))
        timingCard.addView(
            makeOptionGroup(
                "弹出间隔时间",
                listOf(
                    "5" to "5 秒",
                    "10" to "10 秒",
                    "20" to "20 秒",
                    "0" to "关闭"
                ),
                prefs.mascotQuoteIntervalSec.toString()
            ) { v ->
                prefs.mascotQuoteIntervalSec = v.toIntOrNull() ?: MascotQuotes.DEFAULT_INTERVAL_SECONDS
                buildUi()
            }
        )
        timingCard.addView(divider())
        timingCard.addView(makeSwitchRow("闲置问候与撒娇", "收起且无输入时周期性弹出气泡", prefs.mascotIdleGreeting) {
            prefs.mascotIdleGreeting = it
        })
        timingCard.addView(divider())
        timingCard.addView(makeSwitchRow("拖动与撞墙吐槽", "按住吉祥物甩动或撞边时显示情绪台词", prefs.mascotDragQuotes) {
            prefs.mascotDragQuotes = it
        })
        content.addView(timingCard)

        val careCard = makeCard()
        careCard.addView(sectionTitle("温柔提醒 & 生日"))
        careCard.addView(
            makeSwitchRow(
                "开启温柔提醒",
                "熬夜、久打喝水、换季问候与生日当天轻声提醒",
                prefs.careRemindersEnabled
            ) { checked ->
                prefs.careRemindersEnabled = checked
            }
        )
        careCard.addView(divider())
        careCard.addView(TextView(this).apply {
            text = "我的生日（MM-DD，仅本地保存）"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(ink)
            setPadding(0, dp(10), 0, dp(6))
        })
        val bdayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val bdayEt = EditText(this).apply {
            setText(prefs.careBirthdayMmDd)
            hint = "如 08-15"
            typeface = tf()
            isSingleLine = true
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(ink)
            setHintTextColor(muted)
            setPadding(dp(11), dp(8), dp(11), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(bgPage)
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        bdayRow.addView(bdayEt)
        bdayRow.addView(TextView(this).apply {
            text = "清除"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(muted)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(navBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            setOnClickListener {
                prefs.careBirthdayMmDd = ""
                bdayEt.setText("")
                Toast.makeText(this@MainActivity, "已清除生日提醒", Toast.LENGTH_SHORT).show()
            }
        })
        bdayRow.addView(TextView(this).apply {
            text = "保存"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(cardBg)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(accent)
            }
            setOnClickListener {
                val raw = bdayEt.text?.toString().orEmpty().trim()
                if (raw.isEmpty()) {
                    prefs.careBirthdayMmDd = ""
                    Toast.makeText(this@MainActivity, "已清除生日提醒", Toast.LENGTH_SHORT).show()
                } else {
                    val norm = CareReminder.normalizeBirthday(raw)
                    if (norm.isEmpty()) {
                        Toast.makeText(this@MainActivity, "请输入 MM-DD 格式（如 08-15）", Toast.LENGTH_SHORT).show()
                    } else {
                        prefs.careBirthdayMmDd = norm
                        bdayEt.setText(norm)
                        Toast.makeText(this@MainActivity, "已保存生日：$norm", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })
        careCard.addView(bdayRow)
        content.addView(careCard)

        val quotesCard = makeCard()
        quotesCard.addView(sectionTitle("喜 / 怒 / 哀 / 乐 自定义语录（每行一条）"))

        fun makeMoodInput(label: String, initial: String): EditText {
            quotesCard.addView(TextView(this).apply {
                text = label
                typeface = FontManager.bold(this@MainActivity)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(softPeachInk)
                setPadding(0, dp(6), 0, dp(4))
            })
            val et = EditText(this).apply {
                setText(initial)
                typeface = tf()
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(ink)
                setHintTextColor(muted)
                minLines = 2
                maxLines = 4
                gravity = Gravity.TOP or Gravity.START
                setPadding(dp(11), dp(8), dp(11), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(bgPage)
                    setStroke(dp(1), borderCol)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            quotesCard.addView(et)
            return et
        }

        val joyEt = makeMoodInput("喜（上屏 / 欢呼）", prefs.mascotQuotesJoyRaw)
        val angryEt = makeMoodInput("怒（被猛甩 / 撞墙）", prefs.mascotQuotesAngryRaw)
        val sadEt = makeMoodInput("哀（删字 / 冷落）", prefs.mascotQuotesSadRaw)
        val funEt = makeMoodInput("乐（闲置撒娇 / 滑翔）", prefs.mascotQuotesFunRaw)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(8), 0, 0)
        }
        btnRow.addView(TextView(this).apply {
            text = "恢复默认"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(muted)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(navBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            setOnClickListener {
                prefs.mascotQuotesJoyRaw = MascotQuotes.serializeLines(MascotQuotes.DEFAULT_JOY)
                prefs.mascotQuotesAngryRaw = MascotQuotes.serializeLines(MascotQuotes.DEFAULT_ANGRY)
                prefs.mascotQuotesSadRaw = MascotQuotes.serializeLines(MascotQuotes.DEFAULT_SAD)
                prefs.mascotQuotesFunRaw = MascotQuotes.serializeLines(MascotQuotes.DEFAULT_FUN)
                joyEt.setText(prefs.mascotQuotesJoyRaw)
                angryEt.setText(prefs.mascotQuotesAngryRaw)
                sadEt.setText(prefs.mascotQuotesSadRaw)
                funEt.setText(prefs.mascotQuotesFunRaw)
                Toast.makeText(this@MainActivity, "已恢复默认情绪语录", Toast.LENGTH_SHORT).show()
            }
        })
        btnRow.addView(TextView(this).apply {
            text = "保存语录"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(cardBg)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(accent)
            }
            setOnClickListener {
                prefs.mascotQuotesJoyRaw = MascotQuotes.serializeLines(
                    MascotQuotes.parseLines(joyEt.text?.toString(), MascotQuotes.DEFAULT_JOY)
                )
                prefs.mascotQuotesAngryRaw = MascotQuotes.serializeLines(
                    MascotQuotes.parseLines(angryEt.text?.toString(), MascotQuotes.DEFAULT_ANGRY)
                )
                prefs.mascotQuotesSadRaw = MascotQuotes.serializeLines(
                    MascotQuotes.parseLines(sadEt.text?.toString(), MascotQuotes.DEFAULT_SAD)
                )
                prefs.mascotQuotesFunRaw = MascotQuotes.serializeLines(
                    MascotQuotes.parseLines(funEt.text?.toString(), MascotQuotes.DEFAULT_FUN)
                )
                Toast.makeText(this@MainActivity, "已保存吉祥物情绪语录", Toast.LENGTH_SHORT).show()
            }
        })
        quotesCard.addView(btnRow)
        content.addView(quotesCard)
    }

    private fun buildDictTab(content: LinearLayout) {
        val miscCard = makeCard()
        miscCard.addView(sectionTitle("反馈与词库"))
        miscCard.addView(makeSwitchRow("按键震动", "轻按按键时提供短促触感反馈", prefs.vibrate) { checked ->
            prefs.vibrate = checked
        })
        miscCard.addView(divider())
        miscCard.addView(makeSwitchRow("系统按键声", "仅当「外观 → 按键音色」设为安静时生效", prefs.sound) { checked ->
            prefs.sound = checked
        })
        miscCard.addView(divider())

        val dictLabel = if (prefs.dictEntryCount > 0) "${prefs.dictEntryCount}" else "20 万+"
        val clearRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(4))
        }
        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        infoCol.addView(TextView(this).apply {
            text = "离线词频记忆"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(ink)
        })
        userCountText = TextView(this).apply {
            text = "内置 $dictLabel 条词条 · 已记忆 ${prefs.userWordCount()} 个常用词"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(muted)
        }
        infoCol.addView(userCountText)
        clearRow.addView(infoCol)

        clearRow.addView(TextView(this).apply {
            text = "清空记忆"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(softPeachInk)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(softPeach)
            }
            setOnClickListener {
                prefs.clearUserFreq()
                userCountText.text = "内置 $dictLabel 条词条 · 已记忆 0 个常用词"
                Toast.makeText(this@MainActivity, "已清空个人词频记忆", Toast.LENGTH_SHORT).show()
            }
        })
        miscCard.addView(clearRow)
        content.addView(miscCard)
    }

    private fun buildUpdateTab(content: LinearLayout, ver: AppUpdater.InstalledVersion) {
        val updateCard = makeCard().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(22), dp(20), dp(20))
        }
        val badgeBox = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(navBg)
            }
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(54)).apply {
                bottomMargin = dp(12)
            }
        }
        badgeBox.addView(MascotView(this).apply {
            evolutionLevel = MascotPet.stageForXp(prefs.mascotXp).level
            setBackdropColor(navBg)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(42))
            setOnClickListener { triggerHappy(withFirework = true, bigFirework = false) }
        })
        updateCard.addView(badgeBox)

        updateCard.addView(TextView(this).apply {
            text = "山快输入法 v${ver.versionName}"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTextColor(ink)
            gravity = Gravity.CENTER
        })
        updateCard.addView(TextView(this).apply {
            text = "内部版本号 ${ver.versionCode}\n通过 GitHub Releases + SHA-256 校验安全更新"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(muted)
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(6), 0, dp(16))
        })

        updateCard.addView(TextView(this).apply {
            text = "立即检查更新"
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTextColor(cardBg)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(accent)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { onCheckUpdateClicked() }
        })
        content.addView(updateCard)

        val footer = TextView(this).apply {
            text = "字体遵循 SIL OFL 1.1 开源许可\nShantell Sans × ZCOOL KuaiLe 衍生合并版\n词库来自 rime-ice 开源简体词表（打字过程完全离线）"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(muted)
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, dp(6), 0, 0)
        }
        content.addView(footer)
    }

    private fun themeLabel(mode: String): String = when (mode) {
        Prefs.THEME_AMBIENT -> "晨昏光线"
        Prefs.THEME_DARK -> "深色黑板"
        Prefs.THEME_LIGHT -> "浅色白板"
        Prefs.THEME_PAPER -> "晨间米纸"
        Prefs.THEME_SAGE -> "护眼松烟"
        else -> "跟随系统"
    }

    private fun updateImeStatus() {
        val enabled = isImeEnabled()
        val selected = isImeSelected()
        statusEnableBadge?.apply {
            text = if (enabled) "已启用 ✓" else "去启用"
            setTextColor(if (enabled) greenInk else cardBg)
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(if (enabled) greenBg else accent)
            }
        }
        statusSelectBadge?.apply {
            text = if (selected) "使用中 ✓" else "去切换"
            setTextColor(if (selected) greenInk else cardBg)
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(if (selected) greenBg else accent)
            }
        }
    }

    private fun makeStatusPill(label: String, ok: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(if (ok) greenInk else cardBg)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(if (ok) greenBg else accent)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            setOnClickListener { onClick() }
        }
    }

    private fun makeQuickTile(title: String, desc: String, highlight: Boolean, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(if (highlight) softPeach else cardBg)
                setStroke(dp(1), if (highlight) Color.parseColor("#E9BFA4") else borderCol)
            }
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            addView(TextView(this@MainActivity).apply {
                text = title
                typeface = FontManager.bold(this@MainActivity)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(if (highlight) softPeachInk else ink)
            })
            addView(TextView(this@MainActivity).apply {
                text = desc
                typeface = tf()
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(if (highlight) Color.parseColor("#B45309") else muted)
                setPadding(0, dp(3), 0, 0)
            })
            setOnClickListener { onClick() }
        }
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(cardBg)
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }
    }

    private fun sectionTitle(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTextColor(ink)
            setPadding(0, 0, 0, dp(8))
        }
    }

    private fun makeSwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(TextView(this).apply {
            text = title
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(ink)
        })
        col.addView(TextView(this).apply {
            text = desc
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(muted)
        })
        row.addView(col)

        row.addView(Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        })
        return row
    }

    private fun makeOptionGroup(
        title: String,
        options: List<Pair<String, String>>,
        current: String,
        onSelect: (String) -> Unit
    ): LinearLayout {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        wrap.addView(TextView(this).apply {
            text = title
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(ink)
            setPadding(0, 0, 0, dp(8))
        })
        val rows = options.chunked(3)
        rows.forEachIndexed { rIdx, chunk ->
            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { if (rIdx > 0) topMargin = dp(6) }
            }
            chunk.forEach { (key, label) ->
                val selected = key == current
                bar.addView(TextView(this).apply {
                    text = label
                    typeface = if (selected) FontManager.bold(this@MainActivity) else tf()
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTextColor(if (selected) softPeachInk else ink)
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(9), dp(8), dp(9))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(if (selected) softPeach else navBg)
                        if (selected) setStroke(dp(1.5f), accent)
                    }
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        if (!selected) onSelect(key)
                    }
                })
            }
            if (chunk.size < 3) {
                repeat(3 - chunk.size) {
                    bar.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply { marginEnd = dp(6) }
                    })
                }
            }
            wrap.addView(bar)
        }
        return wrap
    }

    private fun onCheckUpdateClicked() {
        Toast.makeText(this, "正在检查更新…", Toast.LENGTH_SHORT).show()
        updater.checkForUpdate { result ->
            if (isFinishing || isDestroyed) return@checkForUpdate
            when (result) {
                is UpdateCheckResult.UpToDate -> {
                    Toast.makeText(
                        this,
                        "已是最新版本（v${result.latestVersionName}）",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is UpdateCheckResult.Error -> {
                    AlertDialog.Builder(this)
                        .setTitle("检查更新")
                        .setMessage(result.message)
                        .setPositiveButton("知道了", null)
                        .show()
                }
                is UpdateCheckResult.Available -> {
                    showUpdateAvailableDialog(result.info)
                }
            }
        }
    }

    private fun showUpdateAvailableDialog(info: UpdateInfo) {
        val msg = buildString {
            append("发现新版本：v${info.versionName}（build ${info.versionCode}）\n")
            if (info.changelog.isNotBlank()) {
                append("\n更新内容：\n")
                append(info.changelog)
            }
            append("\n\n更新将直接覆盖安装，保留所有设置和词频记忆。")
        }
        val builder = AlertDialog.Builder(this)
            .setTitle("有新版本可用")
            .setMessage(msg)
            .setPositiveButton("立即下载更新") { _, _ ->
                startDownloadUpdate(info)
            }
        if (!info.forceUpdate) {
            builder.setNegativeButton("稍后再说", null)
        } else {
            builder.setCancelable(false)
        }
        builder.show()
    }

    private fun startDownloadUpdate(info: UpdateInfo) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(12))
        }
        val statusTv = TextView(this).apply {
            text = "正在下载安装包… 0%"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(ink)
            setPadding(0, 0, 0, dp(10))
        }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        container.addView(statusTv)
        container.addView(bar)

        val dialog = AlertDialog.Builder(this)
            .setTitle("正在下载 v${info.versionName}")
            .setView(container)
            .setCancelable(false)
            .create()
        dialog.show()

        updater.downloadAndVerify(
            info = info,
            onProgress = { pct ->
                if (!isFinishing && !isDestroyed) {
                    bar.progress = pct
                    statusTv.text = "正在下载安装包… $pct%"
                }
            },
            onComplete = { res ->
                if (!isFinishing && !isDestroyed) {
                    dialog.dismiss()
                    res.onSuccess { apkFile ->
                        val launched = updater.launchInstaller(this, apkFile)
                        if (!launched) {
                            pendingInstallApk = apkFile
                            Toast.makeText(
                                this,
                                "请先开启「允许安装未知应用」，返回后自动继续安装",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }.onFailure { err ->
                        AlertDialog.Builder(this)
                            .setTitle("暂时没下好")
                            .setMessage("先歇一会儿，${err.message ?: "网络有点慢，稍后再试也不迟"}")
                            .setPositiveButton("好", null)
                            .show()
                    }
                }
            }
        )
    }

    private fun divider(): View = View(this).apply {
        setBackgroundColor(borderCol)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    }
}
