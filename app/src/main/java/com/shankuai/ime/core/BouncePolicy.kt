package com.shankuai.ime.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure Kotlin layered entrance jelly curve for ShanKuaiIME.
 *
 * Hard white-line invariants (enforced by [BouncePolicyTest]):
 * 1. [LayeredFrame.root] is ALWAYS stationary (`translationYDp = 0`, `scaleX = 1`, `scaleY = 1`, `alpha = 1`)
 *    so the IME window never lifts off the bottom/side edges or flashes white seams.
 * 2. The bottom key row (`rows.last()`) is ALWAYS locked (`translationYDp = 0`, `scaleY = 1`).
 * 3. Only the top bar, mascot, and upper rows (1 -> 3) receive damped jelly motion.
 */
object BouncePolicy {

    const val DEFAULT_AMPLITUDE_PERCENT = 60
    const val DEFAULT_DURATION_MS = 440
    const val MIN_DURATION_MS = 200
    const val MAX_DURATION_MS = 700

    val ROW_WAVE_WEIGHTS: FloatArray = floatArrayOf(0.55f, 0.26f, 0.08f, 0f)

    data class Frame(
        val translationYDp: Float,
        val scaleX: Float,
        val scaleY: Float,
        val alpha: Float
    )

    data class Layer(
        val translationYDp: Float,
        val scaleX: Float,
        val scaleY: Float
    )

    data class LayeredFrame(
        val root: Frame,
        val topBar: Layer,
        val mascot: Layer,
        val rows: List<Layer>
    )

    val REST_ROOT = Frame(translationYDp = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f)
    val REST_LAYER = Layer(translationYDp = 0f, scaleX = 1f, scaleY = 1f)

    fun clampAmplitude(percent: Int): Int = percent.coerceIn(0, 100)

    fun clampDurationMs(ms: Int): Int = ms.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)

    /**
     * Root container transform — ALWAYS stationary to prevent any white seam on real phones.
     */
    @Suppress("UNUSED_PARAMETER")
    fun sample(progress: Float, amplitudePercent: Int): Frame = REST_ROOT

    /**
     * Samples the top-only jelly bounce across top bar, mascot, and 4 keyboard rows.
     */
    fun sampleLayered(progress: Float, amplitudePercent: Int): LayeredFrame {
        val amp = clampAmplitude(amplitudePercent) / 100f
        val t = progress.coerceIn(0f, 1f)
        if (amp <= 0f || t >= 1f) {
            return LayeredFrame(
                root = REST_ROOT,
                topBar = REST_LAYER,
                mascot = REST_LAYER,
                rows = List(ROW_WAVE_WEIGHTS.size) { REST_LAYER }
            )
        }

        val topBarTy = -dampedJelly(t, amp * 8f, freq = 3.2f, decay = 3.1f)
        val topBarSy = 1f + dampedJelly(t, amp * 0.12f, freq = 3.4f, decay = 3.0f)

        val tMascot = ((t - 0.06f) / 0.94f).coerceIn(0f, 1f)
        val mascotTy = -dampedJelly(tMascot, amp * 11f, freq = 3.6f, decay = 2.8f)
        val mascotSy = 1f + dampedJelly(tMascot, amp * 0.22f, freq = 3.8f, decay = 2.6f)
        val mascotSx = 1f - dampedJelly(tMascot, amp * 0.14f, freq = 3.8f, decay = 2.6f)

        val rows = ROW_WAVE_WEIGHTS.mapIndexed { idx, weight ->
            if (weight <= 0f) {
                REST_LAYER
            } else {
                val delay = (idx + 1) * 0.04f
                val delayed = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
                Layer(
                    translationYDp = -dampedJelly(delayed, amp * 8.5f * weight, freq = 3.1f, decay = 3.3f),
                    scaleX = 1f,
                    scaleY = 1f + dampedJelly(delayed, amp * 0.08f * weight, freq = 3.2f, decay = 3.2f)
                )
            }
        }

        return LayeredFrame(
            root = REST_ROOT,
            topBar = Layer(translationYDp = topBarTy, scaleX = 1f, scaleY = topBarSy),
            mascot = Layer(translationYDp = mascotTy, scaleX = mascotSx, scaleY = mascotSy),
            rows = rows
        )
    }

    private fun dampedJelly(t: Float, amp: Float, freq: Float, decay: Float): Float {
        if (t <= 0f || t >= 1f || amp <= 0f) return 0f
        return (amp * exp(-decay * t) * sin(t * PI * freq) * (1f - t)).toFloat()
    }
}
