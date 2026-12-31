package com.shankuai.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shankuai.ime.core.BackspaceSwipePolicy
import com.shankuai.ime.core.Candidate
import com.shankuai.ime.core.ClipboardHistory
import com.shankuai.ime.core.InputStateMachine
import com.shankuai.ime.core.QuickPhrases
import com.shankuai.ime.core.DraftPad
import com.shankuai.ime.core.ExcerptPocket
import com.shankuai.ime.core.GeekModePolicy
import com.shankuai.ime.core.RpgTextArt
import com.shankuai.ime.core.SmartClipSuggester
import com.shankuai.ime.core.SpaceCursorPolicy
import com.shankuai.ime.core.TimeMailbox
import com.shankuai.ime.core.ToneSticker
import com.shankuai.ime.core.TypingReceipt
import com.shankuai.ime.core.WordTileBomb

/**
 * Pure Android View renderer for the keyboard.
 * All state transitions, timer management, and InputConnection effects live in
 * [InputStateMachine] and [KeyboardController].
 */
class KeyboardViewRenderer(
    private val context: Context,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onLetterDown(view: View, lower: String, display: String, hint: String)
        fun onLetterUp(view: View, lower: String)
        fun onLetterCancel(view: View, lower: String)
        fun onLetterDetached(view: View, lower: String)
        fun onBackspaceDown(view: View)
        fun onBackspaceUp(view: View)
        fun onBackspaceSwipeLeft(view: View)
        fun onBackspaceDetached(view: View)
        fun onSymbolTap(sym: String)
        fun onSpaceTap()
        fun onSpaceLongPress()
        fun onSpaceCursorMove(steps: Int)
        fun onEnterTap()
        fun onShiftTap()
        fun onToggleLanguage()
        fun onToggleSymbolsLanguage()
        fun onNextSymbolsPage(totalPages: Int)
        fun onSetPanelMode(mode: InputStateMachine.PanelMode)
        fun onToggleEmojiPanel()
        fun onSetEmojiTab(tab: InputStateMachine.EmojiTab)
        fun onCommitCandidate(cand: Candidate)
        fun onPinCandidate(word: String) {}
        fun onCommitSplitChar(ch: String) {}
        fun onForgetCandidate(word: String) {}
        fun getToneSticker(): ToneSticker.Suggestion? = null
        fun onApplyToneSticker(sticker: ToneSticker.Suggestion) {}
        fun onCommitNextWord(word: String)
        fun onCommitEmoji(text: String)
        fun onToggleExpandCandidates()
        fun onClearComposing()
        fun onToggleBold()
        fun onPasteClick()
        fun onClipboardItemClick(text: String)
        fun onTogglePinClipboardItem(text: String)
        fun onDeleteClipboardItem(text: String)
        fun isClipboardItemPinned(text: String): Boolean
        fun onClearClipboardHistory()
        fun getClipboardItems(): List<String>
        fun onPhrasesClick()
        fun onPhraseItemClick(text: String)
        fun getQuickPhrases(): List<String>
        fun getQuickPhraseEntries(): List<QuickPhrases.Entry>
        fun onEditPanelClick()
        fun onEditAction(action: InputStateMachine.EditAction)
        fun onToggleRpgPanel() {}
        fun onSetRpgTab(tab: InputStateMachine.RpgTab) {}
        fun onSetRpgBarPercent(percent: Int) {}
        fun onCommitRpgText(text: String) {}
        fun getRpgSourceText(): String = RpgTextArt.DEFAULT_BOX_SAMPLE
        fun onToggleBombPanel() {}
        fun getBombSession(): WordTileBomb.Session = WordTileBomb.Session()
        fun onBombToggleTile(index: Int) {}
        fun onBombSwapTileLeft(index: Int) {}
        fun onBombClearPicked() {}
        fun onBombCommit(text: String) {}
        fun onToggleDraftPanel() {}
        fun getDraftSession(): DraftPad.Session = DraftPad.Session()
        fun onDraftSelectSlot(slot: Int) {}
        fun onDraftToggleCapture() {}
        fun onDraftPasteClip() {}
        fun onDraftClearSlot() {}
        fun onDraftLaunch(wrapInBox: Boolean) {}
        fun onToggleWeather() {}
        fun isWeatherEnabled(): Boolean = true
        fun getSmartClipSuggestion(): SmartClipSuggester.Suggestion? = null
        fun onSmartClipApply(suggestion: SmartClipSuggester.Suggestion) {}
        fun onSmartClipDismiss(sourceText: String) {}
        fun onToggleMagicPanel() {}
        fun getMagicSourceText(): String = ""
        fun lookupCharPinyin(ch: String): String? = null
        fun onMagicCommit(text: String) {}
        fun onToggleReceiptPanel() {}
        fun getReceiptSnapshot(): TypingReceipt.Snapshot = TypingReceipt.Snapshot("", 0, 0, 0, 0, "")
        fun getReceiptStamp(): String = "蓄力待发星"
        fun onSendReceipt(text: String) {}
        fun onToggleMailboxPanel() {}
        fun getDueMailCount(): Int = 0
        fun getDueLetters(): List<TimeMailbox.Letter> = emptyList()
        fun getPendingMailCount(): Int = 0
        fun getMailSourceText(): String = ""
        fun getCurrentFortune(): TimeMailbox.Fortune = TimeMailbox.FORTUNES.first()
        fun onSendTimeLetter(delayDays: Int) {}
        fun onOpenMailLetter(id: String) {}
        fun onDrawNextFortune() {}
        fun onCommitFortune(text: String) {}
        fun onToggleExcerptPanel() {}
        fun getExcerptItems(): List<ExcerptPocket.Item> = emptyList()
        fun getExcerptActiveTag(): String = ExcerptPocket.TAG_ALL
        fun getExcerptSaveSource(): String = ""
        fun getExcerptReviewItem(): ExcerptPocket.Item? = null
        fun onExcerptSelectTag(tag: String) {}
        fun onExcerptSaveFromSource() {}
        fun onExcerptNextReview() {}
        fun onExcerptInsertItem(text: String) {}
        fun onExcerptDeleteItem(id: String) {}
        fun onToggleStudyPanel() {}
        fun onSetStudyTab(tab: InputStateMachine.StudyTab) {}
        fun getStudyOffset(): Int = 0
        fun getStudyClipQuery(): String = ""
        fun onStudyRotate() {}
        fun onStudyInsert(text: String) {}
        fun onToggleHugPanel() {}
        fun onHugComplete() {}
        fun onSetOneHandMode(mode: String) {}
        fun onCycleGeekMode() {}
        fun onGeekCursorMove(steps: Int) {}
        fun onGeekCursorVertical(steps: Int) {}
        fun onGeekPairCommit(pair: String) {}
        fun onGeekSymbolCommit(text: String) {}
        fun onPeekGhost(active: Boolean) {}
        fun getCursorMirror(): com.shankuai.ime.core.CursorMirrorFormatter.Snapshot? = null
        fun onOpenSettings()
        fun onHideKeyboard()
        fun feedback()
    }

    private val density = context.resources.displayMetrics.density
    private val creativePanels = CreativePanelsRenderer(context)

    private fun dp(v: Float): Int = (v * density).toInt()
    private fun dp(v: Int): Int = (v * density).toInt()

    private fun keyHeightDp(heightMode: String): Int = when (heightMode) {
        Prefs.HEIGHT_COMPACT -> 44
        Prefs.HEIGHT_TALL -> 56
        else -> 50
    }

    private fun effectiveKeyHeightDp(cfg: RenderConfig): Int =
        if (cfg.sunnySeniorMode) maxOf(keyHeightDp(cfg.heightMode), 58) else keyHeightDp(cfg.heightMode)

    data class RenderConfig(
        val theme: KeyboardTheme,
        val typeface: Typeface,
        val boldTypeface: Typeface,
        val isBold: Boolean,
        val heightMode: String,
        val showHintDigits: Boolean,
        val showExtraTools: Boolean = false,
        val sunnySeniorMode: Boolean = false,
        val oneHandMode: String = Prefs.ONE_HAND_OFF,
        val weatherIntensity: com.shankuai.ime.core.TypingWeather.Intensity = com.shankuai.ime.core.TypingWeather.Intensity.OFF,
        val geekLayout: GeekModePolicy.ActiveLayout = GeekModePolicy.ActiveLayout.PORTRAIT
    )

    private fun frosted(color: Int, cfg: RenderConfig): Int {
        val alpha = com.shankuai.ime.core.TypingWeather.keyAlphaForIntensity(cfg.weatherIntensity)
        return if (alpha >= 255) color else (color and 0x00FFFFFF) or (alpha shl 24)
    }

    private fun frostedBar(color: Int, cfg: RenderConfig): Int {
        val alpha = com.shankuai.ime.core.TypingWeather.barAlphaForIntensity(cfg.weatherIntensity)
        return if (alpha >= 255) color else (color and 0x00FFFFFF) or (alpha shl 24)
    }

    /**
     * Renders the dynamic top bar content next to the persistent [MascotView] slot.
     * Keeping the mascot outside this container guarantees smooth squash-and-stretch
     * animations that never get cut off by per-keystroke re-renders.
     */
    fun renderTopBarContent(
        container: FrameLayout,
        state: InputStateMachine,
        cfg: RenderConfig,
        isToolbarExpanded: Boolean = false,
        animateExpand: Boolean = false
    ) {
        container.removeAllViews()
        val hasComposing = state.hasComposing
        val hasNextWords = !hasComposing && state.nextWordSuggestions.isNotEmpty()
        val theme = cfg.theme

        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        if (hasComposing) {
            val pyRow = TextView(context).apply {
                text = state.displayPreedit
                typeface = cfg.typeface
                setTextColor(theme.accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(4), dp(3), dp(10), 0)
                maxLines = 1
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.START
            }
            bar.addView(pyRow)
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(if (cfg.sunnySeniorMode) 50 else 44)
            )
            setPadding(dp(2), dp(4), dp(6), dp(4))
        }

        if (hasComposing || hasNextWords) {
            val hScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }
            val listRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            if (hasComposing) {
                state.currentCandidates.forEachIndexed { idx, cand ->
                    listRow.addView(
                        makeCandidateView(
                            cand.text,
                            idx == 0,
                            cfg,
                            onLongClickWithView = { anchor ->
                                showCandidateQuickCard(anchor, cand.text, cfg)
                            }
                        ) {
                            callbacks.onCommitCandidate(cand)
                        }
                    )
                }
            } else {
                state.nextWordSuggestions.forEach { w ->
                    listRow.addView(makeCandidateView(w, false, cfg) {
                        callbacks.onCommitNextWord(w)
                    })
                }
                val tone = callbacks.getToneSticker()
                if (tone != null) {
                    listRow.addView(makeToneStickerPill(tone, cfg))
                }
            }

            hScroll.addView(listRow)
            row.addView(hScroll)

            if (hasComposing && state.currentCandidates.size > 4) {
                row.addView(
                    makeToolChip(
                        if (state.isCandidatesExpanded) "⌃" else "⌄",
                        active = state.isCandidatesExpanded,
                        cfg = cfg
                    ) { callbacks.onToggleExpandCandidates() }
                )
            } else {
                row.addView(makeToolChip("✕", active = false, cfg = cfg) {
                    callbacks.onClearComposing()
                })
            }
        } else if (isToolbarExpanded) {
            val toolsScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }
            val toolsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val clipCount = callbacks.getClipboardItems().size
            val clipLabel = if (clipCount > 0) "剪贴板 $clipCount" else "剪贴板"
            val animatedViews = mutableListOf<View>()

            toolsRow.addView(
                makeToolChip(
                    clipLabel,
                    active = state.panelMode == InputStateMachine.PanelMode.CLIPBOARD,
                    cfg = cfg
                ) {
                    callbacks.onPasteClick()
                }.also { animatedViews.add(it) }
            )

            toolsRow.addView(
                makeToolChip(
                    "短语",
                    active = state.panelMode == InputStateMachine.PanelMode.PHRASES,
                    cfg = cfg
                ) {
                    callbacks.onPhrasesClick()
                }.also { animatedViews.add(it) }
            )

            toolsRow.addView(
                makeToolChip("☺", active = state.panelMode == InputStateMachine.PanelMode.EMOJI, cfg = cfg) {
                    callbacks.onToggleEmojiPanel()
                }.also { animatedViews.add(it) }
            )

            if (cfg.showExtraTools) {
                toolsRow.addView(
                    makeToolChip(
                        "框/条",
                        active = state.panelMode == InputStateMachine.PanelMode.RPG,
                        cfg = cfg
                    ) {
                        callbacks.onToggleRpgPanel()
                    }.also { animatedViews.add(it) }
                )
            }

            toolsRow.addView(
                makeToolChip(
                    "拆词",
                    active = state.panelMode == InputStateMachine.PanelMode.BOMB,
                    cfg = cfg
                ) {
                    callbacks.onToggleBombPanel()
                }.also { animatedViews.add(it) }
            )

            toolsRow.addView(
                makeToolChip(
                    if (callbacks.getDraftSession().isCapturing) "草稿•" else "草稿",
                    active = state.panelMode == InputStateMachine.PanelMode.DRAFT || callbacks.getDraftSession().isCapturing,
                    cfg = cfg
                ) {
                    callbacks.onToggleDraftPanel()
                }.also { animatedViews.add(it) }
            )

            if (cfg.showExtraTools) {
                toolsRow.addView(
                    makeToolChip(
                        "魔棒",
                        active = state.panelMode == InputStateMachine.PanelMode.MAGIC,
                        cfg = cfg
                    ) {
                        callbacks.onToggleMagicPanel()
                    }.also { animatedViews.add(it) }
                )

                toolsRow.addView(
                    makeToolChip(
                        "小票",
                        active = state.panelMode == InputStateMachine.PanelMode.RECEIPT,
                        cfg = cfg
                    ) {
                        callbacks.onToggleReceiptPanel()
                    }.also { animatedViews.add(it) }
                )

                val dueCount = callbacks.getDueMailCount()
                toolsRow.addView(
                    makeToolChip(
                        if (dueCount > 0) "信箱 $dueCount" else "信箱",
                        active = state.panelMode == InputStateMachine.PanelMode.MAILBOX || dueCount > 0,
                        cfg = cfg
                    ) {
                        callbacks.onToggleMailboxPanel()
                    }.also { animatedViews.add(it) }
                )

                toolsRow.addView(
                    makeToolChip(
                        "摘抄",
                        active = state.panelMode == InputStateMachine.PanelMode.EXCERPT,
                        cfg = cfg
                    ) {
                        callbacks.onToggleExcerptPanel()
                    }.also { animatedViews.add(it) }
                )

                toolsRow.addView(
                    makeToolChip(
                        "锦囊",
                        active = state.panelMode == InputStateMachine.PanelMode.STUDY,
                        cfg = cfg
                    ) {
                        callbacks.onToggleStudyPanel()
                    }.also { animatedViews.add(it) }
                )

                toolsRow.addView(
                    makeToolChip(
                        "抱抱",
                        active = state.panelMode == InputStateMachine.PanelMode.HUG,
                        cfg = cfg
                    ) {
                        callbacks.onToggleHugPanel()
                    }.also { animatedViews.add(it) }
                )
            }

            toolsRow.addView(
                makeToolChip(
                    "编辑",
                    active = state.panelMode == InputStateMachine.PanelMode.EDIT,
                    cfg = cfg
                ) {
                    callbacks.onEditPanelClick()
                }.also { animatedViews.add(it) }
            )

            toolsRow.addView(
                makeToolChip(
                    "天气",
                    active = callbacks.isWeatherEnabled(),
                    cfg = cfg
                ) {
                    callbacks.onToggleWeather()
                }.also { animatedViews.add(it) }
            )

            toolsRow.addView(makeToolChip("B", active = cfg.isBold, boldGlyph = true, cfg = cfg) {
                callbacks.onToggleBold()
            }.also { animatedViews.add(it) })

            toolsScroll.addView(toolsRow)
            row.addView(toolsScroll)

            // Subtle vertical divider separating scrollable actions from pinned system icons
            row.addView(View(context).apply {
                setBackgroundColor(theme.barDivider)
                layoutParams = LinearLayout.LayoutParams(dp(1), dp(18)).apply {
                    marginStart = dp(2)
                    marginEnd = dp(6)
                }
            }.also { animatedViews.add(it) })

            row.addView(makeIconChip("⚙", cfg = cfg) {
                callbacks.onOpenSettings()
            }.also { animatedViews.add(it) })

            row.addView(makeIconChip("⌄", cfg = cfg, isLast = true) {
                callbacks.onHideKeyboard()
            }.also { animatedViews.add(it) })

            if (animateExpand) {
                animatedViews.forEachIndexed { idx, v ->
                    v.alpha = 0f
                    v.translationX = -dp(14).toFloat()
                    v.animate()
                        .alpha(1f)
                        .translationX(0f)
                        .setStartDelay(idx * 28L)
                        .setDuration(210L)
                        .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
                        .start()
                }
            }
        } else {
            val smart = callbacks.getSmartClipSuggestion()
            val dueCount = callbacks.getDueMailCount()
            if (smart != null) {
                val pill = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(4), dp(6), dp(4))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(99).toFloat()
                        setColor(theme.accentSoftBg)
                        setStroke(dp(1), theme.accent)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(32)
                    ).apply { marginEnd = dp(4) }
                    setOnClickListener {
                        callbacks.feedback()
                        callbacks.onSmartClipApply(smart)
                    }
                }
                pill.addView(TextView(context).apply {
                    text = smart.badgeText
                    typeface = cfg.boldTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(theme.accent)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, 0, dp(6), 0)
                })
                pill.addView(TextView(context).apply {
                    text = smart.kind.actionLabel
                    typeface = cfg.boldTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setTextColor(theme.accentText)
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    background = roundedBg(theme.accent, 99f)
                })
                row.addView(pill)
                row.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                })
                row.addView(makeIconChip("✕", cfg = cfg, isLast = true) {
                    callbacks.onSmartClipDismiss(smart.sourceText)
                })
            } else if (cfg.showExtraTools && dueCount > 0) {
                val mailPill = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(4), dp(6), dp(4))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(99).toFloat()
                        setColor(theme.bubbleBg)
                        setStroke(dp(1), theme.bubbleBorder)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(32)
                    )
                    setOnClickListener {
                        callbacks.feedback()
                        callbacks.onToggleMailboxPanel()
                    }
                }
                mailPill.addView(TextView(context).apply {
                    text = "✉️ 收到 $dueCount 封时光来信"
                    typeface = cfg.boldTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(theme.bubbleText)
                    setPadding(0, 0, dp(6), 0)
                })
                mailPill.addView(TextView(context).apply {
                    text = "拆开"
                    typeface = cfg.boldTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setTextColor(theme.accentText)
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    background = roundedBg(theme.bubbleBorder, 99f)
                })
                row.addView(mailPill)
                row.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                })
            } else {
                val tone = callbacks.getToneSticker()
                if (tone != null) {
                    row.addView(makeToneStickerPill(tone, cfg))
                }
                // Collapsed minimal state: keep clean open bar beside the mascot trigger
                row.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                })
            }
        }

        bar.addView(row)
        container.addView(bar)
    }

    fun renderBody(
        container: FrameLayout,
        state: InputStateMachine,
        cfg: RenderConfig
    ) {
        container.removeAllViews()
        if (state.isCandidatesExpanded && state.hasComposing) {
            container.addView(buildExpandedCandidates(state, cfg))
            return
        }
        val view = when (state.panelMode) {
            InputStateMachine.PanelMode.ALPHA -> when (cfg.geekLayout) {
                GeekModePolicy.ActiveLayout.COMPACT_GEEK -> buildGeekCompactKeyboard(state, cfg)
                GeekModePolicy.ActiveLayout.SPLIT_GEEK -> buildGeekSplitKeyboard(state, cfg)
                GeekModePolicy.ActiveLayout.PORTRAIT -> buildAlphaKeyboard(state, cfg)
            }
            InputStateMachine.PanelMode.NUMPAD -> buildNumpadPanel(state, cfg)
            InputStateMachine.PanelMode.SYMBOLS -> buildSymbolsPanel(state, cfg)
            InputStateMachine.PanelMode.EMOJI -> buildEmojiPanel(state, cfg)
            InputStateMachine.PanelMode.CLIPBOARD -> buildClipboardPanel(cfg)
            InputStateMachine.PanelMode.PHRASES -> buildPhrasesPanel(cfg)
            InputStateMachine.PanelMode.EDIT -> buildEditPanel(cfg)
            InputStateMachine.PanelMode.RPG -> buildRpgPanel(state, cfg)
            InputStateMachine.PanelMode.BOMB -> creativePanels.buildWordBombPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.BombCallbacks {
                    override fun getSession() = callbacks.getBombSession()
                    override fun onToggleTile(index: Int) = callbacks.onBombToggleTile(index)
                    override fun onSwapTileLeft(index: Int) = callbacks.onBombSwapTileLeft(index)
                    override fun onClearPicked() = callbacks.onBombClearPicked()
                    override fun onCommitText(text: String) = callbacks.onBombCommit(text)
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
            InputStateMachine.PanelMode.DRAFT -> creativePanels.buildDraftPadPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.DraftCallbacks {
                    override fun getSession() = callbacks.getDraftSession()
                    override fun onSelectSlot(slot: Int) = callbacks.onDraftSelectSlot(slot)
                    override fun onToggleCapture() = callbacks.onDraftToggleCapture()
                    override fun onPasteClip() = callbacks.onDraftPasteClip()
                    override fun onClearSlot() = callbacks.onDraftClearSlot()
                    override fun onLaunch(wrapInBox: Boolean) = callbacks.onDraftLaunch(wrapInBox)
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
            InputStateMachine.PanelMode.MAGIC -> creativePanels.buildMagicWandPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.MagicCallbacks {
                    override fun getSourceText() = callbacks.getMagicSourceText()
                    override fun lookupCharPinyin(ch: String) = callbacks.lookupCharPinyin(ch)
                    override fun onCommitText(text: String) = callbacks.onMagicCommit(text)
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
            InputStateMachine.PanelMode.RECEIPT -> creativePanels.buildReceiptPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.ReceiptCallbacks {
                    override fun getSnapshot() = callbacks.getReceiptSnapshot()
                    override fun getStamp() = callbacks.getReceiptStamp()
                    override fun onSendReceipt(text: String) = callbacks.onSendReceipt(text)
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
            InputStateMachine.PanelMode.MAILBOX -> creativePanels.buildMailboxPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.MailboxCallbacks {
                    override fun getDueLetters() = callbacks.getDueLetters()
                    override fun getPendingCount() = callbacks.getPendingMailCount()
                    override fun getDraftOrClipSource() = callbacks.getMailSourceText()
                    override fun getFortune() = callbacks.getCurrentFortune()
                    override fun onSendTimeLetter(delayDays: Int) = callbacks.onSendTimeLetter(delayDays)
                    override fun onOpenLetter(id: String) = callbacks.onOpenMailLetter(id)
                    override fun onDrawNextFortune() = callbacks.onDrawNextFortune()
                    override fun onCommitFortune(text: String) = callbacks.onCommitFortune(text)
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
            InputStateMachine.PanelMode.EXCERPT -> creativePanels.buildExcerptPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.ExcerptCallbacks {
                    override fun getItems() = callbacks.getExcerptItems()
                    override fun getActiveTag() = callbacks.getExcerptActiveTag()
                    override fun getSaveSourceText() = callbacks.getExcerptSaveSource()
                    override fun getReviewItem() = callbacks.getExcerptReviewItem()
                    override fun onSelectTag(tag: String) = callbacks.onExcerptSelectTag(tag)
                    override fun onSaveFromSource() = callbacks.onExcerptSaveFromSource()
                    override fun onNextReview() = callbacks.onExcerptNextReview()
                    override fun onInsertItem(text: String) = callbacks.onExcerptInsertItem(text)
                    override fun onDeleteItem(id: String) = callbacks.onExcerptDeleteItem(id)
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
            InputStateMachine.PanelMode.STUDY -> creativePanels.buildStudyKitPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.StudyCallbacks {
                    override fun getActiveTab() = state.studyTab
                    override fun getOffset() = callbacks.getStudyOffset()
                    override fun getClipQuery() = callbacks.getStudyClipQuery()
                    override fun onSelectTab(tab: InputStateMachine.StudyTab) = callbacks.onSetStudyTab(tab)
                    override fun onRotate() = callbacks.onStudyRotate()
                    override fun onInsert(text: String) = callbacks.onStudyInsert(text)
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
            InputStateMachine.PanelMode.HUG -> creativePanels.buildHugPanel(
                dp(keyHeightDp(cfg.heightMode) * 4 + 28),
                cfg,
                object : CreativePanelsRenderer.HugCallbacks {
                    override fun onComplete() = callbacks.onHugComplete()
                    override fun onClose() = callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
                    override fun feedback() = callbacks.feedback()
                }
            )
        }
        container.addView(view)
    }

    private fun buildExpandedCandidates(state: InputStateMachine, cfg: RenderConfig): View {
        val kh = effectiveKeyHeightDp(cfg)
        val totalH = dp(kh * 4 + 28)
        val scroll = ScrollView(context).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, totalH)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val grid = GridLayout(context).apply {
            columnCount = if (cfg.sunnySeniorMode) 3 else 4
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        state.currentCandidates.forEachIndexed { idx, cand ->
            val tv = TextView(context).apply {
                text = cand.text
                typeface = if (cfg.sunnySeniorMode) cfg.boldTypeface else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (cfg.sunnySeniorMode) 20f else 17f)
                setTextColor(if (idx == 0) cfg.theme.accent else cfg.theme.keyText)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(6), dp(if (cfg.sunnySeniorMode) 12 else 10), dp(6), dp(if (cfg.sunnySeniorMode) 12 else 10))
                background = if (idx == 0) {
                    highlighterCandidateDrawable(cfg.theme)
                } else {
                    statefulKeycapDrawable(
                        frosted(cfg.theme.keyBg, cfg),
                        cfg.theme.keyBgPressed,
                        cfg.theme.keyLip,
                        9f
                    )
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                setOnClickListener {
                    callbacks.feedback()
                    callbacks.onCommitCandidate(cand)
                }
                setOnLongClickListener { v ->
                    callbacks.feedback()
                    showCandidateQuickCard(v, cand.text, cfg)
                    true
                }
            }
            grid.addView(tv)
        }
        scroll.addView(grid)
        return scroll
    }

    private fun buildAlphaKeyboard(state: InputStateMachine, cfg: RenderConfig): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3), dp(6), dp(3), dp(2))
        }

        val kh = dp(effectiveKeyHeightDp(cfg))
        val row1 = listOf("q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5", "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0")
        val row2 = listOf("a" to "@", "s" to "#", "d" to "$", "f" to "%", "g" to "&", "h" to "-", "j" to "+", "k" to "(", "l" to ")")
        val row3 = listOf("z" to "*", "x" to "\"", "c" to "'", "v" to ":", "b" to ";", "n" to "!", "m" to "?")

        wrap.addView(makeKeyRow(kh) {
            row1.forEach { (ch, hint) -> addView(makeLetterKey(ch, hint, 1f, state, cfg)) }
        })

        wrap.addView(makeKeyRow(kh) {
            setPadding(dp(16), 0, dp(16), 0)
            row2.forEach { (ch, hint) -> addView(makeLetterKey(ch, hint, 1f, state, cfg)) }
        })

        wrap.addView(makeKeyRow(kh) {
            val shiftLabel = when (state.shiftState) {
                2 -> "⇪"
                1 -> "⬆"
                else -> "⇧"
            }
            addView(makeActionKey(shiftLabel, 1.45f, cfg, active = state.shiftState > 0) {
                callbacks.onShiftTap()
            })
            row3.forEach { (ch, hint) -> addView(makeLetterKey(ch, hint, 1f, state, cfg)) }
            addView(makeBackspaceKey(1.45f, cfg))
        })

        wrap.addView(makeKeyRow(kh + dp(2)) {
            addView(makeActionKey("123", 1.35f, cfg) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.NUMPAD)
            })
            val comma = if (state.isEnglish) "," else "，"
            addView(makeSymbolTapKey(comma, 0.9f, cfg))
            addView(makeSpaceKey(3.2f, state, cfg))
            val period = if (state.isEnglish) "." else "。"
            addView(makeSymbolTapKey(period, 0.9f, cfg))
            addView(makeActionKey(if (state.isEnglish) "英" else "中", 1.15f, cfg, active = !state.isEnglish) {
                callbacks.onToggleLanguage()
            })
            addView(makeEnterKey(1.75f, state, cfg))
        })

        return if (cfg.oneHandMode == Prefs.ONE_HAND_LEFT || cfg.oneHandMode == Prefs.ONE_HAND_RIGHT) {
            wrapOneHandDock(wrap, cfg)
        } else {
            wrap
        }
    }

    /**
     * G1: Landscape compact centered coding keyboard with top geek shortcut bar
     * and floating 12dp rounded-top container outline.
     */
    private fun buildGeekCompactKeyboard(state: InputStateMachine, cfg: RenderConfig): View {
        val geekCfg = cfg.copy(typeface = Typeface.MONOSPACE, boldTypeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD))
        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(4), dp(18), dp(2))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), 0f, 0f, 0f, 0f)
                setColor(frosted(cfg.theme.bgTray, cfg))
                setStroke(dp(1), cfg.theme.barDivider)
            }
        }
        outer.addView(buildCursorMirrorBar(geekCfg))
        outer.addView(buildGeekShortcutRow(geekCfg))
        outer.addView(buildAlphaKeyboard(state, geekCfg.copy(oneHandMode = Prefs.ONE_HAND_OFF)))
        return outer
    }

    /**
     * G2: Landscape split ergonomic coding keyboard with a narrow center column
     * ("小山值班台 / 符号柱") hosting the bespectacled mascot and one-tap code symbols.
     */
    private fun buildGeekSplitKeyboard(state: InputStateMachine, cfg: RenderConfig): View {
        val geekCfg = cfg.copy(typeface = Typeface.MONOSPACE, boldTypeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD))
        val khDp = (effectiveKeyHeightDp(cfg) - 6).coerceAtLeast(36)
        val kh = dp(khDp)
        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(2))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), 0f, 0f, 0f, 0f)
                setColor(frosted(cfg.theme.bgTray, cfg))
                setStroke(dp(1), cfg.theme.barDivider)
            }
        }
        outer.addView(buildCursorMirrorBar(geekCfg))
        outer.addView(buildGeekShortcutRow(geekCfg))

        val splitRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val leftHalf = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        leftHalf.addView(makeKeyRow(kh) {
            listOf("q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5").forEach { (c, h) ->
                addView(makeLetterKey(c, h, 1f, state, geekCfg))
            }
        })
        leftHalf.addView(makeKeyRow(kh) {
            listOf("a" to "@", "s" to "#", "d" to "$", "f" to "%", "g" to "&").forEach { (c, h) ->
                addView(makeLetterKey(c, h, 1f, state, geekCfg))
            }
        })
        leftHalf.addView(makeKeyRow(kh) {
            val shiftLabel = when (state.shiftState) { 2 -> "⇪"; 1 -> "⬆"; else -> "⇧" }
            addView(makeActionKey(shiftLabel, 1.2f, geekCfg, active = state.shiftState > 0) { callbacks.onShiftTap() })
            listOf("z" to "*", "x" to "\"", "c" to "'", "v" to ":").forEach { (c, h) ->
                addView(makeLetterKey(c, h, 1f, state, geekCfg))
            }
        })
        leftHalf.addView(makeKeyRow(kh + dp(2)) {
            addView(makeActionKey("123", 1.2f, geekCfg) { callbacks.onSetPanelMode(InputStateMachine.PanelMode.NUMPAD) })
            addView(makeSymbolTapKey(if (state.isEnglish) "," else "，", 0.9f, geekCfg))
            addView(makeSpaceKey(2.5f, state, geekCfg))
        })

        val rightHalf = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        rightHalf.addView(makeKeyRow(kh) {
            listOf("y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0").forEach { (c, h) ->
                addView(makeLetterKey(c, h, 1f, state, geekCfg))
            }
        })
        rightHalf.addView(makeKeyRow(kh) {
            listOf("h" to "-", "j" to "+", "k" to "(", "l" to ")").forEach { (c, h) ->
                addView(makeLetterKey(c, h, 1f, state, geekCfg))
            }
            addView(makeSymbolTapKey(";", 1f, geekCfg))
        })
        rightHalf.addView(makeKeyRow(kh) {
            listOf("b" to ";", "n" to "!", "m" to "?").forEach { (c, h) ->
                addView(makeLetterKey(c, h, 1f, state, geekCfg))
            }
            addView(makeBackspaceKey(1.5f, geekCfg))
        })
        rightHalf.addView(makeKeyRow(kh + dp(2)) {
            addView(makeSpaceKey(2.0f, state, geekCfg))
            addView(makeSymbolTapKey(if (state.isEnglish) "." else "。", 0.9f, geekCfg))
            addView(makeActionKey(if (state.isEnglish) "英" else "中", 1.0f, geekCfg, active = !state.isEnglish) {
                callbacks.onToggleLanguage()
            })
            addView(makeEnterKey(1.4f, state, geekCfg))
        })

        val centerCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(frostedBar(cfg.theme.barBg, cfg))
                setStroke(dp(1), cfg.theme.barDivider)
            }
            addView(MascotView(context).apply {
                setBackdropColor(cfg.theme.barBg)
                geekGlasses = true
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(30)).apply { bottomMargin = dp(4) }
                setOnClickListener {
                    callbacks.feedback()
                    triggerHappy(withFirework = false)
                }
            })
            GeekModePolicy.SPLIT_CENTER_SYMBOLS.forEach { sc ->
                addView(makeGeekChip(sc, geekCfg, fullWidth = true))
            }
        }

        // Explicit height matching the 4-row keyboard avoids MATCH_PARENT inside WRAP_CONTENT row
        val centerParams = LinearLayout.LayoutParams(dp(64), dp(khDp * 4 + 14)).apply {
            setMargins(dp(5), dp(2), dp(5), dp(2))
        }
        splitRow.addView(leftHalf, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        splitRow.addView(centerCol, centerParams)
        splitRow.addView(rightHalf, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        outer.addView(splitRow)
        return outer
    }

    private var activeMirrorText: TextView? = null
    private var activeMirrorAccent: Int = 0

    fun updateCursorMirror(snap: com.shankuai.ime.core.CursorMirrorFormatter.Snapshot?) {
        val tv = activeMirrorText ?: return
        tv.text = formatMirrorSpannable(snap, activeMirrorAccent)
    }

    private fun formatMirrorSpannable(
        snap: com.shankuai.ime.core.CursorMirrorFormatter.Snapshot?,
        accentColor: Int
    ): CharSequence {
        if (snap == null) return "🔒 密码框已隐藏镜条"
        if (snap.before.isEmpty() && snap.after.isEmpty()) return "│"
        val sb = android.text.SpannableStringBuilder()
        sb.append(snap.before)
        val caretStart = sb.length
        sb.append("│")
        sb.setSpan(
            android.text.style.ForegroundColorSpan(accentColor),
            caretStart,
            sb.length,
            android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        sb.append(snap.after)
        return sb
    }

    private fun buildCursorMirrorBar(cfg: RenderConfig): View {
        val t = cfg.theme
        activeMirrorAccent = t.accent
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(t.barBg)
                setStroke(dp(1), t.barDivider)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(28)
            ).apply { bottomMargin = dp(4) }
        }
        row.addView(TextView(context).apply {
            text = "镜条"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTextColor(t.accent)
            setPadding(0, 0, dp(6), 0)
        })
        val tv = TextView(context).apply {
            text = formatMirrorSpannable(callbacks.getCursorMirror(), t.accent)
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(t.keyText)
            maxLines = 1
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.START
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        activeMirrorText = tv
        tv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                if (activeMirrorText === tv) activeMirrorText = null
            }
        })
        row.addView(tv)
        return row
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildGeekShortcutRow(cfg: RenderConfig): View {
        val t = cfg.theme
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32)).apply {
                bottomMargin = dp(4)
            }
        }
        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        GeekModePolicy.GEEK_SHORTCUTS.forEach { sc ->
            row.addView(makeGeekChip(sc, cfg, fullWidth = false))
        }
        scroll.addView(row)
        bar.addView(scroll)

        // L3: Hold-to-Peek Ghost chip — lets user glance right through the keyboard at host editor
        val peekChip = TextView(context).apply {
            text = "◉"
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(t.accent)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(dp(9), dp(2), dp(9), dp(2))
            background = statefulKeycapDrawable(t.accentSoftBg, t.keyBgPressed, t.keyFuncLip, 6f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(28)
            ).apply { marginStart = dp(4) }
            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = Unit
                override fun onViewDetachedFromWindow(v: View) {
                    callbacks.onPeekGhost(false)
                }
            })
            setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.isPressed = true
                        callbacks.feedback()
                        callbacks.onPeekGhost(true)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.isPressed = false
                        callbacks.onPeekGhost(false)
                        true
                    }
                    else -> true
                }
            }
        }
        bar.addView(peekChip)
        return bar
    }

    private fun makeGeekChip(sc: GeekModePolicy.Shortcut, cfg: RenderConfig, fullWidth: Boolean): View {
        val t = cfg.theme
        return TextView(context).apply {
            text = sc.label
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (fullWidth) 11f else 12f)
            setTextColor(if (sc.accentMint) t.accent else t.keyText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(dp(if (fullWidth) 4 else 10), dp(3), dp(if (fullWidth) 4 else 10), dp(3))
            background = statefulKeycapDrawable(
                if (sc.accentMint) t.accentSoftBg else frosted(t.keyFuncBg, cfg),
                t.keyBgPressed,
                t.keyFuncLip,
                6f
            )
            layoutParams = if (fullWidth) {
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(22)).apply {
                    bottomMargin = dp(3)
                }
            } else {
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)).apply {
                    marginEnd = dp(4)
                }
            }
            setOnClickListener {
                callbacks.feedback()
                when (sc.kind) {
                    GeekModePolicy.ShortcutKind.TEXT -> callbacks.onGeekSymbolCommit(sc.payload)
                    GeekModePolicy.ShortcutKind.PAIR -> callbacks.onGeekPairCommit(sc.payload)
                    GeekModePolicy.ShortcutKind.CURSOR_LEFT -> callbacks.onGeekCursorMove(-1)
                    GeekModePolicy.ShortcutKind.CURSOR_RIGHT -> callbacks.onGeekCursorMove(1)
                    GeekModePolicy.ShortcutKind.CURSOR_UP -> callbacks.onGeekCursorVertical(-1)
                    GeekModePolicy.ShortcutKind.CURSOR_DOWN -> callbacks.onGeekCursorVertical(1)
                    GeekModePolicy.ShortcutKind.SWITCH_LAYOUT -> callbacks.onCycleGeekMode()
                }
            }
        }
    }

    private fun wrapOneHandDock(keyboard: View, cfg: RenderConfig): View {
        val dockedLeft = cfg.oneHandMode == Prefs.ONE_HAND_LEFT
        val dockRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val napPanel = buildOneHandNapPanel(dockedLeft, cfg)
        val kbParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.78f)
        // Explicit height matching the 4-row keyboard avoids MATCH_PARENT inside WRAP_CONTENT row
        val napParams = LinearLayout.LayoutParams(0, dp(effectiveKeyHeightDp(cfg) * 4 + 14), 0.22f).apply {
            setMargins(dp(4), dp(6), dp(4), dp(4))
        }
        if (dockedLeft) {
            dockRow.addView(keyboard, kbParams)
            dockRow.addView(napPanel, napParams)
        } else {
            dockRow.addView(napPanel, napParams)
            dockRow.addView(keyboard, kbParams)
        }
        return dockRow
    }

    private fun buildOneHandNapPanel(dockedLeft: Boolean, cfg: RenderConfig): View {
        val t = cfg.theme
        val nextMode = if (dockedLeft) Prefs.ONE_HAND_RIGHT else Prefs.ONE_HAND_LEFT
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(8), dp(4), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(t.barBg)
                setStroke(dp(1), t.barDivider)
            }
            addView(TextView(context).apply {
                text = "⤢"
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTextColor(t.mutedText)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(32)).apply { bottomMargin = dp(4) }
                background = statefulKeycapDrawable(t.keyBg, t.keyBgPressed, t.keyLip, 8f)
                setOnClickListener {
                    callbacks.feedback()
                    callbacks.onSetOneHandMode(Prefs.ONE_HAND_OFF)
                }
            })
            addView(TextView(context).apply {
                text = "zZz"
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(t.mutedText)
                gravity = Gravity.CENTER
                setPadding(0, dp(2), 0, 0)
            })
            addView(MascotView(context).apply {
                setBackdropColor(t.barBg)
                setAmbientMood(MascotView.Mood.SLEEP)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(38)).apply {
                    topMargin = dp(2)
                    bottomMargin = dp(6)
                }
                setOnClickListener {
                    callbacks.feedback()
                    triggerBounce(celebrate = false)
                }
            })
            addView(TextView(context).apply {
                text = "⇄"
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setTextColor(t.accent)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(34))
                background = statefulKeycapDrawable(t.accentSoftBg, t.keyBgPressed, t.barDivider, 8f)
                setOnClickListener {
                    callbacks.feedback()
                    callbacks.onSetOneHandMode(nextMode)
                }
            })
        }
    }

    /**
     * Independent big-button 3x3 numeric keypad for phone numbers, OTP codes, and prices.
     * Includes quick access to the full paged symbols panel (`符号`).
     */
    private fun buildNumpadPanel(state: InputStateMachine, cfg: RenderConfig): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(2))
        }
        val kh = dp(effectiveKeyHeightDp(cfg))

        wrap.addView(makeKeyRow(kh) {
            addView(makeSymbolTapKey("+", 0.9f, cfg))
            addView(makeSymbolTapKey("1", 1.3f, cfg))
            addView(makeSymbolTapKey("2", 1.3f, cfg))
            addView(makeSymbolTapKey("3", 1.3f, cfg))
            addView(makeBackspaceKey(1.1f, cfg))
        })

        wrap.addView(makeKeyRow(kh) {
            addView(makeSymbolTapKey("-", 0.9f, cfg))
            addView(makeSymbolTapKey("4", 1.3f, cfg))
            addView(makeSymbolTapKey("5", 1.3f, cfg))
            addView(makeSymbolTapKey("6", 1.3f, cfg))
            addView(makeSymbolTapKey("*", 1.1f, cfg))
        })

        wrap.addView(makeKeyRow(kh) {
            addView(makeSymbolTapKey("=", 0.9f, cfg))
            addView(makeSymbolTapKey("7", 1.3f, cfg))
            addView(makeSymbolTapKey("8", 1.3f, cfg))
            addView(makeSymbolTapKey("9", 1.3f, cfg))
            addView(makeSymbolTapKey("/", 1.1f, cfg))
        })

        wrap.addView(makeKeyRow(kh + dp(2)) {
            addView(makeActionKey("ABC", 0.9f, cfg, active = true) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
            })
            addView(makeActionKey("符号", 1.3f, cfg) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.SYMBOLS)
            })
            addView(makeSymbolTapKey("0", 1.3f, cfg))
            addView(makeSymbolTapKey(".", 1.1f, cfg))
            addView(makeEnterKey(1.1f, state, cfg))
        })
        return wrap
    }

    /**
     * Symbols panel with proper paging so ALL 50 symbols in [EmojiData.symbolsZh]
     * and [EmojiData.symbolsEn] are accessible (previously 15 symbols were dropped).
     */
    private fun buildSymbolsPanel(state: InputStateMachine, cfg: RenderConfig): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(2))
        }
        val list = if (state.isEnglish) EmojiData.symbolsEn else EmojiData.symbolsZh
        val pageSize = 30
        val totalPages = ((list.size + pageSize - 1) / pageSize).coerceAtLeast(1)
        val safePage = state.symbolsPage.coerceIn(0, totalPages - 1)
        val pageItems = list.drop(safePage * pageSize).take(pageSize)
        val kh = dp(effectiveKeyHeightDp(cfg))

        val rows = pageItems.chunked(10)
        for (rowIdx in 0 until 3) {
            val r = rows.getOrNull(rowIdx).orEmpty()
            wrap.addView(makeKeyRow(kh) {
                r.forEach { sym ->
                    addView(makeSymbolTapKey(sym, 1f, cfg))
                }
                if (r.size < 10) {
                    repeat(10 - r.size) {
                        addView(View(context).apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                        })
                    }
                }
            })
        }

        wrap.addView(makeKeyRow(kh) {
            addView(makeActionKey("返回", 1.4f, cfg, active = true) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
            })
            addView(makeActionKey("${safePage + 1}/$totalPages", 1.5f, cfg) {
                callbacks.onNextSymbolsPage(totalPages)
            })
            addView(makeActionKey("空格", 2.2f, cfg) {
                callbacks.onSpaceTap()
            })
            addView(makeActionKey(if (state.isEnglish) "英符" else "中符", 1.4f, cfg) {
                callbacks.onToggleSymbolsLanguage()
            })
            addView(makeBackspaceKey(1.4f, cfg))
        })
        return wrap
    }

    private fun buildEmojiPanel(state: InputStateMachine, cfg: RenderConfig): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(2))
        }
        val kh = effectiveKeyHeightDp(cfg)
        val gridH = dp(kh * 3 + 12)
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, gridH)
        }
        val isEmoji = state.emojiTab == InputStateMachine.EmojiTab.EMOJI
        val grid = GridLayout(context).apply {
            columnCount = if (isEmoji) (if (cfg.sunnySeniorMode) 6 else 8) else 3
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val items = if (isEmoji) EmojiData.emojis else EmojiData.kaomoji
        items.forEach { item ->
            val tv = TextView(context).apply {
                text = item
                if (!isEmoji) typeface = if (cfg.sunnySeniorMode) cfg.boldTypeface else cfg.typeface
                setTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    if (isEmoji) (if (cfg.sunnySeniorMode) 26f else 22f) else (if (cfg.sunnySeniorMode) 15f else 13f)
                )
                setTextColor(cfg.theme.keyText)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(8), dp(2), dp(8))
                background = roundedBg(if (isEmoji) 0x00000000 else frosted(cfg.theme.keyBg, cfg), 8f)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                setOnClickListener {
                    callbacks.feedback()
                    callbacks.onCommitEmoji(item)
                }
            }
            grid.addView(tv)
        }
        scroll.addView(grid)
        wrap.addView(scroll)

        wrap.addView(makeKeyRow(dp(kh)) {
            addView(makeActionKey("返回", 1.5f, cfg, active = true) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
            })
            addView(makeActionKey("Emoji", 2f, cfg, active = isEmoji) {
                callbacks.onSetEmojiTab(InputStateMachine.EmojiTab.EMOJI)
            })
            addView(makeActionKey("颜文字", 2f, cfg, active = !isEmoji) {
                callbacks.onSetEmojiTab(InputStateMachine.EmojiTab.KAOMOJI)
            })
            addView(makeBackspaceKey(1.5f, cfg))
        })

        return wrap
    }

    private fun buildClipboardPanel(cfg: RenderConfig): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(2))
        }
        val kh = effectiveKeyHeightDp(cfg)
        val listH = dp(kh * 3 + 12)
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listH)
        }
        val listCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val items = callbacks.getClipboardItems()
        if (items.isEmpty()) {
            listCol.addView(TextView(context).apply {
                text = "暂无剪贴板记录\n复制文字后会自动出现在这里（最多保留 25 条）"
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(cfg.theme.mutedText)
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(36), dp(16), dp(36))
            })
        } else {
            items.forEachIndexed { idx, clipText ->
                val isPinned = callbacks.isClipboardItemPinned(clipText)
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(8), dp(8), dp(8))
                    background = statefulKeycapDrawable(frosted(cfg.theme.keyBg, cfg), cfg.theme.keyBgPressed, cfg.theme.keyLip, 9f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    setOnClickListener {
                        callbacks.feedback()
                        callbacks.onClipboardItemClick(clipText)
                    }
                }
                row.addView(TextView(context).apply {
                    text = if (isPinned) "顶" else "${idx + 1}"
                    typeface = cfg.boldTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isPinned) 10f else 12f)
                    setTextColor(if (isPinned) cfg.theme.accentText else cfg.theme.accent)
                    gravity = Gravity.CENTER
                    background = roundedBg(if (isPinned) cfg.theme.accent else cfg.theme.accentSoftBg, 6f)
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                        marginEnd = dp(9)
                    }
                })
                row.addView(TextView(context).apply {
                    text = ClipboardHistory.preview(clipText, maxLen = 40)
                    typeface = if (cfg.sunnySeniorMode) cfg.boldTypeface else cfg.typeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, if (cfg.sunnySeniorMode) 17f else 14.5f)
                    setTextColor(cfg.theme.keyText)
                    maxLines = 1
                    isSingleLine = true
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                val smart = SmartClipSuggester.suggest(clipText, capturedAtMs = 1L, nowMs = 2L)
                if (smart != null && smart.kind != SmartClipSuggester.Kind.WORD_BOMB) {
                    row.addView(TextView(context).apply {
                        text = smart.kind.actionLabel
                        typeface = cfg.boldTypeface
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setTextColor(cfg.theme.accent)
                        gravity = Gravity.CENTER
                        setPadding(dp(7), dp(4), dp(7), dp(4))
                        background = roundedBg(cfg.theme.accentSoftBg, 6f)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginStart = dp(5) }
                        setOnClickListener {
                            callbacks.feedback()
                            callbacks.onClipboardItemClick(smart.payload)
                        }
                    })
                }
                row.addView(TextView(context).apply {
                    text = if (isPinned) "取消" else "置顶"
                    typeface = cfg.typeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setTextColor(if (isPinned) cfg.theme.accent else cfg.theme.mutedText)
                    gravity = Gravity.CENTER
                    setPadding(dp(7), dp(4), dp(7), dp(4))
                    background = roundedBg(
                        if (isPinned) cfg.theme.accentSoftBg else cfg.theme.keyFuncBg,
                        6f
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(6) }
                    setOnClickListener {
                        callbacks.feedback()
                        callbacks.onTogglePinClipboardItem(clipText)
                    }
                })
                row.addView(TextView(context).apply {
                    text = "✕"
                    typeface = cfg.typeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(cfg.theme.mutedText)
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                        marginStart = dp(4)
                    }
                    setOnClickListener {
                        callbacks.feedback()
                        callbacks.onDeleteClipboardItem(clipText)
                    }
                })
                listCol.addView(row)
            }
        }
        scroll.addView(listCol)
        wrap.addView(scroll)

        wrap.addView(makeKeyRow(dp(kh)) {
            addView(makeActionKey("返回", 2f, cfg, active = true) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
            })
            addView(makeActionKey("清空历史", 2f, cfg) {
                callbacks.onClearClipboardHistory()
            })
            addView(makeBackspaceKey(1.2f, cfg))
        })

        return wrap
    }

    private fun buildPhrasesPanel(cfg: RenderConfig): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(2))
        }
        val kh = effectiveKeyHeightDp(cfg)
        val gridH = dp(kh * 3 + 12)
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, gridH)
        }
        val grid = GridLayout(context).apply {
            columnCount = 2
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        callbacks.getQuickPhraseEntries().forEach { entry ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(11), dp(10), dp(11))
                background = statefulKeycapDrawable(frosted(cfg.theme.keyBg, cfg), cfg.theme.keyBgPressed, cfg.theme.keyLip, 8f)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                setOnClickListener {
                    callbacks.feedback()
                    callbacks.onPhraseItemClick(entry.text)
                }
            }
            if (!entry.code.isNullOrBlank()) {
                card.addView(TextView(context).apply {
                    text = entry.code
                    typeface = cfg.boldTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setTextColor(cfg.theme.accent)
                    setPadding(dp(4), dp(1), dp(4), dp(1))
                    background = roundedBg(cfg.theme.accentSoftBg, 5f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                })
            }
            card.addView(TextView(context).apply {
                text = entry.text
                typeface = if (cfg.sunnySeniorMode) cfg.boldTypeface else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (cfg.sunnySeniorMode) 16.5f else 14f)
                setTextColor(cfg.theme.keyText)
                gravity = if (entry.code.isNullOrBlank()) Gravity.CENTER else Gravity.START
                maxLines = 1
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            grid.addView(card)
        }
        scroll.addView(grid)
        wrap.addView(scroll)

        wrap.addView(makeKeyRow(dp(kh)) {
            addView(makeActionKey("返回", 2f, cfg, active = true) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
            })
            addView(makeActionKey("编辑短语", 2f, cfg) {
                callbacks.onOpenSettings()
            })
            addView(makeBackspaceKey(1.2f, cfg))
        })

        return wrap
    }

    /** Compact tactile text-editing toolbar: select all, copy, cut, paste, home, end, arrow step. */
    private fun buildEditPanel(cfg: RenderConfig): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(8), dp(6), dp(2))
        }
        val kh = dp(effectiveKeyHeightDp(cfg) + 4)

        wrap.addView(makeKeyRow(kh) {
            addView(makeActionKey("行首", 1f, cfg) {
                callbacks.onEditAction(InputStateMachine.EditAction.LINE_START)
            })
            addView(makeActionKey("← 左移", 1f, cfg) {
                callbacks.onSpaceCursorMove(-1)
            })
            addView(makeActionKey("右移 →", 1f, cfg) {
                callbacks.onSpaceCursorMove(1)
            })
            addView(makeActionKey("行尾", 1f, cfg) {
                callbacks.onEditAction(InputStateMachine.EditAction.LINE_END)
            })
        })

        wrap.addView(makeKeyRow(kh) {
            addView(makeActionKey("全选", 1f, cfg) {
                callbacks.onEditAction(InputStateMachine.EditAction.SELECT_ALL)
            })
            addView(makeActionKey("复制", 1f, cfg) {
                callbacks.onEditAction(InputStateMachine.EditAction.COPY)
            })
            addView(makeActionKey("剪切", 1f, cfg) {
                callbacks.onEditAction(InputStateMachine.EditAction.CUT)
            })
            addView(makeActionKey("粘贴", 1f, cfg) {
                callbacks.onEditAction(InputStateMachine.EditAction.PASTE)
            })
        })

        wrap.addView(makeKeyRow(kh) {
            addView(makeActionKey("返回", 1.8f, cfg, active = true) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
            })
            addView(makeActionKey("剪贴板历史", 2f, cfg) {
                callbacks.onSetPanelMode(InputStateMachine.PanelMode.CLIPBOARD)
            })
            addView(makeBackspaceKey(1.2f, cfg))
        })

        return wrap
    }

    private fun buildRpgPanel(state: InputStateMachine, cfg: RenderConfig): View {
        val kh = keyHeightDp(cfg.heightMode)
        val totalH = dp(kh * 4 + 28)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, totalH)
            setPadding(dp(6), dp(6), dp(6), dp(4))
        }

        // Top tab row
        val tabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(36)
            ).apply { bottomMargin = dp(6) }
        }
        val tabs = listOf(
            InputStateMachine.RpgTab.BOX to "RPG 框",
            InputStateMachine.RpgTab.BAR to "进度条",
            InputStateMachine.RpgTab.MOOD to "小剧场"
        )
        tabs.forEach { (tab, label) ->
            tabRow.addView(
                makeToolChip(
                    label,
                    active = state.rpgTab == tab,
                    cfg = cfg
                ) { callbacks.onSetRpgTab(tab) }
            )
        }
        tabRow.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })
        tabRow.addView(makeToolChip("返回", active = false, cfg = cfg) {
            callbacks.onSetPanelMode(InputStateMachine.PanelMode.ALPHA)
        })
        root.addView(tabRow)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun addRpgCard(title: String, payload: String, mono: Boolean = true) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = statefulKeycapDrawable(cfg.theme.keyBg, cfg.theme.keyBgPressed, cfg.theme.keyLip, 9f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                setOnClickListener {
                    callbacks.feedback()
                    callbacks.onCommitRpgText(payload)
                }
            }
            card.addView(TextView(context).apply {
                text = title
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(cfg.theme.mutedText)
                includeFontPadding = false
                setPadding(0, 0, 0, dp(3))
            })
            card.addView(TextView(context).apply {
                text = payload
                typeface = if (mono) Typeface.MONOSPACE else cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(cfg.theme.keyText)
                includeFontPadding = false
            })
            content.addView(card)
        }

        when (state.rpgTab) {
            InputStateMachine.RpgTab.BOX -> {
                val src = callbacks.getRpgSourceText()
                RpgTextArt.BoxStyle.values().forEach { style ->
                    addRpgCard("${style.label} · 点此填入（来源：$src）", RpgTextArt.formatBox(src, style), mono = true)
                }
            }
            InputStateMachine.RpgTab.BAR -> {
                val pctRow = HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                }
                val pctInner = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                RpgTextArt.BAR_PRESETS.forEach { p ->
                    pctInner.addView(
                        makeToolChip(
                            "$p%",
                            active = state.rpgBarPercent == p,
                            cfg = cfg
                        ) { callbacks.onSetRpgBarPercent(p) }
                    )
                }
                pctRow.addView(pctInner)
                content.addView(pctRow)
                RpgTextArt.BarStyle.values().forEach { style ->
                    addRpgCard(style.label, RpgTextArt.formatBar("进度", state.rpgBarPercent, style), mono = true)
                }
            }
            InputStateMachine.RpgTab.MOOD -> {
                RpgTextArt.MOOD_SCENES.forEach { scene ->
                    addRpgCard("触发词：${scene.trigger} · ${scene.title}", scene.text, mono = true)
                }
            }
        }

        scroll.addView(content)
        root.addView(scroll)
        return root
    }

    private var activeCandidatePopup: android.widget.PopupWindow? = null

    /** Dismisses any floating candidate quick-menu popup so it never leaks past IME teardown. */
    fun dismissPopups() {
        try {
            activeCandidatePopup?.dismiss()
        } catch (_: Throwable) {
        }
        activeCandidatePopup = null
    }

    private fun makeToneStickerPill(sticker: ToneSticker.Suggestion, cfg: RenderConfig): TextView {
        return TextView(context).apply {
            text = sticker.badgeText
            typeface = cfg.boldTypeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(cfg.theme.accent)
            gravity = Gravity.CENTER
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99).toFloat()
                setColor(cfg.theme.accentSoftBg)
                setStroke(dp(1), cfg.theme.accent)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(32)
            ).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
            setOnClickListener {
                callbacks.feedback()
                callbacks.onApplyToneSticker(sticker)
            }
        }
    }

    private fun showCandidateQuickCard(anchor: View, word: String, cfg: RenderConfig) {
        activeCandidatePopup?.dismiss()
        val t = cfg.theme
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(t.popupBg)
                setStroke(dp(1), t.popupBorder)
            }
            elevation = dp(6).toFloat()
        }

        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val detailRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(0, dp(6), 0, 0)
        }

        var popupRef: android.widget.PopupWindow? = null

        fun addActionChip(label: String, highlight: Boolean = false, onClick: () -> Unit) {
            actionRow.addView(TextView(context).apply {
                text = label
                typeface = cfg.boldTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(if (highlight) t.accent else t.keyText)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(5), dp(10), dp(5))
                background = statefulKeycapDrawable(
                    if (highlight) t.accentSoftBg else t.keyBg,
                    t.keyBgPressed,
                    t.barDivider,
                    8f
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(5) }
                setOnClickListener {
                    callbacks.feedback()
                    onClick()
                }
            })
        }

        addActionChip("置顶", highlight = true) {
            callbacks.onPinCandidate(word)
            popupRef?.dismiss()
        }

        addActionChip("注音") {
            detailRow.removeAllViews()
            val pinyinStr = buildString {
                var i = 0
                while (i < word.length) {
                    val cp = word.codePointAt(i)
                    val ch = String(Character.toChars(cp))
                    val py = callbacks.lookupCharPinyin(ch) ?: ch
                    if (isNotEmpty()) append(' ')
                    append(py)
                    i += Character.charCount(cp)
                }
            }
            detailRow.addView(TextView(context).apply {
                text = "$word  ·  $pinyinStr"
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(t.accent)
                setPadding(dp(4), dp(2), dp(4), dp(2))
            })
            detailRow.visibility = View.VISIBLE
            popupRef?.update()
        }

        val chars = buildList {
            var i = 0
            while (i < word.length) {
                val cp = word.codePointAt(i)
                add(String(Character.toChars(cp)))
                i += Character.charCount(cp)
            }
        }
        if (chars.size > 1) {
            addActionChip("拆单字") {
                detailRow.removeAllViews()
                chars.forEach { ch ->
                    detailRow.addView(TextView(context).apply {
                        text = ch
                        typeface = cfg.boldTypeface
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                        setTextColor(t.keyText)
                        gravity = Gravity.CENTER
                        setPadding(dp(10), dp(4), dp(10), dp(4))
                        background = statefulKeycapDrawable(t.keyBg, t.keyBgPressed, t.keyLip, 8f)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(5) }
                        setOnClickListener {
                            callbacks.feedback()
                            callbacks.onCommitSplitChar(ch)
                            popupRef?.dismiss()
                        }
                    })
                }
                detailRow.visibility = View.VISIBLE
                popupRef?.update()
            }
        }

        addActionChip("忘记") {
            callbacks.onForgetCandidate(word)
            popupRef?.dismiss()
        }

        card.addView(actionRow)
        card.addView(detailRow)

        val popup = android.widget.PopupWindow(
            card,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            isOutsideTouchable = true
            isTouchable = true
            elevation = dp(8).toFloat()
            setOnDismissListener {
                if (activeCandidatePopup === this) activeCandidatePopup = null
            }
        }
        popupRef = popup
        activeCandidatePopup = popup
        try {
            card.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            popup.showAsDropDown(anchor, 0, -(anchor.height + card.measuredHeight + dp(8)))
        } catch (_: Throwable) {
            activeCandidatePopup = null
        }
    }

    private fun makeCandidateView(
        text: String,
        isFirst: Boolean,
        cfg: RenderConfig,
        onLongClickWithView: ((View) -> Unit)? = null,
        onClick: () -> Unit
    ): TextView {
        val display = if (text.contains('\n')) {
            val firstLine = text.substringBefore('\n').trim()
            if (firstLine.length > 10) firstLine.take(10) + "…" else "$firstLine…"
        } else {
            text
        }
        return TextView(context).apply {
            this.text = display
            typeface = if (cfg.sunnySeniorMode) cfg.boldTypeface else cfg.typeface
            val firstSize = if (cfg.sunnySeniorMode) 22f else 19f
            val otherSize = if (cfg.sunnySeniorMode) 20f else 18f
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isFirst) firstSize else otherSize)
            // Journal highlighter focus: soft accentSoftBg pill + crisp rounded accent stroke underline
            setTextColor(if (isFirst) cfg.theme.accent else cfg.theme.candidateText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(dp(12), dp(4), dp(12), dp(6))
            background = if (isFirst) highlighterCandidateDrawable(cfg.theme) else roundedBg(0x00000000, 10f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(if (cfg.sunnySeniorMode) 40 else 34)
            ).apply { marginEnd = dp(4) }
            setOnClickListener {
                callbacks.feedback()
                onClick()
            }
            if (onLongClickWithView != null) {
                setOnLongClickListener { v ->
                    callbacks.feedback()
                    onLongClickWithView(v)
                    true
                }
            }
        }
    }

    private fun highlighterCandidateDrawable(theme: KeyboardTheme): LayerDrawable {
        val softPill = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(theme.accentSoftBg)
        }
        val markerStroke = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(3).toFloat()
            setColor(theme.accent)
        }
        return LayerDrawable(arrayOf(softPill, markerStroke)).apply {
            setLayerGravity(1, Gravity.BOTTOM)
            setLayerHeight(1, dp(4))
            setLayerInset(1, dp(10), 0, dp(10), dp(3))
        }
    }

    private fun makeToolChip(
        label: String,
        active: Boolean,
        boldGlyph: Boolean = false,
        cfg: RenderConfig,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            typeface = if (boldGlyph) cfg.boldTypeface else cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label.length >= 2) 12.5f else 15.5f)
            setTextColor(if (active) cfg.theme.accentText else cfg.theme.keyText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            minWidth = dp(34)
            setPadding(dp(11), dp(2), dp(11), dp(2))
            background = roundedBg(if (active) cfg.theme.accent else cfg.theme.keyFuncBg, 11f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(32)
            ).apply { marginEnd = dp(5) }
            setOnClickListener {
                callbacks.feedback()
                onClick()
            }
        }
    }

    private fun makeIconChip(
        label: String,
        cfg: RenderConfig,
        isLast: Boolean = false,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(cfg.theme.mutedText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = roundedBg(0x00000000, 10f)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                if (!isLast) marginEnd = dp(2)
            }
            setOnClickListener {
                callbacks.feedback()
                onClick()
            }
        }
    }

    private fun makeKeyRow(heightPx: Int, fill: LinearLayout.() -> Unit): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                heightPx
            ).apply { bottomMargin = dp(5) }
            fill()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeLetterKey(
        lower: String,
        hint: String,
        weight: Float,
        state: InputStateMachine,
        cfg: RenderConfig
    ): View {
        val display = if (state.shiftState > 0) lower.uppercase() else lower
        val container = FrameLayout(context).apply {
            background = keycapDrawable(frosted(cfg.theme.keyBg, cfg), cfg.theme.keyLip, 8f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(dp(2.5f), dp(1), dp(2.5f), dp(1))
            }
        }
        container.addView(TextView(context).apply {
            text = display
            typeface = if (cfg.sunnySeniorMode) cfg.boldTypeface else cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (cfg.sunnySeniorMode) 25f else 21f)
            setTextColor(cfg.theme.keyText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        })

        if (cfg.showHintDigits && !cfg.sunnySeniorMode) {
            container.addView(TextView(context).apply {
                text = hint
                typeface = cfg.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                setTextColor(cfg.theme.keyHintText)
                includeFontPadding = false
                setPadding(0, dp(2), dp(4), 0)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                )
            })
        }

        container.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                callbacks.onLetterDetached(v, lower)
            }
        })

        var slidOff = false
        val sinkPx = dp(2).toFloat()
        fun setPressedVisual(v: View, pressed: Boolean) {
            v.background = keycapDrawable(
                if (pressed) cfg.theme.keyBgPressed else cfg.theme.keyBg,
                cfg.theme.keyLip,
                8f,
                pressed = pressed
            )
            val ty = if (pressed) sinkPx else 0f
            val group = v as ViewGroup
            for (i in 0 until group.childCount) {
                group.getChildAt(i).translationY = ty
            }
        }

        container.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    slidOff = false
                    setPressedVisual(v, true)
                    callbacks.onLetterDown(v, lower, display, hint)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val slop = dp(10).toFloat()
                    val outside = ev.x < -slop || ev.x > v.width + slop || ev.y < -slop || ev.y > v.height + slop
                    if (outside && !slidOff) {
                        slidOff = true
                        setPressedVisual(v, false)
                        callbacks.onLetterCancel(v, lower)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    setPressedVisual(v, false)
                    if (!slidOff) {
                        callbacks.onLetterUp(v, lower)
                    }
                    slidOff = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    slidOff = false
                    setPressedVisual(v, false)
                    callbacks.onLetterCancel(v, lower)
                    true
                }
                else -> false
            }
        }
        return container
    }

    private fun makeSymbolTapKey(sym: String, weight: Float, cfg: RenderConfig): View {
        return TextView(context).apply {
            text = sym
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTextColor(cfg.theme.keyText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = statefulKeycapDrawable(frosted(cfg.theme.keyBg, cfg), cfg.theme.keyBgPressed, cfg.theme.keyLip, 8f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(dp(2.5f), dp(1), dp(2.5f), dp(1))
            }
            setOnClickListener {
                callbacks.feedback()
                callbacks.onSymbolTap(sym)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeSpaceKey(weight: Float, state: InputStateMachine, cfg: RenderConfig): View {
        val label = if (state.isEnglish) {
            if (cfg.isBold) "English · Bold" else "English"
        } else {
            if (cfg.isBold) "山快 · 粗体" else "山快"
        }
        val tv = TextView(context).apply {
            text = label
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(cfg.theme.mutedText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = keycapDrawable(frosted(cfg.theme.keyBg, cfg), cfg.theme.keyLip, 8f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(dp(2.5f), dp(1), dp(2.5f), dp(1))
            }
        }

        val cursorPolicy = SpaceCursorPolicy()
        var downX = 0f
        var lastX = 0f
        var longPressFired = false
        val longPressRunnable = Runnable {
            if (!cursorPolicy.isDragging && tv.isAttachedToWindow) {
                longPressFired = true
                callbacks.feedback()
                callbacks.onSpaceLongPress()
            }
        }

        tv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                v.removeCallbacks(longPressRunnable)
                cursorPolicy.reset()
            }
        })

        tv.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    lastX = ev.x
                    longPressFired = false
                    cursorPolicy.reset()
                    v.background = keycapDrawable(cfg.theme.keyBgPressed, cfg.theme.keyLip, 8f, pressed = true)
                    v.translationY = dp(1.5f).toFloat()
                    v.postDelayed(longPressRunnable, 450L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val steps = cursorPolicy.onMove(
                        totalDeltaX = ev.x - downX,
                        incrementalDeltaX = ev.x - lastX,
                        density = density
                    )
                    lastX = ev.x
                    if (cursorPolicy.isDragging) {
                        v.removeCallbacks(longPressRunnable)
                        tv.text = if (state.hasComposing) "← 移动拼音光标 →" else "← 移动光标 →"
                        if (steps != 0) {
                            callbacks.onSpaceCursorMove(steps)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.removeCallbacks(longPressRunnable)
                    v.background = keycapDrawable(cfg.theme.keyBg, cfg.theme.keyLip, 8f, pressed = false)
                    v.translationY = 0f
                    tv.text = label
                    if (!cursorPolicy.isDragging && !longPressFired) {
                        callbacks.feedback()
                        callbacks.onSpaceTap()
                    }
                    cursorPolicy.reset()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(longPressRunnable)
                    v.background = keycapDrawable(cfg.theme.keyBg, cfg.theme.keyLip, 8f, pressed = false)
                    v.translationY = 0f
                    tv.text = label
                    cursorPolicy.reset()
                    true
                }
                else -> false
            }
        }
        return tv
    }

    private fun makeEnterKey(weight: Float, state: InputStateMachine, cfg: RenderConfig): View {
        return TextView(context).apply {
            text = state.enterLabel
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(cfg.theme.accentText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = statefulKeycapDrawable(cfg.theme.accent, cfg.theme.accentPressed, cfg.theme.accentLip, 8f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(dp(2.5f), dp(1), dp(2.5f), dp(1))
            }
            setOnClickListener {
                callbacks.feedback()
                callbacks.onEnterTap()
            }
        }
    }

    private fun makeActionKey(
        label: String,
        weight: Float,
        cfg: RenderConfig,
        active: Boolean = false,
        onClick: () -> Unit
    ): View {
        return TextView(context).apply {
            text = label
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label.length >= 2) 14f else 18f)
            setTextColor(if (active) cfg.theme.accentText else cfg.theme.keyText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = statefulKeycapDrawable(
                if (active) cfg.theme.accent else frosted(cfg.theme.keyFuncBg, cfg),
                if (active) cfg.theme.accentPressed else cfg.theme.keyFuncPressed,
                if (active) cfg.theme.accentLip else cfg.theme.keyFuncLip,
                8f
            )
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(dp(2.5f), dp(1), dp(2.5f), dp(1))
            }
            setOnClickListener {
                callbacks.feedback()
                onClick()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeBackspaceKey(weight: Float, cfg: RenderConfig): View {
        val tv = TextView(context).apply {
            text = "⌫"
            typeface = cfg.typeface
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTextColor(cfg.theme.keyText)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = keycapDrawable(frosted(cfg.theme.keyFuncBg, cfg), cfg.theme.keyFuncLip, 8f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(dp(2.5f), dp(1), dp(2.5f), dp(1))
            }
        }

        // CRITICAL FIX: Always stop repeat-delete if this key view is detached from window!
        tv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                callbacks.onBackspaceDetached(v)
            }
        })

        var downX = 0f
        var swipeTriggered = false
        tv.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    swipeTriggered = false
                    v.background = keycapDrawable(cfg.theme.keyFuncPressed, cfg.theme.keyFuncLip, 8f, pressed = true)
                    v.translationY = dp(1.5f).toFloat()
                    callbacks.onBackspaceDown(v)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!swipeTriggered && BackspaceSwipePolicy.isLeftSwipeTriggered(ev.x - downX, density)) {
                        swipeTriggered = true
                        v.background = keycapDrawable(cfg.theme.accentSoftBg, cfg.theme.accentLip, 8f, pressed = true)
                        callbacks.onBackspaceSwipeLeft(v)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    swipeTriggered = false
                    v.background = keycapDrawable(cfg.theme.keyFuncBg, cfg.theme.keyFuncLip, 8f, pressed = false)
                    v.translationY = 0f
                    callbacks.onBackspaceUp(v)
                    true
                }
                else -> false
            }
        }
        return tv
    }

    private fun roundedBg(color: Int, radiusDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
        }
    }

    private fun keycapDrawable(faceColor: Int, lipColor: Int, radiusDp: Float, pressed: Boolean = false): LayerDrawable {
        val faceAlpha = (faceColor ushr 24) and 0xFF
        val isGlass = faceAlpha < 250
        val effectiveLip = if (isGlass) {
            val scaledA = (((lipColor ushr 24) and 0xFF) * (faceAlpha / 255f) * 1.15f).toInt().coerceIn(28, 255)
            (lipColor and 0x00FFFFFF) or (scaledA shl 24)
        } else {
            lipColor
        }
        val lip = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(effectiveLip)
        }
        val face = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(faceColor)
            if (isGlass) {
                val r = (faceColor ushr 16) and 0xFF
                val g = (faceColor ushr 8) and 0xFF
                val b = faceColor and 0xFF
                val lum = (r * 299 + g * 587 + b * 114) / 1000
                // Crisp subtle frosted-glass rim highlight for realistic key edges over the window
                val rimColor = if (lum < 135) 0x3DFFFFFF else 0x80FFFFFF.toInt()
                setStroke(maxOf(1, dp(0.75f).toInt()), rimColor)
            }
        }
        return LayerDrawable(arrayOf(lip, face)).apply {
            if (pressed) {
                setLayerInset(1, 0, dp(2), 0, 0)
            } else {
                setLayerInset(1, 0, 0, 0, dp(2))
            }
        }
    }

    private fun statefulKeycapDrawable(
        normalFace: Int,
        pressedFace: Int,
        lipColor: Int,
        radiusDp: Float
    ): StateListDrawable {
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), keycapDrawable(pressedFace, lipColor, radiusDp, pressed = true))
            addState(intArrayOf(), keycapDrawable(normalFace, lipColor, radiusDp, pressed = false))
        }
    }
}
