package com.drinktea2win.chessscope.capture

/**
 * Confirms a visual board change only after the same changed-square set
 * remains visible for several samples. The baseline is held during
 * confirmation so a persistent change is not lost after one frame.
 */
class BoardChangeTracker(
    private val detector: BoardChangeDetector = BoardChangeDetector(),
    private val requiredStableSamples: Int = 2
) {
    init {
        require(requiredStableSamples >= 1)
    }

    private var baseline: List<RgbSquareFeature>? = null
    private var pendingSquares: List<Pair<Int, Int>>? = null
    private var stableSamples = 0

    fun update(current: List<RgbSquareFeature>): BoardChange? {
        val stableBaseline = baseline
        if (stableBaseline == null) {
            baseline = current.toList()
            return null
        }

        val change = detector.detect(stableBaseline, current)
        if (change == null) {
            reset()
            return null
        }

        if (change.changedSquares.isEmpty()) {
            pendingSquares = null
            stableSamples = 0
            baseline = current.toList()
            return null
        }

        if (pendingSquares == change.changedSquares) {
            stableSamples++
        } else {
            pendingSquares = change.changedSquares
            stableSamples = 1
        }

        if (stableSamples < requiredStableSamples) return null

        baseline = current.toList()
        pendingSquares = null
        stableSamples = 0
        return change
    }

    fun reset() {
        baseline = null
        pendingSquares = null
        stableSamples = 0
    }
}
