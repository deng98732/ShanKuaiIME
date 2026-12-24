package com.shankuai.ime

import android.content.Context
import android.graphics.Typeface

object FontManager {
    @Volatile
    private var regularTypeface: Typeface? = null

    @Volatile
    private var boldTypeface: Typeface? = null

    fun regular(context: Context): Typeface {
        return regularTypeface ?: synchronized(this) {
            regularTypeface ?: try {
                Typeface.createFromAsset(context.applicationContext.assets, "fonts/shankuai_regular.ttf")
            } catch (_: Throwable) {
                Typeface.DEFAULT
            }.also { regularTypeface = it }
        }
    }

    fun bold(context: Context): Typeface {
        return boldTypeface ?: synchronized(this) {
            boldTypeface ?: try {
                Typeface.createFromAsset(context.applicationContext.assets, "fonts/shankuai_bold.ttf")
            } catch (_: Throwable) {
                Typeface.DEFAULT_BOLD
            }.also { boldTypeface = it }
        }
    }

    fun current(context: Context, isBold: Boolean): Typeface {
        return if (isBold) bold(context) else regular(context)
    }
}
