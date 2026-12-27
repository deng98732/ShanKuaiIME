package com.shankuai.ime

import android.content.Context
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
