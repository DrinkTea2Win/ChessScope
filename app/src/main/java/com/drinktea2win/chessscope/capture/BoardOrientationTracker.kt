package com.drinktea2win.chessscope.capture

/**
 * Requires repeated agreement before exposing an orientation.
 * A missing or conflicting estimate clears the pending confirmation.
 */
class BoardOrientationTracker(
    private val requiredStableSamples: Int = 2
) {
    init {
        require(requiredStableSamples >= 1)
    }

    private var candidate: BoardOrientation? = null
    private var consecutiveSamples = 0

    fun update(estimate: BoardOrientationEstimate?): BoardOrientation? {
        val next = estimate?.orientation ?: run {
            reset()
            return null
        }

        if (next == candidate) {
            consecutiveSamples++
        } else {
            candidate = next
            consecutiveSamples = 1
        }

        return if (consecutiveSamples >= requiredStableSamples) next else null
    }

    fun reset() {
        candidate = null
        consecutiveSamples = 0
    }
}
