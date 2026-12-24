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
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.shankuai.ime.core.QuickPhrases
import com.shankuai.ime.core.UpdateCheckResult
import com.shankuai.ime.core.UpdateInfo
import com.shankuai.ime.updater.AppUpdater
import java.io.File

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var updater: AppUpdater
    private lateinit var rootScroll: ScrollView
    private lateinit var statusEnableBadge: TextView
    private lateinit var statusSelectBadge: TextView
    private lateinit var trialInput: EditText
    private lateinit var userCountText: TextView
    private var pendingInstallApk: File? = null

    private val bgPage = Color.parseColor("#F6F7FB")
    private val cardBg = Color.parseColor("#FFFFFF")
    private val borderCol = Color.parseColor("#E2E8F0")
    private val ink = Color.parseColor("#18181B")
    private val muted = Color.parseColor("#64748B")
    private val blue = Color.parseColor("#2563EB")
    private val greenBg = Color.parseColor("#DCFCE7")
    private val greenInk = Color.parseColor("#166534")
    private val softBlue = Color.parseColor("#EFF6FF")

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun tf(): Typeface = FontManager.current(this, prefs.isBold)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        updater = AppUpdater(this)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        updateImeStatus()
        // If user just returned from granting "Install unknown apps", continue installing
        pendingInstallApk?.let { apk ->
            if (apk.exists() && updater.launchInstaller(this, apk)) {
                pendingInstallApk = null
            }
        }
    }

    private fun buildUi() {
        val prevTrialText = if (::trialInput.isInitialized) trialInput.text?.toString().orEmpty() else ""
        val prevSelStart = if (::trialInput.isInitialized) trialInput.selectionStart.coerceAtLeast(0) else 0
        val prevSelEnd = if (::trialInput.isInitialized) trialInput.selectionEnd.coerceAtLeast(0) else 0
        val prevScrollY = if (::rootScroll.isInitialized) rootScroll.scrollY else 0

        rootScroll = ScrollView(this).apply {
            setBackgroundColor(bgPage)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(36))
        }

        // Header
        val title = TextView(this).apply {
            text = "山快输入法"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            setTextColor(ink)
        }
        val subtitle = TextView(this).apply {
            text = "默认内置 00 山快手写体（Shantell Sans + 站酷快乐体）"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(18))
        }
        content.addView(title)
        content.addView(subtitle)

        // Step 1 & Step 2 Onboarding Card
        val setupCard = makeCard()
        setupCard.addView(sectionTitle("两步快速启用"))

        val step1Row = makeActionRow(
            title = "1. 启用「山快输入法」",
            desc = "在系统输入法设置里打开开关",
            btnLabel = "去启用"
        ) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        statusEnableBadge = step1Row.tag as TextView
        setupCard.addView(step1Row)

        setupCard.addView(divider())

        val step2Row = makeActionRow(
            title = "2. 切换为当前输入法",
            desc = "在弹出列表中选择「山快输入法」",
            btnLabel = "去切换"
        ) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
        statusSelectBadge = step2Row.tag as TextView
        setupCard.addView(step2Row)
        content.addView(setupCard)

        // Live trial box
        val testCard = makeCard()
        testCard.addView(sectionTitle("试打体验区（实时预览字体）"))
        trialInput = EditText(this).apply {
            hint = "点这里试试输入：nihao 山快手写体 hello!"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTextColor(ink)
            setHintTextColor(Color.parseColor("#94A3B8"))
            minHeight = dp(88)
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(softBlue)
                setStroke(dp(1.5f), Color.parseColor("#BFDBFE"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        testCard.addView(trialInput)
        content.addView(testCard)

        // Appearance & font settings card
        val styleCard = makeCard()
        styleCard.addView(sectionTitle("字体与外观"))

        styleCard.addView(makeSwitchRow("默认粗体（B）", "切换到真·矢量外扩加粗版", prefs.isBold) { checked ->
            prefs.isBold = checked
            buildUi()
            updateImeStatus()
        })
        styleCard.addView(divider())

        styleCard.addView(makeOptionGroup(
            "键盘主题",
            listOf(
                Prefs.THEME_SYSTEM to "跟随系统",
                Prefs.THEME_LIGHT to "浅色白板",
                Prefs.THEME_DARK to "深色黑板",
                Prefs.THEME_PAPER to "晨间米纸",
                Prefs.THEME_SAGE to "护眼松烟"
            ),
            prefs.themeMode
        ) { selected ->
            prefs.themeMode = selected
            buildUi()
            updateImeStatus()
        })
        styleCard.addView(divider())

        styleCard.addView(makeOptionGroup(
            "键盘高度",
            listOf(
                Prefs.HEIGHT_COMPACT to "紧凑",
                Prefs.HEIGHT_NORMAL to "标准",
                Prefs.HEIGHT_TALL to "加高"
            ),
            prefs.heightMode
        ) { selected ->
            prefs.heightMode = selected
            buildUi()
            updateImeStatus()
        })
        styleCard.addView(divider())

        styleCard.addView(makeSwitchRow("按键数字角标", "字母键右上角显示 1-0 / 符号提示", prefs.showHintDigits) { checked ->
            prefs.showHintDigits = checked
        })
        content.addView(styleCard)

        // Feedback & dictionary card
        val miscCard = makeCard()
        miscCard.addView(sectionTitle("反馈与词库"))

        miscCard.addView(makeSwitchRow("按键震动", "轻按按键时提供短促触感反馈", prefs.vibrate) { checked ->
            prefs.vibrate = checked
        })
        miscCard.addView(divider())

        miscCard.addView(makeSwitchRow("按键音效", "按键盘时播放系统按键声", prefs.sound) { checked ->
            prefs.sound = checked
        })
        miscCard.addView(divider())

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
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(ink)
        })
        val dictLabel = String.format("%,d", prefs.dictEntryCount)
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
            setTextColor(Color.parseColor("#DC2626"))
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#FEE2E2"))
            }
            setOnClickListener {
                prefs.clearUserFreq()
                userCountText.text = "内置 $dictLabel 条词条 · 已记忆 0 个常用词"
                Toast.makeText(this@MainActivity, "已清空个人词频记忆", Toast.LENGTH_SHORT).show()
            }
        })
        miscCard.addView(clearRow)
        content.addView(miscCard)

        // Quick Phrases Editor Card
        val phraseCard = makeCard()
        phraseCard.addView(sectionTitle("常用短语（支持触发码：yx=邮箱）"))
        val phrasesInput = EditText(this).apply {
            setText(QuickPhrases.serializeEntries(QuickPhrases.parseEntries(prefs.quickPhrasesRaw)))
            hint = "每行一条，支持触发码：\nyx=hello@example.com\ndz=北京市朝阳区xx路"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(ink)
            setHintTextColor(Color.parseColor("#94A3B8"))
            minLines = 4
            maxLines = 8
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(softBlue)
                setStroke(dp(1), Color.parseColor("#BFDBFE"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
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
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#EEF2F7"))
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
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(blue)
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

        // Version & In-App Update Card (GitHub Releases)
        val ver = updater.getInstalledVersion()
        val updateCard = makeCard()
        updateCard.addView(sectionTitle("版本与更新"))
        val updateRow = makeActionRow(
            title = "当前版本 v${ver.versionName}",
            desc = "内部版本号 ${ver.versionCode} · 仅点击时连接 GitHub 检查更新",
            btnLabel = "检查更新"
        ) {
            onCheckUpdateClicked()
        }
        updateCard.addView(updateRow)
        content.addView(updateCard)

        // Footer attribution
        val footer = TextView(this).apply {
            text = "字体遵循 SIL OFL 1.1 开源许可\nShantell Sans × ZCOOL KuaiLe 衍生合并版\n词库来自 rime-ice 开源简体词表（打字过程完全离线）"
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(muted)
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, dp(8), 0, 0)
        }
        content.addView(footer)

        rootScroll.addView(content)
        setContentView(rootScroll)

        if (prevTrialText.isNotEmpty()) {
            trialInput.setText(prevTrialText)
            val maxLen = prevTrialText.length
            trialInput.setSelection(prevSelStart.coerceAtMost(maxLen), prevSelEnd.coerceAtMost(maxLen))
        }
        if (prevScrollY > 0) {
            rootScroll.post { rootScroll.scrollTo(0, prevScrollY) }
        }
    }

    private fun updateImeStatus() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        val selected = defaultIme.startsWith("$packageName/")

        if (::statusEnableBadge.isInitialized) {
            statusEnableBadge.text = if (enabled) "已启用 ✓" else "去启用"
            statusEnableBadge.setTextColor(if (enabled) greenInk else Color.WHITE)
            statusEnableBadge.background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(if (enabled) greenBg else blue)
            }
        }
        if (::statusSelectBadge.isInitialized) {
            statusSelectBadge.text = if (selected) "使用中 ✓" else "去切换"
            statusSelectBadge.setTextColor(if (selected) greenInk else Color.WHITE)
            statusSelectBadge.background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(if (selected) greenBg else blue)
            }
        }
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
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
                bottomMargin = dp(14)
            }
        }
    }

    private fun sectionTitle(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            typeface = FontManager.bold(this@MainActivity)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(ink)
            setPadding(0, 0, 0, dp(8))
        }
    }

    private fun makeActionRow(title: String, desc: String, btnLabel: String, onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            setOnClickListener { onClick() }
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(TextView(this).apply {
            text = title
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(ink)
        })
        col.addView(TextView(this).apply {
            text = desc
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(muted)
        })
        row.addView(col)

        val badge = TextView(this).apply {
            text = btnLabel
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(7), dp(14), dp(7))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(blue)
            }
        }
        row.addView(badge)
        row.tag = badge
        return row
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
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(ink)
        })
        col.addView(TextView(this).apply {
            text = desc
            typeface = tf()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(muted)
        })
        row.addView(col)

        val sw = Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        }
        row.addView(sw)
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
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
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
                val chip = TextView(this).apply {
                    text = label
                    typeface = tf()
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setTextColor(if (selected) Color.WHITE else ink)
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(9), dp(8), dp(9))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(if (selected) blue else Color.parseColor("#EEF2F7"))
                    }
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        if (!selected) onSelect(key)
                    }
                }
                bar.addView(chip)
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
                            .setTitle("下载失败")
                            .setMessage(err.message ?: "未知错误")
                            .setPositiveButton("确定", null)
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
