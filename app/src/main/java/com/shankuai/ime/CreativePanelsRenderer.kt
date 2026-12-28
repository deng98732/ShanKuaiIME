package com.shankuai.ime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shankuai.ime.core.BreathHug
import com.shankuai.ime.core.DraftPad
import com.shankuai.ime.core.ExcerptPocket
import com.shankuai.ime.core.InputStateMachine
import com.shankuai.ime.core.OfflineStudyKit
import com.shankuai.ime.core.TextMagicWand
import com.shankuai.ime.core.TimeMailbox
import com.shankuai.ime.core.TypingReceipt
import com.shankuai.ime.core.WordTileBomb

/**
 * Modular renderer for ShanKuaiIME's creative mini-panels so KeyboardViewRenderer stays lean.
 * Strictly reads colors from [KeyboardTheme] (backed by ThemePalette) and uses stateful keycaps.
 */
class CreativePanelsRenderer(private val context: Context) {

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float): Int = (v * density).toInt()
    private fun dp(v: Int): Int = (v * density).toInt()

    interface BombCallbacks {
        fun getSession(): WordTileBomb.Session
        fun onToggleTile(index: Int)
        fun onSwapTileLeft(index: Int)
        fun onClearPicked()
        fun onCommitText(text: String)
        fun onClose()
        fun feedback()
    }

    interface DraftCallbacks {
        fun getSession(): DraftPad.Session
        fun onSelectSlot(slot: Int)
        fun onToggleCapture()
        fun onPasteClip()
        fun onClearSlot()
        fun onLaunch(wrapInBox: Boolean)
        fun onClose()
        fun feedback()
    }

    interface MagicCallbacks {
        fun getSourceText(): String
        fun lookupCharPinyin(ch: String): String?
        fun onCommitText(text: String)
        fun onClose()
        fun feedback()
    }

    interface ReceiptCallbacks {
        fun getSnapshot(): TypingReceipt.Snapshot
        fun getStamp(): String
        fun onSendReceipt(text: String)
        fun onClose()
        fun feedback()
    }

    interface MailboxCallbacks {
        fun getDueLetters(): List<TimeMailbox.Letter>
        fun getPendingCount(): Int
        fun getDraftOrClipSource(): String
        fun getFortune(): TimeMailbox.Fortune
        fun onSendTimeLetter(delayDays: Int)
        fun onOpenLetter(id: String)
        fun onDrawNextFortune()
        fun onCommitFortune(text: String)
        fun onClose()
        fun feedback()
    }

    interface ExcerptCallbacks {
        fun getItems(): List<ExcerptPocket.Item>
        fun getActiveTag(): String
        fun getSaveSourceText(): String
        fun getReviewItem(): ExcerptPocket.Item?
        fun onSelectTag(tag: String)
        fun onSaveFromSource()
        fun onNextReview()
        fun onInsertItem(text: String)
        fun onDeleteItem(id: String)
        fun onClose()
        fun feedback()
    }

    interface StudyCallbacks {
        fun getActiveTab(): InputStateMachine.StudyTab
        fun getOffset(): Int
        fun getClipQuery(): String
        fun onSelectTab(tab: InputStateMachine.StudyTab)
        fun onRotate()
        fun onInsert(text: String)
        fun onClose()
        fun feedback()
    }

    interface HugCallbacks {
        fun onComplete()
        fun onClose()
        fun feedback()
    }

    fun buildHugPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: HugCallbacks
    ): View {
        var quoteSeed = 0
        var activeAnim: ValueAnimator? = null

        val root = object : LinearLayout(context) {
            override fun onWindowVisibilityChanged(visibility: Int) {
                super.onWindowVisibilityChanged(visibility)
                if (visibility != View.VISIBLE) {
                    activeAnim?.cancel()
                    activeAnim = null
                }
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(10), dp(6), dp(10), dp(8))
        }

        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34))
        }
        val roundLabel = TextView(context).apply {
            text = "🤍 30 秒呼吸抱抱 · 准备好了吗"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(cfg.theme.accent)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        head.addView(roundLabel)
        head.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(head)

        val stage = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val circle = TextView(context).apply {
            text = "轻点开始"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(cfg.theme.bubbleText)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(cfg.theme.bubbleBg)
                setStroke(dp(3), cfg.theme.bubbleBorder)
            }
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                bottomMargin = dp(10)
            }
        }
        val quoteView = TextView(context).apply {
            text = BreathHug.pickQuote(quoteSeed)
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(cfg.theme.keyText)
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
        }

        fun startBreathing() {
            activeAnim?.cancel()
            val anim = ValueAnimator.ofFloat(0f, BreathHug.TOTAL_MS.toFloat()).apply {
                duration = BreathHug.TOTAL_MS
                interpolator = android.view.animation.LinearInterpolator()
                addUpdateListener { va ->
                    val st = BreathHug.sample((va.animatedValue as Float).toLong())
                    circle.scaleX = st.scale
                    circle.scaleY = st.scale
                    circle.text = st.label
                    roundLabel.text = if (st.isComplete) {
                        "🤍 抱抱完成 · 感觉好一点了吗"
                    } else {
                        "🤍 第 ${st.round}/${BreathHug.TOTAL_ROUNDS} 轮 · ${st.label}"
                    }
                }
                addListener(object : AnimatorListenerAdapter() {
                    private var canceled = false
                    override fun onAnimationCancel(animation: Animator) { canceled = true }
                    override fun onAnimationEnd(animation: Animator) {
                        if (!canceled) cb.onComplete()
                    }
                })
            }
            activeAnim = anim
            anim.start()
        }

        circle.setOnClickListener {
            cb.feedback()
            startBreathing()
        }

        stage.addView(circle)
        stage.addView(quoteView)
        root.addView(stage)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
        }
        fun hugBtn(label: String, weight: Float, accent: Boolean, onClick: () -> Unit): TextView =
            TextView(context).apply {
                text = label
                typeface = if (accent) cfg.boldTypeface else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(if (accent) cfg.theme.accentText else cfg.theme.keyText)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = statefulKeycap(
                    if (accent) cfg.theme.accent else cfg.theme.keyFuncBg,
                    if (accent) cfg.theme.accentPressed else cfg.theme.keyFuncPressed,
                    if (accent) cfg.theme.accentLip else cfg.theme.keyFuncLip,
                    8f
                )
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                    marginEnd = dp(5)
                }
                setOnClickListener { cb.feedback(); onClick() }
            }
        btnRow.addView(hugBtn("换一句安慰话", 1f, accent = false) {
            quoteSeed++
            quoteView.text = BreathHug.pickQuote(quoteSeed)
        })
        btnRow.addView(hugBtn("开始 / 重来", 1.2f, accent = true) { startBreathing() })
        root.addView(btnRow)

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                activeAnim?.cancel()
                activeAnim = null
            }
        })
        return root
    }

    fun buildStudyKitPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: StudyCallbacks
    ): View {
        val tab = cb.getActiveTab()
        val offset = cb.getOffset()
        val clipQ = cb.getClipQuery()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(6)
            }
        }
        listOf(
            InputStateMachine.StudyTab.DICT to "查词",
            InputStateMachine.StudyTab.IDIOM to "成语",
            InputStateMachine.StudyTab.POEM to "诗句金句"
        ).forEach { (t, label) ->
            head.addView(chip(label, active = tab == t, cfg = cfg) {
                cb.feedback()
                cb.onSelectTab(t)
            })
        }
        head.addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        head.addView(chip("换一组", active = false, cfg = cfg) {
            cb.feedback()
            cb.onRotate()
        })
        head.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(head)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        fun addStudyCard(title: String, body: String, insertText: String) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(8), dp(11), dp(9))
                background = statefulKeycap(cfg.theme.keyBg, cfg.theme.keyBgPressed, cfg.theme.keyLip, 9f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6)
                }
                setOnClickListener {
                    cb.feedback()
                    cb.onInsert(insertText)
                }
            }
            card.addView(TextView(context).apply {
                text = title
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(cfg.theme.accent)
                setPadding(0, 0, 0, dp(2))
            })
            card.addView(TextView(context).apply {
                text = body
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(cfg.theme.keyText)
            })
            list.addView(card)
        }

        when (tab) {
            InputStateMachine.StudyTab.DICT -> {
                val isAsciiWord = clipQ.isNotEmpty() && clipQ.all { it in 'a'..'z' || it in 'A'..'Z' }
                val directMatches = if (isAsciiWord) OfflineStudyKit.lookupEnglish(clipQ, limit = 6) else emptyList()
                val matches = if (directMatches.isNotEmpty()) {
                    directMatches
                } else {
                    if (isAsciiWord) {
                        list.addView(TextView(context).apply {
                            text = "小词典暂未收录「$clipQ」，先看看推荐词："
                            typeface = cfg.typeface
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                            setTextColor(cfg.theme.mutedText)
                            setPadding(dp(4), 0, dp(4), dp(6))
                        })
                    }
                    val start = ((offset % OfflineStudyKit.EN_DICT.size) + OfflineStudyKit.EN_DICT.size) % OfflineStudyKit.EN_DICT.size
                    List(6) { i -> OfflineStudyKit.EN_DICT[(start + i) % OfflineStudyKit.EN_DICT.size] }
                }
                matches.forEach { e ->
                    addStudyCard("${e.word}  ${e.pos}", e.meaning, "${e.word}（${e.meaning}）")
                }
            }
            InputStateMachine.StudyTab.IDIOM -> {
                val start = ((offset % OfflineStudyKit.IDIOMS.size) + OfflineStudyKit.IDIOMS.size) % OfflineStudyKit.IDIOMS.size
                List(6) { i -> OfflineStudyKit.IDIOMS[(start + i) % OfflineStudyKit.IDIOMS.size] }.forEach { e ->
                    addStudyCard("${e.idiom}  [${e.pinyin}]", e.meaning, e.idiom)
                }
            }
            InputStateMachine.StudyTab.POEM -> {
                OfflineStudyKit.pickPoems(offset, 3).forEach { p ->
                    addStudyCard("古诗 · ${p.author}", p.text, p.text)
                }
                OfflineStudyKit.pickQuotes(offset, 3).forEach { q ->
                    addStudyCard("金句 · ${q.author}", q.text, q.text)
                }
            }
        }
        scroll.addView(list)
        root.addView(scroll)
        return root
    }

    fun buildExcerptPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: ExcerptCallbacks
    ): View {
        val activeTag = cb.getActiveTag()
        val allItems = cb.getItems()
        val visible = ExcerptPocket.filterByTag(allItems, activeTag)
        val review = cb.getReviewItem()
        val saveSrc = cb.getSaveSourceText()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        // Top filter row + close
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(6)
            }
        }
        val tagScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        val tagInner = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ExcerptPocket.FILTER_TAGS.forEach { t ->
            tagInner.addView(chip(t, active = t == activeTag, cfg = cfg) {
                cb.feedback()
                cb.onSelectTag(t)
            })
        }
        tagScroll.addView(tagInner)
        head.addView(tagScroll)
        head.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(head)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        // Optional daily review card
        if (review != null) {
            val revCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(8), dp(11), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(cfg.theme.bubbleBg)
                    setStroke(dp(1.5f), cfg.theme.bubbleBorder)
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6)
                }
                setOnClickListener {
                    cb.feedback()
                    cb.onInsertItem(review.text)
                }
            }
            revCard.addView(TextView(context).apply {
                text = "📖 重温 · ${review.tag}（点卡片填入）"
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(cfg.theme.bubbleBorder)
                setPadding(0, 0, 0, dp(2))
            })
            revCard.addView(TextView(context).apply {
                text = review.text
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(cfg.theme.bubbleText)
            })
            list.addView(revCard)
        }

        if (visible.isEmpty()) {
            list.addView(TextView(context).apply {
                text = "这个标签下还没有摘抄，复制一句好话/生词点下面「+ 收藏」吧！"
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(cfg.theme.mutedText)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(16), dp(10), dp(16))
            })
        } else {
            visible.forEach { item ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(8), dp(8), dp(10))
                    background = statefulKeycap(cfg.theme.keyBg, cfg.theme.keyBgPressed, cfg.theme.keyLip, 9f)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(6)
                    }
                    setOnClickListener {
                        cb.feedback()
                        cb.onInsertItem(item.text)
                    }
                }
                row.addView(TextView(context).apply {
                    text = item.tag
                    typeface = cfg.boldTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(cfg.theme.accent)
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(6).toFloat()
                        setColor(cfg.theme.accentSoftBg)
                    }
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = dp(6)
                    }
                })
                row.addView(TextView(context).apply {
                    text = item.text
                    typeface = cfg.typeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(cfg.theme.keyText)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (!item.id.startsWith("sample_")) {
                    row.addView(TextView(context).apply {
                        text = "✕"
                        typeface = cfg.typeface
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTextColor(cfg.theme.mutedText)
                        setPadding(dp(8), dp(2), dp(4), dp(2))
                        setOnClickListener {
                            cb.feedback()
                            cb.onDeleteItem(item.id)
                        }
                    })
                }
                list.addView(row)
            }
        }
        scroll.addView(list)
        root.addView(scroll)

        // Bottom quick actions
        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)).apply {
                topMargin = dp(4)
            }
        }
        fun exBtn(label: String, weight: Float, accent: Boolean, onClick: () -> Unit): TextView =
            TextView(context).apply {
                text = label
                typeface = if (accent) cfg.boldTypeface else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (accent) cfg.theme.accentText else cfg.theme.keyText)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = statefulKeycap(
                    if (accent) cfg.theme.accent else cfg.theme.keyFuncBg,
                    if (accent) cfg.theme.accentPressed else cfg.theme.keyFuncPressed,
                    if (accent) cfg.theme.accentLip else cfg.theme.keyFuncLip,
                    8f
                )
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener { cb.feedback(); onClick() }
            }
        val saveLabel = if (saveSrc.isEmpty()) "+ 收藏（先复制/写草稿）" else "+ 收藏到「${if (activeTag == ExcerptPocket.TAG_ALL) "好句" else activeTag}」"
        btnRow.addView(exBtn("换一条重温", 0.9f, accent = false) { cb.onNextReview() })
        btnRow.addView(exBtn(saveLabel, 1.6f, accent = true) { cb.onSaveFromSource() })
        root.addView(btnRow)
        return root
    }

    fun buildMailboxPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: MailboxCallbacks
    ): View {
        val due = cb.getDueLetters()
        val pending = cb.getPendingCount()
        val fortune = cb.getFortune()
        val src = cb.getDraftOrClipSource()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(6)
            }
        }
        head.addView(TextView(context).apply {
            text = "📮 时光信箱 · 待收 $pending 封"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(cfg.theme.accent)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        head.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(head)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        // Due letters section
        due.forEach { letter ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(cfg.theme.bubbleBg)
                    setStroke(dp(1.5f), cfg.theme.bubbleBorder)
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6)
                }
                setOnClickListener {
                    cb.feedback()
                    cb.onOpenLetter(letter.id)
                }
            }
            card.addView(TextView(context).apply {
                text = "✉️ 来自过去的你（点此收起已读）"
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(cfg.theme.bubbleBorder)
                setPadding(0, 0, 0, dp(3))
            })
            card.addView(TextView(context).apply {
                text = letter.body
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(cfg.theme.bubbleText)
            })
            body.addView(card)
        }

        // Daily fortune slip card
        val fortuneCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = statefulKeycap(cfg.theme.keyBg, cfg.theme.keyBgPressed, cfg.theme.keyLip, 10f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
            setOnClickListener {
                cb.feedback()
                cb.onCommitFortune("【${fortune.title}】${fortune.message}")
            }
        }
        fortuneCard.addView(TextView(context).apply {
            text = "🎋 今日像素签 · ${fortune.title}"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(cfg.theme.accent)
            setPadding(0, 0, 0, dp(2))
        })
        fortuneCard.addView(TextView(context).apply {
            text = "${fortune.message}（点卡片发送）"
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(cfg.theme.keyText)
        })
        body.addView(fortuneCard)

        // Source preview for sending a future letter
        body.addView(TextView(context).apply {
            text = if (src.isEmpty()) "先在「草稿」写一句话或复制一段文字，再点下面投递给未来~" else "待投递内容：${src.take(40)}${if (src.length > 40) "…" else ""}"
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(cfg.theme.mutedText)
            setPadding(dp(2), dp(2), dp(2), dp(4))
        })

        scroll.addView(body)
        root.addView(scroll)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)).apply {
                topMargin = dp(4)
            }
        }
        fun mailBtn(label: String, weight: Float, accent: Boolean = false, onClick: () -> Unit): TextView =
            TextView(context).apply {
                text = label
                typeface = if (accent) cfg.boldTypeface else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (accent) cfg.theme.accentText else cfg.theme.keyText)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = statefulKeycap(
                    if (accent) cfg.theme.accent else cfg.theme.keyFuncBg,
                    if (accent) cfg.theme.accentPressed else cfg.theme.keyFuncPressed,
                    if (accent) cfg.theme.accentLip else cfg.theme.keyFuncLip,
                    8f
                )
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener { cb.feedback(); onClick() }
            }
        btnRow.addView(mailBtn("换一签", 0.9f) { cb.onDrawNextFortune() })
        btnRow.addView(mailBtn("寄7天后", 1f, accent = true) { cb.onSendTimeLetter(7) })
        btnRow.addView(mailBtn("寄30天后", 1f, accent = true) { cb.onSendTimeLetter(30) })
        btnRow.addView(mailBtn("马上拆", 0.9f) { cb.onSendTimeLetter(0) })
        root.addView(btnRow)
        return root
    }

    fun buildReceiptPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: ReceiptCallbacks
    ): View {
        val snap = cb.getSnapshot()
        val stamp = cb.getStamp()
        val shareText = TypingReceipt.formatShareText(snap, stamp)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(4)
            }
        }
        head.addView(TextView(context).apply {
            text = "🧾 今日热敏像素小票"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(cfg.theme.accent)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        head.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(head)

        // Printer slot bar
        root.addView(View(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(cfg.theme.keyLip)
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)).apply {
                marginStart = dp(18)
                marginEnd = dp(18)
            }
        })

        val receiptScroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val receiptCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(10).toFloat(), dp(10).toFloat(), dp(10).toFloat(), dp(10).toFloat())
                setColor(cfg.theme.bubbleBg)
                setStroke(dp(1), cfg.theme.bubbleBorder)
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(24)
                marginEnd = dp(24)
            }
        }

        fun kv(label: String, value: String) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(3)
                }
            }
            row.addView(TextView(context).apply {
                text = label
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(cfg.theme.mutedText)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(context).apply {
                text = value
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(cfg.theme.bubbleText)
            })
            receiptCard.addView(row)
        }

        receiptCard.addView(TextView(context).apply {
            text = "* 山快热敏小票 * · ${snap.dayKey}"
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(cfg.theme.bubbleText)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(6))
        })
        kv("今日敲字", "${snap.charsTyped} 字")
        kv("最高手速", "${snap.maxBurstPerMin} 字/分")
        kv("退格反悔", "${snap.backspaceCount} 次")
        kv("最爱词语", snap.topWord.ifEmpty { "暂无" })
        kv("收获墨滴", "+${snap.inkEarned} 💧")
        receiptCard.addView(TextView(context).apply {
            text = "[ $stamp ]"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(cfg.theme.bubbleBorder)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1.5f), cfg.theme.bubbleBorder)
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(6)
            }
        })

        // Play subtle roll-out print animation
        receiptCard.translationY = -dp(26).toFloat()
        receiptCard.alpha = 0.2f
        receiptCard.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(380L)
            .start()

        receiptScroll.addView(receiptCard)
        root.addView(receiptScroll)

        root.addView(TextView(context).apply {
            text = "↑ 发送小票到聊天框"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(cfg.theme.accentText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = statefulKeycap(cfg.theme.accent, cfg.theme.accentPressed, cfg.theme.accentLip, 9f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply {
                topMargin = dp(6)
            }
            setOnClickListener {
                cb.feedback()
                cb.onSendReceipt(shareText)
            }
        })
        return root
    }

    fun buildMagicWandPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: MagicCallbacks
    ): View {
        val src = cb.getSourceText()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(6)
            }
        }
        head.addView(TextView(context).apply {
            text = "✨ 魔法棒（来源：${src.take(14)}${if (src.length > 14) "…" else ""}）"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(cfg.theme.accent)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        head.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(head)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        TextMagicWand.transformAll(src) { cb.lookupCharPinyin(it) }.forEach { res ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(8), dp(11), dp(10))
                background = statefulKeycap(cfg.theme.keyBg, cfg.theme.keyBgPressed, cfg.theme.keyLip, 9f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                setOnClickListener {
                    cb.feedback()
                    cb.onCommitText(res.output)
                }
            }
            card.addView(TextView(context).apply {
                text = res.transform.label
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(cfg.theme.mutedText)
                setPadding(0, 0, 0, dp(3))
            })
            card.addView(TextView(context).apply {
                text = res.output
                typeface = if (res.transform == TextMagicWand.Transform.BOX) Typeface.MONOSPACE else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(cfg.theme.keyText)
            })
            list.addView(card)
        }
        scroll.addView(list)
        root.addView(scroll)
        return root
    }

    fun buildDraftPadPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: DraftCallbacks
    ): View {
        val session = cb.getSession()
        val stats = session.stats()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        // Slots + close
        val slotRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(6)
            }
        }
        for (i in 0 until DraftPad.SLOT_COUNT) {
            val hasText = session.textOf(i).isNotEmpty()
            val label = if (hasText) "草稿${i + 1}•" else "草稿${i + 1}"
            slotRow.addView(chip(label, active = session.activeSlot == i, cfg = cfg) {
                cb.feedback()
                cb.onSelectSlot(i)
            })
        }
        slotRow.addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        slotRow.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(slotRow)

        // Sticky note card preview
        val noteCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(cfg.theme.bubbleBg)
                setStroke(dp(1), cfg.theme.bubbleBorder)
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                bottomMargin = dp(6)
            }
        }
        val meta = if (session.isCapturing) {
            "草稿模式已开启（打字先存这里）· ${stats.charCount} 字 / 约 ${stats.readSeconds} 秒"
        } else {
            "便利贴草稿纸 · ${stats.charCount} 字 / 约 ${stats.readSeconds} 秒读完"
        }
        noteCard.addView(TextView(context).apply {
            text = meta
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(cfg.theme.bubbleText)
            setPadding(0, 0, 0, dp(4))
        })
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val draftText = session.textOf()
        scroll.addView(TextView(context).apply {
            text = draftText.ifEmpty { "点下方「⌨ 写草稿」用正常拼音放心编辑，不会误触发送；改满意再点「🚀 整段发射」。" }
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(if (draftText.isEmpty()) cfg.theme.mutedText else cfg.theme.bubbleText)
        })
        noteCard.addView(scroll)
        root.addView(noteCard)

        // Utility buttons
        val utilRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)).apply {
                bottomMargin = dp(5)
            }
        }
        fun utilBtn(label: String, weight: Float, accent: Boolean = false, onClick: () -> Unit): TextView =
            TextView(context).apply {
                text = label
                typeface = if (accent) cfg.boldTypeface else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(if (accent) cfg.theme.accentText else cfg.theme.keyText)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = statefulKeycap(
                    if (accent) cfg.theme.accent else cfg.theme.keyFuncBg,
                    if (accent) cfg.theme.accentPressed else cfg.theme.keyFuncPressed,
                    if (accent) cfg.theme.accentLip else cfg.theme.keyFuncLip,
                    8f
                )
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener { cb.feedback(); onClick() }
            }
        utilRow.addView(utilBtn("粘贴进来", 1f) { cb.onPasteClip() })
        utilRow.addView(utilBtn("清空", 0.7f) { cb.onClearSlot() })
        utilRow.addView(utilBtn(if (session.isCapturing) "暂停草稿" else "⌨ 写草稿", 1.15f, accent = true) { cb.onToggleCapture() })
        root.addView(utilRow)

        val launchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40))
        }
        launchRow.addView(utilBtn("套框发射", 1f) { cb.onLaunch(wrapInBox = true) })
        launchRow.addView(utilBtn("🚀 整段发射", 1.8f, accent = true) { cb.onLaunch(wrapInBox = false) })
        root.addView(launchRow)
        return root
    }

    fun buildWordBombPanel(
        heightPx: Int,
        cfg: KeyboardViewRenderer.RenderConfig,
        cb: BombCallbacks
    ): View {
        val session = cb.getSession()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        // Top action strip
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(6)
            }
        }
        val assembled = session.assembledText()
        head.addView(TextView(context).apply {
            text = if (assembled.isEmpty()) "点选词块 · 长按左移排序" else assembled
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(if (assembled.isEmpty()) cfg.theme.mutedText else cfg.theme.accent)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        })
        head.addView(chip("清空", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClearPicked()
        })
        head.addView(chip("返回", active = false, cfg = cfg) {
            cb.feedback()
            cb.onClose()
        })
        root.addView(head)

        // Tiles grid (auto-wrapping rows)
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        if (session.tokens.isEmpty()) {
            wrap.addView(TextView(context).apply {
                text = "暂无可拆文本，先复制一句话再点「拆词」吧！"
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(cfg.theme.mutedText)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(28), dp(12), dp(28))
            })
        } else {
            val maxRowWidth = (context.resources.displayMetrics.widthPixels - dp(24)).coerceAtLeast(dp(260))
            var curRow = newTileRow()
            var usedW = 0
            session.tokens.forEachIndexed { idx, tok ->
                val rank = session.pickRankOf(idx)
                val label = if (rank > 0) "$rank·$tok" else tok
                val estW = dp(label.length * 14 + 26)
                if (usedW > 0 && usedW + estW > maxRowWidth) {
                    wrap.addView(curRow)
                    curRow = newTileRow()
                    usedW = 0
                }
                val isPicked = rank > 0
                val tile = TextView(context).apply {
                    text = label
                    typeface = if (isPicked) cfg.boldTypeface else cfg.typeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTextColor(if (isPicked) cfg.theme.accentText else cfg.theme.keyText)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    setPadding(dp(11), dp(7), dp(11), dp(9))
                    background = statefulKeycap(
                        normalFace = if (isPicked) cfg.theme.accent else cfg.theme.keyBg,
                        pressedFace = if (isPicked) cfg.theme.accentPressed else cfg.theme.keyBgPressed,
                        lipColor = if (isPicked) cfg.theme.accentLip else cfg.theme.keyLip,
                        radiusDp = 9f
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        cb.feedback()
                        cb.onToggleTile(idx)
                    }
                    setOnLongClickListener {
                        cb.feedback()
                        cb.onSwapTileLeft(idx)
                        true
                    }
                }
                curRow.addView(tile)
                usedW += estW + dp(6)
            }
            if (curRow.childCount > 0) wrap.addView(curRow)
        }
        scroll.addView(wrap)
        root.addView(scroll)

        // Commit strip
        val launchBtn = TextView(context).apply {
            text = if (assembled.isEmpty()) "↑ 全部填入" else "↑ 填入已选（${session.pickedOrder().size} 块）"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(cfg.theme.accentText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = statefulKeycap(cfg.theme.accent, cfg.theme.accentPressed, cfg.theme.accentLip, 9f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply {
                topMargin = dp(6)
            }
            setOnClickListener {
                val payload = session.commitPayload()
                if (payload.isNotEmpty()) {
                    cb.feedback()
                    cb.onCommitText(payload)
                }
            }
        }
        root.addView(launchBtn)
        return root
    }

    private fun newTileRow(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }
    }

    internal fun chip(
        label: String,
        active: Boolean,
        cfg: KeyboardViewRenderer.RenderConfig,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        typeface = cfg.typeface
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(if (active) cfg.theme.accentText else cfg.theme.keyText)
        gravity = Gravity.CENTER
        includeFontPadding = false
        setPadding(dp(10), dp(4), dp(10), dp(4))
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(if (active) cfg.theme.accent else cfg.theme.keyFuncBg)
        }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            dp(30)
        ).apply { marginEnd = dp(5) }
        setOnClickListener { onClick() }
    }

    internal fun statefulKeycap(
        normalFace: Int,
        pressedFace: Int,
        lipColor: Int,
        radiusDp: Float
    ): StateListDrawable {
        fun face(color: Int, pressed: Boolean): LayerDrawable {
            val lip = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(lipColor)
            }
            val top = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(color)
            }
            return LayerDrawable(arrayOf(lip, top)).apply {
                if (pressed) setLayerInset(1, 0, dp(2), 0, 0)
                else setLayerInset(1, 0, 0, 0, dp(2))
            }
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), face(pressedFace, true))
            addState(intArrayOf(), face(normalFace, false))
        }
    }

    internal fun horizontalChipRow(
        items: List<Pair<String, Boolean>>,
        cfg: KeyboardViewRenderer.RenderConfig,
        onTap: (Int) -> Unit
    ): View {
        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        val inner = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        items.forEachIndexed { idx, (label, active) ->
            inner.addView(chip(label, active, cfg) { onTap(idx) })
        }
        scroll.addView(inner)
        return scroll
    }
}
