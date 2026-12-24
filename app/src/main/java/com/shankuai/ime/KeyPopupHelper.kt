package com.shankuai.ime

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.PopupWindow
import android.widget.TextView

/**
 * Crash-safe, owner-tracked key preview popup.
 * - Checks anchor attachment & window token before both show() and update().
 * - Tracks which anchor view currently owns the popup so multi-touch key rollover
 *   doesn't prematurely dismiss another pressed key's preview.
 */
class KeyPopupHelper(private val context: Context) {
    private var popup: PopupWindow? = null
    private var textView: TextView? = null
    private var activeOwner: View? = null

    fun show(anchor: View, label: String, typeface: Typeface, theme: KeyboardTheme) {
        if (label.isEmpty() || !anchor.isAttachedToWindow || anchor.windowToken == null) return

        val density = context.resources.displayMetrics.density
        val widthPx = (anchor.width.coerceAtLeast((44 * density).toInt()) * 1.18f).toInt()
        val heightPx = (56 * density).toInt()

        val tv = textView ?: TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            includeFontPadding = false
            elevation = 8 * density
            textView = this
        }
        tv.text = label
        tv.typeface = typeface
        tv.setTextColor(theme.keyText)
        tv.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 12 * density
            setColor(theme.popupBg)
            setStroke((1.5f * density).toInt().coerceAtLeast(1), theme.popupBorder)
        }

        val pw = popup ?: PopupWindow(tv, widthPx, heightPx, false).apply {
            isTouchable = false
            isFocusable = false
            isClippingEnabled = false
            elevation = 10 * density
            popup = this
        }

        activeOwner = anchor
        val xOff = (anchor.width - widthPx) / 2
        val yOff = -(anchor.height + heightPx + (6 * density).toInt())
        try {
            if (pw.isShowing) {
                pw.update(anchor, xOff, yOff, widthPx, heightPx)
            } else {
                pw.width = widthPx
                pw.height = heightPx
                pw.showAsDropDown(anchor, xOff, yOff)
            }
        } catch (_: Throwable) {
            // Anchor token became invalid during rotation / hide / detach
            dismiss()
        }
    }

    fun dismiss(owner: View? = null) {
        if (owner != null && owner !== activeOwner) return
        activeOwner = null
        try {
            popup?.takeIf { it.isShowing }?.dismiss()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        dismiss()
        popup = null
        textView = null
        activeOwner = null
    }
}
