package com.shankuai.ime.core

/**
 * Abstraction for persisting user word-frequency boosts.
 * Keeps [PinyinEngine] and [InputStateMachine] completely free of Android Context
 * so they can be unit tested directly on the JVM.
 */
interface WordFreqStore {
    fun boostWord(word: String)
    fun getUserBoost(word: String): Int
    fun removeWord(word: String) {}
    fun clearUserFreq()
    fun userWordCount(): Int

    object NoOp : WordFreqStore {
        override fun boostWord(word: String) = Unit
        override fun getUserBoost(word: String): Int = 0
        override fun removeWord(word: String) = Unit
        override fun clearUserFreq() = Unit
        override fun userWordCount(): Int = 0
    }
}
