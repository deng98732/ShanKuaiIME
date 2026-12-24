package com.shankuai.ime.core

/**
 * Pure Kotlin accumulator converting horizontal spacebar drag deltas into
 * discrete cursor movement steps (negative = left, positive = right).
 */
class SpaceCursorPolicy(
    private val dragThresholdDp: Float = 12f,
    private val stepDp: Float = 14f
) {
    private var accumulatedDx = 0f
    var isDragging: Boolean = false
        private set

    fun reset() {
        accumulatedDx = 0f
        isDragging = false
    }

    /**
     * Feeds a horizontal movement delta (`currentX - lastX`) and returns the number
     * of cursor steps to move (negative for left, positive for right).
     */
    fun onMove(totalDeltaX: Float, incrementalDeltaX: Float, density: Float): Int {
        val safeDensity = density.coerceAtLeast(1f)
        if (!isDragging) {
            if (kotlin.math.abs(totalDeltaX) < dragThresholdDp * safeDensity) {
                return 0
            }
            isDragging = true
            accumulatedDx = totalDeltaX
        } else {
            accumulatedDx += incrementalDeltaX
        }

        val stepPx = stepDp * safeDensity
        val steps = (accumulatedDx / stepPx).toInt()
        if (steps != 0) {
            accumulatedDx -= steps * stepPx
        }
        return steps
    }
}
