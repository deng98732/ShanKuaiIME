package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ToneStickerTest {

    @Test
    fun suggestsWarmAlternativeForShortReplies() {
        val s = ToneSticker.suggestFor("收到")
        assertNotNull(s)
        assertEquals("收到啦，辛苦你～", s!!.warmText)

        val ok = ToneSticker.suggestFor("好的")
        assertNotNull(ok)
        assertEquals("好的呀～", ok!!.warmText)
    }

    @Test
    fun skipsPasswordFieldsAndNormalLongText() {
        assertNull(ToneSticker.suggestFor("收到", isPasswordField = true))
        assertNull(ToneSticker.suggestFor("明天早上九点半在会议室见面"))
        assertNull(ToneSticker.suggestFor(""))
    }
}
