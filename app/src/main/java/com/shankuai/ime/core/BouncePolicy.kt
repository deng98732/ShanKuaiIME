package com.shankuai.ime.core

/**
 * Pure Kotlin vertical-only entrance bounce curve for the root keyboard container.
 *
 * Hard invariant: [Frame.scaleX] and [Frame.alpha] are ALWAYS 1.0f so the IME window
 * never shrinks horizontally or flashes white bars on the left/right edges.
 */
object BouncePolicy {

    const val DEFAULT_AMPLITUDE_PERCENT = 60
    const val DEFAULT_DURATION_MS = 420
    const val MIN_DURATION_MS = 200
    const val MAX_DURATION_MS = 700

    data class Frame(
        val translationYDp: Float,
        val scaleX: Float,
        val scaleY: Float,
        val alpha: Float
    )

    fun clampAmplitude(percent: Int): Int = percent.coerceIn(0, 100)

    fun clampDurationMs(ms: Int): Int = ms.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)

    /**
     * Sample vertical-only bounce state at normalized progress [progress] in [0f, 1f].
     */
    fun sample(progress: Float, amplitudePercent: Int): Frame {
        val amp = clampAmplitude(amplitudePercent) / 100f
        if (amp <= 0f) {
            return Frame(translationYDp = 0f, scaleX = 1f, scaleY = 1f, alpha = 1f)
        }
        val t = progress.coerceIn(0f, 1f)
        val startY = 14f + amp * 42f
        val peakUp = -(4f + amp * 14f)
        val reboundDown = 2f + amp * 6f
        val stretchY = 1f + amp * 0.14f
        val squashY = 1f - amp * 0.10f

        val ty: Float
        val sy: Float
        when {
            t < 0.36f -> {
                val u = t / 0.36f
                ty = startY * (1f - u) + peakUp * u
                sy = stretchY * (1f - u) + squashY * u
            }
            t < 0.64f -> {
                val u = (t - 0.36f) / 0.28f
                ty = peakUp * (1f - u) + reboundDown * u
                sy = squashY * (1f - u) + (1f + amp * 0.05f) * u
            }
            t < 0.84f -> {
                val u = (t - 0.64f) / 0.20f
                ty = reboundDown * (1f - u) - (amp * 3f) * u
                sy = (1f + amp * 0.05f) * (1f - u) + (1f - amp * 0.02f) * u
            }
            else -> {
                val u = (t - 0.84f) / 0.16f
                ty = -(amp * 3f) * (1f - u)
                sy = (1f - amp * 0.02f) * (1f - u) + 1f * u
            }
        }
        return Frame(
            translationYDp = ty,
            scaleX = 1f,
            scaleY = sy,
            alpha = 1f
        )
    }
}
