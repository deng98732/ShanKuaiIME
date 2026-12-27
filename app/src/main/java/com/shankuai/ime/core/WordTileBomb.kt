package com.shankuai.ime.core

/**
 * Pure Kotlin tokenizer & assembly session for "拆词炸弹" (Word-Tile Bomb).
 * Splits a copied or typed message into tappable, reorderable word tiles so users
 * can cherry-pick phrases and reorder them without fighting cursor handles.
 */
object WordTileBomb {

    private const val MAX_TOKENS = 24
    private const val MAX_CJK_CHUNK = 5

    private val PUNCT_DELIMS = setOf(
        ' ', '\t', '\r', '\n', '　',
        '，', '。', '！', '？', '；', '：', '、',
        ',', '.', '!', '?', ';', ':'
    )

    /** Splits [raw] into clean, human-sized word tiles while keeping phone numbers & words intact. */
    fun tokenize(raw: String): List<String> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()

        val coarse = ArrayList<String>()
        val buf = StringBuilder()

        fun flushBuf() {
            if (buf.isNotEmpty()) {
                coarse.add(buf.toString())
                buf.setLength(0)
            }
        }

        for (ch in text) {
            if (ch in PUNCT_DELIMS) {
                flushBuf()
            } else {
                val prev = buf.lastOrNull()
                if (prev != null && isAsciiWordChar(prev) != isAsciiWordChar(ch)) {
                    flushBuf()
                }
                buf.append(ch)
            }
        }
        flushBuf()

        val out = ArrayList<String>()
        for (chunk in coarse) {
            if (out.size >= MAX_TOKENS) break
            val cpCount = chunk.codePointCount(0, chunk.length)
            if (chunk.all { isAsciiWordChar(it) } || cpCount <= MAX_CJK_CHUNK) {
                out.add(chunk)
            } else {
                // Split long unspaced CJK/emoji phrases on Unicode code-point boundaries (4 per tile)
                var i = 0
                while (i < chunk.length && out.size < MAX_TOKENS) {
                    var end = i
                    var taken = 0
                    while (end < chunk.length && taken < 4) {
                        end += Character.charCount(chunk.codePointAt(end))
                        taken++
                    }
                    out.add(chunk.substring(i, end))
                    i = end
                }
            }
        }
        return out
    }

    private fun isAsciiWordChar(c: Char): Boolean =
        c in '0'..'9' || c in 'a'..'z' || c in 'A'..'Z' || c == '-' || c == '_' || c == '.' || c == '@'

    /** Smartly joins selected tokens (adds a space between adjacent ASCII words/numbers). */
    fun joinTokens(tokens: List<String>): String {
        if (tokens.isEmpty()) return ""
        val sb = StringBuilder()
        for (tok in tokens) {
            if (tok.isEmpty()) continue
            if (sb.isNotEmpty()) {
                val prev = sb.last()
                val next = tok.first()
                if (isAsciiWordChar(prev) && isAsciiWordChar(next)) {
                    sb.append(' ')
                }
            }
            sb.append(tok)
        }
        return sb.toString()
    }

    class Session(initialText: String = "") {
        var tokens: List<String> = emptyList()
            private set
        private val pickedIndices = ArrayList<Int>()

        init {
            if (initialText.isNotBlank()) load(initialText)
        }

        fun load(text: String) {
            tokens = tokenize(text)
            pickedIndices.clear()
        }

        fun pickedOrder(): List<Int> = pickedIndices.toList()

        fun pickRankOf(index: Int): Int {
            val pos = pickedIndices.indexOf(index)
            return if (pos >= 0) pos + 1 else 0
        }

        fun togglePick(index: Int) {
            if (index !in tokens.indices) return
            if (!pickedIndices.remove(index)) {
                pickedIndices.add(index)
            }
        }

        /** Moves tile from [fromIndex] to [toIndex], remapping any picked indices accurately. */
        fun moveTile(fromIndex: Int, toIndex: Int) {
            if (fromIndex !in tokens.indices || toIndex !in tokens.indices || fromIndex == toIndex) return
            val mutable = tokens.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            tokens = mutable

            for (i in pickedIndices.indices) {
                val cur = pickedIndices[i]
                pickedIndices[i] = when {
                    cur == fromIndex -> toIndex
                    fromIndex < toIndex && cur in (fromIndex + 1)..toIndex -> cur - 1
                    toIndex < fromIndex && cur in toIndex until fromIndex -> cur + 1
                    else -> cur
                }
            }
        }

        fun clearPicked() {
            pickedIndices.clear()
        }

        fun assembledText(): String {
            if (pickedIndices.isEmpty()) return ""
            return joinTokens(pickedIndices.map { tokens[it] })
        }

        fun commitPayload(): String {
            return assembledText().ifEmpty { joinTokens(tokens) }
        }
    }
}
