package com.shankuai.ime.core

/**
 * Abstraction over delayed callback scheduling (Android Handler in production,
 * deterministic fake clock in JVM unit tests).
 */
interface Scheduler {
    fun postDelayed(delayMs: Long, task: Runnable)
    fun removeCallbacks(task: Runnable)
}

/**
 * Generation-guarded timer controller for Backspace repeat-delete and letter long-press.
 *
 * Root cause fix:
 * Previously, replacing/detaching a key View during `renderAll()` (for example when
 * deleting the last pinyin character) left `repeatDeleteRunnable` running indefinitely
 * every 65 ms, rapidly deleting every new character the user tried to type.
 *
 * Every active gesture now owns a unique integer generation token. Any cancel, detach,
 * finish-input, window-hide, or new gesture increments the generation and immediately
 * invalidates all previously posted runnables — even if one slips through right before
 * cancellation on the main looper.
 */
class RepeatTimerController(
    private val scheduler: Scheduler,
    private val repeatInitialDelayMs: Long = 400L,
    private val repeatIntervalMs: Long = 65L,
    private val longPressDelayMs: Long = 380L
) {
    private var deleteGeneration = 0
    private var activeDeleteRunnable: Runnable? = null

    private var longPressGeneration = 0
    private var activeLongPressRunnable: Runnable? = null
    private var activeLongPressKeyId: String? = null

    val isRepeatDeleteActive: Boolean
        get() = activeDeleteRunnable != null

    val isLongPressPending: Boolean
        get() = activeLongPressRunnable != null

    fun startRepeatDelete(onStep: () -> Unit) {
        stopRepeatDelete()
        val gen = ++deleteGeneration
        val runnable = object : Runnable {
            override fun run() {
                if (gen != deleteGeneration) return
                onStep()
                // Re-check generation in case onStep() itself cancelled repeat delete
                if (gen == deleteGeneration) {
                    scheduler.postDelayed(repeatIntervalMs, this)
                }
            }
        }
        activeDeleteRunnable = runnable
        scheduler.postDelayed(repeatInitialDelayMs, runnable)
    }

    fun stopRepeatDelete() {
        deleteGeneration++
        activeDeleteRunnable?.let { scheduler.removeCallbacks(it) }
        activeDeleteRunnable = null
    }

    fun startLongPress(keyId: String, onLongPress: () -> Unit) {
        cancelLongPress()
        val gen = ++longPressGeneration
        activeLongPressKeyId = keyId
        val runnable = Runnable {
            if (gen != longPressGeneration) return@Runnable
            activeLongPressRunnable = null
            activeLongPressKeyId = null
            onLongPress()
        }
        activeLongPressRunnable = runnable
        scheduler.postDelayed(longPressDelayMs, runnable)
    }

    fun cancelLongPress(keyId: String? = null) {
        if (keyId != null && keyId != activeLongPressKeyId) return
        longPressGeneration++
        activeLongPressRunnable?.let { scheduler.removeCallbacks(it) }
        activeLongPressRunnable = null
        activeLongPressKeyId = null
    }

    fun cancelAll() {
        stopRepeatDelete()
        cancelLongPress()
    }
}
